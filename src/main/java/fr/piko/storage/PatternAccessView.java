package fr.piko.storage;

import fr.piko.network.PatternAccessHoldersPayload;
import fr.piko.network.PatternAccessSlotsPayload;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Ce que le client du terminal d'acces aux motifs sait des porteurs du reseau, et comment il les montre : les groupes, leur tri, la recherche,
 * le filtre et les porteurs epingles. Une classe pure, sans code client, tenue par le menu ({@link PatternAccessMenu#view()}) : les paquets
 * arrivent meme quand un autre ecran couvre le terminal, et la logique se teste en JUnit.
 * <p>
 * La vue ne se recalcule pas a chaque image : {@link #revision()} change quand une liste ou une case arrive, et c'est a l'ecran de ne refaire
 * {@link #rows} que lorsque cette revision, la recherche ou le filtre ont change.
 */
public final class PatternAccessView {
    /**
     * Quels porteurs la liste montre : les visibles ({@link #VISIBLE}), ceux de ceux-la qui ont une case libre en plus de ceux qui etaient
     * montres quand la recherche ou le filtre a change ({@link #NOT_FULL}), ou tous ({@link #ALL}).
     */
    public enum Filter {
        VISIBLE, NOT_FULL, ALL;

        /** Le filtre suivant, dans l'ordre Visibles, Pas pleins, Tous, puis de nouveau Visibles. */
        public Filter next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    /** Une rangee de la liste : l'en-tete d'un groupe, ou un porteur (ses neuf cases). */
    public sealed interface Row {}

    /** L'en-tete d'un groupe : son icone, son nom, et le nombre de porteurs qu'il montre (apres filtre et recherche). */
    public record Header(ItemStack icon, Component name, int count) implements Row {}

    /** Un porteur, par l'identifiant que le serveur lui a donne ; ses cases sont {@link #slots}. */
    public record HolderRow(int holderId) implements Row {}

    private static final int SLOTS = PatternAccessMenu.SLOTS_PER_HOLDER;

    /** Un porteur tel que le serveur l'a decrit, avec ses cases, que les mises a jour changent une a une. */
    private static final class Entry {
        final int id;
        final ItemStack icon;
        final Component group;
        final boolean visible;
        final ItemStack[] slots = new ItemStack[SLOTS];
        final List<ItemStack> slotList = Collections.unmodifiableList(Arrays.asList(slots));
        /** Le nom du groupe puis ceux des sorties des motifs, en minuscules, une fois calcule ; {@code null} apres un changement de case. */
        @Nullable
        String searchable;
        /** Si le motif de chaque case se lit : {@code null} tant que la case n'a pas ete jugee. */
        final Boolean[] readable = new Boolean[SLOTS];

        Entry(PatternAccessHoldersPayload.Holder holder) {
            this.id = holder.id();
            this.icon = holder.icon();
            this.group = holder.group();
            this.visible = holder.visible();
            for (int i = 0; i < SLOTS; i++) {
                slots[i] = i < holder.slots().size() ? holder.slots().get(i) : ItemStack.EMPTY;
            }
        }

        PatternAccessGroup group() {
            return new PatternAccessGroup(icon, group);
        }

        boolean hasEmptySlot() {
            for (ItemStack stack : slots) {
                if (stack.isEmpty()) {
                    return true;
                }
            }
            return false;
        }

        /** Vrai si {@code needle} (en minuscules) est dans le nom du groupe ou dans le nom d'une sortie d'un motif du porteur. */
        boolean matches(String needle) {
            if (searchable == null) {
                StringBuilder text = new StringBuilder(group.getString().toLowerCase(Locale.ROOT));
                for (ItemStack stack : slots) {
                    Pattern.of(stack).ifPresent(pattern -> pattern.outputs().keySet()
                            .forEach(key -> text.append('\n').append(key.name().getString().toLowerCase(Locale.ROOT))));
                }
                searchable = text.toString();
            }
            return searchable.contains(needle);
        }
    }

    /** Les porteurs dans l'ordre de la derniere liste recue, par identifiant. */
    private final Map<Integer, Entry> holders = new LinkedHashMap<>();
    /** Les porteurs que {@link Filter#NOT_FULL} garde montres : ceux que la recherche et le filtre montraient au dernier {@link #pin}. */
    private final Set<Integer> pinned = new HashSet<>();
    private int revision;
    private boolean truncated;

    // -- ce que le serveur envoie ----------------------------------------------------------------------------------------------------

    /** Remplace la liste des porteurs par celle du paquet ; un porteur epingle qui n'y est plus est oublie. */
    public void apply(PatternAccessHoldersPayload payload) {
        holders.clear();
        for (PatternAccessHoldersPayload.Holder holder : payload.holders()) {
            holders.put(holder.id(), new Entry(holder));
        }
        pinned.retainAll(holders.keySet());
        truncated = payload.truncated();
        revision++;
    }

    /** Range les cases changees dans leurs porteurs ; une mise a jour d'un porteur ou d'une case inconnus est ignoree. */
    public void apply(PatternAccessSlotsPayload payload) {
        boolean changed = false;
        for (PatternAccessSlotsPayload.SlotUpdate update : payload.updates()) {
            Entry entry = holders.get(update.holderId());
            if (entry == null || update.slot() < 0 || update.slot() >= SLOTS) {
                continue;
            }
            entry.slots[update.slot()] = update.stack();
            entry.searchable = null;
            entry.readable[update.slot()] = null;
            changed = true;
        }
        if (changed) {
            revision++;
        }
    }

    /** Change a chaque liste recue et a chaque mise a jour de case qui change quelque chose : l'ecran refait ses rangees quand ce nombre n'est plus celui qu'il a vu. */
    public int revision() {
        return revision;
    }

    /** Vrai des qu'une liste de porteurs est arrivee, meme vide : avant, l'ecran n'a rien a dire (pas meme « aucun porteur »). */
    public boolean listReceived() {
        return revision > 0;
    }

    /** Vrai si le serveur a coupe la derniere liste (trop de porteurs, ou trop d'octets) : des porteurs du reseau n'y sont pas. */
    public boolean truncated() {
        return truncated;
    }

    public int holderCount() {
        return holders.size();
    }

    // -- ce qu'on en montre ----------------------------------------------------------------------------------------------------------

    /**
     * Les rangees a montrer. On filtre, on cherche, on groupe, puis on trie :
     * <ol>
     * <li>{@link Filter#VISIBLE} : les porteurs visibles ; {@link Filter#NOT_FULL} : les visibles qui ont une case vide, plus les epingles ;
     * {@link Filter#ALL} : tous ;</li>
     * <li>la recherche (en minuscules, sans les espaces en bord) doit etre dans le nom du groupe ou dans le nom d'une sortie d'un motif du
     * porteur ; une recherche vide garde tout ;</li>
     * <li>les porteurs d'un meme groupe ({@link PatternAccessGroup#sameAs}) vont ensemble, dans leur ordre d'arrivee ;</li>
     * <li>les groupes sont tries par nom (sans la casse), puis par ordre d'arrivee ; chacun donne un {@link Header}, puis ses
     * {@link HolderRow}.</li>
     * </ol>
     */
    public List<Row> rows(String search, Filter filter) {
        return build(search, filter, pinned);
    }

    /**
     * Epingle les porteurs que montrent {@code search} et {@code filter} maintenant : ils restent montres en {@link Filter#NOT_FULL} meme
     * quand ils se remplissent, comme les porteurs epingles d'AE2, pour qu'un motif qu'on vient de ranger ne fasse pas sauter la rangee sous
     * le curseur. Les epingles d'avant sont d'abord vides, et les rangees calculees sans eux. L'ecran l'appelle a chaque changement du
     * filtre ou de la recherche, et quand la premiere liste arrive.
     */
    public void pin(String search, Filter filter) {
        pinned.clear();
        for (Row row : build(search, filter, Set.of())) {
            if (row instanceof HolderRow holder) {
                pinned.add(holder.holderId());
            }
        }
    }

    /** Un groupe affiche : ses porteurs dans l'ordre d'arrivee. */
    private record Group(PatternAccessGroup key, List<Entry> members) {}

    private List<Row> build(String search, Filter filter, Set<Integer> pins) {
        String needle = search.strip().toLowerCase(Locale.ROOT);
        List<Group> groups = new ArrayList<>();
        for (Entry entry : holders.values()) {
            boolean passes = switch (filter) {
                case VISIBLE -> entry.visible;
                case NOT_FULL -> entry.visible && entry.hasEmptySlot() || pins.contains(entry.id);
                case ALL -> true;
            };
            if (!passes || !needle.isEmpty() && !entry.matches(needle)) {
                continue;
            }
            PatternAccessGroup key = entry.group();
            Group group = groups.stream().filter(g -> g.key().sameAs(key)).findFirst().orElse(null);
            if (group == null) {
                group = new Group(key, new ArrayList<>());
                groups.add(group);
            }
            group.members().add(entry);
        }
        // List.sort est stable : a nom egal, l'ordre d'arrivee des groupes
        groups.sort(Comparator.comparing((Group g) -> g.key().name().getString().toLowerCase(Locale.ROOT)));
        List<Row> rows = new ArrayList<>();
        for (Group group : groups) {
            rows.add(new Header(group.key().icon(), group.key().name(), group.members().size()));
            for (Entry member : group.members()) {
                rows.add(new HolderRow(member.id));
            }
        }
        return rows;
    }

    /** Les neuf cases du porteur (une pile vide pour une case vide), ou aucune s'il est inconnu. La liste suit les mises a jour. */
    public List<ItemStack> slots(int holderId) {
        Entry entry = holders.get(holderId);
        return entry == null ? List.of() : entry.slotList;
    }

    /**
     * Si le motif de cette case se lit, comme {@link #readable(ItemStack, Level)}, mais jugee une seule fois par contenu de case : une
     * recherche de recette par case et par image serait trop chere. Une case vide, ou inconnue, ne se lit pas.
     */
    public boolean readable(int holderId, int slot, @Nullable Level level) {
        Entry entry = holders.get(holderId);
        if (entry == null || slot < 0 || slot >= SLOTS) {
            return false;
        }
        if (entry.readable[slot] == null) {
            entry.readable[slot] = readable(entry.slots[slot], level);
        }
        return entry.readable[slot];
    }

    /**
     * Un motif se lit : l'objet porte un motif ({@link Pattern#of}), un motif de traitement est valide ({@link ProcessingPattern#isValid}), et
     * un motif d'etabli a encore sa recette ({@link CraftingPattern#matches}). Sans monde pour chercher la recette ({@code null}), un motif d'etabli
     * est lu comme tel.
     */
    public static boolean readable(ItemStack stack, @Nullable Level level) {
        Optional<Pattern> pattern = Pattern.of(stack);
        if (pattern.isEmpty()) {
            return false;
        }
        return switch (pattern.get()) {
            case ProcessingPattern processing -> processing.isValid();
            case CraftingPattern crafting -> level == null || crafting.matches(level);
        };
    }
}

package fr.piko.storage;

import fr.piko.recipe.EngineeringRecipe;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Ce que l'encodeur retient d'une recette que JEI lui donne : la grille 3x3 d'un etabli, ou des entrees et des sorties condensees
 * par cle. Aucune dependance a JEI : la logique se teste sans lui, et le mod tourne sans lui. Le choix d'une alternative suit une
 * {@link Preference} que l'appelant fournit (fabricable par le reseau, puis en stock dans le reseau, puis dans l'inventaire du joueur, puis la
 * premiere), comme « accepte » : ce que le motif peut garder ({@link PatternStacks}). Une alternative refusee est sautee, comme celles que la
 * grille du terminal sans fil refuse ({@link TerminalTransfer#acceptedBy}) ; une case dont tout est refuse bloque la recette ({@link #refused}),
 * et JEI le dit au lieu de graver un motif auquel il manquerait quelque chose.
 */
public final class EncoderFill {
    private static final int GRID = 3;

    private EncoderFill() {}

    /**
     * L'ordre du choix d'une alternative : d'abord ce que le reseau sait deja fabriquer, puis ce qu'il a en stock, puis ce que le
     * joueur a dans son inventaire, puis la premiere de la liste. A rang egal, l'ordre de la recette departage. Sans reseau, les deux premiers
     * predicats sont toujours faux : c'est l'ordre d'avant, l'inventaire puis la premiere ({@link #inventory}).
     */
    public record Preference(Predicate<CraftKey> craftable, Predicate<CraftKey> inNetwork, Predicate<CraftKey> inInventory) {
        public static final int CRAFTABLE = 0, IN_NETWORK = 1, IN_INVENTORY = 2, OTHER = 3;
        /** Aucune preference : la premiere alternative acceptee. */
        public static final Preference NONE = new Preference(key -> false, key -> false, key -> false);

        /** Sans reseau : un objet que le joueur a ({@code inStock}) passe devant, puis la premiere alternative. Un liquide n'est jamais en stock. */
        public static Preference inventory(Predicate<ItemStack> inStock) {
            return new Preference(key -> false, key -> false, key -> key instanceof CraftKey.ItemKey item && inStock.test(item.stack().stack()));
        }

        /** Le rang de cette cle : {@link #CRAFTABLE}, {@link #IN_NETWORK}, {@link #IN_INVENTORY} ou {@link #OTHER}. Le plus petit gagne. */
        public int rank(CraftKey key) {
            if (craftable.test(key)) {
                return CRAFTABLE;
            }
            if (inNetwork.test(key)) {
                return IN_NETWORK;
            }
            return inInventory.test(key) ? IN_INVENTORY : OTHER;
        }

        public int rank(ItemStack stack) {
            return rank(CraftKey.of(stack));
        }
    }

    /**
     * Les 9 cases de la grille d'une recette. Une recette avec forme (etabli ou etabli d'ingenieur) est posee en haut a gauche, une
     * recette sans forme dans l'ordre de ses ingredients. Chaque ingredient donne sa premiere alternative en stock, sinon sa
     * premiere. {@code null} s'il n'y a aucun ingredient ou s'ils ne tiennent pas dans 3x3 : la recette n'a pas de grille.
     */
    @Nullable
    public static List<ItemStack> craftingGrid(Recipe<?> recipe, Predicate<ItemStack> inStock) {
        return craftingGrid(recipe, inStock, stack -> true);
    }

    /**
     * Comme {@link #craftingGrid(Recipe, Predicate)}, sans jamais poser une pile que {@code accepted} refuse : l'alternative en stock, sinon la
     * premiere, se cherche parmi les acceptees. {@code null} aussi quand un ingredient n'a que des alternatives refusees ({@link #refused}).
     */
    @Nullable
    public static List<ItemStack> craftingGrid(Recipe<?> recipe, Predicate<ItemStack> inStock, Predicate<ItemStack> accepted) {
        return craftingGrid(recipe, Preference.inventory(inStock), accepted);
    }

    /**
     * Comme {@link #craftingGrid(Recipe, Predicate, Predicate)}, chaque ingredient donnant son alternative acceptee la mieux placee selon
     * {@code preference} (fabricable par le reseau, en stock au reseau, dans l'inventaire, puis la premiere).
     */
    @Nullable
    public static List<ItemStack> craftingGrid(Recipe<?> recipe, Preference preference, Predicate<ItemStack> accepted) {
        List<List<ItemStack>> cells = craftingCells(recipe);
        if (cells == null) {
            return null;
        }
        List<ItemStack> grid = new ArrayList<>(cells.size());
        for (List<ItemStack> cell : cells) {
            if (cell.isEmpty()) {
                grid.add(ItemStack.EMPTY);
                continue;
            }
            ItemStack chosen = best(cell, preference, accepted);
            if (chosen.isEmpty()) {
                // un ingredient dont toutes les alternatives sont refusees : la recette ne peut pas etre posee
                return null;
            }
            grid.add(chosen);
        }
        return List.copyOf(grid);
    }

    /**
     * Les 9 cases de la grille d'une recette, chacune avec toutes les alternatives de son ingredient (a 1 exemplaire, dans l'ordre de
     * l'ingredient ; une liste vide pour une case sans ingredient). Meme placement que {@link #craftingGrid(Recipe, Predicate)}. {@code null}
     * s'il n'y a aucun ingredient, s'ils ne tiennent pas dans 3x3, ou si un ingredient n'a aucun objet (un tag vide).
     */
    @Nullable
    public static List<List<ItemStack>> craftingCells(Recipe<?> recipe) {
        int width = 0;
        if (recipe instanceof ShapedRecipe shaped) {
            width = shaped.getWidth();
            if (shaped.getHeight() > GRID) {
                return null;
            }
        } else if (recipe instanceof EngineeringRecipe engineering) {
            width = engineering.pattern().width();
            if (engineering.pattern().height() > GRID) {
                return null;
            }
        }
        if (width > GRID) {
            return null;
        }
        List<List<ItemStack>> cells = new ArrayList<>(Collections.nCopies(GRID * GRID, List.of()));
        int placed = 0;
        int index = 0;
        for (Ingredient ingredient : recipe.getIngredients()) {
            // une recette avec forme garde ses cases vides (la position compte) ; sans forme, on tasse
            int cell = width > 0 ? (index / width) * GRID + index % width : placed;
            index++;
            if (ingredient.isEmpty()) {
                continue;
            }
            if (cell >= cells.size()) {
                return null;
            }
            List<ItemStack> options = new ArrayList<>();
            for (ItemStack option : ingredient.getItems()) {
                if (!option.isEmpty()) {
                    options.add(option.copyWithCount(1));
                }
            }
            if (options.isEmpty()) {
                // un ingredient qu'aucun objet ne satisfait (un tag vide) : la recette ne peut pas etre posee
                return null;
            }
            cells.set(cell, List.copyOf(options));
            placed++;
        }
        return placed == 0 ? null : List.copyOf(cells);
    }

    // l'alternative acceptee de meilleur rang (la premiere a egalite), a 1 exemplaire ; vide si aucune n'est acceptee
    private static ItemStack best(List<ItemStack> options, Preference preference, Predicate<ItemStack> accepted) {
        ItemStack chosen = ItemStack.EMPTY;
        int rank = Integer.MAX_VALUE;
        for (ItemStack option : options) {
            if (option.isEmpty() || !accepted.test(option)) {
                continue;
            }
            int r = preference.rank(option);
            if (r < rank) {
                chosen = option;
                rank = r;
                if (r == Preference.CRAFTABLE) {
                    break;
                }
            }
        }
        return chosen.isEmpty() ? ItemStack.EMPTY : chosen.copyWithCount(1);
    }

    /**
     * Le choix du serveur pour une case de l'etabli ({@code PatternEncoderFillPayload}) : l'alternative acceptee la mieux placee selon
     * {@code preference}. Si aucune n'est acceptee, la premiere non vide : le menu la refusera et le dira au joueur, comme une pile envoyee
     * seule. Vide si la case n'a rien.
     */
    public static ItemStack pick(List<ItemStack> alternatives, Preference preference, Predicate<ItemStack> accepted) {
        ItemStack chosen = best(alternatives, preference, accepted);
        if (!chosen.isEmpty()) {
            return chosen;
        }
        for (ItemStack alternative : alternatives) {
            if (!alternative.isEmpty()) {
                return alternative.copyWithCount(1);
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Les alternatives d'une case de l'etabli telles que le client les envoie au serveur : les vides et les refusees ecartees, chacune a 1
     * exemplaire, rangees par {@code preference} (l'ordre de la recette a rang egal), au plus {@code max}. Une etiquette large (buches, planches)
     * garde ainsi ce que le reseau fabrique et ce que le joueur a, comme {@link TerminalTransfer#trim} le fait pour le terminal.
     */
    public static List<ItemStack> ranked(List<ItemStack> alternatives, Preference preference, Predicate<ItemStack> accepted, int max) {
        List<ItemStack> kept = new ArrayList<>();
        for (ItemStack alternative : alternatives) {
            if (!alternative.isEmpty() && accepted.test(alternative)) {
                kept.add(alternative.copyWithCount(1));
            }
        }
        // le tri de Java est stable : l'ordre de la recette reste a rang egal
        kept.sort(Comparator.comparingInt(stack -> preference.rank(stack)));
        return List.copyOf(kept.subList(0, Math.min(Math.max(0, max), kept.size())));
    }

    /** Vrai si un ingredient de la recette n'a que des alternatives que {@code accepted} refuse : la grille ne pourrait pas le recevoir. */
    public static boolean refused(Recipe<?> recipe, Predicate<ItemStack> accepted) {
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (TerminalTransfer.blocked(Arrays.asList(ingredient.getItems()), accepted)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Vrai si une case d'entree n'a, parmi ses objets, que des piles que {@code accepted} refuse, et pas un liquide pour la remplir (les liquides
     * d'une recette de JEI sont des liquides du registre, sans contenu : ce predicat ne parle que d'objets ; le serveur controle aussi les
     * liquides qu'on lui envoie). Une case sans rien de lisible n'est pas une case refusee : elle ne donne rien, c'est tout.
     */
    public static boolean refused(List<List<Object>> slots, Predicate<ItemStack> accepted) {
        for (List<Object> slot : slots) {
            boolean refusedItem = false;
            boolean readable = false;
            for (Object alternative : slot) {
                if (alternative instanceof ItemStack stack && !stack.isEmpty()) {
                    boolean ok = accepted.test(stack);
                    refusedItem |= !ok;
                    readable |= ok;
                } else if (entryOf(alternative) != null) {
                    readable = true;
                }
            }
            if (refusedItem && !readable) {
                return true;
            }
        }
        return false;
    }

    /**
     * Les cases d'une recette (chacune avec ses alternatives : des {@link ItemStack}, des {@link FluidStack} ou, pour un produit chimique,
     * une {@link CraftingMemory.Contents.Entry} de cle chimique ; tout autre type est ignore) condensees en entrees : une case prend sa premiere
     * alternative en stock, sinon sa premiere ; les cles identiques s'additionnent, en saturant. Une case sans rien de lisible ne donne rien. {@code null} au-dela de {@code max} cles.
     */
    @Nullable
    public static List<CraftingMemory.Contents.Entry> condense(List<List<Object>> slots, Predicate<ItemStack> inStock, int max) {
        return condense(slots, inStock, max, stack -> true);
    }

    /** Comme {@link #condense(List, Predicate, int)}, mais un objet que {@code accepted} refuse n'est jamais une alternative. */
    @Nullable
    public static List<CraftingMemory.Contents.Entry> condense(List<List<Object>> slots, Predicate<ItemStack> inStock, int max, Predicate<ItemStack> accepted) {
        return condense(slots, Preference.inventory(inStock), max, accepted);
    }

    /**
     * Comme {@link #condense(List, Predicate, int, Predicate)}, chaque case prenant son alternative la mieux placee selon {@code preference}
     * (fabricable par le reseau, en stock au reseau, dans l'inventaire, puis la premiere lisible).
     */
    @Nullable
    public static List<CraftingMemory.Contents.Entry> condense(List<List<Object>> slots, Preference preference, int max, Predicate<ItemStack> accepted) {
        Map<CraftKey, Long> merged = new LinkedHashMap<>();
        for (List<Object> slot : slots) {
            CraftingMemory.Contents.Entry chosen = choose(readable(slot, accepted), preference);
            if (chosen == null) {
                continue;
            }
            merged.merge(chosen.key(), chosen.amount(), EncoderFill::plus);
            if (merged.size() > max) {
                return null;
            }
        }
        return entries(merged);
    }

    /**
     * Les alternatives d'une case de traitement telles que le client les envoie au serveur : ses variantes lisibles (objets, liquides,
     * produits chimiques deja lus), les objets refuses ecartes, rangees par {@code preference} (l'ordre de la recette a rang egal), au plus
     * {@code max}.
     */
    public static List<CraftingMemory.Contents.Entry> rankedEntries(List<Object> slot, Preference preference, Predicate<ItemStack> accepted, int max) {
        List<CraftingMemory.Contents.Entry> kept = new ArrayList<>(readable(slot, accepted));
        kept.sort(Comparator.comparingInt(entry -> preference.rank(entry.key())));
        return List.copyOf(kept.subList(0, Math.min(Math.max(0, max), kept.size())));
    }

    /**
     * Les cases de traitement envoyees au serveur, regroupees : deux cases qui ont les memes cles dans le meme ordre n'en font qu'une, dont
     * chaque alternative additionne ses quantites (en saturant). Le serveur choisit pareil pour l'une et pour l'autre (le choix ne depend que
     * des cles), le motif est donc le meme ; une recette a 30 cases de pierre tient ainsi dans un paquet borne. Les cases vides disparaissent.
     */
    public static List<List<CraftingMemory.Contents.Entry>> grouped(List<List<CraftingMemory.Contents.Entry>> cases) {
        Map<List<CraftKey>, long[]> amounts = new LinkedHashMap<>();
        Map<List<CraftKey>, List<CraftingMemory.Contents.Entry>> firsts = new LinkedHashMap<>();
        for (List<CraftingMemory.Contents.Entry> alternatives : cases) {
            if (alternatives.isEmpty()) {
                continue;
            }
            List<CraftKey> keys = alternatives.stream().map(CraftingMemory.Contents.Entry::key).toList();
            long[] sums = amounts.get(keys);
            if (sums == null) {
                amounts.put(keys, alternatives.stream().mapToLong(CraftingMemory.Contents.Entry::amount).toArray());
                firsts.put(keys, alternatives);
                continue;
            }
            for (int i = 0; i < sums.length; i++) {
                sums[i] = plus(sums[i], alternatives.get(i).amount());
            }
        }
        List<List<CraftingMemory.Contents.Entry>> out = new ArrayList<>(amounts.size());
        amounts.forEach((keys, sums) -> {
            List<CraftingMemory.Contents.Entry> group = new ArrayList<>(sums.length);
            for (int i = 0; i < sums.length; i++) {
                group.add(new CraftingMemory.Contents.Entry(keys.get(i), sums[i]));
            }
            out.add(List.copyOf(group));
        });
        return List.copyOf(out);
    }

    /**
     * Le choix du serveur pour les entrees du traitement ({@code PatternEncoderFillPayload}) : chaque case prend son alternative acceptee
     * ({@code accepted}) la mieux placee selon {@code preference} ; si aucune n'est acceptee, sa premiere, que le menu refusera en le disant.
     * Les cles vides (air, liquide vide) ne sont jamais choisies. Les cles identiques s'additionnent, en saturant, dans l'ordre des cases ; le
     * menu refuse, en le disant, un choix qui depasse 9 entrees.
     */
    public static List<CraftingMemory.Contents.Entry> condenseChoices(List<List<CraftingMemory.Contents.Entry>> cases, Preference preference,
                                                                      Predicate<CraftKey> accepted) {
        Map<CraftKey, Long> merged = new LinkedHashMap<>();
        for (List<CraftingMemory.Contents.Entry> alternatives : cases) {
            List<CraftingMemory.Contents.Entry> usable = alternatives.stream()
                    .filter(entry -> entry != null && entry.key() != null && !ProcessingPattern.isEmpty(entry.key())).toList();
            CraftingMemory.Contents.Entry chosen = choose(usable.stream().filter(entry -> accepted.test(entry.key())).toList(), preference);
            if (chosen == null && !usable.isEmpty()) {
                chosen = usable.getFirst();
            }
            if (chosen != null) {
                merged.merge(chosen.key(), chosen.amount(), EncoderFill::plus);
            }
        }
        return entries(merged);
    }

    private static long plus(long a, long b) {
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }

    private static List<CraftingMemory.Contents.Entry> entries(Map<CraftKey, Long> merged) {
        List<CraftingMemory.Contents.Entry> out = new ArrayList<>(merged.size());
        merged.forEach((key, amount) -> out.add(new CraftingMemory.Contents.Entry(key, amount)));
        return List.copyOf(out);
    }

    /**
     * Les cases de sortie d'une recette condensees en sorties. Une sortie n'a pas de choix : sa premiere alternative lisible, jamais celle que
     * le joueur a. Quand deux cases ont la meme cle, la premiere est gardee et l'autre ignoree, sans addition : JEI montre une sortie « a
     * chance » comme une case de plus (« Farine + 25 % farine »), qui ne doit pas devenir deux farines. {@code null} au-dela de
     * {@code max} cles distinctes.
     */
    @Nullable
    public static List<CraftingMemory.Contents.Entry> condenseOutputs(List<List<Object>> slots, int max) {
        return condenseOutputs(slots, max, stack -> true);
    }

    /**
     * Comme {@link #condenseOutputs(List, int)}, mais une sortie est la premiere variante lisible de sa case, et si {@code accepted} la refuse elle
     * ne se grave pas : la variante suivante ne la remplace jamais ({@link #refusedOutputs} le dit, et le « + » bloque alors la recette).
     */
    @Nullable
    public static List<CraftingMemory.Contents.Entry> condenseOutputs(List<List<Object>> slots, int max, Predicate<ItemStack> accepted) {
        Map<CraftKey, Long> first = new LinkedHashMap<>();
        for (List<Object> slot : slots) {
            CraftingMemory.Contents.Entry chosen = firstReadable(slot);
            if (chosen == null || chosen.key() instanceof CraftKey.ItemKey item && !accepted.test(item.stack().stack()) || first.containsKey(chosen.key())) {
                continue;
            }
            first.put(chosen.key(), chosen.amount());
            if (first.size() > max) {
                return null;
            }
        }
        List<CraftingMemory.Contents.Entry> out = new ArrayList<>(first.size());
        first.forEach((key, amount) -> out.add(new CraftingMemory.Contents.Entry(key, amount)));
        return List.copyOf(out);
    }

    /**
     * Vrai si la sortie d'une case, sa premiere variante lisible, est un objet que {@code accepted} refuse : elle ne se grave pas, et la case
     * bloque la recette. Une sortie n'a pas de repli : la variante suivante, meme acceptee, n'est pas la sortie de la recette. Une case sans rien
     * de lisible, ou dont la premiere variante est un liquide, ne bloque pas.
     */
    public static boolean refusedOutputs(List<List<Object>> slots, Predicate<ItemStack> accepted) {
        for (List<Object> slot : slots) {
            CraftingMemory.Contents.Entry output = firstReadable(slot);
            if (output != null && output.key() instanceof CraftKey.ItemKey item && !accepted.test(item.stack().stack())) {
                return true;
            }
        }
        return false;
    }

    // la premiere variante lisible d'une case (objet ou liquide non vide), ou null
    @Nullable
    private static CraftingMemory.Contents.Entry firstReadable(List<Object> slot) {
        for (Object alternative : slot) {
            CraftingMemory.Contents.Entry entry = entryOf(alternative);
            if (entry != null) {
                return entry;
            }
        }
        return null;
    }

    // les variantes lisibles d'une case, dans son ordre, sans les objets que accepted refuse
    private static List<CraftingMemory.Contents.Entry> readable(List<Object> slot, Predicate<ItemStack> accepted) {
        List<CraftingMemory.Contents.Entry> out = new ArrayList<>(slot.size());
        for (Object alternative : slot) {
            CraftingMemory.Contents.Entry entry = alternative instanceof ItemStack stack && !accepted.test(stack) ? null : entryOf(alternative);
            if (entry != null) {
                out.add(entry);
            }
        }
        return out;
    }

    // l'alternative de meilleur rang, la premiere a egalite ; null s'il n'y en a pas. Avec Preference.inventory, c'est l'ordre d'avant : la
    // premiere en stock (un liquide n'est jamais « en stock », le predicat parle d'objets), sinon la premiere
    @Nullable
    private static CraftingMemory.Contents.Entry choose(List<CraftingMemory.Contents.Entry> alternatives, Preference preference) {
        CraftingMemory.Contents.Entry chosen = null;
        int rank = Integer.MAX_VALUE;
        for (CraftingMemory.Contents.Entry entry : alternatives) {
            int r = preference.rank(entry.key());
            if (r < rank) {
                chosen = entry;
                rank = r;
                if (r == Preference.CRAFTABLE) {
                    break;
                }
            }
        }
        return chosen;
    }

    // un objet, un liquide, ou une ressource deja lue (un produit chimique, que l'afficheur de recettes a traduit en cle)
    @Nullable
    private static CraftingMemory.Contents.Entry entryOf(@Nullable Object alternative) {
        if (alternative instanceof CraftingMemory.Contents.Entry entry && entry.key() instanceof CraftKey.ChemicalKey && entry.amount() > 0) {
            return entry;
        }
        if (alternative instanceof ItemStack stack && !stack.isEmpty()) {
            return new CraftingMemory.Contents.Entry(CraftKey.of(stack), stack.getCount());
        }
        if (alternative instanceof FluidStack fluid && !fluid.isEmpty()) {
            return new CraftingMemory.Contents.Entry(CraftKey.of(fluid), fluid.getAmount());
        }
        return null;
    }

    /** Cette ressource ramenee dans [1, maximum de sa cle] ; {@code null} si sa cle est vide (air, liquide vide). */
    @Nullable
    public static CraftingMemory.Contents.Entry clamp(@Nullable CraftingMemory.Contents.Entry entry) {
        if (entry == null || entry.key() == null || ProcessingPattern.isEmpty(entry.key())) {
            return null;
        }
        return new CraftingMemory.Contents.Entry(entry.key(), Math.max(1, Math.min(entry.amount(), ProcessingPattern.maxAmount(entry.key()))));
    }
}

package fr.piko.storage;

import static fr.piko.storage.craft.CraftFixtures.e;
import static fr.piko.storage.craft.CraftFixtures.proc;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.network.PatternAccessHoldersPayload;
import fr.piko.network.PatternAccessHoldersPayload.Holder;
import fr.piko.network.PatternAccessSlotsPayload;
import fr.piko.network.PatternAccessSlotsPayload.SlotUpdate;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.PatternAccessView.Filter;
import fr.piko.storage.PatternAccessView.Header;
import fr.piko.storage.PatternAccessView.HolderRow;
import fr.piko.storage.PatternAccessView.Row;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

/**
 * Ce que le client du terminal d'acces montre des porteurs : groupes, tri, recherche, filtre et porteurs epingles. Les noms sont des
 * {@code Component.literal} : la langue n'est pas chargee en JUnit.
 */
class PatternAccessViewTest {
    /** Un motif de traitement qui fait {@code output} depuis une planche. */
    private static ItemStack pattern(Item output) {
        ItemStack stack = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        stack.set(PikoDataComponents.PROCESSING_PATTERN.get(), proc(List.of(e(Items.OAK_PLANKS, 1)), List.of(e(output, 1))));
        return stack;
    }

    private static List<ItemStack> nine(ItemStack... stacks) {
        List<ItemStack> slots = new ArrayList<>();
        for (int i = 0; i < PatternAccessMenu.SLOTS_PER_HOLDER; i++) {
            slots.add(i < stacks.length ? stacks[i] : ItemStack.EMPTY);
        }
        return slots;
    }

    private static Holder holder(int id, Item icon, String group, boolean visible, ItemStack... stacks) {
        return new Holder(id, new ItemStack(icon), Component.literal(group), visible, nine(stacks));
    }

    private static PatternAccessView view(Holder... holders) {
        PatternAccessView view = new PatternAccessView();
        view.apply(new PatternAccessHoldersPayload(1, List.of(holders), false));
        return view;
    }

    /** Les rangees en une ligne chacune : « H:nom:n » pour un en-tete, « R:id » pour un porteur. */
    private static List<String> lines(List<Row> rows) {
        List<String> out = new ArrayList<>();
        for (Row row : rows) {
            switch (row) {
                case Header header -> out.add("H:" + header.name().getString() + ":" + header.count());
                case HolderRow entry -> out.add("R:" + entry.holderId());
            }
        }
        return out;
    }

    private static List<Integer> ids(List<Row> rows) {
        return rows.stream().filter(HolderRow.class::isInstance).map(row -> ((HolderRow) row).holderId()).toList();
    }

    private static void fill(PatternAccessView view, int holderId, int slot, ItemStack stack) {
        view.apply(new PatternAccessSlotsPayload(1, List.of(new SlotUpdate(holderId, slot, stack))));
    }

    @Test
    void groupsSortedByNameWithCount() {
        // dans l'ordre d'arrivee : « broyeur » x2, « Assembleur », « coffre », « Zinc » ; le tri ignore la casse (« Zinc » passe apres « coffre »)
        PatternAccessView view = view(holder(0, Items.FURNACE, "broyeur", true), holder(1, Items.FURNACE, "broyeur", true),
                holder(2, Items.CRAFTING_TABLE, "Assembleur", true), holder(3, Items.CHEST, "coffre", true), holder(4, Items.ANVIL, "Zinc", true));
        assertEquals(List.of("H:Assembleur:1", "R:2", "H:broyeur:2", "R:0", "R:1", "H:coffre:1", "R:3", "H:Zinc:1", "R:4"),
                lines(view.rows("", Filter.VISIBLE)));
        // l'en-tete porte l'icone du groupe
        assertTrue(((Header) view.rows("", Filter.VISIBLE).getFirst()).icon().is(Items.CRAFTING_TABLE));
    }

    @Test
    void sameNameWithAnotherIconIsAnotherGroup() {
        PatternAccessView view = view(holder(0, Items.FURNACE, "machine", true), holder(1, Items.CHEST, "machine", true),
                holder(2, Items.FURNACE, "machine", true));
        // meme nom : les groupes gardent leur ordre d'arrivee, le premier garde ses deux porteurs
        assertEquals(List.of("H:machine:2", "R:0", "R:2", "H:machine:1", "R:1"), lines(view.rows("", Filter.VISIBLE)));
    }

    @Test
    void searchMatchesGroupOrOutputs() {
        PatternAccessView view = view(holder(0, Items.FURNACE, "broyeur", true, pattern(Items.IRON_INGOT)),
                holder(1, Items.FURNACE, "broyeur", true), holder(2, Items.CHEST, "coffre", true, pattern(Items.STICK)));
        assertEquals(List.of("H:broyeur:2", "R:0", "R:1"), lines(view.rows("broy", Filter.VISIBLE)), "le nom du groupe");
        assertEquals(List.of("H:broyeur:2", "R:0", "R:1"), lines(view.rows("  BROY ", Filter.VISIBLE)), "sans casse ni espaces en bord");
        // en JUnit, le nom d'une sortie est sa cle de traduction (item.minecraft.stick) : « stick » y est, avec ou sans langue
        assertEquals(List.of("H:coffre:1", "R:2"), lines(view.rows("stick", Filter.VISIBLE)), "la sortie d'un motif du porteur");
        assertEquals(List.of(), lines(view.rows("zzz", Filter.VISIBLE)));
        assertEquals(5, lines(view.rows("", Filter.VISIBLE)).size(), "une recherche vide montre tout : deux en-tetes et trois porteurs");
    }

    @Test
    void notFullKeepsPinnedHolders() {
        ItemStack[] full = new ItemStack[PatternAccessMenu.SLOTS_PER_HOLDER];
        for (int i = 0; i < full.length; i++) {
            full[i] = pattern(Items.STICK);
        }
        // A est plein, B a une case vide
        Holder a = holder(0, Items.FURNACE, "A", true, full);
        Holder b = holder(1, Items.FURNACE, "B", true, full[0], full[1], full[2], full[3], full[4], full[5], full[6], full[7]);
        PatternAccessView view = view(a, b);
        assertEquals(List.of("H:A:1", "R:0", "H:B:1", "R:1"), lines(view.rows("", Filter.VISIBLE)));
        assertEquals(List.of(1), ids(view.rows("", Filter.NOT_FULL)), "pas pleins : B seul");
        view.pin("", Filter.NOT_FULL);
        fill(view, 1, 8, full[8]); // B se remplit
        assertEquals(List.of(1), ids(view.rows("", Filter.NOT_FULL)), "B est plein mais epingle : il reste la");
        // un nouveau changement de filtre ou de recherche epingle de nouveau : les epingles sont videes d'abord, B (plein) disparait
        view.pin("", Filter.NOT_FULL);
        assertEquals(List.of(), ids(view.rows("", Filter.NOT_FULL)), "B plein, plus epingle : il disparait");
    }

    @Test
    void pinnedHolderIsDroppedWhenTheListNoLongerHasIt() {
        PatternAccessView view = view(holder(0, Items.FURNACE, "A", true), holder(1, Items.FURNACE, "B", true));
        view.pin("", Filter.NOT_FULL);
        view.apply(new PatternAccessHoldersPayload(1, List.of(holder(0, Items.FURNACE, "A", true)), false));
        assertEquals(List.of(0), ids(view.rows("", Filter.NOT_FULL)));
    }

    @Test
    void hiddenHoldersOnlyInAll() {
        PatternAccessView view = view(holder(0, Items.FURNACE, "A", true), holder(1, Items.CHEST, "B", false));
        assertEquals(List.of(0), ids(view.rows("", Filter.VISIBLE)));
        assertEquals(List.of(0), ids(view.rows("", Filter.NOT_FULL)), "un porteur cache n'est pas dans « Pas pleins » non plus");
        assertEquals(List.of(0, 1), ids(view.rows("", Filter.ALL)));
    }

    @Test
    void filterCyclesVisibleNotFullAll() {
        assertEquals(Filter.NOT_FULL, Filter.VISIBLE.next());
        assertEquals(Filter.ALL, Filter.NOT_FULL.next());
        assertEquals(Filter.VISIBLE, Filter.ALL.next());
    }

    @Test
    void unknownUpdatesAreIgnored() {
        PatternAccessView view = view(holder(0, Items.FURNACE, "A", true));
        int before = view.revision();
        fill(view, 99, 0, pattern(Items.STICK)); // un porteur inconnu
        fill(view, 0, 12, pattern(Items.STICK)); // une case qui n'existe pas
        fill(view, 0, -1, pattern(Items.STICK));
        assertEquals(before, view.revision(), "rien n'a change");
        assertTrue(view.slots(0).stream().allMatch(ItemStack::isEmpty));
        assertEquals(List.of(), view.slots(99), "un porteur inconnu n'a pas de cases");
        fill(view, 0, 3, pattern(Items.STICK));
        assertFalse(view.slots(0).get(3).isEmpty());
        assertTrue(view.revision() > before);
    }

    @Test
    void truncatedFlagFollowsTheLastList() {
        PatternAccessView view = new PatternAccessView();
        assertFalse(view.truncated());
        view.apply(new PatternAccessHoldersPayload(1, List.of(holder(0, Items.FURNACE, "A", true)), true));
        assertTrue(view.truncated());
        view.apply(new PatternAccessHoldersPayload(1, List.of(holder(0, Items.FURNACE, "A", true)), false));
        assertFalse(view.truncated());
    }

    @Test
    void readableTellsPatternsFromOtherThings() {
        assertTrue(PatternAccessView.readable(pattern(Items.STICK), null), "un motif de traitement valide");
        assertFalse(PatternAccessView.readable(new ItemStack(PikoItems.PROCESSING_PATTERN.get()), null), "un objet motif sans composant");
        assertFalse(PatternAccessView.readable(new ItemStack(Items.STONE), null), "ce n'est pas un motif");
        assertFalse(PatternAccessView.readable(ItemStack.EMPTY, null), "une case vide n'est pas un motif");
        ItemStack hollow = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        hollow.set(PikoDataComponents.PROCESSING_PATTERN.get(), proc(List.of(e(Items.OAK_PLANKS, 1)), List.of()));
        assertFalse(PatternAccessView.readable(hollow, null), "un motif de traitement sans sortie n'est pas valide");
    }

    @Test
    void readabilityIsJudgedPerSlotAndFollowsUpdates() {
        PatternAccessView view = view(holder(0, Items.FURNACE, "A", true, pattern(Items.STICK)));
        assertTrue(view.readable(0, 0, null), "la case 0 porte un motif valide");
        assertFalse(view.readable(0, 1, null), "une case vide ne se lit pas");
        assertFalse(view.readable(7, 0, null), "un porteur inconnu non plus");
        assertFalse(view.readable(0, 9, null), "ni une case hors des neuf");
        ItemStack hollow = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        hollow.set(PikoDataComponents.PROCESSING_PATTERN.get(), proc(List.of(e(Items.OAK_PLANKS, 1)), List.of()));
        fill(view, 0, 0, hollow);
        assertFalse(view.readable(0, 0, null), "la case remplacee par un motif sans sortie n'est plus lisible");
    }

    /** Avant la premiere liste, l'ecran n'a rien a dire (pas meme « aucun porteur ») ; une liste vide, elle, est une reponse. */
    @Test
    void theListIsReceivedOnceAListHasArrivedEvenAnEmptyOne() {
        PatternAccessView view = new PatternAccessView();
        assertFalse(view.listReceived(), "rien n'est arrive");
        fill(view, 0, 0, pattern(Items.STICK));
        assertFalse(view.listReceived(), "une mise a jour de case ne vaut pas liste");
        view.apply(new PatternAccessHoldersPayload(1, List.of(), false));
        assertTrue(view.listReceived(), "une liste vide est une reponse : « aucun porteur » peut se dire");
    }
}

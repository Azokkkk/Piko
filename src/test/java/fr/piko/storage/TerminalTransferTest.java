package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.storage.StackKey;
import fr.piko.storage.TerminalTransfer.Analysis;
import fr.piko.storage.TerminalTransfer.CraftRequest;
import fr.piko.storage.TerminalTransfer.Need;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/**
 * Le choix des ingredients d'un « + » de JEI vers le terminal de fabrication : cases gardees, piles mises de cote, puis reseau, puis
 * inventaire (le plus abondant d'abord dans chaque reserve), les fabricables regroupes, les alternatives bornees et les jeux entiers.
 */
class TerminalTransferTest {
    private static final Predicate<ItemStack> NOTHING = stack -> false;

    private static ItemStack of(Item item) {
        return new ItemStack(item);
    }

    private static ItemStack of(Item item, int count) {
        return new ItemStack(item, count);
    }

    private static StackKey key(Item item) {
        return new StackKey(new ItemStack(item));
    }

    private static Predicate<ItemStack> is(Item... items) {
        Set<Item> set = Set.of(items);
        return stack -> set.contains(stack.getItem());
    }

    @Test
    void prefersNetworkThenInventory() {
        // une case [bouleau, chene] : le chene du reseau passe avant le bouleau de l'inventaire, pourtant plus abondant
        Analysis analysis = TerminalTransfer.analyse(List.of(List.of(of(Items.BIRCH_PLANKS), of(Items.OAK_PLANKS))),
                Map.of(key(Items.OAK_PLANKS), 3L), List.of(of(Items.BIRCH_PLANKS, 10)), List.of(), NOTHING);
        assertEquals(List.of(Need.FOUND), analysis.cases());
        assertTrue(analysis.picks().get(0).is(Items.OAK_PLANKS), "le reseau sert d'abord : " + analysis.picks().get(0));
        assertEquals(1, analysis.picks().get(0).getCount());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L, key(Items.BIRCH_PLANKS), 10L), analysis.left());
        assertTrue(analysis.craftables().isEmpty());
    }

    @Test
    void mostAbundantAlternativeFirst() {
        List<ItemStack> alternatives = List.of(of(Items.OAK_PLANKS), of(Items.BIRCH_PLANKS));
        Map<StackKey, Long> stock = Map.of(key(Items.OAK_PLANKS), 2L, key(Items.BIRCH_PLANKS), 9L);
        assertEquals(1, TerminalTransfer.pick(alternatives, stack -> stock.getOrDefault(new StackKey(stack), 0L)));
        assertEquals(0, TerminalTransfer.pick(alternatives, stack -> 4L), "a egalite, la premiere");
        assertEquals(-1, TerminalTransfer.pick(alternatives, stack -> 0L), "rien de disponible");
        assertEquals(-1, TerminalTransfer.pick(List.of(), stack -> 4L), "aucune alternative");
    }

    @Test
    void stockIsCountedCaseAfterCase() {
        List<ItemStack> oak = List.of(of(Items.OAK_PLANKS));
        // deux cases de chene, un seul au reseau : la seconde manque
        Analysis short1 = TerminalTransfer.analyse(List.of(oak, oak), Map.of(key(Items.OAK_PLANKS), 1L), List.of(), List.of(), NOTHING);
        assertEquals(List.of(Need.FOUND, Need.MISSING), short1.cases());
        assertTrue(short1.picks().get(1).isEmpty());
        assertTrue(short1.left().isEmpty(), "plus rien : " + short1.left());

        // 3 chenes deja dans la case 0 : la case est gardee telle quelle, la case 1 prend le chene du reseau
        List<ItemStack> grid = new ArrayList<>(List.of(of(Items.OAK_PLANKS, 3)));
        Analysis kept = TerminalTransfer.analyse(List.of(oak, oak), Map.of(key(Items.OAK_PLANKS), 1L), List.of(), grid, NOTHING);
        assertEquals(List.of(Need.FOUND, Need.FOUND), kept.cases());
        assertEquals(3, kept.picks().get(0).getCount(), "la pile gardee garde son nombre");
        assertEquals(1, kept.picks().get(1).getCount());
        assertTrue(kept.left().isEmpty(), "le chene du reseau a servi a la case 1 : " + kept.left());

        // un chene en case 0, ou la recette veut de la pierre : il est mis de cote et sert la case 1, avant le reseau
        Analysis displaced = TerminalTransfer.analyse(List.of(List.of(of(Items.STONE)), oak), Map.of(key(Items.OAK_PLANKS), 1L), List.of(),
                List.of(of(Items.OAK_PLANKS)), NOTHING);
        assertEquals(List.of(Need.MISSING, Need.FOUND), displaced.cases());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 1L), displaced.left(), "le chene du reseau reste");

        // une case sans alternative ne demande rien
        Analysis empty = TerminalTransfer.analyse(List.of(List.of(), oak), Map.of(key(Items.OAK_PLANKS), 1L), List.of(), List.of(), NOTHING);
        assertEquals(List.of(Need.EMPTY, Need.FOUND), empty.cases());
    }

    @Test
    void leftOnlyHoldsTheRecipeKeys() {
        // JEI refait l'analyse a chaque tick pour chaque recette visible : le reste ne compte que les objets que la recette demande, jamais tout
        // le reseau ni tout l'inventaire
        Analysis analysis = TerminalTransfer.analyse(List.of(List.of(of(Items.OAK_PLANKS))),
                Map.of(key(Items.OAK_PLANKS), 2L, key(Items.COBBLESTONE), 3_200L), List.of(of(Items.DIRT, 64), of(Items.OAK_PLANKS, 4)),
                List.of(ItemStack.EMPTY, of(Items.STONE, 5)), NOTHING);
        assertEquals(List.of(Need.FOUND), analysis.cases());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 5L), analysis.left(), "1 au reseau et 4 dans l'inventaire, rien d'autre");
    }

    @Test
    void craftablesAreGroupedByKeyInCaseOrder() {
        Analysis analysis = TerminalTransfer.analyse(List.of(List.of(of(Items.STICK)), List.of(of(Items.OAK_PLANKS)), List.of(of(Items.STICK))),
                Map.of(), List.of(), List.of(), is(Items.STICK, Items.OAK_PLANKS));
        assertEquals(List.of(Need.CRAFTABLE, Need.CRAFTABLE, Need.CRAFTABLE), analysis.cases());
        List<CraftRequest> craftables = analysis.craftables();
        assertEquals(2, craftables.size(), "une demande par objet : " + craftables);
        assertTrue(craftables.get(0).stack().is(Items.STICK) && craftables.get(0).cases() == 2, "les batons d'abord, pour deux cases : " + craftables.get(0));
        assertTrue(craftables.get(1).stack().is(Items.OAK_PLANKS) && craftables.get(1).cases() == 1, "puis une planche : " + craftables.get(1));
        assertTrue(analysis.picks().stream().allMatch(ItemStack::isEmpty), "rien n'est pose pour un fabricable");

        // la premiere alternative fabricable est retenue ; une case qu'on trouve n'est pas planifiee
        Analysis mixed = TerminalTransfer.analyse(List.of(List.of(of(Items.BIRCH_PLANKS), of(Items.OAK_PLANKS)), List.of(of(Items.STONE))),
                Map.of(key(Items.STONE), 1L), List.of(), List.of(), is(Items.OAK_PLANKS));
        assertEquals(List.of(Need.CRAFTABLE, Need.FOUND), mixed.cases());
        assertEquals(1, mixed.craftables().size());
        assertTrue(mixed.craftables().get(0).stack().is(Items.OAK_PLANKS));
    }

    /**
     * Le « + » sur la grille tenue du terminal sans fil : une case dont toutes les alternatives sont refusees (boites de Shulker, terminal de
     * fabrication sans fil) ne se remplira jamais, le gestionnaire de JEI le dit au lieu de promettre un transfert qui la laisse vide. Une
     * seule alternative acceptee suffit ; une case sans alternative n'est pas une case bloquee.
     */
    @Test
    void aCaseOfOnlyRefusedAlternativesIsBlocked() {
        Predicate<ItemStack> held = HeldCraftingGrid::accepts;
        ItemStack terminal = of(fr.piko.registry.PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        assertTrue(TerminalTransfer.blocked(List.of(of(Items.SHULKER_BOX), of(Items.BLUE_SHULKER_BOX)), held), "des boites seules");
        assertTrue(TerminalTransfer.blocked(List.of(terminal), held), "un terminal de fabrication sans fil seul");
        assertTrue(TerminalTransfer.blocked(List.of(ItemStack.EMPTY, of(Items.SHULKER_BOX)), held), "une alternative vide ne compte pas");
        assertFalse(TerminalTransfer.blocked(List.of(of(Items.SHULKER_BOX), of(Items.OAK_PLANKS)), held), "une alternative acceptee suffit");
        assertFalse(TerminalTransfer.blocked(List.of(of(Items.OAK_PLANKS)), held));
        assertFalse(TerminalTransfer.blocked(List.of(), held), "une case sans alternative n'est pas bloquee");
        assertFalse(TerminalTransfer.blocked(List.of(ItemStack.EMPTY), held), "une case de vides non plus");
        assertFalse(TerminalTransfer.blocked(List.of(of(Items.SHULKER_BOX)), stack -> true), "une grille qui prend tout ne bloque rien (le terminal pose)");
    }

    @Test
    void acceptedByKeepsWhatTheGridTakes() {
        Predicate<ItemStack> held = HeldCraftingGrid::accepts;
        List<ItemStack> accepted = TerminalTransfer.acceptedBy(List.of(of(Items.SHULKER_BOX), ItemStack.EMPTY, of(Items.OAK_PLANKS), of(Items.BLUE_SHULKER_BOX),
                of(Items.BIRCH_PLANKS)), held);
        assertEquals(List.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS), accepted.stream().map(ItemStack::getItem).toList());
        assertTrue(TerminalTransfer.acceptedBy(List.of(of(Items.SHULKER_BOX)), held).isEmpty());
    }

    @Test
    void trimKeepsAvailableThenCraftable() {
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).limit(40).toList();
        List<ItemStack> alternatives = new ArrayList<>();
        for (Item item : items) {
            alternatives.add(of(item, 5));
        }
        alternatives.add(10, ItemStack.EMPTY);
        List<ItemStack> trimmed = TerminalTransfer.trim(alternatives, is(items.get(35), items.get(39)), is(items.get(38)), 32);
        assertEquals(32, trimmed.size());
        List<Item> expected = new ArrayList<>(List.of(items.get(35), items.get(39), items.get(38)));
        expected.addAll(items.subList(0, 29));
        assertEquals(expected, trimmed.stream().map(ItemStack::getItem).toList());
        assertTrue(trimmed.stream().allMatch(stack -> stack.getCount() == 1), "chaque alternative a un exemplaire");
        assertFalse(trimmed.stream().anyMatch(ItemStack::isEmpty), "la vide est ecartee");
        assertEquals(List.of(Items.STICK), TerminalTransfer.trim(List.of(ItemStack.EMPTY, of(Items.STICK, 3)), NOTHING, NOTHING, 32).stream()
                .map(ItemStack::getItem).toList());
    }

    @Test
    void wholeSetsCountsStackAndStock() {
        List<ItemStack> fourOak = List.of(of(Items.OAK_PLANKS), of(Items.OAK_PLANKS), of(Items.OAK_PLANKS), of(Items.OAK_PLANKS));
        assertEquals(2, TerminalTransfer.wholeSets(fourOak, stack -> 6, 64), "6 de plus pour 4 cases : 2 jeux");
        assertEquals(1, TerminalTransfer.wholeSets(fourOak, stack -> 0, 64), "rien de plus : un jeu");
        // le seau de lait ne s'empile pas : il reste a 1 et ne compte pas (K3) ; le sucre va jusqu'a 10
        List<ItemStack> cake = List.of(of(Items.MILK_BUCKET), of(Items.SUGAR));
        assertEquals(10, TerminalTransfer.wholeSets(cake, stack -> stack.is(Items.SUGAR) ? 9 : 0, 64));
        // une perle de l'Ender s'empile a 16
        assertEquals(16, TerminalTransfer.wholeSets(List.of(of(Items.ENDER_PEARL)), stack -> 100, 64));
        assertEquals(1, TerminalTransfer.wholeSets(List.of(of(Items.ENDER_PEARL)), stack -> 100, 1), "au plus max");
        assertEquals(1, TerminalTransfer.wholeSets(List.of(), stack -> 100, 64), "rien de pose : un jeu");
        // une case deja a 3 n'a besoin que du reste
        assertEquals(5, TerminalTransfer.wholeSets(List.of(of(Items.OAK_PLANKS, 3), of(Items.OAK_PLANKS)), stack -> 6, 64));
    }

    /** Le reseau a {@code millibuckets} mB d'eau ; seul le seau d'eau en contient. */
    private static TerminalTransfer.BucketFill water(long millibuckets) {
        return new TerminalTransfer.BucketFill() {
            @Override
            public FluidStack fluidOf(ItemStack bucket) {
                return bucket.is(Items.WATER_BUCKET) && bucket.getCount() == 1 ? new FluidStack(Fluids.WATER, 1_000) : FluidStack.EMPTY;
            }

            @Override
            public long amount(FluidStack fluid) {
                return fluid.is(Fluids.WATER) ? millibuckets : 0;
            }
        };
    }

    @Test
    void anEmptyBucketIsFilledWithNetworkFluidWhenNoFullBucketIsFound() {
        List<ItemStack> bucket = List.of(of(Items.WATER_BUCKET));
        // trois cases de seau d'eau, aucun seau plein nulle part : deux seaux vides (un au reseau, un dans l'inventaire) et 2 500 mB
        Analysis analysis = TerminalTransfer.analyse(List.of(bucket, bucket, bucket), Map.of(key(Items.BUCKET), 1L), List.of(of(Items.BUCKET)),
                List.of(), NOTHING, water(2_500));
        assertEquals(List.of(Need.FOUND, Need.FOUND, Need.MISSING), analysis.cases(), "deux seaux vides, donc deux cases : " + analysis.cases());
        assertTrue(analysis.picks().get(0).is(Items.WATER_BUCKET) && analysis.picks().get(1).is(Items.WATER_BUCKET), "un seau d'eau pose : " + analysis.picks());

        // assez de seaux vides mais 1 500 mB : une seule case se remplit
        Analysis dry = TerminalTransfer.analyse(List.of(bucket, bucket), Map.of(key(Items.BUCKET), 5L), List.of(), List.of(), NOTHING, water(1_500));
        assertEquals(List.of(Need.FOUND, Need.MISSING), dry.cases());

        // un seau plein passe avant le liquide ; sans seau vide, le liquide ne sert a rien
        Analysis full = TerminalTransfer.analyse(List.of(bucket, bucket), Map.of(key(Items.WATER_BUCKET), 1L), List.of(), List.of(), NOTHING, water(9_000));
        assertEquals(List.of(Need.FOUND, Need.MISSING), full.cases(), "le seau plein, puis plus aucun seau vide : " + full.cases());

        // un seau vide mis de cote de la grille sert aussi, et sans le remplissage (l'ancienne signature), rien ne change
        Analysis displaced = TerminalTransfer.analyse(List.of(bucket), Map.of(), List.of(), List.of(ItemStack.EMPTY, of(Items.BUCKET)), NOTHING, water(1_000));
        assertEquals(List.of(Need.FOUND), displaced.cases());
        assertEquals(List.of(Need.MISSING), TerminalTransfer.analyse(List.of(bucket), Map.of(key(Items.BUCKET), 1L), List.of(), List.of(), NOTHING).cases());
    }
}

package fr.pikofarm.test;

import fr.piko.api.machine.MachineTier;
import fr.piko.api.menu.PikoGuiValueIds;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.generator.CatalystGeneratorBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Le generateur de catalyseurs : il fait les catalyseurs de matiere brute et de leur ingredient, et recharge les uses. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GeneratorGameTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);

    private GeneratorGameTests() {}

    /** Un generateur plein d'energie, ses trois entrees remplies dans l'ordre donne. */
    static CatalystGeneratorBlockEntity generator(GameTestHelper helper, BlockPos pos, ItemStack... inputs) {
        helper.setBlock(pos, FarmBlocks.CATALYST_GENERATOR.get());
        CatalystGeneratorBlockEntity machine = (CatalystGeneratorBlockEntity) helper.getBlockEntity(pos);
        machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored());
        for (int i = 0; i < inputs.length; i++) {
            machine.items().setStackInSlot(CatalystGeneratorBlockEntity.INPUTS[i], inputs[i]);
        }
        return machine;
    }

    private static ItemStack input(CatalystGeneratorBlockEntity machine, int i) {
        return machine.items().getStackInSlot(CatalystGeneratorBlockEntity.INPUTS[i]);
    }

    private static ItemStack output(CatalystGeneratorBlockEntity machine) {
        return machine.items().getStackInSlot(CatalystGeneratorBlockEntity.OUTPUT);
    }

    /** 4 matieres, 2 quartz et 2 eclats d'amethyste donnent un catalyseur cristallin neuf en 200 ticks. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void generatorMakesCrystalCatalyst(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = generator(helper, POS, new ItemStack(FarmItems.RAW_MATTER.get(), 5),
                new ItemStack(Items.QUARTZ, 3), new ItemStack(Items.AMETHYST_SHARD, 2));
        helper.runAtTickTime(40, () -> helper.assertValueEqual(machine.guiValue(FarmGuiValues.ENERGY_PER_TICK),
                CatalystGeneratorBlockEntity.ENERGY, "80 FE/t"));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(machine).is(FarmItems.CRYSTAL_CATALYST.get()) && output(machine).getDamageValue() == 0,
                    "un catalyseur cristallin neuf : " + output(machine));
            helper.assertValueEqual(input(machine, 0).getCount(), 1, "4 matieres prises");
            helper.assertValueEqual(input(machine, 1).getCount(), 1, "2 quartz pris");
            helper.assertTrue(input(machine, 2).isEmpty(), "2 eclats pris");
            helper.succeed();
        });
    }

    /** 2 matieres et 1 poussiere de carbone donnent un catalyseur de carbone, ingredients dans n'importe quelles cases. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void generatorMakesCarbonCatalyst(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = generator(helper, POS, new ItemStack(FarmItems.CARBON_DUST.get()), ItemStack.EMPTY,
                new ItemStack(FarmItems.RAW_MATTER.get(), 2));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(machine).is(FarmItems.CARBON_CATALYST.get()), "un catalyseur de carbone : " + output(machine));
            helper.assertTrue(input(machine, 0).isEmpty() && input(machine, 2).isEmpty(), "tout est pris");
            helper.succeed();
        });
    }

    /** Un catalyseur use a 10, 1 matiere et sa poussiere : le catalyseur revient neuf, 1 matiere et 1 poussiere prises. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void generatorRechargesWornCatalyst(GameTestHelper helper) {
        ItemStack worn = new ItemStack(FarmItems.CARBON_CATALYST.get());
        worn.setDamageValue(10);
        CatalystGeneratorBlockEntity machine = generator(helper, POS, worn, new ItemStack(FarmItems.RAW_MATTER.get(), 5),
                new ItemStack(FarmItems.CARBON_DUST.get(), 3));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(machine).is(FarmItems.CARBON_CATALYST.get()) && output(machine).getDamageValue() == 0,
                    "le catalyseur revient neuf : " + output(machine));
            helper.assertTrue(input(machine, 0).isEmpty(), "le catalyseur use est pris");
            helper.assertValueEqual(input(machine, 1).getCount(), 4, "1 matiere prise");
            helper.assertValueEqual(input(machine, 2).getCount(), 2, "1 poussiere prise");
            helper.succeed();
        });
    }

    /** Un catalyseur neuf n'entre pas dans une recharge : ni la case ni l'automatisation ne le prennent, et force, rien ne demarre. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void generatorRefusesFullCatalystRecharge(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = generator(helper, POS);
        ItemStack fresh = new ItemStack(FarmItems.CARBON_CATALYST.get());
        helper.assertValueEqual(machine.items().insertItem(CatalystGeneratorBlockEntity.INPUTS[0], fresh.copy(), false).getCount(), 1,
                "la case refuse un catalyseur neuf");
        helper.assertValueEqual(machine.automationItems(null).insertItem(CatalystGeneratorBlockEntity.INPUTS[0], fresh.copy(), false)
                .getCount(), 1, "l'automatisation aussi");
        machine.items().setStackInSlot(CatalystGeneratorBlockEntity.INPUTS[0], fresh.copy());
        machine.items().setStackInSlot(CatalystGeneratorBlockEntity.INPUTS[1], new ItemStack(FarmItems.RAW_MATTER.get(), 5));
        machine.items().setStackInSlot(CatalystGeneratorBlockEntity.INPUTS[2], new ItemStack(FarmItems.CARBON_DUST.get(), 3));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(machine).isEmpty(), "pas de recharge");
            helper.assertValueEqual(machine.guiValue(PikoGuiValueIds.PROGRESS), 0, "rien ne demarre");
            helper.assertValueEqual(input(machine, 1).getCount(), 5, "la matiere reste");
            helper.succeed();
        });
    }

    /** R31 en serie : un catalyseur est une pile de 1, le palier raccourcit donc le cycle (200 / 7) a 7 fois l'energie par tick. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void ultimateGeneratorRunsInSeries(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = TierGameTests.place(helper, POS, FarmBlocks.CATALYST_GENERATOR.get(), MachineTier.ULTIMATE);
        machine.items().setStackInSlot(CatalystGeneratorBlockEntity.INPUTS[0], new ItemStack(FarmItems.RAW_MATTER.get(), 4));
        machine.items().setStackInSlot(CatalystGeneratorBlockEntity.INPUTS[1], new ItemStack(FarmItems.CARBON_DUST.get(), 2));
        helper.runAtTickTime(10, () -> {
            helper.assertValueEqual(machine.guiValue(PikoGuiValueIds.MAX_PROGRESS), 29, "200 / 7 ticks");
            helper.assertValueEqual(machine.guiValue(FarmGuiValues.ENERGY_PER_TICK), CatalystGeneratorBlockEntity.ENERGY * 7, "7 x 80 FE/t");
        });
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(output(machine).is(FarmItems.CARBON_CATALYST.get()), "le catalyseur sort en 29 ticks");
            helper.succeed();
        });
    }

    /** Les deux machines ont leurs etats, leurs modeles sculptes, leurs bandes de palier et leur facade. */
    @GameTest(template = "empty")
    public static void newMachineModelsExist(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        for (String machine : List.of("catalyst_generator", "recycler")) {
            String states = TierGameTests.read(PikoFarm.MOD_ID, "assets", "pikofarm", "blockstates", machine + ".json");
            if (!states.contains("piko:block/machine_tier_band_ultimate")) {
                faults.add(machine + " : etats sans bande de palier");
            }
            for (String part : List.of("", "_body", "_top", "_dock", "_screen", "_led")) {
                if (TierGameTests.read(PikoFarm.MOD_ID, "assets", "pikofarm", "models", "block", "m3d", machine + part + ".json").isEmpty()) {
                    faults.add(machine + part + " sans modele");
                }
            }
            if (!TierGameTests.exists(PikoFarm.MOD_ID, "assets", "pikofarm", "textures", "block", machine + "_front.png")) {
                faults.add(machine + " sans facade");
            }
        }
        helper.assertTrue(faults.isEmpty(), "modeles du lot 2 : " + faults);
        helper.succeed();
    }

    /**
     * Revue finale : une tremie ne coince pas le generateur. Une deuxieme pile du meme objet ne prend pas une autre case, et rien
     * n'entre qui ne ferait plus partie d'aucune recette avec ce qui est deja la (matiere + quartz + poussiere de carbone).
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void automationKeepsRecipesWhole(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = generator(helper, POS);
        net.neoforged.neoforge.items.IItemHandler handler = machine.automationItems(null);
        helper.assertTrue(handler.insertItem(0, new ItemStack(FarmItems.RAW_MATTER.get(), 64), false).isEmpty(), "la matiere entre");
        helper.assertValueEqual(handler.insertItem(1, new ItemStack(FarmItems.RAW_MATTER.get(), 16), false).getCount(), 16,
                "une deuxieme pile de matiere ne prend pas une autre case");
        helper.assertValueEqual(handler.insertItem(1, new ItemStack(Items.DIRT, 4), false).getCount(), 4, "la terre n'est d'aucune recette");
        helper.assertTrue(handler.insertItem(1, new ItemStack(Items.QUARTZ, 2), false).isEmpty(), "le quartz va avec la matiere (cristallin)");
        helper.assertValueEqual(handler.insertItem(2, new ItemStack(FarmItems.CARBON_DUST.get(), 4), false).getCount(), 4,
                "matiere, quartz et carbone ne font aucune recette");
        helper.assertTrue(handler.insertItem(2, new ItemStack(Items.AMETHYST_SHARD, 2), false).isEmpty(), "l'amethyste complete le cristallin");
        helper.succeed();
    }

    private static ItemStack piko(String name, int count) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("piko", name)), count);
    }

    /** 4 matieres, 2 quartz et 1 creme de magma donnent un catalyseur du Nether neuf. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void generatorMakesNetherCatalyst(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = generator(helper, POS, new ItemStack(FarmItems.RAW_MATTER.get(), 5),
                new ItemStack(Items.QUARTZ, 3), new ItemStack(Items.MAGMA_CREAM, 1));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(machine).is(FarmItems.NETHER_CATALYST.get()) && output(machine).getDamageValue() == 0,
                    "un catalyseur du Nether neuf : " + output(machine));
            helper.assertValueEqual(input(machine, 0).getCount(), 1, "4 matieres prises");
            helper.assertValueEqual(input(machine, 1).getCount(), 1, "2 quartz pris");
            helper.assertTrue(input(machine, 2).isEmpty(), "la creme de magma prise");
            helper.succeed();
        });
    }

    /** le seau de plasma stellaire donne son plasma ; le seau vide reste dans sa case, comme a l'etabli. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void stellarCatalystLeavesTheBucket(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = generator(helper, POS, new ItemStack(FarmItems.RAW_MATTER.get(), 4),
                piko("astralite_shard", 2), piko("stellar_plasma_bucket", 1));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(machine).is(FarmItems.STELLAR_CATALYST.get()) && output(machine).getDamageValue() == 0,
                    "un catalyseur stellaire neuf : " + output(machine));
            helper.assertTrue(input(machine, 0).isEmpty() && input(machine, 1).isEmpty(), "matiere et eclats pris");
            helper.assertTrue(input(machine, 2).is(Items.BUCKET) && input(machine, 2).getCount() == 1,
                    "le seau vide reste dans sa case : " + input(machine, 2));
            helper.succeed();
        });
    }

    /** un catalyseur du Nether use, 1 matiere et 1 creme de magma : il revient neuf. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void netherCatalystRecharges(GameTestHelper helper) {
        ItemStack worn = new ItemStack(FarmItems.NETHER_CATALYST.get());
        worn.setDamageValue(10);
        CatalystGeneratorBlockEntity machine = generator(helper, POS, worn, new ItemStack(FarmItems.RAW_MATTER.get(), 5),
                new ItemStack(Items.MAGMA_CREAM, 3));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(machine).is(FarmItems.NETHER_CATALYST.get()) && output(machine).getDamageValue() == 0,
                    "le catalyseur du Nether revient neuf : " + output(machine));
            helper.assertTrue(input(machine, 0).isEmpty(), "le catalyseur use est pris");
            helper.assertValueEqual(input(machine, 1).getCount(), 4, "1 matiere prise");
            helper.assertValueEqual(input(machine, 2).getCount(), 2, "1 creme de magma prise");
            helper.succeed();
        });
    }

    /** une tremie reprend le seau vide reste en entree (il n'est d'aucune recette), mais pas la matiere. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void automationTakesTheEmptyBucket(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = generator(helper, POS, new ItemStack(FarmItems.RAW_MATTER.get(), 5),
                piko("astralite_shard", 2), piko("stellar_plasma_bucket", 1));
        net.neoforged.neoforge.items.IItemHandler handler = machine.automationItems(null);
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(handler.extractItem(CatalystGeneratorBlockEntity.INPUTS[0], 1, false).isEmpty(), "la matiere reste");
            helper.assertTrue(handler.extractItem(CatalystGeneratorBlockEntity.INPUTS[2], 1, false).is(Items.BUCKET), "le seau sort");
            helper.assertTrue(input(machine, 2).isEmpty(), "la case du seau est libre");
            helper.succeed();
        });
    }
    /** 4 matieres, 2 glaces compactees et un seau de liquide de refroidissement de Piko donnent un catalyseur cryogenique ; le seau vide reste. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void generatorMakesCryogenicCatalyst(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = generator(helper, POS, new ItemStack(FarmItems.RAW_MATTER.get(), 4),
                new ItemStack(Items.PACKED_ICE, 2), piko("coolant_bucket", 1));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(machine).is(FarmItems.CRYOGENIC_CATALYST.get()) && output(machine).getDamageValue() == 0,
                    "un catalyseur cryogenique neuf : " + output(machine));
            helper.assertTrue(input(machine, 0).isEmpty() && input(machine, 1).isEmpty(), "matiere et glace prises");
            helper.assertTrue(input(machine, 2).is(Items.BUCKET) && input(machine, 2).getCount() == 1,
                    "le seau vide reste dans sa case : " + input(machine, 2));
            helper.succeed();
        });
    }

    /** 4 matieres, 1 lingot d'alliage quantique et 1 oeil de l'Ender donnent un catalyseur quantique neuf. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void generatorMakesQuantumCatalyst(GameTestHelper helper) {
        CatalystGeneratorBlockEntity machine = generator(helper, POS, new ItemStack(FarmItems.RAW_MATTER.get(), 5),
                new ItemStack(FarmItems.QUANTUM_ALLOY_INGOT.get(), 1), new ItemStack(Items.ENDER_EYE, 2));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(machine).is(FarmItems.QUANTUM_CATALYST.get()) && output(machine).getDamageValue() == 0,
                    "un catalyseur quantique neuf : " + output(machine));
            helper.assertValueEqual(input(machine, 0).getCount(), 1, "4 matieres prises");
            helper.assertTrue(input(machine, 1).isEmpty(), "le lingot pris");
            helper.assertValueEqual(input(machine, 2).getCount(), 1, "1 oeil pris");
            helper.succeed();
        });
    }

    /** uses, les catalyseurs cryogenique (1 matiere, 1 glace compactee) et quantique (1 matiere, 1 oeil) reviennent neufs. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void lotFourCatalystsRecharge(GameTestHelper helper) {
        ItemStack cold = new ItemStack(FarmItems.CRYOGENIC_CATALYST.get());
        cold.setDamageValue(12);
        ItemStack quantum = new ItemStack(FarmItems.QUANTUM_CATALYST.get());
        quantum.setDamageValue(5);
        CatalystGeneratorBlockEntity first = generator(helper, POS, cold, new ItemStack(FarmItems.RAW_MATTER.get(), 2),
                new ItemStack(Items.PACKED_ICE, 2));
        CatalystGeneratorBlockEntity second = generator(helper, POS.north(), quantum, new ItemStack(FarmItems.RAW_MATTER.get(), 2),
                new ItemStack(Items.ENDER_EYE, 2));
        helper.runAtTickTime(260, () -> {
            helper.assertTrue(output(first).is(FarmItems.CRYOGENIC_CATALYST.get()) && output(first).getDamageValue() == 0,
                    "le cryogenique revient neuf : " + output(first));
            helper.assertValueEqual(input(first, 2).getCount(), 1, "1 glace prise");
            helper.assertTrue(output(second).is(FarmItems.QUANTUM_CATALYST.get()) && output(second).getDamageValue() == 0,
                    "le quantique revient neuf : " + output(second));
            helper.assertValueEqual(input(second, 2).getCount(), 1, "1 oeil pris");
            helper.succeed();
        });
    }
}

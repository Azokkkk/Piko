package fr.pikofarm.test;

import fr.piko.api.machine.MachineTier;
import fr.piko.api.menu.PikoGuiValueIds;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.computer.ResearchComputerBlockEntity;
import fr.pikofarm.machine.recycler.RecyclerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Le recycleur : les dechets de matiere en matiere brute, la matiere instable stabilisee, le dechet d'ADN en donnees. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecyclerGameTests {
    private static final BlockPos ALONE = new BlockPos(1, 1, 1);
    /** Contre le cable du reseau de test ; l'ordinateur de recherche se pose sur le cable. */
    private static final BlockPos ON_CABLE = new BlockPos(2, 1, 1);
    private static final BlockPos COMPUTER = new BlockPos(1, 2, 1);

    private RecyclerGameTests() {}

    static RecyclerBlockEntity recycler(GameTestHelper helper, BlockPos pos, ItemStack input) {
        helper.setBlock(pos, FarmBlocks.RECYCLER.get());
        RecyclerBlockEntity machine = (RecyclerBlockEntity) helper.getBlockEntity(pos);
        machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored());
        machine.items().setStackInSlot(RecyclerBlockEntity.INPUT, input);
        return machine;
    }

    private static ItemStack input(RecyclerBlockEntity machine) {
        return machine.items().getStackInSlot(RecyclerBlockEntity.INPUT);
    }

    private static ItemStack output(RecyclerBlockEntity machine) {
        return machine.items().getStackInSlot(RecyclerBlockEntity.OUTPUT);
    }

    /** 2 dechets de matiere donnent 1 matiere brute en 100 ticks, a 40 FE/t. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void recyclerTurnsTwoWastesIntoMatter(GameTestHelper helper) {
        RecyclerBlockEntity machine = recycler(helper, ALONE, new ItemStack(FarmItems.MATTER_WASTE.get(), 5));
        helper.runAtTickTime(20, () -> helper.assertValueEqual(machine.guiValue(FarmGuiValues.ENERGY_PER_TICK), RecyclerBlockEntity.ENERGY,
                "40 FE/t"));
        helper.runAtTickTime(150, () -> {
            helper.assertTrue(output(machine).is(FarmItems.RAW_MATTER.get()) && output(machine).getCount() == 1, "1 matiere : " + output(machine));
            helper.assertValueEqual(input(machine).getCount(), 3, "2 dechets pris");
            helper.succeed();
        });
    }

    /** 1 matiere instable devient 1 dechet de matiere en 300 ticks. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void recyclerStabilisesUnstableMatter(GameTestHelper helper) {
        RecyclerBlockEntity machine = recycler(helper, ALONE, new ItemStack(FarmItems.UNSTABLE_MATTER.get()));
        helper.runAtTickTime(200, () -> helper.assertTrue(output(machine).isEmpty(), "pas avant 300 ticks"));
        helper.runAtTickTime(360, () -> {
            helper.assertTrue(output(machine).is(FarmItems.MATTER_WASTE.get()), "un dechet de matiere : " + output(machine));
            helper.assertTrue(input(machine).isEmpty(), "la matiere instable est prise");
            helper.succeed();
        });
    }

    /** Relie, 1 dechet d'ADN donne 25 donnees au reseau (l'ordinateur de recherche les range) en 100 ticks. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void recyclerTurnsDnaWasteIntoData(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchComputerBlockEntity computer = ResearchGameTests.computer(helper, COMPUTER, ResearchGameTests.disk(), 0);
        RecyclerBlockEntity machine = recycler(helper, ON_CABLE, new ItemStack(FarmItems.DNA_WASTE.get(), 2));
        helper.runAtTickTime(160, () -> {
            helper.assertValueEqual(computer.dataStore().used(), (long) RecyclerBlockEntity.DNA_DATA, "25 donnees au reseau");
            helper.assertValueEqual(input(machine).getCount(), 1, "1 dechet d'ADN pris");
            helper.assertTrue(output(machine).isEmpty(), "rien en sortie");
            helper.succeed();
        });
    }

    /** Seul, le recycleur refuse le dechet d'ADN : « Reseau necessaire », rien n'est pris, et l'automatisation ne l'y verse pas. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void standaloneRecyclerRefusesDnaWaste(GameTestHelper helper) {
        RecyclerBlockEntity machine = recycler(helper, ALONE, new ItemStack(FarmItems.DNA_WASTE.get(), 2));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), RecyclerBlockEntity.STATE_NETWORK, "reseau necessaire");
            machine.items().setStackInSlot(RecyclerBlockEntity.INPUT, ItemStack.EMPTY);
            ItemStack left = machine.automationItems(null).insertItem(RecyclerBlockEntity.INPUT, new ItemStack(FarmItems.DNA_WASTE.get()), false);
            helper.assertValueEqual(left.getCount(), 1, "l'automatisation ne verse pas de dechet d'ADN sans reseau");
            machine.items().setStackInSlot(RecyclerBlockEntity.INPUT, new ItemStack(FarmItems.DNA_WASTE.get(), 2));
        });
        helper.runAtTickTime(200, () -> {
            helper.assertValueEqual(input(machine).getCount(), 2, "rien n'est pris");
            helper.assertValueEqual(machine.guiValue(PikoGuiValueIds.PROGRESS), 0, "rien ne demarre");
            helper.succeed();
        });
    }

    /** R31 en serie : au palier ultime, le cycle des dechets passe a 100 / 7 ticks, a 7 fois l'energie par tick. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void ultimateRecyclerRunsInSeries(GameTestHelper helper) {
        RecyclerBlockEntity machine = TierGameTests.place(helper, ALONE, FarmBlocks.RECYCLER.get(), MachineTier.ULTIMATE);
        machine.items().setStackInSlot(RecyclerBlockEntity.INPUT, new ItemStack(FarmItems.MATTER_WASTE.get(), 64));
        helper.runAtTickTime(10, () -> {
            helper.assertValueEqual(machine.guiValue(PikoGuiValueIds.MAX_PROGRESS), 14, "100 / 7 ticks");
            helper.assertValueEqual(machine.guiValue(FarmGuiValues.ENERGY_PER_TICK), RecyclerBlockEntity.ENERGY * 7, "7 x 40 FE/t");
        });
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(output(machine).getCount() >= 7, "au moins 7 matieres en 110 ticks : " + output(machine));
            helper.succeed();
        });
    }
}

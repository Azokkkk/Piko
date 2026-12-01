package fr.pikofarm.test;

import static fr.pikofarm.research.ResearchTree.PIKO_TECHNOLOGY;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.ChamberShape;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import fr.pikofarm.machine.fabricator.PikoFabricatorBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Le fabricateur Piko : le cube de ChamberGameTests, de coeurs stellaires, son controleur au centre de la face nord ; le reseau
 * de FusionGameTests a l'ouest, contre la coque. Il synthetise le rang IV et fait l'ADN de Pikoium.
 */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FabricatorGameTests {
    private static final BlockPos CORE = new BlockPos(1, 1, 1);

    private FabricatorGameTests() {}

    /** Le cube de coeurs {@code core}, ses cinq vitres et le controleur du fabricateur ; il relit la forme a son premier tick. */
    static PikoFabricatorBlockEntity build(GameTestHelper helper, Block core) {
        for (BlockPos pos : ChamberShape.positions(ChamberGameTests.CENTER)) {
            switch (ChamberShape.role(ChamberGameTests.CENTER, pos)) {
                case CORE -> helper.setBlock(pos, core);
                case FACE -> helper.setBlock(pos, pos.equals(ChamberGameTests.CONTROLLER)
                        ? FarmBlocks.PIKO_FABRICATOR.get().defaultBlockState().setValue(FusionChamberBlock.FACING, Direction.NORTH)
                        : FarmBlocks.CONTAINMENT_GLASS.get().defaultBlockState());
                default -> {}
            }
        }
        return (PikoFabricatorBlockEntity) helper.getBlockEntity(ChamberGameTests.CONTROLLER);
    }

    /** Le fabricateur stellaire, son reseau (avec ou sans la Technologie Piko) et son energie pleine a chaque tick. */
    private static PikoFabricatorBlockEntity fabricator(GameTestHelper helper, boolean pikoTechnology) {
        String[] lab = RankFourGameTests.LAB;
        FusionGameTests.network(helper, pikoTechnology ? RankFourGameTests.with(lab, PIKO_TECHNOLOGY) : lab);
        PikoFabricatorBlockEntity machine = build(helper, FarmBlocks.STELLAR_MACHINE_CORE.get());
        helper.onEachTick(() -> machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored()));
        return machine;
    }

    /** Une fiole de nanocarbone, 6 matieres brutes et un catalyseur quantique neuf. */
    private static void nanocarbon(PikoFabricatorBlockEntity machine) {
        machine.items().setStackInSlot(PikoFabricatorBlockEntity.VIAL_0, DnaVialItem.of(new Dna(PikoFarm.id("nanocarbon"), 60)));
        machine.items().setStackInSlot(PikoFabricatorBlockEntity.MATTER, new ItemStack(FarmItems.RAW_MATTER.get(), 6));
        machine.items().setStackInSlot(PikoFabricatorBlockEntity.CATALYST, new ItemStack(FarmItems.QUANTUM_CATALYST.get()));
    }

    private static ItemStack out(PikoFabricatorBlockEntity machine) {
        return machine.items().getStackInSlot(PikoFabricatorBlockEntity.OUTPUT);
    }

    /** Review Focus 4 : stellaire, le fabricateur se forme ; un coeur cosmique parmi les stellaires le defait et est nomme. */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void fabricatorNeedsStellarCores(GameTestHelper helper) {
        PikoFabricatorBlockEntity machine = build(helper, FarmBlocks.STELLAR_MACHINE_CORE.get());
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(machine.formed(), "vingt coeurs stellaires : forme ; " + machine.defect());
            helper.setBlock(CORE, FarmBlocks.COSMIC_MACHINE_CORE.get());
            ChamberGameTests.defect(helper, machine, "gui.pikofarm.chamber.defect.core_tier", CORE);
            helper.succeed();
        });
    }

    /** une fiole de nanocarbone, 6 matieres et un usage de catalyseur quantique donnent un nanocarbone ; la fiole reste. */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void rankFourVialMakesNanocarbon(GameTestHelper helper) {
        PikoFabricatorBlockEntity machine = fabricator(helper, true);
        nanocarbon(machine);
        helper.runAtTickTime(40, () -> helper.assertValueEqual(machine.state(), PikoFabricatorBlockEntity.STATE_WORKING,
                "le fabricateur travaille"));
        helper.succeedWhen(() -> {
            helper.assertTrue(out(machine).is(FarmItems.NANOCARBON.get()) && out(machine).getCount() == 1, "un nanocarbone : " + out(machine));
            helper.assertTrue(machine.items().getStackInSlot(PikoFabricatorBlockEntity.MATTER).isEmpty(), "les 6 matieres sont prises");
            helper.assertValueEqual(machine.items().getStackInSlot(PikoFabricatorBlockEntity.CATALYST).getDamageValue(), 1, "un usage du catalyseur");
            helper.assertTrue(DnaVialItem.dna(machine.items().getStackInSlot(PikoFabricatorBlockEntity.VIAL_0)).isPresent(), "la fiole reste");
        });
    }

    /** alliage quantique, netherite et cristal synthetique, plus un flacon, donnent l'ADN de Pikoium a la plus basse qualite. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void pikoiumDnaFromThreeVials(GameTestHelper helper) {
        String[] lab = RankFourGameTests.with(RankFourGameTests.LAB, PIKO_TECHNOLOGY);
        FusionGameTests.network(helper, lab);
        PikoFabricatorBlockEntity machine = build(helper, FarmBlocks.STELLAR_MACHINE_CORE.get());
        // l'energie versee a chaque tick, comptee : ce qu'elle a pris est ce qui manque
        long[] fed = {0};
        helper.onEachTick(() -> {
            int room = machine.getEnergy().getMaxEnergyStored() - machine.getEnergy().getEnergyStored();
            fed[0] += room;
            machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored());
        });
        machine.items().setStackInSlot(PikoFabricatorBlockEntity.VIAL_0, FusionGameTests.vial("quantum_alloy", 70));
        machine.items().setStackInSlot(PikoFabricatorBlockEntity.VIAL_1, FusionGameTests.vial("netherite", 45));
        machine.items().setStackInSlot(PikoFabricatorBlockEntity.VIAL_2, FusionGameTests.vial("synthetic_crystal", 90));
        machine.items().setStackInSlot(PikoFabricatorBlockEntity.BOTTLE, new ItemStack(Items.GLASS_BOTTLE, 2));
        helper.succeedWhen(() -> {
            Optional<Dna> made = DnaVialItem.dna(out(machine));
            helper.assertTrue(made.map(d -> d.resource().equals(PikoFarm.id("pikoium")) && d.quality() == 45).orElse(false),
                    "l'ADN de Pikoium a la qualite de la plus basse : " + made);
            helper.assertValueEqual(machine.items().getStackInSlot(PikoFabricatorBlockEntity.BOTTLE).getCount(), 1, "un flacon pris");
            helper.assertValueEqual(fed[0] - machine.getEnergy().getEnergyStored(), 1_000_000L, "1 000 000 FE consommes");
            for (int slot = PikoFabricatorBlockEntity.VIAL_0; slot <= PikoFabricatorBlockEntity.VIAL_2; slot++) {
                helper.assertTrue(DnaVialItem.dna(machine.items().getStackInSlot(slot)).isPresent(), "les fioles modeles restent");
            }
        });
    }

    /** sans la Technologie Piko, le fabricateur le dit et ne prend rien. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void fabricatorNeedsPikoTechnology(GameTestHelper helper) {
        PikoFabricatorBlockEntity machine = fabricator(helper, false);
        nanocarbon(machine);
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(machine.state(), PikoFabricatorBlockEntity.STATE_RESEARCH, "la Technologie Piko manque");
            helper.assertValueEqual(machine.fabricationProgress(), 0, "rien n'avance");
            helper.assertValueEqual(machine.items().getStackInSlot(PikoFabricatorBlockEntity.MATTER).getCount(), 6, "la matiere reste");
            helper.assertTrue(out(machine).isEmpty(), "rien ne sort");
            helper.succeed();
        });
    }

    /** Review Focus 1 : un coeur casse pendant le cycle defait le fabricateur ; le cycle attend sans rien prendre, puis repart. */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void brokenCorePausesTheFabricator(GameTestHelper helper) {
        PikoFabricatorBlockEntity machine = fabricator(helper, true);
        nanocarbon(machine);
        int[] kept = new int[1];
        helper.runAtTickTime(200, () -> {
            helper.assertTrue(machine.fabricationProgress() > 150, "le cycle avance : " + machine.fabricationProgress());
            helper.setBlock(CORE, Blocks.AIR);
        });
        helper.runAtTickTime(230, () -> {
            helper.assertValueEqual(machine.state(), PikoFabricatorBlockEntity.STATE_UNFORMED, "le fabricateur est defait");
            kept[0] = machine.fabricationProgress();
            helper.assertTrue(kept[0] > 150, "la progression est gardee : " + kept[0]);
        });
        helper.runAtTickTime(280, () -> {
            helper.assertValueEqual(machine.fabricationProgress(), kept[0], "le cycle attend");
            helper.assertValueEqual(machine.items().getStackInSlot(PikoFabricatorBlockEntity.MATTER).getCount(), 6, "rien n'est pris");
            helper.assertTrue(out(machine).isEmpty(), "rien ne sort");
            helper.setBlock(CORE, FarmBlocks.STELLAR_MACHINE_CORE.get());
        });
        helper.runAtTickTime(800, () -> {
            helper.assertTrue(out(machine).is(FarmItems.NANOCARBON.get()), "le cycle a repris et fini : " + out(machine));
            helper.succeed();
        });
    }

    /** la coque formee porte les objets du controleur ; la matiere versee par un flanc arrive dans sa case. */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void fabricatorShellTakesMatter(GameTestHelper helper) {
        PikoFabricatorBlockEntity machine = build(helper, FarmBlocks.STELLAR_MACHINE_CORE.get());
        helper.runAtTickTime(5, () -> {
            IItemHandler shell = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(new BlockPos(3, 2, 2)),
                    Direction.EAST);
            helper.assertTrue(shell != null, "la vitre est du fabricateur");
            ItemStack left = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(shell, new ItemStack(FarmItems.RAW_MATTER.get(), 16), false);
            helper.assertTrue(left.isEmpty(), "tout entre : " + left);
            helper.assertValueEqual(machine.items().getStackInSlot(PikoFabricatorBlockEntity.MATTER).getCount(), 16, "dans la case de matiere");
            helper.succeed();
        });
    }
}

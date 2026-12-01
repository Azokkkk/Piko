package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.disintegrator.DisintegratorBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DisintegratorGameTests {
    static final BlockPos MACHINE = new BlockPos(1, 1, 1);

    private DisintegratorGameTests() {}

    static DisintegratorBlockEntity place(GameTestHelper helper, BlockPos pos, boolean powered) {
        helper.setBlock(pos, FarmBlocks.DISINTEGRATOR.get());
        DisintegratorBlockEntity machine = (DisintegratorBlockEntity) helper.getBlockEntity(pos);
        if (powered) {
            machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored());
        }
        return machine;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void eightCobblestoneMakeOneMatter(GameTestHelper helper) {
        DisintegratorBlockEntity machine = place(helper, MACHINE, true);
        machine.items().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 8));
        helper.runAtTickTime(95, () -> helper.assertTrue(machine.items().getStackInSlot(1).isEmpty(), "trop tot pour la matiere"));
        helper.runAtTickTime(110, () -> {
            ItemStack out = machine.items().getStackInSlot(1);
            helper.assertTrue(out.is(FarmItems.RAW_MATTER.get()) && out.getCount() == 1, "1 matiere brute attendue, obtenu " + out);
            helper.assertTrue(machine.items().getStackInSlot(0).isEmpty(), "les 8 pierres doivent etre consommees");
            helper.assertTrue(machine.getEnergy().getEnergyStored() <= 10_000 - 2_000, "100 ticks a 20 FE/t");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void noEnergyNoWork(GameTestHelper helper) {
        DisintegratorBlockEntity machine = place(helper, MACHINE, false);
        machine.items().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 8));
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(machine.items().getStackInSlot(1).isEmpty(), "sans energie, pas de matiere");
            helper.assertValueEqual(machine.items().getStackInSlot(0).getCount(), 8, "les pierres restent");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sevenStonesAreNotEnough(GameTestHelper helper) {
        DisintegratorBlockEntity machine = place(helper, MACHINE, true);
        machine.items().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 7));
        helper.runAtTickTime(120, () -> {
            helper.assertTrue(machine.items().getStackInSlot(1).isEmpty(), "7 pierres ne font pas de matiere");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void capabilitiesOnAllFaces(GameTestHelper helper) {
        place(helper, MACHINE, false);
        BlockPos abs = helper.absolutePos(MACHINE);
        for (Direction side : Direction.values()) {
            var items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, abs, side);
            var energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, abs, side);
            helper.assertTrue(items != null && energy != null, "objets et energie sur la face " + side);
            helper.assertTrue(items.insertItem(0, new ItemStack(Items.COBBLESTONE), true).isEmpty(), "l'entree accepte la pierre par " + side);
            helper.assertTrue(items.insertItem(1, new ItemStack(Items.COBBLESTONE), true).getCount() == 1, "la sortie refuse l'insertion");
            helper.assertTrue(items.insertItem(0, new ItemStack(Items.DIAMOND), true).getCount() == 1, "l'entree refuse le diamant");
        }
        helper.succeed();
    }
}

package fr.piko.test;

import fr.piko.Piko;
import fr.piko.battery.BatteryBlock;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.block.MachineBlock;
import fr.piko.cable.CableBlock;
import fr.piko.generator.CombustionGeneratorBlockEntity;
import fr.piko.machine.ChargerBlockEntity;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.DataCableBlock;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.TerminalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Indicateurs visuels : cables sous tension, jauge des batteries, voyant des machines, cables de donnees, blocs emboites. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PoweredVisualsGameTests {
    private static final BlockPos LEFT = new BlockPos(0, 1, 1);
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);
    private static final BlockPos RIGHT = new BlockPos(2, 1, 1);

    /** Le cable s'allume quand le courant passe, et s'eteint une fois le generateur retire. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void cableGlowsOnlyWhileCurrentFlows(GameTestHelper helper) {
        helper.setBlock(LEFT, PikoBlocks.COMBUSTION_GENERATOR.get());
        helper.setBlock(CENTER, PikoBlocks.COPPER_CABLE.get());
        helper.setBlock(RIGHT, PikoBlocks.BASIC_BATTERY.get());
        CombustionGeneratorBlockEntity generator = helper.getBlockEntity(LEFT);
        generator.guiItems().setStackInSlot(0, new ItemStack(Items.COAL));
        helper.assertBlockProperty(CENTER, CableBlock.POWERED, false);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertBlockProperty(CENTER, CableBlock.POWERED, true))
                .thenExecute(() -> helper.setBlock(LEFT, Blocks.AIR))
                .thenWaitUntil(() -> helper.assertBlockProperty(CENTER, CableBlock.POWERED, false))
                .thenSucceed();
    }

    @GameTest(template = "empty")
    public static void batteryGaugeFollowsCharge(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.BASIC_BATTERY.get());
        BatteryBlockEntity battery = helper.getBlockEntity(CENTER);
        int capacity = battery.getEnergy().getMaxEnergyStored();
        helper.assertTrue(BatteryBlock.chargeLevel(0, capacity) == 0, "vide : 0 barre");
        helper.assertTrue(BatteryBlock.chargeLevel(1, capacity) == 1, "1 FE : 1 barre");
        helper.assertTrue(BatteryBlock.chargeLevel(capacity / 2, capacity) == 3, "moitie : 3 barres");
        helper.assertTrue(BatteryBlock.chargeLevel(capacity, capacity) == 5, "pleine : 5 barres");
        battery.getEnergy().setStored(capacity);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertBlockProperty(CENTER, BatteryBlock.CHARGE, 5))
                .thenExecute(() -> battery.getEnergy().setStored(0))
                .thenWaitUntil(() -> helper.assertBlockProperty(CENTER, BatteryBlock.CHARGE, 0))
                .thenSucceed();
    }

    /** Voyant vert : allume avec du courant en reserve, meme quand la machine n'a rien a faire. */
    @GameTest(template = "empty")
    public static void machineLedShowsPower(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(CENTER);
        crusher.getEnergy().setStored(1_000);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertBlockProperty(CENTER, MachineBlock.POWERED, true);
                    helper.assertBlockProperty(CENTER, MachineBlock.LIT, false);
                })
                .thenExecute(() -> crusher.getEnergy().setStored(0))
                .thenWaitUntil(() -> helper.assertBlockProperty(CENTER, MachineBlock.POWERED, false))
                .thenSucceed();
    }

    /** Le chargeur passe en mode « travail » (ecran anime) tant qu'il recharge un objet. */
    @GameTest(template = "empty")
    public static void chargerLightsUpWhileCharging(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CHARGER.get());
        ChargerBlockEntity charger = helper.getBlockEntity(CENTER);
        charger.getEnergy().setStored(charger.getEnergy().getMaxEnergyStored());
        charger.guiItems().setStackInSlot(0, new ItemStack(PikoItems.NOVA_HELMET.get()));
        helper.succeedWhen(() -> helper.assertBlockProperty(CENTER, MachineBlock.LIT, true));
    }

    /** Cables de donnees et lecteur s'allument avec l'ordinateur central, et s'eteignent s'il est casse. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void dataCablesFollowController(GameTestHelper helper) {
        helper.setBlock(LEFT, PikoBlocks.STORAGE_CONTROLLER.get());
        helper.setBlock(CENTER, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(RIGHT, PikoBlocks.DISK_DRIVE.get());
        StorageControllerBlockEntity controller = helper.getBlockEntity(LEFT);
        controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertBlockProperty(CENTER, DataCableBlock.POWERED, true);
                    helper.assertBlockProperty(RIGHT, MachineBlock.LIT, true);
                })
                .thenExecute(() -> helper.setBlock(LEFT, Blocks.AIR))
                .thenWaitUntil(() -> {
                    helper.assertBlockProperty(CENTER, DataCableBlock.POWERED, false);
                    helper.assertBlockProperty(RIGHT, MachineBlock.LIT, false);
                })
                .thenSucceed();
    }

    /**
     * Refonte : une machine au bati industriel sait qu'un bloc la couvre (son dessus se cache, son joint se montre), une autre machine, un
     * terminal ou un bloc plein, mais pas une torche ; un terminal s'emboite sur elle (MOUNTED). Retirer l'un defait l'assemblage.
     */
    @GameTest(template = "empty")
    public static void stackedBlocksDock(GameTestHelper helper) {
        BlockPos above = CENTER.above();
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        helper.assertBlockProperty(CENTER, MachineBlock.COVERED, false);
        helper.setBlock(above, PikoBlocks.ELECTRIC_FURNACE.get());
        helper.assertBlockProperty(CENTER, MachineBlock.COVERED, true);
        helper.setBlock(above, Blocks.STONE);
        helper.assertBlockProperty(CENTER, MachineBlock.COVERED, true);
        helper.setBlock(above, Blocks.TORCH);
        helper.assertBlockProperty(CENTER, MachineBlock.COVERED, false);
        helper.setBlock(above, Blocks.AIR);
        helper.assertBlockProperty(CENTER, MachineBlock.COVERED, false);
        // le terminal pose d'abord s'emboite quand l'ordinateur central arrive dessous, et se remet sur pied quand il part
        BlockPos terminal = RIGHT.above();
        helper.setBlock(terminal, PikoBlocks.TERMINAL.get());
        helper.assertBlockProperty(terminal, TerminalBlock.MOUNTED, false);
        helper.setBlock(RIGHT, PikoBlocks.STORAGE_CONTROLLER.get());
        helper.assertBlockProperty(terminal, TerminalBlock.MOUNTED, true);
        helper.assertBlockProperty(RIGHT, MachineBlock.COVERED, true);
        helper.setBlock(RIGHT, Blocks.STONE);
        helper.assertBlockProperty(terminal, TerminalBlock.MOUNTED, false);
        // l'assembleur moleculaire (sa chambre vitree monte jusqu'au bord) n'a pas de joint : un terminal y reste sur pied
        helper.assertTrue(!TerminalBlock.mountsOn(PikoBlocks.MOLECULAR_ASSEMBLER.get().defaultBlockState()), "pas d'emboitement sur l'assembleur");
        helper.assertTrue(TerminalBlock.mountsOn(PikoBlocks.DISK_DRIVE.get().defaultBlockState()), "emboitement sur le lecteur");
        helper.succeed();
    }
}

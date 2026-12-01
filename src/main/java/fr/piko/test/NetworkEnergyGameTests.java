package fr.piko.test;

import static fr.piko.test.EnergyDiskGameTests.energyDisk;
import static fr.piko.test.EnergyDiskGameTests.stored;
import static fr.piko.test.InventoryInterfaceGameTests.CABLE;
import static fr.piko.test.InventoryInterfaceGameTests.CONTROLLER;
import static fr.piko.test.InventoryInterfaceGameTests.DRIVE;
import static fr.piko.test.InventoryInterfaceGameTests.find;
import static fr.piko.test.InventoryInterfaceGameTests.network;

import fr.piko.Piko;
import fr.piko.battery.BatteryBlock;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.energy.FaceConfig;
import fr.piko.energy.FaceMode;
import fr.piko.energy.RelativeSide;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.EnergyAccessBlock;
import fr.piko.storage.MolecularAssemblerBlockEntity;
import fr.piko.storage.NetworkEnergy;
import fr.piko.storage.StorageControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * L'energie du reseau de stockage ({@link NetworkEnergy}) : un bloc relie (membre d'un reseau qui a un ordinateur central) nourrit les blocs du
 * reseau qui consomment et les machines qui le touchent, sans cable d'energie. Le reseau ordinateur (0,1,1), cable de donnees
 * (1,1,1), lecteur (2,1,1).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class NetworkEnergyGameTests {
    private static final BlockPos ABOVE = new BlockPos(1, 2, 1);

    private static StorageControllerBlockEntity controller(GameTestHelper helper) {
        return helper.getBlockEntity(CONTROLLER);
    }

    /**
     * Un cas de jeu : un assembleur moleculaire pose contre le reseau, sans cable d'energie, se remplit. Ici l'ordinateur central ne garde que
     * sa reserve : c'est le disque qui paie.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void assemblerAgainstTheNetworkFillsFromTheDisks(GameTestHelper helper) {
        network(helper, energyDisk(helper, 1_000_000));
        controller(helper).getEnergy().setStored(NetworkEnergy.CONTROLLER_KEEP);
        helper.setBlock(ABOVE, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(ABOVE);
        int full = assembler.getEnergy().getMaxEnergyStored();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(assembler.getEnergy().getEnergyStored() == full,
                        "l'assembleur se remplit sans cable : " + assembler.getEnergy().getEnergyStored()))
                .thenExecute(() -> helper.assertTrue(stored(helper) <= 1_000_000 - full, "le disque a paye : " + stored(helper)))
                .thenSucceed();
    }

    /**
     * Sans disque d'energie, la reserve de l'ordinateur central au-dela d'une minute de sa consommation nourrit l'assembleur ; l'ordinateur
     * garde sa minute et reste allume.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void controllerSpareFeedsTheAssembler(GameTestHelper helper) {
        network(helper);
        helper.setBlock(ABOVE, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(ABOVE);
        int full = assembler.getEnergy().getMaxEnergyStored();
        helper.assertTrue(StorageControllerBlockEntity.CAPACITY - NetworkEnergy.CONTROLLER_KEEP > full, "l'ordinateur plein a de quoi remplir l'assembleur");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(assembler.getEnergy().getEnergyStored() == full,
                        "l'assembleur se remplit sur la reserve de l'ordinateur : " + assembler.getEnergy().getEnergyStored()))
                .thenExecute(() -> {
                    StorageControllerBlockEntity controller = controller(helper);
                    helper.assertTrue(controller.isOnline(), "l'ordinateur reste allume");
                    helper.assertTrue(controller.getEnergy().getEnergyStored() >= NetworkEnergy.CONTROLLER_KEEP - 100 * StorageControllerBlockEntity.ENERGY_PER_TICK,
                            "il garde sa minute : " + controller.getEnergy().getEnergyStored());
                })
                .thenSucceed();
    }

    /** Une machine hors du reseau qui touche un bloc du reseau (ici le lecteur) est nourrie par lui. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void networkFeedsAMachineItTouches(GameTestHelper helper) {
        network(helper, energyDisk(helper, 1_000_000));
        BlockPos machine = DRIVE.above();
        helper.setBlock(machine, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(machine);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(crusher.getEnergy().getEnergyStored() == ProcessingMachineBlockEntity.CAPACITY,
                        "le broyeur contre le lecteur se remplit : " + crusher.getEnergy().getEnergyStored()))
                .thenSucceed();
    }

    /**
     * Pas de boucle : le reseau ne nourrit ni une batterie qui le touche par une face d'entree, ni un cable d'energie (et donc pas la machine au
     * bout du cable). Rien ne se cree : l'energie totale ne fait que baisser (l'ordinateur consomme).
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void networkNeverFeedsStoresOrEnergyCables(GameTestHelper helper) {
        network(helper, energyDisk(helper, 1_000_000));
        helper.setBlock(ABOVE, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.UP));
        BatteryBlockEntity battery = helper.getBlockEntity(ABOVE);
        BlockPos copper = CABLE.south(), machine = CABLE.south(2);
        helper.setBlock(copper, PikoBlocks.COPPER_CABLE.get());
        helper.setBlock(machine, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(machine);
        long[] start = new long[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            start[0] = total(helper, battery, crusher);
        }).thenIdle(60).thenExecute(() -> {
            helper.assertTrue(battery.getEnergy().getEnergyStored() == 0, "la batterie ne recoit rien du reseau : " + battery.getEnergy().getEnergyStored());
            helper.assertTrue(crusher.getEnergy().getEnergyStored() == 0, "le cable d'energie ne recoit rien : " + crusher.getEnergy().getEnergyStored());
            helper.assertTrue(total(helper, battery, crusher) <= start[0], "rien ne se cree : " + total(helper, battery, crusher) + " > " + start[0]);
        }).thenSucceed();
    }

    /**
     * Pas de boucle par l'acces d'energie : une batterie qui pousse dans un cote de l'acces se vide dans les disques (jusqu'a leur niveau,
     * presque rien pour un disque vide de 2 048 MFE), et le reseau ne la remplit pas de nouveau, meme si sa face est dans les deux sens.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void batteryEmptiesIntoTheAccessAndStaysEmpty(GameTestHelper helper) {
        network(helper, energyDisk(helper, PikoItems.ENERGY_DISK_2048M.get(), 0));
        helper.setBlock(ABOVE, PikoBlocks.ENERGY_ACCESS.get().defaultBlockState().setValue(EnergyAccessBlock.FACING, Direction.UP));
        BlockPos side = ABOVE.west();
        helper.setBlock(side, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        BatteryBlockEntity battery = helper.getBlockEntity(side);
        battery.setFaces(FaceConfig.DEFAULT.with(RelativeSide.FRONT, FaceMode.BOTH));
        battery.getEnergy().setStored(50_000);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(battery.getEnergy().getEnergyStored() <= 100, "la batterie se vide dans l'acces : "
                        + battery.getEnergy().getEnergyStored()))
                .thenExecute(() -> helper.assertTrue(stored(helper) >= 49_000, "le disque a recu l'energie : " + stored(helper)))
                .thenIdle(40)
                .thenExecute(() -> helper.assertTrue(battery.getEnergy().getEnergyStored() <= 100, "le reseau ne la remplit pas de nouveau : "
                        + battery.getEnergy().getEnergyStored()))
                .thenSucceed();
    }

    /**
     * Pas de boucle par un cable : la sortie d'un acces et l'entree du meme acces sur un meme cable de cuivre, une batterie dans les deux sens
     * sur ce cable. L'acces remplit la batterie jusqu'au niveau des disques, la batterie ne lui rend rien, puis plus rien ne passe : le cable
     * s'eteint. Sans ordinateur central (l'acces n'en a pas besoin), rien d'autre ne touche aux disques.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void accessAndBatteryOnOneCableDoNotChurn(GameTestHelper helper) {
        helper.setBlock(CABLE, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(DRIVE, PikoBlocks.DISK_DRIVE.get());
        ((fr.piko.storage.DiskDriveBlockEntity) helper.getBlockEntity(DRIVE)).disks()
                .setStackInSlot(0, energyDisk(helper, PikoItems.ENERGY_DISK_2048M.get(), 1_000_000));
        helper.setBlock(ABOVE, PikoBlocks.ENERGY_ACCESS.get().defaultBlockState().setValue(EnergyAccessBlock.FACING, Direction.UP));
        // la sortie (1,3,1) et l'entree est (2,2,1) de l'acces, reliees par du cuivre ; la batterie a l'ouest du premier cable
        BlockPos out = ABOVE.above(), corner = out.east(), in = ABOVE.east();
        for (BlockPos pos : new BlockPos[] {out, corner, in}) {
            helper.setBlock(pos, PikoBlocks.COPPER_CABLE.get());
        }
        BlockPos side = out.west();
        helper.setBlock(side, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        BatteryBlockEntity battery = helper.getBlockEntity(side);
        battery.setFaces(FaceConfig.DEFAULT.with(RelativeSide.FRONT, FaceMode.BOTH));
        long[] settled = new long[2];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(battery.getEnergy().getEnergyStored() > 0, "l'acces remplit la batterie"))
                .thenIdle(60)
                .thenExecute(() -> {
                    settled[0] = battery.getEnergy().getEnergyStored();
                    settled[1] = disks(helper);
                    // 1 000 000 FE sur 2 048 MFE : la batterie de 4 MFE s'arrete au meme niveau, 1 949 FE
                    helper.assertTrue(settled[0] <= 2_000, "jusqu'au niveau des disques seulement : " + settled[0]);
                    helper.assertTrue(settled[0] + settled[1] == 1_000_000, "rien ne se cree, rien ne se perd : " + (settled[0] + settled[1]));
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(battery.getEnergy().getEnergyStored() == settled[0] && disks(helper) == settled[1],
                            "plus rien ne bouge : " + battery.getEnergy().getEnergyStored() + " / " + disks(helper));
                    helper.assertFalse(helper.getBlockState(out).getValue(fr.piko.cable.CableBlock.POWERED), "le cable s'eteint : rien ne tourne");
                })
                .thenSucceed();
    }

    /**
     * L'interface pour les autres blocs (le chargeur sans fil) : depuis n'importe quel bloc du reseau, {@link NetworkEnergy#available} compte les
     * disques et la reserve des ordinateurs au-dela de leur minute ; {@link NetworkEnergy#extract} prend les disques d'abord, et une simulation
     * ne prend rien.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void otherBlocksDrawThroughOneEntryPoint(GameTestHelper helper) {
        network(helper, energyDisk(helper, 100_000));
        var level = helper.getLevel();
        BlockPos drive = helper.absolutePos(DRIVE);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(find(helper) != null && find(helper).isActive(), "reseau en ligne")).thenExecute(() -> {
            StorageControllerBlockEntity controller = controller(helper);
            long spare = Math.max(0, controller.getEnergy().getEnergyStored() - NetworkEnergy.CONTROLLER_KEEP);
            long disks = stored(helper);
            helper.assertTrue(NetworkEnergy.available(level, drive) == disks + spare, "disques et reserve : " + NetworkEnergy.available(level, drive));
            helper.assertTrue(NetworkEnergy.extract(level, drive, 1_000, true) == 1_000 && stored(helper) == disks, "une simulation ne prend rien");
            helper.assertTrue(NetworkEnergy.extract(level, drive, 1_000, false) == 1_000 && stored(helper) == disks - 1_000, "les disques d'abord");
            long all = NetworkEnergy.extract(level, drive, Long.MAX_VALUE, false);
            helper.assertTrue(all == disks - 1_000 + spare, "tout ce qu'il y a : " + all);
            helper.assertTrue(stored(helper) == 0 && controller.getEnergy().getEnergyStored() == NetworkEnergy.CONTROLLER_KEEP,
                    "les disques sont vides, l'ordinateur garde sa minute : " + controller.getEnergy().getEnergyStored());
            helper.assertTrue(NetworkEnergy.available(level, drive) == 0, "plus rien");
        }).thenSucceed();
    }

    /** L'energie des disques du reseau, meme sans ordinateur central (le reseau n'est alors pas « en ligne »). */
    private static long disks(GameTestHelper helper) {
        return NetworkEnergy.available(helper.getLevel(), helper.absolutePos(DRIVE));
    }

    private static long total(GameTestHelper helper, BatteryBlockEntity battery, ProcessingMachineBlockEntity crusher) {
        return stored(helper) + controller(helper).getEnergy().getEnergyStored() + battery.getEnergy().getEnergyStored()
                + crusher.getEnergy().getEnergyStored();
    }
}

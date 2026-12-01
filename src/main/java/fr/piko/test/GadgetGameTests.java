package fr.piko.test;

import fr.piko.Piko;
import fr.piko.block.MachineBlock;
import fr.piko.chem.ChemicalChamberBlockEntity;
import fr.piko.chem.ElectrolyzerBlockEntity;
import fr.piko.fluid.PikoFluid;
import fr.piko.item.AnalyzerItem;
import fr.piko.item.PortableBatteryItem;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.api.machine.UpgradeMath;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.reactor.ReactorControllerBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.ExporterBlockEntity;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TransferBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Analyseur, ameliorations d'ejection et de capacite, batterie portable, deuterium, disques de liquides. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class GadgetGameTests {

    /** L'analyseur lit un reservoir : son nom, puis le liquide et sa quantite. */
    @GameTest(template = "empty")
    public static void analyzerReadsTank(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), PikoBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(new BlockPos(1, 1, 1));
        tank.tank().fill(new FluidStack(Fluids.WATER, 5_000), IFluidHandler.FluidAction.EXECUTE);
        var lines = AnalyzerItem.read(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)));
        helper.assertTrue(lines.size() >= 2, "au moins le nom et le reservoir");
        helper.assertTrue(lines.stream().anyMatch(line -> line.getString().contains("5")), "la quantite apparait : " + lines);
        helper.succeed();
    }

    /** Broyeur avec ejection : les 2 poudres d'un minerai partent seules dans le coffre voisin. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void ejectUpgradePushesOutput(GameTestHelper helper) {
        BlockPos crusherPos = new BlockPos(1, 1, 1);
        helper.setBlock(crusherPos, PikoBlocks.CRUSHER.get());
        helper.setBlock(new BlockPos(2, 1, 1), Blocks.CHEST);
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(crusherPos);
        crusher.getEnergy().setStored(crusher.getEnergy().getMaxEnergyStored());
        crusher.guiItems().setStackInSlot(0, new ItemStack(Items.IRON_ORE));
        crusher.guiItems().setStackInSlot(crusher.kind().ejectSlot(), new ItemStack(PikoItems.EJECT_UPGRADE.get()));
        ChestBlockEntity chest = helper.getBlockEntity(new BlockPos(2, 1, 1));
        helper.succeedWhen(() -> {
            crusher.getEnergy().setStored(crusher.getEnergy().getMaxEnergyStored());
            helper.assertTrue(chest.countItem(PikoItems.IRON_DUST.get()) == 2, "2 poudres de fer dans le coffre : " + chest.countItem(PikoItems.IRON_DUST.get()));
            helper.assertTrue(crusher.guiItems().getStackInSlot(crusher.kind().outputSlot()).isEmpty(), "la sortie est vide");
        });
    }

    /** Deux ameliorations de capacite : la reserve passe a 4 fois sa taille. */
    @GameTest(template = "empty")
    public static void capacityUpgradeGrowsBuffer(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), PikoBlocks.ELECTRIC_FURNACE.get());
        ProcessingMachineBlockEntity furnace = helper.getBlockEntity(new BlockPos(1, 1, 1));
        furnace.guiItems().setStackInSlot(furnace.kind().capacitySlot(), new ItemStack(PikoItems.CAPACITY_UPGRADE.get(), 2));
        helper.succeedWhen(() -> helper.assertTrue(furnace.getEnergy().getMaxEnergyStored()
                == UpgradeMath.capacity(ProcessingMachineBlockEntity.CAPACITY, 2), "reserve x4 : " + furnace.getEnergy().getMaxEnergyStored()));
    }

    /**
     * Huit ameliorations de vitesse : le four electrique cuit en 10 ticks au lieu de 100, a 200 FE/t. L'energie d'une cuisson ne change pas
     * (2 000 FE). Un four sans amelioration, a cote, n'a pas fini.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void eightSpeedUpgradesCookTenTimesFaster(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), PikoBlocks.ELECTRIC_FURNACE.get());
        helper.setBlock(new BlockPos(3, 1, 1), PikoBlocks.ELECTRIC_FURNACE.get());
        ProcessingMachineBlockEntity fast = helper.getBlockEntity(new BlockPos(1, 1, 1));
        ProcessingMachineBlockEntity slow = helper.getBlockEntity(new BlockPos(3, 1, 1));
        for (ProcessingMachineBlockEntity furnace : List.of(fast, slow)) {
            furnace.getEnergy().setStored(furnace.getEnergy().getMaxEnergyStored());
            furnace.guiItems().setStackInSlot(0, new ItemStack(Items.RAW_IRON));
        }
        fast.guiItems().setStackInSlot(fast.kind().speedSlot(), new ItemStack(PikoItems.SPEED_UPGRADE.get(), 8));
        helper.runAtTickTime(20, () -> {
            helper.assertTrue(fast.guiItems().getStackInSlot(fast.kind().outputSlot()).is(Items.IRON_INGOT), "le four rapide a cuit le fer");
            int used = fast.getEnergy().getMaxEnergyStored() - fast.getEnergy().getEnergyStored();
            helper.assertTrue(used == 10 * 200, "10 ticks a 200 FE/t : " + used + " FE");
            helper.assertTrue(slow.guiItems().getStackInSlot(slow.kind().outputSlot()).isEmpty(), "le four sans amelioration cuit encore");
            helper.succeed();
        });
    }

    /** Batterie portable allumee : elle recharge le terminal sans fil range dans l'inventaire. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void portableBatteryChargesInventory(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack battery = new ItemStack(PikoItems.ADVANCED_PORTABLE_BATTERY.get());
        battery.set(PikoDataComponents.ENERGY.get(), 1_000_000);
        battery.set(PikoDataComponents.ACTIVE.get(), true);
        ItemStack terminal = new ItemStack(PikoItems.WIRELESS_TERMINAL.get());
        player.getInventory().setItem(0, battery);
        player.getInventory().setItem(5, terminal);
        helper.succeedWhen(() -> {
            battery.inventoryTick(helper.getLevel(), player, 0, true);
            helper.assertTrue(terminal.getOrDefault(PikoDataComponents.ENERGY.get(), 0) > 0, "le terminal se recharge");
            helper.assertTrue(PortableBatteryItem.energy(battery) < 1_000_000, "la batterie se vide d'autant");
        });
    }

    /** Eau lourde dans l'electrolyseur : du deuterium au lieu de l'hydrogene. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void heavyWaterMakesDeuterium(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), PikoBlocks.ELECTROLYZER.get());
        ElectrolyzerBlockEntity electrolyzer = helper.getBlockEntity(new BlockPos(1, 1, 1));
        electrolyzer.getEnergy().setStored(40_000);
        electrolyzer.water().fill(PikoFluids.get(PikoFluid.HEAVY_WATER).stack(1_000), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> helper.assertTrue(PikoFluids.of(electrolyzer.hydrogen().getFluid()) == PikoFluid.DEUTERIUM
                && electrolyzer.hydrogen().getFluidAmount() >= 100, "du deuterium sort de l'electrolyseur"));
    }

    /** Injecteur : cellule de fusion + 500 mB de deuterium = cellule au deuterium. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void injectorMakesDeuteriumCell(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), PikoBlocks.CHEMICAL_INJECTOR.get());
        ChemicalChamberBlockEntity injector = helper.getBlockEntity(new BlockPos(1, 1, 1));
        injector.getEnergy().setStored(80_000);
        injector.guiItems().setStackInSlot(ChemicalChamberBlockEntity.INPUT, new ItemStack(PikoItems.FUSION_CELL.get()));
        injector.gas().fill(PikoFluids.get(PikoFluid.DEUTERIUM).stack(500), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            helper.assertTrue(injector.guiItems().getStackInSlot(ChemicalChamberBlockEntity.OUTPUT).is(PikoItems.DEUTERIUM_FUSION_CELL.get()),
                    "la cellule au deuterium sort");
            helper.assertTrue(injector.gas().isEmpty(), "500 mB de deuterium par cellule");
        });
    }

    /** Une cellule au deuterium : 3 000 FE/t pendant 60 secondes. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void reactorBurnsDeuteriumCell(GameTestHelper helper) {
        BlockPos center = new BlockPos(2, 2, 2);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            helper.setBlock(pos, PikoBlocks.REACTOR_CASING.get());
        }
        helper.setBlock(center, Blocks.AIR);
        helper.setBlock(new BlockPos(2, 2, 1), PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(new BlockPos(2, 2, 1));
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.DEUTERIUM_FUSION_CELL.get()));
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isRunning(), "la cellule brule");
            helper.assertTrue(reactor.rate() == fr.piko.PikoConfig.REACTOR_BASE_FE_PER_TICK.get() * 3 / 2, "x1,5 : " + reactor.rate());
            helper.assertTrue(reactor.cellTicks() == ReactorControllerBlockEntity.TICKS_PER_CELL * 2, "deux fois plus longue");
        });
    }

    /** Disque de liquides : l'importeur vide un reservoir dans le reseau, l'exportateur en remplit un autre. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fluidDisksStoreAndMoveFluids(GameTestHelper helper) {
        BlockPos controllerPos = new BlockPos(0, 1, 1), cable = new BlockPos(1, 1, 1), drivePos = new BlockPos(2, 1, 1);
        helper.setBlock(controllerPos, PikoBlocks.STORAGE_CONTROLLER.get());
        helper.setBlock(cable, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(drivePos, PikoBlocks.DISK_DRIVE.get());
        helper.<StorageControllerBlockEntity>getBlockEntity(controllerPos).getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        helper.<DiskDriveBlockEntity>getBlockEntity(drivePos).disks().setStackInSlot(0, new ItemStack(PikoItems.FLUID_DISK_64.get()));

        BlockPos importer = cable.above();
        helper.setBlock(importer, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(importer.above(), PikoBlocks.TANK.get());
        TankBlockEntity source = helper.getBlockEntity(importer.above());
        source.tank().fill(new FluidStack(Fluids.LAVA, 5_000), IFluidHandler.FluidAction.EXECUTE);

        BlockPos exporter = controllerPos.above();
        helper.setBlock(exporter, PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(exporter.above(), PikoBlocks.TANK.get());
        helper.<ExporterBlockEntity>getBlockEntity(exporter).filter().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET));
        TankBlockEntity target = helper.getBlockEntity(exporter.above());

        helper.succeedWhen(() -> {
            StorageNetwork network = StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(cable));
            helper.assertTrue(network != null && network.fluidCapacity() == 64_000, "un disque de 64 B");
            helper.assertTrue(source.tank().isEmpty(), "l'importeur vide le reservoir");
            helper.assertTrue(target.tank().getFluidAmount() == 5_000, "l'exportateur remplit l'autre : " + target.tank().getFluidAmount());
        });
    }
}

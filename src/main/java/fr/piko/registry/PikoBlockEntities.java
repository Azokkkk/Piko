package fr.piko.registry;

import fr.piko.forge.CastingTableBlockEntity;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.forge.ForgeControllerBlockEntity;
import fr.piko.forge.ForgeDrainBlockEntity;
import fr.piko.forge.InductionHeaterBlockEntity;
import fr.piko.Piko;
import fr.piko.armor.ModificationStationBlockEntity;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.crafting.EngineeringTableBlockEntity;
import fr.piko.generator.CombustionGeneratorBlockEntity;
import fr.piko.generator.GeothermalGeneratorBlockEntity;
import fr.piko.generator.SolarPanelBlockEntity;
import fr.piko.machine.ChargerBlockEntity;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.pipe.FluidPipeBlockEntity;
import fr.piko.pipe.ItemPipeBlockEntity;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.reactor.ReactorControllerBlockEntity;
import fr.piko.reactor.ReactorPortBlockEntity;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.ExporterBlockEntity;
import fr.piko.storage.ImporterBlockEntity;
import fr.piko.storage.StorageControllerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PikoBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Piko.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CombustionGeneratorBlockEntity>> COMBUSTION_GENERATOR =
            BLOCK_ENTITIES.register("combustion_generator", () -> BlockEntityType.Builder.of(CombustionGeneratorBlockEntity::new,
                    PikoBlocks.COMBUSTION_GENERATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL =
            BLOCK_ENTITIES.register("solar_panel", () -> BlockEntityType.Builder.of(SolarPanelBlockEntity::new,
                    // tous les SolarPanelBlock du registre des blocs, ceux de Piko comme ceux des addons
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                            .filter(block -> block instanceof fr.piko.generator.SolarPanelBlock).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeothermalGeneratorBlockEntity>> GEOTHERMAL_GENERATOR =
            BLOCK_ENTITIES.register("geothermal_generator", () -> BlockEntityType.Builder.of(GeothermalGeneratorBlockEntity::new,
                    PikoBlocks.GEOTHERMAL_GENERATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BatteryBlockEntity>> BATTERY =
            BLOCK_ENTITIES.register("battery", () -> BlockEntityType.Builder.of(BatteryBlockEntity::new,
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                            .filter(block -> block instanceof fr.piko.battery.BatteryBlock).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessingMachineBlockEntity>> PROCESSING_MACHINE =
            // tous les ProcessingMachineBlock du registre des blocs, ceux de Piko comme ceux des addons
            BLOCK_ENTITIES.register("processing_machine", () -> BlockEntityType.Builder.of(ProcessingMachineBlockEntity::new,
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                            .filter(block -> block instanceof fr.piko.machine.ProcessingMachineBlock)
                            .toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChargerBlockEntity>> CHARGER =
            BLOCK_ENTITIES.register("charger", () -> BlockEntityType.Builder.of(ChargerBlockEntity::new,
                    PikoBlocks.CHARGER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ModificationStationBlockEntity>> MODIFICATION_STATION =
            BLOCK_ENTITIES.register("modification_station", () -> BlockEntityType.Builder.of(ModificationStationBlockEntity::new,
                    PikoBlocks.MODIFICATION_STATION.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StorageControllerBlockEntity>> STORAGE_CONTROLLER =
            BLOCK_ENTITIES.register("storage_controller", () -> BlockEntityType.Builder.of(StorageControllerBlockEntity::new,
                    PikoBlocks.STORAGE_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DiskDriveBlockEntity>> DISK_DRIVE =
            BLOCK_ENTITIES.register("disk_drive", () -> BlockEntityType.Builder.of(DiskDriveBlockEntity::new,
                    PikoBlocks.DISK_DRIVE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ImporterBlockEntity>> IMPORTER =
            BLOCK_ENTITIES.register("importer", () -> BlockEntityType.Builder.of(ImporterBlockEntity::new,
                    PikoBlocks.IMPORTER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExporterBlockEntity>> EXPORTER =
            BLOCK_ENTITIES.register("exporter", () -> BlockEntityType.Builder.of(ExporterBlockEntity::new,
                    PikoBlocks.EXPORTER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.EnergyAccessBlockEntity>> ENERGY_ACCESS =
            BLOCK_ENTITIES.register("energy_access", () -> BlockEntityType.Builder.of(fr.piko.storage.EnergyAccessBlockEntity::new,
                    PikoBlocks.ENERGY_ACCESS.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.WirelessChargerBlockEntity>> WIRELESS_CHARGER =
            BLOCK_ENTITIES.register("wireless_charger", () -> BlockEntityType.Builder.of(fr.piko.storage.WirelessChargerBlockEntity::new,
                    PikoBlocks.WIRELESS_CHARGER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.WirelessAccessPointBlockEntity>> WIRELESS_ACCESS_POINT =
            BLOCK_ENTITIES.register("wireless_access_point", () -> BlockEntityType.Builder.of(fr.piko.storage.WirelessAccessPointBlockEntity::new,
                    PikoBlocks.WIRELESS_ACCESS_POINT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.InventoryInterfaceBlockEntity>> INVENTORY_INTERFACE =
            BLOCK_ENTITIES.register("inventory_interface", () -> BlockEntityType.Builder.of(fr.piko.storage.InventoryInterfaceBlockEntity::new,
                    PikoBlocks.INVENTORY_INTERFACE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReactorControllerBlockEntity>> REACTOR_CONTROLLER =
            BLOCK_ENTITIES.register("reactor_controller", () -> BlockEntityType.Builder.of(ReactorControllerBlockEntity::new,
                    PikoBlocks.REACTOR_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReactorPortBlockEntity>> REACTOR_PORT =
            BLOCK_ENTITIES.register("reactor_port", () -> BlockEntityType.Builder.of(ReactorPortBlockEntity::new,
                    PikoBlocks.REACTOR_PORT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ItemPipeBlockEntity>> ITEM_PIPE =
            BLOCK_ENTITIES.register("item_pipe", () -> BlockEntityType.Builder.of(ItemPipeBlockEntity::new,
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                            .filter(block -> block instanceof fr.piko.pipe.ItemPipeBlock).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeBlockEntity>> FLUID_PIPE =
            BLOCK_ENTITIES.register("fluid_pipe", () -> BlockEntityType.Builder.of(FluidPipeBlockEntity::new,
                    net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream()
                            .filter(block -> block instanceof fr.piko.pipe.FluidPipeBlock).toArray(net.minecraft.world.level.block.Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TankBlockEntity>> TANK =
            BLOCK_ENTITIES.register("tank", () -> BlockEntityType.Builder.of(TankBlockEntity::new, PikoBlocks.TANK.get(),
                    PikoBlocks.GAS_TANK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EngineeringTableBlockEntity>> ENGINEERING_TABLE =
            BLOCK_ENTITIES.register("engineering_table", () -> BlockEntityType.Builder.of(EngineeringTableBlockEntity::new,
                    PikoBlocks.ENGINEERING_TABLE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ForgeControllerBlockEntity>> FORGE_CONTROLLER =
            BLOCK_ENTITIES.register("forge_controller", () -> BlockEntityType.Builder.of(ForgeControllerBlockEntity::new,
                    PikoBlocks.FORGE_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ForgeDrainBlockEntity>> FORGE_DRAIN =
            BLOCK_ENTITIES.register("forge_drain", () -> BlockEntityType.Builder.of(ForgeDrainBlockEntity::new,
                    PikoBlocks.FORGE_DRAIN.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InductionHeaterBlockEntity>> INDUCTION_HEATER =
            BLOCK_ENTITIES.register("induction_heater", () -> BlockEntityType.Builder.of(InductionHeaterBlockEntity::new,
                    PikoBlocks.INDUCTION_HEATER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InfusionAltarBlockEntity>> INFUSION_ALTAR =
            BLOCK_ENTITIES.register("infusion_altar", () -> BlockEntityType.Builder.of(InfusionAltarBlockEntity::new,
                    PikoBlocks.INFUSION_ALTAR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CastingTableBlockEntity>> CASTING_TABLE =
            BLOCK_ENTITIES.register("casting_table", () -> BlockEntityType.Builder.of(CastingTableBlockEntity::new,
                    PikoBlocks.CASTING_TABLE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.reactor.PlasmaPortBlockEntity>> PLASMA_PORT =
            BLOCK_ENTITIES.register("plasma_port", () -> BlockEntityType.Builder.of(fr.piko.reactor.PlasmaPortBlockEntity::new,
                    PikoBlocks.PLASMA_PORT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.machine.DistillerBlockEntity>> DISTILLER =
            BLOCK_ENTITIES.register("distiller", () -> BlockEntityType.Builder.of(fr.piko.machine.DistillerBlockEntity::new,
                    PikoBlocks.DISTILLER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.CraftingProcessorBlockEntity>> CRAFTING_PROCESSOR =
            BLOCK_ENTITIES.register("crafting_processor", () -> BlockEntityType.Builder.of(fr.piko.storage.CraftingProcessorBlockEntity::new,
                    PikoBlocks.CRAFTING_PROCESSOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.PatternEncoderBlockEntity>> PATTERN_ENCODER =
            BLOCK_ENTITIES.register("pattern_encoder", () -> BlockEntityType.Builder.of(fr.piko.storage.PatternEncoderBlockEntity::new,
                    PikoBlocks.PATTERN_ENCODER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.PatternProviderBlockEntity>> PATTERN_PROVIDER =
            BLOCK_ENTITIES.register("pattern_provider", () -> BlockEntityType.Builder.of(fr.piko.storage.PatternProviderBlockEntity::new,
                    PikoBlocks.PATTERN_PROVIDER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.CraftingCoreBlockEntity>> CRAFTING_CORE =
            BLOCK_ENTITIES.register("crafting_core", () -> BlockEntityType.Builder.of(fr.piko.storage.CraftingCoreBlockEntity::new,
                    PikoBlocks.CRAFTING_CORE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.CraftingMonitorBlockEntity>> CRAFTING_MONITOR =
            BLOCK_ENTITIES.register("crafting_monitor", () -> BlockEntityType.Builder.of(fr.piko.storage.CraftingMonitorBlockEntity::new,
                    PikoBlocks.CRAFTING_MONITOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.CraftingTerminalBlockEntity>> CRAFTING_TERMINAL =
            BLOCK_ENTITIES.register("crafting_terminal", () -> BlockEntityType.Builder.of(fr.piko.storage.CraftingTerminalBlockEntity::new,
                    PikoBlocks.CRAFTING_TERMINAL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.MolecularAssemblerBlockEntity>> MOLECULAR_ASSEMBLER =
            BLOCK_ENTITIES.register("molecular_assembler", () -> BlockEntityType.Builder.of(fr.piko.storage.MolecularAssemblerBlockEntity::new,
                    PikoBlocks.MOLECULAR_ASSEMBLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.storage.StockKeeperBlockEntity>> STOCK_KEEPER =
            BLOCK_ENTITIES.register("stock_keeper", () -> BlockEntityType.Builder.of(fr.piko.storage.StockKeeperBlockEntity::new,
                    PikoBlocks.STOCK_KEEPER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.chem.PumpBlockEntity>> PUMP =
            BLOCK_ENTITIES.register("pump", () -> BlockEntityType.Builder.of(fr.piko.chem.PumpBlockEntity::new, PikoBlocks.PUMP.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.chem.ElectrolyzerBlockEntity>> ELECTROLYZER =
            BLOCK_ENTITIES.register("electrolyzer", () -> BlockEntityType.Builder.of(fr.piko.chem.ElectrolyzerBlockEntity::new,
                    PikoBlocks.ELECTROLYZER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.chem.GasGeneratorBlockEntity>> HYDROGEN_GENERATOR =
            BLOCK_ENTITIES.register("hydrogen_generator", () -> BlockEntityType.Builder.of(fr.piko.chem.GasGeneratorBlockEntity::hydrogen,
                    PikoBlocks.HYDROGEN_GENERATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.chem.GasGeneratorBlockEntity>> STEAM_TURBINE =
            BLOCK_ENTITIES.register("steam_turbine", () -> BlockEntityType.Builder.of(fr.piko.chem.GasGeneratorBlockEntity::turbine,
                    PikoBlocks.STEAM_TURBINE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.chem.ChemicalChamberBlockEntity>> CHEMICAL_INJECTOR =
            BLOCK_ENTITIES.register("chemical_injector", () -> BlockEntityType.Builder.of(fr.piko.chem.ChemicalChamberBlockEntity::injector,
                    PikoBlocks.CHEMICAL_INJECTOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.chem.ChemicalChamberBlockEntity>> NEBULA_DISSOLVER =
            BLOCK_ENTITIES.register("nebula_dissolver", () -> BlockEntityType.Builder.of(fr.piko.chem.ChemicalChamberBlockEntity::dissolver,
                    PikoBlocks.NEBULA_DISSOLVER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.reactor.ThermalPortBlockEntity>> THERMAL_PORT =
            BLOCK_ENTITIES.register("thermal_port", () -> BlockEntityType.Builder.of(fr.piko.reactor.ThermalPortBlockEntity::new,
                    PikoBlocks.THERMAL_PORT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.stellaria.StellarPortalControllerBlockEntity>>
            STELLAR_PORTAL_CONTROLLER = BLOCK_ENTITIES.register("stellar_portal_controller", () -> BlockEntityType.Builder.of(
                    fr.piko.stellaria.StellarPortalControllerBlockEntity::new, PikoBlocks.STELLAR_PORTAL_CONTROLLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<fr.piko.stellaria.TeleporterBlockEntity>> TELEPORTER =
            BLOCK_ENTITIES.register("teleporter", () -> BlockEntityType.Builder.of(fr.piko.stellaria.TeleporterBlockEntity::new,
                    PikoBlocks.TELEPORTER.get()).build(null));

    private PikoBlockEntities() {}
}

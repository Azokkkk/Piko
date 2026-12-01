package fr.piko.registry;

import fr.piko.api.pipe.PipeTier;
import fr.piko.api.energy.PikoEnergyBlocks;
import fr.piko.energy.PikoTiers;
import fr.piko.forge.ForgeBlocks;
import net.minecraft.world.level.block.TransparentBlock;
import fr.piko.Piko;
import fr.piko.armor.ModificationStationBlock;
import fr.piko.battery.BatteryBlock;
import fr.piko.block.MachineBlock;
import fr.piko.cable.CableBlock;
import fr.piko.crafting.EngineeringTableBlock;
import fr.piko.generator.GeothermalGeneratorBlock;
import fr.piko.generator.SolarPanelBlock;
import fr.piko.api.machine.MachineType;
import fr.piko.machine.PikoMachineTypes;
import net.neoforged.neoforge.registries.DeferredHolder;
import fr.piko.api.machine.PikoMachines;
import fr.piko.machine.ProcessingMachineBlock;
import fr.piko.pipe.FluidPipeBlock;
import fr.piko.pipe.ItemPipeBlock;
import fr.piko.pipe.TankBlock;
import fr.piko.reactor.ReactorControllerBlock;
import fr.piko.reactor.ReactorGlassBlock;
import fr.piko.reactor.ReactorPartBlock;
import fr.piko.reactor.ReactorPortBlock;
import fr.piko.storage.DataCableBlock;
import fr.piko.storage.NetworkMachineBlock;
import fr.piko.storage.TerminalBlock;
import fr.piko.storage.TransferBlock;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PikoBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Piko.MOD_ID);

    // Minerais
    public static final DeferredBlock<DropExperienceBlock> STELLARITE_ORE = BLOCKS.register("stellarite_ore",
            () -> new DropExperienceBlock(ConstantInt.of(0), BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_STELLARITE_ORE = BLOCKS.register("deepslate_stellarite_ore",
            () -> new DropExperienceBlock(ConstantInt.of(0), BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_IRON_ORE)));
    public static final DeferredBlock<DropExperienceBlock> NEBULA_ORE = BLOCKS.register("nebula_ore",
            () -> new DropExperienceBlock(UniformInt.of(3, 7), BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)));

    // Blocs de metal
    public static final DeferredBlock<Block> STELLARITE_BLOCK = BLOCKS.registerSimpleBlock("stellarite_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK));
    public static final DeferredBlock<Block> STEEL_BLOCK = BLOCKS.registerSimpleBlock("steel_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK));

    // Generateurs
    public static final DeferredBlock<MachineBlock> COMBUSTION_GENERATOR = BLOCKS.register("combustion_generator",
            () -> new MachineBlock(machineProperties(), PikoBlockEntities.COMBUSTION_GENERATOR));
    public static final DeferredBlock<SolarPanelBlock> SOLAR_PANEL = BLOCKS.register("solar_panel",
            () -> (SolarPanelBlock) PikoEnergyBlocks.solarPanel(PikoTiers.BASIC_SOLAR, machineProperties().noOcclusion()));
    public static final DeferredBlock<SolarPanelBlock> ADVANCED_SOLAR_PANEL = BLOCKS.register("advanced_solar_panel",
            () -> (SolarPanelBlock) PikoEnergyBlocks.solarPanel(PikoTiers.ADVANCED_SOLAR, machineProperties().noOcclusion()));
    public static final DeferredBlock<GeothermalGeneratorBlock> GEOTHERMAL_GENERATOR = BLOCKS.register("geothermal_generator",
            () -> new GeothermalGeneratorBlock(machineProperties()));

    // Cables
    public static final DeferredBlock<CableBlock> COPPER_CABLE = BLOCKS.register("copper_cable",
            () -> (CableBlock) PikoEnergyBlocks.cable(PikoTiers.COPPER_CABLE, cableProperties()));
    public static final DeferredBlock<CableBlock> STEEL_CABLE = BLOCKS.register("steel_cable",
            () -> (CableBlock) PikoEnergyBlocks.cable(PikoTiers.STEEL_CABLE, cableProperties()));
    public static final DeferredBlock<CableBlock> COSMIC_CABLE = BLOCKS.register("cosmic_cable",
            () -> (CableBlock) PikoEnergyBlocks.cable(PikoTiers.COSMIC_CABLE, cableProperties().lightLevel(state -> 4)));
    public static final DeferredBlock<CableBlock> STELLAR_CABLE = BLOCKS.register("stellar_cable",
            () -> (CableBlock) PikoEnergyBlocks.cable(PikoTiers.STELLAR_CABLE, cableProperties().lightLevel(state -> 6)));

    // Batteries
    public static final DeferredBlock<BatteryBlock> BASIC_BATTERY = BLOCKS.register("basic_battery",
            () -> (BatteryBlock) PikoEnergyBlocks.battery(PikoTiers.BASIC_BATTERY, machineProperties()));
    public static final DeferredBlock<BatteryBlock> ADVANCED_BATTERY = BLOCKS.register("advanced_battery",
            () -> (BatteryBlock) PikoEnergyBlocks.battery(PikoTiers.ADVANCED_BATTERY, machineProperties()));
    public static final DeferredBlock<BatteryBlock> COSMIC_BATTERY = BLOCKS.register("cosmic_battery",
            () -> (BatteryBlock) PikoEnergyBlocks.battery(PikoTiers.COSMIC_BATTERY, machineProperties().lightLevel(state -> 6)));

    // Machines
    public static final DeferredBlock<ProcessingMachineBlock> CRUSHER = machine(PikoMachineTypes.CRUSHER);
    public static final DeferredBlock<ProcessingMachineBlock> PURIFIER = machine(PikoMachineTypes.PURIFIER);
    public static final DeferredBlock<ProcessingMachineBlock> ELECTRIC_FURNACE = machine(PikoMachineTypes.ELECTRIC_FURNACE);
    public static final DeferredBlock<ProcessingMachineBlock> ALLOY_SMELTER = machine(PikoMachineTypes.ALLOY_SMELTER);
    public static final DeferredBlock<ProcessingMachineBlock> ELECTRIC_PRESS = machine(PikoMachineTypes.ELECTRIC_PRESS);
    public static final DeferredBlock<ProcessingMachineBlock> CIRCUIT_ASSEMBLER = machine(PikoMachineTypes.CIRCUIT_ASSEMBLER);
    public static final DeferredBlock<ProcessingMachineBlock> TRANSMUTER = machine(PikoMachineTypes.TRANSMUTER);
    // Forge Stellaire
    public static final DeferredBlock<Block> FORGE_BRICKS = BLOCKS.registerSimpleBlock("forge_bricks",
            BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_BRICKS).strength(3f, 9f));
    public static final DeferredBlock<TransparentBlock> FORGE_GLASS = BLOCKS.register("forge_glass",
            () -> new TransparentBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).strength(1.5f, 9f)));
    public static final DeferredBlock<ForgeBlocks.Controller> FORGE_CONTROLLER = BLOCKS.register("forge_controller",
            () -> new ForgeBlocks.Controller(machineProperties()));
    public static final DeferredBlock<ForgeBlocks.Drain> FORGE_DRAIN = BLOCKS.register("forge_drain",
            () -> new ForgeBlocks.Drain(machineProperties()));
    public static final DeferredBlock<ForgeBlocks.Heater> INDUCTION_HEATER = BLOCKS.register("induction_heater",
            () -> new ForgeBlocks.Heater(machineProperties().lightLevel(state -> state.getValue(ForgeBlocks.Heater.LIT) ? 12 : 0)));
    public static final DeferredBlock<MachineBlock> INFUSION_ALTAR = BLOCKS.register("infusion_altar",
            () -> new MachineBlock(machineProperties().noOcclusion().lightLevel(state -> state.getValue(MachineBlock.LIT) ? 10 : 4),
                    PikoBlockEntities.INFUSION_ALTAR));
    public static final DeferredBlock<MachineBlock> CASTING_TABLE = BLOCKS.register("casting_table",
            () -> new MachineBlock(machineProperties().noOcclusion(), PikoBlockEntities.CASTING_TABLE));
    public static final DeferredBlock<EngineeringTableBlock> ENGINEERING_TABLE = BLOCKS.register("engineering_table",
            () -> new EngineeringTableBlock(machineProperties()));

    // Minerais du Nether et de l'End
    public static final DeferredBlock<DropExperienceBlock> ORICHALCUM_ORE = BLOCKS.register("orichalcum_ore",
            () -> new DropExperienceBlock(UniformInt.of(0, 2), BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_QUARTZ_ORE)));
    public static final DeferredBlock<DropExperienceBlock> ASTRALITE_ORE = BLOCKS.register("astralite_ore",
            () -> new DropExperienceBlock(UniformInt.of(3, 7), BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE)
                    .strength(4.5f, 9f).requiresCorrectToolForDrops().lightLevel(state -> 5)));
    public static final DeferredBlock<Block> ORICHALCUM_BLOCK = BLOCKS.registerSimpleBlock("orichalcum_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.GOLD_BLOCK));
    public static final DeferredBlock<Block> ASTRALITE_BLOCK = BLOCKS.registerSimpleBlock("astralite_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK).lightLevel(state -> 8));
    public static final DeferredBlock<MachineBlock> CHARGER = BLOCKS.register("charger",
            () -> new MachineBlock(machineProperties(), PikoBlockEntities.CHARGER));

    // Armure
    public static final DeferredBlock<ModificationStationBlock> MODIFICATION_STATION = BLOCKS.register("modification_station",
            () -> new ModificationStationBlock(machineProperties().noOcclusion()));

    // Stockage informatique
    public static final DeferredBlock<NetworkMachineBlock> STORAGE_CONTROLLER = BLOCKS.register("storage_controller",
            () -> new NetworkMachineBlock(machineProperties(), PikoBlockEntities.STORAGE_CONTROLLER));
    public static final DeferredBlock<NetworkMachineBlock> DISK_DRIVE = BLOCKS.register("disk_drive",
            () -> new NetworkMachineBlock(machineProperties(), PikoBlockEntities.DISK_DRIVE));
    public static final DeferredBlock<fr.piko.storage.CraftingProcessorBlock> CRAFTING_PROCESSOR = BLOCKS.register("crafting_processor",
            () -> new fr.piko.storage.CraftingProcessorBlock(machineProperties(), PikoBlockEntities.CRAFTING_PROCESSOR));
    public static final DeferredBlock<fr.piko.storage.PatternEncoderBlock> PATTERN_ENCODER = BLOCKS.register("pattern_encoder",
            () -> new fr.piko.storage.PatternEncoderBlock(machineProperties()));
    public static final DeferredBlock<fr.piko.storage.PatternProviderBlock> PATTERN_PROVIDER = BLOCKS.register("pattern_provider",
            () -> new fr.piko.storage.PatternProviderBlock(machineProperties().noOcclusion()));
    // Le terminal d'acces aux motifs : les cases de tous les porteurs du reseau, a distance (un terminal, sans entite)
    public static final DeferredBlock<fr.piko.storage.PatternAccessTerminalBlock> PATTERN_ACCESS_TERMINAL = BLOCKS.register("pattern_access_terminal",
            () -> new fr.piko.storage.PatternAccessTerminalBlock(machineProperties().noOcclusion().lightLevel(state -> 7)));
    // Grappe de calcul : un coeur, des memoires, des coprocesseurs et un ecran, tous blocs du reseau
    public static final DeferredBlock<fr.piko.storage.CraftingCoreBlock> CRAFTING_CORE = BLOCKS.register("crafting_core",
            () -> new fr.piko.storage.CraftingCoreBlock(machineProperties()));
    public static final DeferredBlock<fr.piko.storage.CraftingClusterBlock> CRAFTING_STORAGE_1K = clusterPart("crafting_storage_1k",
            fr.piko.storage.craft.ClusterPart.STORAGE_1K);
    public static final DeferredBlock<fr.piko.storage.CraftingClusterBlock> CRAFTING_STORAGE_4K = clusterPart("crafting_storage_4k",
            fr.piko.storage.craft.ClusterPart.STORAGE_4K);
    public static final DeferredBlock<fr.piko.storage.CraftingClusterBlock> CRAFTING_STORAGE_16K = clusterPart("crafting_storage_16k",
            fr.piko.storage.craft.ClusterPart.STORAGE_16K);
    public static final DeferredBlock<fr.piko.storage.CraftingClusterBlock> CRAFTING_STORAGE_64K = clusterPart("crafting_storage_64k",
            fr.piko.storage.craft.ClusterPart.STORAGE_64K);
    public static final DeferredBlock<fr.piko.storage.CraftingClusterBlock> CRAFTING_COPROCESSOR = clusterPart("crafting_coprocessor",
            fr.piko.storage.craft.ClusterPart.COPROCESSOR);
    public static final DeferredBlock<fr.piko.storage.CraftingMonitorBlock> CRAFTING_MONITOR = BLOCKS.register("crafting_monitor",
            () -> new fr.piko.storage.CraftingMonitorBlock(machineProperties()));
    // L'assembleur moleculaire : un bloc du reseau (un passage, comme AE2) avec sa propre batterie ; une chambre de verre ou l'objet fabrique flotte
    public static final DeferredBlock<fr.piko.storage.MolecularAssemblerBlock> MOLECULAR_ASSEMBLER = BLOCKS.register("molecular_assembler",
            () -> new fr.piko.storage.MolecularAssemblerBlock(machineProperties().noOcclusion()));
    // Le mainteneur de stock : garde X de ceci en relancant des fabrications
    public static final DeferredBlock<fr.piko.storage.StockKeeperBlock> STOCK_KEEPER = BLOCKS.register("stock_keeper",
            () -> new fr.piko.storage.StockKeeperBlock(machineProperties()));
    public static final DeferredBlock<TerminalBlock> TERMINAL = BLOCKS.register("terminal",
            () -> new TerminalBlock(machineProperties().noOcclusion().lightLevel(state -> 7)));
    // Le terminal de fabrication : le terminal, avec une grille 3 x 3 gardee dans le bloc
    public static final DeferredBlock<fr.piko.storage.CraftingTerminalBlock> CRAFTING_TERMINAL = BLOCKS.register("crafting_terminal",
            () -> new fr.piko.storage.CraftingTerminalBlock(machineProperties().noOcclusion().lightLevel(state -> 7)));
    // Tuyaux d'objets et de liquides, reservoir
    public static final DeferredBlock<ItemPipeBlock> COPPER_ITEM_PIPE = itemPipe(PikoTiers.COPPER_PIPE);
    public static final DeferredBlock<ItemPipeBlock> STEEL_ITEM_PIPE = itemPipe(PikoTiers.STEEL_PIPE);
    public static final DeferredBlock<ItemPipeBlock> COSMIC_ITEM_PIPE = itemPipe(PikoTiers.COSMIC_PIPE);
    public static final DeferredBlock<FluidPipeBlock> COPPER_FLUID_PIPE = fluidPipe(PikoTiers.COPPER_PIPE);
    public static final DeferredBlock<FluidPipeBlock> STEEL_FLUID_PIPE = fluidPipe(PikoTiers.STEEL_PIPE);
    public static final DeferredBlock<FluidPipeBlock> COSMIC_FLUID_PIPE = fluidPipe(PikoTiers.COSMIC_PIPE);
    public static final DeferredBlock<TankBlock> TANK = BLOCKS.register("tank",
            () -> new TankBlock(machineProperties().noOcclusion().isViewBlocking((s, l, p) -> false)));
    // Chimie stellaire : tuyaux a gaz et bonbonne
    public static final DeferredBlock<FluidPipeBlock> COPPER_GAS_PIPE = gasPipe(PikoTiers.COPPER_PIPE);
    public static final DeferredBlock<FluidPipeBlock> STEEL_GAS_PIPE = gasPipe(PikoTiers.STEEL_PIPE);
    public static final DeferredBlock<FluidPipeBlock> COSMIC_GAS_PIPE = gasPipe(PikoTiers.COSMIC_PIPE);
    public static final DeferredBlock<MachineBlock> PUMP = chem("pump", PikoBlockEntities.PUMP);
    public static final DeferredBlock<MachineBlock> ELECTROLYZER = chem("electrolyzer", PikoBlockEntities.ELECTROLYZER);
    public static final DeferredBlock<MachineBlock> HYDROGEN_GENERATOR = chem("hydrogen_generator", PikoBlockEntities.HYDROGEN_GENERATOR);
    public static final DeferredBlock<MachineBlock> STEAM_TURBINE = chem("steam_turbine", PikoBlockEntities.STEAM_TURBINE);
    public static final DeferredBlock<MachineBlock> CHEMICAL_INJECTOR = chem("chemical_injector", PikoBlockEntities.CHEMICAL_INJECTOR);
    public static final DeferredBlock<MachineBlock> NEBULA_DISSOLVER = chem("nebula_dissolver", PikoBlockEntities.NEBULA_DISSOLVER);
    public static final DeferredBlock<fr.piko.reactor.ThermalPortBlock> THERMAL_PORT = BLOCKS.register("thermal_port",
            () -> new fr.piko.reactor.ThermalPortBlock(machineProperties()));
    public static final DeferredBlock<TankBlock> GAS_TANK = BLOCKS.register("gas_tank",
            () -> new TankBlock(machineProperties().noOcclusion().isViewBlocking((s, l, p) -> false), true));

    public static final DeferredBlock<DataCableBlock> DATA_CABLE = BLOCKS.register("data_cable",
            () -> new DataCableBlock(cableProperties().lightLevel(state -> 3)));
    public static final DeferredBlock<TransferBlock> IMPORTER = BLOCKS.register("importer",
            () -> new TransferBlock(machineProperties().noOcclusion(), PikoBlockEntities.IMPORTER, TransferBlock.Head.FUNNEL));
    public static final DeferredBlock<TransferBlock> EXPORTER = BLOCKS.register("exporter",
            () -> new TransferBlock(machineProperties().noOcclusion(), PikoBlockEntities.EXPORTER, TransferBlock.Head.NOZZLE));
    /** Acces d'energie : range dans les disques d'energie ce qu'il recoit, et en nourrit la machine de sa face de sortie. */
    public static final DeferredBlock<fr.piko.storage.EnergyAccessBlock> ENERGY_ACCESS = BLOCKS.register("energy_access",
            () -> new fr.piko.storage.EnergyAccessBlock(machineProperties().noOcclusion(), PikoBlockEntities.ENERGY_ACCESS));
    /** Chargeur sans fil : recharge a distance ce que portent ses joueurs, avec l'energie des disques du reseau. */
    public static final DeferredBlock<fr.piko.storage.WirelessChargerBlock> WIRELESS_CHARGER = BLOCKS.register("wireless_charger",
            () -> new fr.piko.storage.WirelessChargerBlock(machineProperties(), PikoBlockEntities.WIRELESS_CHARGER));
    /** Point d'acces sans fil : la portee des terminaux sans fil relies a son reseau se compte aussi depuis lui. */
    public static final DeferredBlock<fr.piko.storage.WirelessAccessPointBlock> WIRELESS_ACCESS_POINT = BLOCKS.register("wireless_access_point",
            () -> new fr.piko.storage.WirelessAccessPointBlock(machineProperties(), PikoBlockEntities.WIRELESS_ACCESS_POINT));
    public static final DeferredBlock<fr.piko.storage.InventoryInterfaceBlock> INVENTORY_INTERFACE = BLOCKS.register("inventory_interface",
            () -> new fr.piko.storage.InventoryInterfaceBlock(machineProperties().noOcclusion(), PikoBlockEntities.INVENTORY_INTERFACE));

    // Reacteur Stellaire
    public static final DeferredBlock<ReactorPartBlock> REACTOR_CASING = BLOCKS.register("reactor_casing",
            () -> new ReactorPartBlock(machineProperties()));
    public static final DeferredBlock<ReactorGlassBlock> REACTOR_GLASS = BLOCKS.register("reactor_glass",
            () -> new ReactorGlassBlock(machineProperties().noOcclusion().isViewBlocking((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false)));
    public static final DeferredBlock<ReactorControllerBlock> REACTOR_CONTROLLER = BLOCKS.register("reactor_controller",
            () -> new ReactorControllerBlock(machineProperties()));
    public static final DeferredBlock<ReactorPortBlock> REACTOR_PORT = BLOCKS.register("reactor_port",
            () -> new ReactorPortBlock(machineProperties()));
    public static final DeferredBlock<fr.piko.reactor.PlasmaPortBlock> PLASMA_PORT = BLOCKS.register("plasma_port",
            () -> new fr.piko.reactor.PlasmaPortBlock(machineProperties()));
    public static final DeferredBlock<MachineBlock> DISTILLER = BLOCKS.register("distiller",
            () -> new MachineBlock(machineProperties(), PikoBlockEntities.DISTILLER));

    // Stellaria : la dimension des iles flottantes
    public static final DeferredBlock<Block> ASTRAL_STONE = BLOCKS.registerSimpleBlock("astral_stone",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE).mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2f, 6f));
    public static final DeferredBlock<Block> ASTRAL_BRICKS = BLOCKS.registerSimpleBlock("astral_bricks",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2.5f, 9f));
    public static final DeferredBlock<Block> STELLAR_GRASS = BLOCKS.registerSimpleBlock("stellar_grass",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE).mapColor(MapColor.COLOR_PINK).strength(1.5f, 6f).sound(SoundType.NYLIUM));
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> STARWOOD_LOG = BLOCKS.register("starwood_log",
            () -> new net.minecraft.world.level.block.RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_LOG)
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)));
    public static final DeferredBlock<Block> STARWOOD_PLANKS = BLOCKS.registerSimpleBlock("starwood_planks",
            BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_PLANKS).mapColor(MapColor.COLOR_LIGHT_BLUE));
    public static final DeferredBlock<fr.piko.stellaria.AuroraLeavesBlock> AURORA_LEAVES = BLOCKS.register("aurora_leaves",
            () -> new fr.piko.stellaria.AuroraLeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_LEAVES)
                    .mapColor(MapColor.COLOR_MAGENTA).lightLevel(state -> 9)));
    public static final DeferredBlock<net.minecraft.world.level.block.SaplingBlock> STARWOOD_SAPLING = BLOCKS.register("starwood_sapling",
            () -> new net.minecraft.world.level.block.SaplingBlock(fr.piko.stellaria.StellariaFeatures.STARWOOD_GROWER,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_SAPLING).lightLevel(state -> 5)));
    public static final DeferredBlock<net.minecraft.world.level.block.FlowerBlock> COMET_FLOWER = BLOCKS.register("comet_flower",
            () -> new net.minecraft.world.level.block.FlowerBlock(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 8,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.ALLIUM).lightLevel(state -> 7)));
    public static final DeferredBlock<net.minecraft.world.level.block.AmethystClusterBlock> SKY_CRYSTAL = BLOCKS.register("sky_crystal",
            () -> new net.minecraft.world.level.block.AmethystClusterBlock(7, 3, BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER)
                    .mapColor(MapColor.COLOR_CYAN).lightLevel(state -> 10)));
    public static final DeferredBlock<DropExperienceBlock> CELESTIUM_ORE = BLOCKS.register("celestium_ore",
            () -> new DropExperienceBlock(UniformInt.of(2, 5), BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE)
                    .strength(4f, 9f).requiresCorrectToolForDrops().lightLevel(state -> 4)));
    public static final DeferredBlock<Block> CELESTIUM_BLOCK = BLOCKS.registerSimpleBlock("celestium_block",
            BlockBehaviour.Properties.ofFullCopy(Blocks.DIAMOND_BLOCK).mapColor(MapColor.COLOR_LIGHT_BLUE).lightLevel(state -> 6));
    public static final DeferredBlock<DropExperienceBlock> AURORITE_ORE = BLOCKS.register("aurorite_ore",
            () -> new DropExperienceBlock(UniformInt.of(3, 7), BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE)
                    .strength(4.5f, 9f).requiresCorrectToolForDrops().lightLevel(state -> 5)));
    public static final DeferredBlock<DropExperienceBlock> ABYSSITE_ORE = BLOCKS.register("abyssite_ore",
            () -> new DropExperienceBlock(UniformInt.of(3, 7), BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE)
                    .strength(4.5f, 9f).requiresCorrectToolForDrops().lightLevel(state -> 5)));
    public static final DeferredBlock<fr.piko.stellaria.StellarAltarBlock> STELLAR_ALTAR = BLOCKS.register("stellar_altar",
            () -> new fr.piko.stellaria.StellarAltarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS)
                    .strength(-1f, 3_600_000f).noLootTable().lightLevel(state -> 12).noOcclusion()));
    /** Autel du neant, au centre de l'Abime : incassable comme l'autel stellaire, ses runes violettes eclairent la plateforme. */
    public static final DeferredBlock<Block> VOID_ALTAR = BLOCKS.registerSimpleBlock("void_altar",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).strength(-1f, 3_600_000f).noLootTable().lightLevel(state -> 10));
    /** Socle d'un cristal de l'abime, au centre d'une plateforme laterale de l'Abime : incassable aussi, moins lumineux que l'autel. */
    public static final DeferredBlock<Block> ABYSS_PEDESTAL = BLOCKS.registerSimpleBlock("abyss_pedestal",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).strength(-1f, 3_600_000f).noLootTable().lightLevel(state -> 6));
    /** Bloc de pilier de la Couronne celeste, un abri contre l'etoile : incassable, il se fele puis fond (etat cracks), et fondu il eclaire. */
    public static final DeferredBlock<fr.piko.stellaria.CrownPillarBlock> CROWN_PILLAR = BLOCKS.register("crown_pillar",
            () -> new fr.piko.stellaria.CrownPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS)
                    .strength(-1f, 3_600_000f).noLootTable()
                    .lightLevel(state -> state.getValue(fr.piko.stellaria.CrownPillarBlock.CRACKS) == fr.piko.stellaria.CrownPillarBlock.MOLTEN ? 12 : 0)));
    /** Socle de la Couronne celeste, ou l'on invoque l'Etoile : incassable comme les autels. */
    public static final DeferredBlock<Block> CROWN_SOCLE = BLOCKS.registerSimpleBlock("crown_socle",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).strength(-1f, 3_600_000f).noLootTable().lightLevel(state -> 8));
    /** Marque d'heure du Cadran, sur le bord du disque : incassable, elle s'allume (etat lit) quand le Chronarque annonce un secteur. */
    public static final DeferredBlock<fr.piko.stellaria.HourMarkBlock> HOUR_MARK = BLOCKS.register("hour_mark",
            () -> new fr.piko.stellaria.HourMarkBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS)
                    .strength(-1f, 3_600_000f).noLootTable()
                    .lightLevel(state -> state.getValue(fr.piko.stellaria.HourMarkBlock.LIT) ? 12 : 4)));
    /** Socle de sablier du Cadran, ou l'on pose le sablier de cendre pendant le rembobinage : incassable comme les autres socles. */
    public static final DeferredBlock<Block> HOURGLASS_SOCKET = BLOCKS.registerSimpleBlock("hourglass_socket",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).strength(-1f, 3_600_000f).noLootTable().lightLevel(state -> 8));
    /** Socle du Cadran, ou l'on invoque le Chronarque : incassable comme les autels. */
    public static final DeferredBlock<Block> DIAL_SOCLE = BLOCKS.registerSimpleBlock("dial_socle",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).strength(-1f, 3_600_000f).noLootTable().lightLevel(state -> 8));
    /** Pierre d'horizon du Puits : la dalle de l'arene du Devoreur, de la durete de l'ardoise des abimes ; intacte, elle craque puis se fait ronger (etat erode). */
    public static final DeferredBlock<fr.piko.stellaria.HorizonStoneBlock> HORIZON_STONE = BLOCKS.register("horizon_stone",
            () -> new fr.piko.stellaria.HorizonStoneBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE)
                    .lightLevel(state -> switch (state.getValue(fr.piko.stellaria.HorizonStoneBlock.ERODE)) {
                        case fr.piko.stellaria.HorizonStoneBlock.INTACT -> 3;
                        case fr.piko.stellaria.HorizonStoneBlock.CRACKING -> 1;
                        default -> 0;
                    })));
    /** Bloc de pylone d'ancrage du Puits, un abri contre la singularite : incassable, il s'allume (etat lit) quand le Devoreur l'annonce. */
    public static final DeferredBlock<fr.piko.stellaria.AnchorPylonBlock> ANCHOR_PYLON = BLOCKS.register("anchor_pylon",
            () -> new fr.piko.stellaria.AnchorPylonBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS)
                    .strength(-1f, 3_600_000f).noLootTable()
                    .lightLevel(state -> state.getValue(fr.piko.stellaria.AnchorPylonBlock.LIT) ? 12 : 4)));
    /** Autel du Puits, ou l'on appelle le Devoreur d'etoiles : incassable comme les autres socles. */
    public static final DeferredBlock<fr.piko.stellaria.WellAltarBlock> WELL_ALTAR = BLOCKS.register("well_altar",
            () -> new fr.piko.stellaria.WellAltarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS)
                    .strength(-1f, 3_600_000f).noLootTable().lightLevel(state -> 8)));
    public static final DeferredBlock<fr.piko.stellaria.GuardianTrophyBlock> GUARDIAN_TROPHY = BLOCKS.register("guardian_trophy",
            () -> new fr.piko.stellaria.GuardianTrophyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK)
                    .strength(1f).lightLevel(state -> 10).noOcclusion()));
    /** Trophee de l'Archonte : la petite pretresse au halo lumineux, meme bloc que celui du Gardien. */
    public static final DeferredBlock<fr.piko.stellaria.GuardianTrophyBlock> ARCHON_TROPHY = BLOCKS.register("archon_trophy",
            () -> new fr.piko.stellaria.GuardianTrophyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK)
                    .strength(1f).lightLevel(state -> 10).noOcclusion()));
    /** Trophee du Leviathan : la tete du serpent aux yeux lumineux sur un socle de briques de l'Abime, meme bloc que les autres. */
    public static final DeferredBlock<fr.piko.stellaria.GuardianTrophyBlock> LEVIATHAN_TROPHY = BLOCKS.register("leviathan_trophy",
            () -> new fr.piko.stellaria.GuardianTrophyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK)
                    .strength(1f).lightLevel(state -> 10).noOcclusion()));
    /** Trophee de l'Etoile mourante : une petite Etoile et ses trois anneaux sur un socle de pierre astrale, meme bloc que les autres. */
    public static final DeferredBlock<fr.piko.stellaria.GuardianTrophyBlock> DYING_STAR_TROPHY = BLOCKS.register("dying_star_trophy",
            () -> new fr.piko.stellaria.GuardianTrophyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK)
                    .strength(1f).lightLevel(state -> 10).noOcclusion()));
    /** Trophee du Chronarque : l'horloger et son cadran, meme bloc que les autres (son modele vient avec celui du Chronarque). */
    public static final DeferredBlock<fr.piko.stellaria.GuardianTrophyBlock> CHRONARCH_TROPHY = BLOCKS.register("chronarch_trophy",
            () -> new fr.piko.stellaria.GuardianTrophyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK)
                    .strength(1f).lightLevel(state -> 10).noOcclusion()));
    /** Trophee du Devoreur d'etoiles : le trou noir et son disque, meme bloc que les autres (son modele vient avec celui du Devoreur). */
    public static final DeferredBlock<fr.piko.stellaria.GuardianTrophyBlock> STAR_DEVOURER_TROPHY = BLOCKS.register("star_devourer_trophy",
            () -> new fr.piko.stellaria.GuardianTrophyBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK)
                    .strength(1f).lightLevel(state -> 10).noOcclusion()));
    // Sanctuaires et decoration
    public static final DeferredBlock<Block> SANCTUARY_BRICKS = BLOCKS.registerSimpleBlock("sanctuary_bricks",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).mapColor(MapColor.COLOR_BLUE).strength(3f, 9f));
    /** Les briques sombres de l'Abime : celles du sanctuaire, mais cassables et plus indigo (la texture seule les distingue). */
    public static final DeferredBlock<Block> ABYSS_BRICKS = BLOCKS.registerSimpleBlock("abyss_bricks", sanctuaryProperties());
    public static final DeferredBlock<Block> SEALED_SANCTUARY_BRICKS = BLOCKS.registerSimpleBlock("sealed_sanctuary_bricks",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).mapColor(MapColor.COLOR_BLUE).strength(-1f, 3_600_000f).noLootTable()
                    .lightLevel(state -> 3));
    public static final DeferredBlock<fr.piko.stellaria.SanctuaryDoorBlock> SANCTUARY_DOOR = BLOCKS.register("sanctuary_door",
            () -> new fr.piko.stellaria.SanctuaryDoorBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS)
                    .mapColor(MapColor.GOLD).strength(-1f, 3_600_000f).noLootTable().lightLevel(state -> 7)));
    public static final DeferredBlock<Block> STELLAR_LANTERN = BLOCKS.registerSimpleBlock("stellar_lantern",
            BlockBehaviour.Properties.ofFullCopy(Blocks.SEA_LANTERN).mapColor(MapColor.COLOR_LIGHT_BLUE).lightLevel(state -> 15));
    // Portail stellaire et teleporteurs
    public static final DeferredBlock<Block> STELLAR_PORTAL_FRAME = BLOCKS.registerSimpleBlock("stellar_portal_frame",
            BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN).mapColor(MapColor.COLOR_PURPLE).strength(8f, 1200f).lightLevel(state -> 5));
    public static final DeferredBlock<fr.piko.stellaria.StellarPortalBlock> STELLAR_PORTAL = BLOCKS.register("stellar_portal",
            () -> new fr.piko.stellaria.StellarPortalBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_MAGENTA).noCollission()
                    .strength(-1f, 3_600_000f).noLootTable().sound(SoundType.GLASS).lightLevel(state -> 13)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredBlock<fr.piko.stellaria.StellarPortalControllerBlock> STELLAR_PORTAL_CONTROLLER = BLOCKS.register(
            "stellar_portal_controller", () -> new fr.piko.stellaria.StellarPortalControllerBlock(machineProperties()
                    .lightLevel(state -> state.getValue(MachineBlock.LIT) ? 13 : 3)));
    public static final DeferredBlock<fr.piko.stellaria.TeleporterBlock> TELEPORTER = BLOCKS.register("teleporter",
            () -> new fr.piko.stellaria.TeleporterBlock(machineProperties().lightLevel(state -> state.getValue(MachineBlock.LIT) ? 11 : 2)));

    // Familles de construction de Stellaria : escaliers, dalles, murets, variantes taillees et bois d'astre
    public static final DeferredBlock<Block> POLISHED_ASTRAL_STONE = BLOCKS.registerSimpleBlock("polished_astral_stone",
            BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2.5f, 9f));
    public static final DeferredBlock<Block> CHISELED_SANCTUARY_BRICKS = BLOCKS.registerSimpleBlock("chiseled_sanctuary_bricks",
            sanctuaryProperties().lightLevel(state -> 5));
    public static final DeferredBlock<Block> CRACKED_SANCTUARY_BRICKS = BLOCKS.registerSimpleBlock("cracked_sanctuary_bricks",
            sanctuaryProperties());
    public static final DeferredBlock<RotatedPillarBlock> SANCTUARY_PILLAR = BLOCKS.register("sanctuary_pillar",
            () -> new RotatedPillarBlock(sanctuaryProperties()));
    public static final DeferredBlock<StairBlock> ASTRAL_STONE_STAIRS = stairs("astral_stone_stairs", ASTRAL_STONE);
    public static final DeferredBlock<SlabBlock> ASTRAL_STONE_SLAB = slab("astral_stone_slab", ASTRAL_STONE);
    public static final DeferredBlock<WallBlock> ASTRAL_STONE_WALL = wall("astral_stone_wall", ASTRAL_STONE);
    public static final DeferredBlock<StairBlock> ASTRAL_BRICK_STAIRS = stairs("astral_brick_stairs", ASTRAL_BRICKS);
    public static final DeferredBlock<SlabBlock> ASTRAL_BRICK_SLAB = slab("astral_brick_slab", ASTRAL_BRICKS);
    public static final DeferredBlock<WallBlock> ASTRAL_BRICK_WALL = wall("astral_brick_wall", ASTRAL_BRICKS);
    public static final DeferredBlock<StairBlock> SANCTUARY_BRICK_STAIRS = stairs("sanctuary_brick_stairs", SANCTUARY_BRICKS);
    public static final DeferredBlock<SlabBlock> SANCTUARY_BRICK_SLAB = slab("sanctuary_brick_slab", SANCTUARY_BRICKS);
    public static final DeferredBlock<WallBlock> SANCTUARY_BRICK_WALL = wall("sanctuary_brick_wall", SANCTUARY_BRICKS);
    public static final DeferredBlock<StairBlock> STARWOOD_STAIRS = stairs("starwood_stairs", STARWOOD_PLANKS);
    public static final DeferredBlock<SlabBlock> STARWOOD_SLAB = slab("starwood_slab", STARWOOD_PLANKS);
    public static final DeferredBlock<FenceBlock> STARWOOD_FENCE = BLOCKS.register("starwood_fence",
            () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_FENCE).mapColor(MapColor.COLOR_LIGHT_BLUE)));
    public static final DeferredBlock<FenceGateBlock> STARWOOD_FENCE_GATE = BLOCKS.register("starwood_fence_gate",
            () -> new FenceGateBlock(WoodType.CHERRY, BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_FENCE_GATE)
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)));
    public static final DeferredBlock<DoorBlock> STARWOOD_DOOR = BLOCKS.register("starwood_door",
            () -> new DoorBlock(BlockSetType.CHERRY, BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_DOOR).mapColor(MapColor.COLOR_LIGHT_BLUE)));
    public static final DeferredBlock<TrapDoorBlock> STARWOOD_TRAPDOOR = BLOCKS.register("starwood_trapdoor",
            () -> new TrapDoorBlock(BlockSetType.CHERRY, BlockBehaviour.Properties.ofFullCopy(Blocks.CHERRY_TRAPDOOR)
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)));
    // Plantes : herbe d'etoiles, lune-fleur, vignes d'aurore (pendues sous les iles, on y grimpe)
    public static final DeferredBlock<fr.piko.stellaria.StarGrassBlock> STAR_GRASS = BLOCKS.register("star_grass",
            () -> new fr.piko.stellaria.StarGrassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SHORT_GRASS)
                    .mapColor(MapColor.COLOR_PINK).lightLevel(state -> 3)));
    public static final DeferredBlock<net.minecraft.world.level.block.FlowerBlock> MOON_BLOOM = BLOCKS.register("moon_bloom",
            () -> new net.minecraft.world.level.block.FlowerBlock(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 10,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.ALLIUM).mapColor(MapColor.COLOR_CYAN).lightLevel(state -> 9)));
    public static final DeferredBlock<fr.piko.stellaria.AuroraVinesBlock> AURORA_VINES = BLOCKS.register("aurora_vines",
            () -> new fr.piko.stellaria.AuroraVinesBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_MAGENTA).noCollission()
                    .instabreak().sound(SoundType.CAVE_VINES).lightLevel(state -> 8)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    // Decoration en voxels, tiree des modeles 3D
    public static final DeferredBlock<fr.piko.stellaria.TallDecorBlock> STAR_STATUE = BLOCKS.register("star_statue",
            () -> new fr.piko.stellaria.TallDecorBlock(Block.box(3, 0, 3, 13, 16, 13), Block.box(3, 0, 3, 13, 16, 13),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).mapColor(MapColor.COLOR_PURPLE).noOcclusion()
                            .lightLevel(state -> 7)));
    public static final DeferredBlock<fr.piko.stellaria.DecorBlock> TELESCOPE = BLOCKS.register("telescope",
            () -> new fr.piko.stellaria.DecorBlock(Block.box(1, 0, 1, 15, 14, 15),
                    BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5f).sound(SoundType.COPPER).noOcclusion()));
    public static final DeferredBlock<fr.piko.stellaria.DecorBlock> ORRERY = BLOCKS.register("orrery",
            () -> new fr.piko.stellaria.DecorBlock(Block.box(1, 0, 1, 15, 16, 15),
                    BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5f).sound(SoundType.COPPER).noOcclusion()
                            .lightLevel(state -> 6)));

    private static BlockBehaviour.Properties sanctuaryProperties() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.END_STONE_BRICKS).mapColor(MapColor.COLOR_BLUE).strength(3f, 9f);
    }

    private static DeferredBlock<StairBlock> stairs(String id, DeferredBlock<? extends Block> base) {
        return BLOCKS.register(id, () -> new StairBlock(base.get().defaultBlockState(), BlockBehaviour.Properties.ofFullCopy(base.get())));
    }

    private static DeferredBlock<SlabBlock> slab(String id, DeferredBlock<? extends Block> base) {
        return BLOCKS.register(id, () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(base.get())));
    }

    private static DeferredBlock<WallBlock> wall(String id, DeferredBlock<? extends Block> base) {
        return BLOCKS.register(id, () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(base.get()).forceSolidOn()));
    }

    private static DeferredBlock<fr.piko.storage.CraftingClusterBlock> clusterPart(String id, fr.piko.storage.craft.ClusterPart part) {
        return BLOCKS.register(id, () -> new fr.piko.storage.CraftingClusterBlock(machineProperties(), part));
    }

    private static DeferredBlock<ProcessingMachineBlock> machine(DeferredHolder<MachineType, MachineType> type) {
        // par la fabrique de l'API, comme une machine d'addon : les deux chemins n'en font qu'un
        return BLOCKS.register(type.getId().getPath(), () -> (ProcessingMachineBlock) PikoMachines.processingMachine(type.getKey(), machineProperties()));
    }

    private static DeferredBlock<ItemPipeBlock> itemPipe(DeferredHolder<PipeTier, PipeTier> tier) {
        return BLOCKS.register(tier.getId().getPath() + "_item_pipe", () -> (ItemPipeBlock) PikoEnergyBlocks.itemPipe(tier, pipeProperties()));
    }

    private static DeferredBlock<MachineBlock> chem(String id,
            java.util.function.Supplier<? extends net.minecraft.world.level.block.entity.BlockEntityType<? extends fr.piko.api.machine.PikoBlockEntity>> type) {
        return BLOCKS.register(id, () -> new MachineBlock(machineProperties(), type));
    }

    private static DeferredBlock<FluidPipeBlock> gasPipe(DeferredHolder<PipeTier, PipeTier> tier) {
        return BLOCKS.register(tier.getId().getPath() + "_gas_pipe", () -> (FluidPipeBlock) PikoEnergyBlocks.gasPipe(tier, pipeProperties()));
    }

    private static DeferredBlock<FluidPipeBlock> fluidPipe(DeferredHolder<PipeTier, PipeTier> tier) {
        return BLOCKS.register(tier.getId().getPath() + "_fluid_pipe", () -> (FluidPipeBlock) PikoEnergyBlocks.fluidPipe(tier, pipeProperties()));
    }

    public static BlockBehaviour.Properties pipeProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.8f).sound(SoundType.GLASS).noOcclusion()
                .isViewBlocking((s, l, p) -> false);
    }

    public static BlockBehaviour.Properties machineProperties() {
        return PikoMachines.properties();
    }

    public static BlockBehaviour.Properties cableProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(0.6f).sound(SoundType.METAL).noOcclusion();
    }

    private PikoBlocks() {}
}

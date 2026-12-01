package fr.piko.datagen;

import fr.piko.api.datagen.PikoEnergyModels;
import fr.piko.api.datagen.PikoMachineModels;
import fr.piko.Piko;
import fr.piko.battery.BatteryBlock;
import fr.piko.block.MachineBlock;
import fr.piko.cable.CableBlock;
import fr.piko.cable.CableSockets;
import fr.piko.compat.create.CreateCompat;
import fr.piko.pipe.PipeBlock;
import fr.piko.pipe.PipeSide;
import fr.piko.forge.ForgeBlocks;
import fr.piko.api.machine.MachineTier;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaWoods;
import fr.piko.stellaria.FruitLeavesBlock;
import fr.piko.stellaria.MoonberryVinesBlock;
import fr.piko.storage.CraftingClusters;
import fr.piko.storage.TransferBlock;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import javax.annotation.Nullable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelBuilder;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.registries.DeferredBlock;

public class PikoBlockStates extends BlockStateProvider {
    public PikoBlockStates(PackOutput output, ExistingFileHelper files) {
        super(output, Piko.MOD_ID, files);
    }

    private ModelFile machineLed;
    private final java.util.Map<MachineTier, ModelFile> tierBandModels = new java.util.EnumMap<>(MachineTier.class);

    @Override
    protected void registerStatesAndModels() {
        overlays();
        List<DeferredBlock<? extends Block>> cubes = List.of(
                PikoBlocks.STELLARITE_BLOCK, PikoBlocks.STEEL_BLOCK, PikoBlocks.ORICHALCUM_BLOCK, PikoBlocks.ASTRALITE_BLOCK);
        cubes.forEach(block -> simpleBlockWithItem(block.get(), cubeAll(block.get())));
        ore(PikoBlocks.STELLARITE_ORE, mcLoc("block/stone"));
        ore(PikoBlocks.DEEPSLATE_STELLARITE_ORE, mcLoc("block/deepslate"));
        ore(PikoBlocks.NEBULA_ORE, mcLoc("block/deepslate"));
        ore(PikoBlocks.ORICHALCUM_ORE, mcLoc("block/netherrack"));
        ore(PikoBlocks.ASTRALITE_ORE, mcLoc("block/end_stone"));

        machine(PikoBlocks.COMBUSTION_GENERATOR, "combustion_generator", "combustion_generator");
        machine(PikoBlocks.GEOTHERMAL_GENERATOR, "geothermal_generator", "geothermal_generator");
        machine(PikoBlocks.CRUSHER, "crusher");
        machine(PikoBlocks.PURIFIER, "purifier");
        machine(PikoBlocks.ELECTRIC_FURNACE, "electric_furnace");
        machine(PikoBlocks.ALLOY_SMELTER, "alloy_smelter");
        machine(PikoBlocks.ELECTRIC_PRESS, "electric_press");
        machine(PikoBlocks.CIRCUIT_ASSEMBLER, "circuit_assembler");
        machine(PikoBlocks.TRANSMUTER, "transmuter");
        for (var tiered : List.of(PikoBlocks.CRUSHER, PikoBlocks.PURIFIER, PikoBlocks.ELECTRIC_FURNACE, PikoBlocks.ELECTRIC_PRESS,
                PikoBlocks.ALLOY_SMELTER, PikoBlocks.CIRCUIT_ASSEMBLER, PikoBlocks.TRANSMUTER)) {
            tierBands(tiered);
        }
        machine(PikoBlocks.DISTILLER, "distiller");
        machine(PikoBlocks.CRAFTING_PROCESSOR, "crafting_processor");
        for (var chem : java.util.List.of(PikoBlocks.PUMP, PikoBlocks.ELECTROLYZER, PikoBlocks.HYDROGEN_GENERATOR, PikoBlocks.STEAM_TURBINE,
                PikoBlocks.CHEMICAL_INJECTOR, PikoBlocks.NEBULA_DISSOLVER)) {
            machine(chem, chem.getId().getPath());
        }
        machine(PikoBlocks.PATTERN_ENCODER, "pattern_encoder");
        machine(PikoBlocks.MOLECULAR_ASSEMBLER, "molecular_assembler");
        machine(PikoBlocks.STOCK_KEEPER, "stock_keeper");
        // Forge Stellaire
        simpleBlockWithItem(PikoBlocks.FORGE_BRICKS.get(), cubeAll(PikoBlocks.FORGE_BRICKS.get()));
        simpleBlockWithItem(PikoBlocks.FORGE_GLASS.get(), models().cubeAll("forge_glass", modLoc("block/forge_glass")).renderType("cutout"));
        machine(PikoBlocks.FORGE_CONTROLLER, "forge_controller");
        forgeDrain();
        ModelFile heaterOff = models().cubeBottomTop("induction_heater", modLoc("block/induction_heater_side"),
                modLoc("block/machine_bottom"), modLoc("block/induction_heater_top"));
        ModelFile heaterOn = models().cubeBottomTop("induction_heater_on", modLoc("block/induction_heater_side"),
                modLoc("block/machine_bottom"), modLoc("block/induction_heater_top_on"));
        getVariantBuilder(PikoBlocks.INDUCTION_HEATER.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(ForgeBlocks.Heater.LIT) ? heaterOn : heaterOff).build());
        simpleBlockItem(PikoBlocks.INDUCTION_HEATER.get(), heaterOff);
        // Autel : l'etabli sculpte (station : disque holographique), facade allumee quand il travaille
        ModelFile altarOff = template("infusion_altar", "m3d/infusion_altar", "infusion_altar_front").texture("holo", modLoc("block/holo_disc"));
        ModelFile altarOn = template("infusion_altar_on", "m3d/infusion_altar", "infusion_altar_front_on").texture("holo", modLoc("block/holo_disc"));
        horizontalBlock(PikoBlocks.INFUSION_ALTAR.get(), state -> state.getValue(MachineBlock.LIT) ? altarOn : altarOff);
        simpleBlockItem(PikoBlocks.INFUSION_ALTAR.get(), altarOff);
        machine(PikoBlocks.CASTING_TABLE, "casting_table");
        simpleBlockWithItem(PikoBlocks.ENGINEERING_TABLE.get(), models().cubeBottomTop("engineering_table",
                modLoc("block/engineering_table_side"), modLoc("block/machine_bottom"), modLoc("block/engineering_table_top")));
        machine(PikoBlocks.CHARGER, "charger");
        ModelFile station = template("modification_station", "m3d/modification_station", "modification_station_front")
                .texture("holo", modLoc("block/holo_disc"));
        horizontalBlock(PikoBlocks.MODIFICATION_STATION.get(), station);

        machine(PikoBlocks.STORAGE_CONTROLLER, "storage_controller");
        machine(PikoBlocks.WIRELESS_CHARGER, "wireless_charger");
        machine(PikoBlocks.WIRELESS_ACCESS_POINT, "wireless_access_point");
        machine(PikoBlocks.DISK_DRIVE, "disk_drive");
        // Terminaux : sur pied, ou emboites sur une machine au bati industriel (MOUNTED) ; le
        // terminal de fabrication a un plateau 3 x 3 en relief
        terminal(PikoBlocks.TERMINAL.get(), "terminal");
        terminal(PikoBlocks.CRAFTING_TERMINAL.get(), "crafting_terminal");
        // Importateur (entonnoir), exportateur (buse) : le bloc de transfert sculpte (piko_machines.port), sa tete contre l'inventaire, un
        // moyeu, et une prise sur chaque face ou un cable tend son bras
        for (var transfer : List.of(PikoBlocks.IMPORTER, PikoBlocks.EXPORTER)) {
            String name = transfer.getId().getPath();
            ModelFile model = template(name, "m3d/" + name, name + "_front_on");
            transferBlock(transfer.get(), name, List.of(new TransferBody(model, part -> part)));
            simpleBlockItem(transfer.get(), model);
        }
        // Acces d'energie : le bloc de transfert sculpte (piko_machines.port), l'eclair dore dans sa buse
        ModelFile energyAccess = template("energy_access", "m3d/energy_access", "energy_access_front_on");
        transferBlock(PikoBlocks.ENERGY_ACCESS.get(), "energy_access", List.of(new TransferBody(energyAccess, part -> part)));
        simpleBlockItem(PikoBlocks.ENERGY_ACCESS.get(), energyAccess);
        // Interface d'inventaire : le bloc de transfert sculpte, prise eteinte, allumee (reliee) ou rouge (contre un bloc de son propre reseau)
        ModelFile interfaceOff = template("inventory_interface", "m3d/inventory_interface", "inventory_interface_front");
        ModelFile interfaceOn = template("inventory_interface_on", "m3d/inventory_interface", "inventory_interface_front_on");
        ModelFile interfaceError = template("inventory_interface_error", "m3d/inventory_interface", "inventory_interface_front_error");
        var error = fr.piko.storage.InventoryInterfaceBlock.ERROR;
        var lit = fr.piko.storage.InventoryInterfaceBlock.LIT;
        transferBlock(PikoBlocks.INVENTORY_INTERFACE.get(), "inventory_interface", List.of(
                new TransferBody(interfaceError, part -> part.condition(error, true)),
                new TransferBody(interfaceOn, part -> part.condition(error, false).condition(lit, true)),
                new TransferBody(interfaceOff, part -> part.condition(error, false).condition(lit, false))));
        simpleBlockItem(PikoBlocks.INVENTORY_INTERFACE.get(), interfaceOn);
        // Fournisseur de motifs : modele sculpte, ecran au sud. Fixe sur une face : une plaque d'interface
        // au nord, tournee vers la machine servie. Sur toutes les faces : trois plaques (nord, ouest, est). Son ecran et son voyant sont dans le
        // modele, il n'a pas d'etat allume
        ModelFile provider = template("pattern_provider", "m3d/pattern_provider", "pattern_provider_front_on");
        ModelFile providerAll = template("pattern_provider_all", "m3d/pattern_provider_all", "pattern_provider_front_on");
        facingNorthModel(PikoBlocks.PATTERN_PROVIDER.get(), state -> state.getValue(fr.piko.storage.PatternProviderBlock.ALL_SIDES) ? providerAll : provider);
        simpleBlockItem(PikoBlocks.PATTERN_PROVIDER.get(), providerAll);
        // Terminal d'acces aux motifs : la silhouette du terminal avec un rack de trois cartes de motif derriere l'ecran
        terminal(PikoBlocks.PATTERN_ACCESS_TERMINAL.get(), "pattern_access_terminal");
        // Grappe de calcul : chaque piece a un modele forme et un modele eteint (« _off »), choisis par FORMED ; l'objet prend le modele forme
        clusterMachine(PikoBlocks.CRAFTING_CORE, "crafting_core");
        clusterBlock(PikoBlocks.CRAFTING_STORAGE_1K.get(), "crafting_storage_1k");
        clusterBlock(PikoBlocks.CRAFTING_STORAGE_4K.get(), "crafting_storage_4k");
        clusterBlock(PikoBlocks.CRAFTING_STORAGE_16K.get(), "crafting_storage_16k");
        clusterBlock(PikoBlocks.CRAFTING_STORAGE_64K.get(), "crafting_storage_64k");
        clusterBlock(PikoBlocks.CRAFTING_COPROCESSOR.get(), "crafting_coprocessor");
        clusterFacing(PikoBlocks.CRAFTING_MONITOR.get(), "crafting_monitor");
        cable(PikoBlocks.DATA_CABLE, "data_cable");

        simpleBlockWithItem(PikoBlocks.REACTOR_CASING.get(), cubeAll(PikoBlocks.REACTOR_CASING.get()));
        simpleBlockWithItem(PikoBlocks.REACTOR_PORT.get(), cubeAll(PikoBlocks.REACTOR_PORT.get()));
        simpleBlockWithItem(PikoBlocks.PLASMA_PORT.get(), cubeAll(PikoBlocks.PLASMA_PORT.get()));
        simpleBlockWithItem(PikoBlocks.THERMAL_PORT.get(), cubeAll(PikoBlocks.THERMAL_PORT.get()));
        simpleBlockWithItem(PikoBlocks.REACTOR_GLASS.get(), models().cubeAll("reactor_glass", modLoc("block/reactor_glass")).renderType("translucent"));
        ModelFile reactorOff = models().orientableWithBottom("reactor_controller", modLoc("block/reactor_casing"),
                modLoc("block/reactor_controller_front"), modLoc("block/reactor_casing"), modLoc("block/reactor_casing"));
        ModelFile reactorOn = models().orientableWithBottom("reactor_controller_on", modLoc("block/reactor_casing"),
                modLoc("block/reactor_controller_front_on"), modLoc("block/reactor_casing"), modLoc("block/reactor_casing"));
        horizontalBlock(PikoBlocks.REACTOR_CONTROLLER.get(), state -> state.getValue(MachineBlock.LIT) ? reactorOn : reactorOff);
        simpleBlockItem(PikoBlocks.REACTOR_CONTROLLER.get(), reactorOff);
        simpleBlockItem(PikoBlocks.MODIFICATION_STATION.get(), station);

        solar(PikoBlocks.SOLAR_PANEL, "solar_panel");
        solar(PikoBlocks.ADVANCED_SOLAR_PANEL, "advanced_solar_panel");

        battery(PikoBlocks.BASIC_BATTERY, "basic");
        battery(PikoBlocks.ADVANCED_BATTERY, "advanced");
        battery(PikoBlocks.COSMIC_BATTERY, "cosmic");

        for (String tier : java.util.List.of("copper", "steel", "cosmic")) {
            pipe(BuiltInRegistries.BLOCK.get(modLoc(tier + "_item_pipe")), tier + "_item_pipe", 4);
            pipe(BuiltInRegistries.BLOCK.get(modLoc(tier + "_fluid_pipe")), tier + "_fluid_pipe", 3);
            pipe(BuiltInRegistries.BLOCK.get(modLoc(tier + "_gas_pipe")), tier + "_gas_pipe", 3);
        }
        tank(PikoBlocks.TANK, "tank", "tank_glass");
        tank(PikoBlocks.GAS_TANK, "gas_tank", "gas_tank_glass");
        // Blocs liquides : seule la particule compte (le rendu vient du type de liquide)
        for (PikoFluids.Entry entry : PikoFluids.entries()) {
            if (entry.block() == null) {
                continue;
            }
            String texture = entry.fluid().molten() ? "block/molten_still" : "block/fluid_still";
            simpleBlock(entry.block().get(), models().getBuilder(entry.fluid().id()).texture("particle", modLoc(texture)));
        }

        cable(PikoBlocks.COPPER_CABLE, "copper_cable");
        cable(PikoBlocks.STEEL_CABLE, "steel_cable");
        cable(PikoBlocks.COSMIC_CABLE, "cosmic_cable");
        cable(PikoBlocks.STELLAR_CABLE, "stellar_cable");
        stellaria();
        stellariaFamilies();
        stellariaWoods();

        // Blocs de la compat Create : on n'utilise que leurs noms pour ne pas charger de classe Create.
        if (CreateCompat.isLoaded()) {
            kinetic("kinetic_dynamo");
            kinetic("electric_motor");
            // Circuit a mi-assemblage : modele 3D terne
            itemModels().withExistingParent("incomplete_advanced_circuit", modLoc("item/gadget/incomplete_advanced_circuit"));
        }
    }

    /** Blocs de Stellaria, portail stellaire et teleporteur. */
    private void stellaria() {
        for (var cube : List.of(PikoBlocks.ASTRAL_STONE, PikoBlocks.ASTRAL_BRICKS, PikoBlocks.STARWOOD_PLANKS, PikoBlocks.CELESTIUM_BLOCK, PikoBlocks.STELLAR_PORTAL_FRAME, PikoBlocks.SANCTUARY_BRICKS, PikoBlocks.SEALED_SANCTUARY_BRICKS,
                PikoBlocks.SANCTUARY_DOOR, PikoBlocks.STELLAR_LANTERN,
                PikoBlocks.VOID_ALTAR, PikoBlocks.ABYSS_PEDESTAL, PikoBlocks.ABYSS_BRICKS, PikoBlocks.CROWN_SOCLE, PikoBlocks.HOURGLASS_SOCKET, PikoBlocks.DIAL_SOCLE)) {
            simpleBlockWithItem(cube.get(), cubeAll(cube.get()));
        }
        // Pilier de la Couronne : une texture par etat de fissure (intact, fele, fondu), l'objet montre l'intact
        var pillars = new net.neoforged.neoforge.client.model.generators.ModelFile[3];
        for (int cracks = 0; cracks < pillars.length; cracks++) {
            pillars[cracks] = models().cubeAll("crown_pillar_" + cracks, modLoc("block/crown_pillar_" + cracks));
        }
        getVariantBuilder(PikoBlocks.CROWN_PILLAR.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(pillars[state.getValue(fr.piko.stellaria.CrownPillarBlock.CRACKS)]).build());
        simpleBlockItem(PikoBlocks.CROWN_PILLAR.get(), pillars[0]);
        // Marque d'heure du Cadran : une texture eteinte, une allumee ; l'objet montre l'eteinte
        var markOff = models().cubeAll("hour_mark", modLoc("block/hour_mark"));
        var markOn = models().cubeAll("hour_mark_lit", modLoc("block/hour_mark_lit"));
        getVariantBuilder(PikoBlocks.HOUR_MARK.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(fr.piko.stellaria.HourMarkBlock.LIT) ? markOn : markOff).build());
        simpleBlockItem(PikoBlocks.HOUR_MARK.get(), markOff);
        // Pierre d'horizon : intacte, qui craque, rongee ; l'objet montre l'intacte
        var horizon = new net.neoforged.neoforge.client.model.generators.ModelFile[3];
        for (int erode = 0; erode < horizon.length; erode++) {
            horizon[erode] = models().cubeAll("horizon_stone_" + erode, modLoc("block/horizon_stone_" + erode));
        }
        getVariantBuilder(PikoBlocks.HORIZON_STONE.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(horizon[state.getValue(fr.piko.stellaria.HorizonStoneBlock.ERODE)]).build());
        simpleBlockItem(PikoBlocks.HORIZON_STONE.get(), horizon[0]);
        // Pylone d'ancrage du Puits : une texture eteinte, une allumee ; l'objet montre l'eteinte
        var pylonOff = models().cubeAll("anchor_pylon", modLoc("block/anchor_pylon"));
        var pylonOn = models().cubeAll("anchor_pylon_lit", modLoc("block/anchor_pylon_lit"));
        getVariantBuilder(PikoBlocks.ANCHOR_PYLON.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(fr.piko.stellaria.AnchorPylonBlock.LIT) ? pylonOn : pylonOff).build());
        simpleBlockItem(PikoBlocks.ANCHOR_PYLON.get(), pylonOff);
        simpleBlockWithItem(PikoBlocks.WELL_ALTAR.get(), cubeAll(PikoBlocks.WELL_ALTAR.get()));
        ore(PikoBlocks.CELESTIUM_ORE, modLoc("block/astral_stone"));
        ore(PikoBlocks.AURORITE_ORE, modLoc("block/astral_stone"));
        ore(PikoBlocks.ABYSSITE_ORE, modLoc("block/astral_stone"));
        simpleBlockWithItem(PikoBlocks.STELLAR_GRASS.get(), models().cubeBottomTop("stellar_grass", modLoc("block/stellar_grass_side"),
                modLoc("block/astral_stone"), modLoc("block/stellar_grass_top")));
        // Sols des nouveaux biomes : herbes de pierre astrale (dessous en pierre), herbe du neant (dessous en terre), cubes simples
        for (var grass : fr.piko.registry.StellariaBiomeBlocks.STONE_GRASSES) {
            String name = grass.getId().getPath();
            simpleBlockWithItem(grass.get(), models().cubeBottomTop(name, modLoc("block/" + name + "_side"), modLoc("block/astral_stone"),
                    modLoc("block/" + name + "_top")));
        }
        simpleBlockWithItem(fr.piko.registry.StellariaBiomeBlocks.VOID_GRASS.get(), models().cubeBottomTop("void_grass", modLoc("block/void_grass_side"),
                modLoc("block/void_soil"), modLoc("block/void_grass_top")));
        for (var cube : List.of(fr.piko.registry.StellariaBiomeBlocks.VOID_SOIL, fr.piko.registry.StellariaBiomeBlocks.STAR_SAND,
                fr.piko.registry.StellariaBiomeBlocks.STAR_SNOW, fr.piko.registry.StellariaBiomeBlocks.STAR_ICE,
                fr.piko.registry.StellariaBiomeBlocks.STAR_ASH, fr.piko.registry.StellariaBiomeBlocks.SCORIA,
                fr.piko.registry.StellariaBiomeBlocks.EMBER_ASH, fr.piko.registry.StellariaBiomeBlocks.SKY_CORAL_PINK,
                fr.piko.registry.StellariaBiomeBlocks.SKY_CORAL_TEAL, fr.piko.registry.StellariaBiomeBlocks.SKY_CORAL_LILAC)) {
            simpleBlockWithItem(cube.get(), cubeAll(cube.get()));
        }
        logBlock(PikoBlocks.STARWOOD_LOG.get());
        simpleBlockItem(PikoBlocks.STARWOOD_LOG.get(), models().getExistingFile(modLoc("block/starwood_log")));
        simpleBlockWithItem(PikoBlocks.AURORA_LEAVES.get(), models().cubeAll("aurora_leaves", modLoc("block/aurora_leaves"))
                .renderType("cutout_mipped"));
        for (var plant : List.of(PikoBlocks.STARWOOD_SAPLING, PikoBlocks.COMET_FLOWER)) {
            String name = plant.getId().getPath();
            simpleBlock(plant.get(), models().cross(name, modLoc("block/" + name)).renderType("cutout"));
            flatItem(name);
        }
        // Cristal celeste : comme l'amethyste, tourne selon la face sur laquelle il pousse
        ModelFile crystal = models().cross("sky_crystal", modLoc("block/sky_crystal")).renderType("cutout");
        getVariantBuilder(PikoBlocks.SKY_CRYSTAL.get()).forAllStatesExcept(state -> {
            Direction facing = state.getValue(BlockStateProperties.FACING);
            int x = facing == Direction.DOWN ? 180 : facing == Direction.UP ? 0 : 90;
            int y = facing.getAxis().isHorizontal() ? ((int) facing.toYRot() + 180) % 360 : 0;
            return ConfiguredModel.builder().modelFile(crystal).rotationX(x).rotationY(y).build();
        }, BlockStateProperties.WATERLOGGED);
        flatItem("sky_crystal");
        // Surface du portail : meme forme que le portail du Nether, texture animee translucide
        ModelFile portalNs = models().withExistingParent("stellar_portal_ns", mcLoc("block/nether_portal_ns"))
                .texture("portal", modLoc("block/stellar_portal")).texture("particle", modLoc("block/stellar_portal")).renderType("translucent");
        ModelFile portalEw = models().withExistingParent("stellar_portal_ew", mcLoc("block/nether_portal_ew"))
                .texture("portal", modLoc("block/stellar_portal")).texture("particle", modLoc("block/stellar_portal")).renderType("translucent");
        getVariantBuilder(PikoBlocks.STELLAR_PORTAL.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(fr.piko.stellaria.StellarPortalBlock.AXIS) == Direction.Axis.X ? portalNs : portalEw).build());
        machine(PikoBlocks.STELLAR_PORTAL_CONTROLLER, "stellar_portal_controller");
        machine(PikoBlocks.TELEPORTER, "teleporter");
        // Autel : socle, colonne et plateau dont l'etoile brille
        var altar = models().withExistingParent("stellar_altar", mcLoc("block/block"))
                .texture("bricks", modLoc("block/astral_bricks")).texture("side", modLoc("block/stellar_altar_side"))
                .texture("top", modLoc("block/stellar_altar_top")).texture("particle", modLoc("block/astral_bricks"));
        altar.element().from(1, 0, 1).to(15, 4, 15).allFaces((d, f) -> f.texture(d.getAxis().isVertical() ? "#bricks" : "#side")
                .uvs(1, d.getAxis().isVertical() ? 1 : 12, 15, d.getAxis().isVertical() ? 15 : 16)).end();
        altar.element().from(3, 4, 3).to(13, 11, 13).allFaces((d, f) -> f.texture("#bricks").uvs(3, 5, 13, 12)).end();
        altar.element().from(2, 11, 2).to(14, 14, 14).allFaces((d, f) -> f.texture(d == Direction.UP ? "#top" : "#side")
                .uvs(2, d.getAxis().isVertical() ? 2 : 0, 14, d.getAxis().isVertical() ? 14 : 3)).end();
        altar.element().from(2, 14, 2).to(14, 14.05f, 14).face(Direction.UP).uvs(2, 2, 14, 14).texture("#top").end()
                .shade(false).emissivity(15, 15).end();
        simpleBlockWithItem(PikoBlocks.STELLAR_ALTAR.get(), altar);
        // Trophee : un petit Gardien sur son socle
        var trophy = models().withExistingParent("guardian_trophy", mcLoc("block/block"))
                .texture("base", modLoc("block/astral_bricks")).texture("core", modLoc("block/guardian_core_block"))
                .texture("ring", modLoc("block/celestium_block")).texture("eye", modLoc("block/stellar_altar_top"))
                .texture("particle", modLoc("block/guardian_core_block"));
        trophy.element().from(3, 0, 3).to(13, 2, 13).allFaces((d, f) -> f.texture("#base").uvs(3, 3, 13, 13)).end();
        trophy.element().from(7, 2, 7).to(9, 4, 9).allFaces((d, f) -> f.texture("#ring").uvs(7, 7, 9, 9)).end();
        trophy.element().from(5, 4, 5).to(11, 10, 11).rotation().angle(45).axis(Direction.Axis.Y).origin(8, 7, 8).end()
                .allFaces((d, f) -> f.texture("#core").uvs(5, 5, 11, 11)).end();
        trophy.element().from(7, 6, 4.4f).to(9, 8, 5).face(Direction.NORTH).uvs(6, 6, 10, 10).texture("#eye").end()
                .shade(false).emissivity(15, 15).end();
        float[][] bars = {{2.5f, 6.5f, 2.5f, 13.5f, 7.5f, 3.5f}, {2.5f, 6.5f, 12.5f, 13.5f, 7.5f, 13.5f},
                {2.5f, 6.5f, 3.5f, 3.5f, 7.5f, 12.5f}, {12.5f, 6.5f, 3.5f, 13.5f, 7.5f, 12.5f}};
        for (float[] bar : bars) {
            trophy.element().from(bar[0], bar[1], bar[2]).to(bar[3], bar[4], bar[5]).allFaces((d, f) -> f.texture("#ring").uvs(0, 0, 4, 1)).end();
        }
        trophy.element().from(7.5f, 10, 7.5f).to(8.5f, 13, 8.5f).allFaces((d, f) -> f.texture("#ring").uvs(0, 0, 1, 3)).end();
        horizontalBlock(PikoBlocks.GUARDIAN_TROPHY.get(), trophy);
        simpleBlockItem(PikoBlocks.GUARDIAN_TROPHY.get(), trophy);
        archonTrophy();
        leviathanTrophy();
        dyingStarTrophy();
        chronarchTrophy();
        starDevourerTrophy();
    }

    // Zones de textures/block/archon_trophy.png [u1, v1, u2, v2], generes par script (TROPHY_UV)
    private static final float[] ROBE_FRONT = {0, 0, 8, 8}, ROBE_SIDE = {8, 0, 16, 8}, FACE = {0, 8, 5, 12}, HOOD = {5, 8, 8, 12},
            GOLD = {8, 8, 12, 12}, SKIN = {12, 8, 14, 12}, STAR = {14, 8, 16, 10}, PLAIN = {0, 12, 16, 16};

    /**
     * Trophee de l'Archonte, comme celui du Gardien : un socle de briques astrales, la petite pretresse aux mains jointes (robe
     * bleue a lisere d'or, voile aux yeux d'etoile) et, derriere sa tete, un halo de huit etoiles qui brillent dans le noir.
     */
    private void archonTrophy() {
        var model = models().withExistingParent("archon_trophy", mcLoc("block/block"))
                .texture("base", modLoc("block/astral_bricks")).texture("archon", modLoc("block/archon_trophy"))
                .texture("particle", modLoc("block/archon_trophy"));
        model.element().from(3, 0, 3).to(13, 2, 13).allFaces((d, f) -> f.texture("#base").uvs(3, 3, 13, 13)).end();
        // L'ourlet d'or, la robe, la ceinture, le buste et les epaules
        trophyPiece(model, new float[] {5, 2, 5.5f}, new float[] {11, 2.8f, 10.5f}, GOLD, GOLD, GOLD);
        trophyPiece(model, new float[] {5.5f, 2.8f, 6}, new float[] {10.5f, 7, 10}, ROBE_FRONT, ROBE_SIDE, PLAIN);
        trophyPiece(model, new float[] {5.8f, 7, 6.3f}, new float[] {10.2f, 7.5f, 9.7f}, GOLD, GOLD, GOLD);
        trophyPiece(model, new float[] {6, 7.5f, 6.5f}, new float[] {10, 9.6f, 9.5f}, new float[] {0, 0, 8, 5}, new float[] {8, 0, 16, 5}, PLAIN);
        trophyPiece(model, new float[] {5.4f, 9.6f, 6}, new float[] {10.6f, 10.8f, 10}, new float[] {8, 3, 16, 8}, new float[] {8, 3, 16, 8}, PLAIN);
        // Les avant-bras croises devant elle, les mains jointes
        trophyPiece(model, new float[] {6.3f, 8.2f, 5.3f}, new float[] {9.7f, 9.1f, 6.5f}, new float[] {8, 0, 16, 2}, new float[] {8, 0, 16, 2}, PLAIN);
        trophyPiece(model, new float[] {7.4f, 8.7f, 4.8f}, new float[] {8.6f, 10.2f, 5.4f}, SKIN, SKIN, SKIN);
        // La tete voilee
        trophyPiece(model, new float[] {6.5f, 10.8f, 6.6f}, new float[] {9.5f, 13.3f, 9.4f}, FACE, HOOD, new float[] {0, 12, 4, 15});
        // Le halo : huit etoiles autour de la tete, la plus grande en haut
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            float size = i == 0 ? 1.2f : 0.9f;
            float x = (float) (8 + 2.4 * Math.sin(angle)), y = (float) (12.1 + 2.4 * Math.cos(angle));
            model.element().from(x - size / 2, y - size / 2, 9.8f).to(x + size / 2, y + size / 2, 10.3f)
                    .allFaces((d, f) -> f.texture("#archon").uvs(STAR[0], STAR[1], STAR[2], STAR[3])).shade(false).emissivity(15, 15).end();
        }
        horizontalBlock(PikoBlocks.ARCHON_TROPHY.get(), model);
        simpleBlockItem(PikoBlocks.ARCHON_TROPHY.get(), model);
    }

    /** Une piece de la statuette : sa face avant (nord), ses cotes et son dos, son dessus et son dessous. */
    private static void trophyPiece(BlockModelBuilder model, float[] from, float[] to, float[] front, float[] side, float[] top) {
        trophyPiece(model, "#archon", from, to, front, side, top).end();
    }

    private static ModelBuilder<BlockModelBuilder>.ElementBuilder trophyPiece(BlockModelBuilder model, String texture, float[] from, float[] to,
            float[] front, float[] side, float[] top) {
        return model.element().from(from[0], from[1], from[2]).to(to[0], to[1], to[2]).allFaces((d, f) -> {
            float[] uv = d == Direction.NORTH ? front : d.getAxis().isVertical() ? top : side;
            f.texture(texture).uvs(uv[0], uv[1], uv[2], uv[3]);
        });
    }

    // Zones de textures/block/leviathan_trophy.png [u1, v1, u2, v2], generes par script (TROPHY_UV)
    private static final float[] SCALES = {0, 0, 8, 6}, BELLY = {8, 0, 12, 6}, BACK_LINE = {12, 0, 14, 6}, VOID_EYE = {14, 0, 16, 2},
            FANG = {14, 2, 15, 6}, HORN = {15, 2, 16, 6}, MOUTH = {0, 6, 6, 9}, SNOUT = {6, 6, 12, 9}, FIN = {0, 9, 8, 16},
            BONE = {8, 9, 10, 16}, SKULL = {12, 6, 16, 16};

    /**
     * Trophee du Leviathan : sur un socle de briques de l'Abime, un anneau du serpent enroule d'ou monte son cou, et sa tete tournee
     * vers l'avant : long museau aux crocs blancs, crete de trois cornes, deux cornes couchees, deux collerettes etoilees ; ses yeux
     * brillent dans le noir.
     */
    private void leviathanTrophy() {
        var model = models().withExistingParent("leviathan_trophy", mcLoc("block/block"))
                .texture("base", modLoc("block/abyss_bricks")).texture("leviathan", modLoc("block/leviathan_trophy"))
                .texture("particle", modLoc("block/leviathan_trophy"));
        String t = "#leviathan";
        model.element().from(2.5f, 0, 2.5f).to(13.5f, 1.5f, 13.5f).allFaces((d, f) -> f.texture("#base").uvs(2.5f, 2.5f, 13.5f, 13.5f)).end();
        model.element().from(3.5f, 1.5f, 3.5f).to(12.5f, 2.5f, 12.5f).allFaces((d, f) -> f.texture("#base").uvs(3.5f, 3.5f, 12.5f, 12.5f)).end();
        // Le corps enroule sur le socle, le bout de la queue et sa nageoire, le cou qui monte
        trophyPiece(model, t, new float[] {4, 2.5f, 7.5f}, new float[] {12, 4.5f, 12}, SCALES, SCALES, BACK_LINE).end();
        trophyPiece(model, t, new float[] {9.5f, 2.5f, 3.5f}, new float[] {11.5f, 4, 7.5f}, SCALES, SCALES, BACK_LINE).end();
        trophyPiece(model, t, new float[] {10.4f, 4, 3.6f}, new float[] {10.6f, 6.5f, 6.5f}, FIN, FIN, FIN).end();
        trophyPiece(model, t, new float[] {6, 4.5f, 8}, new float[] {10, 8, 11.5f}, BELLY, SCALES, BACK_LINE).end();
        // La tete : le crane, le museau, la machoire entrouverte et ses crocs
        trophyPiece(model, t, new float[] {5.5f, 7.5f, 5}, new float[] {10.5f, 10.5f, 11}, SCALES, SCALES, SKULL).end();
        trophyPiece(model, t, new float[] {6.3f, 7.9f, 1}, new float[] {9.7f, 9.9f, 5}, SNOUT, SCALES, SCALES).end();
        trophyPiece(model, t, new float[] {6.6f, 6.8f, 1.6f}, new float[] {9.4f, 7.7f, 5.5f}, MOUTH, BELLY, MOUTH).end();
        for (float x : new float[] {6.8f, 8.8f}) {
            trophyPiece(model, t, new float[] {x, 7.2f, 1.3f}, new float[] {x + 0.4f, 7.9f, 1.7f}, FANG, FANG, FANG).end();
        }
        // Les yeux, qui brillent
        for (float x : new float[] {5.25f, 10.45f}) {
            trophyPiece(model, t, new float[] {x, 9, 5.4f}, new float[] {x + 0.3f, 9.8f, 6.8f}, VOID_EYE, VOID_EYE, VOID_EYE)
                    .shade(false).emissivity(15, 15).end();
        }
        // La crete : trois cornes couchees vers l'arriere, de plus en plus hautes
        float[][] crest = {{6, 1.8f}, {7.8f, 2.6f}, {9.6f, 2.2f}};
        for (float[] horn : crest) {
            trophyPiece(model, t, new float[] {7.7f, 10.5f, horn[0]}, new float[] {8.3f, 10.5f + horn[1], horn[0] + 0.6f}, HORN, HORN, HORN)
                    .rotation().angle(22.5f).axis(Direction.Axis.X).origin(8, 10.5f, horn[0] + 0.3f).end().end();
        }
        // Les deux cornes couchees, les deux collerettes etoilees derriere les joues
        for (float x : new float[] {5.8f, 9.4f}) {
            trophyPiece(model, t, new float[] {x, 9.8f, 10}, new float[] {x + 0.8f, 10.6f, 13.5f}, BONE, BONE, BONE).end();
        }
        trophyPiece(model, t, new float[] {4.9f, 8, 8}, new float[] {5.1f, 10.5f, 11}, FIN, FIN, FIN)
                .rotation().angle(-22.5f).axis(Direction.Axis.Y).origin(5, 9, 8).end().end();
        trophyPiece(model, t, new float[] {10.9f, 8, 8}, new float[] {11.1f, 10.5f, 11}, FIN, FIN, FIN)
                .rotation().angle(22.5f).axis(Direction.Axis.Y).origin(11, 9, 8).end().end();
        horizontalBlock(PikoBlocks.LEVIATHAN_TROPHY.get(), model);
        simpleBlockItem(PikoBlocks.LEVIATHAN_TROPHY.get(), model);
    }

    // Zones de textures/block/dying_star_trophy.png [u1, v1, u2, v2], generes par script (TROPHY_UV)
    private static final float[] STAR_SURFACE = {0, 0, 8, 8}, STAR_SIDE = {0, 8, 8, 16}, STAR_RING = {8, 0, 16, 1},
            STAR_PLASMA = {8, 1, 16, 2}, STAR_PALE = {8, 2, 16, 3}, STAR_BEAD = {8, 3, 10, 5}, STAR_TRIM = {10, 3, 16, 5},
            STAR_CRUST = {8, 5, 16, 16};
    /** Le centre de la petite Etoile du trophee, au milieu du bloc, a 9 px du sol. */
    private static final float STAR_Y = 9;

    /**
     * Trophee de l'Etoile mourante : sur un socle de pierre astrale polie et sa croute refroidie, un pied d'or porte une petite Etoile
     * de cubes (sa tache en haut a gauche) et ses trois anneaux ronds : un anneau d'or perle a l'equateur, un grand anneau pale
     * dresse face au joueur et une couronne de perles de plasma penchee. L'Etoile et ses anneaux brillent dans le noir.
     */
    private void dyingStarTrophy() {
        var model = models().withExistingParent("dying_star_trophy", mcLoc("block/block"))
                .texture("base", modLoc("block/polished_astral_stone")).texture("star", modLoc("block/dying_star_trophy"))
                .texture("particle", modLoc("block/dying_star_trophy"));
        String t = "#star";
        model.element().from(2.5f, 0, 2.5f).to(13.5f, 1.5f, 13.5f).allFaces((d, f) -> f.texture("#base").uvs(2.5f, 2.5f, 13.5f, 13.5f)).end();
        trophyPiece(model, t, new float[] {4, 1.5f, 4}, new float[] {12, 2.5f, 12}, sub(STAR_CRUST, 0, 0, 8, 1), sub(STAR_CRUST, 0, 2, 8, 3),
                STAR_CRUST).end();
        trophyPiece(model, t, new float[] {7.3f, 2.5f, 7.3f}, new float[] {8.7f, 5.6f, 8.7f}, STAR_TRIM, STAR_TRIM, STAR_TRIM).end();
        // La sphere de cubes : des tiges, des dalles et un cube (des tailles un peu differentes : aucune face confondue)
        starPiece(model, 3.5f, 1.1f, 1.1f);
        starPiece(model, 1.1f, 3.5f, 1.1f);
        starPiece(model, 1.1f, 1.1f, 3.5f);
        starPiece(model, 2.6f, 2.6f, 1.4f);
        starPiece(model, 2.5f, 1.5f, 2.5f);
        starPiece(model, 1.45f, 2.55f, 2.55f);
        starPiece(model, 2.1f, 2.1f, 2.1f);
        // L'anneau d'or a l'equateur et ses perles, une jointure sur deux
        float inner = 4.9f, thick = 0.6f;
        roundRing(model, Direction.Axis.Y, inner, thick, 0.4f, STAR_RING);
        float vertex = (float) ((inner + thick / 2) / Math.cos(Math.PI / 16));
        for (int k = 0; k < 8; k++) {
            double angle = Math.PI / 16 + k * Math.PI / 4;
            float x = (float) (8 + vertex * Math.cos(angle)), z = (float) (8 + vertex * Math.sin(angle));
            glowing(trophyPiece(model, t, new float[] {x - 0.45f, STAR_Y - 0.45f, z - 0.45f}, new float[] {x + 0.45f, STAR_Y + 0.45f, z + 0.45f},
                    STAR_BEAD, STAR_BEAD, STAR_BEAD));
        }
        // Le grand anneau pale, dresse face au joueur, et la couronne de perles de plasma, penchee vers l'avant et sur le cote
        roundRing(model, Direction.Axis.Z, 5.9f, 0.5f, 0.45f, STAR_PALE);
        beadRing(model, 4.6f, 30, 35, 30, STAR_PLASMA);
        horizontalBlock(PikoBlocks.DYING_STAR_TROPHY.get(), model);
        simpleBlockItem(PikoBlocks.DYING_STAR_TROPHY.get(), model);
    }

    // Zones de textures/block/chronarch_trophy.png [u1, v1, u2, v2], generes par script (TROPHY_UV)
    private static final float[] CLOCK_CASE_TOP = {0, 0, 7, 7}, CLOCK_CASE_SIDE = {0, 7, 7, 10}, CLOCK_HOUSING = {0, 10, 7, 12},
            CLOCK_BELLY = {0, 12, 7, 16}, CLOCK_LEG = {7, 0, 8, 7}, CLOCK_JOINT = {8, 0, 9, 2}, CLOCK_EYE = {8, 2, 9, 3},
            CLOCK_POINT = {8, 3, 9, 5}, CLOCK_BELL = {9, 0, 12, 2}, CLOCK_TAIL = {9, 2, 12, 5}, CLOCK_POST = {12, 0, 13, 3},
            CLOCK_SUN = {13, 0, 16, 3}, CLOCK_SUN_BACK = {13, 3, 16, 6}, CLOCK_TRIM = {7, 7, 16, 8}, CLOCK_HEAD = {7, 8, 12, 11},
            CLOCK_BROW = {12, 8, 16, 9};
    /** Le boitier octogonal du trophee, bas sur ses pattes : le bas et le haut de ses flancs, son apotheme. */
    private static final float CLOCK_Y0 = 3.0f, CLOCK_Y1 = 5.0f, CLOCK_APOTHEM = 3.4f;

    /**
     * Trophee du Chronarque : sur un socle de pierre astrale polie, une petite araignee horlogere de bronze, tapie. Son boitier octogonal
     * (quatre barres qui se croisent, dont deux tournees de 45 degres) tient sur six pattes de laiton : la cuisse sort de sous le boitier et
     * monte au genou de vert-de-gris, le tibia redescend en s'ecartant jusqu'a sa pointe d'acier. Son cadran, penche vers l'avant
     * (textures/block/chronarch_trophy_face.png, anime : l'aiguille des minutes fait un tour en 8 images), est flanque de deux cloches de
     * reveil penchees vers l'exterieur ; devant, quatre yeux de rubis sous un front de bronze ; derriere, sa queue monte et se recourbe, et
     * porte le soleil du balancier, une etoile a huit branches. Le cadran, les yeux et le soleil brillent dans le noir.
     */
    private void chronarchTrophy() {
        var model = models().withExistingParent("chronarch_trophy", mcLoc("block/block"))
                .texture("base", modLoc("block/polished_astral_stone")).texture("clock", modLoc("block/chronarch_trophy"))
                .texture("face", modLoc("block/chronarch_trophy_face")).texture("particle", modLoc("block/chronarch_trophy"));
        String t = "#clock";
        model.element().from(2.5f, 0, 2.5f).to(13.5f, 1.5f, 13.5f).allFaces((d, f) -> f.texture("#base").uvs(2.5f, 2.5f, 13.5f, 13.5f)).end();
        // Le boitier : quatre barres de l'apotheme (deux droites, deux tournees de 45 degres), un peu decalees en hauteur pour que leurs
        // dessus ne se battent pas
        float a = CLOCK_APOTHEM, w = (float) (CLOCK_APOTHEM * Math.tan(Math.PI / 8)), middle = (CLOCK_Y0 + CLOCK_Y1) / 2;
        trophyPiece(model, t, new float[] {8 - a, CLOCK_Y0, 8 - w}, new float[] {8 + a, CLOCK_Y1, 8 + w}, CLOCK_CASE_SIDE, CLOCK_CASE_SIDE,
                CLOCK_CASE_TOP).end();
        float[] spins = {0, 45, -45};
        for (int k = 0; k < spins.length; k++) {
            float lift = 0.02f * (k + 1);
            var bar = trophyPiece(model, t, new float[] {8 - w, CLOCK_Y0 + lift, 8 - a}, new float[] {8 + w, CLOCK_Y1 - lift, 8 + a},
                    CLOCK_CASE_SIDE, CLOCK_CASE_SIDE, CLOCK_CASE_TOP);
            if (spins[k] != 0) {
                bar.rotation().angle(spins[k]).axis(Direction.Axis.Y).origin(8, middle, 8).end();
            }
            bar.end();
        }
        // Le cadran, penche vers l'avant : son logement de laiton, et la face animee sur le dessus (midi vers l'arriere)
        trophyPiece(model, t, new float[] {5.4f, CLOCK_Y1, 5.4f}, new float[] {10.6f, CLOCK_Y1 + 0.7f, 10.6f}, CLOCK_HOUSING, CLOCK_HOUSING,
                CLOCK_HOUSING).rotation().angle(-22.5f).axis(Direction.Axis.X).origin(8, CLOCK_Y1, 8).end().end();
        model.element().from(5.5f, CLOCK_Y1 + 0.72f, 5.5f).to(10.5f, CLOCK_Y1 + 0.72f, 10.5f).face(Direction.UP).uvs(16, 16, 0, 0)
                .texture("#face").end().rotation().angle(-22.5f).axis(Direction.Axis.X).origin(8, CLOCK_Y1, 8).end().shade(false)
                .emissivity(15, 15).end();
        // L'avant : la carapace, le front de bronze et les quatre yeux de rubis
        trophyPiece(model, t, new float[] {6.1f, 3.3f, 3.6f}, new float[] {9.9f, 4.7f, 4.7f}, CLOCK_HEAD, CLOCK_CASE_SIDE, CLOCK_CASE_TOP).end();
        trophyPiece(model, t, new float[] {5.9f, 4.7f, 3.5f}, new float[] {10.1f, 5.2f, 4.8f}, CLOCK_BROW, CLOCK_BROW, CLOCK_BROW).end();
        for (int k = 0; k < 4; k++) {
            float x = 6.35f + 0.9f * k;
            glowing(trophyPiece(model, t, new float[] {x, 3.8f, 3.4f}, new float[] {x + 0.6f, 4.4f, 3.6f}, CLOCK_EYE, CLOCK_EYE, CLOCK_EYE));
        }
        // Les six pattes {z, depart de la cuisse sous le boitier (cote gauche), longueur de la cuisse} : la cuisse monte a 45 degres
        // jusqu'au genou, le tibia redescend penche de 22,5 degres vers l'exterieur, sa pointe d'acier pose sur le socle
        float[][] legs = {{5.4f, 6.2f, 1.8f}, {8, 5.4f, 1.8f}, {10.6f, 6.2f, 1.8f}};
        float slant = (float) Math.toRadians(22.5), point = 0.9f;
        for (float[] leg : legs) {
            float z = leg[0], root = leg[1], length = leg[2];
            float reach = (float) (length / Math.sqrt(2)), kneeY = middle + reach;
            float shin = (float) ((kneeY - 1.5f) / Math.cos(slant)) - point;
            for (int side : new int[] {-1, 1}) {
                float rootX = side < 0 ? root : 16 - root, knee = rootX + side * reach;
                float[] from = side < 0 ? new float[] {rootX - length, middle - 0.4f, z - 0.4f} : new float[] {rootX, middle - 0.4f, z - 0.4f};
                float[] to = side < 0 ? new float[] {rootX, middle + 0.4f, z + 0.4f} : new float[] {rootX + length, middle + 0.4f, z + 0.4f};
                trophyPiece(model, t, from, to, CLOCK_LEG, CLOCK_LEG, CLOCK_LEG).rotation().angle(side < 0 ? -45 : 45)
                        .axis(Direction.Axis.Z).origin(rootX, middle, z).end().end();
                trophyPiece(model, t, new float[] {knee - 0.45f, kneeY - 0.45f, z - 0.45f}, new float[] {knee + 0.45f, kneeY + 0.45f, z + 0.45f},
                        CLOCK_JOINT, CLOCK_JOINT, CLOCK_JOINT).end();
                // le tibia et sa pointe, droits sous le genou puis penches autour de lui
                float lean = side < 0 ? -22.5f : 22.5f;
                trophyPiece(model, t, new float[] {knee - 0.32f, kneeY - shin, z - 0.32f}, new float[] {knee + 0.32f, kneeY, z + 0.32f},
                        CLOCK_LEG, CLOCK_LEG, CLOCK_LEG).rotation().angle(lean).axis(Direction.Axis.Z).origin(knee, kneeY, z).end().end();
                trophyPiece(model, t, new float[] {knee - 0.2f, kneeY - shin - point, z - 0.2f}, new float[] {knee + 0.2f, kneeY - shin, z + 0.2f},
                        CLOCK_POINT, CLOCK_POINT, CLOCK_POINT).rotation().angle(lean).axis(Direction.Axis.Z).origin(knee, kneeY, z).end().end();
            }
        }
        // Les deux cloches de reveil, sur leur montant, penchees vers l'exterieur de part et d'autre du cadran : le bord evase, la
        // cloche, la calotte
        float[][] bell = {{1.1f, 0, 0.35f}, {0.85f, 0.35f, 1.2f}, {0.45f, 1.2f, 1.6f}};
        for (int side : new int[] {-1, 1}) {
            float x = side < 0 ? 4.9f : 11.1f, top = CLOCK_Y1 + 1.6f, z = 8.65f;
            trophyPiece(model, t, new float[] {x - 0.25f, CLOCK_Y1, z - 0.25f}, new float[] {x + 0.25f, top, z + 0.25f}, CLOCK_POST, CLOCK_POST,
                    CLOCK_POST).end();
            for (float[] ring : bell) {
                float r = ring[0];
                trophyPiece(model, t, new float[] {x - r, top + ring[1], z - r}, new float[] {x + r, top + ring[2], z + r}, CLOCK_BELL,
                        CLOCK_BELL, CLOCK_BELL).rotation().angle(side < 0 ? 22.5f : -22.5f).axis(Direction.Axis.Z).origin(x, top, z).end()
                        .end();
            }
        }
        // La queue : elle sort de l'arriere en penchant en arriere, monte, se recourbe vers l'avant et porte le soleil du balancier,
        // deux carres dont l'un tourne de 45 degres (une etoile a huit branches)
        trophyPiece(model, t, new float[] {7.3f, 4.2f, 11.0f}, new float[] {8.7f, 7.2f, 12.3f}, CLOCK_TAIL, CLOCK_TAIL, CLOCK_TAIL)
                .rotation().angle(22.5f).axis(Direction.Axis.X).origin(8, 4.2f, 11.6f).end().end();
        trophyPiece(model, t, new float[] {7.4f, 6.7f, 12.0f}, new float[] {8.6f, 9.4f, 13.2f}, CLOCK_TAIL, CLOCK_TAIL, CLOCK_TAIL).end();
        trophyPiece(model, t, new float[] {7.5f, 9.0f, 10.6f}, new float[] {8.5f, 10.2f, 13.0f}, CLOCK_TAIL, CLOCK_TAIL, CLOCK_TAIL)
                .rotation().angle(-22.5f).axis(Direction.Axis.X).origin(8, 9.6f, 12.6f).end().end();
        for (int k = 0; k < 2; k++) {
            float inset = 0.03f * k;
            var sun = trophyPiece(model, t, new float[] {6.5f, 8.1f, 10.0f + inset}, new float[] {9.5f, 11.1f, 10.6f - inset}, CLOCK_SUN,
                    CLOCK_TRIM, CLOCK_TRIM).face(Direction.SOUTH).uvs(CLOCK_SUN_BACK[0], CLOCK_SUN_BACK[1], CLOCK_SUN_BACK[2], CLOCK_SUN_BACK[3])
                    .end();
            if (k == 1) {
                sun.rotation().angle(45).axis(Direction.Axis.Z).origin(8, 9.6f, 10.3f).end();
            }
            glowing(sun);
        }
        horizontalBlock(PikoBlocks.CHRONARCH_TROPHY.get(), model);
        simpleBlockItem(PikoBlocks.CHRONARCH_TROPHY.get(), model);
    }

    // Zones de textures/block/star_devourer_trophy.png [u1, v1, u2, v2], generes par script (TROPHY_UV)
    private static final float[] HOLE_SPHERE = {0, 0, 8, 8}, HOLE_PLATE = {8, 0, 16, 8}, HOLE_PLATE_SIDE = {0, 8, 8, 9},
            HOLE_FOOT = {8, 8, 10, 13}, HOLE_COLLAR = {10, 8, 13, 11};
    /** Le centre de la sphere noire du trophee (6 px de diametre) et de son disque. */
    private static final float HOLE_Y = 7.8f;

    /**
     * Trophee du Devoreur d'etoiles : sur un socle de pierre astrale polie, la plaque noire de l'horizon cerclee de violet ; dessus, un
     * petit pied d'ombre porte une sphere noire de 6 px (des tiges, des dalles et un cube, de tailles un peu differentes : aucune face
     * confondue), et son disque d'accretion, un plan de 14 px penche de 22,5 degres sur le cote qui la traverse en son milieu. Le disque
     * (textures/block/star_devourer_trophy_disk.png, anime : il tourne en 8 images, sa bande interieure deux fois plus vite que
     * l'exterieure) est decoupe (rendu cutout), brille dans le noir, et se voit des deux cotes ; son trou passe sous la sphere.
     */
    private void starDevourerTrophy() {
        var model = models().withExistingParent("star_devourer_trophy", mcLoc("block/block"))
                .texture("base", modLoc("block/polished_astral_stone")).texture("hole", modLoc("block/star_devourer_trophy"))
                .texture("disk", modLoc("block/star_devourer_trophy_disk")).texture("particle", modLoc("block/star_devourer_trophy"))
                .renderType("cutout");
        String t = "#hole";
        model.element().from(2.5f, 0, 2.5f).to(13.5f, 1.5f, 13.5f).allFaces((d, f) -> f.texture("#base").uvs(2.5f, 2.5f, 13.5f, 13.5f)).end();
        // La plaque de l'horizon, le pied et sa collerette
        trophyPiece(model, t, new float[] {4, 1.5f, 4}, new float[] {12, 2, 12}, HOLE_PLATE_SIDE, HOLE_PLATE_SIDE, HOLE_PLATE).end();
        trophyPiece(model, t, new float[] {6.5f, 2, 6.5f}, new float[] {9.5f, 2.6f, 9.5f}, HOLE_COLLAR, HOLE_COLLAR, HOLE_COLLAR).end();
        trophyPiece(model, t, new float[] {7.2f, 2.6f, 7.2f}, new float[] {8.8f, HOLE_Y - 2.8f, 8.8f}, HOLE_FOOT, HOLE_FOOT,
                sub(HOLE_FOOT, 0, 0, 2, 2)).end();
        // La sphere : trois tiges, trois dalles et un cube (rayon 3 px)
        holePiece(model, 3.0f, 1.05f, 1.05f);
        holePiece(model, 1.05f, 3.0f, 1.05f);
        holePiece(model, 1.05f, 1.05f, 3.0f);
        holePiece(model, 2.25f, 2.25f, 1.2f);
        holePiece(model, 2.2f, 1.25f, 2.2f);
        holePiece(model, 1.3f, 2.15f, 2.15f);
        holePiece(model, 1.8f, 1.8f, 1.8f);
        // Le disque : un plan sans epaisseur (dessus et dessous), 14 px de cote, penche sur le cote autour du centre de la sphere
        glowing(model.element().from(1, HOLE_Y, 1).to(15, HOLE_Y, 15)
                .face(Direction.UP).uvs(1, 1, 15, 15).texture("#disk").end()
                .face(Direction.DOWN).uvs(1, 15, 15, 1).texture("#disk").end()
                .rotation().angle(22.5f).axis(Direction.Axis.Z).origin(8, HOLE_Y, 8).end());
        horizontalBlock(PikoBlocks.STAR_DEVOURER_TROPHY.get(), model);
        simpleBlockItem(PikoBlocks.STAR_DEVOURER_TROPHY.get(), model);
    }

    /**
     * Une piece de la sphere du trophee, centree sur elle (demi-tailles hx, hy, hz) : chaque face prend dans la zone de la sphere le
     * morceau centre de sa taille (le bord de la zone, violet nuit, ne se voit qu'au bord de la silhouette).
     */
    private static void holePiece(BlockModelBuilder model, float hx, float hy, float hz) {
        trophyPiece(model, "#hole", new float[] {8 - hx, HOLE_Y - hy, 8 - hz}, new float[] {8 + hx, HOLE_Y + hy, 8 + hz},
                around(HOLE_SPHERE, hx, hy), around(HOLE_SPHERE, hz, hy), around(HOLE_SPHERE, hx, hz)).end();
    }

    /**
     * Une piece de la petite Etoile, centree sur elle (demi-tailles hx, hy, hz) : chaque face prend dans sa zone le morceau qui
     * correspond a sa place sur la sphere (8 px pour son diametre), la surface est continue d'une piece a l'autre.
     */
    private static void starPiece(BlockModelBuilder model, float hx, float hy, float hz) {
        glowing(trophyPiece(model, "#star", new float[] {8 - hx, STAR_Y - hy, 8 - hz}, new float[] {8 + hx, STAR_Y + hy, 8 + hz},
                around(STAR_SURFACE, hx, hy), around(STAR_SIDE, hz, hy), around(STAR_SURFACE, hx, hz)));
    }

    /** Le morceau d'une zone de 8 x 8 centre en son milieu, de demi-largeur halfU et de demi-hauteur halfV. */
    private static float[] around(float[] zone, float halfU, float halfV) {
        float u = (zone[0] + zone[2]) / 2, v = (zone[1] + zone[3]) / 2;
        return new float[] {u - halfU, v - halfV, u + halfU, v + halfV};
    }

    /** Le morceau [u1, v1, u2, v2] d'une zone, en pixels depuis son coin. */
    private static float[] sub(float[] zone, float u1, float v1, float u2, float v2) {
        return new float[] {zone[0] + u1, zone[1] + v1, zone[0] + u2, zone[1] + v2};
    }

    /**
     * Un anneau rond autour de la petite Etoile, d'axe axis : seize barres (rayon interieur radius, epaisseur thick vers l'exterieur,
     * largeur width le long de l'axe), chacune tiree de l'une des quatre barres droites et tournee de 0, 22,5 ou 45 degres autour de
     * l'axe (les seuls angles des modeles de bloc). Une barre sur deux est un peu plus etroite : aucune face confondue aux jointures.
     */
    private static void roundRing(BlockModelBuilder model, Direction.Axis axis, float radius, float thick, float width, float[] uv) {
        float half = (float) ((radius + thick) * Math.tan(Math.PI / 16)) + 0.05f;
        for (int k = 0; k < 16; k++) {
            float position = k * 22.5f;
            int side = Math.round(position / 90f);
            float turn = position - side * 90f;
            float w = (k % 2 == 0 ? width : width - 0.08f) / 2;
            // Coordonnees dans le plan de l'anneau : (radial, tangent) pour la barre droite du cote side, puis l'axe
            float r0 = radius, r1 = radius + thick;
            float[] a = new float[2], b = new float[2];
            switch (side % 4) {
                case 0 -> { a[0] = r0; a[1] = r1; b[0] = -half; b[1] = half; }
                case 1 -> { a[0] = -half; a[1] = half; b[0] = r0; b[1] = r1; }
                case 2 -> { a[0] = -r1; a[1] = -r0; b[0] = -half; b[1] = half; }
                default -> { a[0] = -half; a[1] = half; b[0] = -r1; b[1] = -r0; }
            }
            float[] from, to;
            switch (axis) {
                case Y -> { from = new float[] {8 + a[0], STAR_Y - w, 8 + b[0]}; to = new float[] {8 + a[1], STAR_Y + w, 8 + b[1]}; }
                case Z -> { from = new float[] {8 + a[0], STAR_Y + b[0], 8 - w}; to = new float[] {8 + a[1], STAR_Y + b[1], 8 + w}; }
                default -> { from = new float[] {8 - w, STAR_Y + a[0], 8 + b[0]}; to = new float[] {8 + w, STAR_Y + a[1], 8 + b[1]}; }
            }
            var piece = trophyPiece(model, "#star", from, to, uv, uv, uv);
            if (turn != 0) {
                piece.rotation().angle(turn).axis(axis).origin(8, STAR_Y, 8).end();
            }
            glowing(piece);
        }
    }

    /**
     * Une couronne de count perles (des cubes, que les modeles de bloc n'ont pas besoin de tourner) sur un cercle de rayon radius
     * autour de la petite Etoile, penche de tilt degres autour de l'axe X puis tourne de turn degres autour de l'axe Y.
     */
    private static void beadRing(BlockModelBuilder model, float radius, int count, double tilt, double turn, float[] uv) {
        double t = Math.toRadians(tilt), y = Math.toRadians(turn);
        // Les deux directions du plan : X et Z penche autour de X, puis les deux tournees autour de Y
        double[] u = {Math.cos(y), 0, -Math.sin(y)};
        double[] v = {Math.cos(t) * Math.sin(y), Math.sin(t), Math.cos(t) * Math.cos(y)};
        for (int k = 0; k < count; k++) {
            double angle = 2 * Math.PI * k / count;
            float x = (float) (8 + radius * (Math.cos(angle) * u[0] + Math.sin(angle) * v[0]));
            float h = (float) (STAR_Y + radius * (Math.cos(angle) * u[1] + Math.sin(angle) * v[1]));
            float z = (float) (8 + radius * (Math.cos(angle) * u[2] + Math.sin(angle) * v[2]));
            float r = k % 2 == 0 ? 0.42f : 0.36f;
            float[] bead = sub(uv, k % 8, 0, k % 8 + 1, 1);
            glowing(trophyPiece(model, "#star", new float[] {x - r, h - r, z - r}, new float[] {x + r, h + r, z + r}, bead, bead, bead));
        }
    }

    /** Une piece qui brille dans le noir : sans ombrage, pleinement lumineuse. */
    private static void glowing(ModelBuilder<BlockModelBuilder>.ElementBuilder piece) {
        piece.shade(false).emissivity(15, 15).end();
    }

    /** Familles de construction, plantes et decoration en voxels de Stellaria. */
    private void stellariaFamilies() {
        family(PikoBlocks.ASTRAL_STONE, PikoBlocks.ASTRAL_STONE_STAIRS, PikoBlocks.ASTRAL_STONE_SLAB, PikoBlocks.ASTRAL_STONE_WALL);
        family(PikoBlocks.ASTRAL_BRICKS, PikoBlocks.ASTRAL_BRICK_STAIRS, PikoBlocks.ASTRAL_BRICK_SLAB, PikoBlocks.ASTRAL_BRICK_WALL);
        family(PikoBlocks.SANCTUARY_BRICKS, PikoBlocks.SANCTUARY_BRICK_STAIRS, PikoBlocks.SANCTUARY_BRICK_SLAB, PikoBlocks.SANCTUARY_BRICK_WALL);
        family(PikoBlocks.STARWOOD_PLANKS, PikoBlocks.STARWOOD_STAIRS, PikoBlocks.STARWOOD_SLAB, null);
        for (var cube : List.of(PikoBlocks.POLISHED_ASTRAL_STONE, PikoBlocks.CHISELED_SANCTUARY_BRICKS, PikoBlocks.CRACKED_SANCTUARY_BRICKS)) {
            simpleBlockWithItem(cube.get(), cubeAll(cube.get()));
        }
        axisBlock(PikoBlocks.SANCTUARY_PILLAR.get(), modLoc("block/sanctuary_pillar_side"), modLoc("block/sanctuary_pillar_top"));
        simpleBlockItem(PikoBlocks.SANCTUARY_PILLAR.get(), models().getExistingFile(modLoc("block/sanctuary_pillar")));
        ResourceLocation planks = modLoc("block/starwood_planks");
        fenceBlock(PikoBlocks.STARWOOD_FENCE.get(), planks);
        itemModels().withExistingParent("starwood_fence", mcLoc("block/fence_inventory")).texture("texture", planks);
        fenceGateBlock(PikoBlocks.STARWOOD_FENCE_GATE.get(), planks);
        simpleBlockItem(PikoBlocks.STARWOOD_FENCE_GATE.get(), models().getExistingFile(modLoc("block/starwood_fence_gate")));
        doorBlockWithRenderType(PikoBlocks.STARWOOD_DOOR.get(), modLoc("block/starwood_door_bottom"), modLoc("block/starwood_door_top"), "cutout");
        itemModels().basicItem(PikoBlocks.STARWOOD_DOOR.get().asItem());
        trapdoorBlockWithRenderType(PikoBlocks.STARWOOD_TRAPDOOR.get(), modLoc("block/starwood_trapdoor"), true, "cutout");
        simpleBlockItem(PikoBlocks.STARWOOD_TRAPDOOR.get(), models().getExistingFile(modLoc("block/starwood_trapdoor_bottom")));
        for (var plant : List.of(PikoBlocks.STAR_GRASS, PikoBlocks.MOON_BLOOM)) {
            String name = plant.getId().getPath();
            simpleBlock(plant.get(), models().cross(name, modLoc("block/" + name)).renderType("cutout"));
            flatItem(name);
        }
        // Vignes d'aurore : tiges continues dans la grappe, qui s'achevent au dernier segment
        ModelFile vines = models().cross("aurora_vines", modLoc("block/aurora_vines")).renderType("cutout");
        ModelFile vinesTip = models().cross("aurora_vines_tip", modLoc("block/aurora_vines_tip")).renderType("cutout");
        getVariantBuilder(PikoBlocks.AURORA_VINES.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(fr.piko.stellaria.AuroraVinesBlock.TIP) ? vinesTip : vines).build());
        flatItem("aurora_vines_tip");
        itemModels().withExistingParent("aurora_vines", modLoc("item/aurora_vines_tip"));
        // Decoration en voxels : modeles generes depuis les modeles 3D par script
        ModelFile lower = models().getExistingFile(modLoc("block/decor/star_statue_lower"));
        ModelFile upper = models().getExistingFile(modLoc("block/decor/star_statue_upper"));
        getVariantBuilder(PikoBlocks.STAR_STATUE.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(fr.piko.stellaria.TallDecorBlock.HALF) == DoubleBlockHalf.LOWER ? lower : upper)
                .rotationY(((int) state.getValue(fr.piko.stellaria.DecorBlock.FACING).toYRot() + 180) % 360).build());
        itemModels().withExistingParent("star_statue", modLoc("item/decor/star_statue"));
        for (var decor : List.of(PikoBlocks.TELESCOPE, PikoBlocks.ORRERY)) {
            String name = decor.getId().getPath();
            horizontalBlock(decor.get(), models().getExistingFile(modLoc("block/decor/" + name)));
            itemModels().withExistingParent(name, modLoc("block/decor/" + name));
        }
    }

    /** Bois des nouveaux biomes (feuilles et pousse seulement s'il y en a) et lunebaies. */
    private void stellariaWoods() {
        for (var wood : StellariaWoods.ALL) {
            logBlock(wood.log().get());
            simpleBlockItem(wood.log().get(), models().getExistingFile(modLoc("block/" + wood.log().getId().getPath())));
            simpleBlockWithItem(wood.planks().get(), cubeAll(wood.planks().get()));
            if (wood.leaves() != null) {
                String leaves = wood.leaves().getId().getPath();
                ModelFile plain = models().cubeAll(leaves, modLoc("block/" + leaves)).renderType("cutout_mipped");
                if (wood.leaves().get() instanceof FruitLeavesBlock) {
                    // feuilles a fruit : un modele sans fruit (aussi celui de l'objet) et un modele avec ses fruits dessines
                    ModelFile fruit = models().cubeAll(leaves + "_fruit", modLoc("block/" + leaves + "_fruit")).renderType("cutout_mipped");
                    getVariantBuilder(wood.leaves().get()).forAllStatesExcept(state -> ConfiguredModel.builder()
                            .modelFile(state.getValue(FruitLeavesBlock.FRUIT) == FruitLeavesBlock.Fruit.RIPE ? fruit : plain).build(), LeavesBlock.DISTANCE, LeavesBlock.PERSISTENT,
                            LeavesBlock.WATERLOGGED);
                    simpleBlockItem(wood.leaves().get(), plain);
                } else {
                    simpleBlockWithItem(wood.leaves().get(), plain);
                }
            }
            if (wood.sapling() != null) {
                String sapling = wood.sapling().getId().getPath();
                simpleBlock(wood.sapling().get(), models().cross(sapling, modLoc("block/" + sapling)).renderType("cutout"));
                flatItem(sapling);
            }
            family(wood.planks(), wood.stairs(), wood.slab(), null);
        }
        // Lunebaies : bout et corps de la liane, avec ou sans baies (l'age du bout ne change pas son allure)
        ModelFile[] tips = {vines("moonberry_vines"), vines("moonberry_vines_lit")};
        ModelFile[] bodies = {vines("moonberry_vines_plant"), vines("moonberry_vines_plant_lit")};
        getVariantBuilder(StellariaBiomeBlocks.MOONBERRY_VINES.get()).forAllStatesExcept(state -> ConfiguredModel.builder()
                .modelFile(tips[state.getValue(MoonberryVinesBlock.BERRIES) ? 1 : 0]).build(), GrowingPlantHeadBlock.AGE);
        getVariantBuilder(StellariaBiomeBlocks.MOONBERRY_VINES_PLANT.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(bodies[state.getValue(MoonberryVinesBlock.BERRIES) ? 1 : 0]).build());
        itemModels().basicItem(StellariaBiomeBlocks.MOONBERRIES.get());
        // Lianes nebuleuses : meme principe que les vignes d'aurore (tige continue, bout qui s'acheve) ; fougere en croix
        ModelFile nebulaVines = vines("nebula_vines");
        ModelFile nebulaVinesTip = vines("nebula_vines_tip");
        getVariantBuilder(StellariaBiomeBlocks.NEBULA_VINES.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(fr.piko.stellaria.AuroraVinesBlock.TIP) ? nebulaVinesTip : nebulaVines).build());
        flatItem("nebula_vines_tip");
        itemModels().withExistingParent("nebula_vines", modLoc("item/nebula_vines_tip"));
        simpleBlock(StellariaBiomeBlocks.NEBULA_FERN.get(), vines("nebula_fern"));
        flatItem("nebula_fern");
        simpleBlock(StellariaBiomeBlocks.SILVERLEAF.get(), vines("silverleaf"));
        flatItem("silverleaf");
        // Petale-soleil (fleur en croix) et fruit solaire
        simpleBlock(StellariaBiomeBlocks.SUNPETAL.get(), vines("sunpetal"));
        flatItem("sunpetal");
        // Biomes sombres : champignon, fougere et brindille en croix ; anemone celeste des recifs
        for (var plant : List.of(StellariaBiomeBlocks.SHADE_SHROOM, StellariaBiomeBlocks.FROST_FERN, StellariaBiomeBlocks.CINDER_TWIG,
                StellariaBiomeBlocks.SKY_ANEMONE)) {
            simpleBlock(plant.get(), vines(plant.getId().getPath()));
            flatItem(plant.getId().getPath());
        }
        itemModels().basicItem(StellariaBiomeBlocks.SUNFRUIT.get());
        // Aliments des creatures : icones plates
        for (var food : List.of(fr.piko.registry.StellariaCreatures.NEBULA_MUTTON, fr.piko.registry.StellariaCreatures.COOKED_NEBULA_MUTTON,
                fr.piko.registry.StellariaCreatures.COMET_STEAK, fr.piko.registry.StellariaCreatures.COOKED_COMET_STEAK,
                fr.piko.registry.StellariaCreatures.ASTRAL_WING, fr.piko.registry.StellariaCreatures.COOKED_ASTRAL_WING,
                fr.piko.registry.StellariaCreatures.CLOUDFISH, fr.piko.registry.StellariaCreatures.COOKED_CLOUDFISH)) {
            itemModels().basicItem(food.get());
        }
        itemModels().basicItem(fr.piko.registry.StellariaCreatures.STAR_MILK_BUCKET.get());
        itemModels().basicItem(fr.piko.registry.StellariaCreatures.STAR_EGG.get());
        // Butin des monstres : icones plates ; la lanterne du neant a les modeles de la lanterne vanilla (posee, suspendue), en cutout
        for (var loot : List.of(fr.piko.registry.StellariaMonsters.SHADOW_SHARD, fr.piko.registry.StellariaMonsters.FROST_SHARD,
                fr.piko.registry.StellariaMonsters.STAR_EMBER, fr.piko.registry.StellariaMonsters.STELLAR_SORBET)) {
            itemModels().basicItem(loot.get());
        }
        var lanternTexture = modLoc("block/void_lantern");
        ModelFile standing = models().withExistingParent("void_lantern", mcLoc("block/template_lantern"))
                .texture("lantern", lanternTexture).renderType("cutout");
        ModelFile hanging = models().withExistingParent("void_lantern_hanging", mcLoc("block/template_hanging_lantern"))
                .texture("lantern", lanternTexture).renderType("cutout");
        getVariantBuilder(fr.piko.registry.StellariaMonsters.VOID_LANTERN.get()).forAllStatesExcept(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(net.minecraft.world.level.block.LanternBlock.HANGING) ? hanging : standing).build(),
                net.minecraft.world.level.block.LanternBlock.WATERLOGGED);
        itemModels().withExistingParent("void_lantern", mcLoc("item/generated")).texture("layer0", modLoc("item/void_lantern"));
    }

    private ModelFile vines(String name) {
        return models().cross(name, modLoc("block/" + name)).renderType("cutout");
    }

    /** Escalier, dalle et muret (s'il y en a un) avec la texture du bloc de base. */
    private void family(DeferredBlock<? extends Block> base, DeferredBlock<StairBlock> stairs, DeferredBlock<SlabBlock> slab,
                        @Nullable DeferredBlock<WallBlock> wall) {
        ResourceLocation texture = blockTexture(base.get());
        stairsBlock(stairs.get(), texture);
        simpleBlockItem(stairs.get(), models().getExistingFile(modLoc("block/" + stairs.getId().getPath())));
        slabBlock(slab.get(), modLoc("block/" + base.getId().getPath()), texture);
        simpleBlockItem(slab.get(), models().getExistingFile(modLoc("block/" + slab.getId().getPath())));
        if (wall != null) {
            wallBlock(wall.get(), texture);
            itemModels().withExistingParent(wall.getId().getPath(), mcLoc("block/wall_inventory")).texture("wall", texture);
        }
    }

    /** Objet plat avec la texture du bloc (plantes, cristaux). */
    private void flatItem(String name) {
        itemModels().withExistingParent(name, mcLoc("item/generated")).texture("layer0", modLoc("block/" + name));
    }

    private void kinetic(String name) {
        Block block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(modLoc(name));
        ModelFile model = models().withExistingParent(name, modLoc("block/kinetic_block_base"))
                .texture("side", modLoc("block/machine_side"))
                .texture("front", modLoc("block/" + name + "_front"))
                .texture("back", modLoc("block/" + name + "_back"));
        facingNorthModel(block, model);
        simpleBlockItem(block, model);
    }

    /**
     * Comme directionalBlock, mais pour un modele dont la facade regarde au nord
     * (directionalBlock de NeoForge suppose une facade vers le haut).
     */
    private void facingNorthModel(Block block, ModelFile model) {
        facingNorthModel(block, state -> model);
    }

    /** Comme {@link #facingNorthModel(Block, ModelFile)}, avec un modele qui depend de l'etat. */
    private void facingNorthModel(Block block, Function<BlockState, ModelFile> model) {
        getVariantBuilder(block).forAllStates(state -> {
            Direction facing = state.getValue(BlockStateProperties.FACING);
            int x = facing == Direction.UP ? 270 : facing == Direction.DOWN ? 90 : 0;
            int y = facing.getAxis().isHorizontal() ? ((int) facing.toYRot() + 180) % 360 : 0;
            return ConfiguredModel.builder().modelFile(model.apply(state)).rotationX(x).rotationY(y).build();
        });
    }

    /** Un corps de bloc de transfert, et les conditions d'etat (en plus de FACING) sous lesquelles il se montre. */
    private record TransferBody(ModelFile model, UnaryOperator<MultiPartBlockStateBuilder.PartBuilder> when) {}

    /**
     * Bloc de transfert (TransferBlock, modele port) en multipart : son corps tourne vers FACING (comme
     * {@link #facingNorthModel}), et la prise « name_socket » (faite face au nord) sur chaque face qui en montre une, tournee comme les bras
     * des cables. Jamais sur la face collee a la cible, meme si l'etat en garde une (la cle vient de tourner le bloc).
     */
    private void transferBlock(Block block, String name, List<TransferBody> bodies) {
        MultiPartBlockStateBuilder builder = getMultipartBuilder(block);
        for (Direction facing : Direction.values()) {
            for (TransferBody body : bodies) {
                body.when().apply(builder.part().modelFile(body.model()).rotationX(northRotationX(facing)).rotationY(northRotationY(facing))
                        .addModel().condition(TransferBlock.FACING, facing)).end();
            }
        }
        ModelFile socket = template(name + "_socket", "m3d/" + name + "_socket", name + "_front_on");
        for (Direction side : Direction.values()) {
            Direction[] others = java.util.Arrays.stream(Direction.values()).filter(d -> d != side).toArray(Direction[]::new);
            builder.part().modelFile(socket).rotationX(northRotationX(side)).rotationY(northRotationY(side)).addModel()
                    .condition(CableSockets.SOCKETS.get(side), true).condition(TransferBlock.FACING, others).end();
        }
    }

    /** La rotation X qui tourne un modele fait face au nord vers {@code facing}. */
    private static int northRotationX(Direction facing) {
        return facing == Direction.UP ? 270 : facing == Direction.DOWN ? 90 : 0;
    }

    /** La rotation Y qui tourne un modele fait face au nord vers {@code facing}. */
    private static int northRotationY(Direction facing) {
        return facing.getAxis().isHorizontal() ? ((int) facing.toYRot() + 180) % 360 : 0;
    }

    /**
     * Modele herite d'un gabarit Blockbench (models/block/template, generes par script)
     * avec les textures communes du chassis.
     */
    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder template(String name, String template, String front) {
        return models().withExistingParent(name, modLoc("block/template/" + template))
                .texture("frame", modLoc("block/machine_frame"))
                .texture("side", modLoc("block/machine_side"))
                .texture("front", modLoc("block/" + front))
                .texture("top", modLoc("block/machine_top"))
                .texture("bottom", modLoc("block/machine_bottom"));
    }

    private void machine(DeferredBlock<? extends Block> block, String name) {
        machine(block, name, "machine");
    }

    private void machine(DeferredBlock<? extends Block> block, String name, String templateName) {
        machine(block, name, templateName, false);
    }

    /** Le coeur d'une grappe : une machine sculptee dont toutes les parties ne se voient que formee, avec un modele eteint sinon. */
    private void clusterMachine(DeferredBlock<? extends Block> block, String name) {
        machine(block, name, "machine", true);
    }

    /**
     * Machine orientable : facade animee + ecran lumineux quand elle travaille (LIT),
     * voyant vert quand elle a du courant (POWERED). Pour une piece de grappe ({@code cluster}), tout cela sous FORMED = vrai ;
     * quand elle ne l'est pas, le modele eteint « name_off » (rien ne brille) prend la place, tourne comme les autres.
     */
    private void machine(DeferredBlock<? extends Block> block, String name, String templateName, boolean cluster) {
        // Machines sculptees une a une : leur ecran et leur voyant suivent leur forme
        boolean sculpted = M3D.contains(name);
        String parent = sculpted ? "m3d/" + name : templateName;
        ModelFile off = template(name, parent, name + "_front");
        ModelFile screen = models().withExistingParent(name + "_screen",
                        sculpted ? modLoc("block/template/m3d/" + name + "_screen") : modLoc("block/machine_screen"))
                .texture("front", modLoc("block/" + name + "_front_on"));
        ModelFile led = sculpted ? models().getExistingFile(modLoc("block/template/m3d/" + name + "_led")) : machineLed;
        if (MachineBlock.INDUSTRIAL.contains(name)) {
            industrialMachine(block, name, off, screen, led, cluster);
            return;
        }
        ModelFile on = template(name + "_on", parent, name + "_front_on");
        if (!cluster) {
            // la machine orientee simple : le meme chemin que celui des addons (PikoMachineModels)
            PikoMachineModels.machineStates(this, block.get(), off, on, screen, led);
            return;
        }
        ModelFile unformed = template(name + "_off", "m3d/" + name + "_off", name + "_front");
        MultiPartBlockStateBuilder builder = getMultipartBuilder(block.get());
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int y = ((int) facing.toYRot() + 180) % 360;
            part(builder, off, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.LIT, false).end();
            part(builder, on, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.LIT, true).end();
            part(builder, screen, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.LIT, true).end();
            part(builder, led, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.POWERED, true).end();
            builder.part().modelFile(unformed).rotationY(y).addModel()
                    .condition(MachineBlock.FACING, facing).condition(CraftingClusters.FORMED, false).end();
        }
        simpleBlockItem(block.get(), off);
    }

    /**
     * Machine au bati industriel (industrial) : son corps (facade eteinte ou allumee selon LIT),
     * son dessus tant que rien n'est pose dessus, son joint sinon (COVERED), l'ecran et le voyant. Une piece de grappe montre tout cela
     * formee, et ses pieces eteintes (« _off_body », « _off_top », « _off_dock ») sinon. L'objet prend le modele entier ({@code off}).
     */
    private void industrialMachine(DeferredBlock<? extends Block> block, String name, ModelFile item, ModelFile screen, ModelFile led,
                                   boolean cluster) {
        ModelFile body = template(name + "_body", "m3d/" + name + "_body", name + "_front");
        ModelFile bodyOn = template(name + "_body_on", "m3d/" + name + "_body", name + "_front_on");
        ModelFile top = template(name + "_top", "m3d/" + name + "_top", name + "_front");
        ModelFile dock = template(name + "_dock", "m3d/" + name + "_dock", name + "_front");
        MultiPartBlockStateBuilder builder = getMultipartBuilder(block.get());
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int y = ((int) facing.toYRot() + 180) % 360;
            part(builder, body, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.LIT, false).end();
            part(builder, bodyOn, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.LIT, true).end();
            part(builder, top, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.COVERED, false).end();
            part(builder, dock, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.COVERED, true).end();
            part(builder, screen, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.LIT, true).end();
            part(builder, led, y, cluster).condition(MachineBlock.FACING, facing).condition(MachineBlock.POWERED, true).end();
            if (cluster) {
                for (String piece : List.of("_off_body", "_off_top", "_off_dock")) {
                    var unformed = builder.part().modelFile(template(name + piece, "m3d/" + name + piece, name + "_front")).rotationY(y)
                            .addModel().condition(MachineBlock.FACING, facing).condition(CraftingClusters.FORMED, false);
                    if (!piece.equals("_off_body")) {
                        unformed.condition(MachineBlock.COVERED, piece.equals("_off_dock"));
                    }
                    unformed.end();
                }
            }
        }
        simpleBlockItem(block.get(), item);
    }

    /**
     * Le palier d'une machine se voit a la bande de metal qui ceint son socle (de 0 a 2 px de haut sur les sept machines a paliers) : acier
     * stellaire, nebulite, astralium. Elle depasse a peine du socle pour ne pas scintiller avec lui, et ne tourne pas avec la facade.
     */
    private void tierBands(DeferredBlock<? extends Block> block) {
        // Piko ecrit les modeles des bandes ; l'etat les reprend par le meme chemin que les addons
        for (MachineTier tier : MachineTier.values()) {
            if (tier != MachineTier.BASE) {
                tierBand(tier);
            }
        }
        PikoMachineModels.tierBands(this, block.get());
    }

    /** Le modele de la bande d'un palier, ecrit une seule fois : un second appel au meme nom lui ajouterait une seconde bande. */
    private ModelFile tierBand(MachineTier tier) {
        return tierBandModels.computeIfAbsent(tier, t -> models().withExistingParent("machine_tier_band_" + t.getSerializedName(), mcLoc("block/block"))
                .texture("band", modLoc("block/tier_band_" + t.getSerializedName())).texture("particle", "#band")
                .element().from(-0.05f, 0.5f, -0.05f).to(16.05f, 1.5f, 16.05f)
                .face(Direction.NORTH).uvs(0, 0, 16, 1).texture("#band").end()
                .face(Direction.SOUTH).uvs(0, 0, 16, 1).texture("#band").end()
                .face(Direction.EAST).uvs(0, 0, 16, 1).texture("#band").end()
                .face(Direction.WEST).uvs(0, 0, 16, 1).texture("#band").end()
                .end());
    }

    /**
     * Drain de forge : le corps selon OPEN (filet de metal, ou barre de cuivre en travers du bec,
     * i_forge_drain) et, par-dessus, son voyant redstone selon REDSTONE : eteint (il coule toujours), rouge allume (avec un signal) ou
     * rouge barre (un signal l'arrete). Le voyant reprend le gabarit de machine_led, en 2 x 2 px et en saillie d'un demi-pixel, en haut de la
     * face (a droite vu de face). L'objet garde le drain ouvert, sans voyant.
     */
    private void forgeDrain() {
        ModelFile open = models().orientable("forge_drain", modLoc("block/forge_bricks"), modLoc("block/forge_drain_front"), modLoc("block/forge_bricks"));
        ModelFile closed = models().orientable("forge_drain_closed", modLoc("block/forge_bricks"), modLoc("block/forge_drain_front_closed"),
                modLoc("block/forge_bricks"));
        java.util.Map<fr.piko.forge.ForgeDrainBlockEntity.Redstone, ModelFile> leds = new java.util.EnumMap<>(fr.piko.forge.ForgeDrainBlockEntity.Redstone.class);
        for (var mode : fr.piko.forge.ForgeDrainBlockEntity.Redstone.values()) {
            boolean lit = mode != fr.piko.forge.ForgeDrainBlockEntity.Redstone.ALWAYS;
            var face = models().withExistingParent("forge_drain_led_" + mode.getSerializedName(), mcLoc("block/block"))
                    .texture("led", modLoc("block/drain_redstone_led_" + mode.getSerializedName())).texture("particle", "#led")
                    .element().from(2, 12, -0.5f).to(4, 14, 0)
                    .allFacesExcept((direction, f) -> f.uvs(4, 4, 12, 12).texture("#led"), java.util.Set.of(Direction.SOUTH))
                    .shade(false).ao(false);
            if (lit) {
                face.emissivity(15, 15);
            }
            leds.put(mode, face.end());
        }
        MultiPartBlockStateBuilder builder = getMultipartBuilder(PikoBlocks.FORGE_DRAIN.get());
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int y = ((int) facing.toYRot() + 180) % 360;
            builder.part().modelFile(open).rotationY(y).addModel().condition(ForgeBlocks.Drain.FACING, facing).condition(ForgeBlocks.Drain.OPEN, true).end();
            builder.part().modelFile(closed).rotationY(y).addModel().condition(ForgeBlocks.Drain.FACING, facing).condition(ForgeBlocks.Drain.OPEN, false).end();
            for (var led : leds.entrySet()) {
                builder.part().modelFile(led.getValue()).rotationY(y).addModel()
                        .condition(ForgeBlocks.Drain.FACING, facing).condition(ForgeBlocks.Drain.REDSTONE, led.getKey()).end();
            }
        }
        simpleBlockItem(PikoBlocks.FORGE_DRAIN.get(), open);
    }

    /**
     * Un terminal, sur pied ou emboite sur une machine (TerminalBlock.MOUNTED) ; son ecran est toujours allume. En multipart : le corps
     * tourne avec l'ecran, et ses prises (terminal_sockets), « name_socket_back » quand un cable tend son
     * bras vers le dos de l'ecran, « name_socket_top » vers le dessus, tournees comme le corps. Le terminal emboite garde les memes prises :
     * son ecran ne bouge pas.
     */
    private void terminal(Block block, String name) {
        ModelFile standing = template(name, "m3d/" + name, name + "_front_on");
        ModelFile mounted = template(name + "_mounted", "m3d/" + name + "_mounted", name + "_front_on");
        ModelFile back = template(name + "_socket_back", "m3d/" + name + "_socket_back", name + "_front_on");
        ModelFile top = template(name + "_socket_top", "m3d/" + name + "_socket_top", name + "_front_on");
        MultiPartBlockStateBuilder builder = getMultipartBuilder(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int y = northRotationY(facing);
            for (boolean onMachine : new boolean[] {false, true}) {
                builder.part().modelFile(onMachine ? mounted : standing).rotationY(y).addModel()
                        .condition(fr.piko.storage.TerminalBlock.FACING, facing).condition(fr.piko.storage.TerminalBlock.MOUNTED, onMachine).end();
            }
            builder.part().modelFile(back).rotationY(y).addModel().condition(fr.piko.storage.TerminalBlock.FACING, facing)
                    .condition(CableSockets.SOCKETS.get(facing.getOpposite()), true).end();
            builder.part().modelFile(top).rotationY(y).addModel().condition(fr.piko.storage.TerminalBlock.FACING, facing)
                    .condition(CableSockets.SOCKETS.get(Direction.UP), true).end();
        }
        simpleBlockItem(block, standing);
    }

    /** Une partie de machine, tournee de {@code y} ; d'une grappe, elle ne se voit que formee. */
    private static MultiPartBlockStateBuilder.PartBuilder part(MultiPartBlockStateBuilder builder, ModelFile model, int y, boolean cluster) {
        var part = builder.part().modelFile(model).rotationY(y).addModel();
        return cluster ? part.condition(CraftingClusters.FORMED, true) : part;
    }

    /**
     * Memoire ou coprocesseur de grappe : un cube, forme ou eteint selon FORMED. Les deux modeles passent par {@link #template}, avec
     * une texture {@code front} qui existe (aucun ecran ici) : le modele ecrit declare sa particule {@code #side}, que seul le gabarit resout.
     */
    private void clusterBlock(Block block, String name) {
        ModelFile formed = template(name, "m3d/" + name, "machine_side");
        ModelFile off = template(name + "_off", "m3d/" + name + "_off", "machine_side");
        getVariantBuilder(block).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(CraftingClusters.FORMED) ? formed : off).build());
        simpleBlockItem(block, formed);
    }

    /** Ecran de fabrication : la facade (vitre) regarde dans la direction FACING, comme celle du fournisseur ; forme ou eteint selon FORMED. */
    private void clusterFacing(Block block, String name) {
        ModelFile formed = template(name, "m3d/" + name, name + "_front_on");
        ModelFile off = template(name + "_off", "m3d/" + name + "_off", name + "_front");
        facingNorthModel(block, state -> state.getValue(CraftingClusters.FORMED) ? formed : off);
        simpleBlockItem(block, formed);
    }

    /** Les machines qui ont leur propre modele 3D. */
    /** Machines sculptees : la meme liste que celle qui regle leur occultation en jeu. */
    private static final java.util.Set<String> M3D = MachineBlock.SCULPTED;

    /** Overlays lumineux communs : l'ecran d'une machine qui travaille et le voyant « sous tension ». Gabarit des minerais. */
    private void overlays() {
        models().withExistingParent("ore_overlay", mcLoc("block/block")).texture("particle", "#rock")
                .element().allFaces((direction, face) -> face.texture("#rock").cullface(direction)).end()
                .element().allFaces((direction, face) -> face.texture("#overlay").cullface(direction)).end();
        models().withExistingParent("machine_screen", mcLoc("block/block")).texture("particle", "#front")
                .element().from(5, 4, 0.9f).to(11, 11, 1)
                .face(Direction.NORTH).uvs(5, 5, 11, 12).texture("#front").end()
                .shade(false).ao(false).emissivity(15, 15).end();
        machineLed = models().withExistingParent("machine_led", mcLoc("block/block"))
                .texture("led", modLoc("block/machine_led")).texture("particle", "#led")
                .element().from(2.5f, 12.5f, 0.4f).to(3.5f, 13.5f, 1)
                .allFacesExcept((direction, face) -> face.uvs(4, 4, 12, 12).texture("#led"), java.util.Set.of(Direction.SOUTH))
                .shade(false).ao(false).emissivity(15, 15).end();
        for (int bars = 1; bars <= BatteryBlock.GAUGE_BARS; bars++) {
            var gauge = models().withExistingParent("battery_gauge_" + bars, mcLoc("block/block")).texture("particle", "#bar");
            for (int k = 0; k < bars; k++) {
                float y0 = 3.2f + 2 * k;
                float y1 = y0 + 1.6f;
                for (float[] tube : new float[][] {{6, 10}}) {
                    gaugeBar(gauge, Direction.EAST, 15, 15.1f, y0, y1, tube);
                    gaugeBar(gauge, Direction.WEST, 0.9f, 1, y0, y1, tube);
                    gaugeBar(gauge, Direction.SOUTH, 15, 15.1f, y0, y1, tube);
                }
            }
        }
    }

    /** Un segment de jauge colle sur une face laterale du corps de la batterie (corps de 1 a 15), dans la fenetre de charge (6..10). */
    private static void gaugeBar(net.neoforged.neoforge.client.model.generators.BlockModelBuilder gauge, Direction side,
                                 float depth0, float depth1, float y0, float y1, float[] tube) {
        var element = side == Direction.SOUTH
                ? gauge.element().from(tube[0], y0, depth0).to(tube[1], y1, depth1)
                : gauge.element().from(depth0, y0, tube[0]).to(depth1, y1, tube[1]);
        element.face(side).uvs(7, 8, 9, 10).texture("#bar").end().shade(false).ao(false).emissivity(15, 15).end();
    }

    /**
     * Minerai : la vraie roche, puis par-dessus le calque du minerai, deux couches comme le cote de
     * l'herbe ; la roche suit donc les packs de ressources.
     */
    private void ore(DeferredBlock<? extends Block> block, ResourceLocation rock) {
        String name = block.getId().getPath();
        ModelFile model = models().withExistingParent(name, modLoc("block/ore_overlay"))
                .texture("rock", rock).texture("overlay", modLoc("block/" + name + "_overlay")).renderType("cutout");
        simpleBlockWithItem(block.get(), model);
    }

    private void solar(DeferredBlock<? extends Block> block, String name) {
        PikoEnergyModels.solarPanel(this, block.get(), name, modLoc("block/" + name + "_top"));
    }

    /** Batterie : fenetre de charge vide sur le bloc + jauge lumineuse (CHARGE segments) ; fenetre pleine sur l'objet. */
    private void battery(DeferredBlock<? extends Block> block, String tier) {
        PikoEnergyModels.battery(this, block.get(), tier + "_battery", modLoc("block/" + tier + "_battery_front"),
                modLoc("block/" + tier + "_battery_side"), modLoc("block/" + tier + "_battery_side_empty"));
    }

    private void pipe(Block block, String name, int radius) {
        PikoEnergyModels.pipe(this, block, name, modLoc("block/" + name), radius);
    }

    /** Reservoir : 12 montants metalliques et une vitre ; le liquide est dessine par TankRenderer. */
    private void tank(DeferredBlock<? extends Block> block, String name, String glass) {
        var model = models().withExistingParent(name, mcLoc("block/block")).renderType("translucent")
                .texture("frame", modLoc("block/machine_frame")).texture("glass", modLoc("block/" + glass))
                .texture("particle", modLoc("block/machine_frame"));
        model.element().from(0.6f, 0.6f, 0.6f).to(15.4f, 15.4f, 15.4f).allFaces((d, f) -> f.uvs(0, 0, 16, 16).texture("#glass")).end();
        float[][] bars = {
                {0, 0, 0, 2, 16, 2}, {14, 0, 0, 16, 16, 2}, {0, 0, 14, 2, 16, 16}, {14, 0, 14, 16, 16, 16},
                {2, 0, 0, 14, 2, 2}, {2, 0, 14, 14, 2, 16}, {0, 0, 2, 2, 2, 14}, {14, 0, 2, 16, 2, 14},
                {2, 14, 0, 14, 16, 2}, {2, 14, 14, 14, 16, 16}, {0, 14, 2, 2, 16, 14}, {14, 14, 2, 16, 16, 14}};
        for (float[] bar : bars) {
            model.element().from(bar[0], bar[1], bar[2]).to(bar[3], bar[4], bar[5])
                    .allFaces((d, f) -> f.uvs(0, 0, 2, 16).texture("#frame")).end();
        }
        simpleBlockWithItem(block.get(), model);
    }

    /** Cable multipart : un noyau + un bras par direction connectee, en version eteinte ou sous tension (POWERED). */
    private void cable(DeferredBlock<? extends Block> block, String name) {
        PikoEnergyModels.cable(this, block.get(), modLoc("block/" + name), modLoc("block/" + name + "_on"));
    }
}

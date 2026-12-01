package fr.piko.client.ponder;

import fr.piko.armor.ModuleType;
import fr.piko.armor.NovaEnergy;
import fr.piko.battery.BatteryBlock;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.block.MachineBlock;
import fr.piko.cable.CableBlock;
import fr.piko.energy.FaceConfig;
import fr.piko.energy.FaceMode;
import fr.piko.energy.RelativeSide;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.CastingTableBlockEntity;
import fr.piko.forge.ForgeBlocks;
import fr.piko.forge.ForgeControllerBlockEntity;
import fr.piko.forge.ForgeDrainBlockEntity;
import fr.piko.forge.ForgeRecipes;
import fr.piko.api.machine.MachineTier;
import fr.piko.pipe.FluidPipeBlockEntity;
import fr.piko.pipe.ItemPipeBlockEntity;
import fr.piko.pipe.PipeBlock;
import fr.piko.pipe.PipeSide;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.pipe.TravellingItem;
import fr.piko.ponder.PonderTexts;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingClusters;
import fr.piko.storage.InventoryInterfaceBlock;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.ArrayDeque;
import java.util.function.UnaryOperator;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Les tutos 3D de Piko (la touche Ponder). Schemas : assets/piko/ponder/*.nbt, generes par script
 * (memes coordonnees que ci-dessous). Textes : PonderTexts, dans l'ordre des bulles.
 */
final class PikoPonderScenes {
    private static final UnaryOperator<BlockState> WORKING = state -> state.setValue(MachineBlock.LIT, true).setValue(MachineBlock.POWERED, true);
    private static final UnaryOperator<BlockState> POWERED = state -> state.setValue(MachineBlock.POWERED, true);
    private static final UnaryOperator<BlockState> GLOW_ON = state -> state.hasProperty(BlockStateProperties.POWERED) ? state.setValue(BlockStateProperties.POWERED, true) : state;
    private static final UnaryOperator<BlockState> GLOW_OFF = state -> state.hasProperty(BlockStateProperties.POWERED) ? state.setValue(BlockStateProperties.POWERED, false) : state;
    /** Une grappe formee, ou non : seule la propriete FORMED change, les pieces sans elle (cables, ordinateur) restent telles quelles. */
    private static final UnaryOperator<BlockState> FORMED_ON = state -> state.hasProperty(CraftingClusters.FORMED) ? state.setValue(CraftingClusters.FORMED, true) : state;
    private static final UnaryOperator<BlockState> FORMED_OFF = state -> state.hasProperty(CraftingClusters.FORMED) ? state.setValue(CraftingClusters.FORMED, false) : state;

    private PikoPonderScenes() {}

    /** Generateur -> cables -> broyeur. */
    static void premiereCentrale(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "premiere_centrale", 7);
        BlockPos generator = util.grid().at(1, 1, 3);
        BlockPos crusher = util.grid().at(5, 1, 3);
        Selection cables = util.select().fromTo(2, 1, 3, 4, 1, 3);
        story.show(util.select().position(generator));
        story.say(generator, 70);
        story.use(generator, new ItemStack(Items.COAL));
        scene.world().modifyBlock(generator, WORKING, false);
        story.say(generator, 60);
        story.show(cables);
        story.say(util.grid().at(3, 1, 3), 50);
        story.show(util.select().position(crusher));
        scene.world().modifyBlocks(cables, GLOW_ON, false);
        scene.world().modifyBlock(crusher, WORKING, false);
        story.say(crusher, 70);
        scene.world().createItemEntity(util.vector().topOf(crusher), new Vec3(0, 0.25, -0.05), new ItemStack(PikoItems.STELLARITE_DUST.get(), 2));
        story.say(crusher, 60);
        scene.markAsFinished();
    }

    /** Trois lignes : batterie -> 5 cables -> broyeur (cuivre z=1, acier z=3, cosmique z=5). */
    static void cables(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "cables", 7);
        Selection allCables = util.select().fromTo(1, 1, 1, 5, 1, 5).substract(util.select().fromTo(1, 1, 2, 5, 1, 2))
                .substract(util.select().fromTo(1, 1, 4, 5, 1, 4));
        for (int z = 1; z <= 5; z += 2) {
            scene.world().showSection(util.select().fromTo(0, 1, z, 6, 1, z), Direction.DOWN);
            scene.idle(8);
        }
        scene.idle(6);
        story.say(util.grid().at(3, 1, 3), 80);
        story.say(util.grid().at(5, 1, 1), 60);
        scene.world().modifyBlocks(allCables, GLOW_ON, false);
        for (int z = 1; z <= 5; z += 2) {
            scene.world().modifyBlock(util.grid().at(6, 1, z), WORKING, false);
        }
        story.say(util.grid().at(3, 1, 5), 60);
        BlockPos weak = util.grid().at(3, 1, 3);
        BlockState copper = PikoBlocks.COPPER_CABLE.get().defaultBlockState().setValue(CableBlock.CONNECTIONS.get(Direction.EAST), true)
                .setValue(CableBlock.CONNECTIONS.get(Direction.WEST), true).setValue(CableBlock.POWERED, true);
        scene.world().setBlock(weak, copper, true);
        scene.overlay().showOutline(PonderPalette.RED, "weak", util.select().position(weak), 80);
        story.say(weak, 70);
        scene.world().modifyBlocks(allCables, GLOW_OFF, false);
        scene.idle(20);
        scene.world().modifyBlocks(allCables, GLOW_ON, false);
        story.say(util.grid().at(2, 1, 1), 70);
        scene.markAsFinished();
    }

    /**
     * Generateur (0) -> cable -> batterie (2, avant vers l'est) -> cable -> broyeur (4). Les cadres de couleur des faces (BatteryFacesRenderer)
     * suivent le reglage de la batterie : la scene en change trois par les donnees du bloc, comme le ferait l'ecran.
     */
    static void batteries(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "batteries", 5);
        BlockPos battery = util.grid().at(2, 1, 2);
        story.show(util.select().position(battery));
        story.say(battery, 60);
        story.show(util.select().fromTo(0, 1, 2, 1, 1, 2));
        scene.world().modifyBlock(util.grid().at(0, 1, 2), WORKING, false);
        scene.world().modifyBlock(util.grid().at(1, 1, 2), GLOW_ON, false);
        story.say(util.vector().blockSurface(battery, Direction.WEST), 60);
        for (int bars = 1; bars <= BatteryBlock.GAUGE_BARS; bars++) {
            int level = bars;
            scene.world().modifyBlock(battery, state -> state.setValue(BatteryBlock.CHARGE, level), false);
            scene.idle(8);
        }
        story.say(util.vector().blockSurface(battery, Direction.NORTH), 60);
        story.show(util.select().fromTo(3, 1, 2, 4, 1, 2));
        scene.world().modifyBlock(util.grid().at(3, 1, 2), GLOW_ON, false);
        scene.world().modifyBlock(util.grid().at(4, 1, 2), WORKING, false);
        story.say(util.vector().blockSurface(battery, Direction.EAST), 60);
        // l'ecran de la batterie : le dessus dans les deux sens, le cote nord desactive, le cote sud en sortie
        FaceConfig faces = FaceConfig.DEFAULT.with(RelativeSide.TOP, FaceMode.BOTH).with(RelativeSide.of(Direction.EAST, Direction.NORTH), FaceMode.OFF)
                .with(RelativeSide.of(Direction.EAST, Direction.SOUTH), FaceMode.OUTPUT);
        Tag encoded = FaceConfig.CODEC.encodeStart(NbtOps.INSTANCE, faces).getOrThrow();
        story.say(util.vector().topOf(battery), 90, 30,
                () -> scene.world().modifyBlockEntityNBT(util.select().position(battery), BatteryBlockEntity.class, nbt -> nbt.put("faces", encoded)));
        story.say(util.vector().blockSurface(battery, Direction.UP), 70);
        scene.overlay().showControls(util.vector().topOf(battery), Pointing.DOWN, 50).rightClick().whileSneaking()
                .withItem(new ItemStack(PikoItems.WRENCH.get()));
        scene.idle(10);
        story.say(battery, 60);
        scene.markAsFinished();
    }

    /** Panneau solaire (1,1,2), panneau avance (3,1,2), generateur geothermique (5,1,4). */
    static void renouvelables(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "renouvelables", 7);
        story.show(util.select().fromTo(1, 1, 2, 3, 1, 2));
        story.say(util.grid().at(3, 1, 2), 80);
        story.say(util.grid().at(1, 1, 2), 60);
        BlockPos geothermal = util.grid().at(5, 1, 4);
        story.show(util.select().position(geothermal));
        story.use(geothermal, new ItemStack(Items.LAVA_BUCKET));
        scene.world().modifyBlock(geothermal, WORKING, false);
        story.say(geothermal, 70);
        story.say(geothermal, 60);
        scene.markAsFinished();
    }

    /** Batterie et cables derriere (z=4), broyeur (2,1,3) et purificateur (4,1,3), entonnoir et coffre au-dessus du broyeur ; a la fin, le broyeur monte d'un palier. */
    static void machines(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "machines", 7);
        BlockPos crusher = util.grid().at(2, 1, 3);
        BlockPos purifier = util.grid().at(4, 1, 3);
        story.show(util.select().fromTo(1, 1, 3, 4, 1, 4));
        scene.world().modifyBlocks(util.select().fromTo(2, 1, 4, 4, 1, 4), GLOW_ON, false);
        scene.world().modifyBlock(crusher, POWERED, false);
        scene.world().modifyBlock(purifier, POWERED, false);
        story.say(crusher, 60);
        story.show(util.select().fromTo(2, 2, 3, 2, 3, 3));
        scene.world().createItemEntity(util.vector().topOf(util.grid().at(2, 3, 3)), Vec3.ZERO, new ItemStack(PikoItems.STELLARITE_ORE.get(), 8));
        story.say(util.grid().at(2, 2, 3), 60);
        scene.world().modifyBlock(crusher, WORKING, false);
        story.say(util.vector().blockSurface(crusher, Direction.DOWN), 60);
        story.say(util.vector().blockSurface(crusher, Direction.NORTH), 70);
        story.use(purifier, new ItemStack(PikoItems.SPEED_UPGRADE.get()));
        scene.world().modifyBlock(purifier, WORKING, false);
        story.say(purifier, 70);
        // un kit de palier : la bande d'acier stellaire apparait au pied du broyeur
        story.use(crusher, new ItemStack(PikoItems.ADVANCED_TIER_KIT.get()));
        scene.world().modifyBlock(crusher, state -> state.setValue(MachineTier.PROPERTY, MachineTier.ADVANCED), false);
        story.say(crusher, 80);
        scene.markAsFinished();
    }

    /** Porte-armure en armure Nova, chargeur (1,1,2), Station de Modification (3,1,2). */
    static void armure(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "armure", 5);
        scene.world().createEntity(level -> {
            ArmorStand stand = new ArmorStand(level, 2.5, 1, 3.6);
            stand.setShowArms(true);
            stand.setNoBasePlate(true);
            stand.setYRot(180);
            stand.yBodyRot = 180;
            stand.yHeadRot = 180;
            stand.setItemSlot(EquipmentSlot.HEAD, charged(PikoItems.NOVA_HELMET.get()));
            stand.setItemSlot(EquipmentSlot.CHEST, charged(PikoItems.NOVA_CHESTPLATE.get()));
            stand.setItemSlot(EquipmentSlot.LEGS, charged(PikoItems.NOVA_LEGGINGS.get()));
            stand.setItemSlot(EquipmentSlot.FEET, charged(PikoItems.NOVA_BOOTS.get()));
            return stand;
        });
        scene.idle(15);
        Vec3 chest = util.vector().of(2.5, 2.4, 3.6);
        story.say(chest, 70);
        BlockPos charger = util.grid().at(1, 1, 2);
        story.show(util.select().position(charger));
        story.use(charger, new ItemStack(PikoItems.NOVA_CHESTPLATE.get()));
        scene.world().modifyBlock(charger, WORKING, false);
        story.say(charger, 60);
        BlockPos station = util.grid().at(3, 1, 2);
        story.show(util.select().position(station));
        story.use(station, new ItemStack(PikoItems.module(ModuleType.FLIGHT)));
        story.say(station, 80);
        story.say(chest, 60);
        story.say(chest, 70);
        scene.markAsFinished();
    }

    /**
     * Ordinateur (1,1,3), cables, lecteur (4,1,3), terminal (3,1,2) ; importeur (5,1,4) et exportateur (5,1,2) sur des coffres. L'ordinateur a
     * sa propre energie, cable d'energie (0,1,3) et batterie (0,1,4) : le reseau de donnees n'en porte aucune, il ne s'allume qu'apres eux.
     */
    static void stockage(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "stockage", 7);
        BlockPos controller = util.grid().at(1, 1, 3);
        BlockPos drive = util.grid().at(4, 1, 3);
        BlockPos energyCable = util.grid().at(0, 1, 3);
        story.show(util.select().position(controller));
        story.say(controller, 60);
        story.show(util.select().fromTo(2, 1, 3, 3, 1, 3));
        story.say(util.grid().at(2, 1, 3), 50);
        story.show(util.select().position(drive));
        story.say(drive, 60);
        story.show(util.select().fromTo(0, 1, 3, 0, 1, 4));
        scene.world().modifyBlock(energyCable, GLOW_ON, false);
        scene.world().modifyBlock(controller, WORKING, false);
        scene.world().modifyBlock(drive, WORKING, false);
        scene.world().modifyBlocks(util.select().fromTo(2, 1, 3, 3, 1, 3), GLOW_ON, false);
        story.say(energyCable, 60);
        BlockPos terminal = util.grid().at(3, 1, 2);
        story.show(util.select().position(terminal));
        story.use(terminal, ItemStack.EMPTY);
        story.say(terminal, 60);
        story.show(util.select().fromTo(5, 1, 3, 5, 1, 5));
        scene.world().modifyBlock(util.grid().at(5, 1, 3), GLOW_ON, false);
        story.say(util.grid().at(5, 1, 4), 60);
        story.show(util.select().fromTo(5, 1, 1, 5, 1, 2));
        story.say(util.grid().at(5, 1, 2), 60);
        scene.markAsFinished();
    }

    /**
     * Le reseau du stockage en plus court : ordinateur (1,1,3) et son energie (0,1,3)-(0,1,4), cables (2,1,3) et (3,1,3), lecteur (4,1,3).
     * Une interface (3,1,2) contre un coffre (3,1,1), face a la camera ; une autre (2,1,4) contre un reservoir (2,1,5), au fond. Une
     * interface reliee allume sa facade (LIT).
     */
    static void interfaceInventaire(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "interface_inventaire", 7);
        UnaryOperator<BlockState> linked = state -> state.setValue(InventoryInterfaceBlock.LIT, true);
        BlockPos controller = util.grid().at(1, 1, 3);
        BlockPos drive = util.grid().at(4, 1, 3);
        BlockPos chestFace = util.grid().at(3, 1, 2);
        BlockPos chest = util.grid().at(3, 1, 1);
        BlockPos tankFace = util.grid().at(2, 1, 4);
        BlockPos tank = util.grid().at(2, 1, 5);
        BlockPos energyCable = util.grid().at(0, 1, 3);
        story.show(util.select().fromTo(0, 1, 3, 4, 1, 3).add(util.select().position(util.grid().at(0, 1, 4))));
        scene.world().modifyBlock(energyCable, GLOW_ON, false);
        scene.world().modifyBlock(controller, WORKING, false);
        scene.world().modifyBlock(drive, WORKING, false);
        scene.world().modifyBlocks(util.select().fromTo(2, 1, 3, 3, 1, 3), GLOW_ON, false);
        story.show(util.select().position(chestFace).add(util.select().position(chest)));
        scene.world().modifyBlock(chestFace, linked, false);
        story.say(chestFace, 70);
        story.say(chest, 60);
        story.use(chestFace, ItemStack.EMPTY);
        story.say(chestFace, 70);
        story.say(chestFace, 70);
        story.say(drive, 80);
        story.show(util.select().position(tankFace).add(util.select().position(tank)));
        scene.world().modifyBlock(tankFace, linked, false);
        story.say(tank, 60);
        scene.markAsFinished();
    }

    /**
     * Ordinateur (1,1,3), cable (2,1,3), fournisseur (3,1,3), broyeur (4,1,3). Le fournisseur est pose comme en jeu, sur toutes les
     * faces : rien ne se tourne, la bulle 2 montre la face qui touche le broyeur.
     * L'ordinateur a sa propre energie, cable d'energie (0,1,3) et batterie (0,1,4) : le reseau ne s'allume qu'apres eux. Le broyeur n'a pas
     * de batterie : le fournisseur, bloc du reseau, le nourrit avec l'energie du reseau.
     */
    static void fournisseur(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "fournisseur", 7);
        BlockPos computer = util.grid().at(1, 1, 3);
        BlockPos cable = util.grid().at(2, 1, 3);
        BlockPos provider = util.grid().at(3, 1, 3);
        BlockPos crusher = util.grid().at(4, 1, 3);
        BlockPos energyCable = util.grid().at(0, 1, 3);
        BlockPos computerBattery = util.grid().at(0, 1, 4);
        story.show(util.select().fromTo(1, 1, 3, 3, 1, 3));
        story.say(cable, 60);
        story.show(util.select().position(crusher));
        story.say(util.vector().blockSurface(provider, Direction.EAST), 90);
        story.use(provider, new ItemStack(PikoItems.PROCESSING_PATTERN.get()));
        story.say(provider, 60);
        story.show(util.select().position(energyCable).add(util.select().position(computerBattery)));
        scene.world().modifyBlock(energyCable, GLOW_ON, false);
        scene.world().modifyBlock(computer, WORKING, false);
        scene.world().modifyBlock(cable, GLOW_ON, false);
        scene.world().modifyBlock(crusher, WORKING, false);
        story.say(crusher, 60);
        story.say(provider, 60);
        // la derniere bulle dit les deux energies : le reseau nourrit le broyeur par le fournisseur, l'ordinateur a son cable
        scene.overlay().showOutline(PonderPalette.GREEN, "power", util.select().fromTo(3, 1, 3, 4, 1, 3).add(util.select().position(computerBattery)), 60);
        story.say(crusher, 60);
        scene.markAsFinished();
    }

    /**
     * Ordinateur (1,1,2), cable (2,1,2), coeur (3,1,2), memoires (4,1,2) et (5,1,2), coprocesseur (4,1,3), ecran (3,2,2) ; second coeur (5,1,3)
     * a la fin. L'ordinateur a sa batterie, cable d'energie (0,1,2) et batterie (0,1,3) ; le coeur n'a pas de cable d'energie : il s'allume avec
     * le reseau, qui l'alimente.
     */
    static void grappe(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "grappe", 7);
        BlockPos computer = util.grid().at(1, 1, 2);
        BlockPos cable = util.grid().at(2, 1, 2);
        BlockPos core = util.grid().at(3, 1, 2);
        BlockPos secondCore = util.grid().at(5, 1, 3);
        Selection cluster = util.select().fromTo(3, 1, 2, 5, 1, 2).add(util.select().position(4, 1, 3)).add(util.select().position(3, 2, 2));
        story.show(util.select().position(core));
        story.say(core, 60);
        story.show(util.select().fromTo(4, 1, 2, 5, 1, 2));
        story.say(util.grid().at(5, 1, 2), 60);
        story.show(util.select().position(4, 1, 3));
        story.say(util.grid().at(4, 1, 3), 60);
        story.show(util.select().position(3, 2, 2));
        story.say(util.grid().at(3, 2, 2), 60);
        story.show(util.select().fromTo(0, 1, 2, 2, 1, 2).add(util.select().position(0, 1, 3)));
        scene.world().modifyBlock(util.grid().at(0, 1, 2), GLOW_ON, false);
        scene.world().modifyBlock(computer, WORKING, false);
        scene.world().modifyBlock(cable, GLOW_ON, false);
        scene.world().modifyBlock(core, WORKING, false);
        story.say(cable, 70);
        // avec deux coeurs, aucune piece n'est formee : la grappe s'eteint ; sans le second, elle revient
        story.show(util.select().position(secondCore));
        scene.world().modifyBlocks(cluster.copy().add(util.select().position(secondCore)), FORMED_OFF, false);
        story.say(secondCore, 60);
        scene.world().hideSection(util.select().position(secondCore), Direction.UP);
        scene.idle(10);
        scene.world().modifyBlocks(cluster, FORMED_ON, false);
        scene.idle(20);
        scene.markAsFinished();
    }

    /**
     * Ordinateur (0,1,2), cable (1,1,2), fournisseur (2,1,2) sur toutes les faces, assembleur (3,1,2) sans cable d'energie. L'ordinateur a sa
     * batterie, cable d'energie (0,1,3) et batterie (0,1,4), montres avec lui : le reseau s'allume, puis l'assembleur pose contre le
     * fournisseur s'allume aussi, nourri par le reseau.
     */
    static void assembleur(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "assembleur", 5);
        BlockPos computer = util.grid().at(0, 1, 2);
        BlockPos cable = util.grid().at(1, 1, 2);
        BlockPos provider = util.grid().at(2, 1, 2);
        BlockPos assembler = util.grid().at(3, 1, 2);
        story.show(util.select().fromTo(0, 1, 2, 2, 1, 2).add(util.select().fromTo(0, 1, 3, 0, 1, 4)));
        scene.world().modifyBlock(util.grid().at(0, 1, 3), GLOW_ON, false);
        scene.world().modifyBlock(computer, WORKING, false);
        scene.world().modifyBlock(cable, GLOW_ON, false);
        story.use(provider, new ItemStack(PikoItems.CRAFTING_PATTERN.get()));
        story.say(provider, 60);
        story.show(util.select().position(assembler));
        scene.world().modifyBlock(assembler, POWERED, false);
        story.say(assembler, 80);
        scene.world().modifyBlock(assembler, WORKING, false);
        story.say(assembler, 70);
        story.say(provider, 60);
        scene.markAsFinished();
    }

    /**
     * Ordinateur (1,1,2), cable (2,1,2), mainteneur (3,1,2) ; processeur (2,1,3) au bout d'un bras du cable, sans cable d'energie : il
     * s'allume des qu'il parait, nourri par le reseau. L'ordinateur a sa batterie, cable d'energie (0,1,2) et batterie (0,1,3), montres avec
     * lui : il ne s'allume qu'ensuite.
     */
    static void mainteneur(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "mainteneur", 5);
        BlockPos computer = util.grid().at(1, 1, 2);
        BlockPos cable = util.grid().at(2, 1, 2);
        BlockPos keeper = util.grid().at(3, 1, 2);
        BlockPos processor = util.grid().at(2, 1, 3);
        story.show(util.select().fromTo(0, 1, 2, 3, 1, 2).add(util.select().position(0, 1, 3)));
        story.say(keeper, 70);
        story.use(keeper, new ItemStack(Items.BUCKET));
        story.say(keeper, 70);
        scene.world().modifyBlock(util.grid().at(0, 1, 2), GLOW_ON, false);
        scene.world().modifyBlock(computer, WORKING, false);
        scene.world().modifyBlock(cable, GLOW_ON, false);
        scene.world().modifyBlock(keeper, WORKING, false);
        story.say(keeper, 70);
        story.show(util.select().position(processor));
        scene.world().modifyBlock(processor, POWERED, false);
        story.say(processor, 80);
        scene.markAsFinished();
    }

    /**
     * Le montage du mainteneur, avec un exportateur (3,1,2) a sa place, tourne vers un coffre (3,1,1) face a la camera : ordinateur (1,1,2) et son
     * energie (0,1,2)-(0,1,3), cable (2,1,2), processeur (2,1,3) sans cable d'energie, nourri par le reseau.
     */
    static void carteFabrication(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "carte_fabrication", 5);
        BlockPos computer = util.grid().at(1, 1, 2);
        BlockPos cable = util.grid().at(2, 1, 2);
        BlockPos exporter = util.grid().at(3, 1, 2);
        BlockPos chest = util.grid().at(3, 1, 1);
        BlockPos processor = util.grid().at(2, 1, 3);
        story.show(util.select().fromTo(0, 1, 2, 3, 1, 2).add(util.select().position(0, 1, 3)));
        scene.world().modifyBlock(util.grid().at(0, 1, 2), GLOW_ON, false);
        scene.world().modifyBlock(computer, WORKING, false);
        scene.world().modifyBlock(cable, GLOW_ON, false);
        story.show(util.select().position(chest));
        story.say(exporter, 70);
        story.use(exporter, new ItemStack(PikoItems.CRAFTING_CARD.get()));
        story.say(exporter, 70);
        story.show(util.select().position(processor));
        scene.world().modifyBlock(processor, WORKING, false);
        story.say(processor, 80);
        scene.overlay().showControls(util.vector().topOf(chest), Pointing.DOWN, 60).withItem(new ItemStack(Items.STICK, 64));
        story.say(chest, 70);
        scene.world().modifyBlock(processor, POWERED, false);
        story.say(exporter, 90);
        scene.markAsFinished();
    }

    /**
     * Ordinateur (1,1,2) et son energie (0,1,2)-(0,1,3), cable (2,1,2), lecteur (3,1,2) ; le chargeur sans fil (2,1,1) devant le cable, face a
     * la camera. Un porte-armure en armure Nova videe, terminal sans fil en main, fait le joueur : ses neons s'allument quand il est charge.
     */
    static void chargeurSansFil(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "chargeur_sans_fil", 5);
        BlockPos computer = util.grid().at(1, 1, 2);
        BlockPos cable = util.grid().at(2, 1, 2);
        BlockPos drive = util.grid().at(3, 1, 2);
        BlockPos charger = util.grid().at(2, 1, 1);
        story.show(util.select().fromTo(0, 1, 2, 3, 1, 2).add(util.select().position(0, 1, 3)));
        scene.world().modifyBlock(util.grid().at(0, 1, 2), GLOW_ON, false);
        scene.world().modifyBlock(computer, WORKING, false);
        scene.world().modifyBlock(cable, GLOW_ON, false);
        scene.world().modifyBlock(drive, WORKING, false);
        story.use(drive, new ItemStack(PikoItems.ENERGY_DISK_32M.get()));
        story.say(drive, 60);
        story.show(util.select().position(charger));
        scene.world().modifyBlock(charger, POWERED, false);
        story.say(charger, 60);
        scene.world().createEntity(level -> {
            ArmorStand stand = new ArmorStand(level, 4.2, 1, 0.8);
            stand.setShowArms(true);
            stand.setNoBasePlate(true);
            stand.setYRot(200);
            stand.yBodyRot = 200;
            stand.yHeadRot = 200;
            stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(PikoItems.NOVA_HELMET.get()));
            stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(PikoItems.NOVA_CHESTPLATE.get()));
            stand.setItemSlot(EquipmentSlot.LEGS, new ItemStack(PikoItems.NOVA_LEGGINGS.get()));
            stand.setItemSlot(EquipmentSlot.FEET, new ItemStack(PikoItems.NOVA_BOOTS.get()));
            stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(PikoItems.WIRELESS_TERMINAL.get()));
            return stand;
        });
        scene.idle(15);
        story.say(util.vector().of(4.2, 2.4, 0.8), 90, 20, () -> {
            scene.world().modifyBlock(charger, WORKING, false);
            scene.world().modifyEntities(ArmorStand.class, stand -> {
                stand.setItemSlot(EquipmentSlot.HEAD, charged(PikoItems.NOVA_HELMET.get()));
                stand.setItemSlot(EquipmentSlot.CHEST, charged(PikoItems.NOVA_CHESTPLATE.get()));
                stand.setItemSlot(EquipmentSlot.LEGS, charged(PikoItems.NOVA_LEGGINGS.get()));
                stand.setItemSlot(EquipmentSlot.FEET, charged(PikoItems.NOVA_BOOTS.get()));
            });
        });
        story.use(charger, ItemStack.EMPTY);
        story.say(charger, 80);
        story.say(charger, 70);
        story.say(util.vector().blockSurface(charger, Direction.NORTH), 90);
        scene.markAsFinished();
    }

    /** Cube 3x3x3 de (1,1,1) a (3,3,3) : carcasses, centre vide, vitres en haut, controleur (2,2,1), port (1,2,2). */
    static void reacteur(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "reacteur", 5);
        BlockPos controller = util.grid().at(2, 2, 1);
        BlockPos port = util.grid().at(1, 2, 2);
        story.show(util.select().fromTo(1, 1, 1, 3, 1, 3));
        story.say(util.grid().at(2, 1, 1), 60);
        story.show(util.select().fromTo(1, 2, 1, 3, 2, 3).substract(util.select().position(controller)).substract(util.select().position(port)));
        scene.overlay().showOutline(PonderPalette.WHITE, "core", util.select().position(2, 2, 2), 70);
        story.say(util.vector().centerOf(2, 2, 2), 60);
        story.show(util.select().fromTo(1, 3, 1, 3, 3, 3));
        story.say(util.grid().at(2, 3, 2), 50);
        story.show(util.select().position(controller));
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 60);
        story.show(util.select().position(port));
        story.say(util.vector().blockSurface(port, Direction.WEST), 60);
        story.use(controller, new ItemStack(PikoItems.FUSION_CELL.get()));
        scene.world().modifyBlock(controller, WORKING, false);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 70);
        scene.markAsFinished();
    }

    /** Coffre (1,1,3) -> 3 tuyaux d'objets (2..4,1,3) -> broyeur (5,1,3). */
    static void tuyauxObjets(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "tuyaux_objets", 7);
        BlockPos first = util.grid().at(2, 1, 3);
        story.show(util.select().position(1, 1, 3));
        story.show(util.select().fromTo(2, 1, 3, 4, 1, 3));
        story.show(util.select().position(5, 1, 3));
        story.say(util.grid().at(3, 1, 3), 60);
        scene.overlay().showControls(util.vector().blockSurface(first, Direction.WEST), Pointing.DOWN, 40).rightClick()
                .withItem(new ItemStack(PikoItems.WRENCH.get()));
        scene.idle(10);
        scene.world().modifyBlock(first, state -> state.setValue(PipeBlock.SIDES.get(Direction.WEST), PipeSide.EXTRACT), false);
        story.say(util.vector().blockSurface(first, Direction.WEST), 60);
        flow(scene, util, new ItemStack(PikoItems.STELLARITE_ORE.get()), 2);
        story.say(util.grid().at(4, 1, 3), 50);
        flow(scene, util, new ItemStack(PikoItems.STELLARITE_ORE.get()), 1);
        scene.world().modifyBlock(util.grid().at(5, 1, 3), WORKING, false);
        story.say(util.grid().at(5, 1, 3), 60);
        story.say(util.grid().at(3, 1, 3), 60);
        scene.markAsFinished();
    }

    /** Fait glisser un objet de tuyau en tuyau (2..4,1,3), en ecrivant sa progression dans les tuyaux. */
    private static void flow(SceneBuilder scene, SceneBuildingUtil util, ItemStack stack, int rounds) {
        var registries = scene.world().getHolderLookupProvider();
        TravellingItem.Target nowhere = new TravellingItem.Target(BlockPos.ZERO, Direction.UP);
        Selection pipes = util.select().fromTo(2, 1, 3, 4, 1, 3);
        for (int round = 0; round < rounds; round++) {
            for (int x = 2; x <= 4; x++) {
                for (float progress : new float[] {0f, 0.35f, 0.7f}) {
                    int current = x;
                    CompoundTag item = new TravellingItem(stack.copy(), Direction.WEST, Direction.EAST, progress, new ArrayDeque<>(), nowhere, nowhere)
                            .save(registries);
                    scene.world().modifyBlockEntityNBT(pipes, ItemPipeBlockEntity.class, nbt -> nbt.put("items", new ListTag()));
                    scene.world().modifyBlockEntityNBT(util.select().position(current, 1, 3), ItemPipeBlockEntity.class, nbt -> {
                        ListTag list = new ListTag();
                        list.add(item);
                        nbt.put("items", list);
                    });
                    scene.idle(4);
                }
            }
        }
        scene.world().modifyBlockEntityNBT(pipes, ItemPipeBlockEntity.class, nbt -> nbt.put("items", new ListTag()));
    }

    /** Reservoir de lave (1,1,3) -> 3 tuyaux de liquide (2..4,1,3) -> generateur geothermique (5,1,3). */
    static void tuyauxLiquides(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "tuyaux_liquides", 7);
        var registries = scene.world().getHolderLookupProvider();
        BlockPos tank = util.grid().at(1, 1, 3);
        BlockPos first = util.grid().at(2, 1, 3);
        story.show(util.select().position(tank));
        FluidTank lava = new FluidTank(TankBlockEntity.CAPACITY);
        lava.setFluid(new FluidStack(Fluids.LAVA, 24_000));
        CompoundTag tankTag = lava.writeToNBT(registries, new CompoundTag());
        scene.world().modifyBlockEntityNBT(util.select().position(tank), TankBlockEntity.class, nbt -> nbt.put("tank", tankTag));
        story.say(tank, 60);
        story.show(util.select().fromTo(2, 1, 3, 4, 1, 3));
        story.show(util.select().position(5, 1, 3));
        scene.overlay().showControls(util.vector().blockSurface(first, Direction.WEST), Pointing.DOWN, 40).rightClick()
                .withItem(new ItemStack(PikoItems.WRENCH.get()));
        scene.idle(10);
        scene.world().modifyBlock(first, state -> state.setValue(PipeBlock.SIDES.get(Direction.WEST), PipeSide.EXTRACT), false);
        Tag fluid = new FluidStack(Fluids.LAVA, 600).save(registries);
        scene.world().modifyBlockEntityNBT(util.select().fromTo(2, 1, 3, 4, 1, 3), FluidPipeBlockEntity.class, nbt -> {
            nbt.put("fluid", fluid);
            nbt.putByte("shown", (byte) 5);
        });
        story.say(util.vector().blockSurface(first, Direction.WEST), 60);
        story.say(util.grid().at(3, 1, 3), 70);
        scene.world().modifyBlock(util.grid().at(5, 1, 3), WORKING, false);
        story.say(util.grid().at(5, 1, 3), 60);
        scene.markAsFinished();
    }

    // --- Forge Stellaire, moulage, autel, distillateur, outils ---

    private static FluidStack metal(PikoFluid fluid, int amount) {
        return PikoFluids.get(fluid).stack(amount);
    }

    /** Couches de metal de la forge du tuto (interieur 3x3 en (2,2,2), 2 etages), de bas en haut. */
    private static void forgeLayers(SceneBuilder scene, SceneBuildingUtil util, BlockPos controller, FluidStack... layers) {
        var registries = scene.world().getHolderLookupProvider();
        ListTag list = new ListTag();
        for (FluidStack layer : layers) {
            list.add(layer.save(registries));
        }
        long interior = util.grid().at(2, 2, 2).asLong();
        scene.world().modifyBlockEntityNBT(util.select().position(controller), ForgeControllerBlockEntity.class, nbt -> {
            nbt.put("fluids", list.copy());
            nbt.putLong("interior", interior);
            nbt.putInt("height", 2);
        });
        scene.idle(8);
    }

    /** Contenu d'une table de moulage : metal sur le plateau, moule a lingot, objet coule. */
    private static void castingTable(SceneBuilder scene, SceneBuildingUtil util, BlockPos table, FluidStack metal, ItemStack cast) {
        var registries = scene.world().getHolderLookupProvider();
        FluidTank tank = new FluidTank(ForgeRecipes.BLOCK);
        tank.setFluid(metal);
        CompoundTag tankTag = tank.writeToNBT(registries, new CompoundTag());
        ItemStackHandler items = new ItemStackHandler(2);
        items.setStackInSlot(CastingTableBlockEntity.MOLD, new ItemStack(PikoItems.INGOT_MOLD.get()));
        items.setStackInSlot(CastingTableBlockEntity.OUTPUT, cast);
        CompoundTag itemsTag = items.serializeNBT(registries);
        scene.world().modifyBlockEntityNBT(util.select().position(table), CastingTableBlockEntity.class, nbt -> {
            nbt.put("tank", tankTag);
            nbt.put("items", itemsTag);
        });
    }

    private static void tank(SceneBuilder scene, SceneBuildingUtil util, BlockPos pos, FluidStack fluid) {
        FluidTank tank = new FluidTank(TankBlockEntity.CAPACITY);
        tank.setFluid(fluid);
        CompoundTag tag = tank.writeToNBT(scene.world().getHolderLookupProvider(), new CompoundTag());
        scene.world().modifyBlockEntityNBT(util.select().position(pos), TankBlockEntity.class, nbt -> nbt.put("tank", tag));
    }

    /**
     * Sol (y=1) avec 3 chauffages, murs sur 2 etages, controleur (3,2,1), drain (1,2,3) vers la table de moulage (0,2,3), levier (1,1,3) sous
     * le drain pour la derniere bulle (la redstone).
     */
    static void forge(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "forge", 7);
        BlockPos controller = util.grid().at(3, 2, 1);
        BlockPos drain = util.grid().at(1, 2, 3);
        BlockPos table = util.grid().at(0, 2, 3);
        story.show(util.select().fromTo(2, 1, 2, 4, 1, 4));
        story.say(util.grid().at(2, 1, 2), 70);
        story.show(util.select().fromTo(1, 2, 1, 5, 2, 5).substract(util.select().position(controller)).substract(util.select().position(drain)));
        scene.overlay().showOutline(PonderPalette.WHITE, "inside", util.select().fromTo(2, 2, 2, 4, 3, 4), 80);
        story.say(util.vector().centerOf(3, 2, 3), 70);
        story.show(util.select().fromTo(1, 3, 1, 5, 3, 5));
        story.say(util.vector().blockSurface(util.grid().at(3, 3, 1), Direction.NORTH), 50);
        story.show(util.select().position(controller));
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 80);
        scene.world().modifyBlocks(util.select().fromTo(2, 1, 2, 4, 1, 4),
                state -> state.hasProperty(BlockStateProperties.LIT) ? state.setValue(BlockStateProperties.LIT, true) : state, false);
        scene.world().modifyBlock(controller, WORKING, false);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 70);
        story.use(controller, new ItemStack(PikoItems.STEEL_INGOT.get(), 16));
        for (int amount = 400; amount <= 1600; amount += 400) {
            forgeLayers(scene, util, controller, metal(PikoFluid.MOLTEN_STEEL, amount));
        }
        for (int amount = 200; amount <= 800; amount += 200) {
            forgeLayers(scene, util, controller, metal(PikoFluid.MOLTEN_STEEL, 1600), metal(PikoFluid.MOLTEN_STELLARITE, amount));
        }
        story.say(util.vector().blockSurface(util.grid().at(1, 2, 2), Direction.WEST), 70);
        forgeLayers(scene, util, controller, metal(PikoFluid.MOLTEN_STEEL, 800), metal(PikoFluid.MOLTEN_STELLARITE, 400),
                metal(PikoFluid.MOLTEN_STELLAR_STEEL, 1200));
        scene.idle(10);
        forgeLayers(scene, util, controller, metal(PikoFluid.MOLTEN_STELLAR_STEEL, 2400));
        story.say(util.vector().blockSurface(util.grid().at(1, 3, 3), Direction.WEST), 80);
        story.show(util.select().position(drain).add(util.select().fromTo(0, 1, 3, 0, 2, 3)));
        for (int poured = 48; poured <= 144; poured += 48) {
            forgeLayers(scene, util, controller, metal(PikoFluid.MOLTEN_STELLAR_STEEL, 2400 - poured));
            castingTable(scene, util, table, metal(PikoFluid.MOLTEN_STELLAR_STEEL, poured), ItemStack.EMPTY);
        }
        scene.idle(30);
        castingTable(scene, util, table, FluidStack.EMPTY, new ItemStack(PikoItems.STELLAR_STEEL_INGOT.get()));
        story.say(util.vector().blockSurface(drain, Direction.WEST), 80);
        // La redstone : le lingot repris, un clic main vide regle le drain « avec un signal » ; ferme, son voyant rouge s'allume et le filet
        // fait place a une barre de cuivre. Le levier (1,1,3) l'ouvre : le metal coule. Releve, le drain se ferme
        BlockPos lever = util.grid().at(1, 1, 3);
        castingTable(scene, util, table, FluidStack.EMPTY, ItemStack.EMPTY);
        story.show(util.select().position(lever));
        story.use(drain, ItemStack.EMPTY);
        scene.world().modifyBlock(drain, state -> state.setValue(ForgeBlocks.Drain.REDSTONE, ForgeDrainBlockEntity.Redstone.WITH_SIGNAL)
                .setValue(ForgeBlocks.Drain.OPEN, false), false);
        story.say(util.vector().blockSurface(drain, Direction.WEST), 110);
        story.use(lever, ItemStack.EMPTY);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlock(drain, state -> state.setValue(ForgeBlocks.Drain.OPEN, true), false);
        for (int poured = 48; poured <= 144; poured += 48) {
            forgeLayers(scene, util, controller, metal(PikoFluid.MOLTEN_STELLAR_STEEL, 2400 - 144 - poured));
            castingTable(scene, util, table, metal(PikoFluid.MOLTEN_STELLAR_STEEL, poured), ItemStack.EMPTY);
        }
        scene.idle(20);
        castingTable(scene, util, table, FluidStack.EMPTY, new ItemStack(PikoItems.STELLAR_STEEL_INGOT.get()));
        story.use(lever, ItemStack.EMPTY);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlock(drain, state -> state.setValue(ForgeBlocks.Drain.OPEN, false), false);
        scene.idle(20);
        scene.markAsFinished();
    }

    /** Mur de briques (1..3, 1..2, 3) avec un drain (2,1,3) qui verse dans la table de moulage (2,1,2). */
    static void moulage(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "moulage", 5);
        BlockPos table = util.grid().at(2, 1, 2);
        story.show(util.select().fromTo(1, 1, 3, 3, 2, 3));
        story.show(util.select().position(table));
        story.say(table, 60);
        story.use(table, new ItemStack(PikoItems.INGOT_MOLD.get()));
        castingTable(scene, util, table, FluidStack.EMPTY, ItemStack.EMPTY);
        story.say(table, 70);
        for (int poured = 36; poured <= 144; poured += 36) {
            castingTable(scene, util, table, metal(PikoFluid.MOLTEN_NEBULITE, poured), ItemStack.EMPTY);
            scene.idle(6);
        }
        scene.world().modifyBlock(table, WORKING, false);
        scene.idle(40);
        castingTable(scene, util, table, FluidStack.EMPTY, new ItemStack(PikoItems.NEBULITE_INGOT.get()));
        scene.world().modifyBlock(table, state -> state.setValue(MachineBlock.LIT, false), false);
        story.say(table, 70);
        story.say(table, 70);
        scene.markAsFinished();
    }

    /** Autel (2,1,2) alimente par une batterie (4,1,2) via un cable. */
    static void autel(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "autel", 5);
        BlockPos altar = util.grid().at(2, 1, 2);
        story.show(util.select().position(altar));
        story.show(util.select().fromTo(3, 1, 2, 4, 1, 2));
        scene.world().modifyBlocks(util.select().fromTo(2, 1, 2, 3, 1, 2), GLOW_ON, false);
        story.say(altar, 60);
        story.use(altar, new ItemStack(PikoFluids.get(PikoFluid.MOLTEN_STELLAR_STEEL).bucket().get()));
        story.say(altar, 60);
        story.use(altar, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE));
        scene.world().modifyBlock(altar, WORKING, false);
        scene.idle(40);
        scene.world().createItemEntity(util.vector().topOf(altar), util.vector().of(0, 0.3, 0),
                ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLAR_STEEL));
        story.say(altar, 80);
        story.use(altar, new ItemStack(PikoFluids.get(PikoFluid.LIQUID_NEBULA).bucket().get()));
        story.say(altar, 80);
        story.use(altar, new ItemStack(Items.REDSTONE_BLOCK));
        story.say(altar, 70);
        story.say(altar, 80);
        scene.markAsFinished();
    }

    /** Reservoir d'eau (1,1,3) -> tuyau -> distillateur (3,1,3) -> tuyau -> reservoir (5,1,3) ; batterie derriere (3,1,4). */
    static void distillateur(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "distillateur", 7);
        var registries = scene.world().getHolderLookupProvider();
        BlockPos distiller = util.grid().at(3, 1, 3);
        BlockPos in = util.grid().at(2, 1, 3);
        BlockPos out = util.grid().at(4, 1, 3);
        story.show(util.select().fromTo(3, 1, 3, 3, 1, 4));
        scene.world().modifyBlock(distiller, POWERED, false);
        story.say(distiller, 60);
        story.use(distiller, new ItemStack(PikoItems.NEBULA_DUST.get()));
        story.say(distiller, 70);
        story.show(util.select().fromTo(1, 1, 3, 2, 1, 3));
        story.show(util.select().fromTo(4, 1, 3, 5, 1, 3));
        tank(scene, util, util.grid().at(1, 1, 3), new FluidStack(Fluids.WATER, 16_000));
        scene.world().modifyBlock(in, state -> state.setValue(PipeBlock.SIDES.get(Direction.WEST), PipeSide.EXTRACT), false);
        scene.world().modifyBlock(out, state -> state.setValue(PipeBlock.SIDES.get(Direction.WEST), PipeSide.EXTRACT), false);
        Tag water = new FluidStack(Fluids.WATER, 400).save(registries);
        Tag ether = metal(PikoFluid.ETHER, 400).save(registries);
        scene.world().modifyBlockEntityNBT(util.select().position(in), FluidPipeBlockEntity.class, nbt -> {
            nbt.put("fluid", water);
            nbt.putByte("shown", (byte) 5);
        });
        scene.world().modifyBlock(distiller, WORKING, false);
        scene.idle(30);
        scene.world().modifyBlockEntityNBT(util.select().position(out), FluidPipeBlockEntity.class, nbt -> {
            nbt.put("fluid", ether);
            nbt.putByte("shown", (byte) 5);
        });
        for (int amount = 500; amount <= 2000; amount += 500) {
            tank(scene, util, util.grid().at(5, 1, 3), metal(PikoFluid.ETHER, amount));
            scene.idle(10);
        }
        story.say(out, 70);
        story.say(util.grid().at(5, 1, 3), 60);
        scene.markAsFinished();
    }

    /** Etabli (1,1,1), mur de pierre (1..3, 1..3, 3) avec une bedrock en (1,1,3), autel (4,1,1). */
    static void outils(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "outils", 5);
        BlockPos table = util.grid().at(1, 1, 1);
        BlockPos middle = util.grid().at(2, 2, 3);
        BlockPos altar = util.grid().at(4, 1, 1);
        story.show(util.select().position(table));
        for (Item tool : new Item[] {PikoItems.PICKAXE.get(), PikoItems.HAMMER.get(), PikoItems.EXCAVATOR.get()}) {
            scene.world().createItemEntity(util.vector().topOf(table), util.vector().of(0, 0.25, 0), ToolStats.create(tool, ToolTier.STELLARITE));
            scene.idle(8);
        }
        story.say(table, 80);
        story.show(util.select().fromTo(1, 1, 3, 3, 3, 3));
        scene.overlay().showControls(util.vector().blockSurface(middle, Direction.NORTH), Pointing.DOWN, 40).leftClick()
                .withItem(ToolStats.create(PikoItems.HAMMER.get(), ToolTier.STELLARITE));
        scene.idle(25);
        for (int x = 1; x <= 3; x++) {
            for (int y = 1; y <= 3; y++) {
                if (x != 1 || y != 1) {
                    scene.world().destroyBlock(util.grid().at(x, y, 3));
                }
            }
        }
        story.say(middle, 60);
        story.say(util.grid().at(1, 1, 3), 60);
        story.show(util.select().position(altar));
        scene.world().modifyBlock(altar, WORKING, false);
        story.say(altar, 80);
        scene.markAsFinished();
    }

    /** Eau -> pompe (1,2,3) -> tuyaux -> electrolyseur (4,2,3) -> hydrogene au generateur (6,2,3), oxygene a la bonbonne (4,4,3). */
    static void chimie(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "chimie", 7);
        var registries = scene.world().getHolderLookupProvider();
        BlockPos pump = util.grid().at(1, 2, 3);
        BlockPos electrolyzer = util.grid().at(4, 2, 3);
        story.show(util.select().fromTo(1, 1, 3, 6, 1, 3));
        story.show(util.select().position(pump));
        scene.world().modifyBlock(pump, WORKING, false);
        story.say(pump, 70);
        story.show(util.select().fromTo(2, 2, 3, 3, 2, 3));
        story.show(util.select().position(electrolyzer));
        scene.world().modifyBlock(util.grid().at(2, 2, 3), state -> state.setValue(PipeBlock.SIDES.get(Direction.WEST), PipeSide.EXTRACT), false);
        Tag water = new FluidStack(Fluids.WATER, 600).save(registries);
        scene.world().modifyBlockEntityNBT(util.select().fromTo(2, 2, 3, 3, 2, 3), FluidPipeBlockEntity.class, nbt -> {
            nbt.put("fluid", water);
            nbt.putByte("shown", (byte) 5);
        });
        story.say(util.grid().at(3, 2, 3), 60);
        scene.world().modifyBlock(electrolyzer, WORKING, false);
        story.say(electrolyzer, 70);
        story.show(util.select().fromTo(5, 2, 3, 6, 2, 3));
        scene.world().modifyBlock(util.grid().at(5, 2, 3), state -> state.setValue(PipeBlock.SIDES.get(Direction.WEST), PipeSide.EXTRACT), false);
        Tag hydrogen = PikoFluids.get(PikoFluid.HYDROGEN).stack(500).save(registries);
        scene.world().modifyBlockEntityNBT(util.select().position(5, 2, 3), FluidPipeBlockEntity.class, nbt -> {
            nbt.put("fluid", hydrogen);
            nbt.putByte("shown", (byte) 5);
        });
        story.say(util.grid().at(5, 2, 3), 70);
        story.show(util.select().fromTo(4, 3, 3, 4, 4, 3));
        scene.world().modifyBlock(util.grid().at(4, 3, 3), state -> state.setValue(PipeBlock.SIDES.get(Direction.DOWN), PipeSide.EXTRACT), false);
        Tag oxygen = PikoFluids.get(PikoFluid.OXYGEN).stack(500).save(registries);
        scene.world().modifyBlockEntityNBT(util.select().position(4, 3, 3), FluidPipeBlockEntity.class, nbt -> {
            nbt.put("fluid", oxygen);
            nbt.putByte("shown", (byte) 5);
        });
        tank(scene, util, util.grid().at(4, 4, 3), PikoFluids.get(PikoFluid.OXYGEN).stack(24_000));
        story.say(util.grid().at(4, 4, 3), 70);
        scene.world().modifyBlock(util.grid().at(6, 2, 3), WORKING, false);
        story.say(util.grid().at(6, 2, 3), 80);
        scene.markAsFinished();
    }

    /** Reacteur ; port thermique (1,2,1) entre le reservoir d'eau (1,2,0) et la turbine (0,2,1). */
    static void vapeur(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "vapeur", 5);
        BlockPos port = util.grid().at(1, 2, 1);
        BlockPos controller = util.grid().at(2, 2, 1);
        story.show(util.select().fromTo(1, 1, 1, 3, 3, 3).substract(util.select().position(port)));
        story.show(util.select().position(port));
        story.say(util.vector().blockSurface(port, Direction.WEST), 70);
        story.show(util.select().fromTo(1, 1, 0, 1, 2, 0));
        tank(scene, util, util.grid().at(1, 2, 0), new FluidStack(Fluids.WATER, 20_000));
        story.say(util.grid().at(1, 2, 0), 60);
        scene.world().modifyBlock(controller, WORKING, false);
        story.say(util.vector().blockSurface(port, Direction.WEST), 70);
        story.show(util.select().fromTo(0, 1, 1, 0, 2, 1));
        scene.world().modifyBlock(util.grid().at(0, 2, 1), WORKING, false);
        story.say(util.grid().at(0, 2, 1), 80);
        scene.markAsFinished();
    }

    private static ItemStack charged(Item piece) {
        ItemStack stack = new ItemStack(piece);
        stack.set(PikoDataComponents.ENERGY.get(), NovaEnergy.CAPACITY);
        return stack;
    }

    /** Fil d'une scene : titre, plaque de base, apparitions et bulles numerotees dans l'ordre de PonderTexts. */
    /** Anneau (1..5, 1..5, 3), controleur (3,1,3) ; cable (3,1,4) et batterie (3,1,5). */
    static void portailStellaire(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "portail_stellaire", 7);
        BlockPos controller = util.grid().at(3, 1, 3);
        story.show(util.select().fromTo(1, 1, 3, 5, 5, 3));
        story.say(util.grid().at(3, 5, 3), 80);
        story.show(util.select().fromTo(3, 1, 4, 3, 1, 5));
        scene.world().modifyBlock(controller, POWERED, false);
        story.say(util.grid().at(3, 1, 5), 70);
        scene.world().setBlocks(util.select().fromTo(2, 2, 3, 4, 4, 3), fr.piko.registry.PikoBlocks.STELLAR_PORTAL.get().defaultBlockState()
                .setValue(fr.piko.stellaria.StellarPortalBlock.AXIS, Direction.Axis.X), true);
        scene.world().modifyBlock(controller, WORKING, false);
        story.say(util.vector().centerOf(3, 3, 3), 60);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 80);
        story.say(util.vector().centerOf(3, 3, 3), 80);
        scene.markAsFinished();
    }

    /** Teleporteurs (1,1,2) et (5,1,2), ligne de cables (1..5,1,3), batterie (3,1,4). */
    static void teleporteurs(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "teleporteurs", 7);
        BlockPos a = util.grid().at(1, 1, 2), b = util.grid().at(5, 1, 2);
        story.show(util.select().fromTo(1, 1, 2, 5, 1, 4));
        scene.world().modifyBlock(a, POWERED, false);
        scene.world().modifyBlock(b, POWERED, false);
        story.say(a, 60);
        story.use(a, new ItemStack(PikoItems.TELEPORT_CARD.get()));
        story.say(a, 60);
        story.use(b, new ItemStack(PikoItems.TELEPORT_CARD.get()));
        scene.world().modifyBlock(a, WORKING, false);
        scene.world().modifyBlock(b, WORKING, false);
        story.say(b, 60);
        story.say(util.grid().at(3, 1, 2), 80);
        story.say(util.grid().at(3, 1, 2), 80);
        scene.markAsFinished();
    }

    private static final class Story {
        private final SceneBuilder scene;
        private final SceneBuildingUtil util;
        private final String id;
        private int line;

        Story(SceneBuilder scene, SceneBuildingUtil util, String id, int base) {
            this.scene = scene;
            this.util = util;
            this.id = id;
            scene.title(id, PonderTexts.STORIES.get(id).header().en());
            scene.configureBasePlate(0, 0, base);
            scene.showBasePlate();
            scene.idle(10);
        }

        void show(Selection selection) {
            scene.world().showSection(selection, Direction.DOWN);
            scene.idle(12);
        }

        void say(BlockPos target, int duration) {
            say(util.vector().topOf(target), duration);
        }

        void say(Vec3 target, int duration) {
            say(target, duration, 0, () -> {});
        }

        /** Comme {@link #say(Vec3, int)}, avec une action {@code after} ticks apres l'apparition de la bulle (le texte reste affiche tout du long). */
        void say(Vec3 target, int duration, int after, Runnable action) {
            line++;
            scene.overlay().showText(duration).text(PonderTexts.en(id, line)).pointAt(target).placeNearTarget().attachKeyFrame();
            scene.idle(after);
            action.run();
            scene.idle(duration + 10 - after);
        }

        /** Clic droit sur le bloc, avec l'objet en main (ou main vide). */
        void use(BlockPos target, ItemStack held) {
            var controls = scene.overlay().showControls(util.vector().topOf(target), Pointing.DOWN, 30).rightClick();
            if (!held.isEmpty()) {
                controls.withItem(held);
            }
            scene.idle(35);
        }
    }
}

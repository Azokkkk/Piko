package fr.pikofarm.client.ponder;

import fr.piko.api.machine.MachineTier;
import fr.piko.api.machine.module.MachineModuleBlock;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import fr.pikofarm.machine.FarmModularMachineBlock;
import fr.pikofarm.machine.MachinePort;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import fr.pikofarm.machine.module.ModuleBayBlock;
import fr.pikofarm.machine.module.ModuleBayBlockEntity;
import fr.pikofarm.ponder.FarmPonderTexts;
import fr.pikofarm.registry.FarmItems;
import java.util.List;
import java.util.function.UnaryOperator;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Les tutos 3D de PikoFarm. Schemas : assets/pikofarm/ponder/*.nbt, generes par script
 * (memes coordonnees que ci-dessous). Textes : FarmPonderTexts, dans l'ordre des bulles. L'etat de marche passe par les proprietes de bloc
 * et l'objet flottant par la donnee {@code display} : aucune logique de serveur ne tourne dans le monde de Ponder.
 */
final class FarmPonderScenes {
    private static final UnaryOperator<BlockState> WORKING = state -> {
        BlockState next = state;
        if (next.hasProperty(BlockStateProperties.LIT)) {
            next = next.setValue(BlockStateProperties.LIT, true);
        }
        return next.hasProperty(BlockStateProperties.POWERED) ? next.setValue(BlockStateProperties.POWERED, true) : next;
    };
    private static final UnaryOperator<BlockState> FORMED = state -> state.hasProperty(FusionChamberBlock.FORMED)
            ? state.setValue(FusionChamberBlock.FORMED, true) : state;
    private static final UnaryOperator<BlockState> LINKED = state -> state.hasProperty(MachineModuleBlock.LINKED)
            ? state.setValue(MachineModuleBlock.LINKED, true) : state;

    private FarmPonderScenes() {}

    /** Desintegrateur (1,1,3) -> spectrometre (3,1,3) -> synthetiseur (5,1,3), cables et batterie derriere. */
    static void laboratoire(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "laboratoire", 7);
        BlockPos disintegrator = util.grid().at(1, 1, 3), spectrometer = util.grid().at(3, 1, 3), synthesizer = util.grid().at(5, 1, 3);
        story.show(util.select().fromTo(1, 1, 4, 5, 1, 5));
        story.show(util.select().position(disintegrator));
        story.use(disintegrator, new ItemStack(Items.COBBLESTONE, 8));
        scene.world().modifyBlock(disintegrator, WORKING, false);
        story.say(disintegrator, 80);
        scene.world().createItemEntity(util.vector().topOf(disintegrator), new Vec3(0, 0.25, -0.05), new ItemStack(FarmItems.RAW_MATTER.get()));
        story.show(util.select().position(spectrometer));
        display(scene, util, spectrometer, new ItemStack(Items.IRON_INGOT));
        scene.world().modifyBlock(spectrometer, WORKING, false);
        story.say(spectrometer, 90);
        scene.world().createItemEntity(util.vector().topOf(spectrometer), new Vec3(0, 0.25, -0.05), new ItemStack(FarmItems.DNA_VIAL.get()));
        story.say(spectrometer, 80);
        story.show(util.select().position(synthesizer));
        story.use(synthesizer, new ItemStack(FarmItems.CARBON_CATALYST.get()));
        display(scene, util, synthesizer, new ItemStack(Items.IRON_INGOT));
        scene.world().modifyBlock(synthesizer, WORKING, false);
        story.say(synthesizer, 80);
        scene.world().createItemEntity(util.vector().topOf(synthesizer), new Vec3(0, 0.25, -0.05), new ItemStack(Items.IRON_INGOT));
        story.say(synthesizer, 70);
        story.say(util.grid().at(3, 1, 4), 60);
        scene.markAsFinished();
    }

    /** Ordinateur central (1,1,3), cables de donnees (2..4,1,3), Serveur ADN (2,1,2), ordinateur de recherche (4,1,2). */
    static void recherche(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "recherche", 7);
        BlockPos server = util.grid().at(2, 1, 2), computer = util.grid().at(4, 1, 2);
        story.show(util.select().position(server));
        story.use(server, new ItemStack(FarmItems.DNA_DISK_256.get()));
        scene.world().modifyBlock(server, WORKING, false);
        story.say(server, 80);
        story.show(util.select().fromTo(1, 1, 3, 4, 1, 4));
        scene.overlay().showOutline(PonderPalette.BLUE, "reseau", util.select().fromTo(1, 1, 3, 4, 1, 3), 80);
        story.say(util.grid().at(3, 1, 3), 80);
        story.show(util.select().position(computer));
        story.use(computer, new ItemStack(FarmItems.RESEARCH_DISK.get()));
        scene.world().modifyBlock(computer, WORKING, false);
        story.say(computer, 80);
        story.say(computer, 70);
        story.say(util.vector().blockSurface(computer, Direction.NORTH), 90);
        story.say(server, 70);
        scene.markAsFinished();
    }

    /** Synthetiseur (2,1,3) et sa baie dessus (2,2,3) ; desintegrateur (4,1,3) et sa baie au flanc est (5,1,3). */
    static void modules(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "modules", 7);
        BlockPos synthesizer = util.grid().at(2, 1, 3), top = util.grid().at(2, 2, 3);
        BlockPos disintegrator = util.grid().at(4, 1, 3), side = util.grid().at(5, 1, 3);
        story.show(util.select().position(synthesizer));
        story.show(util.select().position(disintegrator));
        story.show(util.select().position(top));
        story.show(util.select().position(side));
        story.say(top, 70);
        scene.world().modifyBlock(top, LINKED, false);
        scene.world().modifyBlock(side, LINKED, false);
        scene.world().modifyBlock(synthesizer, state -> state.setValue(FarmModularMachineBlock.PORT, MachinePort.UP), false);
        scene.world().modifyBlock(disintegrator, state -> state.setValue(FarmModularMachineBlock.PORT, MachinePort.EAST), false);
        story.say(top, 60);
        story.use(top, new ItemStack(FarmItems.SPEED_MODULE.get()));
        bay(scene, util, top, List.of(FarmItems.SPEED_MODULE.get().getDefaultInstance(), FarmItems.EFFICIENCY_MODULE.get().getDefaultInstance(),
                FarmItems.CONDENSER_MODULE.get().getDefaultInstance(), FarmItems.PRECISION_MODULE.get().getDefaultInstance()));
        story.say(top, 90);
        bay(scene, util, side, List.of(FarmItems.PRESSURE_MODULE.get().getDefaultInstance(), FarmItems.STABILITY_MODULE.get().getDefaultInstance(),
                FarmItems.REDSTONE_MODULE.get().getDefaultInstance()));
        story.say(side, 90);
        story.say(util.vector().blockSurface(top, Direction.NORTH), 60);
        BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("piko", "advanced_tier_kit"))
                .ifPresent(kit -> story.use(synthesizer, new ItemStack(kit)));
        for (MachineTier tier : List.of(MachineTier.ADVANCED, MachineTier.ELITE, MachineTier.ULTIMATE)) {
            scene.world().modifyBlock(synthesizer, state -> state.setValue(MachineTier.PROPERTY, tier), false);
            scene.idle(15);
        }
        story.say(util.vector().blockSurface(synthesizer, Direction.NORTH), 90);
        scene.markAsFinished();
    }

    /** Sequenceur (1,1,3), generateur de catalyseurs (3,1,3), recycleur (5,1,3), cables et batterie derriere. */
    static void industrie(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "industrie", 7);
        BlockPos sequencer = util.grid().at(1, 1, 3), generator = util.grid().at(3, 1, 3), recycler = util.grid().at(5, 1, 3);
        story.show(util.select().fromTo(1, 1, 4, 5, 1, 5));
        story.show(util.select().position(sequencer));
        story.use(sequencer, new ItemStack(FarmItems.DNA_VIAL.get()));
        scene.world().modifyBlock(sequencer, WORKING, false);
        story.say(sequencer, 90);
        scene.world().createItemEntity(util.vector().topOf(sequencer), new Vec3(0, 0.25, -0.05), new ItemStack(FarmItems.DNA_WASTE.get()));
        story.say(sequencer, 80);
        story.show(util.select().position(generator));
        scene.world().modifyBlock(generator, WORKING, false);
        scene.world().createItemEntity(util.vector().topOf(generator), new Vec3(0, 0.25, -0.05), new ItemStack(FarmItems.CRYSTAL_CATALYST.get()));
        story.say(generator, 70);
        story.say(util.grid().at(3, 1, 4), 80);
        story.show(util.select().position(recycler));
        story.use(recycler, new ItemStack(FarmItems.MATTER_WASTE.get(), 2));
        scene.world().modifyBlock(recycler, WORKING, false);
        scene.world().createItemEntity(util.vector().topOf(recycler), new Vec3(0, 0.25, -0.05), new ItemStack(FarmItems.RAW_MATTER.get()));
        story.say(recycler, 80);
        story.say(util.grid().at(3, 1, 3), 80);
        scene.markAsFinished();
    }

    /** Le cube de 3 x 3 x 3 en (1..3), controleur (2,2,1), baie de mutation devant (2,2,0). */
    static void chambreFusion(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "chambre_fusion", 5);
        BlockPos controller = util.grid().at(2, 2, 1), bay = util.grid().at(2, 2, 0);
        buildCube(story, util, 3);
        story.say(util.grid().at(1, 3, 1), 80);
        story.show(util.select().position(controller));
        scene.overlay().showOutline(PonderPalette.GREEN, "controleur", util.select().position(controller), 80);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 90);
        story.say(util.grid().at(3, 3, 1), 80);
        story.say(util.vector().blockSurface(util.grid().at(1, 2, 2), Direction.WEST), 80);
        story.use(controller, new ItemStack(FarmItems.DNA_VIAL.get()));
        scene.world().modifyBlock(controller, FORMED, false);
        scene.world().modifyBlock(controller, WORKING, false);
        story.say(util.vector().centerOf(2, 2, 2), 100);
        story.show(util.select().position(bay));
        scene.world().modifyBlock(bay, LINKED, false);
        story.say(bay, 100);
        scene.markAsFinished();
    }

    /** Le meme cube aux coeurs stellaires, controleur (2,2,1). */
    static void fabricateur(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "fabricateur", 5);
        BlockPos controller = util.grid().at(2, 2, 1);
        buildCube(story, util, 3);
        story.show(util.select().position(controller));
        story.say(util.grid().at(1, 3, 1), 80);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 90);
        story.use(controller, new ItemStack(FarmItems.QUANTUM_CATALYST.get()));
        scene.world().modifyBlock(controller, FORMED, false);
        scene.world().modifyBlock(controller, WORKING, false);
        story.say(util.vector().centerOf(2, 2, 2), 90);
        scene.world().createItemEntity(util.vector().topOf(util.grid().at(2, 3, 2)), new Vec3(0, 0.2, -0.05),
                new ItemStack(FarmItems.PIKOIUM_INGOT.get()));
        story.say(util.vector().centerOf(2, 2, 2), 100);
        story.say(util.grid().at(3, 3, 1), 80);
        scene.markAsFinished();
    }

    /** Le reacteur de 3 x 3 x 3 de Piko, controleur (2,2,1), stabilisateur (3,2,2), refroidi (2,2,3). */
    static void reacteurPikoium(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "reacteur_pikoium", 5);
        BlockPos controller = util.grid().at(2, 2, 1), stabilizer = util.grid().at(3, 2, 2), cooled = util.grid().at(2, 2, 3);
        story.show(util.select().fromTo(1, 1, 1, 3, 1, 3));
        story.show(util.select().fromTo(1, 2, 1, 3, 2, 3).substract(util.select().position(stabilizer)).substract(util.select().position(cooled)));
        story.show(util.select().fromTo(1, 3, 1, 3, 3, 3));
        story.say(controller, 80);
        story.use(controller, new ItemStack(FarmItems.PIKOIUM_CELL.get()));
        scene.world().modifyBlock(controller, WORKING, false);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 70);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 90);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 80);
        scene.overlay().showOutline(PonderPalette.RED, "reacteur", util.select().fromTo(1, 1, 1, 3, 3, 3), 90);
        story.say(util.grid().at(2, 3, 1), 90);
        story.show(util.select().position(stabilizer));
        story.say(util.vector().blockSurface(stabilizer, Direction.UP), 70);
        story.show(util.select().position(cooled));
        story.say(util.vector().blockSurface(cooled, Direction.UP), 80);
        scene.markAsFinished();
    }

    /** Le cube de 5 x 5 x 5 en (1..5), controleur (3,3,1), vitres a l'ouest. */
    static void usine(SceneBuilder scene, SceneBuildingUtil util) {
        Story story = new Story(scene, util, "usine", 7, 0.7f);
        BlockPos controller = util.grid().at(3, 3, 1);
        buildCube(story, util, 5);
        story.say(util.grid().at(1, 5, 1), 80);
        story.show(util.select().position(controller));
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 80);
        scene.world().modifyBlock(controller, FORMED, false);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 70);
        story.use(controller, new ItemStack(FarmItems.DNA_VIAL.get()));
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 80);
        scene.world().modifyBlock(controller, WORKING, false);
        scene.world().createItemEntity(util.vector().topOf(util.grid().at(3, 5, 3)), new Vec3(0, 0.2, -0.05), new ItemStack(Items.DIAMOND));
        story.say(util.grid().at(3, 5, 3), 90);
        story.say(util.vector().blockSurface(controller, Direction.NORTH), 80);
        scene.markAsFinished();
    }

    /** Monte un cube de cote {@code size} depuis (1,1,1), couche par couche, sans son controleur. */
    private static void buildCube(Story story, SceneBuildingUtil util, int size) {
        BlockPos controller = size == 3 ? util.grid().at(2, 2, 1) : util.grid().at(3, 3, 1);
        for (int y = 1; y <= size; y++) {
            story.show(util.select().fromTo(1, y, 1, size, y, size).substract(util.select().position(controller)));
        }
    }

    /** L'objet qui flotte au-dessus d'une machine (la donnee {@code display} que le serveur envoie d'habitude). */
    private static void display(SceneBuilder scene, SceneBuildingUtil util, BlockPos pos, ItemStack stack) {
        var registries = scene.world().getHolderLookupProvider();
        scene.world().modifyBlockEntityNBT(util.select().position(pos), FarmMachineBlockEntity.class,
                nbt -> nbt.put("display", stack.save(registries)));
    }

    /** Les modules ranges dans une baie, dans l'ordre de ses cases. */
    private static void bay(SceneBuilder scene, SceneBuildingUtil util, BlockPos pos, List<ItemStack> modules) {
        var registries = scene.world().getHolderLookupProvider();
        ItemStackHandler items = new ItemStackHandler(ModuleBayBlock.SLOT_COUNT);
        for (int i = 0; i < modules.size() && i < ModuleBayBlock.SLOT_COUNT; i++) {
            items.setStackInSlot(i, modules.get(i));
        }
        scene.world().modifyBlockEntityNBT(util.select().position(pos), ModuleBayBlockEntity.class,
                nbt -> nbt.put("items", items.serializeNBT(registries)));
    }

    /** Les bulles d'une scene, dans l'ordre de FarmPonderTexts. */
    private static final class Story {
        private final SceneBuilder scene;
        private final SceneBuildingUtil util;
        private final String id;
        private int line;

        Story(SceneBuilder scene, SceneBuildingUtil util, String id, int base) {
            this(scene, util, id, base, 1f);
        }

        /** {@code scale} sous 1 recule la camera : l'usine de 5 x 5 x 5 sortirait du cadre. */
        Story(SceneBuilder scene, SceneBuildingUtil util, String id, int base, float scale) {
            this.scene = scene;
            this.util = util;
            this.id = id;
            scene.title(id, FarmPonderTexts.STORIES.get(id).header().en());
            scene.scaleSceneView(scale);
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
            line++;
            scene.overlay().showText(duration).text(FarmPonderTexts.en(id, line)).pointAt(target).placeNearTarget().attachKeyFrame();
            scene.idle(duration + 10);
        }

        /** Clic droit sur le bloc, avec l'objet en main. */
        void use(BlockPos target, ItemStack held) {
            scene.overlay().showControls(util.vector().topOf(target), Pointing.DOWN, 30).rightClick().withItem(held);
            scene.idle(35);
        }
    }
}

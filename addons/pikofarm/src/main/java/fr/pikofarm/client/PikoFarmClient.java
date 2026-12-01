package fr.pikofarm.client;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmMenus;
import fr.pikofarm.registry.FarmRecipes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import fr.pikofarm.machine.module.ModuleBayBlock;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.registry.FarmBlocks;
import net.minecraft.client.RecipeBookCategories;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterRecipeBookCategoriesEvent;

/** Le cote client de PikoFarm : les ecrans, les rendus de bloc et le reglage des animations. */
@Mod(value = PikoFarm.MOD_ID, dist = Dist.CLIENT)
public final class PikoFarmClient {
    public PikoFarmClient(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, FarmClientConfig.SPEC);
        modBus.addListener(PikoFarmClient::renderers);
        modBus.addListener(PikoFarmClient::screens);
        modBus.addListener(PikoFarmClient::recipeBook);
        modBus.addListener(PikoFarmClient::additionalModels);
        modBus.addListener(PikoFarmClient::wrapModels);
        modBus.addListener(PikoFarmClient::setup);
    }

    /** Le panneau d'instabilite dans l'ecran du Reacteur Stellaire de Piko, et les tutos 3D (Ponder, toujours la avec Piko). */
    private static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        fr.piko.api.client.PikoReactorScreens.register(ReactorInstabilityPanel.ID, new ReactorInstabilityPanel());
        net.createmod.ponder.foundation.PonderIndex.addPlugin(new fr.pikofarm.client.ponder.FarmPonderPlugin());
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(FarmBlockEntities.SPECTROMETER.get(), context -> new FloatingItemRenderer(1.1f, 0.42f, false));
        event.registerBlockEntityRenderer(FarmBlockEntities.SYNTHESIZER.get(), context -> new FloatingItemRenderer(1.13f, 0.5f, true));
        event.registerBlockEntityRenderer(FarmBlockEntities.SEQUENCER.get(), context -> new SequencerRenderer());
        event.registerBlockEntityRenderer(FarmBlockEntities.FUSION_CHAMBER.get(), context -> new FusionChamberRenderer());
        event.registerBlockEntityRenderer(FarmBlockEntities.PIKO_FABRICATOR.get(), context -> new PikoFabricatorRenderer());
    }

    /** Les cartouches de la baie ne sont dans aucun etat de bloc : on les charge a part. */
    private static void additionalModels(ModelEvent.RegisterAdditional event) {
        for (ModuleKind kind : ModuleKind.MODULES) {
            for (int slot = 0; slot < ModuleBayBlock.SLOT_COUNT; slot++) {
                event.register(ModuleBayModel.cartridge(kind, slot, true));
                event.register(ModuleBayModel.cartridge(kind, slot, false));
            }
        }
    }

    /** Chaque etat de la baie prend le modele qui ajoute ses cartouches. */
    private static void wrapModels(ModelEvent.ModifyBakingResult event) {
        for (BlockState state : FarmBlocks.MODULE_BAY.get().getStateDefinition().getPossibleStates()) {
            ModelResourceLocation location = BlockModelShaper.stateToModelLocation(state);
            BakedModel model = event.getModels().get(location);
            if (model != null && !(model instanceof ModuleBayModel)) {
                event.getModels().put(location, new ModuleBayModel(model));
            }
        }
    }

    private static void screens(RegisterMenuScreensEvent event) {
        event.register(FarmMenus.DISINTEGRATOR.get(), DisintegratorScreen::new);
        event.register(FarmMenus.SPECTROMETER.get(), SpectrometerScreen::new);
        event.register(FarmMenus.SYNTHESIZER.get(), SynthesizerScreen::new);
        event.register(FarmMenus.DNA_SERVER.get(), DnaServerScreen::new);
        event.register(FarmMenus.RESEARCH_COMPUTER.get(), ResearchComputerScreen::new);
        event.register(FarmMenus.MODULE_BAY.get(), ModuleBayScreen::new);
        event.register(FarmMenus.CATALYST_GENERATOR.get(), CatalystGeneratorScreen::new);
        event.register(FarmMenus.RECYCLER.get(), RecyclerScreen::new);
        event.register(FarmMenus.SEQUENCER.get(), SequencerScreen::new);
        event.register(FarmMenus.FUSION_CHAMBER.get(), FusionChamberScreen::new);
        event.register(FarmMenus.PIKO_FABRICATOR.get(), PikoFabricatorScreen::new);
        event.register(FarmMenus.UNIVERSAL_FACTORY.get(), UniversalFactoryScreen::new);
    }

    /** Les recettes de la chambre n'ont pas de place dans le livre de recettes : la categorie inconnue, sans avertissement au journal. */
    private static void recipeBook(RegisterRecipeBookCategoriesEvent event) {
        event.registerRecipeCategoryFinder(FarmRecipes.DNA_FUSION_TYPE.get(), recipe -> RecipeBookCategories.UNKNOWN);
        event.registerRecipeCategoryFinder(FarmRecipes.DNA_MUTATION_TYPE.get(), recipe -> RecipeBookCategories.UNKNOWN);
    }
}

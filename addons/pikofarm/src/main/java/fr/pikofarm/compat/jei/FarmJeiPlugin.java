package fr.pikofarm.compat.jei;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.resource.CatalogEvents;
import fr.pikofarm.resource.ResourceCatalog;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * Les pages JEI de PikoFarm (chargees seulement avec JEI) : l'analyse au spectrometre (formes d'une matiere -> fiole) et la synthese
 * (fiole + matiere brute + catalyseur -> produit, avec la duree et l'energie de base), plus une information sur la matiere brute et le
 * catalyseur de carbone ; les pages de la chambre (fusion, mutation) et du fabricateur Piko, et les fiches des machines et objets.
 */
@JeiPlugin
public class FarmJeiPlugin implements IModPlugin {
    public static final RecipeType<FarmJeiDisplays.Analysis> ANALYSIS = RecipeType.create(PikoFarm.MOD_ID, "analysis", FarmJeiDisplays.Analysis.class);
    public static final RecipeType<FarmJeiDisplays.Synthesis> SYNTHESIS = RecipeType.create(PikoFarm.MOD_ID, "synthesis",
            FarmJeiDisplays.Synthesis.class);
    public static final RecipeType<FarmJeiDisplays.Fusion> FUSION = RecipeType.create(PikoFarm.MOD_ID, "fusion", FarmJeiDisplays.Fusion.class);
    public static final RecipeType<FarmJeiDisplays.Mutation> MUTATION = RecipeType.create(PikoFarm.MOD_ID, "mutation",
            FarmJeiDisplays.Mutation.class);
    public static final RecipeType<FarmJeiDisplays.Fabrication> FABRICATION = RecipeType.create(PikoFarm.MOD_ID, "fabrication",
            FarmJeiDisplays.Fabrication.class);
    private static final int SLOT = 18, TEXT = 0xFF808080, UNKNOWN = 0xFFB0307A;
    private static mezz.jei.api.runtime.IJeiRuntime runtime;

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    /** ouvre la page de synthese (ou d'analyse) qui produit cette pile. */
    public static void show(boolean synthesis, ItemStack output) {
        if (runtime == null) {
            return;
        }
        var focus = runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, output);
        if (synthesis) {
            showTyped(SYNTHESIS, focus);
        } else {
            showTyped(ANALYSIS, focus);
        }
    }

    /** ouvre la page de fusion (ou de mutation) de cette recette (les fioles se ressemblent toutes pour JEI). */
    public static void showChamber(boolean mutation, ResourceLocation recipe) {
        if (runtime != null) {
            if (mutation) {
                showPage(MUTATION, page -> page.id().equals(recipe));
            } else {
                showPage(FUSION, page -> page.id().equals(recipe));
            }
        }
    }

    /** ouvre la page du fabricateur de cette matiere, ou celle de l'ADN de Pikoium. */
    public static void showFabrication(boolean pikoium, ResourceLocation resource) {
        if (runtime != null) {
            showPage(FABRICATION, page -> page.pikoium() == pikoium && (pikoium || page.id().equals(resource)));
        }
    }

    private static <T> void showPage(RecipeType<T> type, java.util.function.Predicate<T> wanted) {
        var manager = runtime.getRecipeManager();
        var recipes = manager.createRecipeLookup(type).get().filter(wanted).toList();
        runtime.getRecipesGui().showRecipes(manager.getRecipeCategory(type), recipes, java.util.List.of());
    }

    /** ouvre la page que Piko fait pour une sorte de recette de l'addon, sur ce qui produit cette pile. */
    public static void showKind(ResourceLocation kind, ItemStack output) {
        if (runtime == null) {
            return;
        }
        var focus = runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, output);
        showTyped(RecipeType.createRecipeHolderType(kind), focus);
    }

    private static <T> void showTyped(RecipeType<T> type, mezz.jei.api.recipe.IFocus<?> focus) {
        var manager = runtime.getRecipeManager();
        var recipes = manager.createRecipeLookup(type).limitFocus(java.util.List.of(focus)).get().toList();
        runtime.getRecipesGui().showRecipes(manager.getRecipeCategory(type), recipes, java.util.List.of(focus));
    }

    @Override
    public ResourceLocation getPluginUid() {
        return PikoFarm.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new AnalysisCategory(gui), new SynthesisCategory(gui), new FusionCategory(gui), new MutationCategory(gui),
                new FabricationCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        // le catalogue se reconstruit aux etiquettes et aux recettes, que JEI peut lire avant lui : on le refait ici depuis le monde
        ResourceCatalog catalog = ResourceCatalog.get();
        try {
            var level = Minecraft.getInstance().level;
            if (level != null) {
                catalog = CatalogEvents.build(level.registryAccess(), java.util.Optional.of(level.getRecipeManager()));
            }
        } catch (RuntimeException e) {
            PikoFarm.LOGGER.warn("PikoFarm : catalogue de JEI pris tel quel", e);
        }
        registration.addRecipes(ANALYSIS, FarmJeiDisplays.analyses(catalog));
        registration.addRecipes(SYNTHESIS, FarmJeiDisplays.syntheses(catalog));
        var level = Minecraft.getInstance().level;
        if (level != null) {
            try {
                registration.addRecipes(FUSION, FarmJeiDisplays.fusions(level.getRecipeManager(), catalog));
                registration.addRecipes(MUTATION, FarmJeiDisplays.mutations(level.getRecipeManager(), catalog));
            } catch (RuntimeException e) {
                PikoFarm.LOGGER.warn("PikoFarm : pages de la chambre absentes de JEI", e);
            }
        }
        registration.addRecipes(FABRICATION, FarmJeiDisplays.fabrications(catalog));
        FarmJeiDisplays.infos().forEach((item, key) -> registration.addItemStackInfo(new ItemStack(item), Component.translatable(key)));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(ANALYSIS, FarmBlocks.SPECTROMETER.get());
        registration.addRecipeCatalysts(SYNTHESIS, FarmBlocks.SYNTHESIZER.get());
        registration.addRecipeCatalysts(FUSION, FarmBlocks.FUSION_CHAMBER.get());
        registration.addRecipeCatalysts(MUTATION, FarmBlocks.FUSION_CHAMBER.get());
        registration.addRecipeCatalysts(FABRICATION, FarmBlocks.PIKO_FABRICATOR.get());
        // les pages du generateur et du recycleur sont celles de Piko (une par sorte de recette) ; on y met la machine
        FarmJeiDisplays.catalysts().forEach((kind, machine) -> registration.addRecipeCatalysts(RecipeType.createRecipeHolderType(kind), machine));
    }

    /** Ce que les deux pages partagent : titre, icone, fleche animee. */
    private abstract static class Category<T> implements IRecipeCategory<T> {
        private final RecipeType<T> type;
        private final Component title;
        private final IDrawable icon;
        protected final IDrawableAnimated arrow;

        Category(RecipeType<T> type, String key, ItemLike icon, int ticks, IGuiHelper gui) {
            this.type = type;
            this.title = Component.translatable(key);
            this.icon = gui.createDrawableItemLike(icon);
            this.arrow = gui.createAnimatedRecipeArrow(ticks);
        }

        @Override
        public RecipeType<T> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return title;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        protected static void text(GuiGraphics g, Component text, int x, int y) {
            g.drawString(Minecraft.getInstance().font, text, x, y, TEXT, false);
        }
    }

    private static final class AnalysisCategory extends Category<FarmJeiDisplays.Analysis> {
        AnalysisCategory(IGuiHelper gui) {
            super(ANALYSIS, "jei.pikofarm.analysis", FarmBlocks.SPECTROMETER.get(), 200, gui);
        }

        @Override
        public int getWidth() {
            return 120;
        }

        @Override
        public int getHeight() {
            return 40;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, FarmJeiDisplays.Analysis page, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 1, 1).setStandardSlotBackground().addItemStacks(page.inputs());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 1 + SLOT + 32, 1).setOutputSlotBackground().addItemStack(page.vial());
        }

        @Override
        public void draw(FarmJeiDisplays.Analysis page, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            arrow.draw(g, SLOT + 5, 2);
            text(g, Component.translatable("jei.pikofarm.rank", page.rank()), 1, 22);
            text(g, Component.translatable("jei.pikofarm.analysis.quality", fr.pikofarm.logic.AnalysisMath.QUALITY_MIN,
                    fr.pikofarm.logic.AnalysisMath.QUALITY_MAX), 1, 31);
        }
    }

    private static final class SynthesisCategory extends Category<FarmJeiDisplays.Synthesis> {
        SynthesisCategory(IGuiHelper gui) {
            super(SYNTHESIS, "jei.pikofarm.synthesis", FarmBlocks.SYNTHESIZER.get(), 200, gui);
        }

        @Override
        public int getWidth() {
            return 3 * SLOT + 32 + SLOT + 4;
        }

        @Override
        public int getHeight() {
            return 40;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, FarmJeiDisplays.Synthesis page, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.CATALYST, 1, 1).setStandardSlotBackground().addItemStack(page.vial());
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + SLOT, 1).setStandardSlotBackground().addItemStack(page.matter());
            builder.addSlot(RecipeIngredientRole.INPUT, 1 + 2 * SLOT, 1).setStandardSlotBackground().addItemStack(page.catalyst());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 3 * SLOT + 33, 1).setOutputSlotBackground().addItemStack(page.product());
        }

        @Override
        public void draw(FarmJeiDisplays.Synthesis page, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            arrow.draw(g, 3 * SLOT + 4, 2);
            text(g, Component.translatable("jei.pikofarm.synthesis.cost", String.format("%.1f", page.ticks() / 20.0), page.energyPerTick()), 1, 22);
            text(g, Component.translatable("jei.pikofarm.rank", page.rank()), 1, 31);
        }
    }

    /**
     * Les pages de la chambre : les fioles modeles (jusqu'a trois), le catalyseur, puis le flacon (fusion) ou les modules et le flacon
     * (mutation), la fleche, la fiole produite.
     */
    private static final int CHAMBER_CATALYST = 3 * SLOT + 5, CHAMBER_SECOND = CHAMBER_CATALYST + SLOT, CHAMBER_THIRD = CHAMBER_SECOND + SLOT,
            FUSION_ARROW = CHAMBER_THIRD + 3, MUTATION_ARROW = CHAMBER_THIRD + SLOT + 3;
    private static final ItemStack BOTTLE = new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE);

    private static final class FusionCategory extends Category<FarmJeiDisplays.Fusion> {
        FusionCategory(IGuiHelper gui) {
            super(FUSION, "jei.pikofarm.fusion", FarmBlocks.FUSION_CHAMBER.get(), 200, gui);
        }

        @Override
        public int getWidth() {
            return FUSION_ARROW + 30 + SLOT + 2;
        }

        @Override
        public int getHeight() {
            return 40;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, FarmJeiDisplays.Fusion page, IFocusGroup focuses) {
            for (int i = 0; i < page.inputs().size(); i++) {
                builder.addSlot(RecipeIngredientRole.CATALYST, 1 + i * SLOT, 1).setStandardSlotBackground().addItemStack(page.inputs().get(i));
            }
            if (!page.catalyst().isEmpty()) {
                builder.addSlot(RecipeIngredientRole.INPUT, CHAMBER_CATALYST, 1).setStandardSlotBackground().addItemStack(page.catalyst());
            }
            builder.addSlot(RecipeIngredientRole.INPUT, CHAMBER_SECOND, 1).setStandardSlotBackground().addItemStack(BOTTLE);
            builder.addSlot(RecipeIngredientRole.OUTPUT, FUSION_ARROW + 30, 1).setOutputSlotBackground().addItemStack(page.result());
        }

        @Override
        public void draw(FarmJeiDisplays.Fusion page, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            arrow.draw(g, FUSION_ARROW, 2);
            text(g, Component.translatable("jei.pikofarm.synthesis.cost", String.format("%.1f", page.ticks() / 20.0),
                    fr.piko.api.client.PikoGui.grouped(page.energy())), 1, 22);
            text(g, Component.translatable("jei.pikofarm.chamber.research", Component.translatable("research.pikofarm.advanced_matter")), 1, 31);
        }
    }

    private static final class MutationCategory extends Category<FarmJeiDisplays.Mutation> {
        MutationCategory(IGuiHelper gui) {
            super(MUTATION, "jei.pikofarm.mutation", FarmItems.UNSTABLE_MATTER.get(), 200, gui);
        }

        /** La page vue par le joueur de ce client : cachee tant qu'il n'a pas reussi la mutation. */
        private static FarmJeiDisplays.Mutation seen(FarmJeiDisplays.Mutation page) {
            var player = Minecraft.getInstance().player;
            return FarmJeiDisplays.seenBy(page, player == null ? null : player.getRecipeBook());
        }

        @Override
        public int getWidth() {
            return MUTATION_ARROW + 30 + SLOT + 2;
        }

        @Override
        public int getHeight() {
            return 40;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, FarmJeiDisplays.Mutation page, IFocusGroup focuses) {
            FarmJeiDisplays.Mutation shown = seen(page);
            for (int i = 0; i < shown.inputs().size(); i++) {
                builder.addSlot(RecipeIngredientRole.CATALYST, 1 + i * SLOT, 1).setStandardSlotBackground().addItemStack(shown.inputs().get(i));
            }
            if (!shown.catalyst().isEmpty()) {
                builder.addSlot(RecipeIngredientRole.INPUT, CHAMBER_CATALYST, 1).setStandardSlotBackground().addItemStack(shown.catalyst());
            }
            if (!shown.modules().isEmpty()) {
                builder.addSlot(RecipeIngredientRole.CATALYST, CHAMBER_SECOND, 1).setStandardSlotBackground().addItemStacks(shown.modules());
            }
            if (shown.known()) {
                builder.addSlot(RecipeIngredientRole.INPUT, CHAMBER_THIRD, 1).setStandardSlotBackground().addItemStack(BOTTLE);
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, MUTATION_ARROW + 30, 1).setOutputSlotBackground().addItemStack(shown.result());
        }

        @Override
        public void draw(FarmJeiDisplays.Mutation page, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            FarmJeiDisplays.Mutation shown = seen(page);
            arrow.draw(g, MUTATION_ARROW, 2);
            if (!shown.known()) {
                g.drawString(Minecraft.getInstance().font, "? ? ?", 16, 5, UNKNOWN, false);
                text(g, Component.translatable("jei.pikofarm.mutation.unknown"), 1, 22);
                text(g, Component.translatable("jei.pikofarm.mutation.hint"), 1, 31);
                return;
            }
            text(g, Component.translatable("jei.pikofarm.synthesis.cost", String.format("%.1f", shown.ticks() / 20.0),
                    fr.piko.api.client.PikoGui.grouped(shown.energy())), 1, 22);
            Component chance = Component.translatable("jei.pikofarm.mutation.chance", shown.chance());
            if (shown.minQuality() > 0) {
                chance = Component.translatable("jei.pikofarm.mutation.quality", chance, shown.minQuality());
            }
            text(g, chance, 1, 31);
        }
    }

    /**
     * La page du fabricateur Piko : les fioles modeles (une, ou les trois du Pikoium), le catalyseur, la matiere brute ou le flacon,
     * la fleche, le produit ; la duree, l'energie et la recherche demandee.
     */
    private static final class FabricationCategory extends Category<FarmJeiDisplays.Fabrication> {
        FabricationCategory(IGuiHelper gui) {
            super(FABRICATION, "jei.pikofarm.fabrication", FarmBlocks.PIKO_FABRICATOR.get(), 200, gui);
        }

        @Override
        public int getWidth() {
            return FUSION_ARROW + 30 + SLOT + 2;
        }

        @Override
        public int getHeight() {
            return 40;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, FarmJeiDisplays.Fabrication page, IFocusGroup focuses) {
            for (int i = 0; i < page.vials().size(); i++) {
                builder.addSlot(RecipeIngredientRole.CATALYST, 1 + i * SLOT, 1).setStandardSlotBackground().addItemStack(page.vials().get(i));
            }
            if (!page.catalyst().isEmpty()) {
                builder.addSlot(RecipeIngredientRole.INPUT, CHAMBER_CATALYST, 1).setStandardSlotBackground().addItemStack(page.catalyst());
            }
            builder.addSlot(RecipeIngredientRole.INPUT, CHAMBER_SECOND, 1).setStandardSlotBackground().addItemStack(page.consumed());
            builder.addSlot(RecipeIngredientRole.OUTPUT, FUSION_ARROW + 30, 1).setOutputSlotBackground().addItemStack(page.result());
        }

        @Override
        public void draw(FarmJeiDisplays.Fabrication page, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            arrow.draw(g, FUSION_ARROW, 2);
            text(g, Component.translatable("jei.pikofarm.synthesis.cost", String.format("%.1f", page.ticks() / 20.0),
                    fr.piko.api.client.PikoGui.grouped(page.energyPerTick())), 1, 22);
            text(g, Component.translatable("jei.pikofarm.chamber.research", Component.translatable("research.pikofarm.piko_technology")), 1, 31);
        }
    }
}

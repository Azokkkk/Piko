package fr.piko.compat.jei;

import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.network.PatternEncoderFillPayload;
import fr.piko.recipe.EngineeringRecipe;
import fr.piko.registry.PikoMenus;
import fr.piko.storage.EncoderFill;
import fr.piko.storage.PatternEncoderMenu;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.IUniversalRecipeTransferHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Le « + » de JEI sur l'encodeur, pour toutes les categories de recettes. Une recette d'etabli (vanilla ou d'ingenieur) remplit la
 * grille de l'onglet Etabli ; tout le reste (broyage, fonte, liquides, produits chimiques de Mekanism...) remplit l'onglet Traitement avec les roles d'entree et de
 * sortie de JEI seulement : un catalyseur n'est pas une entree. Le client verifie la recette et envoie, pour chaque case, ses alternatives
 * (bornees, rangees : fabricables par le reseau voisin, puis dans l'inventaire) dans un {@link PatternEncoderFillPayload} ; desormais,
 * c'est le serveur qui choisit, car lui seul voit le stock du reseau ({@link PatternEncoderMenu#preference}). Encodeur colle a un reseau :
 * les cases qu'il sait deja fabriquer sont surlignees en bleu, comme au terminal de fabrication, et l'infobulle dit combien restent a
 * automatiser ({@link Automated}). Charge par {@link PikoJeiPlugin} seulement : la logique pure est dans {@link EncoderFill}, le mod tourne
 * sans JEI.
 */
public class PatternEncoderTransferHandler implements IUniversalRecipeTransferHandler<PatternEncoderMenu> {
    static final String NOT_TRANSFERABLE = "jei.piko.transfer.not_transferable";
    static final String TOO_MANY_INPUTS = "jei.piko.transfer.too_many_inputs";
    static final String TOO_MANY_OUTPUTS = "jei.piko.transfer.too_many_outputs";
    static final String NO_OUTPUT = "jei.piko.transfer.no_output";
    static final String REFUSED_STACK = "jei.piko.transfer.refused_stack";
    static final String UNSUPPORTED_INGREDIENT = "jei.piko.transfer.unsupported_ingredient";
    static final String RADIOACTIVE = "jei.piko.transfer.radioactive";
    static final String AUTOMATED = "jei.piko.transfer.craftable";
    static final String TO_AUTOMATE = "jei.piko.transfer.to_automate";

    private final IRecipeTransferHandlerHelper helper;

    public PatternEncoderTransferHandler(IRecipeTransferHandlerHelper helper) {
        this.helper = helper;
    }

    @Override
    public Class<? extends PatternEncoderMenu> getContainerClass() {
        return PatternEncoderMenu.class;
    }

    @Override
    public Optional<MenuType<PatternEncoderMenu>> getMenuType() {
        return Optional.of(PikoMenus.PATTERN_ENCODER.get());
    }

    /**
     * {@code doTransfer == false} : JEI demande seulement si le « + » est utilisable ({@code null} : oui). {@code doTransfer == true} :
     * le joueur a clique, un seul paquet part au serveur. Les erreurs sont celles de l'utilisateur : le bouton est grise, l'infobulle
     * dit pourquoi.
     */
    @Nullable
    @Override
    public IRecipeTransferError transferRecipe(PatternEncoderMenu menu, Object recipe, IRecipeSlotsView slots, Player player, boolean maxTransfer,
                                               boolean doTransfer) {
        // la verification et le transfert jugent pareil : le « + » ne promet pas ce que le clic refuserait. Le client range les alternatives avec
        // ce qu'il sait (les fabricables du reseau voisin, l'inventaire) ; le stock du reseau, lui, n'est lu que par le serveur, qui choisit
        Predicate<ItemStack> inStock = inventoryOf(player);
        EncoderFill.Preference preference = new EncoderFill.Preference(menu::craftable, key -> false,
                EncoderFill.Preference.inventory(inStock).inInventory());
        // ce que le motif peut garder : une variante refusee (boite pleine, motif grave...) est sautee comme la grille du terminal sans fil saute les
        // siennes ; un ingredient ou une sortie qui n'a que des variantes refusees bloque la recette, et le bouton le dit
        Predicate<ItemStack> accepted = menu::mayEncode;
        Recipe<?> crafting = craftingRecipe(recipe);
        if (crafting != null) {
            if (EncoderFill.refused(crafting, accepted)) {
                return error(REFUSED_STACK);
            }
            List<List<ItemStack>> cells = EncoderFill.craftingCells(crafting);
            if (cells == null || EncoderFill.craftingGrid(crafting, preference, accepted) == null) {
                return error(NOT_TRANSFERABLE);
            }
            if (doTransfer) {
                List<List<ItemStack>> cases = new ArrayList<>(cells.size());
                for (List<ItemStack> cell : cells) {
                    cases.add(EncoderFill.ranked(cell, preference, accepted, PatternEncoderFillPayload.MAX_ALTERNATIVES));
                }
                send(new PatternEncoderFillPayload(menu.containerId, false, cases, List.of(), List.of()));
            }
            return automated(menu, slots);
        }
        if (unsupported(slots)) {
            return error(UNSUPPORTED_INGREDIENT);
        }
        if (radioactive(slots)) {
            return error(RADIOACTIVE);
        }
        List<List<Object>> inputSlots = inputs(slots);
        // une sortie n'a pas de choix : la premiere variante que JEI montre, jamais celle que le joueur a ; deux cases de meme cle (une
        // sortie « a chance » repetee) ne s'additionnent pas, la premiere est gardee
        List<List<Object>> outputSlots = outputs(slots);
        if (EncoderFill.refused(inputSlots, accepted) || EncoderFill.refusedOutputs(outputSlots, accepted)) {
            return error(REFUSED_STACK);
        }
        List<CraftingMemory.Contents.Entry> inputs = EncoderFill.condense(inputSlots, preference, ProcessingPattern.MAX_INPUTS, accepted);
        // ce qui part au serveur : les alternatives de chaque case, les cases identiques regroupees
        List<List<CraftingMemory.Contents.Entry>> cases = new ArrayList<>(inputSlots.size());
        for (List<Object> slot : inputSlots) {
            cases.add(EncoderFill.rankedEntries(slot, preference, accepted, PatternEncoderFillPayload.MAX_ALTERNATIVES));
        }
        cases = EncoderFill.grouped(cases);
        if (inputs == null || cases.size() > PatternEncoderFillPayload.MAX_INPUT_CASES) {
            return error(TOO_MANY_INPUTS, ProcessingPattern.MAX_INPUTS);
        }
        List<CraftingMemory.Contents.Entry> outputs = EncoderFill.condenseOutputs(outputSlots, ProcessingPattern.MAX_OUTPUTS, accepted);
        if (outputs == null) {
            return error(TOO_MANY_OUTPUTS, ProcessingPattern.MAX_OUTPUTS);
        }
        if (outputs.isEmpty()) {
            return error(NO_OUTPUT);
        }
        if (inputs.isEmpty()) {
            return error(NOT_TRANSFERABLE);
        }
        if (doTransfer) {
            send(new PatternEncoderFillPayload(menu.containerId, true, List.of(), cases, outputs));
        }
        return automated(menu, slots);
    }

    /**
     * Encodeur colle a un reseau qui sait deja fabriquer une alternative d'au moins une case : le transfert reste permis ({@code COSMETIC}), ces
     * cases sont surlignees en bleu et l'infobulle dit combien restent a automatiser. Sinon {@code null} : le « + » normal, comme avant.
     */
    @Nullable
    private static IRecipeTransferError automated(PatternEncoderMenu menu, IRecipeSlotsView slots) {
        if (!menu.linked()) {
            return null;
        }
        List<IRecipeSlotView> views = slots.getSlotViews(RecipeIngredientRole.INPUT);
        List<Integer> craftable = new ArrayList<>();
        int total = 0;
        for (int i = 0; i < views.size(); i++) {
            List<Object> alternatives = alternatives(views.get(i));
            if (alternatives.isEmpty()) {
                continue;
            }
            total++;
            if (alternatives.stream().anyMatch(alternative -> craftable(menu, alternative))) {
                craftable.add(i);
            }
        }
        return craftable.isEmpty() ? null : new Automated(craftable, total);
    }

    // une alternative que le reseau voisin fabrique : un objet, un liquide ou un produit chimique deja lu
    private static boolean craftable(PatternEncoderMenu menu, Object alternative) {
        return switch (alternative) {
            case ItemStack stack -> menu.craftable(stack);
            case FluidStack fluid -> !fluid.isEmpty() && menu.craftable(CraftKey.of(fluid));
            case CraftingMemory.Contents.Entry entry -> menu.craftable(entry.key());
            default -> false;
        };
    }

    /**
     * Des cases deja automatisees par le reseau voisin : bleues, comme les fabricables du « + » du terminal de fabrication
     * ({@link CraftingTerminalTransferHandler#CRAFTABLE_SLOT}). Le transfert est permis ; l'infobulle dit combien de cases sont deja automatisees
     * et combien restent a automatiser.
     */
    static final class Automated implements IRecipeTransferError {
        private final List<Integer> craftable;
        private final int total;

        Automated(List<Integer> craftable, int total) {
            this.craftable = List.copyOf(craftable);
            this.total = total;
        }

        @Override
        public Type getType() {
            return Type.COSMETIC;
        }

        @Override
        public void showError(GuiGraphics graphics, int mouseX, int mouseY, IRecipeSlotsView slots, int recipeX, int recipeY) {
            List<IRecipeSlotView> views = slots.getSlotViews(RecipeIngredientRole.INPUT);
            graphics.pose().pushPose();
            graphics.pose().translate(recipeX, recipeY, 0);
            for (int index : craftable) {
                if (index < views.size()) {
                    views.get(index).drawHighlight(graphics, CraftingTerminalTransferHandler.CRAFTABLE_SLOT);
                }
            }
            graphics.pose().popPose();
        }

        /** Le titre de JEI, les cases deja automatisees (en bleu), puis celles qui restent (en gris). */
        @SuppressWarnings("removal")
        @Override
        public List<Component> getTooltip() {
            List<Component> lines = new ArrayList<>(3);
            lines.add(Component.translatable("jei.tooltip.transfer"));
            lines.add(Component.translatable(AUTOMATED, craftable.size(), total).withStyle(ChatFormatting.BLUE));
            if (craftable.size() < total) {
                lines.add(Component.translatable(TO_AUTOMATE, total - craftable.size()).withStyle(ChatFormatting.GRAY));
            }
            return lines;
        }

        @SuppressWarnings("removal")
        @Override
        public void getTooltip(ITooltipBuilder tooltip) {
            tooltip.addAll(getTooltip());
        }

        @Override
        public int getButtonHighlightColor() {
            return CraftingTerminalTransferHandler.ALL_CRAFTABLE_BUTTON;
        }
    }

    private IRecipeTransferError error(String key, Object... args) {
        return helper.createUserErrorWithTooltip(Component.translatable(key, args));
    }

    private static void send(PatternEncoderFillPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    // une recette d'etabli ou d'ingenieur (JEI donne un RecipeHolder, ou la recette seule pour certains mods), sinon null
    @Nullable
    private static Recipe<?> craftingRecipe(Object recipe) {
        Object value = recipe instanceof RecipeHolder<?> holder ? holder.value() : recipe;
        return value instanceof CraftingRecipe || value instanceof EngineeringRecipe ? (Recipe<?>) value : null;
    }

    // « en stock » : le joueur a cet objet, avec les memes composants, dans son inventaire (le stock du reseau voisin, lui, n'est lu que par le serveur)
    private static Predicate<ItemStack> inventoryOf(Player player) {
        return wanted -> player.getInventory().contains(have -> ItemStack.isSameItemSameComponents(have, wanted));
    }

    private static List<List<Object>> inputs(IRecipeSlotsView slots) {
        List<List<Object>> out = new ArrayList<>();
        for (IRecipeSlotView slot : slots.getSlotViews(RecipeIngredientRole.INPUT)) {
            out.add(alternatives(slot));
        }
        return out;
    }

    // un seul candidat par sortie : la premiere variante lisible
    private static List<List<Object>> outputs(IRecipeSlotsView slots) {
        List<List<Object>> out = new ArrayList<>();
        for (IRecipeSlotView slot : slots.getSlotViews(RecipeIngredientRole.OUTPUT)) {
            List<Object> all = alternatives(slot);
            out.add(all.isEmpty() ? all : List.of(all.getFirst()));
        }
        return out;
    }

    /**
     * Une entree ou une sortie que JEI remplit d'autre chose que d'objets, de liquides ou de produits chimiques de Mekanism (l'energie d'un
     * autre mod, par exemple) : un motif ne sait pas la porter, et la recette gravee sans elle laisserait la tache attendre pour toujours ce
     * que la machine ne fera pas.
     */
    private static boolean unsupported(IRecipeSlotsView slots) {
        for (RecipeIngredientRole role : List.of(RecipeIngredientRole.INPUT, RecipeIngredientRole.OUTPUT)) {
            for (IRecipeSlotView slot : slots.getSlotViews(role)) {
                if (!slot.getAllIngredientsList().isEmpty() && alternatives(slot).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Un produit chimique radioactif dans la recette : ni les disques chimiques ni un motif ne le gardent (un motif qui l'attendrait laisserait
     * sa tache sans fin), et le bouton le dit.
     */
    private static boolean radioactive(IRecipeSlotsView slots) {
        for (RecipeIngredientRole role : List.of(RecipeIngredientRole.INPUT, RecipeIngredientRole.OUTPUT)) {
            for (IRecipeSlotView slot : slots.getSlotViews(role)) {
                for (Object alternative : alternatives(slot)) {
                    if (alternative instanceof CraftingMemory.Contents.Entry entry && entry.key() instanceof CraftKey.ChemicalKey chemical
                            && !MekanismCompat.accepts(chemical.id())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Toutes les variantes d'une case (et non celle que JEI affiche a cet instant, qui change avec le temps) : des objets, des liquides, et les
     * produits chimiques de Mekanism, deja traduits en ressources de motif (voir {@link EncoderFill#condense}).
     */
    private static List<Object> alternatives(IRecipeSlotView slot) {
        List<Object> out = new ArrayList<>();
        for (ITypedIngredient<?> ingredient : slot.getAllIngredientsList()) {
            Optional<ItemStack> item = ingredient.getIngredient(VanillaTypes.ITEM_STACK);
            Optional<FluidStack> fluid = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK);
            item.filter(stack -> !stack.isEmpty()).ifPresent(out::add);
            fluid.filter(stack -> !stack.isEmpty()).ifPresent(out::add);
            if (item.isEmpty() && fluid.isEmpty()) {
                Object raw = ingredient.getIngredient();
                ResourceLocation chemical = MekanismCompat.chemicalOf(raw);
                long amount = MekanismCompat.chemicalAmount(raw);
                if (chemical != null && amount > 0) {
                    out.add(new CraftingMemory.Contents.Entry(CraftKey.chemical(chemical), amount));
                }
            }
        }
        return out;
    }
}

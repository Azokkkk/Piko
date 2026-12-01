package fr.piko.compat.jei;

import fr.piko.client.screen.CraftingTerminalScreen;
import fr.piko.network.CraftingTerminalFillPayload;
import fr.piko.storage.BucketFluids;
import fr.piko.api.storage.StackKey;
import fr.piko.storage.CraftingTerminalBlockEntity;
import fr.piko.storage.CraftingTerminalMenu;
import fr.piko.storage.TerminalTransfer;
import fr.piko.storage.TerminalTransfer.Analysis;
import fr.piko.storage.TerminalTransfer.Need;
import fr.piko.storage.TerminalView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Le « + » de JEI sur le terminal de fabrication, comme celui d'AE2 : il regarde la grille, le reseau (ce que le client en sait, dans le menu)
 * et l'inventaire, case par case, par {@link TerminalTransfer#analyse}. Tout trouve : le « + » normal. Rien de trouvable ni de fabricable :
 * transfert refuse. Sinon le transfert est permis, les cases introuvables sont surlignees en rouge et les fabricables en bleu, l'infobulle
 * dit ce que fera le clic, et Ctrl + clic planifie les fabricables, un plan par objet, a la file. Sur le terminal sans fil, dont la grille
 * refuse les boites de Shulker et les terminaux de fabrication sans fil, une case que seules ces piles rempliraient fait refuser le
 * transfert ({@link #HELD_GRID}) : le « + » ne promet pas une case qui resterait vide. Le clic envoie un
 * {@link CraftingTerminalFillPayload} (les alternatives de chaque case, bornees a 32, et 64 jeux avec Maj) : le serveur cherche lui-meme.
 * Generique sur le menu : JEI cherche un gestionnaire par la classe exacte du menu, chaque terminal de fabrication enregistre le sien.
 * Charge par {@link PikoJeiPlugin} seulement.
 */
public class CraftingTerminalTransferHandler<C extends CraftingTerminalMenu, R extends Recipe<CraftingInput>>
        implements IRecipeTransferHandler<C, RecipeHolder<R>> {
    static final String MISSING = "jei.piko.crafting_terminal.missing";
    static final String TOO_BIG = "jei.piko.crafting_terminal.too_big";
    static final String HELD_GRID = "jei.piko.crafting_terminal.held_grid";
    static final String CRAFTABLE = "jei.piko.crafting_terminal.craftable";
    static final String WILL_PLAN = "jei.piko.crafting_terminal.will_plan";
    static final String SKIPPED = "jei.piko.crafting_terminal.skipped";
    static final String ONE_SET = "jei.piko.crafting_terminal.one_set";
    /** Les couleurs de surlignage des cases (rouge : introuvable, bleu : fabricable) et du bouton (bleu : tout se fabrique, orange : il manque). */
    static final int MISSING_SLOT = 0x66FF0000;
    static final int CRAFTABLE_SLOT = 0x660080FF;
    static final int ALL_CRAFTABLE_BUTTON = 0x804545FF;
    static final int SOME_MISSING_BUTTON = 0x80FFA500;

    private final Class<C> menuClass;
    private final MenuType<C> menuType;
    private final RecipeType<RecipeHolder<R>> recipeType;
    private final IRecipeTransferHandlerHelper helper;

    public CraftingTerminalTransferHandler(Class<C> menuClass, MenuType<C> menuType, RecipeType<RecipeHolder<R>> recipeType, IRecipeTransferHandlerHelper helper) {
        this.menuClass = menuClass;
        this.menuType = menuType;
        this.recipeType = recipeType;
        this.helper = helper;
    }

    @Override
    public Class<? extends C> getContainerClass() {
        return menuClass;
    }

    @Override
    public Optional<MenuType<C>> getMenuType() {
        return Optional.of(menuType);
    }

    @Override
    public RecipeType<RecipeHolder<R>> getRecipeType() {
        return recipeType;
    }

    /**
     * L'entree de JEI : Maj vient de JEI ({@code maxTransfer}), Ctrl du clavier ; tout le reste est dans {@link #transfer}. JEI marque cette
     * forme pour retrait mais la garde abstraite : sa forme a contexte, par defaut, l'appelle.
     */
    @SuppressWarnings("removal")
    @Nullable
    @Override
    public IRecipeTransferError transferRecipe(C menu, RecipeHolder<R> recipe, IRecipeSlotsView slots, Player player, boolean maxTransfer,
                                               boolean doTransfer) {
        return transfer(menu, slots, player, maxTransfer, doTransfer && Screen.hasControlDown(), doTransfer);
    }

    /**
     * Le « + » avec Maj ({@code max}) et Ctrl ({@code ctrl}) en parametres, pour un appel sans touche tenue.
     * {@code doTransfer == false} : JEI demande ce que dirait le « + » (rien : il est normal ; une erreur : refuse ou colore). {@code true} :
     * le joueur a clique, un paquet part, et avec Ctrl les fabricables seront planifies au retour au terminal. La verification et le clic
     * analysent pareil : le « + » ne promet pas ce que le clic ne ferait pas. JEI la redemande a chaque tick pour chaque recette visible :
     * le stock du reseau est lu sans copie.
     */
    @Nullable
    IRecipeTransferError transfer(CraftingTerminalMenu menu, IRecipeSlotsView slots, Player player, boolean max, boolean ctrl, boolean doTransfer) {
        List<IRecipeSlotView> views = slots.getSlotViews(RecipeIngredientRole.INPUT);
        if (views.size() > CraftingTerminalFillPayload.MAX_CASES) {
            return helper.createUserErrorWithTooltip(Component.translatable(TOO_BIG));
        }
        // ce que JEI propose pour chaque case ; la grille de l'objet tenu en refuse une partie, et une case dont tout est refuse ne se remplira jamais
        List<List<ItemStack>> offered = new ArrayList<>(views.size());
        for (IRecipeSlotView view : views) {
            List<ItemStack> alternatives = view.getItemStacks().toList();
            if (TerminalTransfer.blocked(alternatives, menu::gridAccepts)) {
                return helper.createUserErrorWithTooltip(Component.translatable(HELD_GRID));
            }
            offered.add(TerminalTransfer.acceptedBy(alternatives, menu::gridAccepts));
        }

        // les trois reserves, telles que le client les voit : le reseau du menu, l'inventaire sans la case verrouillee, la grille
        Map<StackKey, Long> network = menu.view().stock();
        List<ItemStack> inventory = new ArrayList<>(player.getInventory().items);
        if (menu.lockedSlot() >= 0 && menu.lockedSlot() < inventory.size()) {
            inventory.set(menu.lockedSlot(), ItemStack.EMPTY);
        }
        List<ItemStack> grid = new ArrayList<>(CraftingTerminalBlockEntity.SLOTS);
        for (int i = 0; i < CraftingTerminalBlockEntity.SLOTS; i++) {
            grid.add(menu.getSlot(CraftingTerminalMenu.GRID_FIRST + i).getItem());
        }
        // disponible : au reseau (lu sans copie), dans l'inventaire ou dans la grille (45 cases au plus)
        Set<StackKey> held = new HashSet<>();
        for (List<ItemStack> reserve : List.of(inventory, grid)) {
            reserve.stream().filter(stack -> !stack.isEmpty()).forEach(stack -> held.add(new StackKey(stack)));
        }
        Predicate<ItemStack> available = stack -> {
            StackKey key = new StackKey(stack);
            return network.getOrDefault(key, 0L) > 0 || held.contains(key);
        };
        Predicate<ItemStack> craftable = menu.view()::craftable;

        List<List<ItemStack>> cases = new ArrayList<>(views.size());
        for (List<ItemStack> alternatives : offered) {
            cases.add(TerminalTransfer.trim(alternatives, available, craftable, CraftingTerminalFillPayload.MAX_ALTERNATIVES));
        }
        Analysis analysis = TerminalTransfer.analyse(cases, network, inventory, grid, craftable, buckets(menu));
        List<Need> needs = analysis.cases();

        boolean partial = needs.contains(Need.CRAFTABLE) || needs.contains(Need.MISSING);
        if (partial && !needs.contains(Need.FOUND) && !needs.contains(Need.CRAFTABLE)) {
            // rien a poser ni a planifier : le transfert est refuse, les cases introuvables en rouge
            return helper.createUserErrorForMissingSlots(Component.translatable(MISSING), slotsWith(views, needs, Need.MISSING));
        }
        if (doTransfer) {
            PacketDistributor.sendToServer(new CraftingTerminalFillPayload(menu.containerId, cases, max ? CraftingTerminalFillPayload.MAX_SETS : 1));
            if (ctrl && !analysis.craftables().isEmpty()) {
                CraftingTerminalScreen.planOnReturn(menu.containerId, analysis.craftables());
            }
        }
        return partial ? new Partial(needs) : null;
    }

    /** Comme le remplissage du serveur : un seau vide se remplit du liquide que le client voit au reseau quand le seau plein manque. */
    private static TerminalTransfer.BucketFill buckets(CraftingTerminalMenu menu) {
        return new TerminalTransfer.BucketFill() {
            @Override
            public FluidStack fluidOf(ItemStack bucket) {
                return BucketFluids.fluidOf(bucket);
            }

            @Override
            public long amount(FluidStack fluid) {
                return menu.view().fluidEntries().stream().filter(entry -> FluidStack.isSameFluidSameComponents(entry.fluid(), fluid))
                        .mapToLong(TerminalView.FluidEntry::amount).sum();
            }
        };
    }

    private static List<IRecipeSlotView> slotsWith(List<IRecipeSlotView> views, List<Need> needs, Need need) {
        List<IRecipeSlotView> out = new ArrayList<>();
        for (int i = 0; i < views.size(); i++) {
            if (needs.get(i) == need) {
                out.add(views.get(i));
            }
        }
        return out;
    }

    /**
     * Une recette en partie trouvable : le transfert est permis ({@code COSMETIC}). Les cases introuvables sont rouges, les fabricables bleues ;
     * l'infobulle et la couleur du bouton suivent AE2. Visible du paquet ({@link #craftableCount}).
     */
    static final class Partial implements IRecipeTransferError {
        private final List<Need> needs;

        Partial(List<Need> needs) {
            this.needs = needs;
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
            for (int i = 0; i < Math.min(views.size(), needs.size()); i++) {
                if (needs.get(i) == Need.MISSING) {
                    views.get(i).drawHighlight(graphics, MISSING_SLOT);
                } else if (needs.get(i) == Need.CRAFTABLE) {
                    views.get(i).drawHighlight(graphics, CRAFTABLE_SLOT);
                }
            }
            graphics.pose().popPose();
        }

        /**
         * Le titre de JEI, puis, s'il y a des fabricables, ce que fera Ctrl (relu a chaque appel : JEI redemande l'infobulle a chaque image),
         * puis, s'il manque des objets, qu'ils seront ignores, puis, en gris, que Maj ne pose qu'un jeu (K12 : une case reste vide ; JEI
         * ajoute pourtant sa ligne « Maj + clic »). JEI marque cette forme pour retrait : la forme a constructeur d'infobulle donne les memes
         * lignes.
         */
        @SuppressWarnings("removal")
        @Override
        public List<Component> getTooltip() {
            List<Component> lines = new ArrayList<>(4);
            lines.add(Component.translatable("jei.tooltip.transfer"));
            if (needs.contains(Need.CRAFTABLE)) {
                lines.add(Component.translatable(Screen.hasControlDown() ? WILL_PLAN : CRAFTABLE).withStyle(ChatFormatting.BLUE));
            }
            if (needs.contains(Need.MISSING)) {
                lines.add(Component.translatable(SKIPPED).withStyle(ChatFormatting.RED));
            }
            lines.add(Component.translatable(ONE_SET).withStyle(ChatFormatting.GRAY));
            return lines;
        }

        @SuppressWarnings("removal")
        @Override
        public void getTooltip(ITooltipBuilder tooltip) {
            tooltip.addAll(getTooltip());
        }

        /** Bleu si tout ce qui n'est pas trouve se fabrique, orange s'il reste un objet introuvable. */
        @Override
        public int getButtonHighlightColor() {
            return needs.contains(Need.MISSING) ? SOME_MISSING_BUTTON : ALL_CRAFTABLE_BUTTON;
        }

        /** Le nombre de cases introuvables : JEI range d'abord les recettes presque faisables. */
        @Override
        public int getMissingCountHint() {
            return (int) needs.stream().filter(need -> need == Need.MISSING).count();
        }

        /** Le nombre de cases a fabriquer. */
        int craftableCount() {
            return (int) needs.stream().filter(need -> need == Need.CRAFTABLE).count();
        }
    }
}

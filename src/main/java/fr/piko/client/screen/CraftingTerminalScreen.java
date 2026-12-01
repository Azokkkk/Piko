package fr.piko.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import fr.piko.PikoClientConfig;
import fr.piko.storage.CraftingTerminalMenu;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.TerminalTransfer;
import fr.piko.storage.craft.CraftKey;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.lwjgl.glfw.GLFW;

/**
 * Terminal de fabrication : l'ecran du terminal (grille du reseau, filtre, tri, recherche) sur quatre lignes par defaut, et dessous la grille 3 x 3, la
 * fleche, la case resultat et deux boutons qui vident la grille (vers le reseau, vers l'inventaire). Un clic sur le resultat fabrique
 * (le serveur fait le reste) ; avec Espace enfonce, il demande de quoi remplir l'inventaire, par le bouton du menu au lieu du clic vanilla.
 */
public class CraftingTerminalScreen extends TerminalScreen {
    private static final int BUTTON_SIZE = 14;
    private static final int BUTTON_X = 8;
    private static final int ARROW_X = 87;
    /** Les fleches des boutons : sept colonnes, vers le haut (le reseau est au-dessus) et vers le bas (l'inventaire est dessous). */
    private static final String[] ARROW_UP = {"...#...", "..###..", ".#####.", "...#...", "...#...", "...#...", "...#..."};
    private static final String[] ARROW_DOWN = {"...#...", "...#...", "...#...", "...#...", ".#####.", "..###..", "...#..."};
    /** Ticks de jeu au-dela desquels une demande de {@link #planOnReturn} est oubliee. */
    private static final long PLAN_REQUEST_TICKS = 100;

    /** Les plans a ouvrir au retour au terminal, apres un Ctrl + « + » de JEI ; une seule demande a la fois. */
    private record PlanRequest(int containerId, List<TerminalTransfer.CraftRequest> requests, long time) {}

    @Nullable
    private static PlanRequest planRequest;

    private final CraftingTerminalMenu craftingMenu;

    /** Le menu est celui du terminal pour le type de l'ecran (voir PikoClientEvents) ; ce n'est jamais un autre que celui de fabrication. */
    public CraftingTerminalScreen(TerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.craftingMenu = (CraftingTerminalMenu) menu;
    }

    /**
     * Apres un Ctrl + « + » de JEI : le terminal de ce menu ouvrira le plan du premier objet fabricable des qu'il sera de nouveau a l'ecran
     * (JEI le rouvre apres le transfert), avec les suivants a la file (J2). Une seule demande attend ; elle est datee par l'heure du monde,
     * car le terminal ne compte pas ses ticks tant que JEI le couvre, et oubliee au-dela de {@link #PLAN_REQUEST_TICKS} ticks.
     */
    public static void planOnReturn(int containerId, List<TerminalTransfer.CraftRequest> requests) {
        Minecraft minecraft = Minecraft.getInstance();
        planRequest = requests.isEmpty() || minecraft.level == null ? null
                : new PlanRequest(containerId, List.copyOf(requests), minecraft.level.getGameTime());
    }

    /** Une demande de plans pour ce menu, de moins de {@link #PLAN_REQUEST_TICKS} ticks, ouvre le premier plan ; toute autre est oubliee. */
    @Override
    protected void containerTick() {
        super.containerTick();
        PlanRequest waiting = planRequest;
        if (waiting == null) {
            return;
        }
        planRequest = null;
        long age = minecraft.level == null ? -1 : minecraft.level.getGameTime() - waiting.time();
        // une heure qui recule (autre monde, heure remise) ne fait rien ouvrir
        if (waiting.containerId() == menu.containerId && age >= 0 && age <= PLAN_REQUEST_TICKS) {
            TerminalTransfer.CraftRequest first = waiting.requests().getFirst();
            minecraft.setScreen(new CraftPlanScreen(this, CraftKey.of(first.stack()), first.cases(),
                    waiting.requests().subList(1, waiting.requests().size())));
        }
    }

    /** Entre l'en-tete et la grille, la ligne des taches en cours du reseau (le serveur l'envoie aux menus de fabrication). */
    @Override
    protected boolean showsJobStrip() {
        return true;
    }

    /** Le terminal de fabrication a sa propre taille : sa grille de fabrication prend deja de la hauteur. */
    @Override
    protected ModConfigSpec.IntValue rowsSetting() {
        return PikoClientConfig.CRAFTING_ROWS;
    }

    @Override
    protected ModConfigSpec.IntValue columnsSetting() {
        return PikoClientConfig.CRAFTING_COLUMNS;
    }

    /** « Terminal de fabrication » ne tient pas dans l'en-tete : un nom court, pour ne pas se faire passer pour le terminal ordinaire. */
    @Override
    protected Component shortTitle() {
        return Component.translatable("gui.piko.crafting_terminal.short");
    }

    /** Espace + clic sur le resultat : « tout fabriquer », par le bouton du menu. Les autres clics partent comme d'habitude (le serveur lit le geste). */
    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, ClickType type) {
        boolean result = slot != null ? slot.index == CraftingTerminalMenu.RESULT_SLOT : slotId == CraftingTerminalMenu.RESULT_SLOT;
        // seulement un vrai clic : le double clic (PICKUP_ALL) qui suit le deuxieme appui ne relance pas le bouton
        boolean click = type == ClickType.PICKUP || type == ClickType.QUICK_MOVE;
        if (result && click && InputConstants.isKeyDown(minecraft.getWindow().getWindow(), GLFW.GLFW_KEY_SPACE)) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CraftingTerminalMenu.BUTTON_CRAFT_ALL);
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    @Override
    protected void init() {
        super.init();
        // la grille de fabrication suit le bas du terminal, decale par sa taille comme les cases
        addRenderableWidget(clearButton(CraftingTerminalMenu.GRID_Y, CraftingTerminalMenu.BUTTON_CLEAR_TO_NETWORK,
                Component.translatable("gui.piko.crafting_terminal.to_network"), ARROW_UP));
        addRenderableWidget(clearButton(CraftingTerminalMenu.GRID_Y + 18, CraftingTerminalMenu.BUTTON_CLEAR_TO_INVENTORY,
                Component.translatable("gui.piko.crafting_terminal.to_inventory"), ARROW_DOWN));
    }

    /** Un bouton carre qui envoie son identifiant au menu (le serveur le valide) ; sa fleche est dessinee, son infobulle dit ce qu'il fait. */
    private PikoButton clearButton(int y, int buttonId, Component tooltip, String[] arrow) {
        PikoButton button = new PikoButton(leftPos + bottomX() + BUTTON_X, topPos + bottomY() + y, BUTTON_SIZE, BUTTON_SIZE, tooltip,
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId)) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                PikoGui.button(g, getX(), getY(), width, height, active, isHoveredOrFocused());
                int color = active ? PikoGui.ACCENT : PikoGui.TEXT_DIM;
                for (int row = 0; row < arrow.length; row++) {
                    for (int col = 0; col < arrow[row].length(); col++) {
                        if (arrow[row].charAt(col) == '#') {
                            g.fill(getX() + 3 + col, getY() + 3 + row, getX() + 4 + col, getY() + 4 + row, color);
                        }
                    }
                }
            }
        };
        button.setTooltip(Tooltip.create(tooltip));
        return button;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        int x = leftPos + bottomX();
        int y = topPos + bottomY();
        // le fond de la grille : une plaque en retrait sous les neuf cases, puis la fleche et la case du resultat
        int left = x + CraftingTerminalMenu.GRID_X - 3;
        int top = y + CraftingTerminalMenu.GRID_Y - 2;
        g.fill(left, top, left + 3 * 18 + 5, top + 3 * 18 + 3, PikoGui.BORDER);
        g.fill(left + 1, top + 1, left + 3 * 18 + 4, top + 3 * 18 + 2, PikoGui.SLOT);
        for (int i = 0; i < 9; i++) {
            PikoGui.slot(g, x + CraftingTerminalMenu.GRID_X - 1 + (i % 3) * 18, y + CraftingTerminalMenu.GRID_Y - 1 + (i / 3) * 18, PikoGui.BORDER);
        }
        PikoGui.arrow(g, x + ARROW_X, y + CraftingTerminalMenu.RESULT_Y, craftingMenu.getSlot(CraftingTerminalMenu.RESULT_SLOT).hasItem() ? 1 : 0, 1);
        PikoGui.slot(g, x + CraftingTerminalMenu.RESULT_X - 1, y + CraftingTerminalMenu.RESULT_Y - 1, PikoGui.VIOLET);
    }

    /** La case resultat dit comment la prendre, une ligne par geste (une seule phrase serait plus large que l'ecran). */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot != null && hoveredSlot.index == CraftingTerminalMenu.RESULT_SLOT) {
            lines = new ArrayList<>(lines);
            for (String gesture : Component.translatable("gui.piko.crafting_terminal.result").getString().split(" · ")) {
                lines.add(Component.literal(gesture).withColor(PikoGui.TEXT_DIM));
            }
        }
        return lines;
    }
}

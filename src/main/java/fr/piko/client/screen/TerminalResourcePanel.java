package fr.piko.client.screen;

import fr.piko.energy.EnergyHelper;
import fr.piko.storage.ExperienceMath;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.TerminalView;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * Le panneau a gauche du terminal : l'experience des disques d'experience, avec ses quatre boutons, et l'energie des disques d'energie. Chaque
 * partie ne se montre que si le reseau a de ces disques ; les boutons passent par le clic de bouton de Minecraft ({@link TerminalMenu#clickMenuButton}).
 */
final class TerminalResourcePanel {
    static final int WIDTH = 84;
    private static final int GAP = 2;
    private static final int XP_HEIGHT = 104;
    private static final int ENERGY_HEIGHT = 46;
    private static final int BUTTONS_Y = 46;
    private static final int BUTTON_STEP = 14;
    private static final int XP_COLOR = 0xFF7FFF3B;
    private static final int ENERGY_COLOR = 0xFFFFD43B;
    private static final int[] BUTTON_IDS = {TerminalMenu.XP_TAKE_LEVEL, TerminalMenu.XP_TAKE_TEN, TerminalMenu.XP_TAKE_ALL, TerminalMenu.XP_DEPOSIT};
    private static final String[] BUTTON_KEYS = {"take_level", "take_ten", "take_all", "deposit"};

    private final TerminalMenu menu;
    private final List<PikoButton> buttons = new ArrayList<>();
    private int x;
    private int y;

    TerminalResourcePanel(TerminalMenu menu) {
        this.menu = menu;
    }

    /** Place le panneau contre le terminal (dans l'ecran s'il manque de place) ; renvoie les boutons, a ajouter aux widgets de l'ecran. */
    List<PikoButton> init(int leftPos, int topPos) {
        x = Math.max(GAP, leftPos - WIDTH - GAP);
        y = topPos;
        buttons.clear();
        for (int i = 0; i < BUTTON_IDS.length; i++) {
            int id = BUTTON_IDS[i];
            String key = "gui.piko.terminal.xp." + BUTTON_KEYS[i];
            PikoButton button = new PikoButton(x + 4, y + BUTTONS_Y + i * BUTTON_STEP, WIDTH - 8, 12, Component.translatable(key), b -> click(id));
            button.setTooltip(Tooltip.create(Component.translatable(key + ".tooltip")));
            buttons.add(button);
        }
        update();
        return buttons;
    }

    private void click(int id) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private boolean showsExperience() {
        return menu.view().experienceCapacity() > 0;
    }

    private boolean showsEnergy() {
        return menu.view().energyCapacity() > 0;
    }

    private int energyY() {
        return showsExperience() ? y + XP_HEIGHT + 4 : y;
    }

    /** A chaque tick : les boutons suivent les disques et le joueur (rien a prendre, rien a deposer, reseau hors ligne : eteints). */
    void update() {
        TerminalView view = menu.view();
        Player player = Minecraft.getInstance().player;
        boolean playerHasExperience = player != null && (player.experienceLevel > 0 || player.experienceProgress > 0);
        for (int i = 0; i < buttons.size(); i++) {
            PikoButton button = buttons.get(i);
            button.visible = showsExperience();
            boolean deposit = BUTTON_IDS[i] == TerminalMenu.XP_DEPOSIT;
            button.active = view.online() && (deposit ? playerHasExperience && view.experience() < view.experienceCapacity() : view.experience() > 0);
        }
    }

    /** Le fond, les textes et les jauges ; les boutons sont des widgets de l'ecran. */
    void render(GuiGraphics g, Font font) {
        TerminalView view = menu.view();
        if (showsExperience()) {
            section(g, font, y, XP_HEIGHT, Component.translatable("gui.piko.terminal.xp"));
            centered(g, font, Component.translatable("gui.piko.terminal.xp.level", PikoGui.grouped(ExperienceMath.levelFor(view.experience()))), y + 20, XP_COLOR);
            Component points = Component.translatable("gui.piko.terminal.xp.points", PikoGui.grouped(view.experience()));
            if (font.width(points) > WIDTH - 14) { // une marge sous le cadre : au-dela, le nombre s'abrege (la bulle dit les points exacts)
                points = Component.translatable("gui.piko.terminal.xp.points", PikoGui.shortCount(view.experience()));
            }
            centered(g, font, points, y + 30, PikoGui.TEXT_DIM);
            bar(g, y + 40, view.experience(), view.experienceCapacity(), XP_COLOR);
        }
        if (showsEnergy()) {
            int top = energyY();
            section(g, font, top, ENERGY_HEIGHT, Component.translatable("gui.piko.terminal.energy"));
            centered(g, font, Component.literal(EnergyHelper.format(view.energy())), top + 20, ENERGY_COLOR);
            centered(g, font, Component.literal("/ " + EnergyHelper.format(view.energyCapacity())), top + 30, PikoGui.TEXT_DIM);
            bar(g, top + 40, view.energy(), view.energyCapacity(), ENERGY_COLOR);
        }
    }

    private void section(GuiGraphics g, Font font, int top, int height, Component title) {
        PikoGui.panel(g, x, top, WIDTH, height);
        centered(g, font, title, top + 6, PikoGui.TEXT);
    }

    private void centered(GuiGraphics g, Font font, Component text, int top, int color) {
        g.drawString(font, text, x + (WIDTH - font.width(text)) / 2, top, color, false);
    }

    private void bar(GuiGraphics g, int top, long value, long max, int color) {
        g.fill(x + 4, top, x + WIDTH - 4, top + 2, PikoGui.SLOT);
        int filled = max <= 0 ? 0 : (int) Math.round((WIDTH - 8) * Math.min(1.0, (double) value / max));
        if (filled > 0) {
            g.fill(x + 4, top, x + 4 + filled, top + 2, color);
        }
    }

    /** L'infobulle des comptes exacts, quand la souris est sur les chiffres ou la jauge d'une partie ; sinon {@code null}. */
    @Nullable
    List<Component> tooltip(int mouseX, int mouseY) {
        TerminalView view = menu.view();
        if (showsExperience() && inside(mouseX, mouseY, y + 18, 26)) {
            return List.of(Component.translatable("gui.piko.terminal.xp.exact", PikoGui.grouped(view.experience()),
                    PikoGui.grouped(view.experienceCapacity())));
        }
        if (showsEnergy() && inside(mouseX, mouseY, energyY() + 18, 26)) {
            return List.of(Component.translatable("gui.piko.terminal.energy.exact", PikoGui.grouped(view.energy()),
                    PikoGui.grouped(view.energyCapacity())));
        }
        return null;
    }

    private boolean inside(int mouseX, int mouseY, int top, int height) {
        return mouseX >= x && mouseX < x + WIDTH && mouseY >= top && mouseY < top + height;
    }

    /** Les zones du panneau a l'ecran : un clic n'y lache pas l'objet tenu, et JEI n'y pose pas ses marque-pages. */
    List<Rect2i> areas() {
        List<Rect2i> areas = new ArrayList<>();
        if (showsExperience()) {
            areas.add(new Rect2i(x, y, WIDTH, XP_HEIGHT));
        }
        if (showsEnergy()) {
            areas.add(new Rect2i(x, energyY(), WIDTH, ENERGY_HEIGHT));
        }
        return areas;
    }

    boolean contains(double mouseX, double mouseY) {
        for (Rect2i area : areas()) {
            if (area.contains((int) mouseX, (int) mouseY)) {
                return true;
            }
        }
        return false;
    }
}

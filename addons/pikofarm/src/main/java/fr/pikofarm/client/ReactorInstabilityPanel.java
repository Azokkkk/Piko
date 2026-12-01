package fr.pikofarm.client;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.piko.api.client.ReactorScreenExtension;
import fr.piko.api.client.ReactorScreenView;
import fr.piko.api.reactor.ReactorFuel;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.reactor.FarmReactor;
import fr.pikofarm.reactor.ReactorStability;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * Le panneau d'instabilite de l'ecran du reacteur, dans le panneau lateral de Piko : il ne se montre qu'avec une cellule de Pikoium
 * (chargee ou qui brule). Une jauge de stabilite, verte, orange sous 30, rouge sous 10, qui clignote alors ; la puissance, et deux boutons
 * - et + qui la changent de 25 (le serveur les recoit par ReactorButtonEvent). La jauge glisse vers sa valeur au lieu de sauter.
 */
public final class ReactorInstabilityPanel implements ReactorScreenExtension {
    public static final ResourceLocation ID = PikoFarm.id("instability");
    static final int WIDTH = 100, HEIGHT = 58;
    private static final int GAUGE_Y = 22, GAUGE_H = 8;
    private static final int BUTTON_Y = 44, BUTTON_W = 14, BUTTON_H = 12;
    private static final int MINUS_X = 0, PLUS_X = WIDTH - BUTTON_W;
    private static final int GREEN = 0xFF5FD068, ORANGE = 0xFFFFA43A, RED = PikoGui.RED;
    /** La jauge rattrape sa valeur en un peu plus de 0,2 s. */
    private static final float GLIDE_MS = 120f;

    private float shown = -1;
    private long lastFrame;

    @Override
    public boolean visible(ReactorScreenView view) {
        Holder<ReactorFuel> burning = view.burningFuel();
        return burning != null && burning.is(FarmReactor.PIKOIUM_CELL.getKey()) || view.loadedFuel().is(FarmItems.PIKOIUM_CELL.get());
    }

    @Override
    public int width() {
        return WIDTH;
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    /** La stabilite (0 a 100), lue x10 dans le menu. */
    private static float stability(ReactorScreenView view) {
        return Math.max(0, Math.min(100, view.value(FarmGuiValues.REACTOR_STABILITY) / 10f));
    }

    /** La puissance (25 a 100), ou 0 tant que le reacteur ne l'a pas encore envoyee (pas forme). */
    private static int power(ReactorScreenView view) {
        return view.value(FarmGuiValues.REACTOR_POWER);
    }

    /** La couleur de la jauge pour cette stabilite. */
    static int color(float stability) {
        return stability < ReactorStability.EMERGENCY ? RED : stability < ReactorStability.WARNING ? ORANGE : GREEN;
    }

    @Override
    public void render(GuiGraphics g, ReactorScreenView view, int x, int y, int mouseX, int mouseY, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        float target = stability(view);
        long now = Util.getMillis();
        if (shown < 0) {
            shown = target;
        } else {
            shown += (target - shown) * Math.min(1f, (now - lastFrame) / GLIDE_MS);
        }
        lastFrame = now;
        int power = power(view);
        boolean known = power > 0;
        g.drawString(font, Component.translatable("gui.pikofarm.reactor.instability"), x, y, PikoGui.ACCENT, false);
        Component stabilityText = known ? Component.translatable("gui.pikofarm.reactor.stability", Math.round(target))
                : Component.translatable("gui.pikofarm.reactor.stability_unknown");
        g.drawString(font, stabilityText, x, y + 12, PikoGui.TEXT_DIM, false);
        // la jauge : le fond, la part remplie a sa couleur ; sous 10, elle clignote
        PikoGui.field(g, x, y + GAUGE_Y, WIDTH, GAUGE_H);
        int color = color(target);
        if (color == RED && mc.level != null) {
            float pulse = PikoAnimations.pulse(mc.level.getGameTime(), partialTick, 16);
            color = PikoAnimations.lerpColor(color, 0xFF5A1E1E, pulse);
        }
        int filled = Math.round((WIDTH - 2) * (known ? shown : 0) / 100f);
        if (filled > 0) {
            g.fill(x + 1, y + GAUGE_Y + 1, x + 1 + filled, y + GAUGE_Y + GAUGE_H - 1, color);
            // un reflet clair en haut de la part remplie
            g.fill(x + 1, y + GAUGE_Y + 1, x + 1 + filled, y + GAUGE_Y + 2, PikoAnimations.lerpColor(color, 0xFFFFFFFF, 0.35f));
        }
        // les seuils : 10 et 30, deux traits sombres
        for (double mark : new double[] {ReactorStability.EMERGENCY, ReactorStability.WARNING}) {
            int mx = x + 1 + (int) Math.round((WIDTH - 2) * mark / 100);
            g.fill(mx, y + GAUGE_Y + 1, mx + 1, y + GAUGE_Y + GAUGE_H - 1, 0x80000000);
        }
        g.drawString(font, Component.translatable("gui.pikofarm.reactor.power"), x, y + 34, PikoGui.TEXT_DIM, false);
        int rx = mouseX - x, ry = mouseY - y;
        button(g, font, x + MINUS_X, y + BUTTON_Y, "-", known && power > 25, inside(rx, ry, MINUS_X));
        button(g, font, x + PLUS_X, y + BUTTON_Y, "+", known && power < 100, inside(rx, ry, PLUS_X));
        String value = known ? power + " %" : "-";
        g.drawString(font, value, x + (WIDTH - font.width(value)) / 2, y + BUTTON_Y + 2, PikoGui.TEXT, false);
    }

    private static void button(GuiGraphics g, Font font, int x, int y, String label, boolean active, boolean hovered) {
        PikoGui.button(g, x, y, BUTTON_W, BUTTON_H, active, hovered && active);
        g.drawString(font, label, x + (BUTTON_W - font.width(label)) / 2 + 1, y + 2, active ? PikoGui.TEXT : PikoGui.TEXT_DIM, false);
    }

    private static boolean inside(double x, double y, int buttonX) {
        return x >= buttonX && x < buttonX + BUTTON_W && y >= BUTTON_Y && y < BUTTON_Y + BUTTON_H;
    }

    @Override
    public boolean mouseClicked(ReactorScreenView view, double mouseX, double mouseY, int button) {
        int power = power(view);
        int id = inside(mouseX, mouseY, MINUS_X) && power > 25 ? FarmReactor.POWER_DOWN
                : inside(mouseX, mouseY, PLUS_X) && power > 0 && power < 100 ? FarmReactor.POWER_UP : 0;
        if (button != 0 || id == 0) {
            return false;
        }
        view.sendButton(id);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        return true;
    }

    @Override
    public List<Component> tooltip(ReactorScreenView view, int mouseX, int mouseY) {
        if (mouseY >= GAUGE_Y && mouseY < GAUGE_Y + GAUGE_H && mouseX >= 0 && mouseX < WIDTH) {
            return List.of(Component.translatable("gui.pikofarm.reactor.stability.tip.warning"),
                    Component.translatable("gui.pikofarm.reactor.stability.tip.emergency"),
                    Component.translatable("gui.pikofarm.reactor.stability.tip.stabilizers"));
        }
        if (inside(mouseX, mouseY, MINUS_X)) {
            return List.of(Component.translatable("gui.pikofarm.reactor.power.down"));
        }
        if (inside(mouseX, mouseY, PLUS_X)) {
            return List.of(Component.translatable("gui.pikofarm.reactor.power.up"));
        }
        return List.of();
    }
}

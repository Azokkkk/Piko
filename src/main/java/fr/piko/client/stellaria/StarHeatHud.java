package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.client.screen.PikoGui;
import fr.piko.network.StarHeatPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/** La jauge de chaleur face a l'Etoile mourante : une barre au-dessus de celle d'XP, a gauche, avec un petit soleil. Cachee hors combat. */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class StarHeatHud {
    private static final int WIDTH = 60;
    private static final int BAR_HEIGHT = 5;
    /** Le panneau : 4 de marge au-dessus et au-dessous de la barre, plus 1 d'ecart avec ce qui est dessous. */
    private static final int PANEL_HEIGHT = BAR_HEIGHT + 8;
    private static final int PANEL_WIDTH = WIDTH + 18;
    private static final int ORANGE = 0xFFFF9A2E;
    private static final int RED = 0xFFFF3B30;
    private static final float RED_FROM = 80f;

    private static float heat;
    private static boolean active;

    private StarHeatHud() {}

    /** Garde ce que le serveur envoie. */
    public static void set(StarHeatPayload payload) {
        heat = payload.heat();
        active = payload.active();
    }

    /** A la deconnexion, la jauge ne reste pas affichee. */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        heat = 0f;
        active = false;
    }

    /**
     * Rendue juste apres l'armure vanilla : {@code leftHeight} est la hauteur, depuis le bas de l'ecran, de la pile de gauche (coeurs puis
     * armure). La jauge se pose au-dessus, a gauche comme les coeurs, puis releve {@code leftHeight} de sa hauteur.
     */
    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        var gui = mc.gui;
        int x = g.guiWidth() / 2 - 91;
        int top = g.guiHeight() - gui.leftHeight - PANEL_HEIGHT - 1;
        gui.leftHeight += PANEL_HEIGHT + 1;
        int y = top + 4;
        PikoGui.panel(g, x, top, PANEL_WIDTH, PANEL_HEIGHT, 0.75f);
        x += 14;
        sun(g, x - 10, y - 1, heat >= RED_FROM ? RED : ORANGE);
        g.fill(x, y, x + WIDTH, y + BAR_HEIGHT, PikoGui.SLOT);
        g.fill(x, y, x + (int) (WIDTH * Math.clamp(heat, 0f, 100f) / 100f), y + BAR_HEIGHT, heat >= RED_FROM ? RED : ORANGE);
    }

    /** Un soleil de 7 pixels : un carre de 3 et quatre rayons. */
    private static void sun(GuiGraphics g, int x, int y, int color) {
        g.fill(x + 2, y + 2, x + 5, y + 5, color);
        g.fill(x + 3, y, x + 4, y + 1, color);
        g.fill(x + 3, y + 6, x + 4, y + 7, color);
        g.fill(x, y + 3, x + 1, y + 4, color);
        g.fill(x + 6, y + 3, x + 7, y + 4, color);
    }
}

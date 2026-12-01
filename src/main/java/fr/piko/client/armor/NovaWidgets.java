package fr.piko.client.armor;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import fr.piko.api.nova.NovaModule;
import fr.piko.armor.NovaModules;
import fr.piko.client.screen.PikoGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Elements d'interface communs au menu des modules (touche M) et a la Station de Modification. */
public final class NovaWidgets {
    public static final int CARD_H = 20;
    private static final int CARD_BG = 0xFF2F343C;
    private static final int CARD_HOVER = 0xFF444B56;
    private static final int SWITCH_ON = 0xFF1F7F88;
    private static final int KNOB_OFF = 0xFF7A828E;

    private NovaWidgets() {}

    /** Identifiant d'un module du registre. */
    public static ResourceLocation id(Holder<NovaModule> module) {
        return module.unwrapKey().orElseThrow().location();
    }

    /** Nom affiche d'un module (cle de texte {@code module.<espace>.<chemin>}). */
    public static Component name(Holder<NovaModule> module) {
        return Component.translatable(NovaModule.translationKey(id(module)));
    }

    /**
     * Fiche d'un module : icone, nom, cout, pastilles de niveau ; a droite un interrupteur
     * ({@code rightGap} pixels reserves, 0 pour en dessiner un, sinon place laissee a un bouton).
     */
    public static void moduleCard(GuiGraphics g, Font font, int x, int y, int w, Holder<NovaModule> module, NovaModules modules,
                                  boolean hovered, int rightGap) {
        ResourceLocation id = id(module);
        NovaModule type = module.value();
        boolean on = modules.enabled(id);
        int level = modules.level(id);
        g.fill(x, y, x + w, y + CARD_H, hovered ? CARD_HOVER : CARD_BG);
        g.renderOutline(x, y, w, CARD_H, on ? PikoGui.ACCENT : PikoGui.BORDER);
        g.fill(x + 1, y + 1, x + 3, y + CARD_H - 1, type.color());
        g.renderItem(new ItemStack(type.item().get()), x + 4, y + 2);

        int right = x + w - (rightGap > 0 ? rightGap : 24);
        int pipsWidth = type.maxLevel() > 1 ? type.maxLevel() * 4 + 2 : 0;
        int textX = x + 22;
        scaledText(g, font, name(module), textX, y + 3, right - pipsWidth - textX, on ? PikoGui.TEXT : PikoGui.TEXT_DIM, 1f);
        int cost = type.displayCost(level);
        Component costText = cost > 0 ? Component.translatable("gui.piko.modules.cost", cost) : Component.translatable("gui.piko.modules.passive");
        scaledText(g, font, costText, textX, y + 12, right - textX, PikoGui.TEXT_DIM, 0.7f);

        for (int i = 0; i < type.maxLevel() && type.maxLevel() > 1; i++) {
            int px = right - pipsWidth + i * 4;
            g.fill(px, y + 4, px + 3, y + 7, i < level ? PikoGui.ACCENT : PikoGui.SLOT);
        }
        if (rightGap == 0) {
            int sx = x + w - 21;
            int sy = y + 6;
            g.fill(sx, sy, sx + 16, sy + 8, on ? SWITCH_ON : PikoGui.SLOT);
            g.renderOutline(sx, sy, 16, 8, on ? PikoGui.ACCENT : PikoGui.BORDER);
            int knob = on ? sx + 9 : sx + 1;
            g.fill(knob, sy + 1, knob + 6, sy + 7, on ? 0xFFF0FFFF : KNOB_OFF);
        }
    }

    /** Onglet carre avec la piece en 3D ; assombri si la piece n'est pas portee. */
    public static void pieceTab(GuiGraphics g, int x, int y, int size, ItemStack stack, boolean selected, boolean present, boolean hovered) {
        g.fill(x, y, x + size, y + size, hovered ? CARD_HOVER : CARD_BG);
        g.renderOutline(x, y, size, size, selected ? PikoGui.ACCENT : PikoGui.BORDER);
        float scale = (size - 6) / 16f;
        g.pose().pushPose();
        g.pose().translate(x + 3, y + 3, 0);
        g.pose().scale(scale, scale, scale);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
        if (!present) {
            g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xB016191D);
        }
    }

    /** Objet en 3D qui tourne sur lui-meme (centre en (x, y), {@code size} pixels), pour les apercus. */
    public static void spinningItem(GuiGraphics g, ItemStack stack, float x, float y, float size, float angle) {
        Minecraft mc = Minecraft.getInstance();
        g.pose().pushPose();
        g.pose().translate(x, y, 150);
        g.pose().scale(size, -size, size);
        g.pose().mulPose(Axis.XP.rotationDegrees(12));
        g.pose().mulPose(Axis.YP.rotationDegrees(angle));
        Lighting.setupFor3DItems();
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                g.pose(), g.bufferSource(), mc.level, 0);
        g.flush();
        g.pose().popPose();
    }

    /** Ligne compacte (14 px) d'un module : couleur, icone, nom et niveau. */
    public static void moduleRow(GuiGraphics g, Font font, int x, int y, int w, Holder<NovaModule> module, NovaModules modules) {
        ResourceLocation id = id(module);
        NovaModule type = module.value();
        boolean on = modules.enabled(id);
        g.fill(x, y + 1, x + 2, y + 13, type.color());
        g.pose().pushPose();
        g.pose().translate(x + 3, y + 1, 0);
        g.pose().scale(0.75f, 0.75f, 0.75f);
        g.renderItem(new ItemStack(type.item().get()), 0, 0);
        g.pose().popPose();
        Component name = name(module);
        if (type.maxLevel() > 1) {
            name = Component.empty().append(name).append(" " + modules.level(id) + "/" + type.maxLevel());
        }
        scaledText(g, font, name, x + 17, y + 3, w - 17, on ? PikoGui.TEXT : PikoGui.TEXT_DIM, 1f);
    }

    /** Socle lumineux elliptique sous un objet ou un mannequin. */
    public static void pedestal(GuiGraphics g, int centerX, int centerY, int radius) {
        for (int dy = -3; dy <= 3; dy++) {
            int half = (int) (radius * Math.sqrt(1 - (dy / 3.6) * (dy / 3.6)));
            int alpha = dy == 0 ? 0x90 : 0x60 - Math.abs(dy) * 0x12;
            g.fill(centerX - half, centerY + dy, centerX + half, centerY + dy + 1, alpha << 24 | (PikoGui.ACCENT & 0xFFFFFF));
        }
        g.fill(centerX - radius / 2, centerY, centerX + radius / 2, centerY + 1, 0xA0D8FFFF);
    }

    /**
     * Texte reduit pour tenir dans {@code maxWidth} (et a l'echelle {@code baseScale} au plus), a une echelle nette : {@code baseScale} est
     * calee au plus proche sur la grille de pixels de l'ecran ({@link PikoGui#snapScale}), la reduction au cran inferieur
     * ({@link PikoGui#fitScale}). Un texte qui ne tient pas meme au plus petit cran (toujours a l'echelle d'interface 1) est coupe d'un « … ».
     */
    public static void scaledText(GuiGraphics g, Font font, Component text, int x, int y, int maxWidth, int color, float baseScale) {
        double guiScale = PikoGui.guiScale();
        float base = PikoGui.snapScale(baseScale, guiScale);
        float scale = Math.min(base, PikoGui.fitScale(maxWidth / (float) Math.max(1, font.width(text)), guiScale));
        FormattedCharSequence shown = Language.getInstance().getVisualOrder(PikoGui.ellipsize(font, text, (int) (maxWidth / scale + 1e-3f)));
        g.pose().pushPose();
        // un texte reduit garde le meme milieu vertical que s'il ne l'etait pas, sur un pixel de l'ecran
        g.pose().translate(x, PikoGui.snapToPixel(y + (1 - scale / base) * 4 * base, guiScale), 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, shown, 0, 0, color, false);
        g.pose().popPose();
    }
}

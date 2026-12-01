package fr.piko.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Bouton au style galactique Piko. */
public class PikoButton extends Button {
    private int accent = PikoGui.ACCENT;

    public PikoButton(int x, int y, int width, int height, Component message, OnPress onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
    }

    public PikoButton accent(int color) {
        this.accent = color;
        return this;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        PikoGui.button(g, getX(), getY(), width, height, active, isHoveredOrFocused());
        var font = Minecraft.getInstance().font;
        int color = active ? accent : PikoGui.TEXT_DIM;
        // Texte trop long : on le reduit pour qu'il tienne dans le bouton, a une echelle nette (PikoGui.fitScale) ; s'il ne tient pas meme au
        // plus petit cran (toujours a l'echelle d'interface 1), il est coupe d'un « … »
        double guiScale = PikoGui.guiScale();
        int room = width - 6;
        float scale = Math.min(1f, PikoGui.fitScale(room / (float) Math.max(1, font.width(getMessage())), guiScale));
        FormattedCharSequence text = Language.getInstance().getVisualOrder(PikoGui.ellipsize(font, getMessage(), (int) (room / scale + 1e-3f)));
        g.pose().pushPose();
        g.pose().translate(PikoGui.snapToPixel(getX() + width / 2f, guiScale), PikoGui.snapToPixel(getY() + (height - 8 * scale) / 2f, guiScale), 0);
        g.pose().scale(scale, scale, 1f);
        g.drawCenteredString(font, text, 0, 0, color);
        g.pose().popPose();
    }
}

package fr.piko.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * Case a cocher au style Piko : un carre sombre, une coche cyan quand elle est cochee, le texte a droite. Elle ne garde pas son etat :
 * l'ecran la recoche a chaque image d'apres le serveur, le clic ne fait que demander le changement.
 */
public class PikoCheckBox extends AbstractButton {
    private static final int BOX = 10;
    private final Runnable onToggle;
    private boolean checked;

    public PikoCheckBox(int x, int y, int width, int height, Component message, Runnable onToggle) {
        super(x, y, width, height, message);
        this.onToggle = onToggle;
    }

    public void setChecked(boolean checked) {
        this.checked = checked;
    }

    @Override
    public void onPress() {
        onToggle.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        var font = Minecraft.getInstance().font;
        int x = getX();
        int y = getY() + (height - BOX) / 2;
        int frame = isHoveredOrFocused() ? PikoGui.ACCENT : PikoGui.BORDER;
        g.fill(x, y, x + BOX, y + BOX, frame);
        g.fill(x + 1, y + 1, x + BOX - 1, y + BOX - 1, PikoGui.SLOT);
        if (checked) {
            // la coche : deux traits de pixels, 2 de haut
            int[][] pixels = {{1, 4}, {2, 5}, {3, 6}, {4, 5}, {5, 4}, {6, 3}, {7, 2}};
            for (int[] pixel : pixels) {
                g.fill(x + pixel[0], y + pixel[1] - 1, x + pixel[0] + 1, y + pixel[1] + 1, PikoGui.ACCENT);
            }
        }
        g.drawString(font, getMessage(), x + BOX + 4, getY() + (height - 8) / 2, PikoGui.TEXT, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}

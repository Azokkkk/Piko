package fr.piko.client.screen;

import fr.piko.energy.FaceMode;
import fr.piko.energy.RelativeSide;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/**
 * Une face du patron de la batterie : la couleur et l'abreviation de son mode. Clic gauche : mode suivant ; clic droit : precedent, comme la
 * configuration des faces de Mekanism. {@code onPress} recoit le bouton de la souris (0 ou 1).
 */
public class FaceButton extends AbstractWidget {
    public static final int SIZE = 16;

    private final RelativeSide side;
    private final Supplier<FaceMode> mode;
    private final IntConsumer onPress;

    public FaceButton(int x, int y, RelativeSide side, Supplier<FaceMode> mode, IntConsumer onPress) {
        super(x, y, SIZE, SIZE, faceName(side));
        this.side = side;
        this.mode = mode;
        this.onPress = onPress;
    }

    public static Component faceName(RelativeSide side) {
        return Component.translatable("gui.piko.face.side." + side.getSerializedName());
    }

    public RelativeSide side() {
        return side;
    }

    public FaceMode mode() {
        return mode.get();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!active || !visible || (button != 0 && button != 1) || !isMouseOver(mouseX, mouseY)) {
            return false;
        }
        playDownSound(Minecraft.getInstance().getSoundManager());
        onPress.accept(button);
        return true;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        FaceMode current = mode.get();
        int border = isHoveredOrFocused() ? PikoGui.TEXT : side == RelativeSide.FRONT ? PikoGui.ACCENT : PikoGui.BORDER;
        g.fill(getX(), getY(), getX() + width, getY() + height, border);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, PikoGui.SLOT);
        // la couleur du mode, un peu sombre au centre pour que l'abreviation reste lisible
        g.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + height - 2, current.color());
        g.fill(getX() + 3, getY() + 3, getX() + width - 3, getY() + height - 3, (current.color() & 0xFEFEFE) >> 1 | 0xFF000000);
        var font = Minecraft.getInstance().font;
        Component label = Component.translatable(current.translationKey() + ".short");
        g.drawCenteredString(font, label, getX() + width / 2, getY() + (height - 8) / 2, 0xFFFFFFFF);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, Component.translatable("gui.piko.face.tooltip", getMessage(),
                Component.translatable(mode.get().translationKey())));
    }
}

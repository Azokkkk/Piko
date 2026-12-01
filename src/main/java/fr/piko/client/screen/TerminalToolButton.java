package fr.piko.client.screen;

import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Un bouton de reglage du terminal, comme les {@code SettingToggleButton} d'AE2 : clic gauche, la valeur suivante ; clic droit, la
 * precedente ; la molette avance ou recule sans boucler. Son symbole est au centre, et un petit nombre (les lignes, les colonnes) peut
 * s'afficher a son coin bas droit, comme la quantite d'une case.
 */
class TerminalToolButton extends PikoButton {
    /** Ce que fait un clic ou un cran de molette : {@code backwards} recule, {@code wrap} est faux pour la molette. */
    interface Step {
        void step(boolean backwards, boolean wrap);
    }

    private static final int ICON = 16;
    /** L'echelle voulue du nombre du coin, celle de la quantite d'une case ; calee sur la grille de pixels au dessin. */
    private static final float CORNER_SCALE = 0.6f;

    private final Step step;
    private final Supplier<String> symbol;
    @Nullable
    private final Supplier<String> corner;
    private final Supplier<Tooltip> tooltip;
    /** L'icone 16 x 16 qui remplace le symbole (les boutons de tri) ; le symbole reste le nom lu par la narration. */
    @Nullable
    private Supplier<ResourceLocation> icon;
    private boolean backwards;

    TerminalToolButton(int x, int y, int width, int height, Supplier<String> symbol, @Nullable Supplier<String> corner,
                       Supplier<Tooltip> tooltip, Step step) {
        super(x, y, width, height, Component.literal(symbol.get()), b -> {});
        this.step = step;
        this.symbol = symbol;
        this.corner = corner;
        this.tooltip = tooltip;
        refresh();
    }

    /** Dessine cette icone (textures/gui/terminal/) a la place du symbole ; elle suit la valeur comme lui. */
    TerminalToolButton icon(Supplier<ResourceLocation> icon) {
        this.icon = icon;
        return this;
    }

    /** Le symbole et l'infobulle suivent la valeur, apres chaque changement. */
    void refresh() {
        setMessage(Component.literal(symbol.get()));
        setTooltip(tooltip.get());
    }

    @Override
    protected boolean isValidClickButton(int button) {
        return button == 0 || button == 1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        backwards = button == 1;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void onPress() {
        step.step(backwards, true);
        refresh();
    }

    /** Un cran vers le haut avance, vers le bas recule ; l'ecran l'envoie quand la souris est sur le bouton. */
    void scroll(double amount) {
        if (amount != 0) {
            step.step(amount < 0, false);
            refresh();
        }
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (icon != null) {
            PikoGui.button(g, getX(), getY(), width, height, active, isHoveredOrFocused());
            g.blit(icon.get(), getX() + (width - ICON) / 2, getY() + (height - ICON) / 2, 0, 0, ICON, ICON, ICON, ICON);
            return;
        }
        String text = corner == null ? null : corner.get();
        if (text == null || text.isEmpty()) {
            super.renderWidget(g, mouseX, mouseY, partialTick);
            return;
        }
        // avec un nombre au coin, le symbole monte et passe a gauche pour lui laisser la place
        var font = Minecraft.getInstance().font;
        PikoGui.button(g, getX(), getY(), width, height, active, isHoveredOrFocused());
        g.drawString(font, getMessage(), getX() + 3, getY() + 2, active ? PikoGui.ACCENT : PikoGui.TEXT_DIM, false);
        // l'echelle nette la plus proche de 0,6 (voir PikoGui.snapScale) ; le bas des chiffres reste a un pixel du bord, quelle que soit l'echelle
        float scale = PikoGui.snapScale(CORNER_SCALE, PikoGui.guiScale());
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, text, (int) ((getX() + width - 1) / scale) - font.width(text), (int) ((getY() + height - 1 - 7 * scale) / scale), PikoGui.TEXT, true);
        g.pose().popPose();
    }
}

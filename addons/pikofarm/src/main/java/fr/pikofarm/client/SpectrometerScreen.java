package fr.pikofarm.client;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.machine.MachineTier;
import fr.pikofarm.logic.AnalysisMath;
import fr.piko.api.client.PikoGui;
import fr.pikofarm.machine.spectrometer.SpectrometerBlockEntity;
import fr.pikofarm.machine.spectrometer.SpectrometerMenu;
import fr.pikofarm.logic.TextFit;
import fr.pikofarm.registry.FarmGuiValues;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Le spectrometre : l'echantillon en hologramme qui tourne, un faisceau qui le balaie, et la fiche de l'analyse ecrite ligne a ligne a
 * mesure que le cycle avance (« Matiere detectee », la matiere, « ADN compatible »). Un refus s'affiche en rouge, plie au cadre, et son
 * detail dans l'infobulle du cadre.
 */
public class SpectrometerScreen extends FarmScreen<SpectrometerMenu> {
    /** Le palier du spectrometre ne fait pas de lot : il monte la plage de qualite de l'ADN. */
    @Override
    protected Component tierDetail(MachineTier tier) {
        int[] range = AnalysisMath.range(tier);
        return Component.translatable("gui.pikofarm.tier.quality", tier.displayName(), range[0], range[1]);
    }

    private static final int X = 52, Y = 16, W = 74, H = 52;
    /** Le haut de la zone de texte du cadre, sous l'hologramme de l'echantillon. */
    private static final int TEXT_TOP = 31;
    private final Component detected = Component.translatable("gui.pikofarm.analysis.detected");
    private final Component compatible = Component.translatable("gui.pikofarm.analysis.compatible");

    public SpectrometerScreen(SpectrometerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos + X, y = topPos + Y;
        PikoGui.field(g, x, y, W, H);
        ItemStack sample = menu.getSlot(0).getItem();
        int state = menu.value(FarmGuiValues.ANALYSIS_STATE);
        float done = progressFraction(partialTick);
        long time = gameTime();
        if (!sample.isEmpty()) {
            // l'hologramme tourne sur lui-meme : un objet plat de l'interface n'a pas d'envers, on le resserre au lieu de le pivoter
            float turn = still() ? 1 : Math.abs((float) Math.cos((time + partialTick) * 0.07f));
            float bob = still() ? 0 : (float) Math.sin((time + partialTick) * 0.1f);
            g.pose().pushPose();
            g.pose().translate(x + W / 2f, y + 16 + bob, 100);
            g.pose().scale(1.5f * Math.max(0.12f, turn), 1.5f, 1);
            g.renderItem(sample, -8, -8);
            g.pose().popPose();
        }
        if (state == SpectrometerBlockEntity.STATE_WORKING) {
            float sweep = still() ? 0.5f : PikoAnimations.pulse(time, partialTick, 50);
            int beam = y + 4 + Math.round(sweep * 30);
            g.fill(x + 6, beam, x + W - 6, beam + 1, 0xC0FF9AD2);
            g.fill(x + 10, beam - 1, x + W - 10, beam, 0x50E24FA6);
            int line = y + TEXT_TOP;
            if (done > 0.25f) {
                small(g, detected, x + 4, line, MAGENTA_LIGHT, 0.6f);
            }
            if (done > 0.5f) {
                small(g, sample.getHoverName(), x + 4, line + 6, PikoGui.TEXT, 0.6f);
            }
            if (done > 0.75f) {
                small(g, compatible, x + 4, line + 12, MAGENTA, 0.6f);
            }
        } else if (refusal(state) != null) {
            fitted(g, Component.translatable(refusal(state)), x + 4, y + TEXT_TOP, W - 8, H - TEXT_TOP - 2, PikoGui.RED);
        }
        // la barre de l'analyse, sous le champ
        g.fill(x, y + H + 1, x + W, y + H + 3, 0xFF262A31);
        g.fill(x, y + H + 1, x + Math.round(W * done), y + H + 3, MAGENTA);
    }

    /** La cle du refus de l'analyse, ou null si l'analyse n'est pas refusee. */
    private static String refusal(int state) {
        return switch (state) {
            case SpectrometerBlockEntity.STATE_RANK -> "gui.pikofarm.analysis.rank";
            case SpectrometerBlockEntity.STATE_QUANTUM -> "gui.pikofarm.analysis.quantum";
            case SpectrometerBlockEntity.STATE_NOT_REPLICABLE -> "gui.pikofarm.analysis.not_replicable";
            case SpectrometerBlockEntity.STATE_OUTPUT_FULL -> "gui.pikofarm.analysis.output_full";
            default -> null;
        };
    }

    /** Le texte plie au cadre (w x h) : centre, a la plus grande taille ou il tient, sans jamais deborder. */
    private void fitted(GuiGraphics g, Component text, int x, int y, int w, int h, int color) {
        TextFit.Fit fit = TextFit.fit(width -> font.split(text, width).size(), w, h, font.lineHeight);
        List<FormattedCharSequence> lines = font.split(text, (int) (w / fit.scale()));
        int shown = Math.min(fit.lines(), lines.size());
        float top = y + (h - shown * font.lineHeight * fit.scale()) / 2f;
        for (int i = 0; i < shown; i++) {
            float lineWidth = font.width(lines.get(i)) * fit.scale();
            g.pose().pushPose();
            g.pose().translate(x + (w - lineWidth) / 2f, top + i * font.lineHeight * fit.scale(), 0);
            g.pose().scale(fit.scale(), fit.scale(), 1);
            g.drawString(font, lines.get(i), 0, 0, color, false);
            g.pose().popPose();
        }
    }

    @Override
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        String refusal = refusal(menu.value(FarmGuiValues.ANALYSIS_STATE));
        if (refusal != null && isHovering(X, Y, W, H, mouseX, mouseY)) {
            g.renderTooltip(font, font.split(Component.translatable(refusal + ".detail"), 160), mouseX, mouseY);
            return true;
        }
        return false;
    }
}

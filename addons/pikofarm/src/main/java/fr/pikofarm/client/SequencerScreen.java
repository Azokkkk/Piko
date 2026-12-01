package fr.pikofarm.client;

import fr.piko.api.client.PikoGui;
import fr.piko.api.machine.MachineTier;
import fr.pikofarm.logic.SequencerMath;
import fr.pikofarm.logic.SequencerMath.Operation;
import fr.pikofarm.machine.sequencer.SequencerBlockEntity;
import fr.pikofarm.machine.sequencer.SequencerMenu;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * Le sequenceur : une double helice couchee qui tourne quand il travaille ; ses bases prennent la couleur de la qualite, et la ligne de
 * lecture, qui avance avec le cycle, laisse derriere elle les bases a la qualite visee. Dessous, le choix de l'operation (deux boutons),
 * et en haut du champ son prix en donnees. Un refus s'ecrit dans le champ ; son infobulle l'explique.
 */
public class SequencerScreen extends FarmScreen<SequencerMenu> {
    private static final int X = 52, Y = 16, W = 72, H = 38;
    private static final int PREV_X = 52, NEXT_X = 114, BUTTON_Y = 59, BUTTON_W = 10, BUTTON_H = 11;
    private static final int RUNG_STEP = 6;
    private Component operationName = Component.empty();
    private Component price = Component.empty();
    private Component priceDetail = Component.empty();
    private Component refusal;

    public SequencerScreen(SequencerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    @Override
    protected Component tierDetail(MachineTier tier) {
        return Component.translatable("gui.pikofarm.tier.sequencer", tier.displayName(), SequencerMath.cap(tier), SequencerMath.gain(tier));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        Operation operation = Operation.values()[Mth.clamp(menu.value(FarmGuiValues.SEQUENCER_OPERATION), 0, Operation.values().length - 1)];
        operationName = Component.translatable("gui.pikofarm.sequencer.operation." + operation.getSerializedName());
        boolean disk = menu.getSlot(SequencerBlockEntity.INPUT).getItem().is(FarmItems.RESEARCH_DISK.get());
        String cost = PikoGui.grouped(SequencerMath.cost(operation, disk)), stored = PikoGui.grouped(menu.value(FarmGuiValues.RESEARCH_DATA));
        price = Component.translatable("gui.pikofarm.sequencer.price", cost, stored);
        priceDetail = Component.translatable("gui.pikofarm.sequencer.price.detail", cost, stored);
        String key = refusalKey(menu.value(FarmGuiValues.SEQUENCER_STATE));
        refusal = key == null ? null : Component.translatable(key);
    }

    /** La cle du refus, ou null. */
    private static String refusalKey(int state) {
        return switch (state) {
            case SequencerBlockEntity.STATE_NETWORK -> "gui.pikofarm.sequencer.network";
            case SequencerBlockEntity.STATE_RESEARCH -> "gui.pikofarm.sequencer.research";
            case SequencerBlockEntity.STATE_NO_DATA -> "gui.pikofarm.sequencer.no_data";
            case SequencerBlockEntity.STATE_NO_EFFECT -> "gui.pikofarm.sequencer.no_effect";
            case SequencerBlockEntity.STATE_NO_MEDIUM -> "gui.pikofarm.sequencer.no_medium";
            case SequencerBlockEntity.STATE_OUTPUT_FULL -> "gui.pikofarm.sequencer.output_full";
            default -> null;
        };
    }

    /** La couleur d'une base : sombre a 0 %, rose pale a 100 %. */
    private static int baseColor(int quality) {
        float t = Mth.clamp(quality / 100f, 0, 1);
        int r = (int) Mth.lerp(t, 0x6E, 0xFF), gr = (int) Mth.lerp(t, 0x2A, 0xC2), b = (int) Mth.lerp(t, 0x4E, 0xE6);
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos + X, y = topPos + Y;
        PikoGui.field(g, x, y, W, H);
        int state = menu.value(FarmGuiValues.SEQUENCER_STATE);
        boolean working = state == SequencerBlockEntity.STATE_WORKING;
        float done = progressFraction(partialTick);
        int quality = menu.value(FarmGuiValues.QUALITY);
        int target = menu.value(FarmGuiValues.SEQUENCER_TARGET);
        float phase = still() || !working ? 0 : (gameTime() + partialTick) * 0.12f;
        int scan = x + 2 + Math.round((W - 4) * done);
        int centre = y + 5 + (H - 5) / 2;
        float amplitude = (H - 12) / 2f;
        // les barreaux (les bases) d'abord, puis les deux brins par-dessus ; le brin de devant est plus clair
        for (int column = 2; column < W - 2; column += RUNG_STEP) {
            float angle = phase + column * 0.18f;
            int a = Math.round(centre + amplitude * Mth.sin(angle));
            int b = Math.round(centre - amplitude * Mth.sin(angle));
            int colour = baseColor(working && x + column < scan ? target : quality);
            g.fill(x + column, Math.min(a, b), x + column + 1, Math.max(a, b) + 1, refusal == null ? colour : 0xFF414758);
        }
        for (int column = 2; column < W - 2; column++) {
            float angle = phase + column * 0.18f;
            boolean front = Mth.cos(angle) > 0;
            int a = Math.round(centre + amplitude * Mth.sin(angle));
            int b = Math.round(centre - amplitude * Mth.sin(angle));
            int near = refusal == null ? MAGENTA_LIGHT : 0xFF6E788C, far = refusal == null ? MAGENTA_DEEP : 0xFF414758;
            g.fill(x + column, a, x + column + 1, a + 1, front ? near : far);
            g.fill(x + column, b, x + column + 1, b + 1, front ? far : near);
        }
        if (working) {
            g.fill(scan, y + 6, scan + 1, y + H - 1, 0xC0FFFFFF);
        }
        small(g, price, x + 3, y + 2, PikoGui.TEXT_DIM, Math.min(0.6f, (W - 6) / (float) Math.max(1, font.width(price))));
        if (refusal != null) {
            float scale = Math.min(0.75f, (W - 6) / (float) Math.max(1, font.width(refusal)));
            small(g, refusal, x + W / 2f - font.width(refusal) * scale / 2, centre - 3, MAGENTA_LIGHT, scale);
        }
        // l'operation : deux boutons et son nom
        arrowButton(g, PREV_X, BUTTON_Y, BUTTON_W, BUTTON_H, "<", mouseX, mouseY);
        arrowButton(g, NEXT_X, BUTTON_Y, BUTTON_W, BUTTON_H, ">", mouseX, mouseY);
        int room = NEXT_X - PREV_X - BUTTON_W - 2;
        float scale = Math.min(1, room / (float) Math.max(1, font.width(operationName)));
        small(g, operationName, leftPos + PREV_X + BUTTON_W + 1 + (room - font.width(operationName) * scale) / 2,
                topPos + BUTTON_Y + 6 - 4 * scale, PikoGui.TEXT, scale);
    }

    @Override
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (refusal != null && isHovering(X, Y, W, H, mouseX, mouseY)) {
            String key = refusalKey(menu.value(FarmGuiValues.SEQUENCER_STATE));
            g.renderTooltip(font, font.split(Component.translatable(key + ".detail"), 170), mouseX, mouseY);
            return true;
        }
        if (isHovering(X, Y, W, 7, mouseX, mouseY)) {
            g.renderTooltip(font, font.split(priceDetail, 170), mouseX, mouseY);
            return true;
        }
        if (isHovering(PREV_X + BUTTON_W, BUTTON_Y, NEXT_X - PREV_X - BUTTON_W, BUTTON_H, mouseX, mouseY)) {
            Operation operation = Operation.values()[Mth.clamp(menu.value(FarmGuiValues.SEQUENCER_OPERATION), 0, Operation.values().length - 1)];
            g.renderTooltip(font, font.split(Component.translatable("gui.pikofarm.sequencer.operation." + operation.getSerializedName()
                    + ".detail"), 170), mouseX, mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!onModulesTab() && button == 0) {
            if (isHovering(PREV_X, BUTTON_Y, BUTTON_W, BUTTON_H, mouseX, mouseY)) {
                press(SequencerBlockEntity.BUTTON_PREVIOUS);
                return true;
            }
            if (isHovering(NEXT_X, BUTTON_Y, BUTTON_W, BUTTON_H, mouseX, mouseY)) {
                press(SequencerBlockEntity.BUTTON_NEXT);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

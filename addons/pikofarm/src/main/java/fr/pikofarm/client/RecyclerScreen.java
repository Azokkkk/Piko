package fr.pikofarm.client;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.piko.api.machine.MachineTier;
import fr.pikofarm.machine.recycler.RecyclerBlockEntity;
import fr.pikofarm.machine.recycler.RecyclerMenu;
import fr.pikofarm.registry.FarmGuiValues;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Le recycleur : la fleche et, au-dessus, la cuve ou le bain bouillonne quand il travaille. Un dechet d'ADN sans reseau, ou un reseau qui
 * ne prend plus de donnees, se dit sous les cases ; l'infobulle de la cuve l'explique.
 */
public class RecyclerScreen extends FarmScreen<RecyclerMenu> {
    private static final int X = 78, Y = 16, W = 28, H = 16;

    public RecyclerScreen(RecyclerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    @Override
    protected Component tierDetail(MachineTier tier) {
        return Component.translatable("gui.pikofarm.tier.series", tier.displayName(), tier.processes());
    }

    /** La cle du refus, ou null. */
    private String refusal() {
        return switch (menu.value(FarmGuiValues.RECYCLING_STATE)) {
            case RecyclerBlockEntity.STATE_NETWORK -> "gui.pikofarm.recycling.network";
            case RecyclerBlockEntity.STATE_DATA_FULL -> "gui.pikofarm.recycling.data_full";
            default -> null;
        };
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        float done = progressFraction(partialTick);
        PikoGui.arrow(g, leftPos + 80, topPos + 35, done);
        boolean lit = menu.machine().getBlockState().getOptionalValue(BlockStateProperties.LIT).orElse(false);
        int x = leftPos + X, y = topPos + Y;
        PikoGui.field(g, x, y, W, H);
        // la cuve : ses parois d'ardoise, un bain vert-magenta, et deux tuyaux qui y plongent
        g.fill(x + 4, y + 4, x + W - 4, y + H - 2, 0xFF414758);
        g.fill(x + 5, y + 4, x + W - 5, y + H - 3, 0xFF161B24);
        int level = 4 + Math.round(3 * done);
        g.fill(x + 5, y + H - 3 - level, x + W - 5, y + H - 3, 0xFF5A2A6E);
        g.fill(x + 5, y + H - 3 - level, x + W - 5, y + H - 2 - level, MAGENTA);
        g.fill(x + 7, y + 1, x + 9, y + H - 4 - level, 0xFFB25020);
        g.fill(x + W - 9, y + 1, x + W - 7, y + H - 4 - level, 0xFFB25020);
        if (lit && !still()) {
            long time = gameTime();
            for (int i = 0; i < 3; i++) {
                int rise = (int) ((time + i * 7) % 8);
                int bx = x + 10 + i * 4;
                int by = y + H - 4 - rise * level / 8;
                g.fill(bx, by, bx + 1, by + 1, MAGENTA_LIGHT);
            }
        }
        if (lit) {
            PikoGui.glow(g, x, y, W, H, MAGENTA_RGB, 0.4f + 0.6f * PikoAnimations.pulse(gameTime(), partialTick, 30));
        }
        String refusal = refusal();
        if (refusal != null) {
            Component text = Component.translatable(refusal);
            float scale = 0.75f;
            small(g, text, leftPos + imageWidth / 2f - font.width(text) * scale / 2, topPos + 57, MAGENTA_LIGHT, scale);
        }
    }

    @Override
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        String refusal = refusal();
        if (refusal != null && (isHovering(X, Y, W, H, mouseX, mouseY) || isHovering(40, 55, 96, 8, mouseX, mouseY))) {
            g.renderTooltip(font, font.split(Component.translatable(refusal + ".detail"), 160), mouseX, mouseY);
            return true;
        }
        return false;
    }
}

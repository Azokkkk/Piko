package fr.pikofarm.client;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.piko.api.machine.MachineTier;
import fr.pikofarm.machine.generator.CatalystGeneratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Le generateur de catalyseurs : trois entrees, la fleche, et au-dessus le creuset et ses trois electrodes, ou passent des arcs magenta. */
public class CatalystGeneratorScreen extends FarmScreen<CatalystGeneratorMenu> {
    private static final int ARROW_X = 91;
    private static final int X = 88, Y = 16, W = 28, H = 16;

    public CatalystGeneratorScreen(CatalystGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    @Override
    protected Component tierDetail(MachineTier tier) {
        return Component.translatable("gui.pikofarm.tier.series", tier.displayName(), tier.processes());
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        float done = progressFraction(partialTick);
        PikoGui.arrow(g, leftPos + ARROW_X, topPos + CatalystGeneratorMenu.SLOT_Y, done);
        boolean lit = menu.machine().getBlockState().getOptionalValue(BlockStateProperties.LIT).orElse(false);
        int x = leftPos + X, y = topPos + Y;
        PikoGui.field(g, x, y, W, H);
        // le creuset : une cuve de cuivre au fond du champ, son bain monte avec le cycle
        g.fill(x + 6, y + 10, x + W - 6, y + H - 2, 0xFF8F391A);
        g.fill(x + 7, y + 10, x + W - 7, y + H - 3, 0xFF29323D);
        int bath = Math.round(4 * done);
        if (bath > 0) {
            g.fill(x + 7, y + H - 3 - bath, x + W - 7, y + H - 3, MAGENTA_DEEP);
        }
        // les trois electrodes descendent du haut du champ ; allume, un arc passe de l'une a l'autre
        int active = lit && !still() ? (int) ((gameTime() / 3) % 3) : -1;
        for (int i = 0; i < 3; i++) {
            int ex = x + 8 + i * 6;
            g.fill(ex, y + 2, ex + 2, y + 9, 0xFFA9B2C4);
            g.fill(ex, y + 8, ex + 2, y + 9, i == active ? MAGENTA_LIGHT : 0xFF6E788C);
            if (i == active) {
                g.fill(ex, y + 9, ex + 2, y + 11, MAGENTA);
            }
        }
        if (lit) {
            PikoGui.glow(g, x, y, W, H, MAGENTA_RGB, 0.4f + 0.6f * PikoAnimations.pulse(gameTime(), partialTick, 20));
        }
    }
}

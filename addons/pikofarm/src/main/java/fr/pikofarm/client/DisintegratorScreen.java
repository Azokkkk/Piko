package fr.pikofarm.client;

import fr.piko.api.client.PikoGui;
import fr.pikofarm.machine.disintegrator.DisintegratorMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Le desintegrateur : la fleche de progression et, au-dessus, deux rouleaux dont les stries defilent quand il broie. */
public class DisintegratorScreen extends FarmScreen<DisintegratorMenu> {
    public DisintegratorScreen(DisintegratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        PikoGui.arrow(g, leftPos + 80, topPos + 35, progressFraction(partialTick));
        boolean lit = menu.machine().getBlockState().getOptionalValue(BlockStateProperties.LIT).orElse(false);
        float turn = lit && !still() ? (gameTime() + partialTick) * 0.6f : 0;
        int x = leftPos + 78, y = topPos + 18;
        PikoGui.field(g, x, y, 28, 14);
        for (int roller = 0; roller < 2; roller++) {
            int rx = x + 2 + roller * 12;
            g.fill(rx, y + 2, rx + 12, y + 12, 0xFF6E788C);
            int shift = (int) Math.floor(turn) % 3;
            for (int stripe = (roller == 0 ? shift : 2 - shift); stripe < 10; stripe += 3) {
                g.fill(rx, y + 2 + stripe, rx + 12, y + 3 + stripe, 0xFF414758);
            }
        }
        if (lit) {
            PikoGui.glow(g, x, y, 28, 14, MAGENTA_RGB, 0.4f + 0.6f * fr.piko.api.client.PikoAnimations.pulse(gameTime(), partialTick, 30));
        }
    }
}

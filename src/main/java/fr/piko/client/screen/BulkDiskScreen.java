package fr.piko.client.screen;

import fr.piko.storage.BulkDiskMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Ecran du disque massif : la case fantome de son objet, et ce qu'elle veut dire. */
public class BulkDiskScreen extends AbstractContainerScreen<BulkDiskMenu> {
    private static final int TEXT_X = 8, TEXT_Y = 19, TEXT_W = 160;

    public BulkDiskScreen(BulkDiskMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        PikoGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        PikoGui.slot(g, leftPos + BulkDiskMenu.GHOST_X - 1, topPos + BulkDiskMenu.GHOST_Y - 1, PikoGui.ACCENT);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                PikoGui.slot(g, leftPos + 7 + col * 18, topPos + 83 + row * 18, PikoGui.BORDER);
            }
        }
        for (int col = 0; col < 9; col++) {
            PikoGui.slot(g, leftPos + 7 + col * 18, topPos + 141, PikoGui.BORDER);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, PikoGui.TEXT, false);
        // deux lignes d'aide au-dessus de la case, une ligne pour l'objet choisi en dessous (l'inventaire commence a y 72)
        var help = font.split(Component.translatable("gui.piko.bulk_disk.help"), TEXT_W);
        for (int i = 0; i < Math.min(2, help.size()); i++) {
            g.drawString(font, help.get(i), TEXT_X, TEXT_Y + i * 10, PikoGui.TEXT_DIM, false);
        }
        Component chosen = menu.chosen().isEmpty() ? Component.translatable("gui.piko.bulk_disk.none")
                : Component.translatable("gui.piko.bulk_disk.chosen", menu.chosen().getHoverName());
        var lines = font.split(chosen, TEXT_W);
        if (!lines.isEmpty()) {
            g.drawString(font, lines.getFirst(), TEXT_X, BulkDiskMenu.GHOST_Y + 20, menu.chosen().isEmpty() ? PikoGui.TEXT_DIM : PikoGui.ACCENT, false);
        }
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
    }
}

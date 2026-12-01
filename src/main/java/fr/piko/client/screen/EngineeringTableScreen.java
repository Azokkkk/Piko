package fr.piko.client.screen;

import fr.piko.crafting.EngineeringTableMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Etabli d'ingenieur : grille 3x3, fleche et resultat, au style Piko. */
public class EngineeringTableScreen extends AbstractContainerScreen<EngineeringTableMenu> {
    public EngineeringTableScreen(EngineeringTableMenu menu, Inventory inventory, Component title) {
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
        int x = leftPos;
        int y = topPos;
        PikoGui.panel(g, x, y, imageWidth, imageHeight);
        for (var slot : menu.slots) {
            int role = slot.index == EngineeringTableMenu.RESULT ? PikoGui.VIOLET : PikoGui.BORDER;
            if (slot.index == EngineeringTableMenu.RESULT) {
                PikoGui.slot(g, x + slot.x - 5, y + slot.y - 5, role);
                PikoGui.slot(g, x + slot.x - 1, y + slot.y - 1, role);
            } else {
                PikoGui.slot(g, x + slot.x - 1, y + slot.y - 1, role);
            }
        }
        PikoGui.arrow(g, x + 90, y + 35, 1, 1);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, PikoGui.TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
    }
}

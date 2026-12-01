package fr.piko.client.screen;

import fr.piko.forge.ForgeControllerBlockEntity;
import fr.piko.forge.ForgeMenu;
import fr.piko.network.ForgeSelectFluidPayload;
import fr.piko.registry.PikoFluids;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Forge Stellaire : reservoir des metaux fondus empiles (clic sur une couche = la mettre en bas), 9 emplacements
 * avec leur fonte, et la temperature. Les couches viennent de l'entite synchronisee.
 */
public class ForgeScreen extends AbstractContainerScreen<ForgeMenu> {
    private static final int TANK_X = 8;
    private static final int TANK_Y = 18;
    private static final int TANK_W = 46;
    private static final int TANK_H = 54;
    private static final int GAUGE_X = 152;
    private static final int MAX_DISPLAY_TEMP = 3200;

    public ForgeScreen(ForgeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 184;
        inventoryLabelY = imageHeight - 94;
    }

    private List<FluidStack> fluids() {
        ForgeControllerBlockEntity forge = menu.forge(minecraft.player);
        return forge == null ? List.of() : forge.fluids();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        int layer = layerAt(mouseX, mouseY);
        if (layer >= 0) {
            FluidStack stack = fluids().get(layer);
            g.renderComponentTooltip(font, List.of(stack.getHoverName(), Component.translatable("gui.piko.forge.amount",
                    PikoGui.grouped(stack.getAmount())), Component.translatable(layer == 0 ? "gui.piko.forge.bottom" : "gui.piko.forge.click"),
                    Component.translatable("gui.piko.forge.purge")), mouseX, mouseY);
        } else if (isHovering(GAUGE_X, TANK_Y, 12, TANK_H, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.piko.forge.temperature", menu.value(ForgeMenu.TEMPERATURE),
                    menu.value(ForgeMenu.TARGET)), mouseX, mouseY);
        }
    }

    /** Index de la couche sous la souris (0 = celle du bas), ou -1. */
    private int layerAt(double mouseX, double mouseY) {
        int capacity = Math.max(1, menu.value(ForgeMenu.CAPACITY));
        double y = topPos + TANK_Y + TANK_H;
        List<FluidStack> fluids = fluids();
        for (int i = 0; i < fluids.size(); i++) {
            double h = Math.max(2, (double) fluids.get(i).getAmount() * TANK_H / capacity);
            if (mouseX >= leftPos + TANK_X && mouseX < leftPos + TANK_X + TANK_W && mouseY < y && mouseY >= y - h) {
                return i;
            }
            y -= h;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int layer = layerAt(mouseX, mouseY);
        if (layer >= 0 && hasShiftDown()) {
            // Purge : bouton du menu numero « layer » (voir ForgeMenu.clickMenuButton)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, layer);
            return true;
        }
        if (layer > 0) {
            PacketDistributor.sendToServer(new ForgeSelectFluidPayload(menu.pos(), layer));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        PikoGui.panel(g, x, y, imageWidth, imageHeight);
        // Reservoir : couches empilees, la couche du bas en premier
        g.fill(x + TANK_X - 1, y + TANK_Y - 1, x + TANK_X + TANK_W + 1, y + TANK_Y + TANK_H + 1, PikoGui.BORDER);
        g.fill(x + TANK_X, y + TANK_Y, x + TANK_X + TANK_W, y + TANK_Y + TANK_H, PikoGui.SLOT);
        int capacity = Math.max(1, menu.value(ForgeMenu.CAPACITY));
        double bottom = y + TANK_Y + TANK_H;
        for (FluidStack stack : fluids()) {
            double h = Math.max(2, (double) stack.getAmount() * TANK_H / capacity);
            var fluid = PikoFluids.of(stack);
            int color = fluid != null ? fluid.color() : 0xFFFF7F2A;
            g.fill(x + TANK_X, (int) Math.round(bottom - h), x + TANK_X + TANK_W, (int) Math.round(bottom), color);
            g.fill(x + TANK_X, (int) Math.round(bottom - h), x + TANK_X + TANK_W, (int) Math.round(bottom - h) + 1, 0x60FFFFFF);
            bottom -= h;
        }
        // Emplacements et leur fonte
        for (int i = 0; i < ForgeControllerBlockEntity.SLOTS; i++) {
            var slot = menu.slots.get(i);
            PikoGui.slot(g, x + slot.x - 1, y + slot.y - 1, PikoGui.BORDER);
            int progress = menu.value(ForgeMenu.PROGRESS + i);
            if (progress > 0) {
                g.fill(x + slot.x, y + slot.y + 15, x + slot.x + 16 * Math.min(progress, ForgeControllerBlockEntity.MELT_TICKS) / ForgeControllerBlockEntity.MELT_TICKS,
                        y + slot.y + 16, 0xFFFFB347);
            }
        }
        for (int i = ForgeControllerBlockEntity.SLOTS; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            PikoGui.slot(g, x + slot.x - 1, y + slot.y - 1, PikoGui.BORDER);
        }
        PikoGui.verticalBar(g, x + GAUGE_X, y + TANK_Y, 12, TANK_H, menu.value(ForgeMenu.TEMPERATURE), MAX_DISPLAY_TEMP, 0xFFFFE066, 0xFFFF4F1F);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, PikoGui.TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
        Component status = menu.value(ForgeMenu.HEIGHT) == 0 ? Component.translatable("gui.piko.forge.incomplete")
                : Component.translatable("gui.piko.forge.status", menu.value(ForgeMenu.HEIGHT),
                PikoGui.grouped(fluids().stream().mapToInt(FluidStack::getAmount).sum()), PikoGui.grouped(menu.value(ForgeMenu.CAPACITY)));
        g.drawString(font, status, TANK_X, TANK_Y + TANK_H + 4, menu.value(ForgeMenu.HEIGHT) == 0 ? 0xFFFF6A6A : PikoGui.TEXT_DIM, false);
        String temperature = menu.value(ForgeMenu.TEMPERATURE) + "°";
        g.drawString(font, temperature, imageWidth - 8 - font.width(temperature), TANK_Y + TANK_H + 4, 0xFFFFB347, false);
    }
}

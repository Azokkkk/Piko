package fr.piko.client.screen;

import fr.piko.filter.PikoFilter;
import fr.piko.filter.PikoFilterMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * Ecran du filtre Piko : {@value PikoFilter#SIZE} cases fantomes sur deux rangees, le bouton liste blanche / liste noire et le bouton des
 * composants exacts. Une case qui porte une etiquette montre son objet avec un « # » ; l'infobulle dit l'etiquette et rappelle le clic droit.
 */
public class PikoFilterScreen extends AbstractContainerScreen<PikoFilterMenu> {
    /** Largeur des infobulles des boutons, coupees en lignes. */
    private static final int TOOLTIP_W = 200;
    private PikoButton toggle;
    private PikoButton exact;

    public PikoFilterScreen(PikoFilterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = PikoFilterMenu.INVENTORY_Y + 82;
        inventoryLabelY = PikoFilterMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        toggle = addRenderableWidget(new PikoButton(leftPos + 8, topPos + PikoFilterMenu.BUTTON_Y, 78, 16, label(),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PikoFilterMenu.TOGGLE)));
        exact = addRenderableWidget(new PikoButton(leftPos + 90, topPos + PikoFilterMenu.BUTTON_Y, 78, 16, exactLabel(),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, PikoFilterMenu.TOGGLE_EXACT)));
    }

    private Component label() {
        return Component.translatable(menu.isBlacklist() ? "gui.piko.filter.blacklist" : "gui.piko.filter.whitelist");
    }

    private Component exactLabel() {
        return Component.translatable(menu.isExact() ? "gui.piko.filter.exact" : "gui.piko.filter.item_only");
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        toggle.setMessage(label());
        exact.setMessage(exactLabel());
        super.render(g, mouseX, mouseY, partialTick);
        if (toggle.isHovered()) {
            g.renderTooltip(font, font.split(Component.translatable("gui.piko.filter.mode.tooltip"), TOOLTIP_W), mouseX, mouseY);
        } else if (exact.isHovered()) {
            g.renderTooltip(font, font.split(Component.translatable("gui.piko.filter.exact.tooltip"), TOOLTIP_W), mouseX, mouseY);
        } else {
            renderTooltip(g, mouseX, mouseY);
        }
    }

    // l'infobulle d'une case fantome : son etiquette d'abord, puis celle de l'objet, puis le rappel du clic droit
    @Override
    protected List<Component> getTooltipFromContainerItem(net.minecraft.world.item.ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        Slot hovered = hoveredSlot;
        boolean ghost = hovered != null && hovered.index < PikoFilter.SIZE;
        if (ghost && menu.hasTag(hovered.index)) {
            PikoFilter.SlotTag tag = menu.shownTag(hovered.index);
            lines.add(tag == null ? Component.translatable("gui.piko.filter.tag_unknown").withStyle(ChatFormatting.RED)
                    : Component.translatable(tag.fluid() ? "tooltip.piko.filter.fluid_tag" : "tooltip.piko.filter.item_tag", tag.label())
                    .withStyle(ChatFormatting.AQUA));
        }
        lines.addAll(super.getTooltipFromContainerItem(stack));
        if (ghost) {
            lines.add(Component.translatable("gui.piko.filter.tag_hint").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        PikoGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (int i = 0; i < PikoFilter.SIZE; i++) {
            PikoGui.slot(g, leftPos + 7 + (i % PikoFilterMenu.COLUMNS) * 18, topPos + PikoFilterMenu.GHOST_Y - 1 + (i / PikoFilterMenu.COLUMNS) * 18,
                    PikoGui.ACCENT);
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                PikoGui.slot(g, leftPos + 7 + col * 18, topPos + PikoFilterMenu.INVENTORY_Y - 1 + row * 18, PikoGui.BORDER);
            }
        }
        for (int col = 0; col < 9; col++) {
            PikoGui.slot(g, leftPos + 7 + col * 18, topPos + PikoFilterMenu.INVENTORY_Y + 57, PikoGui.BORDER);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, PikoGui.TEXT, false);
        g.drawString(font, Component.translatable("gui.piko.filter.help"), 8, 18, PikoGui.TEXT_DIM, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
        // le « # » des cases a etiquette, au-dessus de l'objet
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        for (int i = 0; i < PikoFilter.SIZE; i++) {
            if (menu.hasTag(i)) {
                Slot slot = menu.slots.get(i);
                g.drawString(font, "#", slot.x + 11, slot.y - 1, PikoGui.ACCENT, true);
            }
        }
        g.pose().popPose();
    }
}

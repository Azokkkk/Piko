package fr.piko.client.screen;

import fr.piko.storage.HolderSettings;
import fr.piko.storage.InterfaceFilter;
import fr.piko.storage.InventoryInterfaceBlockEntity.Access;
import fr.piko.storage.InventoryInterfaceBlockEntity.Status;
import fr.piko.storage.InventoryInterfaceMenu;
import fr.piko.storage.TransferBlock;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ecran de l'interface d'inventaire : son etat (reliee a quoi, ou pourquoi elle ne l'est pas), son filtre de {@value InterfaceFilter#SIZE}
 * cases fantomes, sa priorite, le mode du filtre, Partitionner et l'acces du reseau.
 */
public class InventoryInterfaceScreen extends AbstractContainerScreen<InventoryInterfaceMenu> {
    private static final int ROW_H = 13, STEP_W = 14, BUTTON_H = 14;
    private static final int STATUS_Y = 19, PRIORITY_Y = 68, MODE_Y = 84, ACCESS_Y = 100;
    private static final int LEFT = 8, RIGHT = 168, HALF_W = 79;
    private PikoButton modeButton;
    private PikoButton accessButton;

    public InventoryInterfaceScreen(InventoryInterfaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166 + InventoryInterfaceMenu.EXTRA_HEIGHT;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        PikoButton down = addRenderableWidget(new PikoButton(leftPos + LEFT, topPos + PRIORITY_Y, STEP_W, ROW_H, Component.literal("-"),
                b -> send(hasShiftDown() ? HolderSettings.PRIORITY_DOWN_10 : HolderSettings.PRIORITY_DOWN)));
        down.setTooltip(Tooltip.create(Component.translatable("gui.piko.interface.priority.tooltip")));
        PikoButton up = addRenderableWidget(new PikoButton(leftPos + RIGHT - STEP_W, topPos + PRIORITY_Y, STEP_W, ROW_H, Component.literal("+"),
                b -> send(hasShiftDown() ? HolderSettings.PRIORITY_UP_10 : HolderSettings.PRIORITY_UP)));
        up.setTooltip(Tooltip.create(Component.translatable("gui.piko.interface.priority.tooltip")));
        modeButton = addRenderableWidget(new PikoButton(leftPos + LEFT, topPos + MODE_Y, HALF_W, BUTTON_H, modeLabel(),
                b -> send(InventoryInterfaceMenu.TOGGLE_BLACKLIST)));
        modeButton.setTooltip(Tooltip.create(Component.translatable("gui.piko.interface.filter.tooltip")));
        PikoButton partition = addRenderableWidget(new PikoButton(leftPos + RIGHT - HALF_W, topPos + MODE_Y, HALF_W, BUTTON_H,
                Component.translatable("gui.piko.interface.partition"), b -> send(InventoryInterfaceMenu.PARTITION)));
        partition.setTooltip(Tooltip.create(Component.translatable("gui.piko.interface.partition.tooltip")));
        accessButton = addRenderableWidget(new PikoButton(leftPos + LEFT, topPos + ACCESS_Y, RIGHT - LEFT, BUTTON_H, accessLabel(),
                b -> send(InventoryInterfaceMenu.CYCLE_ACCESS)));
        accessButton.setTooltip(Tooltip.create(Component.translatable("gui.piko.interface.access.tooltip")));
    }

    private void send(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private Component modeLabel() {
        return Component.translatable(menu.isBlacklist() ? "gui.piko.filter.blacklist" : "gui.piko.filter.whitelist");
    }

    private Component accessLabel() {
        return Component.translatable(switch (menu.access()) {
            case READ_WRITE -> "gui.piko.interface.access.read_write";
            case READ_ONLY -> "gui.piko.interface.access.read_only";
            case WRITE_ONLY -> "gui.piko.interface.access.write_only";
        });
    }

    /** Reliee : le nom du bloc vise, lu dans le monde du client ; sinon ce qui manque. */
    private Component statusText() {
        Status status = menu.status();
        if (status == Status.LINKED && minecraft.level != null) {
            BlockPos pos = menu.pos();
            BlockState self = minecraft.level.getBlockState(pos);
            if (self.hasProperty(TransferBlock.FACING)) {
                BlockState target = minecraft.level.getBlockState(pos.relative(self.getValue(TransferBlock.FACING)));
                return Component.translatable("gui.piko.interface.status.linked", target.getBlock().getName());
            }
        }
        return Component.translatable("gui.piko.interface.status." + status.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        modeButton.setMessage(modeLabel());
        accessButton.setMessage(accessLabel());
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        // l'etat tient sur une ligne ; sa raison complete s'affiche au survol
        if (menu.status() != Status.LINKED && mouseX >= leftPos + LEFT && mouseX < leftPos + RIGHT && mouseY >= topPos + STATUS_Y - 1
                && mouseY < topPos + STATUS_Y + 9) {
            Component hint = Component.translatable("gui.piko.interface.status." + menu.status().name().toLowerCase(java.util.Locale.ROOT) + ".hint");
            g.renderTooltip(font, font.split(hint, 180), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        PikoGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        int ghost = menu.isBlacklist() ? PikoGui.VIOLET : PikoGui.ACCENT;
        for (int i = 0; i < InterfaceFilter.SIZE; i++) {
            PikoGui.slot(g, leftPos + InventoryInterfaceMenu.GHOST_X - 1 + i % 9 * 18, topPos + InventoryInterfaceMenu.GHOST_Y - 1 + i / 9 * 18, ghost);
        }
        int playerY = 83 + InventoryInterfaceMenu.EXTRA_HEIGHT;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                PikoGui.slot(g, leftPos + 7 + col * 18, topPos + playerY + row * 18, PikoGui.BORDER);
            }
        }
        for (int col = 0; col < 9; col++) {
            PikoGui.slot(g, leftPos + 7 + col * 18, topPos + playerY + 58, PikoGui.BORDER);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, PikoGui.TEXT, false);
        Status status = menu.status();
        int color = switch (status) {
            case LINKED -> PikoGui.ACCENT;
            case SAME_NETWORK -> PikoGui.RED;
            default -> PikoGui.TEXT_DIM;
        };
        var lines = font.split(statusText(), RIGHT - LEFT);
        if (!lines.isEmpty()) {
            g.drawString(font, lines.getFirst(), LEFT, STATUS_Y, color, false);
        }
        Component priority = Component.translatable("gui.piko.holder.priority", menu.priority());
        g.drawString(font, priority, (LEFT + RIGHT) / 2 - font.width(priority) / 2, PRIORITY_Y + (ROW_H - 8) / 2 + 1, PikoGui.TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
    }
}

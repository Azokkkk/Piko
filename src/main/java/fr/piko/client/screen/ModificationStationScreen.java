package fr.piko.client.screen;

import fr.piko.api.nova.NovaModule;
import net.minecraft.core.Holder;
import fr.piko.armor.ModificationStationMenu;
import fr.piko.armor.NovaArmorItem;
import fr.piko.armor.NovaEnergy;
import fr.piko.armor.NovaModules;
import fr.piko.client.armor.ModuleScroll;
import fr.piko.client.armor.NovaWidgets;
import fr.piko.energy.EnergyHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public class ModificationStationScreen extends AbstractContainerScreen<ModificationStationMenu> {
    private static final int LIST_X = 84;
    private static final int LIST_Y = 18;
    private static final int ROW = 14;
    private static final int BAR_X = 8, BAR_Y = 18, BAR_W = 10, BAR_H = 76;

    private PikoButton install;
    private final List<PikoButton> removeButtons = new ArrayList<>();
    private NovaModules shown;
    /** Premiere ligne montree : au-dela de six modules, la liste defile a la molette (au-dessus de l'inventaire). */
    private int scroll;
    private int shownScroll = -1;

    public ModificationStationScreen(ModificationStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 200;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        install = addRenderableWidget(new PikoButton(leftPos + 46, topPos + 74, 32, 18, Component.translatable("gui.piko.station.install"),
                button -> click(ModificationStationMenu.BUTTON_INSTALL)));
        shown = null;
    }

    private void click(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        install.active = menu.installProblem() == null;
        NovaModules modules = NovaArmorItem.modules(menu.armor());
        List<Holder<NovaModule>> installed = modules.installedModules();
        scroll = ModuleScroll.clamp(scroll, installed.size(), ModuleScroll.VISIBLE);
        if (!modules.equals(shown) || scroll != shownScroll) {
            shown = modules;
            shownScroll = scroll;
            removeButtons.forEach(this::removeWidget);
            removeButtons.clear();
            int end = ModuleScroll.end(scroll, installed.size(), ModuleScroll.VISIBLE);
            for (int i = scroll; i < end; i++) {
                Holder<NovaModule> type = installed.get(i);
                removeButtons.add(addRenderableWidget(new PikoButton(leftPos + imageWidth - 20, topPos + LIST_Y + (i - scroll) * ROW, 12, 12,
                        Component.literal("-"), button -> click(ModificationStationMenu.removeButton(type))).accent(PikoGui.VIOLET)));
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isHovering(LIST_X - 4, LIST_Y - 2, imageWidth - LIST_X + 4, ModuleScroll.VISIBLE * ROW + 2, mouseX, mouseY)) {
            int count = NovaArmorItem.modules(menu.armor()).installedModules().size();
            scroll = ModuleScroll.scrolled(scroll, scrollY, count, ModuleScroll.VISIBLE);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        ItemStack armor = menu.armor();
        if (!armor.isEmpty() && isHovering(BAR_X, BAR_Y, BAR_W, BAR_H, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.piko.energy", EnergyHelper.format(NovaEnergy.get(armor)),
                    EnergyHelper.format(NovaEnergy.CAPACITY)), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        PikoGui.panel(g, x, y, imageWidth, imageHeight);
        PikoGui.slot(g, x + 25, y + 29, PikoGui.ACCENT);
        PikoGui.slot(g, x + 25, y + 73, PikoGui.VIOLET);
        for (int i = 2; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            PikoGui.slot(g, x + slot.x - 1, y + slot.y - 1, PikoGui.BORDER);
        }
        ItemStack armor = menu.armor();
        PikoGui.verticalBar(g, x + BAR_X, y + BAR_Y, BAR_W, BAR_H, NovaEnergy.get(armor), NovaEnergy.CAPACITY, 0xFF3FF0FF, 0xFFFF4FD8);
        // Apercu 3D de la piece posee, qui tourne sur un socle
        NovaWidgets.pedestal(g, x + 63, y + 63, 18);
        if (!armor.isEmpty()) {
            float angle = (minecraft.level.getGameTime() + partialTick) * 3;
            NovaWidgets.spinningItem(g, armor, x + 63, y + 41, 42, angle);
        }
        // Liaison visuelle module -> armure
        g.fill(x + 33, y + 49, x + 35, y + 72, PikoGui.BORDER);
        g.fill(x + LIST_X - 4, y + LIST_Y - 2, x + LIST_X - 3, y + 100, PikoGui.BORDER);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, PikoGui.TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);

        NovaModules modules = NovaArmorItem.modules(menu.armor());
        List<Holder<NovaModule>> types = modules.installedModules();
        if (types.isEmpty()) {
            g.drawWordWrap(font, Component.translatable("gui.piko.station.empty"), LIST_X, LIST_Y, imageWidth - LIST_X - 6, PikoGui.TEXT_DIM);
        }
        int first = ModuleScroll.clamp(scroll, types.size(), ModuleScroll.VISIBLE);
        int end = ModuleScroll.end(first, types.size(), ModuleScroll.VISIBLE);
        for (int i = first; i < end; i++) {
            NovaWidgets.moduleRow(g, font, LIST_X, LIST_Y + (i - first) * ROW - 1, imageWidth - 22 - LIST_X, types.get(i), modules);
        }
        // fleches discretes, dans la marge de droite, quand des lignes sont cachees au-dessus ou au-dessous
        if (first > 0) {
            NovaWidgets.scaledText(g, font, Component.literal("\u25B2"), imageWidth - 7, LIST_Y + 2, 6, PikoGui.ACCENT, 0.6f);
        }
        if (end < types.size()) {
            NovaWidgets.scaledText(g, font, Component.literal("\u25BC"), imageWidth - 7, LIST_Y + (ModuleScroll.VISIBLE - 1) * ROW + 4, 6, PikoGui.ACCENT, 0.6f);
        }
        String problem = menu.installProblem();
        if (problem != null && !menu.module().isEmpty()) {
            g.drawWordWrap(font, Component.translatable(problem), 26, 96, 140, 0xFFFF6A6A);
        }
    }
}

package fr.pikofarm.client;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.pikofarm.machine.computer.ResearchComputerMenu;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchNode;
import fr.pikofarm.research.ResearchTree;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * L'ordinateur de recherche : l'arbre des recherches, deplacable a la souris et zoomable a la molette ; les liens s'animent vers une
 * recherche accessible, la recherche en cours se remplit. Une infobulle donne le texte et le cout d'un noeud ; on choisit un noeud et
 * le bouton Lancer le demarre.
 */
public class ResearchComputerScreen extends FarmScreen<ResearchComputerMenu> {
    private static final int AREA_X = 30, AREA_Y = 16, AREA_W = 140, AREA_H = 90, NODE = 20, STEP_X = 44, STEP_Y = 28;
    private static final int LAUNCH_X = 126, LAUNCH_Y = 110, LAUNCH_W = 44, LAUNCH_H = 14;
    private final List<ResearchNode> nodes = ResearchTree.nodes();
    private final ItemStack[] icons;
    private final Component[] titles;
    private float panX = 14, panY = 6, zoom = 1;
    private int selected = -1;
    private boolean panning;
    private final Component launch = Component.translatable("gui.pikofarm.research.launch");
    private Component data = Component.empty();
    private int shownData = -1;

    public ResearchComputerScreen(ResearchComputerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, false);
        imageHeight = 166 + ResearchComputerMenu.INVENTORY_OFFSET;
        inventoryLabelY = imageHeight - 94;
        titleLabelX = 30;
        inventoryLabel = false;
        energyAt(8, 98, 12, 26);
        icons = new ItemStack[nodes.size()];
        titles = new Component[nodes.size()];
        for (int i = 0; i < nodes.size(); i++) {
            titles[i] = Component.translatable(nodes.get(i).titleKey());
            icons[i] = new ItemStack(switch (nodes.get(i).id()) {
                case ResearchTree.ANALYSIS -> FarmBlocks.SPECTROMETER.get().asItem();
                case ResearchTree.DNA_EXTRACTION -> FarmItems.DNA_VIAL.get();
                case ResearchTree.BASIC_SYNTHESIS -> FarmBlocks.SYNTHESIZER.get().asItem();
                default -> Items.REDSTONE;
            });
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        int value = menu.value(FarmGuiValues.RESEARCH_DATA);
        if (value != shownData) {
            shownData = value;
            data = Component.translatable("gui.pikofarm.research.data", PikoGui.grouped(value));
        }
    }

    private boolean known(int i) {
        return (menu.value(FarmGuiValues.RESEARCH_KNOWN) & (1 << i)) != 0;
    }

    private boolean reachable(int i) {
        for (String parent : nodes.get(i).parents()) {
            if (!known(ResearchTree.index(parent))) {
                return false;
            }
        }
        return true;
    }

    private float nodeX(int i) {
        return leftPos + AREA_X + panX + nodes.get(i).x() * STEP_X * zoom;
    }

    private float nodeY(int i) {
        return topPos + AREA_Y + panY + nodes.get(i).y() * STEP_Y * zoom;
    }

    private int nodeAt(double mouseX, double mouseY) {
        if (!isHovering(AREA_X, AREA_Y, AREA_W, AREA_H, mouseX, mouseY)) {
            return -1;
        }
        for (int i = 0; i < nodes.size(); i++) {
            float x = nodeX(i), y = nodeY(i), size = NODE * zoom;
            if (mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int ax = leftPos + AREA_X, ay = topPos + AREA_Y;
        PikoGui.field(g, ax, ay, AREA_W, AREA_H);
        long time = gameTime();
        int current = menu.value(FarmGuiValues.RESEARCH_CURRENT) - 1;
        float done = progressFraction(partialTick);
        float half = NODE * zoom / 2;
        g.enableScissor(ax + 1, ay + 1, ax + AREA_W - 1, ay + AREA_H - 1);
        // les liens : un coude de chaque parent vers l'enfant ; vers une recherche accessible, des points magenta y coulent
        for (int i = 0; i < nodes.size(); i++) {
            for (String parent : nodes.get(i).parents()) {
                int p = ResearchTree.index(parent);
                int x1 = Math.round(nodeX(p) + half * 2), y1 = Math.round(nodeY(p) + half);
                int x2 = Math.round(nodeX(i)), y2 = Math.round(nodeY(i) + half);
                int mid = (x1 + x2) / 2;
                int color = known(i) ? MAGENTA : reachable(i) ? 0xFF8A93A6 : 0xFF414758;
                g.fill(x1, y1, mid + 1, y1 + 1, color);
                g.fill(mid, Math.min(y1, y2), mid + 1, Math.max(y1, y2) + 1, color);
                g.fill(mid, y2, x2, y2 + 1, color);
                if (!known(i) && reachable(i) && !still()) {
                    int length = (mid - x1) + Math.abs(y2 - y1) + (x2 - mid);
                    for (int dot = 0; dot < 3; dot++) {
                        float t = ((time + partialTick) * 0.8f + dot * length / 3f) % Math.max(1, length);
                        int dx, dy;
                        if (t < mid - x1) {
                            dx = x1 + Math.round(t);
                            dy = y1;
                        } else if (t < mid - x1 + Math.abs(y2 - y1)) {
                            dx = mid;
                            dy = y1 + Math.round((t - (mid - x1)) * Math.signum(y2 - y1));
                        } else {
                            dx = mid + Math.round(t - (mid - x1) - Math.abs(y2 - y1));
                            dy = y2;
                        }
                        g.fill(dx - 1, dy - 1, dx + 1, dy + 1, MAGENTA_LIGHT);
                    }
                }
            }
        }
        // les noeuds
        for (int i = 0; i < nodes.size(); i++) {
            int x = Math.round(nodeX(i)), y = Math.round(nodeY(i)), size = Math.round(NODE * zoom);
            boolean known = known(i), reachable = reachable(i);
            int border = known ? MAGENTA : i == selected ? MAGENTA_LIGHT : reachable ? 0xFF8A93A6 : 0xFF323C46;
            if (!known && reachable && i != selected && !still()) {
                border = PikoAnimations.lerpColor(0xFF6E788C, MAGENTA_LIGHT, PikoAnimations.pulse(time, partialTick, 40));
            }
            g.fill(x, y, x + size, y + size, border);
            g.fill(x + 1, y + 1, x + size - 1, y + size - 1, known ? 0xFF3A1430 : 0xFF161B24);
            if (i == current) {
                int filled = Math.round((size - 2) * done);
                g.fill(x + 1, y + size - 1 - filled, x + size - 1, y + size - 1, 0x80E24FA6);
            }
            g.pose().pushPose();
            g.pose().translate(x + size / 2f, y + size / 2f, 0);
            g.pose().scale(zoom, zoom, 1);
            g.renderItem(icons[i], -8, -8);
            g.pose().popPose();
        }
        g.disableScissor();
        small(g, data, ax + 3, ay + AREA_H - 7, MAGENTA_LIGHT, 0.6f);
        boolean canLaunch = selected >= 0 && !known(selected) && reachable(selected) && current < 0;
        boolean hovered = isHovering(LAUNCH_X, LAUNCH_Y, LAUNCH_W, LAUNCH_H, mouseX, mouseY);
        PikoGui.button(g, leftPos + LAUNCH_X, topPos + LAUNCH_Y, LAUNCH_W, LAUNCH_H, canLaunch, hovered && canLaunch);
        g.drawString(font, launch, leftPos + LAUNCH_X + (LAUNCH_W - font.width(launch)) / 2, topPos + LAUNCH_Y + 3,
                canLaunch ? PikoGui.TEXT : PikoGui.TEXT_DIM, false);
        if (selected >= 0) {
            small(g, titles[selected], leftPos + 30, topPos + LAUNCH_Y + 4, MAGENTA_LIGHT, 0.75f);
        }
    }

    @Override
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        int i = nodeAt(mouseX, mouseY);
        if (i < 0) {
            return false;
        }
        ResearchNode node = nodes.get(i);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(node.titleKey()).withColor(MAGENTA_LIGHT));
        lines.add(Component.translatable(node.textKey()));
        if (node.dataCost() > 0) {
            lines.add(Component.translatable("gui.pikofarm.research.cost", PikoGui.grouped(node.dataCost())).withColor(PikoGui.TEXT_DIM));
        }
        for (var ingredient : node.items()) {
            ItemStack[] options = ingredient.ingredient().getItems();
            if (options.length > 0) {
                lines.add(Component.translatable(node.consumesItems() ? "gui.pikofarm.research.consumes" : "gui.pikofarm.research.deposit",
                        ingredient.count(), options[0].getHoverName()).withColor(PikoGui.TEXT_DIM));
            }
        }
        String state = known(i) ? "done" : menu.value(FarmGuiValues.RESEARCH_CURRENT) - 1 == i ? "running" : reachable(i) ? "available" : "locked";
        lines.add(Component.translatable("gui.pikofarm.research.state." + state).withColor(known(i) ? MAGENTA : PikoGui.TEXT_DIM));
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) {
            wrapped.addAll(font.split(line, 180));
        }
        g.renderTooltip(font, wrapped, mouseX, mouseY);
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int i = nodeAt(mouseX, mouseY);
            if (i >= 0) {
                selected = i;
                return true;
            }
            if (selected >= 0 && isHovering(LAUNCH_X, LAUNCH_Y, LAUNCH_W, LAUNCH_H, mouseX, mouseY)) {
                press(selected);
                return true;
            }
            if (isHovering(AREA_X, AREA_Y, AREA_W, AREA_H, mouseX, mouseY)) {
                panning = true;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (panning) {
            // la derniere colonne et la derniere ligne de l'arbre restent atteignables a tous les zooms (la colonne 4)
            int columns = nodes.stream().mapToInt(ResearchNode::x).max().orElse(3), rows = nodes.stream().mapToInt(ResearchNode::y).max().orElse(3);
            panX = Math.max(-STEP_X * zoom * Math.max(3, columns), Math.min(AREA_W - 10, panX + (float) dragX));
            panY = Math.max(-STEP_Y * zoom * Math.max(3, rows), Math.min(AREA_H - 10, panY + (float) dragY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        panning = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isHovering(AREA_X, AREA_Y, AREA_W, AREA_H, mouseX, mouseY)) {
            zoom = Math.max(0.6f, Math.min(1.6f, zoom + (float) scrollY * 0.1f));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}

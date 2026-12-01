package fr.pikofarm.client;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.piko.api.machine.MachineTier;
import fr.pikofarm.logic.FactoryMath;
import fr.pikofarm.machine.factory.UniversalFactoryBlockEntity;
import fr.pikofarm.machine.factory.UniversalFactoryMenu;
import fr.pikofarm.registry.FarmGuiValues;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/**
 * L'usine universelle : seize lignes en deux colonnes. Chacune a sa fiole filtre, un temoin (vert qui se remplit : produit ; gris :
 * atteint ; rouge : il manque la matiere, le catalyseur, l'energie ou la place), le nombre dans le reseau sur la consigne, et deux boutons
 * + et - (clic : 1, maj : 64, ctrl : 1 000). A gauche, l'energie ; sur la ligne de l'inventaire, ce que fait l'usine.
 */
public class UniversalFactoryScreen extends FarmScreen<UniversalFactoryMenu> {
    public static final int GREEN = 0xFF5FD068, GREEN_DEEP = 0xFF24502A;
    private static final int LAMP_X = 19, LAMP_W = 2;
    private static final int TEXT_X = 23, TEXT_W = 39;
    private static final int BUTTON_X = 63, BUTTON_W = 10, BUTTON_H = 8;

    public UniversalFactoryScreen(UniversalFactoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, false);
        imageHeight = 166 + UniversalFactoryMenu.INVENTORY_OFFSET;
        inventoryLabelY = imageHeight - 94;
        energyAt(7, UniversalFactoryMenu.ROW_Y, 10, UniversalFactoryMenu.ROWS * UniversalFactoryMenu.ROW_H);
    }

    /** Le palier ne se dit pas : l'usine n'en a qu'un (ses coeurs stellaires). */
    @Override
    protected MachineTier tier() {
        return MachineTier.BASE;
    }

    private UniversalFactoryBlockEntity factory() {
        return menu.machine();
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        UniversalFactoryBlockEntity factory = factory();
        float scale = PikoGui.snapScale(0.75f, PikoGui.guiScale());
        for (int order = 0; order < FactoryMath.ORDERS; order++) {
            int x = leftPos + UniversalFactoryMenu.rowX(order), y = topPos + UniversalFactoryMenu.rowY(order);
            int status = factory.orderStatus(order);
            lamp(g, x + LAMP_X, y + 2, status, factory.orderProgress(order), partialTick);
            boolean set = factory.target(order) > 0 && !menu.getSlot(order).getItem().isEmpty();
            int color = set ? PikoGui.TEXT : PikoGui.TEXT_DIM;
            text(g, number(factory.count(order), scale, ""), x + TEXT_X, y + 2, color, scale);
            text(g, number(factory.target(order), scale, "/ "), x + TEXT_X, y + 10, PikoGui.TEXT_DIM, scale);
            button(g, x + BUTTON_X, y + 1, "+", mouseX, mouseY);
            button(g, x + BUTTON_X, y + 9, "-", mouseX, mouseY);
        }
    }

    /** Le temoin d'une consigne : il se remplit de vert a mesure de l'objet en cours, gris atteint, rouge (qui bat) quand il manque. */
    private void lamp(GuiGraphics g, int x, int y, int status, float done, float partialTick) {
        int h = 14;
        g.fill(x, y, x + LAMP_W, y + h, 0xFF1A1D22);
        switch (status) {
            case UniversalFactoryBlockEntity.ORDER_PRODUCING -> {
                g.fill(x, y, x + LAMP_W, y + h, GREEN_DEEP);
                int filled = Math.max(1, Math.round(h * done));
                g.fill(x, y + h - filled, x + LAMP_W, y + h, GREEN);
            }
            case UniversalFactoryBlockEntity.ORDER_REACHED -> g.fill(x, y, x + LAMP_W, y + h, 0xFF7A808C);
            case UniversalFactoryBlockEntity.ORDER_NO_MATTER, UniversalFactoryBlockEntity.ORDER_NO_CATALYST, UniversalFactoryBlockEntity.ORDER_NO_ENERGY,
                    UniversalFactoryBlockEntity.ORDER_NETWORK_FULL, UniversalFactoryBlockEntity.ORDER_UNKNOWN -> {
                float pulse = still() ? 1 : PikoAnimations.pulse(gameTime(), partialTick, 24);
                g.fill(x, y, x + LAMP_W, y + h, PikoAnimations.lerpColor(0xFF5A1E1E, PikoGui.RED, pulse));
            }
            case UniversalFactoryBlockEntity.ORDER_WAITING -> g.fill(x, y + h - 2, x + LAMP_W, y + h, 0xFF7A808C);
            default -> {}
        }
    }

    /** Un nombre groupe (« 10 000 ») s'il tient dans la ligne a cette echelle, abrege (« 10.0k ») sinon. */
    private Component number(long value, float scale, String prefix) {
        String full = prefix + PikoGui.grouped(value);
        return Component.literal(font.width(full) * scale <= TEXT_W ? full : prefix + PikoGui.shortCount(value));
    }

    private void text(GuiGraphics g, Component text, int x, int y, int color, float scale) {
        small(g, text, PikoGui.snapToPixel(x, PikoGui.guiScale()), PikoGui.snapToPixel(y, PikoGui.guiScale()), color, scale);
    }

    private void button(GuiGraphics g, int x, int y, String label, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX < x + BUTTON_W && mouseY >= y && mouseY < y + BUTTON_H;
        PikoGui.button(g, x, y, BUTTON_W, BUTTON_H, true, hovered);
        g.drawString(font, label, x + (BUTTON_W - font.width(label)) / 2 + 1, y, hovered ? MAGENTA_LIGHT : PikoGui.TEXT, false);
    }

    /** Ce que fait l'usine, a droite de la ligne de l'inventaire, reduit s'il touchait le mot « Inventaire ». */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        Component state = stateText();
        int width = font.width(state);
        int room = imageWidth - 8 - (inventoryLabelX + font.width(playerInventoryTitle) + 6);
        float scale = Math.min(1, room / (float) Math.max(1, width));
        int color = switch (menu.value(FarmGuiValues.FACTORY_STATE)) {
            case UniversalFactoryBlockEntity.STATE_WORKING -> GREEN;
            case UniversalFactoryBlockEntity.STATE_IDLE -> PikoGui.TEXT_DIM;
            default -> PikoGui.RED;
        };
        small(g, state, imageWidth - 8 - width * scale, inventoryLabelY + 4 * (1 - scale), color, scale);
    }

    private Component stateText() {
        String key = switch (menu.value(FarmGuiValues.FACTORY_STATE)) {
            case UniversalFactoryBlockEntity.STATE_WORKING -> "working";
            case UniversalFactoryBlockEntity.STATE_UNFORMED -> "unformed";
            case UniversalFactoryBlockEntity.STATE_NO_NETWORK -> "no_network";
            case UniversalFactoryBlockEntity.STATE_RESEARCH -> "research";
            case UniversalFactoryBlockEntity.STATE_NO_ENERGY -> "no_energy";
            default -> "idle";
        };
        return Component.translatable("gui.pikofarm.factory." + key);
    }

    private static Component orderText(int status) {
        String key = switch (status) {
            case UniversalFactoryBlockEntity.ORDER_PRODUCING -> "producing";
            case UniversalFactoryBlockEntity.ORDER_REACHED -> "reached";
            case UniversalFactoryBlockEntity.ORDER_NO_MATTER -> "no_matter";
            case UniversalFactoryBlockEntity.ORDER_NO_CATALYST -> "no_catalyst";
            case UniversalFactoryBlockEntity.ORDER_NO_ENERGY -> "no_energy";
            case UniversalFactoryBlockEntity.ORDER_NETWORK_FULL -> "network_full";
            case UniversalFactoryBlockEntity.ORDER_UNKNOWN -> "unknown";
            case UniversalFactoryBlockEntity.ORDER_WAITING -> "waiting";
            default -> "off";
        };
        ChatFormatting color = switch (status) {
            case UniversalFactoryBlockEntity.ORDER_PRODUCING -> ChatFormatting.GREEN;
            case UniversalFactoryBlockEntity.ORDER_REACHED, UniversalFactoryBlockEntity.ORDER_OFF, UniversalFactoryBlockEntity.ORDER_WAITING -> ChatFormatting.GRAY;
            default -> ChatFormatting.RED;
        };
        return Component.translatable("gui.pikofarm.factory.order." + key).withStyle(color);
    }

    @Override
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        UniversalFactoryBlockEntity factory = factory();
        // le titre : ce que fait l'usine, et son premier defaut quand elle est defaite
        if (isHovering(titleLabelX, titleLabelY - 1, imageWidth - 2 * titleLabelX, 10, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>(List.of(stateText()));
            factory.defect().ifPresent(d -> lines.add(d.copy().withStyle(ChatFormatting.GRAY)));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return true;
        }
        for (int order = 0; order < FactoryMath.ORDERS; order++) {
            int x = UniversalFactoryMenu.rowX(order), y = UniversalFactoryMenu.rowY(order);
            if (isHovering(x + BUTTON_X, y + 1, BUTTON_W, 2 * BUTTON_H, mouseX, mouseY)) {
                g.renderComponentTooltip(font, List.of(Component.translatable("gui.pikofarm.factory.order.help").withStyle(ChatFormatting.GRAY)),
                        mouseX, mouseY);
                return true;
            }
            if (isHovering(x + LAMP_X - 1, y, BUTTON_X - LAMP_X, UniversalFactoryMenu.ROW_H, mouseX, mouseY)) {
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable("gui.pikofarm.factory.order.count", PikoGui.grouped(factory.count(order))));
                lines.add(Component.translatable("gui.pikofarm.factory.order.target", PikoGui.grouped(factory.target(order)))
                        .withStyle(ChatFormatting.GRAY));
                lines.add(orderText(factory.orderStatus(order)));
                lines.add(Component.translatable("gui.pikofarm.factory.order.help").withStyle(ChatFormatting.DARK_GRAY));
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int step = FactoryMath.step(Screen.hasShiftDown(), Screen.hasControlDown());
            for (int order = 0; order < FactoryMath.ORDERS; order++) {
                int x = UniversalFactoryMenu.rowX(order) + BUTTON_X, y = UniversalFactoryMenu.rowY(order);
                int delta = isHovering(x, y + 1, BUTTON_W, BUTTON_H, mouseX, mouseY) ? step
                        : isHovering(x, y + 9, BUTTON_W, BUTTON_H, mouseX, mouseY) ? -step : 0;
                if (delta != 0) {
                    press(UniversalFactoryBlockEntity.button(order, delta));
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

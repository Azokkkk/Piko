package fr.pikofarm.client;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.pikofarm.machine.fabricator.PikoFabricatorBlockEntity;
import fr.pikofarm.machine.fabricator.PikoFabricatorMenu;
import fr.pikofarm.registry.FarmGuiValues;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * Le fabricateur Piko : au milieu, une sphere doree qui se remplit a mesure du cycle, et trois eclats qui tournent autour ;
 * dessous, l'energie du cycle. Defait, il dit son premier defaut ; il dit aussi la matiere ou le catalyseur qui manque.
 */
public class PikoFabricatorScreen extends FarmScreen<PikoFabricatorMenu> {
    public static final int GOLD = 0xFFF8D04A, GOLD_LIGHT = 0xFFFFE89A, GOLD_DEEP = 0xFFA8740C, GOLD_RGB = 0xF8D04A;
    private static final int FIELD_X = 84, FIELD_Y = 15, FIELD_W = 44, FIELD_H = 42;
    private static final int RADIUS = 13, SPARKS = 3;

    public PikoFabricatorScreen(PikoFabricatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int fx = leftPos + FIELD_X, fy = topPos + FIELD_Y;
        PikoGui.field(g, fx, fy, FIELD_W, FIELD_H);
        int state = menu.value(FarmGuiValues.FABRICATOR_STATE);
        float done = progressFraction(partialTick);
        int cx = fx + FIELD_W / 2, cy = fy + FIELD_H / 2;
        // la sphere : un disque sombre ligne par ligne, qui se remplit d'or depuis le bas avec le cycle
        int filled = Math.round(2 * RADIUS * PikoAnimations.ease(done));
        for (int dy = -RADIUS; dy < RADIUS; dy++) {
            int half = (int) Math.sqrt(RADIUS * RADIUS - (dy + 0.5f) * (dy + 0.5f));
            boolean gold = RADIUS - 1 - dy < filled;
            g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, gold ? (dy < -RADIUS / 3 ? GOLD_LIGHT : GOLD) : 0xFF2A2418);
        }
        g.fill(cx - RADIUS / 2, cy - RADIUS / 2, cx - RADIUS / 2 + 3, cy - RADIUS / 2 + 2, 0x66FFFFFF);
        // trois eclats qui tournent autour, plus vite au travail
        float phase = still() ? 0 : (gameTime() + partialTick) * (state == PikoFabricatorBlockEntity.STATE_WORKING ? 0.15f : 0.03f);
        for (int i = 0; i < SPARKS; i++) {
            float angle = phase + i * Mth.TWO_PI / SPARKS;
            int sx = Math.round(cx + Mth.cos(angle) * (RADIUS + 5)), sy = Math.round(cy + Mth.sin(angle) * (RADIUS + 5) * 0.45f);
            g.fill(sx - 1, sy - 1, sx + 1, sy + 1, GOLD_DEEP);
        }
        if (state == PikoFabricatorBlockEntity.STATE_WORKING) {
            float glow = still() ? 1 : PikoAnimations.pulse(gameTime(), partialTick, 24);
            PikoGui.glow(g, fx, fy, FIELD_W, FIELD_H, GOLD_RGB, 0.35f + 0.65f * glow);
        } else if (state > PikoFabricatorBlockEntity.STATE_WORKING) {
            g.fill(fx + 1, fy + FIELD_H - 3, fx + FIELD_W - 1, fy + FIELD_H - 1, PikoGui.RED);
        }
        g.fill(fx, fy + FIELD_H, fx + Math.round(FIELD_W * done), fy + FIELD_H + 1, GOLD);
        // l'energie du cycle : « 50 000 FE/t »
        int cost = menu.value(FarmGuiValues.CHAMBER_COST);
        if (cost > 0) {
            Component line = Component.translatable("gui.pikofarm.fabricator.energy", PikoGui.grouped(cost));
            small(g, line, fx + (FIELD_W - font.width(line) * 0.5f) / 2, fy + FIELD_H + 4, PikoGui.TEXT, 0.5f);
        }
    }

    @Override
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (isHovering(FIELD_X, FIELD_Y, FIELD_W, FIELD_H + 8, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>(List.of(stateText()));
            menu.machine().defect().ifPresent(d -> lines.add(d.copy().withStyle(ChatFormatting.GRAY)));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return true;
        }
        return false;
    }

    private Component stateText() {
        int state = menu.value(FarmGuiValues.FABRICATOR_STATE);
        if (state == PikoFabricatorBlockEntity.STATE_NO_CATALYST) {
            int catalyst = menu.value(FarmGuiValues.CATALYST);
            Component name = catalyst > 0 ? BuiltInRegistries.ITEM.byId(catalyst - 1).getDescription()
                    : Component.translatable("item.pikofarm.quantum_catalyst");
            return Component.translatable("gui.pikofarm.fabricator.no_catalyst", name);
        }
        if (state == PikoFabricatorBlockEntity.STATE_NO_MATTER) {
            return Component.translatable("gui.pikofarm.fabricator.no_matter", menu.value(FarmGuiValues.MATTER));
        }
        if (state == PikoFabricatorBlockEntity.STATE_WORKING && menu.value(FarmGuiValues.FABRICATOR_KIND) == PikoFabricatorBlockEntity.KIND_PIKOIUM) {
            return Component.translatable("gui.pikofarm.fabricator.working_pikoium");
        }
        String key = switch (state) {
            case PikoFabricatorBlockEntity.STATE_WORKING -> "working";
            case PikoFabricatorBlockEntity.STATE_UNFORMED -> "unformed";
            case PikoFabricatorBlockEntity.STATE_NO_RECIPE -> "no_recipe";
            case PikoFabricatorBlockEntity.STATE_RESEARCH -> "research";
            case PikoFabricatorBlockEntity.STATE_NO_BOTTLE -> "no_bottle";
            case PikoFabricatorBlockEntity.STATE_OUTPUT_FULL -> "output_full";
            default -> "idle";
        };
        return Component.translatable("gui.pikofarm.fabricator." + key);
    }
}

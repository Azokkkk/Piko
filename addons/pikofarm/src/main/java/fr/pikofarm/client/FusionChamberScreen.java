package fr.pikofarm.client;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.chamber.FusionChamberBlockEntity;
import fr.pikofarm.machine.chamber.FusionChamberMenu;
import fr.pikofarm.machine.module.ModuleKind;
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
 * La chambre de fusion : au milieu, deux brins d'ADN qui se rapprochent et se rejoignent a mesure du cycle ; dessous, la puissance des
 * coeurs contre l'energie de la recette. Defaite, la chambre dit son premier defaut ; une mutation dit sa chance et le module qui
 * manque.
 */
public class FusionChamberScreen extends FarmScreen<FusionChamberMenu> {
    private static final int CHAMBER_X = 84, CHAMBER_Y = 15, CHAMBER_W = 44, CHAMBER_H = 42;
    private static final int BEADS = 9;

    public FusionChamberScreen(FusionChamberMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int cx = leftPos + CHAMBER_X, cy = topPos + CHAMBER_Y;
        PikoGui.field(g, cx, cy, CHAMBER_W, CHAMBER_H);
        int state = menu.value(FarmGuiValues.CHAMBER_STATE);
        float done = progressFraction(partialTick);
        float phase = still() ? 0 : (gameTime() + partialTick) * 0.12f;
        // deux brins, un de chaque cote, qui viennent au milieu avec le cycle
        float gap = (CHAMBER_W / 2f - 11) * (1 - PikoAnimations.ease(done));
        for (int side = -1; side <= 1; side += 2) {
            float axis = cx + CHAMBER_W / 2f + side * (gap + 3);
            for (int i = 0; i < BEADS; i++) {
                float y = cy + 4 + i * (CHAMBER_H - 8) / (BEADS - 1f);
                float swing = Mth.sin(phase + i * 0.7f) * 3;
                int x1 = Math.round(axis + swing), x2 = Math.round(axis - swing);
                int yy = Math.round(y);
                g.fill(x1, yy, x1 + 2, yy + 2, MAGENTA_LIGHT);
                g.fill(x2, yy, x2 + 2, yy + 2, MAGENTA);
                if (i % 2 == 0) {
                    g.fill(Math.min(x1, x2) + 2, yy, Math.max(x1, x2), yy + 1, MAGENTA_DEEP);
                }
            }
        }
        if (state == FusionChamberBlockEntity.STATE_WORKING) {
            float glow = still() ? 1 : PikoAnimations.pulse(gameTime(), partialTick, 24);
            PikoGui.glow(g, cx, cy, CHAMBER_W, CHAMBER_H, MAGENTA_RGB, 0.35f + 0.65f * glow);
        } else if (state > FusionChamberBlockEntity.STATE_WORKING) {
            g.fill(cx + 1, cy + CHAMBER_H - 3, cx + CHAMBER_W - 1, cy + CHAMBER_H - 1, PikoGui.RED);
        }
        g.fill(cx, cy + CHAMBER_H, cx + Math.round(CHAMBER_W * done), cy + CHAMBER_H + 1, MAGENTA);
        // l'energie de la recette contre la puissance des coeurs : « 2 000 / 2 000 FE/t », en rouge si les coeurs sont trop faibles
        int power = menu.value(FarmGuiValues.CHAMBER_POWER), cost = menu.value(FarmGuiValues.CHAMBER_COST);
        Component line = Component.translatable("gui.pikofarm.chamber.energy", PikoGui.grouped(cost), PikoGui.grouped(power));
        small(g, line, cx + (CHAMBER_W - font.width(line) * 0.5f) / 2, cy + CHAMBER_H + 4, cost > power ? PikoGui.RED : PikoGui.TEXT, 0.5f);
    }

    @Override
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (isHovering(CHAMBER_X, CHAMBER_Y, CHAMBER_W, CHAMBER_H + 8, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>(List.of(stateText()));
            menu.machine().defect().ifPresent(d -> lines.add(d.copy().withStyle(ChatFormatting.GRAY)));
            if (menu.value(FarmGuiValues.CHAMBER_KIND) == FusionChamberBlockEntity.KIND_MUTATION) {
                // une mutation peut rater : sa chance, que les modules de stabilite relevent
                lines.add(Component.translatable("gui.pikofarm.chamber.chance", menu.value(FarmGuiValues.CHAMBER_CHANCE))
                        .withStyle(ChatFormatting.GRAY));
            }
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return true;
        }
        return false;
    }

    private Component stateText() {
        int state = menu.value(FarmGuiValues.CHAMBER_STATE);
        if (state == FusionChamberBlockEntity.STATE_NO_CATALYST) {
            int catalyst = menu.value(FarmGuiValues.CATALYST);
            Component name = catalyst > 0 ? BuiltInRegistries.ITEM.byId(catalyst - 1).getDescription()
                    : Component.translatable("item.pikofarm.carbon_catalyst");
            return Component.translatable("gui.pikofarm.chamber.no_catalyst", name);
        }
        if (state == FusionChamberBlockEntity.STATE_MODULE) {
            // « Module de pression : 1/2 »
            ModuleKind[] kinds = ModuleKind.values();
            ModuleKind lacking = kinds[Mth.clamp(menu.value(FarmGuiValues.CHAMBER_MODULE), 0, kinds.length - 1)];
            Component name = BuiltInRegistries.ITEM.get(PikoFarm.id(lacking.getSerializedName() + "_module")).getDescription();
            return Component.translatable("gui.pikofarm.chamber.module", name, menu.value(FarmGuiValues.CHAMBER_MODULE_HAVE),
                    menu.value(FarmGuiValues.CHAMBER_MODULE_NEED));
        }
        if (state == FusionChamberBlockEntity.STATE_RESEARCH && menu.value(FarmGuiValues.CHAMBER_KIND) == FusionChamberBlockEntity.KIND_MUTATION) {
            return Component.translatable("gui.pikofarm.chamber.research_mutation");
        }
        String key = switch (state) {
            case FusionChamberBlockEntity.STATE_WORKING -> "working";
            case FusionChamberBlockEntity.STATE_UNFORMED -> "unformed";
            case FusionChamberBlockEntity.STATE_NO_RECIPE -> "no_recipe";
            case FusionChamberBlockEntity.STATE_QUALITY -> "quality";
            case FusionChamberBlockEntity.STATE_RESEARCH -> "research";
            case FusionChamberBlockEntity.STATE_POWER -> "power";
            case FusionChamberBlockEntity.STATE_NO_BOTTLE -> "no_bottle";
            case FusionChamberBlockEntity.STATE_OUTPUT_FULL -> "output_full";
            case FusionChamberBlockEntity.STATE_WASTE_FULL -> "waste_full";
            default -> "idle";
        };
        return Component.translatable("gui.pikofarm.chamber." + key);
    }
}

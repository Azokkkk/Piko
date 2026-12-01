package fr.pikofarm.client;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.piko.api.client.SmoothValue;
import fr.pikofarm.dna.DnaKind;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.TextFit;
import fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity;
import fr.pikofarm.machine.synthesizer.SynthesizerMenu;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.resource.ResourceCatalog;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static fr.pikofarm.machine.synthesizer.SynthesizerLayout.*;

/**
 * Le synthetiseur : la reserve de matiere en liquide qui ondule, la ressource qui prend forme dans la chambre a mesure du cycle, et sous
 * la machine la bande de la cible (une fiole posee, ou l'ADN choisi dans le reseau par ses deux fleches) : l'objet et son nom en taille
 * normale, reduit a 0,75 puis coupe seulement s'il est trop long ; le nom entier et sa source sont dans l'infobulle.
 */
public class SynthesizerScreen extends FarmScreen<SynthesizerMenu> {
    private final SmoothValue matter;
    /** La cible et ce qui s'en dessine, refaits seulement quand elle change. */
    private Optional<ResourceLocation> shownTarget = Optional.empty();
    private boolean shownFromVial;
    private boolean targetReady;
    private Component fullName = Component.empty();
    private Component name = Component.empty();
    private float nameScale = 1;
    private ItemStack icon = ItemStack.EMPTY;
    private boolean fromVial;

    public SynthesizerScreen(SynthesizerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, true);
        imageHeight = 166 + INVENTORY_OFFSET;
        inventoryLabelY = imageHeight - 94;
        energyAt(ENERGY_X, ENERGY_Y, ENERGY_W, ENERGY_H);
        matter = smooth(FarmGuiValues.MATTER, 0.4f, false);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        ItemStack vial = menu.getSlot(SynthesizerBlockEntity.VIAL).getItem();
        Optional<ResourceLocation> fromSlot = DnaVialItem.dna(vial).map(dna -> dna.resource());
        fromVial = fromSlot.isPresent();
        Optional<ResourceLocation> target = fromSlot.or(() -> menu.machine().selected());
        if (targetReady && target.equals(shownTarget) && fromVial == shownFromVial) {
            return;
        }
        targetReady = true;
        shownTarget = target;
        shownFromVial = fromVial;
        fullName = target.map(DnaKind::resourceName).orElse(Component.translatable("gui.pikofarm.synthesis.none"));
        // l'objet de la matiere ; une matiere que ce monde ne sait pas produire montre une fiole
        icon = target.map(resource -> ResourceCatalog.get().product(resource)).map(product -> product.isEmpty()
                ? new ItemStack(FarmItems.DNA_VIAL.get()) : product.copyWithCount(1)).orElse(ItemStack.EMPTY);
        int room = icon.isEmpty() ? NAME_W - 8 : NAME_ROOM;
        TextFit.Line fit = TextFit.line(font.width(fullName), room);
        nameScale = fit.scale();
        name = fit.cut() ? Component.literal(PikoGui.ellipsize(font, fullName, (int) (room / fit.scale())).getString())
                : fullName;
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        long time = gameTime();
        // la reserve de matiere : un liquide gris violace, sa surface ondule
        int gx = leftPos + GAUGE_X, gy = topPos + GAUGE_Y;
        PikoGui.field(g, gx, gy, GAUGE_W, GAUGE_H);
        float level = Math.min(1, matter.get(partialTick) / SynthesizerBlockEntity.MATTER_RESERVE) * (GAUGE_H - 2);
        float phase = still() ? 0 : (time + partialTick) * 0.25f;
        for (int column = 0; column < GAUGE_W - 2; column++) {
            float wave = level > 1 ? (float) Math.sin(phase + column * 0.9f) * 0.8f : 0;
            int top = Math.round(gy + GAUGE_H - 1 - level + wave);
            int bottom = gy + GAUGE_H - 1;
            if (top < bottom) {
                g.fill(gx + 1 + column, Math.max(gy + 1, top), gx + 2 + column, bottom, 0xFF62546F);
                g.fill(gx + 1 + column, Math.max(gy + 1, top), gx + 2 + column, Math.max(gy + 1, top) + 1, 0xFFFF9AD2);
            }
        }
        // la chambre : la ressource grandit avec le cycle
        int cx = leftPos + CHAMBER_X, cy = topPos + CHAMBER_Y;
        PikoGui.field(g, cx, cy, CHAMBER_W, CHAMBER_H);
        int state = menu.value(FarmGuiValues.SYNTHESIS_STATE);
        ItemStack product = menu.machine().shown();
        float done = progressFraction(partialTick);
        if (!product.isEmpty()) {
            float size = state == SynthesizerBlockEntity.STATE_WORKING ? 0.4f + 1.2f * PikoAnimations.ease(done) : 0.8f;
            g.pose().pushPose();
            g.pose().translate(cx + CHAMBER_W / 2f, cy + CHAMBER_H / 2f, 100);
            g.pose().scale(size, size, size);
            g.renderItem(product, -8, -8);
            g.pose().popPose();
        }
        if (state == SynthesizerBlockEntity.STATE_WORKING) {
            float glow = still() ? 1 : PikoAnimations.pulse(time, partialTick, 24);
            PikoGui.glow(g, cx, cy, CHAMBER_W, CHAMBER_H, MAGENTA_RGB, 0.35f + 0.65f * glow);
        } else if (state > SynthesizerBlockEntity.STATE_WORKING) {
            g.fill(cx + 1, cy + CHAMBER_H - 3, cx + CHAMBER_W - 1, cy + CHAMBER_H - 1, PikoGui.RED);
        }
        g.fill(cx, cy + CHAMBER_H + 0, cx + Math.round(CHAMBER_W * done), cy + CHAMBER_H + 1, MAGENTA);
        // la bande de la cible : les fleches dorment quand une fiole est posee (elle passe avant le reseau)
        arrow(g, PREV_X, "<", mouseX, mouseY);
        arrow(g, NEXT_X, ">", mouseX, mouseY);
        int nx = leftPos + NAME_X, ny = topPos + BAND_Y;
        PikoGui.field(g, nx, ny, NAME_W, BAND_H);
        if (icon.isEmpty()) {
            // sans cible : le texte gris, centre
            small(g, name, nx + (NAME_W - font.width(name) * nameScale) / 2, ny + (BAND_H - 8 * nameScale) / 2, PikoGui.TEXT_DIM, nameScale);
        } else {
            g.renderItem(icon, nx + 2, ny + 1);
            small(g, name, nx + NAME_TEXT_X, ny + (BAND_H - 8 * nameScale) / 2, PikoGui.TEXT, nameScale);
            // un liseré magenta sous le nom : la cible vient du reseau (une fiole posee n'en a pas)
            if (!fromVial) {
                g.fill(nx + 1, ny + BAND_H - 2, nx + NAME_W - 1, ny + BAND_H - 1, 0x80E24FA6);
            }
        }
    }

    /** Une fleche de la bande, en sommeil quand une fiole est posee. */
    private void arrow(GuiGraphics g, int x, String label, int mouseX, int mouseY) {
        boolean active = !fromVial;
        boolean hovered = active && isHovering(x, BAND_Y, BUTTON_W, BAND_H, mouseX, mouseY);
        PikoGui.button(g, leftPos + x, topPos + BAND_Y, BUTTON_W, BAND_H, active, hovered);
        g.drawString(font, label, leftPos + x + (BUTTON_W - font.width(label)) / 2 + 1, topPos + BAND_Y + (BAND_H - 8) / 2 + 1,
                !active ? PikoGui.TEXT_DIM : hovered ? MAGENTA_LIGHT : PikoGui.TEXT, false);
    }

    @Override
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (isHovering(GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.pikofarm.synthesis.matter", menu.value(FarmGuiValues.MATTER),
                    SynthesizerBlockEntity.MATTER_RESERVE), mouseX, mouseY);
            return true;
        }
        if (isHovering(CHAMBER_X, CHAMBER_Y, CHAMBER_W, CHAMBER_H, mouseX, mouseY)) {
            // l'etat, puis le risque de dechet de l'ADN en cours : « Dechets : 5 % »
            int risk = menu.value(FarmGuiValues.WASTE_RISK);
            List<Component> lines = new java.util.ArrayList<>(List.of(stateText()));
            if (risk > 0) {
                lines.add(Component.translatable("gui.pikofarm.synthesis.waste", risk < 10 ? "< 1" : String.valueOf(Math.round(risk / 10.0)))
                        .withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return true;
        }
        if (isHovering(PREV_X, BAND_Y, BUTTON_W, BAND_H, mouseX, mouseY) || isHovering(NEXT_X, BAND_Y, BUTTON_W, BAND_H, mouseX, mouseY)) {
            boolean previous = isHovering(PREV_X, BAND_Y, BUTTON_W, BAND_H, mouseX, mouseY);
            g.renderTooltip(font, fromVial ? Component.translatable("gui.pikofarm.synthesis.vial_first")
                    : Component.translatable(previous ? "gui.pikofarm.synthesis.previous" : "gui.pikofarm.synthesis.next"), mouseX, mouseY);
            return true;
        }
        if (isHovering(NAME_X, BAND_Y, NAME_W, BAND_H, mouseX, mouseY)) {
            // le nom entier, puis d'ou vient l'ADN ; sans cible, ce qu'il faut faire
            List<Component> lines = shownTarget.isEmpty() ? List.of(Component.translatable("gui.pikofarm.synthesis.no_dna"))
                    : List.of(fullName, Component.translatable(fromVial ? "gui.pikofarm.synthesis.source.vial"
                            : "gui.pikofarm.synthesis.source.network").withStyle(ChatFormatting.GRAY));
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return true;
        }
        return false;
    }

    private Component stateText() {
        int state = menu.value(FarmGuiValues.SYNTHESIS_STATE);
        String key = switch (state) {
            case SynthesizerBlockEntity.STATE_WORKING -> "working";
            case SynthesizerBlockEntity.STATE_NO_DNA -> "no_dna";
            case SynthesizerBlockEntity.STATE_UNKNOWN -> "unknown";
            case SynthesizerBlockEntity.STATE_RANK -> "rank";
            case SynthesizerBlockEntity.STATE_NO_MATTER -> "no_matter";
            case SynthesizerBlockEntity.STATE_NO_CATALYST -> "no_catalyst";
            case SynthesizerBlockEntity.STATE_OUTPUT_FULL -> "output_full";
            case SynthesizerBlockEntity.STATE_MODULE -> "module";
            case SynthesizerBlockEntity.STATE_FABRICATOR -> "fabricator";
            default -> "idle";
        };
        if (state == SynthesizerBlockEntity.STATE_NO_CATALYST) {
            // le catalyseur que demande l'ADN en cours (carbone, cristallin), que le serveur envoie par son numero d'objet
            int catalyst = menu.value(FarmGuiValues.CATALYST);
            Component name = catalyst > 0 ? BuiltInRegistries.ITEM.byId(catalyst - 1).getDescription()
                    : Component.translatable("item.pikofarm.carbon_catalyst");
            return Component.translatable("gui.pikofarm.synthesis.no_catalyst", name);
        }
        if (state == SynthesizerBlockEntity.STATE_WORKING) {
            return Component.translatable("gui.pikofarm.synthesis.working_quality", menu.value(FarmGuiValues.QUALITY));
        }
        return Component.translatable("gui.pikofarm.synthesis." + key);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!onModulesTab() && button == 0 && !fromVial) {
            if (isHovering(PREV_X, BAND_Y, BUTTON_W, BAND_H, mouseX, mouseY)) {
                press(SynthesizerBlockEntity.BUTTON_PREVIOUS);
                return true;
            }
            if (isHovering(NEXT_X, BAND_Y, BUTTON_W, BAND_H, mouseX, mouseY)) {
                press(SynthesizerBlockEntity.BUTTON_NEXT);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}

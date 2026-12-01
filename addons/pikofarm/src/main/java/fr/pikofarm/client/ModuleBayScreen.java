package fr.pikofarm.client;

import fr.piko.api.client.PikoGui;
import fr.piko.api.client.PikoScreen;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import fr.pikofarm.machine.module.ModuleBayBlockEntity;
import fr.pikofarm.machine.module.ModuleBayMenu;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.machine.module.ModuleUse;
import java.util.Optional;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

/**
 * L'ecran de la baie a modules : ses quatre cases dans un cadre, et a droite la machine reliee (ou comment relier la baie) puis le compte
 * de chaque module pose face a son plafond, une pastille de la couleur de sa cartouche. Seuls les modules poses ont leur ligne (quatre
 * au plus, une par case) : les sept types ne tiendraient pas au-dessus de l'inventaire.
 */
public class ModuleBayScreen extends PikoScreen<ModuleBayMenu> {
    private static final int INFO_X = 74, INFO_W = 94;
    /** La couleur de chaque cartouche, dans l'ordre de {@link ModuleKind#MODULES}. */
    private static final int[] COLORS = {0xFF3EC9D5, 0xFF43C86D, 0xFFF8D04A, 0xFFA35CFF, 0xFFF18716, 0xFF5A8CFF, 0xFFFF3B3B, 0xFFFF7AE0,
            0xFFB5F23A};

    public ModuleBayScreen(ModuleBayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void renderMachineBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        PikoGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        PikoGui.field(g, leftPos + ModuleBayMenu.SLOTS_X - 5, topPos + ModuleBayMenu.SLOTS_Y - 5, 46, 46);
        boolean linked = menu.bay().host().isPresent();
        if (linked) {
            PikoGui.glow(g, leftPos + ModuleBayMenu.SLOTS_X - 5, topPos + ModuleBayMenu.SLOTS_Y - 5, 46, 46, FarmScreen.MAGENTA_RGB, 0.35f);
        }
        drawSlots(g);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, PikoGui.TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
        ModuleBayBlockEntity bay = menu.bay();
        Optional<FarmMachineBlockEntity> host = bay.host();
        int y = 20;
        if (host.isEmpty()) {
            g.drawString(font, Component.translatable("gui.pikofarm.module_bay.alone"), INFO_X, y, PikoGui.TEXT, false);
            for (FormattedCharSequence line : font.split(Component.translatable("gui.pikofarm.module_bay.alone_hint"), INFO_W)) {
                y += 10;
                g.drawString(font, line, INFO_X, y, PikoGui.TEXT_DIM, false);
            }
            return;
        }
        // le nom seul : la lueur magenta dit deja que la baie est reliee, et « Reliee : Desintegrateur » ne tient pas
        Component machine = Component.translatable(host.get().getBlockState().getBlock().getDescriptionId());
        g.drawString(font, PikoGui.ellipsize(font, machine, INFO_W).getString(), INFO_X, y, FarmScreen.MAGENTA_LIGHT, false);
        List<ModuleKind> shown = shownKinds(bay);
        if (shown.isEmpty()) {
            g.drawString(font, Component.translatable("gui.pikofarm.module_bay.empty"), INFO_X + 8, y + 11, PikoGui.TEXT_DIM, false);
        }
        for (ModuleKind kind : shown) {
            int count = bay.count(kind);
            y += 11;
            boolean idle = idle(kind, host.get());
            g.fill(INFO_X, y + 1, INFO_X + 5, y + 6, COLORS[java.util.Arrays.asList(ModuleKind.MODULES).indexOf(kind)]);
            int color = idle ? ENERGY_TOP : PikoGui.TEXT;
            // le compte cale a droite, toujours entier ; seul le nom se raccourcit (« Condensateur » ne tient pas avec son compte)
            Component total = Component.translatable("gui.pikofarm.module_bay.count", count, kind.cap());
            int totalWidth = font.width(total);
            g.drawString(font, total, INFO_X + INFO_W - totalWidth, y, color, false);
            Component name = Component.translatable("gui.pikofarm.module_bay." + kind.getSerializedName());
            g.drawString(font, PikoGui.ellipsize(font, name, INFO_W - 8 - totalWidth - 3).getString(), INFO_X + 8, y, color, false);
        }
    }

    /** Les modules poses dans la baie, dans l'ordre des types. */
    private static List<ModuleKind> shownKinds(ModuleBayBlockEntity bay) {
        List<ModuleKind> shown = new java.util.ArrayList<>();
        for (ModuleKind kind : ModuleKind.MODULES) {
            if (bay.count(kind) > 0) {
                shown.add(kind);
            }
        }
        return shown;
    }

    /** Un module qui ne sert pas a cette machine : sa ligne passe a l'orange, une infobulle dit pourquoi (ModuleUse). */
    private static boolean idle(ModuleKind kind, FarmMachineBlockEntity host) {
        return ModuleUse.idle(kind, host.getBlockState());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        Optional<FarmMachineBlockEntity> host = menu.bay().host();
        if (host.isPresent()) {
            List<ModuleKind> shown = shownKinds(menu.bay());
            for (int i = 0; i < shown.size(); i++) {
                ModuleKind kind = shown.get(i);
                if (idle(kind, host.get()) && isHovering(INFO_X, 31 + 11 * i, INFO_W, 9, mouseX, mouseY)) {
                    g.renderTooltip(font, font.split(Component.translatable("gui.pikofarm.module_bay." + kind.getSerializedName() + "_idle"), 160),
                            mouseX, mouseY);
                    return;
                }
            }
        }
        renderTooltip(g, mouseX, mouseY);
    }
}

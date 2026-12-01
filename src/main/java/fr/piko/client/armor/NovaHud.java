package fr.piko.client.armor;

import fr.piko.api.nova.NovaModule;
import fr.piko.armor.ModuleType;
import fr.piko.armor.NovaArmorEffects;
import fr.piko.armor.NovaArmorItem;
import fr.piko.armor.NovaEnergy;
import fr.piko.armor.NovaModules;
import fr.piko.client.screen.PikoGui;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Affichage tete haute du casque Nova, compact : une ligne par piece (piece en 3D, jauge, pourcentage)
 * puis les modules actifs en petites icones.
 */
public final class NovaHud {
    public static boolean visible = true;
    private static final int X = 4;
    private static final int Y = 4;
    private static final int WIDTH = 74;
    private static final int ROW = 10;
    private static final float ICON = 0.6f;
    private static final int ICONS_PER_ROW = 7;

    private NovaHud() {}

    public static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (!visible || player == null || mc.options.hideGui || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        ItemStack helmet = NovaArmorEffects.nova(player, EquipmentSlot.HEAD);
        if (helmet.isEmpty() || !NovaArmorItem.modules(helmet).enabled(ModuleType.HUD) || NovaEnergy.get(helmet) <= 0) {
            return;
        }
        List<Holder<NovaModule>> active = new ArrayList<>();
        for (EquipmentSlot slot : NovaArmorEffects.ARMOR_SLOTS) {
            NovaModules modules = NovaArmorItem.modules(NovaArmorEffects.nova(player, slot));
            modules.installedModules().stream().filter(module -> modules.enabled(NovaWidgets.id(module))).forEach(active::add);
        }
        int iconRows = (active.size() + ICONS_PER_ROW - 1) / ICONS_PER_ROW;
        int height = 8 + 4 * ROW + (iconRows > 0 ? 3 + iconRows * ROW : 0);
        PikoGui.panel(g, X - 3, Y - 3, WIDTH + 6, height + 5, 0.75f);
        NovaWidgets.scaledText(g, mc.font, Component.literal("NOVA"), X, Y, 40, PikoGui.ACCENT, 0.6f);

        int y = Y + 7;
        for (EquipmentSlot slot : NovaArmorEffects.ARMOR_SLOTS) {
            ItemStack stack = NovaArmorEffects.nova(player, slot);
            icon(g, stack.isEmpty() ? player.getItemBySlot(slot) : stack, X, y);
            if (!stack.isEmpty()) {
                int energy = NovaEnergy.get(stack);
                int barX = X + 12;
                g.fill(barX, y + 3, barX + 40, y + 6, PikoGui.SLOT);
                g.fill(barX, y + 3, barX + (int) (40L * energy / NovaEnergy.CAPACITY), y + 6,
                        energy < NovaEnergy.CAPACITY / 10 ? 0xFFFF5F5F : PikoGui.ACCENT);
                Component percent = Component.literal((int) (100L * energy / NovaEnergy.CAPACITY) + "%");
                // 24 pixels : « 100% » tient meme a l'echelle d'interface 1, ou le texte ne peut pas etre reduit
                NovaWidgets.scaledText(g, mc.font, percent, barX + 43, y + 1, 24, PikoGui.TEXT, 0.6f);
            }
            y += ROW;
        }
        y += 3;
        for (int i = 0; i < active.size(); i++) {
            icon(g, new ItemStack(active.get(i).value().item().get()), X + (i % ICONS_PER_ROW) * ROW, y + (i / ICONS_PER_ROW) * ROW);
        }
    }

    /** Objet reduit a ~10 px (les pieces Nova restent en 3D). */
    private static void icon(GuiGraphics g, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(ICON, ICON, ICON);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }
}

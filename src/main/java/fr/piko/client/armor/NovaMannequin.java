package fr.piko.client.armor;

import fr.piko.armor.NovaArmorEffects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Porte-armure invisible qui porte une copie de l'armure du joueur, pour l'afficher en 3D dans les menus.
 * Les couches d'armure et de neons du porte-armure font tout le rendu ; le support lui-meme reste cache.
 */
public final class NovaMannequin {
    private ArmorStand stand;

    /** Met le mannequin a jour avec les pieces portees (copies : le joueur garde les vraies). */
    public void dress(Player player) {
        if (stand == null || stand.level() != player.level()) {
            stand = new ArmorStand(player.level(), 0, 0, 0);
            stand.setInvisible(true);
            stand.setShowArms(true);
            stand.setNoBasePlate(true);
        }
        for (EquipmentSlot slot : NovaArmorEffects.ARMOR_SLOTS) {
            ItemStack worn = player.getItemBySlot(slot);
            if (!ItemStack.matches(stand.getItemBySlot(slot), worn)) {
                stand.setItemSlot(slot, worn.copy());
            }
        }
        stand.tickCount = player.tickCount; // pulsation des neons
    }

    /**
     * Dessine le mannequin, le centre du corps en (x, y), {@code pixelsPerBlock} pixels par bloc,
     * tourne de {@code yaw} degres (0 = face au joueur) et legerement vu d'en haut.
     */
    public void render(GuiGraphics g, float x, float y, float pixelsPerBlock, float yaw) {
        if (stand == null) {
            return;
        }
        Quaternionf pose = new Quaternionf().rotateZ(Mth.PI);
        Quaternionf camera = new Quaternionf().rotateX(-8 * Mth.DEG_TO_RAD);
        pose.mul(camera);
        stand.yBodyRot = 180 + yaw;
        stand.yBodyRotO = stand.yBodyRot;
        stand.setYRot(stand.yBodyRot);
        stand.yHeadRot = stand.yBodyRot;
        stand.yHeadRotO = stand.yBodyRot;
        stand.setXRot(0);
        InventoryScreen.renderEntityInInventory(g, x, y, pixelsPerBlock, new Vector3f(0, stand.getBbHeight() / 2, 0), pose, camera, stand);
    }
}

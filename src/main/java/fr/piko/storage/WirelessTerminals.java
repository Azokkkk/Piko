package fr.piko.storage;

import fr.piko.compat.curios.CuriosSlots;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Les terminaux sans fil que porte un joueur, ou qu'ils soient : cases d'accessoire (Curios), main, seconde main, barre d'action, reste de
 * l'inventaire. La touche d'ouverture s'en sert ({@link #openByKey}) ; le clic molette (#21) aussi, pour ouvrir un terminal qui n'est pas en
 * main ({@link WirelessTerminalItem#openFrom}).
 */
public final class WirelessTerminals {
    private WirelessTerminals() {}

    /** Un terminal sans fil trouve sur le joueur : ou il est, et sa pile (la vraie, a cet emplacement). */
    public record Found(TerminalLocator where, ItemStack stack) {
        public WirelessTerminalItem item() {
            return (WirelessTerminalItem) stack.getItem();
        }
    }

    /**
     * L'ordre de recherche, pour un joueur dont la case choisie de la barre est {@code selected} et qui a {@code accessories} cases
     * d'accessoire : les accessoires d'abord (c'est la qu'on range le terminal qu'on veut ouvrir a la touche), puis la main principale, la
     * seconde main, le reste de la barre de gauche a droite, et les trois rangees de haut en bas. Chaque case une seule fois.
     */
    public static List<TerminalLocator> searchOrder(int selected, int accessories) {
        List<TerminalLocator> order = new ArrayList<>(accessories + Inventory.INVENTORY_SIZE + 1);
        for (int slot = 0; slot < accessories; slot++) {
            order.add(new TerminalLocator.InAccessory(slot));
        }
        boolean mainHand = Inventory.isHotbarSlot(selected);
        if (mainHand) {
            order.add(new TerminalLocator.InInventory(selected));
        }
        order.add(new TerminalLocator.InInventory(Inventory.SLOT_OFFHAND));
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (!mainHand || slot != selected) {
                order.add(new TerminalLocator.InInventory(slot));
            }
        }
        return order;
    }

    /** Le premier terminal sans fil (simple ou de fabrication) que {@code accept} retient, dans l'ordre de {@link #searchOrder} ; null sinon. */
    @Nullable
    public static Found find(Player player, Predicate<ItemStack> accept) {
        for (TerminalLocator where : searchOrder(player.getInventory().selected, CuriosSlots.count(player))) {
            ItemStack stack = where.get(player);
            if (stack.getItem() instanceof WirelessTerminalItem && accept.test(stack)) {
                return new Found(where, stack);
            }
        }
        return null;
    }

    /** Le premier terminal sans fil porte, quel qu'il soit ; null sans terminal. */
    @Nullable
    public static Found find(Player player) {
        return find(player, stack -> true);
    }

    /**
     * Le terminal que la touche ouvre : le premier qui s'ouvrirait ({@link WirelessTerminalItem#opens}), quelle que soit sa sorte ; sinon le
     * premier porte, qui dira pourquoi il refuse. Null sans terminal.
     */
    @Nullable
    public static Found forKey(Player player) {
        Found opening = find(player, stack -> ((WirelessTerminalItem) stack.getItem()).opens(stack, player));
        return opening != null ? opening : find(player);
    }

    /**
     * La touche d'ouverture, cote serveur : rien pour un spectateur ni quand un menu est deja ouvert (la touche ne part que hors des ecrans,
     * mais un client peut l'envoyer quand meme). Sans terminal sans fil, un message dans la barre d'action. Sinon, le chemin du clic droit
     * ({@link WirelessTerminalItem#tryOpen}). {@code true} si un menu s'est ouvert.
     */
    public static boolean openByKey(ServerPlayer player) {
        if (player.isSpectator() || player.containerMenu != player.inventoryMenu) {
            return false;
        }
        Found found = forKey(player);
        if (found == null) {
            player.displayClientMessage(Component.translatable("message.piko.wireless.none"), true);
            return false;
        }
        return found.item().tryOpen(player, found.where(), found.stack());
    }
}

package fr.piko.storage;

import fr.piko.compat.curios.CuriosSlots;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Ou le joueur porte le terminal sans fil d'un menu : une case de son inventaire ({@link InInventory}), ou une case d'accessoire de Curios
 * ({@link InAccessory}). L'emplacement est fixe a l'ouverture et part au client avec les donnees d'ouverture du menu. Il ne garde pas la
 * pile : il dit ou la relire, a chaque fois. La regle d'identite de la pile (K1) reste celle du menu qui le tient
 * ({@link WirelessCraftingTerminalMenu}) : un emplacement ne dit pas si la pile qui s'y trouve est encore celle de l'ouverture.
 * <p>
 * Le clic droit donne la case de la main ({@link #of(Inventory, InteractionHand)}) ; la touche d'ouverture et le clic molette (#21) donnent
 * n'importe quelle case trouvee par {@link WirelessTerminals}.
 */
public sealed interface TerminalLocator {
    /** Le numero de sorte sur le reseau : une case d'inventaire. */
    int KIND_INVENTORY = 0;
    /** Le numero de sorte sur le reseau : une case d'accessoire. */
    int KIND_ACCESSORY = 1;

    /** Ecrit la sorte puis le numero de case ; une sorte inconnue a la lecture se lit comme une case d'inventaire. */
    StreamCodec<ByteBuf, TerminalLocator> STREAM_CODEC = StreamCodec.of(
            (buf, where) -> {
                ByteBufCodecs.VAR_INT.encode(buf, where instanceof InAccessory ? KIND_ACCESSORY : KIND_INVENTORY);
                ByteBufCodecs.VAR_INT.encode(buf, where.index());
            },
            buf -> {
                int kind = ByteBufCodecs.VAR_INT.decode(buf);
                int index = ByteBufCodecs.VAR_INT.decode(buf);
                return kind == KIND_ACCESSORY ? new InAccessory(index) : new InInventory(index);
            });

    /** La pile a cet endroit, la vraie et non une copie (la decharge et la grille l'ecrivent sur place) ; vide si la case n'existe pas. */
    ItemStack get(Player player);

    /** Le numero de la case, dans l'inventaire ou parmi les accessoires. */
    int index();

    /**
     * La case d'inventaire, qui se verrouille dans le menu (0-8 la barre, 9-35 le reste, {@link Inventory#SLOT_OFFHAND} la seconde main) ;
     * -1 pour un accessoire, qui n'est pas une case du menu.
     */
    default int inventorySlot() {
        return -1;
    }

    /** La case de la main : la case choisie de la barre pour la main principale, {@link Inventory#SLOT_OFFHAND} pour l'autre. */
    static TerminalLocator of(Inventory inventory, InteractionHand hand) {
        return new InInventory(hand == InteractionHand.MAIN_HAND ? inventory.selected : Inventory.SLOT_OFFHAND);
    }

    /** Une case de l'inventaire du joueur, telle que {@link Inventory#getItem} la numerote. */
    record InInventory(int index) implements TerminalLocator {
        @Override
        public ItemStack get(Player player) {
            Inventory inventory = player.getInventory();
            return index >= 0 && index < inventory.getContainerSize() ? inventory.getItem(index) : ItemStack.EMPTY;
        }

        @Override
        public int inventorySlot() {
            return index;
        }
    }

    /**
     * Une case d'accessoire, dans l'ordre de la capacite {@code curios:item_handler} ({@link CuriosSlots}). Sans Curios, elle est toujours
     * vide : un menu ouvert ainsi se ferme.
     */
    record InAccessory(int index) implements TerminalLocator {
        @Override
        public ItemStack get(Player player) {
            return CuriosSlots.get(player, index);
        }
    }
}

package fr.piko.storage;

import fr.piko.registry.PikoMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Choix de l'objet d'un disque massif tenu en main : une case « fantome » (un clic y copie l'objet tenu sans le consommer, main vide pour la
 * vider), comme le filtre de tuyau. Le choix est ecrit dans le disque a chaque clic.
 */
public class BulkDiskMenu extends AbstractContainerMenu {
    public static final int GHOST_X = 80;
    public static final int GHOST_Y = 42;
    private final Player player;
    private final InteractionHand hand;
    private final SimpleContainer ghost = new SimpleContainer(1);

    public static BulkDiskMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new BulkDiskMenu(id, inventory, buf.readEnum(InteractionHand.class));
    }

    public BulkDiskMenu(int id, Inventory inventory, InteractionHand hand) {
        super(PikoMenus.BULK_DISK.get(), id);
        this.player = inventory.player;
        this.hand = hand;
        ghost.setItem(0, BulkDiskItem.chosen(player.getItemInHand(hand)).copy());
        addSlot(new Slot(ghost, 0, GHOST_X, GHOST_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        });
        int locked = hand == InteractionHand.MAIN_HAND ? inventory.selected : -1;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            int index = col;
            addSlot(new Slot(inventory, col, 8 + col * 18, 142) {
                @Override
                public boolean mayPickup(Player player) {
                    return index != locked; // le disque en cours de reglage ne bouge pas
                }
            });
        }
    }

    /** Le modele garde : un exemplaire, ou l'objet nu si {@link PatternStacks} refuse la pile (elle porte un contenu, ou pese trop). */
    private ItemStack model(ItemStack stack) {
        return PatternStacks.encodable(stack, player.level().registryAccess()) ? stack.copyWithCount(1) : PatternStacks.bare(stack);
    }

    /** L'objet choisi dans la case, cote serveur comme cote client. */
    public ItemStack chosen() {
        return ghost.getItem(0);
    }

    /** Un disque massif ne se choisit pas lui-meme : son choix s'emboiterait dans le suivant, a chaque clic. */
    private void choose(ItemStack stack) {
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof BulkDiskItem) || stack.getItem() instanceof BulkDiskItem) {
            return;
        }
        ItemStack model = stack.isEmpty() ? ItemStack.EMPTY : model(stack);
        ghost.setItem(0, model);
        BulkDiskItem.choose(held, model);
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId == 0) {
            choose(getCarried());
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    /** Maj + clic dans l'inventaire : cet objet devient celui du disque. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index > 0 && slots.get(index).hasItem()) {
            choose(slots.get(index).getItem());
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.getItemInHand(hand).getItem() instanceof BulkDiskItem;
    }
}

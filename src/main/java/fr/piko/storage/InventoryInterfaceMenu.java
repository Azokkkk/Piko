package fr.piko.storage;

import fr.piko.registry.PikoMenus;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Ecran de l'interface d'inventaire : sa priorite (boutons - et +, Maj pour 10), son filtre de {@value InterfaceFilter#SIZE} cases
 * « fantomes » (un clic y copie l'objet tenu sans le consommer, main vide pour vider la case ; Maj + clic dans l'inventaire copie l'objet),
 * liste blanche ou noire, son acces (lecture et ecriture, lecture seule, ecriture seule) et le bouton Partitionner. Tout s'ecrit dans le
 * bloc a chaque clic, cote serveur.
 */
public class InventoryInterfaceMenu extends AbstractContainerMenu {
    // les boutons de priorite sont ceux des porteurs de motifs (HolderSettings, 0 a 3)
    public static final int TOGGLE_BLACKLIST = 10;
    public static final int CYCLE_ACCESS = 11;
    public static final int PARTITION = 12;
    public static final int GHOST_X = 8;
    public static final int GHOST_Y = 30;
    /** Pixels ajoutes a l'ecran habituel de 166 : deux rangees de filtre et trois lignes de reglages. */
    public static final int EXTRA_HEIGHT = 44;

    @Nullable
    private final InventoryInterfaceBlockEntity host;
    private final BlockPos pos;
    private final SimpleContainer ghosts = new SimpleContainer(InterfaceFilter.SIZE);
    private final DataSlot priority;
    private final DataSlot blacklist;
    private final DataSlot access;
    private final DataSlot status;

    public static InventoryInterfaceMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new InventoryInterfaceMenu(id, inventory, buf.readBlockPos(), null);
    }

    public InventoryInterfaceMenu(int id, Inventory inventory, InventoryInterfaceBlockEntity host) {
        this(id, inventory, host.getBlockPos(), host);
    }

    private InventoryInterfaceMenu(int id, Inventory inventory, BlockPos pos, @Nullable InventoryInterfaceBlockEntity host) {
        super(PikoMenus.INVENTORY_INTERFACE.get(), id);
        this.host = host;
        this.pos = pos;
        if (host != null) {
            priority = read(host::priority);
            blacklist = read(() -> host.filter().blacklist() ? 1 : 0);
            access = read(() -> host.access().ordinal());
            status = read(() -> host.status().ordinal());
            for (int i = 0; i < InterfaceFilter.SIZE; i++) {
                ghosts.setItem(i, host.filter().get(i).copy());
            }
        } else {
            priority = DataSlot.standalone();
            blacklist = DataSlot.standalone();
            access = DataSlot.standalone();
            status = DataSlot.standalone();
        }
        for (int i = 0; i < InterfaceFilter.SIZE; i++) {
            addSlot(new Slot(ghosts, i, GHOST_X + i % 9 * 18, GHOST_Y + i / 9 * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + EXTRA_HEIGHT + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142 + EXTRA_HEIGHT));
        }
        addDataSlot(priority);
        addDataSlot(blacklist);
        addDataSlot(access);
        addDataSlot(status);
    }

    /** Une valeur lue dans le bloc a chaque envoi (cote serveur) ; le client la recoit. */
    private static DataSlot read(java.util.function.IntSupplier value) {
        return new DataSlot() {
            @Override
            public int get() {
                return value.getAsInt();
            }

            @Override
            public void set(int ignored) {}
        };
    }

    public BlockPos pos() {
        return pos;
    }

    public int priority() {
        return priority.get();
    }

    public boolean isBlacklist() {
        return blacklist.get() != 0;
    }

    public InventoryInterfaceBlockEntity.Access access() {
        return InventoryInterfaceBlockEntity.Access.byId(access.get());
    }

    public InventoryInterfaceBlockEntity.Status status() {
        return InventoryInterfaceBlockEntity.Status.byId(status.get());
    }

    /** Le modele que le filtre garde : un exemplaire, ou l'objet nu si {@link PatternStacks} refuse la pile (comme le filtre de tuyau). */
    private ItemStack model(ItemStack stack, Player player) {
        return PatternStacks.encodable(stack, player.level().registryAccess()) ? stack.copyWithCount(1) : PatternStacks.bare(stack);
    }

    private void setGhost(int slot, ItemStack stack, Player player) {
        if (host == null) {
            return;
        }
        ItemStack model = stack.isEmpty() ? ItemStack.EMPTY : model(stack, player);
        ghosts.setItem(slot, model);
        host.setFilter(host.filter().with(slot, model));
    }

    /** Recopie le filtre du bloc dans les cases (apres Partitionner). */
    private void syncGhosts() {
        if (host != null) {
            for (int i = 0; i < InterfaceFilter.SIZE; i++) {
                ghosts.setItem(i, host.filter().get(i).copy());
            }
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= 0 && slotId < InterfaceFilter.SIZE) {
            setGhost(slotId, getCarried(), player);
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (host == null) {
            return false;
        }
        if (HolderSettings.pressPriority(id, host::priority, host::setPriority)) {
            return true;
        }
        switch (id) {
            case TOGGLE_BLACKLIST -> host.setFilter(host.filter().withBlacklist(!host.filter().blacklist()));
            case CYCLE_ACCESS -> host.setAccess(host.access().next());
            case PARTITION -> {
                host.partition();
                syncGhosts();
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Maj + clic dans l'inventaire : copie l'objet dans la premiere case libre du filtre, s'il n'y est pas deja. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= InterfaceFilter.SIZE && slots.get(index).hasItem()) {
            ItemStack stack = slots.get(index).getItem();
            for (int i = 0; i < InterfaceFilter.SIZE; i++) {
                if (ItemStack.isSameItem(ghosts.getItem(i), stack)) {
                    return ItemStack.EMPTY;
                }
            }
            for (int i = 0; i < InterfaceFilter.SIZE; i++) {
                if (ghosts.getItem(i).isEmpty()) {
                    setGhost(i, stack, player);
                    break;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return (host == null || !host.isRemoved()) && player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0;
    }
}

package fr.piko.storage;

import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import java.util.Set;
import net.minecraft.resources.ResourceKey;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Lecteur de disques : 8 emplacements pour disques d'objets, de liquides, massifs, d'experience, d'energie et chimiques. Sa priorite (0 par defaut, de -99 a 99) range ses
 * disques parmi les autres stockages du reseau ({@link NetworkStores}) : par exemple apres les tiroirs d'une interface d'inventaire.
 */
public class DiskDriveBlockEntity extends PikoBlockEntity implements MachineGuiHost, MenuButtonHost, NetworkMember {
    private static final Set<ResourceKey<NetworkRole>> NETWORK_ROLES = Set.of(PikoNetworkRoles.DRIVE);
    public static final int SLOTS = 8;
    private static final MachineLayout LAYOUT;

    static {
        List<SlotSpec> slots = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            slots.add(SlotSpec.input(i, 53 + (i % 4) * 18, 18 + (i / 4) * 18));
        }
        LAYOUT = new MachineLayout(List.copyOf(slots), MachineLayout.Progress.NONE, 0, 0, false, false);
    }

    private final MachineItemHandler disks = new MachineItemHandler(SLOTS, (slot, stack) -> isDisk(stack), slot -> 1, slot -> setChanged());
    private int priority;

    public DiskDriveBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.DISK_DRIVE.get(), pos, state);
    }

    public MachineItemHandler disks() {
        return disks;
    }

    /**
     * Un disque que le lecteur accepte : d'objets, de liquides, massif, d'experience, d'energie ou chimique (meme sans Mekanism : il dort), ou
     * un disque d'addon ({@link fr.piko.api.storage.PikoDiskItem}).
     */
    public static boolean isDisk(ItemStack stack) {
        return stack.getItem() instanceof StorageDiskItem || stack.getItem() instanceof FluidDiskItem || stack.getItem() instanceof BulkDiskItem
                || stack.getItem() instanceof CounterDiskItem || stack.getItem() instanceof ChemicalDiskItem
                || stack.getItem() instanceof fr.piko.api.storage.PikoDiskItem;
    }

    public int priority() {
        return priority;
    }

    public void setPriority(int priority) {
        int clamped = HolderSettings.clamp(priority);
        if (clamped != this.priority) {
            this.priority = clamped;
            setChanged();
        }
    }

    @Override
    public GuiPanel guiPanel() {
        return GuiPanel.DRIVE;
    }

    @Override
    public boolean menuButton(Player player, int id) {
        return HolderSettings.pressPriority(id, this::priority, this::setPriority);
    }

    /** Facade animee et voyant allumes tant que le reseau a un ordinateur central en marche. */
    @Override
    public void serverTick() {
        if (level.getGameTime() % 20 != Math.floorMod(worldPosition.hashCode(), 20)) {
            return;
        }
        boolean online = StorageNetworkManager.isOnline(level, worldPosition);
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != online || state.getValue(MachineBlock.POWERED) != online) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, online).setValue(MachineBlock.POWERED, online), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < disks.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), disks.getStackInSlot(i));
        }
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return disks;
    }

    @Override
    public MachineLayout guiLayout() {
        return LAYOUT;
    }

    @Override
    public int guiValue(GuiValue value) {
        long used = 0;
        long capacity = 0;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = disks.getStackInSlot(i);
            if (stack.getItem() instanceof StorageDiskItem disk) {
                used += DiskStore.summary(stack).total();
                capacity += disk.capacity();
            }
        }
        return switch (value) {
            case STORAGE_USED -> (int) used;
            case STORAGE_CAPACITY -> (int) capacity;
            case PRIORITY -> priority;
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("disks", disks.serializeNBT(registries));
        if (priority != 0) {
            tag.putInt("priority", priority);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("disks")) {
            disks.deserializeNBT(registries, tag.getCompound("disks"));
        }
        // un lecteur d'avant les priorites n'a pas ce champ : 0
        priority = HolderSettings.clamp(tag.getInt("priority"));
    }

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return NETWORK_ROLES;
    }
}

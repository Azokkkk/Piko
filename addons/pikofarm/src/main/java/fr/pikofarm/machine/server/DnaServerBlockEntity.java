package fr.pikofarm.machine.server;

import fr.piko.api.menu.MenuButtonHost;
import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import fr.piko.api.storage.ResourceStorageHost;
import fr.piko.api.storage.ResourceStore;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaDiskItem;
import fr.pikofarm.dna.DnaDiskStore;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.research.ResearchTree;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le Serveur ADN : quatre baies de disques ADN, une case d'import et une case de sortie. Il partage ses disques au
 * reseau tant qu'il est alimente et que l'extraction d'ADN est connue ; sinon il les garde et les rend, sans rien montrer.
 */
public class DnaServerBlockEntity extends FarmMachineBlockEntity implements NetworkMember, ResourceStorageHost, MenuButtonHost {
    public static final int BAYS = 4;
    public static final int IMPORT = 4;
    public static final int OUTPUT = 5;
    public static final int CAPACITY = 10_000;
    public static final int ENERGY = 10;
    /** Le bouton {@code disque × 4096 + entree} sort cette signature en fiole. */
    public static final int BUTTONS_PER_DISK = 4096;
    private static final Set<ResourceKey<NetworkRole>> ROLES = Set.of(fr.pikofarm.registry.FarmRoles.DNA_SERVER.getKey(),
            PikoNetworkRoles.RESOURCE_STORAGE);
    private static final int RESEARCH_TICKS = 20;

    private final List<ResourceStore<?>> shared = new ArrayList<>();
    private final List<DnaDiskStore> local = new ArrayList<>();
    private boolean powered;
    private boolean extraction;
    private int clock = RESEARCH_TICKS;
    @Nullable
    private UUID lastUser;

    public DnaServerBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.DNA_SERVER.get(), pos, state, 6, CAPACITY, ENERGY * 4);
        for (int bay = 0; bay < BAYS; bay++) {
            int slot = bay;
            shared.add(new DnaDiskStore(() -> items.getStackInSlot(slot), stack -> items.setStackInSlot(slot, stack), this::eject,
                    () -> items.getStackInSlot(OUTPUT).isEmpty(), this::sharing, resource -> heldElsewhere(slot, resource)));
            local.add(new DnaDiskStore(() -> items.getStackInSlot(slot), stack -> items.setStackInSlot(slot, stack), this::eject,
                    () -> items.getStackInSlot(OUTPUT).isEmpty(), () -> true, resource -> heldElsewhere(slot, resource)));
        }
    }

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return ROLES;
    }

    @Override
    public List<ResourceStore<?>> resourceStores() {
        return shared;
    }

    /** Le reseau voit-il les disques ? Alimente, et l'extraction d'ADN connue. */
    public boolean sharing() {
        return powered && extraction;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == IMPORT;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == OUTPUT;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        if (slot < BAYS) {
            return stack.getItem() instanceof DnaDiskItem;
        }
        return slot == IMPORT && DnaVialItem.dna(stack).isPresent();
    }

    @Override
    protected void work() {
        boolean hasDisk = false;
        for (int bay = 0; bay < BAYS; bay++) {
            hasDisk |= items.getStackInSlot(bay).getItem() instanceof DnaDiskItem;
        }
        boolean wasPowered = powered;
        powered = hasDisk && energy.getEnergyStored() >= ENERGY;
        if (powered) {
            energy.forceExtract(ENERGY);
        }
        if (++clock >= RESEARCH_TICKS) {
            clock = 0;
            extraction = FarmNetwork.research(level, worldPosition).has(ResearchTree.DNA_EXTRACTION);
        }
        if (powered) {
            importVial();
        }
        setLit(powered);
        if (powered != wasPowered) {
            setChanged();
        }
    }

    /** La fiole de l'import va sur le premier disque qui l'accepte ; une meilleure attend que la sortie soit libre. */
    private void importVial() {
        Optional<Dna> dna = DnaVialItem.dna(items.getStackInSlot(IMPORT));
        if (dna.isEmpty()) {
            return;
        }
        for (int bay = 0; bay < BAYS; bay++) {
            DnaDiskStore store = local.get(bay);
            if (store.insert(dna.get(), 1, true) == 1) {
                boolean replaces = DnaDiskItem.contents(items.getStackInSlot(bay)).find(dna.get().resource()).isPresent();
                if (replaces && !items.getStackInSlot(OUTPUT).isEmpty()) {
                    return;
                }
                store.insert(dna.get(), 1, false);
                items.setStackInSlot(IMPORT, ItemStack.EMPTY);
                FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.DNA_SERVER, lastUser);
                return;
            }
        }
    }

    /** Une autre baie que {@code bay} garde-t-elle deja cette matiere ? */
    private boolean heldElsewhere(int bay, net.minecraft.resources.ResourceLocation resource) {
        for (int other = 0; other < BAYS; other++) {
            if (other != bay && DnaDiskItem.contents(items.getStackInSlot(other)).find(resource).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /** L'ancienne signature d'une entree remplacee : en sortie, ou au-dessus du serveur si la sortie est prise. */
    private void eject(Dna dna) {
        ItemStack vial = DnaVialItem.of(dna);
        if (items.getStackInSlot(OUTPUT).isEmpty()) {
            items.setStackInSlot(OUTPUT, vial);
        } else if (level != null) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, vial);
        }
    }

    @Override
    public boolean menuButton(Player player, int id) {
        int bay = id / BUTTONS_PER_DISK;
        int entry = id % BUTTONS_PER_DISK;
        if (id < 0 || bay >= BAYS) {
            return false;
        }
        List<Dna> entries = DnaDiskItem.contents(items.getStackInSlot(bay)).entries();
        if (entry >= entries.size()) {
            return false;
        }
        Dna dna = entries.get(entry);
        if (local.get(bay).extract(dna, 1, false) == 1) {
            ItemStack vial = DnaVialItem.of(dna);
            if (!player.getInventory().add(vial)) {
                player.drop(vial, false);
            }
        }
        return true;
    }

    @Override
    public int guiValue(net.minecraft.core.Holder<fr.piko.api.menu.GuiValueType> value) {
        if (value.is(fr.pikofarm.registry.FarmGuiValues.SHARING.getKey())) {
            return sharing() ? 1 : 0;
        }
        return super.guiValue(value);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        lastUser = player.getUUID();
        return new DnaServerMenu(id, inventory, this);
    }
}

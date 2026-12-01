package fr.piko.storage;

import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import java.util.Set;
import net.minecraft.resources.ResourceKey;

import fr.piko.api.storage.NetworkBlock;

import com.mojang.logging.LogUtils;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.api.storage.StackKey;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.slf4j.Logger;

/**
 * Interface d'inventaire, d'apres le bus de stockage d'AE2 : elle relie au reseau l'inventaire qu'elle touche (coffre, tiroir, baril,
 * reservoir), qui apparait dans le terminal comme un disque. Rien ne bouge tant que le reseau ne demande rien.
 * <p>
 * Anti-lag : le contenu de la cible est garde en memoire et relu au plus toutes les {@value #READ_INTERVAL} ticks, et des
 * {@value #MIN_READ_INTERVAL} ticks apres un rangement ou un retrait (pas plus souvent) ; seules les {@value ExternalInventory#MAX_SLOTS}
 * premieres cases comptent. Entre deux lectures, la memoire suit ce que le reseau range et retire. Un retrait lit toujours le vrai inventaire :
 * une memoire en retard ne cree jamais d'objet. La cible se trouve par un {@link BlockCapabilityCache}, que NeoForge invalide quand le bloc
 * change.
 * <p>
 * Une cible qui fait partie du reseau (un lecteur, un fournisseur de motifs...) est refusee : le voyant passe au rouge.
 */
public class InventoryInterfaceBlockEntity extends PikoBlockEntity implements NetworkMember {
    private static final Set<ResourceKey<NetworkRole>> NETWORK_ROLES = Set.of(PikoNetworkRoles.INVENTORY_INTERFACE);
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final int READ_INTERVAL = 20;
    public static final int MIN_READ_INTERVAL = 5;

    /** Ce que le reseau peut faire de l'inventaire : ranger et prendre, seulement prendre, ou seulement ranger. */
    public enum Access {
        READ_WRITE, READ_ONLY, WRITE_ONLY;

        public boolean canInsert() {
            return this != READ_ONLY;
        }

        public boolean canExtract() {
            return this != WRITE_ONLY;
        }

        public Access next() {
            return values()[(ordinal() + 1) % values().length];
        }

        public static Access byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : READ_WRITE;
        }
    }

    /** L'etat que l'ecran et le voyant montrent. */
    public enum Status {
        /** Pas de reseau en marche (ordinateur central absent ou sans energie). */
        OFFLINE,
        /** Rien a relier : la face touche un bloc sans inventaire. */
        NO_TARGET,
        /** La cible fait partie du reseau : refusee. */
        SAME_NETWORK,
        /** Reliee. */
        LINKED;

        public static Status byId(int id) {
            return id >= 0 && id < values().length ? values()[id] : OFFLINE;
        }
    }

    private int priority;
    private InterfaceFilter filter = InterfaceFilter.EMPTY;
    private Access access = Access.READ_WRITE;
    // les liquides des contenants pleins du filtre, tires une fois a chaque changement de filtre
    private List<FluidStack> filterFluids = List.of();

    private Status status = Status.OFFLINE;
    @Nullable
    private BlockCapabilityCache<IItemHandler, Direction> itemTarget;
    @Nullable
    private BlockCapabilityCache<IFluidHandler, Direction> fluidTarget;
    @Nullable
    private Direction targetFacing;
    private final Map<StackKey, Long> items = new LinkedHashMap<>();
    private List<FluidStack> fluids = new ArrayList<>();
    private long lastRead = Long.MIN_VALUE / 2;
    private boolean readSoon = true;
    // un rangement en cours : une cible qui rendrait l'objet au reseau (par un autre mod) ne repasse pas par cette interface
    private boolean busy;

    public InventoryInterfaceBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.INVENTORY_INTERFACE.get(), pos, state);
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

    public InterfaceFilter filter() {
        return filter;
    }

    public void setFilter(InterfaceFilter filter) {
        if (!filter.equals(this.filter)) {
            this.filter = filter;
            this.filterFluids = fluidsOf(filter);
            readSoon = true;
            setChanged();
        }
    }

    public Access access() {
        return access;
    }

    public void setAccess(Access access) {
        if (access != this.access) {
            this.access = access;
            setChanged();
        }
    }

    public Status status() {
        return status;
    }

    private static List<FluidStack> fluidsOf(InterfaceFilter filter) {
        List<FluidStack> fluids = new ArrayList<>();
        for (ItemStack stack : filter.items()) {
            if (!stack.isEmpty()) {
                FluidUtil.getFluidContained(stack).ifPresent(fluids::add);
            }
        }
        return List.copyOf(fluids);
    }

    private Direction facing() {
        return getBlockState().getValue(TransferBlock.FACING);
    }

    private BlockPos targetPos() {
        return worldPosition.relative(facing());
    }

    /** Les caches de capacite de la cible, recrees si la cle a molette a tourne le bloc. */
    private void ensureTargets() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        Direction facing = facing();
        if (itemTarget == null || facing != targetFacing) {
            targetFacing = facing;
            BlockPos target = worldPosition.relative(facing);
            itemTarget = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, server, target, facing.getOpposite(), () -> !isRemoved(),
                    () -> readSoon = true);
            fluidTarget = BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, server, target, facing.getOpposite(), () -> !isRemoved(),
                    () -> readSoon = true);
        }
    }

    @Nullable
    private IItemHandler itemHandler() {
        ensureTargets();
        return status == Status.LINKED && itemTarget != null ? itemTarget.getCapability() : null;
    }

    @Nullable
    private IFluidHandler fluidHandler() {
        ensureTargets();
        return status == Status.LINKED && fluidTarget != null ? fluidTarget.getCapability() : null;
    }

    @Override
    public void serverTick() {
        long now = level.getGameTime();
        long since = now - lastRead;
        if (since >= READ_INTERVAL || readSoon && since >= MIN_READ_INTERVAL) {
            refresh(now);
        }
    }

    /** Relit l'etat et le contenu de la cible, puis met le voyant a jour. */
    private void refresh(long now) {
        lastRead = now;
        readSoon = false;
        ensureTargets();
        status = computeStatus();
        items.clear();
        fluids = new ArrayList<>();
        if (status == Status.LINKED) {
            IItemHandler handler = itemTarget == null ? null : itemTarget.getCapability();
            if (handler != null) {
                items.putAll(ExternalInventory.read(handler, filter::allows));
            }
            IFluidHandler tank = fluidTarget == null ? null : fluidTarget.getCapability();
            if (tank != null) {
                fluids = ExternalInventory.readFluids(tank, fluid -> filter.allowsFluid(fluid, filterFluids));
            }
        }
        updateLight();
    }

    private Status computeStatus() {
        BlockPos target = targetPos();
        if (level.getBlockState(target).getBlock() instanceof NetworkBlock
                || StorageNetworkManager.graph(level, worldPosition).members().contains(target)) {
            return Status.SAME_NETWORK;
        }
        if (!StorageNetworkManager.isOnline(level, worldPosition)) {
            return Status.OFFLINE;
        }
        boolean hasItems = itemTarget != null && itemTarget.getCapability() != null;
        boolean hasFluids = fluidTarget != null && fluidTarget.getCapability() != null;
        return hasItems || hasFluids ? Status.LINKED : Status.NO_TARGET;
    }

    /** Facade allumee quand l'interface est reliee a un reseau en marche ; voyant rouge (ERROR) quand sa cible est refusee. */
    private void updateLight() {
        BlockState state = getBlockState();
        boolean lit = status == Status.LINKED;
        boolean error = status == Status.SAME_NETWORK;
        if (state.getValue(InventoryInterfaceBlock.LIT) != lit || state.getValue(InventoryInterfaceBlock.ERROR) != error) {
            level.setBlock(worldPosition, state.setValue(InventoryInterfaceBlock.LIT, lit).setValue(InventoryInterfaceBlock.ERROR, error), Block.UPDATE_CLIENTS);
        }
    }

    /** Une premiere lecture si l'interface n'a pas encore tourne (posee ou chargee dans ce tick) : le reseau la voit tout de suite. */
    private void readIfNever() {
        if (level != null && !level.isClientSide && lastRead == Long.MIN_VALUE / 2) {
            refresh(level.getGameTime());
        }
    }

    /** Ce que le reseau range et prend dans la cible ; {@code null} si l'interface n'est pas reliee ou n'a pas d'inventaire d'objets. */
    @Nullable
    public ItemStore itemStore() {
        readIfNever();
        return status == Status.LINKED && itemTarget != null && itemTarget.getCapability() != null ? new TargetItems() : null;
    }

    /** Le reservoir de la cible, pour les liquides du reseau ; {@code null} sans reservoir. */
    @Nullable
    public FluidStore fluidStore() {
        readIfNever();
        return status == Status.LINKED && fluidTarget != null && fluidTarget.getCapability() != null ? new TargetFluids() : null;
    }

    /** Partitionner : le filtre devient la liste blanche de ce que l'inventaire contient (et un seau de chaque liquide), dans la limite de ses cases. */
    public void partition() {
        ensureTargets();
        List<ItemStack> models = new ArrayList<>();
        IItemHandler handler = itemTarget == null ? null : itemTarget.getCapability();
        if (handler != null && !(level.getBlockState(targetPos()).getBlock() instanceof NetworkBlock)) {
            for (StackKey key : ExternalInventory.read(handler, stack -> true).keySet()) {
                if (models.stream().noneMatch(m -> ItemStack.isSameItem(m, key.stack()))) {
                    models.add(key.stack());
                }
            }
        }
        IFluidHandler tank = fluidTarget == null ? null : fluidTarget.getCapability();
        if (tank != null && !(level.getBlockState(targetPos()).getBlock() instanceof NetworkBlock)) {
            for (FluidStack fluid : ExternalInventory.readFluids(tank, f -> true)) {
                ItemStack bucket = FluidUtil.getFilledBucket(fluid);
                if (!bucket.isEmpty() && models.stream().noneMatch(m -> ItemStack.isSameItem(m, bucket))) {
                    models.add(bucket);
                }
            }
        }
        InterfaceFilter partitioned = new InterfaceFilter(List.of(), false);
        for (int i = 0; i < Math.min(models.size(), InterfaceFilter.SIZE); i++) {
            ItemStack model = models.get(i);
            partitioned = partitioned.with(i, PatternStacks.encodable(model, level.registryAccess()) ? model : PatternStacks.bare(model));
        }
        setFilter(partitioned);
    }

    /** Les objets de la cible, vus du reseau. */
    private final class TargetItems implements ItemStore {
        @Override
        public int priority() {
            return priority;
        }

        @Override
        public int preference(ItemStack stack) {
            if (!access.canInsert() || !filter.allows(stack)) {
                return REFUSED;
            }
            return filter.whitelists(stack) || items.containsKey(new StackKey(stack)) ? PREFERRED : ANY;
        }

        @Override
        public int insert(ItemStack stack, int amount, boolean simulate) {
            IItemHandler handler = itemHandler();
            if (busy || handler == null || preference(stack) == REFUSED) {
                return 0;
            }
            busy = true;
            try {
                int accepted = ExternalInventory.insert(handler, stack, amount, simulate);
                if (!simulate && accepted > 0) {
                    items.merge(new StackKey(stack), (long) accepted, Long::sum);
                    readSoon = true;
                }
                return accepted;
            } finally {
                busy = false;
            }
        }

        @Override
        public int extract(ItemStack template, int amount, boolean simulate) {
            IItemHandler handler = itemHandler();
            if (busy || handler == null || !access.canExtract() || !filter.allows(template)) {
                return 0;
            }
            busy = true;
            try {
                int taken = ExternalInventory.extract(handler, template, amount, simulate);
                if (!simulate && taken > 0) {
                    StackKey key = new StackKey(template);
                    long left = items.getOrDefault(key, 0L) - taken;
                    if (left > 0) {
                        items.put(key, left);
                    } else {
                        items.remove(key);
                    }
                    readSoon = true;
                }
                return taken;
            } finally {
                busy = false;
            }
        }

        /** En ecriture seule, l'inventaire ne se montre pas : le reseau n'en tirerait rien. */
        @Override
        public void addCounts(Map<StackKey, Long> into) {
            if (access.canExtract()) {
                items.forEach((key, count) -> into.merge(key, count, Long::sum));
            }
        }
    }

    /** Le reservoir de la cible, vu du reseau. */
    private final class TargetFluids implements FluidStore {
        @Override
        public int priority() {
            return priority;
        }

        @Override
        public int preference(FluidStack stack) {
            if (!access.canInsert() || !filter.allowsFluid(stack, filterFluids)) {
                return ItemStore.REFUSED;
            }
            boolean listed = !filter.blacklist() && filterFluids.stream().anyMatch(f -> FluidStack.isSameFluid(f, stack));
            boolean there = fluids.stream().anyMatch(f -> FluidStack.isSameFluidSameComponents(f, stack));
            return listed || there ? ItemStore.PREFERRED : ItemStore.ANY;
        }

        @Override
        public int insert(FluidStack stack, boolean simulate) {
            IFluidHandler tank = fluidHandler();
            if (busy || tank == null || preference(stack) == ItemStore.REFUSED) {
                return 0;
            }
            busy = true;
            try {
                int accepted = ExternalInventory.insertFluid(tank, stack, simulate);
                if (!simulate && accepted > 0) {
                    readSoon = true;
                    fluids.stream().filter(f -> FluidStack.isSameFluidSameComponents(f, stack)).findFirst()
                            .ifPresentOrElse(f -> f.grow(accepted), () -> fluids.add(stack.copyWithAmount(accepted)));
                }
                return accepted;
            } finally {
                busy = false;
            }
        }

        @Override
        public int extract(FluidStack template, int amount, boolean simulate) {
            IFluidHandler tank = fluidHandler();
            if (busy || tank == null || !access.canExtract() || !filter.allowsFluid(template, filterFluids)) {
                return 0;
            }
            busy = true;
            try {
                int taken = ExternalInventory.extractFluid(tank, template, amount, simulate);
                if (!simulate && taken > 0) {
                    readSoon = true;
                    fluids.stream().filter(f -> FluidStack.isSameFluidSameComponents(f, template)).findFirst().ifPresent(f -> f.shrink(taken));
                    fluids.removeIf(FluidStack::isEmpty);
                }
                return taken;
            } finally {
                busy = false;
            }
        }

        @Override
        public void addFluids(List<FluidStack> into) {
            if (access.canExtract()) {
                fluids.forEach(f -> into.add(f.copy()));
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (priority != 0) {
            tag.putInt("priority", priority);
        }
        if (access != Access.READ_WRITE) {
            tag.putString("access", access.name());
        }
        if (!filter.isEmpty() || filter.blacklist()) {
            InterfaceFilter.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), filter)
                    .resultOrPartial(error -> LOGGER.error("Interface d'inventaire en {} : filtre non sauvegarde ({})", worldPosition, error))
                    .ifPresent(nbt -> tag.put("filter", nbt));
        }
    }

    /** Un reglage absent prend sa valeur par defaut : priorite 0, lecture et ecriture, filtre vide. */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        priority = HolderSettings.clamp(tag.getInt("priority"));
        access = Access.READ_WRITE;
        if (tag.contains("access")) {
            try {
                access = Access.valueOf(tag.getString("access"));
            } catch (IllegalArgumentException unknown) {
                LOGGER.warn("Interface d'inventaire en {} : acces inconnu {}, lecture et ecriture", worldPosition, tag.getString("access"));
            }
        }
        filter = InterfaceFilter.EMPTY;
        if (tag.contains("filter")) {
            InterfaceFilter.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("filter"))
                    .resultOrPartial(error -> LOGGER.error("Interface d'inventaire en {} : filtre illisible ({})", worldPosition, error))
                    .ifPresent(read -> filter = read);
        }
        filterFluids = fluidsOf(filter);
        readSoon = true;
    }

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return NETWORK_ROLES;
    }
}

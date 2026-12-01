package fr.piko.storage;

import net.minecraft.resources.ResourceKey;

import fr.piko.api.storage.NetworkRole;

import fr.piko.api.storage.StoredItem;

import fr.piko.registry.PikoDataComponents;
import fr.piko.api.storage.StackKey;
import fr.piko.storage.craft.CpuNames;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingJobs;
import fr.piko.storage.craft.PatternHolder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Reseau base sur les disques des lecteurs relies a l'ordinateur central, et sur les inventaires que relient ses interfaces d'inventaire. Il
 * est recree a chaque recherche et ne garde aucun etat durable : les taches de fabrication vivent dans les unites de calcul, que
 * {@link CraftingJobs} retrouve ; ce qu'une interface sait de sa cible vit dans l'interface. Les stockages sont ranges par priorite
 * ({@link NetworkStores}).
 */
public class DriveStorageNetwork implements StorageNetwork {
    /** Un disque d'objets ordinaire : a priorite egale, il passe d'abord s'il a deja l'objet. */
    private record ItemDisk(DiskDriveBlockEntity drive, ItemStack stack, long capacity, DiskData data) implements ItemStore {
        @Override
        public int priority() {
            return drive.priority();
        }

        @Override
        public int preference(ItemStack template) {
            return data.items().count(template) > 0 ? PREFERRED : ANY;
        }

        @Override
        public int insert(ItemStack template, int amount, boolean simulate) {
            int accepted = data.items().insert(template, amount, capacity, simulate);
            if (accepted > 0 && !simulate) {
                written(drive, stack, data);
            }
            return accepted;
        }

        @Override
        public int extract(ItemStack template, int amount, boolean simulate) {
            int taken = data.items().extract(template, amount, simulate);
            if (taken > 0 && !simulate) {
                written(drive, stack, data);
            }
            return taken;
        }

        @Override
        public void addCounts(Map<StackKey, Long> into) {
            data.items().view().forEach((key, count) -> into.merge(key, count, Long::sum));
        }

        @Override
        public long used() {
            return data.items().total();
        }

        @Override
        public long capacity() {
            return capacity;
        }
    }

    /**
     * Un disque massif : son seul objet, sans limite, avant tout autre stockage de sa priorite. Sans objet choisi, ou si l'objet a change alors
     * qu'il n'est pas vide, il n'accepte rien ; il se vide toujours. Il ne compte pas dans la jauge du terminal.
     */
    private record BulkDisk(DiskDriveBlockEntity drive, ItemStack stack, DiskData data) implements ItemStore {
        @Override
        public int priority() {
            return drive.priority();
        }

        /** Il garde autre chose que l'objet choisi (le choix a change) : il doit se vider avant d'accepter. */
        private boolean mismatched(ItemStack chosen) {
            return data.items().total() > 0 && data.items().count(chosen) != data.items().total();
        }

        @Override
        public int preference(ItemStack template) {
            ItemStack chosen = BulkDiskItem.chosen(stack);
            if (chosen.isEmpty() || !ItemStack.isSameItemSameComponents(chosen, template) || mismatched(chosen)) {
                return REFUSED;
            }
            return DEDICATED;
        }

        @Override
        public int insert(ItemStack template, int amount, boolean simulate) {
            if (preference(template) == REFUSED) {
                return 0;
            }
            int accepted = data.items().insert(template, amount, Long.MAX_VALUE, simulate);
            if (accepted > 0 && !simulate) {
                written(drive, stack, data);
            }
            return accepted;
        }

        @Override
        public int extract(ItemStack template, int amount, boolean simulate) {
            int taken = data.items().extract(template, amount, simulate);
            if (taken > 0 && !simulate) {
                written(drive, stack, data);
            }
            return taken;
        }

        @Override
        public void addCounts(Map<StackKey, Long> into) {
            data.items().view().forEach((key, count) -> into.merge(key, count, Long::sum));
        }
    }

    /** Un disque de liquides : a priorite egale, il passe d'abord s'il a deja le liquide. */
    private record FluidDisk(DiskDriveBlockEntity drive, ItemStack stack, long capacity, DiskData data) implements FluidStore {
        @Override
        public int priority() {
            return drive.priority();
        }

        @Override
        public int preference(FluidStack template) {
            return data.fluids().amount(template) > 0 ? ItemStore.PREFERRED : ItemStore.ANY;
        }

        @Override
        public int insert(FluidStack fluid, boolean simulate) {
            FluidDiskContents.Insertion insertion = data.fluids().insert(fluid, capacity);
            if (insertion.accepted() > 0 && !simulate) {
                data.setFluids(insertion.contents());
                written(drive, stack, data);
            }
            return insertion.accepted();
        }

        @Override
        public int extract(FluidStack template, int amount, boolean simulate) {
            FluidDiskContents.Extraction extraction = data.fluids().extract(template, amount);
            if (extraction.extracted() > 0 && !simulate) {
                data.setFluids(extraction.contents());
                written(drive, stack, data);
            }
            return extraction.extracted();
        }

        @Override
        public void addFluids(List<FluidStack> into) {
            for (FluidStack fluid : data.fluids().fluids()) {
                into.add(fluid.copy());
            }
        }

        @Override
        public long used() {
            return data.fluids().total();
        }

        @Override
        public long capacity() {
            return capacity;
        }
    }

    /** A appeler apres chaque modification d'un disque : son contenu sera sauvegarde, l'objet affiche ses totaux, le lecteur se sauvegarde. */
    private static void written(DiskDriveBlockEntity drive, ItemStack stack, DiskData data) {
        DiskStore.written(stack, data);
        drive.setChanged();
    }

    private final Level level;
    private final Set<BlockPos> members;
    private final StorageNetworkManager.Graph graph;
    private final StorageControllerBlockEntity controller;
    private final NetworkStores stores;
    private final List<CraftingCpu> units = new ArrayList<>();
    // toutes les unites chargees du reseau, celles dont le chunk ne tourne pas comprises : de quoi numeroter les coeurs sans les decaler
    private final List<CraftingCpu> loadedUnits = new ArrayList<>();
    private final List<PatternHolder> holders = new ArrayList<>();
    private final CounterDisks experience;
    private final CounterDisks energy;
    private final ChemicalDisks chemicals;
    private final NetworkResources resources;

    @Override
    public List<BlockPos> members(ResourceKey<NetworkRole> role) {
        return graph.withRole(role);
    }

    public DriveStorageNetwork(Level level, StorageControllerBlockEntity controller, StorageNetworkManager.Graph graph) {
        this.level = level;
        this.members = graph.members();
        this.graph = graph;
        this.controller = controller;
        for (BlockPos pos : graph.cpus()) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof CraftingCpu cpu) {
                loadedUnits.add(cpu);
                if (ticks(pos)) {
                    units.add(cpu);
                }
            }
        }
        for (BlockPos pos : graph.holders()) {
            if (ticks(pos) && level.getBlockEntity(pos) instanceof PatternHolder holder) {
                holders.add(holder);
            }
        }
        // le contenu des disques vit dans les donnees du monde : cote client (sans serveur), le reseau n'a pas de stockage
        MinecraftServer server = level.getServer();
        List<ItemStore> itemStores = new ArrayList<>();
        List<FluidStore> fluidStores = new ArrayList<>();
        List<CounterDisks.Disk> experienceDisks = new ArrayList<>();
        List<CounterDisks.Disk> energyDisks = new ArrayList<>();
        List<ChemicalDisks.Disk> chemicalDisks = new ArrayList<>();
        List<fr.piko.api.storage.ResourceStore<?>> addonDisks = new ArrayList<>();
        for (BlockPos pos : graph.drives()) {
            if (server != null && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof DiskDriveBlockEntity drive) {
                for (int slot = 0; slot < drive.disks().getSlots(); slot++) {
                    ItemStack stack = drive.disks().getStackInSlot(slot);
                    if (!DiskDriveBlockEntity.isDisk(stack)) {
                        continue;
                    }
                    boolean hadId = stack.has(PikoDataComponents.DISK_ID.get());
                    DiskData data = DiskStore.data(server, stack);
                    if (!hadId) {
                        drive.setChanged(); // identifiant neuf (ou ancien disque converti) : le lecteur doit le sauvegarder
                    }
                    if (stack.getItem() instanceof StorageDiskItem item) {
                        itemStores.add(new ItemDisk(drive, stack, item.capacity(), data));
                    } else if (stack.getItem() instanceof BulkDiskItem) {
                        itemStores.add(new BulkDisk(drive, stack, data));
                    } else if (stack.getItem() instanceof FluidDiskItem item) {
                        fluidStores.add(new FluidDisk(drive, stack, item.capacity(), data));
                    } else if (stack.getItem() instanceof CounterDiskItem item) {
                        (item instanceof ExperienceDiskItem ? experienceDisks : energyDisks).add(new CounterDisks.Disk(drive, stack, data, item.capacity()));
                    } else if (stack.getItem() instanceof ChemicalDiskItem item) {
                        chemicalDisks.add(new ChemicalDisks.Disk(drive, stack, data, item.capacity()));
                    } else if (stack.getItem() instanceof fr.piko.api.storage.PikoDiskItem item) {
                        AddonDisk<?> disk = AddonDisk.open(drive, stack, data, item);
                        if (disk != null) {
                            addonDisks.add(disk);
                        }
                    }
                }
            }
        }
        // les interfaces apres les lecteurs : a priorite et rang egaux, un objet nouveau va aux disques avant les coffres
        for (BlockPos pos : graph.interfaces()) {
            if (server != null && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof InventoryInterfaceBlockEntity face) {
                ItemStore items = face.itemStore();
                if (items != null) {
                    itemStores.add(items);
                }
                FluidStore fluids = face.fluidStore();
                if (fluids != null) {
                    fluidStores.add(fluids);
                }
            }
        }
        stores = new NetworkStores(itemStores, fluidStores);
        experience = new CounterDisks(CounterDisks.Kind.EXPERIENCE, experienceDisks);
        energy = new CounterDisks(CounterDisks.Kind.ENERGY, energyDisks);
        chemicals = new ChemicalDisks(chemicalDisks);
        // les disques d'addon des lecteurs d'abord, puis les stockages des blocs d'addon : a priorite egale, le lecteur sert le premier
        if (server == null) {
            resources = NetworkResources.NONE;
        } else {
            addonDisks.addAll(addonStores(level, graph));
            resources = new NetworkResources(addonDisks);
        }
    }

    // les positions dont l'hote a deja leve une exception : un avertissement par position
    private static final java.util.Set<BlockPos> FAILED_HOSTS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * Les stockages de ressources d'addon des hotes charges du reseau, dans l'ordre du reseau. Un hote qui leve une exception est saute (un
     * avertissement au journal par position) : un addon fautif ne fait pas tomber le tick de Piko.
     */
    private static List<fr.piko.api.storage.ResourceStore<?>> addonStores(Level level, StorageNetworkManager.Graph graph) {
        List<fr.piko.api.storage.ResourceStore<?>> out = new ArrayList<>();
        for (BlockPos pos : graph.withRole(fr.piko.api.storage.PikoNetworkRoles.RESOURCE_STORAGE)) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof fr.piko.api.storage.ResourceStorageHost host) {
                try {
                    List<fr.piko.api.storage.ResourceStore<?>> stores = host.resourceStores();
                    if (stores != null) {
                        for (var store : stores) {
                            if (store != null) {
                                out.add(store);
                            }
                        }
                    }
                } catch (RuntimeException | LinkageError error) {
                    if (FAILED_HOSTS.add(pos.immutable())) {
                        com.mojang.logging.LogUtils.getLogger().warn("Stockage de ressources d'addon en {} ignore : {}", pos, error.toString());
                    }
                }
            }
        }
        return out;
    }

    @Override
    public <T> long insertResource(fr.piko.api.storage.ResourceKind<T> kind, T value, long amount, boolean simulate) {
        return isActive() && amount > 0 ? resources.insert(kind, value, amount, simulate) : 0;
    }

    @Override
    public <T> long extractResource(fr.piko.api.storage.ResourceKind<T> kind, T value, long amount, boolean simulate) {
        return isActive() && amount > 0 ? resources.extract(kind, value, amount, simulate) : 0;
    }

    @Override
    public <T> Map<T, Long> resources(fr.piko.api.storage.ResourceKind<T> kind) {
        return isActive() ? resources.contents(kind) : Map.of();
    }

    @Override
    public long resourceUsed(fr.piko.api.storage.ResourceKind<?> kind) {
        return resources.used(kind);
    }

    @Override
    public long resourceCapacity(fr.piko.api.storage.ResourceKind<?> kind) {
        return resources.capacity(kind);
    }

    /** Un chunk charge mais qui ne tourne pas (loin des joueurs) ne recoit ni operation ni tache : ses porteurs sont figes. */
    private boolean ticks(BlockPos pos) {
        return level.isLoaded(pos) && level.shouldTickBlocksAt(pos);
    }

    @Override
    public boolean isActive() {
        return controller.isOnline();
    }

    @Override
    public ItemStack insert(ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isActive()) {
            return stack;
        }
        int taken = offerToJobs(() -> CraftKey.of(stack), stack.getCount(), simulate);
        if (taken >= stack.getCount()) {
            return ItemStack.EMPTY;
        }
        return insertToStorage(taken == 0 ? stack : stack.copyWithCount(stack.getCount() - taken), simulate);
    }

    /**
     * Propose {@code amount} d'une ressource aux taches du reseau, dans l'ordre d'inscription ; renvoie ce qu'elles
     * prennent (en simulation, ce qu'elles prendraient). La cle n'est calculee que si une tache existe.
     */
    private int offerToJobs(Supplier<CraftKey> key, int amount, boolean simulate) {
        List<CraftingCpu> cpus = CraftingJobs.in(level, members);
        if (cpus.isEmpty()) {
            return 0;
        }
        CraftKey wanted = key.get();
        int remaining = amount;
        for (CraftingCpu cpu : cpus) {
            CraftingJob job = cpu.job();
            if (job != null) {
                long accepted = job.accept(wanted, remaining, simulate);
                if (accepted > 0 && !simulate) {
                    cpu.memoryChanged();
                }
                remaining -= (int) accepted;
            }
            if (remaining <= 0) {
                break;
            }
        }
        return amount - remaining;
    }

    @Override
    public ItemStack insertToStorage(ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isActive()) {
            return stack;
        }
        int accepted = stores.insert(stack, stack.getCount(), simulate);
        return accepted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - accepted);
    }

    @Override
    public ItemStack extract(ItemStack template, int amount, boolean simulate) {
        if (template.isEmpty() || amount <= 0 || !isActive()) {
            return ItemStack.EMPTY;
        }
        int taken = stores.extract(template, amount, simulate);
        return taken == 0 ? ItemStack.EMPTY : template.copyWithCount(taken);
    }

    @Override
    public Map<StackKey, Long> counts() {
        return stores.counts();
    }

    @Override
    public List<StoredItem> list() {
        List<StoredItem> out = new ArrayList<>();
        counts().forEach((key, count) -> out.add(new StoredItem(key.stack(), count)));
        out.sort(Comparator.comparingLong(StoredItem::count).reversed());
        return out;
    }

    @Override
    public int insertFluid(FluidStack stack, boolean simulate) {
        if (stack.isEmpty() || !isActive()) {
            return 0;
        }
        int taken = offerToJobs(() -> CraftKey.of(stack), stack.getAmount(), simulate);
        int rest = stack.getAmount() - taken;
        return taken + (rest > 0 ? insertFluidToStorage(stack.copyWithAmount(rest), simulate) : 0);
    }

    @Override
    public int insertFluidToStorage(FluidStack stack, boolean simulate) {
        if (stack.isEmpty() || !isActive()) {
            return 0;
        }
        if (isExperienceFluid(stack)) {
            return insertExperienceFluid(stack, simulate);
        }
        return stores.insertFluid(stack, simulate);
    }

    @Override
    public FluidStack extractFluid(FluidStack template, int amount, boolean simulate) {
        if (template.isEmpty() || amount <= 0 || !isActive()) {
            return FluidStack.EMPTY;
        }
        if (isExperienceFluid(template)) {
            return extractExperienceFluid(template, amount, simulate);
        }
        int taken = stores.extractFluid(template, amount, simulate);
        return taken == 0 ? FluidStack.EMPTY : template.copyWithAmount(taken);
    }

    /** Un liquide d'experience ({@code c:experience}), quand le reseau a des disques d'experience : il y devient des points. */
    private boolean isExperienceFluid(FluidStack stack) {
        return !experience.isEmpty() && stack.is(net.neoforged.neoforge.common.Tags.Fluids.EXPERIENCE);
    }

    /**
     * Range un liquide d'experience en points, a {@link ExperienceMath#MB_PER_POINT} mB le point : seuls les points entiers entrent, le reste
     * du liquide reste a sa source. Renvoie les mB acceptes.
     */
    public int insertExperienceFluid(FluidStack stack, boolean simulate) {
        if (stack.isEmpty() || !isActive()) {
            return 0;
        }
        long points = experience.insert(stack.getAmount() / ExperienceMath.MB_PER_POINT, simulate);
        return (int) (points * ExperienceMath.MB_PER_POINT);
    }

    /** Rend jusqu'a {@code amount} mB du liquide d'experience {@code template}, par points entiers. */
    public FluidStack extractExperienceFluid(FluidStack template, int amount, boolean simulate) {
        if (template.isEmpty() || amount <= 0 || !isActive()) {
            return FluidStack.EMPTY;
        }
        long points = experience.extract(amount / ExperienceMath.MB_PER_POINT, simulate);
        return points == 0 ? FluidStack.EMPTY : template.copyWithAmount((int) (points * ExperienceMath.MB_PER_POINT));
    }

    @Override
    public long experience() {
        return experience.amount();
    }

    @Override
    public long experienceCapacity() {
        return experience.capacity();
    }

    @Override
    public long insertExperience(long points, boolean simulate) {
        return isActive() ? experience.insert(points, simulate) : 0;
    }

    @Override
    public long extractExperience(long points, boolean simulate) {
        return isActive() ? experience.extract(points, simulate) : 0;
    }

    /**
     * Les taches d'abord, puis les disques. Sans Mekanism, ou pour un produit radioactif, rien n'entre : un disque ne repand jamais de
     * radiation, et un motif n'en porte pas.
     */
    @Override
    public long insertChemical(net.minecraft.resources.ResourceLocation chemical, long amount, boolean simulate) {
        if (amount <= 0 || !isActive() || !fr.piko.compat.mekanism.MekanismCompat.accepts(chemical)) {
            return 0;
        }
        long taken = offerToJobs(() -> CraftKey.chemical(chemical), (int) Math.min(amount, Integer.MAX_VALUE), simulate);
        long rest = amount - taken;
        return taken + (rest > 0 ? insertChemicalToStorage(chemical, rest, simulate) : 0);
    }

    @Override
    public long insertChemicalToStorage(net.minecraft.resources.ResourceLocation chemical, long amount, boolean simulate) {
        if (amount <= 0 || !isActive() || chemicals.isEmpty() || !fr.piko.compat.mekanism.MekanismCompat.accepts(chemical)) {
            return 0;
        }
        return chemicals.insert(chemical, amount, simulate);
    }

    @Override
    public long extractChemical(net.minecraft.resources.ResourceLocation chemical, long amount, boolean simulate) {
        return amount <= 0 || !isActive() ? 0 : chemicals.extract(chemical, amount, simulate);
    }

    @Override
    public Map<net.minecraft.resources.ResourceLocation, Long> chemicals() {
        return chemicals.contents();
    }

    @Override
    public long chemicalUsed() {
        return chemicals.used();
    }

    @Override
    public long chemicalCapacity() {
        return chemicals.capacity();
    }

    /** L'energie ne demande pas que le reseau soit en ligne : les disques rallument l'ordinateur central. */
    @Override
    public long energy() {
        return energy.amount();
    }

    @Override
    public long energyCapacity() {
        return energy.capacity();
    }

    @Override
    public long insertEnergy(long amount, boolean simulate) {
        return energy.insert(amount, simulate);
    }

    @Override
    public long extractEnergy(long amount, boolean simulate) {
        return energy.extract(amount, simulate);
    }

    @Override
    public List<FluidStack> fluids() {
        return stores.fluids();
    }

    @Override
    public long fluidUsed() {
        return stores.fluidUsed();
    }

    @Override
    public long fluidCapacity() {
        return stores.fluidCapacity();
    }

    @Override
    public List<CraftingCpu> cpus() {
        return Collections.unmodifiableList(units);
    }

    /** Les rangs se comptent sur toutes les unites chargees, dans l'ordre du graphe (depuis l'ordinateur central) : pas seulement celles qui tournent. */
    @Override
    public List<Component> cpuNames() {
        return CpuNames.names(units, loadedUnits);
    }

    /**
     * Les attendus des taches que {@link #offerToJobs} servirait (les memes unites : {@link CraftingJobs#in}) : ce qui est tire est
     * donc bien intercepte. Une tache arretee n'attend plus rien et n'accepte plus rien : elle ne compte pas.
     */
    @Override
    public Map<CraftKey, Long> awaited() {
        Map<CraftKey, Long> total = new LinkedHashMap<>();
        for (CraftingCpu cpu : CraftingJobs.in(level, members)) {
            CraftingJob job = cpu.job();
            if (job != null && job.state() != CraftingJob.State.RESTITUTION) {
                job.awaited().forEach((key, amount) -> total.merge(key, amount, (a, b) -> a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b));
            }
        }
        return total;
    }

    @Override
    public List<PatternHolder> patternHolders() {
        return Collections.unmodifiableList(holders);
    }

    @Override
    public List<ItemStack> craftables() {
        return craftableKeys().items();
    }

    @Override
    public List<FluidStack> craftableFluids() {
        return craftableKeys().fluids();
    }

    /** Les objets et les liquides que fabriquent les motifs, une fois chacun, d'un seul parcours des porteurs. */
    @Override
    public Craftables craftableKeys() {
        List<ItemStack> items = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        Set<CraftKey> seen = new HashSet<>();
        for (PatternHolder holder : patternHolders()) {
            for (Pattern pattern : holder.heldPatterns()) {
                CraftKey output = pattern.primaryOutput();
                // un liquide n'est pas un objet : sa sortie va dans la liste des liquides, jamais dans celle des objets ; un liquide sans stack
                // (cle d'un mod disparu) ne s'envoie pas, le paquet refuse la pile vide
                if (output instanceof CraftKey.ItemKey) {
                    ItemStack icon = output.icon();
                    if (!icon.isEmpty() && seen.add(output)) {
                        items.add(icon.copyWithCount(1));
                    }
                } else if (output instanceof CraftKey.FluidKey fluid && !fluid.template().isEmpty() && seen.add(fluid)) {
                    fluids.add(fluid.template().copyWithAmount(1000));
                }
            }
        }
        return new Craftables(items, fluids);
    }

    /** Les disques ordinaires seulement : un disque massif n'a pas de limite, et un inventaire relie n'est pas un disque. */
    @Override
    public long used() {
        return stores.used();
    }

    @Override
    public long capacity() {
        return stores.capacity();
    }
}

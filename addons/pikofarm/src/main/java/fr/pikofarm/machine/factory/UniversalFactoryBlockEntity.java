package fr.pikofarm.machine.factory;

import fr.piko.api.menu.GuiValueType;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.api.storage.NetworkStorage;
import fr.piko.api.storage.StackKey;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.FactoryMath;
import fr.pikofarm.logic.FactoryShape;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.machine.chamber.ChamberStructure;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import fr.pikofarm.machine.chamber.ShellMachineBlockEntity;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchTree;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * L'usine universelle de matiere : le cube de 5 x 5 x 5 aux coeurs stellaires, qui garde des stocks du reseau. Elle tient 16
 * consignes, chacune une fiole filtre (gardee dans sa case, jamais prise) et une quantite a garder dans le reseau, de 0 (eteinte) a
 * 1 000 000.
 * <p>
 * Toutes les 20 ticks, elle relit le reseau. Chaque consigne dont le reseau a moins que sa quantite avance de l'energie payee depuis la
 * relecture d'avant ; au bout de son intervalle ({@link FactoryMath#intervalTicks}), l'usine prend dans le reseau la matiere de la
 * definition et un usage du catalyseur, et y verse le produit. Il manque la matiere ou le catalyseur : la consigne attend et le dit, sans
 * rien prendre ni payer. Elle ne rate jamais et n'a pas de bonus : l'ADN dit la ressource, pas la reussite. Il faut le reseau et la
 * Technologie Piko ; le rang IV est permis. Defaite, elle s'arrete, progression gardee.
 * <p>
 * Elle touche son reseau et prend son energie par toute sa coque (index de {@link FactoryStructure}) ; elle ne prend pas de modules.
 */
public class UniversalFactoryBlockEntity extends ShellMachineBlockEntity implements MenuButtonHost {
    public static final int STATE_IDLE = 0;
    public static final int STATE_WORKING = 1;
    public static final int STATE_UNFORMED = 2;
    public static final int STATE_NO_NETWORK = 3;
    public static final int STATE_RESEARCH = 4;
    public static final int STATE_NO_ENERGY = 5;

    public static final int ORDER_OFF = 0;
    public static final int ORDER_PRODUCING = 1;
    public static final int ORDER_REACHED = 2;
    public static final int ORDER_NO_MATTER = 3;
    public static final int ORDER_NO_CATALYST = 4;
    public static final int ORDER_NO_ENERGY = 5;
    public static final int ORDER_NETWORK_FULL = 6;
    /** La fiole filtre dit une ressource que le catalogue ne connait pas (ou sans produit). */
    public static final int ORDER_UNKNOWN = 7;
    /** L'usine attend le reseau ou la Technologie Piko. */
    public static final int ORDER_WAITING = 8;

    /** L'entree d'energie : plus que les 180 000 FE/t des 16 consignes. */
    public static final int INPUT = 400_000;
    /** Les reglages des boutons de chaque consigne, dans l'ordre de leurs identifiants : {@code consigne * 6 + rang}. */
    public static final int[] DELTAS = {-1000, -64, -1, 1, 64, 1000};

    private final int[] targets = new int[FactoryMath.ORDERS];
    private final long[] counts = new long[FactoryMath.ORDERS];
    private final int[] status = new int[FactoryMath.ORDERS];
    private final int[] progress = new int[FactoryMath.ORDERS];
    private int state = STATE_UNFORMED;
    private int clock;
    /** Les ticks payes et ceux sans assez d'energie depuis la derniere relecture. */
    private int poweredTicks;
    private int starvedTicks;
    /** Les consignes qui produisent (ou attendent l'energie) : elles font le cout de chaque tick. */
    private int wanting;
    private int cost;
    /** La derniere image envoyee au client, pour ne l'envoyer qu'a un changement. */
    private int sent;

    public UniversalFactoryBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.UNIVERSAL_FACTORY.get(), pos, state, FactoryMath.ORDERS, FactoryMath.CAPACITY, INPUT);
    }

    // --- la forme ---

    @Override
    public int radius() {
        return FactoryShape.RADIUS;
    }

    @Override
    protected List<BlockPos> shell(BlockPos center) {
        return FactoryShape.shell(center);
    }

    @Override
    protected ChamberStructure.Result checkShape(Direction facing) {
        return FactoryStructure.check(level, worldPosition, facing);
    }

    /** La coque formee se range dans l'index (l'energie passe par elle), avant que ses voisins ne relisent ses capacites ; defaite, elle en sort. */
    @Override
    protected void onFormed() {
        FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.FACTORY_FORMED, null);
    }

    @Override
    protected void reachChanged(List<BlockPos> reach) {
        if (level != null && !level.isClientSide) {
            FactoryStructure.index(level, worldPosition, reach.stream().filter(pos -> !pos.equals(worldPosition)).toList());
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide) {
            FactoryStructure.index(level, worldPosition, List.of());
        }
        super.setRemoved();
    }

    // --- les cases : seize fioles filtres, posees a la main ---

    @Override
    protected boolean isInputSlot(int slot) {
        return false;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return false;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return slot >= 0 && slot < FactoryMath.ORDERS && DnaVialItem.dna(stack).isPresent();
    }

    @Override
    protected void itemsChanged(int slot) {
        sync();
    }

    // --- ce que voit l'ecran ---

    public int state() {
        return state;
    }

    public int orderStatus(int order) {
        return order >= 0 && order < FactoryMath.ORDERS ? status[order] : ORDER_OFF;
    }

    public int target(int order) {
        return order >= 0 && order < FactoryMath.ORDERS ? targets[order] : 0;
    }

    /** Le nombre de produits de la consigne dans le reseau, a la derniere relecture. */
    public long count(int order) {
        return order >= 0 && order < FactoryMath.ORDERS ? counts[order] : 0;
    }

    /** La part faite de l'objet en cours de la consigne, de 0 a 1. */
    public float orderProgress(int order) {
        return order >= 0 && order < FactoryMath.ORDERS ? Math.min(1, progress[order] / (float) FactoryMath.intervalTicks(true)) : 0;
    }

    // --- les boutons ---

    /** L'identifiant du bouton qui change la consigne {@code order} de {@code delta} (un de {@link #DELTAS}), -1 sinon. */
    public static int button(int order, int delta) {
        for (int k = 0; k < DELTAS.length; k++) {
            if (DELTAS[k] == delta && order >= 0 && order < FactoryMath.ORDERS) {
                return order * DELTAS.length + k;
            }
        }
        return -1;
    }

    @Override
    public boolean menuButton(Player player, int id) {
        int order = id / DELTAS.length;
        if (id < 0 || order >= FactoryMath.ORDERS) {
            return false;
        }
        targets[order] = FactoryMath.adjust(targets[order], DELTAS[id % DELTAS.length]);
        setChanged();
        sync();
        return true;
    }

    // --- le travail ---

    @Override
    protected void work() {
        if (!formed()) {
            // defaite : rien ne bouge, progression gardee
            state = STATE_UNFORMED;
            wanting = 0;
            cost = 0;
            setLit(false);
            sync();
            return;
        }
        cost = FactoryMath.energyPerTick(wanting);
        boolean paid = false;
        if (wanting > 0) {
            if (energy.getEnergyStored() >= cost) {
                energy.forceExtract(cost);
                poweredTicks++;
                paid = true;
                setChanged();
            } else {
                starvedTicks++;
            }
        }
        setLit(paid);
        if (++clock >= CHECK_TICKS) {
            clock = 0;
            check();
            poweredTicks = 0;
            starvedTicks = 0;
        }
    }

    /** La relecture du reseau, toutes les 20 ticks : chaque consigne avance, produit ou dit ce qui lui manque. */
    private void check() {
        Optional<NetworkStorage> found = FarmNetwork.find(level, networkReach());
        if (found.isEmpty()) {
            pause(STATE_NO_NETWORK);
            return;
        }
        if (!research().has(ResearchTree.PIKO_TECHNOLOGY)) {
            pause(STATE_RESEARCH);
            return;
        }
        NetworkStorage network = found.get();
        Map<StackKey, Long> stock = new HashMap<>(network.counts());
        // les catalyseurs se lisent dans ce compte : le reseau n'est relu qu'une fois par relecture
        FactoryCatalysts catalysts = new FactoryCatalysts(stock);
        ResourceCatalog catalog = ResourceCatalog.get();
        int interval = FactoryMath.intervalTicks(true);
        // aucun tick paye depuis la relecture d'avant : les consignes attendent l'energie
        boolean starved = poweredTicks == 0 && starvedTicks > 0;
        int producing = 0;
        for (int i = 0; i < FactoryMath.ORDERS; i++) {
            boolean drew = status[i] == ORDER_PRODUCING || status[i] == ORDER_NO_ENERGY;
            Optional<Dna> filter = DnaVialItem.dna(items.getStackInSlot(i));
            if (filter.isEmpty() || targets[i] <= 0) {
                status[i] = ORDER_OFF;
                progress[i] = 0;
                continue;
            }
            ResourceLocation resource = filter.get().resource();
            Optional<ResourceDefinition> definition = catalog.definition(resource);
            ItemStack product = catalog.product(resource);
            if (definition.isEmpty() || product.isEmpty()) {
                status[i] = ORDER_UNKNOWN;
                continue;
            }
            StackKey key = new StackKey(product);
            long have = stock.getOrDefault(key, 0L);
            counts[i] = have;
            if (have >= targets[i]) {
                status[i] = ORDER_REACHED;
                progress[i] = 0;
                continue;
            }
            if (drew) {
                progress[i] = Math.min(interval, progress[i] + poweredTicks);
            }
            int blocked = blocker(network, catalysts, definition.get(), product);
            if (blocked != 0) {
                status[i] = blocked;
                continue;
            }
            if (progress[i] >= interval) {
                if (!produce(network, catalysts, definition.get(), product)) {
                    status[i] = ORDER_NETWORK_FULL;
                    continue;
                }
                progress[i] = 0;
                counts[i] = ++have;
                stock.put(key, have);
                if (have >= targets[i]) {
                    status[i] = ORDER_REACHED;
                    continue;
                }
            }
            status[i] = starved ? ORDER_NO_ENERGY : ORDER_PRODUCING;
            producing++;
        }
        wanting = producing;
        state = producing == 0 ? STATE_IDLE : starved ? STATE_NO_ENERGY : STATE_WORKING;
        setChanged();
        sync();
    }

    /** Sans reseau ou sans la Technologie Piko : les consignes reglees attendent, rien n'est paye. */
    private void pause(int why) {
        state = why;
        wanting = 0;
        for (int i = 0; i < FactoryMath.ORDERS; i++) {
            status[i] = DnaVialItem.dna(items.getStackInSlot(i)).isPresent() && targets[i] > 0 ? ORDER_WAITING : ORDER_OFF;
        }
        sync();
    }

    private static ItemStack matter() {
        return new ItemStack(FarmItems.RAW_MATTER.get());
    }

    /** Ce qui manque au reseau pour un objet de cette definition (matiere, catalyseur, place pour le produit), 0 si rien. */
    private static int blocker(NetworkStorage network, FactoryCatalysts catalysts, ResourceDefinition definition, ItemStack product) {
        if (network.extract(matter(), definition.matter(), true).getCount() < definition.matter()) {
            return ORDER_NO_MATTER;
        }
        if (catalyst(catalysts, definition).isEmpty()) {
            return ORDER_NO_CATALYST;
        }
        if (!network.insert(product.copy(), true).isEmpty()) {
            return ORDER_NETWORK_FULL;
        }
        return 0;
    }

    /** Un catalyseur de la definition range dans le reseau, le plus use d'abord (les neufs restent entiers) ; vide s'il n'y en a pas. */
    private static Optional<ItemStack> catalyst(FactoryCatalysts catalysts, ResourceDefinition definition) {
        return BuiltInRegistries.ITEM.getOptional(definition.catalyst()).flatMap(catalysts::mostWorn);
    }

    /** Un usage de plus : le catalyseur use d'un point, vide s'il casse ; un catalyseur sans usure est pris. */
    private static ItemStack worn(ItemStack catalyst) {
        if (!catalyst.isDamageableItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = catalyst.copy();
        copy.setDamageValue(copy.getDamageValue() + 1);
        return copy.getDamageValue() >= copy.getMaxDamage() ? ItemStack.EMPTY : copy;
    }

    /** Un objet : tout se simule d'abord, puis la matiere et le catalyseur sortent du reseau et le produit y entre. Faux si rien n'est fait. */
    private boolean produce(NetworkStorage network, FactoryCatalysts catalysts, ResourceDefinition definition, ItemStack product) {
        Optional<ItemStack> catalyst = catalyst(catalysts, definition);
        if (catalyst.isEmpty()) {
            return false;
        }
        ItemStack used = catalyst.get();
        if (network.extract(matter(), definition.matter(), true).getCount() < definition.matter()
                || network.extract(used, 1, true).isEmpty() || !network.insert(product.copy(), true).isEmpty()) {
            return false;
        }
        network.extract(matter(), definition.matter(), false);
        network.extract(used, 1, false);
        ItemStack worn = worn(used);
        boolean back = false;
        if (!worn.isEmpty()) {
            ItemStack left = network.insert(worn.copy(), false);
            spill(left);
            back = left.isEmpty();
        }
        catalysts.used(used, back ? worn : ItemStack.EMPTY);
        spill(network.insert(product.copy(), false));
        return true;
    }

    /** Ce que le reseau n'a pas repris (il s'est rempli entre la simulation et le versement) tombe devant le controleur, rien ne se perd. */
    private void spill(ItemStack left) {
        if (!left.isEmpty() && level != null) {
            Block.popResource(level, worldPosition.relative(getBlockState().getValue(FusionChamberBlock.FACING)), left);
        }
    }

    // --- l'ecran ---

    /** Envoie l'etat des consignes au client s'il a change (la relecture, un bouton, une fiole). */
    private void sync() {
        if (level == null || level.isClientSide) {
            return;
        }
        int now = 31 * (31 * (31 * (31 * state + Arrays.hashCode(status)) + Arrays.hashCode(counts)) + Arrays.hashCode(targets))
                + Arrays.hashCode(progress);
        if (now != sent) {
            sent = now;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected int energyPerTick() {
        return wanting > 0 ? cost : 0;
    }

    @Override
    public int guiValue(Holder<GuiValueType> value) {
        if (value.is(FarmGuiValues.FACTORY_STATE.getKey())) {
            return state;
        }
        return super.guiValue(value);
    }

    // --- la sauvegarde ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray("targets", targets);
        tag.putIntArray("order_progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int interval = FactoryMath.intervalTicks(true);
        copy(tag.getIntArray("targets"), targets, 0, FactoryMath.MAX_TARGET);
        copy(tag.getIntArray("order_progress"), progress, 0, interval);
        // la mise a jour du client seule porte la marque : les nombres et les temoins pour l'ecran
        if (tag.getBoolean("factory_sync")) {
            state = tag.getInt("state");
            copy(tag.getIntArray("status"), status, 0, ORDER_WAITING);
            long[] shown = tag.getLongArray("counts");
            for (int i = 0; i < counts.length; i++) {
                counts[i] = i < shown.length ? Math.max(0, shown[i]) : 0;
            }
        }
    }

    /** Une liste relue (ancienne, abimee) ne deborde jamais : les valeurs manquantes sont 0, les autres bornees. */
    private static void copy(int[] from, int[] to, int min, int max) {
        for (int i = 0; i < to.length; i++) {
            to[i] = i < from.length ? Math.clamp(from[i], min, max) : 0;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("factory_sync", true);
        tag.putInt("state", state);
        tag.putIntArray("targets", targets);
        tag.putIntArray("order_progress", progress);
        tag.putIntArray("status", status);
        tag.putLongArray("counts", counts);
        return tag;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new UniversalFactoryMenu(id, inventory, this);
    }
}

package fr.piko.storage;

import fr.piko.api.storage.StackKey;

import com.mojang.logging.LogUtils;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.filter.PikoFilter;
import fr.piko.filter.PikoFilterItem;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoItems;
import fr.piko.storage.StockKeeperBlockEntity.LineState;
import fr.piko.storage.StockKeeperBlockEntity.LineStatus;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJobs;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.slf4j.Logger;

/**
 * Exportateur : envoie l'objet du filtre depuis le reseau vers le bloc vise (16 toutes les 10 ticks), ou son liquide (1 000 mB). Des
 * Ameliorations de vitesse dans sa troisieme case (8 au plus) multiplient ce qu'un passage envoie, comme dans les machines : jusqu'a 160 objets
 * (10 pour un objet qui ne s'empile pas) ou 10 000 mB avec 8, pile par pile (suggestion n° 13). La carte de fabrication n'en change pas.
 * <p>
 * Avec une carte de fabrication dans sa seconde case : quand le reseau n'a plus rien de ce qu'il exporte et que la cible en prend, il en lance
 * la fabrication en automatisme, une pile a la fois (ce que la cible prend, au plus une pile d'objets ou {@value #FLUID_CRAFT_BATCH} mB). Si
 * les ingredients ne couvrent pas la pile, il en lance une seule unite. Le produit arrive dans le reseau, d'ou l'exportation le sort.
 * <p>
 * Une seule tache a la fois : il la suit par son identifiant (sauvegarde, comme le mainteneur de stock) et n'en lance une autre qu'une fois la
 * premiere partie de son unite, restitution comprise (le produit est alors dans le reseau). Un refus (unite occupee, ingredients manquants,
 * pas de motif) se retente {@value #RETRY_TICKS} ticks plus tard, pour ne pas recalculer un plan a chaque passage. Retirer la carte arrete les
 * lancements ; la tache en cours finit seule, et son produit reste dans le reseau.
 * <p>
 * Un objet filtre Piko dans la case du filtre : l'exportateur suit ce filtre (plusieurs objets, liquides, etiquettes). A chaque passage il
 * parcourt ses cases a tour de role, a partir de celle qui suit la derniere servie, et envoie la premiere qui a du stock et que la cible prend
 * (16 objets ou 1 000 mB). Une liste noire n'exporte rien : « tout sauf ceci » viderait le reseau dans la cible. La carte de fabrication ne
 * fabrique que les cases nommees (un objet ou le liquide d'un contenant, sans etiquette), a tour de role, une tache a la fois. Tout autre objet
 * dans la case garde le sens d'avant le filtre Piko : cet objet exact, ou le liquide d'un contenant plein, ou le produit d'une cuve chimique.
 */
public class ExporterBlockEntity extends PikoBlockEntity implements MachineGuiHost {
    public static final int FILTER_SLOT = 0;
    public static final int CARD_SLOT = 1;
    /** La case des Ameliorations de vitesse (8 au plus), au-dessus de la carte de fabrication. */
    public static final int SPEED_SLOT = 2;
    /** Une « pile » de liquide : seize seaux. */
    public static final int FLUID_CRAFT_BATCH = 16_000;
    /** Ticks entre un refus de lancement et le nouvel essai, comme le passage du mainteneur de stock. */
    public static final int RETRY_TICKS = 100;
    /** La case de la carte, a droite du filtre, a sa hauteur. */
    public static final int CARD_X = MachineLayout.UPGRADE_X, CARD_Y = 35;
    /** Ticks pendant lesquels la liste des objets du reseau (pour les etiquettes et le mode non exact) sert sans etre relue. */
    public static final int KEY_CACHE_TICKS = 40;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final MachineLayout LAYOUT = new MachineLayout(List.of(SlotSpec.input(FILTER_SLOT, 80, 35), SlotSpec.upgrade(CARD_SLOT, CARD_X, CARD_Y),
            SlotSpec.upgrade(SPEED_SLOT, TransferSpeed.SLOT_X, TransferSpeed.SLOT_Y)),
            MachineLayout.Progress.NONE, 0, 0, false, false);

    // le filtre prend n'importe quel objet (un seul), la seconde case une carte de fabrication, la troisieme les cartes de vitesse (8) ; un
    // monde d'avant la carte n'a que le filtre, un monde d'avant les cartes de vitesse le filtre et la carte
    private final MachineItemHandler items = new MachineItemHandler(3, (slot, stack) -> switch (slot) {
        case FILTER_SLOT -> true;
        case CARD_SLOT -> stack.is(PikoItems.CRAFTING_CARD.get());
        default -> TransferSpeed.accepts(stack);
    }, slot -> slot == SPEED_SLOT ? TransferSpeed.MAX_CARDS : 1, slot -> setChanged());
    // la tache lancee par la carte : son identifiant, l'unite qui la porte et la quantite lancee
    @Nullable
    private UUID job;
    @Nullable
    private BlockPos jobCpu;
    private long jobAmount;
    // pas sauvegardes : l'etat que l'ecran montre, et l'heure du prochain essai apres un refus (un chargement reessaie tout de suite)
    private LineState cardState = LineState.SATISFIED;
    private long cardAmount;
    private long retryAt;
    // vrai apres un lancement qui a leve une exception : le journal ne le dit qu'une fois tant que la carte reste en echec
    private boolean launchFailed;
    // filtre Piko : le rang de la prochaine case a servir, et de la prochaine case que la carte fait fabriquer (sauvegardes)
    private int nextEntry;
    private int nextCraft;
    // filtre Piko : vrai si la derniere fabrication lancee est un liquide (l'ecran compte alors en mB)
    private boolean craftFluid;
    // les objets du reseau, relus au plus tous les KEY_CACHE_TICKS ticks (pas sauvegardes)
    @Nullable
    private List<ItemStack> keyCache;
    private long keyCacheAt;

    public ExporterBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.EXPORTER.get(), pos, state);
    }

    /** Le filtre (case {@value #FILTER_SLOT}) et la carte de fabrication (case {@value #CARD_SLOT}). */
    public MachineItemHandler filter() {
        return items;
    }

    /** Les cartes de vitesse posees (0 a 8). */
    public int speedCards() {
        return TransferSpeed.cards(items.getStackInSlot(SPEED_SLOT));
    }

    /** Ce qu'un passage envoie de {@code key} : 16 (une pile au plus) multiplies par les cartes de vitesse. */
    private int itemBudget(ItemStack key) {
        return TransferSpeed.amount(Math.min(ImporterBlockEntity.BATCH, key.getMaxStackSize()), speedCards());
    }

    /** Ce qu'un passage envoie de liquide ou de produit chimique : 1 000 mB multiplies par les cartes de vitesse. */
    private int fluidBudget() {
        return TransferSpeed.amount(ImporterBlockEntity.FLUID_BATCH, speedCards());
    }

    public boolean hasCard() {
        return items.getStackInSlot(CARD_SLOT).is(PikoItems.CRAFTING_CARD.get());
    }

    /** L'identifiant de la tache que la carte suit, ou {@code null}. */
    @Nullable
    public UUID craftJob() {
        return job;
    }

    /** L'etat de la carte au dernier passage ({@link LineState#EMPTY} sans carte). */
    public LineState cardState() {
        return hasCard() ? cardState : LineState.EMPTY;
    }

    @Override
    public void serverTick() {
        ItemStack wanted = items.getStackInSlot(FILTER_SLOT);
        if (level.getGameTime() % ImporterBlockEntity.INTERVAL != 0) {
            return;
        }
        if (wanted.isEmpty()) {
            idle();
            return;
        }
        StorageNetwork network = StorageNetworkManager.find(level, worldPosition);
        Direction facing = getBlockState().getValue(TransferBlock.FACING);
        if (network == null || !network.isActive()) {
            show(LineState.OFFLINE, 0);
            return;
        }
        PikoFilter piko = PikoFilterItem.filterOf(wanted);
        if (piko != null) {
            exportFiltered(network, facing, piko);
            return;
        }
        // Une cuve chimique remplie dans le filtre : on exporte ce produit de Mekanism vers la cuve touchee (aucun motif n'en fabrique)
        if (fr.piko.compat.mekanism.MekanismCompat.exportChemical(level, worldPosition.relative(facing), facing.getOpposite(), wanted, network,
                fluidBudget())) {
            idle();
            return;
        }
        // Un seau ou une bonbonne pleine dans le filtre : on exporte ce liquide (ou ce gaz) vers le reservoir touche
        var fluid = net.neoforged.neoforge.fluids.FluidUtil.getFluidContained(wanted);
        if (fluid.isPresent()) {
            exportFluid(network, facing, fluid.get());
            return;
        }
        IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(facing), facing.getOpposite());
        if (target == null) {
            idle();
            return;
        }
        ItemStack available = network.extract(wanted, Math.min(ImporterBlockEntity.BATCH, wanted.getMaxStackSize()), true);
        if (available.isEmpty()) {
            // le reseau n'en a plus : la carte en fait fabriquer ce que la cible prend, une pile au plus
            int stack = wanted.getMaxStackSize();
            craft(network, CraftKey.of(wanted), stack - ItemHandlerHelper.insertItemStacked(target, wanted.copyWithCount(stack), true).getCount());
            return;
        }
        idle();
        sendItems(network, target, wanted, itemBudget(wanted));
    }

    /**
     * Envoie jusqu'a {@code total} {@code key} du reseau vers la cible, une pile a la fois, jusqu'a ce que le reseau n'en ait plus ou que la
     * cible refuse. Ce qui ne rentre pas revient au reseau (ou tombe, s'il est plein). Rend ce qui est passe.
     */
    private int sendItems(StorageNetwork network, IItemHandler target, ItemStack key, int total) {
        int sent = 0;
        while (sent < total) {
            int chunk = Math.min(total - sent, key.getMaxStackSize());
            ItemStack available = network.extract(key, chunk, true);
            int accepted = available.isEmpty() ? 0 : available.getCount() - ItemHandlerHelper.insertItemStacked(target, available, true).getCount();
            if (accepted <= 0) {
                break;
            }
            ItemStack taken = network.extract(key, accepted, false);
            if (taken.isEmpty()) {
                break;
            }
            ItemStack rest = ItemHandlerHelper.insertItemStacked(target, taken, false);
            sent += taken.getCount() - rest.getCount();
            if (!rest.isEmpty()) {
                rest = network.insert(rest, false);
                if (!rest.isEmpty()) {
                    Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), rest);
                }
                break;
            }
            if (taken.getCount() < chunk) {
                break;
            }
        }
        return sent;
    }

    private void exportFluid(StorageNetwork network, Direction facing, FluidStack wanted) {
        var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, worldPosition.relative(facing), facing.getOpposite());
        if (tank == null) {
            idle();
            return;
        }
        var available = network.extractFluid(wanted, fluidBudget(), true);
        if (available.isEmpty()) {
            craft(network, CraftKey.of(wanted), tank.fill(wanted.copyWithAmount(FLUID_CRAFT_BATCH), IFluidHandler.FluidAction.SIMULATE));
            return;
        }
        idle();
        int accepted = tank.fill(available, IFluidHandler.FluidAction.SIMULATE);
        if (accepted > 0) {
            var moved = network.extractFluid(wanted, accepted, false);
            int filled = tank.fill(moved, IFluidHandler.FluidAction.EXECUTE);
            if (filled < moved.getAmount()) {
                network.insertFluid(moved.copyWithAmount(moved.getAmount() - filled), false);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------------------- filtre Piko

    /** Un passage avec un filtre Piko : la premiere case, a tour de role, qui a du stock et que la cible prend ; sinon, la carte. */
    private void exportFiltered(StorageNetwork network, Direction facing, PikoFilter filter) {
        List<Integer> slots = filter.slots();
        if (filter.blacklist() || slots.isEmpty()) {
            idle();
            return;
        }
        BlockPos target = worldPosition.relative(facing);
        Direction side = facing.getOpposite();
        IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, target, side);
        IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, target, side);
        int start = Math.floorMod(nextEntry, slots.size());
        for (int k = 0; k < slots.size(); k++) {
            int index = (start + k) % slots.size();
            if (exportEntry(network, filter, slots.get(index), target, side, items, tank)) {
                nextEntry = (index + 1) % slots.size();
                setChanged();
                idle();
                return;
            }
        }
        craftFiltered(network, filter, items, tank);
    }

    /** Envoie ce que la case {@code slot} nomme ; vrai si quelque chose est passe. */
    private boolean exportEntry(StorageNetwork network, PikoFilter filter, int slot, BlockPos target, Direction side,
                                @Nullable IItemHandler items, @Nullable IFluidHandler tank) {
        ItemStack model = filter.get(slot);
        PikoFilter.SlotTag tag = filter.tag(slot);
        // la part du passage qui reste : les variantes d'une case (hors mode exact, ou une etiquette) se partagent un meme passage
        double left = 1;
        if (tag == null) {
            // une cuve chimique remplie : son produit (aucun motif n'en fabrique) ; -1 : ce n'en est pas une, ou pas de Mekanism
            long chemical = MekanismCompat.exportChemicalAmount(level, target, side, model, network, fluidBudget());
            if (chemical >= 0) {
                return chemical > 0;
            }
            if (PikoFilter.WORLD.fluidIn(model).isPresent()) {
                return tank != null && exportFluids(network, tank, fluid -> filter.namesFluid(slot, fluid, PikoFilter.WORLD), fluidBudget());
            }
            // le modele lui-meme d'abord (sans relire le reseau) ; hors mode exact, ses variantes ensuite, avec ce qui reste du passage
            if (items != null) {
                left = exportItems(network, items, List.of(model), left);
            }
            if (left <= 0 || filter.exact()) {
                return left < 1;
            }
        } else if (tag.fluid()) {
            return tank != null && exportFluids(network, tank, fluid -> filter.namesFluid(slot, fluid, PikoFilter.WORLD), fluidBudget());
        }
        if (items == null) {
            return left < 1;
        }
        return exportItems(network, items, networkKeys(network).stream().filter(key -> filter.namesItem(slot, key, PikoFilter.WORLD)).toList(), left) < 1;
    }

    /**
     * Envoie ceux de {@code candidates} que le reseau a et que la cible prend, l'un apres l'autre, tant que le passage n'est pas plein. Un
     * passage vaut 16 de chacun (une pile au plus), multiplies par les cartes de vitesse ; chaque objet envoye en use sa part : avec 8 cartes,
     * 160 lingots de fer et d'or meles, ou 10 epees toutes differentes. {@code left} : la part du passage qui reste ; rend celle qui reste
     * apres (moins que {@code left} si quelque chose est passe).
     */
    private double exportItems(StorageNetwork network, IItemHandler target, List<ItemStack> candidates, double left) {
        for (ItemStack key : candidates) {
            int full = itemBudget(key);
            int budget = (int) Math.floor(left * full + 1e-9);
            if (budget <= 0) {
                continue;
            }
            left -= (double) sendItems(network, target, key, budget) / full;
            if (left <= 1e-9) {
                return 0;
            }
        }
        return left;
    }

    /** Le premier liquide du reseau que {@code wanted} accepte et que la cible prend : jusqu'a {@code budget} mB. Vrai si quelque chose est passe. */
    private static boolean exportFluids(StorageNetwork network, IFluidHandler tank, Predicate<FluidStack> wanted, int budget) {
        for (FluidStack stored : network.fluids()) {
            if (stored.isEmpty() || !wanted.test(stored)) {
                continue;
            }
            FluidStack available = network.extractFluid(stored, budget, true);
            int accepted = available.isEmpty() ? 0 : tank.fill(available, IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            FluidStack moved = network.extractFluid(stored, accepted, false);
            int filled = tank.fill(moved, IFluidHandler.FluidAction.EXECUTE);
            if (filled < moved.getAmount()) {
                network.insertFluid(moved.copyWithAmount(moved.getAmount() - filled), false);
            }
            if (filled > 0) {
                return true;
            }
        }
        return false;
    }

    /** Les objets du reseau (un exemplaire par type), relus au plus tous les {@value #KEY_CACHE_TICKS} ticks. */
    private List<ItemStack> networkKeys(StorageNetwork network) {
        long now = level.getGameTime();
        if (keyCache == null || now - keyCacheAt >= KEY_CACHE_TICKS || now < keyCacheAt) {
            keyCache = network.counts().keySet().stream().map(StackKey::stack).toList();
            keyCacheAt = now;
        }
        return keyCache;
    }

    /**
     * Rien n'est sorti ce passage : avec une carte, la case nommee suivante (un objet ou le liquide d'un contenant, sans etiquette) dont le
     * reseau n'a rien et que la cible prend se fabrique, une pile au plus, comme un filtre d'un seul objet. Les etiquettes et les produits
     * chimiques ne se fabriquent pas.
     */
    private void craftFiltered(StorageNetwork network, PikoFilter filter, @Nullable IItemHandler items, @Nullable IFluidHandler tank) {
        if (following()) {
            show(LineState.RUNNING, jobAmount);
            return;
        }
        if (!hasCard()) {
            show(LineState.SATISFIED, 0);
            return;
        }
        if (level.getGameTime() < retryAt) {
            return; // l'etat du refus reste affiche jusqu'au nouvel essai
        }
        List<Integer> named = filter.slots().stream()
                .filter(slot -> filter.tag(slot) == null && PikoFilter.WORLD.chemicalIn(filter.get(slot)) == null).toList();
        int start = named.isEmpty() ? 0 : Math.floorMod(nextCraft, named.size());
        for (int k = 0; k < named.size(); k++) {
            int index = (start + k) % named.size();
            int slot = named.get(index);
            ItemStack model = filter.get(slot);
            Optional<FluidStack> fluid = PikoFilter.WORLD.fluidIn(model);
            CraftKey key;
            long room;
            if (fluid.isPresent()) {
                // en stock : c'est la cible qui est pleine, rien a fabriquer
                if (tank == null || network.fluids().stream().anyMatch(stored -> filter.namesFluid(slot, stored, PikoFilter.WORLD))) {
                    continue;
                }
                key = CraftKey.of(fluid.get());
                room = tank.fill(fluid.get().copyWithAmount(FLUID_CRAFT_BATCH), IFluidHandler.FluidAction.SIMULATE);
            } else {
                if (items == null) {
                    continue;
                }
                // hors mode exact, la case nomme l'objet quels que soient ses composants : on fabrique l'objet nu
                ItemStack product = filter.exact() ? model : PatternStacks.bare(model);
                int stack = product.getMaxStackSize();
                key = CraftKey.of(product);
                room = stack - ItemHandlerHelper.insertItemStacked(items, product.copyWithCount(stack), true).getCount();
                if (room <= 0) {
                    continue;
                }
                // la cible a de la place : avant de lancer, le stock se relit (une liste d'il y a deux secondes ferait fabriquer ce qui vient
                // d'arriver) ; une fois par tick au plus, et seulement ici : une cible pleine ne fait plus relire tout le reseau a chaque passage
                if (keyCacheAt != level.getGameTime()) {
                    keyCache = null;
                }
                if (inStock(network, filter, slot)) {
                    continue;
                }
            }
            if (room <= 0) {
                continue;
            }
            nextCraft = (index + 1) % named.size();
            craftFluid = fluid.isPresent();
            setChanged();
            craft(network, key, room);
            return;
        }
        show(LineState.SATISFIED, 0);
    }

    private boolean inStock(StorageNetwork network, PikoFilter filter, int slot) {
        if (filter.exact()) {
            return !network.extract(filter.get(slot), 1, true).isEmpty();
        }
        return networkKeys(network).stream().anyMatch(key -> filter.namesItem(slot, key, PikoFilter.WORLD) && !network.extract(key, 1, true).isEmpty());
    }

    /** Rien a fabriquer ce passage : l'etat dit la tache suivie, s'il y en a une, sinon « prete ». */
    private void idle() {
        if (following()) {
            show(LineState.RUNNING, jobAmount);
        } else {
            show(LineState.SATISFIED, 0);
        }
    }

    /**
     * Le reseau n'a plus rien de {@code key} et la cible en prend {@code room} : avec une carte, sans tache en cours et hors de l'attente d'un
     * refus, lance la fabrication de {@code room}, ou d'une seule unite si les ingredients ne couvrent pas la pile.
     */
    private void craft(StorageNetwork network, CraftKey key, long room) {
        if (following()) {
            show(LineState.RUNNING, jobAmount);
            return;
        }
        if (!hasCard() || room <= 0) {
            show(LineState.SATISFIED, 0);
            return;
        }
        long now = level.getGameTime();
        if (now < retryAt) {
            return; // l'etat du refus reste affiche jusqu'au nouvel essai
        }
        long amount = room;
        Launch launch = tryLaunch(network, key, amount);
        if (launch != null && launch.status() == CraftingService.Status.MISSING && amount > 1) {
            amount = 1;
            launch = tryLaunch(network, key, amount);
        }
        if (launch == null) {
            retryAt = now + RETRY_TICKS;
            show(LineStatus.FAILED.state(), 0);
            return;
        }
        if (launch.status() == CraftingService.Status.STARTED && launch.jobId() != null && launch.cpuPos() != null) {
            job = launch.jobId();
            jobCpu = launch.cpuPos();
            jobAmount = amount;
            setChanged();
        } else {
            retryAt = now + RETRY_TICKS;
        }
        // seule une fabrication en cours montre une quantite : l'ecran ne nomme pas l'ingredient manquant
        LineState state = LineStatus.of(launch, amount).state();
        show(state, state == LineState.RUNNING ? amount : 0);
    }

    /** Le lancement, ou {@code null} s'il a leve une exception : le journal le dit une fois, et la carte reessaie plus tard. */
    @Nullable
    private Launch tryLaunch(StorageNetwork network, CraftKey key, long amount) {
        try {
            Launch launch = launch(level, network, key, amount);
            launchFailed = false;
            return launch;
        } catch (RuntimeException e) {
            if (!launchFailed) {
                LOGGER.error("Exportateur de {} : le lancement de {} a echoue, nouvel essai dans {} ticks", worldPosition, key, RETRY_TICKS, e);
            }
            launchFailed = true;
            return null;
        }
    }

    /** Le lancement d'une pile, en automatisme, comme le mainteneur de stock. */
    protected Launch launch(Level level, StorageNetwork network, CraftKey key, long amount) {
        return CraftingService.launch(level, network, key, amount, null, null, CpuSelection.Requester.AUTOMATION);
    }

    /**
     * Vrai tant que la tache lancee par la carte est sur son unite, restitution comprise (son produit n'est pas encore tout dans le reseau),
     * ou que son unite n'est pas chargee. Une tache finie, annulee ou perdue est oubliee.
     */
    private boolean following() {
        if (job == null) {
            return false;
        }
        CraftingCpu cpu = CraftingJobs.find(level, job);
        if (cpu == null && jobCpu != null) {
            if (!level.isLoaded(jobCpu)) {
                return true;
            }
            // l'unite est chargee mais pas encore inscrite (elle s'inscrit au tick qui suit son chargement) : on la lit sur son bloc
            if (level.getBlockEntity(jobCpu) instanceof CraftingCpu there && there.job() != null && there.job().id().equals(job)) {
                cpu = there;
            }
        }
        if (cpu != null) {
            return true;
        }
        job = null;
        jobCpu = null;
        jobAmount = 0;
        setChanged();
        return false;
    }

    private void show(LineState state, long amount) {
        cardState = state;
        cardAmount = amount;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(slot));
        }
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return items;
    }

    @Override
    public MachineLayout guiLayout() {
        return LAYOUT;
    }

    @Override
    public GuiPanel guiPanel() {
        return GuiPanel.EXPORTER;
    }

    @Override
    public int guiValue(GuiValue value) {
        return switch (value) {
            case CRAFT_STATE -> cardState().ordinal();
            case CRAFT_AMOUNT -> hasCard() ? (int) Math.min(cardAmount, Integer.MAX_VALUE) : 0;
            case CRAFT_FLUID -> craftsFluid() ? 1 : 0;
            case FILTER_BLOCKED -> {
                PikoFilter piko = PikoFilterItem.filterOf(items.getStackInSlot(FILTER_SLOT));
                yield piko != null && piko.blacklist() ? 1 : 0;
            }
            default -> 0;
        };
    }

    /** Ce que la carte fait fabriquer est-il un liquide ? Un contenant plein a l'ancienne, ou la derniere case lancee d'un filtre Piko. */
    private boolean craftsFluid() {
        ItemStack wanted = items.getStackInSlot(FILTER_SLOT);
        if (PikoFilterItem.filterOf(wanted) != null) {
            return craftFluid;
        }
        return net.neoforged.neoforge.fluids.FluidUtil.getFluidContained(wanted).isPresent();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("filter", items.serializeNBT(registries));
        if (job != null && jobCpu != null) {
            tag.putUUID("craft_job", job);
            tag.putLong("craft_cpu", jobCpu.asLong());
            tag.putLong("craft_amount", jobAmount);
        }
        if (nextEntry != 0 || nextCraft != 0) {
            tag.putInt("filter_next", nextEntry);
            tag.putInt("craft_next", nextCraft);
        }
        // toujours ecrit : avec un filtre d'une seule case liquide, les deux rangs valent 0 et la tache suivie perdait son « mB » au rechargement
        tag.putBoolean("craft_fluid", craftFluid);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("filter")) {
            items.deserializeNBT(registries, tag.getCompound("filter"));
        }
        // un lien qui ne se lit pas en entier (identifiant ou unite) n'est pas un lien
        boolean linked = tag.hasUUID("craft_job") && tag.contains("craft_cpu", Tag.TAG_LONG);
        job = linked ? tag.getUUID("craft_job") : null;
        jobCpu = linked ? BlockPos.of(tag.getLong("craft_cpu")) : null;
        jobAmount = linked ? Math.max(1, tag.getLong("craft_amount")) : 0;
        // un exportateur d'avant le filtre Piko n'a pas ces balises : il commence a la premiere case
        nextEntry = Math.max(0, tag.getInt("filter_next"));
        nextCraft = Math.max(0, tag.getInt("craft_next"));
        craftFluid = tag.getBoolean("craft_fluid");
    }
}

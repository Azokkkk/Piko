package fr.pikofarm.machine.sequencer;

import fr.piko.api.machine.ProcessingLogic;
import fr.piko.api.menu.GuiValueType;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.api.storage.NetworkStorage;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.ModuleEffects;
import fr.pikofarm.logic.SequencerMath;
import fr.pikofarm.logic.SequencerMath.Operation;
import fr.pikofarm.machine.FarmModularBlockEntity;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchDiskItem;
import fr.pikofarm.research.ResearchState;
import fr.pikofarm.research.ResearchTree;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le sequenceur d'ADN : 200 FE/t, 400 ticks, quatre operations choisies par un bouton. Purification (+10 de qualite jusqu'au
 * plafond du palier, 100 donnees), optimisation et stabilisation (une fois chacune, 200 donnees), copie (une fiole et un flacon de verre
 * donnent deux fioles, 50 donnees ; un disque de recherche et un disque vierge, deux disques, 500 donnees). Il faut un reseau qui a la
 * synthese de la matiere ; les donnees s'y prennent au depart du cycle, tout ou rien, et restent acquises (un credit) si le cycle
 * s'interrompt : le reseau coupe, le cycle attend et finit sans les reprendre.
 * <p>
 * Reussie, la fiole traitee passe en sortie ; la copie sort en sortie et l'original reste en entree. Ratee (10 % x 0,6 par module de
 * stabilite, jamais la copie), la fiole reste telle quelle en entree, les donnees et l'energie sont depensees et un dechet d'ADN sort
 * (au reseau d'abord). Une operation sans effet (deja au plafond, deja optimisee ou stabilisee) ne demarre pas.
 */
public class SequencerBlockEntity extends FarmModularBlockEntity implements MenuButtonHost {
    public static final int INPUT = 0;
    public static final int MEDIUM = 1;
    public static final int OUTPUT = 2;
    public static final int WASTE = 3;
    public static final int CAPACITY = 100_000;
    public static final int ENERGY = 200;
    public static final int TICKS = 400;
    public static final int BUTTON_PREVIOUS = 0;
    public static final int BUTTON_NEXT = 1;

    public static final int STATE_IDLE = 0;
    public static final int STATE_WORKING = 1;
    public static final int STATE_NETWORK = 2;
    public static final int STATE_RESEARCH = 3;
    public static final int STATE_NO_DATA = 4;
    public static final int STATE_NO_EFFECT = 5;
    public static final int STATE_NO_MEDIUM = 6;
    public static final int STATE_OUTPUT_FULL = 7;
    private static final int REFRESH_TICKS = 20;

    private final ProcessingLogic logic = new ProcessingLogic();
    private Operation operation = Operation.PURIFY;
    /** Les donnees deja prises au reseau pour le cycle en cours, pas encore depensees. */
    private long credit;
    /** L'entree et l'operation du cycle en cours : une autre recommence le cycle (le credit reste). */
    private ItemStack working = ItemStack.EMPTY;
    private Operation workingOperation = Operation.PURIFY;
    private boolean research;
    private int clock;
    private int state;
    private int maxProgress = TICKS;
    private int cost = ENERGY;
    private int target;
    private long networkData;
    @Nullable
    private RandomSource random;

    public SequencerBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.SEQUENCER.get(), pos, state, 4, CAPACITY, ENERGY * 4);
    }

    // --- les cases ---

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == INPUT || slot == MEDIUM;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == OUTPUT || slot == WASTE;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        if (slot == INPUT) {
            return stack.is(FarmItems.DNA_VIAL.get()) || stack.is(FarmItems.RESEARCH_DISK.get());
        }
        return slot == MEDIUM && (stack.is(Items.GLASS_BOTTLE) || stack.is(FarmItems.RESEARCH_DISK.get()));
    }

    /** Le palier joue sur le plafond et le gain de la purification, pas sur un lot. */
    @Override
    protected int batch() {
        return 1;
    }

    // --- ce qu'on lui demande ---

    public Operation operation() {
        return operation;
    }

    public void select(Operation operation) {
        this.operation = operation;
        setChanged();
    }

    /** Le hasard des rates ; celui du monde par defaut (les tests le fixent). */
    public void useRandom(RandomSource random) {
        this.random = random;
    }

    public int state() {
        return state;
    }

    @Override
    public boolean menuButton(Player player, int id) {
        if (id == BUTTON_NEXT) {
            select(operation.next());
        } else if (id == BUTTON_PREVIOUS) {
            select(Operation.values()[Math.floorMod(operation.ordinal() - 1, Operation.values().length)]);
        } else {
            return false;
        }
        return true;
    }

    // --- le travail ---

    @Override
    protected void work() {
        if (clock++ % REFRESH_TICKS == 0) {
            research = FarmNetwork.research(level, worldPosition).has(ResearchTree.MATTER_SYNTHESIS);
            networkData = FarmNetwork.data(level, worldPosition);
        }
        Optional<NetworkStorage> network = FarmNetwork.find(level, worldPosition);
        ItemStack input = items.getStackInSlot(INPUT);
        if (!ItemStack.matches(input, working) || operation != workingOperation) {
            working = input.copy();
            workingOperation = operation;
            logic.setProgress(0);
        }
        Optional<ItemStack> result = result(input);
        target = result.flatMap(DnaVialItem::dna).or(() -> DnaVialItem.dna(input)).map(Dna::quality).orElse(0);
        long price = SequencerMath.cost(operation, input.is(FarmItems.RESEARCH_DISK.get()));
        boolean canRun = false;
        if (input.isEmpty()) {
            state = STATE_IDLE;
        } else if (network.isEmpty()) {
            state = STATE_NETWORK;
        } else if (!research) {
            state = STATE_RESEARCH;
        } else if (result.isEmpty()) {
            state = STATE_NO_EFFECT;
        } else if (operation == Operation.COPY && !mediumFits(input)) {
            state = STATE_NO_MEDIUM;
        } else if (!items.getStackInSlot(OUTPUT).isEmpty() || (operation != Operation.COPY && !wasteFits())) {
            state = STATE_OUTPUT_FULL;
        } else if (credit < price && !FarmNetwork.spendData(level, worldPosition, price - credit)) {
            state = STATE_NO_DATA;
        } else {
            // les donnees du cycle sont prises une fois, au depart : un credit qui survit a une coupure
            if (credit < price) {
                credit = price;
                setChanged();
            }
            state = STATE_WORKING;
            canRun = true;
        }
        ModuleEffects effects = effects();
        maxProgress = Math.max(1, (int) Math.round(TICKS / effects.speedFactor()));
        cost = Math.max(1, (int) Math.round(ENERGY * effects.energyFactor()));
        // a l'arret (reseau, donnees, sortie), le cycle attend au lieu de repartir de zero
        ProcessingLogic.TickResult tick = canRun ? logic.tick(energy.getEnergyStored(), cost, maxProgress, true)
                : new ProcessingLogic.TickResult(0, false);
        if (tick.energyUsed() > 0) {
            energy.forceExtract(tick.energyUsed());
            setChanged();
        }
        if (tick.completed()) {
            complete(input, result.get(), price, network);
        }
        setLit(tick.energyUsed() > 0);
    }

    /** Ce que l'operation choisie fait de cette entree ; vide si elle n'a pas d'effet (ou ne s'applique pas a cette entree). */
    private Optional<ItemStack> result(ItemStack input) {
        if (input.is(FarmItems.RESEARCH_DISK.get())) {
            return operation == Operation.COPY ? Optional.of(input.copyWithCount(1)) : Optional.empty();
        }
        return DnaVialItem.dna(input).flatMap(dna -> {
            Dna next = switch (operation) {
                case PURIFY -> dna.withQuality(SequencerMath.purified(dna.quality(), tier()));
                case OPTIMISE -> dna.withOptimised();
                case STABILISE -> dna.withStabilised();
                case COPY -> dna;
            };
            return operation != Operation.COPY && next.equals(dna) ? Optional.empty() : Optional.of(DnaVialItem.of(next));
        });
    }

    /** La copie demande un flacon de verre pour une fiole, un disque de recherche vierge pour un disque. */
    private boolean mediumFits(ItemStack input) {
        ItemStack medium = items.getStackInSlot(MEDIUM);
        if (input.is(FarmItems.RESEARCH_DISK.get())) {
            return medium.is(FarmItems.RESEARCH_DISK.get()) && ResearchDiskItem.state(medium).equals(ResearchState.NONE);
        }
        return medium.is(Items.GLASS_BOTTLE);
    }

    /** Un rate possible demande la place d'un dechet d'ADN. */
    private boolean wasteFits() {
        ItemStack waste = items.getStackInSlot(WASTE);
        return waste.isEmpty() || (waste.is(FarmItems.DNA_WASTE.get()) && waste.getCount() < waste.getMaxStackSize());
    }

    private void complete(ItemStack input, ItemStack result, long price, Optional<NetworkStorage> network) {
        credit = Math.max(0, credit - price);
        RandomSource dice = random != null ? random : level.random;
        boolean failed = operation != Operation.COPY && dice.nextDouble() < SequencerMath.failure(moduleCount(ModuleKind.STABILITY));
        if (failed) {
            // la fiole reste telle quelle en entree ; le dechet va au reseau d'abord
            ItemStack waste = new ItemStack(FarmItems.DNA_WASTE.get());
            ItemStack left = network.map(n -> n.insert(waste, false)).orElse(waste);
            if (!left.isEmpty()) {
                ItemStack held = items.getStackInSlot(WASTE);
                items.setStackInSlot(WASTE, held.isEmpty() ? left : held.copyWithCount(held.getCount() + left.getCount()));
            }
        } else if (operation == Operation.COPY) {
            items.setStackInSlot(OUTPUT, result);
            ItemStack medium = items.getStackInSlot(MEDIUM);
            items.setStackInSlot(MEDIUM, medium.copyWithCount(medium.getCount() - 1));
        } else {
            items.setStackInSlot(OUTPUT, result);
            items.setStackInSlot(INPUT, ItemStack.EMPTY);
        }
        if (!failed) {
            FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.FIRST_SEQUENCING, null);
        }
        cycleCompleted();
        setChanged();
    }

    /** Le rendu du bloc colore l'helice selon la qualite de la fiole en cours. */
    @Override
    protected ItemStack display() {
        ItemStack input = items.getStackInSlot(INPUT);
        return input.is(FarmItems.DNA_VIAL.get()) ? input : ItemStack.EMPTY;
    }

    // --- l'ecran ---

    @Override
    protected int progress() {
        return logic.getProgress();
    }

    @Override
    protected int maxProgress() {
        return maxProgress;
    }

    @Override
    protected int energyPerTick() {
        return cost;
    }

    @Override
    public int guiValue(Holder<GuiValueType> value) {
        if (value.is(FarmGuiValues.SEQUENCER_STATE.getKey())) {
            return state;
        }
        if (value.is(FarmGuiValues.SEQUENCER_OPERATION.getKey())) {
            return operation.ordinal();
        }
        if (value.is(FarmGuiValues.QUALITY.getKey())) {
            return DnaVialItem.dna(items.getStackInSlot(INPUT)).map(Dna::quality).orElse(0);
        }
        if (value.is(FarmGuiValues.SEQUENCER_TARGET.getKey())) {
            return target;
        }
        if (value.is(FarmGuiValues.RESEARCH_DATA.getKey())) {
            return (int) Math.min(Integer.MAX_VALUE, networkData + credit);
        }
        return super.guiValue(value);
    }

    // --- la sauvegarde ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("progress", logic.getProgress());
        tag.putString("operation", operation.getSerializedName());
        tag.putLong("credit", credit);
        tag.putString("working_operation", workingOperation.getSerializedName());
        if (!working.isEmpty()) {
            tag.put("working", working.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        logic.setProgress(tag.getInt("progress"));
        operation = byName(tag.getString("operation"));
        workingOperation = byName(tag.getString("working_operation"));
        credit = Math.max(0, tag.getLong("credit"));
        working = tag.contains("working", Tag.TAG_COMPOUND) ? ItemStack.parseOptional(registries, tag.getCompound("working")) : ItemStack.EMPTY;
    }

    private static Operation byName(String name) {
        for (Operation candidate : Operation.values()) {
            if (candidate.getSerializedName().equals(name)) {
                return candidate;
            }
        }
        return Operation.PURIFY;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SequencerMenu(id, inventory, this);
    }
}

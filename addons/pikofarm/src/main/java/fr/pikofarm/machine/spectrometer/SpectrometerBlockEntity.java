package fr.pikofarm.machine.spectrometer;

import fr.piko.api.machine.ProcessingLogic;
import fr.piko.api.menu.GuiValueType;
import fr.pikofarm.compat.productivebees.CombBridge;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.AnalysisMath;
import fr.pikofarm.logic.ModuleEffects;
import fr.pikofarm.machine.FarmModularBlockEntity;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmKinds;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import fr.pikofarm.research.ResearchTree;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le spectrometre de matiere : 8 objets de rang I d'une meme matiere deviennent une fiole d'ADN, en 400 ticks a 60 FE/t. Relie
 * a un reseau qui connait l'extraction d'ADN, la fiole y va d'abord ; chaque analyse rapporte des donnees de recherche. Son palier
 * ne fait pas de lot : il monte la plage de qualite de l'ADN (40-65, 50-75, 60-85, 70-90 %). Les rayons de Productive Bees
 * s'analysent comme la ressource de leur abeille, avec +10 de qualite (R42, {@link CombBridge}).
 */
public class SpectrometerBlockEntity extends FarmModularBlockEntity {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    public static final int CAPACITY = 40_000;
    public static final int ENERGY = 60;
    public static final int TICKS = 400;
    /** Le rang qu'il analyse seul, et celui qu'ouvre la synthese de la matiere sur son reseau. */
    public static final int STANDALONE_RANK = 1;
    public static final int NETWORK_RANK = 2;
    public static final long NEW_DATA = 100;
    public static final long KNOWN_DATA = 10;
    public static final long MAX_PENDING = 100_000;

    public static final int STATE_IDLE = 0;
    public static final int STATE_WORKING = 1;
    public static final int STATE_RANK = 2;
    public static final int STATE_NOT_REPLICABLE = 3;
    public static final int STATE_OUTPUT_FULL = 4;
    /** Une definition du rang III sans module quantique dans la baie reliee : l'objet reste dans sa case. */
    public static final int STATE_QUANTUM = 5;
    /** Le rang a partir duquel l'analyse demande un module quantique (8.2). */
    public static final int QUANTUM_RANK = 3;

    private final ProcessingLogic logic = new ProcessingLogic();
    private int maxProgress = TICKS;
    private int cost = ENERGY;
    private int state;
    private long pending;
    private int maxRank = STANDALONE_RANK;
    private int rankClock = 20;

    public SpectrometerBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.SPECTROMETER.get(), pos, state, 2, CAPACITY, ENERGY * 4);
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == INPUT;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == OUTPUT;
    }

    /**
     * L'automatisation n'apporte que ce qui s'analyse ici : une matiere connue, de son rang, avec le module quantique pour le rang III ;
     * le reste bloquerait la machine.
     */
    @Override
    protected boolean acceptsFromAutomation(int slot, ItemStack stack) {
        try {
            ResourceCatalog catalog = ResourceCatalog.get();
            return resourceOf(catalog, stack).flatMap(catalog::definition).filter(d -> d.rank() <= maxRank && !needsQuantum(d)).isPresent();
        } catch (RuntimeException e) {
            return false;
        }
    }

    public int state() {
        return state;
    }

    /** Une analyse, un traitement : le palier joue sur la qualite ({@link #rollQuality}), pas sur le nombre. */
    @Override
    protected int batch() {
        return 1;
    }

    /** La qualite d'un ADN tire de cette matiere : la plage du palier, les modules de precision, le plafond des alliages. */
    public int rollQuality(RandomSource random, ResourceDefinition definition) {
        return rollQuality(random, definition, 0);
    }

    /** La meme, plus un bonus (+10 pour un rayon de Productive Bees), sans depasser 100. */
    public int rollQuality(RandomSource random, ResourceDefinition definition, int bonus) {
        return AnalysisMath.roll(random, tier(), effects().precision(), definition.alloy(), bonus);
    }

    /** La matiere de cet objet : une forme connue du catalogue, sinon la ressource d'un rayon de Productive Bees. */
    private static Optional<ResourceLocation> resourceOf(ResourceCatalog catalog, ItemStack stack) {
        return catalog.forItem(stack).or(() -> CombBridge.resource(stack));
    }

    /** Une definition du rang III, sans module quantique dans la baie reliee. */
    private boolean needsQuantum(ResourceDefinition definition) {
        return definition.rank() >= QUANTUM_RANK && moduleCount(fr.pikofarm.machine.module.ModuleKind.QUANTUM) == 0;
    }

    /** Le plus haut rang qu'il analyse en ce moment : le rang II sur un reseau qui a la synthese de la matiere, relu toutes les 20 ticks. */
    public int maxRank() {
        return maxRank;
    }

    @Override
    protected void work() {
        if (++rankClock >= 20) {
            rankClock = 0;
            maxRank = FarmNetwork.maxRank(FarmNetwork.research(level, worldPosition));
        }
        if (level != null && level.getGameTime() % 20 == 0) {
            returnOutput();
        }
        ItemStack input = items.getStackInSlot(INPUT);
        ResourceCatalog catalog = ResourceCatalog.get();
        Optional<ResourceLocation> id = input.isEmpty() ? Optional.empty() : resourceOf(catalog, input);
        Optional<ResourceDefinition> definition = id.flatMap(catalog::definition);
        boolean canRun = false;
        if (input.isEmpty()) {
            state = STATE_IDLE;
        } else if (definition.isEmpty()) {
            state = STATE_NOT_REPLICABLE;
        } else if (definition.get().rank() > maxRank) {
            state = STATE_RANK;
        } else if (needsQuantum(definition.get())) {
            state = STATE_QUANTUM;
        } else if (!items.getStackInSlot(OUTPUT).isEmpty()) {
            state = STATE_OUTPUT_FULL;
        } else {
            canRun = input.getCount() >= count(definition.get());
            state = canRun ? STATE_WORKING : STATE_IDLE;
        }
        ModuleEffects effects = effects();
        maxProgress = Math.max(1, (int) Math.round(TICKS / effects.speedFactor()));
        cost = Math.max(1, (int) Math.round(ENERGY * effects.energyFactor()));
        ProcessingLogic.TickResult result = logic.tick(energy.getEnergyStored(), cost, maxProgress, canRun);
        if (result.energyUsed() > 0) {
            energy.forceExtract(result.energyUsed());
            setChanged();
        }
        if (result.completed()) {
            complete(id.get(), definition.get(), catalog.forItem(input).isEmpty() ? CombBridge.QUALITY_BONUS : 0);
        }
        if (pending > 0 && level != null && level.getGameTime() % 20 == 0) {
            pending = FarmNetwork.flushData(level, worldPosition, pending);
        }
        setLit(result.energyUsed() > 0);
    }

    /** Relie avec l'extraction, la fiole restee en sortie (disques pleins un moment) part au reseau des qu'un disque la prend. */
    private void returnOutput() {
        Optional<Dna> dna = DnaVialItem.dna(items.getStackInSlot(OUTPUT));
        if (dna.isPresent() && FarmNetwork.research(level, worldPosition).has(ResearchTree.DNA_EXTRACTION)
                && FarmNetwork.find(level, worldPosition).map(n -> n.insertResource(FarmKinds.DNA.get(), dna.get(), 1, false) == 1).orElse(false)) {
            items.setStackInSlot(OUTPUT, ItemStack.EMPTY);
            setChanged();
        }
    }

    private static int count(ResourceDefinition definition) {
        return definition.analysisCount().orElse(AnalysisMath.count(definition.rank()));
    }

    private void complete(ResourceLocation id, ResourceDefinition definition, int bonus) {
        items.extractItem(INPUT, count(definition), false);
        Dna dna = new Dna(id, rollQuality(level.random, definition, bonus));
        boolean stored = FarmNetwork.research(level, worldPosition).has(ResearchTree.DNA_EXTRACTION)
                && FarmNetwork.find(level, worldPosition).map(n -> n.insertResource(FarmKinds.DNA.get(), dna, 1, false) == 1).orElse(false);
        if (!stored) {
            items.setStackInSlot(OUTPUT, DnaVialItem.of(dna));
        }
        long gained = FarmNetwork.discover(level, worldPosition, id) ? NEW_DATA : KNOWN_DATA;
        pending = Math.min(MAX_PENDING, pending + gained);
        pending = FarmNetwork.flushData(level, worldPosition, pending);
        FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.FIRST_DNA, null);
        cycleCompleted();
        setChanged();
    }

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
        if (value.is(FarmGuiValues.ANALYSIS_STATE.getKey())) {
            return state;
        }
        return super.guiValue(value);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("progress", logic.getProgress());
        tag.putLong("pending", pending);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        logic.setProgress(tag.getInt("progress"));
        pending = Math.max(0, Math.min(MAX_PENDING, tag.getLong("pending")));
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SpectrometerMenu(id, inventory, this);
    }

    /** L'hologramme du dome : l'echantillon pose dans la machine. */
    @Override
    protected ItemStack display() {
        return items.getStackInSlot(INPUT);
    }
}

package fr.pikofarm.machine.synthesizer;

import fr.piko.api.machine.ProcessingLogic;
import fr.piko.api.menu.GuiValueType;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.api.storage.NetworkStorage;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.AnalysisMath;
import fr.pikofarm.logic.ModuleEffects;
import fr.pikofarm.logic.SynthesisMath;
import fr.pikofarm.logic.WasteMath;
import fr.pikofarm.machine.FarmModularBlockEntity;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.registry.FarmKinds;
import fr.pikofarm.registry.FarmTags;
import fr.pikofarm.research.ResearchTree;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le synthetiseur de matiere : un ADN sert de modele (jamais consomme), la matiere brute et un catalyseur deviennent la forme produite
 * de la matiere. La duree et l'energie suivent la stabilite et la qualite (SynthesisMath). Relie a un reseau qui connait la synthese de
 * base, il y lit l'ADN, y tire matiere et catalyseur et y verse ce qu'il produit ; sinon il marche avec ses seules cases. A un palier, un
 * cycle de meme duree fait un lot de N syntheses, reglees a chaque tick sur la matiere, les usages du catalyseur et la place en
 * sortie, a N fois l'energie par tick. Chaque operation peut rater : elle rend alors un dechet, dans la case des dechets ou au
 * reseau, et prend quand meme sa matiere et son usage de catalyseur.
 */
public class SynthesizerBlockEntity extends FarmModularBlockEntity implements MenuButtonHost {
    public static final int VIAL = 0;
    public static final int MATTER = 1;
    public static final int CATALYST = 2;
    public static final int OUTPUT = 3;
    /** La case des dechets, ajoutee un synthetiseur relu la gagne (FarmMachineBlockEntity.keepSlots). */
    public static final int WASTE = 4;
    public static final int CAPACITY = 60_000;
    /** Le rang qu'il synthetise seul, et celui qu'ouvre la synthese de la matiere sur son reseau. */
    public static final int STANDALONE_RANK = 1;
    public static final int NETWORK_RANK = 2;
    public static final int MATTER_RESERVE = 64;
    public static final int MATTER_PULL = 16;
    public static final long MAX_PENDING = 100_000;
    public static final int BUTTON_PREVIOUS = 0;
    public static final int BUTTON_NEXT = 1;

    public static final int STATE_IDLE = 0;
    public static final int STATE_WORKING = 1;
    public static final int STATE_NO_DNA = 2;
    public static final int STATE_UNKNOWN = 3;
    public static final int STATE_RANK = 4;
    public static final int STATE_NO_MATTER = 5;
    public static final int STATE_NO_CATALYST = 6;
    public static final int STATE_OUTPUT_FULL = 7;
    /** Une definition qui demande un module (le diamant, la pression : R34) et une baie sans lui. */
    public static final int STATE_MODULE = 8;
    /** Une fiole du rang IV : seul le fabricateur Piko la synthetise. */
    public static final int STATE_FABRICATOR = 9;
    /** Le rang que le synthetiseur ne fait jamais : le rang IV va au fabricateur Piko (spec 8.4). */
    public static final int FABRICATOR_RANK = 4;
    private static final int REFRESH_TICKS = 20;

    private final ProcessingLogic logic = new ProcessingLogic();
    private Optional<ResourceLocation> selected = Optional.empty();
    private int matter;
    private int cycles;
    private long pending;
    private int state;
    private int maxProgress;
    private int cost;
    private int quality;
    /** Les syntheses du lot en cours, reglees a chaque tick. */
    private int operations;
    /** Le risque de rate d'une operation de l'ADN en cours, et le hasard qui le tire (celui du monde, sauf tests). */
    private double risk;
    private int stability = 100;
    @Nullable
    private RandomSource random;
    private boolean basic;
    private int maxRank = STANDALONE_RANK;
    /** Le catalyseur que demande l'ADN en cours, pour l'ecran. */
    private int catalystId;
    private Map<Dna, Long> networkDna = Map.of();
    private int clock = REFRESH_TICKS;
    /** La signature du cycle entame, sauvegardee : la progression la suit a la relecture. */
    @Nullable
    private Dna working;
    @Nullable
    private Dna current;

    public SynthesizerBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.SYNTHESIZER.get(), pos, state, 5, CAPACITY, SynthesisMath.BASE_ENERGY * 4);
    }

    // --- les cases ---

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == MATTER || slot == CATALYST;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == OUTPUT || slot == WASTE;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case VIAL -> DnaVialItem.dna(stack).isPresent();
            case MATTER -> stack.is(FarmItems.RAW_MATTER.get());
            case CATALYST -> stack.is(FarmTags.Items.CATALYSTS);
            default -> false;
        };
    }

    public int matter() {
        return matter;
    }

    public int state() {
        return state;
    }

    public Optional<ResourceLocation> selected() {
        return selected;
    }

    /** Le hasard des rates : celui du monde par defaut ; un test en pose un autre pour un resultat sur. */
    public void useRandom(RandomSource random) {
        this.random = random;
    }

    /** Le risque de rate d'une operation de l'ADN en cours, de 0 a 0,5. */
    public double wasteRisk() {
        return risk;
    }

    // --- le travail ---

    @Override
    protected void work() {
        Optional<NetworkStorage> network = basic ? FarmNetwork.find(level, worldPosition) : Optional.empty();
        if (++clock >= REFRESH_TICKS) {
            clock = 0;
            var research = FarmNetwork.research(level, worldPosition);
            basic = research.has(ResearchTree.BASIC_SYNTHESIS);
            maxRank = FarmNetwork.maxRank(research);
            network = basic ? FarmNetwork.find(level, worldPosition) : Optional.empty();
            networkDna = network.map(n -> n.resources(FarmKinds.DNA.get())).orElse(Map.of());
        }
        fillMatter();
        if (clock == 0 && network.isPresent()) {
            returnOutput(network.get());
        }
        Optional<Dna> dna = DnaVialItem.dna(items.getStackInSlot(VIAL)).or(this::networkTarget);
        // une autre signature recommence le cycle ; une signature absente un moment (fiole retiree, reseau pas encore lu) le met en pause
        if (dna.isPresent() && !dna.get().equals(working)) {
            working = dna.get();
            logic.setProgress(0);
        }
        current = dna.orElse(null);
        quality = dna.map(Dna::quality).orElse(0);
        ResourceCatalog catalog = ResourceCatalog.get();
        Optional<ResourceDefinition> definition = dna.flatMap(d -> catalog.definition(d.resource()));
        // un alliage fusionne garde la stabilite pleine de sa definition, sans la perte de l'alliage analyse
        boolean fused = dna.map(Dna::fused).orElse(false);
        stability = SynthesisMath.stability(definition.map(d -> AnalysisMath.stability(d.stability(), d.alloy() && !fused)).orElse(100),
                dna.map(Dna::stabilised).orElse(false));
        risk = dna.isPresent() && definition.isPresent() ? WasteMath.risk(quality, stability, moduleCount(ModuleKind.STABILITY)) : 0;
        ItemStack product = dna.map(d -> catalog.product(d.resource())).orElse(ItemStack.EMPTY);
        boolean canRun = false;
        operations = 0;
        catalystId = definition.flatMap(d -> BuiltInRegistries.ITEM.getOptional(d.catalyst())).map(i -> BuiltInRegistries.ITEM.getId(i) + 1).orElse(0);
        if (dna.isEmpty()) {
            state = STATE_NO_DNA;
        } else if (definition.isEmpty() || product.isEmpty()) {
            state = STATE_UNKNOWN;
        } else if (definition.get().rank() >= FABRICATOR_RANK) {
            state = STATE_FABRICATOR;
        } else if (definition.get().rank() > maxRank) {
            state = STATE_RANK;
        } else if (definition.get().requiredModule().isPresent() && !hasModule(definition.get().requiredModule().get())) {
            state = STATE_MODULE;
        } else {
            ResourceDefinition def = definition.get();
            if (matter < def.matter() * batch() && network.isPresent()) {
                pullMatter(network.get());
            }
            Optional<Item> catalyst = BuiltInRegistries.ITEM.getOptional(def.catalyst());
            if (catalyst.isPresent() && network.isPresent() && !items.getStackInSlot(CATALYST).is(catalyst.get())) {
                swapCatalyst(network.get(), catalyst.get());
            }
            if (matter < def.matter()) {
                state = STATE_NO_MATTER;
            } else if (catalyst.isEmpty() || !items.getStackInSlot(CATALYST).is(catalyst.get())) {
                state = STATE_NO_CATALYST;
            } else if ((operations = operations(def, product, dna.get().quality(), network)) == 0) {
                state = STATE_OUTPUT_FULL;
            } else {
                state = STATE_WORKING;
                canRun = true;
            }
        }
        ModuleEffects effects = effects();
        maxProgress = SynthesisMath.ticks(stability, effects.speedFactor());
        double energyFactor = effects.energyFactor() * SynthesisMath.energyFactor(dna.map(Dna::optimised).orElse(false))
                * (hasYield() ? SynthesisMath.YIELD_ENERGY_FACTOR : 1);
        cost = SynthesisMath.energyPerTick(stability, quality, energyFactor) * Math.max(1, operations);
        // a l'arret (matiere, catalyseur, sortie), le cycle attend au lieu de repartir de zero
        ProcessingLogic.TickResult result = canRun ? logic.tick(energy.getEnergyStored(), cost, maxProgress, true)
                : new ProcessingLogic.TickResult(0, false);
        if (result.energyUsed() > 0) {
            energy.forceExtract(result.energyUsed());
            setChanged();
        }
        if (result.completed()) {
            complete(dna.get(), definition.get(), product, network);
        }
        if (pending > 0 && level != null && level.getGameTime() % REFRESH_TICKS == 0) {
            pending = FarmNetwork.flushData(level, worldPosition, pending);
        }
        setLit(result.energyUsed() > 0);
    }

    /** Le module qu'une definition demande est-il dans la baie reliee ? Un identifiant inconnu ne l'est jamais. */
    private boolean hasModule(ResourceLocation module) {
        return ModuleKind.byId(module).map(kind -> moduleCount(kind) > 0).orElse(false);
    }

    /** Relie, ce qui est reste dans la sortie et dans la case des dechets (reseau plein ou coupe un moment) repart au reseau. */
    private void returnOutput(NetworkStorage network) {
        for (int slot : new int[] {OUTPUT, WASTE}) {
            ItemStack out = items.getStackInSlot(slot);
            if (!out.isEmpty()) {
                ItemStack left = network.insert(out.copy(), false);
                if (left.getCount() != out.getCount()) {
                    items.setStackInSlot(slot, left);
                    setChanged();
                }
            }
        }
    }

    /** Le dechet d'un rate : de la matiere instable sous 40 de stabilite, un dechet de matiere sinon. */
    private ItemStack wasteItem() {
        return new ItemStack(WasteMath.unstable(stability) ? FarmItems.UNSTABLE_MATTER.get() : FarmItems.MATTER_WASTE.get());
    }

    /** La matiere de la case passe dans la reserve interne. */
    private void fillMatter() {
        ItemStack stack = items.getStackInSlot(MATTER);
        int moved = Math.min(stack.getCount(), MATTER_RESERVE - matter);
        if (moved > 0) {
            items.extractItem(MATTER, moved, false);
            matter += moved;
            setChanged();
        }
    }

    /**
     * Relie, le synthetiseur prend au reseau le catalyseur de l'ADN en cours. S'il en tient un autre (l'ADN a change, une commande
     * demande une autre matiere), il le rend d'abord au reseau, et seulement si le reseau a le bon et peut reprendre l'ancien en
     * entier : rien ne se perd (revue finale).
     */
    private void swapCatalyst(NetworkStorage network, Item wanted) {
        if (network.extract(new ItemStack(wanted), 1, true).isEmpty()) {
            return;
        }
        ItemStack held = items.getStackInSlot(CATALYST);
        if (!held.isEmpty()) {
            if (!network.insert(held.copy(), true).isEmpty()) {
                return;
            }
            ItemStack left = network.insert(held.copy(), false);
            items.setStackInSlot(CATALYST, left);
            if (!left.isEmpty()) {
                return;
            }
        }
        ItemStack pulled = network.extract(new ItemStack(wanted), 1, false);
        if (!pulled.isEmpty()) {
            items.setStackInSlot(CATALYST, pulled);
        }
    }

    private void pullMatter(NetworkStorage network) {
        int wanted = Math.min(MATTER_PULL, MATTER_RESERVE - matter);
        if (wanted > 0) {
            matter += network.extract(new ItemStack(FarmItems.RAW_MATTER.get()), wanted, false).getCount();
            setChanged();
        }
    }

    /** La meilleure copie, dans le reseau, de la matiere choisie. */
    private Optional<Dna> networkTarget() {
        if (!basic || selected.isEmpty()) {
            return Optional.empty();
        }
        return networkDna.keySet().stream().filter(d -> d.resource().equals(selected.get())).reduce(Dna::better);
    }
    /**
     * Les syntheses du lot : au plus N (le palier), autant que la matiere, les usages du catalyseur, la case de sortie (produits et
     * bonus compris) et, si l'ADN peut rater, la case des dechets en permettent ; 0 si une case est pleine. Relie, le reseau prend
     * d'abord ce qu'il peut : les dechets qu'il prendrait ne demandent pas de place dans leur case, la matiere instable du rang
     * III (pile de 1) ne bride donc plus le lot.
     */
    private int operations(ResourceDefinition definition, ItemStack product, int dnaQuality, Optional<NetworkStorage> network) {
        ItemStack catalyst = items.getStackInSlot(CATALYST);
        int uses = catalyst.isDamageableItem() ? catalyst.getMaxDamage() - catalyst.getDamageValue() : catalyst.getCount();
        int most = Math.min(batch(), Math.min(matter / Math.max(1, definition.matter()), uses));
        ItemStack out = items.getStackInSlot(OUTPUT);
        int room = out.isEmpty() ? product.getMaxStackSize() : ItemStack.isSameItemSameComponents(out, product) ? out.getMaxStackSize() - out.getCount() : 0;
        if (risk > 0) {
            ItemStack waste = wasteItem();
            ItemStack held = items.getStackInSlot(WASTE);
            int slotRoom = held.isEmpty() ? waste.getMaxStackSize()
                    : ItemStack.isSameItemSameComponents(held, waste) ? held.getMaxStackSize() - held.getCount() : 0;
            int candidates = most;
            int networkRoom = network.map(n -> candidates - n.insert(waste.copyWithCount(Math.max(1, candidates)), true).getCount())
                    .orElse(0);
            most = Math.min(most, slotRoom + Math.max(0, networkRoom));
        }
        for (int n = most; n > 0; n--) {
            if (made(definition, product, dnaQuality, n).getCount() <= room) {
                return n;
            }
        }
        return 0;
    }

    /**
     * Ce que donnent les {@code n} prochaines syntheses : n produits, le bonus d'un ADN parfait tous les 4 cycles, celui du module de
     * rendement tous les 8 et celui d'une variante (R56, le fer renforce tous les 2), sur le meme compte de cycles ; ils s'ajoutent.
     */
    private ItemStack made(ResourceDefinition definition, ItemStack product, int dnaQuality, int n) {
        int bonus = SynthesisMath.bonus(cycles, n, SynthesisMath.bonusEvery(dnaQuality), hasYield() ? SynthesisMath.YIELD_BONUS_EVERY : 0,
                definition.bonusEvery().orElse(0));
        return product.copyWithCount(product.getCount() * n + bonus);
    }

    /** Un module de rendement dans la baie reliee. */
    private boolean hasYield() {
        return moduleCount(ModuleKind.YIELD) > 0;
    }

    private void complete(Dna dna, ResourceDefinition definition, ItemStack product, Optional<NetworkStorage> network) {
        int n = Math.max(1, operations);
        matter -= definition.matter() * n;
        ItemStack catalyst = items.getStackInSlot(CATALYST).copy();
        if (catalyst.isDamageableItem()) {
            catalyst.setDamageValue(catalyst.getDamageValue() + n);
            if (catalyst.getDamageValue() >= catalyst.getMaxDamage()) {
                catalyst = ItemStack.EMPTY;
            }
        } else {
            catalyst.shrink(n);
        }
        items.setStackInSlot(CATALYST, catalyst);
        // chaque operation tire son rate : un dechet au lieu de la ressource
        RandomSource dice = random != null ? random : level.random;
        int failed = 0;
        for (int i = 0; i < n; i++) {
            failed += dice.nextDouble() < risk ? 1 : 0;
        }
        int succeeded = n - failed;
        if (succeeded > 0) {
            ItemStack made = made(definition, product, dna.quality(), succeeded);
            cycles += succeeded;
            ItemStack left = made;
            if (network.isPresent()) {
                left = network.get().insert(made, false);
                if (left.getCount() < made.getCount()) {
                    FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.NETWORK_SYNTHESIS, null);
                }
            }
            store(OUTPUT, left);
        }
        if (failed > 0) {
            ItemStack waste = wasteItem().copyWithCount(failed);
            store(WASTE, network.isPresent() ? network.get().insert(waste, false) : waste);
        }
        pending = Math.min(MAX_PENDING, pending + n);
        FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.FIRST_SYNTHESIS, null);
        cycleCompleted();
        setChanged();
    }

    /** Ce qui reste d'un produit ou d'un dechet, dans sa case (operations() a garde la place). */
    private void store(int slot, ItemStack left) {
        if (left.isEmpty()) {
            return;
        }
        ItemStack held = items.getStackInSlot(slot);
        if (held.isEmpty()) {
            items.setStackInSlot(slot, left);
        } else {
            held.grow(left.getCount());
            items.setStackInSlot(slot, held);
        }
    }

    /** La ressource qui prend forme dans la chambre : le produit de l'ADN en cours, s'il est connu. */
    @Override
    protected ItemStack display() {
        return current == null ? ItemStack.EMPTY : ResourceCatalog.get().product(current.resource());
    }

    // --- le choix de l'ADN ---

    @Override
    public boolean menuButton(Player player, int id) {
        if (id != BUTTON_PREVIOUS && id != BUTTON_NEXT) {
            return false;
        }
        try {
            List<ResourceLocation> choices = choices();
            if (choices.isEmpty()) {
                select(Optional.empty());
                return true;
            }
            // le cycle passe par « aucun » (position -1) : c'est ainsi qu'on arrete une machine reliee
            int at = selected.map(choices::indexOf).orElse(-1);
            int next = Math.floorMod(at + 1 + (id == BUTTON_NEXT ? 1 : -1), choices.size() + 1) - 1;
            select(next < 0 ? Optional.empty() : Optional.of(choices.get(next)));
        } catch (RuntimeException e) {
            PikoFarm.LOGGER.warn("PikoFarm : choix d'ADN impossible", e);
        }
        return true;
    }

    /** Les matieres dont le reseau a l'ADN, dans l'ordre des identifiants ; rien sans la synthese de base. */
    private List<ResourceLocation> choices() {
        if (level == null || !FarmNetwork.research(level, worldPosition).has(ResearchTree.BASIC_SYNTHESIS)) {
            return List.of();
        }
        Map<Dna, Long> dna = FarmNetwork.find(level, worldPosition).map(n -> n.resources(FarmKinds.DNA.get())).orElse(Map.of());
        networkDna = dna;
        basic = true;
        TreeSet<ResourceLocation> ids = new TreeSet<>();
        dna.keySet().forEach(d -> ids.add(d.resource()));
        return List.copyOf(ids);
    }

    private void select(Optional<ResourceLocation> target) {
        selected = target;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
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
        return state == STATE_WORKING ? cost : 0;
    }

    @Override
    public int guiValue(Holder<GuiValueType> value) {
        if (value.is(FarmGuiValues.MATTER.getKey())) {
            return matter;
        }
        if (value.is(FarmGuiValues.SYNTHESIS_STATE.getKey())) {
            return state;
        }
        if (value.is(FarmGuiValues.QUALITY.getKey())) {
            return quality;
        }
        if (value.is(FarmGuiValues.CATALYST.getKey())) {
            return catalystId;
        }
        if (value.is(FarmGuiValues.WASTE_RISK.getKey())) {
            return (int) Math.round(risk * 1000);
        }
        return super.guiValue(value);
    }

    // --- la sauvegarde ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("progress", logic.getProgress());
        tag.putInt("matter", matter);
        if (working != null) {
            Dna.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, working).result().ifPresent(t -> tag.put("working", t));
        }
        tag.putInt("cycles", cycles);
        tag.putLong("pending", pending);
        selected.ifPresent(id -> tag.putString("selected", id.toString()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        logic.setProgress(tag.getInt("progress"));
        matter = Math.max(0, Math.min(MATTER_RESERVE, tag.getInt("matter")));
        working = tag.contains("working") ? Dna.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag.get("working")).result().orElse(null) : null;
        cycles = Math.max(0, tag.getInt("cycles"));
        pending = Math.max(0, Math.min(MAX_PENDING, tag.getLong("pending")));
        selected = tag.contains("selected", Tag.TAG_STRING) ? Optional.ofNullable(ResourceLocation.tryParse(tag.getString("selected")))
                : Optional.empty();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        selected.ifPresent(id -> tag.putString("selected", id.toString()));
        return tag;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new SynthesizerMenu(id, inventory, this);
    }

    /** La reserve interne de matiere tombe avec les cases, en matiere brute. */
    @Override
    public void dropContents(net.minecraft.world.level.Level level, BlockPos pos) {
        super.dropContents(level, pos);
        while (matter > 0) {
            int count = Math.min(matter, 64);
            net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(FarmItems.RAW_MATTER.get(), count));
            matter -= count;
        }
    }
}

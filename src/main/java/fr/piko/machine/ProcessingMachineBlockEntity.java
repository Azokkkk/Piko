package fr.piko.machine;

import fr.piko.api.machine.MachineTier;

import fr.piko.api.machine.ParallelProcesses;
import fr.piko.api.machine.UpgradeMath;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.minecraft.core.Direction;
import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.api.machine.MachineRecipe;
import fr.piko.api.machine.UpgradeType;
import net.minecraft.core.Holder;
import fr.piko.api.machine.MachineRecipeInput;
import fr.piko.registry.PikoBlockEntities;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Broyeur, purificateur, four electrique, fonderie, presse, assembleur : meme logique, recettes differentes. Toutes ont des paliers
 * ({@link MachineTier}). Pour les machines a colonnes, chaque traitement a ses cases d'entree, sa case de sortie et sa progression, et tous
 * puisent dans la meme reserve, chacun seulement quand il travaille (comme les usines de Mekanism, {@code TileEntityFactory}, MIT). L'assembleur
 * de circuits garde ses cases : une operation y fait plusieurs lots ({@link fr.piko.api.machine.TierMode#BATCH}).
 */
public class ProcessingMachineBlockEntity extends PoweredBlockEntity implements MachineGuiHost, MenuButtonHost, ExperienceHolder {
    /** Reserve et entree d'energie d'un traitement : une machine de palier en a autant que de traitements. */
    public static final int CAPACITY = 20_000;
    public static final int MAX_RECEIVE = 1_000;
    /** Bouton de l'ecran d'une machine a paliers : allume ou eteint le tri des entrees. */
    public static final int SORT_BUTTON = 0;
    private static final int LIT_LINGER_TICKS = 10;
    /** Le tri passe au plus deux fois par seconde, et seulement apres un changement des entrees. */
    private static final int SORT_INTERVAL = 10;

    /**
     * Operation en cours : resultat, duree de base, quoi consommer (slot -> quantite), l'XP de la cuisson (0 hors du four electrique) et le
     * nombre de lots qu'elle fait a la fois (1, sauf pour l'assembleur de circuits a palier ; resultat et quantites sont deja multiplies).
     */
    private record Operation(ItemStack result, int time, int[] slots, int[] counts, float experience, int lots) {
        Operation(ItemStack result, int time, int[] slots, int[] counts, float experience) {
            this(result, time, slots, counts, experience, 1);
        }
    }

    private final MachineKind kind;
    private final MachineItemHandler items;
    /** Ce que les sections sauvegardees contenaient sans que cette machine sache le placer : reecrit tel quel (MachineSlotSections). */
    private CompoundTag unknownSlots = new CompoundTag();
    private final IItemHandler automation;
    private final ParallelProcesses<Operation> processes;
    private final Work work = new Work();
    private int litTimer;
    private boolean sorting = true;
    private boolean sortNeeded = true;
    // l'XP des cuissons du four electrique, fraction comprise, jusqu'a ce que le joueur ou le reseau prenne la sortie
    private float experience;

    /** Ce que la boucle a traitements paralleles demande a cette machine ; vitesse et cout sont ceux du tick en cours. */
    private final class Work implements ParallelProcesses.Handler<Operation> {
        int speed;
        int energyPerTick;

        @Nullable
        @Override
        public Operation find(int index) {
            return findOperation(index);
        }

        @Override
        public boolean keepsProgress(Operation previous, Operation current) {
            return ItemStack.matches(previous.result(), current.result()) || !kind.columns() && sameRecipeOtherLots(previous, current);
        }

        @Override
        public boolean canRun(int index, Operation operation) {
            return items.fitsInOutput(kind.processOutput(index), operation.result());
        }

        @Override
        public int ticks(int index, @Nullable Operation operation) {
            return UpgradeMath.ticks(operation != null ? operation.time() : kind.baseTicks(), speed);
        }

        /** Un lot de plus coute comme un traitement de plus. */
        @Override
        public int cost(int index, @Nullable Operation operation) {
            return operation != null ? energyPerTick * operation.lots() : energyPerTick;
        }

        @Override
        public void complete(int index, Operation operation) {
            craft(index, operation);
        }

        @Override
        public void worked(int index) {
            litTimer = LIT_LINGER_TICKS;
        }
    }

    public ProcessingMachineBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.PROCESSING_MACHINE.get(), pos, state, CAPACITY, MAX_RECEIVE, 0);
        this.kind = ((ProcessingMachineBlock) state.getBlock()).kind();
        this.processes = new ParallelProcesses<>(MachineTier.MAX_PROCESSES, kind.baseTicks());
        this.items = new MachineItemHandler(kind.slotCount(), this::isItemValid, this::slotLimit, this::onSlotChanged);
        this.automation = new AutomationItemHandler(items, this::acceptsFromPipes, this::givesToPipes);
        applyCapacity();
    }

    public MachineKind kind() {
        return kind;
    }

    public IItemHandler automationItems() {
        return automation;
    }

    /** Le palier de la machine, lu dans son etat (celui de base pour une machine d'avant les paliers, sans la propriete). */
    public MachineTier tier() {
        BlockState state = getBlockState();
        return kind.tiered() && state.hasProperty(MachineTier.PROPERTY) ? state.getValue(MachineTier.PROPERTY) : MachineTier.BASE;
    }

    /** Vrai si le tri des entrees est allume (il l'est d'office). */
    public boolean sorting() {
        return sorting;
    }

    /** La progression du traitement {@code process}, en ticks. */
    public int progress(int process) {
        return processes.progress(process);
    }

    /** Les traitements qui travaillent : ceux du palier pour une machine a colonnes, un seul pour l'assembleur de circuits. */
    private int processCount() {
        return kind.columns() ? tier().processes() : 1;
    }

    /** Les lots d'une operation : le nombre de traitements du palier pour l'assembleur de circuits, 1 ailleurs. */
    private int batchSize() {
        return kind.columns() ? 1 : tier().processes();
    }

    /** Le traitement dont {@code slot} est une entree, ou -1. */
    private int processOfInput(int slot) {
        if (slot < kind.inputs()) {
            return 0;
        }
        for (int process = 1; kind.columns() && process < MachineTier.MAX_PROCESSES; process++) {
            int first = kind.processInput(process, 0);
            if (slot >= first && slot < first + kind.inputs()) {
                return process;
            }
        }
        return -1;
    }

    private boolean isOutput(int slot) {
        for (int process = 0; process < (kind.columns() ? MachineTier.MAX_PROCESSES : 1); process++) {
            if (kind.processOutput(process) == slot) {
                return true;
            }
        }
        return false;
    }

    /** Tuyaux et entonnoirs : seulement les entrees des traitements du palier. */
    private boolean acceptsFromPipes(int slot) {
        int process = processOfInput(slot);
        return process >= 0 && process < tier().processes();
    }

    /** Tuyaux et entonnoirs : toutes les sorties, meme d'un traitement que le palier n'a plus. */
    private boolean givesToPipes(int slot) {
        return isOutput(slot);
    }

    private boolean isItemValid(int slot, ItemStack stack) {
        if (processOfInput(slot) >= 0) {
            // Seulement les ingredients de ses recettes (tuyaux, entonnoirs et joueur)
            return level == null || MachineIngredients.accepts(level, kind, stack);
        }
        Holder<UpgradeType> card = cardOf(slot);
        return card != null && UpgradeSlots.accepts(card, stack);
    }

    /** La carte de la case {@code slot}, ou null si ce n'est pas une case de carte. */
    @Nullable
    private Holder<UpgradeType> cardOf(int slot) {
        if (slot == kind.speedSlot()) {
            return PikoUpgradeTypes.SPEED;
        }
        if (slot == kind.efficiencySlot()) {
            return PikoUpgradeTypes.EFFICIENCY;
        }
        if (slot == kind.ejectSlot()) {
            return PikoUpgradeTypes.EJECT;
        }
        return slot == kind.capacitySlot() ? PikoUpgradeTypes.CAPACITY : null;
    }

    private int slotLimit(int slot) {
        Holder<UpgradeType> card = cardOf(slot);
        return card != null ? UpgradeSlots.limit(card) : 64;
    }

    /**
     * Amelioration de capacite : reserve x2 par amelioration, et elle se remplit plus vite d'autant. Le palier multiplie reserve et entree par
     * son nombre de traitements.
     */
    private void applyCapacity() {
        int upgrades = items.getStackInSlot(kind.capacitySlot()).getCount();
        MachineTier tier = tier();
        int capacity = UpgradeMath.capacity(tier.scale(CAPACITY), upgrades);
        if (energy.getMaxEnergyStored() != capacity) {
            energy.resize(capacity, tier.scale(MAX_RECEIVE) << Math.min(UpgradeMath.MAX_CAPACITY_UPGRADES, upgrades));
        }
    }

    /** Un kit change l'etat (le palier) sans changer de bloc : la reserve suit tout de suite. */
    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        applyCapacity();
    }

    /** Amelioration d'ejection : deux fois par seconde, les produits partent vers les inventaires voisins (coffre, tuyau, machine). */
    private void eject() {
        if (items.getStackInSlot(kind.ejectSlot()).isEmpty() || level.getGameTime() % 10 != 0) {
            return;
        }
        for (int process = 0; process < processCount(); process++) {
            ejectFrom(kind.processOutput(process));
        }
    }

    private void ejectFrom(int slot) {
        if (items.getStackInSlot(slot).isEmpty()) {
            return;
        }
        for (Direction side : Direction.values()) {
            IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(side), side.getOpposite());
            if (target == null) {
                continue;
            }
            ItemStack moving = items.getStackInSlot(slot);
            if (moving.isEmpty()) {
                return;
            }
            ItemStack rest = ItemHandlerHelper.insertItemStacked(target, moving.copyWithCount(Math.min(16, moving.getCount())), false);
            int sent = Math.min(16, moving.getCount()) - rest.getCount();
            if (sent > 0) {
                items.extractItem(slot, sent, false);
            }
        }
    }

    private void onSlotChanged(int slot) {
        setChanged();
        int process = processOfInput(slot);
        if (process >= 0) {
            processes.markChanged(process);
            sortNeeded = true;
        } else if (!kind.columns() && slot == kind.outputSlot()
                && (processes.operation(0) == null || processes.operation(0).lots() < batchSize())) {
            // l'assembleur de circuits : la place de sa sortie borne ses lots (inLots) ; videe, elle en permet plus. Seulement tant que
            // l'operation n'a pas tous ses lots : une sortie que l'ejection vide a chaque tick ne fait pas relire la recette a chaque tick
            processes.markChanged(0);
        }
    }

    @Override
    public void serverTick() {
        applyCapacity();
        eject();
        int count = processCount();
        if (kind.sorts() && sorting && sortNeeded && count > 1 && level.getGameTime() % SORT_INTERVAL == 0) {
            sortInputs(count);
        }
        int speed = items.getStackInSlot(kind.speedSlot()).getCount();
        int efficiency = items.getStackInSlot(kind.efficiencySlot()).getCount();
        work.speed = speed;
        work.energyPerTick = UpgradeMath.energyPerTick(kind.baseEnergy(), speed, efficiency);
        boolean changed = processes.tick(count, energy, work);
        if (changed) {
            setChanged();
        }
        setLit(litTimer > 0);
        if (litTimer > 0) {
            litTimer--;
        }
    }

    /** Repartit les entrees des traitements du palier (voir {@link ProcessSorter}). */
    private void sortInputs(int count) {
        List<ItemStack> stacks = new ArrayList<>(count);
        for (int process = 0; process < count; process++) {
            stacks.add(items.getStackInSlot(kind.processInput(process)));
        }
        List<ItemStack> sorted = ProcessSorter.sort(stacks, this::operationSize);
        for (int process = 0; process < count; process++) {
            if (!ItemStack.matches(stacks.get(process), sorted.get(process))) {
                items.setStackInSlot(kind.processInput(process), sorted.get(process));
            }
        }
        sortNeeded = false;
    }

    /** Ce qu'une operation consomme de cette pile (1 sans recette). */
    private int operationSize(ItemStack stack) {
        Operation operation = operationFor(List.of(stack), new int[] {0});
        return operation != null ? operation.counts()[0] : 1;
    }

    private void craft(int index, Operation op) {
        processes.markChanged(index);
        // Les entrees ont pu changer sans notification : on verifie avant de consommer
        for (int i = 0; i < op.slots().length; i++) {
            if (items.extractItem(op.slots()[i], op.counts()[i], true).getCount() < op.counts()[i]) {
                return;
            }
        }
        for (int i = 0; i < op.slots().length; i++) {
            items.extractItem(op.slots()[i], op.counts()[i], false);
        }
        items.addToOutput(kind.processOutput(index), op.result());
        if (op.experience() > 0) {
            experience += op.experience();
            setChanged();
        }
    }

    @Override
    public float storedExperience() {
        return experience;
    }

    @Override
    public void setStoredExperience(float experience) {
        this.experience = Math.max(0, experience);
        setChanged();
    }

    /** L'operation du traitement {@code index} : les entrees de toujours pour le premier, les siennes pour les autres. */
    @Nullable
    private Operation findOperation(int index) {
        int[] slots = new int[kind.inputs()];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = kind.processInput(index, i);
        }
        List<ItemStack> stacks = new ArrayList<>(slots.length);
        boolean empty = true;
        for (int slot : slots) {
            ItemStack stack = items.getStackInSlot(slot);
            stacks.add(stack);
            empty &= stack.isEmpty();
        }
        Operation operation = empty ? null : operationFor(stacks, slots);
        int batch = batchSize();
        return operation == null || batch <= 1 ? operation : inLots(operation, batch);
    }

    /**
     * La meme recette de l'assembleur de circuits, seul le nombre de lots a change (sortie videe par un entonnoir ou l'ejection, entrees
     * ajoutees) : la progression continue, sinon une sortie qu'on vide un peu a chaque tick la ferait repartir de zero sans fin.
     */
    private static boolean sameRecipeOtherLots(Operation previous, Operation current) {
        return ItemStack.isSameItemSameComponents(previous.result(), current.result()) && previous.time() == current.time()
                && java.util.Arrays.equals(previous.slots(), current.slots());
    }

    /**
     * L'operation de l'assembleur de circuits a palier : autant de lots que ses entrees en permettent, {@code batch} au plus, et que la sortie
     * en prend (une seule pile). Toujours au moins un lot : sans place, l'operation attend comme avant.
     */
    private Operation inLots(Operation one, int batch) {
        int lots = batch;
        for (int i = 0; i < one.slots().length; i++) {
            lots = Math.min(lots, items.getStackInSlot(one.slots()[i]).getCount() / Math.max(1, one.counts()[i]));
        }
        ItemStack result = one.result();
        ItemStack current = items.getStackInSlot(kind.outputSlot());
        int room = current.isEmpty() ? result.getMaxStackSize()
                : ItemStack.isSameItemSameComponents(current, result) ? current.getMaxStackSize() - current.getCount() : 0;
        lots = Math.min(lots, room / Math.max(1, result.getCount()));
        if (lots <= 1) {
            return one;
        }
        int[] counts = new int[one.counts().length];
        for (int i = 0; i < counts.length; i++) {
            counts[i] = one.counts()[i] * lots;
        }
        return new Operation(result.copyWithCount(result.getCount() * lots), one.time(), one.slots(), counts, one.experience() * lots, lots);
    }

    /** La recette de ces piles ; {@code slots} donne la case de chacune, pour savoir ou consommer. */
    @Nullable
    private Operation operationFor(List<ItemStack> stacks, int[] slots) {
        Level level = getLevel();
        if (level == null) {
            return null;
        }
        if (kind.recipeKind() == null) {
            SingleRecipeInput input = new SingleRecipeInput(stacks.getFirst());
            return level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level)
                    .map(holder -> new Operation(holder.value().assemble(input, level.registryAccess()), kind.baseTicks(),
                            new int[] {slots[0]}, new int[] {1}, holder.value().getExperience()))
                    .orElse(null);
        }
        MachineRecipeInput input = new MachineRecipeInput(stacks);
        return level.getRecipeManager().getRecipeFor(kind.recipeKind().type(), input, level)
                .map(holder -> toOperation(holder.value(), input, slots))
                .orElse(null);
    }

    @Nullable
    private Operation toOperation(MachineRecipe recipe, MachineRecipeInput input, int[] slots) {
        int[] matched = recipe.match(input);
        if (matched == null) {
            return null;
        }
        int[] real = new int[matched.length];
        for (int i = 0; i < matched.length; i++) {
            real[i] = slots[matched[i]];
        }
        int[] counts = recipe.ingredients().stream().mapToInt(ingredient -> ingredient.count()).toArray();
        int time = recipe.time() > 0 ? recipe.time() : kind.baseTicks();
        return new Operation(recipe.result().copy(), time, real, counts, 0);
    }

    private void setLit(boolean lit) {
        BlockState state = getBlockState();
        if (level != null && state.hasProperty(MachineBlock.LIT) && state.getValue(MachineBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    /** Comme un four de Minecraft : casse, la machine lache aussi l'XP qu'elle gardait. */
    @Override
    public boolean menuButton(Player player, int id) {
        if (id != SORT_BUTTON || !kind.sorts()) {
            return false;
        }
        sorting = !sorting;
        sortNeeded = true;
        setChanged();
        return true;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
        }
        // et ce que la sauvegarde gardait sans pouvoir le placer (MachineSlotSections) : rien ne se perd a la casse
        for (ItemStack stack : MachineSlotSections.unplaced(unknownSlots, level.registryAccess())) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
        }
        unknownSlots = new CompoundTag();
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            fr.piko.storage.FurnaceExperience.pop(serverLevel, net.minecraft.world.phys.Vec3.atCenterOf(pos), this);
        }
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return items;
    }

    @Override
    public MachineLayout guiLayout() {
        return kind.layout(tier());
    }

    /** La fonderie et le transmutateur a palier ont deux entrees par colonne : l'ecran grandit d'une rangee. */
    @Override
    public int guiExtraHeight() {
        return kind.extraHeight(tier());
    }

    @Override
    public int guiValue(GuiValue value) {
        int extra = GuiValue.processIndex(value);
        if (extra > 0) {
            int ticks = processes.ticksRequired(extra);
            return ticks <= 0 ? 0 : Math.min(1000, processes.progress(extra) * 1000 / ticks);
        }
        return switch (value) {
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            case PROGRESS -> processes.progress(0);
            case MAX_PROGRESS -> processes.ticksRequired(0);
            case SORTING -> sorting ? 1 : 0;
            default -> 0;
        };
    }

    /** Le palier part avec l'objet de la machine cassee (etat de bloc, que la pose remet) ; une machine de base n'en a pas. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (tier() != MachineTier.BASE) {
            components.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(MachineTier.PROPERTY, tier()));
        }
    }

    /** A la pose, l'etat (le palier) est deja la : la reserve s'agrandit avant de reprendre l'energie de l'objet. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        applyCapacity();
        super.applyImplicitComponents(input);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", MachineSlotSections.write(kind, items.stacks(), unknownSlots, registries));
        tag.putInt("progress", processes.progress(0));
        if (kind.columns()) {
            int[] others = new int[MachineTier.MAX_PROCESSES - 1];
            for (int i = 0; i < others.length; i++) {
                others[i] = processes.progress(i + 1);
            }
            tag.putIntArray("processes", others);
            tag.putBoolean("sorting", sorting);
        }
        if (experience > 0) {
            tag.putFloat("experience", experience);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) {
            // sections nommees, ou ancien format positionnel relu par la table figee
            MachineSlotSections.Loaded loaded = MachineSlotSections.read(kind, tag.getCompound("items"), registries);
            items.load(loaded.stacks());
            unknownSlots = loaded.unknown();
        }
        // La reserve sauvee peut depasser la contenance de base : on l'agrandit d'abord, puis on relit l'energie
        applyCapacity();
        if (tag.contains("energy")) {
            energy.deserializeNBT(registries, (net.minecraft.nbt.IntTag) tag.get("energy"));
        }
        processes.setProgress(0, tag.getInt("progress"));
        // une progression de mauvaise taille repart de zero, comme chez Mekanism
        int[] others = tag.contains("processes", Tag.TAG_INT_ARRAY) ? tag.getIntArray("processes") : new int[0];
        for (int i = 1; i < processes.max(); i++) {
            processes.setProgress(i, others.length == processes.max() - 1 ? others[i - 1] : 0);
        }
        sorting = !tag.contains("sorting") || tag.getBoolean("sorting");
        processes.markAllChanged();
        sortNeeded = true;
        experience = Math.max(0, tag.getFloat("experience")); // absent (machine d'avant) : 0
    }
}

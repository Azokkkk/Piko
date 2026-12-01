package fr.pikofarm.machine;

import fr.piko.api.machine.MachineFamily;
import fr.piko.api.machine.MachineTier;
import fr.piko.api.machine.Tierable;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.api.machine.module.ModuleLinks;
import fr.piko.api.menu.GuiValueSource;
import fr.piko.api.menu.GuiValueType;
import fr.piko.api.menu.PikoGuiValueIds;
import fr.pikofarm.logic.ModuleEffects;
import fr.pikofarm.registry.FarmFamilies;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.machine.module.ModuleBayBlockEntity;
import fr.pikofarm.machine.module.ModuleItem;
import fr.pikofarm.logic.RedstoneMode;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.research.ResearchTree;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * La base des machines de PikoFarm : une reserve d'energie, des cases, des modules de la famille genetique et l'ecran. La reserve
 * suit le condensateur ; la recherche d'energie du reseau voisin, relue toutes les 20 ticks, rend leur plein effet aux modules. Les
 * modules ne se relient qu'aux machines qui le declarent ({@link FarmModularBlockEntity}). Une machine a paliers fait un
 * lot de {@link #batch()} traitements a la fois : sa reserve et son entree d'energie sont multipliees d'autant.
 */
public abstract class FarmMachineBlockEntity extends PoweredBlockEntity implements MenuProvider, GuiValueSource {
    private static final int REFRESH_TICKS = 20;

    protected final ItemStackHandler items;
    /** Le nombre de cases de cette machine : une poignee relue d'une version plus ancienne (moins de cases) le reprend. */
    private final int slots;
    private final int baseCapacity;
    private final int baseInput;
    private ModuleLinks.Links modules = ModuleLinks.Links.NONE;
    private List<BlockPos> linkedModules = List.of();
    // l'objet que le rendu du bloc montre (hologramme, ressource qui se forme), envoye au client quand il change
    private ItemStack shown = ItemStack.EMPTY;
    private boolean fullEffects;
    private int clock;
    /** Le module redstone : le signal du tick d'avant (pour les fronts) et les impulsions qui attendent leur cycle. */
    private boolean wasPowered;
    private int pulses;
    private boolean halted;
    public static final int MAX_PULSES = 16;

    protected FarmMachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int capacity, int input) {
        super(type, pos, state, capacity, input, 0);
        this.baseCapacity = capacity;
        this.baseInput = input;
        this.slots = slots;
        this.items = new ItemStackHandler(slots) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
                itemsChanged(slot);
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return FarmMachineBlockEntity.this.isItemValid(slot, stack);
            }
        };
        // une machine posee a un palier (commande, objet garde) a d'emblee la reserve de son lot
        refreshCapacity();
    }

    // --- ce que chaque machine dit d'elle ---

    /** Le travail d'un tick serveur. */
    protected abstract void work();

    /** Une case ou l'automatisation peut ranger. */
    protected abstract boolean isInputSlot(int slot);

    /** Une case ou l'automatisation peut prendre. */
    protected abstract boolean isOutputSlot(int slot);

    /** Les cases ou l'automatisation prend : les sorties par defaut. */
    protected boolean extractableByAutomation(int slot) {
        return isOutputSlot(slot);
    }

    /** Ce que l'automatisation (entonnoir, tuyau) peut verser dans une case d'entree ; la main reste libre de tout poser. */
    protected boolean acceptsFromAutomation(int slot, ItemStack stack) {
        return true;
    }

    protected boolean isItemValid(int slot, ItemStack stack) {
        return isInputSlot(slot);
    }

    protected void itemsChanged(int slot) {}

    protected int progress() {
        return 0;
    }

    protected int maxProgress() {
        return 0;
    }

    /** L'energie par tick demandee en ce moment, pour l'ecran. */
    protected int energyPerTick() {
        return 0;
    }

    /** Les places par ou la machine touche son reseau : elle seule ; la chambre de fusion formee y ajoute sa coque. */
    protected List<BlockPos> networkReach() {
        return List.of(worldPosition);
    }

    // --- le palier ---

    /** Le palier de la machine, lu sur son etat de bloc ; une machine sans paliers est au palier de base. */
    public MachineTier tier() {
        return Tierable.tierOf(getBlockState()).orElse(MachineTier.BASE);
    }

    /** Le nombre de traitements d'un cycle : celui du palier ; le spectrometre et le sequenceur restent a 1 (leur palier joue ailleurs). */
    protected int batch() {
        return tier().processes();
    }

    /** Le kit de palier change l'etat sans casser la machine : la reserve suit le nouveau lot, l'energie et la progression restent. */
    @Override
    public void setBlockState(BlockState state) {
        MachineTier before = tier();
        super.setBlockState(state);
        if (tier() != before) {
            refreshCapacity();
        }
    }

    // --- les cases ---

    public ItemStackHandler items() {
        return items;
    }

    /** Ce que voient les tuyaux et les entonnoirs, sur toutes les faces : ranger dans les entrees, prendre dans les sorties. */
    public IItemHandler automationItems(@Nullable Direction side) {
        return new Automation();
    }

    // --- le tick ---

    @Override
    public void serverTick() {
        if (++clock >= REFRESH_TICKS) {
            clock = 0;
            boolean full = FarmNetwork.research(level, networkReach()).has(ResearchTree.ENERGY_RESEARCH);
            if (full != fullEffects) {
                fullEffects = full;
                refreshCapacity();
            }
        }
        if (redstoneAllows()) {
            halted = false;
            work();
        } else {
            halted = true;
            setLit(false);
        }
        if (clock == 0) {
            ItemStack display = display();
            if (!ItemStack.matches(display, shown)) {
                shown = display.copyWithCount(Math.min(1, display.getCount()));
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * La garde du module redstone : sans module, la machine ignore la redstone ; avec, elle marche selon son mode et le signal lu sur
     * elle et sur sa baie. Chaque front montant ajoute une impulsion, qu'un cycle fini consomme ({@link #cycleCompleted()}).
     */
    private boolean redstoneAllows() {
        Optional<RedstoneMode> mode = redstoneMode();
        if (mode.isEmpty() || level == null) {
            pulses = 0;
            return true;
        }
        boolean powered = level.hasNeighborSignal(worldPosition);
        for (BlockPos pos : linkedModules) {
            powered |= level.hasNeighborSignal(pos);
        }
        if (powered && !wasPowered) {
            pulses = Math.min(MAX_PULSES, pulses + 1);
            setChanged();
        }
        wasPowered = powered;
        return mode.get().allows(powered, pulses > 0);
    }

    /** Le mode du module redstone de la baie reliee, ou vide sans module redstone. */
    public Optional<RedstoneMode> redstoneMode() {
        if (level == null) {
            return Optional.empty();
        }
        for (BlockPos pos : linkedModules) {
            if (level.getBlockEntity(pos) instanceof ModuleBayBlockEntity bay) {
                Optional<ItemStack> module = bay.first(ModuleKind.REDSTONE);
                if (module.isPresent()) {
                    return Optional.of(ModuleItem.redstoneMode(module.get()));
                }
            }
        }
        return Optional.empty();
    }

    /** Vrai si le module redstone arrete la machine en ce moment (pour l'ecran). */
    public boolean halted() {
        return halted;
    }

    /** Un cycle vient de finir : il consomme une impulsion du module redstone. A appeler par chaque machine a la fin d'un cycle reussi. */
    protected void cycleCompleted() {
        if (pulses > 0) {
            pulses--;
            setChanged();
        }
    }

    /** L'objet que le rendu du bloc montre au-dessus de la machine ; rien par defaut. Lu cote serveur une fois par seconde. */
    protected ItemStack display() {
        return ItemStack.EMPTY;
    }

    /** L'objet montre, tel que le client l'a recu. */
    public ItemStack shown() {
        return shown;
    }

    protected void setLit(boolean lit) {
        BlockState state = getBlockState();
        if (level != null && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(BlockStateProperties.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    // --- les modules ---

    public int moduleQuality() {
        return 1;
    }

    public Optional<ResourceKey<MachineFamily>> moduleFamily() {
        return Optional.of(FarmFamilies.GENETICS.getKey());
    }

    public ModuleLinks.Links modules() {
        return modules;
    }

    public void setModules(ModuleLinks.Links links) {
        modules = links;
        linkedModules = List.copyOf(links.all());
        refreshCapacity();
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** La position de la baie reliee (une liste : l'API en relie plusieurs) ; connue aussi du client, pour l'onglet des modules. */
    public List<BlockPos> linkedModules() {
        return linkedModules;
    }

    /** Le nombre de modules de ce type dans la baie reliee, lu sur son bloc-entite (le client le connait aussi). */
    public int moduleCount(ModuleKind kind) {
        int count = 0;
        if (level != null) {
            for (BlockPos pos : linkedModules) {
                if (level.getBlockEntity(pos) instanceof ModuleBayBlockEntity bay) {
                    count += bay.count(kind);
                }
            }
        }
        return count;
    }

    /** L'effet des modules de la baie reliee ; un exces au-dela des plafonds est ignore. */
    protected ModuleEffects effects() {
        return ModuleEffects.capped(moduleCount(ModuleKind.SPEED), moduleCount(ModuleKind.EFFICIENCY), moduleCount(ModuleKind.CONDENSER),
                moduleCount(ModuleKind.PRECISION), fullEffects);
    }

    /** Le contenu de la baie reliee a change : la reserve suit le condensateur, l'ecran le nombre de modules. */
    public void modulesChanged() {
        refreshCapacity();
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** La reserve et l'entree d'energie suivent le condensateur et le lot ; l'energie au-dela d'une reserve reduite est perdue. */
    protected void refreshCapacity() {
        double factor = effects().capacityFactor() * batch();
        int capacity = (int) Math.round(baseCapacity * factor);
        int input = (int) Math.round(baseInput * factor);
        if (capacity != energy.getMaxEnergyStored()) {
            energy.resize(capacity, input);
            setChanged();
        }
    }

    // --- l'ecran ---

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    public int guiValue(Holder<GuiValueType> value) {
        if (value.is(PikoGuiValueIds.ENERGY.getKey())) {
            return energy.getEnergyStored();
        }
        if (value.is(PikoGuiValueIds.MAX_ENERGY.getKey())) {
            return energy.getMaxEnergyStored();
        }
        if (value.is(PikoGuiValueIds.PROGRESS.getKey())) {
            return progress();
        }
        if (value.is(PikoGuiValueIds.MAX_PROGRESS.getKey())) {
            return maxProgress();
        }
        if (value.is(FarmGuiValues.MODULES.getKey())) {
            int count = 0;
            for (ModuleKind kind : ModuleKind.MODULES) {
                count += moduleCount(kind);
            }
            return count;
        }
        if (value.is(FarmGuiValues.ENERGY_PER_TICK.getKey())) {
            return energyPerTick();
        }
        if (value.is(FarmGuiValues.HALTED.getKey())) {
            return halted ? 1 : 0;
        }
        return 0;
    }

    // --- la sauvegarde ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("capacity", energy.getMaxEnergyStored());
        // le plein effet des modules suit la sauvegarde : sinon la premiere liaison au chargement rognerait la reserve d'un condensateur
        tag.putBoolean("full_effects", fullEffects);
        tag.putBoolean("was_powered", wasPowered);
        tag.putInt("pulses", pulses);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        // la reserve d'abord, pour qu'une energie au-dela de la reserve de base (condensateur) ne soit pas rognee a la relecture
        if (tag.contains("capacity", Tag.TAG_INT)) {
            int capacity = Math.max(baseCapacity, tag.getInt("capacity"));
            energy.resize(capacity, (int) Math.round(baseInput * (capacity / (double) baseCapacity)));
        }
        super.loadAdditional(tag, registries);
        fullEffects = tag.getBoolean("full_effects");
        wasPowered = tag.getBoolean("was_powered");
        pulses = Math.clamp(tag.getInt("pulses"), 0, MAX_PULSES);
        if (tag.contains("items", Tag.TAG_COMPOUND)) {
            items.deserializeNBT(registries, tag.getCompound("items"));
            keepSlots();
        }
        if (tag.contains("linked", Tag.TAG_LIST)) {
            List<BlockPos> linked = new ArrayList<>();
            for (Tag entry : tag.getList("linked", Tag.TAG_LONG)) {
                linked.add(BlockPos.of(((LongTag) entry).getAsLong()));
            }
            linkedModules = List.copyOf(linked);
        }
        if (tag.contains("display", Tag.TAG_COMPOUND)) {
            shown = ItemStack.parseOptional(registries, tag.getCompound("display"));
        }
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
        refreshCapacity();
        super.applyImplicitComponents(input);
    }

    /**
     * Review Focus 1 : la poignee prend la taille enregistree (« Size »). Un synthetiseur en avait 4, le lot 2 lui en donne 5
     * (la case des dechets) : ses objets restent a leur place, et la poignee reprend la taille de la machine.
     */
    private void keepSlots() {
        if (items.getSlots() == slots) {
            return;
        }
        List<ItemStack> kept = new ArrayList<>();
        for (int i = 0; i < Math.min(items.getSlots(), slots); i++) {
            kept.add(items.getStackInSlot(i));
        }
        items.setSize(slots);
        for (int i = 0; i < kept.size(); i++) {
            items.setStackInSlot(i, kept.get(i));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        ListTag linked = new ListTag();
        linkedModules.forEach(pos -> linked.add(LongTag.valueOf(pos.asLong())));
        tag.put("linked", linked);
        tag.put("display", shown.isEmpty() ? new CompoundTag() : shown.save(registries));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
            items.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    /** La vue des cases pour l'automatisation. */
    private final class Automation implements IItemHandler {
        @Override
        public int getSlots() {
            return items.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isInputSlot(slot) && acceptsFromAutomation(slot, stack) ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return extractableByAutomation(slot) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isInputSlot(slot) && acceptsFromAutomation(slot, stack) && items.isItemValid(slot, stack);
        }
    }
}

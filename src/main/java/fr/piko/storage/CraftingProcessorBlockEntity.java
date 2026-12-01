package fr.piko.storage;

import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import java.util.Set;
import net.minecraft.resources.ResourceKey;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.JobDispatcher;
import fr.piko.storage.craft.PatternHolder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Processeur de fabrication (bloc du reseau de stockage) : 9 motifs et deux roles.
 * <ul>
 * <li>Executant partage : son {@linkplain CraftingAssembler assembleur} fabrique, en {@link #TICKS_PER_CRAFT} ticks et pour
 * {@link #ENERGY_PER_CRAFT} FE sur sa propre batterie, les operations que n'importe quelle tache du reseau lui confie pour
 * les motifs qu'il porte. Le resultat et les restes retournent au reseau.</li>
 * <li>Unite de calcul : une tache a la fois ({@link #MEMORY} unites). Toute la logique de la tache est celle de {@link CpuLogic} :
 * toutes les {@link CpuLogic#DISPATCH_TICKS} ticks, son {@linkplain JobDispatcher repartiteur} lance une operation chez le premier
 * executant libre du reseau, ou elle termine la tache.</li>
 * </ul>
 */
public class CraftingProcessorBlockEntity extends PoweredBlockEntity implements MachineGuiHost, MenuButtonHost, CraftingCpu, PatternHolder, PatternAccessHost, NetworkMember {
    private static final Set<ResourceKey<NetworkRole>> NETWORK_ROLES = Set.of(PikoNetworkRoles.CRAFTING_CPU, PikoNetworkRoles.PATTERN_HOLDER);
    public static final int PATTERNS = 9;
    /** Unites de memoire de l'unite de calcul integree. */
    public static final long MEMORY = 4_096;
    public static final int TICKS_PER_CRAFT = 10;
    public static final int ENERGY_PER_CRAFT = CraftingPattern.ENERGY_PER_OPERATION;
    /** Operations que l'assembleur garde : une en cours, une en attente. */
    public static final int ASSEMBLER_SLOTS = 2;
    private static final MachineLayout LAYOUT = new MachineLayout(MachineLayout.grid(0, 3, 3, 62, 17, SlotSpec.Role.INPUT),
            MachineLayout.Progress.ARROW, 124, 35, false);

    private final MachineItemHandler patterns = new MachineItemHandler(PATTERNS,
            (slot, stack) -> stack.is(PikoItems.CRAFTING_PATTERN.get()), slot -> 1, slot -> {
        setChanged();
        StorageNetworkManager.invalidate(level);
    });
    private final CraftingAssembler assembler = new CraftingAssembler(this::setChanged);
    // la tache, son repartiteur et le nom : tout ce que l'unite de calcul fait d'une tache est la
    private final CpuLogic logic = new CpuLogic(this, this);
    /** La priorite du porteur, de -99 a 99 : 0 pour un bloc d'avant ce reglage. */
    private int priority;
    /** Le porteur est cache dans le terminal d'acces aux motifs. Faux (visible) pour un bloc d'avant ce reglage. */
    private boolean accessHidden;

    public CraftingProcessorBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.CRAFTING_PROCESSOR.get(), pos, state, 20_000, 1_000, 0);
    }

    public List<CraftingPattern> patterns() {
        List<CraftingPattern> out = new ArrayList<>();
        for (int i = 0; i < PATTERNS; i++) {
            CraftingPattern pattern = patterns.getStackInSlot(i).get(PikoDataComponents.CRAFTING_PATTERN.get());
            if (pattern != null) {
                out.add(pattern);
            }
        }
        return out;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        logic.register();
    }

    // le registre retient l'unite, donc son monde : on la retire des deux facons dont elle quitte le jeu
    @Override
    public void setRemoved() {
        logic.unregister();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        logic.unregister();
    }

    @Override
    public BlockPos cpuPos() {
        return getBlockPos();
    }

    @Override
    public Component cpuName() {
        Component named = logic.customName();
        if (named != null) {
            return named;
        }
        BlockPos pos = getBlockPos();
        return Component.translatable("gui.piko.craft.cpu.processor", pos.getX(), pos.getY(), pos.getZ());
    }

    @Nullable
    @Override
    public Component customName() {
        return logic.customName();
    }

    @Override
    public long memoryCapacity() {
        return MEMORY;
    }

    @Nullable
    @Override
    public CraftingJob job() {
        return logic.job();
    }

    @Override
    public void start(CraftingJob job) {
        logic.start(job);
    }

    @Override
    public void cancel(@Nullable ServerPlayer by) {
        logic.cancel(by);
    }

    @Override
    public void memoryChanged() {
        logic.memoryChanged();
    }

    @Override
    public List<Pattern> heldPatterns() {
        return new ArrayList<>(patterns());
    }

    @Override
    public int patternPriority() {
        return priority;
    }

    /** Ramene la priorite dans [{@value HolderSettings#MIN_PRIORITY}, {@value HolderSettings#MAX_PRIORITY}]. */
    public void setPriority(int priority) {
        int clamped = HolderSettings.clamp(priority);
        if (clamped != this.priority) {
            this.priority = clamped;
            setChanged();
        }
    }

    @Override
    public IItemHandler accessSlots() {
        return patterns;
    }

    @Override
    public boolean accessVisible() {
        return !accessHidden;
    }

    @Override
    public void setAccessVisible(boolean visible) {
        if (visible == accessHidden) {
            accessHidden = !visible;
            setChanged();
        }
    }

    /**
     * Le groupe du terminal d'acces : l'objet du processeur et son nom donne s'il en a un, sinon le nom de son bloc. Jamais {@link #cpuName()} :
     * sans nom donne, il porte les coordonnees, et chaque processeur formerait son propre groupe. Deux processeurs sans nom sont un seul groupe.
     */
    @Override
    public PatternAccessGroup accessGroup() {
        Component named = logic.customName();
        return new PatternAccessGroup(new ItemStack(getBlockState().getBlock()), named != null ? named : getBlockState().getBlock().getName());
    }

    /** Occupe si l'assembleur a deux operations ou n'a pas fini de rendre ses objets ; sans energie pour une fabrication, sinon libre. */
    @Override
    public Readiness readiness(Pattern pattern) {
        if (!(pattern instanceof CraftingPattern) || assembler.isFull() || assembler.hasOutput()) {
            return Readiness.BUSY;
        }
        return energy.getEnergyStored() < ENERGY_PER_CRAFT ? Readiness.NO_ENERGY : Readiness.READY;
    }

    /**
     * L'assembleur devient proprietaire des ingredients que la tache vient de retirer de sa memoire : la grille reelle, celle d'un
     * motif qui substitue comprise. Il prend toujours tout ; un motif qui n'est pas de fabrication (jamais appele ainsi,
     * {@link #readiness} le refuse) rendrait ses entrees a la tache plutot que de les perdre.
     */
    @Override
    public Map<CraftKey, Long> run(Pattern concrete) {
        if (concrete instanceof CraftingPattern crafting) {
            assembler.push(crafting);
            return Map.of();
        }
        return concrete.inputs();
    }

    @Override
    public void serverTick() {
        boolean working = assembler.tick(level, energy, () -> StorageNetworkManager.find(level, worldPosition));
        logic.tick((ServerLevel) level, 1, null);
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != working) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, working), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Un joueur va casser le bloc (appele par {@link CraftingProcessorBlock}, cote serveur, avant le retrait). La tache suit les
     * regles de {@link CpuLogic#beforePlayerBreak} ; le processeur y ajoute le versement de son assembleur : sa file est versee
     * dans le stockage, son tampon passe par l'interception. Ce que l'assembleur garde et qui n'entre pas tombe avec les motifs
     * ({@link #dropContents}).
     */
    void beforePlayerBreak(Player player, BlockState state) {
        logic.beforePlayerBreak(player, state, assembler::pourInto);
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return patterns;
    }

    @Override
    public MachineLayout guiLayout() {
        return LAYOUT;
    }

    @Override
    public int guiValue(GuiValue value) {
        return switch (value) {
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            case PROGRESS -> assembler.progress();
            case MAX_PROGRESS -> TICKS_PER_CRAFT;
            case PRIORITY -> priority;
            case ACCESS_VISIBLE -> accessVisible() ? 1 : 0;
            default -> 0;
        };
    }

    @Override
    public GuiPanel guiPanel() {
        return GuiPanel.HOLDER;
    }

    /**
     * Les boutons de l'ecran : la priorite et la visibilite dans le terminal d'acces (le mode bloquant est celui du fournisseur) ; tout autre
     * identifiant est ignore.
     */
    @Override
    public boolean menuButton(Player player, int id) {
        if (id == HolderSettings.TOGGLE_ACCESS_VISIBLE) {
            setAccessVisible(!accessVisible());
            return true;
        }
        return HolderSettings.pressPriority(id, this::patternPriority, this::setPriority);
    }

    /**
     * Les motifs et ce que l'assembleur garde (objets dans la machine) tombent. La memoire de la tache, non : elle suit le
     * butin ({@link PikoDataComponents#CRAFTING_MEMORY}), sauf si la regle {@code doTileDrops} est coupee, auquel cas le bloc fait
     * tomber l'objet lui-meme, avec la memoire ({@link CpuLogic#dropLeftMemory}).
     */
    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < PATTERNS; i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), patterns.getStackInSlot(i));
        }
        assembler.dropAll(level, pos);
        logic.dropLeftMemory(level, pos);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        logic.collectComponents(components);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        logic.applyComponents(input.get(DataComponents.CUSTOM_NAME), input.get(PikoDataComponents.CRAFTING_MEMORY.get()));
    }

    // la memoire est dans le composant : la tache ne doit pas suivre l'objet une seconde fois par le NBT du bloc
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        CpuLogic.removeComponentsFromTag(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("patterns", patterns.serializeNBT(registries));
        if (priority != 0) {
            tag.putInt("priority", priority);
        }
        // seulement cache : un processeur visible garde un NBT sans cette cle, comme avant le reglage
        if (accessHidden) {
            tag.putBoolean("access_hidden", true);
        }
        logic.save(tag, registries);
        assembler.save(tag, registries.createSerializationContext(NbtOps.INSTANCE));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        patterns.deserializeNBT(registries, tag.getCompound("patterns"));
        // un bloc d'avant ce reglage n'a pas de priorite : 0. Une priorite ecrite a la main est bornee
        priority = HolderSettings.clamp(tag.getInt("priority"));
        accessHidden = tag.getBoolean("access_hidden");
        // l'ancienne liste "queue" n'est plus lue : l'ancien systeme ne reservait rien, elle est effacee a la prochaine sauvegarde
        logic.load(tag, registries);
        assembler.load(tag, registries.createSerializationContext(NbtOps.INSTANCE));
    }

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return NETWORK_ROLES;
    }
}

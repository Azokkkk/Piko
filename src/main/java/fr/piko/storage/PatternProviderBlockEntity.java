package fr.piko.storage;

import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import net.minecraft.resources.ResourceKey;

import fr.piko.api.storage.NetworkBlock;

import com.mojang.logging.LogUtils;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.block.PushSides;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.api.menu.SlotSpec;
import fr.piko.pipe.PipeBlock;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoItems;
import fr.piko.api.autocraft.ChemicalPort;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingJobs;
import fr.piko.storage.craft.MachineTransfer;
import fr.piko.storage.craft.PatternHolder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import org.slf4j.Logger;

/**
 * Fournisseur de motifs : des motifs de traitement, que le reseau envoie aux machines voisines. Il ne garde jamais rien : ni objet ni liquide.
 * <p>
 * Ses faces, d'apres celui d'AE2 (PatternProviderLogic.pushPattern, LGPL, reecrit). Par defaut il sert tous ses voisins : un motif part vers la
 * premiere machine voisine qui en prend toutes les entrees, a tour de role d'un envoi a l'autre (plusieurs fours autour d'un fournisseur
 * travaillent ensemble). Fixe sur une face (la cle ou l'ecran, voir {@link PatternProviderBlock#pushSide}), il ne sert que le bloc de cette
 * face. Sur toutes les faces, il ne sert ni un bloc du reseau, ni un tuyau Piko (qui lui ramene souvent les produits), ni un inventaire qu'une
 * interface d'inventaire relie a un reseau (ses entrees y retourneraient au stockage) ; fixe sur une face, il sert ce qu'elle touche, comme
 * avant (un tuyau vers une machine lointaine).
 * <p>
 * Ses cases acceptent aussi les motifs d'etabli : un assembleur moleculaire voisin (sur une face servie) les fait travailler, et rend la sortie
 * au fournisseur qui la verse au reseau ; sans assembleur, il les ignore (un etabli se fabrique dans un processeur ou dans un assembleur) et
 * {@link #ignoredPatterns()} les compte pour que l'ecran le dise. Le fournisseur se relie au reseau par ses six faces, plaque comprise (celui
 * d'AE2 fixe sur une face ne se relie plus par elle) : le montage ordinateur, cable, assembleur, fournisseur en depend.
 * <p>
 * Neuf cases de motifs, et neuf de plus par amelioration de capacite (trois au plus : 36 cases, sur quatre pages). Retirer une amelioration
 * ferme sa page : ses motifs y restent, ne servent plus, et se reprennent a la main ; rien ne s'y pose plus.
 * <p>
 * Les sorties reviennent de deux facons. Par tirage : toutes les {@value #PULL_TICKS} ticks (a un tick propre a chaque fournisseur), il retire
 * des machines qu'il a servies ce que les taches du reseau attendent de ses motifs, et le leur donne par le reseau (qui les intercepte). Par
 * insertion : une machine qui pousse ses produits (amelioration d'ejection), un tuyau ou un entonnoir les lui donne par {@link #providerItems()}
 * et {@link #providerFluids()}, ouverts sur toutes les faces, et il les transmet au reseau, mais seulement s'ils y sont ranges tout de suite.
 * <p>
 * Un monde d'avant les faces multiples : le fournisseur garde sa face, puis {@link #checkOldSides()} le passe a toutes les faces si cela ne
 * change rien a ce qu'il sert.
 */
public class PatternProviderBlockEntity extends PikoBlockEntity implements PatternHolder, MachineGuiHost, MenuButtonHost, PatternAccessHost, NetworkMember {
    private static final Set<ResourceKey<NetworkRole>> NETWORK_ROLES = Set.of(PikoNetworkRoles.PATTERN_HOLDER);
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Cases de motifs d'une page : toutes celles d'un fournisseur sans amelioration. */
    public static final int SLOTS = 9;
    /** Ameliorations de capacite au plus : chacune ouvre une page de {@value #SLOTS} cases. */
    public static final int MAX_UPGRADES = 3;
    /** Cases de motifs au plus, toutes pages ouvertes. */
    public static final int MAX_SLOTS = SLOTS * (1 + MAX_UPGRADES);
    /** La case des ameliorations de capacite, apres les cases de motifs. */
    public static final int UPGRADE_SLOT = MAX_SLOTS;
    /** Tirage des produits de la machine : un passage tous les {@value} ticks. */
    public static final int PULL_TICKS = 10;
    /** Objets tires par cle et par passage. */
    public static final int PULL_ITEMS = 16;
    /** mB tires par cle et par passage. */
    public static final int PULL_FLUID = 1_000;
    /** Cles tirees au plus par passage et par machine : seules comptent celles que la machine contient et laisse sortir. */
    public static final int PULL_KEYS = 3;
    /**
     * Operations au plus par tick : un garde-fou contre le lag, pas la vraie limite. Celle-ci est la place dans la machine (la simulation de
     * {@link #accepting} refuse quand la case est pleine) ou, en mode bloquant, l'entree que la machine garde. 64 : une pile entiere d'un motif
     * a une entree dans un four, et bien plus que ce qu'un coeur ordinaire lance par passage.
     */
    public static final int MAX_OPS_PER_TICK = 64;
    private static final List<Direction> SIX_SIDES = List.of(Direction.values());
    // la grille a gauche, une page de neuf cases a la fois (les quatre pages au meme endroit) ; la colonne de droite porte les reglages
    // (MachineScreen), l'amelioration en haut a droite comme celle d'ejection des machines. Pas d'energie ni de progression : le fournisseur ne fait
    // que porter des motifs
    private static final MachineLayout LAYOUT = layout();

    private final MachineItemHandler patterns = new MachineItemHandler(MAX_SLOTS + 1, this::accepts,
            slot -> slot == UPGRADE_SLOT ? MAX_UPGRADES : 1, slot -> setChanged());
    private int priority;
    private boolean blocking;
    /** Le fournisseur est cache dans le terminal d'acces aux motifs. Faux (visible) pour un bloc d'avant ce reglage. */
    private boolean accessHidden;
    /** Les faces ou il a envoye des entrees (un bit par {@link Direction#get3DDataValue}) : ses produits ne se tirent que la. */
    private int fedSides;
    /** Faux pour un fournisseur d'un monde d'avant les faces multiples, tant que {@link #checkOldSides()} ne l'a pas regarde. */
    private boolean sidesChecked = true;
    /** Le tick des derniers envois, et combien sont partis a ce tick : {@value #MAX_OPS_PER_TICK} au plus. Pas sauvegardes. */
    private long sentTick = Long.MIN_VALUE;
    private int sentThisTick;
    /** Le voisin par lequel commence le prochain envoi : chacun son tour. Pas sauvegarde. */
    private int nextTarget;
    // ce que le fournisseur offre aux voisins : une case et un reservoir toujours vides, qui renvoient tout au reseau
    private final IItemHandler returnItems = new ReturnItems();
    private final IFluidHandler returnFluids = new ReturnFluids();

    /** Une machine servie, sur la face {@code side} : ses poignees lues a l'instant, jamais gardees d'un appel a l'autre. */
    record Machine(Direction side, BlockPos pos, @Nullable IItemHandler items, @Nullable IFluidHandler fluids, @Nullable ChemicalPort chemicals) {}

    public PatternProviderBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.PATTERN_PROVIDER.get(), pos, state);
    }

    private static MachineLayout layout() {
        List<SlotSpec> slots = new ArrayList<>();
        for (int page = 0; page <= MAX_UPGRADES; page++) {
            for (SlotSpec spec : MachineLayout.grid(page * SLOTS, 3, 3, 8, 17, SlotSpec.Role.INPUT)) {
                slots.add(spec.onPage(page + 1));
            }
        }
        slots.add(SlotSpec.upgrade(UPGRADE_SLOT, MachineLayout.UPGRADE_X, MachineLayout.EJECT_UPGRADE_Y));
        return new MachineLayout(List.copyOf(slots), MachineLayout.Progress.NONE, 0, 0, false, false);
    }

    // une amelioration de capacite dans sa case ; un motif dans une page ouverte
    private boolean accepts(int slot, ItemStack stack) {
        if (slot == UPGRADE_SLOT) {
            return fr.piko.machine.UpgradeSlots.accepts(fr.piko.machine.PikoUpgradeTypes.CAPACITY, stack);
        }
        return slot < openSlots() && PatternAccessMenu.isPattern(stack);
    }

    /** Les pages ouvertes : une, plus une par amelioration de capacite. */
    public int openPages() {
        return 1 + Math.min(MAX_UPGRADES, patterns.getStackInSlot(UPGRADE_SLOT).getCount());
    }

    /** Les cases de motifs ouvertes, de 0 a {@code openSlots() - 1} : {@value #SLOTS} par page ouverte. */
    public int openSlots() {
        return SLOTS * openPages();
    }

    /** Un bit par page (bit 0 : page 1) qui porte au moins un motif, ouverte ou non. */
    public int usedPages() {
        int used = 0;
        for (int slot = 0; slot < MAX_SLOTS; slot++) {
            if (!patterns.getStackInSlot(slot).isEmpty()) {
                used |= 1 << (slot / SLOTS);
            }
        }
        return used;
    }

    /**
     * Les motifs de traitement poses et complets, dans l'ordre des cases ouvertes : ce que le reseau peut lui demander. Un assembleur moleculaire
     * sur une face servie ajoute les motifs d'etabli (la regle du processeur : tout motif qui porte le composant de fabrication).
     */
    @Override
    public List<Pattern> heldPatterns() {
        boolean assembled = assembler() != null;
        List<Pattern> out = new ArrayList<>();
        for (int i = 0; i < openSlots(); i++) {
            Pattern pattern = Pattern.of(patterns.getStackInSlot(i)).orElse(null);
            // un motif sans entree ou sans sortie n'a pas de sortie principale : il n'est pas porte
            if (pattern instanceof ProcessingPattern processing && processing.isValid()) {
                out.add(processing);
            } else if (assembled && pattern instanceof CraftingPattern crafting) {
                out.add(crafting);
            }
        }
        return out;
    }

    /**
     * Les motifs d'etabli que rien ne fait travailler : tous ceux des cases ouvertes sans assembleur sur une face servie, aucun avec. Il les a,
     * mais ne les porte pas ({@link #heldPatterns}) : une tache lancee avec un assembleur qui a disparu depuis les trouve ici, et dit qu'il
     * manque l'assembleur plutot que de chercher un porteur.
     */
    @Override
    public List<Pattern> dormantPatterns() {
        if (assembler() != null) {
            return List.of();
        }
        List<Pattern> out = new ArrayList<>();
        for (int i = 0; i < openSlots(); i++) {
            if (Pattern.of(patterns.getStackInSlot(i)).orElse(null) instanceof CraftingPattern crafting) {
                out.add(crafting);
            }
        }
        return out;
    }

    /** Le nombre de motifs d'etabli que rien ne fait travailler : tous sans assembleur sur une face servie, aucun avec. */
    public int ignoredPatterns() {
        return dormantPatterns().size();
    }

    /**
     * Ce motif est de ceux que le fournisseur ignore faute d'assembleur : c'est un motif d'etabli (avec les deux composants aussi : celui de
     * fabrication prime). Un assembleur sur une face servie ne les fait plus ignorer : {@link #ignoredPatterns()} dit combien il y en a.
     */
    public static boolean ignores(ItemStack stack) {
        return Pattern.of(stack).orElse(null) instanceof CraftingPattern;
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

    /** Mode bloquant : le fournisseur n'envoie rien a une machine qui garde de quoi refaire une operation (il passe a la suivante). */
    public boolean blocking() {
        return blocking;
    }

    public void setBlocking(boolean blocking) {
        if (blocking != this.blocking) {
            this.blocking = blocking;
            setChanged();
        }
    }

    /** La face par laquelle il pousse, ou {@code null} : toutes. */
    @Nullable
    public Direction pushSide() {
        return PatternProviderBlock.pushSide(getBlockState());
    }

    /** Pousse par {@code side} seulement, ou par toutes les faces ({@code null}) ; le modele toutes faces se redresse vers {@code upright}. */
    public void setPushSide(@Nullable Direction side, Direction upright) {
        if (level != null && side != pushSide()) {
            level.setBlock(worldPosition, PatternProviderBlock.withPushSide(getBlockState(), side, upright), Block.UPDATE_ALL);
        }
    }

    // les faces servies : la face choisie, ou les six dans l'ordre de Direction (bas, haut, nord, sud, ouest, est)
    private List<Direction> servedSides() {
        Direction side = pushSide();
        return side == null ? SIX_SIDES : List.of(side);
    }

    /** La case collee a la face FACING : la plaque, que le fournisseur sert seule quand il est fixe sur une face. */
    public BlockPos target() {
        return worldPosition.relative(getBlockState().getValue(TransferBlock.FACING));
    }

    /**
     * Les assembleurs moleculaires des faces servies, dans l'ordre de ces faces. Relus a chaque appel : ils se posent et se cassent a tout
     * moment, et le fournisseur n'en garde jamais la reference.
     */
    private List<MolecularAssemblerBlockEntity> assemblers() {
        List<MolecularAssemblerBlockEntity> out = new ArrayList<>(1);
        if (level == null) {
            return out;
        }
        for (Direction side : servedSides()) {
            BlockPos at = worldPosition.relative(side);
            if (level.isLoaded(at) && level.getBlockEntity(at) instanceof MolecularAssemblerBlockEntity found) {
                out.add(found);
            }
        }
        return out;
    }

    /** Le premier assembleur moleculaire des faces servies, ou {@code null}. */
    @Nullable
    MolecularAssemblerBlockEntity assembler() {
        List<MolecularAssemblerBlockEntity> found = assemblers();
        return found.isEmpty() ? null : found.getFirst();
    }

    /**
     * La position de la machine que le fournisseur sert, ou {@code null} : le premier assembleur des faces servies, sinon la premiere machine.
     * Un cable, un autre fournisseur, un bloc decoratif ou le vide ne sont pas servis : le terminal d'acces range alors le fournisseur sous son
     * propre nom.
     */
    @Nullable
    BlockPos servedMachine() {
        MolecularAssemblerBlockEntity assembler = assembler();
        if (assembler != null) {
            return assembler.getBlockPos();
        }
        List<Machine> machines = machines();
        return machines.isEmpty() ? null : machines.getFirst().pos();
    }

    /** Les machines des faces servies, dans l'ordre de ces faces (voir {@link #machineAt}). */
    List<Machine> machines() {
        List<Machine> out = new ArrayList<>(1);
        boolean allSides = pushSide() == null;
        for (Direction side : servedSides()) {
            Machine machine = machineAt(side, allSides);
            if (machine != null) {
                out.add(machine);
            }
        }
        return out;
    }

    /**
     * La machine de la face {@code side}, ou {@code null} s'il n'y en a pas : case non chargee, bloc du reseau (un autre fournisseur, un cable,
     * un lecteur ne sont pas des machines, meme s'ils offrent une poignee) ou bloc sans poignee d'objets, de liquides ni de produits chimiques. Les poignees sont lues
     * sur la face collee au fournisseur, sauf quand un adaptateur de machine ({@code piko:machine_adapter}) sert le bloc : une machine de
     * Mekanism est servie par toutes ses faces selon ses reglages (voir {@link MekanismCompat#machineItems}) : sa sortie et son entree secondaire ne s'ouvrent pas sur la face qu'il touche. L'assembleur moleculaire est un bloc du reseau : il n'est jamais une machine ici (il n'a pas de poignee
     * d'objets non plus), c'est {@link #assemblers()} qui le sert. Sur toutes les faces ({@code allSides}), ni un tuyau Piko ni un inventaire
     * relie par une interface d'inventaire ne sont des machines.
     */
    @Nullable
    private Machine machineAt(Direction side, boolean allSides) {
        BlockPos at = worldPosition.relative(side);
        if (level == null || !level.isLoaded(at)) {
            return null;
        }
        Block block = level.getBlockState(at).getBlock();
        if (block instanceof NetworkBlock || allSides && block instanceof PipeBlock) {
            return null;
        }
        // les cases viennent du premier adaptateur qui sert ce bloc (Mekanism en est un), completees par ses capacites
        fr.piko.api.autocraft.MachineAccess access = fr.piko.storage.craft.MachineAdapters.resolve(level, at, side.getOpposite());
        if (access.isEmpty() || allSides && linkedByInterface(at)) {
            return null;
        }
        return new Machine(side, at, access.items(), access.fluids(), access.chemicals());
    }

    // une interface d'inventaire collee a ce bloc (sa face FACING le touche) le relie a un reseau : c'est un stockage, pas une machine
    private boolean linkedByInterface(BlockPos at) {
        for (Direction side : Direction.values()) {
            BlockPos next = at.relative(side);
            if (next.equals(worldPosition) || !level.isLoaded(next)) {
                continue;
            }
            BlockState state = level.getBlockState(next);
            if (state.getBlock() instanceof InventoryInterfaceBlock && state.getValue(TransferBlock.FACING) == side.getOpposite()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Pret a envoyer ce motif ? Dans cet ordre : deja {@value #MAX_OPS_PER_TICK} operations parties a ce tick. Un motif d'etabli ne se
     * lance que sur un assembleur des faces servies : pas d'assembleur, tous occupes, aucun libre n'a l'energie d'une fabrication, sinon pret. Pour un motif de
     * traitement : pas de machine (l'assembleur n'en est pas une) ; sinon pret si une machine en prend toutes les entrees, en sautant, en mode
     * bloquant, celles qui gardent encore une entree de l'un des motifs ; refuse sinon. Apres un envoi, il reste donc pret tant que la machine a
     * de la place : les coprocesseurs d'un coeur remplissent une meme machine dans un passage (en mode bloquant, un lot a la fois).
     */
    @Override
    public Readiness readiness(Pattern pattern) {
        if (level == null || sentAt(level.getGameTime()) >= MAX_OPS_PER_TICK) {
            return Readiness.BUSY;
        }
        if (pattern instanceof CraftingPattern) {
            List<MolecularAssemblerBlockEntity> assemblers = assemblers();
            if (assemblers.isEmpty()) {
                return Readiness.NO_MACHINE;
            }
            boolean idle = false;
            for (MolecularAssemblerBlockEntity assembler : assemblers) {
                if (!assembler.isBusy()) {
                    if (assembler.hasEnergyForCraft()) {
                        return Readiness.READY;
                    }
                    idle = true;
                }
            }
            return idle ? Readiness.NO_ENERGY : Readiness.BUSY;
        }
        List<Machine> machines = machines();
        if (machines.isEmpty()) {
            return Readiness.NO_MACHINE;
        }
        return accepting(machines, pattern.inputs()) != null ? Readiness.READY : Readiness.REFUSED;
    }

    /**
     * La machine qui prend ces entrees, a partir de celle dont c'est le tour, ou {@code null} : en mode bloquant, une machine qui garde encore
     * une entree de l'un des motifs est sautee (comme dans AE2, chaque machine voisine compte a part).
     */
    @Nullable
    private Machine accepting(List<Machine> machines, Map<CraftKey, Long> inputs) {
        Set<CraftKey> blocked = blocking ? inputKeys() : Set.of();
        for (int i = 0; i < machines.size(); i++) {
            Machine machine = machines.get((nextTarget + i) % machines.size());
            if (blocking && MachineTransfer.holdsAny(machine.items(), machine.fluids(), machine.chemicals(), blocked)) {
                continue;
            }
            if (MachineTransfer.fits(machine.items(), machine.fluids(), machine.chemicals(), inputs)) {
                return machine;
            }
        }
        return null;
    }

    // les cles d'entree de tous les motifs du fournisseur : ce que le mode bloquant ne veut plus voir dans la machine
    private Set<CraftKey> inputKeys() {
        Set<CraftKey> keys = new HashSet<>();
        for (Pattern pattern : heldPatterns()) {
            keys.addAll(pattern.inputs().keySet());
        }
        return keys;
    }

    /**
     * Envoie toutes les entrees a une machine (celle de {@link #accepting}), ou aucune ; le fournisseur ne garde rien. Rend ce qui n'est pas
     * entre (tout si plus aucune machine ne les prend depuis {@link #readiness}), que la tache remet dans sa memoire. Une grille d'etabli va au
     * premier assembleur libre des faces servies, avec pour face de retour celle qui touche le fournisseur : l'assembleur la prend en entier ou
     * la refuse (occupe, disparu), et rien n'est rendu s'il l'a prise. Le suivant commence au voisin d'apres : chacun son tour.
     */
    @Override
    public Map<CraftKey, Long> run(Pattern concrete) {
        if (concrete instanceof CraftingPattern crafting) {
            List<MolecularAssemblerBlockEntity> assemblers = assemblers();
            for (int i = 0; i < assemblers.size(); i++) {
                MolecularAssemblerBlockEntity assembler = assemblers.get((nextTarget + i) % assemblers.size());
                Direction back = Direction.fromDelta(worldPosition.getX() - assembler.getBlockPos().getX(),
                        worldPosition.getY() - assembler.getBlockPos().getY(), worldPosition.getZ() - assembler.getBlockPos().getZ());
                if (back != null && assembler.accept(crafting.grid(), crafting.fluidCells(), back)) {
                    nextTarget = (nextTarget + i + 1) % assemblers.size();
                    countSent();
                    return Map.of();
                }
            }
            return concrete.inputs();
        }
        List<Machine> machines = machines();
        Machine machine = machines.isEmpty() ? null : accepting(machines, concrete.inputs());
        Map<CraftKey, Long> left = machine == null ? concrete.inputs()
                : MachineTransfer.insert(machine.items(), machine.fluids(), machine.chemicals(), concrete.inputs());
        if (machine != null) {
            nextTarget = (machines.indexOf(machine) + 1) % machines.size();
            if (!left.equals(concrete.inputs())) {
                feed(machine.side());
            }
        }
        countSent();
        return left;
    }

    // les operations parties a ce tick
    private int sentAt(long gameTime) {
        return sentTick == gameTime ? sentThisTick : 0;
    }

    // une operation de plus a ce tick : un envoi, meme refuse, compte (il a coute ses simulations)
    private void countSent() {
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        sentThisTick = sentAt(now) + 1;
        sentTick = now;
    }

    // la machine de cette face a recu des entrees : ses produits se tireront
    private void feed(Direction side) {
        int bit = 1 << side.get3DDataValue();
        if ((fedSides & bit) == 0) {
            fedSides |= bit;
            setChanged();
        }
    }

    /** Le bloc de cette face a disparu : ses produits ne se tirent plus (un coffre pose a sa place ne serait pas vide par le fournisseur). */
    public void forgetSide(Direction side) {
        int bit = 1 << side.get3DDataValue();
        if ((fedSides & bit) != 0) {
            fedSides &= ~bit;
            setChanged();
        }
    }

    /**
     * Les machines dont il tire les produits : fixe sur une face, celle de cette face ; sur toutes les faces, celles qu'il a servies (un coffre
     * voisin ou il n'a rien envoye n'est jamais vide).
     */
    private List<Machine> pulledMachines() {
        if (pushSide() != null) {
            return machines();
        }
        List<Machine> out = new ArrayList<>(1);
        for (Machine machine : machines()) {
            if ((fedSides & 1 << machine.side().get3DDataValue()) != 0) {
                out.add(machine);
            }
        }
        return out;
    }

    /**
     * Un fournisseur d'un monde d'avant les faces multiples (fixe sur sa plaque, sans la marque {@code sides_checked}) : il passe a toutes les
     * faces si cela ne change rien a ce qu'il sert, c'est-a-dire si sur toutes les faces il ne servirait que le bloc de sa plaque (ou rien,
     * comme avant). Sinon (une autre machine, un tuyau, un coffre a cote) il garde sa face, et le journal le dit. Attend que ses six voisins
     * soient charges ; ne se fait qu'une fois, dans {@link #serverTick()} (jamais au milieu d'une tache) : d'ici la, il sert sa plaque comme
     * avant. Ses produits se tirent de la plaque, comme avant.
     */
    void checkOldSides() {
        if (sidesChecked || level == null || level.isClientSide) {
            return;
        }
        for (Direction side : Direction.values()) {
            if (!level.isLoaded(worldPosition.relative(side))) {
                return;
            }
        }
        sidesChecked = true;
        setChanged();
        BlockState state = getBlockState();
        Direction plate = PatternProviderBlock.pushSide(state);
        if (plate == null) {
            return;
        }
        Set<Direction> before = new HashSet<>();
        if (servesAt(plate, false)) {
            before.add(plate);
        }
        Set<Direction> after = new HashSet<>();
        for (Direction side : Direction.values()) {
            if (servesAt(side, true)) {
                after.add(side);
            }
        }
        if (!after.equals(before)) {
            LOGGER.info("Fournisseur de motifs en {} : il garde sa face {}, car sur toutes les faces il servirait {} au lieu de {}",
                    worldPosition.toShortString(), plate.getName(), after, before);
            return;
        }
        fedSides |= 1 << plate.get3DDataValue();
        level.setBlock(worldPosition, PatternProviderBlock.withPushSide(state, null, Direction.NORTH), Block.UPDATE_ALL);
    }

    // un assembleur ou une machine sur cette face, pour le fournisseur fixe sur elle (allSides faux) ou sur toutes les faces
    private boolean servesAt(Direction side, boolean allSides) {
        BlockPos at = worldPosition.relative(side);
        return level.getBlockEntity(at) instanceof MolecularAssemblerBlockEntity || machineAt(side, allSides) != null;
    }

    /**
     * Ce fournisseur tire-t-il a ce tick ? Un tick sur {@value #PULL_TICKS}, et pas le meme pour tous : la position decale chaque
     * fournisseur dans le cycle, pour qu'un grand reseau ne tire pas tout au meme tick.
     */
    public static boolean pullsAt(BlockPos pos, long gameTime) {
        return (gameTime + Math.floorMod(pos.asLong(), PULL_TICKS)) % PULL_TICKS == 0;
    }

    /**
     * Le tirage, tous les {@value #PULL_TICKS} ticks (au tick que {@link #pullsAt} donne pour cette position). Rien ne se fait tant qu'aucune
     * unite du monde n'a de tache : on ne regarde meme pas le reseau. Ensuite le tirage s'arrete, dans cet ordre, si le fournisseur n'a aucun
     * motif ou aucune machine a tirer (un assembleur rend lui-meme sa sortie), si le reseau n'a aucune tache (le graphe en cache le dit : une
     * tache qui tourne ailleurs dans le monde ne fait pas construire le reseau d'un fournisseur qui n'en a pas), ou si le reseau est hors ligne.
     * Un fournisseur d'un monde d'avant regarde d'abord ses faces ({@link #checkOldSides()}).
     */
    @Override
    public void serverTick() {
        checkOldSides();
        if (level == null || !pullsAt(worldPosition, level.getGameTime()) || !CraftingJobs.hasBusyUnit(level)) {
            return;
        }
        List<Pattern> held = heldPatterns();
        if (held.isEmpty() || pulledMachines().isEmpty()
                || CraftingJobs.in(level, StorageNetworkManager.graph(level, worldPosition).members()).isEmpty()) {
            return;
        }
        StorageNetwork network = activeNetwork();
        if (network != null) {
            pull(network, held);
        }
    }

    /**
     * Un passage de tirage vers ce reseau : retire de chaque machine servie, au plus {@value #PULL_KEYS} cles, ce que les taches attendent des
     * motifs du fournisseur et que la machine contient, dans la limite de {@value #PULL_ITEMS} objets ou {@value #PULL_FLUID} mB par cle. Ce que
     * le reseau ne prend pas reste dans la machine ; ce qui ne peut pas y retourner tombe a la position du fournisseur. Sans tache qui attend ou
     * sans machine, rien ne bouge. Le reseau est celui du fournisseur, en ligne : {@link #serverTick()} l'ecarte sinon.
     */
    public void pullAwaited(StorageNetwork network) {
        pull(network, heldPatterns());
    }

    private void pull(StorageNetwork network, List<Pattern> held) {
        if (network.awaited().isEmpty() || held.isEmpty()) {
            return;
        }
        MachineTransfer.Router router = routerTo(network);
        for (Machine machine : pulledMachines()) {
            // relue pour chaque machine : la precedente a pu combler une attente
            Map<CraftKey, Long> awaited = network.awaited();
            long pulled = 0;
            for (CraftKey key : pulledKeys(held, awaited, machine)) {
                long perPass = key.inMillibuckets() ? PULL_FLUID : PULL_ITEMS;
                pulled += MachineTransfer.pull(machine.items(), machine.fluids(), machine.chemicals(), key, Math.min(perPass, awaited.get(key)),
                        router, this::spill);
            }
            if (pulled > 0) {
                // un four qui rend sa sortie : l'XP de ses cuissons suit, comme pour l'importeur
                FurnaceExperience.collect(level, machine.pos(), network);
            }
        }
    }

    /**
     * Les cles a tirer ce passage : les sorties des motifs que les taches attendent, dans l'ordre des motifs, et que la machine contient
     * vraiment et laisse sortir (voir {@link MachineTransfer#heldKeys}) ; au plus {@value #PULL_KEYS}. Une cle que la machine n'a pas, ou garde
     * dans une case dont rien ne sort, ne compte pas : sinon trois sorties attendues ailleurs, ou posees dans des entrees, empecheraient pour
     * toujours de tirer la quatrieme (les motifs portent au plus 27 sorties).
     */
    private static Set<CraftKey> pulledKeys(List<Pattern> patterns, Map<CraftKey, Long> awaited, Machine machine) {
        Set<CraftKey> wanted = new LinkedHashSet<>();
        for (Pattern pattern : patterns) {
            for (CraftKey output : pattern.outputs().keySet()) {
                if (awaited.getOrDefault(output, 0L) > 0) {
                    wanted.add(output);
                }
            }
        }
        if (wanted.isEmpty()) {
            return wanted;
        }
        Set<CraftKey> present = MachineTransfer.heldKeys(machine.items(), machine.fluids(), machine.chemicals(), wanted);
        Set<CraftKey> keys = new LinkedHashSet<>();
        for (CraftKey key : wanted) {
            if (keys.size() < PULL_KEYS && present.contains(key)) {
                keys.add(key);
            }
        }
        return keys;
    }

    // le reseau recoit ce qui est tire, par son entree habituelle : les taches qui l'attendent se servent d'abord, comme pour un joueur
    private static MachineTransfer.Router routerTo(StorageNetwork network) {
        return (key, amount, simulate) -> {
            int offered = (int) Math.min(amount, Integer.MAX_VALUE);
            return switch (key) {
                case CraftKey.ItemKey item -> {
                    ItemStack stack = item.stack().stack().copyWithCount(offered);
                    yield offered - network.insert(stack, simulate).getCount();
                }
                case CraftKey.FluidKey fluid -> network.insertFluid(fluid.template().copyWithAmount(offered), simulate);
                case CraftKey.ChemicalKey chemical -> network.insertChemical(chemical.id(), amount, simulate);
            };
        };
    }

    // un objet tire qui ne peut meme pas retourner dans la machine : il ne se perd pas, il tombe a la position du fournisseur
    private void spill(ItemStack stack) {
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
    }

    /** Le reseau de ce bloc s'il est charge et en ligne ; {@code null} sinon, et toujours cote client. Jamais garde d'un appel a l'autre. */
    @Nullable
    private StorageNetwork activeNetwork() {
        if (level == null || level.isClientSide) {
            return null;
        }
        StorageNetwork network = StorageNetworkManager.find(level, worldPosition);
        return network != null && network.isActive() ? network : null;
    }

    /** Ce que le fournisseur offre aux machines et aux tuyaux voisins : une case d'objets toujours vide, dont rien ne sort. */
    public IItemHandler providerItems() {
        return returnItems;
    }

    /** Un reservoir toujours vide, dont rien ne sort : ce qu'on y verse part dans les disques de liquides du reseau. */
    public IFluidHandler providerFluids() {
        return returnFluids;
    }

    // une seule case, toujours vide : une insertion va au reseau et rend ce qu'il ne range pas tout de suite (la pile entiere hors ligne)
    private final class ReturnItems implements IItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || stack.isEmpty()) {
                return stack;
            }
            StorageNetwork network = activeNetwork();
            return network == null ? stack : network.insert(stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        // valide : le reseau en range au moins un
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot != 0 || stack.isEmpty()) {
                return false;
            }
            StorageNetwork network = activeNetwork();
            return network != null && network.insert(stack, true).getCount() < stack.getCount();
        }
    }

    // un seul reservoir, toujours vide : un remplissage va au reseau, qui range ce qu'il peut, et rien n'en sort
    private final class ReturnFluids implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return Integer.MAX_VALUE;
        }

        // valide : le reseau en range au moins 1 mB
        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            if (tank != 0 || stack.isEmpty()) {
                return false;
            }
            StorageNetwork network = activeNetwork();
            return network != null && network.insertFluid(stack.copyWithAmount(1), true) > 0;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            StorageNetwork network = activeNetwork();
            return network == null ? 0 : network.insertFluid(resource, action.simulate());
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    /** Les cases ouvertes, de 0 a {@link #openSlots()} : le terminal d'acces ne voit pas une page fermee. */
    @Override
    public IItemHandler accessSlots() {
        return new RangedWrapper(patterns, 0, openSlots());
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
     * Le groupe du terminal d'acces : la machine servie ({@link #servedMachine()}), avec l'objet de son bloc et son nom (celui que son entite
     * porte si elle est {@link Nameable} et nommee, sinon celui du bloc) ; sans machine servie, le fournisseur lui-meme. Une seule regle :
     * {@link #target()} ne sert plus a grouper, un cable devant le fournisseur ne le range pas sous « Cable de donnees ».
     */
    @Override
    public PatternAccessGroup accessGroup() {
        BlockPos served = servedMachine();
        if (served == null) {
            return new PatternAccessGroup(new ItemStack(getBlockState().getBlock()), getBlockState().getBlock().getName());
        }
        BlockState state = level.getBlockState(served);
        Component name = level.getBlockEntity(served) instanceof Nameable nameable && nameable.hasCustomName() ? nameable.getCustomName()
                : state.getBlock().getName();
        return new PatternAccessGroup(new ItemStack(state.getBlock()), name);
    }

    /** Toutes les cases : les {@value #MAX_SLOTS} de motifs (pages fermees comprises) puis celle des ameliorations. */
    @Override
    public IItemHandlerModifiable guiItems() {
        return patterns;
    }

    @Override
    public MachineLayout guiLayout() {
        return LAYOUT;
    }

    @Override
    public GuiPanel guiPanel() {
        return GuiPanel.PROVIDER;
    }

    @Override
    public int guiValue(GuiValue value) {
        return switch (value) {
            case PRIORITY -> priority;
            case BLOCKING -> blocking ? 1 : 0;
            case IGNORED_PATTERNS -> ignoredPatterns();
            case ACCESS_VISIBLE -> accessVisible() ? 1 : 0;
            case PUSH_SIDE -> PushSides.id(pushSide());
            case PAGES_OPEN -> openPages();
            case PAGES_USED -> usedPages();
            default -> 0;
        };
    }

    /**
     * Les boutons de l'ecran : la priorite (pas de 1 ou de 10), le mode bloquant, la face par laquelle il pousse et la visibilite dans le
     * terminal d'acces ; tout autre identifiant est ignore.
     */
    @Override
    public boolean menuButton(Player player, int id) {
        if (id == HolderSettings.TOGGLE_BLOCKING) {
            setBlocking(!blocking);
            return true;
        }
        if (id == HolderSettings.TOGGLE_ACCESS_VISIBLE) {
            setAccessVisible(!accessVisible());
            return true;
        }
        if (id == HolderSettings.CYCLE_PUSH_SIDE) {
            setPushSide(PushSides.next(pushSide()), player.getDirection());
            return true;
        }
        return HolderSettings.pressPriority(id, this::patternPriority, this::setPriority);
    }

    /** Tout tombe : les motifs de toutes les pages, ouvertes ou non, et les ameliorations. */
    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < patterns.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), patterns.getStackInSlot(i));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("patterns", patterns.serializeNBT(registries));
        if (priority != 0) {
            tag.putInt("priority", priority);
        }
        if (blocking) {
            tag.putBoolean("blocking", true);
        }
        // seulement cache : un fournisseur visible garde un NBT sans cette cle, comme avant le reglage
        if (accessHidden) {
            tag.putBoolean("access_hidden", true);
        }
        if (fedSides != 0) {
            tag.putByte("fed_sides", (byte) fedSides);
        }
        tag.putBoolean("sides_checked", sidesChecked);
    }

    /**
     * Un bloc d'avant ces reglages n'a ni priorite ni mode bloquant, et il est visible : 0, faux et visible. Une priorite ecrite a la main est
     * bornee. Ses neuf cases deviennent la premiere page (les autres sont vides, voir {@link MachineItemHandler#deserializeNBT}). Sans
     * {@code sides_checked}, il vient d'un monde d'avant les faces multiples : {@link #checkOldSides()} le regardera.
     */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        patterns.deserializeNBT(registries, tag.getCompound("patterns"));
        priority = HolderSettings.clamp(tag.getInt("priority"));
        blocking = tag.getBoolean("blocking");
        accessHidden = tag.getBoolean("access_hidden");
        fedSides = tag.getByte("fed_sides") & 0x3F;
        sidesChecked = tag.getBoolean("sides_checked");
    }

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return NETWORK_ROLES;
    }
}

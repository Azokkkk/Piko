package fr.piko.storage;

import fr.piko.api.storage.NetworkBlock;

import com.mojang.serialization.DynamicOps;
import fr.piko.Piko;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.machine.MachineItemHandler;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Encodeur de motifs : un onglet « etabli » (une grille 3x3 « fantome » dont les objets ne sont pas consommes, avec ou sans
 * substitution) et un onglet « traitement » (9 entrees et 3 sorties fantomes, objets ou liquides), un emplacement de motif
 * vierge et un de sortie. Encoder grave le motif de l'onglet courant. Les deux onglets gardent chacun leur contenu : passer de
 * l'un a l'autre n'efface rien.
 */
public class PatternEncoderBlockEntity extends PikoBlockEntity {
    public static final int BLANK = 0;
    public static final int OUTPUT = 1;
    /** Cases fantomes du traitement : les 9 entrees (0 a 8) puis les 3 sorties (9 a 11, la premiere est la principale). */
    public static final int PROCESSING_INPUTS = ProcessingPattern.MAX_INPUTS;
    public static final int PROCESSING_OUTPUTS = ProcessingPattern.MAX_OUTPUTS;

    /** L'onglet affiche, et celui que {@link #encode()} grave. */
    public enum Mode {
        CRAFTING, PROCESSING;

        /** Le mode de ce numero (celui des paquets) ; tout numero inconnu se lit comme l'etabli. */
        public static Mode of(int id) {
            return id == PROCESSING.ordinal() ? PROCESSING : CRAFTING;
        }
    }

    private final NonNullList<ItemStack> grid = NonNullList.withSize(9, ItemStack.EMPTY);
    private final MachineItemHandler items = new MachineItemHandler(2,
            (slot, stack) -> slot == BLANK ? stack.is(PikoItems.BLANK_PATTERN.get()) : isEngraved(stack), slot -> 64, slot -> setChanged());
    private final CraftingMemory.Contents.Entry[] processing = new CraftingMemory.Contents.Entry[PROCESSING_INPUTS + PROCESSING_OUTPUTS];
    private Mode mode = Mode.CRAFTING;
    private boolean substitutes;
    // les seaux pleins de la grille prennent le liquide du reseau : coche sur un encodeur neuf
    private boolean fluids = true;
    private int revision;
    // la pile refusee qui a empeche le dernier encode() de graver (non sauvee) : le menu la dit au joueur sans refaire le motif, une
    // recherche de recette de plus par clic rate sur un paquet que rien ne limite
    @Nullable
    private Component lastRefused;

    public PatternEncoderBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.PATTERN_ENCODER.get(), pos, state);
    }

    public NonNullList<ItemStack> grid() {
        return grid;
    }

    public MachineItemHandler items() {
        return items;
    }

    /**
     * Un motif grave, de l'un ou l'autre type : la case de sortie en accepte, pour le regraver sans prendre de vierge. Un objet motif sans motif
     * lisible en est un aussi (une pile refusee a la lecture : voir {@link PatternStacks}) : un motif illisible reste un objet qu'on peut recycler,
     * rien ne se perd. Un motif d'addon ({@link fr.piko.api.autocraft.PatternItem}) n'en est pas un : graver par-dessus le detruirait.
     */
    public static boolean isEngraved(ItemStack stack) {
        if (stack.getItem() instanceof fr.piko.api.autocraft.PatternItem) {
            return false;
        }
        return Pattern.of(stack).isPresent() || stack.getItem() instanceof CraftingPatternItem || stack.getItem() instanceof ProcessingPatternItem;
    }

    /** Augmente a chaque changement de l'onglet, du reglage ou d'une case fantome : le menu renvoie l'etat au client des qu'il change. */
    public int revision() {
        return revision;
    }

    private void changed() {
        revision++;
        setChanged();
    }

    public Mode mode() {
        return mode;
    }

    public void setMode(Mode mode) {
        if (this.mode != mode) {
            this.mode = mode;
            changed();
        }
    }

    /** La case « Substituer » de l'onglet etabli. */
    public boolean substitutes() {
        return substitutes;
    }

    public void toggleSubstitutes() {
        substitutes = !substitutes;
        changed();
    }

    /** La case « Liquides » de l'onglet etabli : les seaux pleins de la grille se gravent comme le liquide du reseau ({@link BucketFluids}). */
    public boolean fluids() {
        return fluids;
    }

    public void toggleFluids() {
        fluids = !fluids;
        changed();
    }

    /** Change une case de la grille d'etabli. */
    public void setGrid(int slot, ItemStack stack) {
        grid.set(slot, stack);
        changed();
    }

    /** Les 9 entrees du traitement, dans l'ordre des cases ; une case vide est un {@link Optional#empty()}. */
    public List<Optional<CraftingMemory.Contents.Entry>> processingInputs() {
        return cells(0, PROCESSING_INPUTS);
    }

    /** Les 3 sorties du traitement : la premiere est la sortie principale. */
    public List<Optional<CraftingMemory.Contents.Entry>> processingOutputs() {
        return cells(PROCESSING_INPUTS, PROCESSING_OUTPUTS);
    }

    /** Une case fantome du traitement, de 0 a 11 : les entrees d'abord, puis les sorties. */
    public Optional<CraftingMemory.Contents.Entry> processing(int slot) {
        return Optional.ofNullable(processing[Objects.checkIndex(slot, processing.length)]);
    }

    private List<Optional<CraftingMemory.Contents.Entry>> cells(int from, int count) {
        List<Optional<CraftingMemory.Contents.Entry>> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add(Optional.ofNullable(processing[from + i]));
        }
        return List.copyOf(out);
    }

    /**
     * Pose une ressource dans une case fantome du traitement (de 0 a 11), ou la vide si {@code entry} est nul ou vide. La quantite
     * est ramenee dans [1, maximum de la cle] : ce que garderait le motif, ni plus, ni moins.
     */
    public void setProcessing(int slot, @Nullable CraftingMemory.Contents.Entry entry) {
        Objects.checkIndex(slot, processing.length);
        CraftingMemory.Contents.Entry kept = normalized(entry);
        if (!Objects.equals(processing[slot], kept)) {
            processing[slot] = kept;
            changed();
        }
    }

    // la regle des quantites est celle du motif : on la lui demande au lieu de la recopier
    @Nullable
    private static CraftingMemory.Contents.Entry normalized(@Nullable CraftingMemory.Contents.Entry entry) {
        if (entry == null) {
            return null;
        }
        List<CraftingMemory.Contents.Entry> kept = new ProcessingPattern(List.of(entry), List.of()).inputEntries();
        return kept.isEmpty() ? null : kept.getFirst();
    }

    /** Les sorties non vides, tassees vers la case 0, tournent d'un cran : [A, B, C] devient [B, C, A], [A, -, B] devient [B, A, -]. */
    public void cycleOutputs() {
        List<CraftingMemory.Contents.Entry> packed = new ArrayList<>();
        for (int i = PROCESSING_INPUTS; i < processing.length; i++) {
            if (processing[i] != null) {
                packed.add(processing[i]);
            }
        }
        Collections.rotate(packed, -1);
        boolean moved = false;
        for (int i = 0; i < PROCESSING_OUTPUTS; i++) {
            CraftingMemory.Contents.Entry next = i < packed.size() ? packed.get(i) : null;
            if (!Objects.equals(processing[PROCESSING_INPUTS + i], next)) {
                processing[PROCESSING_INPUTS + i] = next;
                moved = true;
            }
        }
        if (moved) {
            changed();
        }
    }

    /** Vide l'onglet courant : la grille d'etabli, ou les 12 cases du traitement. L'autre onglet et les vraies cases ne sont pas touches. */
    public void clear() {
        boolean cleared = false;
        if (mode == Mode.CRAFTING) {
            for (int i = 0; i < grid.size(); i++) {
                if (!grid.get(i).isEmpty()) {
                    grid.set(i, ItemStack.EMPTY);
                    cleared = true;
                }
            }
        } else {
            for (int i = 0; i < processing.length; i++) {
                if (processing[i] != null) {
                    processing[i] = null;
                    cleared = true;
                }
            }
        }
        if (cleared) {
            changed();
        }
    }

    /**
     * Le reseau que l'encodeur lit : celui d'un bloc du reseau colle a l'une de ses six faces, dans l'ordre de
     * {@link Direction#values()}, le premier en ligne l'emportant. L'encodeur n'est pas un bloc du reseau ({@link NetworkBlock}) et ne le
     * devient pas : il n'en est jamais membre, ne joint jamais deux reseaux et ne compte pas dans leur plafond. {@code null} sans voisin du
     * reseau, ou si aucun n'est en ligne : l'encodeur marche alors comme avant.
     */
    @Nullable
    public StorageNetwork network() {
        if (level == null || level.isClientSide) {
            return null;
        }
        for (Direction direction : Direction.values()) {
            BlockPos next = worldPosition.relative(direction);
            if (level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof NetworkBlock) {
                StorageNetwork network = StorageNetworkManager.find(level, next);
                if (network != null && network.isActive()) {
                    return network;
                }
            }
        }
        return null;
    }

    /** Le motif que donnerait la grille, ou null si elle ne correspond a aucune recette. */
    @Nullable
    public static CraftingPattern preview(Level level, List<ItemStack> cells) {
        List<ItemStack> copy = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            copy.add(i < cells.size() ? cells.get(i).copyWithCount(cells.get(i).isEmpty() ? 0 : 1) : ItemStack.EMPTY);
        }
        CraftingInput input = CraftingInput.of(3, 3, copy);
        ItemStack result = CraftingPattern.recipe(level, input).map(r -> r.assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        return result.isEmpty() ? null : new CraftingPattern(List.copyOf(copy), result);
    }

    // le nom de la premiere de ces piles (objets, puis liquides) que le motif ne peut pas garder, ou null : les gestes du joueur et les paquets le
    // verifient deja ; ici, ce qui est deja dans les cases (monde d'avant la regle, commande) ne se grave pas non plus, ni le resultat d'une
    // recette (la teinture d'une boite pleine recopie son contenu). Sans monde, rien ne se juge : rien ne se grave (voir engraving)
    @Nullable
    private Component firstRefused(List<ItemStack> stacks, List<FluidStack> fluids) {
        if (level == null) {
            return null;
        }
        for (ItemStack stack : stacks) {
            if (!PatternStacks.encodable(stack, level.registryAccess())) {
                return stack.getHoverName();
            }
        }
        for (FluidStack fluid : fluids) {
            if (!PatternStacks.encodable(fluid, level.registryAccess())) {
                return fluid.getHoverName();
            }
        }
        return null;
    }

    /**
     * Le nom de la pile qui a empeche le dernier {@link #encode()} de graver, ou {@code null} (rien de refuse, ou une autre raison : pas de
     * recette, pas de vierge, sortie occupee) : c'est ce que « Encoder » dit au joueur quand il ne grave rien a cause d'elle (le menu
     * l'affiche). Calcule par la meme passe que la gravure.
     */
    @Nullable
    public Component lastRefused() {
        return lastRefused;
    }

    /** Ce que grave l'onglet courant : le motif, ou une pile vide et, quand c'est a cause d'une pile refusee, son nom. */
    private record Engraving(ItemStack stack, @Nullable Component refused) {
        static final Engraving NONE = new Engraving(ItemStack.EMPTY, null);
    }

    // le motif de l'onglet courant, ou une pile vide s'il n'y a rien de valide (et de permis) a graver
    private Engraving engraving() {
        if (level == null) {
            return Engraving.NONE;
        }
        if (mode == Mode.CRAFTING) {
            CraftingPattern pattern = preview(level, grid);
            if (pattern == null) {
                return Engraving.NONE;
            }
            Component refused = firstRefused(pattern.copiedStacks(), List.of());
            if (refused != null) {
                return new Engraving(ItemStack.EMPTY, refused);
            }
            ItemStack stack = new ItemStack(PikoItems.CRAFTING_PATTERN.get());
            stack.set(PikoDataComponents.CRAFTING_PATTERN.get(), new CraftingPattern(pattern.grid(), pattern.result(), substitutes,
                    fluids ? BucketFluids.fluidCells(level, pattern.grid()) : 0));
            return new Engraving(stack, null);
        }
        ProcessingPattern pattern = new ProcessingPattern(entries(0, PROCESSING_INPUTS), entries(PROCESSING_INPUTS, PROCESSING_OUTPUTS));
        Component refused = firstRefused(pattern.copiedStacks(), pattern.copiedFluids());
        if (refused != null) {
            return new Engraving(ItemStack.EMPTY, refused);
        }
        if (!pattern.isValid()) {
            return Engraving.NONE;
        }
        ItemStack stack = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        stack.set(PikoDataComponents.PROCESSING_PATTERN.get(), pattern);
        return new Engraving(stack, null);
    }

    private List<CraftingMemory.Contents.Entry> entries(int from, int count) {
        return Arrays.stream(processing, from, from + count).filter(Objects::nonNull).toList();
    }

    /**
     * Grave le motif de l'onglet courant. Un motif deja grave dans la sortie est remplace sans consommer de vierge ; une sortie
     * vide en consomme un. Faux, sans rien changer, s'il n'y a rien de valide a graver, pas de vierge, une sortie occupee par autre
     * chose qu'un motif grave, ou si la sortie porte deja exactement ce motif. Un refus ne change rien : un motif grave ne redevient
     * jamais vierge.
     */
    public boolean encode() {
        Engraving engraving = engraving();
        lastRefused = engraving.refused();
        ItemStack made = engraving.stack();
        if (made.isEmpty()) {
            return false;
        }
        ItemStack output = items.getStackInSlot(OUTPUT);
        if (isEngraved(output)) {
            if (ItemStack.isSameItemSameComponents(output, made)) {
                return false;
            }
        } else if (!output.isEmpty() || !items.getStackInSlot(BLANK).is(PikoItems.BLANK_PATTERN.get())) {
            return false;
        } else {
            items.extractItem(BLANK, 1, false);
        }
        items.setStackInSlot(OUTPUT, made);
        return true;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        CompoundTag saved = new CompoundTag();
        ContainerHelper.saveAllItems(saved, grid, registries);
        tag.put("grid", saved);
        tag.putString("mode", mode == Mode.PROCESSING ? "processing" : "crafting");
        tag.putBoolean("substitutes", substitutes);
        tag.putBoolean("fluids", fluids);
        DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        tag.put("processing_inputs", saveCells(0, PROCESSING_INPUTS, ops));
        tag.put("processing_outputs", saveCells(PROCESSING_INPUTS, PROCESSING_OUTPUTS, ops));
    }

    // une liste de { slot (dans la liste), key, amount }, sans les cases vides
    private ListTag saveCells(int from, int count, DynamicOps<Tag> ops) {
        ListTag list = new ListTag();
        for (int i = 0; i < count; i++) {
            CraftingMemory.Contents.Entry entry = processing[from + i];
            if (entry == null) {
                continue;
            }
            CompoundTag cell = new CompoundTag();
            cell.putByte("slot", (byte) i);
            CraftKey.CODEC.encodeStart(ops, entry.key()).resultOrPartial(message -> Piko.LOGGER.warn("Encodeur : case non ecrite : {}", message))
                    .ifPresent(key -> cell.put("key", key));
            cell.putLong("amount", entry.amount());
            if (cell.contains("key")) {
                list.add(cell);
            }
        }
        return list;
    }

    // jamais d'erreur a la lecture : une case illisible (objet d'un mod retire) ou hors borne est ignoree, le reste se charge
    private void loadCells(ListTag list, int from, int count, DynamicOps<Tag> ops) {
        for (Tag raw : list) {
            if (!(raw instanceof CompoundTag cell) || !cell.contains("key")) {
                continue;
            }
            int slot = cell.getInt("slot");
            if (slot < 0 || slot >= count) {
                continue;
            }
            CraftKey.CODEC.parse(ops, cell.get("key")).resultOrPartial(message -> Piko.LOGGER.warn("Encodeur : case ignoree : {}", message))
                    .ifPresent(key -> processing[from + slot] = normalized(new CraftingMemory.Contents.Entry(key, cell.getLong("amount"))));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        Collections.fill(grid, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag.getCompound("grid"), grid, registries);
        // un encodeur d'avant l'onglet traitement n'a rien de tout cela : il se lit comme l'etabli, sans substitution
        mode = "processing".equals(tag.getString("mode")) ? Mode.PROCESSING : Mode.CRAFTING;
        substitutes = tag.getBoolean("substitutes");
        // la case Liquides est venue apres : un encodeur deja pose la trouve cochee, comme un neuf
        fluids = !tag.contains("fluids") || tag.getBoolean("fluids");
        Arrays.fill(processing, null);
        DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        loadCells(tag.getList("processing_inputs", Tag.TAG_COMPOUND), 0, PROCESSING_INPUTS, ops);
        loadCells(tag.getList("processing_outputs", Tag.TAG_COMPOUND), PROCESSING_INPUTS, PROCESSING_OUTPUTS, ops);
        revision++;
    }
}

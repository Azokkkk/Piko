package fr.piko.storage;

import com.mojang.logging.LogUtils;
import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.machine.MachineItemHandler;
import fr.piko.api.machine.UpgradeMath;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotChangeListener;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.slf4j.Logger;

/**
 * Assembleur moleculaire : fabrique une grille 3 x 3 a la fois, en {@link #craftTicks()} ticks et pour {@link #energyPerCraft()} FE pris sur
 * sa propre batterie, et garde la sortie dans son tampon jusqu'a ce que le fournisseur de motifs qui lui a donne la grille la reprenne (comme
 * l'assembleur d'AE2 : il ne rend qu'a la face dite par {@link #accept}, il garde sa sortie tant que le fournisseur est plein, et il est
 * occupe tant qu'il n'est pas vide).
 * <ul>
 * <li>La progression n'avance que si la batterie peut payer la fabrication ; l'energie n'est prise qu'a la fin, et seulement si la grille avait une
 * recette. Sans recette, la grille revient telle quelle au tampon.</li>
 * <li>Le tampon est retente a chaque tick. Rien ne tombe au sol, sauf a la casse du bloc ({@link #dropContents}).</li>
 * <li>L'ecran voit 19 cases ({@link #guiItems}) : la grille (9, en lecture seule), les 9 premieres piles du tampon (qu'on peut reprendre) et
 * l'amelioration de vitesse.</li>
 * <li>Le client n'a pas la grille : il ne sait que l'apercu (le resultat de la grille en cours), envoye a l'acceptation et a la fin d'une
 * fabrication ; le bloc, lui, dit par {@code LIT} qu'une grille progresse. Le rendu fait flotter l'apercu dans la chambre de verre.</li>
 * </ul>
 */
public class MolecularAssemblerBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final int BASE_TICKS = 10;
    public static final int BASE_ENERGY = 20;
    /** Ticks d'attente apres un essai de retour ou rien n'est entre (fournisseur plein, reseau hors ligne) : un essai tous les {@value} ticks. */
    public static final int GIVE_BACK_RETRY_TICKS = 5;
    public static final int GRID_SLOTS = 9;
    /** Les piles du tampon que l'ecran montre : les 9 premieres. */
    public static final int BUFFER_VIEW = 9;
    public static final int UPGRADE_SLOT = 18;
    private static final int SLOTS = UPGRADE_SLOT + 1;
    // le tampon est decale de 4 pixels vers la grille (98 au depart) : sa derniere colonne touchait la case de l'amelioration (x = 152) ;
    // la barre de progression de l'ecran est au milieu de ce qui reste entre eux
    private static final int GRID_X = 26, BUFFER_X = 94, SLOTS_Y = 17;
    private static final MachineLayout LAYOUT = layout();

    private static final String GRID = "grid";
    private static final String BUFFER = "buffer";
    private static final String PROGRESS = "progress";
    private static final String RETURN = "return";
    private static final String UPGRADE = "upgrade";
    private static final String PREVIEW = "preview";
    private static final String GRID_FLUIDS = "grid_fluids";

    // la grille en cours (cases vides comprises : leur place compte pour la recette), vide quand rien ne se fabrique
    private final List<ItemStack> grid = new ArrayList<>();
    // les cases de la grille qui ont recu un liquide a la place de leur seau : leur seau n'est qu'un modele, il ne sort jamais de l'assembleur
    private int gridFluids;
    // la sortie en attente : une pile videe par l'ecran reste un instant en place (vide), puis disparait (voir GuiItems : la boucle du Maj-clic)
    private final List<ItemStack> buffer = new ArrayList<>();
    private final MachineItemHandler upgrades = new MachineItemHandler(1, (slot, stack) -> isSpeedUpgrade(stack), slot -> UpgradeMath.MAX_UPGRADES,
            slot -> setChanged());
    private final GuiItems guiItems = new GuiItems();
    private int progress;
    @Nullable
    private Direction returnSide;
    // le resultat de la grille en cours : ce que le rendu fait flotter. Transitoire cote serveur (recalcule au chargement), recu du serveur cote client
    private ItemStack preview = ItemStack.EMPTY;
    private boolean previewStale;
    // pour les tests : combien de mises a jour de l'apercu sont parties vers le client depuis le chargement (jamais ecrit dans le NBT)
    private int updatesSent;
    // ticks a attendre avant de retenter le retour du tampon, apres un essai ou rien n'est entre. Transitoire : un assembleur charge retente tout de suite
    private int giveBackWait;
    // pour les tests : combien de fois le tampon a essaye de rendre sa sortie au fournisseur depuis le chargement
    private int giveBackAttempts;

    public MolecularAssemblerBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.MOLECULAR_ASSEMBLER.get(), pos, state, 10_000, 1_000, 0);
    }

    private static MachineLayout layout() {
        List<SlotSpec> slots = new ArrayList<>(MachineLayout.grid(0, 3, 3, GRID_X, SLOTS_Y, SlotSpec.Role.OUTPUT));
        slots.addAll(MachineLayout.grid(GRID_SLOTS, 3, 3, BUFFER_X, SLOTS_Y, SlotSpec.Role.OUTPUT));
        slots.add(SlotSpec.upgrade(UPGRADE_SLOT, MachineLayout.UPGRADE_X, MachineLayout.SPEED_UPGRADE_Y));
        return new MachineLayout(slots, MachineLayout.Progress.NONE, 0, 0, false);
    }

    private static boolean isSpeedUpgrade(ItemStack stack) {
        return fr.piko.machine.UpgradeSlots.accepts(fr.piko.machine.PikoUpgradeTypes.SPEED, stack);
    }

    private int speedUpgrades() {
        ItemStack stack = upgrades.getStackInSlot(0);
        return isSpeedUpgrade(stack) ? Math.min(stack.getCount(), UpgradeMath.MAX_UPGRADES) : 0;
    }

    /** Vrai si une grille est en cours, ou si le tampon garde encore quelque chose : l'assembleur n'accepte rien d'autre tant que c'est le cas. */
    public boolean isBusy() {
        return !grid.isEmpty() || buffer.stream().anyMatch(stack -> !stack.isEmpty());
    }

    /** Ticks d'une fabrication : 10, moins vite avec les ameliorations de vitesse. */
    public int craftTicks() {
        return UpgradeMath.ticks(BASE_TICKS, speedUpgrades());
    }

    /** FE d'une fabrication : 20, plus avec les ameliorations de vitesse. */
    public int energyPerCraft() {
        return UpgradeMath.energyPerTick(BASE_ENERGY, speedUpgrades(), 0);
    }

    public boolean hasEnergyForCraft() {
        return energy.getEnergyStored() >= energyPerCraft();
    }

    /** Prend une grille sans liquide : voir {@link #accept(List, int, Direction)}. */
    public boolean accept(List<ItemStack> cells, Direction returnSide) {
        return accept(cells, 0, returnSide);
    }

    /**
     * Prend une grille a fabriquer et retient la face par ou son fournisseur la reprendra. Refusee si l'assembleur est occupe, ou si la
     * grille n'a aucun objet. La grille est copiee : l'assembleur en est proprietaire des qu'il l'accepte. Les cases de {@code fluidCells}
     * ont recu leur liquide a la place de leur seau ({@link CraftingPattern#fluidCells}) : le seau plein n'y est pose que pour la recette.
     */
    public boolean accept(List<ItemStack> cells, int fluidCells, Direction returnSide) {
        if (isBusy() || cells.stream().allMatch(ItemStack::isEmpty)) {
            return false;
        }
        grid.clear();
        for (ItemStack cell : cells) {
            grid.add(cell.copy());
        }
        gridFluids = fluidCells;
        this.returnSide = returnSide;
        progress = 0;
        previewStale = false;
        preview = level == null ? ItemStack.EMPTY : GridCraft.preview(level, grid);
        sendUpdate();
        return true;
    }

    /** La grille en cours, vide si rien ne se fabrique : une copie de ses piles (cases vides comprises), que l'appelant peut garder ou modifier. */
    public List<ItemStack> grid() {
        return grid.stream().map(ItemStack::copy).toList();
    }

    /** La sortie en attente : une copie de ses piles. Les piles vides, que l'ecran vient de prendre, n'y sont plus. */
    public List<ItemStack> buffer() {
        return buffer.stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
    }

    /** La face par ou le fournisseur reprendra la sortie, ou {@code null} quand l'assembleur est libre (ni grille ni tampon). */
    @Nullable
    public Direction returnSide() {
        return returnSide;
    }

    /** Ticks que la grille en cours a deja fabriques ; 0 sans grille. */
    public int progress() {
        return grid.isEmpty() ? 0 : progress;
    }

    /** Le resultat de la grille en cours : ce que le rendu fait flotter ; vide sans grille ou sans recette. Ne pas le modifier (le rendu le lit a chaque image). */
    public ItemStack preview() {
        return preview;
    }

    /** Les essais de retour du tampon au fournisseur depuis le chargement : pour les tests, qui verifient qu'un fournisseur plein n'est pas relance a chaque tick. */
    public int giveBackAttempts() {
        return giveBackAttempts;
    }

    /** Les mises a jour de l'apercu parties vers le client depuis le chargement : pour les tests, qui verifient qu'il n'en part pas a chaque tick. */
    public int updatesSent() {
        return updatesSent;
    }

    @Override
    public void serverTick() {
        if (level == null) {
            return;
        }
        if (previewStale) {
            refreshPreview();
        }
        boolean progressed = false;
        if (!grid.isEmpty() && hasEnergyForCraft()) {
            progressed = true;
            if (++progress >= craftTicks()) {
                finishCraft();
            }
        }
        if (!buffer.isEmpty()) {
            if (giveBackWait > 0) {
                giveBackWait--;
            } else {
                giveBack();
            }
        }
        if (returnSide != null && grid.isEmpty() && buffer.isEmpty()) {
            // libre : la face ne sert plus, le prochain accept() en donne une
            returnSide = null;
            setChanged();
        }
        setLit(progressed && !grid.isEmpty());
    }

    /**
     * Fabrique la grille : le resultat, les restes et le surplus des cases vont au tampon. L'energie n'est prise que si elle avait une recette ;
     * sans recette, la grille revient au tampon et le liquide de ses cases a liquide au fournisseur. Les seaux poses pour un liquide ne
     * rendent rien ({@link GridCraft#craft(Level, List, int)}).
     */
    private void finishCraft() {
        GridCraft.Outcome outcome = GridCraft.craft(level, grid, gridFluids);
        if (outcome.crafted()) {
            energy.forceExtract(energyPerCraft());
        } else {
            giveFluidsBack();
        }
        for (ItemStack stack : outcome.stacks()) {
            buffer.add(stack.copy());
        }
        grid.clear();
        gridFluids = 0;
        progress = 0;
        giveBackWait = 0; // la sortie neuve se rend tout de suite
        preview = ItemStack.EMPTY;
        previewStale = false;
        sendUpdate();
    }

    /**
     * Rend le tampon au fournisseur de motifs de la face de retour, dans l'ordre : par sa poignee d'objets, vue de la face qui touche
     * l'assembleur. On s'arrete a la premiere pile qui n'entre pas en entier (le fournisseur est plein, ou son reseau hors ligne) ; elle
     * garde ce qui reste. Un essai ou rien n'est entre fait attendre {@value #GIVE_BACK_RETRY_TICKS} ticks avant le suivant : une insertion
     * retrouve le reseau du fournisseur a chaque fois, et un fournisseur plein ne se libere pas d'un tick a l'autre. Aucun autre bloc n'est
     * jamais servi, quelle que soit sa poignee.
     */
    private void giveBack() {
        boolean changed = buffer.removeIf(ItemStack::isEmpty);
        if (!buffer.isEmpty() && returnSide != null) {
            giveBackAttempts++;
            BlockPos target = worldPosition.relative(returnSide);
            if (level.isLoaded(target) && level.getBlockEntity(target) instanceof PatternProviderBlockEntity) {
                IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, target, returnSide.getOpposite());
                if (items != null) {
                    boolean moved = push(items);
                    changed |= moved;
                    if (!moved) {
                        giveBackWait = GIVE_BACK_RETRY_TICKS - 1;
                    }
                }
            }
        }
        if (changed) {
            setChanged();
        }
    }

    /**
     * Rend le liquide des cases a liquide de la grille au fournisseur de la face de retour, qui le verse au reseau. Ce qu'il ne prend pas est
     * perdu : un liquide ne devient jamais un seau.
     */
    private void giveFluidsBack() {
        IFluidHandler fluids = null;
        if (level != null && returnSide != null) {
            BlockPos target = worldPosition.relative(returnSide);
            if (level.isLoaded(target) && level.getBlockEntity(target) instanceof PatternProviderBlockEntity) {
                fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, target, returnSide.getOpposite());
            }
        }
        for (FluidStack fluid : GridCraft.fluidsOf(grid, gridFluids)) {
            int stored = fluids == null ? 0 : fluids.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
            if (stored < fluid.getAmount()) {
                LOGGER.warn("Assembleur moleculaire : {} mB de {} ne rentrent plus dans le reseau et sont perdus", fluid.getAmount() - stored,
                        fluid.getHoverName().getString());
            }
        }
    }

    private boolean push(IItemHandler items) {
        boolean changed = false;
        for (ListIterator<ItemStack> it = buffer.listIterator(); it.hasNext(); ) {
            ItemStack stack = it.next();
            ItemStack left = ItemHandlerHelper.insertItem(items, stack.copy(), false);
            if (left.isEmpty()) {
                it.remove();
                changed = true;
            } else {
                if (left.getCount() != stack.getCount()) {
                    it.set(left);
                    changed = true;
                }
                break;
            }
        }
        return changed;
    }

    private void setLit(boolean lit) {
        BlockState state = getBlockState();
        if (state.hasProperty(MachineBlock.LIT) && state.getValue(MachineBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    // l'apercu ne se sauvegarde pas : au chargement, la recette n'est pas lisible (le monde n'est pas la), le premier tick le recalcule
    private void refreshPreview() {
        previewStale = false;
        preview = grid.isEmpty() ? ItemStack.EMPTY : GridCraft.preview(level, grid);
        sendUpdate();
    }

    /** Sauvegarde, et previent le client de l'apercu : seulement a l'acceptation, a la fin d'une fabrication et au chargement. */
    private void sendUpdate() {
        setChanged();
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            updatesSent++;
        }
    }

    // --- Interface ---

    @Override
    public IItemHandlerModifiable guiItems() {
        return guiItems;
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
            case PROGRESS -> progress();
            case MAX_PROGRESS -> craftTicks();
            default -> 0;
        };
    }

    @Override
    public GuiPanel guiPanel() {
        return GuiPanel.ASSEMBLER;
    }

    /**
     * Les 19 cases de l'ecran. {@code MachineMenu.quickMoveStack} modifie la pile d'une case <em>en place</em>, puis la vide ou la marque, sans
     * jamais passer par {@code extractItem} ; le client, lui, ecrit ce que le serveur lui envoie par {@code setStackInSlot}. Une copie, ou
     * une ecriture sans effet, dupliquerait donc le tampon : ses cases sont ses piles vivantes.
     * <ul>
     * <li>0 a 8, la grille : en lecture seule ({@code getStackInSlot} rend une copie, {@code extractItem} rend vide, {@code insertItem}
     * refuse, donc {@code mayPickup} est faux). Le client y ecrit son affichage, le serveur ignore toute ecriture ;</li>
     * <li>9 a 17, les 9 premieres piles du tampon : extraction seule. {@code setStackInSlot} ecrit dans le tampon ; une pile videe reste en
     * place (vide), le tick la retire. Les cases gardent ainsi leur numero le temps d'un clic : la boucle du Maj-clic de
     * {@code AbstractContainerMenu.clicked} rejoue {@code quickMoveStack} tant que la case contient le meme objet que celui qu'elle vient de
     * deplacer ; si le tampon se decalait tout de suite, la pile suivante du meme objet glisserait dans la case et partirait aussi ;</li>
     * <li>18, l'amelioration de vitesse, 8 au plus.</li>
     * </ul>
     */
    private final class GuiItems implements IItemHandlerModifiable, SlotChangeListener {
        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            if (slot >= 0 && slot < GRID_SLOTS) {
                return slot < grid.size() ? grid.get(slot).copy() : ItemStack.EMPTY;
            }
            if (isBufferSlot(slot)) {
                int index = slot - GRID_SLOTS;
                return index < buffer.size() ? buffer.get(index) : ItemStack.EMPTY;
            }
            return slot == UPGRADE_SLOT ? upgrades.getStackInSlot(0) : ItemStack.EMPTY;
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (slot >= 0 && slot < GRID_SLOTS) {
                if (level != null && level.isClientSide) {
                    while (grid.size() <= slot) {
                        grid.add(ItemStack.EMPTY);
                    }
                    grid.set(slot, stack.copy());
                }
            } else if (isBufferSlot(slot)) {
                int index = slot - GRID_SLOTS;
                if (index >= buffer.size()) {
                    if (stack.isEmpty()) {
                        return;
                    }
                    while (buffer.size() < index) {
                        buffer.add(ItemStack.EMPTY);
                    }
                    buffer.add(stack);
                } else {
                    buffer.set(index, stack);
                }
                setChanged();
            } else if (slot == UPGRADE_SLOT) {
                upgrades.setStackInSlot(0, stack);
            }
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot == UPGRADE_SLOT ? upgrades.insertItem(0, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0) {
                return ItemStack.EMPTY;
            }
            if (slot == UPGRADE_SLOT) {
                return upgrades.extractItem(0, amount, simulate);
            }
            if (!isBufferSlot(slot) || slot - GRID_SLOTS >= buffer.size()) {
                return ItemStack.EMPTY;
            }
            int index = slot - GRID_SLOTS;
            ItemStack stack = buffer.get(index);
            if (stack.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int taken = Math.min(amount, stack.getCount());
            ItemStack out = stack.copyWithCount(taken);
            if (!simulate) {
                if (taken >= stack.getCount()) {
                    buffer.set(index, ItemStack.EMPTY);
                } else {
                    stack.shrink(taken);
                }
                setChanged();
            }
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == UPGRADE_SLOT ? UpgradeMath.MAX_UPGRADES : 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == UPGRADE_SLOT && upgrades.isItemValid(0, stack);
        }

        // MachineMenu modifie la pile en place puis marque la case : le tampon et la grille doivent se sauvegarder
        @Override
        public void slotChanged(int slot) {
            setChanged();
        }

        private static boolean isBufferSlot(int slot) {
            return slot >= GRID_SLOTS && slot < GRID_SLOTS + BUFFER_VIEW;
        }
    }

    // --- Casse ---

    /**
     * La grille, le tampon et l'amelioration sont de vrais objets : ils tombent avec le bloc (l'energie, elle, suit l'objet). Le seau d'une
     * case a liquide n'est qu'un modele : il ne tombe pas, son liquide revient au fournisseur s'il est encore la, sinon il est perdu.
     */
    @Override
    public void dropContents(Level level, BlockPos pos) {
        giveFluidsBack();
        for (int i = 0; i < grid.size(); i++) {
            grid.set(i, GridCraft.takesFluid(gridFluids, i) ? ItemStack.EMPTY : grid.get(i));
        }
        for (List<ItemStack> stacks : List.of(grid, buffer, List.of(upgrades.getStackInSlot(0)))) {
            for (ItemStack stack : stacks) {
                if (!stack.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
                }
            }
        }
        grid.clear();
        gridFluids = 0;
        buffer.clear();
        upgrades.setStackInSlot(0, ItemStack.EMPTY);
        progress = 0;
        preview = ItemStack.EMPTY;
    }

    // --- Synchronisation avec le client : l'apercu seulement ---

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        // toujours ecrit, meme vide : le client ignore un paquet dont le tag est vide, et ne saurait jamais que la fabrication est finie
        tag.put(PREVIEW, StackLists.writeOne(preview, registries.createSerializationContext(NbtOps.INSTANCE)));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // le client ne lit que l'apercu : la grille et le tampon qu'il montre sont ceux de ses cases (envoyees par le menu), pas du NBT
    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        readPreview(tag, registries);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        readPreview(packet.getTag(), registries);
    }

    private void readPreview(CompoundTag tag, HolderLookup.Provider registries) {
        preview = StackLists.readOne(tag, PREVIEW, registries.createSerializationContext(NbtOps.INSTANCE));
    }

    // --- Sauvegarde ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        tag.put(GRID, StackLists.write(grid, ops));
        if (gridFluids != 0) {
            tag.putInt(GRID_FLUIDS, gridFluids);
        }
        tag.put(BUFFER, StackLists.write(buffer.stream().filter(stack -> !stack.isEmpty()).toList(), ops));
        tag.putInt(PROGRESS, progress());
        if (returnSide != null) {
            tag.putString(RETURN, returnSide.getName());
        }
        tag.put(UPGRADE, StackLists.writeOne(upgrades.getStackInSlot(0), ops));
    }

    /**
     * Relit la grille, le tampon, la progression, la face de retour et l'amelioration, pile par pile : un objet qui ne se lit plus (mod absent)
     * est ecarte et signale, jamais le reste. Une grille garde ses cases vides, a leur place : la forme de la recette en depend ; si une case n'est
     * pas lisible, la grille n'est pas fabriquee (une case en moins pourrait donner une autre recette) et ce qu'on en lit va au tampon.
     */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        grid.clear();
        buffer.clear();
        boolean whole = StackLists.read(tag.getList(GRID, Tag.TAG_COMPOUND), ops, grid, true);
        StackLists.read(tag.getList(BUFFER, Tag.TAG_COMPOUND), ops, buffer, false);
        // un assembleur d'avant les liquides n'en a pas
        gridFluids = tag.getInt(GRID_FLUIDS);
        if (!whole) {
            LOGGER.error("La grille de l'assembleur moleculaire n'est pas lisible en entier : ses objets lisibles vont au tampon");
            for (int i = 0; i < grid.size(); i++) {
                if (!grid.get(i).isEmpty() && !GridCraft.takesFluid(gridFluids, i)) {
                    buffer.add(grid.get(i)); // le seau d'une case a liquide n'est qu'un modele : il ne passe jamais au tampon
                }
            }
            grid.clear();
            gridFluids = 0;
        }
        progress = grid.isEmpty() ? 0 : Math.max(0, tag.getInt(PROGRESS));
        returnSide = tag.contains(RETURN, Tag.TAG_STRING) ? Direction.byName(tag.getString(RETURN)) : null;
        upgrades.setStackInSlot(0, StackLists.readOne(tag, UPGRADE, ops));
        preview = ItemStack.EMPTY;
        previewStale = !grid.isEmpty();
    }
}

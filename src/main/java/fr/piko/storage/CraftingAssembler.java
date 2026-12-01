package fr.piko.storage;

import com.mojang.logging.LogUtils;
import fr.piko.api.energy.EnergyBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;

/**
 * Assembleur d'un processeur de fabrication : l'executant que toutes les taches du reseau se partagent. Il garde au plus
 * {@link CraftingProcessorBlockEntity#ASSEMBLER_SLOTS} operations (une en cours, une en attente) ; leurs ingredients lui
 * appartiennent des qu'elles sont confiees, et il les sauvegarde. Le resultat et les restes passent par un tampon, vide
 * par le reseau (donc propose d'abord aux taches qui l'attendent) ; ce qui n'entre pas y reste, rien ne tombe au sol.
 */
final class CraftingAssembler {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Runnable onChanged;
    // une operation a faire : les objets modeles du motif, que la tache a retires de sa memoire, et les cases qui ont recu un liquide a la
    // place de leur seau (le seau n'y est qu'un modele : il ne sort jamais de l'assembleur, son liquide revient au reseau)
    private record Craft(List<ItemStack> grid, int fluidCells) {}

    // les operations a faire, la premiere est en cours
    private final List<Craft> queue = new ArrayList<>();
    private final List<ItemStack> buffer = new ArrayList<>();
    private int progress;

    CraftingAssembler(Runnable onChanged) {
        this.onChanged = onChanged;
    }

    boolean isFull() {
        return queue.size() >= CraftingProcessorBlockEntity.ASSEMBLER_SLOTS;
    }

    /** Vrai tant que le tampon de sortie n'est pas vide. */
    boolean hasOutput() {
        return !buffer.isEmpty();
    }

    /** Avancement de la fabrication en cours, en ticks ; 0 sans operation. */
    int progress() {
        return queue.isEmpty() ? 0 : progress;
    }

    /** Prend une operation de ce motif : l'assembleur devient proprietaire de ses ingredients, la grille entiere du motif et ses liquides. */
    void push(CraftingPattern pattern) {
        List<ItemStack> grid = new ArrayList<>();
        for (ItemStack cell : pattern.grid()) {
            grid.add(cell.copy());
        }
        queue.add(new Craft(grid, pattern.fluidCells()));
        onChanged.run();
    }

    /**
     * Un tick : la fabrication en cours avance si l'energie suffit, et le tampon se vide dans le reseau (cherche seulement
     * si le tampon n'est pas vide). Renvoie vrai si l'assembleur travaille, pour allumer le bloc.
     */
    boolean tick(Level level, EnergyBuffer energy, Supplier<StorageNetwork> network) {
        boolean working = !queue.isEmpty() && energy.getEnergyStored() >= CraftingProcessorBlockEntity.ENERGY_PER_CRAFT;
        if (working) {
            if (++progress >= CraftingProcessorBlockEntity.TICKS_PER_CRAFT) {
                progress = 0;
                craftFirst(level, energy, network);
            }
            onChanged.run();
        } else if (queue.isEmpty() && progress != 0) {
            progress = 0;
            onChanged.run();
        }
        if (!buffer.isEmpty()) {
            drain(network.get());
        }
        return working;
    }

    /**
     * Fabrique la tete de file : le resultat et les restes vont au tampon ; si la recette n'existe plus, c'est la grille qui y va, et le
     * liquide de ses cases a liquide revient au reseau.
     */
    private void craftFirst(Level level, EnergyBuffer energy, Supplier<StorageNetwork> network) {
        Craft craft = queue.removeFirst();
        GridCraft.Outcome outcome = GridCraft.craft(level, craft.grid(), craft.fluidCells());
        if (outcome.crafted()) {
            energy.forceExtract(CraftingProcessorBlockEntity.ENERGY_PER_CRAFT);
        } else {
            giveFluidsBack(network.get(), craft, false);
        }
        outcome.stacks().forEach(this::store);
        onChanged.run();
    }

    /**
     * Rend au reseau le liquide des cases a liquide d'une operation qui ne se fabrique pas. Ce que le reseau ne prend pas est perdu : un
     * liquide ne devient jamais un seau. {@code toStorage} : droit aux disques, sans passer par les taches (une grille abandonnee a la casse).
     */
    private static void giveFluidsBack(@Nullable StorageNetwork network, Craft craft, boolean toStorage) {
        for (FluidStack fluid : GridCraft.fluidsOf(craft.grid(), craft.fluidCells())) {
            int stored = network == null ? 0 : toStorage ? network.insertFluidToStorage(fluid, false) : network.insertFluid(fluid, false);
            if (stored < fluid.getAmount()) {
                LOGGER.warn("Assembleur du processeur : {} mB de {} ne rentrent plus dans le reseau et sont perdus", fluid.getAmount() - stored,
                        fluid.getHoverName().getString());
            }
        }
    }

    private void store(ItemStack stack) {
        if (!stack.isEmpty()) {
            buffer.add(stack);
        }
    }

    /** Propose le tampon au reseau, interception comprise ; ce qui n'entre pas reste dans le tampon. */
    private void drain(@Nullable StorageNetwork network) {
        if (network == null) {
            return;
        }
        boolean changed = false;
        for (ListIterator<ItemStack> it = buffer.listIterator(); it.hasNext(); ) {
            ItemStack stack = it.next();
            ItemStack left = network.insert(stack, false);
            if (left.isEmpty()) {
                it.remove();
                changed = true;
            } else if (left.getCount() != stack.getCount()) {
                it.set(left);
                changed = true;
            }
        }
        if (changed) {
            onChanged.run();
        }
    }

    /**
     * Rend au reseau tout ce que l'assembleur garde, a la casse du bloc. Le tampon, ce sont des resultats : il passe par
     * l'interception ({@link StorageNetwork#insert}), donc une tache d'un autre processeur qui les attend les recoit ; l'unite qui
     * casse n'est plus au registre, ses propres taches n'y prennent rien. Les operations en attente sont des ingredients bruts,
     * que rien n'attend : ils vont droit au stockage. Elles sont abandonnees, une grille n'est jamais fabriquee avec des cases en
     * moins. Ce qui n'entre pas reste dans le tampon. Renvoie vrai si quelque chose a bouge.
     */
    boolean pourInto(StorageNetwork network) {
        boolean changed = !queue.isEmpty();
        for (ListIterator<ItemStack> it = buffer.listIterator(); it.hasNext(); ) {
            ItemStack stack = it.next();
            ItemStack left = network.insert(stack.copy(), false);
            if (left.isEmpty()) {
                it.remove();
                changed = true;
            } else if (left.getCount() != stack.getCount()) {
                it.set(left);
                changed = true;
            }
        }
        for (Craft craft : queue) {
            for (int i = 0; i < craft.grid().size(); i++) {
                // ce qui ne rentre pas rejoint le tampon, pour tomber avec les motifs ; un seau de case a liquide n'est qu'un modele
                if (!GridCraft.takesFluid(craft.fluidCells(), i)) {
                    store(network.insertToStorage(craft.grid().get(i).copy(), false));
                }
            }
            giveFluidsBack(network, craft, true);
        }
        queue.clear();
        progress = 0;
        if (changed) {
            onChanged.run();
        }
        return changed;
    }

    /**
     * Fait tomber tout ce que l'assembleur garde (le bloc est retire) et le vide : ces objets sont dans la machine. Le seau d'une case a
     * liquide ne tombe pas : ce n'est qu'un modele, son liquide est perdu ({@link #pourInto} l'a deja rendu quand le reseau etait la).
     */
    void dropAll(Level level, BlockPos pos) {
        for (Craft craft : queue) {
            for (int i = 0; i < craft.grid().size(); i++) {
                if (!GridCraft.takesFluid(craft.fluidCells(), i)) {
                    Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), craft.grid().get(i));
                }
            }
        }
        buffer.forEach(stack -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack));
        queue.clear();
        buffer.clear();
        progress = 0;
    }

    void save(CompoundTag tag, RegistryOps<Tag> ops) {
        ListTag crafts = new ListTag();
        for (Craft craft : queue) {
            CompoundTag entry = new CompoundTag();
            entry.put("grid", StackLists.write(craft.grid(), ops));
            if (craft.fluidCells() != 0) {
                entry.putInt("fluid_cells", craft.fluidCells());
            }
            crafts.add(entry);
        }
        tag.put("assembler", crafts);
        tag.put("output", StackLists.write(buffer, ops));
        tag.putInt("progress", progress);
    }

    /**
     * Remplace la file, le tampon et l'avancement par ceux du NBT. Un objet qui ne se lit plus (mod absent...) est ecarte
     * et signale, jamais le reste. Une grille garde ses cases vides, a leur place : la forme de la recette en depend. Si une
     * case n'est pas lisible, la grille n'est pas fabriquee (une case en moins pourrait donner une autre recette) : ce qu'on
     * en lit va au tampon, sans les seaux de ses cases a liquide (des modeles : leur liquide est perdu). Une operation d'avant les
     * liquides n'a pas de cases a liquide.
     */
    void load(CompoundTag tag, RegistryOps<Tag> ops) {
        queue.clear();
        buffer.clear();
        progress = Math.max(0, tag.getInt("progress"));
        for (Tag element : tag.getList("assembler", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            List<ItemStack> grid = new ArrayList<>();
            boolean whole = StackLists.read(entry.getList("grid", Tag.TAG_COMPOUND), ops, grid, true);
            int fluidCells = entry.getInt("fluid_cells");
            if (whole) {
                queue.add(new Craft(grid, fluidCells));
            } else {
                LOGGER.error("Une operation de l'assembleur n'est pas lisible en entier : ses objets lisibles vont au tampon");
                for (int i = 0; i < grid.size(); i++) {
                    if (!GridCraft.takesFluid(fluidCells, i)) {
                        store(grid.get(i));
                    }
                }
            }
        }
        StackLists.read(tag.getList("output", Tag.TAG_COMPOUND), ops, buffer, false);
    }
}

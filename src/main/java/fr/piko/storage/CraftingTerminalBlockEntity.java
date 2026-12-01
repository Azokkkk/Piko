package fr.piko.storage;

import com.mojang.logging.LogUtils;
import fr.piko.registry.PikoBlockEntities;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.slf4j.Logger;

/**
 * Ce que garde un terminal de fabrication : sa grille 3 x 3, qui reste dans le bloc quand le joueur ferme l'ecran, et la derniere recette
 * qu'il a fabriquee (non sauvegardee). Le resultat n'est pas ici : le menu le recalcule quand {@link #revision()} change.
 */
public class CraftingTerminalBlockEntity extends BlockEntity implements CraftingGridHost {
    private static final String GRID = "grid";
    private static final Logger LOGGER = LogUtils.getLogger();

    private int revision;
    /** Vrai pendant {@link #replaceGrid} : les neuf cases changent d'un coup, la revision ne monte qu'a la fin. */
    private boolean replacing;
    /** La derniere recette fabriquee ici, essayee en premier par la recherche (apercu comme fabrication) ; perdue au rechargement. */
    @Nullable
    private RecipeHolder<?> lastRecipe;
    /** Neuf cases de piles normales. Tout changement fait monter la revision : les menus ouverts sur ce bloc recalculent leur resultat. */
    private final ItemStackHandler grid = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            if (!replacing) {
                revision++;
                setChanged();
            }
        }
    };

    public CraftingTerminalBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.CRAFTING_TERMINAL.get(), pos, state);
    }

    @Override
    public ItemStackHandler grid() {
        return grid;
    }

    /** Augmente a chaque changement de la grille : de quoi savoir, sans comparer ses neuf cases, que le resultat est a recalculer. */
    @Override
    public int revision() {
        return revision;
    }

    /**
     * La derniere recette que la boucle de fabrication a trouvee, ou {@code null} : la recherche l'essaie en premier, comme le fait le
     * vanilla pour une grille qui va a deux recettes. L'apercu du menu et la fabrication la lisent tous deux, pour montrer ce qui sera fabrique.
     * Elle est oubliee quand les recettes ont ete rechargees : le gestionnaire ne la connait plus (ou en a une autre sous le meme nom).
     */
    @Nullable
    @Override
    public RecipeHolder<?> lastRecipe() {
        // une recette que le gestionnaire ne connait plus (rechargement des recettes) ne sert plus : on l'oublie
        if (level != null) {
            lastRecipe = CraftingGridHost.stillKnown(level, lastRecipe);
        }
        return lastRecipe;
    }

    /** Garde la recette que la boucle vient de fabriquer ; l'appelant change la grille juste apres ({@link #replaceGrid}), ce qui fait monter la revision. */
    @Override
    public void rememberRecipe(@Nullable RecipeHolder<?> recipe) {
        lastRecipe = recipe;
    }

    /** Remplace les neuf cases d'un coup (la fin d'une boucle de fabrication) : la revision ne monte qu'une fois, et le bloc n'est marque qu'une fois. */
    @Override
    public void replaceGrid(List<ItemStack> cells) {
        replacing = true;
        try {
            for (int i = 0; i < SLOTS; i++) {
                grid.setStackInSlot(i, i < cells.size() ? cells.get(i) : ItemStack.EMPTY);
            }
        } finally {
            replacing = false;
        }
        revision++;
        setChanged();
    }

    /** Une pile de la grille changee sur place : la revision monte et le bloc est marque a sauver. */
    @Override
    public void gridTouched() {
        revision++;
        setChanged();
    }

    /** Laisse tomber la grille (le bloc change) ; elle est vide ensuite, rien ne tombe deux fois. */
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < SLOTS; i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), grid.getStackInSlot(i));
            grid.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put(GRID, StackLists.write(gridStacks(), registries.createSerializationContext(NbtOps.INSTANCE)));
    }

    /**
     * Relit la grille, pile par pile : une pile qui ne se lit plus (objet d'un mod absent) est ecartee et signalee, jamais le reste, et sa
     * case reste vide : les autres piles gardent leur place, car dans une grille de fabrication la place est la recette. Au-dela de la
     * neuvieme case (un tag ecrit a la main), il n'y a plus de place : ces piles sont ecartees et signalees de la meme facon.
     */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        RegistryOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        List<ItemStack> read = new ArrayList<>(SLOTS);
        StackLists.read(tag.getList(GRID, Tag.TAG_COMPOUND), ops, read, true);
        for (int i = SLOTS; i < read.size(); i++) {
            if (!read.get(i).isEmpty()) {
                LOGGER.error("La grille du terminal de fabrication n'a que {} cases : la pile {} de son tag est ecartee ({})", SLOTS, i, read.get(i));
            }
        }
        for (int i = 0; i < SLOTS; i++) {
            grid.setStackInSlot(i, i < read.size() ? read.get(i) : ItemStack.EMPTY);
        }
    }
}

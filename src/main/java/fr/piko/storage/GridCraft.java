package fr.piko.storage;

import fr.piko.registry.PikoRecipeTypes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * La fabrication d'une grille 3 x 3, partagee par les deux assembleurs : celui du processeur ({@link CraftingAssembler}) et l'assembleur
 * moleculaire. Elle ne touche ni a l'energie ni au temps : l'appelant les paie, et range ce que la grille rend.
 */
final class GridCraft {
    private GridCraft() {}

    /**
     * Ce que rend une fabrication, sans jamais de pile vide. {@code crafted} est vrai si la grille avait une recette ; alors {@code stacks} donne
     * le resultat, puis les restes de la recette (un seau vide, un pot...), puis le surplus des cases (une recette ne prend qu'un objet par case :
     * ce qu'un motif y met en plus, et tout ce qui est au-dela de la neuvieme case, lui revient). Sans recette, {@code crafted} est faux et
     * {@code stacks} est la grille telle qu'on l'a donnee, sans ses cases vides.
     */
    record Outcome(boolean crafted, List<ItemStack> stacks) {}

    /**
     * La recette d'une grille : celle d'ingenierie d'abord, puis celle d'etabli. C'est la seule recherche : l'apercu ({@link #preview}), la
     * fabrication des assembleurs ({@link #craft}), les motifs ({@link CraftingPattern#recipe}) et celle du terminal de fabrication passent par elle,
     * si bien que l'apercu est ce que le clic fabrique. {@code last} : la derniere recette trouvee pour cette grille, essayee en premier
     * par le gestionnaire de recettes (elle n'est retenue que si elle est du type cherche), ou {@code null}.
     */
    static Optional<RecipeHolder<? extends Recipe<CraftingInput>>> find(Level level, CraftingInput input, @Nullable RecipeHolder<?> last) {
        RecipeManager recipes = level.getRecipeManager();
        Optional<RecipeHolder<? extends Recipe<CraftingInput>>> found = recipes
                .getRecipeFor(PikoRecipeTypes.ENGINEERING.get(), input, level, ofType(last, PikoRecipeTypes.ENGINEERING.get()))
                .map(holder -> holder);
        if (found.isEmpty()) {
            found = recipes.getRecipeFor(RecipeType.CRAFTING, input, level, ofType(last, RecipeType.CRAFTING)).map(holder -> holder);
        }
        return found;
    }

    /** La derniere recette si elle est de ce type, sinon {@code null} : le gestionnaire de recettes la veut du type qu'il cherche. */
    @Nullable
    @SuppressWarnings("unchecked")
    private static <T extends Recipe<CraftingInput>> RecipeHolder<T> ofType(@Nullable RecipeHolder<?> last, RecipeType<T> type) {
        return last != null && last.value().getType() == type ? (RecipeHolder<T>) last : null;
    }

    /** Fabrique la grille : rien n'est consomme, l'appelant remplace la grille par {@link Outcome#stacks()}. */
    static Outcome craft(Level level, List<ItemStack> grid) {
        return craft(level, grid, 0);
    }

    /**
     * Fabrique la grille dont les cases de {@code fluidCells} ({@code 1 << i} pour la case {@code i}) ont recu un liquide du reseau a la place de
     * leur seau : le seau plein n'y est pose que le temps de la recette, et ce qu'elle rend dans ces cases (le seau vide) est efface. Aucun seau
     * ne nait d'un liquide. Sans recette, la grille revient sans ses seaux poses : l'appelant rend leur liquide ({@link #fluidsOf}).
     */
    static Outcome craft(Level level, List<ItemStack> grid, int fluidCells) {
        CraftingInput.Positioned positioned = positioned(grid);
        CraftingInput input = positioned.input();
        Optional<RecipeHolder<? extends Recipe<CraftingInput>>> recipe = find(level, input, null);
        ItemStack result = recipe.map(found -> found.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        if (result.isEmpty()) {
            List<ItemStack> back = new ArrayList<>();
            for (int i = 0; i < grid.size(); i++) {
                if (!grid.get(i).isEmpty() && !takesFluid(fluidCells, i)) {
                    back.add(grid.get(i));
                }
            }
            return new Outcome(false, back);
        }
        List<ItemStack> stacks = new ArrayList<>();
        stacks.add(result);
        NonNullList<ItemStack> remainders = recipe.get().value().getRemainingItems(input);
        // les restes des cases qui ont pris un liquide : le seau pose pour la recette n'existe pas, il ne rend rien
        boolean[] cleared = new boolean[remainders.size()];
        for (int i = 0; i < 9; i++) {
            int index = remainderIndex(positioned, i);
            if (takesFluid(fluidCells, i) && index >= 0 && index < cleared.length) {
                cleared[index] = true;
            }
        }
        for (int i = 0; i < remainders.size(); i++) {
            if (!remainders.get(i).isEmpty() && !cleared[i]) {
                stacks.add(remainders.get(i));
            }
        }
        for (int i = 0; i < grid.size(); i++) {
            ItemStack cell = grid.get(i);
            int left = i < 9 ? cell.getCount() - 1 : cell.getCount();
            if (left > 0) {
                stacks.add(cell.copyWithCount(left));
            }
        }
        return new Outcome(true, stacks);
    }

    /** La case {@code i} a-t-elle pris un liquide a la place de son seau ? Seules les 9 cases de la recette le peuvent. */
    static boolean takesFluid(int fluidCells, int i) {
        return i >= 0 && i < 9 && (fluidCells & (1 << i)) != 0;
    }

    /** Les liquides que portent les seaux poses dans les cases de {@code fluidCells} : ce qu'il faut rendre au reseau si la grille ne se fabrique pas. */
    static List<FluidStack> fluidsOf(List<ItemStack> grid, int fluidCells) {
        List<FluidStack> out = new ArrayList<>();
        for (int i = 0; i < Math.min(9, grid.size()); i++) {
            FluidStack fluid = takesFluid(fluidCells, i) ? BucketFluids.fluidOf(grid.get(i)) : FluidStack.EMPTY;
            if (!fluid.isEmpty()) {
                out.add(fluid);
            }
        }
        return out;
    }

    /**
     * La place, dans les restes de la recette, de la case {@code i} de la grille 3 x 3 : la recette ne voit que le rectangle des cases
     * occupees ({@link CraftingInput#ofPositioned}). -1 si la case est hors de ce rectangle.
     */
    static int remainderIndex(CraftingInput.Positioned positioned, int i) {
        int x = i % 3 - positioned.left();
        int y = i / 3 - positioned.top();
        CraftingInput input = positioned.input();
        return x >= 0 && x < input.width() && y >= 0 && y < input.height() ? y * input.width() + x : -1;
    }

    /** Le resultat de la grille, sans rien consommer ; vide si elle n'a pas de recette. */
    static ItemStack preview(Level level, List<ItemStack> grid) {
        return preview(level, grid, null, recipe -> true).result();
    }

    /**
     * Ce que montre un apercu : le resultat (vide sans recette), et la recette trouvee mais refusee ({@code refusedRecipe}, {@code null} si
     * aucune) : l'appelant la garde, pour ne reposer que la question du droit tant que la grille ne change pas.
     */
    record Preview(ItemStack result, @Nullable RecipeHolder<?> refusedRecipe) {
        boolean refused() {
            return refusedRecipe != null;
        }
    }

    /**
     * Le resultat de la grille quand la derniere recette trouvee est {@code last}, et seulement si {@code allowed} accepte la recette trouvee
     * (une recette refusee ne donne rien, comme l'etabli vanilla avec {@code doLimitedCrafting}). L'apercu du terminal de fabrication passe la
     * recette que sa boucle garde et la meme question qu'elle : l'apercu est toujours ce que le clic fabrique, meme quand la grille va a
     * deux recettes.
     */
    static Preview preview(Level level, List<ItemStack> grid, @Nullable RecipeHolder<?> last, Predicate<RecipeHolder<?>> allowed) {
        CraftingInput input = input(grid);
        Optional<RecipeHolder<? extends Recipe<CraftingInput>>> found = find(level, input, last);
        if (found.isEmpty()) {
            return new Preview(ItemStack.EMPTY, null);
        }
        if (!allowed.test(found.get())) {
            return new Preview(ItemStack.EMPTY, found.get());
        }
        return new Preview(found.get().value().assemble(input, level.registryAccess()), null);
    }

    // les neuf premieres cases, dans l'ordre ; une grille plus courte est completee de cases vides
    static CraftingInput input(List<ItemStack> grid) {
        return positioned(grid).input();
    }

    // la meme entree, avec la place de son rectangle dans la grille : de quoi relier un reste de la recette a sa case
    static CraftingInput.Positioned positioned(List<ItemStack> grid) {
        List<ItemStack> cells = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            cells.add(i < grid.size() ? grid.get(i) : ItemStack.EMPTY);
        }
        return CraftingInput.ofPositioned(3, 3, cells);
    }
}

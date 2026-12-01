package fr.piko.storage;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Ce qui porte la grille 3 x 3 d'un terminal de fabrication : le bloc ({@link CraftingTerminalBlockEntity}) ou l'objet tenu
 * ({@link HeldCraftingGrid}). Le menu, sa boucle de fabrication ({@link TerminalCrafting}) et le « + » de JEI ne voient que ce contrat.
 */
public interface CraftingGridHost {
    int SLOTS = 9;

    /** Les neuf cases ; tout changement fait monter {@link #revision()}. */
    ItemStackHandler grid();

    /** Augmente a chaque changement de la grille : de quoi savoir, sans comparer ses neuf cases, que le resultat est a recalculer. */
    int revision();

    /**
     * Une pile de la grille a change sur place, sans passer par le gestionnaire (le sac du vanilla prend ou rend son contenu, puis le menu
     * appelle {@code slot.setChanged()}) : la revision monte et la grille est enregistree, comme pour un changement du gestionnaire.
     */
    void gridTouched();

    /** Les neuf cases, vides comprises, dans l'ordre : ce que {@link GridCraft} lit. Les piles sont celles de la grille, pas des copies. */
    default List<ItemStack> gridStacks() {
        List<ItemStack> stacks = new ArrayList<>(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            stacks.add(grid().getStackInSlot(i));
        }
        return stacks;
    }

    /** La derniere recette que la boucle a fabriquee, essayee en premier par la recherche ; {@code null} si elle n'est plus connue. */
    @Nullable
    RecipeHolder<?> lastRecipe();

    /** Garde la recette que la boucle vient de fabriquer ; l'appelant change la grille juste apres ({@link #replaceGrid}). */
    void rememberRecipe(@Nullable RecipeHolder<?> recipe);

    /** Remplace les neuf cases d'un coup : la revision ne monte qu'une fois, et la grille n'est ecrite qu'une fois. */
    void replaceGrid(List<ItemStack> cells);

    /**
     * Cette pile peut-elle entrer dans la grille ? Le bloc accepte tout : il jette sa grille quand on le casse, il n'emboite rien. L'objet tenu
     * refuse ce qui peut porter un contenu a son tour ({@link HeldCraftingGrid#accepts}). Tout ce qui ecrit une pile neuve dans la grille
     * (le « + » de JEI, la recharge de la boucle de fabrication) le demande ici ; le clic passe par la case du menu, qui pose la meme question.
     */
    default boolean mayHold(ItemStack stack) {
        return true;
    }

    /**
     * La recette si le gestionnaire du monde la connait toujours sous ce nom (la meme instance), sinon {@code null} : apres un rechargement des
     * recettes, une recette gardee n'est plus la bonne, ou n'existe plus.
     */
    @Nullable
    static RecipeHolder<?> stillKnown(Level level, @Nullable RecipeHolder<?> recipe) {
        if (recipe == null || !level.getRecipeManager().byKey(recipe.id()).map(current -> current == recipe).orElse(false)) {
            return null;
        }
        return recipe;
    }
}

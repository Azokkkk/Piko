package fr.piko.storage;

import fr.piko.registry.PikoDataComponents;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * La grille 3 x 3 rangee dans le terminal de fabrication sans fil ({@link PikoDataComponents#CRAFTING_GRID}), cote serveur. Elle capture a
 * la construction l'instance de la pile portee, et ne lit et n'ecrit que sur elle, jamais sur ce qui occupe la case ensuite (K1, comme le
 * {@code StackDependentSupplier} d'AE2) : une autre pile du meme objet arrivee dans la case (echange de main force, {@code pickSlot}, mod de
 * tri, case d'accessoire changee par un autre mod) ne recoit rien, et l'objet d'origine garde toujours la grille a jour. Chaque changement est ecrit tout de suite sur l'objet : rien
 * n'attend la fermeture du menu, ce qui ne se perd pas ne peut pas non plus se doubler.
 * <p>
 * Elle ne prend pas tout ({@link #accepts}) : le terminal entre dans une boite de Shulker, donc la grille ne doit pas pouvoir y ranger une
 * boite, ni un terminal, ni un conteneur charge : la chaine boite, terminal, boite, terminal... s'arrete a boite, terminal, objet ordinaire. Une grille deja chargee
 * d'une pile refusee (une donnee d'avant la regle, une commande) s'ouvre telle quelle : la pile peut en sortir, elle n'y rentre plus.
 * <p>
 * Un sac du vanilla (objet ordinaire pour la grille) y entre, et peut recevoir un terminal sur place, clic droit avec le terminal au curseur :
 * c'est le terminal qui refuse, tant que sa propre grille porte quelque chose ({@link WirelessCraftingTerminalItem#canFitInsideContainerItems(ItemStack)}).
 */
final class HeldCraftingGrid implements CraftingGridHost {
    private final Player player;
    private final ItemStack stack;
    private int revision;
    /** Vrai pendant {@link #replaceGrid} : les neuf cases changent d'un coup, la revision monte et l'objet est ecrit une fois, a la fin. */
    private boolean replacing;
    /** La derniere recette fabriquee par cette grille ; non sauvegardee, oubliee si les recettes sont rechargees. */
    @Nullable
    private RecipeHolder<?> lastRecipe;
    private final ItemStackHandler grid;

    /**
     * La grille de {@code stack}, la pile meme qui porte le terminal (lue a son emplacement, {@link TerminalLocator#get}, case d'inventaire
     * ou accessoire) : c'est cette instance qui est capturee, et la seule qui recevra la grille.
     */
    HeldCraftingGrid(Player player, ItemStack stack) {
        this.player = player;
        this.stack = stack;
        NonNullList<ItemStack> cells = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        ItemContainerContents stored = stack.get(PikoDataComponents.CRAFTING_GRID.get());
        if (stored != null) {
            stored.copyInto(cells);
        }
        this.grid = new ItemStackHandler(cells) {
            @Override
            protected void onContentsChanged(int slot) {
                if (!replacing) {
                    revision++;
                    write();
                }
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return accepts(stack);
            }
        };
    }

    /**
     * Ce que la grille tenue accepte : la regle de {@link WirelessCraftingTerminalItem#gridAccepts(ItemStack, boolean)}, avec la reponse de la
     * pile a {@code canFitInsideContainerItems} (que les boites et les sacs du vanilla interrogent aussi). Le terminal, lui, reste rangeable
     * dans une boite ou un sac tant que sa grille est vide (sa pile le dit, voir {@link WirelessCraftingTerminalItem#canFitInsideContainerItems(ItemStack)}),
     * son objet garde {@code canFitInsideContainerItems} vrai. Le predicat est unique : la case du menu (aussi cote client, qui n'a pas
     * d'hote), le gestionnaire, le « + » de JEI et la recharge de la boucle de fabrication le posent tous.
     */
    static boolean accepts(ItemStack stack) {
        return WirelessCraftingTerminalItem.gridAccepts(stack, stack.canFitInsideContainerItems());
    }

    @Override
    public boolean mayHold(ItemStack stack) {
        return accepts(stack);
    }

    /** La pile capturee a l'ouverture : celle que le menu exige dans la case verrouillee, et la seule qui recoit la grille. */
    ItemStack stack() {
        return stack;
    }

    @Override
    public ItemStackHandler grid() {
        return grid;
    }

    @Override
    public int revision() {
        return revision;
    }

    /** Une pile de la grille changee sur place : la revision monte et la grille est reecrite sur l'objet. */
    @Override
    public void gridTouched() {
        revision++;
        write();
    }

    @Nullable
    @Override
    public RecipeHolder<?> lastRecipe() {
        lastRecipe = CraftingGridHost.stillKnown(player.level(), lastRecipe);
        return lastRecipe;
    }

    @Override
    public void rememberRecipe(@Nullable RecipeHolder<?> recipe) {
        lastRecipe = recipe;
    }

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
        write();
    }

    /**
     * Ecrit les neuf cases sur la pile capturee (des copies) ; une grille vide retire le composant. Une pile vide n'est plus un objet (le
     * {@link ItemStack#EMPTY} partage, ou l'original reste a 0 dans la case apres un lacher) : rien a ecrire.
     */
    private void write() {
        if (stack.isEmpty()) {
            return;
        }
        List<ItemStack> cells = gridStacks();
        if (cells.stream().allMatch(ItemStack::isEmpty)) {
            stack.remove(PikoDataComponents.CRAFTING_GRID.get());
        } else {
            stack.set(PikoDataComponents.CRAFTING_GRID.get(), ItemContainerContents.fromItems(cells));
        }
    }
}

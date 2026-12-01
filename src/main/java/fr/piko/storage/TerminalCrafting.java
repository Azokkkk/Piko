package fr.piko.storage;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

/**
 * La boucle de fabrication du terminal de fabrication : ce que font un clic sur le resultat (une fabrication au curseur), Maj + clic (une
 * pile) et Espace + clic (de quoi remplir l'inventaire). Elle cherche la recette comme l'apercu ({@link GridCraft#find}), puis, a chaque
 * tour : verifie que le resultat n'a pas change et qu'il tient, prend un objet a chaque case, depose le resultat, rend les restes
 * (inventaire, reseau, sol : jamais perdus) et reapprovisionne chaque case videe d'un objet identique pris au reseau. Un seau plein qui
 * rend un seau vide garde sa case : le seau vide s'y remplit du liquide du reseau, ou, sans liquide, est rendu comme tout reste. Un reste
 * qui est l'objet meme de sa case (un cristal d'infusion, abime ou non) y revient, comme a l'etabli vanilla : Maj + clic continue. Elle
 * travaille sur une copie de la grille, que l'hote (le bloc, ou l'objet tenu du terminal sans fil) reprend d'un coup a la fin : sa
 * revision ne monte qu'une fois.
 */
final class TerminalCrafting {
    /** Borne dure d'une boucle : 36 cases de 64 resultats d'un seul objet. Aucune demande ne va au-dela. */
    static final int MAX_CRAFTS = 2_304;

    private TerminalCrafting() {}

    /** Ou va ce qui est fabrique : de quoi dire s'il tient, et le deposer. */
    interface CraftSink {
        /** Le resultat entier tient-il ? Rien n'est deplace, et la simulation n'a aucun effet de bord (aucune diffusion de menu). */
        boolean fits(ItemStack result);

        /** Depose le resultat (qui tient : {@link #fits} l'a dit). La pile donnee peut etre consommee. */
        void put(ItemStack result);
    }

    /** Le curseur du menu : vide, ou du meme objet (memes composants) avec la place pour tout le resultat. */
    static CraftSink cursor(AbstractContainerMenu menu) {
        return new CraftSink() {
            @Override
            public boolean fits(ItemStack result) {
                ItemStack carried = menu.getCarried();
                return carried.isEmpty()
                        || (ItemStack.isSameItemSameComponents(carried, result) && carried.getCount() + result.getCount() <= carried.getMaxStackSize());
            }

            @Override
            public void put(ItemStack result) {
                ItemStack carried = menu.getCarried();
                if (carried.isEmpty()) {
                    menu.setCarried(result);
                } else {
                    carried.grow(result.getCount());
                }
            }
        };
    }

    /**
     * Les 36 cases du joueur (ni armure ni main secondaire). {@code fits} simule l'insertion sur un enrouleur sans effet de bord : le
     * {@code PlayerMainInvWrapper} de NeoForge appelle {@code containerMenu.broadcastChanges()} meme en simulation des qu'une pile s'empile,
     * ce qui ferait avancer l'envoi du reseau du terminal a chaque tour de la boucle. {@code put} passe par
     * {@link net.minecraft.world.entity.player.Inventory#add}, qui ne diffuse rien : le menu diffuse une fois, apres le clic.
     */
    static CraftSink inventory(Player player) {
        return new CraftSink() {
            @Override
            public boolean fits(ItemStack result) {
                RangedWrapper main = new RangedWrapper(new InvWrapper(player.getInventory()), 0, player.getInventory().items.size());
                return ItemHandlerHelper.insertItemStacked(main, result.copy(), true).isEmpty();
            }

            @Override
            public void put(ItemStack result) {
                player.getInventory().add(result);
                if (!result.isEmpty()) {
                    player.drop(result, false); // ne devrait pas arriver, fits() a dit que tout tenait : jamais de perte
                }
            }
        };
    }

    /**
     * Le joueur a-t-il le droit de fabriquer cette recette ? Comme l'etabli vanilla ({@code ResultContainer.setRecipeUsed}) : une recette
     * speciale oui ; sinon, avec la regle {@code doLimitedCrafting}, seulement si elle est dans son livre de recettes. L'apercu du menu et la
     * boucle posent la meme question.
     */
    static boolean unlocked(ServerPlayer player, RecipeHolder<?> recipe) {
        return recipe.value().isSpecial() || !player.level().getGameRules().getBoolean(GameRules.RULE_LIMITED_CRAFTING)
                || player.getRecipeBook().contains(recipe);
    }

    /**
     * Le monde autorise-t-il ce resultat ? Comme l'etabli vanilla ({@code CraftingMenu}) : un objet d'une fonctionnalite que le monde
     * n'active pas ne se montre pas et ne se fabrique pas. L'apercu du menu et la boucle posent la meme question.
     */
    static boolean enabled(Level level, ItemStack result) {
        return result.isItemEnabled(level.enabledFeatures());
    }

    /** Le nombre de fabrications d'une pile de resultat : au moins une, meme quand un seul resultat remplit deja la pile. */
    static int shiftCrafts(ItemStack result) {
        return Math.max(1, result.getMaxStackSize() / result.getCount());
    }

    /**
     * Range {@code stack} : dans le reseau puis l'inventaire du joueur si {@code networkFirst}, l'inverse sinon. Un reseau {@code null} ou
     * hors ligne ne prend rien. Rend ce qui n'a tenu nulle part, dans une pile neuve (vide si tout est range) ; la pile donnee n'est pas
     * modifiee. Le remplissage du « + » de JEI s'en sert pour remettre une pile dans sa case avant de la laisser tomber.
     */
    static ItemStack store(ServerPlayer player, @Nullable StorageNetwork network, ItemStack stack, boolean networkFirst) {
        ItemStack left = stack.copy();
        if (networkFirst) {
            return toInventory(player, toNetwork(network, left));
        }
        return toNetwork(network, toInventory(player, left));
    }

    /** Remet {@code stack} comme {@link #store}, puis laisse tomber aux pieds du joueur ce qui n'a tenu nulle part. La pile donnee n'est pas modifiee. */
    static void giveBack(ServerPlayer player, @Nullable StorageNetwork network, ItemStack stack, boolean networkFirst) {
        ItemStack left = store(player, network, stack, networkFirst);
        if (!left.isEmpty()) {
            player.drop(left, false);
        }
    }

    /** Ce que le reseau n'a pas pris (tout, s'il n'y en a pas ou s'il est hors ligne). */
    private static ItemStack toNetwork(@Nullable StorageNetwork network, ItemStack stack) {
        return network == null || stack.isEmpty() ? stack : network.insert(stack, false);
    }

    /**
     * Ce que les 36 cases de l'inventaire n'ont pas pris. Jamais {@code Inventory.add} : en creatif, il efface une pile qui ne tient pas
     * ({@code hasInfiniteMaterials}). Seul ce qui tient entre, le reste passe a la suite (sa case, puis le sol).
     */
    private static ItemStack toInventory(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            return stack;
        }
        RangedWrapper main = new RangedWrapper(new InvWrapper(player.getInventory()), 0, player.getInventory().items.size());
        return ItemHandlerHelper.insertItemStacked(main, stack, false);
    }

    /**
     * Fait jusqu'a {@code maxCrafts} fabrications de la grille de {@code host} (au plus {@link #MAX_CRAFTS}), vers {@code sink}.
     * S'arrete quand la grille n'a plus de recette (ou que le joueur n'y a pas droit : {@link #unlocked}, ou que le monde n'autorise pas le
     * resultat : {@link #enabled}), que le resultat n'est plus le premier (objet, composants ou nombre) ou que le resultat ne tient plus. {@code network} peut etre {@code null} ou hors ligne : rien
     * n'est alors repris ni rendu au reseau. Rend le nombre de fabrications faites.
     */
    static int craft(ServerPlayer player, CraftingGridHost host, @Nullable StorageNetwork network, CraftSink sink, int maxCrafts) {
        Level level = player.level();
        int limit = Math.min(Math.max(maxCrafts, 0), MAX_CRAFTS);
        List<ItemStack> cells = new ArrayList<>(CraftingGridHost.SLOTS);
        for (ItemStack stack : host.gridStacks()) {
            cells.add(stack.copy());
        }
        RecipeHolder<?> last = host.lastRecipe();
        ItemStack expected = ItemStack.EMPTY;
        int done = 0;
        boolean touched = false;
        try {
            while (done < limit) {
                CraftingInput.Positioned positioned = GridCraft.positioned(cells);
                CraftingInput input = positioned.input();
                // la recette comme l'apercu la cherche, avec la derniere gardee par l'hote (puis celle du tour d'avant)
                Optional<RecipeHolder<? extends Recipe<CraftingInput>>> found = GridCraft.find(level, input, last);
                if (found.isEmpty()) {
                    break;
                }
                RecipeHolder<? extends Recipe<CraftingInput>> recipe = found.get();
                if (!unlocked(player, recipe)) {
                    break;
                }
                ItemStack result = recipe.value().assemble(input, level.registryAccess());
                if (result.isEmpty() || !enabled(level, result) || (done > 0 && !sameResult(expected, result)) || !sink.fits(result)) {
                    break;
                }
                if (done == 0) {
                    expected = result.copy();
                }
                last = recipe;

                // tout est lu avant de toucher aux cases : l'entree de la recette porte les piles de la grille
                NonNullList<ItemStack> remaining;
                CommonHooks.setCraftingPlayer(player);
                try {
                    remaining = recipe.value().getRemainingItems(input);
                } finally {
                    CommonHooks.setCraftingPlayer(null);
                }
                List<ItemStack> before = new ArrayList<>(cells.size());
                for (ItemStack cell : cells) {
                    before.add(cell.copy());
                }

                // chaque case non vide perd un objet ; celles qui se vident gardent leur modele, pour le reapprovisionnement
                touched = true;
                List<Integer> emptied = new ArrayList<>();
                for (int i = 0; i < cells.size(); i++) {
                    ItemStack cell = cells.get(i);
                    if (!cell.isEmpty()) {
                        cell.shrink(1);
                        if (cell.isEmpty()) {
                            cells.set(i, ItemStack.EMPTY);
                            emptied.add(i);
                        }
                    }
                }

                // ce que fait ResultSlot.checkTakeAchievements : les statistiques, l'evenement, la recette debloquee ; puis le depot
                result.onCraftedBy(level, player, result.getCount());
                EventHooks.firePlayerCraftingEvent(player, result, matrix(before));
                player.triggerRecipeCrafted(recipe, before);
                if (!recipe.value().isSpecial()) {
                    player.awardRecipes(Collections.<RecipeHolder<?>>singleton(recipe));
                }
                sink.put(result);
                done++;

                // une case de seau plein dont la recette rend un seau vide : ce seau se remplit au liquide du reseau et reste dans sa case
                for (int index : emptied) {
                    if (network != null && host.mayHold(before.get(index)) && refill(network, before.get(index), remaining,
                            GridCraft.remainderIndex(positioned, index))) {
                        cells.set(index, before.get(index).copyWithCount(1));
                    }
                }

                // un reste qui est l'objet meme de sa case (un cristal d'infusion de Mystical Agriculture, abime ou non) y revient
                for (int i = 0; i < cells.size(); i++) {
                    keepInCell(host, cells, i, before.get(i), remaining, GridCraft.remainderIndex(positioned, i));
                }

                // les autres restes : inventaire, reseau, sol ; puis une case videe reprend un objet identique au reseau, ou reste vide.
                // Une pile que la grille refuse (une grille tenue d'avant la regle qui portait une boite) n'est pas reprise.
                for (ItemStack rest : remaining) {
                    if (!rest.isEmpty()) {
                        giveBack(player, network, rest, false);
                    }
                }
                for (int index : emptied) {
                    if (network != null && cells.get(index).isEmpty() && host.mayHold(before.get(index))) {
                        cells.set(index, network.extract(before.get(index).copyWithCount(1), 1, false));
                    }
                }
            }
        } finally {
            if (touched) {
                host.rememberRecipe(last);
                host.replaceGrid(cells);
            }
        }
        return done;
    }

    /**
     * Remplit au liquide du reseau le seau vide que la recette rend a la place de {@code bucket}, un vrai seau plein : le reste a
     * {@code rest} doit etre exactement un seau vide, et le reseau doit avoir les 1 000 mB. Le seau vide est alors pris aux restes (il n'est
     * pas rendu) et le liquide au reseau. Faux sinon : rien n'est touche, et la case se reapprovisionne comme toute autre.
     */
    private static boolean refill(StorageNetwork network, ItemStack bucket, NonNullList<ItemStack> remaining, int rest) {
        FluidStack fluid = BucketFluids.fluidOf(bucket.copyWithCount(1));
        if (fluid.isEmpty() || rest < 0 || rest >= remaining.size() || remaining.get(rest).getCount() != 1 || !remaining.get(rest).is(Items.BUCKET)
                || network.extractFluid(fluid, BucketFluids.BUCKET, true).getAmount() < BucketFluids.BUCKET) {
            return false;
        }
        network.extractFluid(fluid, BucketFluids.BUCKET, false);
        remaining.set(rest, ItemStack.EMPTY);
        return true;
    }

    /**
     * Remet dans sa case le reste qui est le meme objet que celui qu'elle portait ({@code consumed}), comme l'etabli vanilla
     * ({@code ResultSlot.onTake}) et le terminal de fabrication d'AE2 : le cristal d'infusion que rend la recette des essences, abime d'un
     * point, ou le cristal maitre, intact. La case videe le reprend ; une case qui garde une pile identique l'empile s'il y a la place. Le
     * reste est alors retire de {@code remaining}, et la grille fabrique de nouveau au tour suivant. Sinon (un autre objet, comme la fiole
     * d'un pot de miel ; une pile differente ou pleine ; un reste que la grille refuse), rien n'est touche : il est rendu comme tout reste.
     */
    private static void keepInCell(CraftingGridHost host, List<ItemStack> cells, int index, ItemStack consumed, NonNullList<ItemStack> remaining,
                                   int rest) {
        if (consumed.isEmpty() || rest < 0 || rest >= remaining.size()) {
            return;
        }
        ItemStack remainder = remaining.get(rest);
        if (remainder.isEmpty() || !remainder.is(consumed.getItem()) || !host.mayHold(remainder)) {
            return;
        }
        ItemStack cell = cells.get(index);
        if (cell.isEmpty()) {
            cells.set(index, remainder);
        } else if (ItemStack.isSameItemSameComponents(cell, remainder) && cell.getCount() + remainder.getCount() <= cell.getMaxStackSize()) {
            cell.grow(remainder.getCount());
        } else {
            return;
        }
        remaining.set(rest, ItemStack.EMPTY);
    }

    /** Meme objet, memes composants et meme nombre : ce que le premier tour a annonce. */
    private static boolean sameResult(ItemStack expected, ItemStack result) {
        return ItemStack.isSameItemSameComponents(expected, result) && expected.getCount() == result.getCount();
    }

    /** La grille d'avant la fabrication, vue comme le conteneur que l'evenement de fabrication du joueur attend. */
    private static Container matrix(List<ItemStack> cells) {
        return new SimpleContainer(cells.toArray(new ItemStack[0]));
    }
}

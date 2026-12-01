package fr.pikofarm.machine;

import fr.piko.api.machine.MachineRecipe;
import fr.piko.api.machine.MachineRecipeInput;
import fr.piko.api.machine.MachineRecipeKind;
import fr.piko.api.machine.ProcessingLogic;
import fr.pikofarm.logic.ModuleEffects;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * Une machine a recettes (le generateur de catalyseurs, le recycleur) : ses cases d'entree se lisent ensemble par une sorte de
 * recette de Piko ({@link MachineRecipe} : chaque ingredient dans sa case, rien de plus), le resultat va dans une case de sortie. Son
 * palier joue en serie : ses objets sont souvent des piles de 1 (catalyseurs, matiere instable), qu'un lot ne pourrait ni prendre
 * ni rendre d'un coup ; le cycle dure donc N fois moins, a N fois l'energie par tick, soit le debit et l'energie par operation d'un lot
 * de N.
 */
public abstract class FarmRecipeBlockEntity extends FarmModularBlockEntity {
    private final ProcessingLogic logic = new ProcessingLogic();
    private final int[] inputs;
    private final int output;
    private final int baseEnergy;
    private final Supplier<MachineRecipeKind> kind;
    private final int defaultTicks;
    private Optional<RecipeHolder<MachineRecipe>> recipe = Optional.empty();
    private boolean recipeDirty = true;
    private int maxProgress;
    private int cost;
    private boolean running;

    protected FarmRecipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int[] inputs, int output, int capacity,
                                    int baseEnergy, Supplier<MachineRecipeKind> kind, int defaultTicks) {
        super(type, pos, state, Math.max(output, Arrays.stream(inputs).max().orElse(0)) + 1, capacity, baseEnergy * 4);
        this.inputs = inputs.clone();
        this.output = output;
        this.baseEnergy = baseEnergy;
        this.kind = kind;
        this.defaultTicks = defaultTicks;
        this.maxProgress = defaultTicks;
        this.cost = baseEnergy;
    }

    @Override
    protected boolean isInputSlot(int slot) {
        for (int input : inputs) {
            if (input == slot) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == output;
    }

    @Override
    protected void itemsChanged(int slot) {
        if (isInputSlot(slot)) {
            recipeDirty = true;
        }
    }

    /**
     * Revue finale : l'automatisation (tremie, tuyau) ne pose un objet que s'il garde les entrees sur le chemin d'une recette, sinon
     * la machine resterait coincee jusqu'a ce qu'on la vide a la main. Une deuxieme pile d'un objet deja present ne prend pas une
     * autre case, et l'objet doit tenir, avec ce qui est deja la, dans au moins une recette de la machine. La main reste libre.
     */
    @Override
    protected boolean acceptsFromAutomation(int slot, ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return false;
        }
        List<ItemStack> present = new ArrayList<>();
        for (int input : inputs) {
            ItemStack inSlot = items.getStackInSlot(input);
            if (input == slot || inSlot.isEmpty()) {
                continue;
            }
            if (inSlot.is(stack.getItem())) {
                return false;
            }
            present.add(inSlot);
        }
        present.add(stack);
        for (RecipeHolder<MachineRecipe> holder : level.getRecipeManager().getAllRecipesFor(kind.get().type())) {
            if (fitsIngredients(holder.value().ingredients(), present, 0, new boolean[holder.value().ingredients().size()])) {
                return true;
            }
        }
        return false;
    }

    /**
     * l'automatisation prend aussi, dans une entree, ce qui n'est d'aucune recette de la machine (le seau vide que laisse le
     * plasma stellaire) ; sinon il bloquerait la case.
     */
    @Override
    protected boolean extractableByAutomation(int slot) {
        if (isOutputSlot(slot)) {
            return true;
        }
        ItemStack stack = items.getStackInSlot(slot);
        if (!isInputSlot(slot) || stack.isEmpty() || level == null) {
            return false;
        }
        for (RecipeHolder<MachineRecipe> holder : level.getRecipeManager().getAllRecipesFor(kind.get().type())) {
            for (SizedIngredient ingredient : holder.value().ingredients()) {
                if (ingredient.ingredient().test(stack)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Vrai si chaque objet, a partir de {@code index}, trouve un ingredient different de la recette (trois cases au plus : on essaie tout). */
    private static boolean fitsIngredients(List<SizedIngredient> ingredients, List<ItemStack> stacks, int index, boolean[] used) {
        if (index == stacks.size()) {
            return true;
        }
        for (int i = 0; i < ingredients.size(); i++) {
            if (!used[i] && ingredients.get(i).ingredient().test(stacks.get(index))) {
                used[i] = true;
                if (fitsIngredients(ingredients, stacks, index + 1, used)) {
                    return true;
                }
                used[i] = false;
            }
        }
        return false;
    }

    /** Ce que la machine accepte de lancer avec ces entrees (le generateur refuse un catalyseur neuf) ; tout par defaut. */
    protected boolean accepts(MachineRecipeInput input) {
        return true;
    }

    /** Les cases d'entree, dans l'ordre, pour la recette. */
    protected MachineRecipeInput recipeInput() {
        List<ItemStack> stacks = new ArrayList<>(inputs.length);
        for (int input : inputs) {
            stacks.add(items.getStackInSlot(input));
        }
        return new MachineRecipeInput(stacks);
    }

    /** La recette qui passe en ce moment (entrees, refus de la machine, place en sortie) ; vide sinon. */
    protected Optional<MachineRecipe> currentRecipe() {
        if (level == null) {
            return Optional.empty();
        }
        MachineRecipeInput input = recipeInput();
        if (recipeDirty) {
            recipeDirty = false;
            recipe = input.items().stream().allMatch(ItemStack::isEmpty) ? Optional.empty()
                    : level.getRecipeManager().getRecipeFor(kind.get().type(), input, level);
        }
        return recipe.map(RecipeHolder::value).filter(r -> r.matches(input, level)).filter(r -> accepts(input)).filter(r -> fits(r.result()))
                .filter(r -> remaindersFit(r, input));
    }

    /** Un ingredient qui laisse un reste (un seau) doit vider sa case, ou le reste n'aurait pas de place : le cycle attend. */
    private boolean remaindersFit(MachineRecipe done, MachineRecipeInput input) {
        int[] matched = done.match(input);
        if (matched == null) {
            return false;
        }
        for (int i = 0; i < matched.length; i++) {
            ItemStack stack = items.getStackInSlot(inputs[matched[i]]);
            if (stack.hasCraftingRemainingItem() && stack.getCount() > done.ingredients().get(i).count()) {
                return false;
            }
        }
        return true;
    }

    /** Vrai si le resultat tient dans la case de sortie. */
    protected boolean fits(ItemStack result) {
        ItemStack out = items.getStackInSlot(output);
        return out.isEmpty() ? result.getCount() <= result.getMaxStackSize()
                : ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= out.getMaxStackSize();
    }

    @Override
    protected void work() {
        Optional<MachineRecipe> current = currentRecipe();
        int ticks = current.map(MachineRecipe::time).filter(t -> t > 0).orElse(defaultTicks);
        if (cycle(current.isPresent(), ticks, baseEnergy)) {
            complete(current.get());
        }
    }

    /**
     * Un tick de cycle, palier en serie et modules compris : {@code ticks} et {@code energy} sont ceux d'une operation au palier de base,
     * sans module. Vrai quand le cycle vient de finir.
     */
    protected final boolean cycle(boolean canRun, int ticks, int energy) {
        ModuleEffects effects = effects();
        maxProgress = Math.max(1, (int) Math.round(ticks / effects.speedFactor() / batch()));
        cost = Math.max(1, (int) Math.round(energy * effects.energyFactor())) * batch();
        ProcessingLogic.TickResult result = logic.tick(this.energy.getEnergyStored(), cost, maxProgress, canRun);
        if (result.energyUsed() > 0) {
            this.energy.forceExtract(result.energyUsed());
        }
        if (result.energyUsed() > 0 || !canRun) {
            setChanged();
        }
        running = result.energyUsed() > 0;
        setLit(running);
        return result.completed();
    }

    /** Vrai si le dernier tick a avance le cycle. */
    protected boolean running() {
        return running;
    }

    /** La recette finie : chaque ingredient pris dans sa case, le resultat en sortie, une impulsion redstone consommee. */
    protected void complete(MachineRecipe done) {
        int[] matched = done.match(recipeInput());
        if (matched == null) {
            return;
        }
        for (int i = 0; i < matched.length; i++) {
            int slot = inputs[matched[i]];
            ItemStack before = items.getStackInSlot(slot);
            ItemStack stack = before.copy();
            stack.shrink(done.ingredients().get(i).count());
            // un seau rend son seau vide dans sa case, comme a l'etabli
            if (stack.isEmpty() && before.hasCraftingRemainingItem()) {
                stack = before.getCraftingRemainingItem();
            }
            items.setStackInSlot(slot, stack);
        }
        store(done.result().copy());
        cycleCompleted();
    }

    /** Range dans la case de sortie (la place a ete verifiee avant le cycle). */
    protected void store(ItemStack made) {
        ItemStack out = items.getStackInSlot(output);
        if (out.isEmpty()) {
            items.setStackInSlot(output, made);
        } else {
            items.setStackInSlot(output, out.copyWithCount(out.getCount() + made.getCount()));
        }
    }

    @Override
    protected int progress() {
        return logic.getProgress();
    }

    @Override
    protected int maxProgress() {
        return maxProgress;
    }

    @Override
    protected int energyPerTick() {
        return cost;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("progress", logic.getProgress());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        logic.setProgress(tag.getInt("progress"));
        recipeDirty = true;
    }
}

package fr.pikofarm.machine.disintegrator;

import fr.piko.api.machine.MachineRecipe;
import fr.piko.api.machine.MachineRecipeInput;
import fr.piko.api.machine.ProcessingLogic;
import fr.pikofarm.logic.ModuleEffects;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmRecipes;
import fr.pikofarm.registry.FarmTags;
import fr.pikofarm.machine.FarmModularBlockEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le desintegrateur : la pierre commune, 8 par 8, devient matiere brute ; 100 ticks a 20 FE/t, modules compris. A un palier, un
 * cycle fait un lot de N operations sur ce qui est la, a N fois l'energie par tick.
 */
public class DisintegratorBlockEntity extends FarmModularBlockEntity {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    public static final int CAPACITY = 10_000;
    public static final int ENERGY = 20;

    private final ProcessingLogic logic = new ProcessingLogic();
    private Optional<RecipeHolder<MachineRecipe>> recipe = Optional.empty();
    private boolean recipeDirty = true;
    private int maxProgress = FarmRecipes.DISINTEGRATING_TICKS;
    private int cost = ENERGY;

    public DisintegratorBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.DISINTEGRATOR.get(), pos, state, 2, CAPACITY, ENERGY * 4);
    }

    @Override
    protected boolean isInputSlot(int slot) {
        return slot == INPUT;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return slot == OUTPUT;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return slot == INPUT && stack.is(FarmTags.Items.DISINTEGRABLE);
    }

    @Override
    protected void itemsChanged(int slot) {
        if (slot == INPUT) {
            recipeDirty = true;
        }
    }

    @Override
    protected void work() {
        if (recipeDirty && level != null) {
            recipeDirty = false;
            ItemStack input = items.getStackInSlot(INPUT);
            recipe = input.isEmpty() ? Optional.empty() : level.getRecipeManager().getRecipeFor(FarmRecipes.DISINTEGRATING.get().type(),
                    new MachineRecipeInput(List.of(input)), level);
        }
        ModuleEffects effects = effects();
        int base = recipe.map(r -> r.value().time()).filter(t -> t > 0).orElse(FarmRecipes.DISINTEGRATING_TICKS);
        maxProgress = Math.max(1, (int) Math.round(base / effects.speedFactor()));
        boolean matches = recipe.isPresent() && recipe.get().value().matches(new MachineRecipeInput(List.of(items.getStackInSlot(INPUT))), level);
        int operations = matches ? operations(recipe.get().value()) : 0;
        boolean canRun = operations > 0;
        cost = Math.max(1, (int) Math.round(ENERGY * effects.energyFactor())) * Math.max(1, operations);
        ProcessingLogic.TickResult result = logic.tick(energy.getEnergyStored(), cost, maxProgress, canRun);
        if (result.energyUsed() > 0) {
            energy.forceExtract(result.energyUsed());
        }
        if (result.completed()) {
            MachineRecipe done = recipe.get().value();
            items.getStackInSlot(INPUT).shrink(done.ingredients().get(0).count() * operations);
            items.setStackInSlot(INPUT, items.getStackInSlot(INPUT));
            ItemStack out = items.getStackInSlot(OUTPUT);
            if (out.isEmpty()) {
                items.setStackInSlot(OUTPUT, done.result().copyWithCount(done.result().getCount() * operations));
            } else {
                out.grow(done.result().getCount() * operations);
                items.setStackInSlot(OUTPUT, out);
            }
            cycleCompleted();
        }
        if (result.energyUsed() > 0 || !canRun) {
            setChanged();
        }
        setLit(result.energyUsed() > 0);
    }

    /** Les operations du lot : au plus N (le palier), autant que l'entree en donne et que la sortie en tient ; 0 si rien ne passe. */
    private int operations(MachineRecipe recipe) {
        int each = Math.max(1, recipe.ingredients().get(0).count());
        ItemStack result = recipe.result();
        ItemStack out = items.getStackInSlot(OUTPUT);
        int room = out.isEmpty() ? result.getMaxStackSize() : ItemStack.isSameItemSameComponents(out, result) ? out.getMaxStackSize() - out.getCount() : 0;
        return Math.min(batch(), Math.min(items.getStackInSlot(INPUT).getCount() / each, room / Math.max(1, result.getCount())));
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

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new DisintegratorMenu(id, inventory, this);
    }
}

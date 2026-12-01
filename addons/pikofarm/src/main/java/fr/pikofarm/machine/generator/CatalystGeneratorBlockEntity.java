package fr.pikofarm.machine.generator;

import fr.piko.api.machine.MachineRecipe;
import fr.piko.api.machine.MachineRecipeInput;
import fr.pikofarm.machine.FarmRecipeBlockEntity;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le generateur de catalyseurs : 80 FE/t, 200 ticks, recettes {@code pikofarm:catalyst_generating} de 1 a 3 ingredients. Il fait
 * les catalyseurs (matiere brute et leur ingredient) et recharge les uses (un use, 1 matiere et son ingredient : le catalyseur neuf). Un
 * catalyseur neuf n'entre pas dans une recharge : ni la main ni l'automatisation ne le posent, et pose de force, rien ne demarre.
 */
public class CatalystGeneratorBlockEntity extends FarmRecipeBlockEntity {
    public static final int[] INPUTS = {0, 1, 2};
    public static final int OUTPUT = 3;
    public static final int CAPACITY = 20_000;
    public static final int ENERGY = 80;

    public CatalystGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.CATALYST_GENERATOR.get(), pos, state, INPUTS, OUTPUT, CAPACITY, ENERGY, FarmRecipes.CATALYST_GENERATING,
                FarmRecipes.CATALYST_GENERATING_TICKS);
    }

    /** Un objet a usure encore neuf (un catalyseur plein) : rien a recharger. */
    public static boolean fresh(ItemStack stack) {
        return stack.isDamageableItem() && !stack.isDamaged();
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return isInputSlot(slot) && !fresh(stack);
    }

    @Override
    protected boolean accepts(MachineRecipeInput input) {
        return input.items().stream().noneMatch(CatalystGeneratorBlockEntity::fresh);
    }

    @Override
    protected void complete(MachineRecipe done) {
        super.complete(done);
        FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.FIRST_GENERATED_CATALYST, null);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CatalystGeneratorMenu(id, inventory, this);
    }
}

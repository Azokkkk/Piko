package fr.piko.crafting;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Etabli d'ingenieur : sa grille 3x3 reste remplie quand on ferme l'interface. */
public class EngineeringTableBlockEntity extends PikoBlockEntity {
    private final NonNullList<ItemStack> grid = NonNullList.withSize(9, ItemStack.EMPTY);

    public EngineeringTableBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.ENGINEERING_TABLE.get(), pos, state);
    }

    public NonNullList<ItemStack> grid() {
        return grid;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, grid);
        grid.replaceAll(stack -> ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, grid, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        grid.replaceAll(stack -> ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, grid, registries);
    }
}

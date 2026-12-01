package fr.piko.storage;

import com.mojang.serialization.MapCodec;
import fr.piko.registry.PikoBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Terminal de fabrication : celui du terminal (memes onglets, memes paquets, memes formes) avec une grille 3 x 3 gardee dans le bloc
 * ({@link CraftingTerminalBlockEntity}) et une case resultat.
 */
public class CraftingTerminalBlock extends TerminalBlock implements EntityBlock {
    public static final MapCodec<CraftingTerminalBlock> CODEC = simpleCodec(CraftingTerminalBlock::new);

    public CraftingTerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return PikoBlockEntities.CRAFTING_TERMINAL.get().create(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new CraftingTerminalMenu(id, inventory, pos), getName()), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** La grille tombe avant que le bloc, et son entite, disparaissent ; le reste (le reseau se relit) est celui du terminal. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof CraftingTerminalBlockEntity terminal) {
            terminal.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}

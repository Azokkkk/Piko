package fr.piko.pipe;

import fr.piko.api.pipe.PipeTier;
import java.util.function.Supplier;
import fr.piko.registry.PikoBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;

/** Tuyau d'objets (tube de verre de 8 px) : se relie aux tuyaux d'objets et a tout bloc qui a un inventaire. */
public class ItemPipeBlock extends PipeBlock {
    public ItemPipeBlock(Supplier<? extends PipeTier> tier, Properties properties) {
        super(tier, 4, properties, PikoBlockEntities.ITEM_PIPE);
    }

    @Override
    protected boolean sameFamily(BlockState state) {
        return state.getBlock() instanceof ItemPipeBlock;
    }

    @Override
    protected boolean hasEndpoint(Level level, BlockPos neighbor, Direction face) {
        return level.getCapability(Capabilities.ItemHandler.BLOCK, neighbor, face) != null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return (l, pos, s, entity) -> {
                if (entity instanceof ItemPipeBlockEntity pipe) {
                    pipe.clientTick();
                }
            };
        }
        return super.getTicker(level, state, type);
    }
}

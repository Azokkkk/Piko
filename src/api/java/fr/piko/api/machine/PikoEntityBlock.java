package fr.piko.api.machine;

import com.mojang.serialization.MapCodec;
import fr.piko.api.PikoTagKeys;
import fr.piko.api.machine.module.ModuleHost;
import fr.piko.api.machine.module.ModuleLinks;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Bloc a entite de Piko : tick cote serveur ({@link PikoBlockEntity#serverTick()}, puis le voyant d'un {@link PoweredBlockEntity}),
 * ouverture de l'ecran au clic droit, contenu lache a la casse, et passage de la cle a molette (clic droit = tourner, accroupi =
 * demonter). Les machines de Piko et celles des addons sont construites dessus.
 */
public class PikoEntityBlock extends BaseEntityBlock {
    private final Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type;
    private final MapCodec<PikoEntityBlock> codec;

    public PikoEntityBlock(Properties properties, Supplier<? extends BlockEntityType<? extends PikoBlockEntity>> type) {
        super(properties);
        this.type = type;
        this.codec = simpleCodec(p -> this);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return type.get().create(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide) {
            return null;
        }
        return (l, pos, s, blockEntity) -> {
            if (blockEntity instanceof PikoBlockEntity piko) {
                piko.serverTick();
            }
            if (blockEntity instanceof PoweredBlockEntity powered && !powered.isRemoved()) {
                powered.updatePoweredState();
            }
        };
    }

    /**
     * L'ecran qu'ouvre un clic droit sur ce bloc, ou null pour laisser passer le clic. Par defaut, celui du bloc-entite s'il en a un
     * ({@link #entityMenu}). Un addon le redefinit pour ouvrir un autre menu.
     */
    @Nullable
    protected MenuProvider menuProvider(BlockState state, Level level, BlockPos pos, BlockEntity blockEntity) {
        return entityMenu(blockEntity);
    }

    /** Le bloc-entite lui-meme s'il est un {@link MenuProvider}, sinon null. */
    @Nullable
    public static MenuProvider entityMenu(@Nullable BlockEntity blockEntity) {
        return blockEntity instanceof MenuProvider provider ? provider : null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.is(PikoTagKeys.WRENCHES)) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        MenuProvider menu = blockEntity == null ? null : menuProvider(state, level, pos, blockEntity);
        if (menu == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            player.openMenu(menu, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Une machine a modules ({@link ModuleHost}) recalcule leur liaison quand un voisin change : jamais a chaque tick. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ModuleHost) {
            ModuleLinks.refresh(level, pos);
        }
    }

    /** La mise a jour programmee une fois au chargement d'une machine a modules ({@link PikoBlockEntity#onLoad()}) : la liaison de depart. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.tick(state, level, pos, random);
        if (level.getBlockEntity(pos) instanceof ModuleHost) {
            ModuleLinks.refresh(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ModuleHost host) {
            ModuleLinks.unlinkAll(level, host.modules());
        }
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof PikoBlockEntity piko) {
            piko.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}

package fr.piko.forge;

import fr.piko.block.MachineBlock;
import fr.piko.block.PikoEntityBlock;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Blocs a entite de la Forge Stellaire : controleur, drain, chauffage a induction. */
public final class ForgeBlocks {
    private ForgeBlocks() {}

    /** Controleur : au centre d'un mur, facade vers l'exterieur ; ouvre l'interface de la forge. */
    public static class Controller extends MachineBlock {
        public Controller(Properties properties) {
            super(properties, PikoBlockEntities.FORGE_CONTROLLER);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof ForgeControllerBlockEntity) {
                player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ForgeMenu(id, inventory, pos),
                        Component.translatable("block.piko.forge_controller")), pos);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    /**
     * Drain : dans un mur, il pousse la couche du bas vers les blocs qu'il touche hors de la forge (table de coulee, reservoir, tuyau), sur
     * toutes ses faces ; la cle le fixe sur une seule ({@link ForgeDrainBlockEntity#pushSide}). FACING ne tourne plus que le modele : un drain
     * d'un monde d'avant poussait par elle seule, et la garde si ses autres faces touchent aussi un bloc a liquide. Un clic droit main vide
     * change son reglage redstone ({@link ForgeDrainBlockEntity.Redstone}). Le bloc montre ce reglage (REDSTONE : le voyant de sa face,
     * eteint, allume ou barre) et son effet (OPEN : le filet de metal, ou une barre de cuivre en travers du bec) ; l'entite les tient a jour
     * ({@link ForgeDrainBlockEntity#syncState()}). Les valeurs par defaut, ouvert et toujours, sont celles d'un drain d'avant.
     */
    public static class Drain extends PikoEntityBlock implements fr.piko.block.WrenchTarget {
        public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
        public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
        public static final EnumProperty<ForgeDrainBlockEntity.Redstone> REDSTONE = EnumProperty.create("redstone", ForgeDrainBlockEntity.Redstone.class);

        public Drain(Properties properties) {
            super(properties, PikoBlockEntities.FORGE_DRAIN);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, true)
                    .setValue(REDSTONE, ForgeDrainBlockEntity.Redstone.ALWAYS));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING, OPEN, REDSTONE);
        }

        /** Un levier qui bascule, un bloc de redstone pose ou retire : le filet suit tout de suite. */
        @Override
        protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
            super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof ForgeDrainBlockEntity drain) {
                drain.syncState();
            }
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
        }

        /** Un coup de cle : voir {@link fr.piko.block.PushSides#wrench} ; le joueur lit le resultat au-dessus de sa barre. */
        @Override
        public void wrench(Level level, BlockPos pos, Direction clicked, @javax.annotation.Nullable Player player) {
            if (level.getBlockEntity(pos) instanceof ForgeDrainBlockEntity drain) {
                Direction side = fr.piko.block.PushSides.wrench(drain.pushSide(), clicked);
                drain.setPushSide(side);
                if (player != null) {
                    player.displayClientMessage(fr.piko.block.PushSides.message(side), true);
                }
            }
        }

        /**
         * Clic droit main vide : le reglage redstone suivant, que le joueur lit au-dessus de sa barre. Un objet en main passe : un bloc se pose
         * contre le drain comme avant.
         */
        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof ForgeDrainBlockEntity drain)) {
                return super.useWithoutItem(state, level, pos, player, hit);
            }
            if (!level.isClientSide) {
                drain.setRedstone(drain.redstone().next());
                player.displayClientMessage(drain.redstoneMessage(), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
    }

    /** Chauffage a induction : dans le sol de la forge, s'allume (LIT) quand il chauffe. */
    public static class Heater extends PikoEntityBlock {
        public static final BooleanProperty LIT = BlockStateProperties.LIT;

        public Heater(Properties properties) {
            super(properties, PikoBlockEntities.INDUCTION_HEATER);
            registerDefaultState(stateDefinition.any().setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(LIT);
        }
    }
}

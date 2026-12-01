package fr.piko.storage;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Terminal d'acces aux motifs : un bloc du reseau, sur les formes du terminal, sans entite. Son menu ({@link PatternAccessMenu}) liste les
 * cases de motifs de tous les porteurs du reseau et laisse y poser ou en retirer des motifs a distance ; un clic droit l'ouvre.
 */
public class PatternAccessTerminalBlock extends TerminalBlock {
    public static final MapCodec<PatternAccessTerminalBlock> CODEC = simpleCodec(PatternAccessTerminalBlock::new);
    /** Les formes du terminal, mais jusqu'en haut du bloc : les cartes du rack du modele montent a 16 (celles du terminal s'arretent a 15). */
    private static final VoxelShape SHAPE_Z = Block.box(1, 0, 3, 15, 16, 13);
    private static final VoxelShape SHAPE_X = Block.box(3, 0, 1, 13, 16, 15);

    public PatternAccessTerminalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    /** Le contour et la zone de clic suivent le modele, cartes comprises (les prises du terminal s'y ajoutent). */
    @Override
    protected VoxelShape bodyShape(Direction facing) {
        return facing.getAxis() == Direction.Axis.Z ? SHAPE_Z : SHAPE_X;
    }

    /**
     * Un clic droit ouvre le menu d'acces aux motifs, pas celui du terminal de stockage que la methode heritee ouvrirait. Le fournisseur de
     * menu n'est pas celui du bloc ({@code getMenuProvider} reste {@code null}, comme pour tous les blocs de Piko) : le vanilla l'ouvrirait
     * d'un clic droit de spectateur sans la position du bloc, que le client lit pour creer le menu, et le joueur serait deconnecte. Un
     * spectateur recoit {@code PASS}.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new PatternAccessMenu(id, inventory, pos), getName()), pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

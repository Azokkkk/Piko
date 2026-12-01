package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import fr.piko.registry.StellariaBiomeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Feuilles de l'arbre solaire, trois etats ({@link #FRUIT}) : {@code ripe} montre un fruit solaire (un clic droit le cueille : 1 fruit, la
 * feuille devient {@code picked}) ; {@code picked} est une feuille simple qui, si elle est naturelle (non persistante), redonne un fruit
 * au fil des ticks aleatoires (1 chance sur 20) ; {@code none} n'en porte jamais. Les feuilles posees par un joueur ne repoussent pas.
 */
public class FruitLeavesBlock extends LeavesBlock {
    public static final MapCodec<FruitLeavesBlock> CODEC = simpleCodec(FruitLeavesBlock::new);
    public static final EnumProperty<Fruit> FRUIT = EnumProperty.create("fruit", Fruit.class);

    /** L'etat du fruit : {@code none} n'en porte jamais, {@code picked} a ete cueillie et repousse (si naturelle), {@code ripe} montre son fruit. */
    public enum Fruit implements StringRepresentable {
        NONE("none"), PICKED("picked"), RIPE("ripe");

        private final String serializedName;

        Fruit(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return serializedName;
        }
    }

    public FruitLeavesBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FRUIT, Fruit.NONE));
    }

    @Override
    public MapCodec<? extends LeavesBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FRUIT);
    }

    /**
     * Ne tirent au hasard que les feuilles cueillies et naturelles (pour repousser), ou celles que Minecraft fait tirer (dessechement a la
     * distance 7) : les feuilles nues ('none') et mures ('ripe') n'ont aucun tirage inutile.
     */
    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return super.isRandomlyTicking(state) || regrows(state);
    }

    private static boolean regrows(BlockState state) {
        return state.getValue(FRUIT) == Fruit.PICKED && !state.getValue(BlockStateProperties.PERSISTENT);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random); // seche comme les feuilles de Minecraft
        if (level.getBlockState(pos).is(this) && regrows(state) && random.nextInt(20) == 0) {
            level.setBlock(pos, state.setValue(FRUIT, Fruit.RIPE), 2);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(FRUIT) != Fruit.RIPE) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            Block.popResource(level, pos, new ItemStack(StellariaBiomeBlocks.SUNFRUIT.get()));
            level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0f, 0.8f + level.random.nextFloat() * 0.4f);
            level.setBlock(pos, state.setValue(FRUIT, Fruit.PICKED), 2);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

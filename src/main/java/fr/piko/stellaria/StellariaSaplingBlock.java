package fr.piko.stellaria;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pousse qui se plante comme les pousses de Minecraft (terre, herbe, terre labouree) et, en plus, sur les blocs d'une etiquette :
 * le pin givre pousse aussi sur la neige d'etoile, qui n'est pas de la terre.
 */
public class StellariaSaplingBlock extends SaplingBlock {
    public static final MapCodec<StellariaSaplingBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            TreeGrower.CODEC.fieldOf("tree").forGetter(block -> block.treeGrower),
            TagKey.codec(Registries.BLOCK).fieldOf("extra_soil").forGetter(block -> block.extraSoil),
            propertiesCodec()).apply(instance, (grower, soil, properties) -> new StellariaSaplingBlock(grower, properties, soil)));

    private final TagKey<Block> extraSoil;

    public StellariaSaplingBlock(TreeGrower grower, Properties properties, TagKey<Block> extraSoil) {
        super(grower, properties);
        this.extraSoil = extraSoil;
    }

    @Override
    public MapCodec<? extends SaplingBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos) || state.is(extraSoil);
    }
}

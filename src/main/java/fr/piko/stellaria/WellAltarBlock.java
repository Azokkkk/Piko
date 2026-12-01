package fr.piko.stellaria;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * L'autel du Puits, au sud de la plateforme, ou l'on appelle le Devoreur d'etoiles. Cote client, il seme quelques debris : des
 * particules (jamais des blocs) qui tournent lentement sur un anneau de 20 a 24 blocs autour du centre du Puits.
 */
public class WellAltarBlock extends Block {
    private static final int DEBRIS = 6;
    private static final double INNER = 20;
    private static final double OUTER = 24;
    /** Un tour en 1 200 ticks (une minute). */
    private static final double TURN_TICKS = 1200;

    public WellAltarBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        BlockPos center = WellLayout.centerFromAltar(pos);
        double turn = (level.getGameTime() % (long) TURN_TICKS) / TURN_TICKS * 2 * Math.PI;
        for (int i = 0; i < DEBRIS; i++) {
            double angle = turn + random.nextDouble() * 2 * Math.PI;
            double radius = INNER + random.nextDouble() * (OUTER - INNER);
            level.addParticle(ParticleTypes.REVERSE_PORTAL, center.getX() + 0.5 + radius * Math.sin(angle), center.getY() + 1 + random.nextDouble() * 6,
                    center.getZ() + 0.5 - radius * Math.cos(angle), 0, 0.02, 0);
        }
    }
}

package fr.piko.reactor;

import fr.piko.block.MachineBlock;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import javax.annotation.Nullable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Controleur du Reacteur Stellaire : sa facade regarde vers l'exterieur du cube. */
public class ReactorControllerBlock extends MachineBlock implements ReactorPart {
    public ReactorControllerBlock(Properties properties) {
        super(properties, PikoBlockEntities.REACTOR_CONTROLLER);
    }

    /** Particules de plasma au plus par tick. */
    public static final int MAX_PARTICLES = 12;

    /** Le bourdonnement du reacteur en marche. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(LIT) && random.nextInt(12) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, fr.piko.registry.PikoSounds.REACTOR_HUM.get(),
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.6f, 0.95f + random.nextFloat() * 0.1f, false);
        }
    }

    /** Cote client, le controleur tique pour son plasma (animateTick ne passe sur un bloc donne que toutes les 2 a 3 secondes). */
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return (l, pos, s, entity) -> {
                if (s.getValue(LIT) && entity instanceof ReactorControllerBlockEntity controller) {
                    plasma(l, pos, s, controller, l.random);
                }
            };
        }
        return super.getTicker(level, state, type);
    }

    /**
     * Plasma : flammes d'ame et portail inverse, reparties dans toute la chambre, 2 + cote par tick et {@link #MAX_PARTICLES} au plus. Ce sont
     * des particules opaques et lumineuses : en graphismes rapides ou detailles, les particules translucides passent apres les vitres
     * (translucides) et disparaissent derriere elles. Sans la boite (pas encore recue), autour de la case derriere le controleur.
     */
    private static void plasma(Level level, BlockPos pos, BlockState state, ReactorControllerBlockEntity controller, RandomSource random) {
        BlockPos min = controller.boxMin();
        BlockPos max = controller.boxMax();
        if (min == null || max == null) {
            Vec3 center = Vec3.atCenterOf(ReactorStructure.chamber(pos, state.getValue(FACING)));
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = 0.15 + random.nextDouble() * 0.3;
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, center.x + Math.cos(angle) * radius, center.y + (random.nextDouble() - 0.5) * 0.6,
                    center.z + Math.sin(angle) * radius, -Math.sin(angle) * 0.02, (random.nextDouble() - 0.5) * 0.01, Math.cos(angle) * 0.02);
            return;
        }
        // la chambre : de min + 1 a max (exclu), en coordonnees de blocs
        int side = max.getX() - min.getX() + 1;
        int count = Math.min(MAX_PARTICLES, 2 + side);
        double span = side - 2;
        for (int i = 0; i < count; i++) {
            double x = min.getX() + 1 + random.nextDouble() * span;
            double y = min.getY() + 1 + random.nextDouble() * span;
            double z = min.getZ() + 1 + random.nextDouble() * span;
            level.addParticle(i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.REVERSE_PORTAL, x, y, z,
                    (random.nextDouble() - 0.5) * 0.02, (random.nextDouble() - 0.5) * 0.02, (random.nextDouble() - 0.5) * 0.02);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        ReactorPart.changed(level, pos, oldState, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        ReactorPart.changed(level, pos, state, newState);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}

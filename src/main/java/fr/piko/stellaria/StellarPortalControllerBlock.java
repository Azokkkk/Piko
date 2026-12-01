package fr.piko.stellaria;

import fr.piko.block.MachineBlock;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Le controleur du portail stellaire : casse, il referme l'anneau. */
public class StellarPortalControllerBlock extends MachineBlock {
    public StellarPortalControllerBlock(Properties properties) {
        super(properties, PikoBlockEntities.STELLAR_PORTAL_CONTROLLER);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof StellarPortalControllerBlockEntity controller) {
            controller.close();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Des etincelles montent du cristal vers l'anneau ouvert. */
    @Override
    protected void workingParticles(Direction facing, Level level, BlockPos pos, RandomSource random) {
        Vec3 top = modelPoint(pos, facing, 5 + random.nextFloat() * 6, 16.5, 5 + random.nextFloat() * 6);
        level.addParticle(ParticleTypes.END_ROD, top.x, top.y, top.z, 0, 0.06, 0);
    }

    @Override
    protected net.minecraft.sounds.SoundEvent workingSound() {
        return net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME;
    }
}

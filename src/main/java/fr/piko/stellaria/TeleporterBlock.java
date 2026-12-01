package fr.piko.stellaria;

import fr.piko.block.MachineBlock;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Teleporteur : la carte de teleportation agit sur lui sans ouvrir son ecran. */
public class TeleporterBlock extends MachineBlock {
    public TeleporterBlock(Properties properties) {
        super(properties, PikoBlockEntities.TELEPORTER);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof TeleportCardItem) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Une colonne de lumiere monte de l'anneau quand il est pret. */
    @Override
    protected void workingParticles(Direction facing, Level level, BlockPos pos, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2;
        Vec3 ring = modelPoint(pos, facing, 8 + Math.cos(angle) * 5, 16.3, 8 + Math.sin(angle) * 5);
        level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.END_ROD : ParticleTypes.PORTAL, ring.x, ring.y, ring.z, 0, 0.08, 0);
    }

    @Override
    protected net.minecraft.sounds.SoundEvent workingSound() {
        return net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME;
    }
}

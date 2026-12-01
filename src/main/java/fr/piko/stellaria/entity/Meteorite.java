package fr.piko.stellaria.entity;

import fr.piko.registry.PikoTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Meteorite vagabonde : un petit caillou d'etoile qui rebondit vers toi et se divise quand on la frappe.
 * Les plus petites laissent du celestium brut.
 */
public class Meteorite extends Slime {
    public Meteorite(EntityType<? extends Meteorite> type, Level level) {
        super(type, level);
    }

    /** Elle apparait en pleine lumiere (Stellaria n'a pas de nuit), sauf en paisible, et jamais sur la plateforme d'arrivee. */
    public static boolean checkSpawnRules(EntityType<Meteorite> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos,
                                          RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && !level.getBlockState(pos.below()).is(PikoTags.Blocks.STELLARIA_ARRIVAL_PLATFORM)
                && Mob.checkMobSpawnRules(type, level, reason, pos, random);
    }

    @Override
    protected ParticleOptions getParticleType() {
        return ParticleTypes.END_ROD;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BASALT_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BASALT_BREAK;
    }

    @Override
    protected SoundEvent getSquishSound() {
        return SoundEvents.BASALT_STEP;
    }

    @Override
    protected SoundEvent getJumpSound() {
        return SoundEvents.AMETHYST_BLOCK_STEP;
    }
}

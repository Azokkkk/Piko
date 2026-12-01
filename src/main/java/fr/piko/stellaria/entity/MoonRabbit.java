package fr.piko.stellaria.entity;

import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/** Lapin lunaire : il bondit sur l'herbe stellaire, adore les fleurs de comete et laisse des etincelles derriere lui. */
public class MoonRabbit extends Rabbit {
    public MoonRabbit(EntityType<? extends Rabbit> type, Level level) {
        super(type, level);
    }

    public static boolean checkSpawnRules(EntityType<MoonRabbit> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos,
                                          RandomSource random) {
        return level.getBlockState(pos.below()).is(BlockTags.RABBITS_SPAWNABLE_ON) && level.getRawBrightness(pos, 0) > 8;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(3, new TemptGoal(this, 1.0, stack -> stack.is(PikoItems.COMET_FLOWER.get()), false));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(PikoItems.COMET_FLOWER.get()) || super.isFood(stack);
    }

    @Override
    public Rabbit getBreedOffspring(ServerLevel level, AgeableMob other) {
        return PikoEntities.MOON_RABBIT.get().create(level);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(20) == 0) {
            level().addParticle(ParticleTypes.END_ROD, getRandomX(0.4), getY() + 0.2, getRandomZ(0.4), 0, 0.01, 0);
        }
    }
}

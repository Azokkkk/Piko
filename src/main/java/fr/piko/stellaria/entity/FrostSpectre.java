package fr.piko.stellaria.entity;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Spectre de givre : un esprit encapuchonne des friches de givre d'etoile. Il vole sans jamais tomber, erre a 2 a 6 blocs au-dessus du sol
 * (jamais au-dessus du vide : sans bloc solide sous lui, il revient vers le dernier point de survol qu'il a connu, comme le poisson des nues
 * revient vers son ile) et lance un eclat de givre toutes les 2 s sur une cible a 16 blocs ou moins.
 */
public class FrostSpectre extends Monster implements RangedAttackMob {
    /** Le survol : le sol doit etre au moins a 2 blocs sous le spectre, et au plus a 6. */
    public static final int HOVER_MIN = 2;
    public static final int HOVER_MAX = 6;
    /** Un eclat toutes les 2 s (40 ticks), sur une cible a 16 blocs ou moins. */
    public static final int SHOOT_INTERVAL = 40;
    public static final float SHOOT_RANGE = 16;

    /** Le dernier point de survol connu : il y revient quand il n'a plus de sol sous lui. */
    @Nullable
    private BlockPos lastHoverSpot;

    public FrostSpectre(EntityType<? extends FrostSpectre> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    // ------------------------------------------------------------------------------------------------ le survol

    /**
     * La distance (en blocs) entre {@code pos} et le premier bloc solide en dessous, de 1 a 6 ; 0 si aucun n'est solide a 6 blocs ou moins
     * (au-dessus du vide, ou trop haut).
     */
    public static int groundDistance(BlockGetter level, BlockPos pos) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = 1; dy <= HOVER_MAX; dy++) {
            if (level.getBlockState(cursor.set(pos.getX(), pos.getY() - dy, pos.getZ())).isSolid()) {
                return dy;
            }
        }
        return 0;
    }

    /** Vrai si le premier bloc solide sous {@code pos} est de 2 a 6 blocs plus bas ; faux au-dela, trop pres du sol, et au-dessus du vide. */
    public static boolean isHoverSpot(BlockGetter level, BlockPos pos) {
        return groundDistance(level, pos) >= HOVER_MIN;
    }

    /** Un point d'air (le spectre y tient sur deux blocs de haut) ou survoler le sol, a {@code radius} blocs ou moins : null si dix essais n'en trouvent pas. */
    @Nullable
    private BlockPos pickHoverSpot(int radius) {
        BlockPos here = blockPosition();
        for (int i = 0; i < 10; i++) {
            BlockPos spot = here.offset(random.nextInt(2 * radius + 1) - radius, random.nextInt(7) - 3, random.nextInt(2 * radius + 1) - radius);
            if (level().getBlockState(spot).getCollisionShape(level(), spot).isEmpty()
                    && level().getBlockState(spot.above()).getCollisionShape(level(), spot.above()).isEmpty() && isHoverSpot(level(), spot)) {
                return spot;
            }
        }
        return null;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && tickCount % 10 == 0 && isHoverSpot(level(), blockPosition())) {
            lastHoverSpot = blockPosition();
        }
    }

    /** Erre d'un point de survol a l'autre. */
    private static final class HoverWanderGoal extends Goal {
        private final FrostSpectre spectre;
        @Nullable
        private BlockPos target;

        HoverWanderGoal(FrostSpectre spectre) {
            this.spectre = spectre;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (spectre.getRandom().nextInt(30) != 0) {
                return false;
            }
            target = spectre.pickHoverSpot(8);
            return target != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !spectre.getNavigation().isDone();
        }

        @Override
        public void start() {
            spectre.getNavigation().moveTo(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 0.8);
        }
    }

    /** Sans bloc solide sous lui (a 6 blocs ou moins), il revient vers le dernier point de survol connu : toujours avant l'errance et le tir. */
    private static final class ReturnToIslandGoal extends Goal {
        private final FrostSpectre spectre;

        ReturnToIslandGoal(FrostSpectre spectre) {
            this.spectre = spectre;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean lost() {
            return groundDistance(spectre.level(), spectre.blockPosition()) == 0;
        }

        /** Le sondage des blocs est cher : un spectre sur cinq le fait a chaque tick de decision. */
        @Override
        public boolean canUse() {
            return spectre.tickCount % 5 == spectre.getId() % 5 && lost();
        }

        @Override
        public boolean canContinueToUse() {
            return lost();
        }

        @Override
        public void tick() {
            if (spectre.getNavigation().isDone()) {
                BlockPos home = spectre.lastHoverSpot != null ? spectre.lastHoverSpot : spectre.pickHoverSpot(12);
                if (home == null) {
                    return;
                }
                spectre.getNavigation().moveTo(home.getX() + 0.5, home.getY() + 0.5, home.getZ() + 0.5, 1.0);
                if (spectre.getNavigation().isDone()) {  // pas de chemin : on pointe simplement vers lui
                    spectre.getMoveControl().setWantedPosition(home.getX() + 0.5, home.getY() + 0.5, home.getZ() + 0.5, 1.0);
                }
            }
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new ReturnToIslandGoal(this));
        goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, SHOOT_INTERVAL, SHOOT_RANGE));
        goalSelector.addGoal(5, new HoverWanderGoal(this));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // ------------------------------------------------------------------------------------------------ le tir

    /** Un eclat de givre vers la cible, avec l'imprecision du squelette : 14 a Paisible, 10 en Facile, 6 en Normal, 2 en Difficile. */
    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        ThrownFrostShard shard = new ThrownFrostShard(level(), this);
        double dx = target.getX() - getX();
        double dy = target.getY(0.3333333333333333) - shard.getY();
        double dz = target.getZ() - getZ();
        double arc = Math.sqrt(dx * dx + dz * dz) * 0.2;  // la gravite de l'eclat : on vise un peu plus haut
        shard.shoot(dx, dy + arc, dz, 1.6f, 14 - level().getDifficulty().getId() * 4);
        playSound(SoundEvents.SNOW_GOLEM_SHOOT, 1.0f, 1.3f / (getRandom().nextFloat() * 0.4f + 0.8f));
        level().addFreshEntity(shard);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        setAggressive(target != null);  // le modele leve les bras pendant qu'il vise
    }

    /**
     * Monster.checkSpawnRules (PathfinderMob) refuse tout lieu ou getWalkTargetValue est negatif, donc en pleine lumiere : comme le rodeur, le
     * spectre n'apparaitrait jamais a Stellaria, toujours a midi. Le sol, le Paisible, la plateforme et le plafond local restent regles par
     * {@link StellariaMonsterRules}.
     */
    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType reason) {
        return true;
    }

    // ------------------------------------------------------------------------------------------------ le reste

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (lastHoverSpot != null) {
            tag.put("HoverSpot", NbtUtils.writeBlockPos(lastHoverSpot));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, "HoverSpot").ifPresent(pos -> lastHoverSpot = pos);
        // Entity.load relit NoGravity : sans ce tag (/summon, generateur), le spectre tomberait.
        setNoGravity(true);
    }

    // Des sons vanilla : un souffle glace (le vent du breeze) rare et doux, du verre a la blessure et a la mort, plus aigus que d'habitude.

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 1.25f;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 400;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BREEZE_IDLE_AIR;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GLASS_BREAK;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GLASS_BREAK;
    }

    @Override
    public float getSoundVolume() {
        return 0.6f;
    }
}

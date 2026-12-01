package fr.piko.stellaria.entity;

import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Poisson des nues : un petit banc qui nage dans l'air, toujours pres d'une ile. Il erre entre les iles, rentre vers son point
 * d'apparition quand il se retrouve au-dessus du vide, suit un meneur (le banc de la morue, reecrit pour l'air) et fuit quand on le frappe.
 * Comme la meduse, il disparait loin des joueurs (rien a faire : c'est le comportement par defaut des mobs ambiants).
 */
public class Cloudfish extends PathfinderMob {
    /** Au plus six par banc : le maximum des groupes d'apparition. */
    public static final int MAX_SCHOOL_SIZE = 6;
    private static final int ISLAND_BELOW = 8;
    private static final int ISLAND_BESIDE = 4;
    private static final int SPAWN_HEIGHT = 6;

    /** Ou il est apparu : il y rentre quand il se perd au-dessus du vide. */
    @Nullable
    private BlockPos home;
    @Nullable
    private Cloudfish leader;
    private int schoolSize = 1;

    public Cloudfish(EntityType<? extends Cloudfish> type, Level level) {
        super(type, level);
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 3).add(Attributes.FLYING_SPEED, 0.6).add(Attributes.MOVEMENT_SPEED, 0.3);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    // ------------------------------------------------------------------------------------------------ les iles

    /** Vrai si un bloc solide se trouve a 8 blocs ou moins sous `pos`, ou a 4 blocs ou moins sur le cote (a la meme hauteur). */
    public static boolean isNearIsland(LevelReader level, BlockPos pos) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = 1; dy <= ISLAND_BELOW; dy++) {
            if (level.getBlockState(cursor.set(pos.getX(), pos.getY() - dy, pos.getZ())).isSolid()) {
                return true;
            }
        }
        for (int dx = -ISLAND_BESIDE; dx <= ISLAND_BESIDE; dx++) {
            for (int dz = -ISLAND_BESIDE; dz <= ISLAND_BESIDE; dz++) {
                if (level.getBlockState(cursor.set(pos.getX() + dx, pos.getY(), pos.getZ() + dz)).isSolid()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Apparition : dans l'air, pres d'une ile, et pas plus de 6 blocs au-dessus du premier bloc solide en dessous. Le generateur choisit
     * la hauteur au hasard de la base du monde jusqu'au sommet de la colonne : ces 6 blocs au-dessus de chaque ile en sont un petit
     * bout, mais les groupes se posent ensuite a cote, a la meme hauteur.
     */
    public static boolean checkSpawnRules(EntityType<? extends Cloudfish> type, ServerLevelAccessor level, MobSpawnType spawnType, BlockPos pos,
                                          RandomSource random) {
        if (!level.getBlockState(pos).isAir()) {
            return false;
        }
        for (int dy = 1; dy <= SPAWN_HEIGHT; dy++) {
            if (level.getBlockState(pos.below(dy)).isSolid()) {
                return true;
            }
        }
        return false;
    }

    /** Un point d'air a portee d'une ile, vers lequel errer : null si dix essais n'en trouvent pas. */
    @Nullable
    public BlockPos pickWanderTarget(RandomSource random) {
        return pickIslandSpot(random, 8, 3);
    }

    @Nullable
    private BlockPos pickIslandSpot(RandomSource random, int radius, int height) {
        BlockPos here = blockPosition();
        for (int i = 0; i < 10; i++) {
            BlockPos spot = here.offset(random.nextInt(2 * radius + 1) - radius, random.nextInt(2 * height + 1) - height,
                    random.nextInt(2 * radius + 1) - radius);
            if (level().getBlockState(spot).getCollisionShape(level(), spot).isEmpty() && isNearIsland(level(), spot)) {
                return spot;
            }
        }
        return null;
    }

    private BlockPos home() {
        if (home == null) {
            home = blockPosition();
        }
        return home;
    }

    // ------------------------------------------------------------------------------------------------ le banc

    public boolean isFollower() {
        return leader != null && leader.isAlive();
    }

    public boolean hasFollowers() {
        return schoolSize > 1;
    }

    public boolean canBeFollowed() {
        return hasFollowers() && schoolSize < MAX_SCHOOL_SIZE;
    }

    public void startFollowing(Cloudfish leader) {
        this.leader = leader;
        leader.schoolSize++;
    }

    public void stopFollowing() {
        if (leader != null) {
            leader.schoolSize--;
        }
        leader = null;
    }

    /** Mort, disparu ou decharge avec son chunk : un suiveur rend sa place au meneur, qui peut reformer un banc. */
    @Override
    public void remove(RemovalReason reason) {
        stopFollowing();
        super.remove(reason);
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return MAX_SCHOOL_SIZE;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType,
                                        @Nullable SpawnGroupData groupData) {
        super.finalizeSpawn(level, difficulty, spawnType, groupData);
        home = blockPosition();
        if (groupData instanceof SchoolData school) {
            startFollowing(school.leader);
        } else {
            groupData = new SchoolData(this);
        }
        return groupData;
    }

    /** Le premier poisson d'un groupe d'apparition est le meneur des suivants. */
    private static final class SchoolData implements SpawnGroupData {
        final Cloudfish leader;

        SchoolData(Cloudfish leader) {
            this.leader = leader;
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) {
            if (leader != null && !leader.isAlive()) {
                stopFollowing();
            }
            // un meneur resté seul redevient un poisson comme les autres
            if (hasFollowers() && random.nextInt(200) == 1 && level().getEntitiesOfClass(Cloudfish.class, getBoundingBox().inflate(8)).size() <= 1) {
                schoolSize = 1;
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ les buts

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FleeGoal(this));
        goalSelector.addGoal(1, new ReturnHomeGoal(this));
        goalSelector.addGoal(2, new FollowLeaderGoal(this));
        goalSelector.addGoal(3, new WanderGoal(this));
    }

    /** Panique : fuit vers une ile voisine (le but de la meduse chercherait un sol sous ses pieds). */
    private static final class FleeGoal extends PanicGoal {
        private final Cloudfish fish;

        FleeGoal(Cloudfish fish) {
            super(fish, 1.8);
            this.fish = fish;
        }

        @Override
        protected boolean findRandomPosition() {
            BlockPos spot = fish.pickIslandSpot(fish.getRandom(), 10, 4);
            if (spot == null) {
                return false;
            }
            posX = spot.getX() + 0.5;
            posY = spot.getY() + 0.5;
            posZ = spot.getZ() + 0.5;
            return true;
        }
    }

    /** Retour : au-dessus du vide, sans ile a portee, il rentre vers son point d'apparition. */
    private static final class ReturnHomeGoal extends Goal {
        private final Cloudfish fish;

        ReturnHomeGoal(Cloudfish fish) {
            this.fish = fish;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        /** Perdu : sans ile a portee et loin de chez lui. */
        private boolean lost() {
            return fish.blockPosition().distSqr(fish.home()) > 4 && !isNearIsland(fish.level(), fish.blockPosition());
        }

        /** Le sondage des blocs voisins est cher : un poisson sur dix le fait a chaque tick de decision (un tick sur deux). */
        @Override
        public boolean canUse() {
            return fish.tickCount % 10 == fish.getId() % 10 && lost();
        }

        @Override
        public boolean canContinueToUse() {
            return lost();
        }

        @Override
        public void tick() {
            if (fish.getNavigation().isDone()) {
                BlockPos home = fish.home();
                fish.getNavigation().moveTo(home.getX() + 0.5, home.getY() + 0.5, home.getZ() + 0.5, 1.0);
                if (fish.getNavigation().isDone()) {  // trop loin pour un chemin : on pointe simplement vers lui
                    fish.getMoveControl().setWantedPosition(home.getX() + 0.5, home.getY() + 0.5, home.getZ() + 0.5, 1.0);
                }
            }
        }
    }

    /** Banc : on rejoint le meneur le plus proche (comme la morue), puis on le suit en gardant sa place dans l'espace, en l'air. */
    private static final class FollowLeaderGoal extends Goal {
        private final Cloudfish fish;
        private final Vec3 slot;
        private int delay;
        private int recalc;

        FollowLeaderGoal(Cloudfish fish) {
            this.fish = fish;
            this.slot = new Vec3(fish.getRandom().nextDouble() * 3 - 1.5, fish.getRandom().nextDouble() * 2 - 1, fish.getRandom().nextDouble() * 3 - 1.5);
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (fish.hasFollowers()) {
                return false;
            }
            if (fish.isFollower()) {
                return true;
            }
            if (delay > 0) {
                delay--;
                return false;
            }
            delay = 200 + fish.getRandom().nextInt(200);
            List<Cloudfish> near = fish.level().getEntitiesOfClass(Cloudfish.class, fish.getBoundingBox().inflate(8, 6, 8),
                    other -> other.canBeFollowed() || !other.isFollower());
            Cloudfish leader = near.stream().filter(Cloudfish::canBeFollowed).findAny().orElse(fish);
            near.stream().filter(other -> other != leader && !other.isFollower() && !other.hasFollowers()
                    && leader.schoolSize < MAX_SCHOOL_SIZE).forEach(other -> {
                other.startFollowing(leader);
            });
            return fish.isFollower();
        }

        @Override
        public boolean canContinueToUse() {
            return fish.isFollower() && !fish.hasFollowers();
        }

        @Override
        public void start() {
            recalc = 0;
        }

        @Override
        public void stop() {
            fish.stopFollowing();
        }

        @Override
        public void tick() {
            Cloudfish leader = fish.leader;
            if (leader == null || --recalc > 0) {
                return;
            }
            recalc = 10;
            Vec3 goal = leader.position().add(slot);
            if (fish.position().distanceToSqr(goal) > 2.25) {
                fish.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.0);
            }
        }
    }

    /** Errance : de temps en temps, un point d'air a portee d'une ile. */
    private static final class WanderGoal extends Goal {
        private final Cloudfish fish;
        @Nullable
        private BlockPos target;

        WanderGoal(Cloudfish fish) {
            this.fish = fish;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (fish.getRandom().nextInt(20) != 0) {
                return false;
            }
            target = fish.pickWanderTarget(fish.getRandom());
            return target != null;
        }

        @Override
        public boolean canContinueToUse() {
            return !fish.getNavigation().isDone();
        }

        @Override
        public void start() {
            fish.getNavigation().moveTo(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5, 0.8);
        }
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
        tag.put("Home", NbtUtils.writeBlockPos(home()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        NbtUtils.readBlockPos(tag, "Home").ifPresent(pos -> home = pos);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.COD_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.COD_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.3f + random.nextFloat() * 0.3f;
    }
}

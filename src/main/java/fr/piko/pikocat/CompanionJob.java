package fr.piko.pikocat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;

/** Le metier de base : suivre son maitre, s'asseoir sur ordre, et se battre a ses cotes s'il a des griffes. */
public final class CompanionJob implements PikoCatJob {
    private final List<Goal> goals = new ArrayList<>();
    private final List<Goal> targets = new ArrayList<>();

    @Override
    public ResourceLocation id() {
        return PikoCatJobs.COMPANION;
    }

    @Override
    public void start(PikoCat cat) {
        add(cat.goals(), goals, 0, new KnockedOutGoal(cat));
        add(cat.goals(), goals, 1, new FloatGoal(cat));
        add(cat.goals(), goals, 2, new SitWhenOrderedToGoal(cat));
        add(cat.goals(), goals, 3, new MeleeAttackGoal(cat, 1.2, true));
        add(cat.goals(), goals, 6, new FollowOwnerGoal(cat, 1.0, 10f, 2f));
        add(cat.goals(), goals, 8, new WaterAvoidingRandomStrollGoal(cat, 0.8));
        add(cat.goals(), goals, 10, new LookAtPlayerGoal(cat, Player.class, 8f));
        add(cat.goals(), goals, 10, new RandomLookAroundGoal(cat));
        // Sans griffes (ou endormi), il ne cherche jamais de cible
        add(cat.targets(), targets, 1, new OwnerHurtByTargetGoal(cat) {
            @Override
            public boolean canUse() {
                return cat.canFight() && super.canUse();
            }
        });
        add(cat.targets(), targets, 2, new OwnerHurtTargetGoal(cat) {
            @Override
            public boolean canUse() {
                return cat.canFight() && super.canUse();
            }
        });
        add(cat.targets(), targets, 3, new HurtByTargetGoal(cat) {
            @Override
            public boolean canUse() {
                return cat.canFight() && super.canUse();
            }
        });
    }

    /** Endormi (K.O.), il ne bouge, ne saute ni ne tourne la tete : ce goal prend tout et ne fait rien. */
    private static final class KnockedOutGoal extends Goal {
        private final PikoCat cat;

        KnockedOutGoal(PikoCat cat) {
            this.cat = cat;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return cat.isKnockedOut();
        }

        @Override
        public void start() {
            cat.getNavigation().stop();
        }
    }

    private static void add(GoalSelector selector, List<Goal> added, int priority, Goal goal) {
        selector.addGoal(priority, goal);
        added.add(goal);
    }

    @Override
    public void stop(PikoCat cat) {
        goals.forEach(cat.goals()::removeGoal);
        targets.forEach(cat.targets()::removeGoal);
        goals.clear();
        targets.clear();
    }

    @Override
    public CompoundTag save() {
        return new CompoundTag();
    }

    @Override
    public void load(CompoundTag tag) {}
}

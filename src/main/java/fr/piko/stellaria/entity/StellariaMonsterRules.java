package fr.piko.stellaria.entity;

import fr.piko.registry.PikoTags;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * La regle d'apparition commune aux monstres de Stellaria. Stellaria est toujours a midi : la lumiere n'entre donc pas en compte (la
 * regle des monstres vanilla ne les laisserait jamais apparaitre), et la densite est tenue par le sol, la difficulte et un plafond local.
 * Un monstre qui etend Monster doit aussi surcharger checkSpawnRules(LevelAccessor, MobSpawnType) pour rendre vrai : son getWalkTargetValue refuse sinon
 * la pleine lumiere, a part (le spectre et le golem en auront besoin).
 */
public final class StellariaMonsterRules {
    /** Pas d'apparition naturelle quand autant de monstres de la meme espece sont deja a cette distance. */
    public static final int NEIGHBOUR_LIMIT = 2;
    /** Le rayon, en blocs, ou l'on compte les monstres de la meme espece. */
    public static final int NEIGHBOUR_RADIUS = 32;

    private StellariaMonsterRules() {}

    /**
     * Vrai si la difficulte n'est pas Paisible, si le bloc dessous est un sol naturel de Stellaria (jamais la plateforme d'arrivee) et s'il y a
     * moins de deux monstres de la meme espece alentour.
     */
    public static boolean allowedToSpawn(Difficulty difficulty, BlockState below, int sameKindNearby) {
        return difficulty != Difficulty.PEACEFUL && below.is(PikoTags.Blocks.STELLARIA_MONSTER_GROUND) && sameKindNearby < NEIGHBOUR_LIMIT;
    }

    /** La regle d'apparition des trois monstres : elle compte ceux de la meme espece a {@value #NEIGHBOUR_RADIUS} blocs ou moins de {@code pos}. */
    public static <T extends Mob> boolean checkSpawnRules(EntityType<T> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos,
                                                          RandomSource random) {
        int sameKind = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(NEIGHBOUR_RADIUS), mob -> mob.getType() == type && mob.isAlive()).size();
        return allowedToSpawn(level.getDifficulty(), level.getBlockState(pos.below()), sameKind);
    }
}

package fr.piko.stellaria.boss.leviathan;

import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.BREATH_CLOUDS;
import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.BREATH_DAMAGE;
import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.BREATH_DURATION;
import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.COMBAT_STEP;

import fr.piko.registry.PikoSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Le souffle d'un Leviathan : un cone de nuages d'ombre ({@link AreaEffectCloud}), purement visuels, que le Leviathan fait blesser
 * et assombrir a son rythme : les nuages ne donnent aucun effet eux-memes (ils le feraient des 5 ticks, sans avertissement, et a tout
 * ce qui vit, creatifs compris). Le premier coup vient {@link LeviathanMoves#COMBAT_STEP} ticks apres le souffle, une seconde apres
 * son annonce, et l'Obscurite avec lui. Un objet par Leviathan, appele par {@link LeviathanMoves}. Aucun bloc n'est casse. Rien
 * n'est sauve.
 */
final class LeviathanBreath {
    /** Les nuages : le premier a 3 blocs de la tete, puis tous les 2,5 ; le rayon passe de 1,5 a 3. */
    private static final double FIRST = 3;
    private static final double GAP = 2.5;
    private static final double RADIUS_MIN = 1.5;
    private static final double RADIUS_MAX = 3;
    private static final int DARKNESS_TICKS = 60;

    private final VoidLeviathan boss;
    private final LeviathanMoves moves;
    /** Les nuages de son souffle, encore la, et le temps de jeu de leurs prochains degats. */
    private final List<AreaEffectCloud> clouds = new ArrayList<>();
    private long nextHurt;

    LeviathanBreath(VoidLeviathan boss, LeviathanMoves moves) {
        this.boss = boss;
        this.moves = moves;
    }

    /**
     * Souffle vers {@code target} : {@link LeviathanMoves#BREATH_CLOUDS} nuages d'ombre le long d'un cone, de la tete vers la cible, a
     * 3 ; 5,5 ; 8 et 10,5 blocs de la tete a l'horizontale, au niveau des pieds de la cible (ils doivent toucher les joueurs, qui sont
     * sur la plateforme, pas sous son ventre), d'un rayon de 1,5 a 3. Ils durent {@link LeviathanMoves#BREATH_DURATION} ticks et
     * ne donnent aucun effet ; toutes les {@link LeviathanMoves#COMBAT_STEP} ticks, le premier {@link LeviathanMoves#COMBAT_STEP}
     * ticks apres le souffle, le Leviathan fait {@link LeviathanMoves#BREATH_DAMAGE} et donne l'Obscurite aux joueurs vises qui sont
     * dans un de ses nuages (voir {@link #hurtInClouds}). Rend les nuages.
     */
    List<AreaEffectCloud> breathAt(Vec3 target) {
        if (!(boss.level() instanceof ServerLevel level)) {
            return List.of();
        }
        Vec3 head = boss.position();
        double dx = target.x - head.x, dz = target.z - head.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        // une cible a la verticale de la tete n'a pas de cote : il souffle devant lui
        Vec3 ahead = flat < 1.0e-6 ? Vec3.directionFromRotation(0, boss.getYRot()) : new Vec3(dx / flat, 0, dz / flat);
        List<AreaEffectCloud> made = new ArrayList<>();
        for (int i = 0; i < BREATH_CLOUDS; i++) {
            double along = FIRST + GAP * i;
            AreaEffectCloud cloud = new AreaEffectCloud(level, head.x + ahead.x * along, target.y, head.z + ahead.z * along);
            cloud.setOwner(boss);
            cloud.setRadius((float) Mth.lerp(i / (BREATH_CLOUDS - 1.0), RADIUS_MIN, RADIUS_MAX));
            cloud.setDuration(BREATH_DURATION);
            cloud.setWaitTime(0);
            cloud.setParticle(ParticleTypes.SQUID_INK);
            level.addFreshEntity(cloud);
            made.add(cloud);
        }
        if (clouds.isEmpty()) {
            nextHurt = level.getGameTime() + COMBAT_STEP;
        }
        clouds.addAll(made);
        level.broadcastEntityEvent(boss, VoidLeviathan.EVENT_BREATH);
        boss.playSound(PikoSounds.LEVIATHAN_BREATH.get(), 2f, 1f);
        level.sendParticles(ParticleTypes.SQUID_INK, head.x, head.y + 1, head.z, 30, 0.6, 0.6, 0.6, 0.1);
        return made;
    }

    /**
     * Toutes les {@link LeviathanMoves#COMBAT_STEP} ticks : 2 degats et l'Obscurite ({@link #DARKNESS_TICKS} ticks) a chaque joueur
     * vise dans un de ses nuages (une fois, meme dans plusieurs). Ni creatif ni spectateur n'est vise. Un joueur blesse recule
     * (recul vanilla) : le Leviathan le marque en danger, comme pour la plongee et le tourbillon, et le retour d'arene le ramene s'il tombe.
     */
    void hurtInClouds(long now) {
        if (clouds.isEmpty() || now < nextHurt) {
            return;
        }
        nextHurt = now + COMBAT_STEP;
        clouds.removeIf(Entity::isRemoved);
        for (ServerPlayer player : moves.targets()) {
            if (!moves.stillTargeted(player)) {
                continue;
            }
            for (AreaEffectCloud cloud : clouds) {
                if (inside(cloud, player)) {
                    player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_TICKS));
                    if (player.hurt(boss.damageSources().indirectMagic(cloud, boss), BREATH_DAMAGE)) {
                        boss.markEndangered(player);
                    }
                    break;
                }
            }
        }
    }

    /** Ses nuages disparaissent avec lui (il est retire du niveau). */
    void dismiss() {
        clouds.forEach(Entity::discard);
        clouds.clear();
    }

    /** Dans le nuage comme le nuage lui-meme le compte pour ses effets : sa boite plate, et le rayon a l'horizontale depuis son centre. */
    private static boolean inside(AreaEffectCloud cloud, Player player) {
        double dx = player.getX() - cloud.getX(), dz = player.getZ() - cloud.getZ();
        return cloud.getBoundingBox().intersects(player.getBoundingBox()) && dx * dx + dz * dz <= (double) cloud.getRadius() * cloud.getRadius();
    }
}

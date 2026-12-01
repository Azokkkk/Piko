package fr.piko.stellaria.boss.leviathan;

import static fr.piko.stellaria.boss.leviathan.VoidLeviathan.WHIRLPOOL_PULL;
import static fr.piko.stellaria.boss.leviathan.VoidLeviathan.WHIRLPOOL_TICKS;
import static fr.piko.stellaria.boss.leviathan.VoidLeviathan.WHIRLPOOL_WARNING;

import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.AbyssLayout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Le tourbillon d'un Leviathan en seconde phase : il s'annonce {@link VoidLeviathan#WHIRLPOOL_WARNING} ticks (des spirales de
 * particules sur chaque plateforme, et le son du tourbillon, aucun degat), puis tire {@link VoidLeviathan#WHIRLPOOL_TICKS} ticks les
 * joueurs vises, vers le bord de leur plateforme : chacun recoit {@link VoidLeviathan#WHIRLPOOL_PULL} de vitesse a l'horizontale, loin
 * du centre de la plateforme la plus proche. Un joueur ainsi pousse vers le vide est en danger, comme apres une plongee : le retour
 * d'arene le ramene. Un objet par Leviathan, appele par {@link LeviathanMoves}, qui garde le rythme et les joueurs vises. Aucun bloc
 * n'est casse. Rien n'est sauve.
 */
final class LeviathanWhirlpool {
    /** Les spirales : un point tous les 5 ticks, deux bras de cinq points par plateforme, qui tournent et filent vers le bord. */
    private static final int SPIRAL_EVERY = 5;
    private static final int ARMS = 2;
    private static final int POINTS = 5;
    private static final DustParticleOptions SPIRAL = new DustParticleOptions(new Vector3f(0.35f, 0.4f, 1f), 1.3f);

    private final VoidLeviathan boss;
    private final LeviathanMoves moves;
    /** Le centre et le rayon de chaque plateforme de l'abime (la centrale, puis nord, est, sud, ouest), pris au debut du tourbillon. */
    private List<Platform> platforms = List.of();
    /** Les ticks passes depuis le debut du tourbillon ; -1 hors tourbillon. */
    private int elapsed = -1;

    LeviathanWhirlpool(VoidLeviathan boss, LeviathanMoves moves) {
        this.boss = boss;
        this.moves = moves;
    }

    /** Un tourbillon est annonce ou tire. */
    boolean active() {
        return elapsed >= 0;
    }

    /** Annonce un tourbillon, tout de suite : le son, puis {@link VoidLeviathan#WHIRLPOOL_WARNING} ticks de spirales avant la premiere poussee. */
    void start() {
        List<BlockPos> centers = AbyssLayout.platformCenters(boss.altar());
        List<Platform> made = new ArrayList<>();
        for (int i = 0; i < centers.size(); i++) {
            made.add(new Platform(centers.get(i), i == 0 ? AbyssLayout.PLATFORM_RADIUS : AbyssLayout.SIDE_RADIUS));
        }
        platforms = List.copyOf(made);
        elapsed = 0;
        boss.playSound(PikoSounds.LEVIATHAN_WHIRLPOOL.get(), 2f, 1f);
    }

    /** Un pas : appele a chaque tick par {@link LeviathanMoves}. Les spirales vont de bout en bout ; la poussee vient apres l'annonce. */
    void tick(ServerLevel level) {
        if (elapsed < 0) {
            return;
        }
        if (elapsed % SPIRAL_EVERY == 0) {
            spirals(level);
        }
        if (elapsed >= WHIRLPOOL_WARNING) {
            pull();
        }
        if (++elapsed >= WHIRLPOOL_WARNING + WHIRLPOOL_TICKS) {
            elapsed = -1;
        }
    }

    /** Arrete le tourbillon (repos, retour au calme). */
    void stop() {
        elapsed = -1;
    }

    /**
     * Chaque joueur vise recoit {@link VoidLeviathan#WHIRLPOOL_PULL} de vitesse a l'horizontale, loin du centre de la plateforme la plus
     * proche, et est en danger. La liste des joueurs vises a jusqu'a 20 ticks : un joueur parti, mort, en creatif ou spectateur depuis
     * n'est pas touche. Un joueur au centre pile n'a pas de bord le plus proche : rien. Le serveur ne deplace pas un joueur :
     * {@code hurtMarked} envoie sa vitesse a son client.
     */
    private void pull() {
        for (ServerPlayer player : moves.targets()) {
            if (!moves.stillTargeted(player)) {
                continue;
            }
            Vec3 away = outward(player.position());
            if (away.equals(Vec3.ZERO)) {
                continue;
            }
            player.setDeltaMovement(player.getDeltaMovement().add(away.scale(WHIRLPOOL_PULL)));
            player.hurtMarked = true;
            boss.markEndangered(player);
        }
    }

    /** Le vecteur horizontal unitaire qui eloigne {@code at} du centre de la plateforme la plus proche (a l'horizontale) ; nul au centre pile. */
    private Vec3 outward(Vec3 at) {
        Vec3 nearest = Vec3.ZERO;
        double best = Double.MAX_VALUE;
        for (Platform platform : platforms) {
            double dx = at.x - platform.center().x, dz = at.z - platform.center().z;
            double distance = dx * dx + dz * dz;
            if (distance < best) {
                best = distance;
                nearest = new Vec3(dx, 0, dz);
            }
        }
        double length = nearest.length();
        return length < 1.0e-6 ? Vec3.ZERO : nearest.scale(1 / length);
    }

    /**
     * Des spirales sur chaque plateforme, a la hauteur du sol : deux bras de cinq points qui tournent et glissent du centre vers le bord
     * (le sens de la poussee), pour que le joueur voie ou le tourbillon l'emmene.
     */
    private void spirals(ServerLevel level) {
        double flow = elapsed / (double) SPIRAL_EVERY * 0.3;
        for (Platform platform : platforms) {
            Vec3 center = platform.center();
            for (int arm = 0; arm < ARMS; arm++) {
                for (int point = 0; point < POINTS; point++) {
                    double along = ((point + flow) % POINTS) / POINTS;
                    double angle = Math.PI * arm + along * Math.PI * 1.5 + elapsed * 0.1;
                    double radius = platform.radius() * along;
                    level.sendParticles(SPIRAL, center.x + Math.cos(angle) * radius, center.y + 0.3, center.z + Math.sin(angle) * radius,
                            1, 0, 0, 0, 0);
                }
            }
        }
    }

    /** Une plateforme : le centre de sa surface, et son rayon. */
    private record Platform(Vec3 center, double radius) {
        Platform(BlockPos floor, double radius) {
            this(Vec3.atBottomCenterOf(floor.above()), radius);
        }
    }
}

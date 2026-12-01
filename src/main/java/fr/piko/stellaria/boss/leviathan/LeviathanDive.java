package fr.piko.stellaria.boss.leviathan;

import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.DIVE_DAMAGE;
import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.DIVE_KNOCKBACK;
import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.DIVE_REACH;
import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.DIVE_SPEED;
import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.DIVE_WARNING;
import static fr.piko.stellaria.boss.leviathan.LeviathanMoves.DIVE_WIDTH;

import fr.piko.registry.PikoSounds;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * La plongee d'un Leviathan : il decide d'une ligne, vole jusqu'a son depart (l'approche), l'annonce 30 ticks (la tete attend, une
 * ligne de particules marque le trajet, aucun degat), puis la suit a grande vitesse : les joueurs vises a portee de la tete sont
 * touches, une fois chacun. Un objet par Leviathan, appele par {@link LeviathanMoves}, qui garde le vol libre et les joueurs vises.
 * Aucun bloc n'est casse : la tete ne fait que passer. Rien n'est sauve.
 */
public final class LeviathanDive {
    /** Avant d'annoncer, il vole jusqu'a cette distance du depart (le reste se fait en glissant pendant l'annonce), au plus ce nombre de ticks. */
    private static final double APPROACH_ARRIVE = 6;
    private static final int APPROACH_LIMIT = 100;
    /** La ligne de particules : un point tous les 1,5 bloc, renouvelee tous les 5 ticks d'annonce. */
    private static final double LINE_STEP = 1.5;
    private static final int LINE_EVERY = 5;
    private static final DustParticleOptions LINE = new DustParticleOptions(new Vector3f(0.55f, 0.25f, 1f), 1.6f);

    /**
     * Une plongee : le depart et l'arrivee de la tete (la position de l'entite, pas son centre), et les ticks d'annonce qui restent
     * ({@code 0} une fois la plongee lancee).
     */
    public record Dive(Vec3 from, Vec3 to, int warningLeft) {}

    private final VoidLeviathan boss;
    private final LeviathanMoves moves;
    /** La plongee annoncee ou lancee, rien en dehors. */
    @Nullable
    private Dive dive;
    /** Les joueurs deja touches par la plongee en cours : une seule fois chacun. */
    private final Set<UUID> struck = new HashSet<>();
    /** La plongee decidee, avant l'annonce : il vole d'abord jusqu'a son depart. */
    @Nullable
    private Dive approach;
    private int approachTicks;

    LeviathanDive(VoidLeviathan boss, LeviathanMoves moves) {
        this.boss = boss;
        this.moves = moves;
    }

    /**
     * La ligne d'une plongee : horizontale, a hauteur des pieds de la cible + 1, elle passe par la cible et par le centre de l'arene
     * {@code home} ; ses deux bouts sont a {@link LeviathanMoves#DIVE_REACH} du centre, a l'horizontale (le Leviathan ne sort pas de
     * son arene). Il part du bout le plus proche de lui, en {@code leviathan}. Une cible au centre n'a pas de direction : la ligne
     * vient de lui.
     */
    static Dive aimDive(Vec3 home, Vec3 target, Vec3 leviathan) {
        double dx = target.x - home.x, dz = target.z - home.z;
        if (dx * dx + dz * dz < 1.0e-6) {
            dx = home.x - leviathan.x;
            dz = home.z - leviathan.z;
        }
        double length = Math.sqrt(dx * dx + dz * dz);
        // vraiment au meme point que lui : n'importe quelle direction
        double ux = length < 1.0e-6 ? 1 : dx / length, uz = length < 1.0e-6 ? 0 : dz / length;
        double y = target.y + 1;
        Vec3 near = new Vec3(home.x + ux * DIVE_REACH, y, home.z + uz * DIVE_REACH);
        Vec3 far = new Vec3(home.x - ux * DIVE_REACH, y, home.z - uz * DIVE_REACH);
        return near.distanceToSqr(leviathan) <= far.distanceToSqr(leviathan) ? new Dive(near, far, DIVE_WARNING) : new Dive(far, near, DIVE_WARNING);
    }

    /** Une plongee est en cours : decidee et en approche, annoncee ou lancee. */
    boolean active() {
        return dive != null || approach != null;
    }

    /** La plongee annoncee ou lancee ; rien avant l'annonce (il vole encore jusqu'au depart) ni apres l'arrivee. */
    @Nullable
    Dive pending() {
        return dive;
    }

    /** La plongee decidee : il vole d'abord jusqu'a son depart. */
    void plan(Dive decided) {
        approachTicks = 0;
        approach = decided;
    }

    /**
     * Commence la plongee : le rugissement, puis {@link LeviathanMoves#DIVE_WARNING} ticks d'annonce (la tete rejoint {@code from} et
     * attend, une ligne de particules marque le trajet, aucun degat), puis la tete suit la ligne jusqu'a {@code to}.
     */
    void start(Vec3 from, Vec3 to) {
        approach = null;
        struck.clear();
        dive = new Dive(from, to, DIVE_WARNING);
        boss.level().broadcastEntityEvent(boss, VoidLeviathan.EVENT_ROAR);
        boss.playSound(PikoSounds.LEVIATHAN_ROAR.get(), 2f, 1f);
        boss.playSound(PikoSounds.LEVIATHAN_DIVE.get(), 2f, 1f);
    }

    /**
     * Un pas de la plongee, de son approche ou de son annonce. Vrai si la tete est conduite par elle ce tick ; faux s'il n'y a rien
     * en cours, ou que la plongee vient de finir : le vol libre reprend.
     */
    boolean tick(ServerLevel level) {
        if (dive == null) {
            if (approach == null) {
                return false;
            }
            // il vole jusqu'au depart ; arrive (ou trop long), il l'annonce
            Dive decided = approach;
            if (boss.position().distanceToSqr(decided.from()) > APPROACH_ARRIVE * APPROACH_ARRIVE && ++approachTicks <= APPROACH_LIMIT) {
                moves.flyToward(decided.from());
                return true;
            }
            start(decided.from(), decided.to());
        }
        Dive current = dive;
        Vec3 line = current.to().subtract(current.from());
        double length = line.length();
        Vec3 along = length < 1.0e-6 ? Vec3.directionFromRotation(0, boss.getYRot()) : line.scale(1 / length);
        if (current.warningLeft() > 0) {
            announce(level, current, along);
            return true;
        }
        return cross(current, along, length);
    }

    /**
     * Un tick d'annonce : la tete glisse jusqu'au depart a la vitesse du vol, tourne vers l'arrivee, et attend ; la ligne de particules
     * se renouvelle. Au dernier tick, elle est exactement au depart et face a la ligne.
     */
    private void announce(ServerLevel level, Dive current, Vec3 along) {
        int left = current.warningLeft() - 1;
        dive = new Dive(current.from(), current.to(), left);
        Vec3 toStart = current.from().subtract(boss.position());
        double gap = toStart.length();
        boss.setDeltaMovement(gap < 1.0e-3 ? Vec3.ZERO : toStart.scale(Math.min(VoidLeviathan.FLY_SPEED, gap) / gap));
        if (left == 0) {
            boss.setPos(current.from());
            boss.setDeltaMovement(Vec3.ZERO);
            moves.turnToward(along, 180, 90);
            level.broadcastEntityEvent(boss, VoidLeviathan.EVENT_DIVE);
        } else {
            moves.turnToward(along, 2 * LeviathanMoves.MAX_YAW_TURN, 2 * LeviathanMoves.MAX_PITCH_TURN);
        }
        if (current.warningLeft() % LINE_EVERY == 0) {
            markLine(level, current);
        }
    }

    /**
     * Un tick de plongee : les joueurs a portee de la tete sont touches, puis la tete avance sur la ligne, sans depasser l'arrivee.
     * Faux quand elle est arrivee.
     */
    private boolean cross(Dive current, Vec3 along, double length) {
        strike(along);
        double remaining = length - boss.position().subtract(current.from()).dot(along);
        if (remaining <= 1.0e-3) {
            dive = null;
            return false;
        }
        moves.turnToward(along, 180, 90);
        boss.setDeltaMovement(along.scale(Math.min(DIVE_SPEED, remaining)));
        return true;
    }

    /**
     * Les joueurs vises a {@link LeviathanMoves#DIVE_WIDTH} ou moins de la tete prennent {@link LeviathanMoves#DIVE_DAMAGE}, une seule
     * fois par plongee, et un recul hors de la ligne ; ils sont en danger : un nouveau venu repousse hors de la plateforme est ramene
     * par le retour d'arene.
     */
    private void strike(Vec3 along) {
        Vec3 head = moves.head();
        DamageSource source = boss.damageSources().mobAttack(boss);
        for (ServerPlayer player : moves.targets()) {
            if (!moves.stillTargeted(player) || struck.contains(player.getUUID())
                    || player.getBoundingBox().distanceToSqr(head) > DIVE_WIDTH * DIVE_WIDTH) {
                continue;
            }
            struck.add(player.getUUID());
            player.hurt(source, DIVE_DAMAGE);
            Vec3 away = awayFromLine(player.position().subtract(head), along);
            player.knockback(DIVE_KNOCKBACK, -away.x, -away.z);
            player.hurtMarked = true;
            boss.markEndangered(player);
        }
    }

    /** Le vecteur horizontal unitaire qui eloigne de la ligne, du cote de {@code offset} (le cote gauche de la ligne si le joueur est dessus). */
    private static Vec3 awayFromLine(Vec3 offset, Vec3 along) {
        double flat = Math.sqrt(along.x * along.x + along.z * along.z);
        Vec3 left = flat < 1.0e-6 ? new Vec3(1, 0, 0) : new Vec3(-along.z / flat, 0, along.x / flat);
        return offset.dot(left) < 0 ? left.scale(-1) : left;
    }

    /** La ligne de la plongee, en particules, au niveau du centre de la tete. */
    private static void markLine(ServerLevel level, Dive dive) {
        Vec3 line = dive.to().subtract(dive.from());
        int points = Math.max(1, (int) Math.ceil(line.length() / LINE_STEP));
        for (int i = 0; i <= points; i++) {
            Vec3 at = dive.from().add(line.scale((double) i / points));
            level.sendParticles(LINE, at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
        }
    }
}

package fr.piko.stellaria.boss.devourer;

import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.boss.BossCover;
import fr.piko.tool.Devouring;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * La devoration du Devoreur d'etoiles : un objet par Devoreur, appele a chaque tick de combat apres l'eveil. Elle ne vise que les joueurs de
 * {@link StarDevourer#targets()}, chacun son tour dans l'ordre des UUID, toutes les {@link #DEVOUR_EVERY} ticks ({@link #DEVOUR_EVERY_FAST}
 * en derniere phase).
 * <p>
 * L'annonce : le geste {@link StarDevourer#EVENT_DEVOUR} (la gueule s'ouvre ; son rayon part a 1 s), la succion, et toutes les
 * {@link #LINE_EVERY} ticks une ligne sombre de la gueule aux yeux de la cible, qui la suit. {@link #DEVOUR_WARNING} ticks plus tard, le
 * rayon : seul un abri ({@link BossCover}, les pylones d'ancrage) l'arrete, en particules jusqu'au bloc ; sinon, la cible prend
 * {@link #DEVOUR_SHARE} de ses PV max (degats d'astre) et l'objet qu'elle tient alors a ses impregnations devorees ({@link Devouring}) :
 * changer d'arme pendant l'annonce sauve l'arme. La cible est reverifiee a chaque tick de l'annonce et au rayon ({@link StarDevourer#fights}) :
 * qui passe en creatif, meurt, part ou se teleporte hors de l'arene n'est ni frappe ni marque.
 * <p>
 * L'attente : une devoration due ({@link #due}) est lancee par l'enchainement du Devoreur, quand rien d'autre n'est en cours
 * ({@link StarDevourer#attackBusy}, souvenir ou singularite), apres son repit ({@link StarDevourer#CHAIN_GAP}) et a son tour ; son minuteur
 * reste a 0. Epuise, rien ne commence et le minuteur attend ; une devoration en cours va a son terme. {@link #stop} annule tout ; rien
 * n'est sauve : un Devoreur relu repart du minuteur plein.
 */
public final class DevourerMoves {
    /** Toutes les 120 ticks (premiere et seconde phase), 80 en derniere ; 20 ticks d'annonce ; 35 % des PV max. */
    public static final int DEVOUR_EVERY = 120;
    public static final int DEVOUR_EVERY_FAST = 80;
    public static final int DEVOUR_WARNING = 20;
    public static final float DEVOUR_SHARE = 0.35f;
    /** La ligne sombre de l'annonce : toutes les 2 ticks, 20 points violet nuit de taille 1,5. */
    private static final int LINE_EVERY = 2;
    private static final int LINE_POINTS = 20;
    private static final DustParticleOptions DARK = new DustParticleOptions(new Vector3f(0x2A / 255f, 0x13 / 255f, 0x40 / 255f), 1.5f);
    /** Le rayon : 24 points, un sur deux de lumiere et d'encre. */
    private static final int RAY_POINTS = 24;
    private static final float VOLUME = 2f;

    private final StarDevourer devourer;
    /** Ticks avant la prochaine devoration ; a 0, elle est due (et attend). Pas sauve. */
    private int timer = DEVOUR_EVERY;
    /** Le joueur vise par la devoration en cours ; null : pas de devoration. */
    @Nullable
    private ServerPlayer target;
    /** Les ticks passes depuis l'annonce : le rayon part a {@link #DEVOUR_WARNING}. */
    private int age;
    /** L'UUID du dernier joueur vise : la suivante vise celui qui vient apres lui. Pas sauve. */
    @Nullable
    private UUID lastInTurn;

    DevourerMoves(StarDevourer devourer) {
        this.devourer = devourer;
    }

    /** Le rythme de la devoration dans cette phase : {@link #DEVOUR_EVERY}, puis {@link #DEVOUR_EVERY_FAST} en derniere phase. */
    public static int every(StarDevourer.Phase phase) {
        return phase == StarDevourer.Phase.LAST ? DEVOUR_EVERY_FAST : DEVOUR_EVERY;
    }

    /** Une devoration est en cours (de l'annonce au rayon). */
    public boolean busy() {
        return target != null;
    }

    /** L'UUID du joueur vise par la devoration en cours, ou null. */
    @Nullable
    public UUID devourTarget() {
        return target == null ? null : target.getUUID();
    }

    /** Le joueur vise par la devoration en cours, ou null : le Devoreur se tourne vers lui (l'oeil vise). */
    @Nullable
    ServerPlayer target() {
        return target;
    }

    /**
     * Une devoration tout de suite, sur la cible suivante (sauf si une devoration est deja en cours, ou si personne ne se bat) ; le minuteur
     * repart. Publique : les tests l'appellent ; elle n'attend ni le minuteur, ni les autres attaques, ni la fin de
     * l'epuisement.
     */
    public void devour() {
        if (busy() || !(devourer.level() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer next = devourer.nextInTurn(lastInTurn);
        if (next != null) {
            start(level, next);
        }
    }

    /**
     * Un tick de combat, apres l'eveil : la devoration en cours avance (l'annonce, puis le rayon) ; puis, s'il n'est pas epuise, le minuteur
     * descend (jamais au-dessus du rythme de la phase : il raccourcit en derniere phase). A 0, elle est due : l'enchainement du Devoreur la
     * lance.
     */
    public void tick(ServerLevel level) {
        if (target != null) {
            advance(level);
        }
        if (devourer.isExhausted()) {
            return;
        }
        timer = Math.min(timer, every(devourer.phase()));
        if (timer > 0) {
            timer--;
        }
    }

    /** Une devoration est due : son minuteur est a 0, aucune n'est en cours, et un joueur se bat. */
    boolean due() {
        return timer == 0 && !busy() && devourer.nextInTurn(lastInTurn) != null;
    }

    /** Repos, mort ou chargement : la devoration en cours s'arrete sans frapper, le tour est oublie et le minuteur repart plein. */
    public void stop() {
        target = null;
        age = 0;
        lastInTurn = null;
        timer = every(devourer.phase());
    }

    /** L'annonce sur {@code next} : le geste, la succion et la premiere ligne ; le minuteur repart. */
    private void start(ServerLevel level, ServerPlayer next) {
        target = next;
        age = 0;
        lastInTurn = next.getUUID();
        timer = every(devourer.phase());
        devourer.launched(StarDevourer.Attack.DEVOUR);
        devourer.gesture(StarDevourer.EVENT_DEVOUR);
        level.playSound(null, devourer.getX(), devourer.getY(0.5), devourer.getZ(), PikoSounds.STAR_DEVOURER_SUCTION.get(), SoundSource.HOSTILE,
                VOLUME, 1f);
        line(level, devourer.maw(), next.getEyePosition(), LINE_POINTS, DARK, DARK);
    }

    /** Un tick de l'annonce : sa cible perdue, elle s'arrete ; sinon la ligne (toutes les 2 ticks), et a la fin, le rayon. */
    private void advance(ServerLevel level) {
        ServerPlayer player = target;
        if (!stillTargeted(player)) {
            target = null;
            return;
        }
        age++;
        if (age < DEVOUR_WARNING) {
            if (age % LINE_EVERY == 0) {
                line(level, devourer.maw(), player.getEyePosition(), LINE_POINTS, DARK, DARK);
            }
            return;
        }
        target = null;
        ray(level, player);
    }

    /**
     * Le rayon, de la gueule aux yeux de {@code player} : un pylone sur la ligne l'arrete (rien d'autre, un mur ordinaire ne compte pas) ;
     * sinon la frappe d'astre, puis, si elle porte, la devoration de l'objet qu'il tient.
     */
    private void ray(ServerLevel level, ServerPlayer player) {
        Vec3 maw = devourer.maw();
        Vec3 eyes = player.getEyePosition();
        Optional<BlockPos> cover = BossCover.coverOnSight(level, maw, eyes);
        level.playSound(null, devourer.getX(), devourer.getY(0.5), devourer.getZ(), PikoSounds.STAR_DEVOURER_BEAM.get(), SoundSource.HOSTILE,
                VOLUME, 1f);
        if (cover.isPresent()) {
            line(level, maw, Vec3.atCenterOf(cover.get()), RAY_POINTS, ParticleTypes.END_ROD, ParticleTypes.SQUID_INK);
            return;
        }
        line(level, maw, eyes, RAY_POINTS, ParticleTypes.END_ROD, ParticleTypes.SQUID_INK);
        if (devourer.strike(player, StarDevourer.Strike.DEVOUR, DEVOUR_SHARE)) {
            Devouring.devour(player.getMainHandItem(), level.getGameTime());
        }
    }

    /** Toujours un joueur du combat : il se bat (reverifie a chaque tick) et il est encore dans les cibles. */
    private boolean stillTargeted(ServerPlayer player) {
        return devourer.fights(player) && devourer.targets().contains(player);
    }

    /** Une ligne de {@code points} particules de {@code from} a {@code to}, en alternant {@code even} et {@code odd}. */
    private static void line(ServerLevel level, Vec3 from, Vec3 to, int points, ParticleOptions even, ParticleOptions odd) {
        for (int i = 0; i < points; i++) {
            Vec3 at = from.lerp(to, (i + 0.5) / points);
            level.sendParticles(i % 2 == 0 ? even : odd, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }
}

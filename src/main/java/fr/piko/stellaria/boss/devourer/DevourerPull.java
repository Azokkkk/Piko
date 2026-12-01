package fr.piko.stellaria.boss.devourer;

import fr.piko.network.StarPullPayload;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.boss.ParryItems;
import java.util.List;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * L'attraction du Devoreur, une par Devoreur : a chaque tick de combat apres son eveil (epuise compris), chaque cible qui se bat encore
 * recoit un {@link StarPullPayload}, un petit vecteur horizontal vers le milieu du bloc central, que son client ajoute a sa vitesse (voir le
 * plafond de {@link StarPullPayload#apply}). Le serveur ne touche ni a la vitesse ni au drapeau de mouvement : un paquet de mouvement
 * remplacerait toute la vitesse du client et couperait sauts et chutes. C'est la gravite de l'Etoile mourante, avec une autre force.
 * <p>
 * La force ({@link #strength}) : {@link #BASE} a {@link #FAR} blocs et au-dela, qui monte jusqu'a x {@link #NEAR_FACTOR} a {@link #NEAR}
 * blocs et en deca ; x 1,4 en derniere phase, doublee par un mangeur accroche ; la singularite l'ecrase a {@link #SINGULARITY}.
 * L'ancre d'eternite la divise par deux, depuis n'importe quelle case de l'inventaire, et on n'en sent que le quart en l'air (la traine en
 * l'air est quatre fois plus faible qu'au sol). On marche contre la base ; en derniere phase avec un mangeur, on ne tient qu'en sprintant.
 * <p>
 * Elle s'accompagne de debris qui tournent en spirale vers la gueule, et de la succion, au centre.
 */
public final class DevourerPull {
    /** La base : 0,045 par tick a 12 blocs et au-dela, jusqu'a x 1,5 (0,0675) a 3,5 blocs et en deca ; nulle a moins d'un bloc du centre. */
    public static final double BASE = 0.045;
    public static final double NEAR = 3.5;
    public static final double FAR = 12.0;
    public static final double NEAR_FACTOR = 1.5;
    public static final double STOP = 1.0;
    /**
     * x 0,25 en l'air ; x 1,4 en derniere phase (pas plus : avec la base de 0,045, on y tient encore en marchant contre, et en sprintant
     * contre un mangeur) ; x 2 avec un mangeur ; x 0,5 avec l'ancre.
     */
    public static final double AIR_FACTOR = 0.25;
    public static final double LAST_FACTOR = 1.4;
    public static final double EATER_FACTOR = 2;
    public static final double ANCHOR_FACTOR = 0.5;
    /** L'ecrasement de la singularite, a la place de la base, de la phase et du mangeur ; on y echappe a 2,5 blocs du pylone allume. */
    public static final double SINGULARITY = 0.475;
    public static final double REFUGE = 2.5;
    /** Les debris : toutes les 5 ticks, 24 points en spirale, du rayon 22 au rayon 4, qui montent vers la gueule en tournant. */
    public static final int DEBRIS_EVERY = 5;
    public static final int DEBRIS_POINTS = 24;
    public static final double DEBRIS_OUTER = 22;
    public static final double DEBRIS_INNER = 4;
    /** La spirale fait un tour et quart du bord au centre, et tourne de 0,05 radian par tick. */
    private static final double DEBRIS_TURNS = 1.25;
    private static final double DEBRIS_SPIN = 0.05;
    /** Du niveau ou l'on se tient (+ 0,5) a 3 blocs plus haut, au centre. */
    private static final double DEBRIS_RISE = 3;
    /** La succion, au centre, toutes les 40 ticks, au volume 2 : elle s'entend sur tout le Puits. */
    public static final int SUCTION_EVERY = 40;
    private static final float SUCTION_VOLUME = 2f;

    /** Pour les tests : prevenu de chaque coup envoye a un joueur (en plus du paquet), avec le vecteur envoye. Nul en jeu. */
    @Nullable
    public static BiConsumer<ServerPlayer, Vec3> onPull;

    private final StarDevourer devourer;

    DevourerPull(StarDevourer devourer) {
        this.devourer = devourer;
    }

    /**
     * La force d'un coup, en blocs par tick, a {@code distance} blocs du milieu du bloc central. Sous l'ecrasement ({@code crushing}),
     * {@link #SINGULARITY} remplace la base, la derniere phase et le mangeur ; l'ancre et l'air comptent toujours.
     */
    public static double strength(double distance, boolean last, boolean eater, boolean anchor, boolean airborne, boolean crushing) {
        double strength;
        if (crushing) {
            strength = SINGULARITY;
        } else {
            // la proximite : 0 a 12 blocs et au-dela, 1 a 3,5 blocs et en deca
            double near = Mth.clamp((FAR - distance) / (FAR - NEAR), 0, 1);
            strength = BASE * (1 + (NEAR_FACTOR - 1) * near);
            if (last) {
                strength *= LAST_FACTOR;
            }
            if (eater) {
                strength *= EATER_FACTOR;
            }
        }
        if (anchor) {
            strength *= ANCHOR_FACTOR;
        }
        if (airborne) {
            strength *= AIR_FACTOR;
        }
        return strength;
    }

    /** Le coup d'un tick : horizontal, de {@code strength}, de {@code pos} vers le milieu du bloc central ; nul a moins de {@link #STOP} bloc. */
    public static Vec3 delta(BlockPos center, Vec3 pos, double strength) {
        double dx = center.getX() + 0.5 - pos.x;
        double dz = center.getZ() + 0.5 - pos.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        return distance < STOP ? Vec3.ZERO : new Vec3(dx / distance * strength, 0, dz / distance * strength);
    }

    /**
     * Un tick d'attraction (le Devoreur l'appelle apres son eveil) : un coup a chaque cible qui se bat encore (la liste a jusqu'a 20 ticks ;
     * {@link StarDevourer#fights} regarde l'arene : un joueur teleporte loin n'est ni attire ni ecrase, meme par la singularite), puis les
     * debris et la succion a leur heure. En l'air, c'est ce que dit son client : pas au sol, ou en vol.
     */
    void tick(ServerLevel level, List<ServerPlayer> targets) {
        BlockPos center = devourer.center();
        boolean last = devourer.phase() == StarDevourer.Phase.LAST;
        for (ServerPlayer player : targets) {
            if (!devourer.fights(player)) {
                continue;
            }
            Vec3 pos = player.position();
            boolean airborne = !player.onGround() || player.getAbilities().flying;
            boolean anchor = ParryItems.has(player, PikoItems.ETERNITY_ANCHOR.get());
            double strength = strength(WellLayout.flat(center, pos), last, devourer.eaterOn(player), anchor, airborne, devourer.crushes(player));
            Vec3 delta = delta(center, pos, strength);
            if (delta.equals(Vec3.ZERO)) {
                continue;
            }
            PacketDistributor.sendToPlayer(player, new StarPullPayload(delta.x, delta.z));
            BiConsumer<ServerPlayer, Vec3> listener = onPull;
            if (listener != null) {
                listener.accept(player, delta);
            }
        }
        // l'heure se compte depuis la fin de l'eveil : la premiere succion part avec le premier coup
        int ticks = devourer.clock() - StarDevourer.AWAKEN_TICKS;
        if (ticks % DEBRIS_EVERY == 0) {
            debris(level, center, ticks);
        }
        if (ticks % SUCTION_EVERY == 0) {
            level.playSound(null, devourer.getX(), devourer.getY(0.5), devourer.getZ(), PikoSounds.STAR_DEVOURER_SUCTION.get(), SoundSource.HOSTILE,
                    SUCTION_VOLUME, 1f);
        }
    }

    /** Les debris : une spirale de points, un sur deux de portail inverse et d'encre, du bord vers la gueule, qui tourne avec le temps. */
    private static void debris(ServerLevel level, BlockPos center, int ticks) {
        double x = center.getX() + 0.5, y = center.getY() + 1.5, z = center.getZ() + 0.5;
        for (int i = 0; i < DEBRIS_POINTS; i++) {
            double inward = (double) i / (DEBRIS_POINTS - 1);
            double radius = DEBRIS_OUTER + (DEBRIS_INNER - DEBRIS_OUTER) * inward;
            double angle = ticks * DEBRIS_SPIN + inward * DEBRIS_TURNS * Math.PI * 2;
            ParticleOptions type = i % 2 == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.SQUID_INK;
            level.sendParticles(type, x + Math.cos(angle) * radius, y + DEBRIS_RISE * inward, z + Math.sin(angle) * radius,
                    1, 0.15, 0.15, 0.15, 0.01);
        }
    }
}

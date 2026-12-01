package fr.piko.stellaria.boss.leviathan;

import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.boss.StellariaBoss;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Les mouvements et les attaques d'un Leviathan : un objet par Leviathan, appele par son pas d'IA. Sans attaque en cours, il tourne
 * autour de son point d'attache. Il ne se deplace jamais par la physique : chaque tick, sa vitesse est refaite de son cap, donc ni
 * l'eau, ni un ventilateur, ni un joueur ne le poussent.
 * <p>
 * Cette classe garde le vol (le cercle, et la passe qui l'amene sur un joueur pour le mordre), le rythme, les joueurs vises et la
 * morsure ; la plongee (annoncee par une ligne de particules, il traverse l'arene sur cette ligne) est dans {@link LeviathanDive},
 * le souffle (un cone de nuages d'ombre) dans {@link LeviathanBreath}, le tourbillon de la seconde phase (il tire les joueurs vers le
 * bord de leur plateforme) dans {@link LeviathanWhirlpool}, et les methodes publiques d'ici leur passent la main. Chaque
 * attaque s'annonce au moins une seconde avant de toucher, avec un son et des particules : la morsure ne part donc que pendant une
 * passe annoncee, une fois son annonce passee, jamais seule. Aucune attaque ne casse de bloc. Elles ne visent que les joueurs de la
 * liste {@link #targets()}, rafraichie toutes les {@link #COMBAT_STEP} ticks : jamais de recherche dans le niveau a chaque tick.
 * Rien de cet etat n'est sauve.
 */
public final class LeviathanMoves {
    /** Virage maximal par tick, en degres : au cap 0,6 bloc par tick, un rayon de virage de 7 blocs, de quoi suivre un cercle de 14. */
    static final float MAX_YAW_TURN = 5;
    static final float MAX_PITCH_TURN = 4;
    /** Il ne monte ni ne pique a plus que cela : le corps reste un serpent qui nage, pas une vrille. */
    static final float MAX_PITCH = 55;
    /** Il vise le point du cercle a cet angle devant lui (radians) : plus c'est grand, plus il coupe vers le cercle. */
    private static final double LEAD = 0.4;

    /** Ticks d'annonce d'une plongee : la ligne de particules est la, personne n'est touche. */
    public static final int DIVE_WARNING = 30;
    public static final float DIVE_DAMAGE = 14;
    /** Recul d'un joueur touche, hors de la ligne (comme {@code LivingEntity.knockback}). */
    public static final double DIVE_KNOCKBACK = 2.0;
    /** Un joueur est touche a cette distance ou moins de la tete. */
    public static final double DIVE_WIDTH = 2.0;
    /** Blocs par tick pendant la plongee. */
    public static final double DIVE_SPEED = 1.2;
    /** Les deux bouts de la ligne sont a cette distance du centre de l'arene, a l'horizontale. */
    public static final double DIVE_REACH = 18;
    public static final int DIVE_EVERY = 160;
    public static final float BITE_DAMAGE = 12;
    public static final double BITE_REACH = 3;
    public static final int BITE_COOLDOWN = 40;
    public static final int BREATH_EVERY = 200;
    public static final int BREATH_CLOUDS = 4;
    public static final int BREATH_DURATION = 160;
    public static final float BREATH_DAMAGE = 2;
    /** Il decide et rafraichit ses cibles toutes les 20 ticks. */
    public static final int COMBAT_STEP = 20;
    /** Une passe toutes les 120 ticks : il quitte son cercle et fonce sur un joueur pour le mordre. */
    public static final int PASS_EVERY = 120;
    /** Ticks entre l'annonce d'une passe (rugissement, particules) et sa premiere morsure possible : le joueur la voit venir. */
    public static final int PASS_WARNING = 20;
    /** Une passe qui n'a pas mordu finit apres ces ticks : il reprend son cercle. */
    public static final int PASS_LIMIT = 60;
    /** Il ne lance une passe que sur un joueur a cette distance ou plus de sa tete : 3 de portee de morsure, et 12 blocs de vol, 20 ticks a 0,6. */
    public static final double PASS_MIN_DISTANCE = 15;
    /** Le point que la passe vise est a cette distance ou moins du centre de l'arene (le boss est ramene chez lui a plus de 40). */
    public static final double PASS_REACH = 24;

    /** Le rugissement qui annonce une passe : celui de la plongee (volume 2, hauteur 1), plus aigu et plus doux, pour qu'on ne les confonde pas. */
    private static final float PASS_ROAR_VOLUME = 1.6f;
    private static final float PASS_ROAR_PITCH = 1.35f;

    private final VoidLeviathan boss;
    private final LeviathanDive dive;
    private final LeviathanBreath breath;
    private final LeviathanWhirlpool whirlpool;
    /** Les joueurs vises, rafraichis toutes les {@link #COMBAT_STEP} ticks (voir {@link #targets()}). */
    private List<ServerPlayer> targets = List.of();
    private int diveTimer;
    private int breathTimer;
    private int passTimer;
    /** Le tourbillon ne court qu'en seconde phase, avec une cible : le premier vient {@link VoidLeviathan#WHIRLPOOL_EVERY} ticks apres son debut. */
    private int whirlpoolTimer;
    /** Le joueur sur qui il fonce, et les ticks depuis l'annonce de la passe ; rien hors passe. */
    @Nullable
    private ServerPlayer passTarget;
    private int passTicks;
    /** Temps de jeu avant lequel il ne mord plus. */
    private long nextBite;

    LeviathanMoves(VoidLeviathan boss) {
        this.boss = boss;
        this.dive = new LeviathanDive(boss, this);
        this.breath = new LeviathanBreath(boss, this);
        this.whirlpool = new LeviathanWhirlpool(boss, this);
    }

    /**
     * Un pas : appele a chaque tick serveur par {@link VoidLeviathan}. Toutes les {@link #COMBAT_STEP} ticks, les cibles sont
     * rafraichies et il decide ; a chaque tick, pendant une passe, il tente de mordre (annonce passee), les nuages blessent a leur
     * rythme, et il vole (ou plonge).
     */
    void tick(ServerLevel level) {
        if (boss.tickCount % COMBAT_STEP == 0) {
            refreshTargets(level);
            decide();
        }
        biteTargets();
        breath.hurtInClouds(level.getGameTime());
        whirlpool.tick(level);
        if (!dive.tick(level)) {
            if (passTarget != null) {
                flyPass(level);
            } else {
                circle();
            }
        }
    }

    /** Ses nuages disparaissent avec lui (il est retire du niveau). */
    void dismiss() {
        breath.dismiss();
    }

    // ------------------------------------------------------------------------------------------------ les joueurs vises

    /**
     * Les joueurs vises : ni spectateur, ni creatif, ni machine, vivants, a 48 blocs ou moins. Rafraichie toutes les {@link #COMBAT_STEP}
     * ticks, jamais cherchee dans le niveau entre-temps.
     */
    public List<ServerPlayer> targets() {
        return targets;
    }

    private void refreshTargets(ServerLevel level) {
        List<ServerPlayer> found = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (stillTargeted(player) && !player.isFakePlayer()
                    && player.distanceToSqr(boss) <= (double) StellariaBoss.ARENA_RANGE * StellariaBoss.ARENA_RANGE) {
                found.add(player);
            }
        }
        targets = List.copyOf(found);
    }

    /**
     * La liste a jusqu'a 20 ticks : un joueur mort, parti, passe en creatif ou en spectateur depuis n'est plus touche. Les joueurs de
     * la liste sont des objets vivants du niveau, leur position est celle de maintenant.
     */
    boolean stillTargeted(ServerPlayer player) {
        return player.isAlive() && player.level() == boss.level() && !player.isSpectator() && !player.isCreative();
    }

    /** Le centre de sa tete. */
    Vec3 head() {
        return boss.getBoundingBox().getCenter();
    }

    private double reachSqr(Player player) {
        return player.getBoundingBox().distanceToSqr(head());
    }

    // ------------------------------------------------------------------------------------------------ le rythme

    /**
     * Avec une cible, une plongee toutes les 160 ticks (il vole d'abord jusqu'au depart, puis l'annonce et la plongee suivent), un
     * souffle toutes les 200 et une passe toutes les 120 : une seule a la fois, la plongee avant le souffle avant la passe, et une
     * attaque due attend la fin de celle en cours. En seconde phase, un tourbillon toutes les {@link VoidLeviathan#WHIRLPOOL_EVERY}
     * ticks, le premier apres ce delai : il passe avant les autres (sans lui, elles le feraient attendre sans fin), jamais pendant une
     * plongee (son approche comprise) ni une passe, et aucune autre attaque ne part pendant son annonce ni sa poussee. Les delais ne
     * courent qu'avec une cible.
     */
    private void decide() {
        if (targets.isEmpty()) {
            return;
        }
        ServerPlayer target = targets.get(boss.getRandom().nextInt(targets.size()));
        diveTimer += COMBAT_STEP;
        breathTimer += COMBAT_STEP;
        passTimer += COMBAT_STEP;
        if (boss.phase() == VoidLeviathan.Phase.DEEP) {
            whirlpoolTimer += COMBAT_STEP;
        }
        if (dive.active() || passTarget != null || whirlpool.active()) {
            return;
        }
        if (whirlpoolTimer >= VoidLeviathan.WHIRLPOOL_EVERY) {
            whirlpoolTimer = 0;
            whirlpool.start();
        } else if (diveTimer >= DIVE_EVERY) {
            diveTimer = 0;
            dive.plan(LeviathanDive.aimDive(Vec3.atBottomCenterOf(boss.home()), target.position(), boss.position()));
        } else if (breathTimer >= BREATH_EVERY) {
            breathTimer = 0;
            breath.breathAt(target.position());
        } else if (passTimer >= PASS_EVERY) {
            passOnFarPlayer();
        }
    }

    /** Une passe sur un joueur vise a {@link #PASS_MIN_DISTANCE} ou plus de la tete, au hasard ; sans un tel joueur, elle attend le pas suivant. */
    private void passOnFarPlayer() {
        Vec3 head = head();
        List<ServerPlayer> far = targets.stream()
                .filter(player -> player.getEyePosition().distanceToSqr(head) >= PASS_MIN_DISTANCE * PASS_MIN_DISTANCE).toList();
        if (!far.isEmpty()) {
            passTimer = 0;
            startPass(far.get(boss.getRandom().nextInt(far.size())));
        }
    }

    // ------------------------------------------------------------------------------------------------ la plongee et le souffle

    /** La ligne d'une plongee : voir {@link LeviathanDive#aimDive}. */
    public static LeviathanDive.Dive aimDive(Vec3 home, Vec3 target, Vec3 leviathan) {
        return LeviathanDive.aimDive(home, target, leviathan);
    }

    /**
     * Decide une plongee, comme au rythme : il vole d'abord jusqu'a {@code from} sans rien annoncer, puis l'annonce ({@link #startDive})
     * et la lance. Tant qu'il vole jusqu'au depart, {@link #pendingDive()} ne la donne pas.
     */
    public void planDive(Vec3 from, Vec3 to) {
        passTarget = null;
        dive.plan(new LeviathanDive.Dive(from, to, DIVE_WARNING));
    }

    /** Commence la plongee : voir {@link LeviathanDive#start}. */
    public void startDive(Vec3 from, Vec3 to) {
        passTarget = null;
        dive.start(from, to);
    }

    /** La plongee annoncee ou lancee ; rien avant l'annonce (il vole encore jusqu'au depart) ni apres l'arrivee. */
    @Nullable
    public LeviathanDive.Dive pendingDive() {
        return dive.pending();
    }

    /** Souffle vers {@code target} : voir {@link LeviathanBreath#breathAt}. Rend les nuages. */
    public List<AreaEffectCloud> breathAt(Vec3 target) {
        return breath.breathAt(target);
    }

    // ------------------------------------------------------------------------------------------------ le tourbillon

    /** Annonce un tourbillon, tout de suite, comme au rythme : voir {@link LeviathanWhirlpool#start}. */
    public void startWhirlpool() {
        whirlpool.start();
    }

    /** Un tourbillon est annonce ou tire. */
    public boolean isWhirlpoolActive() {
        return whirlpool.active();
    }

    /** Retour a la premiere phase : plus de tourbillon, et son rythme repart de zero a la prochaine seconde phase. */
    void calm() {
        whirlpool.stop();
        whirlpoolTimer = 0;
    }

    // ------------------------------------------------------------------------------------------------ la morsure

    /**
     * La morsure ne se tente que pendant une passe, une fois son annonce passee (la morsure de la passe a la priorite sur toute autre
     * attaque : elle s'est annoncee). A chaque tick : le joueur de la passe d'abord, puis les autres joueurs vises a portee de la tete ;
     * une seule par tick, et rien pendant une plongee ou le delai. Hors passe, personne n'est mordu, meme a cote de la tete.
     */
    private void biteTargets() {
        if (passTarget == null || announcingPass() || dive.active() || boss.level().getGameTime() < nextBite) {
            return;
        }
        if (stillTargeted(passTarget) && tryBite(passTarget)) {
            return;
        }
        for (ServerPlayer player : targets) {
            if (stillTargeted(player) && tryBite(player)) {
                return;
            }
        }
    }

    /**
     * Hors plongee (decidee, annoncee ou lancee), si la tete est a {@link #BITE_REACH} ou moins du joueur et que le delai de
     * {@link #BITE_COOLDOWN} ticks est passe : {@link #BITE_DAMAGE} degats. Vrai s'il a mordu. Pendant les {@link #PASS_WARNING} ticks
     * qui suivent l'annonce d'une passe, il ne mord personne ; une morsure met fin a la passe. Le rythme ne l'appelle que pendant une
     * passe ({@link #biteTargets}) ; elle reste appelable directement. Une morsure qui blesse recule (recul vanilla) : le joueur est
     * en danger, comme pour la plongee et le tourbillon, et le retour d'arene le ramene s'il tombe sous l'arene.
     */
    public boolean tryBite(ServerPlayer player) {
        long now = boss.level().getGameTime();
        if (dive.active() || now < nextBite || announcingPass() || reachSqr(player) > BITE_REACH * BITE_REACH) {
            return false;
        }
        nextBite = now + BITE_COOLDOWN;
        passTarget = null;
        boss.level().broadcastEntityEvent(boss, VoidLeviathan.EVENT_BITE);
        boss.playSound(PikoSounds.LEVIATHAN_BITE.get(), 1.5f, 1f);
        if (player.hurt(boss.damageSources().mobAttack(boss), BITE_DAMAGE)) {
            boss.markEndangered(player);
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------ la passe

    /**
     * Annonce une passe sur {@code target} : un rugissement aigu (celui de la plongee, a une autre hauteur : le grondement d'ambiance
     * joue au hasard, il n'annoncerait rien) et des particules sombres a la tete ; il quitte son cercle et fonce sur le
     * joueur (a hauteur des yeux), sans mordre avant {@link #PASS_WARNING} ticks. La passe finit a la morsure, apres
     * {@link #PASS_LIMIT} ticks, ou si le joueur n'est plus un joueur vise (mort, parti, creatif, spectateur). Faux, sans rien faire,
     * pendant une plongee.
     */
    public boolean startPass(ServerPlayer target) {
        if (dive.active() || !(boss.level() instanceof ServerLevel level)) {
            return false;
        }
        passTarget = target;
        passTicks = 0;
        boss.playSound(PikoSounds.LEVIATHAN_ROAR.get(), PASS_ROAR_VOLUME, PASS_ROAR_PITCH);
        darken(level, 30);
        return true;
    }

    /** Il fonce sur un joueur : la passe est annoncee et n'a pas fini. */
    public boolean isPassing() {
        return passTarget != null;
    }

    /** La passe est annoncee depuis moins de {@link #PASS_WARNING} ticks : pas de morsure. */
    private boolean announcingPass() {
        return passTarget != null && passTicks < PASS_WARNING;
    }

    /** Un tick de passe : il fonce sur le joueur, qui reste vise ; les particules sombres se renouvellent pendant l'annonce. */
    private void flyPass(ServerLevel level) {
        if (!stillTargeted(passTarget) || passTicks >= PASS_LIMIT) {
            passTarget = null;
            circle();
            return;
        }
        if (passTicks < PASS_WARNING && passTicks % 5 == 0) {
            darken(level, 8);
        }
        passTicks++;
        flyToward(passAim(passTarget));
    }

    /**
     * Le point que la tete (la position de l'entite : son centre est un bloc plus haut) vise pour que son centre soit a hauteur des
     * yeux du joueur, sans s'eloigner de plus de {@link #PASS_REACH} du centre de l'arene : un joueur plus loin n'est pas rejoint.
     */
    private Vec3 passAim(ServerPlayer target) {
        Vec3 center = Vec3.atBottomCenterOf(boss.home());
        Vec3 offset = target.getEyePosition().subtract(0, 1, 0).subtract(center);
        double length = offset.length();
        return center.add(length > PASS_REACH ? offset.scale(PASS_REACH / length) : offset);
    }

    private void darken(ServerLevel level, int count) {
        Vec3 head = head();
        level.sendParticles(ParticleTypes.SQUID_INK, head.x, head.y, head.z, count, 0.6, 0.6, 0.6, 0.1);
    }

    // ------------------------------------------------------------------------------------------------ le vol

    /**
     * Tourne autour de l'autel, au rayon et a la hauteur voulus. Le point vise est sur le cercle, {@link #LEAD} radians devant la
     * tete ; il est un peu plus loin du centre (rayon / cos), pour que la tete se stabilise sur le cercle et pas juste dedans.
     */
    private void circle() {
        Vec3 center = Vec3.atBottomCenterOf(boss.home());
        Vec3 pos = boss.position();
        double angle = Math.atan2(pos.z - center.z, pos.x - center.x) + LEAD;
        double radius = VoidLeviathan.CIRCLE_RADIUS / Math.cos(LEAD);
        double height = boss.altar().getY() + VoidLeviathan.CIRCLE_HEIGHT;
        flyToward(new Vec3(center.x + Math.cos(angle) * radius, height, center.z + Math.sin(angle) * radius));
    }

    /** Tourne vers {@code target} (virage limite), puis avance a {@link VoidLeviathan#FLY_SPEED}, le corps dans le sens du vol. */
    void flyToward(Vec3 target) {
        boss.setDeltaMovement(turnToward(target.subtract(boss.position()), MAX_YAW_TURN, MAX_PITCH_TURN).scale(VoidLeviathan.FLY_SPEED));
    }

    /** Tourne vers {@code toward} (virages limites a {@code yawStep} et {@code pitchStep} degres), le corps dans le sens du nez ; rend la direction du nez. */
    Vec3 turnToward(Vec3 toward, float yawStep, float pitchStep) {
        float wantedYaw = (float) (Mth.atan2(toward.z, toward.x) * Mth.RAD_TO_DEG) - 90;
        float wantedPitch = (float) -(Mth.atan2(toward.y, Math.sqrt(toward.x * toward.x + toward.z * toward.z)) * Mth.RAD_TO_DEG);
        float yaw = Mth.approachDegrees(boss.getYRot(), wantedYaw, yawStep);
        float pitch = Mth.clamp(Mth.approachDegrees(boss.getXRot(), wantedPitch, pitchStep), -MAX_PITCH, MAX_PITCH);
        boss.setYRot(yaw);
        boss.setXRot(pitch);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        return Vec3.directionFromRotation(pitch, yaw);
    }
}

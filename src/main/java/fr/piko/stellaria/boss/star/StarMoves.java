package fr.piko.stellaria.boss.star;

import fr.piko.network.StarPullPayload;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.CrownLayout;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Les attaques de l'Etoile mourante : un objet par Etoile, appele par son pas d'IA ({@link DyingStar}), uniquement quand elle se bat
 * (pas au repos). Elle ne vise que les joueurs de {@link DyingStar#targets()}, rafraichie toutes les 20 ticks : jamais de recherche dans
 * le niveau a chaque tick. Aucune attaque ne casse de bloc. Chacune s'annonce (particules et son) avant de toucher, et chacune fait des
 * degats, met le feu et ajoute de la chaleur ({@link StarHeat#add}). Seul le rythme de la seconde phase est sauve ({@link #save}) ; les
 * ondes, les taches et la gravite en cours ne le sont pas.
 * <p>
 * Premiere phase : l'eruption (une onde de feu qui court sur le sol de l'arene depuis le dessous de l'Etoile : on la saute), les taches
 * solaires (des ombres rondes annoncees au sol, puis une explosion sur chacune) et le contact (la brulure de qui touche l'Etoile, en
 * toute phase). Seconde phase : les naines blanches ({@link WhiteDwarf}, lancees au debut puis toutes les 800 ticks) et la gravite (un
 * tirage des joueurs vers l'Etoile, annonce 30 ticks avant). Les attaques des phases suivantes s'ajouteront a {@link #decide}.
 */
public final class StarMoves {
    /** L'eruption : toutes les 160 ticks, 20 ticks de gonflement, puis l'onde court a 0,5 bloc par tick jusqu'au bord de l'arene. */
    public static final int ERUPTION_EVERY = 160;
    public static final int ERUPTION_WARNING = 20;
    public static final double ERUPTION_SPEED = 0.5;
    public static final float ERUPTION_DAMAGE = 10;
    public static final float ERUPTION_HEAT = 15;
    /** Un joueur dont les pieds sont a plus que cela au-dessus du sol a saute l'onde. */
    public static final double JUMP_CLEARANCE = 0.6;
    /**
     * L'onde court sur l'anneau : elle ne touche pas plus d'un bloc sous son sol (comme les taches), ni au-dela de ce rayon autour de l'axe
     * de la Couronne (le dernier bloc de l'anneau finit a 16,5 blocs de l'axe, et un joueur tient sur son bord jusqu'a 0,3 bloc plus loin).
     * Sans cela, centree sous une Etoile qui derive a 14 blocs de l'axe, elle irait a 30 blocs, hors de l'anneau.
     */
    public static final double ERUPTION_DEPTH = 1;
    public static final double ERUPTION_REACH = CrownLayout.RING_OUTER + 1;
    /** Les taches solaires : toutes les 120 ticks, 30 ticks d'annonce, 12 degats dans un rayon de 2,5 blocs. */
    public static final int SUNSPOT_EVERY = 120;
    public static final int SUNSPOT_WARNING = 30;
    public static final double SUNSPOT_RADIUS = 2.5;
    public static final float SUNSPOT_DAMAGE = 12;
    public static final float SUNSPOT_HEAT = 10;
    /** Une tache ne touche que les pieds a moins de 3 blocs au-dessus du sol (et pas plus d'un bloc dessous). */
    public static final double SUNSPOT_REACH = 3;
    /** Au plus 6 taches a la fois. */
    public static final int SUNSPOT_MAX = 6;
    /** Le contact : 6 degats, de la chaleur, et au plus une brulure par joueur toutes les 20 ticks. */
    public static final float CONTACT_DAMAGE = 6;
    public static final float CONTACT_HEAT = 10;
    public static final int CONTACT_COOLDOWN = 20;
    /** Le corps de l'Etoile compte un peu plus large que sa boite pour le contact. */
    public static final double CONTACT_MARGIN = 0.1;
    /** Le feu de toute attaque : 4 secondes. */
    public static final int FIRE_TICKS = 80;

    /** Les naines : un lancer au debut de la seconde phase, puis toutes les 800 ticks. */
    public static final int DWARFS_EVERY = 800;
    /** La gravite : toutes les 300 ticks, 30 ticks d'annonce, puis 60 ticks de tirage de 0,08 bloc par tick vers l'Etoile. */
    public static final int GRAVITY_EVERY = 300;
    public static final int GRAVITY_WARNING = 30;
    public static final int GRAVITY_TICKS = 60;
    public static final double GRAVITY_PULL = 0.08;
    /** La vitesse horizontale que le tirage ne fait pas depasser (le client l'applique), et la distance sous laquelle il s'arrete. */
    public static final double GRAVITY_MAX_SPEED = 0.3;
    private static final double GRAVITY_STOP = 1.5;

    /** Au plus ce nombre de points d'une onde par tick (les particules passent par le niveau : pas de lag). */
    private static final int RING_POINTS_MAX = 40;

    private final DyingStar star;
    /** Une onde d'eruption : son centre au sol, ses ticks depuis le depart, son rayon, et ceux qu'elle a deja touches. */
    private static final class Wave {
        final Vec3 center;
        int ticks;
        double radius;
        final Set<UUID> hit = new HashSet<>();
        /** La distance de chaque joueur au centre au tick precedent : l'onde le touche quand l'ecart distance - rayon change de signe. */
        final Map<UUID, Double> lastDistance = new HashMap<>();

        Wave(Vec3 center) {
            this.center = center;
        }
    }

    /** Une tache annoncee : son point au sol et ses ticks depuis l'annonce. */
    private static final class Spot {
        final double x;
        final double z;
        int ticks;

        Spot(double x, double z) {
            this.x = x;
            this.z = z;
        }
    }

    private final List<Wave> waves = new ArrayList<>();
    private final List<Spot> spots = new ArrayList<>();
    /** Temps de jeu avant lequel un joueur n'est plus brule par contact. */
    private final Map<UUID, Long> nextContact = new HashMap<>();
    private int eruptionTimer;
    private int sunspotTimer;
    private int dwarfTimer;
    private int gravityTimer;
    /** La seconde phase a deja lance ses naines (la premiere salve part des qu'elle commence). Sauve, avec les deux delais qui suivent. */
    private boolean dwarfsStarted;
    /** Ticks restants d'annonce, puis de tirage de la gravite. */
    private int gravityWarning;
    private int gravityPull;
    @Nullable
    private BiConsumer<ServerPlayer, Vec3> pullListener;
    /** La derniere phase : la charge et l'eclat de la supernova. */
    private final StarSupernova supernova;

    StarMoves(DyingStar star) {
        this.star = star;
        this.supernova = new StarSupernova(star, this);
    }

    /** La supernova de la derniere phase. */
    public StarSupernova supernova() {
        return supernova;
    }

    /**
     * La phase change. Sous 25 % des PV, les naines en vol sont retirees et la gravite s'arrete (aucune ne repart) ; la supernova
     * commence. En sortant de la derniere phase (soin), la charge s'arrete.
     */
    void phaseChanged(DyingStar.Phase phase) {
        if (phase == DyingStar.Phase.SUPERNOVA) {
            gravityWarning = 0;
            gravityPull = 0;
            star.setGravity(DyingStar.Gravity.NONE);
            dwarfsStarted = false;
            removeDwarfs();
        } else {
            supernova.pause();
        }
    }

    /** Le coup de gravite d'un tick : un vecteur horizontal de {@link #GRAVITY_PULL} du joueur vers l'Etoile, sans y ; nul a moins de 1,5 bloc. */
    public static Vec3 pullDelta(Vec3 star, Vec3 player) {
        double dx = star.x - player.x;
        double dz = star.z - player.z;
        double distance = Math.sqrt(horizontalSqr(dx, dz));
        return distance < GRAVITY_STOP ? Vec3.ZERO : new Vec3(dx / distance * GRAVITY_PULL, 0, dz / distance * GRAVITY_PULL);
    }

    /** Pour les tests : prevenu de chaque coup envoye a un joueur (en plus du paquet). */
    public void onPull(BiConsumer<ServerPlayer, Vec3> listener) {
        pullListener = listener;
    }

    /** Une naine par joueur, de une a trois. */
    public static int dwarfCount(int players) {
        return Mth.clamp(players, 1, 3);
    }

    /** 3 taches pour un joueur, une de plus par joueur en plus, 6 au plus. */
    public static int sunspotCount(int players) {
        return Math.min(SUNSPOT_MAX, 3 + Math.max(0, players - 1));
    }

    /**
     * Un pas : appele a chaque tick serveur, une fois les cibles rafraichies. Toutes les 20 ticks, l'Etoile decide ; a chaque tick, les
     * ondes courent, les taches murissent et le contact brule.
     */
    void tick(ServerLevel level) {
        if (star.tickCount % DyingStar.TARGET_EVERY == 0) {
            decide(level);
        }
        tickWaves(level);
        tickSpots(level);
        tickGravity(level);
        contact(level);
        if (star.phase() == DyingStar.Phase.SUPERNOVA) {
            supernova.tick(level);
        }
    }

    /** Fin de combat (repos, mort) : plus d'onde ni de tache, et le rythme repart de zero. */
    void stop() {
        waves.clear();
        spots.clear();
        nextContact.clear();
        eruptionTimer = 0;
        sunspotTimer = 0;
        dwarfTimer = 0;
        gravityTimer = 0;
        dwarfsStarted = false;
        gravityWarning = 0;
        gravityPull = 0;
        star.setGravity(DyingStar.Gravity.NONE);
        removeDwarfs();
        supernova.stop();
    }

    /** Une onde est en route (annoncee ou courante). */
    public boolean isErupting() {
        return !waves.isEmpty();
    }

    /** Des taches sont annoncees. */
    public boolean hasSunspots() {
        return !spots.isEmpty();
    }

    /**
     * Les delais ne courent qu'avec une cible, et seulement dans la phase des attaques : eruption et taches en premiere phase (la supernova a son propre rythme). Une attaque due attend la fin de la precedente de son espece.
     */
    private void decide(ServerLevel level) {
        long now = level.getGameTime();
        nextContact.values().removeIf(time -> time <= now);
        if (star.targets().isEmpty()) {
            return;
        }
        switch (star.phase()) {
            case BURNING -> {
                burning();
                dwarfsStarted = false;
            }
            case DWARFS -> {
                burning();
                secondPhase(level);
            }
            case SUPERNOVA -> {
                // pendant la charge, ni eruption ni tache ne partent (celles en route finissent) ; entre deux supernovas, comme en premiere phase
                if (!supernova.charging()) {
                    burning();
                }
            }
        }
    }

    private void burning() {
        eruptionTimer += DyingStar.TARGET_EVERY;
        sunspotTimer += DyingStar.TARGET_EVERY;
        if (eruptionTimer >= ERUPTION_EVERY && waves.isEmpty()) {
            eruptionTimer = 0;
            eruption();
        }
        if (sunspotTimer >= SUNSPOT_EVERY && spots.isEmpty()) {
            sunspotTimer = 0;
            sunspots();
        }
    }

    /**
     * Les naines et la gravite : les naines partent des que la phase commence, puis toutes les {@link #DWARFS_EVERY} ticks ; la gravite
     * vient toutes les {@link #GRAVITY_EVERY} ticks (la premiere, apres ce delai) et attend la fin de la precedente.
     */
    private void secondPhase(ServerLevel level) {
        if (!dwarfsStarted) {
            dwarfsStarted = true;
            dwarfTimer = 0;
            gravityTimer = 0;
            launchDwarfs(level);
            return;
        }
        dwarfTimer += DyingStar.TARGET_EVERY;
        gravityTimer += DyingStar.TARGET_EVERY;
        if (dwarfTimer >= DWARFS_EVERY) {
            dwarfTimer = 0;
            launchDwarfs(level);
        }
        if (gravityTimer >= GRAVITY_EVERY && gravityWarning == 0 && gravityPull == 0) {
            gravityTimer = 0;
            gravity();
        }
    }

    /** Le sol de l'arene : le dessus de l'anneau, ou se tiennent les joueurs. */
    private double floor() {
        return star.arenaFloorY() + 1.0;
    }

    // ------------------------------------------------------------------------------------------------ l'eruption

    /**
     * Annonce une eruption, tout de suite : le sol gonfle sous l'Etoile pendant {@link #ERUPTION_WARNING} ticks (particules, grondement),
     * puis l'onde court a {@link #ERUPTION_SPEED} bloc par tick jusqu'au bord de l'arene. Publique : la naine qui retombe en lance une.
     */
    public void eruption() {
        if (!(star.level() instanceof ServerLevel level)) {
            return;
        }
        Wave wave = new Wave(new Vec3(star.getX(), floor(), star.getZ()));
        waves.add(wave);
        star.gesture(DyingStar.EVENT_ERUPTION);
        level.playSound(null, wave.center.x, wave.center.y, wave.center.z, PikoSounds.STAR_ERUPTION.get(), SoundSource.HOSTILE, 4f, 1f);
    }

    private void tickWaves(ServerLevel level) {
        Iterator<Wave> it = waves.iterator();
        while (it.hasNext()) {
            Wave wave = it.next();
            wave.ticks++;
            if (wave.ticks <= ERUPTION_WARNING) {
                swell(level, wave);
                continue;
            }
            double before = wave.radius;
            wave.radius += ERUPTION_SPEED;
            if (wave.radius > DyingStar.ARENA_RADIUS) {
                it.remove();
                wave.lastDistance.clear();
                continue;
            }
            ring(level, wave);
            hitByWave(wave, before);
        }
    }

    /** Le gonflement : un anneau de flammes qui s'elargit sous l'Etoile, et de la lave qui jaillit au centre. */
    private void swell(ServerLevel level, Wave wave) {
        double radius = 1 + 3.0 * wave.ticks / ERUPTION_WARNING;
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2 * i / 12 + wave.ticks * 0.2;
            level.sendParticles(ParticleTypes.FLAME, wave.center.x + Math.cos(angle) * radius, wave.center.y + 0.1, wave.center.z + Math.sin(angle) * radius,
                    1, 0.05, 0.05, 0.05, 0.02);
        }
        level.sendParticles(ParticleTypes.LAVA, wave.center.x, wave.center.y + 0.2, wave.center.z, 2, 0.8, 0.1, 0.8, 0);
    }

    /** L'onde : un anneau de flammes au rayon courant, au ras du sol. */
    private void ring(ServerLevel level, Wave wave) {
        int points = Math.clamp((long) (Math.PI * 2 * wave.radius / 1.2), 8, RING_POINTS_MAX);
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points;
            level.sendParticles(ParticleTypes.FLAME, wave.center.x + Math.cos(angle) * wave.radius, wave.center.y + 0.1,
                    wave.center.z + Math.sin(angle) * wave.radius, 1, 0.1, 0.05, 0.1, 0.02);
        }
    }

    /**
     * Touche, une fois par onde, qui l'onde franchit : l'ecart distance - rayon change de signe entre le tick precedent et celui-ci (le
     * joueur, qui court ou recule, peut traverser l'anneau entre deux ticks sans tomber dans sa fenetre). Vu pour la premiere fois, un
     * joueur est touche si l'anneau vient de passer sur lui ({@code before <= distance < radius}). Il ne faut pas avoir saute (pieds au
     * ras du sol) au tick du franchissement ; et il faut etre sur l'anneau : pas plus de {@link #ERUPTION_DEPTH} bloc sous son sol, a
     * {@link #ERUPTION_REACH} blocs ou moins de l'axe de la Couronne.
     */
    private void hitByWave(Wave wave, double before) {
        Vec3 axis = Vec3.atBottomCenterOf(star.center());
        for (ServerPlayer player : star.targets()) {
            double distance = Math.sqrt(horizontalSqr(player.getX() - wave.center.x, player.getZ() - wave.center.z));
            Double last = wave.lastDistance.put(player.getUUID(), distance);
            if (!stillTargeted(player) || wave.hit.contains(player.getUUID())) {
                continue;
            }
            boolean crossed = last == null
                    ? distance >= before && distance < wave.radius
                    : last >= before ? distance < wave.radius : distance >= wave.radius;
            double rise = player.getY() - wave.center.y;
            boolean onRing = rise >= -ERUPTION_DEPTH
                    && horizontalSqr(player.getX() - axis.x, player.getZ() - axis.z) <= ERUPTION_REACH * ERUPTION_REACH;
            if (crossed && rise <= JUMP_CLEARANCE && onRing) {
                wave.hit.add(player.getUUID());
                burn(player, ERUPTION_DAMAGE, ERUPTION_HEAT);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ les taches solaires

    /**
     * Annonce {@link #sunspotCount} taches : d'abord sur les joueurs vises (a un bloc pres, pour qu'ils bougent), puis a des points au
     * hasard dans l'arene.
     */
    public void sunspots() {
        star.gesture(DyingStar.EVENT_SUNSPOTS);
        List<ServerPlayer> targets = new ArrayList<>(star.targets());
        java.util.Collections.shuffle(targets, new java.util.Random(star.getRandom().nextLong()));
        int count = sunspotCount(targets.size());
        Vec3 axis = Vec3.atBottomCenterOf(star.center());
        for (int i = 0; i < count; i++) {
            if (i < targets.size() && inArena(targets.get(i), axis)) {
                ServerPlayer target = targets.get(i);
                sunspotAt(target.getX() + star.getRandom().nextDouble() * 2 - 1, target.getZ() + star.getRandom().nextDouble() * 2 - 1);
            } else {
                double angle = star.getRandom().nextDouble() * Math.PI * 2;
                double radius = Math.sqrt(star.getRandom().nextDouble()) * (DyingStar.ARENA_RADIUS - 2);
                sunspotAt(axis.x + Math.cos(angle) * radius, axis.z + Math.sin(angle) * radius);
            }
        }
    }

    private static boolean inArena(ServerPlayer player, Vec3 axis) {
        return horizontalSqr(player.getX() - axis.x, player.getZ() - axis.z) <= (double) DyingStar.ARENA_RADIUS * DyingStar.ARENA_RADIUS;
    }

    /** Annonce une tache sur le sol en ({@code x}, {@code z}) : une ombre ronde pendant {@link #SUNSPOT_WARNING} ticks, puis l'explosion. */
    public void sunspotAt(double x, double z) {
        spots.add(new Spot(x, z));
    }

    private void tickSpots(ServerLevel level) {
        Iterator<Spot> it = spots.iterator();
        while (it.hasNext()) {
            Spot spot = it.next();
            spot.ticks++;
            if (spot.ticks >= SUNSPOT_WARNING) {
                it.remove();
                burst(level, spot);
            } else if (spot.ticks % 3 == 1) {
                shadow(level, spot);
            }
        }
    }

    /** L'ombre ronde : un cercle de fumee au rayon de la tache, et de la fumee dedans. */
    private void shadow(ServerLevel level, Spot spot) {
        double y = floor() + 0.05;
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2 * i / 24;
            level.sendParticles(ParticleTypes.SMOKE, spot.x + Math.cos(angle) * SUNSPOT_RADIUS, y, spot.z + Math.sin(angle) * SUNSPOT_RADIUS,
                    1, 0.02, 0.02, 0.02, 0);
        }
        level.sendParticles(ParticleTypes.LARGE_SMOKE, spot.x, y, spot.z, 6, SUNSPOT_RADIUS * 0.5, 0.02, SUNSPOT_RADIUS * 0.5, 0);
    }

    /** L'explosion : du plasma (flammes et fumee) et un son, et ceux qui sont dans le rayon, au ras du sol, sont brules. Aucun bloc ne casse. */
    private void burst(ServerLevel level, Spot spot) {
        double y = floor();
        level.sendParticles(ParticleTypes.FLAME, spot.x, y + 0.3, spot.z, 40, SUNSPOT_RADIUS * 0.5, 0.4, SUNSPOT_RADIUS * 0.5, 0.15);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, spot.x, y + 0.3, spot.z, 12, SUNSPOT_RADIUS * 0.4, 0.3, SUNSPOT_RADIUS * 0.4, 0.05);
        level.playSound(null, spot.x, y, spot.z, PikoSounds.STAR_PLASMA.get(), SoundSource.HOSTILE, 3f, 1f);
        for (ServerPlayer player : star.targets()) {
            double rise = player.getY() - y;
            if (stillTargeted(player) && rise >= -1 && rise <= SUNSPOT_REACH
                    && horizontalSqr(player.getX() - spot.x, player.getZ() - spot.z) <= SUNSPOT_RADIUS * SUNSPOT_RADIUS) {
                burn(player, SUNSPOT_DAMAGE, SUNSPOT_HEAT);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ le contact

    /** Toucher l'Etoile brule : quiconque a la boite dans la sienne (un peu elargie), au plus une fois toutes les {@link #CONTACT_COOLDOWN} ticks. */
    private void contact(ServerLevel level) {
        long now = level.getGameTime();
        var body = star.getBoundingBox().inflate(CONTACT_MARGIN);
        for (ServerPlayer player : star.targets()) {
            if (stillTargeted(player) && now >= nextContact.getOrDefault(player.getUUID(), 0L) && body.intersects(player.getBoundingBox())) {
                nextContact.put(player.getUUID(), now + CONTACT_COOLDOWN);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), PikoSounds.STAR_IGNITE.get(), SoundSource.HOSTILE, 1f, 1.3f);
                burn(player, CONTACT_DAMAGE, CONTACT_HEAT);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ les naines

    /** Lance une naine par joueur vise (de une a trois), reparties sur l'orbite. */
    private void launchDwarfs(ServerLevel level) {
        int count = dwarfCount(star.targets().size());
        float first = star.getRandom().nextFloat() * Mth.TWO_PI;
        for (int i = 0; i < count; i++) {
            float angle = first + Mth.TWO_PI * i / count;
            WhiteDwarf.spawn(level, star.getUUID(), WhiteDwarf.orbitPoint(star, angle), angle);
        }
        star.gesture(DyingStar.EVENT_DWARFS);
        level.playSound(null, star.getX(), star.getY(), star.getZ(), PikoSounds.STAR_DWARFS.get(), SoundSource.HOSTILE, 4f, 1f);
        level.sendParticles(ParticleTypes.FLAME, star.getX(), star.getY(0.5), star.getZ(), 40, 1.5, 1.5, 1.5, 0.1);
    }

    /** Retire les naines de cette Etoile (repos, mort) : celles qui sont a portee de l'arene et lui sont liees. */
    private void removeDwarfs() {
        if (star.level() instanceof ServerLevel level) {
            for (WhiteDwarf dwarf : level.getEntitiesOfClass(WhiteDwarf.class, star.getBoundingBox().inflate(DyingStar.ARENA_RADIUS * 2.0))) {
                if (star.getUUID().equals(dwarf.starId())) {
                    dwarf.discard();
                }
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ la gravite

    /** Annonce la gravite, tout de suite : {@link #GRAVITY_WARNING} ticks d'annonce, puis {@link #GRAVITY_TICKS} ticks de tirage. */
    public void gravity() {
        if (gravityWarning == 0 && gravityPull == 0) {
            gravityWarning = GRAVITY_WARNING;
            star.setGravity(DyingStar.Gravity.WARNING);
            star.gesture(DyingStar.EVENT_GRAVITY);
        }
    }

    private void tickGravity(ServerLevel level) {
        if (gravityWarning > 0) {
            if (gravityWarning % 2 == 0) {
                inflow(level, 8, 12);
            }
            if (--gravityWarning == 0) {
                gravityPull = GRAVITY_TICKS;
                star.setGravity(DyingStar.Gravity.PULL);
                level.playSound(null, star.getX(), star.getY(), star.getZ(), PikoSounds.STAR_GRAVITY.get(), SoundSource.HOSTILE, 4f, 1f);
            }
        } else if (gravityPull > 0) {
            if (gravityPull % 4 == 0) {
                inflow(level, 12, 8);
            }
            pull();
            if (--gravityPull == 0) {
                star.setGravity(DyingStar.Gravity.NONE);
            }
        }
    }

    /** Un anneau de particules autour de l'Etoile, qui se resserre. */
    private void inflow(ServerLevel level, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double angle = Math.PI * 2 * i / points + star.tickCount * 0.1;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, star.getX() + Math.cos(angle) * radius, star.getY(0.5), star.getZ() + Math.sin(angle) * radius,
                    1, 0.1, 0.1, 0.1, 0.02);
        }
    }

    /**
     * Un coup de tirage : chaque cible encore valide recoit {@link StarPullPayload}, un petit vecteur horizontal vers l'Etoile que son client
     * ajoute a sa vitesse (plafonnee). Le serveur ne touche ni a la vitesse ni au drapeau de mouvement : un paquet de mouvement
     * remplacerait toute la vitesse du client et couperait sauts et chutes.
     */
    private void pull() {
        Vec3 axis = star.position();
        for (ServerPlayer player : star.targets()) {
            if (!stillTargeted(player)) {
                continue;
            }
            Vec3 delta = pullDelta(axis, player.position());
            if (delta.equals(Vec3.ZERO)) {
                continue;
            }
            PacketDistributor.sendToPlayer(player, new StarPullPayload(delta.x, delta.z));
            // tire vers l'Etoile, souvent au-dessus du trou du centre : le retour d'arene le ramene, meme s'il ne l'a jamais frappee
            star.markEndangered(player);
            if (pullListener != null) {
                pullListener.accept(player, delta);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ communs

    /** La liste a jusqu'a 20 ticks : un joueur mort, parti, passe en creatif ou en spectateur depuis n'est plus touche. */
    boolean stillTargeted(ServerPlayer player) {
        return player.isAlive() && player.level() == star.level() && !player.isSpectator() && !player.isCreative();
    }

    /**
     * Degats normaux (l'Etoile en est la source, ils ne sont pas d'astre) et du feu ; si le coup porte, de la chaleur, et le joueur est en
     * danger (le recul peut le pousser dans le vide : le retour d'arene le ramene, meme s'il ne l'a jamais frappee). Un coup bloque
     * (invulnerabilite, bouclier) n'ajoute pas de chaleur.
     */
    private void burn(ServerPlayer player, float damage, float heat) {
        boolean hurt = player.hurt(star.damageSources().mobAttack(star), damage);
        if (player.getRemainingFireTicks() < FIRE_TICKS) {
            player.setRemainingFireTicks(FIRE_TICKS);
        }
        if (hurt) {
            star.markEndangered(player);
            star.heat().add(player, heat);
        }
    }

    /**
     * Le rythme de la seconde phase, dans la cle {@code moves} du NBT de l'Etoile : la premiere salve est-elle partie, et ou en sont les
     * delais des naines et de la gravite. Une Etoile rechargee en phase des naines (troncon decharge puis recharge) le reprend, au lieu de
     * relancer une salve tout de suite par-dessus les naines sauvees.
     */
    void save(CompoundTag tag) {
        CompoundTag saved = new CompoundTag();
        saved.putBoolean("dwarfs_started", dwarfsStarted);
        saved.putInt("dwarf_timer", dwarfTimer);
        saved.putInt("gravity_timer", gravityTimer);
        tag.put("moves", saved);
    }

    /** Une cle absente (Etoile sauvee avant ce rythme) : tout a zero, la premiere salve part comme avant. */
    void load(CompoundTag tag) {
        CompoundTag saved = tag.getCompound("moves");
        dwarfsStarted = saved.getBoolean("dwarfs_started");
        dwarfTimer = Math.clamp(saved.getInt("dwarf_timer"), 0, DWARFS_EVERY);
        gravityTimer = Math.clamp(saved.getInt("gravity_timer"), 0, GRAVITY_EVERY);
    }

    private static double horizontalSqr(double dx, double dz) {
        return dx * dx + dz * dz;
    }
}

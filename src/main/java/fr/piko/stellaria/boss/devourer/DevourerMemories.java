package fr.piko.stellaria.boss.devourer;

import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.boss.BossCover;
import fr.piko.stellaria.boss.archon.Archon;
import fr.piko.stellaria.boss.chronarch.DialHand;
import fr.piko.stellaria.boss.chronarch.DialHands;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Les souvenirs du Devoreur d'etoiles : des la seconde phase, il recrache les astres qu'il a manges. Un objet par Devoreur, appele a chaque
 * tick de combat apres l'eveil, avec la liste des joueurs vises (jamais de recherche dans le niveau). Toutes les {@link #EVERY} ticks
 * ({@link #EVERY_LAST} en derniere phase, en plus des mangeurs et de la singularite), a tour de role ({@link Memory}), il rejoue l'attaque d'un boss d'avant ; chaque souvenir s'annonce par le geste {@code EVENT_MEMORY} plus son indice
 * (la lumiere de la couleur du boss rejoue) et le son du souvenir :
 * <ul>
 * <li>les lances de l'Archonte : deux vagues de cercles dores sous chaque cible, a 0 et a {@link #LANCE_GAP} ticks ; chaque cercle frappe
 * {@link #LANCE_WARNING} ticks apres sa vague ({@link #LANCE_SHARE} des PV max) qui s'y tient ;</li>
 * <li>la plongee du Leviathan : une ligne de {@link #DIVE_LENGTH} blocs en travers du Puits, par le centre et par une cible tiree au hasard,
 * puis, {@link #DIVE_WARNING} ticks plus tard, un serpent de particules qui la parcourt a {@link #DIVE_SPEED} blocs par tick
 * ({@link #DIVE_SHARE} et un recul en travers de la ligne, une fois par joueur) ;</li>
 * <li>la supernova de l'Etoile : il blanchit {@link #NOVA_CHARGE} ticks (le rendu le lit sur le geste), puis frappe ({@link #NOVA_SHARE})
 * chaque cible que sa gueule voit ; seuls les pylones abritent ({@link BossCover}) ;</li>
 * <li>l'aiguille du Chronarque : une {@link DialHand} fantome de {@link #HAND_REACH} blocs, immobile pendant ses {@link #HAND_WARNING}
 * ticks d'annonce, puis un tour en {@link #HAND_PERIOD} ticks, avec le balayage du Chronarque ({@link DialHands#sweep}) : on la saute ;
 * {@link #HAND_SHARE}, une fois par joueur.</li>
 * </ul>
 * L'attente : un souvenir du ({@link #due}) est lance par l'enchainement du Devoreur, quand rien d'autre n'est en cours
 * ({@link StarDevourer#attackBusy}), apres son repit ({@link StarDevourer#CHAIN_GAP}) et a son tour, si un joueur se bat ; epuise, rien ne
 * commence et le minuteur attend. Un souvenir en cours va a son terme. Chaque frappe reverifie que le joueur se bat ({@link StarDevourer#fights}). Rien n'est sauve : {@link #stop} annule tout (repos,
 * mort, chargement) et retire l'aiguille.
 */
public final class DevourerMemories {
    /** Un souvenir toutes les 100 ticks en seconde phase ; ils ne s'arretent pas en derniere phase : toutes les 140 ticks. */
    public static final int EVERY = 100;
    public static final int EVERY_LAST = 140;

    /** Les quatre souvenirs, dans leur tour : l'indice donne l'evenement ({@link #event}) et la couleur de la lumiere. */
    public enum Memory {
        LANCES, DIVE, SUPERNOVA, HAND;

        /** Le geste qui l'annonce : {@link StarDevourer#EVENT_MEMORY} plus son indice, de 72 a 75. */
        public byte event() {
            return (byte) (StarDevourer.EVENT_MEMORY + ordinal());
        }
    }

    /**
     * Les lances : un cercle de 1,5 bloc, qui frappe 30 ticks apres sa vague (le delai des lances de l'Archonte, qu'elles rejouent) ; deux
     * vagues a 20 ticks d'ecart ; 25 % des PV max.
     */
    public static final double LANCE_RADIUS = 1.5;
    public static final int LANCE_WARNING = Archon.LANCE_DELAY;
    public static final int LANCE_GAP = 20;
    public static final float LANCE_SHARE = 0.25f;
    /** On est dans la colonne d'une lance d'un bloc sous le centre de son cercle a 4 au-dessus. */
    private static final double LANCE_BELOW = 1, LANCE_ABOVE = 4;
    /** Le cercle : 16 points dores, redessines toutes les 4 ticks. */
    private static final int CIRCLE_POINTS = 16;
    private static final int CIRCLE_EVERY = 4;
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f, 0.8f, 0.3f), 1.2f);

    /** La plongee : 30 ticks de ligne, puis 2 blocs par tick sur 40 blocs ; touche a 1,5 bloc ; 40 % des PV max et un recul de 1,2. */
    public static final int DIVE_WARNING = 30;
    public static final double DIVE_SPEED = 2.0;
    public static final double DIVE_WIDTH = 1.5;
    public static final int DIVE_LENGTH = 40;
    public static final float DIVE_SHARE = 0.40f;
    public static final double DIVE_KNOCKBACK = 1.2;
    /** La ligne se redessine toutes les 4 ticks, un point par bloc. */
    private static final int LINE_EVERY = 4;

    /** La supernova : 100 ticks de charge, puis 90 % des PV max a decouvert. */
    public static final int NOVA_CHARGE = 100;
    public static final float NOVA_SHARE = 0.90f;
    private static final float CHARGE_VOLUME = 4f, BLAST_VOLUME = 6f;

    /** L'aiguille : 30 ticks d'annonce immobile, un tour en 90 ticks, 19,5 blocs ; 25 % des PV max. */
    public static final int HAND_WARNING = 30;
    public static final int HAND_PERIOD = 90;
    public static final float HAND_REACH = 19.5f;
    public static final float HAND_SHARE = 0.25f;
    /** Le tic-tac du Chronarque, toutes les 20 ticks du souvenir, au volume de celui du Cadran. */
    private static final int TICK_EVERY = DialHands.TICK_EVERY;
    private static final float TICK_VOLUME = DialHands.TICK_VOLUME;

    private static final float VOLUME = 2f;

    /** Pour les tests : prevenu de chaque souvenir qui commence. Nul en jeu. */
    @Nullable
    public static Consumer<Memory> onMemory;

    /** Une lance annoncee : le centre de son cercle (les pieds de sa cible) et l'age du souvenir ou elle tombe. */
    private record Lance(Vec3 center, int strikeAge) {}

    private final StarDevourer devourer;
    /** Ticks de seconde ou de derniere phase avant le prochain souvenir ; a 0, il est du (et attend). Pas sauve. */
    private int timer = EVERY;
    /** Le prochain dans le tour. Pas sauve. */
    private Memory next = Memory.LANCES;
    /** Le souvenir en cours ; null : aucun. */
    @Nullable
    private Memory current;
    /** Les ticks passes depuis son debut. */
    private int age;
    /** Les lances annoncees, pas encore tombees. */
    private final List<Lance> lances = new ArrayList<>();
    /** La ligne de la plongee, au niveau ou l'on se tient : le serpent part de {@code diveFrom}. */
    private Vec3 diveFrom = Vec3.ZERO, diveTo = Vec3.ZERO;
    /** Le joueur par qui passe la ligne (null si personne ne se battait). */
    @Nullable
    private UUID diveTarget;
    /** Les joueurs deja touches par la plongee ou par l'aiguille en cours : une fois chacun. */
    private final Set<UUID> struck = new HashSet<>();
    /** L'aiguille fantome, son angle de depart, et le tick ou son tour commence. */
    @Nullable
    private DialHand hand;
    private float handAngle;
    private long turnStart;

    DevourerMemories(StarDevourer devourer) {
        this.devourer = devourer;
    }

    /** Un souvenir est en cours. */
    public boolean busy() {
        return current != null;
    }

    /** Le prochain souvenir du tour. */
    public Memory next() {
        return next;
    }

    /** Pendant une plongee : l'UUID du joueur par qui passe sa ligne (null s'il n'y en a pas). */
    @Nullable
    public UUID diveTarget() {
        return current == Memory.DIVE ? diveTarget : null;
    }

    /**
     * Ce souvenir tout de suite (sauf si un souvenir est deja en cours) ; le tour continue apres lui et le minuteur repart. Publique : les
     * tests l'appellent ; il n'attend ni le minuteur, ni la phase, ni les autres attaques.
     */
    public void start(Memory memory) {
        if (!busy() && devourer.level() instanceof ServerLevel level) {
            begin(level, memory, devourer.targets());
        }
    }

    /**
     * Un tick de combat, apres l'eveil : le souvenir en cours avance ; puis, en seconde ou en derniere phase et s'il n'est pas epuise, le
     * minuteur descend. A 0, le souvenir est du : l'enchainement du Devoreur le lance.
     */
    public void tick(ServerLevel level, List<ServerPlayer> targets) {
        Memory playing = current;
        if (playing != null) {
            age++;
            switch (playing) {
                case LANCES -> lances(level, targets);
                case DIVE -> dive(level, targets);
                case SUPERNOVA -> supernova(level, targets);
                case HAND -> hand(level, targets);
            }
        }
        if (devourer.phase() == StarDevourer.Phase.FIRST || devourer.isExhausted()) {
            return;
        }
        if (timer > 0) {
            timer--;
        }
    }

    /** Le rythme des souvenirs dans cette phase : {@link #EVERY}, puis {@link #EVERY_LAST} en derniere phase. */
    public static int every(StarDevourer.Phase phase) {
        return phase == StarDevourer.Phase.LAST ? EVERY_LAST : EVERY;
    }

    /** Un souvenir est du : en seconde ou en derniere phase, son minuteur a 0, aucun en cours, et un joueur se bat. */
    boolean due(List<ServerPlayer> targets) {
        return devourer.phase() != StarDevourer.Phase.FIRST && timer == 0 && !busy() && targets.stream().anyMatch(devourer::fights);
    }

    /** Le souvenir du, le prochain du tour (l'enchainement du Devoreur l'appelle). */
    void launch(ServerLevel level, List<ServerPlayer> targets) {
        begin(level, next, targets);
    }

    /** Repos, mort ou chargement : le souvenir en cours s'arrete sans frapper, l'aiguille est retiree, le tour et le minuteur repartent. */
    public void stop(ServerLevel level) {
        end(level);
        timer = EVERY;
        next = Memory.LANCES;
    }

    /** Le debut de {@code memory} : le geste, le son, l'ecouteur, puis son annonce ; le tour avance et le minuteur repart. */
    private void begin(ServerLevel level, Memory memory, List<ServerPlayer> targets) {
        end(level);
        current = memory;
        timer = every(devourer.phase());
        next = Memory.values()[(memory.ordinal() + 1) % Memory.values().length];
        devourer.launched(StarDevourer.Attack.MEMORY);
        devourer.gesture(memory.event());
        play(level, PikoSounds.STAR_DEVOURER_MEMORY.get(), VOLUME);
        Consumer<Memory> listener = onMemory;
        if (listener != null) {
            listener.accept(memory);
        }
        switch (memory) {
            case LANCES -> castLances(level, targets);
            case DIVE -> drawLine(level, targets);
            case SUPERNOVA -> play(level, PikoSounds.STAR_CHARGE.get(), CHARGE_VOLUME);
            case HAND -> raiseHand(level);
        }
    }

    /** La fin du souvenir en cours : plus rien d'annonce ; l'aiguille n'est plus a lui, et elle est retiree si elle est encore dans le niveau. */
    private void end(ServerLevel level) {
        current = null;
        age = 0;
        lances.clear();
        struck.clear();
        diveTarget = null;
        DialHand shown = hand;
        hand = null;
        if (shown != null) {
            devourer.release(shown);
            if (level.getEntity(shown.getUUID()) == shown) {
                shown.discard();
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ les lances

    /** Une vague : un cercle sous chaque cible qui se bat, qui tombera dans {@link #LANCE_WARNING} ticks. */
    private void castLances(ServerLevel level, List<ServerPlayer> targets) {
        for (ServerPlayer player : targets) {
            if (devourer.fights(player)) {
                Vec3 center = player.position();
                lances.add(new Lance(center, age + LANCE_WARNING));
                circle(level, center);
                // le sifflement de la lance dure les 30 ticks de l'annonce : son impact tombe avec la frappe, comme chez l'Archonte
                level.playSound(null, center.x, center.y, center.z, PikoSounds.ARCHON_LANCE.get(), SoundSource.HOSTILE, 1f, 1f);
            }
        }
    }

    /** Un tick des lances : celles dont c'est l'heure tombent, les autres se redessinent toutes les 4 ticks ; la seconde vague a 20 ticks. */
    private void lances(ServerLevel level, List<ServerPlayer> targets) {
        List<Vec3> falling = new ArrayList<>();
        for (Iterator<Lance> pending = lances.iterator(); pending.hasNext(); ) {
            Lance lance = pending.next();
            if (lance.strikeAge() <= age) {
                falling.add(lance.center());
                pending.remove();
            } else if (age % CIRCLE_EVERY == 0) {
                circle(level, lance.center());
            }
        }
        if (!falling.isEmpty()) {
            fall(level, targets, falling);
        }
        if (age == LANCE_GAP) {
            castLances(level, targets);
        }
        if (age >= LANCE_GAP + LANCE_WARNING) {
            end(level);
        }
    }

    /** Les lances d'une vague tombent : chaque joueur qui se bat et se tient dans au moins un de leurs cercles est frappe, une fois. */
    private void fall(ServerLevel level, List<ServerPlayer> targets, List<Vec3> centers) {
        for (Vec3 center : centers) {
            for (int i = 0; i < 10; i++) {
                level.sendParticles(ParticleTypes.END_ROD, center.x, center.y + i * 0.5, center.z, 1, 0.05, 0.1, 0.05, 0);
            }
            level.sendParticles(GOLD, center.x, center.y + 0.2, center.z, 20, 0.7, 0.1, 0.7, 0);
        }
        for (ServerPlayer player : targets) {
            if (devourer.fights(player) && centers.stream().anyMatch(center -> inLance(player.position(), center))) {
                devourer.strike(player, StarDevourer.Strike.LANCE, LANCE_SHARE);
            }
        }
    }

    /** Dans le cercle (a 1,5 bloc ou moins de son centre, a l'horizontale) et dans sa colonne (d'un bloc sous lui a 4 au-dessus). */
    static boolean inLance(Vec3 feet, Vec3 center) {
        double dy = feet.y - center.y;
        return Mth.lengthSquared(feet.x - center.x, feet.z - center.z) <= LANCE_RADIUS * LANCE_RADIUS && dy >= -LANCE_BELOW && dy <= LANCE_ABOVE;
    }

    private static void circle(ServerLevel level, Vec3 center) {
        for (int i = 0; i < CIRCLE_POINTS; i++) {
            double angle = i * Mth.TWO_PI / CIRCLE_POINTS;
            level.sendParticles(GOLD, center.x + Math.cos(angle) * LANCE_RADIUS, center.y + 0.1, center.z + Math.sin(angle) * LANCE_RADIUS, 1, 0, 0,
                    0, 0);
        }
    }

    // ------------------------------------------------------------------------------------------------ la plongee

    /**
     * La ligne : {@link #DIVE_LENGTH} blocs en travers du Puits, centree sur l'axe, au niveau ou l'on se tient, vers une cible tiree au hasard
     * parmi celles qui se battent (dans une direction au hasard si personne ne se bat ou si elle est sur l'axe). Le serpent partira de
     * l'autre cote : il traverse tout le Puits avant elle.
     */
    private void drawLine(ServerLevel level, List<ServerPlayer> targets) {
        List<ServerPlayer> fighting = targets.stream().filter(devourer::fights).toList();
        Vec3 axis = axis();
        Vec3 along = null;
        if (!fighting.isEmpty()) {
            ServerPlayer target = fighting.get(devourer.getRandom().nextInt(fighting.size()));
            diveTarget = target.getUUID();
            Vec3 flat = new Vec3(target.getX() - axis.x, 0, target.getZ() - axis.z);
            along = flat.lengthSqr() > 1e-6 ? flat.normalize() : null;
        }
        if (along == null) {
            float angle = devourer.getRandom().nextFloat() * Mth.TWO_PI;
            along = new Vec3(Mth.sin(angle), 0, -Mth.cos(angle));
        }
        diveFrom = axis.subtract(along.scale(DIVE_LENGTH / 2.0));
        diveTo = axis.add(along.scale(DIVE_LENGTH / 2.0));
        markLine(level);
    }

    /**
     * Un tick de la plongee : la ligne pendant l'annonce (toutes les 4 ticks) ; puis la tete du serpent avance de {@link #DIVE_SPEED} blocs,
     * et chaque joueur qui se bat a {@link #DIVE_WIDTH} bloc ou moins du segment qu'elle vient de parcourir est touche, une fois par
     * plongee, et repousse en travers de la ligne, de son cote. Au bout de la ligne, elle est finie.
     */
    private void dive(ServerLevel level, List<ServerPlayer> targets) {
        if (age < DIVE_WARNING) {
            if (age % LINE_EVERY == 0) {
                markLine(level);
            }
            return;
        }
        if (age == DIVE_WARNING) {
            play(level, PikoSounds.LEVIATHAN_DIVE.get(), VOLUME);
        }
        Vec3 along = diveTo.subtract(diveFrom).scale(1.0 / DIVE_LENGTH);
        double traveled = (age - DIVE_WARNING) * DIVE_SPEED;
        double reached = Math.min(DIVE_LENGTH, traveled + DIVE_SPEED);
        Vec3 tail = diveFrom.add(along.scale(traveled));
        Vec3 head = diveFrom.add(along.scale(reached));
        for (int i = 0; i <= 4; i++) {
            Vec3 at = tail.lerp(head, i / 4.0);
            level.sendParticles(i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.BUBBLE_POP, at.x, at.y + 0.5, at.z, 3, 0.3, 0.3, 0.3, 0.02);
        }
        Vec3 left = new Vec3(-along.z, 0, along.x);
        for (ServerPlayer player : targets) {
            if (!devourer.fights(player) || struck.contains(player.getUUID()) || distanceToSegment(player.position(), tail, head) > DIVE_WIDTH) {
                continue;
            }
            struck.add(player.getUUID());
            if (devourer.strike(player, StarDevourer.Strike.DIVE, DIVE_SHARE)) {
                // en travers de la ligne, du cote ou il se tient (a gauche s'il est dessus) ; knockback pousse a l'oppose du vecteur donne
                Vec3 away = player.position().subtract(tail).dot(left) < 0 ? left.scale(-1) : left;
                player.knockback(DIVE_KNOCKBACK, -away.x, -away.z);
                player.hurtMarked = true;
            }
        }
        if (reached >= DIVE_LENGTH) {
            end(level);
        }
    }

    /** La ligne de la plongee : un point par bloc, ames et bulles en alternance. */
    private void markLine(ServerLevel level) {
        for (int i = 0; i <= DIVE_LENGTH; i++) {
            Vec3 at = diveFrom.lerp(diveTo, (double) i / DIVE_LENGTH);
            level.sendParticles(i % 2 == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.BUBBLE_POP, at.x, at.y + 0.2, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** La distance de {@code point} au segment de {@code a} a {@code b} (deux points distincts). */
    static double distanceToSegment(Vec3 point, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = Mth.clamp(point.subtract(a).dot(ab) / ab.lengthSqr(), 0, 1);
        return point.distanceTo(a.add(ab.scale(t)));
    }

    // ------------------------------------------------------------------------------------------------ la supernova

    /** Au bout de la charge, l'eclat : chaque cible qui se bat et que la gueule voit (seul un pylone abrite) est frappee. */
    private void supernova(ServerLevel level, List<ServerPlayer> targets) {
        if (age < NOVA_CHARGE) {
            return;
        }
        play(level, PikoSounds.STAR_BLAST.get(), BLAST_VOLUME);
        Vec3 maw = devourer.maw();
        level.sendParticles(ParticleTypes.FLASH, maw.x, maw.y, maw.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, maw.x, maw.y, maw.z, 60, 2, 2, 2, 0.4);
        for (ServerPlayer player : targets) {
            if (devourer.fights(player) && !BossCover.sightBlocked(level, maw, player.getEyePosition())) {
                devourer.strike(player, StarDevourer.Strike.SUPERNOVA, NOVA_SHARE);
            }
        }
        end(level);
    }

    // ------------------------------------------------------------------------------------------------ l'aiguille fantome

    /**
     * L'aiguille fantome, au centre, au niveau ou l'on se tient : liee au Devoreur et a lui avant d'entrer dans le niveau, immobile a un
     * angle tire au hasard (une periode de 0). Si elle n'y entre pas, le souvenir s'arrete.
     */
    private void raiseHand(ServerLevel level) {
        DialHand made = PikoEntities.DIAL_HAND.get().create(level);
        if (made == null) {
            end(level);
            return;
        }
        Vec3 at = axis();
        made.moveTo(at.x, at.y, at.z, 0, 0);
        made.bind(devourer.getUUID());
        made.setGhost(true);
        handAngle = devourer.getRandom().nextFloat() * Mth.TWO_PI;
        made.setDial(HAND_REACH, 0, handAngle, level.getGameTime());
        devourer.adopt(made);
        if (level.addFreshEntity(made)) {
            hand = made;
        } else {
            devourer.release(made);
            end(level);
        }
    }

    /**
     * Un tick de l'aiguille : perdue (rendue, retiree), le souvenir s'arrete. Le tic-tac toutes les 20 ticks. Pendant l'annonce, elle ne
     * bouge pas et ne touche personne ; puis son tour part de son angle, et elle balaie entre son angle du tick precedent (pas avant le debut
     * du tour) et celui-ci : chaque joueur qui se bat et qu'elle atteint est touche une fois. Au bout du tour, elle s'en va.
     */
    private void hand(ServerLevel level, List<ServerPlayer> targets) {
        DialHand shown = hand;
        if (shown == null || shown.isRemoved() || level.getEntity(shown.getUUID()) != shown) {
            end(level);
            return;
        }
        long now = level.getGameTime();
        Vec3 axis = axis();
        if (age % TICK_EVERY == 0) {
            level.playSound(null, axis.x, axis.y, axis.z, PikoSounds.CHRONARCH_TICK.get(), SoundSource.HOSTILE, TICK_VOLUME, 1f);
        }
        if (age < HAND_WARNING) {
            return;
        }
        if (age == HAND_WARNING) {
            turnStart = now;
            shown.setDial(HAND_REACH, HAND_PERIOD, handAngle, now);
        }
        float from = DialHands.angleAt(handAngle, turnStart, HAND_PERIOD, Math.max(now - 1, turnStart));
        float to = DialHands.angleAt(handAngle, turnStart, HAND_PERIOD, now);
        BlockPos center = devourer.center();
        DialHands.sweep(center, center.getY() + 1, targets, player -> devourer.fights(player) && !struck.contains(player.getUUID()),
                List.of(new DialHands.Sweep(from, to, HAND_REACH)), (player, index, theta, halfWidth) -> {
                    struck.add(player.getUUID());
                    devourer.strike(player, StarDevourer.Strike.HAND, HAND_SHARE);
                });
        if (now - turnStart >= HAND_PERIOD) {
            end(level);
        }
    }

    // ------------------------------------------------------------------------------------------------ outils

    /** L'axe du Puits : le milieu du bloc central, au niveau ou l'on se tient (un bloc au-dessus de la plateforme). */
    private Vec3 axis() {
        BlockPos center = devourer.center();
        return new Vec3(center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5);
    }

    private void play(ServerLevel level, SoundEvent sound, float volume) {
        level.playSound(null, devourer.getX(), devourer.getY(0.5), devourer.getZ(), sound, SoundSource.HOSTILE, volume, 1f);
    }
}

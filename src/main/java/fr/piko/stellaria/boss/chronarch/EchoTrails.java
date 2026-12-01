package fr.piko.stellaria.boss.chronarch;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Les echos du Chronarque, un objet par Chronarque. Les trajets : a chaque tick de combat (pas au repos), juste apres le rafraichissement des
 * cibles, il garde la position de chaque joueur vise ({@link #record}), une file des {@link #TRACK} dernieres par joueur. Un joueur qui
 * n'est plus vise (parti, mort, passe en createur ou en spectateur, trop loin) perd la sienne ; un createur, un spectateur ou une machine
 * n'en a donc jamais.
 * <p>
 * Les echos : des la seconde phase, toutes les {@link #EVERY} ticks ({@link ChronarchMoves}, ni pendant l'eveil, ni deregle, ni pendant la
 * canalisation d'un rembobinage), il lache un echo ({@link ChronoEcho}) pour chacun des {@link #MAX_ECHOES} joueurs vises les plus proches
 * de lui qui ont un trajet entier ({@link #release}) : un joueur arrive depuis moins de {@link #TRACK} ticks n'en a pas. L'echo apparait au
 * debut du trajet, attend {@link #DELAY} ticks, puis le rejoue, un point par tick ; il touche chaque joueur vise une fois :
 * {@link #DAMAGE} degats et Lenteur II ({@link #SLOW_LEVEL}) pendant {@link #SLOW_TICKS} ticks.
 * <p>
 * Ses attaques arretees ({@link ChronarchMoves#stop} : repos, mort, debut ou fin d'un rembobinage), les echos en cours disparaissent ; au
 * repos et a la mort, les trajets sont oublies aussi ({@link #clear}). Rien n'est sauve : les echos ne le sont jamais, et un Chronarque relu
 * refait ses trajets.
 */
public final class EchoTrails {
    /** Un trajet : les 100 dernieres positions, une par tick. */
    public static final int TRACK = 100;
    /** Les echos sortent toutes les 400 ticks, des la seconde phase, 4 au plus. */
    public static final int EVERY = 400;
    public static final int MAX_ECHOES = 4;
    /** Un echo attend 20 ticks au debut de son trajet avant de le rejouer. */
    public static final int DELAY = 20;
    /** Le contact : 6 degats et Lenteur II (niveau 1) pendant 60 ticks, une fois par echo et par joueur. */
    public static final float DAMAGE = 6f;
    public static final int SLOW_TICKS = 60;
    public static final int SLOW_LEVEL = 1;

    private final Chronarch chronarch;
    /** Les trajets gardes, par joueur : la plus ancienne position en tete. En memoire seulement. */
    private final Map<UUID, ArrayDeque<Vec3>> trails = new HashMap<>();
    /** Les echos laches, peut-etre deja retires (ils disparaissent d'eux-memes au bout du trajet). */
    private final List<ChronoEcho> echoes = new ArrayList<>();

    EchoTrails(Chronarch chronarch) {
        this.chronarch = chronarch;
    }

    /**
     * Un tick de combat : la position de chaque joueur vise s'ajoute a son trajet, qui garde les {@link #TRACK} dernieres. Les trajets des
     * joueurs qui ne sont plus vises sont oublies, et ceux qui ont change de mode, de niveau, sont morts ou partis depuis le dernier
     * rafraichissement de la liste aussi.
     */
    public void record(List<ServerPlayer> targets) {
        for (ServerPlayer player : targets) {
            if (tracked(player)) {
                ArrayDeque<Vec3> trail = trails.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>(TRACK));
                if (trail.size() >= TRACK) {
                    trail.removeFirst();
                }
                trail.addLast(player.position());
            }
        }
        Iterator<UUID> kept = trails.keySet().iterator();
        while (kept.hasNext()) {
            if (!trackedAmong(targets, kept.next())) {
                kept.remove();
            }
        }
    }

    /** Le trajet garde de ce joueur, la plus ancienne position en tete : {@link #TRACK} positions au plus, aucune s'il n'en a pas. */
    public List<Vec3> trail(UUID player) {
        ArrayDeque<Vec3> trail = trails.get(player);
        return trail == null ? List.of() : List.copyOf(trail);
    }

    /**
     * Lache les echos, tout de suite : un pour chacun des {@link #MAX_ECHOES} joueurs vises les plus proches de lui qui ont un trajet entier.
     * Publique : les tests l'appellent ; elle n'attend ni la seconde phase ni le minuteur.
     */
    public void release(ServerLevel level) {
        echoes.removeIf(ChronoEcho::isRemoved);
        List<ServerPlayer> ready = new ArrayList<>();
        for (ServerPlayer player : chronarch.targets()) {
            ArrayDeque<Vec3> trail = trails.get(player.getUUID());
            if (trail != null && trail.size() >= TRACK && tracked(player)) {
                ready.add(player);
            }
        }
        ready.sort(Comparator.comparingDouble(player -> player.distanceToSqr(chronarch)));
        for (ServerPlayer player : ready.subList(0, Math.min(MAX_ECHOES, ready.size()))) {
            ChronoEcho echo = ChronoEcho.spawn(level, chronarch, player.getUUID(), trail(player.getUUID()));
            if (echo != null) {
                echoes.add(echo);
            }
        }
    }

    /** Repos ou mort : les echos en cours disparaissent et les trajets sont oublies. */
    public void clear() {
        trails.clear();
        removeEchoes();
    }

    /** Ses attaques s'arretent : les echos en cours disparaissent (les trajets restent). */
    void removeEchoes() {
        for (ChronoEcho echo : echoes) {
            chronarch.release(echo);
            echo.discard();
        }
        echoes.clear();
    }

    /**
     * Relu (sans toucher au monde) : les echos en cours ne sont plus a lui, ils disparaissent d'eux-memes ; les trajets sont oublies.
     */
    void forget() {
        for (ChronoEcho echo : echoes) {
            chronarch.release(echo);
        }
        echoes.clear();
        trails.clear();
    }

    /**
     * Un joueur dont on garde le trajet : vivant, dans le niveau du Chronarque, ni createur ni spectateur (la liste des cibles a jusqu'a 20
     * ticks de retard sur un depart, une mort ou un changement de mode).
     */
    private boolean tracked(ServerPlayer player) {
        return player.isAlive() && player.level() == chronarch.level() && !player.isSpectator() && !player.isCreative();
    }

    /** Ce joueur est parmi les cibles, et on garde encore son trajet. */
    private boolean trackedAmong(List<ServerPlayer> targets, UUID id) {
        for (ServerPlayer player : targets) {
            if (player.getUUID().equals(id)) {
                return tracked(player);
            }
        }
        return false;
    }
}

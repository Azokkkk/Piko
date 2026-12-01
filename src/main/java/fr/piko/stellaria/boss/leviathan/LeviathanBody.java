package fr.piko.stellaria.boss.leviathan;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Le corps du Leviathan : le chemin qu'a suivi sa tete, que les anneaux et la queue reprennent. Sans niveau : le serveur et le
 * client en ont chacun un, nourri par la position de leur tete a chaque tick. Un anneau n'a pas de vitesse a lui, il se pose sur
 * le chemin a une longueur fixe derriere la tete, ce qui donne l'ondulation d'un serpent.
 */
public final class LeviathanBody {
    public static final int RINGS = 10;
    /** Longueur du chemin entre deux segments voisins (la tete, les anneaux, la queue). */
    public static final double SPACING = 1.5;
    /** Positions gardees : a 0,6 bloc par tick, 64 couvrent 38 blocs, la queue n'en demande que 16,5. */
    private static final int CAPACITY = 64;
    /** Deux positions plus proches que cela ne font pas un pas. */
    private static final double MIN_STEP = 1.0e-7;
    /**
     * Une tete qui a bouge de moins que cela depuis la derniere position gardee n'en ajoute pas : le tampon est borne en nombre, et
     * une tete qui attend (l'annonce d'une plongee) le remplirait de doublons, qui redresseraient le corps au nord.
     */
    private static final double MIN_PUSH = 0.05;
    /** Sans chemin, le corps s'etire au nord, derriere une tete tournee vers le sud (le lacet 0 de Minecraft). */
    private static final Vec3 NORTH = new Vec3(0, 0, -1);

    /** Tampon circulaire : {@code next} est la case de la prochaine position, la plus recente est juste avant. */
    private final Vec3[] path = new Vec3[CAPACITY];
    private int next;
    private int size;

    /**
     * La tete est en {@code head} : la position est gardee, la plus ancienne est oubliee quand le tampon est plein. Rien si la tete
     * est a moins de {@link #MIN_PUSH} de la derniere position gardee.
     */
    public void push(Vec3 head) {
        if (size > 0 && head.distanceToSqr(sample(0)) < MIN_PUSH * MIN_PUSH) {
            return;
        }
        path[next] = head;
        next = (next + 1) % CAPACITY;
        size = Math.min(size + 1, CAPACITY);
    }

    /** La {@code k}-ieme position la plus recente : 0 est la tete. */
    private Vec3 sample(int k) {
        return path[Math.floorMod(next - 1 - k, CAPACITY)];
    }

    /**
     * Le point du chemin a la longueur {@code (i + 1) x SPACING} derriere la tete : {@code i} va de 0 a {@code RINGS - 1} pour les
     * anneaux, et {@code RINGS} est la queue. Tant que le chemin est trop court, le reste s'aligne derriere la tete, dans le
     * prolongement de son plus vieux pas (au nord s'il n'a pas encore bouge). Avant la premiere position : l'origine.
     */
    public Vec3 segment(int i) {
        if (size == 0) {
            return Vec3.ZERO;
        }
        double wanted = (i + 1) * SPACING;
        double walked = 0;
        Vec3 from = sample(0);
        Vec3 behind = NORTH;
        for (int k = 1; k < size; k++) {
            Vec3 to = sample(k);
            double length = from.distanceTo(to);
            if (length < MIN_STEP) {
                continue;
            }
            if (walked + length >= wanted) {
                return from.lerp(to, (wanted - walked) / length);
            }
            walked += length;
            behind = to.subtract(from).scale(1 / length);
            from = to;
        }
        return from.add(behind.scale(wanted - walked));
    }

    /** Le gabarit du segment {@code i}, de 1,0 au premier anneau a 0,45 au dernier ; la queue garde celui du dernier anneau. */
    public static float scale(int i) {
        return 1.0f - 0.55f * Mth.clamp(i, 0, RINGS - 1) / (RINGS - 1);
    }
}

package fr.piko.energy;

import java.math.BigInteger;

/**
 * Une face d'une reserve d'energie de Piko (une batterie, un acces d'energie, dont la reserve est celle des disques de son reseau) : ce qu'il
 * faut savoir pour ne pas faire de boucle. Les faces d'un meme bloc, ou les acces d'un meme reseau, ont la meme reserve ({@link #store}) :
 * l'energie ne va jamais d'une reserve dans elle-meme.
 * <p>
 * Comme les stockages de Flux Networks, une reserve passe apres les machines : un cable sert d'abord ceux qui consomment, et le reseau de
 * stockage ne donne jamais a une reserve. Entre deux reserves, l'energie ne va que de la plus pleine (en part de sa capacite) vers la moins
 * pleine, et jamais au-dela de l'equilibre : deux batteries qui se touchent par des faces « entree et sortie » s'equilibrent puis s'arretent,
 * et une batterie entre la sortie d'un acces et l'entree d'un acces du meme reseau ne fait pas tourner l'energie des disques. L'energie
 * continue de passer (un generateur qui charge une batterie qui donne aux disques) : seule la reserve de la batterie reste au niveau des
 * disques.
 */
public interface PikoEnergyStore {
    /** L'identite de la reserve derriere cette face. */
    Object store();

    long stored();

    long capacity();

    /** Vrai si l'energie peut aller de {@code from} a {@code to} : jamais d'une reserve dans elle-meme. */
    static boolean distinct(PikoEnergyStore from, PikoEnergyStore to) {
        return from.store() != to.store();
    }

    /**
     * Ce que {@code from} peut donner a {@code to} : ce qui met les deux au meme remplissage (arrondi vers le bas, donc jamais de quoi repartir
     * dans l'autre sens), 0 si {@code to} est deja aussi pleine, et 0 vers la meme reserve.
     */
    static long allowance(PikoEnergyStore from, PikoEnergyStore to) {
        if (!distinct(from, to)) {
            return 0;
        }
        return balanceAmount(from.stored(), from.capacity(), to.stored(), to.capacity());
    }

    /**
     * L'energie qui fait passer deux reserves au meme remplissage : x tel que (a - x) / ca = (b + x) / cb, soit (a cb - b ca) / (ca + cb),
     * arrondi vers le bas ; 0 si la seconde est deja aussi pleine que la premiere. Calcul exact (sur 128 bits au besoin).
     */
    static long balanceAmount(long a, long ca, long b, long cb) {
        if (ca <= 0 || cb <= 0 || a <= 0) {
            return 0;
        }
        if (Math.max(Math.max(a, ca), Math.max(b, cb)) < (1L << 31)) {
            long gap = a * cb - b * ca;
            return gap <= 0 ? 0 : gap / (ca + cb);
        }
        BigInteger gap = BigInteger.valueOf(a).multiply(BigInteger.valueOf(cb)).subtract(BigInteger.valueOf(b).multiply(BigInteger.valueOf(ca)));
        return gap.signum() <= 0 ? 0 : gap.divide(BigInteger.valueOf(ca).add(BigInteger.valueOf(cb))).longValue();
    }
}

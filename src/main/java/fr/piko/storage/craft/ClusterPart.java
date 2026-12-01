package fr.piko.storage.craft;

/**
 * Les pieces d'une grappe de calcul : ce que chacune ajoute a la grappe qui la contient. Le coeur et l'ecran n'ajoutent rien,
 * ils comptent (un seul coeur, des ecrans libres) ; une memoire ajoute sa capacite, un coprocesseur une operation par passage.
 */
public enum ClusterPart {
    CORE(0, 0),
    STORAGE_1K(1_024, 0),
    STORAGE_4K(4_096, 0),
    STORAGE_16K(16_384, 0),
    STORAGE_64K(65_536, 0),
    COPROCESSOR(0, 1),
    MONITOR(0, 0);

    private final long capacity;
    private final int coprocessors;

    ClusterPart(long capacity, int coprocessors) {
        this.capacity = capacity;
        this.coprocessors = coprocessors;
    }

    /** Unites de memoire que la piece ajoute a la grappe. */
    public long capacity() {
        return capacity;
    }

    /** Coprocesseurs que la piece ajoute a la grappe. */
    public int coprocessors() {
        return coprocessors;
    }
}

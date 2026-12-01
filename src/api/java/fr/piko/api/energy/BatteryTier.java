package fr.piko.api.energy;

/**
 * Un palier de batterie, dans le registre {@code piko:battery_tier} : sa capacite en FE et son debit par tick, en entree comme en sortie. Les
 * batteries de Piko ont un debit de capacite / 500 ({@link #of}). Les paliers de Piko sont sous les cles de {@link PikoEnergyTiers}.
 *
 * @param capacity la capacite en FE, strictement positive
 * @param rate     le debit en FE par tick, strictement positif
 */
public record BatteryTier(int capacity, int rate) {
    public BatteryTier {
        if (capacity <= 0 || rate <= 0) {
            throw new IllegalArgumentException("capacite et debit d'une batterie strictement positifs : " + capacity + ", " + rate);
        }
    }

    /** Un palier a la regle de Piko : debit = capacite / 500 (une capacite d'au moins 500 FE). */
    public static BatteryTier of(int capacity) {
        return new BatteryTier(capacity, capacity / 500);
    }
}

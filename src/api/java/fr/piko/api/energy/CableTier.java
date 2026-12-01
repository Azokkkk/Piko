package fr.piko.api.energy;

/**
 * Un palier de cable d'energie, dans le registre {@code piko:cable_tier} : son debit en FE par tick. Le cable le plus lent d'un reseau en fixe
 * le debit. Les paliers de Piko sont sous les cles de {@link PikoEnergyTiers}.
 *
 * @param rate le debit en FE par tick, strictement positif
 */
public record CableTier(int rate) {
    public CableTier {
        if (rate <= 0) {
            throw new IllegalArgumentException("le debit d'un cable est strictement positif : " + rate);
        }
    }
}

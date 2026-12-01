package fr.piko.api.pipe;

/**
 * Un palier de tuyau, dans le registre {@code piko:pipe_tier}, commun aux tuyaux d'objets, de liquide et de gaz. Les paliers de Piko sont sous
 * les cles de {@link fr.piko.api.energy.PikoEnergyTiers}.
 *
 * @param itemBatch     les objets aspires d'un coup (toutes les 10 ticks) par un tuyau d'objets en extraction
 * @param itemSpeed     la vitesse des objets, en blocs par tick
 * @param fluidRate     le debit de sortie d'un tuyau de liquide ou de gaz, en mB par tick
 * @param fluidCapacity la contenance d'un tuyau de liquide ou de gaz, en mB
 */
public record PipeTier(int itemBatch, float itemSpeed, int fluidRate, int fluidCapacity) {
    public PipeTier {
        if (itemBatch <= 0 || fluidRate <= 0 || fluidCapacity <= 0) {
            throw new IllegalArgumentException("nombres d'un tuyau strictement positifs : " + itemBatch + ", " + fluidRate + ", " + fluidCapacity);
        }
        if (!(itemSpeed > 0) || Float.isInfinite(itemSpeed)) {
            throw new IllegalArgumentException("vitesse d'un tuyau strictement positive et finie : " + itemSpeed);
        }
    }
}

package fr.pikofarm.logic;

import fr.piko.api.machine.MachineTier;
import net.minecraft.util.StringRepresentable;

/** Le sequenceur d'ADN (cahier des charges 5.4 et 8.4, R39) : purification par palier, rates, couts en donnees de recherche. */
public final class SequencerMath {
    /** La chance qu'une operation (sauf la copie) rate, sans module de stabilite. */
    public static final double FAILURE = 0.1;

    /** Les quatre operations, dans l'ordre du bouton de l'ecran. */
    public enum Operation implements StringRepresentable {
        PURIFY("purify"),
        OPTIMISE("optimise"),
        STABILISE("stabilise"),
        COPY("copy");

        private final String name;

        Operation(String name) {
            this.name = name;
        }

        public Operation next() {
            return values()[(ordinal() + 1) % values().length];
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    private SequencerMath() {}

    /** Le plafond de purification : 90 a la base, 95 a l'avance, 100 a l'elite et a l'ultime. */
    public static int cap(MachineTier tier) {
        return switch (tier) {
            case BASE -> 90;
            case ADVANCED -> 95;
            case ELITE, ULTIMATE -> 100;
        };
    }

    /** Le gain d'une purification : 10 points, 20 a l'ultime. */
    public static int gain(MachineTier tier) {
        return tier == MachineTier.ULTIMATE ? 20 : 10;
    }

    /** La qualite apres une purification ; jamais au-dela du plafond, jamais en dessous de la qualite d'avant. */
    public static int purified(int quality, MachineTier tier) {
        return Math.max(quality, Math.min(cap(tier), quality + gain(tier)));
    }

    /** La chance de rater, x0,6 par module de stabilite (au plus 2). */
    public static double failure(int stabilityModules) {
        return FAILURE * Math.pow(WasteMath.STABILITY_FACTOR, Math.clamp(stabilityModules, 0, ModuleEffects.MAX_STABILITY));
    }

    /** Les donnees de recherche que coute une operation ({@code disk} : la copie d'un disque de recherche). */
    public static long cost(Operation operation, boolean disk) {
        return switch (operation) {
            case PURIFY -> 100;
            case OPTIMISE, STABILISE -> 200;
            case COPY -> disk ? 500 : 50;
        };
    }
}

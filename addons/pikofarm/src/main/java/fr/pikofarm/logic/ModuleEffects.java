package fr.pikofarm.logic;

/**
 * Ce que font les modules relies a une machine (cahier des charges, 8.2). {@code full} : la recherche energetique est faite sur le
 * reseau de la machine ; sans elle, l'efficacite et le condensateur ne donnent que la moitie de leur gain.
 */
public record ModuleEffects(int speed, int efficiency, int condenser, int precision, boolean full) {
    public static final int MAX_SPEED = 3;
    public static final int MAX_EFFICIENCY = 3;
    public static final int MAX_CONDENSER = 1;
    public static final int MAX_PRECISION = 1;
    /** Les modules, comptes par la machine hors de ce record. */
    public static final int MAX_PRESSURE = 2;
    public static final int MAX_STABILITY = 2;
    public static final int MAX_REDSTONE = 1;
    /** Les modules le quantique au spectrometre, le rendement au synthetiseur. */
    public static final int MAX_QUANTUM = 1;
    public static final int MAX_YIELD = 1;
    public static final ModuleEffects NONE = new ModuleEffects(0, 0, 0, 0, false);

    public ModuleEffects {
        check(speed, MAX_SPEED, "vitesse");
        check(efficiency, MAX_EFFICIENCY, "efficacite");
        check(condenser, MAX_CONDENSER, "condensateur");
        check(precision, MAX_PRECISION, "precision");
    }

    /** Les modules comptes, ramenes a leurs plafonds (les premiers relies comptent). */
    public static ModuleEffects capped(int speed, int efficiency, int condenser, int precision, boolean full) {
        return new ModuleEffects(Math.clamp(speed, 0, MAX_SPEED), Math.clamp(efficiency, 0, MAX_EFFICIENCY),
                Math.clamp(condenser, 0, MAX_CONDENSER), Math.clamp(precision, 0, MAX_PRECISION), full);
    }

    /** x1,5 par module de vitesse. */
    public double speedFactor() {
        return Math.pow(1.5, speed);
    }

    /** x1,6 par module de vitesse ; x0,85 par module d'efficacite (x0,925 a moitie). */
    public double energyFactor() {
        return Math.pow(1.6, speed) * Math.pow(full ? 0.85 : 0.925, efficiency);
    }

    /** x4 sur la reserve avec un condensateur (x2,5 a moitie). */
    public double capacityFactor() {
        return condenser == 0 ? 1 : full ? 4 : 2.5;
    }

    private static void check(int count, int max, String name) {
        if (count < 0 || count > max) {
            throw new IllegalArgumentException("modules de " + name + " : " + count + " hors de 0.." + max);
        }
    }
}

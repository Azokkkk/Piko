package fr.piko.api.machine;

/** Effet des ameliorations de vitesse et d'efficacite (8 maximum de chaque). */
public final class UpgradeMath {
    public static final int MAX_UPGRADES = 8;
    // vitesse selon le nombre d'ameliorations : +50 % pour les deux premieres, comme avant, puis le pas grandit jusqu'a x10 a 8 ;
    // jamais moins que l'ancienne regle (1 + 0,5 par amelioration)
    private static final double[] SPEED = {1.0, 1.5, 2.0, 2.75, 3.5, 4.5, 5.75, 7.5, 10.0};

    private UpgradeMath() {}

    public static double speedMultiplier(int speedUpgrades) {
        return SPEED[clamp(speedUpgrades)];
    }

    public static double energyMultiplier(int speedUpgrades, int efficiencyUpgrades) {
        return Math.max(0.1, speedMultiplier(speedUpgrades) * Math.pow(0.85, clamp(efficiencyUpgrades)));
    }

    public static int ticks(int baseTicks, int speedUpgrades) {
        return Math.max(1, (int) Math.round(baseTicks / speedMultiplier(speedUpgrades)));
    }

    public static int energyPerTick(int baseEnergy, int speedUpgrades, int efficiencyUpgrades) {
        return Math.max(1, (int) Math.round(baseEnergy * energyMultiplier(speedUpgrades, efficiencyUpgrades)));
    }

    public static final int MAX_CAPACITY_UPGRADES = 4;

    /** Reserve d'energie : x2 par amelioration de capacite (4 au maximum, soit x16). */
    public static int capacity(int base, int capacityUpgrades) {
        return base << Math.max(0, Math.min(MAX_CAPACITY_UPGRADES, capacityUpgrades));
    }

    private static int clamp(int count) {
        return Math.max(0, Math.min(MAX_UPGRADES, count));
    }
}

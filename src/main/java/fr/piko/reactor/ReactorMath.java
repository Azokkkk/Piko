package fr.piko.reactor;

import fr.piko.api.reactor.ReactorFuel;

/** Les calculs du Reacteur Stellaire, sans monde : production, duree d'une cellule et vapeur, selon le combustible. */
public final class ReactorMath {
    /** Duree d'une cellule de fusion dans un 3x3x3. */
    public static final int TICKS_PER_CELL = 600;
    /** Les multiplicateurs de la cellule de fusion (x1) : un combustible inconnu (addon retire) brule ainsi. */
    public static final ReactorFuel BASE = new ReactorFuel(() -> net.minecraft.world.item.Items.AIR, 1, 1, 1);

    private ReactorMath() {}

    /** FE par tick d'une chambre de cote {@code chamber} : base x n² x energie (arrondi vers le bas, comme l'ancien x3/2). */
    public static long production(int base, int chamber, ReactorFuel fuel) {
        long rate = (long) base * chamber * chamber;
        return fuel.energy() == 1 ? rate : (long) Math.floor(rate * fuel.energy());
    }

    /** Duree d'une cellule : arrondi(2 400 / (n + 3)) ticks x duree (au moins 1 tick). */
    public static int cellTicks(int chamber, ReactorFuel fuel) {
        int ticks = Math.round(TICKS_PER_CELL * 4f / (chamber + 3));
        return fuel.duration() == 1 ? ticks : (int) Math.max(1, Math.min(Integer.MAX_VALUE, Math.round(ticks * fuel.duration())));
    }

    /** La vapeur par tick d'un combustible qui brule, a partir de celle de la cellule de fusion (arrondi vers le bas). */
    public static int steam(int perTick, ReactorFuel fuel) {
        return fuel.steam() == 1 ? perTick : (int) Math.min(Integer.MAX_VALUE, (long) Math.floor(perTick * fuel.steam()));
    }
}

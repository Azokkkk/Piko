package fr.piko.pikocat;

/** Detecte le double accroupissement (deux appuis en moins d'une demi-seconde) qui fait descendre le chat de l'epaule. */
public final class DoubleSneak {
    public static final int WINDOW = 10;
    private boolean wasSneaking;
    private long lastPress = Long.MIN_VALUE / 2;

    /** Vrai au deuxieme appui (front montant) en moins de WINDOW ticks ; l'appui d'apres repart de zero. */
    public boolean update(boolean sneaking, long gameTime) {
        boolean press = sneaking && !wasSneaking;
        wasSneaking = sneaking;
        if (!press) {
            return false;
        }
        if (gameTime - lastPress < WINDOW) {
            lastPress = Long.MIN_VALUE / 2;
            return true;
        }
        lastPress = gameTime;
        return false;
    }
}

package fr.piko.api.menu;

import fr.piko.api.machine.UpgradeType;
import java.util.OptionalInt;
import net.minecraft.core.Holder;

/**
 * Position d'un slot de machine dans l'ecran (coordonnees vanilla 176x166). {@code page} : 0 pour une case toujours visible, sinon le numero
 * de la page (a partir de 1) ou elle se montre ; les cases de pages differentes peuvent se superposer (les neuf cases de chaque page du
 * fournisseur de motifs).
 */
public record SlotSpec(int index, int x, int y, Role role, int page) {
    public enum Role { INPUT, OUTPUT, UPGRADE, FUEL }

    public SlotSpec(int index, int x, int y, Role role) {
        this(index, x, y, role, 0);
    }

    /** La meme case, montree seulement sur la page {@code page}. */
    public SlotSpec onPage(int page) {
        return new SlotSpec(index, x, y, role, page);
    }

    public static SlotSpec input(int index, int x, int y) {
        return new SlotSpec(index, x, y, Role.INPUT);
    }

    public static SlotSpec output(int index, int x, int y) {
        return new SlotSpec(index, x, y, Role.OUTPUT);
    }

    public static SlotSpec upgrade(int index, int x, int y) {
        return new SlotSpec(index, x, y, Role.UPGRADE);
    }

    public static SlotSpec fuel(int index, int x, int y) {
        return new SlotSpec(index, x, y, Role.FUEL);
    }

    /**
     * La case {@code index} d'une carte de ce type, a sa place dans la colonne des cartes ({@link #UPGRADE_X}, a la hauteur
     * {@link UpgradeType#slotY}). Une carte sans {@code slotY} n'a pas de place : {@link IllegalArgumentException}.
     */
    public static SlotSpec upgrade(int index, Holder<UpgradeType> type) {
        OptionalInt y = type.value().slotY();
        if (y.isEmpty()) {
            String name = type.unwrapKey().map(key -> key.location().toString()).orElse("sans identifiant");
            throw new IllegalArgumentException("la carte " + name + " n'a pas de place dans la colonne des cartes : donnez-lui un slotY");
        }
        return upgrade(index, UPGRADE_X, y.getAsInt());
    }

    /** La colonne des cartes d'amelioration, a droite de l'ecran, et la hauteur de chaque carte de Piko. */
    public static final int UPGRADE_X = 152;
    public static final int SPEED_UPGRADE_Y = 26;
    public static final int EFFICIENCY_UPGRADE_Y = 46;
    /** Ejection en haut de la colonne des ameliorations, capacite en bas. */
    public static final int EJECT_UPGRADE_Y = 6;
    public static final int CAPACITY_UPGRADE_Y = 66;
}

package fr.piko.api.machine;

import java.util.Objects;
import java.util.OptionalInt;

/**
 * Un type de carte d'amelioration, range dans le registre {@code piko:upgrade_type}.
 *
 * @param maxPerSlot combien de cartes de ce type une case prend, au moins 1
 * @param slotY      la hauteur de sa case dans la colonne des cartes, a droite de l'ecran ({@code SlotSpec.upgrade}) ; vide pour une carte
 *                   qu'aucun ecran ne place dans cette colonne
 */
public record UpgradeType(int maxPerSlot, OptionalInt slotY) {
    public UpgradeType {
        if (maxPerSlot < 1) {
            throw new IllegalArgumentException("une case prend au moins une carte : " + maxPerSlot);
        }
        Objects.requireNonNull(slotY, "slotY");
        if (slotY.isPresent() && slotY.getAsInt() < 0) {
            throw new IllegalArgumentException("la case d'une carte est dans l'ecran : slotY " + slotY.getAsInt());
        }
    }

    /** Une carte sans place dans la colonne des cartes. */
    public UpgradeType(int maxPerSlot) {
        this(maxPerSlot, OptionalInt.empty());
    }
}

package fr.piko.storage;

import fr.piko.api.machine.UpgradeMath;
import fr.piko.machine.PikoUpgradeTypes;
import fr.piko.machine.UpgradeSlots;
import fr.piko.api.menu.SlotSpec;
import net.minecraft.world.item.ItemStack;

/**
 * L'Amelioration de vitesse dans l'importateur et l'exportateur. Toujours un passage toutes les
 * {@value ImporterBlockEntity#INTERVAL} ticks ; ce qu'il deplace suit la table des machines ({@link UpgradeMath#speedMultiplier}).
 */
public final class TransferSpeed {
    /** La case de vitesse, en haut de la colonne des cartes, a la meme place sur les deux blocs (la carte de fabrication est en y 35). */
    public static final int SLOT_X = SlotSpec.UPGRADE_X, SLOT_Y = 15;
    public static final int MAX_CARDS = UpgradeMath.MAX_UPGRADES;

    private TransferSpeed() {}

    /** Ce qu'un passage deplace avec {@code cards} cartes, pour {@code base} sans carte. */
    public static int amount(int base, int cards) {
        return Math.max(1, (int) Math.round(base * UpgradeMath.speedMultiplier(cards)));
    }

    /** Le nombre de cartes de vitesse de la pile (8 au plus), 0 pour autre chose. */
    public static int cards(ItemStack stack) {
        return UpgradeSlots.accepts(PikoUpgradeTypes.SPEED, stack) ? Math.min(MAX_CARDS, stack.getCount()) : 0;
    }

    /** La case de vitesse prend l'Amelioration de vitesse, et rien d'autre. */
    public static boolean accepts(ItemStack stack) {
        return UpgradeSlots.accepts(PikoUpgradeTypes.SPEED, stack);
    }
}

package fr.piko.machine;

import fr.piko.api.energy.EnergyBuffer;
import fr.piko.api.machine.UpgradeCard;
import fr.piko.api.machine.UpgradeMath;
import fr.piko.api.machine.UpgradeType;
import fr.piko.api.menu.SlotSpec;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;

/**
 * Les cases de cartes d'amelioration, communes a toutes les machines qui en ont : quelle carte va dans quelle case, combien, et ou
 * dans l'ecran (la colonne de droite, chaque carte a sa hauteur, comme sur les machines de traitement). Une machine ajoute ses cases de cartes
 * a la fin de son inventaire : ses sauvegardes d'avant se relisent sans rien deplacer ({@link MachineItemHandler#deserializeNBT}). Les tuyaux et
 * les entonnoirs n'y ont jamais acces : seul le joueur pose une carte.
 */
public final class UpgradeSlots {
    private UpgradeSlots() {}

    /** Vrai si {@code stack} est une carte de ce type. */
    public static boolean accepts(Holder<UpgradeType> type, ItemStack stack) {
        return UpgradeCard.typeOf(stack).map(type::is).orElse(false);
    }

    /** Combien de cartes de ce type une case prend (son {@link UpgradeType#maxPerSlot}) : 8 de vitesse ou d'efficacite, 1 d'ejection, 4 de capacite. */
    public static int limit(Holder<UpgradeType> type) {
        return type.value().maxPerSlot();
    }

    /** La case {@code index} d'une carte de ce type, a sa place dans la colonne de droite de l'ecran (sa hauteur vient de son type). */
    public static SlotSpec spec(int index, Holder<UpgradeType> type) {
        return SlotSpec.upgrade(index, type);
    }

    /** Carte de capacite : reserve et entree d'energie x2 par carte, 4 au plus (comme sur les machines de traitement). */
    public static void applyCapacity(EnergyBuffer energy, int capacity, int maxReceive, int upgrades) {
        int count = Math.max(0, Math.min(UpgradeMath.MAX_CAPACITY_UPGRADES, upgrades));
        int wanted = UpgradeMath.capacity(capacity, count);
        if (energy.getMaxEnergyStored() != wanted) {
            energy.resize(wanted, maxReceive << count);
        }
    }
}

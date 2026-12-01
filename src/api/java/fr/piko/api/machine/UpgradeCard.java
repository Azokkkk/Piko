package fr.piko.api.machine;

import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

/**
 * Un objet qui est une carte d'amelioration. Un addon l'implemente sur son objet pour que les machines le prennent dans la case des
 * cartes de ce type.
 */
public interface UpgradeCard {
    /** Le type de cette carte, dans le registre {@code piko:upgrade_type}. */
    ResourceKey<UpgradeType> upgradeType();

    /** Le type de carte de {@code stack}, ou vide si ce n'est pas une carte. */
    static Optional<ResourceKey<UpgradeType>> typeOf(ItemStack stack) {
        return stack.getItem() instanceof UpgradeCard card ? Optional.of(card.upgradeType()) : Optional.empty();
    }
}

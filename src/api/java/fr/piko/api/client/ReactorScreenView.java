package fr.piko.api.client;

import fr.piko.api.menu.GuiValueType;
import fr.piko.api.reactor.ReactorButtonEvent;
import fr.piko.api.reactor.ReactorFuel;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Ce que l'ecran du reacteur montre a une extension d'addon ({@link ReactorScreenExtension}) : les valeurs du menu, et un bouton vers le serveur. */
public interface ReactorScreenView {
    /** Une valeur d'ecran du menu : une valeur de Piko ou celle que l'addon pose dans {@code ReactorTickEvent#setScreenValue}. */
    int value(Holder<GuiValueType> value);

    /** Le combustible de la cellule qui brule ; null si aucune ne brule. */
    @Nullable Holder<ReactorFuel> burningFuel();

    /** Les cellules posees dans la case du controleur (une copie ; vide s'il n'y en a pas). */
    ItemStack loadedFuel();

    /**
     * Envoie un bouton au serveur : le reacteur publie un {@link ReactorButtonEvent} avec cet identifiant.
     *
     * @throws IllegalArgumentException si {@code id} est sous {@link ReactorButtonEvent#FIRST_ADDON_ID} (les boutons de Piko)
     */
    void sendButton(int id);
}

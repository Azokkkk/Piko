package fr.piko.api.menu;

import net.minecraft.world.entity.player.Player;

/**
 * Un hote de {@link PikoMenu} qui recoit les boutons de son ecran : le paquet de bouton de menu de vanilla porte un identifiant, que
 * {@link PikoMenu#clickMenuButton} lui passe. L'hote ignore tout identifiant qu'il ne connait pas.
 */
public interface MenuButtonHost {
    /** Vrai si {@code id} est un bouton de cet hote (meme si la valeur n'a pas bouge : elle etait deja a sa borne). */
    boolean menuButton(Player player, int id);
}

package fr.piko.api.reactor;

import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;

/**
 * Un bouton d'addon de l'ecran du reacteur, cote serveur, sur le bus de NeoForge. L'ecran l'envoie par
 * {@code ReactorScreenView#sendButton(int)} ; seuls les identifiants a partir de {@link #FIRST_ADDON_ID} arrivent ici. Un ecouteur qui
 * reconnait le sien appelle {@link #setHandled()}. Choisissez des identifiants propres a votre addon (par exemple 1000 + un nombre tire de
 * son nom) : deux addons peuvent etre installes ensemble.
 */
public class ReactorButtonEvent extends Event {
    /** Le premier identifiant de bouton reserve aux addons ; ceux d'avant sont a Piko. */
    public static final int FIRST_ADDON_ID = 1000;

    private final ReactorView view;
    private final Player player;
    private final int id;
    private boolean handled;

    /** Reserve a Piko, qui le poste. */
    public ReactorButtonEvent(ReactorView view, Player player, int id) {
        this.view = view;
        this.player = player;
        this.id = id;
    }

    public ReactorView view() {
        return view;
    }

    public Player player() {
        return player;
    }

    public int id() {
        return id;
    }

    /** Le bouton est a cet addon, qui l'a traite. */
    public void setHandled() {
        handled = true;
    }

    public boolean isHandled() {
        return handled;
    }
}

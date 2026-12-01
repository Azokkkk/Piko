package fr.piko.api.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Un morceau d'ecran d'addon dans le panneau lateral de l'ecran du reacteur. Le panneau s'ouvre en glissant a droite de l'ecran quand au
 * moins une extension est visible, et se replie quand plus aucune ne l'est. Les extensions y sont empilees dans l'ordre de leur
 * identifiant ({@link PikoReactorScreens#register}). Cote client seulement.
 */
public interface ReactorScreenExtension {
    /** Vrai si l'extension se montre maintenant (relu a chaque image). */
    boolean visible(ReactorScreenView view);

    /** La largeur de l'extension en pixels, sans la marge du panneau. */
    int width();

    /** La hauteur de l'extension en pixels. */
    int height();

    /** Dessine l'extension, son coin haut gauche en ({@code x}, {@code y}) ; la souris est en coordonnees de l'ecran. */
    void render(GuiGraphics g, ReactorScreenView view, int x, int y, int mouseX, int mouseY, float partialTick);

    /** Un clic dans l'extension, en coordonnees relatives a son coin : vrai s'il est pris. */
    default boolean mouseClicked(ReactorScreenView view, double mouseX, double mouseY, int button) {
        return false;
    }

    /** La bulle sous la souris (coordonnees relatives a son coin) ; vide pour aucune. */
    default List<Component> tooltip(ReactorScreenView view, int mouseX, int mouseY) {
        return List.of();
    }
}

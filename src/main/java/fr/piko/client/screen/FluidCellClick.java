package fr.piko.client.screen;

import org.lwjgl.glfw.GLFW;

/**
 * Ce qu'un clic sur la grille de l'onglet liquides du terminal fait. La decision seule, sans ecran : {@link TerminalScreen} l'execute
 * (le test JUnit la tient). Seul le clic gauche agit ; tout autre bouton est avale par la grille, sans rien faire : l'onglet liquides ne
 * passe jamais par la logique des objets, qui agirait sur l'objet de meme rang dans une liste que l'ecran ne montre pas.
 */
final class FluidCellClick {
    enum Action {
        /** Ouvre l'ecran de plan du liquide, sans toucher a ce que le curseur porte. */
        OPEN_PLAN,
        /** Remplit le conteneur porte avec le liquide de la case, ou le vide dans le reseau (l'ecran regarde s'il est plein). */
        FILL_OR_EMPTY,
        NOTHING
    }

    private FluidCellClick() {}

    /**
     * @param button     le bouton de la souris
     * @param ctrl       Ctrl est tenu (Maj n'y change rien : pas de « x16 » pour un liquide)
     * @param handEmpty  le curseur ne porte rien
     * @param craftable  la case est un liquide que le reseau fabrique
     */
    static Action of(int button, boolean ctrl, boolean handEmpty, boolean craftable) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return Action.NOTHING;
        }
        // Ctrl + clic ouvre le plan meme avec un conteneur en main ; a main vide, un clic simple suffit
        if (craftable && (ctrl || handEmpty)) {
            return Action.OPEN_PLAN;
        }
        return handEmpty ? Action.NOTHING : Action.FILL_OR_EMPTY;
    }
}

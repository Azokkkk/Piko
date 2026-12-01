package fr.piko.client.screen;

/**
 * Ce que dit la ligne du stockage (« Stockage : N / M »), a droite de celle de l'inventaire. Un nombre grand, groupe par milliers, allonge
 * l'etiquette : jamais d'echelle non entiere (le texte serait irregulier a certaines echelles d'interface), elle perd d'abord le
 * libelle « Inventaire », a sa gauche, puis son propre prefixe « Stockage : ». La decision seule, sans ecran : {@link TerminalScreen}
 * l'execute (le test JUnit la tient).
 */
enum StorageLabelFit {
    /** Elle tient a cote d'« Inventaire » : les deux sont dessines. */
    BESIDE_INVENTORY,
    /** Elle ne tient pas a cote : « Inventaire » n'est pas dessine, elle prend toute la ligne, a l'echelle 1. */
    WHOLE_LINE,
    /** Elle ne tient pas sur toute la ligne : « N / M » seul, sans « Stockage : ». */
    NUMBERS_ONLY;

    /**
     * @param labelWidth     la largeur de l'etiquette complete
     * @param lineWidth      la largeur de la ligne, de la marge gauche a la marge droite
     * @param inventoryWidth la largeur du libelle « Inventaire »
     * @param gap            l'espace qu'on laisse entre les deux
     */
    static StorageLabelFit of(int labelWidth, int lineWidth, int inventoryWidth, int gap) {
        if (labelWidth <= lineWidth - inventoryWidth - gap) {
            return BESIDE_INVENTORY;
        }
        return labelWidth <= lineWidth ? WHOLE_LINE : NUMBERS_ONLY;
    }
}

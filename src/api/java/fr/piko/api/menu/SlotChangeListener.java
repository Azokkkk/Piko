package fr.piko.api.menu;

/**
 * Un inventaire de menu dont les piles sont celles de la machine elle-meme : {@link PikoMenu} les modifie en place (Maj-clic, fusion de
 * piles) sans passer par l'inventaire, puis lui dit quelle case a bouge pour qu'il se sauvegarde ou recalcule sa recette. Les inventaires des
 * machines de Piko l'implementent ; celui d'une machine d'addon le peut aussi.
 */
public interface SlotChangeListener {
    /** La pile de cette case vient d'etre modifiee en place. */
    void slotChanged(int slot);
}

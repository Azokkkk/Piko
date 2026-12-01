package fr.piko.menu;

import fr.piko.api.menu.MenuButtonHost;

/**
 * Le panneau propre a un hote de {@code MachineScreen} : ce que l'ecran dessine sous ou a cote des cases, en plus de la jauge d'energie et
 * des cases elles-memes. L'hote le declare par {@link MachineGuiHost#guiPanel} ; l'ecran n'a pas a deviner qui il sert.
 * <p>
 * Un panneau a des boutons ({@link #hasButtons}) quand son ecran en dessine : ils envoient un identifiant au serveur, qui n'a de quoi le
 * recevoir que si l'hote est un {@link MenuButtonHost}. Les deux vont ensemble.
 */
public enum GuiPanel {
    /** Pas de panneau : l'ecran de la machine, tel quel. */
    NONE(0, false),
    /** Un porteur de motifs sans mode bloquant (le processeur) : sa priorite et sa visibilite dans le terminal d'acces, sous sa grille. */
    HOLDER(32, true),
    /**
     * Un fournisseur de motifs : sa priorite, son mode bloquant, la face par laquelle il pousse et le compte des motifs d'etabli qu'il ignore, a
     * droite de sa grille ; ses pages sous la grille ; sa visibilite dans le terminal d'acces, en dessous.
     */
    PROVIDER(40, true),
    /** Le coeur de fabrication : l'etat de sa grappe, sa memoire, ses coprocesseurs et le bouton de son mode de selection. */
    CORE(0, true),
    /** L'assembleur moleculaire : sa grille, sa barre de progression et son tampon ; rien a regler. */
    ASSEMBLER(0, false),
    /** Le lecteur de disques : sa priorite parmi les stockages du reseau, sous sa jauge. */
    DRIVE(18, true),
    /** L'exportateur : l'etat de sa carte de fabrication, sous son filtre ; rien a regler. */
    EXPORTER(0, false),
    /** L'importeur : la case de son filtre Piko et une ligne qui dit ce qu'il aspire ; rien a regler. */
    IMPORTER(0, false),
    /** La batterie : le patron de ses six faces, a cote de sa jauge ; un clic change le mode d'une face. */
    BATTERY(0, true);

    private final int extraHeight;
    private final boolean buttons;

    GuiPanel(int extraHeight, boolean buttons) {
        this.extraHeight = extraHeight;
        this.buttons = buttons;
    }

    /** Pixels ajoutes sous la zone de la machine : le panneau grandit et l'inventaire du joueur descend d'autant. */
    public int extraHeight() {
        return extraHeight;
    }

    /** Vrai si l'ecran du panneau dessine des boutons, donc si l'hote doit etre un {@link MenuButtonHost}. */
    public boolean hasButtons() {
        return buttons;
    }
}

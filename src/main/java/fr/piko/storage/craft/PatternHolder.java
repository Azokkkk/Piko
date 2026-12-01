package fr.piko.storage.craft;

import fr.piko.storage.Pattern;
import java.util.List;
import java.util.Map;

/**
 * Un bloc qui porte des motifs et sait executer leurs operations : l'executant d'une tache.
 * <p>
 * Contrat d'ecran : un porteur qui a un ecran (un {@code MachineGuiHost}) declare son panneau par {@code guiPanel()}
 * ({@code GuiPanel.HOLDER} ou {@code GuiPanel.PROVIDER}, dont {@code guiExtraHeight()} decoule) et implemente {@code MenuButtonHost} pour recevoir
 * ses boutons. Sans le panneau, les boutons n'ont pas de place ou le panneau chevauche l'inventaire du joueur ; sans l'hote, ils sont morts
 * (le menu n'a personne a qui les passer). Un panneau sans bouton ({@code GuiPanel#hasButtons}) n'a pas besoin de l'hote : c'est celui de
 * l'assembleur moleculaire ({@code GuiPanel.ASSEMBLER}), qui n'est pas un porteur mais suit la meme regle. Le test
 * {@code everyButtonPanelHasAButtonHost} la verifie pour le processeur, le fournisseur, le coeur et l'assembleur.
 */
public interface PatternHolder {
    enum Readiness {
        /** Peut recevoir une operation tout de suite. */
        READY,
        /** Occupe : il faut attendre qu'il se libere. */
        BUSY,
        /** Libre, mais sans assez d'energie pour une operation. */
        NO_ENERGY,
        /** Il n'y a aucune machine a servir (un fournisseur dans le vide, ou un motif d'etabli sans assembleur devant le fournisseur). */
        NO_MACHINE,
        /** La machine est la, mais elle refuse les entrees : occupee ou incompatible. */
        REFUSED
    }

    List<Pattern> heldPatterns();

    /**
     * Les motifs que le porteur a mais que rien ne fait travailler en ce moment : un motif d'etabli dont le fournisseur n'a pas d'assembleur
     * devant lui. Le reseau ne les planifie ni ne les liste ({@link #heldPatterns} ne les donne pas), mais une tache deja lancee sait que le
     * porteur les a : le repartiteur les compte comme portes, et {@link #readiness} dit {@link Readiness#NO_MACHINE}. Vide par defaut.
     */
    default List<Pattern> dormantPatterns() {
        return List.of();
    }

    /** Les motifs de priorite plus haute sont essayes en premier, par le planificateur comme par le repartiteur. */
    int patternPriority();

    Readiness readiness(Pattern pattern);

    /**
     * Execute une operation de ce motif ; appele seulement si {@link #readiness} vaut {@link Readiness#READY}. La tache
     * a deja retire {@code concrete.inputs()} de sa memoire : {@code concrete} est la grille reelle (celle d'un motif qui
     * substitue est tiree de la memoire de la tache), pas forcement le motif porte. Rend ce qui n'a pas pu etre livre, que la
     * tache remet dans sa memoire : vide si l'executant est desormais proprietaire de tout.
     */
    Map<CraftKey, Long> run(Pattern concrete);
}

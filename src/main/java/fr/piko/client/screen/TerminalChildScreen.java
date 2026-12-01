package fr.piko.client.screen;

/**
 * Ecran ouvert depuis un terminal (plan, taches) : le menu serveur du terminal reste ouvert derriere lui, et sa vue continue de
 * recevoir le contenu (les paquets vont au menu, pas a l'ecran). Revenir au terminal se fait par {@code setScreen(parent())}, jamais
 * en fermant le menu.
 */
public interface TerminalChildScreen {
    TerminalScreen parent();
}

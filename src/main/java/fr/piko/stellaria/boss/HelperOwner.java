package fr.piko.stellaria.boss;

import java.util.UUID;

/**
 * Un boss qui a des aides (aiguilles, sabliers, echos, mangeurs...) : des entites jamais sauvees, dont il garde les UUID en memoire. Une aide
 * verifie son maitre par cette interface, quel que soit le boss, et disparait s'il ne la compte plus parmi les siennes.
 */
public interface HelperOwner {
    /** Vrai si cette aide (son UUID) est a lui. */
    boolean owns(UUID helper);
}

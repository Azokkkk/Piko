package fr.piko.api.machine;

/**
 * Ce que donne un palier a une machine de traitement. {@link #COLUMNS} : des traitements en plus, chacun avec ses entrees et sa sortie,
 * en colonnes dans l'ecran. {@link #BATCH} : la machine garde ses cases, et une operation fait autant de lots que le palier a de
 * traitements (x3, x5, x7), si elle a les ingredients et la place.
 */
public enum TierMode {
    COLUMNS,
    BATCH
}

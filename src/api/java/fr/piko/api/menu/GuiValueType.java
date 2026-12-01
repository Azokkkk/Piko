package fr.piko.api.menu;

/**
 * Une valeur entiere qu'un ecran de machine lit chez son bloc (energie, progression...), rangee dans le registre {@code piko:gui_value}.
 * C'est un jeton : son identite est son entree de registre. Les valeurs voyagent dans l'ordre de leur identifiant numerique
 * synchronise, deux emplacements de 16 bits par valeur, si bien qu'une valeur d'addon passe avec celles de Piko.
 */
public final class GuiValueType {
}

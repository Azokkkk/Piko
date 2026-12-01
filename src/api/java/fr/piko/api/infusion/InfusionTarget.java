package fr.piko.api.infusion;

/**
 * Ce qui peut prendre une impregnation a l'autel de Piko : les outils de Piko ({@code TOOL}), tout (outils et armure stellaire,
 * {@code ALL}), une seule piece d'armure stellaire, ou une seule sorte d'outil. Les cibles par sorte ne prennent que cette sorte : le
 * marteau n'est pas une pioche, l'excavatrice pas une pelle.
 */
public enum InfusionTarget {
    TOOL, ALL, HEAD, CHEST, LEGS, FEET, SWORD, AXE, PICKAXE, SHOVEL
}

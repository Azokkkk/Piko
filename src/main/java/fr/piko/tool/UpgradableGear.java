package fr.piko.tool;

import net.minecraft.world.item.ItemStack;

/**
 * Objet Piko qui monte de palier a l'autel d'impregnation et prend des impregnations : les outils et l'armure stellaire.
 * Le palier est le composant {@code piko:tool_tier} (absent : stellarite), lu par {@link ToolStats#tier}.
 */
public interface UpgradableGear {
    /** Ecrit le palier dans la pile (durabilite, attributs...), en gardant les impregnations et la proportion d'usure. */
    void applyTier(ItemStack stack, ToolTier tier);
}

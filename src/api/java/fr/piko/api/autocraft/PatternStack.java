package fr.piko.api.autocraft;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Une case d'un motif d'addon ({@link PikoPattern}) : un objet, un liquide ou un produit chimique de Mekanism (par son identifiant),
 * avec sa quantite a cote. La quantite de la pile modele ne compte pas.
 */
public sealed interface PatternStack {
    /** {@code count} objets identiques a {@code template} (objet et composants). */
    record Item(ItemStack template, long count) implements PatternStack {}

    /** {@code amount} mB du liquide {@code template} (liquide et composants). */
    record Fluid(FluidStack template, long amount) implements PatternStack {}

    /** {@code amount} mB du produit chimique de Mekanism {@code id}. */
    record Chemical(ResourceLocation id, long amount) implements PatternStack {}
}

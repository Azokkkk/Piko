package fr.piko.api.autocraft;

import net.minecraft.resources.ResourceLocation;

/**
 * Les produits chimiques d'une machine, pour le fournisseur de motifs, par leur identifiant : l'adaptateur de Mekanism de Piko la
 * fabrique, et rien ici ne charge de classe de Mekanism. Une machine sans produits chimiques n'en a pas ({@code null}), comme pour les
 * poignees d'objets et de liquides.
 */
public interface ChemicalPort {
    /** Verse jusqu'a {@code amount} mB de {@code id} ; renvoie ce qui est entre, ou ce qui entrerait si {@code simulate}. */
    long insert(ResourceLocation id, long amount, boolean simulate);

    /** Retire jusqu'a {@code amount} mB de {@code id} ; renvoie ce qui est sorti, ou ce qui sortirait si {@code simulate}. */
    long extract(ResourceLocation id, long amount, boolean simulate);

    /** La machine contient-elle ce produit, qu'il puisse sortir ou non ? */
    boolean holds(ResourceLocation id);
}

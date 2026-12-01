package fr.piko.compat.mekanism;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Le cote client de la compatibilite Mekanism, a part pour qu'un serveur ne voie jamais les classes de dessin. */
public final class MekanismCompatClient {
    private MekanismCompatClient() {}

    /** Dessine un produit chimique dans une case de 16 x 16 ; rien sans Mekanism. */
    public static void render(GuiGraphics g, ResourceLocation chemical, int x, int y) {
        if (MekanismCompat.isLoaded()) {
            MekanismChemicalsClient.render(g, chemical, x, y);
        }
    }
}

package fr.piko.compat.mekanism;

import mekanism.api.chemical.Chemical;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** Le dessin d'un produit chimique dans le terminal : sa texture dans l'atlas des blocs, teinte comprise, comme les cuves de Mekanism. */
final class MekanismChemicalsClient {
    private MekanismChemicalsClient() {}

    static void render(GuiGraphics g, ResourceLocation id, int x, int y) {
        Chemical chemical = MekanismChemicals.chemical(id).map(holder -> holder.value()).orElse(null);
        if (chemical == null) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(chemical.getIcon());
        int tint = chemical.getTint();
        g.blit(x, y, 0, 16, 16, sprite, ((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f, 1f);
    }
}

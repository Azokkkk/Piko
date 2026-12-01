package fr.piko.client.stellaria;

import fr.piko.Piko;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SlimeRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Slime;

/** Meteorite vagabonde : le modele du slime (coeur + croute translucide) avec une texture de roche d'etoile. */
public class MeteoriteRenderer extends SlimeRenderer {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/meteorite.png");

    public MeteoriteRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Slime entity) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(Slime entity, BlockPos pos) {
        return 12;
    }
}

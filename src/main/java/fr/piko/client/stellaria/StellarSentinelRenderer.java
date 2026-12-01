package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.StellarSentinel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Sentinelle stellaire, toujours lumineuse. */
public class StellarSentinelRenderer extends MobRenderer<StellarSentinel, StellarSentinelModel> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/stellar_sentinel.png");

    public StellarSentinelRenderer(EntityRendererProvider.Context context) {
        super(context, new StellarSentinelModel(context.bakeLayer(StellarSentinelModel.LAYER)), 0.3f);
    }

    @Override
    public ResourceLocation getTextureLocation(StellarSentinel entity) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(StellarSentinel entity, BlockPos pos) {
        return 15;
    }
}

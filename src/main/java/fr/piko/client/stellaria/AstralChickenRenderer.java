package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.AstralChicken;
import net.minecraft.client.model.ChickenModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Poule astrale : le modele de la poule vanilla (meme disposition de texture), une plume neuve, et une couche lumineuse
 * (RenderType.eyes) pour la crete, la queue et l'oeil : elles brillent quelle que soit la lumiere.
 */
public class AstralChickenRenderer extends MobRenderer<AstralChicken, ChickenModel<AstralChicken>> {
    private static final ResourceLocation SKIN = Piko.id("textures/entity/astral_chicken.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/astral_chicken_glow.png");

    public AstralChickenRenderer(EntityRendererProvider.Context context) {
        super(context, new ChickenModel<>(context.bakeLayer(ModelLayers.CHICKEN)), 0.3f);
        addLayer(new GlowLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(AstralChicken entity) {
        return SKIN;
    }

    /** Le battement d'ailes de la poule vanilla. */
    @Override
    protected float getBob(AstralChicken chicken, float partialTick) {
        float flap = Mth.lerp(partialTick, chicken.oFlap, chicken.flap);
        float speed = Mth.lerp(partialTick, chicken.oFlapSpeed, chicken.flapSpeed);
        return (Mth.sin(flap) + 1.0F) * speed;
    }

    /** Le meme modele que la peau, redessine pleine lumiere avec la texture lumineuse. */
    private static final class GlowLayer extends EyesLayer<AstralChicken, ChickenModel<AstralChicken>> {
        GlowLayer(RenderLayerParent<AstralChicken, ChickenModel<AstralChicken>> parent) {
            super(parent);
        }

        @Override
        public RenderType renderType() {
            return RenderType.eyes(GLOW);
        }
    }
}

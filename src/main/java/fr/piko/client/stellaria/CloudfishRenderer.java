package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.Cloudfish;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** Poisson des nues : sa peau, et une couche lumineuse (RenderType.eyes) pour les ecailles, les rayons des nageoires et l'oeil. */
public class CloudfishRenderer extends MobRenderer<Cloudfish, CloudfishModel> {
    private static final ResourceLocation SKIN = Piko.id("textures/entity/cloudfish.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/cloudfish_glow.png");

    public CloudfishRenderer(EntityRendererProvider.Context context) {
        super(context, new CloudfishModel(context.bakeLayer(CloudfishModel.LAYER)), 0.15f);
        addLayer(new GlowLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Cloudfish entity) {
        return SKIN;
    }

    /** Le meme modele que la peau, redessine pleine lumiere avec la texture lumineuse. */
    private static final class GlowLayer extends EyesLayer<Cloudfish, CloudfishModel> {
        GlowLayer(RenderLayerParent<Cloudfish, CloudfishModel> parent) {
            super(parent);
        }

        @Override
        public RenderType renderType() {
            return RenderType.eyes(GLOW);
        }
    }
}

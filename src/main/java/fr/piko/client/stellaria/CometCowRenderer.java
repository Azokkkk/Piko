package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.CometCow;
import net.minecraft.client.model.CowModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Vache-comete : le modele de la vache vanilla (meme disposition de texture), une peau neuve, et une couche lumineuse (RenderType.eyes)
 * pour la traînee de comete du dos, les yeux et quelques etoiles : elles brillent quelle que soit la lumiere.
 */
public class CometCowRenderer extends MobRenderer<CometCow, CowModel<CometCow>> {
    private static final ResourceLocation SKIN = Piko.id("textures/entity/comet_cow.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/comet_cow_glow.png");

    public CometCowRenderer(EntityRendererProvider.Context context) {
        super(context, new CowModel<>(context.bakeLayer(ModelLayers.COW)), 0.7f);
        addLayer(new GlowLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(CometCow entity) {
        return SKIN;
    }

    /** Le meme modele que la peau, redessine pleine lumiere avec la texture lumineuse. */
    private static final class GlowLayer extends EyesLayer<CometCow, CowModel<CometCow>> {
        GlowLayer(RenderLayerParent<CometCow, CowModel<CometCow>> parent) {
            super(parent);
        }

        @Override
        public RenderType renderType() {
            return RenderType.eyes(GLOW);
        }
    }
}

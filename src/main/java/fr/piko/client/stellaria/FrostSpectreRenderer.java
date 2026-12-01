package fr.piko.client.stellaria;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.entity.FrostSpectre;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/**
 * Spectre de givre : un corps indigo legerement translucide et une couche lumineuse (yeux, cristaux, etoiles, ourlet givre) a pleine lumiere. La
 * couche ne se dessine pas sous Invisibilite.
 */
public class FrostSpectreRenderer extends MobRenderer<FrostSpectre, FrostSpectreModel> {
    private static final ResourceLocation SKIN = Piko.id("textures/entity/frost_spectre.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/frost_spectre_glow.png");

    public FrostSpectreRenderer(EntityRendererProvider.Context context) {
        super(context, new FrostSpectreModel(context.bakeLayer(FrostSpectreModel.LAYER)), 0.3f);
        addLayer(new GlowLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(FrostSpectre entity) {
        return SKIN;
    }

    /** Toujours translucide (sauf le contour lumineux) : la transparence du corps se regle par la couleur du modele. */
    @Nullable
    @Override
    protected RenderType getRenderType(FrostSpectre entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (glowing) {
            return super.getRenderType(entity, bodyVisible, translucent, glowing);
        }
        return bodyVisible || translucent ? RenderType.entityTranslucent(getTextureLocation(entity)) : null;
    }

    /** Le meme modele que la peau, redessine pleine lumiere avec la texture lumineuse, sans la translucidite du corps. */
    private static final class GlowLayer extends RenderLayer<FrostSpectre, FrostSpectreModel> {
        GlowLayer(RenderLayerParent<FrostSpectre, FrostSpectreModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, FrostSpectre spectre, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (spectre.isInvisible()) {
                return;
            }
            FrostSpectreModel model = getParentModel();
            VertexConsumer consumer = buffer.getBuffer(RenderType.eyes(GLOW));
            float alpha = model.alpha;
            model.alpha = 1;
            model.renderToBuffer(pose, consumer, 15728640, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, 255, 255, 255));
            model.alpha = alpha;
        }
    }
}

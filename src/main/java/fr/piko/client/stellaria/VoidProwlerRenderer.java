package fr.piko.client.stellaria;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.entity.VoidProwler;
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
 * Rodeur du neant : un corps noir violace, translucide selon la distance de l'appareil (VoidProwler.bodyAlpha), et une couche lumineuse
 * (yeux, veines cyan) qui ne disparait jamais tout a fait : sa couleur est multipliee par max(opacite, 0,35). De loin, on ne voit que deux yeux
 * dans le taillis. La couche ne se dessine pas sous Invisibilite.
 */
public class VoidProwlerRenderer extends MobRenderer<VoidProwler, VoidProwlerModel> {
    private static final ResourceLocation SKIN = Piko.id("textures/entity/void_prowler.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/void_prowler_glow.png");
    /** Le plancher de la lueur : les yeux restent visibles meme quand le corps ne l'est plus. */
    public static final float MIN_GLOW = 0.35f;

    public VoidProwlerRenderer(EntityRendererProvider.Context context) {
        super(context, new VoidProwlerModel(context.bakeLayer(VoidProwlerModel.LAYER)), 0.5f);
        addLayer(new GlowLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(VoidProwler entity) {
        return SKIN;
    }

    @Override
    public void render(VoidProwler entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float alpha = VoidProwler.bodyAlpha(Math.sqrt(entityRenderDispatcher.distanceToSqr(entity)));
        model.bodyAlpha = alpha;
        shadowStrength = alpha;
        super.render(entity, yaw, partialTick, pose, buffer, light);
    }

    /** Toujours translucide (sauf le contour lumineux) : la transparence du corps se regle par la couleur. */
    @Nullable
    @Override
    protected RenderType getRenderType(VoidProwler entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (glowing) {
            return super.getRenderType(entity, bodyVisible, translucent, glowing);
        }
        return bodyVisible || translucent ? RenderType.entityTranslucent(getTextureLocation(entity)) : null;
    }

    /** Le meme modele que la peau, redessine pleine lumiere avec la texture lumineuse, assombri quand le corps s'efface (jamais sous 0,35). */
    private static final class GlowLayer extends RenderLayer<VoidProwler, VoidProwlerModel> {
        GlowLayer(RenderLayerParent<VoidProwler, VoidProwlerModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, VoidProwler prowler, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (prowler.isInvisible()) {
                return;
            }
            VoidProwlerModel model = getParentModel();
            float glow = Math.max(model.bodyAlpha, MIN_GLOW);
            int channel = Math.round(255 * glow);
            VertexConsumer consumer = buffer.getBuffer(RenderType.eyes(GLOW));
            float alpha = model.bodyAlpha;
            model.bodyAlpha = 1;  // la lueur n'est pas rendue translucide : c'est sa couleur qui baisse
            model.renderToBuffer(pose, consumer, 15728640, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, channel, channel, channel));
            model.bodyAlpha = alpha;
        }
    }
}

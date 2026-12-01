package fr.piko.client.stellaria;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.entity.ScoriaGolem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * Golem de scorie : un corps de scorie sombre et une couche lumineuse (fissures de braise, coeur, yeux) a pleine lumiere, qui bat doucement comme
 * une braise qu'on souffle. La couche ne se dessine pas sous Invisibilite.
 */
public class ScoriaGolemRenderer extends MobRenderer<ScoriaGolem, ScoriaGolemModel> {
    private static final ResourceLocation SKIN = Piko.id("textures/entity/scoria_golem.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/scoria_golem_glow.png");

    public ScoriaGolemRenderer(EntityRendererProvider.Context context) {
        super(context, new ScoriaGolemModel(context.bakeLayer(ScoriaGolemModel.LAYER)), 0.9f);
        addLayer(new GlowLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(ScoriaGolem entity) {
        return SKIN;
    }

    /** Le meme modele que la peau, redessine pleine lumiere avec la texture lumineuse, entre 80 et 100 % de sa force. */
    private static final class GlowLayer extends RenderLayer<ScoriaGolem, ScoriaGolemModel> {
        GlowLayer(RenderLayerParent<ScoriaGolem, ScoriaGolemModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, ScoriaGolem golem, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (golem.isInvisible()) {
                return;
            }
            int channel = Math.round(255 * (0.9f + 0.1f * Mth.sin(ageInTicks * 0.12f)));
            VertexConsumer consumer = buffer.getBuffer(RenderType.eyes(GLOW));
            getParentModel().renderToBuffer(pose, consumer, 15728640, OverlayTexture.NO_OVERLAY, FastColor.ARGB32.color(255, channel, channel, channel));
        }
    }
}

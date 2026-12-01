package fr.piko.client.stellaria;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.entity.NebulaSheep;
import net.minecraft.client.model.SheepFurModel;
import net.minecraft.client.model.SheepModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Mouton nebuleux : le modele du mouton vanilla (meme disposition de texture), une peau sombre et une laine sans teinte, cachee quand il
 * est tondu, parsemee de petites etoiles qui brillent (RenderType.eyes) quelle que soit la lumiere.
 */
public class NebulaSheepRenderer extends MobRenderer<NebulaSheep, SheepModel<NebulaSheep>> {
    private static final ResourceLocation SKIN = Piko.id("textures/entity/nebula_sheep.png");
    private static final ResourceLocation WOOL = Piko.id("textures/entity/nebula_sheep_wool.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/nebula_sheep_glow.png");

    public NebulaSheepRenderer(EntityRendererProvider.Context context) {
        super(context, new SheepModel<>(context.bakeLayer(ModelLayers.SHEEP)), 0.7f);
        addLayer(new WoolLayer(this, context.getModelSet()));
        addLayer(new GlowLayer(this, context.getModelSet()));
    }

    @Override
    public ResourceLocation getTextureLocation(NebulaSheep entity) {
        return SKIN;
    }

    /** La laine : le modele de laine du mouton, sans teinte, absent quand le mouton est tondu. */
    private static final class WoolLayer extends RenderLayer<NebulaSheep, SheepModel<NebulaSheep>> {
        private final SheepFurModel<NebulaSheep> model;

        WoolLayer(RenderLayerParent<NebulaSheep, SheepModel<NebulaSheep>> parent, EntityModelSet models) {
            super(parent);
            model = new SheepFurModel<>(models.bakeLayer(ModelLayers.SHEEP_FUR));
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, NebulaSheep sheep, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (!sheep.isSheared() && !sheep.isInvisible()) {
                coloredCutoutModelCopyLayerRender(getParentModel(), model, WOOL, pose, buffer, light, sheep, limbSwing, limbSwingAmount, ageInTicks,
                        netHeadYaw, headPitch, partialTick, -1);
            }
        }
    }

    /** Les etoiles de la laine : memes formes que la laine, texture lumineuse, tres eclairee ; elles partent avec la laine. */
    private static final class GlowLayer extends RenderLayer<NebulaSheep, SheepModel<NebulaSheep>> {
        private final SheepFurModel<NebulaSheep> model;

        GlowLayer(RenderLayerParent<NebulaSheep, SheepModel<NebulaSheep>> parent, EntityModelSet models) {
            super(parent);
            model = new SheepFurModel<>(models.bakeLayer(ModelLayers.SHEEP_FUR));
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, NebulaSheep sheep, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (sheep.isSheared() || sheep.isInvisible()) {
                return;
            }
            getParentModel().copyPropertiesTo(model);
            model.prepareMobModel(sheep, limbSwing, limbSwingAmount, partialTick);
            model.setupAnim(sheep, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            VertexConsumer consumer = buffer.getBuffer(RenderType.eyes(GLOW));
            model.renderToBuffer(pose, consumer, 15728640, OverlayTexture.NO_OVERLAY);
        }
    }
}

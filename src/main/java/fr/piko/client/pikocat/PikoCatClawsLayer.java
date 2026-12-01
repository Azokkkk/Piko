package fr.piko.client.pikocat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.pikocat.PikoCat;
import fr.piko.tool.ToolTier;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/** Griffes : une texture grise teintee a la couleur du palier (stellarite ... astralium). */
public class PikoCatClawsLayer extends RenderLayer<PikoCat, PikoCatModel> {
    static final ResourceLocation CLAWS = Piko.id("textures/entity/pikocat_claws.png");

    public PikoCatClawsLayer(RenderLayerParent<PikoCat, PikoCatModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, PikoCat cat, float limbSwing, float limbSwingAmount,
            float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        int level = cat.upgrades().claws();
        if (level == 0 || cat.isInvisible()) {
            return;
        }
        int color = ToolTier.values()[level - 1].color();
        getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(CLAWS)), light,
                LivingEntityRenderer.getOverlayCoords(cat, 0f), color);
    }
}

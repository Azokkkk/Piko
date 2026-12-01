package fr.piko.client.pikocat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.pikocat.PikoCat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Lueur : yeux, etoile du front et etoiles du pelage brillent dans le noir ; sans les yeux quand ils sont fermes. */
public class PikoCatGlowLayer extends RenderLayer<PikoCat, PikoCatModel> {
    private static final ResourceLocation GLOW = Piko.id("textures/entity/pikocat_glow.png");
    private static final ResourceLocation GLOW_SLEEPING = Piko.id("textures/entity/pikocat_glow_sleeping.png");

    /** La lueur, sans les yeux s'ils sont fermes (aussi pour le chat sur l'epaule). */
    static ResourceLocation texture(boolean eyesClosed) {
        return eyesClosed ? GLOW_SLEEPING : GLOW;
    }

    public PikoCatGlowLayer(RenderLayerParent<PikoCat, PikoCatModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, PikoCat cat, float limbSwing, float limbSwingAmount,
            float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (cat.isInvisible()) {
            return;
        }
        ResourceLocation glow = texture(PikoCatRenderer.eyesClosed(cat));
        getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(glow)), 0xF00000, OverlayTexture.NO_OVERLAY);
    }
}

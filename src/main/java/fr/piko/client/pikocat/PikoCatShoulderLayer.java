package fr.piko.client.pikocat;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.network.PikoCatShoulderPayload;
import fr.piko.tool.ToolTier;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Le PikoCat couche sur l'epaule droite du joueur, a moitie de sa taille, qui joue l'animation « epaule ». Il suit le corps et
 * s'abaisse quand le joueur s'accroupit ; en premiere personne, le corps (et donc la couche) n'est pas dessine.
 */
public class PikoCatShoulderLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    // La pose du perroquet (-0.4, -1.5 ou -1.3 accroupi), pour un modele reduit de moitie : ses pieds (1,5 bloc -> 0,75) sur l'epaule
    private static final float SHOULDER_X = -0.4f, STANDING_Y = -0.75f, CROUCHING_Y = -0.55f, SCALE = 0.5f;
    private final PikoCatModel model;

    public PikoCatShoulderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, EntityModelSet models) {
        super(parent);
        model = new PikoCatModel(models.bakeLayer(PikoCatModel.LAYER));
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
            float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        PikoCatShoulderPayload cat = ClientShoulderCats.get(player.getId());
        if (cat == null || player.isInvisible()) {
            return;
        }
        pose.pushPose();
        pose.translate(SHOULDER_X, player.isCrouching() ? CROUCHING_Y : STANDING_Y, 0);
        pose.scale(SCALE, SCALE, SCALE);
        model.setupShoulder(ageInTicks, cat.upgrades(), cat.sleeping());
        boolean closed = cat.sleeping() || PikoCatRenderer.blinking(player.getId(), ageInTicks);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(PikoCatRenderer.texture(cat.color(), closed))), light, OverlayTexture.NO_OVERLAY);
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(PikoCatGlowLayer.texture(closed))), 0xF00000, OverlayTexture.NO_OVERLAY);
        int claws = cat.upgrades().claws();
        if (claws > 0) {
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(PikoCatClawsLayer.CLAWS)), light, OverlayTexture.NO_OVERLAY,
                    ToolTier.values()[claws - 1].color());
        }
        pose.popPose();
    }
}

package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.boss.archon.Archon;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;

/**
 * L'Archonte : toujours lumineuse, son halo, ses yeux et ses broderies brillent par-dessus. De pierre au debut de son eveil (la
 * statue) et a sa mort (elle y retourne) : alors seul son halo brille, et il s'eteint pendant qu'elle meurt. Elle ne bascule pas
 * sur le cote en mourant.
 */
public class ArchonRenderer extends MobRenderer<Archon, ArchonModel> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/archon/archon.png");
    private static final ResourceLocation STONE = Piko.id("textures/entity/archon/archon_stone.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/archon/archon_glow.png");
    /** La pierre de la statue tient les 1,2 premieres secondes de l'eveil, quand le halo s'allume. */
    private static final long STONE_MS = 1200;
    /** Ticks de deathTime avant qu'elle disparaisse. */
    private static final float DEATH_TICKS = 20;

    public ArchonRenderer(EntityRendererProvider.Context context) {
        super(context, new ArchonModel(context.bakeLayer(ArchonModel.LAYER)), 0.8f);
        addLayer(new Glow(this));
    }

    /** De pierre : au debut de l'eveil, ou mourante. Apres le setupAnim du modele, qui avance l'eveil. */
    static boolean isStone(Archon archon) {
        return archon.deathTime > 0 || archon.awakenAnimation.isStarted() && archon.awakenAnimation.getAccumulatedTime() < STONE_MS;
    }

    @Override
    public ResourceLocation getTextureLocation(Archon archon) {
        return isStone(archon) ? STONE : TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(Archon archon, BlockPos pos) {
        return 15;
    }

    @Override
    protected float getFlipDegrees(Archon archon) {
        return 0;
    }

    /** La lueur : halo, yeux et broderies ; le halo seul quand elle est de pierre. */
    private static final class Glow extends RenderLayer<Archon, ArchonModel> {
        Glow(RenderLayerParent<Archon, ArchonModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Archon archon, float limbSwing, float limbSwingAmount,
                float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (archon.isInvisible()) {
                return;
            }
            // lueur additive : l'assombrir l'eteint
            int color = -1;
            if (archon.deathTime > 0) {
                int level = (int) (255 * Math.max(0, 1 - (archon.deathTime + partialTick) / DEATH_TICKS));
                color = FastColor.ARGB32.color(255, level, level, level);
            }
            VertexConsumer buffer = buffers.getBuffer(RenderType.eyes(GLOW));
            if (isStone(archon)) {
                getParentModel().renderHalo(pose, buffer, 0xF00000, color);
            } else {
                getParentModel().renderToBuffer(pose, buffer, 0xF00000, OverlayTexture.NO_OVERLAY, color);
            }
        }
    }
}

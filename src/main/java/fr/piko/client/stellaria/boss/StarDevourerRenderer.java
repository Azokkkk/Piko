package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.stellaria.boss.devourer.StarDevourer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Le Devoreur d'etoiles, la gueule d'ombre : son modele deux fois plus grand, toujours pleinement eclaire, sans ombre au sol (il flotte
 * au-dessus du vide). Sa lueur (les dents d'etoiles, les yeux, le disque d'accretion, la lumiere des souvenirs) passe par-dessus, a moitie
 * quand il est epuise. Il ne bascule pas en mourant : il s'effondre (l'animation de mort). Pendant la charge de la supernova (le souvenir
 * de l'etoile mourante), il blanchit en 100 ticks, comme un creeper qui va exploser.
 */
public class StarDevourerRenderer extends MobRenderer<StarDevourer, StarDevourerModel> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/star_devourer/star_devourer.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/star_devourer/star_devourer_glow.png");
    /** Ses tentacules, ses queues et son disque depassent de sa boite de 6 x 6 blocs d'au plus 2,6 blocs. */
    private static final double REACH = 2.6;
    /** Sa montee du vide part de 12 blocs plus bas. */
    private static final double RISE = 12.5;
    /** Epuise, sa lueur baisse de moitie. */
    private static final float EXHAUSTED_GLOW = 0.5f;

    public StarDevourerRenderer(EntityRendererProvider.Context context) {
        super(context, new StarDevourerModel(context.bakeLayer(StarDevourerModel.LAYER)), 0);
        addLayer(new Glow(this));
    }

    @Override
    public ResourceLocation getTextureLocation(StarDevourer devourer) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(StarDevourer devourer, BlockPos pos) {
        return 15;
    }

    /** Il ne bascule pas sur le cote en mourant : il s'effondre. */
    @Override
    protected float getFlipDegrees(StarDevourer devourer) {
        return 0;
    }

    @Override
    protected void scale(StarDevourer devourer, PoseStack pose, float partialTick) {
        pose.scale(StarDevourerGeometry.DEVOURER_SCALE, StarDevourerGeometry.DEVOURER_SCALE, StarDevourerGeometry.DEVOURER_SCALE);
    }

    /**
     * Le voile du Devoreur (OverlayTexture), que son modele applique a la place de celui du rendu de vanilla : aucun mourant ; pendant la
     * charge de la supernova (white de 0 a 1), le blanc, meme s'il vient d'etre touche ; sinon le rouge des coups quand il est touche. Le
     * rendu de vanilla prendrait les lignes rouges des qu'il est touche, les memes pour tout u : le blanc disparaitrait 10 ticks a chaque
     * coup, et les joueurs le frappent pendant toute la charge, quand l'avertissement compte le plus. Des que la charge a commence, le blanc
     * prend au moins son premier cran : OverlayTexture.u arrondit a 0 tout ce qui est sous 1/15 (les 7 premiers ticks), et le voile ne
     * montrerait alors ni le blanc ni le rouge.
     */
    static int overlay(float white, boolean hurt, boolean dying) {
        if (dying) {
            return OverlayTexture.NO_OVERLAY;
        }
        int u = white > 0 ? Math.max(1, OverlayTexture.u(white)) : 0;
        return OverlayTexture.pack(u, OverlayTexture.v(hurt && white <= 0));
    }

    /** Ses tentacules et son disque depassent de sa boite, et il monte du vide a l'eveil : dessine aussi quand sa boite elargie est a l'ecran. */
    @Override
    public boolean shouldRender(StarDevourer devourer, Frustum frustum, double camX, double camY, double camZ) {
        return super.shouldRender(devourer, frustum, camX, camY, camZ) || devourer.shouldRender(camX, camY, camZ)
                && frustum.isVisible(devourer.getBoundingBox().inflate(REACH).expandTowards(0, -RISE, 0));
    }

    /** La lueur, a moitie quand il est epuise. */
    private static final class Glow extends RenderLayer<StarDevourer, StarDevourerModel> {
        Glow(RenderLayerParent<StarDevourer, StarDevourerModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, StarDevourer devourer, float limbSwing, float limbSwingAmount,
                float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (devourer.isInvisible()) {
                return;
            }
            float level = devourer.looksExhausted() ? EXHAUSTED_GLOW : 1;
            getParentModel().renderGlow(pose, buffers.getBuffer(RenderType.eyes(GLOW)), DyingStarModel.gray(level));
        }
    }
}

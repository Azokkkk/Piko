package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.stellaria.boss.star.DyingStar;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * L'Etoile mourante : son modele deux fois plus grand (une sphere de 4,25 blocs), toujours pleinement eclaire. Ses taches bougent :
 * quatre textures, une toutes les 5 ticks (tickCount / 5 % 4), et leurs quatre lueurs. La lueur passe par-dessus toute l'Etoile,
 * anneaux compris ; elle baisse de moitie quand l'Etoile est epuisee et tremble en supernova. Une seconde passe additive, blanche,
 * la chauffe a blanc pendant la charge (de plus en plus), a l'eclat (un eclair) et a sa mort (elle s'effondre en naine blanche, puis
 * s'eteint). Elle ne se tourne pas vers ou elle va, et ne bascule pas en mourant.
 */
public class DyingStarRenderer extends MobRenderer<DyingStar, DyingStarModel> {
    private static final ResourceLocation[] TEXTURES = frames("dying_star_");
    private static final ResourceLocation[] GLOWS = frames("dying_star_glow_");
    private static final ResourceLocation WHITE = Piko.id("textures/entity/dying_star/dying_star_white.png");
    /** Ses anneaux depassent de sa boite : elle reste dessinee tant que sa boite elargie de 1,75 bloc est a l'ecran. */
    private static final double RING_REACH = 1.75;
    /** Epuisee, sa lueur baisse de moitie ; en supernova, elle tremble de 12 % (0,7 radian par tick). */
    private static final float EXHAUSTED_GLOW = 0.5f, FLICKER = 0.12f, FLICKER_SPEED = 0.7f;
    /** La charge la blanchit jusqu'a 75 %. */
    private static final float CHARGE_WHITE = 0.75f;
    /** Mort (20 ticks de deathTime) : elle blanchit en 6 ticks ; elle s'eteint du tick 12 au tick 20. */
    private static final float DEATH_WHITE_TICKS = 6, DEATH_FADE_FROM = 12, DEATH_FADE_TICKS = 8;

    public DyingStarRenderer(EntityRendererProvider.Context context) {
        super(context, new DyingStarModel(context.bakeLayer(DyingStarModel.LAYER)), 0);
        addLayer(new Glow(this));
    }

    private static ResourceLocation[] frames(String prefix) {
        ResourceLocation[] frames = new ResourceLocation[DyingStarGeometry.SPOT_FRAMES];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = Piko.id("textures/entity/dying_star/" + prefix + i + ".png");
        }
        return frames;
    }

    /** L'image des taches du moment : une toutes les {@link DyingStarGeometry#SPOT_FRAME_TICKS} ticks. */
    static int frame(DyingStar star) {
        return star.tickCount / DyingStarGeometry.SPOT_FRAME_TICKS % DyingStarGeometry.SPOT_FRAMES;
    }

    /** Mort : de 1 (allumee) a 0 (eteinte, a la fin de deathTime) ; toujours 1 de son vivant. */
    static float deathFade(DyingStar star, float partialTick) {
        if (star.deathTime <= 0) {
            return 1;
        }
        return 1 - Mth.clamp((star.deathTime - 1 + partialTick - DEATH_FADE_FROM) / DEATH_FADE_TICKS, 0, 1);
    }

    @Override
    public ResourceLocation getTextureLocation(DyingStar star) {
        return TEXTURES[frame(star)];
    }

    @Override
    protected int getBlockLightLevel(DyingStar star, BlockPos pos) {
        return 15;
    }

    /** Elle ne bascule pas sur le cote en mourant : elle s'effondre. */
    @Override
    protected float getFlipDegrees(DyingStar star) {
        return 0;
    }

    /** Elle ne se tourne pas vers ou elle va : sa sphere tourne sur elle-meme dans le modele, ses anneaux gardent leur inclinaison. */
    @Override
    protected void setupRotations(DyingStar star, PoseStack pose, float bob, float yBodyRot, float partialTick, float scale) {}

    @Override
    protected void scale(DyingStar star, PoseStack pose, float partialTick) {
        pose.scale(DyingStarGeometry.STAR_SCALE, DyingStarGeometry.STAR_SCALE, DyingStarGeometry.STAR_SCALE);
    }

    /** Ses anneaux depassent de sa boite : dessinee aussi quand seule sa boite elargie est a l'ecran. */
    @Override
    public boolean shouldRender(DyingStar star, Frustum frustum, double camX, double camY, double camZ) {
        return super.shouldRender(star, frustum, camX, camY, camZ)
                || star.shouldRender(camX, camY, camZ) && frustum.isVisible(star.getBoundingBox().inflate(RING_REACH));
    }

    /** La lueur (les taches du moment), puis le blanc de la charge, de l'eclat ou de la mort. */
    private static final class Glow extends RenderLayer<DyingStar, DyingStarModel> {
        Glow(RenderLayerParent<DyingStar, DyingStarModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, DyingStar star, float limbSwing, float limbSwingAmount,
                float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (star.isInvisible()) {
                return;
            }
            float fade = deathFade(star, partialTick);
            float lit = (1 - EXHAUSTED_GLOW * star.exhaustion(partialTick)) * fade;
            if (star.phase() == DyingStar.Phase.SUPERNOVA && star.deathTime <= 0) {
                lit *= 1 - FLICKER * (0.5f + 0.5f * Mth.sin(ageInTicks * FLICKER_SPEED));
            }
            getParentModel().renderGlow(pose, buffers.getBuffer(RenderType.eyes(GLOWS[frame(star)])), DyingStarModel.gray(lit));
            float white = Math.max(CHARGE_WHITE * star.chargeProgress(partialTick), star.blastFlash(partialTick));
            if (star.deathTime > 0) {
                white = Math.max(white, Mth.clamp((star.deathTime - 1 + partialTick) / DEATH_WHITE_TICKS, 0, 1));
            }
            white *= fade;
            if (white > 0) {
                getParentModel().renderGlow(pose, buffers.getBuffer(RenderType.eyes(WHITE)), DyingStarModel.gray(white));
            }
        }
    }
}

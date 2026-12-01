package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.stellaria.boss.chronarch.Chronarch;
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
 * Le Chronarque, l'araignee horlogere : son modele une fois et demie plus grand (un boitier de 2,6 blocs, 4,5 blocs d'envergure, 2,6 de
 * haut jusqu'a sa queue), toujours pleinement eclaire. Sa lueur (les quatre yeux de rubis, le coeur ambre sous les rouages, les marques
 * des heures du cadran, le soleil du balancier au bout de sa queue) passe par-dessus ; pendant la canalisation, elle dessine aussi la bulle
 * du rembobinage. Elle s'allume a la fin de sa chute d'eveil, baisse et vacille quand il est deregle, palpite en derniere phase, et
 * s'eteint pendant sa mort. Il ne bascule pas en mourant : il se defait (l'animation de mort).
 */
public class ChronarchRenderer extends MobRenderer<Chronarch, ChronarchModel> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/chronarch/chronarch.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/chronarch/chronarch_glow.png");
    /** Son ombre : 1,6 bloc, sous le boitier et le haut des pattes. */
    private static final float SHADOW = 1.6f;
    /**
     * Ses pattes, ses aiguilles, sa queue (dressee ou qui frappe a 3,5 blocs) et la bulle depassent de sa boite de 2,6 x 2,2 blocs d'au
     * plus 2,9 blocs (le haut de la bulle, posee au sol, a 5,1 blocs) ; sa chute d'eveil part de 6 blocs plus haut.
     */
    private static final double REACH = 2.9, DESCENT = 6.5;
    /** Eveil : la lueur reste au quart pendant la descente, puis s'allume de 1 200 a 1 700 ms. */
    private static final float AWAKEN_GLOW = 0.25f, AWAKEN_LIGHT_FROM = 1200, AWAKEN_LIGHT_MS = 500;
    /** Deregle, sa lueur baisse a 45 % et vacille ; en derniere phase, elle palpite de 15 %. */
    private static final float DERAILED_GLOW = 0.45f, FLICKER = 0.25f, PULSE = 0.15f, PULSE_SPEED = 0.35f;
    /** Mort (20 ticks de deathTime) : la lueur s'eteint en 12 ticks. */
    private static final float DEATH_FADE_TICKS = 12;

    public ChronarchRenderer(EntityRendererProvider.Context context) {
        super(context, new ChronarchModel(context.bakeLayer(ChronarchModel.LAYER)), SHADOW);
        addLayer(new Glow(this));
    }

    @Override
    public ResourceLocation getTextureLocation(Chronarch chronarch) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(Chronarch chronarch, BlockPos pos) {
        return 15;
    }

    /** Il ne bascule pas sur le cote en mourant : il se defait. */
    @Override
    protected float getFlipDegrees(Chronarch chronarch) {
        return 0;
    }

    @Override
    protected void scale(Chronarch chronarch, PoseStack pose, float partialTick) {
        pose.scale(ChronarchGeometry.CHRONARCH_SCALE, ChronarchGeometry.CHRONARCH_SCALE, ChronarchGeometry.CHRONARCH_SCALE);
    }

    /**
     * Ses pattes, sa queue et la bulle depassent de sa boite, et il tombe de haut a l'eveil : dessine aussi quand sa boite elargie est a
     * l'ecran.
     */
    @Override
    public boolean shouldRender(Chronarch chronarch, Frustum frustum, double camX, double camY, double camZ) {
        return super.shouldRender(chronarch, frustum, camX, camY, camZ) || chronarch.shouldRender(camX, camY, camZ)
                && frustum.isVisible(chronarch.getBoundingBox().inflate(REACH).expandTowards(0, DESCENT, 0));
    }

    /** La part de sa lueur du moment, de 0 a 1. */
    static float glowLevel(Chronarch chronarch, float partialTick, float ageInTicks) {
        if (chronarch.deathTime > 0) {
            return 1 - Mth.clamp((chronarch.deathTime - 1 + partialTick) / DEATH_FADE_TICKS, 0, 1);
        }
        float level = 1;
        if (chronarch.awakenAnimation.isStarted()) {
            float millis = chronarch.awakenAnimation.getAccumulatedTime();
            level = Mth.lerp(Mth.clamp((millis - AWAKEN_LIGHT_FROM) / AWAKEN_LIGHT_MS, 0, 1), AWAKEN_GLOW, 1);
        } else if (chronarch.derailAnimation.isStarted()) {
            // deregle : une lueur basse qui vacille par a-coups
            level = DERAILED_GLOW * (1 - FLICKER * (chronarch.tickCount % 7 < 2 ? 1 : 0));
        } else if (chronarch.phase() == Chronarch.Phase.LAST) {
            level = 1 - PULSE * (0.5f + 0.5f * Mth.sin(ageInTicks * PULSE_SPEED));
        }
        return level;
    }

    /** La lueur, et la bulle du rembobinage pendant la canalisation. */
    private static final class Glow extends RenderLayer<Chronarch, ChronarchModel> {
        Glow(RenderLayerParent<Chronarch, ChronarchModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, Chronarch chronarch, float limbSwing, float limbSwingAmount,
                float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (chronarch.isInvisible()) {
                return;
            }
            float level = glowLevel(chronarch, partialTick, ageInTicks);
            if (level > 0) {
                getParentModel().renderGlow(pose, buffers.getBuffer(RenderType.eyes(GLOW)), DyingStarModel.gray(level),
                        chronarch.isChanneling() && chronarch.deathTime <= 0);
            }
        }
    }
}

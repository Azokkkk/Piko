package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.piko.Piko;
import fr.piko.stellaria.boss.leviathan.LeviathanBody;
import fr.piko.stellaria.boss.leviathan.LeviathanPart;
import fr.piko.stellaria.boss.leviathan.VoidLeviathan;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Le Leviathan du neant. La tete est le modele de l'entite ; derriere elle, chaque anneau puis la queue est dessine a la place
 * interpolee de sa partie, au milieu de sa boite, tourne vers le segment qui le precede : l'ondulation ne vient que du chemin.
 * Un anneau prend le gabarit de sa partie en largeur et en hauteur, pas en longueur : ils restent jointifs. Toujours lumineux ; la
 * lueur (les yeux, la ligne du dos, les etoiles des nageoires) passe par-dessus, ses yeux flambent a l'annonce d'une plongee et, en
 * seconde phase, une vague de lumiere court le long de son dos. A sa mort, les segments s'eteignent un a un de la queue a la tete,
 * puis le corps se brise en etoiles noires (les particules sont dans {@link VoidLeviathan}) et n'est plus dessine.
 */
public class LeviathanRenderer extends MobRenderer<VoidLeviathan, LeviathanModel> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/leviathan/leviathan.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/leviathan/leviathan_glow.png");
    /** Le centre de la tete est a un bloc au-dessus de la position de l'entite (le milieu de sa boite de 2 x 2). */
    private static final double HEAD_CENTER = 1.0;
    /** Une partie plus proche que cela de la precedente n'est pas encore posee (le client vient de voir le Leviathan). */
    private static final double UNPLACED = 0.5;
    /** Chaque anneau nage avec ce retard sur le precedent : la vague des nageoires court vers la queue. */
    private static final long SWIM_LAG_MS = 90;
    /** Seconde phase : la vague de lumiere avance de 0,25 radian par tick, decalee de 0,6 radian d'un anneau au suivant. */
    private static final float PULSE_SPEED = 0.25f, PULSE_STEP = 0.6f, PULSE_GLOW = 0.8f;

    private final LeviathanModel.Segment ring;
    private final LeviathanModel.Segment tail;

    public LeviathanRenderer(EntityRendererProvider.Context context) {
        super(context, new LeviathanModel(context.bakeLayer(LeviathanModel.HEAD)), 0);
        ring = new LeviathanModel.Segment(context.bakeLayer(LeviathanModel.RING));
        tail = new LeviathanModel.Segment(context.bakeLayer(LeviathanModel.TAIL));
        addLayer(new Glow(this));
    }

    @Override
    public ResourceLocation getTextureLocation(VoidLeviathan leviathan) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(VoidLeviathan leviathan, BlockPos pos) {
        return 15;
    }

    /** Il ne bascule pas sur le cote en mourant : il s'eteint. */
    @Override
    protected float getFlipDegrees(VoidLeviathan leviathan) {
        return 0;
    }

    @Override
    public void render(VoidLeviathan leviathan, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        if (leviathan.deathTime >= VoidLeviathan.SHATTER_TICK) {
            // brise en etoiles noires : il n'en reste rien a dessiner
            return;
        }
        super.render(leviathan, yaw, partialTick, pose, buffers, light);
        if (!leviathan.isInvisible()) {
            renderBody(leviathan, partialTick, pose, buffers, light);
        }
    }

    /** Les anneaux et la queue : d'abord tous les segments, puis toute leur lueur (un seul changement de texture). */
    private void renderBody(VoidLeviathan leviathan, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        int overlay = leviathan.deathTime > 0 ? OverlayTexture.NO_OVERLAY
                : LivingEntityRenderer.getOverlayCoords(leviathan, getWhiteOverlayProgress(leviathan, partialTick));
        VertexConsumer base = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        forEachSegment(leviathan, partialTick, pose, (i, model) -> model.renderToBuffer(pose, base, light, overlay,
                LeviathanModel.bodyColor(LeviathanModel.fade(leviathan, i + 1, partialTick))));
        VertexConsumer glow = buffers.getBuffer(RenderType.eyes(GLOW));
        boolean deep = leviathan.phase() == VoidLeviathan.Phase.DEEP;
        float age = leviathan.tickCount + partialTick;
        forEachSegment(leviathan, partialTick, pose, (i, model) -> {
            float lit = 1 - LeviathanModel.fade(leviathan, i + 1, partialTick);
            model.renderToBuffer(pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, LeviathanModel.gray(lit));
            if (deep) {
                // la lueur est additive : une seconde passe, plus ou moins forte, fait la vague
                float wave = 0.5f + 0.5f * Mth.sin(age * PULSE_SPEED - i * PULSE_STEP);
                model.renderToBuffer(pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        LeviathanModel.gray(lit * wave * PULSE_GLOW));
            }
        });
    }

    /** Un segment pose : son rang (0 a {@code RINGS - 1} les anneaux, {@code RINGS} la queue) et son modele, pret a dessiner. */
    @FunctionalInterface
    private interface SegmentDraw {
        void draw(int index, LeviathanModel.Segment model);
    }

    /**
     * Pose chaque anneau puis la queue dans {@code pose} (dont l'origine est la position interpolee de la tete) et le dessine. Le
     * centre d'un segment est le milieu de la boite de sa partie ; il regarde le centre du segment precedent (la tete pour le
     * premier anneau). Une partie pas encore posee (sur la precedente) est dessinee droit derriere le segment precedent, tournee
     * comme lui : jamais d'angle calcule sur un ecart nul.
     */
    private void forEachSegment(VoidLeviathan leviathan, float partialTick, PoseStack pose, SegmentDraw draw) {
        PartEntity<?>[] parts = leviathan.getParts();
        Vec3 head = new Vec3(Mth.lerp(partialTick, leviathan.xOld, leviathan.getX()),
                Mth.lerp(partialTick, leviathan.yOld, leviathan.getY()), Mth.lerp(partialTick, leviathan.zOld, leviathan.getZ()));
        Vec3 previousSpot = head;
        Vec3 previous = head.add(0, HEAD_CENTER, 0);
        float yaw = Mth.rotLerp(partialTick, leviathan.yHeadRotO, leviathan.yHeadRot);
        float pitch = leviathan.getViewXRot(partialTick);
        boolean swimming = leviathan.swimAnimation.isStarted();
        long swimMillis = leviathan.swimAnimation.getAccumulatedTime();
        for (int i = 0; i < parts.length; i++) {
            PartEntity<?> part = parts[i];
            float scale = LeviathanBody.scale(i);
            Vec3 spot = new Vec3(Mth.lerp(partialTick, part.xOld, part.getX()), Mth.lerp(partialTick, part.yOld, part.getY()),
                    Mth.lerp(partialTick, part.zOld, part.getZ()));
            Vec3 center;
            if (spot.distanceToSqr(previousSpot) < UNPLACED * UNPLACED) {
                center = previous.subtract(Vec3.directionFromRotation(pitch, yaw).scale(LeviathanBody.SPACING));
            } else {
                center = spot.add(0, LeviathanPart.BASE_SIZE * scale / 2, 0);
                Vec3 ahead = previous.subtract(center);
                yaw = (float) (Mth.atan2(-ahead.x, ahead.z) * Mth.RAD_TO_DEG);
                pitch = (float) (Mth.atan2(-ahead.y, ahead.horizontalDistance()) * Mth.RAD_TO_DEG);
            }
            boolean isRing = i < LeviathanBody.RINGS;
            pose.pushPose();
            pose.translate(center.x - head.x, center.y - head.y, center.z - head.z);
            // comme LivingEntityRenderer pour la tete : le lacet, le modele retourne (y vers le bas), puis le tangage (nez vers le bas)
            pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
            pose.scale(-1, -1, 1);
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            if (isRing) {
                pose.scale(scale, scale, 1);
            }
            LeviathanModel.Segment model = isRing ? ring : tail;
            model.pose(swimming, swimMillis + (LeviathanBody.RINGS - i) * SWIM_LAG_MS, isRing && hasWings(i));
            draw.draw(i, model);
            pose.popPose();
            previousSpot = spot;
            previous = center;
        }
    }

    private static boolean hasWings(int ring) {
        for (int wing : LeviathanGeometry.WING_RINGS) {
            if (wing == ring) {
                return true;
            }
        }
        return false;
    }

    /** La lueur de la tete : ses yeux et la ligne de son dos ; ses yeux une seconde fois quand ils flambent. */
    private static final class Glow extends RenderLayer<VoidLeviathan, LeviathanModel> {
        Glow(RenderLayerParent<VoidLeviathan, LeviathanModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, VoidLeviathan leviathan, float limbSwing,
                float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (leviathan.isInvisible()) {
                return;
            }
            float lit = 1 - LeviathanModel.fade(leviathan, 0, partialTick);
            VertexConsumer buffer = buffers.getBuffer(RenderType.eyes(GLOW));
            getParentModel().renderGlow(pose, buffer, LeviathanModel.gray(lit));
            float flare = leviathan.eyeFlare(partialTick) * lit;
            if (flare > 0) {
                getParentModel().renderEyes(pose, buffer, LeviathanModel.gray(flare));
            }
        }
    }
}

package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.piko.Piko;
import fr.piko.stellaria.boss.leviathan.AbyssCrystal;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;

/**
 * Le cristal de l'abime : le rendu du cristal de l'End (sa couche de modele, {@link ModelLayers#END_CRYSTAL}, son va-et-vient et ses
 * trois cubes qui tournent), avec une texture violette, et son rayon vers le Leviathan, tire comme celui des cristaux du dragon
 * ({@link EnderDragonRenderer#renderCrystalBeams}).
 */
public class AbyssCrystalRenderer extends EntityRenderer<AbyssCrystal> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/abyss_crystal.png");
    private static final RenderType RENDER_TYPE = RenderType.entityCutoutNoCull(TEXTURE);
    private static final float SIN_45 = (float) Math.sin(Math.PI / 4);
    private final ModelPart cube;
    private final ModelPart glass;
    private final ModelPart base;

    public AbyssCrystalRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.5f;
        ModelPart model = context.bakeLayer(ModelLayers.END_CRYSTAL);
        glass = model.getChild("glass");
        cube = model.getChild("cube");
        base = model.getChild("base");
    }

    @Override
    public void render(AbyssCrystal crystal, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        float bob = bob(crystal, partialTicks);
        float spin = (crystal.time + partialTicks) * 3f;
        VertexConsumer consumer = buffer.getBuffer(RENDER_TYPE);
        int overlay = OverlayTexture.NO_OVERLAY;
        poseStack.pushPose();
        poseStack.scale(2f, 2f, 2f);
        poseStack.translate(0f, -0.5f, 0f);
        base.render(poseStack, consumer, packedLight, overlay);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.translate(0f, 1.5f + bob / 2f, 0f);
        poseStack.mulPose(new Quaternionf().setAngleAxis((float) (Math.PI / 3), SIN_45, 0f, SIN_45));
        glass.render(poseStack, consumer, packedLight, overlay);
        poseStack.scale(0.875f, 0.875f, 0.875f);
        poseStack.mulPose(new Quaternionf().setAngleAxis((float) (Math.PI / 3), SIN_45, 0f, SIN_45));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        glass.render(poseStack, consumer, packedLight, overlay);
        poseStack.scale(0.875f, 0.875f, 0.875f);
        poseStack.mulPose(new Quaternionf().setAngleAxis((float) (Math.PI / 3), SIN_45, 0f, SIN_45));
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        cube.render(poseStack, consumer, packedLight, overlay);
        poseStack.popPose();
        beam(crystal, bob, partialTicks, poseStack, buffer, packedLight);
        super.render(crystal, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    /**
     * Le rayon, du coeur du cristal au centre de la tete du Leviathan (le client le retrouve par le numero que le serveur lui donne ;
     * pas encore charge ici, pas de rayon). {@code renderCrystalBeams} tire de son origine, deux blocs plus haut, vers le point donne :
     * on s'y place deux blocs sous la tete, et le point est le coeur du cristal, a ce meme decalage.
     */
    private void beam(AbyssCrystal crystal, float bob, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        Entity leviathan = crystal.beamTarget() >= 0 ? crystal.level().getEntity(crystal.beamTarget()) : null;
        if (leviathan == null) {
            return;
        }
        float dx = (float) (Mth.lerp(partialTicks, leviathan.xo, leviathan.getX()) - Mth.lerp(partialTicks, crystal.xo, crystal.getX()));
        float dy = (float) (Mth.lerp(partialTicks, leviathan.yo, leviathan.getY()) + leviathan.getBbHeight() / 2 - 2
                - Mth.lerp(partialTicks, crystal.yo, crystal.getY()));
        float dz = (float) (Mth.lerp(partialTicks, leviathan.zo, leviathan.getZ()) - Mth.lerp(partialTicks, crystal.zo, crystal.getZ()));
        poseStack.pushPose();
        poseStack.translate(dx, dy, dz);
        EnderDragonRenderer.renderCrystalBeams(-dx, -dy + bob, -dz, partialTicks, crystal.time, poseStack, buffer, packedLight);
        poseStack.popPose();
    }

    /** Le va-et-vient du coeur : la formule du cristal de l'End, de -1,4 a -1,0. */
    private static float bob(AbyssCrystal crystal, float partialTicks) {
        float t = crystal.time + partialTicks;
        float wave = Mth.sin(t * 0.2f) / 2f + 0.5f;
        wave = (wave * wave + wave) * 0.4f;
        return wave - 1.4f;
    }

    /** Un cristal dont le rayon va a un Leviathan se dessine meme quand lui est hors du champ (comme celui de l'End). */
    @Override
    public boolean shouldRender(AbyssCrystal crystal, Frustum camera, double camX, double camY, double camZ) {
        return super.shouldRender(crystal, camera, camX, camY, camZ) || crystal.beamTarget() >= 0;
    }

    @Override
    public ResourceLocation getTextureLocation(AbyssCrystal crystal) {
        return TEXTURE;
    }
}

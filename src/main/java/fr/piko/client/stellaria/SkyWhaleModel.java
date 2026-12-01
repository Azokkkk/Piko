package fr.piko.client.stellaria;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.piko.Piko;
import fr.piko.stellaria.entity.SkyWhale;
import net.minecraft.client.model.EntityModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Baleine celeste en voxels : le modele 3D de la baleine en cubes (assets/piko/voxels/sky_whale.json).
 * Le corps tangue doucement, la queue bat a contretemps.
 */
public class SkyWhaleModel extends EntityModel<SkyWhale> {
    private static final ResourceLocation VOXELS = Piko.id("voxels/sky_whale.json");
    private VoxelModel voxels;
    private float bodyPitch, tailPitch;

    public SkyWhaleModel() {
        super(net.minecraft.client.renderer.RenderType::entityCutoutNoCull);
    }

    @Override
    public void setupAnim(SkyWhale entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float t = ageInTicks * 0.08f;
        bodyPitch = Mth.sin(t) * 0.04f;
        tailPitch = Mth.sin(t - 0.6f) * 0.28f;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer consumer, int light, int overlay, int color) {
        if (voxels == null) {
            voxels = VoxelModel.load(VOXELS);
        }
        VoxelModel.Part body = voxels.part("body"), tail = voxels.part("tail");
        if (body == null) {
            return;
        }
        poseStack.pushPose();
        rotateAround(poseStack, body, bodyPitch);
        VoxelModel.render(body, poseStack, consumer, light, overlay, color);
        if (tail != null) {
            rotateAround(poseStack, tail, tailPitch);
            VoxelModel.render(tail, poseStack, consumer, light, overlay, color);
        }
        poseStack.popPose();
    }

    private static void rotateAround(PoseStack poseStack, VoxelModel.Part part, float pitch) {
        poseStack.translate(part.pivotX() / 16f, part.pivotY() / 16f, part.pivotZ() / 16f);
        poseStack.mulPose(Axis.XP.rotation(pitch));
        poseStack.translate(-part.pivotX() / 16f, -part.pivotY() / 16f, -part.pivotZ() / 16f);
    }
}

package fr.piko.client.stellaria;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.entity.VoidProwler;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * Rodeur du neant (texture 64 x 32) : un felin long et bas. Corps de 6 x 5 x 12, tete de 6 x 5 x 4 avec un museau et deux oreilles pointues
 * (les coins de la texture sont transparents), quatre pattes (les arriere plus larges) et une longue queue en trois segments dont le bout se
 * releve. Les rectangles de texture sont generes par script (PROWLER_PARTS) : gardez les deux alignes.
 * Le corps est rendu translucide : {@link #bodyAlpha} multiplie l'opacite de tout ce qu'il dessine (le moteur de rendu la regle avant chaque image).
 */
public class VoidProwlerModel extends HierarchicalModel<VoidProwler> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("void_prowler"), "main");
    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart frontRight;
    private final ModelPart frontLeft;
    private final ModelPart hindRight;
    private final ModelPart hindLeft;
    private final ModelPart tail;
    private final ModelPart tailMid;
    private final ModelPart tailTip;
    /** Multiplie l'opacite de tout ce que dessine le modele : 1 de pres, 0,12 de loin ; reglee par le moteur de rendu. */
    public float bodyAlpha = 1;

    public VoidProwlerModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.frontRight = root.getChild("front_right");
        this.frontLeft = root.getChild("front_left");
        this.hindRight = root.getChild("hind_right");
        this.hindLeft = root.getChild("hind_left");
        this.tail = root.getChild("tail");
        this.tailMid = tail.getChild("tail_mid");
        this.tailTip = tailMid.getChild("tail_tip");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -2.5f, -6, 6, 5, 12), PartPose.offset(0, 14, 0));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(36, 0).addBox(-3, -2.5f, -4, 6, 5, 4), PartPose.offset(0, 12.5f, -5.5f));
        head.addOrReplaceChild("snout", CubeListBuilder.create().texOffs(36, 9).addBox(-1.5f, 0.5f, -2, 3, 2, 2), PartPose.offset(0, 0, -4));
        head.addOrReplaceChild("ear_right", CubeListBuilder.create().texOffs(56, 0).addBox(-1.5f, -3, -0.5f, 3, 3, 1), PartPose.offsetAndRotation(-2, -2.5f, -1.5f, 0, 0, -0.35f));
        head.addOrReplaceChild("ear_left", CubeListBuilder.create().texOffs(56, 0).mirror().addBox(-1.5f, -3, -0.5f, 3, 3, 1), PartPose.offsetAndRotation(2, -2.5f, -1.5f, 0, 0, 0.35f));
        root.addOrReplaceChild("front_right", CubeListBuilder.create().texOffs(0, 18).addBox(-1, 0, -1, 2, 8, 2), PartPose.offset(-2, 16, -4));
        root.addOrReplaceChild("front_left", CubeListBuilder.create().texOffs(0, 18).mirror().addBox(-1, 0, -1, 2, 8, 2), PartPose.offset(2, 16, -4));
        root.addOrReplaceChild("hind_right", CubeListBuilder.create().texOffs(8, 18).addBox(-1.5f, 0, -1.5f, 3, 8, 3), PartPose.offset(-2, 16, 4));
        root.addOrReplaceChild("hind_left", CubeListBuilder.create().texOffs(8, 18).mirror().addBox(-1.5f, 0, -1.5f, 3, 8, 3), PartPose.offset(2, 16, 4));
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(20, 18).addBox(-1, -1, 0, 2, 2, 6), PartPose.offsetAndRotation(0, 12.5f, 5.5f, -0.35f, 0, 0));
        PartDefinition tailMid = tail.addOrReplaceChild("tail_mid", CubeListBuilder.create().texOffs(36, 18).addBox(-1, -1, 0, 2, 2, 6), PartPose.offsetAndRotation(0, 0, 6, 0.45f, 0, 0));
        tailMid.addOrReplaceChild("tail_tip", CubeListBuilder.create().texOffs(20, 26).addBox(-1, -1, 0, 2, 2, 4), PartPose.offsetAndRotation(0, 0, 6, 0.7f, 0, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(VoidProwler entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        // Allure diagonale ; en plein bond (en l'air et en mouvement vertical), les pattes de devant tendues en avant et celles de derriere en arriere
        if (entity.onGround() || Math.abs(entity.getDeltaMovement().y) < 0.03) {
            float swing = limbSwing * 0.6662f;
            float amount = Math.min(1, limbSwingAmount) * 1.1f;
            frontRight.xRot = Mth.cos(swing) * amount;
            frontLeft.xRot = Mth.cos(swing + Mth.PI) * amount;
            hindRight.xRot = Mth.cos(swing + Mth.PI) * amount;
            hindLeft.xRot = Mth.cos(swing) * amount;
        } else {
            frontRight.xRot = frontLeft.xRot = -0.9f;
            hindRight.xRot = hindLeft.xRot = 0.9f;
        }
        // La queue ondule lentement, un peu plus quand il court
        float sway = 0.18f + 0.25f * Math.min(1, limbSwingAmount);
        tail.yRot = Mth.sin(ageInTicks * 0.08f) * sway;
        tailMid.yRot = Mth.sin(ageInTicks * 0.08f - 0.8f) * sway * 1.2f;
        tailTip.yRot = Mth.sin(ageInTicks * 0.08f - 1.6f) * sway * 1.4f;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer consumer, int light, int overlay, int color) {
        int alpha = Math.round(FastColor.ARGB32.alpha(color) * bodyAlpha);
        super.renderToBuffer(pose, consumer, light, overlay, FastColor.ARGB32.color(alpha, FastColor.ARGB32.red(color), FastColor.ARGB32.green(color),
                FastColor.ARGB32.blue(color)));
    }
}

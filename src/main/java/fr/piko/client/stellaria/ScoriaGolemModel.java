package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.ScoriaGolem;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Golem de scorie (texture 128 x 64) : une masse voutee de blocs de scorie empiles. Le buste de 14 x 18 x 10 penche de 0,5 rad vers l'avant, la
 * tete de 7 x 6 x 7 est enfoncee entre deux epaules de 9 x 9 x 9 sous une bosse de 12 x 6 x 8, deux eclats de scorie se dressent sur le dos, et de longs bras (6 x 16 x 6, puis un
 * poing de 8 x 11 x 8) pendent presque jusqu'au sol, a 24. Le coeur (6 x 6 x 2) luit au milieu de la poitrine. Les rectangles de texture sont generes par
 * script (GOLEM_PARTS) : gardez les deux alignes.
 */
public class ScoriaGolemModel extends HierarchicalModel<ScoriaGolem> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("scoria_golem"), "main");
    /** L'inclinaison du buste vers l'avant, au repos. */
    private static final float LEAN = 0.5f;
    private static final float HEAD_TILT = -0.4f;
    private static final float ARM_REST = -0.12f;
    private static final float FOREARM_REST = -0.25f;
    private final ModelPart root;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart legRight;
    private final ModelPart legLeft;
    private final ModelPart armRight;
    private final ModelPart armLeft;
    private final ModelPart forearmRight;
    private final ModelPart forearmLeft;

    public ScoriaGolemModel(ModelPart root) {
        this.root = root;
        this.torso = root.getChild("torso");
        this.head = torso.getChild("head");
        this.legRight = root.getChild("leg_right");
        this.legLeft = root.getChild("leg_left");
        this.armRight = root.getChild("arm_right");
        this.armLeft = root.getChild("arm_left");
        this.forearmRight = armRight.getChild("forearm_right");
        this.forearmLeft = armLeft.getChild("forearm_left");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("pelvis", CubeListBuilder.create().texOffs(0, 50).addBox(-6, -4, -4.5f, 12, 5, 9), PartPose.offset(0, 13, 0));
        root.addOrReplaceChild("leg_right", CubeListBuilder.create().texOffs(56, 28).addBox(-4, 0, -4, 8, 11, 8), PartPose.offset(-5, 13, 0));
        root.addOrReplaceChild("leg_left", CubeListBuilder.create().texOffs(56, 28).mirror().addBox(-4, 0, -4, 8, 11, 8), PartPose.offset(5, 13, 0));
        PartDefinition torso = root.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(0, 0).addBox(-7, -18, -5, 14, 18, 10), PartPose.offsetAndRotation(0, 11, 0, LEAN, 0, 0));
        torso.addOrReplaceChild("head", CubeListBuilder.create().texOffs(84, 0).addBox(-3.5f, -6, -3.5f, 7, 6, 7), PartPose.offsetAndRotation(0, -14, -3, HEAD_TILT, 0, 0));
        torso.addOrReplaceChild("hump", CubeListBuilder.create().texOffs(88, 28).addBox(-6, -6, -4, 12, 6, 8), PartPose.offsetAndRotation(0, -16, 3.5f, 0.2f, 0, 0));
        torso.addOrReplaceChild("shoulder_right", CubeListBuilder.create().texOffs(48, 0).addBox(-4.5f, -4.5f, -4.5f, 9, 9, 9), PartPose.offsetAndRotation(-9, -15, 0, 0, 0, 0.12f));
        torso.addOrReplaceChild("shoulder_left", CubeListBuilder.create().texOffs(48, 0).mirror().addBox(-4.5f, -4.5f, -4.5f, 9, 9, 9), PartPose.offsetAndRotation(9, -16, 0.5f, 0.15f, 0.3f, -0.1f));
        torso.addOrReplaceChild("back_a", CubeListBuilder.create().texOffs(84, 14).addBox(-2.5f, -6, -2.5f, 5, 7, 5), PartPose.offsetAndRotation(-3, -17, 4.5f, 0.5f, 0.3f, 0.4f));
        torso.addOrReplaceChild("back_b", CubeListBuilder.create().texOffs(112, 0).addBox(-2, -5, -2, 4, 6, 4), PartPose.offsetAndRotation(3.5f, -12, 5, 0.3f, -0.4f, -0.5f));
        torso.addOrReplaceChild("core", CubeListBuilder.create().texOffs(104, 14).addBox(-3, -3, -1, 6, 6, 2), PartPose.offset(0, -9, -5));
        PartDefinition armRight = root.addOrReplaceChild("arm_right", CubeListBuilder.create().texOffs(0, 28).addBox(-3, -2, -3, 6, 16, 6), PartPose.offsetAndRotation(-10.5f, -2.5f, -6.5f, ARM_REST, 0, 0.08f));
        armRight.addOrReplaceChild("forearm_right", CubeListBuilder.create().texOffs(24, 28).addBox(-4, 0, -4, 8, 11, 8), PartPose.offsetAndRotation(0, 14, 0, FOREARM_REST, 0, 0));
        PartDefinition armLeft = root.addOrReplaceChild("arm_left", CubeListBuilder.create().texOffs(0, 28).mirror().addBox(-3, -2, -3, 6, 16, 6), PartPose.offsetAndRotation(10.5f, -2.5f, -6.5f, ARM_REST, 0, -0.08f));
        armLeft.addOrReplaceChild("forearm_left", CubeListBuilder.create().texOffs(24, 28).mirror().addBox(-4, 0, -4, 8, 11, 8), PartPose.offsetAndRotation(0, 14, 0, FOREARM_REST, 0, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(ScoriaGolem entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = HEAD_TILT + headPitch * Mth.DEG_TO_RAD;
        // Allure lourde : les jambes de plein fouet, les bras a contretemps, le buste qui roule un peu
        float swing = limbSwing * 0.5f;
        float amount = Math.min(1, limbSwingAmount);
        legRight.xRot = Mth.cos(swing) * 0.9f * amount;
        legLeft.xRot = Mth.cos(swing + Mth.PI) * 0.9f * amount;
        float breath = Mth.sin(ageInTicks * 0.06f) * 0.03f;
        float raised = entity.isAggressive() ? -0.45f : 0;
        armRight.xRot = ARM_REST + raised + Mth.cos(swing + Mth.PI) * 0.45f * amount + breath;
        armLeft.xRot = ARM_REST + raised + Mth.cos(swing) * 0.45f * amount - breath;
        forearmRight.xRot = FOREARM_REST + raised * 0.5f;
        forearmLeft.xRot = FOREARM_REST + raised * 0.5f;
        torso.xRot = LEAN + breath + Mth.cos(swing * 2) * 0.04f * amount;
        torso.zRot = Mth.cos(swing) * 0.05f * amount;
        // Le coup : les deux bras montent d'un seul geste, puis s'abattent (la courbe de l'attaque va de 0 a 1)
        float attack = entity.getAttackAnim(ageInTicks - entity.tickCount);
        if (attack > 0) {
            float slam = Mth.sin(attack * Mth.PI);
            armRight.xRot -= 2.0f * slam;
            armLeft.xRot -= 2.0f * slam;
            forearmRight.xRot -= 0.4f * slam;
            forearmLeft.xRot -= 0.4f * slam;
            torso.xRot += 0.3f * slam;
        }
    }
}

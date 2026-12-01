package fr.piko.client.stellaria;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.stellaria.entity.FrostSpectre;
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
 * Spectre de givre (texture 64 x 32) : une capuche de 8 x 8 x 8 sans visage (deux yeux dans le vide) coiffee d'une pointe qui se recourbe, un buste
 * etroit, deux bras fins, trois cristaux de givre sur chaque epaule et une robe en trois pans (un devant, deux derriere) sans jambes. Les rectangles de
 * texture sont generes par script (SPECTRE_PARTS) : gardez les deux alignes.
 * Le corps est legerement translucide ({@link #BODY_ALPHA}) ; la couche lumineuse le redessine a pleine opacite.
 */
public class FrostSpectreModel extends HierarchicalModel<FrostSpectre> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("frost_spectre"), "main");
    /** L'opacite du corps : on devine le decor a travers la robe. */
    public static final float BODY_ALPHA = 0.85f;
    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart armRight;
    private final ModelPart armLeft;
    private final ModelPart robeFront;
    private final ModelPart robeBackRight;
    private final ModelPart robeBackLeft;
    /** Multiplie l'opacite de tout ce que dessine le modele : {@link #BODY_ALPHA} pour la peau, 1 pour la couche lumineuse. */
    public float alpha = BODY_ALPHA;

    public FrostSpectreModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("hood");
        this.armRight = root.getChild("arm_right");
        this.armLeft = root.getChild("arm_left");
        this.robeFront = root.getChild("robe_front");
        this.robeBackRight = root.getChild("robe_back_right");
        this.robeBackLeft = root.getChild("robe_back_left");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition hood = root.addOrReplaceChild("hood", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.offset(0, 8, 0));
        hood.addOrReplaceChild("hood_tip", CubeListBuilder.create().texOffs(32, 0).addBox(-1.5f, -4, -1.5f, 3, 4, 3), PartPose.offsetAndRotation(0, -7.5f, 2, -0.7f, 0, 0));
        root.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(0, 16).addBox(-3, 0, -2, 6, 8, 4), PartPose.offset(0, 8, 0));
        root.addOrReplaceChild("arm_right", CubeListBuilder.create().texOffs(20, 16).addBox(-1, -1, -1, 2, 11, 2), PartPose.offset(-4.5f, 9.5f, 0));
        root.addOrReplaceChild("arm_left", CubeListBuilder.create().texOffs(20, 16).mirror().addBox(-1, -1, -1, 2, 11, 2), PartPose.offset(4.5f, 9.5f, 0));
        // trois cristaux par epaule : un grand vers l'exterieur, un petit vers l'avant, un petit vers l'arriere
        root.addOrReplaceChild("crystal_right_big", CubeListBuilder.create().texOffs(44, 0).addBox(-1, -7, -1, 2, 7, 2), PartPose.offsetAndRotation(-3.5f, 8.8f, 0.5f, 0, 0, -0.55f));
        root.addOrReplaceChild("crystal_right_front", CubeListBuilder.create().texOffs(52, 0).addBox(-1, -4, -1, 2, 4, 2), PartPose.offsetAndRotation(-2.2f, 8.4f, -1.8f, 0.5f, 0, -0.15f));
        root.addOrReplaceChild("crystal_right_back", CubeListBuilder.create().texOffs(52, 0).addBox(-1, -4, -1, 2, 4, 2), PartPose.offsetAndRotation(-3, 8.8f, 2, -0.55f, 0, -0.3f));
        root.addOrReplaceChild("crystal_left_big", CubeListBuilder.create().texOffs(44, 0).mirror().addBox(-1, -7, -1, 2, 7, 2), PartPose.offsetAndRotation(3.5f, 8.8f, 0.5f, 0, 0, 0.55f));
        root.addOrReplaceChild("crystal_left_front", CubeListBuilder.create().texOffs(52, 0).mirror().addBox(-1, -4, -1, 2, 4, 2), PartPose.offsetAndRotation(2.2f, 8.4f, -1.8f, 0.5f, 0, 0.15f));
        root.addOrReplaceChild("crystal_left_back", CubeListBuilder.create().texOffs(52, 0).mirror().addBox(-1, -4, -1, 2, 4, 2), PartPose.offsetAndRotation(3, 8.8f, 2, -0.55f, 0, 0.3f));
        // la robe : trois pans pendus a la taille, qui ondulent
        root.addOrReplaceChild("robe_front", CubeListBuilder.create().texOffs(28, 16).addBox(-3, 0, -0.5f, 6, 10, 1), PartPose.offsetAndRotation(0, 16, -1.7f, -0.12f, 0, 0));
        root.addOrReplaceChild("robe_back_right", CubeListBuilder.create().texOffs(42, 16).addBox(-2.5f, 0, -0.5f, 5, 9, 1), PartPose.offsetAndRotation(-1.9f, 16, 1.5f, 0.1f, -0.55f, 0.15f));
        root.addOrReplaceChild("robe_back_left", CubeListBuilder.create().texOffs(42, 16).mirror().addBox(-2.5f, 0, -0.5f, 5, 9, 1), PartPose.offsetAndRotation(1.9f, 16, 1.5f, 0.1f, 0.55f, -0.15f));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(FrostSpectre entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        // Il flotte : un lent va-et-vient vertical de tout le corps
        root.y = Mth.sin(ageInTicks * 0.1f) * 1.2f - 1;
        // Les bras pendent un peu en avant et ballent doucement ; ils se tendent devant lui quand il vise
        float armLift = entity.isAggressive() ? -1.35f : -0.45f;
        float sway = Mth.sin(ageInTicks * 0.09f) * 0.08f;
        armRight.xRot = armLift + sway;
        armLeft.xRot = armLift - sway;
        armRight.zRot = 0.12f + Mth.cos(ageInTicks * 0.07f) * 0.05f;
        armLeft.zRot = -0.12f - Mth.cos(ageInTicks * 0.07f + 1) * 0.05f;
        // La robe ondule, chaque pan a son propre rythme, et traine derriere quand il avance
        float trail = Math.min(1, limbSwingAmount) * 0.45f;
        robeFront.xRot = -0.12f + trail + Mth.sin(ageInTicks * 0.13f) * 0.09f;
        robeFront.zRot = Mth.sin(ageInTicks * 0.1f + 1) * 0.05f;
        robeBackRight.xRot = 0.1f + trail * 1.2f + Mth.sin(ageInTicks * 0.11f + 2) * 0.1f;
        robeBackRight.zRot = 0.15f + Mth.sin(ageInTicks * 0.09f + 4) * 0.06f;
        robeBackLeft.xRot = 0.1f + trail * 1.2f + Mth.sin(ageInTicks * 0.12f + 3.3f) * 0.1f;
        robeBackLeft.zRot = -0.15f + Mth.sin(ageInTicks * 0.1f + 5.5f) * 0.06f;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer consumer, int light, int overlay, int color) {
        int a = Math.round(FastColor.ARGB32.alpha(color) * alpha);
        super.renderToBuffer(pose, consumer, light, overlay, FastColor.ARGB32.color(a, FastColor.ARGB32.red(color), FastColor.ARGB32.green(color),
                FastColor.ARGB32.blue(color)));
    }
}

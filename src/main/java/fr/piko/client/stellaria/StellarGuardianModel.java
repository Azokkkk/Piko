package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.StellarGuardian;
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
 * Gardien stellaire : un noyau de cristal avec un oeil et une couronne, un anneau qui tourne autour,
 * et quatre eclats en orbite (texture 128 x 64).
 */
public class StellarGuardianModel extends HierarchicalModel<StellarGuardian> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("stellar_guardian"), "main");
    private static final int SHARDS = 4;
    private final ModelPart root;
    private final ModelPart core;
    private final ModelPart ring;
    private final ModelPart[] shards = new ModelPart[SHARDS];

    public StellarGuardianModel(ModelPart root) {
        this.root = root;
        this.core = root.getChild("core");
        this.ring = root.getChild("ring");
        for (int i = 0; i < SHARDS; i++) {
            shards[i] = root.getChild("shard" + i);
        }
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-6, -6, -6, 12, 12, 12)
                .texOffs(48, 0).addBox(-3, -3, -7, 6, 6, 1), PartPose.offset(0, 8, 0));
        for (int i = 0; i < 4; i++) {
            float angle = i * Mth.HALF_PI + Mth.PI / 4;
            core.addOrReplaceChild("spike" + i, CubeListBuilder.create().texOffs(64, 0).addBox(-1, -6, -1, 2, 6, 2),
                    PartPose.offsetAndRotation(Mth.cos(angle) * 3.5f, -5, Mth.sin(angle) * 3.5f, Mth.sin(angle) * 0.45f, 0, -Mth.cos(angle) * 0.45f));
        }
        root.addOrReplaceChild("ring", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-12, -1, -13, 24, 2, 2)
                .texOffs(0, 24).addBox(-12, -1, 11, 24, 2, 2)
                .texOffs(0, 28).addBox(-13, -1, -12, 2, 2, 24)
                .texOffs(0, 28).addBox(11, -1, -12, 2, 2, 24), PartPose.offset(0, 8, 0));
        for (int i = 0; i < SHARDS; i++) {
            root.addOrReplaceChild("shard" + i, CubeListBuilder.create().texOffs(56, 24).addBox(-1.5f, -5, -1.5f, 3, 10, 3), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(StellarGuardian entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float speed = entity.isEnraged() ? 2.2f : 1;
        core.y = 8 + Mth.sin(ageInTicks * 0.08f) * 0.8f;
        core.xRot = headPitch * Mth.DEG_TO_RAD * 0.6f;
        ring.yRot = ageInTicks * 0.05f * speed;
        ring.xRot = 0.35f + Mth.sin(ageInTicks * 0.03f) * 0.1f;
        ring.zRot = Mth.cos(ageInTicks * 0.025f) * 0.15f;
        for (int i = 0; i < SHARDS; i++) {
            float angle = ageInTicks * 0.04f * speed + i * Mth.HALF_PI;
            shards[i].x = Mth.cos(angle) * 17;
            shards[i].z = Mth.sin(angle) * 17;
            shards[i].y = 8 + Mth.sin(ageInTicks * 0.1f + i) * 2.5f;
            shards[i].yRot = -angle;
            shards[i].zRot = 0.25f;
        }
    }
}

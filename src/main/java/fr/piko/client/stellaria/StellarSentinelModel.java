package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.StellarSentinel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Sentinelle stellaire : un cristal pose sur la pointe qui tourne, un halo dore et trois eclats en orbite (64 x 32). */
public class StellarSentinelModel extends HierarchicalModel<StellarSentinel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("stellar_sentinel"), "main");
    private final ModelPart root, core, halo;
    private final ModelPart[] shards = new ModelPart[3];

    public StellarSentinelModel(ModelPart root) {
        this.root = root;
        this.core = root.getChild("core");
        this.halo = root.getChild("halo");
        for (int i = 0; i < shards.length; i++) {
            shards[i] = root.getChild("shard" + i);
        }
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -3, 6, 6, 6),
                PartPose.offsetAndRotation(0, 11, 0, Mth.PI / 4, 0, Mth.PI / 4));
        root.addOrReplaceChild("halo", CubeListBuilder.create()
                .texOffs(0, 12).addBox(-5, -0.5f, -5.5f, 10, 1, 1).texOffs(0, 12).addBox(-5, -0.5f, 4.5f, 10, 1, 1)
                .texOffs(0, 14).addBox(-5.5f, -0.5f, -5, 1, 1, 10).texOffs(0, 14).addBox(4.5f, -0.5f, -5, 1, 1, 10), PartPose.offset(0, 11, 0));
        for (int i = 0; i < 3; i++) {
            root.addOrReplaceChild("shard" + i, CubeListBuilder.create().texOffs(32, 0).addBox(-1, -2.5f, -1, 2, 5, 2), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(StellarSentinel entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        core.yRot = ageInTicks * 0.08f;
        core.y = 11 + Mth.sin(ageInTicks * 0.1f) * 0.6f;
        halo.yRot = -ageInTicks * 0.05f;
        halo.xRot = 0.3f;
        for (int i = 0; i < shards.length; i++) {
            float angle = ageInTicks * 0.09f + i * Mth.TWO_PI / 3;
            shards[i].x = Mth.cos(angle) * 8;
            shards[i].z = Mth.sin(angle) * 8;
            shards[i].y = 11 + Mth.sin(ageInTicks * 0.15f + i) * 1.5f;
            shards[i].yRot = -angle;
        }
    }
}

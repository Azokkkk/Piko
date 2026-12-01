package fr.piko.client.armor;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie 3D de l'armure Nova ; les variantes *Glow sont legerement gonflees pour la couche lumineuse.
 * FICHIER GENERE par un script : ne pas modifier a la main.
 */
public final class NovaArmorModels {
    private NovaArmorModels() {}

    public static LayerDefinition helmet() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8, new CubeDeformation(1.0f))
                .texOffs(32, 0).addBox(-4.0f, -5.0f, -5.6f, 8, 2, 1, new CubeDeformation(0.25f))
                .texOffs(50, 0).addBox(-0.5f, -11.0f, -3.0f, 1, 2, 7, new CubeDeformation(0.0f))
                .texOffs(66, 0).addBox(-6.0f, -6.0f, -2.0f, 1, 3, 4, new CubeDeformation(0.0f))
                .texOffs(76, 0).addBox(5.0f, -6.0f, -2.0f, 1, 3, 4, new CubeDeformation(0.0f))
                .texOffs(86, 0).addBox(-5.9f, -10.0f, 1.0f, 1, 4, 1, new CubeDeformation(0.0f)), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition helmetGlow() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8, new CubeDeformation(1.03f))
                .texOffs(32, 0).addBox(-4.0f, -5.0f, -5.6f, 8, 2, 1, new CubeDeformation(0.28f))
                .texOffs(50, 0).addBox(-0.5f, -11.0f, -3.0f, 1, 2, 7, new CubeDeformation(0.03f))
                .texOffs(66, 0).addBox(-6.0f, -6.0f, -2.0f, 1, 3, 4, new CubeDeformation(0.03f))
                .texOffs(76, 0).addBox(5.0f, -6.0f, -2.0f, 1, 3, 4, new CubeDeformation(0.03f))
                .texOffs(86, 0).addBox(-5.9f, -10.0f, 1.0f, 1, 4, 1, new CubeDeformation(0.03f)), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition chest() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-4.0f, 0.0f, -2.0f, 8, 12, 4, new CubeDeformation(1.01f))
                .texOffs(114, 0).addBox(-2.0f, 2.0f, -4.0f, 4, 4, 1, new CubeDeformation(0.1f))
                .texOffs(0, 16).addBox(-3.0f, 1.0f, 3.0f, 6, 7, 2, new CubeDeformation(0.0f))
                .texOffs(16, 16).addBox(-3.0f, 8.0f, 3.0f, 2, 2, 2, new CubeDeformation(0.0f))
                .texOffs(24, 16).addBox(1.0f, 8.0f, 3.0f, 2, 2, 2, new CubeDeformation(0.0f)), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-3.0f, -2.0f, -2.0f, 4, 12, 4, new CubeDeformation(1.0f))
                .texOffs(48, 16).addBox(-4.5f, -3.5f, -3.0f, 5, 4, 6, new CubeDeformation(0.25f))
                .texOffs(70, 16).addBox(-4.0f, 5.0f, -3.0f, 6, 5, 6, new CubeDeformation(0.3f)), PartPose.offset(-5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(32, 16).mirror().addBox(-1.0f, -2.0f, -2.0f, 4, 12, 4, new CubeDeformation(1.0f)).mirror(false)
                .texOffs(48, 16).mirror().addBox(-0.5f, -3.5f, -3.0f, 5, 4, 6, new CubeDeformation(0.25f)).mirror(false)
                .texOffs(70, 16).mirror().addBox(-2.0f, 5.0f, -3.0f, 6, 5, 6, new CubeDeformation(0.3f)).mirror(false), PartPose.offset(5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition chestGlow() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-4.0f, 0.0f, -2.0f, 8, 12, 4, new CubeDeformation(1.04f))
                .texOffs(114, 0).addBox(-2.0f, 2.0f, -4.0f, 4, 4, 1, new CubeDeformation(0.13f))
                .texOffs(0, 16).addBox(-3.0f, 1.0f, 3.0f, 6, 7, 2, new CubeDeformation(0.03f))
                .texOffs(16, 16).addBox(-3.0f, 8.0f, 3.0f, 2, 2, 2, new CubeDeformation(0.03f))
                .texOffs(24, 16).addBox(1.0f, 8.0f, 3.0f, 2, 2, 2, new CubeDeformation(0.03f)), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(32, 16).addBox(-3.0f, -2.0f, -2.0f, 4, 12, 4, new CubeDeformation(1.03f))
                .texOffs(48, 16).addBox(-4.5f, -3.5f, -3.0f, 5, 4, 6, new CubeDeformation(0.28f))
                .texOffs(70, 16).addBox(-4.0f, 5.0f, -3.0f, 6, 5, 6, new CubeDeformation(0.33f)), PartPose.offset(-5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(32, 16).mirror().addBox(-1.0f, -2.0f, -2.0f, 4, 12, 4, new CubeDeformation(1.03f)).mirror(false)
                .texOffs(48, 16).mirror().addBox(-0.5f, -3.5f, -3.0f, 5, 4, 6, new CubeDeformation(0.28f)).mirror(false)
                .texOffs(70, 16).mirror().addBox(-2.0f, 5.0f, -3.0f, 6, 5, 6, new CubeDeformation(0.33f)).mirror(false), PartPose.offset(5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition legs() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(94, 16).addBox(-4.0f, 7.0f, -2.0f, 8, 5, 4, new CubeDeformation(0.6f)), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-2.0f, 0.0f, -2.0f, 4, 12, 4, new CubeDeformation(0.5f))
                .texOffs(16, 32).addBox(-2.0f, 3.0f, -3.0f, 4, 3, 1, new CubeDeformation(0.2f))
                .texOffs(26, 32).addBox(-3.2f, 0.0f, -1.5f, 1, 5, 3, new CubeDeformation(0.0f)), PartPose.offset(-1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 32).mirror().addBox(-2.0f, 0.0f, -2.0f, 4, 12, 4, new CubeDeformation(0.5f)).mirror(false)
                .texOffs(16, 32).mirror().addBox(-2.0f, 3.0f, -3.0f, 4, 3, 1, new CubeDeformation(0.2f)).mirror(false)
                .texOffs(26, 32).mirror().addBox(2.2f, 0.0f, -1.5f, 1, 5, 3, new CubeDeformation(0.0f)).mirror(false), PartPose.offset(1.9f, 12.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition legsGlow() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(94, 16).addBox(-4.0f, 7.0f, -2.0f, 8, 5, 4, new CubeDeformation(0.63f)), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-2.0f, 0.0f, -2.0f, 4, 12, 4, new CubeDeformation(0.53f))
                .texOffs(16, 32).addBox(-2.0f, 3.0f, -3.0f, 4, 3, 1, new CubeDeformation(0.23f))
                .texOffs(26, 32).addBox(-3.2f, 0.0f, -1.5f, 1, 5, 3, new CubeDeformation(0.03f)), PartPose.offset(-1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(0, 32).mirror().addBox(-2.0f, 0.0f, -2.0f, 4, 12, 4, new CubeDeformation(0.53f)).mirror(false)
                .texOffs(16, 32).mirror().addBox(-2.0f, 3.0f, -3.0f, 4, 3, 1, new CubeDeformation(0.23f)).mirror(false)
                .texOffs(26, 32).mirror().addBox(2.2f, 0.0f, -1.5f, 1, 5, 3, new CubeDeformation(0.03f)).mirror(false), PartPose.offset(1.9f, 12.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition boots() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(34, 32).addBox(-2.0f, 7.0f, -2.0f, 4, 5, 4, new CubeDeformation(1.0f))
                .texOffs(50, 32).addBox(-2.5f, 11.5f, -3.5f, 5, 1, 6, new CubeDeformation(0.1f))
                .texOffs(72, 32).addBox(-3.6f, 7.0f, 0.0f, 1, 3, 3, new CubeDeformation(0.0f)), PartPose.offset(-1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(34, 32).mirror().addBox(-2.0f, 7.0f, -2.0f, 4, 5, 4, new CubeDeformation(1.0f)).mirror(false)
                .texOffs(50, 32).mirror().addBox(-2.5f, 11.5f, -3.5f, 5, 1, 6, new CubeDeformation(0.1f)).mirror(false)
                .texOffs(72, 32).mirror().addBox(2.6f, 7.0f, 0.0f, 1, 3, 3, new CubeDeformation(0.0f)).mirror(false), PartPose.offset(1.9f, 12.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    public static LayerDefinition bootsGlow() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0f);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(34, 32).addBox(-2.0f, 7.0f, -2.0f, 4, 5, 4, new CubeDeformation(1.03f))
                .texOffs(50, 32).addBox(-2.5f, 11.5f, -3.5f, 5, 1, 6, new CubeDeformation(0.13f))
                .texOffs(72, 32).addBox(-3.6f, 7.0f, 0.0f, 1, 3, 3, new CubeDeformation(0.03f)), PartPose.offset(-1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(34, 32).mirror().addBox(-2.0f, 7.0f, -2.0f, 4, 5, 4, new CubeDeformation(1.03f)).mirror(false)
                .texOffs(50, 32).mirror().addBox(-2.5f, 11.5f, -3.5f, 5, 1, 6, new CubeDeformation(0.13f)).mirror(false)
                .texOffs(72, 32).mirror().addBox(2.6f, 7.0f, 0.0f, 1, 3, 3, new CubeDeformation(0.03f)).mirror(false), PartPose.offset(1.9f, 12.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }
}

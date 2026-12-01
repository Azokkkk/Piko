package fr.piko.client.stellaria.boss;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie de l'Archonte (texture 128 x 128) : robe, mains fines, voile, et le halo d'etoiles derriere la tete.
 * FICHIER GENERE par un script : ne pas modifier a la main.
 */
public final class ArchonGeometry {
    private ArchonGeometry() {}

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(34, 27).addBox(-4.0f, -9.0f, -2.5f, 8.0f, 9.0f, 5.0f)
                .texOffs(78, 42).addBox(-4.5f, -1.5f, -3.0f, 9.0f, 1.5f, 6.0f)
                .texOffs(0, 54).addBox(-1.5f, -8.0f, -3.1f, 3.0f, 3.0f, 1.0f)
                .texOffs(60, 27).addBox(-6.0f, -13.0f, -4.0f, 12.0f, 5.0f, 8.0f), PartPose.offset(0.0f, 4.0f, 0.0f));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(66, 0).addBox(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f), PartPose.offset(0.0f, -13.0f, -0.5f));
        head.addOrReplaceChild("veil", CubeListBuilder.create()
                .texOffs(64, 42).addBox(-3.0f, 0.0f, -1.0f, 6.0f, 8.0f, 1.0f), PartPose.offset(0.0f, -6.5f, -4.0f));
        PartDefinition halo = head.addOrReplaceChild("halo", CubeListBuilder.create(), PartPose.offset(0.0f, -5.0f, 7.0f));
        PartDefinition rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(100, 27).addBox(-2.0f, -1.0f, -2.0f, 3.0f, 9.0f, 4.0f)
                .texOffs(46, 42).addBox(-2.5f, 6.0f, -2.5f, 4.0f, 4.0f, 5.0f), PartPose.offsetAndRotation(-6.0f, -12.0f, 0.0f, 0.0f, 0.0f, 0.1f));
        PartDefinition leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(100, 27).mirror().addBox(-1.0f, -1.0f, -2.0f, 3.0f, 9.0f, 4.0f).mirror(false)
                .texOffs(46, 42).mirror().addBox(-1.5f, 6.0f, -2.5f, 4.0f, 4.0f, 5.0f).mirror(false), PartPose.offsetAndRotation(6.0f, -12.0f, 0.0f, 0.0f, 0.0f, -0.1f));
        rightArm.addOrReplaceChild("right_hand", CubeListBuilder.create()
                .texOffs(120, 42).addBox(-0.5f, 0.0f, -1.0f, 1.0f, 4.0f, 2.0f), PartPose.offset(-0.5f, 10.0f, 0.0f));
        leftArm.addOrReplaceChild("left_hand", CubeListBuilder.create()
                .texOffs(120, 42).mirror().addBox(-0.5f, 0.0f, -1.0f, 1.0f, 4.0f, 2.0f).mirror(false), PartPose.offset(0.5f, 10.0f, 0.0f));
        PartDefinition skirt = body.addOrReplaceChild("skirt", CubeListBuilder.create()
                .texOffs(0, 27).addBox(-5.0f, 0.0f, -3.5f, 10.0f, 8.0f, 7.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        skirt.addOrReplaceChild("hem", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-6.0f, 0.0f, -4.5f, 12.0f, 7.0f, 9.0f)
                .texOffs(0, 42).addBox(-6.5f, 6.0f, -5.0f, 13.0f, 1.5f, 10.0f), PartPose.offset(0.0f, 8.0f, 0.0f));
        body.addOrReplaceChild("cape", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.5f, 0.0f, 0.0f, 11.0f, 26.0f, 1.0f), PartPose.offsetAndRotation(0.0f, -12.0f, 3.6f, 0.1f, 0.0f, 0.0f));
        halo.addOrReplaceChild("halo_ring_0", CubeListBuilder.create()
                .texOffs(16, 54).addBox(-3.0f, -8.0f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 0.3927f));
        halo.addOrReplaceChild("halo_ring_1", CubeListBuilder.create()
                .texOffs(16, 54).addBox(-3.0f, -8.0f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.1781f));
        halo.addOrReplaceChild("halo_ring_2", CubeListBuilder.create()
                .texOffs(16, 54).addBox(-3.0f, -8.0f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 1.9635f));
        halo.addOrReplaceChild("halo_ring_3", CubeListBuilder.create()
                .texOffs(16, 54).addBox(-3.0f, -8.0f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 2.74889f));
        halo.addOrReplaceChild("halo_ring_4", CubeListBuilder.create()
                .texOffs(16, 54).addBox(-3.0f, -8.0f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 3.53429f));
        halo.addOrReplaceChild("halo_ring_5", CubeListBuilder.create()
                .texOffs(16, 54).addBox(-3.0f, -8.0f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 4.31969f));
        halo.addOrReplaceChild("halo_ring_6", CubeListBuilder.create()
                .texOffs(16, 54).addBox(-3.0f, -8.0f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 5.10509f));
        halo.addOrReplaceChild("halo_ring_7", CubeListBuilder.create()
                .texOffs(16, 54).addBox(-3.0f, -8.0f, -0.5f, 6.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.0f, 0.0f, 5.89049f));
        halo.addOrReplaceChild("halo_star_0", CubeListBuilder.create()
                .texOffs(108, 42).addBox(-2.5f, -2.5f, -0.5f, 5.0f, 5.0f, 1.0f), PartPose.offset(0.0f, -8.1f, -0.3f));
        halo.addOrReplaceChild("halo_star_1", CubeListBuilder.create()
                .texOffs(8, 54).addBox(-1.5f, -1.5f, -0.5f, 3.0f, 3.0f, 1.0f), PartPose.offset(5.728f, -5.728f, -0.3f));
        halo.addOrReplaceChild("halo_star_2", CubeListBuilder.create()
                .texOffs(8, 54).addBox(-1.5f, -1.5f, -0.5f, 3.0f, 3.0f, 1.0f), PartPose.offset(8.1f, -0.0f, -0.3f));
        halo.addOrReplaceChild("halo_star_3", CubeListBuilder.create()
                .texOffs(8, 54).addBox(-1.5f, -1.5f, -0.5f, 3.0f, 3.0f, 1.0f), PartPose.offset(5.728f, 5.728f, -0.3f));
        halo.addOrReplaceChild("halo_star_4", CubeListBuilder.create()
                .texOffs(8, 54).addBox(-1.5f, -1.5f, -0.5f, 3.0f, 3.0f, 1.0f), PartPose.offset(0.0f, 8.1f, -0.3f));
        halo.addOrReplaceChild("halo_star_5", CubeListBuilder.create()
                .texOffs(8, 54).addBox(-1.5f, -1.5f, -0.5f, 3.0f, 3.0f, 1.0f), PartPose.offset(-5.728f, 5.728f, -0.3f));
        halo.addOrReplaceChild("halo_star_6", CubeListBuilder.create()
                .texOffs(8, 54).addBox(-1.5f, -1.5f, -0.5f, 3.0f, 3.0f, 1.0f), PartPose.offset(-8.1f, 0.0f, -0.3f));
        halo.addOrReplaceChild("halo_star_7", CubeListBuilder.create()
                .texOffs(8, 54).addBox(-1.5f, -1.5f, -0.5f, 3.0f, 3.0f, 1.0f), PartPose.offset(-5.728f, -5.728f, -0.3f));
        return LayerDefinition.create(mesh, 128, 128);
    }
}

package fr.piko.client.pikocat;

import java.util.Set;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie du PikoCat (texture 64 x 64) ; les parties d'amelioration sont cachees tant qu'elles ne sont pas posees.
 * FICHIER GENERE par un script : ne pas modifier a la main.
 */
public final class PikoCatGeometry {
    /** Parties d'amelioration, cachees par defaut. */
    public static final Set<String> UPGRADE_PARTS = Set.of("collar", "ribbon", "bell", "goggles", "right_front_claws", "left_front_claws", "right_front_pad", "left_front_pad", "right_hind_pad", "left_hind_pad");

    private PikoCatGeometry() {}

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.0f, -3.0f, -4.0f, 6.0f, 5.0f, 8.0f)
                .texOffs(28, 0).addBox(-2.5f, -3.5f, -5.0f, 5.0f, 5.0f, 2.0f), PartPose.offset(0.0f, 19.0f, 0.0f));
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(42, 0).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 4.0f), PartPose.offsetAndRotation(0.0f, -2.0f, 4.0f, 0.9f, 0.0f, 0.0f));
        PartDefinition tailMid = tail.addOrReplaceChild("tail_mid", CubeListBuilder.create()
                .texOffs(54, 0).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.0f, 0.55f, 0.0f, 0.0f));
        tailMid.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(0, 13).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 3.0f, 0.35f, 0.0f, 0.0f));
        body.addOrReplaceChild("collar", CubeListBuilder.create()
                .texOffs(10, 13).addBox(-3.0f, -3.0f, -5.5f, 6.0f, 1.0f, 3.0f, new CubeDeformation(0.3f))
                .texOffs(28, 13).addBox(-0.5f, -2.9f, -6.1f, 1.0f, 1.0f, 1.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        body.addOrReplaceChild("ribbon", CubeListBuilder.create()
                .texOffs(32, 13).addBox(-3.0f, -3.0f, -5.5f, 6.0f, 1.0f, 3.0f, new CubeDeformation(0.2f)), PartPose.offset(0.0f, 0.0f, 0.0f));
        body.addOrReplaceChild("bell", CubeListBuilder.create()
                .texOffs(50, 13).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 2.0f, 2.0f), PartPose.offset(0.0f, -2.0f, -5.6f));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-3.5f, -6.0f, -6.0f, 7.0f, 6.0f, 6.0f)
                .texOffs(26, 18).addBox(-1.5f, -2.0f, -7.0f, 3.0f, 2.0f, 1.0f)
                .texOffs(34, 18).addBox(-4.0f, -2.5f, -5.5f, 1.0f, 2.0f, 2.0f)
                .texOffs(34, 18).mirror().addBox(3.0f, -2.5f, -5.5f, 1.0f, 2.0f, 2.0f).mirror(false), PartPose.offset(0.0f, 17.0f, -3.5f));
        head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(40, 18).addBox(-1.5f, -1.0f, -0.5f, 3.0f, 1.0f, 1.0f)
                .texOffs(48, 18).addBox(-1.0f, -2.0f, -0.5f, 2.0f, 1.0f, 1.0f)
                .texOffs(54, 18).addBox(-0.5f, -3.0f, -0.5f, 1.0f, 1.0f, 1.0f), PartPose.offsetAndRotation(-2.2f, -6.0f, -3.5f, -0.1f, 0.0f, -0.22f));
        head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(40, 18).mirror().addBox(-1.5f, -1.0f, -0.5f, 3.0f, 1.0f, 1.0f).mirror(false)
                .texOffs(48, 18).mirror().addBox(-1.0f, -2.0f, -0.5f, 2.0f, 1.0f, 1.0f).mirror(false)
                .texOffs(54, 18).mirror().addBox(-0.5f, -3.0f, -0.5f, 1.0f, 1.0f, 1.0f).mirror(false), PartPose.offsetAndRotation(2.2f, -6.0f, -3.5f, -0.1f, 0.0f, 0.22f));
        head.addOrReplaceChild("goggles", CubeListBuilder.create()
                .texOffs(0, 30).addBox(-3.5f, -5.2f, -6.0f, 7.0f, 1.0f, 6.0f, new CubeDeformation(0.2f))
                .texOffs(26, 30).addBox(-3.0f, -6.2f, -6.9f, 2.0f, 2.0f, 1.0f)
                .texOffs(26, 30).mirror().addBox(1.0f, -6.2f, -6.9f, 2.0f, 2.0f, 1.0f).mirror(false), PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition rightFrontLeg = root.addOrReplaceChild("right_front_leg", CubeListBuilder.create()
                .texOffs(32, 30).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 3.0f, 2.0f), PartPose.offset(-1.8f, 21.0f, -2.5f));
        PartDefinition leftFrontLeg = root.addOrReplaceChild("left_front_leg", CubeListBuilder.create()
                .texOffs(32, 30).mirror().addBox(-1.0f, 0.0f, -1.0f, 2.0f, 3.0f, 2.0f).mirror(false), PartPose.offset(1.8f, 21.0f, -2.5f));
        rightFrontLeg.addOrReplaceChild("right_front_claws", CubeListBuilder.create()
                .texOffs(40, 30).addBox(-1.0f, 2.0f, -2.0f, 2.0f, 1.0f, 1.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        leftFrontLeg.addOrReplaceChild("left_front_claws", CubeListBuilder.create()
                .texOffs(40, 30).mirror().addBox(-1.0f, 2.0f, -2.0f, 2.0f, 1.0f, 1.0f).mirror(false), PartPose.offset(0.0f, 0.0f, 0.0f));
        rightFrontLeg.addOrReplaceChild("right_front_pad", CubeListBuilder.create()
                .texOffs(46, 30).addBox(-1.0f, 2.0f, -1.0f, 2.0f, 1.0f, 2.0f, new CubeDeformation(0.25f)), PartPose.offset(0.0f, 0.0f, 0.0f));
        leftFrontLeg.addOrReplaceChild("left_front_pad", CubeListBuilder.create()
                .texOffs(46, 30).mirror().addBox(-1.0f, 2.0f, -1.0f, 2.0f, 1.0f, 2.0f, new CubeDeformation(0.25f)).mirror(false), PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition rightHindLeg = root.addOrReplaceChild("right_hind_leg", CubeListBuilder.create()
                .texOffs(54, 30).addBox(-1.0f, 0.0f, -1.0f, 2.0f, 3.0f, 2.0f)
                .texOffs(0, 37).addBox(-1.5f, -2.0f, -1.5f, 3.0f, 3.0f, 3.0f), PartPose.offset(-1.8f, 21.0f, 2.5f));
        PartDefinition leftHindLeg = root.addOrReplaceChild("left_hind_leg", CubeListBuilder.create()
                .texOffs(54, 30).mirror().addBox(-1.0f, 0.0f, -1.0f, 2.0f, 3.0f, 2.0f).mirror(false)
                .texOffs(0, 37).mirror().addBox(-1.5f, -2.0f, -1.5f, 3.0f, 3.0f, 3.0f).mirror(false), PartPose.offset(1.8f, 21.0f, 2.5f));
        rightHindLeg.addOrReplaceChild("right_hind_pad", CubeListBuilder.create()
                .texOffs(12, 37).addBox(-1.0f, 2.0f, -1.0f, 2.0f, 1.0f, 2.0f, new CubeDeformation(0.25f)), PartPose.offset(0.0f, 0.0f, 0.0f));
        leftHindLeg.addOrReplaceChild("left_hind_pad", CubeListBuilder.create()
                .texOffs(12, 37).mirror().addBox(-1.0f, 2.0f, -1.0f, 2.0f, 1.0f, 2.0f, new CubeDeformation(0.25f)).mirror(false), PartPose.offset(0.0f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 64);
    }
}

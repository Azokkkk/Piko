package fr.piko.client.stellaria.boss;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Geometrie du Leviathan du neant : la tete, un anneau du corps et la queue, sur une seule texture de 128 x 128.
 * FICHIER GENERE par un script : ne pas modifier a la main.
 */
public final class LeviathanGeometry {
    /** Les anneaux qui portent les nageoires-ailes ; le rendu les cache sur les autres. */
    public static final int[] WING_RINGS = {1, 5};

    private LeviathanGeometry() {}

    /** La tete : crane, museau, machoire, crocs, yeux, crete de cornes et collerettes ; son centre a un bloc des pieds. */
    public static LayerDefinition createHead() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(54, 7).addBox(-8.0f, -9.0f, -6.0f, 16.0f, 8.0f, 18.0f)
                .texOffs(0, 0).addBox(-10.0f, -3.0f, -4.0f, 20.0f, 9.0f, 16.0f)
                .texOffs(44, 33).addBox(-6.0f, -5.0f, -24.0f, 12.0f, 6.0f, 20.0f)
                .texOffs(59, 114).addBox(-4.5f, -4.0f, -29.0f, 9.0f, 5.0f, 5.0f), PartPose.offset(0.0f, 8.0f, 0.0f));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(0, 98).addBox(-7.0f, 0.0f, -4.0f, 14.0f, 5.0f, 8.0f)
                .texOffs(0, 51).addBox(-5.0f, 0.0f, -24.0f, 10.0f, 4.0f, 20.0f), PartPose.offset(0.0f, 1.0f, -4.0f));
        jaw.addOrReplaceChild("right_jaw_teeth", CubeListBuilder.create()
                .texOffs(88, 0).addBox(-4.0f, -2.0f, -22.0f, 1.0f, 2.0f, 1.0f)
                .texOffs(88, 0).addBox(-4.0f, -2.0f, -16.0f, 1.0f, 2.0f, 1.0f)
                .texOffs(88, 0).addBox(-4.0f, -2.0f, -10.0f, 1.0f, 2.0f, 1.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        jaw.addOrReplaceChild("left_jaw_teeth", CubeListBuilder.create()
                .texOffs(88, 0).mirror().addBox(3.0f, -2.0f, -22.0f, 1.0f, 2.0f, 1.0f).mirror(false)
                .texOffs(88, 0).mirror().addBox(3.0f, -2.0f, -16.0f, 1.0f, 2.0f, 1.0f).mirror(false)
                .texOffs(88, 0).mirror().addBox(3.0f, -2.0f, -10.0f, 1.0f, 2.0f, 1.0f).mirror(false), PartPose.offset(0.0f, 0.0f, 0.0f));
        head.addOrReplaceChild("right_teeth", CubeListBuilder.create()
                .texOffs(80, 0).addBox(-3.5f, 1.0f, -28.0f, 1.0f, 3.0f, 1.0f)
                .texOffs(80, 0).addBox(-6.0f, 1.0f, -21.0f, 1.0f, 3.0f, 1.0f)
                .texOffs(80, 0).addBox(-6.0f, 1.0f, -15.0f, 1.0f, 3.0f, 1.0f)
                .texOffs(88, 0).addBox(-6.0f, 1.0f, -9.0f, 1.0f, 2.0f, 1.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        head.addOrReplaceChild("left_teeth", CubeListBuilder.create()
                .texOffs(80, 0).mirror().addBox(2.5f, 1.0f, -28.0f, 1.0f, 3.0f, 1.0f).mirror(false)
                .texOffs(80, 0).mirror().addBox(5.0f, 1.0f, -21.0f, 1.0f, 3.0f, 1.0f).mirror(false)
                .texOffs(80, 0).mirror().addBox(5.0f, 1.0f, -15.0f, 1.0f, 3.0f, 1.0f).mirror(false)
                .texOffs(88, 0).mirror().addBox(5.0f, 1.0f, -9.0f, 1.0f, 2.0f, 1.0f).mirror(false), PartPose.offset(0.0f, 0.0f, 0.0f));
        head.addOrReplaceChild("right_eye", CubeListBuilder.create()
                .texOffs(108, 52).addBox(-10.0f, -7.0f, -7.0f, 4.0f, 3.0f, 5.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        head.addOrReplaceChild("left_eye", CubeListBuilder.create()
                .texOffs(108, 52).mirror().addBox(6.0f, -7.0f, -7.0f, 4.0f, 3.0f, 5.0f).mirror(false), PartPose.offset(0.0f, 0.0f, 0.0f));
        head.addOrReplaceChild("right_brow", CubeListBuilder.create()
                .texOffs(91, 107).addBox(-5.0f, -2.0f, -5.0f, 5.0f, 2.0f, 9.0f), PartPose.offsetAndRotation(-6.0f, -7.0f, -4.0f, 0.0f, 0.15f, 0.32f));
        head.addOrReplaceChild("left_brow", CubeListBuilder.create()
                .texOffs(91, 107).mirror().addBox(0.0f, -2.0f, -5.0f, 5.0f, 2.0f, 9.0f).mirror(false), PartPose.offsetAndRotation(6.0f, -7.0f, -4.0f, 0.0f, -0.15f, -0.32f));
        PartDefinition crest = head.addOrReplaceChild("crest", CubeListBuilder.create(), PartPose.offset(0.0f, -9.0f, -3.0f));
        PartDefinition crest1 = crest.addOrReplaceChild("crest_1", CubeListBuilder.create()
                .texOffs(72, 0).addBox(-1.0f, -3.0f, -1.0f, 2.0f, 3.0f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        crest1.addOrReplaceChild("crest_1_tip", CubeListBuilder.create()
                .texOffs(92, 0).addBox(-0.5f, -2.0f, -0.5f, 1.0f, 2.0f, 1.0f), PartPose.offsetAndRotation(0.0f, -3.0f, 0.0f, -0.2f, 0.0f, 0.0f));
        PartDefinition crest2 = crest.addOrReplaceChild("crest_2", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-1.0f, -4.0f, -1.0f, 2.0f, 4.0f, 2.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 4.0f, -0.8f, 0.0f, 0.0f));
        crest2.addOrReplaceChild("crest_2_tip", CubeListBuilder.create()
                .texOffs(84, 0).addBox(-0.5f, -3.0f, -0.5f, 1.0f, 3.0f, 1.0f), PartPose.offsetAndRotation(0.0f, -4.0f, 0.0f, -0.2f, 0.0f, 0.0f));
        PartDefinition crest3 = crest.addOrReplaceChild("crest_3", CubeListBuilder.create()
                .texOffs(115, 0).addBox(-1.5f, -5.0f, -1.5f, 3.0f, 5.0f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 8.5f, -0.85f, 0.0f, 0.0f));
        crest3.addOrReplaceChild("crest_3_tip", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-0.5f, -4.0f, -0.5f, 1.0f, 4.0f, 1.0f), PartPose.offsetAndRotation(0.0f, -5.0f, 0.0f, -0.25f, 0.0f, 0.0f));
        PartDefinition crest4 = crest.addOrReplaceChild("crest_4", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-1.5f, -6.0f, -1.5f, 3.0f, 6.0f, 3.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 13.0f, -0.9f, 0.0f, 0.0f));
        crest4.addOrReplaceChild("crest_4_tip", CubeListBuilder.create()
                .texOffs(12, 0).addBox(-0.5f, -5.0f, -0.5f, 1.0f, 5.0f, 1.0f), PartPose.offsetAndRotation(0.0f, -6.0f, 0.0f, -0.25f, 0.0f, 0.0f));
        PartDefinition rightHorn = head.addOrReplaceChild("right_horn", CubeListBuilder.create()
                .texOffs(0, 51).addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 8.0f), PartPose.offsetAndRotation(-6.0f, -7.0f, 9.0f, 0.18f, -0.3f, 0.0f));
        PartDefinition leftHorn = head.addOrReplaceChild("left_horn", CubeListBuilder.create()
                .texOffs(0, 51).mirror().addBox(-1.0f, -1.0f, 0.0f, 2.0f, 2.0f, 8.0f).mirror(false), PartPose.offsetAndRotation(6.0f, -7.0f, 9.0f, 0.18f, 0.3f, 0.0f));
        rightHorn.addOrReplaceChild("right_horn_tip", CubeListBuilder.create()
                .texOffs(56, 0).addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 6.0f), PartPose.offsetAndRotation(0.0f, 0.0f, 8.0f, 0.3f, 0.1f, 0.0f));
        leftHorn.addOrReplaceChild("left_horn_tip", CubeListBuilder.create()
                .texOffs(56, 0).mirror().addBox(-0.5f, -0.5f, 0.0f, 1.0f, 1.0f, 6.0f).mirror(false), PartPose.offsetAndRotation(0.0f, 0.0f, 8.0f, 0.3f, -0.1f, 0.0f));
        head.addOrReplaceChild("right_frill", CubeListBuilder.create()
                .texOffs(96, 80).addBox(-0.5f, -8.0f, 0.0f, 1.0f, 15.0f, 12.0f), PartPose.offsetAndRotation(-9.5f, -1.0f, 9.0f, 0.0f, -0.95f, -0.25f));
        head.addOrReplaceChild("left_frill", CubeListBuilder.create()
                .texOffs(96, 80).mirror().addBox(-0.5f, -8.0f, 0.0f, 1.0f, 15.0f, 12.0f).mirror(false), PartPose.offsetAndRotation(9.5f, -1.0f, 9.0f, 0.0f, 0.95f, 0.25f));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** Un anneau du corps, centre sur son pivot : ecailles, collerette, epines du dos et nageoires-ailes. */
    public static LayerDefinition createRing() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition ring = root.addOrReplaceChild("ring", CubeListBuilder.create()
                .texOffs(0, 25).addBox(-9.0f, -6.0f, -14.0f, 18.0f, 12.0f, 14.0f)
                .texOffs(0, 25).addBox(-9.0f, -6.0f, 0.0f, 18.0f, 12.0f, 14.0f)
                .texOffs(52, 76).addBox(-7.0f, -8.0f, -14.0f, 14.0f, 2.0f, 14.0f)
                .texOffs(52, 76).addBox(-7.0f, -8.0f, 0.0f, 14.0f, 2.0f, 14.0f)
                .texOffs(52, 76).addBox(-7.0f, 6.0f, -14.0f, 14.0f, 2.0f, 14.0f)
                .texOffs(52, 76).addBox(-7.0f, 6.0f, 0.0f, 14.0f, 2.0f, 14.0f)
                .texOffs(0, 76).addBox(-10.0f, -7.0f, 8.0f, 20.0f, 14.0f, 6.0f)
                .texOffs(56, 106).addBox(-8.0f, -9.0f, 8.0f, 16.0f, 2.0f, 6.0f)
                .texOffs(56, 106).addBox(-8.0f, 7.0f, 8.0f, 16.0f, 2.0f, 6.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        ring.addOrReplaceChild("right_spine", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-1.0f, -4.0f, -1.0f, 2.0f, 4.0f, 2.0f), PartPose.offsetAndRotation(-3.0f, -9.0f, 6.0f, -0.7f, 0.0f, -0.15f));
        ring.addOrReplaceChild("left_spine", CubeListBuilder.create()
                .texOffs(64, 0).mirror().addBox(-1.0f, -4.0f, -1.0f, 2.0f, 4.0f, 2.0f).mirror(false), PartPose.offsetAndRotation(3.0f, -9.0f, 6.0f, -0.7f, 0.0f, 0.15f));
        PartDefinition rightFin = ring.addOrReplaceChild("right_fin", CubeListBuilder.create()
                .texOffs(44, 59).addBox(-24.0f, -0.5f, 0.0f, 24.0f, 1.0f, 16.0f), PartPose.offsetAndRotation(-8.0f, -3.0f, -10.0f, 0.0f, -0.45f, 0.12f));
        PartDefinition leftFin = ring.addOrReplaceChild("left_fin", CubeListBuilder.create()
                .texOffs(44, 59).mirror().addBox(0.0f, -0.5f, 0.0f, 24.0f, 1.0f, 16.0f).mirror(false), PartPose.offsetAndRotation(8.0f, -3.0f, -10.0f, 0.0f, 0.45f, -0.12f));
        rightFin.addOrReplaceChild("right_fin_tip", CubeListBuilder.create()
                .texOffs(39, 92).addBox(-12.0f, -0.5f, 0.0f, 12.0f, 1.0f, 13.0f), PartPose.offsetAndRotation(-24.0f, 0.0f, 1.0f, 0.0f, -0.3f, 0.1f));
        leftFin.addOrReplaceChild("left_fin_tip", CubeListBuilder.create()
                .texOffs(39, 92).mirror().addBox(0.0f, -0.5f, 0.0f, 12.0f, 1.0f, 13.0f).mirror(false), PartPose.offsetAndRotation(24.0f, 0.0f, 1.0f, 0.0f, 0.3f, -0.1f));
        return LayerDefinition.create(mesh, 128, 128);
    }

    /** La queue, a sa taille de jeu, centree sur son pivot : trois troncons et la nageoire en etoile a quatre lobes. */
    public static LayerDefinition createTail() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(88, 33).addBox(-4.0f, -3.5f, -12.0f, 8.0f, 7.0f, 12.0f)
                .texOffs(36, 106).addBox(-3.0f, -2.5f, 0.0f, 6.0f, 5.0f, 8.0f)
                .texOffs(40, 59).addBox(-2.0f, -1.5f, 8.0f, 4.0f, 3.0f, 5.0f), PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition tailFin = tail.addOrReplaceChild("tail_fin", CubeListBuilder.create(), PartPose.offset(0.0f, 0.0f, 12.0f));
        tailFin.addOrReplaceChild("lobe_up", CubeListBuilder.create()
                .texOffs(104, 0).addBox(-0.5f, -13.0f, 0.0f, 1.0f, 13.0f, 9.0f), PartPose.offsetAndRotation(0.0f, -1.0f, -1.0f, -0.6f, 0.0f, 0.0f));
        tailFin.addOrReplaceChild("lobe_down", CubeListBuilder.create()
                .texOffs(104, 0).addBox(-0.5f, -13.0f, 0.0f, 1.0f, 13.0f, 9.0f), PartPose.offsetAndRotation(0.0f, 1.0f, -1.0f, 0.6f, 0.0f, 3.14159f));
        tailFin.addOrReplaceChild("right_lobe", CubeListBuilder.create()
                .texOffs(0, 111).addBox(-11.0f, -0.5f, 0.0f, 11.0f, 1.0f, 8.0f), PartPose.offsetAndRotation(-1.0f, 0.0f, -1.0f, 0.0f, -0.55f, 0.0f));
        tailFin.addOrReplaceChild("left_lobe", CubeListBuilder.create()
                .texOffs(0, 111).mirror().addBox(0.0f, -0.5f, 0.0f, 11.0f, 1.0f, 8.0f).mirror(false), PartPose.offsetAndRotation(1.0f, 0.0f, -1.0f, 0.0f, 0.55f, 0.0f));
        return LayerDefinition.create(mesh, 128, 128);
    }
}

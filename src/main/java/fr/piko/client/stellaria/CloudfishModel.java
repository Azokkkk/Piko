package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.Cloudfish;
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
 * Poisson des nues (texture 64 x 32) : un corps fuselé, haut et mince (4 de large, 6 de haut, 8 de long), un museau, une grande voile
 * dorsale, une nageoire ventrale, deux nageoires laterales et une queue en deux segments qui ondule. Les nageoires sont des feuilles
 * sans epaisseur. Les rectangles de texture sont generes par script : gardez les deux alignes.
 */
public class CloudfishModel extends HierarchicalModel<Cloudfish> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("cloudfish"), "main");
    /** Hauteur du centre du corps : le bas du modele est a 24, le bas de la boite de collision. */
    private static final float CENTER = 20;
    private final ModelPart root;
    private final ModelPart dorsal;
    private final ModelPart ventral;
    private final ModelPart finRight;
    private final ModelPart finLeft;
    private final ModelPart tail;
    private final ModelPart tailFin;

    public CloudfishModel(ModelPart root) {
        this.root = root;
        this.dorsal = root.getChild("dorsal");
        this.ventral = root.getChild("ventral");
        this.finRight = root.getChild("fin_right");
        this.finLeft = root.getChild("fin_left");
        this.tail = root.getChild("tail");
        this.tailFin = tail.getChild("tail_fin");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-2, -3, -4, 4, 6, 8), PartPose.offset(0, CENTER, 0));
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(24, 0).addBox(-2, -2.5f, -3, 4, 5, 3), PartPose.offset(0, CENTER, -4));
        root.addOrReplaceChild("dorsal", CubeListBuilder.create().texOffs(0, 14).addBox(0, -5, -3, 0, 5, 7), PartPose.offset(0, CENTER - 3, 0));
        root.addOrReplaceChild("ventral", CubeListBuilder.create().texOffs(14, 14).addBox(0, 0, -1, 0, 3, 5), PartPose.offset(0, CENTER + 3, 0));
        root.addOrReplaceChild("fin_right", CubeListBuilder.create().texOffs(24, 8).addBox(-5, -1, 0, 5, 4, 0), PartPose.offset(-2, CENTER, -2));
        root.addOrReplaceChild("fin_left", CubeListBuilder.create().texOffs(24, 8).mirror().addBox(0, -1, 0, 5, 4, 0), PartPose.offset(2, CENTER, -2));
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(38, 0).addBox(-1, -2, 0, 2, 4, 3), PartPose.offset(0, CENTER, 4));
        tail.addOrReplaceChild("tail_fin", CubeListBuilder.create().texOffs(48, 0).addBox(0, -4, 0, 0, 8, 5), PartPose.offset(0, 0, 3));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Cloudfish entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float speed = Math.min(1, limbSwingAmount * 4);
        float t = ageInTicks * (0.25f + 0.2f * speed);
        float sway = 0.25f + 0.2f * speed;
        tail.yRot = Mth.sin(t) * sway;
        tailFin.yRot = Mth.sin(t - 0.9f) * sway * 0.9f;
        float flap = Mth.sin(ageInTicks * 0.18f) * 0.18f;
        finRight.yRot = 0.55f + flap;
        finLeft.yRot = -0.55f - flap;
        finRight.zRot = flap * 0.5f;
        finLeft.zRot = -flap * 0.5f;
        dorsal.xRot = Mth.sin(t - 0.4f) * 0.06f;
        ventral.xRot = -Mth.sin(t - 0.4f) * 0.08f;
    }
}

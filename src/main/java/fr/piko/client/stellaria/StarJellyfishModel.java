package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.StarJellyfish;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;

/** Meduse stellaire : une cloche translucide qui pulse et huit tentacules qui ondulent (texture 64 x 64). */
public class StarJellyfishModel extends HierarchicalModel<StarJellyfish> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Piko.id("star_jellyfish"), "main");
    private static final int TENTACLES = 8;
    private final ModelPart root;
    private final ModelPart bell;
    private final ModelPart[] tentacles = new ModelPart[TENTACLES];

    public StarJellyfishModel(ModelPart root) {
        super(RenderType::entityTranslucent);
        this.root = root;
        this.bell = root.getChild("bell");
        for (int i = 0; i < TENTACLES; i++) {
            tentacles[i] = root.getChild("tentacle" + i);
        }
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition bell = root.addOrReplaceChild("bell", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5, -6, -5, 10, 6, 10)
                .texOffs(40, 0).addBox(-3, -8, -3, 6, 2, 6)
                .texOffs(0, 16).addBox(-6, -1, -6, 12, 1, 12), PartPose.offset(0, 12, 0));
        bell.addOrReplaceChild("core", CubeListBuilder.create().texOffs(48, 16).addBox(-2, -4.5f, -2, 4, 3, 4), PartPose.ZERO);
        for (int i = 0; i < TENTACLES; i++) {
            float angle = i * Mth.TWO_PI / TENTACLES;
            CubeListBuilder cube = i % 2 == 0
                    ? CubeListBuilder.create().texOffs(0, 30).addBox(-1, 0, 0, 2, 10, 0)
                    : CubeListBuilder.create().texOffs(8, 30).addBox(-0.5f, 0, -0.5f, 1, 8, 1);
            root.addOrReplaceChild("tentacle" + i, cube,
                    PartPose.offsetAndRotation(Mth.cos(angle) * 3.5f, 12, Mth.sin(angle) * 3.5f, 0, -angle + Mth.HALF_PI, 0));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(StarJellyfish entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float t = ageInTicks * 0.15f;
        float pulse = Mth.sin(t);
        bell.xScale = bell.zScale = 1 + 0.08f * pulse;
        bell.yScale = 1 - 0.07f * pulse;
        for (int i = 0; i < TENTACLES; i++) {
            tentacles[i].xRot = Mth.sin(t + i * 0.8f) * 0.28f;
            tentacles[i].zRot = Mth.cos(t * 0.8f + i) * 0.16f;
        }
    }
}

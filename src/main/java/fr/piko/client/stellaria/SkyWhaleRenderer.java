package fr.piko.client.stellaria;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.stellaria.entity.SkyWhale;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Baleine celeste : modele en voxels agrandi deux fois et demie (5 blocs de long), lumineuse, sans ombre. */
public class SkyWhaleRenderer extends MobRenderer<SkyWhale, SkyWhaleModel> {
    private static final float SCALE = 2.5f;

    public SkyWhaleRenderer(EntityRendererProvider.Context context) {
        super(context, new SkyWhaleModel(), 0);
    }

    @Override
    public ResourceLocation getTextureLocation(SkyWhale entity) {
        return VoxelModel.WHITE;
    }

    @Override
    protected void scale(SkyWhale entity, PoseStack pose, float partialTick) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected int getBlockLightLevel(SkyWhale entity, BlockPos pos) {
        return 15;
    }
}

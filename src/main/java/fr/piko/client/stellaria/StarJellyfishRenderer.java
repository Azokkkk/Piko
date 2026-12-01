package fr.piko.client.stellaria;

import fr.piko.Piko;
import fr.piko.stellaria.entity.StarJellyfish;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Meduse stellaire : toujours lumineuse. */
public class StarJellyfishRenderer extends MobRenderer<StarJellyfish, StarJellyfishModel> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/star_jellyfish.png");

    public StarJellyfishRenderer(EntityRendererProvider.Context context) {
        super(context, new StarJellyfishModel(context.bakeLayer(StarJellyfishModel.LAYER)), 0.3f);
    }

    @Override
    public ResourceLocation getTextureLocation(StarJellyfish entity) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(StarJellyfish entity, BlockPos pos) {
        return 15;
    }
}

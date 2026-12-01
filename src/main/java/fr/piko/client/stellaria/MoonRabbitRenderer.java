package fr.piko.client.stellaria;

import fr.piko.Piko;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RabbitRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Rabbit;

/** Lapin lunaire : le modele du lapin, une fourrure lavande tachetee de rose, un peu lumineux. */
public class MoonRabbitRenderer extends RabbitRenderer {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/moon_rabbit.png");

    public MoonRabbitRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Rabbit entity) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(Rabbit entity, BlockPos pos) {
        return Math.max(10, super.getBlockLightLevel(entity, pos));
    }
}

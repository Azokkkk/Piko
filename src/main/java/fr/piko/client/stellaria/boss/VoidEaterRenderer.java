package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.stellaria.boss.devourer.VoidEater;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** Le mangeur du vide, une boule d'ombre de 0,75 bloc ; ses dents et ses yeux luisent par-dessus (rendu additif, pleinement eclaire). */
public class VoidEaterRenderer extends MobRenderer<VoidEater, VoidEaterModel> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/star_devourer/void_eater.png");
    private static final RenderType GLOW = RenderType.eyes(Piko.id("textures/entity/star_devourer/void_eater_glow.png"));
    /** Son ombre, sous la boule. */
    private static final float SHADOW = 0.3f;

    public VoidEaterRenderer(EntityRendererProvider.Context context) {
        super(context, new VoidEaterModel(context.bakeLayer(VoidEaterModel.LAYER)), SHADOW);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(VoidEater eater) {
        return TEXTURE;
    }

    @Override
    protected void scale(VoidEater eater, PoseStack pose, float partialTick) {
        pose.scale(StarDevourerGeometry.EATER_SCALE, StarDevourerGeometry.EATER_SCALE, StarDevourerGeometry.EATER_SCALE);
    }
}

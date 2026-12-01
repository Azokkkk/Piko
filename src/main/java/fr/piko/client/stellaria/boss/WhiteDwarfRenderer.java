package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.stellaria.boss.star.WhiteDwarf;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * La naine blanche : une petite sphere blanc bleute et son anneau fin, toujours pleinement eclairee, sa lueur par-dessus. Elle ne se
 * tourne pas vers ou elle va ; a sa mort, elle retrecit jusqu'a disparaitre et s'eteint, sans basculer.
 */
public class WhiteDwarfRenderer extends MobRenderer<WhiteDwarf, DyingStarModel.Dwarf> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/dying_star/white_dwarf.png");
    private static final ResourceLocation GLOW = Piko.id("textures/entity/dying_star/white_dwarf_glow.png");
    /** Sa mort dure les 20 ticks de deathTime. */
    private static final float DEATH_TICKS = 20;
    /**
     * Le centre de sa sphere dans le repere du rendu au moment de {@link #scale} (y vers le bas, origine aux pieds) : le modele est a
     * 17 px, que le rendu remonte de 1,501 bloc ; soit 0,44 bloc au-dessus des pieds.
     */
    private static final float CENTER = 17 / 16f - 1.501f;

    public WhiteDwarfRenderer(EntityRendererProvider.Context context) {
        super(context, new DyingStarModel.Dwarf(context.bakeLayer(DyingStarModel.DWARF_LAYER)), 0);
        addLayer(new Glow(this));
    }

    /** Mort : de 1 (entiere) a 0 (disparue, a la fin de deathTime) ; toujours 1 de son vivant. */
    private static float alive(WhiteDwarf dwarf, float partialTick) {
        return dwarf.deathTime <= 0 ? 1 : 1 - Mth.clamp((dwarf.deathTime - 1 + partialTick) / DEATH_TICKS, 0, 1);
    }

    @Override
    public ResourceLocation getTextureLocation(WhiteDwarf dwarf) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(WhiteDwarf dwarf, BlockPos pos) {
        return 15;
    }

    @Override
    protected float getFlipDegrees(WhiteDwarf dwarf) {
        return 0;
    }

    /** Elle ne se tourne pas vers ou elle va : son anneau garde son inclinaison. */
    @Override
    protected void setupRotations(WhiteDwarf dwarf, PoseStack pose, float bob, float yBodyRot, float partialTick, float scale) {}

    /** Mourante, elle retrecit autour du centre de sa sphere. */
    @Override
    protected void scale(WhiteDwarf dwarf, PoseStack pose, float partialTick) {
        float size = alive(dwarf, partialTick);
        if (size < 1) {
            pose.translate(0, CENTER, 0);
            pose.scale(size, size, size);
            pose.translate(0, -CENTER, 0);
        }
    }

    /** Sa lueur, qui s'eteint avec elle. */
    private static final class Glow extends RenderLayer<WhiteDwarf, DyingStarModel.Dwarf> {
        Glow(RenderLayerParent<WhiteDwarf, DyingStarModel.Dwarf> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, WhiteDwarf dwarf, float limbSwing, float limbSwingAmount,
                float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            if (!dwarf.isInvisible()) {
                getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(GLOW)), LightTexture.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, DyingStarModel.gray(alive(dwarf, partialTick)));
            }
        }
    }
}

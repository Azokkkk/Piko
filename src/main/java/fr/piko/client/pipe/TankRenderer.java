package fr.piko.client.pipe;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.pipe.TankBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.neoforge.fluids.FluidStack;

/** Le liquide du reservoir, visible a travers les vitres, a la hauteur de son niveau ; le gaz d'une bonbonne emplit tout. */
public class TankRenderer implements BlockEntityRenderer<TankBlockEntity> {
    public TankRenderer(BlockEntityRendererProvider.Context context) {}

    /** Hors du monde du joueur (scenes Ponder), la distance a la vraie camera ne veut rien dire : on dessine toujours. */
    @Override
    public boolean shouldRender(TankBlockEntity entity, net.minecraft.world.phys.Vec3 cameraPos) {
        return entity.getLevel() != net.minecraft.client.Minecraft.getInstance().level || BlockEntityRenderer.super.shouldRender(entity, cameraPos);
    }

    @Override
    public void render(TankBlockEntity tank, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        FluidStack fluid = tank.tank().getFluid();
        if (fluid.isEmpty()) {
            return;
        }
        float fill = (float) fluid.getAmount() / tank.capacity();
        FluidBoxes.Look look = FluidBoxes.look(fluid);
        if (tank.gas()) {
            // Un gaz remplit tout le volume : plus il y en a, plus il est dense
            int alpha = (int) ((look.color() >>> 24) * (0.3f + 0.7f * fill));
            look = new FluidBoxes.Look(look.sprite(), alpha << 24 | look.color() & 0xFFFFFF, look.glowing());
            fill = 1;
        }
        FluidBoxes.box(pose, buffers.getBuffer(RenderType.translucent()), look, light,
                1.2f, 1.2f, 1.2f, 14.8f, 1.2f + 13.6f * fill, 14.8f);
    }
}

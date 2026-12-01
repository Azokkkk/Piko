package fr.piko.client.pipe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.pipe.FluidPipeBlockEntity;
import fr.piko.pipe.PipeBlock;
import fr.piko.pipe.PipeSide;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le liquide dans le tube : un noyau qui se remplit par le bas (8 paliers) dans le centre et les bras
 * horizontaux ; une colonne qui s'epaissit dans les bras verticaux.
 */
public class FluidPipeRenderer implements BlockEntityRenderer<FluidPipeBlockEntity> {
    private static final float IN = 5.4f;
    private static final float OUT = 10.6f;

    public FluidPipeRenderer(BlockEntityRendererProvider.Context context) {}

    /** Hors du monde du joueur (scenes Ponder), la distance a la vraie camera ne veut rien dire : on dessine toujours. */
    @Override
    public boolean shouldRender(FluidPipeBlockEntity entity, net.minecraft.world.phys.Vec3 cameraPos) {
        return entity.getLevel() != net.minecraft.client.Minecraft.getInstance().level || BlockEntityRenderer.super.shouldRender(entity, cameraPos);
    }

    @Override
    public void render(FluidPipeBlockEntity pipe, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (pipe.share().isEmpty() || pipe.shownLevel() == 0) {
            return;
        }
        FluidBoxes.Look look = FluidBoxes.look(pipe.share());
        VertexConsumer out = buffers.getBuffer(RenderType.translucent());
        float fill = (float) pipe.shownLevel() / FluidPipeBlockEntity.LEVELS;
        float top = IN + (OUT - IN) * fill;
        float half = (OUT - IN) / 2 * Math.max(0.25f, fill);
        FluidBoxes.box(pose, out, look, light, IN, IN, IN, OUT, top, OUT);
        BlockState state = pipe.getBlockState();
        for (Direction side : Direction.values()) {
            if (state.getValue(PipeBlock.SIDES.get(side)) == PipeSide.NONE) {
                continue;
            }
            switch (side) {
                case NORTH -> FluidBoxes.box(pose, out, look, light, IN, IN, 0, OUT, top, IN);
                case SOUTH -> FluidBoxes.box(pose, out, look, light, IN, IN, OUT, OUT, top, 16);
                case WEST -> FluidBoxes.box(pose, out, look, light, 0, IN, IN, IN, top, OUT);
                case EAST -> FluidBoxes.box(pose, out, look, light, OUT, IN, IN, 16, top, OUT);
                case UP -> FluidBoxes.box(pose, out, look, light, 8 - half, OUT, 8 - half, 8 + half, 16, 8 + half);
                case DOWN -> FluidBoxes.box(pose, out, look, light, 8 - half, 0, 8 - half, 8 + half, IN, 8 + half);
            }
        }
    }
}

package fr.piko.client.forge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.client.pipe.FluidBoxes;
import fr.piko.forge.ForgeControllerBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/** Les metaux fondus empiles dans l'interieur 3x3 de la forge, visibles a travers le verre de forge. */
public class ForgeRenderer implements BlockEntityRenderer<ForgeControllerBlockEntity> {
    public ForgeRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(ForgeControllerBlockEntity forge, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockPos min = forge.interiorMin();
        int capacity = forge.capacity();
        if (min == null || capacity <= 0 || forge.fluids().isEmpty()) {
            return;
        }
        BlockPos origin = forge.getBlockPos();
        float x0 = (min.getX() - origin.getX()) * 16 + 0.1f;
        float z0 = (min.getZ() - origin.getZ()) * 16 + 0.1f;
        float bottom = (min.getY() - origin.getY()) * 16 + 0.05f;
        float fullHeight = forge.height() * 16 - 0.2f;
        VertexConsumer out = buffers.getBuffer(RenderType.translucent());
        for (FluidStack stack : forge.fluids()) {
            float h = fullHeight * stack.getAmount() / capacity;
            FluidBoxes.box(pose, out, FluidBoxes.look(stack), 0xF000F0, x0, bottom, z0, x0 + 47.8f, bottom + h, z0 + 47.8f);
            bottom += h;
        }
    }

    @Override
    public boolean shouldRenderOffScreen(ForgeControllerBlockEntity forge) {
        return true;
    }

    @Override
    public boolean shouldRender(ForgeControllerBlockEntity forge, Vec3 cameraPos) {
        return forge.getLevel() != net.minecraft.client.Minecraft.getInstance().level || BlockEntityRenderer.super.shouldRender(forge, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(ForgeControllerBlockEntity forge) {
        return forge.renderBox();
    }
}

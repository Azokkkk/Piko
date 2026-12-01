package fr.piko.client.forge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.piko.client.pipe.FluidBoxes;
import fr.piko.forge.CastingTableBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Le metal verse sur le plateau de la table de moulage et l'objet coule, pose dessus. */
public class CastingTableRenderer implements BlockEntityRenderer<CastingTableBlockEntity> {
    public CastingTableRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(CastingTableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var fluid = table.tank().getFluid();
        if (!fluid.isEmpty()) {
            float h = 0.3f + 1.7f * fluid.getAmount() / table.tank().getCapacity();
            FluidBoxes.box(pose, buffers.getBuffer(RenderType.translucent()), FluidBoxes.look(fluid), light, 3.5f, 17f, 3.5f, 12.5f, 17f + h, 12.5f);
        }
        ItemStack output = table.output();
        if (!output.isEmpty()) {
            pose.pushPose();
            pose.translate(0.5, 17.6 / 16, 0.5);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(0.5f, 0.5f, 0.5f);
            Minecraft.getInstance().getItemRenderer().renderStatic(output, ItemDisplayContext.FIXED, light, overlay, pose, buffers, table.getLevel(), 0);
            pose.popPose();
        }
    }

    @Override
    public boolean shouldRender(CastingTableBlockEntity table, Vec3 cameraPos) {
        return table.getLevel() != Minecraft.getInstance().level || BlockEntityRenderer.super.shouldRender(table, cameraPos);
    }
}

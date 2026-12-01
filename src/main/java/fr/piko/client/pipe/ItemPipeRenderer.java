package fr.piko.client.pipe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.piko.pipe.ItemPipeBlockEntity;
import fr.piko.pipe.TravellingItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Les objets qui glissent dans le tube : de la face d'entree au centre, puis du centre a la face de sortie. */
public class ItemPipeRenderer implements BlockEntityRenderer<ItemPipeBlockEntity> {
    public ItemPipeRenderer(BlockEntityRendererProvider.Context context) {}

    /** Hors du monde du joueur (scenes Ponder), la distance a la vraie camera ne veut rien dire : on dessine toujours. */
    @Override
    public boolean shouldRender(ItemPipeBlockEntity entity, net.minecraft.world.phys.Vec3 cameraPos) {
        return entity.getLevel() != net.minecraft.client.Minecraft.getInstance().level || BlockEntityRenderer.super.shouldRender(entity, cameraPos);
    }

    @Override
    public void render(ItemPipeBlockEntity pipe, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        renderFilters(pipe, pose, buffers, light, overlay);
        float speed = pipe.tier().itemSpeed();
        long time = pipe.getLevel() == null ? 0 : pipe.getLevel().getGameTime();
        for (TravellingItem item : pipe.items()) {
            float t = Math.min(1, item.progress + speed * partialTick);
            Direction side = t < 0.5f ? item.from : item.to;
            float distance = t < 0.5f ? 0.5f - t : t - 0.5f;
            ItemRenderer renderer = Minecraft.getInstance().getItemRenderer();
            // Le rendu « au sol » reduit les blocs a 1/4 et les objets plats a 1/2 : ~5-6 px dans un tube de 8 px
            boolean block = renderer.getModel(item.stack, pipe.getLevel(), null, 0).isGui3d();
            float scale = block ? 1.3f : 0.75f;
            pose.pushPose();
            pose.translate(0.5 + side.getStepX() * distance, 0.5 + side.getStepY() * distance - (block ? 0.12 : 0.1), 0.5 + side.getStepZ() * distance);
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.YP.rotationDegrees((time + partialTick) * 4 % 360));
            renderer.renderStatic(item.stack, ItemDisplayContext.GROUND, light, overlay, pose, buffers, pipe.getLevel(), 0);
            pose.popPose();
        }
    }

    /** Icone du filtre posee a plat contre chaque cote filtre, tournee vers l'exterieur. */
    private static void renderFilters(ItemPipeBlockEntity pipe, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack icon = null;
        for (Direction side : Direction.values()) {
            if (pipe.filter(side) == null) {
                continue;
            }
            if (icon == null) {
                icon = new ItemStack(fr.piko.registry.PikoItems.PIPE_FILTER.get());
            }
            pose.pushPose();
            pose.translate(0.5 + side.getStepX() * 0.31, 0.5 + side.getStepY() * 0.31, 0.5 + side.getStepZ() * 0.31);
            pose.mulPose(side.getRotation());
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90));
            pose.scale(0.42f, 0.42f, 0.42f);
            Minecraft.getInstance().getItemRenderer().renderStatic(icon, ItemDisplayContext.FIXED, light, overlay, pose, buffers, pipe.getLevel(), 0);
            pose.popPose();
        }
    }
}

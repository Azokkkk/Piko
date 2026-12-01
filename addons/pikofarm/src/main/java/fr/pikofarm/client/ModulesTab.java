package fr.pikofarm.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import fr.piko.api.client.PikoGui;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * L'onglet Modules : la machine et ses modules relies, tels qu'ils sont poses dans le monde, en 3D. Ils tournent seuls (sauf animations
 * reduites) et a la souris. Les blocs sont relus a chaque tick ; l'image ne fait que les dessiner.
 */
final class ModulesTab {
    private final FarmMachineBlockEntity machine;
    private final List<BlockState> states = new ArrayList<>();
    private final List<BlockPos> offsets = new ArrayList<>();
    private float yaw = 35, previousYaw = 35, pitch = 25;
    private boolean dragging;
    private float centerX, centerY, centerZ, extent = 1;
    private Component count = Component.empty();

    ModulesTab(FarmMachineBlockEntity machine) {
        this.machine = machine;
    }

    void tick(boolean visible) {
        previousYaw = yaw;
        if (!visible) {
            return;
        }
        if (!dragging && !FarmClientConfig.reducedAnimations()) {
            yaw += 1.2f;
        }
        Level level = machine.getLevel();
        states.clear();
        offsets.clear();
        if (level == null) {
            return;
        }
        BlockPos origin = machine.getBlockPos();
        states.add(machine.getBlockState());
        offsets.add(BlockPos.ZERO);
        int minX = 0, minY = 0, minZ = 0, maxX = 0, maxY = 0, maxZ = 0;
        for (BlockPos pos : machine.linkedModules()) {
            BlockPos offset = pos.subtract(origin);
            states.add(level.getBlockState(pos));
            offsets.add(offset);
            minX = Math.min(minX, offset.getX());
            minY = Math.min(minY, offset.getY());
            minZ = Math.min(minZ, offset.getZ());
            maxX = Math.max(maxX, offset.getX());
            maxY = Math.max(maxY, offset.getY());
            maxZ = Math.max(maxZ, offset.getZ());
        }
        centerX = (minX + maxX + 1) / 2f;
        centerY = (minY + maxY + 1) / 2f;
        centerZ = (minZ + maxZ + 1) / 2f;
        extent = Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ)) + 1;
        count = Component.translatable("gui.pikofarm.modules.count", offsets.size() - 1);
    }

    void drag(double dx, double dy) {
        dragging = true;
        yaw += (float) dx * 2.5f;
        previousYaw = yaw;
        pitch = Math.max(-10, Math.min(80, pitch + (float) dy * 2.5f));
    }

    void release() {
        dragging = false;
    }

    void render(GuiGraphics g, Font font, int x, int y, int w, int h, float partialTick) {
        PikoGui.field(g, x, y, w, h);
        float scale = Math.min(w, h) * 0.85f / extent;
        float angle = previousYaw + (yaw - previousYaw) * partialTick;
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        g.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y + h / 2f, 150);
        g.pose().scale(scale, -scale, scale);
        g.pose().mulPose(Axis.XP.rotationDegrees(pitch));
        g.pose().mulPose(Axis.YP.rotationDegrees(angle));
        g.pose().translate(-centerX, -centerY, -centerZ);
        Lighting.setupForEntityInInventory();
        for (int i = 0; i < states.size(); i++) {
            BlockPos offset = offsets.get(i);
            g.pose().pushPose();
            g.pose().translate(offset.getX(), offset.getY(), offset.getZ());
            // la baie montre ses cartouches par ses donnees de modele, lues sur le bloc-entite
            BlockPos at = machine.getBlockPos().offset(offset);
            BlockEntity entity = machine.getLevel() == null ? null : machine.getLevel().getBlockEntity(at);
            ModelData data = entity == null ? ModelData.EMPTY : entity.getModelData();
            blocks.renderSingleBlock(states.get(i), g.pose(), g.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, data, null);
            g.pose().popPose();
        }
        g.flush();
        Lighting.setupFor3DItems();
        g.pose().popPose();
        g.disableScissor();
        g.pose().pushPose();
        g.pose().translate(x + 3, y + h - 6, 0);
        g.pose().scale(0.6f, 0.6f, 1);
        g.drawString(font, count, 0, 0, PikoGui.TEXT_DIM, false);
        g.pose().popPose();
    }
}

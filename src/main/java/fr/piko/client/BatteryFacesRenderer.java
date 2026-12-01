package fr.piko.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.piko.Piko;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.energy.FaceMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/**
 * Le mode de chaque face d'une batterie, sur le bloc : un cadre lumineux de sa couleur dans l'ouverture de la carcasse (de 2 a 14 pixels),
 * juste devant le corps (a 1 pixel du bord). Bleu : entree ; orange : sortie ; violet : les deux ; gris : desactivee.
 */
public class BatteryFacesRenderer implements BlockEntityRenderer<BatteryBlockEntity> {
    public static final ResourceLocation TEXTURE = Piko.id("block/battery_face");
    private static final float LO = 2 / 16f, HI = 14 / 16f, INSET = 1 / 16f - 0.002f;
    private static final int FULL_BRIGHT = 0xF000F0;

    public BatteryFacesRenderer(BlockEntityRendererProvider.Context context) {}

    /** Hors du monde du joueur (scenes Ponder), la distance a la vraie camera ne veut rien dire : on dessine toujours. */
    @Override
    public boolean shouldRender(BatteryBlockEntity battery, Vec3 cameraPos) {
        return battery.getLevel() != Minecraft.getInstance().level || BlockEntityRenderer.super.shouldRender(battery, cameraPos);
    }

    @Override
    public void render(BatteryBlockEntity battery, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(TEXTURE);
        VertexConsumer out = buffers.getBuffer(RenderType.translucent());
        PoseStack.Pose last = pose.last();
        for (Direction side : Direction.values()) {
            FaceMode mode = battery.mode(side);
            int color = mode == FaceMode.OFF ? (mode.color() & 0xFFFFFF) | 0x90000000 : mode.color();
            float[][] corners = corners(side);
            float[][] uv = {{sprite.getU0(), sprite.getV0()}, {sprite.getU0(), sprite.getV1()}, {sprite.getU1(), sprite.getV1()},
                    {sprite.getU1(), sprite.getV0()}};
            for (int i = 0; i < 4; i++) {
                out.addVertex(last, corners[i][0], corners[i][1], corners[i][2]).setColor(color).setUv(uv[i][0], uv[i][1])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(mode == FaceMode.OFF ? light : FULL_BRIGHT)
                        .setNormal(last, side.getStepX(), side.getStepY(), side.getStepZ());
            }
        }
    }

    /** Les quatre coins du cadre de la face {@code side}, tournes vers l'exterieur. */
    private static float[][] corners(Direction side) {
        float a = LO, d = HI;
        return switch (side) {
            case DOWN -> new float[][] {{a, INSET, d}, {a, INSET, a}, {d, INSET, a}, {d, INSET, d}};
            case UP -> new float[][] {{a, 1 - INSET, a}, {a, 1 - INSET, d}, {d, 1 - INSET, d}, {d, 1 - INSET, a}};
            case NORTH -> new float[][] {{d, d, INSET}, {d, a, INSET}, {a, a, INSET}, {a, d, INSET}};
            case SOUTH -> new float[][] {{a, d, 1 - INSET}, {a, a, 1 - INSET}, {d, a, 1 - INSET}, {d, d, 1 - INSET}};
            case WEST -> new float[][] {{INSET, d, a}, {INSET, a, a}, {INSET, a, d}, {INSET, d, d}};
            case EAST -> new float[][] {{1 - INSET, d, d}, {1 - INSET, a, d}, {1 - INSET, a, a}, {1 - INSET, d, a}};
        };
    }
}

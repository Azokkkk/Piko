package fr.piko.client.pipe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Dessine des pavés de liquide (texture fixe du liquide, teinte, pleine lumiere pour la lave). */
public final class FluidBoxes {
    private FluidBoxes() {}

    public record Look(TextureAtlasSprite sprite, int color, boolean glowing) {}

    public static Look look(FluidStack fluid) {
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ext.getStillTexture(fluid));
        return new Look(sprite, ext.getTintColor(fluid), fluid.getFluidType().getLightLevel(fluid) > 0);
    }

    /** Pavé en pixels (0-16) ; {@code light} est ignore pour un liquide lumineux. */
    public static void box(PoseStack pose, VertexConsumer out, Look look, int light,
                           float x0, float y0, float z0, float x1, float y1, float z1) {
        int lit = look.glowing() ? 0xF000F0 : light;
        PoseStack.Pose last = pose.last();
        float a = x0 / 16, b = y0 / 16, c = z0 / 16, d = x1 / 16, e = y1 / 16, f = z1 / 16;
        for (Direction side : Direction.values()) {
            float[][] corners = switch (side) {
                case DOWN -> new float[][] {{a, b, f}, {a, b, c}, {d, b, c}, {d, b, f}};
                case UP -> new float[][] {{a, e, c}, {a, e, f}, {d, e, f}, {d, e, c}};
                case NORTH -> new float[][] {{d, e, c}, {d, b, c}, {a, b, c}, {a, e, c}};
                case SOUTH -> new float[][] {{a, e, f}, {a, b, f}, {d, b, f}, {d, e, f}};
                case WEST -> new float[][] {{a, e, c}, {a, b, c}, {a, b, f}, {a, e, f}};
                case EAST -> new float[][] {{d, e, f}, {d, b, f}, {d, b, c}, {d, e, c}};
            };
            float u0 = look.sprite().getU0(), u1 = look.sprite().getU1(), v0 = look.sprite().getV0(), v1 = look.sprite().getV1();
            float[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
            for (int i = 0; i < 4; i++) {
                out.addVertex(last, corners[i][0], corners[i][1], corners[i][2]).setColor(look.color()).setUv(uv[i][0], uv[i][1])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit).setNormal(last, side.getStepX(), side.getStepY(), side.getStepZ());
            }
        }
    }
}

package fr.pikofarm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.piko.api.client.PikoAnimations;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import fr.pikofarm.machine.fabricator.PikoFabricatorBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * Au coeur du fabricateur forme, une sphere doree qui tourne (vue a travers les vitres), plus grosse a mesure du cycle, et six eclats
 * en orbite. Des facettes de couleur sans texture, calculees a chaque image sans allocation, comme les helices de la chambre.
 */
public final class PikoFabricatorRenderer implements BlockEntityRenderer<PikoFabricatorBlockEntity> {
    private static final int STACKS = 8, SLICES = 14, SPARKS = 6;
    private static final float RADIUS = 0.22f, ORBIT = 0.36f, SPARK = 0.025f;

    @Override
    public void render(PikoFabricatorBlockEntity machine, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = machine.getBlockState();
        if (machine.getLevel() == null || !state.getValue(FusionChamberBlock.FORMED)) {
            return;
        }
        boolean lit = state.getOptionalValue(FusionChamberBlock.LIT).orElse(false);
        boolean moving = lit && !FarmClientConfig.reducedAnimations();
        float time = moving ? (machine.getLevel().getGameTime() % 3600) + partialTick : 0;
        float radius = RADIUS * (0.75f + 0.25f * PikoAnimations.ease(machine.shownFraction(partialTick)));
        int alpha = lit ? 220 : 110;
        BlockPos center = machine.center(), origin = machine.getBlockPos();
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        pose.pushPose();
        pose.translate(center.getX() - origin.getX() + 0.5, center.getY() - origin.getY() + 0.5, center.getZ() - origin.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(time * 2));
        Matrix4f m = pose.last().pose();
        for (int i = 0; i < STACKS; i++) {
            float lat0 = -Mth.HALF_PI + Mth.PI * i / STACKS, lat1 = -Mth.HALF_PI + Mth.PI * (i + 1) / STACKS;
            float y0 = Mth.sin(lat0) * radius, y1 = Mth.sin(lat1) * radius;
            float r0 = Mth.cos(lat0) * radius, r1 = Mth.cos(lat1) * radius;
            // de l'or sombre en bas a l'or pale en haut
            float t = (i + 0.5f) / STACKS;
            int red = Math.round(Mth.lerp(t, 0xA8, 0xFF)), green = Math.round(Mth.lerp(t, 0x74, 0xE8)), blue = Math.round(Mth.lerp(t, 0x0C, 0x9A));
            for (int j = 0; j < SLICES; j++) {
                // une facette sur deux plus claire : la sphere se voit tourner
                int shade = j % 2 == 0 ? 0 : 18;
                float lon0 = Mth.TWO_PI * j / SLICES, lon1 = Mth.TWO_PI * (j + 1) / SLICES;
                float c0 = Mth.cos(lon0), s0 = Mth.sin(lon0), c1 = Mth.cos(lon1), s1 = Mth.sin(lon1);
                facet(out, m, c0 * r0, y0, s0 * r0, c1 * r0, y0, s1 * r0, c1 * r1, y1, s1 * r1, c0 * r1, y1, s0 * r1,
                        Math.min(255, red + shade), Math.min(255, green + shade), Math.min(255, blue + shade), alpha);
            }
        }
        for (int k = 0; k < SPARKS; k++) {
            float angle = time * 0.08f + k * Mth.TWO_PI / SPARKS;
            FusionChamberRenderer.cube(out, m, Mth.cos(angle) * ORBIT, Mth.sin(angle * 2) * 0.08f, Mth.sin(angle) * ORBIT, SPARK,
                    0xFF, 0xF0, 0xB0, alpha);
        }
        pose.popPose();
    }

    /** Une facette vue des deux cotes : la sphere se lit de dedans comme de dehors, sans souci du sens des sommets. */
    private static void facet(VertexConsumer out, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy,
                              float cz, float dx, float dy, float dz, int r, int g, int b, int a) {
        FusionChamberRenderer.quad(out, m, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, r, g, b, a);
        FusionChamberRenderer.quad(out, m, ax, ay, az, dx, dy, dz, cx, cy, cz, bx, by, bz, r, g, b, a);
    }

    /** La sphere est au centre du cube, hors du bloc du controleur. */
    @Override
    public AABB getRenderBoundingBox(PikoFabricatorBlockEntity machine) {
        return machine.renderBox();
    }
}

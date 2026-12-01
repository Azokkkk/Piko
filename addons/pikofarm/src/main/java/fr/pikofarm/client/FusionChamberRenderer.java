package fr.pikofarm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.piko.api.client.PikoAnimations;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import fr.pikofarm.machine.chamber.FusionChamberBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * Au coeur de la chambre formee, deux doubles helices (une par ADN, vues a travers les vitres) qui tournent l'une autour de l'autre en se
 * rapprochant a mesure du cycle, et se confondent a la fin : de chaque vitre on les voit separees. Des cubes de couleur sans
 * texture, sans allocation par image, comme l'helice du sequenceur.
 */
public final class FusionChamberRenderer implements BlockEntityRenderer<FusionChamberBlockEntity> {
    private static final int BEADS = 12;
    private static final float BOTTOM = 0.1f, TOP = 0.9f, RADIUS = 0.11f, BEAD = 0.03f, RUNG = 0.016f, SPREAD = 0.2f, TURNS = 1.25f;

    @Override
    public void render(FusionChamberBlockEntity machine, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = machine.getBlockState();
        if (machine.getLevel() == null || !state.getValue(FusionChamberBlock.FORMED)) {
            return;
        }
        boolean lit = state.getOptionalValue(FusionChamberBlock.LIT).orElse(false);
        boolean moving = lit && !FarmClientConfig.reducedAnimations();
        float turn = moving ? ((machine.getLevel().getGameTime() % 360) + partialTick) * 3f : 0;
        float gap = SPREAD * (1 - PikoAnimations.ease(machine.shownFraction(partialTick)));
        int alpha = lit ? 230 : 120;
        BlockPos center = machine.center(), origin = machine.getBlockPos();
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        pose.pushPose();
        pose.translate(center.getX() - origin.getX() + 0.5, center.getY() - origin.getY(), center.getZ() - origin.getZ() + 0.5);
        // le couple tourne lentement sur lui-meme ; immobile, il reste en diagonale pour se voir separe de chaque vitre
        pose.mulPose(Axis.YP.rotationDegrees(moving ? 45 + turn / 4 : 45));
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(gap * side, 0, 0);
            pose.mulPose(Axis.YP.rotationDegrees(turn * side));
            Matrix4f matrix = pose.last().pose();
            int r = side < 0 ? 0xE2 : 0xFF, g = side < 0 ? 0x4F : 0x9A, b = side < 0 ? 0xA6 : 0xD2;
            for (int i = 0; i < BEADS; i++) {
                float along = i / (BEADS - 1f);
                float y = BOTTOM + along * (TOP - BOTTOM);
                float angle = along * Mth.TWO_PI * TURNS;
                float x = Mth.cos(angle) * RADIUS, z = Mth.sin(angle) * RADIUS;
                cube(out, matrix, x, y, z, BEAD, r, g, b, alpha);
                cube(out, matrix, -x, y, -z, BEAD, r, g, b, alpha);
                if (i % 2 == 1) {
                    for (int step = 1; step < 4; step++) {
                        float f = step / 4f;
                        cube(out, matrix, Mth.lerp(f, x, -x), y, Mth.lerp(f, z, -z), RUNG, 0x8F, 0x1F, 0x63, alpha);
                    }
                }
            }
            pose.popPose();
        }
        pose.popPose();
    }

    /** Un cube de cote 2 x {@code half}, centre en (x, y, z), d'une couleur. */
    static void cube(VertexConsumer out, Matrix4f m, float x, float y, float z, float half, int r, int g, int b, int a) {
        float x0 = x - half, x1 = x + half, y0 = y - half, y1 = y + half, z0 = z - half, z1 = z + half;
        quad(out, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, a);
        quad(out, m, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, r, g, b, a);
        quad(out, m, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, r, g, b, a);
        quad(out, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
        quad(out, m, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, a);
        quad(out, m, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, r, g, b, a);
    }

    static void quad(VertexConsumer out, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy,
                             float cz, float dx, float dy, float dz, int r, int g, int b, int a) {
        out.addVertex(m, ax, ay, az).setColor(r, g, b, a);
        out.addVertex(m, bx, by, bz).setColor(r, g, b, a);
        out.addVertex(m, cx, cy, cz).setColor(r, g, b, a);
        out.addVertex(m, dx, dy, dz).setColor(r, g, b, a);
    }

    /** Les helices sont au centre du cube, hors du bloc du controleur. */
    @Override
    public AABB getRenderBoundingBox(FusionChamberBlockEntity machine) {
        return machine.renderBox();
    }
}

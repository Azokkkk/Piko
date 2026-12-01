package fr.pikofarm.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.FarmModularMachineBlock;
import fr.pikofarm.machine.sequencer.SequencerBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * La double helice dans la colonne vitree du sequenceur : deux brins magenta lumineux et leurs barreaux, a la couleur de la qualite
 * de la fiole en cours ; elle tourne quand le sequenceur travaille. Des cubes de couleur sans texture (le rendu des eclairs, qui
 * s'additionne a la lumiere), sans allocation par image.
 */
public final class SequencerRenderer implements BlockEntityRenderer<SequencerBlockEntity> {
    private static final int BEADS = 14;
    private static final float BOTTOM = 15.9f / 16, TOP = 23.1f / 16, RADIUS = 1.5f / 16, BEAD = 0.32f / 16, RUNG = 0.2f / 16;
    private static final float TURNS = 1.5f;

    @Override
    public void render(SequencerBlockEntity machine, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (machine.getLevel() == null || FarmModularMachineBlock.covered(machine.getBlockState())) {
            return;
        }
        boolean lit = machine.getBlockState().getOptionalValue(BlockStateProperties.LIT).orElse(false);
        float turn = lit && !FarmClientConfig.reducedAnimations() ? ((machine.getLevel().getGameTime() % 360) + partialTick) * 4f : 0;
        int quality = DnaVialItem.dna(machine.shown()).map(Dna::quality).orElse(0);
        float t = quality / 100f;
        int rungR = (int) Mth.lerp(t, 0x6E, 0xFF), rungG = (int) Mth.lerp(t, 0x2A, 0xC2), rungB = (int) Mth.lerp(t, 0x4E, 0xE6);
        int alpha = lit ? 230 : 140;
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        Matrix4f matrix = pose.last().pose();
        for (int i = 0; i < BEADS; i++) {
            float along = i / (BEADS - 1f);
            float y = BOTTOM + along * (TOP - BOTTOM);
            float angle = along * Mth.TWO_PI * TURNS;
            float x = Mth.cos(angle) * RADIUS, z = Mth.sin(angle) * RADIUS;
            cube(out, matrix, x, y, z, BEAD, 0xE2, 0x4F, 0xA6, alpha);
            cube(out, matrix, -x, y, -z, BEAD, 0xE2, 0x4F, 0xA6, alpha);
            if (i % 2 == 1) {
                for (int step = 1; step < 4; step++) {
                    float f = step / 4f;
                    cube(out, matrix, Mth.lerp(f, x, -x), y, Mth.lerp(f, z, -z), RUNG, rungR, rungG, rungB, alpha);
                }
            }
        }
        pose.popPose();
    }

    /** Un cube de cote 2 x {@code half}, centre en (x, y, z), d'une couleur. */
    private static void cube(VertexConsumer out, Matrix4f m, float x, float y, float z, float half, int r, int g, int b, int a) {
        float x0 = x - half, x1 = x + half, y0 = y - half, y1 = y + half, z0 = z - half, z1 = z + half;
        quad(out, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, r, g, b, a);
        quad(out, m, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, r, g, b, a);
        quad(out, m, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, r, g, b, a);
        quad(out, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
        quad(out, m, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, r, g, b, a);
        quad(out, m, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, r, g, b, a);
    }

    private static void quad(VertexConsumer out, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy,
                             float cz, float dx, float dy, float dz, int r, int g, int b, int a) {
        out.addVertex(m, ax, ay, az).setColor(r, g, b, a);
        out.addVertex(m, bx, by, bz).setColor(r, g, b, a);
        out.addVertex(m, cx, cy, cz).setColor(r, g, b, a);
        out.addVertex(m, dx, dy, dz).setColor(r, g, b, a);
    }

    /** L'helice depasse du bloc par le haut. */
    @Override
    public AABB getRenderBoundingBox(SequencerBlockEntity machine) {
        return new AABB(machine.getBlockPos()).expandTowards(0, 0.6, 0);
    }
}

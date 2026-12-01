package fr.piko.client.stellaria.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.piko.Piko;
import fr.piko.stellaria.boss.chronarch.Hourglass;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/**
 * Un sablier du rembobinage : deux plateaux d'or et quatre colonnes, le sable d'etoiles qui coule (quatre textures, une toutes les 5 ticks :
 * tickCount / 5 % 4, et leurs lueurs) et le verre, translucide, fele un peu plus a chaque coup. Brise, il penche un peu : le verre laisse
 * place a ses eclats, le sable du haut et le filet disparaissent, le sable se repand sur le plateau. Toujours pleinement eclaire.
 */
public class HourglassRenderer extends EntityRenderer<Hourglass> {
    private static final ResourceLocation[] SAND = frames("hourglass_");
    private static final ResourceLocation[] SAND_GLOW = frames("hourglass_glow_");
    private static final ResourceLocation[] GLASS = {texture("hourglass_glass_0"), texture("hourglass_glass_1"),
            texture("hourglass_glass_2")};
    private static final ResourceLocation GLASS_BROKEN = texture("hourglass_glass_broken");
    /** Brise, il penche de 0,08 radian. */
    private static final float BROKEN_TILT = 0.08f;

    private final ModelPart root;
    private final ModelPart frame, sandTop, stream, sandBottom, spill, glass, shards;

    public HourglassRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.root = context.bakeLayer(ChronarchModel.HOURGLASS_LAYER);
        this.frame = root.getChild("frame");
        this.sandTop = root.getChild("sand_top");
        this.stream = root.getChild("stream");
        this.sandBottom = root.getChild("sand_bottom");
        this.spill = root.getChild("spill");
        this.glass = root.getChild("glass");
        this.shards = root.getChild("shards");
        this.shadowRadius = 0.5f;
    }

    private static ResourceLocation texture(String name) {
        return Piko.id("textures/entity/chronarch/" + name + ".png");
    }

    private static ResourceLocation[] frames(String prefix) {
        ResourceLocation[] frames = new ResourceLocation[ChronarchGeometry.SAND_FRAMES];
        for (int i = 0; i < frames.length; i++) {
            frames[i] = texture(prefix + i);
        }
        return frames;
    }

    /** L'image du sable du moment : une toutes les {@link ChronarchGeometry#SAND_FRAME_TICKS} ticks. */
    private static int frame(Hourglass hourglass) {
        return hourglass.tickCount / ChronarchGeometry.SAND_FRAME_TICKS % ChronarchGeometry.SAND_FRAMES;
    }

    @Override
    public ResourceLocation getTextureLocation(Hourglass hourglass) {
        return SAND[frame(hourglass)];
    }

    @Override
    protected int getBlockLightLevel(Hourglass hourglass, BlockPos pos) {
        return 15;
    }

    @Override
    public void render(Hourglass hourglass, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        boolean broken = hourglass.broken();
        int image = frame(hourglass);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - entityYaw));
        if (broken) {
            pose.mulPose(Axis.ZP.rotation(BROKEN_TILT));
        }
        pose.scale(-1, -1, 1);
        pose.translate(0, -1.501, 0);
        // le cadre et le sable, puis leur lueur ; le verre (ou ses eclats) en dernier, translucide
        frame.visible = sandBottom.visible = true;
        sandTop.visible = stream.visible = !broken;
        spill.visible = broken;
        glass.visible = shards.visible = false;
        root.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(SAND[image])), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        root.render(pose, buffers.getBuffer(RenderType.eyes(SAND_GLOW[image])), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        frame.visible = sandTop.visible = stream.visible = sandBottom.visible = spill.visible = false;
        glass.visible = !broken;
        shards.visible = broken;
        ResourceLocation glassTexture = broken ? GLASS_BROKEN : GLASS[Math.min(hourglass.hits(), GLASS.length - 1)];
        root.render(pose, buffers.getBuffer(RenderType.entityTranslucent(glassTexture)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(hourglass, entityYaw, partialTick, pose, buffers, packedLight);
    }
}

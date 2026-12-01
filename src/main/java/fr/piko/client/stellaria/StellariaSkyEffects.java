package fr.piko.client.stellaria;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import fr.piko.Piko;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Le ciel de Stellaria : une boite a ciel peinte (degrade violet-rose, nebuleuses, etoiles )
 * qui tourne tres lentement, une grosse planete a anneau, une lune et une etoile
 * qui brille. Par-dessus, un ciel vivant : des etoiles qui scintillent, des rubans d'aurore qui ondulent et, toutes
 * les quelques secondes, une etoile filante. Pas de nuages, pas de nuit.
 */
public class StellariaSkyEffects extends DimensionSpecialEffects {
    private static final ResourceLocation SKY = Piko.id("textures/environment/stellaria_sky.png");
    private static final ResourceLocation PLANET = Piko.id("textures/environment/stellaria_planet.png");
    private static final ResourceLocation MOON = Piko.id("textures/environment/stellaria_moon.png");
    private static final ResourceLocation STAR = Piko.id("textures/environment/stellaria_star.png");
    private static final ResourceLocation SPARKLE = Piko.id("textures/particle/stardust_0.png");
    /** Etoiles scintillantes : azimut, elevation, taille, phase, vitesse, couleur (fixes, tirees une fois). */
    private static final int TWINKLES = 140;
    private static final float[][] TWINKLE = new float[TWINKLES][];
    private static final int[] TWINKLE_COLORS = {0xFFFFFF, 0x9FF0FF, 0xFFB8E8, 0xFFE6A0, 0xD8C8FF};
    /** Rubans d'aurore : couleurs le long du ruban (vert d'eau, cyan, violet, rose). */
    private static final int[] AURORA = {0x5CFFB0, 0x5FE0FF, 0xA070FF, 0xFF70C8};
    private static final int METEOR_PERIOD = 140, METEOR_LIFE = 22;

    static {
        java.util.Random random = new java.util.Random(20261103L);
        for (int i = 0; i < TWINKLES; i++) {
            TWINKLE[i] = new float[] {random.nextFloat() * 360, 8 + (float) Math.toDegrees(Math.asin(random.nextFloat() * 0.98)),
                    0.45f + random.nextFloat() * 0.9f, random.nextFloat() * 6.28f, 0.03f + random.nextFloat() * 0.07f,
                    TWINKLE_COLORS[random.nextInt(TWINKLE_COLORS.length)]};
        }
    }
    /** Demi-texel de la planche 3 x 2 (faces de 256 px) : evite de deborder sur la face voisine. */
    private static final float INSET_U = 0.5f / 768, INSET_V = 0.5f / 512;

    public StellariaSkyEffects() {
        super(Float.NaN, false, SkyType.NONE, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        return fogColor;
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack, double camX, double camY, double camZ,
                                Matrix4f modelView, Matrix4f projection) {
        return true;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelView, Camera camera, Matrix4f projection,
                             boolean isFoggy, Runnable setupFog) {
        try {
            return drawSky(ticks, partialTick, modelView);
        } finally {
            // Jamais de teinte qui deborde sur le reste du jeu, meme si le dessin plante
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    /** Dessine le ciel, teinte selon le biome sous la camera. */
    private static boolean drawSky(int ticks, float partialTick, Matrix4f modelView) {
        float time = ticks + partialTick;
        PoseStack pose = new PoseStack();
        pose.mulPose(modelView);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        int tint = StellariaAtmosphereClient.state().skyTint();
        RenderSystem.setShaderColor(((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f, 1);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(time * 0.003f));
        RenderSystem.setShaderTexture(0, SKY);
        for (int face = 0; face < 6; face++) {
            pose.pushPose();
            // Memes rotations que le ciel de l'End : le generateur de texture fait le calcul inverse
            switch (face) {
                case 1 -> pose.mulPose(Axis.XP.rotationDegrees(90));
                case 2 -> pose.mulPose(Axis.XP.rotationDegrees(-90));
                case 3 -> pose.mulPose(Axis.XP.rotationDegrees(180));
                case 4 -> pose.mulPose(Axis.ZP.rotationDegrees(90));
                case 5 -> pose.mulPose(Axis.ZP.rotationDegrees(-90));
                default -> {}
            }
            float u0 = (face % 3) / 3f + INSET_U, u1 = (face % 3 + 1) / 3f - INSET_U;
            float v0 = (face / 3) / 2f + INSET_V, v1 = (face / 3 + 1) / 2f - INSET_V;
            Matrix4f m = pose.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            buffer.addVertex(m, -100, -100, -100).setUv(u0, v0).setColor(-1);
            buffer.addVertex(m, -100, -100, 100).setUv(u0, v1).setColor(-1);
            buffer.addVertex(m, 100, -100, 100).setUv(u1, v1).setColor(-1);
            buffer.addVertex(m, 100, -100, -100).setUv(u1, v0).setColor(-1);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
            pose.popPose();
        }

        // L'etoile brille par addition, puis les astres par-dessus
        RenderSystem.blendFuncSeparate(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE, com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ZERO);
        body(pose, STAR, 150, 62, 16 + 1.5f * (float) Math.sin(time * 0.05), 0);
        RenderSystem.defaultBlendFunc();
        body(pose, PLANET, 35, 22, 34, time * 0.01f);
        body(pose, MOON, 230, 44, 11, 0);
        RenderSystem.blendFuncSeparate(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE, com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ZERO);
        twinkles(pose, time);
        pose.popPose();

        // Aurore et etoiles filantes, en lumiere additive, hors de la rotation du ciel
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        aurora(pose, time, 200, 20, 0.0f);
        aurora(pose, time * 0.8f + 400, 20, 27, 1.7f);
        meteors(pose, time);
        RenderSystem.defaultBlendFunc();

        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        return true;
    }

    /** Etoiles scintillantes : petites etincelles dont l'eclat ondule chacune a son rythme. */
    private static void twinkles(PoseStack pose, float time) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, SPARKLE);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (float[] star : TWINKLE) {
            float glow = 0.5f + 0.5f * (float) Math.sin(time * star[4] + star[3]);
            float alpha = glow * glow;
            if (alpha < 0.05f) {
                continue;
            }
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(star[0]));
            pose.mulPose(Axis.XP.rotationDegrees(90 - star[1]));
            Matrix4f m = pose.last().pose();
            float size = star[2] * (0.75f + 0.35f * glow);
            int color = ((int) (alpha * 255) << 24) | (int) star[5];
            buffer.addVertex(m, -size, 100, -size).setUv(0, 0).setColor(color);
            buffer.addVertex(m, size, 100, -size).setUv(1, 0).setColor(color);
            buffer.addVertex(m, size, 100, size).setUv(1, 1).setColor(color);
            buffer.addVertex(m, -size, 100, size).setUv(0, 1).setColor(color);
            pose.popPose();
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    /**
     * Un ruban d'aurore : une bande qui ondule le long de l'horizon (de {@code from} sur 160 degres d'azimut), vive
     * en bas et fondue vers le haut, dont la couleur glisse du vert d'eau au rose.
     */
    private static void aurora(PoseStack pose, float time, float from, float elevation, float seed) {
        Matrix4f m = pose.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int steps = 48;
        float[] prev = null;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float az = (float) Math.toRadians(from + t * 160);
            float base = elevation + 5 * (float) Math.sin(t * 9 + time * 0.012f + seed) + 2 * (float) Math.sin(t * 23 - time * 0.02f);
            float height = 16 + 8 * (float) Math.sin(t * 5 + time * 0.009f + seed * 2);
            float edge = (float) Math.sin(Math.PI * t);
            // Rideau : de grandes ondes lentes et de fins rayons qui scintillent
            float rays = 0.6f + 0.4f * (float) Math.sin(t * 61 + time * 0.05f + seed * 3);
            float alpha = 0.95f * edge * rays * (0.6f + 0.4f * (float) Math.sin(t * 17 + time * 0.03f + seed));
            float[] bottom = sky(az, base), top = sky(az, base + height);
            int color = blend(AURORA, t);
            float[] cur = {bottom[0], bottom[1], bottom[2], top[0], top[1], top[2], alpha, color};
            if (prev != null) {
                vertex(buffer, m, prev, 0, (int) prev[7], prev[6]);
                vertex(buffer, m, prev, 3, (int) prev[7], 0);
                vertex(buffer, m, cur, 3, color, 0);
                vertex(buffer, m, cur, 0, color, alpha);
            }
            prev = cur;
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    /** Etoiles filantes : une par periode (sauf de temps en temps), une trainee qui file et s'efface. */
    private static void meteors(PoseStack pose, float time) {
        int cycle = (int) (time / METEOR_PERIOD);
        long h = cycle * 0x9E3779B97F4A7C15L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        if ((h & 7) == 0) {
            return;
        }
        float start = cycle * METEOR_PERIOD + (float) ((h >>> 3) % (METEOR_PERIOD - METEOR_LIFE));
        float p = (time - start) / METEOR_LIFE;
        if (p < 0 || p > 1) {
            return;
        }
        float az0 = (float) ((h >>> 12) % 360), el0 = 35 + (float) ((h >>> 22) % 40);
        float dirAz = ((h >>> 30) & 1) == 0 ? 1 : -1;
        float headAz = az0 + dirAz * 38 * p, headEl = el0 - 16 * p;
        float tailAz = headAz - dirAz * 9, tailEl = headEl + 3.8f;
        float[] head = sky((float) Math.toRadians(headAz), headEl), tail = sky((float) Math.toRadians(tailAz), tailEl);
        // Epaisseur perpendiculaire a la trainee, vue depuis la camera (au centre du ciel)
        float dx = head[0] - tail[0], dy = head[1] - tail[1], dz = head[2] - tail[2];
        float nx = dy * head[2] - dz * head[1], ny = dz * head[0] - dx * head[2], nz = dx * head[1] - dy * head[0];
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        float w = 0.35f / len;
        nx *= w;
        ny *= w;
        nz *= w;
        float fade = (float) Math.sin(Math.PI * p);
        Matrix4f m = pose.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        buffer.addVertex(m, head[0] + nx, head[1] + ny, head[2] + nz).setColor(1f, 1f, 1f, fade);
        buffer.addVertex(m, tail[0] + nx * 0.2f, tail[1] + ny * 0.2f, tail[2] + nz * 0.2f).setColor(0.6f, 0.9f, 1f, 0f);
        buffer.addVertex(m, tail[0] - nx * 0.2f, tail[1] - ny * 0.2f, tail[2] - nz * 0.2f).setColor(0.6f, 0.9f, 1f, 0f);
        buffer.addVertex(m, head[0] - nx, head[1] - ny, head[2] - nz).setColor(1f, 1f, 1f, fade);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    /** Point du ciel a 100 blocs : azimut (radians), elevation (degres). */
    private static float[] sky(float azimuth, float elevation) {
        double el = Math.toRadians(elevation);
        return new float[] {(float) (Math.cos(el) * Math.sin(azimuth) * 100), (float) (Math.sin(el) * 100),
                (float) (Math.cos(el) * Math.cos(azimuth) * 100)};
    }

    private static void vertex(BufferBuilder buffer, Matrix4f m, float[] point, int offset, int color, float alpha) {
        buffer.addVertex(m, point[offset], point[offset + 1], point[offset + 2])
                .setColor(((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f, alpha);
    }

    /** Couleur le long d'un degrade de plusieurs teintes (t de 0 a 1). */
    private static int blend(int[] colors, float t) {
        float x = Math.min(0.9999f, Math.max(0, t)) * (colors.length - 1);
        int i = (int) x;
        float f = x - i;
        int a = colors[i], b = colors[i + 1];
        int r = (int) (((a >> 16) & 255) * (1 - f) + ((b >> 16) & 255) * f);
        int g = (int) (((a >> 8) & 255) * (1 - f) + ((b >> 8) & 255) * f);
        int bl = (int) ((a & 255) * (1 - f) + (b & 255) * f);
        return (r << 16) | (g << 8) | bl;
    }

    /** Un astre : quad a 100 blocs, a l'azimut et a l'elevation donnes (degres), tourne sur lui-meme de {@code spin}. */
    private static void body(PoseStack pose, ResourceLocation texture, float azimuth, float elevation, float size, float spin) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(azimuth));
        pose.mulPose(Axis.XP.rotationDegrees(90 - elevation));
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        RenderSystem.setShaderTexture(0, texture);
        Matrix4f m = pose.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(m, -size, 100, -size).setUv(0, 0).setColor(-1);
        buffer.addVertex(m, size, 100, -size).setUv(1, 0).setColor(-1);
        buffer.addVertex(m, size, 100, size).setUv(1, 1).setColor(-1);
        buffer.addVertex(m, -size, 100, size).setUv(0, 1).setColor(-1);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        pose.popPose();
    }
}

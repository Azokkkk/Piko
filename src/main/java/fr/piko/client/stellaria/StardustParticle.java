package fr.piko.client.stellaria;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** Poussiere d'etoiles : une petite etincelle (cyan, rose, or ou lavande) qui derive, scintille et s'eteint. */
public class StardustParticle extends TextureSheetParticle {
    private static final float[][] TINTS = {{0.5f, 0.91f, 1f}, {1f, 0.6f, 0.85f}, {1f, 0.86f, 0.5f}, {0.85f, 0.8f, 1f}};
    private final SpriteSet sprites;
    private final float baseSize, phase;

    StardustParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, 0, 0, 0);
        this.sprites = sprites;
        this.xd = dx + (random.nextDouble() - 0.5) * 0.008;
        this.yd = dy + (random.nextDouble() - 0.5) * 0.008;
        this.zd = dz + (random.nextDouble() - 0.5) * 0.008;
        this.friction = 0.97f;
        this.gravity = 0;
        this.hasPhysics = false;
        this.lifetime = 50 + random.nextInt(50);
        this.baseSize = 0.05f + random.nextFloat() * 0.06f;
        this.quadSize = baseSize;
        this.phase = random.nextFloat() * Mth.TWO_PI;
        float[] tint = TINTS[random.nextInt(TINTS.length)];
        setColor(tint[0], tint[1], tint[2]);
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        setSpriteFromAge(sprites);
        float life = (float) age / lifetime;
        alpha = Math.min(1f, (1f - life) * 2.5f) * (0.65f + 0.35f * Mth.sin(age * 0.45f + phase));
    }

    @Override
    public float getQuadSize(float partialTick) {
        return baseSize * (1f - ((age + partialTick) / lifetime) * 0.4f);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new StardustParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}

package fr.piko.registry;

import fr.piko.Piko;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Particules Piko : la poussiere d'etoiles qui flotte dans l'air de Stellaria. */
public final class PikoParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, Piko.MOD_ID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STARDUST = PARTICLES.register("stardust",
            () -> new SimpleParticleType(false));

    private PikoParticles() {}
}

package fr.piko.registry;

import fr.piko.Piko;
import fr.piko.stellaria.boss.chronarch.StasisEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Effets de Piko : la stase du Chronarque. */
public final class PikoEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Piko.MOD_ID);

    /** La stase : le joueur fige ne marche ni ne saute, et rien ne la soigne ({@link StasisEffect}). */
    public static final DeferredHolder<MobEffect, MobEffect> STASIS = EFFECTS.register("stasis", StasisEffect::new);

    private PikoEffects() {}
}

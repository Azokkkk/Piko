package fr.piko.stellaria;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.stellaria.AstrolabeTarget;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les cibles de Piko dans le registre {@code piko:astrolabe_target}, dans l'ordre de l'enumeration. */
public final class PikoAstrolabeTargets {
    public static final DeferredRegister<AstrolabeTarget> TARGETS = DeferredRegister.create(PikoRegistries.ASTROLABE_TARGET_KEY, Piko.MOD_ID);

    static {
        for (PikoAstrolabeTarget target : PikoAstrolabeTarget.values()) {
            TARGETS.register(target.key().getPath(), target::toTarget);
        }
    }

    private PikoAstrolabeTargets() {}
}

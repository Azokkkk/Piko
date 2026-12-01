package fr.piko.tool;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.infusion.InfusionCombo;
import fr.piko.api.infusion.InfusionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Les impregnations et les combinaisons de Piko dans les registres de l'API, dans l'ordre de leurs enumerations (celui des pages de
 * JEI). Leurs effets restent dans le code de Piko ({@link InfusionEffects}, {@link ChainMining}, les objets).
 */
public final class PikoInfusionTypes {
    public static final DeferredRegister<InfusionType> INFUSIONS = DeferredRegister.create(PikoRegistries.INFUSION_KEY, Piko.MOD_ID);
    public static final DeferredRegister<InfusionCombo> COMBOS = DeferredRegister.create(PikoRegistries.INFUSION_COMBO_KEY, Piko.MOD_ID);

    static {
        for (Infusion infusion : Infusion.values()) {
            INFUSIONS.register(infusion.id(), infusion::toType);
        }
        for (Combo combo : Combo.values()) {
            COMBOS.register(combo.key().getPath(), combo::toCombo);
        }
    }

    private PikoInfusionTypes() {}

    public static void register(IEventBus modBus) {
        INFUSIONS.register(modBus);
        COMBOS.register(modBus);
    }
}

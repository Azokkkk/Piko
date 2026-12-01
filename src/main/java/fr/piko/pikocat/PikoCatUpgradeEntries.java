package fr.piko.pikocat;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.pikocat.PikoCatUpgrade;
import fr.piko.api.pikocat.PikoCatUpgradeEffect;
import fr.piko.registry.PikoItems;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Les cinq emplacements de Piko dans le registre {@code piko:pikocat_upgrade} ({@code piko:claws} a {@code piko:pads}, dans l'ordre de
 * {@link PikoCatUpgrades.Slot}). Leurs effets restent dans le code de Piko ; ils sont sauvegardes, comme avant, par les champs de
 * {@link PikoCatUpgrades}.
 */
public final class PikoCatUpgradeEntries {
    public static final DeferredRegister<PikoCatUpgrade> UPGRADES = DeferredRegister.create(PikoRegistries.PIKOCAT_UPGRADE_KEY, Piko.MOD_ID);

    static {
        for (PikoCatUpgrades.Slot slot : PikoCatUpgrades.Slot.values()) {
            UPGRADES.register(name(slot), () -> new PikoCatUpgrade(items(slot), PikoCatUpgradeEffect.NONE));
        }
    }

    private PikoCatUpgradeEntries() {}

    /** Le nom de l'emplacement, qui est aussi sa cle dans la sauvegarde du chat ({@code claws}, {@code collar}...). */
    public static String name(PikoCatUpgrades.Slot slot) {
        return slot.name().toLowerCase(Locale.ROOT);
    }

    public static ResourceLocation key(PikoCatUpgrades.Slot slot) {
        return Piko.id(name(slot));
    }

    private static List<? extends java.util.function.Supplier<? extends net.minecraft.world.level.ItemLike>> items(PikoCatUpgrades.Slot slot) {
        return switch (slot) {
            case CLAWS -> PikoItems.PIKOCAT_CLAWS;
            case COLLAR -> List.of(PikoItems.PIKOCAT_COLLAR);
            case BELL -> List.of(PikoItems.PIKOCAT_BELL);
            case GOGGLES -> List.of(PikoItems.PIKOCAT_GOGGLES);
            case PADS -> List.of(PikoItems.PIKOCAT_PADS);
        };
    }
}

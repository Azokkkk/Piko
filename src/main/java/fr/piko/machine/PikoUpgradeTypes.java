package fr.piko.machine;

import fr.piko.api.menu.SlotSpec;
import java.util.OptionalInt;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.UpgradeMath;
import fr.piko.api.machine.UpgradeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Les quatre cartes d'amelioration de Piko, rangees dans le registre de l'API piko:upgrade_type. */
public final class PikoUpgradeTypes {
    public static final DeferredRegister<UpgradeType> TYPES = DeferredRegister.create(PikoRegistries.UPGRADE_TYPE_KEY, Piko.MOD_ID);

    public static final DeferredHolder<UpgradeType, UpgradeType> SPEED = TYPES.register("speed",
            () -> new UpgradeType(UpgradeMath.MAX_UPGRADES, OptionalInt.of(SlotSpec.SPEED_UPGRADE_Y)));
    public static final DeferredHolder<UpgradeType, UpgradeType> EFFICIENCY =
            TYPES.register("efficiency", () -> new UpgradeType(UpgradeMath.MAX_UPGRADES, OptionalInt.of(SlotSpec.EFFICIENCY_UPGRADE_Y)));
    public static final DeferredHolder<UpgradeType, UpgradeType> EJECT = TYPES.register("eject", () -> new UpgradeType(1, OptionalInt.of(SlotSpec.EJECT_UPGRADE_Y)));
    public static final DeferredHolder<UpgradeType, UpgradeType> CAPACITY =
            TYPES.register("capacity", () -> new UpgradeType(UpgradeMath.MAX_CAPACITY_UPGRADES, OptionalInt.of(SlotSpec.CAPACITY_UPGRADE_Y)));

    private PikoUpgradeTypes() {}
}

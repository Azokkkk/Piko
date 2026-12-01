package fr.piko.armor;

import java.util.Arrays;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * Les modules de l'armure Nova. slot null = s'installe sur n'importe quelle piece.
 * energyPerTick : consommation de base quand le module travaille (par niveau pour vitesse et protection).
 */
public enum ModuleType {
    NIGHT_VISION("night_vision", EquipmentSlot.HEAD, 1, 2, 0xFF3FF0FF),
    WATER_BREATHING("water_breathing", EquipmentSlot.HEAD, 1, 5, 0xFF4F8FFF),
    HUD("hud", EquipmentSlot.HEAD, 1, 0, 0xFF7DFFDF),
    ORE_SCANNER("ore_scanner", EquipmentSlot.HEAD, 1, 0, 0xFFFFD34F),
    FLIGHT("flight", EquipmentSlot.CHEST, 1, 40, 0xFFFFFFFF),
    ENERGY_SHIELD("energy_shield", EquipmentSlot.CHEST, 3, 0, 0xFFFF4FD8),
    MAGNET("magnet", EquipmentSlot.CHEST, 1, 5, 0xFFFF5F5F),
    SPEED("speed", EquipmentSlot.LEGS, 3, 4, 0xFF3FF0FF),
    HUNGERLESS_SPRINT("hungerless_sprint", EquipmentSlot.LEGS, 1, 3, 0xFFFFA04F),
    JUMP_BOOST("jump_boost", EquipmentSlot.FEET, 3, 0, 0xFF7DFF6A),
    FALL_PROTECTION("fall_protection", EquipmentSlot.FEET, 1, 0, 0xFFE0E0FF),
    STEP_ASSIST("step_assist", EquipmentSlot.FEET, 1, 1, 0xFFB0B8C8),
    PROTECTION("protection", null, 3, 1, 0xFF9F8CF0),
    SOLAR_CHARGE("solar_charge", null, 1, 0, 0xFFFFE066),
    // Ajoute a la fin : les modules deja installes gardent leur numero
    THRUSTER("thruster", EquipmentSlot.CHEST, 1, 0, 0xFFD8F4FF);

    private final String id;
    @Nullable
    private final EquipmentSlot slot;
    private final int maxLevel;
    private final int energyPerTick;
    private final int color;

    ModuleType(String id, @Nullable EquipmentSlot slot, int maxLevel, int energyPerTick, int color) {
        this.id = id;
        this.slot = slot;
        this.maxLevel = maxLevel;
        this.energyPerTick = energyPerTick;
        this.color = color;
    }

    public String id() {
        return id;
    }

    @Nullable
    public EquipmentSlot slot() {
        return slot;
    }

    public int maxLevel() {
        return maxLevel;
    }

    public int energyPerTick() {
        return energyPerTick;
    }

    /** Couleur du symbole sur l'icone du module et dans le HUD. */
    public int color() {
        return color;
    }

    public boolean fits(EquipmentSlot armorSlot) {
        return slot == null || slot == armorSlot;
    }

    /** Identifiant dans le registre {@code piko:nova_module}. */
    public net.minecraft.resources.ResourceLocation key() {
        return fr.piko.Piko.id(id);
    }

    /** Le cout se multiplie par le niveau : Vitesse et Protection renforcee. */
    public boolean costPerLevel() {
        return this == SPEED || this == PROTECTION;
    }

    /**
     * L'entree du registre. Le cout ne tire que sous l'eau (Respiration aquatique), en vol (Vol) ou en sprint (Vitesse, Sprint sans
     * faim) ; les effets restent dans {@link NovaArmorEffects}.
     */
    fr.piko.api.nova.NovaModule toModule() {
        fr.piko.api.nova.NovaModuleEffect effect = switch (this) {
            case WATER_BREATHING -> new Drawing(net.minecraft.world.entity.player.Player::isUnderWater);
            case FLIGHT -> new Drawing(player -> player.getAbilities().flying);
            case SPEED, HUNGERLESS_SPRINT -> new Drawing(net.minecraft.world.entity.player.Player::isSprinting);
            default -> fr.piko.api.nova.NovaModuleEffect.NONE;
        };
        return new fr.piko.api.nova.NovaModule(slot, maxLevel, energyPerTick, costPerLevel(), color,
                () -> fr.piko.registry.PikoItems.module(this), effect);
    }

    /** Une condition de cout seule. */
    private record Drawing(java.util.function.Predicate<net.minecraft.world.entity.player.Player> when) implements fr.piko.api.nova.NovaModuleEffect {
        @Override
        public boolean drawing(net.minecraft.world.entity.player.Player player) {
            return when.test(player);
        }
    }

    public String translationKey() {
        return "module.piko." + id;
    }

    public static Optional<ModuleType> byId(String id) {
        return Arrays.stream(values()).filter(type -> type.id.equals(id)).findFirst();
    }
}

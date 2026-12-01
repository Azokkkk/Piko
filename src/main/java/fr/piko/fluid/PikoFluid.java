package fr.piko.fluid;

import fr.piko.registry.PikoItems;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Les liquides de Piko : metaux en fusion (fondus a la forge), alliages,
 * et liquides speciaux. {@code celsius} : temperature de fonte (0 pour les liquides speciaux).
 * {@code ingot} / {@code block} : ce que la table de moulage coule (null si rien).
 */
public enum PikoFluid {
    MOLTEN_IRON("molten_iron", 0xFFE8833A, 1100, 12, true, () -> Items.IRON_INGOT, () -> Items.IRON_BLOCK),
    MOLTEN_GOLD("molten_gold", 0xFFFFD23A, 900, 12, true, () -> Items.GOLD_INGOT, () -> Items.GOLD_BLOCK),
    MOLTEN_COPPER("molten_copper", 0xFFE07A4A, 900, 12, true, () -> Items.COPPER_INGOT, () -> Items.COPPER_BLOCK),
    MOLTEN_STEEL("molten_steel", 0xFFC9A08A, 1300, 12, true, () -> PikoItems.STEEL_INGOT.get(), () -> PikoItems.STEEL_BLOCK.get()),
    MOLTEN_STELLARITE("molten_stellarite", 0xFF9B5CFF, 1400, 13, true, () -> PikoItems.STELLARITE_INGOT.get(), () -> PikoItems.STELLARITE_BLOCK.get()),
    LIQUID_NEBULA("liquid_nebula", 0xFFFF4FD8, 1600, 14, true, () -> PikoItems.NEBULA_CRYSTAL.get(), null),
    MOLTEN_ORICHALCUM("molten_orichalcum", 0xFFFF9A3C, 1800, 13, true, () -> PikoItems.ORICHALCUM_INGOT.get(), () -> PikoItems.ORICHALCUM_BLOCK.get()),
    MOLTEN_ASTRALITE("molten_astralite", 0xFF7FE8FF, 2200, 15, true, () -> PikoItems.ASTRALITE_SHARD.get(), () -> PikoItems.ASTRALITE_BLOCK.get()),
    MOLTEN_STELLAR_STEEL("molten_stellar_steel", 0xFFB48CFF, 1500, 13, true, () -> PikoItems.STELLAR_STEEL_INGOT.get(), null),
    MOLTEN_NEBULITE("molten_nebulite", 0xFFD24FFF, 1800, 14, true, () -> PikoItems.NEBULITE_INGOT.get(), null),
    MOLTEN_ASTRALIUM("molten_astralium", 0xFFE8F6FF, 2600, 15, true, () -> PikoItems.ASTRALIUM_INGOT.get(), null),
    STELLAR_PLASMA("stellar_plasma", 0xFFFF5FD0, 0, 15, false, null, null),
    ETHER("ether", 0xFFA0FFE8, 0, 8, false, null, null),
    COOLANT("coolant", 0xFF5FD0FF, 0, 0, false, null, null),
    // Eau lourde (distillateur) : l'electrolyseur en tire du deuterium au lieu de l'hydrogene
    HEAVY_WATER("heavy_water", 0xFF2A4FB8, 0, 0, false, null, null),
    // Gaz (chimie stellaire) : sans seau ni bloc, ils circulent dans les tuyaux a gaz
    HYDROGEN("hydrogen", 0xFFD8F4FF, 0, true),
    OXYGEN("oxygen", 0xFF8FC4FF, 0, true),
    STEAM("steam", 0xFFE6E6EE, 0, true),
    NEBULA_GAS("nebula_gas", 0xFFE88CFF, 6, true),
    DEUTERIUM("deuterium", 0xFF7FA0FF, 0, true),
    // Paliers 6 et 7 (a la suite, comme les autres : l'ordre ne compte plus pour les jauges depuis A4a, elles lisent l'identifiant). Pas de bloc a couler : seul le lingot se moule.
    MOLTEN_CELESTIUM("molten_celestium", 0xFF7FD8FF, 2000, 13, true, () -> PikoItems.CELESTIUM_INGOT.get(), null),
    MOLTEN_AURORITE("molten_aurorite", 0xFF6CFFB8, 2400, 14, true, () -> PikoItems.AURORITE_INGOT.get(), null),
    MOLTEN_ARDENT_CELESTIUM("molten_ardent_celestium", 0xFFFF8A5C, 2800, 15, true, () -> PikoItems.ARDENT_CELESTIUM_INGOT.get(), null),
    MOLTEN_AURORIUM("molten_aurorium", 0xFF8CFFD0, 3100, 15, true, () -> PikoItems.AURORIUM_INGOT.get(), null),
    // Essences des boss : les objets de boss y fondent, et elles ne servent qu'aux alliages (rien a mouler)
    GUARDIAN_ESSENCE("guardian_essence", 0xFFB48CFF, 1600, 15, false, null, null),
    ARCHON_ESSENCE("archon_essence", 0xFFFFE08A, 1600, 15, false, null, null),
    // Palier 8 (a la suite) : l'abyssite et l'abyssium se moulent, l'essence du Leviathan ne sert qu'a l'alliage
    MOLTEN_ABYSSITE("molten_abyssite", 0xFF8A6CFF, 2700, 14, true, () -> PikoItems.ABYSSITE_INGOT.get(), null),
    MOLTEN_ABYSSIUM("molten_abyssium", 0xFF5B3FD8, 3400, 15, true, () -> PikoItems.ABYSSIUM_INGOT.get(), null),
    LEVIATHAN_ESSENCE("leviathan_essence", 0xFF4B2C9E, 1600, 15, false, null, null);

    private final String id;
    private final int color;
    private final int celsius;
    private final int light;
    private final boolean molten;
    @Nullable
    private final Supplier<Item> ingot;
    @Nullable
    private final Supplier<Item> block;
    private final boolean gas;

    PikoFluid(String id, int color, int light, boolean gas) {
        this(id, color, 0, light, false, null, null, gas);
    }

    PikoFluid(String id, int color, int celsius, int light, boolean molten, @Nullable Supplier<Item> ingot, @Nullable Supplier<Item> block) {
        this(id, color, celsius, light, molten, ingot, block, false);
    }

    PikoFluid(String id, int color, int celsius, int light, boolean molten, @Nullable Supplier<Item> ingot, @Nullable Supplier<Item> block,
              boolean gas) {
        this.gas = gas;
        this.id = id;
        this.color = color;
        this.celsius = celsius;
        this.light = light;
        this.molten = molten;
        this.ingot = ingot;
        this.block = block;
    }

    public String id() {
        return id;
    }

    public int color() {
        return color;
    }

    /** Temperature de fonte en degres (0 : liquide special). */
    public int celsius() {
        return celsius;
    }

    /** Gaz : sans seau ni bloc, transporte par les tuyaux a gaz. */
    public boolean gas() {
        return gas;
    }

    public int light() {
        return light;
    }

    /** Metal en fusion (texture de lave teintee) plutot que liquide clair. */
    public boolean molten() {
        return molten;
    }

    @Nullable
    public Item ingot() {
        return ingot == null ? null : ingot.get();
    }

    @Nullable
    public Item block() {
        return block == null ? null : block.get();
    }

    /** Les caracteristiques de ce liquide pour la carte piko:fluid_traits (la datagen les ecrit, et Piko y retombe sans entree). */
    public fr.piko.api.fluid.FluidTraits traits() {
        return new fr.piko.api.fluid.FluidTraits(color, celsius, molten, gas, java.util.Optional.ofNullable(ingot()),
                java.util.Optional.ofNullable(block()));
    }
}

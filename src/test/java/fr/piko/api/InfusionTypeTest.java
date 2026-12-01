package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.infusion.InfusionCombo;
import fr.piko.api.infusion.InfusionEffect;
import fr.piko.api.infusion.InfusionTarget;
import fr.piko.api.infusion.InfusionType;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import org.junit.jupiter.api.Test;

/** Les entrees des registres piko:infusion et piko:infusion_combo : ce que le constructeur refuse, et les cles de texte. */
class InfusionTypeTest {
    private static final Supplier<Fluid> FLUID = () -> null;
    private static final Supplier<ItemLike> CATALYST = () -> null;

    @Test
    void needsFluidOrCatalyst() {
        assertThrows(IllegalArgumentException.class,
                () -> new InfusionType(0xFFFFFFFF, InfusionTarget.TOOL, null, 0, null, Map.of(), InfusionEffect.NONE));
        assertThrows(IllegalArgumentException.class,
                () -> new InfusionType(0xFFFFFFFF, InfusionTarget.TOOL, FLUID, 250, CATALYST, Map.of(), InfusionEffect.NONE));
        InfusionType fluid = InfusionType.withFluid(0xFF112233, InfusionTarget.ALL, FLUID, 250);
        assertEquals(250, fluid.amount());
        assertEquals(InfusionEffect.NONE, fluid.effect());
        InfusionType catalyst = InfusionType.withCatalyst(0xFF112233, InfusionTarget.SWORD, CATALYST);
        assertEquals(0, catalyst.amount());
    }

    @Test
    void amountMatchesTheKind() {
        assertThrows(IllegalArgumentException.class, () -> InfusionType.withFluid(0xFFFFFFFF, InfusionTarget.TOOL, FLUID, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new InfusionType(0xFFFFFFFF, InfusionTarget.TOOL, null, 250, CATALYST, Map.of(), InfusionEffect.NONE));
    }

    @Test
    void enchantmentLevelsArePositive() {
        InfusionType base = InfusionType.withCatalyst(0xFFFFFFFF, InfusionTarget.TOOL, CATALYST);
        assertThrows(IllegalArgumentException.class,
                () -> base.enchant(net.minecraft.world.item.enchantment.Enchantments.LOOTING, 0));
        InfusionType looting = base.enchant(net.minecraft.world.item.enchantment.Enchantments.LOOTING, 2);
        assertEquals(2, looting.enchantments().get(net.minecraft.world.item.enchantment.Enchantments.LOOTING));
        assertTrue(base.enchantments().isEmpty(), "enchant rend une copie");
    }

    @Test
    void translationKeys() {
        assertEquals("infusion.piko.celerity", InfusionType.translationKey(PikoApi.id("celerity")));
        assertEquals("combo.exemple.pluie", InfusionCombo.translationKey(ResourceLocation.fromNamespaceAndPath("exemple", "pluie")));
    }

    @Test
    void comboNeedsTwoInfusions() {
        ResourceLocation echo = PikoApi.id("echo");
        ResourceLocation glow = ResourceLocation.fromNamespaceAndPath("exemple", "glow");
        assertThrows(IllegalArgumentException.class, () -> new InfusionCombo(echo, echo, InfusionEffect.NONE));
        InfusionCombo pair = new InfusionCombo(echo, glow, InfusionEffect.NONE);
        assertTrue(pair.active(List.of(glow, PikoApi.id("fortune"), echo)));
        assertFalse(pair.active(List.of(echo)));
    }
}

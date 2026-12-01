package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.machine.UpgradeCard;
import fr.piko.api.machine.UpgradeType;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoItems;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

/** Le registre des cartes d'amelioration : les quatre cartes de Piko et leurs plafonds par case. */
class UpgradeTypeTest {
    private static ResourceKey<UpgradeType> key(String name) {
        return ResourceKey.create(PikoRegistries.UPGRADE_TYPE_KEY, PikoApi.id(name));
    }

    @Test
    void pikoRegistersItsFourCards() {
        Map<String, Integer> limits = PikoRegistries.UPGRADE_TYPES.entrySet().stream()
                .filter(e -> e.getKey().location().getNamespace().equals("piko"))
                .collect(Collectors.toMap(e -> e.getKey().location().getPath(), e -> e.getValue().maxPerSlot()));
        assertEquals(Map.of("speed", 8, "efficiency", 8, "eject", 1, "capacity", 4), limits);
        assertThrows(IllegalArgumentException.class, () -> new UpgradeType(0));
    }

    @Test
    void cardItemsDeclareTheirType() {
        assertEquals(Optional.of(key("speed")), UpgradeCard.typeOf(new ItemStack(PikoItems.SPEED_UPGRADE.get())));
        assertEquals(Optional.of(key("efficiency")), UpgradeCard.typeOf(new ItemStack(PikoItems.EFFICIENCY_UPGRADE.get())));
        assertEquals(Optional.of(key("eject")), UpgradeCard.typeOf(new ItemStack(PikoItems.EJECT_UPGRADE.get())));
        assertEquals(Optional.of(key("capacity")), UpgradeCard.typeOf(new ItemStack(PikoItems.CAPACITY_UPGRADE.get())));
        assertEquals(Optional.empty(), UpgradeCard.typeOf(new ItemStack(Items.STONE)));
        assertEquals(Optional.empty(), UpgradeCard.typeOf(ItemStack.EMPTY));
    }

    @Test
    void pikoCardsKnowTheirPlace() {
        Map<String, Integer> places = PikoRegistries.UPGRADE_TYPES.entrySet().stream()
                .filter(e -> e.getKey().location().getNamespace().equals("piko"))
                .collect(Collectors.toMap(e -> e.getKey().location().getPath(), e -> e.getValue().slotY().orElseThrow()));
        assertEquals(Map.of("speed", 26, "efficiency", 46, "eject", 6, "capacity", 66), places);
    }

    @Test
    void anAddonCardGoesWhereItSays() {
        SlotSpec spec = SlotSpec.upgrade(12, Holder.direct(new UpgradeType(2, OptionalInt.of(86))));
        assertEquals(new SlotSpec(12, 152, 86, SlotSpec.Role.UPGRADE), spec);
    }

    @Test
    void aCardWithoutPlaceSaysSo() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> SlotSpec.upgrade(3, Holder.direct(new UpgradeType(2))));
        assertTrue(error.getMessage().contains("slotY"), error.getMessage());
    }

    @Test
    void aNegativePlaceIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new UpgradeType(1, OptionalInt.of(-1)));
    }
}

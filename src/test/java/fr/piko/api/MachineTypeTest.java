package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.api.machine.MachineFamily;
import fr.piko.api.machine.MachineRecipeKind;
import fr.piko.api.machine.MachineType;
import fr.piko.api.machine.TierMode;
import fr.piko.machine.ProcessingMachineBlock;
import fr.piko.registry.PikoBlockEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.Test;

/** Le registre des types de machine : les sept machines de Piko, valeur par valeur, et le type de bloc-entite qui les accepte toutes. */
class MachineTypeTest {
    private static ResourceKey<MachineRecipeKind> recipe(String name) {
        return ResourceKey.create(PikoRegistries.MACHINE_RECIPE_KIND_KEY, PikoApi.id(name));
    }

    private static ResourceKey<MachineFamily> family(String name) {
        return ResourceKey.create(PikoRegistries.MACHINE_FAMILY_KEY, PikoApi.id(name));
    }

    private static void check(String id, int inputs, Optional<ResourceKey<MachineRecipeKind>> recipe, int energy, int ticks, TierMode tiers,
            String family) {
        MachineType type = PikoRegistries.MACHINE_TYPES.get(PikoApi.id(id));
        assertEquals(new MachineType(inputs, recipe, energy, ticks, tiers, family(family)), type, id);
    }

    @Test
    void pikoRegistersItsSevenTypes() {
        assertEquals(7, PikoRegistries.MACHINE_TYPES.keySet().stream().filter(k -> k.getNamespace().equals("piko")).count());
        check("crusher", 1, Optional.of(recipe("crushing")), 20, 200, TierMode.COLUMNS, "transformation");
        check("purifier", 1, Optional.of(recipe("purifying")), 40, 300, TierMode.COLUMNS, "transformation");
        check("electric_furnace", 1, Optional.empty(), 20, 100, TierMode.COLUMNS, "heat");
        check("alloy_smelter", 2, Optional.of(recipe("alloying")), 30, 200, TierMode.COLUMNS, "heat");
        check("electric_press", 1, Optional.of(recipe("pressing")), 20, 150, TierMode.COLUMNS, "transformation");
        check("circuit_assembler", 3, Optional.of(recipe("circuit_assembly")), 40, 300, TierMode.BATCH, "transformation");
        check("transmuter", 2, Optional.of(recipe("transmuting")), 200, 400, TierMode.COLUMNS, "transformation");
    }

    @Test
    void processingMachineBlockEntityAcceptsEveryProcessingMachineBlock() {
        List<Block> machines = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof ProcessingMachineBlock) {
                machines.add(block);
            }
        }
        assertEquals(7, machines.size());
        for (Block block : machines) {
            assertTrue(PikoBlockEntities.PROCESSING_MACHINE.get().isValid(block.defaultBlockState()), block.toString());
        }
        assertFalse(PikoBlockEntities.PROCESSING_MACHINE.get().isValid(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()));
    }

    @Test
    void invalidTypeRejected() {
        ResourceKey<MachineFamily> heat = family("heat");
        assertThrows(IllegalArgumentException.class, () -> new MachineType(0, Optional.empty(), 20, 100, TierMode.COLUMNS, heat));
        assertThrows(IllegalArgumentException.class, () -> new MachineType(4, Optional.empty(), 20, 100, TierMode.COLUMNS, heat));
        assertThrows(IllegalArgumentException.class, () -> new MachineType(1, Optional.empty(), 0, 100, TierMode.COLUMNS, heat));
        assertThrows(IllegalArgumentException.class, () -> new MachineType(1, Optional.empty(), 20, 0, TierMode.COLUMNS, heat));
    }
}

package fr.piko.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.api.PikoRegistries;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Le contenu d'un registre dans l'ordre de ses identifiants numeriques : l'ordre de declaration, et non celui d'une table de hachage. */
class RegistryOrderTest {
    @Test
    void machineRecipeKindsInDeclarationOrder() {
        assertEquals(List.of("crushing", "purifying", "pressing", "alloying", "circuit_assembly", "transmuting"),
                RegistryOrder.entries(PikoRegistries.MACHINE_RECIPE_KINDS).stream()
                        .filter(entry -> entry.getKey().location().getNamespace().equals("piko"))
                        .map(entry -> entry.getKey().location().getPath()).toList());
    }
}

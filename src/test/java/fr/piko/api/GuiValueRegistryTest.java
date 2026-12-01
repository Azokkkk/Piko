package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import fr.piko.api.menu.GuiValueSource;
import fr.piko.api.menu.GuiValueType;
import fr.piko.menu.GuiValue;
import fr.piko.menu.SyncedInts;
import java.util.Locale;
import net.minecraft.core.Holder;
import org.junit.jupiter.api.Test;

/** Les valeurs d'ecran synchronisees : une entree de registre par valeur de Piko, transportees par leur identifiant numerique. */
class GuiValueRegistryTest {
    /** Une valeur par identifiant, negative une fois sur deux et au-dela de 16 bits. */
    private static int expected(Holder<GuiValueType> value) {
        int id = PikoRegistries.GUI_VALUES.getId(value.value());
        return (id * 100_003 + 7) * (id % 2 == 0 ? 1 : -1);
    }

    @Test
    void everyPikoValueIsRegistered() {
        assertEquals(56, GuiValue.values().length);
        assertEquals(56, PikoRegistries.GUI_VALUES.keySet().stream().filter(k -> k.getNamespace().equals("piko")).count());
        for (GuiValue value : GuiValue.values()) {
            assertEquals(PikoApi.id(value.name().toLowerCase(Locale.ROOT)), value.token().getId(), value.name());
            assertSame(value, GuiValue.of(value.token().get()), value.name());
        }
    }

    @Test
    void syncedIntsFollowsTheRegistry() {
        GuiValueSource host = GuiValueRegistryTest::expected;
        SyncedInts server = SyncedInts.server(host);
        SyncedInts client = SyncedInts.client();
        assertEquals(PikoRegistries.GUI_VALUES.size() * 2, server.getCount());
        assertEquals(server.getCount(), client.getCount());
        for (int i = 0; i < server.getCount(); i++) {
            client.set(i, server.get(i));
        }
        for (GuiValueType type : PikoRegistries.GUI_VALUES) {
            Holder<GuiValueType> holder = PikoRegistries.GUI_VALUES.wrapAsHolder(type);
            assertEquals(expected(holder), client.value(holder), holder.getRegisteredName());
        }
        assertEquals(expected(GuiValue.PRIORITY.token()), client.value(GuiValue.PRIORITY));
    }
}

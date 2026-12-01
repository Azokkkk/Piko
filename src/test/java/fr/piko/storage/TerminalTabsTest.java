package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.storage.TerminalSort.Types;
import fr.piko.storage.TerminalTabs.Tab;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Le filtre de sortes du terminal : Tout, Objets, Liquides, Chimie, puis un onglet par type de ressource d'addon. */
class TerminalTabsTest {
    private static final ResourceLocation X = ResourceLocation.fromNamespaceAndPath("a", "x");
    private static final ResourceLocation Y = ResourceLocation.fromNamespaceAndPath("b", "y");
    private static final List<ResourceLocation> KINDS = List.of(Y, X); // dans le desordre : le cycle suit l'ordre des identifiants

    private static Tab of(Types types) {
        return new Tab(types, null);
    }

    private static Tab kind(ResourceLocation id) {
        return new Tab(Types.RESOURCES, id);
    }

    @Test
    void cycleVisitsAddonKindsAfterChemicals() {
        Tab tab = TerminalTabs.next(of(Types.CHEMICALS), false, true, KINDS);
        assertEquals(kind(X), tab);
        tab = TerminalTabs.next(tab, false, true, KINDS);
        assertEquals(kind(Y), tab);
        assertEquals(of(Types.ALL), TerminalTabs.next(tab, false, true, KINDS));
    }

    @Test
    void cycleSkipsChemicalsWithoutMekanism() {
        assertEquals(kind(X), TerminalTabs.next(of(Types.FLUIDS), false, false, KINDS));
        assertEquals(of(Types.FLUIDS), TerminalTabs.next(kind(X), true, false, KINDS));
    }

    @Test
    void backwardsFromAllGoesToLastKind() {
        assertEquals(kind(Y), TerminalTabs.next(of(Types.ALL), true, true, KINDS));
    }

    @Test
    void noKindsKeepsTodaysCycle() {
        assertEquals(of(Types.ALL), TerminalTabs.next(of(Types.CHEMICALS), false, true, List.of()));
        assertEquals(of(Types.ITEMS), TerminalTabs.next(of(Types.ALL), false, true, List.of()));
        assertEquals(of(Types.FLUIDS), TerminalTabs.next(of(Types.ALL), true, false, List.of()));
    }

    @Test
    void unknownStoredKindFallsBackToAll() {
        assertEquals(of(Types.ALL), TerminalTabs.resolve(Types.RESOURCES, "c:z", true, List.of(X)));
        assertEquals(of(Types.ALL), TerminalTabs.resolve(Types.RESOURCES, "", true, List.of(X)));
        assertEquals(of(Types.ALL), TerminalTabs.resolve(Types.CHEMICALS, "", false, List.of()));
        assertEquals(kind(X), TerminalTabs.resolve(Types.RESOURCES, "a:x", true, List.of(X)));
        assertEquals(of(Types.FLUIDS), TerminalTabs.resolve(Types.FLUIDS, "a:x", true, List.of(X)));
    }
}

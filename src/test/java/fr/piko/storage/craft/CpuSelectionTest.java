package fr.piko.storage.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.storage.craft.CpuSelection.Health;
import fr.piko.storage.craft.CpuSelection.Mode;
import fr.piko.storage.craft.CpuSelection.Refusals;
import fr.piko.storage.craft.CpuSelection.Requester;
import fr.piko.storage.craft.CpuSelection.Unit;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** Le choix de l'unite de calcul, seul : ni monde ni bloc, juste des {@link Unit} dans l'ordre de {@code network.cpus()}. */
class CpuSelectionTest {
    private static Unit u(long capacity, int coprocessors) {
        return new Unit(true, Health.OK, capacity, coprocessors, Mode.ANY);
    }

    /** Les cles de traduction des morceaux d'un texte, dans l'ordre (la langue n'est pas chargee ici) ; les separateurs n'en ont pas. */
    private static List<String> keysOf(Component component) {
        List<String> keys = new ArrayList<>();
        collect(component, keys);
        return keys;
    }

    private static void collect(Component component, List<String> keys) {
        if (component.getContents() instanceof TranslatableContents translatable) {
            keys.add(translatable.getKey());
        }
        component.getSiblings().forEach(sibling -> collect(sibling, keys));
    }

    @Test
    void playerPicksMostCoprocessorsThenSmallest() {
        assertEquals(2, CpuSelection.automatic(List.of(u(65_536, 0), u(4_096, 2), u(1_024, 2)), Requester.PLAYER, 1_000).index());
    }

    @Test
    void automationPicksFewestCoprocessorsThenSmallest() {
        assertEquals(1, CpuSelection.automatic(List.of(u(65_536, 0), u(4_096, 0), u(1_024, 2)), Requester.AUTOMATION, 1_000).index());
    }

    /** Le processeur est une unite de 4 096 sans coprocesseur : il passe devant un petit coeur pour un automatisme, derriere pour un joueur. */
    @Test
    void processorCountsAsZeroAnd4096() {
        Unit processor = u(4_096, 0);
        Unit smallCore = u(1_024, 1);
        assertEquals(0, CpuSelection.automatic(List.of(processor, smallCore), Requester.PLAYER, 2_000).index(), "le coeur est trop petit");
        assertEquals(1, CpuSelection.automatic(List.of(processor, smallCore), Requester.PLAYER, 500).index(), "un joueur prend le coeur a coprocesseur");
        assertEquals(0, CpuSelection.automatic(List.of(processor, smallCore), Requester.AUTOMATION, 500).index(), "un automatisme garde le coeur libre");
    }

    @Test
    void tiesKeepDiscoveryOrder() {
        assertEquals(0, CpuSelection.automatic(List.of(u(4_096, 1), u(4_096, 1)), Requester.PLAYER, 10).index());
        assertEquals(0, CpuSelection.automatic(List.of(u(4_096, 1), u(4_096, 1)), Requester.AUTOMATION, 10).index());
    }

    @Test
    void sortingNeverReordersTheCallersList() {
        List<Unit> units = List.of(u(65_536, 0), u(1_024, 2));
        CpuSelection.automatic(units, Requester.PLAYER, 10);
        assertEquals(List.of(u(65_536, 0), u(1_024, 2)), units);
    }

    @Test
    void modeFiltersOnlyTheAutomaticChoice() {
        List<Unit> units = List.of(new Unit(true, Health.OK, 4_096, 0, Mode.AUTOMATION_ONLY));
        var auto = CpuSelection.automatic(units, Requester.PLAYER, 10);
        assertEquals(-1, auto.index());
        assertEquals(1, auto.refusals().reserved());
        assertEquals(0, CpuSelection.manual(units, 0, 10).index());
    }

    @Test
    void modesAcceptTheRightRequesters() {
        assertTrue(Mode.ANY.accepts(Requester.PLAYER) && Mode.ANY.accepts(Requester.AUTOMATION));
        assertTrue(Mode.PLAYERS_ONLY.accepts(Requester.PLAYER));
        assertFalse(Mode.PLAYERS_ONLY.accepts(Requester.AUTOMATION));
        assertTrue(Mode.AUTOMATION_ONLY.accepts(Requester.AUTOMATION));
        assertFalse(Mode.AUTOMATION_ONLY.accepts(Requester.PLAYER));
    }

    @Test
    void modeCyclesAndReadsItsIdsSafely() {
        assertEquals(Mode.PLAYERS_ONLY, Mode.ANY.next());
        assertEquals(Mode.AUTOMATION_ONLY, Mode.PLAYERS_ONLY.next());
        assertEquals(Mode.ANY, Mode.AUTOMATION_ONLY.next());
        assertEquals(Mode.AUTOMATION_ONLY, Mode.byId(2));
        assertEquals(Mode.ANY, Mode.byId(-3));
        assertEquals(Mode.ANY, Mode.byId(3));
        assertEquals(Mode.PLAYERS_ONLY, Mode.byName("PLAYERS_ONLY"));
        assertEquals(Mode.ANY, Mode.byName("N_IMPORTE"));
    }

    @Test
    void healthKnowsWhatIsInService() {
        assertTrue(Health.OK.inService());
        assertTrue(Health.NO_ENERGY.inService(), "sans energie, le coeur est en service : il refuse seulement les lancements");
        assertFalse(Health.MULTIPLE_CORES.inService());
        assertFalse(Health.CLUSTER_TOO_BIG.inService());
        assertEquals(Health.CLUSTER_TOO_BIG, Health.byId(3));
        assertEquals(Health.OK, Health.byId(42));
        assertEquals(Health.OK, Health.byId(-1));
    }

    /** Un joueur ne prend pas une unite hors service, occupee, sans energie ni trop petite, meme si elle serait la meilleure. */
    @Test
    void candidatesAreInServiceFreePoweredAndBigEnough() {
        List<Unit> units = List.of(
                new Unit(true, Health.MULTIPLE_CORES, 65_536, 9, Mode.ANY),
                new Unit(false, Health.OK, 65_536, 9, Mode.ANY),
                new Unit(true, Health.NO_ENERGY, 65_536, 9, Mode.ANY),
                new Unit(true, Health.OK, 100, 9, Mode.ANY),
                u(4_096, 0));
        var choice = CpuSelection.automatic(units, Requester.PLAYER, 1_000);
        assertEquals(4, choice.index());
        assertEquals(new Refusals(1, 1, 1, 1, 0), choice.refusals());
    }

    @Test
    void refusalsCountEachUnitOnce() {
        List<Unit> units = List.of(
                new Unit(false, Health.CLUSTER_TOO_BIG, 4_096, 0, Mode.ANY), // hors service ET occupee : hors service
                new Unit(false, Health.OK, 4_096, 0, Mode.ANY),
                new Unit(true, Health.NO_ENERGY, 100, 0, Mode.ANY), // sans energie ET trop petite : sans energie
                new Unit(true, Health.OK, 100, 0, Mode.PLAYERS_ONLY)); // trop petite ET reservee : trop petite
        var choice = CpuSelection.automatic(units, Requester.AUTOMATION, 1_000);
        assertEquals(-1, choice.index());
        assertEquals(new Refusals(1, 1, 1, 1, 0), choice.refusals());
    }

    @Test
    void noUnitAtAllRefusesNothing() {
        var choice = CpuSelection.automatic(List.of(), Requester.PLAYER, 10);
        assertEquals(-1, choice.index());
        assertEquals(new Refusals(0, 0, 0, 0, 0), choice.refusals());
    }

    /** Le choix a la main passe outre le mode, pas le reste ; seule l'unite visee est comptee. */
    @Test
    void manualChecksTheChosenUnitOnly() {
        List<Unit> units = List.of(u(4_096, 0), new Unit(false, Health.OK, 4_096, 0, Mode.ANY), new Unit(true, Health.NO_ENERGY, 4_096, 0, Mode.ANY),
                new Unit(true, Health.OK, 100, 0, Mode.ANY), new Unit(true, Health.MULTIPLE_CORES, 4_096, 0, Mode.ANY));
        assertEquals(0, CpuSelection.manual(units, 0, 1_000).index());
        assertEquals(new Refusals(0, 1, 0, 0, 0), CpuSelection.manual(units, 1, 1_000).refusals());
        assertEquals(new Refusals(0, 0, 1, 0, 0), CpuSelection.manual(units, 2, 1_000).refusals());
        assertEquals(new Refusals(0, 0, 0, 1, 0), CpuSelection.manual(units, 3, 1_000).refusals());
        assertEquals(new Refusals(1, 0, 0, 0, 0), CpuSelection.manual(units, 4, 1_000).refusals());
        assertEquals(-1, CpuSelection.manual(units, 4, 1_000).index());
    }

    @Test
    void manualOutOfRangeRefusesWithoutCounting() {
        var choice = CpuSelection.manual(List.of(u(4_096, 0)), 5, 10);
        assertEquals(-1, choice.index());
        assertEquals(new Refusals(0, 0, 0, 0, 0), choice.refusals());
        assertEquals(-1, CpuSelection.manual(List.of(u(4_096, 0)), -1, 10).index());
    }

    @Test
    void explainUsesSingularAndPlural() {
        assertEquals(List.of("gui.piko.craft.cpu.refusal.busy.many", "gui.piko.craft.cpu.refusal.too_small.one", "gui.piko.craft.cpu.refusal.no_energy"),
                keysOf(CpuSelection.explain(new Refusals(0, 2, 1, 1, 0), Requester.PLAYER)));
        assertEquals(List.of("gui.piko.craft.cpu.refusal.reserved_players.one"),
                keysOf(CpuSelection.explain(new Refusals(0, 0, 0, 0, 1), Requester.AUTOMATION)));
        assertEquals(List.of("gui.piko.craft.cpu.refusal.none"), keysOf(CpuSelection.explain(new Refusals(0, 0, 0, 0, 0), Requester.PLAYER)));
    }

    /** Les categories suivent l'ordre de la spec (D8), et la categorie « reservee » depend de qui demande. */
    @Test
    void explainFollowsTheSpecOrderAndNamesWhoTheUnitIsReservedFor() {
        assertEquals(List.of("gui.piko.craft.cpu.refusal.out_of_service", "gui.piko.craft.cpu.refusal.busy.one",
                        "gui.piko.craft.cpu.refusal.too_small.many", "gui.piko.craft.cpu.refusal.no_energy",
                        "gui.piko.craft.cpu.refusal.reserved_automation.many"),
                keysOf(CpuSelection.explain(new Refusals(3, 1, 4, 2, 5), Requester.PLAYER)));
        assertEquals(List.of("gui.piko.craft.cpu.refusal.reserved_players.many"),
                keysOf(CpuSelection.explain(new Refusals(0, 0, 0, 0, 2), Requester.AUTOMATION)));
    }

    /** Chaque categorie porte son compte en argument, et le tout est separe par des virgules. */
    @Test
    void explainCarriesTheCountsAndSeparatesWithCommas() {
        Component text = CpuSelection.explain(new Refusals(0, 2, 0, 0, 1), Requester.PLAYER);
        assertEquals(3, text.getSiblings().size(), "deux categories et un separateur");
        assertEquals(", ", text.getSiblings().get(1).getString());
        assertEquals("2", String.valueOf(((TranslatableContents) text.getSiblings().get(0).getContents()).getArgs()[0]));
        assertEquals("1", String.valueOf(((TranslatableContents) text.getSiblings().get(2).getContents()).getArgs()[0]));
    }
}

package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.storage.TerminalSort.Direction;
import fr.piko.storage.TerminalSort.Key;
import fr.piko.storage.TerminalSort.Order;
import fr.piko.storage.TerminalSort.Types;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** Le tri de la grille des terminaux : quantite (en unites d'AE2), nom, mod, dans les deux sens, et l'ordre fige sous Maj. */
class TerminalSortTest {
    private static final Key COBBLE = new Key("Pierre taillée", "Minecraft", 640, Types.ITEMS);
    private static final Key WATER = new Key("Eau", "Minecraft", 12.5, Types.FLUIDS);
    private static final Key BARK = new Key("Écorce", "Create", 12.5, Types.ITEMS);
    private static final Key DIAMOND = new Key("diamant", "Minecraft", 3, Types.ITEMS);
    private static final Key HYDROGEN = new Key("Hydrogène", "Mekanism", 900, Types.CHEMICALS);
    private static final List<Key> ALL = List.of(COBBLE, WATER, BARK, DIAMOND, HYDROGEN);

    private static List<Key> sorted(Order order, Direction direction) {
        return TerminalSort.sorted(ALL, Function.identity(), order, direction);
    }

    @Test
    void amountDescendingIsTheOldOrderAndTiesGoByName() {
        // 12,5 seaux d'eau et 12,5 ecorces : a egalite, le nom (« Eau » avant « Ecorce »)
        assertEquals(List.of(HYDROGEN, COBBLE, WATER, BARK, DIAMOND), sorted(Order.AMOUNT, Direction.DESCENDING));
    }

    @Test
    void amountAscendingKeepsNamesFromAToZ() {
        assertEquals(List.of(DIAMOND, WATER, BARK, COBBLE, HYDROGEN), sorted(Order.AMOUNT, Direction.ASCENDING));
    }

    @Test
    void namesIgnoreCaseAndAccents() {
        // « diamant » en minuscule et « Ecorce » accentue se rangent comme dans un dictionnaire
        assertEquals(List.of(DIAMOND, WATER, BARK, HYDROGEN, COBBLE), sorted(Order.NAME, Direction.ASCENDING));
        assertEquals(List.of(COBBLE, HYDROGEN, BARK, WATER, DIAMOND), sorted(Order.NAME, Direction.DESCENDING));
    }

    @Test
    void modThenNameFromAToZ() {
        assertEquals(List.of(BARK, HYDROGEN, DIAMOND, WATER, COBBLE), sorted(Order.MOD, Direction.ASCENDING));
        // le sens ne retourne que le mod : dans Minecraft, les noms restent de A a Z
        assertEquals(List.of(DIAMOND, WATER, COBBLE, HYDROGEN, BARK), sorted(Order.MOD, Direction.DESCENDING));
    }

    @Test
    void frozenOrderKeepsEveryPlaceAndAppendsNewcomers() {
        List<String> shown = List.of("a", "b", "c", "d");
        // « b » est parti (Maj + clic l'a vide), « e » est arrive, et le tri voudrait tout retourner
        assertEquals(List.of("a", "c", "d", "e"), TerminalSort.frozen(List.of("e", "d", "c", "a"), shown, s -> s));
    }

    @Test
    void typesSkipChemicalsWithoutMekanism() {
        assertEquals(Types.ALL, Types.FLUIDS.next(false, false));
        assertEquals(Types.CHEMICALS, Types.FLUIDS.next(false, true));
        assertEquals(Types.FLUIDS, Types.ALL.next(true, false));
        assertEquals(Types.CHEMICALS, Types.ALL.next(true, true));
    }

    @Test
    void settingsCycleBothWays() {
        assertEquals(Order.NAME, Order.AMOUNT.next(false));
        assertEquals(Order.MOD, Order.AMOUNT.next(true));
        assertEquals(Direction.ASCENDING, Direction.DESCENDING.next(false));
        assertEquals(Direction.ASCENDING, Direction.DESCENDING.next(true));
        // changer de cle remet son sens naturel : les plus abondants d'abord, les noms et les mods de A a Z
        assertEquals(Direction.DESCENDING, Order.AMOUNT.natural());
        assertEquals(Direction.ASCENDING, Order.NAME.natural());
        assertEquals(Direction.ASCENDING, Order.MOD.natural());
    }

    @org.junit.jupiter.api.Test
    void resourcesShowOnlyInAllAndResources() {
        org.junit.jupiter.api.Assertions.assertTrue(Types.ALL.shows(Types.RESOURCES));
        org.junit.jupiter.api.Assertions.assertTrue(Types.RESOURCES.shows(Types.RESOURCES));
        org.junit.jupiter.api.Assertions.assertFalse(Types.ITEMS.shows(Types.RESOURCES));
        org.junit.jupiter.api.Assertions.assertFalse(Types.RESOURCES.shows(Types.ITEMS));
        // le bouton passe par TerminalTabs : le cycle de l'enumeration saute les ressources
        assertEquals(Types.ALL, Types.CHEMICALS.next(false, true));
    }
}

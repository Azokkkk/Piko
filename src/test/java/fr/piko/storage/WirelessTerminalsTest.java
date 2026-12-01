package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** L'ordre de recherche des terminaux sans fil ({@link WirelessTerminals#searchOrder}) et l'emplacement sur le reseau ({@link TerminalLocator}). */
class WirelessTerminalsTest {
    private static TerminalLocator inv(int slot) {
        return new TerminalLocator.InInventory(slot);
    }

    private static TerminalLocator acc(int slot) {
        return new TerminalLocator.InAccessory(slot);
    }

    /** Accessoires, main principale, seconde main, reste de la barre de gauche a droite, puis les trois rangees : 2 + 1 + 1 + 8 + 27 cases. */
    @Test
    void accessoriesThenHandsThenHotbarThenInventory() {
        List<TerminalLocator> expected = new ArrayList<>(List.of(acc(0), acc(1), inv(3), inv(40), inv(0), inv(1), inv(2)));
        for (int slot = 4; slot < 36; slot++) {
            expected.add(inv(slot));
        }
        List<TerminalLocator> order = WirelessTerminals.searchOrder(3, 2);
        assertEquals(expected, order);
        assertEquals(39, order.size());
        assertEquals(order.size(), new HashSet<>(order).size(), "chaque case une seule fois");
    }

    /** Sans Curios (aucune case d'accessoire), la main principale vient en premier ; la case choisie n'est pas repetee dans la barre. */
    @Test
    void withoutAccessoriesTheMainHandComesFirst() {
        List<TerminalLocator> order = WirelessTerminals.searchOrder(0, 0);
        assertEquals(List.of(inv(0), inv(40), inv(1)), order.subList(0, 3));
        assertEquals(37, order.size());
        assertTrue(order.stream().noneMatch(where -> where instanceof TerminalLocator.InAccessory));
    }

    /** Une case choisie hors de la barre (donnee corrompue) ne casse rien : pas de main principale, toute la barre dans l'ordre. */
    @Test
    void anInvalidSelectedSlotIsSkipped() {
        List<TerminalLocator> order = WirelessTerminals.searchOrder(-1, 0);
        assertEquals(List.of(inv(40), inv(0), inv(1)), order.subList(0, 3));
        assertEquals(37, order.size());
    }

    /** Seules les cases d'inventaire se verrouillent dans le menu ; les cases du menu suivent l'ordre du menu (rangees, puis barre). */
    @Test
    void onlyInventorySlotsAreLocked() {
        assertEquals(17, inv(17).inventorySlot());
        assertEquals(-1, acc(0).inventorySlot());
        assertEquals(27, TerminalMenu.menuSlotOf(0));
        assertEquals(35, TerminalMenu.menuSlotOf(8));
        assertEquals(0, TerminalMenu.menuSlotOf(9));
        assertEquals(26, TerminalMenu.menuSlotOf(35));
        assertEquals(-1, TerminalMenu.menuSlotOf(40));
        assertEquals(-1, TerminalMenu.menuSlotOf(-1));
    }

    /** L'emplacement fait l'aller-retour du reseau sans changer ; une sorte inconnue se lit comme une case d'inventaire. */
    @Test
    void locatorRoundTrips() {
        for (TerminalLocator where : List.of(inv(0), inv(17), inv(40), acc(0), acc(5))) {
            ByteBuf buf = Unpooled.buffer();
            TerminalLocator.STREAM_CODEC.encode(buf, where);
            assertEquals(where, TerminalLocator.STREAM_CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        }
        ByteBuf unknown = Unpooled.buffer();
        unknown.writeByte(7).writeByte(12);
        assertEquals(inv(12), TerminalLocator.STREAM_CODEC.decode(unknown));
    }
}

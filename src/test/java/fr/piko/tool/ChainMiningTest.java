package fr.piko.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Abatteur, Filon, Eboulement : la recherche des blocs a casser suit les blocs relies, et ne depasse jamais son plafond. */
class ChainMiningTest {
    private static Set<BlockPos> line(int length) {
        Set<BlockPos> blocks = new HashSet<>();
        for (int i = 0; i < length; i++) {
            blocks.add(new BlockPos(0, i, 0));
        }
        return blocks;
    }

    @Test
    void connectedStopsAtTheCapIncludingTheOrigin() {
        Set<BlockPos> trunk = line(100);
        List<BlockPos> found = ChainMining.connected(BlockPos.ZERO, trunk::contains, Infusion.FELLER_MAX);
        assertEquals(Infusion.FELLER_MAX - 1, found.size(), "63 buches en plus de celle d'origine");
        assertFalse(found.contains(BlockPos.ZERO), "l'origine n'est pas dans la liste");
        // du plus proche au plus loin : les 63 premieres au-dessus de l'origine
        assertEquals(new BlockPos(0, 1, 0), found.get(0));
        assertEquals(new BlockPos(0, 63, 0), found.get(found.size() - 1));
    }

    @Test
    void connectedFollowsDiagonalsButNotGaps() {
        Set<BlockPos> ore = new HashSet<>(List.of(BlockPos.ZERO, new BlockPos(1, 1, 0), new BlockPos(2, 2, 1), new BlockPos(5, 0, 0)));
        List<BlockPos> found = ChainMining.connected(BlockPos.ZERO, ore::contains, Infusion.VEIN_MAX);
        assertEquals(2, found.size(), "les deux minerais en diagonale, pas celui a 5 blocs : " + found);
        assertFalse(found.contains(new BlockPos(5, 0, 0)));
    }

    @Test
    void connectedOnABlobNeverExceedsTheCap() {
        Set<BlockPos> blob = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(-5, -5, -5, 5, 5, 5)) {
            blob.add(pos.immutable());
        }
        List<BlockPos> found = ChainMining.connected(BlockPos.ZERO, blob::contains, Infusion.VEIN_MAX);
        assertEquals(Infusion.VEIN_MAX - 1, found.size());
        assertEquals(found.size(), new HashSet<>(found).size(), "chaque bloc une seule fois");
        assertTrue(found.subList(0, 26).stream().allMatch(pos -> Math.max(Math.abs(pos.getX()), Math.max(Math.abs(pos.getY()), Math.abs(pos.getZ()))) == 1),
                "les 26 voisins d'abord");
    }

    @Test
    void columnStopsAtTheFirstOtherBlockAndAtTheCap() {
        Set<BlockPos> sand = line(5);
        sand.add(new BlockPos(0, 6, 0)); // au-dessus d'un trou : pas dans la colonne
        assertEquals(4, ChainMining.column(BlockPos.ZERO, sand::contains, Infusion.LANDSLIDE_MAX).size());
        assertEquals(Infusion.LANDSLIDE_MAX - 1, ChainMining.column(BlockPos.ZERO, line(100)::contains, Infusion.LANDSLIDE_MAX).size());
    }

    @Test
    void neighborsAreTheTwentySixAroundFacesFirst() {
        List<BlockPos> neighbors = ChainMining.neighbors(BlockPos.ZERO);
        assertEquals(26, neighbors.size());
        assertEquals(26, new HashSet<>(neighbors).size());
        assertFalse(neighbors.contains(BlockPos.ZERO));
        assertTrue(neighbors.subList(0, 6).stream().allMatch(pos -> pos.distManhattan(BlockPos.ZERO) == 1), "les 6 faces d'abord");
    }
}

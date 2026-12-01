package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Le cycle de tirage des fournisseurs : un tick sur dix chacun, mais pas le meme pour tous. */
class PatternProviderPullTest {
    @Test
    void everyProviderPullsExactlyOnceEveryCycle() {
        for (BlockPos pos : new BlockPos[] {BlockPos.ZERO, new BlockPos(3, 64, -7), new BlockPos(-30_000, -64, 29_999_999)}) {
            for (long start = 0; start < 50; start += 10) {
                int pulls = 0;
                for (long tick = start; tick < start + PatternProviderBlockEntity.PULL_TICKS; tick++) {
                    pulls += PatternProviderBlockEntity.pullsAt(pos, tick) ? 1 : 0;
                }
                assertEquals(1, pulls, "un tirage par cycle de " + PatternProviderBlockEntity.PULL_TICKS + " ticks pour " + pos);
            }
        }
    }

    @Test
    void neighbouringProvidersDoNotAllPullTogether() {
        // une rangee de 20 fournisseurs : ils ne tirent pas tous au meme tick du cycle
        Set<Long> phases = new HashSet<>();
        for (int x = 0; x < 20; x++) {
            long tick = 0;
            while (!PatternProviderBlockEntity.pullsAt(new BlockPos(x, 64, 0), tick)) {
                tick++;
            }
            phases.add(tick);
        }
        assertTrue(phases.size() > 1, "plusieurs ticks du cycle sont utilises : " + phases);
    }
}

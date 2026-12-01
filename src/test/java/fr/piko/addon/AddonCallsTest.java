package fr.piko.addon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class AddonCallsTest {
    // chaque test a sa propre classe de rappel : la cle du journal "une fois" en depend
    private static final class Thrower {}

    private static final class Other {}

    private static final class Linker {}

    @Test
    void runSwallowsRuntimeException() {
        AddonCalls.run(new Thrower(), "run", () -> {
            throw new IllegalStateException("boom");
        });
    }

    @Test
    void runSwallowsLinkageError() {
        AddonCalls.run(new Linker(), "link", () -> {
            throw new NoClassDefFoundError("mekanism/api/Absent");
        });
    }

    @Test
    void runRunsTheCall() {
        AtomicBoolean ran = new AtomicBoolean();
        AddonCalls.run(new Object(), "ran", () -> ran.set(true));
        assertTrue(ran.get());
    }

    @Test
    void getReturnsTheValue() {
        assertEquals(7, AddonCalls.get(new Object(), "value", () -> 7, 0));
    }

    @Test
    void getReturnsTheFallbackOnError() {
        assertEquals(3, AddonCalls.get(new Thrower(), "fallback", () -> {
            throw new IllegalArgumentException("boom");
        }, 3));
    }

    @Test
    void otherErrorsPropagate() {
        assertThrows(AssertionError.class, () -> AddonCalls.run(new Thrower(), "assert", () -> {
            throw new AssertionError("pas une erreur d'addon");
        }));
    }

    @Test
    void warnsOncePerCallbackAndSite() {
        Other callback = new Other();
        Runnable boom = () -> {
            throw new IllegalStateException("boom");
        };
        int before = AddonCalls.warnings();
        AddonCalls.run(callback, "once", boom);
        AddonCalls.run(callback, "once", boom);
        AddonCalls.run(new Other(), "once", boom);
        assertEquals(before + 1, AddonCalls.warnings());
        AddonCalls.run(callback, "elsewhere", boom);
        assertEquals(before + 2, AddonCalls.warnings());
    }
}

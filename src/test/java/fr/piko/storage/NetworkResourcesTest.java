package fr.piko.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.test.SampleResources.Sample;
import fr.piko.test.SampleResources.SampleKind;
import fr.piko.test.SampleResources.TestStore;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** La mise en commun des stockages de ressources d'addon d'un reseau : priorite, ordre, sommes plafonnees, un type a la fois. */
class NetworkResourcesTest {
    private static final SampleKind KIND = new SampleKind();
    private static final SampleKind OTHER = new SampleKind();
    private static final Sample A = new Sample("a");

    @Test
    void insertFillsHighPriorityFirst() {
        TestStore<Sample> low = new TestStore<>(KIND, 10, 0);
        TestStore<Sample> high = new TestStore<>(KIND, 10, 5);
        NetworkResources resources = new NetworkResources(List.of(low, high));
        assertEquals(15, resources.insert(KIND, A, 15, true));
        assertEquals(0, low.used() + high.used(), "la simulation ne change rien");
        assertEquals(15, resources.insert(KIND, A, 15, false));
        assertEquals(10, high.used());
        assertEquals(5, low.used());
    }

    @Test
    void extractTakesFromStoresInOrder() {
        TestStore<Sample> low = new TestStore<>(KIND, 10, 0);
        TestStore<Sample> high = new TestStore<>(KIND, 10, 5);
        NetworkResources resources = new NetworkResources(List.of(low, high));
        resources.insert(KIND, A, 15, false);
        assertEquals(12, resources.extract(KIND, A, 12, false));
        assertEquals(Map.of(A, 3L), resources.contents(KIND));
    }

    @Test
    void contentsMergeAndSaturate() {
        TestStore<Sample> first = new TestStore<>(KIND, Long.MAX_VALUE, 0);
        TestStore<Sample> second = new TestStore<>(KIND, Long.MAX_VALUE, 0);
        first.put(A, Long.MAX_VALUE - 1);
        second.put(A, Long.MAX_VALUE - 1);
        NetworkResources resources = new NetworkResources(List.of(first, second));
        assertEquals(Map.of(A, Long.MAX_VALUE), resources.contents(KIND));
        assertEquals(Long.MAX_VALUE, resources.used(KIND));
        assertEquals(Long.MAX_VALUE, resources.capacity(KIND));
    }

    @Test
    void otherKindsAreIgnored() {
        TestStore<Sample> other = new TestStore<>(OTHER, 10, 9);
        TestStore<Sample> mine = new TestStore<>(KIND, 10, 0);
        NetworkResources resources = new NetworkResources(List.of(other, mine));
        assertEquals(4, resources.insert(KIND, A, 4, false));
        assertEquals(0, other.used());
        assertTrue(resources.contents(OTHER).isEmpty());
        assertEquals(10, resources.capacity(KIND));
    }

    /** Un stockage d'addon fautif : chaque methode marquee leve une exception, ou rend des valeurs nulles. */
    private static final class BrokenStore implements fr.piko.api.storage.ResourceStore<Sample> {
        private final String broken;
        private final TestStore<Sample> inner = new TestStore<>(KIND, 10, 0);

        BrokenStore(String broken) {
            this.broken = broken;
        }

        void put(Sample value, long amount) {
            inner.put(value, amount);
        }

        private void fail(String method) {
            if (broken.equals(method)) {
                throw new IllegalStateException("addon fautif : " + method);
            }
        }

        @Override
        public fr.piko.api.storage.ResourceKind<Sample> kind() {
            fail("kind");
            return inner.kind();
        }

        @Override
        public int priority() {
            fail("priority");
            return 0;
        }

        @Override
        public long insert(Sample value, long amount, boolean simulate) {
            fail("insert");
            return inner.insert(value, amount, simulate);
        }

        @Override
        public long extract(Sample value, long amount, boolean simulate) {
            fail("extract");
            return inner.extract(value, amount, simulate);
        }

        @Override
        public Map<Sample, Long> contents() {
            fail("contents");
            if (broken.equals("nullMap")) {
                return null;
            }
            if (broken.equals("nullEntries")) {
                Map<Sample, Long> out = new java.util.HashMap<>();
                out.put(null, 3L);
                out.put(new Sample("vide"), null);
                out.put(A, 2L);
                return out;
            }
            return inner.contents();
        }

        @Override
        public long used() {
            fail("used");
            return inner.used();
        }

        @Override
        public long capacity() {
            fail("capacity");
            return inner.capacity();
        }
    }

    @Test
    void storeThatFailsOnKindOrPriorityIsLeftOut() {
        TestStore<Sample> good = new TestStore<>(KIND, 10, 0);
        NetworkResources resources = new NetworkResources(List.of(new BrokenStore("kind"), new BrokenStore("priority"), good));
        assertEquals(4, resources.insert(KIND, A, 4, false));
        assertEquals(4, good.used());
        assertEquals(10, resources.capacity(KIND), "les stockages fautifs ne comptent pas");
    }

    @Test
    void failingCallsCountAsNothing() {
        TestStore<Sample> good = new TestStore<>(KIND, 10, 0);
        good.put(A, 5);
        for (String method : List.of("insert", "extract", "contents", "used", "capacity")) {
            BrokenStore broken = new BrokenStore(method);
            broken.put(A, 1);
            NetworkResources resources = new NetworkResources(List.of(broken, good));
            // aucun appel ne leve : le stockage fautif compte pour rien dans l'appel qui echoue
            resources.insert(KIND, A, 1, true);
            resources.extract(KIND, A, 1, true);
            assertTrue(resources.contents(KIND).get(A) >= 5, method);
            assertTrue(resources.used(KIND) >= 5, method);
            assertTrue(resources.capacity(KIND) >= 10, method);
        }
    }

    @Test
    void nullContentsAreIgnored() {
        NetworkResources resources = new NetworkResources(List.of(new BrokenStore("nullMap"), new BrokenStore("nullEntries")));
        assertEquals(Map.of(A, 2L), resources.contents(KIND));
    }
}

package fr.pikofarm.machine.computer;

import fr.piko.api.storage.ResourceKind;
import fr.piko.api.storage.ResourceStore;
import fr.pikofarm.registry.FarmKinds;
import java.util.Map;
import net.minecraft.util.Unit;

/** Les donnees de recherche d'un ordinateur : un seul nombre, jusqu'a un million. */
public final class ResearchDataStore implements ResourceStore<Unit> {
    public static final long CAPACITY = 1_000_000;

    private final Runnable changed;
    private long stored;

    public ResearchDataStore(Runnable changed) {
        this.changed = changed;
    }

    @Override
    public ResourceKind<Unit> kind() {
        return FarmKinds.RESEARCH_DATA.get();
    }

    @Override
    public long insert(Unit value, long amount, boolean simulate) {
        long in = Math.max(0, Math.min(amount, CAPACITY - stored));
        if (!simulate && in > 0) {
            stored += in;
            changed.run();
        }
        return in;
    }

    @Override
    public long extract(Unit value, long amount, boolean simulate) {
        long out = Math.max(0, Math.min(amount, stored));
        if (!simulate && out > 0) {
            stored -= out;
            changed.run();
        }
        return out;
    }

    @Override
    public Map<Unit, Long> contents() {
        return stored > 0 ? Map.of(Unit.INSTANCE, stored) : Map.of();
    }

    @Override
    public long used() {
        return stored;
    }

    @Override
    public long capacity() {
        return CAPACITY;
    }

    void load(long value) {
        stored = Math.max(0, Math.min(CAPACITY, value));
    }
}

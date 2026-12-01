package fr.piko.pikocat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Fiche d'un PikoCat dans le registre : ou il est (monde, epaule, poche), et de quoi le refaire apparaitre. */
class PikoCatRecordTest {
    private static final UUID CAT = UUID.fromString("4b1f5a52-6c33-4a0e-9a3c-2d8f1e0b7c11");
    private static final ResourceKey<net.minecraft.world.level.Level> OVERWORLD =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));

    private static PikoCatRecord world() {
        CompoundTag jobData = new CompoundTag();
        jobData.putInt("rows", 3);
        return new PikoCatRecord(CAT, "Minou", PikoCatState.WORLD, OVERWORLD, new BlockPos(12, 64, -30), true, null,
                PikoCatJobs.COMPANION, jobData);
    }

    @Test
    void worldRecordRoundTrip() {
        PikoCatRecord record = world();
        assertEquals(record, PikoCatRecord.load(record.save()));
    }

    @Test
    void pocketRecordKeepsStoredTag() {
        CompoundTag nbt = new CompoundTag();
        nbt.putString("color", "black");
        PikoCatRecord pocket = world().stored(PikoCatState.POCKET, nbt);
        PikoCatRecord loaded = PikoCatRecord.load(pocket.save());
        assertEquals(PikoCatState.POCKET, loaded.state());
        assertEquals(nbt, loaded.stored());
        assertEquals(pocket, loaded);
        assertNull(loaded.inWorld(OVERWORLD, BlockPos.ZERO, false).stored());
    }

    @Test
    void missingJobIsCompanion() {
        CompoundTag tag = world().save();
        tag.remove("job");
        tag.remove("jobData");
        PikoCatRecord loaded = PikoCatRecord.load(tag);
        assertEquals(PikoCatJobs.COMPANION, loaded.job());
        assertEquals(new CompoundTag(), loaded.jobData());
    }

    @Test
    void unknownStateIsWorld() {
        CompoundTag tag = world().save();
        tag.putString("state", "LUNE");
        assertEquals(PikoCatState.WORLD, PikoCatRecord.load(tag).state());
    }

    @Test
    void formatIsWritten() {
        assertEquals(PikoCatRecord.FORMAT, world().save().getInt("format"));
        assertEquals(1, PikoCatRecord.FORMAT);
    }
}

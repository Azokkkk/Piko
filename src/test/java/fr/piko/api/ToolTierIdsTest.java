package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import fr.piko.api.tool.PikoToolTiers;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Le palier d'un outil se sauvegarde par son identifiant ; l'ancien rang se lit par une table figee. */
class ToolTierIdsTest {
    @Test
    void legacyOrderIsFrozen() {
        assertEquals(List.of("piko:stellarite", "piko:stellar_steel", "piko:nebulite", "piko:orichalcum", "piko:astralium",
                "piko:ardent_celestium", "piko:aurorium", "piko:abyssium"),
                PikoToolTiers.LEGACY_ORDER.stream().map(ResourceLocation::toString).toList());
    }

    @Test
    void ranksAreClamped() {
        assertEquals(PikoToolTiers.STELLARITE, PikoToolTiers.fromLegacyRank(-3));
        assertEquals(PikoToolTiers.ABYSSIUM, PikoToolTiers.fromLegacyRank(42));
        assertEquals(PikoToolTiers.ASTRALIUM, PikoToolTiers.fromLegacyRank(4));
    }

    @Test
    void codecReadsBoth() {
        assertEquals(PikoToolTiers.ASTRALIUM, PikoToolTiers.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive(4)).getOrThrow());
        assertEquals(PikoToolTiers.ABYSSIUM, PikoToolTiers.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("piko:abyssium")).getOrThrow());
    }

    @Test
    void codecWritesTheId() {
        assertEquals(new JsonPrimitive("piko:nebulite"), PikoToolTiers.CODEC.encodeStart(JsonOps.INSTANCE, PikoToolTiers.NEBULITE).getOrThrow());
    }

    @Test
    void unknownIdRoundTrips() {
        var read = PikoToolTiers.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("exemple:futur")).getOrThrow();
        assertEquals(new JsonPrimitive("exemple:futur"), PikoToolTiers.CODEC.encodeStart(JsonOps.INSTANCE, read).getOrThrow());
    }
}

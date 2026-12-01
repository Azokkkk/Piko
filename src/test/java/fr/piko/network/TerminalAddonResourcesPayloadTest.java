package fr.piko.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fr.piko.api.storage.ResourceKind;
import fr.piko.network.TerminalAddonResourcesPayload.Entry;
import fr.piko.network.TerminalAddonResourcesPayload.KindContents;
import fr.piko.test.SampleResources.Sample;
import fr.piko.test.SampleResources.SampleKind;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Le paquet des ressources d'addon du terminal : aller-retour, type inconnu refuse, et au plus MAX_ENTRIES valeurs par type. */
class TerminalAddonResourcesPayloadTest {
    private static final SampleKind KIND = new SampleKind();
    private static final SampleKind EMPTY = new SampleKind();
    private static final ResourceLocation KIND_ID = ResourceLocation.fromNamespaceAndPath("test", "sample");
    private static final ResourceLocation EMPTY_ID = ResourceLocation.fromNamespaceAndPath("test", "empty");
    private static final Map<ResourceLocation, ResourceKind<?>> KINDS = Map.of(KIND_ID, KIND, EMPTY_ID, EMPTY);

    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
    }

    private static StreamCodec<RegistryFriendlyByteBuf, TerminalAddonResourcesPayload> codec(Map<ResourceLocation, ResourceKind<?>> known) {
        Map<ResourceKind<?>, ResourceLocation> ids = new HashMap<>();
        KINDS.forEach((id, kind) -> ids.put(kind, id));
        return TerminalAddonResourcesPayload.codec(known::get, ids::get);
    }

    @Test
    void roundTrip() {
        TerminalAddonResourcesPayload payload = new TerminalAddonResourcesPayload(7, List.of(
                new KindContents(KIND, 30, 100, List.of(new Entry(new Sample("a"), 20), new Entry(new Sample("b"), 10))),
                new KindContents(EMPTY, 0, 50, List.of())));
        RegistryFriendlyByteBuf buf = buffer();
        codec(KINDS).encode(buf, payload);
        assertEquals(payload, codec(KINDS).decode(buf));
    }

    @Test
    void unknownKindIsRejected() {
        TerminalAddonResourcesPayload payload = new TerminalAddonResourcesPayload(7, List.of(new KindContents(KIND, 0, 1, List.of())));
        RegistryFriendlyByteBuf buf = buffer();
        codec(KINDS).encode(buf, payload);
        assertThrows(DecoderException.class, () -> codec(Map.of()).decode(buf));
    }

    @Test
    void entriesAreCapped() {
        Map<Object, Long> many = new HashMap<>();
        for (int i = 0; i < 3000; i++) {
            many.put(new Sample("v" + i), (long) i);
        }
        KindContents contents = KindContents.of(KIND, 1, 2, many);
        assertEquals(TerminalAddonResourcesPayload.MAX_ENTRIES, contents.entries().size());
        assertEquals(new Entry(new Sample("v2999"), 2999), contents.entries().getFirst());
        assertEquals(3000 - TerminalAddonResourcesPayload.MAX_ENTRIES, contents.entries().getLast().amount());
    }
}

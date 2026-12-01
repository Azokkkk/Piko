package fr.piko.network;

import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.storage.ResourceKind;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : les ressources d'addon du reseau ({@code piko:resource_kind}) pour le terminal, un bloc par type dont le reseau a des
 * stockages, au plus {@link #MAX_ENTRIES} valeurs par type, les plus abondantes d'abord. Envoye seulement quand il change.
 */
public record TerminalAddonResourcesPayload(int containerId, List<KindContents> kinds) implements CustomPacketPayload {
    public static final int MAX_ENTRIES = 2048;
    public static final int MAX_KINDS = 256;
    public static final Type<TerminalAddonResourcesPayload> TYPE = new Type<>(Piko.id("terminal_addon_resources"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalAddonResourcesPayload> STREAM_CODEC =
            codec(PikoRegistries.RESOURCE_KINDS::get, PikoRegistries.RESOURCE_KINDS::getKey);

    /** Une valeur d'un type et sa quantite. */
    public record Entry(Object value, long amount) {}

    /** Ce que le reseau tient d'un type : son remplissage et ses valeurs. */
    public record KindContents(ResourceKind<?> kind, long used, long capacity, List<Entry> entries) {
        public KindContents {
            entries = List.copyOf(entries.size() > MAX_ENTRIES ? entries.subList(0, MAX_ENTRIES) : entries);
        }

        /** Les valeurs les plus abondantes d'abord, coupees a {@link #MAX_ENTRIES}. */
        public static KindContents of(ResourceKind<?> kind, long used, long capacity, Map<?, Long> contents) {
            List<Entry> entries = new ArrayList<>(contents.size());
            contents.forEach((value, amount) -> entries.add(new Entry(value, amount)));
            entries.sort(Comparator.comparingLong(Entry::amount).reversed());
            return new KindContents(kind, used, capacity, entries);
        }
    }

    public TerminalAddonResourcesPayload {
        kinds = List.copyOf(kinds.size() > MAX_KINDS ? kinds.subList(0, MAX_KINDS) : kinds);
    }

    /** Le codec, avec la recherche des types par identifiant (le registre synchronise ; une table dans les tests). */
    public static StreamCodec<RegistryFriendlyByteBuf, TerminalAddonResourcesPayload> codec(
            Function<ResourceLocation, ResourceKind<?>> byId, Function<ResourceKind<?>, ResourceLocation> idOf) {
        return StreamCodec.of((buf, payload) -> {
            buf.writeVarInt(payload.containerId());
            buf.writeVarInt(payload.kinds().size());
            for (KindContents contents : payload.kinds()) {
                ResourceLocation id = idOf.apply(contents.kind());
                if (id == null) {
                    throw new IllegalStateException("Type de ressource d'addon non enregistre dans le paquet du terminal");
                }
                ResourceLocation.STREAM_CODEC.encode(buf, id);
                buf.writeVarLong(contents.used());
                buf.writeVarLong(contents.capacity());
                buf.writeVarInt(contents.entries().size());
                for (Entry entry : contents.entries()) {
                    encodeValue(buf, contents.kind(), entry.value());
                    buf.writeVarLong(entry.amount());
                }
            }
        }, buf -> {
            int containerId = buf.readVarInt();
            int kindCount = size(buf.readVarInt(), MAX_KINDS);
            List<KindContents> kinds = new ArrayList<>(kindCount);
            for (int k = 0; k < kindCount; k++) {
                ResourceLocation id = ResourceLocation.STREAM_CODEC.decode(buf);
                ResourceKind<?> kind = byId.apply(id);
                if (kind == null) {
                    // les registres sont synchronises a la connexion : un type inconnu est un paquet faux
                    throw new DecoderException("Type de ressource d'addon inconnu : " + id);
                }
                long used = buf.readVarLong();
                long capacity = buf.readVarLong();
                int entryCount = size(buf.readVarInt(), MAX_ENTRIES);
                List<Entry> entries = new ArrayList<>(entryCount);
                for (int e = 0; e < entryCount; e++) {
                    Object value = kind.streamCodec().decode(buf);
                    entries.add(new Entry(value, buf.readVarLong()));
                }
                kinds.add(new KindContents(kind, used, capacity, entries));
            }
            return new TerminalAddonResourcesPayload(containerId, kinds);
        });
    }

    @SuppressWarnings("unchecked")
    private static <T> void encodeValue(RegistryFriendlyByteBuf buf, ResourceKind<T> kind, Object value) {
        ((StreamCodec<RegistryFriendlyByteBuf, T>) kind.streamCodec()).encode(buf, (T) value);
    }

    private static int size(int size, int max) {
        if (size < 0 || size > max) {
            throw new DecoderException("Paquet des ressources d'addon trop grand : " + size + " (au plus " + max + ")");
        }
        return size;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalAddonResourcesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.terminalAddonResources(payload));
    }
}

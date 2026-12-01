package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.craft.CraftKey;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : ce que le reseau voisin de l'encodeur sait fabriquer. {@code linked} : un bloc du reseau colle a l'encodeur
 * mene a un reseau en ligne ; {@code craftables} : les sorties principales des motifs de ce reseau (objets, liquides et produits chimiques),
 * chacune une fois. L'ecran les marque, et le « + » de JEI les colore.
 * <p>
 * La liste est bornee au decodage a {@link #MAX_CRAFTABLES} : un paquet qui en annonce davantage est refuse avant d'etre lu. Le constructeur
 * coupe ce qui depasse, et le menu passe par {@link #fitting}, qui coupe aussi au poids : le serveur n'envoie jamais un paquet que le client
 * ne decoderait pas (il serait deconnecte). Sur un reseau plus grand, les fabricables au-dela ne sont pas marques.
 */
public record PatternEncoderNetworkPayload(int containerId, boolean linked, List<CraftKey> craftables) implements CustomPacketPayload {
    public static final int MAX_CRAFTABLES = 4096;
    /** Le poids des cles envoyees, au plus : la moitie du Mio d'un paquet vers le client. */
    public static final int MAX_BYTES = 512 * 1024;
    public static final Type<PatternEncoderNetworkPayload> TYPE = new Type<>(Piko.id("pattern_encoder_network"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternEncoderNetworkPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternEncoderNetworkPayload::containerId,
            ByteBufCodecs.BOOL, PatternEncoderNetworkPayload::linked,
            CraftKey.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_CRAFTABLES)), PatternEncoderNetworkPayload::craftables,
            PatternEncoderNetworkPayload::new);

    public PatternEncoderNetworkPayload {
        craftables = List.copyOf(craftables.size() > MAX_CRAFTABLES ? craftables.subList(0, MAX_CRAFTABLES) : craftables);
    }

    /**
     * Le paquet de ces fabricables, coupe a {@link #MAX_CRAFTABLES} cles et a {@link #MAX_BYTES} octets encodes : une cle d'objet peut peser
     * jusqu'a {@link fr.piko.storage.PatternStacks#MAX_BYTES} octets, et 4 096 cles lourdes depasseraient le Mio d'un paquet vers le client.
     */
    public static PatternEncoderNetworkPayload fitting(int containerId, boolean linked, List<CraftKey> craftables, RegistryAccess registries) {
        List<CraftKey> kept = new ArrayList<>(Math.min(craftables.size(), MAX_CRAFTABLES));
        RegistryFriendlyByteBuf scratch = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            for (CraftKey key : craftables) {
                if (kept.size() >= MAX_CRAFTABLES) {
                    break;
                }
                CraftKey.STREAM_CODEC.encode(scratch, key);
                if (scratch.writerIndex() > MAX_BYTES) {
                    break;
                }
                kept.add(key);
            }
        } finally {
            scratch.release();
        }
        return new PatternEncoderNetworkPayload(containerId, linked, kept);
    }

    /** Aucun reseau : rien de marque, l'encodeur marche comme avant. */
    public static PatternEncoderNetworkPayload offline(int containerId) {
        return new PatternEncoderNetworkPayload(containerId, false, List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternEncoderNetworkPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.patternEncoderNetwork(payload));
    }
}

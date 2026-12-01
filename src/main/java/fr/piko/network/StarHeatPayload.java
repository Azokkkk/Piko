package fr.piko.network;

import fr.piko.Piko;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : la chaleur du joueur face a l'Etoile mourante (de 0 a 100), de quoi dessiner sa jauge. Envoye quand elle bouge
 * d'au moins 1 ; {@code active = false} la cache (repos, fin du combat, joueur plus vise).
 */
public record StarHeatPayload(float heat, boolean active) implements CustomPacketPayload {
    public static final Type<StarHeatPayload> TYPE = new Type<>(Piko.id("star_heat"));
    public static final StreamCodec<ByteBuf, StarHeatPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, StarHeatPayload::heat,
            ByteBufCodecs.BOOL, StarHeatPayload::active,
            StarHeatPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StarHeatPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.starHeat(payload));
    }
}

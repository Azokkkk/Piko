package fr.piko.network;

import fr.piko.Piko;
import fr.piko.armor.OreScanner;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> serveur : touche du scanner de minerais. */
public record OreScanPayload() implements CustomPacketPayload {
    public static final OreScanPayload INSTANCE = new OreScanPayload();
    public static final Type<OreScanPayload> TYPE = new Type<>(Piko.id("ore_scan"));
    public static final StreamCodec<ByteBuf, OreScanPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OreScanPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                OreScanner.scan(player);
            }
        });
    }
}

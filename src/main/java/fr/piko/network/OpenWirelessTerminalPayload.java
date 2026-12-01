package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.WirelessTerminals;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> serveur : touche d'ouverture du terminal sans fil. Le serveur cherche le terminal ({@link WirelessTerminals#openByKey}). */
public record OpenWirelessTerminalPayload() implements CustomPacketPayload {
    public static final OpenWirelessTerminalPayload INSTANCE = new OpenWirelessTerminalPayload();
    public static final Type<OpenWirelessTerminalPayload> TYPE = new Type<>(Piko.id("open_wireless_terminal"));
    public static final StreamCodec<ByteBuf, OpenWirelessTerminalPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenWirelessTerminalPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                WirelessTerminals.openByKey(player);
            }
        });
    }
}

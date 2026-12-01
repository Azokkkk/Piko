package fr.piko.network;

import fr.piko.Piko;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Serveur -> client : issue d'un lancement ({@code started}) et le message a montrer au joueur. */
public record CraftLaunchResultPayload(int containerId, boolean started, Component message) implements CustomPacketPayload {
    public static final Type<CraftLaunchResultPayload> TYPE = new Type<>(Piko.id("craft_launch_result"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftLaunchResultPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftLaunchResultPayload::containerId,
            ByteBufCodecs.BOOL, CraftLaunchResultPayload::started,
            ComponentSerialization.TRUSTED_STREAM_CODEC, CraftLaunchResultPayload::message,
            CraftLaunchResultPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftLaunchResultPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.craftLaunchResult(payload));
    }
}

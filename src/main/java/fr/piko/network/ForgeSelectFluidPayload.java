package fr.piko.network;

import fr.piko.Piko;
import fr.piko.forge.ForgeControllerBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> serveur : faire passer une couche de metal en bas de la forge (c'est elle que les drains sortent). */
public record ForgeSelectFluidPayload(BlockPos pos, int index) implements CustomPacketPayload {
    public static final Type<ForgeSelectFluidPayload> TYPE = new Type<>(Piko.id("forge_select_fluid"));
    public static final StreamCodec<ByteBuf, ForgeSelectFluidPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ForgeSelectFluidPayload::pos, ByteBufCodecs.VAR_INT, ForgeSelectFluidPayload::index,
            ForgeSelectFluidPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ForgeSelectFluidPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            var player = context.player();
            if (player.distanceToSqr(payload.pos().getCenter()) <= 64
                    && player.level().getBlockEntity(payload.pos()) instanceof ForgeControllerBlockEntity forge) {
                forge.moveToBottom(payload.index());
            }
        });
    }
}

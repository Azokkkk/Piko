package fr.piko.network;

import fr.piko.Piko;
import fr.piko.api.storage.StoredItem;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Serveur -> client : un morceau des objets du reseau qui ont change (quantite 0 : retire). Voir TerminalItemSync. */
public record TerminalItemsPayload(int containerId, List<StoredItem> changes) implements CustomPacketPayload {
    public static final Type<TerminalItemsPayload> TYPE = new Type<>(Piko.id("terminal_items"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalItemsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalItemsPayload::containerId,
            StoredItem.STREAM_CODEC.apply(ByteBufCodecs.list()), TerminalItemsPayload::changes,
            TerminalItemsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalItemsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.terminalItems(payload));
    }
}

package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.WirelessPick;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : clic molette sur un bloc dont l'objet ({@code picked}, avec ses composants) n'est pas dans l'inventaire, avec un
 * terminal sans fil sur soi. Le serveur le prend dans le stock ou ouvre le plan ({@link WirelessPick#apply}). Une pile vide (client
 * modifie) est lue sans deconnecter, puis ignoree.
 */
public record WirelessPickPayload(ItemStack picked) implements CustomPacketPayload {
    public static final Type<WirelessPickPayload> TYPE = new Type<>(Piko.id("wireless_pick"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WirelessPickPayload> STREAM_CODEC =
            ItemStack.OPTIONAL_STREAM_CODEC.map(WirelessPickPayload::new, WirelessPickPayload::picked);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WirelessPickPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                WirelessPick.apply(player, payload.picked());
            }
        });
    }
}

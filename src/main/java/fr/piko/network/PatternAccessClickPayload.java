package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.PatternAccessMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : un clic sur une case d'un porteur du terminal d'acces. {@code action} vaut {@link #PICKUP} (prendre ou poser le motif
 * du curseur) ou {@link #QUICK_MOVE} (Maj + clic : le motif va dans l'inventaire). Le serveur lit le curseur et le porteur lui-meme : le paquet
 * ne porte aucun objet, et un porteur, une case ou une action inconnus ne font rien.
 */
public record PatternAccessClickPayload(int containerId, int holderId, int slot, int action) implements CustomPacketPayload {
    public static final int PICKUP = 0;
    public static final int QUICK_MOVE = 1;
    public static final Type<PatternAccessClickPayload> TYPE = new Type<>(Piko.id("pattern_access_click"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternAccessClickPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternAccessClickPayload::containerId,
            ByteBufCodecs.VAR_INT, PatternAccessClickPayload::holderId,
            ByteBufCodecs.VAR_INT, PatternAccessClickPayload::slot,
            ByteBufCodecs.VAR_INT, PatternAccessClickPayload::action,
            PatternAccessClickPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternAccessClickPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /** Les gardes de {@link PatternAccessMenu#openFor} (autre menu, autre identifiant, spectateur, trop loin : rien), puis le clic. */
    public static void apply(ServerPlayer player, PatternAccessClickPayload payload) {
        PatternAccessMenu menu = PatternAccessMenu.openFor(player, payload.containerId());
        if (menu != null) {
            menu.clickHolderSlot(payload.holderId(), payload.slot(), payload.action());
        }
    }
}

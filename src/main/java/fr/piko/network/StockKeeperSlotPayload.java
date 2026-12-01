package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.StockKeeperMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : un clic sur la case fantome d'une ligne du mainteneur de stock ({@code action} vaut {@link #LEFT} ou {@link #RIGHT}).
 * Le serveur lit l'objet en main sur son propre menu : le paquet n'en porte aucun, et la main n'est jamais modifiee.
 */
public record StockKeeperSlotPayload(int containerId, int line, int action) implements CustomPacketPayload {
    public static final int LEFT = 0;
    public static final int RIGHT = 1;
    public static final Type<StockKeeperSlotPayload> TYPE = new Type<>(Piko.id("stock_keeper_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StockKeeperSlotPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StockKeeperSlotPayload::containerId,
            ByteBufCodecs.VAR_INT, StockKeeperSlotPayload::line,
            ByteBufCodecs.VAR_INT, StockKeeperSlotPayload::action,
            StockKeeperSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StockKeeperSlotPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Les gardes, puis le clic. Un paquet est ignore, sans rien changer, si le menu ouvert du joueur n'est pas un mainteneur, n'a pas cet
     * identifiant, ou si le joueur est spectateur ou trop loin ({@link StockKeeperMenu#openFor}) ; le menu ignore ensuite une ligne hors de
     * [0, 6) ou une action inconnue ({@link StockKeeperMenu#slotClick}).
     */
    public static void apply(ServerPlayer player, StockKeeperSlotPayload payload) {
        StockKeeperMenu menu = StockKeeperMenu.openFor(player, payload.containerId());
        if (menu != null) {
            menu.slotClick(payload.line(), payload.action());
        }
    }
}

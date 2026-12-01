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
 * Client -> serveur : la quantite saisie pour une ligne du mainteneur de stock, {@link #FIELD_TARGET} (la quantite visee) ou
 * {@link #FIELD_BATCH} (le lot), en unites (mB pour un liquide). Le serveur ne fait confiance a rien : il ramene la quantite dans
 * [1, 1 000 000], et ignore une ligne vide ou hors de [0, 6), ou un autre champ.
 */
public record StockKeeperAmountPayload(int containerId, int line, int field, long amount) implements CustomPacketPayload {
    public static final int FIELD_TARGET = 0;
    public static final int FIELD_BATCH = 1;
    public static final Type<StockKeeperAmountPayload> TYPE = new Type<>(Piko.id("stock_keeper_amount"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StockKeeperAmountPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StockKeeperAmountPayload::containerId,
            ByteBufCodecs.VAR_INT, StockKeeperAmountPayload::line,
            ByteBufCodecs.VAR_INT, StockKeeperAmountPayload::field,
            ByteBufCodecs.VAR_LONG, StockKeeperAmountPayload::amount,
            StockKeeperAmountPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StockKeeperAmountPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Les gardes, puis la quantite. Un paquet est ignore, sans rien changer, si le menu ouvert du joueur n'est pas un mainteneur, n'a pas
     * cet identifiant, ou si le joueur est spectateur ou trop loin ({@link StockKeeperMenu#openFor}) ; le menu ignore ensuite une ligne
     * hors de [0, 6), vide, ou un champ inconnu ({@link StockKeeperMenu#setAmount}).
     */
    public static void apply(ServerPlayer player, StockKeeperAmountPayload payload) {
        StockKeeperMenu menu = StockKeeperMenu.openFor(player, payload.containerId());
        if (menu != null) {
            menu.setAmount(payload.line(), payload.field(), payload.amount());
        }
    }
}

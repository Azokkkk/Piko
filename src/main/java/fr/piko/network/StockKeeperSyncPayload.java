package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.StockKeeperBlockEntity;
import fr.piko.storage.StockKeeperBlockEntity.LineState;
import fr.piko.storage.craft.CraftKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : les six lignes du mainteneur de stock ouvert, avec leur etat. Envoye quand la revision du mainteneur a change, pas
 * a chaque tick. La liste est bornee au decodage : un paquet qui annonce plus de {@link StockKeeperBlockEntity#LINES} lignes est refuse.
 */
public record StockKeeperSyncPayload(int containerId, int revision, List<LineView> lines) implements CustomPacketPayload {
    public static final Type<StockKeeperSyncPayload> TYPE = new Type<>(Piko.id("stock_keeper_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StockKeeperSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StockKeeperSyncPayload::containerId,
            ByteBufCodecs.VAR_INT, StockKeeperSyncPayload::revision,
            LineView.STREAM_CODEC.apply(ByteBufCodecs.list(StockKeeperBlockEntity.LINES)), StockKeeperSyncPayload::lines,
            StockKeeperSyncPayload::new);

    public StockKeeperSyncPayload {
        lines = List.copyOf(lines);
    }

    /**
     * Une ligne telle que l'ecran la montre : la cle (vide si la ligne l'est), la quantite visee, le lot, l'etat (le numero d'un
     * {@link LineState}, lu par {@link #lineState()}), la quantite en cours ou manquante, le detail (le message du lancement, ou le nom de
     * ce qui manque) et l'heure du monde du prochain essai d'une ligne qui recule apres un echec (0 : elle n'attend pas).
     */
    public record LineView(Optional<CraftKey> key, long target, long batch, int state, long count, Component detail, long retryAt) {
        /** Une ligne sans cle : celle que l'ecran montre avant le premier paquet. */
        public static final LineView EMPTY = new LineView(Optional.empty(), 0, 0, LineState.EMPTY.ordinal(), 0, Component.empty());
        public static final StreamCodec<RegistryFriendlyByteBuf, LineView> STREAM_CODEC = NeoForgeStreamCodecs.composite(
                ByteBufCodecs.optional(CraftKey.STREAM_CODEC), LineView::key,
                ByteBufCodecs.VAR_LONG, LineView::target,
                ByteBufCodecs.VAR_LONG, LineView::batch,
                ByteBufCodecs.VAR_INT, LineView::state,
                ByteBufCodecs.VAR_LONG, LineView::count,
                ComponentSerialization.TRUSTED_STREAM_CODEC, LineView::detail,
                ByteBufCodecs.VAR_LONG, LineView::retryAt,
                LineView::new);

        /** Une ligne qui n'attend aucun nouvel essai. */
        public LineView(Optional<CraftKey> key, long target, long batch, int state, long count, Component detail) {
            this(key, target, batch, state, count, detail, 0);
        }

        /** L'etat ; un numero hors bornes (un paquet forge) est {@link LineState#EMPTY}. */
        public LineState lineState() {
            return LineState.byId(state);
        }
    }

    /** Les six lignes du mainteneur, avec leur etat. */
    public static StockKeeperSyncPayload of(int containerId, StockKeeperBlockEntity keeper) {
        List<LineView> lines = new ArrayList<>();
        for (int i = 0; i < StockKeeperBlockEntity.LINES; i++) {
            StockKeeperBlockEntity.Line line = keeper.line(i);
            StockKeeperBlockEntity.LineStatus status = keeper.status(i);
            lines.add(new LineView(Optional.ofNullable(line.key()), line.target(), line.batch(), status.state().ordinal(), status.count(),
                    status.detail(), keeper.retryAt(i)));
        }
        return new StockKeeperSyncPayload(containerId, keeper.revision(), lines);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StockKeeperSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.stockKeeper(payload));
    }
}

package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.craft.CraftKey;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : demande le plan de fabrication de {@code amount} exemplaires de la ressource {@code target}, en objets ou, pour
 * un liquide, en mB (le serveur borne la quantite).
 */
public record CraftPlanRequestPayload(int containerId, CraftKey target, long amount) implements CustomPacketPayload {
    public static final Type<CraftPlanRequestPayload> TYPE = new Type<>(Piko.id("craft_plan_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftPlanRequestPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftPlanRequestPayload::containerId,
            CraftKey.STREAM_CODEC, CraftPlanRequestPayload::target,
            ByteBufCodecs.VAR_LONG, CraftPlanRequestPayload::amount,
            CraftPlanRequestPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftPlanRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Toutes les gardes, puis le plan. Un paquet est ignore, sans rien calculer ni user la cadence, si le joueur est spectateur, si son menu
     * ouvert n'est pas un terminal de cet identifiant ou n'est plus valide (trop loin, bloc casse, terminal sans fil hors de portee ou
     * vide : {@link TerminalMenu#openFor}), ou si la cible est vide (pile ou liquide).
     */
    public static void apply(ServerPlayer player, CraftPlanRequestPayload payload) {
        TerminalMenu menu = TerminalMenu.openFor(player, payload.containerId());
        if (menu != null && !payload.target().isEmpty()) {
            CraftPlanPayload plan = menu.requestPlan(payload.target(), payload.amount());
            if (plan != null) {
                PacketDistributor.sendToPlayer(player, plan);
            }
        }
    }
}

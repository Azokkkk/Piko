package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.TerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> serveur : annule la tache de l'unite de calcul a cette position (ignore si ce n'est pas une unite du reseau du terminal). */
public record CraftCancelPayload(int containerId, BlockPos cpu) implements CustomPacketPayload {
    public static final Type<CraftCancelPayload> TYPE = new Type<>(Piko.id("craft_cancel"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftCancelPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftCancelPayload::containerId,
            BlockPos.STREAM_CODEC, CraftCancelPayload::cpu,
            CraftCancelPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftCancelPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /** Les gardes de {@link TerminalMenu#openFor}, puis l'annulation : un menu d'un autre identifiant, ou qui n'est plus valide, n'annule rien. */
    public static void apply(ServerPlayer player, CraftCancelPayload payload) {
        TerminalMenu menu = TerminalMenu.openFor(player, payload.containerId());
        if (menu != null) {
            menu.cancelCraft(payload.cpu());
        }
    }
}

package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> serveur : l'ecran des taches s'ouvre ({@code watching}) ou se ferme ; le serveur n'envoie les taches que pendant ce temps. */
public record CraftJobsWatchPayload(int containerId, boolean watching) implements CustomPacketPayload {
    public static final Type<CraftJobsWatchPayload> TYPE = new Type<>(Piko.id("craft_jobs_watch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftJobsWatchPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftJobsWatchPayload::containerId,
            ByteBufCodecs.BOOL, CraftJobsWatchPayload::watching,
            CraftJobsWatchPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftJobsWatchPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /** Les gardes de {@link TerminalMenu#openFor}, puis le suivi : un menu d'un autre identifiant, ou qui n'est plus valide, ne suit rien. */
    public static void apply(ServerPlayer player, CraftJobsWatchPayload payload) {
        TerminalMenu menu = TerminalMenu.openFor(player, payload.containerId());
        if (menu != null) {
            menu.watchJobs(payload.watching());
        }
    }
}

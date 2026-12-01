package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingService;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : lance la fabrication de {@code amount} exemplaires de {@code target} (en mB pour un liquide), sur l'unite de calcul
 * choisie ({@code cpu}) ou sur la premiere libre assez grande.
 */
public record CraftLaunchPayload(int containerId, CraftKey target, long amount, Optional<BlockPos> cpu) implements CustomPacketPayload {
    public static final Type<CraftLaunchPayload> TYPE = new Type<>(Piko.id("craft_launch"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CraftLaunchPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CraftLaunchPayload::containerId,
            CraftKey.STREAM_CODEC, CraftLaunchPayload::target,
            ByteBufCodecs.VAR_LONG, CraftLaunchPayload::amount,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), CraftLaunchPayload::cpu,
            CraftLaunchPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CraftLaunchPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Toutes les gardes, puis le lancement. Un paquet est ignore, sans rien lancer, repondre ni user la cadence, si le joueur est
     * spectateur, si son menu ouvert n'est pas un terminal de cet identifiant ou n'est plus valide ({@link TerminalMenu#openFor}), ou si la
     * cible est vide (pile ou liquide).
     */
    public static void apply(ServerPlayer player, CraftLaunchPayload payload) {
        TerminalMenu menu = TerminalMenu.openFor(player, payload.containerId());
        if (menu != null && !payload.target().isEmpty()) {
            CraftingService.Launch launch = menu.launchCraft(payload.target(), payload.amount(), payload.cpu().orElse(null));
            PacketDistributor.sendToPlayer(player, new CraftLaunchResultPayload(payload.containerId(),
                    launch.status() == CraftingService.Status.STARTED, launch.message()));
        }
    }
}

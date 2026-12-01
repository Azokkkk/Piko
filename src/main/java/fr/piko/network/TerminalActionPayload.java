package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> serveur : clic dans la grille du terminal (retirer, deposer...). */
public record TerminalActionPayload(int containerId, int action, ItemStack template) implements CustomPacketPayload {
    public static final Type<TerminalActionPayload> TYPE = new Type<>(Piko.id("terminal_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalActionPayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalActionPayload::action,
            ItemStack.OPTIONAL_STREAM_CODEC, TerminalActionPayload::template,
            TerminalActionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Les gardes de {@link TerminalMenu#openFor} (autre menu, autre identifiant, spectateur, trop loin ; terminal sans fil hors de portee,
     * delie ou vide), puis le clic : pendant le tick qui precede la fermeture du menu, un terminal qui n'est plus utilisable ne sort
     * aucun objet et ne lance aucune fabrication.
     */
    public static void apply(ServerPlayer player, TerminalActionPayload payload) {
        TerminalMenu menu = TerminalMenu.openFor(player, payload.containerId());
        if (menu != null) {
            menu.handleAction(payload.action(), payload.template());
        }
    }
}

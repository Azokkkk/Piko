package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.PatternEncoderMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : un clic ou un cran de molette sur une case de traitement de l'encodeur ({@code action} est le numero d'une
 * {@link PatternEncoderMenu.SlotAction}). Le serveur lit l'objet en main sur son propre menu : le paquet n'en porte aucun.
 */
public record PatternEncoderSlotPayload(int containerId, int slot, int action) implements CustomPacketPayload {
    public static final Type<PatternEncoderSlotPayload> TYPE = new Type<>(Piko.id("pattern_encoder_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternEncoderSlotPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternEncoderSlotPayload::containerId,
            ByteBufCodecs.VAR_INT, PatternEncoderSlotPayload::slot,
            ByteBufCodecs.VAR_INT, PatternEncoderSlotPayload::action,
            PatternEncoderSlotPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternEncoderSlotPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Toutes les gardes, puis l'action. Un paquet est ignore, sans rien changer, si :
     * <ul>
     * <li>le menu ouvert du joueur n'est pas un encodeur, n'a pas cet identifiant, ou le joueur est spectateur ou trop loin
     * ({@link PatternEncoderMenu#openFor}) ;</li>
     * <li>la case n'est pas dans [0, 12) ou l'action est inconnue.</li>
     * </ul>
     */
    public static void apply(ServerPlayer player, PatternEncoderSlotPayload payload) {
        PatternEncoderMenu menu = PatternEncoderMenu.openFor(player, payload.containerId());
        PatternEncoderMenu.SlotAction action = PatternEncoderMenu.SlotAction.of(payload.action());
        if (menu == null || action == null || payload.slot() < 0 || payload.slot() >= PatternEncoderMenu.PROCESSING_SLOTS) {
            return;
        }
        menu.slotAction(player, payload.slot(), action);
    }
}

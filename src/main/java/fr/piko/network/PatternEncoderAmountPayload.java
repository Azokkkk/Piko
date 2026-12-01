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
 * Client -> serveur : la quantite exacte saisie pour une case de traitement remplie de l'encodeur (objets en unites, liquides en mB).
 * Le serveur ne fait confiance a rien : il ramene la quantite au maximum de la cle, et une quantite nulle ou negative vide la case.
 */
public record PatternEncoderAmountPayload(int containerId, int slot, long amount) implements CustomPacketPayload {
    public static final Type<PatternEncoderAmountPayload> TYPE = new Type<>(Piko.id("pattern_encoder_amount"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternEncoderAmountPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternEncoderAmountPayload::containerId,
            ByteBufCodecs.VAR_INT, PatternEncoderAmountPayload::slot,
            ByteBufCodecs.VAR_LONG, PatternEncoderAmountPayload::amount,
            PatternEncoderAmountPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternEncoderAmountPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Les gardes, puis la quantite. Un paquet est ignore, sans rien changer, si le menu ouvert du joueur n'est pas un encodeur, n'a
     * pas cet identifiant, ou si le joueur est spectateur ou trop loin ({@link PatternEncoderMenu#openFor}) ; le menu ignore ensuite
     * une case hors de [0, 12) ou vide ({@link PatternEncoderMenu#setAmount}).
     */
    public static void apply(ServerPlayer player, PatternEncoderAmountPayload payload) {
        PatternEncoderMenu menu = PatternEncoderMenu.openFor(player, payload.containerId());
        if (menu != null) {
            menu.setAmount(payload.slot(), payload.amount());
        }
    }
}

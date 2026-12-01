package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.PatternEncoderMenu;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : un objet ou un liquide glisse depuis la liste de JEI sur une case fantome de l'encodeur. {@code mode} est le numero
 * de l'onglet que le client voyait ({@code PatternEncoderBlockEntity.Mode}) et {@code slot} la case dans cet onglet : 0 a 8 pour la grille de
 * l'etabli, 0 a 11 pour le traitement (9 entrees puis 3 sorties). Exactement un des deux, {@code item} ou {@code fluid}, est present ; le
 * liquide a son propre champ, pas une {@code Entry} : un paquet forge ne peut pas y glisser un objet.
 */
public record PatternEncoderGhostPayload(int containerId, int mode, int slot, Optional<ItemStack> item, Optional<FluidStack> fluid)
        implements CustomPacketPayload {
    public static final Type<PatternEncoderGhostPayload> TYPE = new Type<>(Piko.id("pattern_encoder_ghost"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternEncoderGhostPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternEncoderGhostPayload::containerId,
            ByteBufCodecs.VAR_INT, PatternEncoderGhostPayload::mode,
            ByteBufCodecs.VAR_INT, PatternEncoderGhostPayload::slot,
            ByteBufCodecs.optional(ItemStack.STREAM_CODEC), PatternEncoderGhostPayload::item,
            ByteBufCodecs.optional(FluidStack.STREAM_CODEC), PatternEncoderGhostPayload::fluid,
            PatternEncoderGhostPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternEncoderGhostPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /**
     * Toutes les gardes, puis la case. Un paquet est ignore, sans rien changer, si le menu ouvert du joueur n'est pas un encodeur, n'a pas cet
     * identifiant, ou si le joueur est spectateur ou trop loin ({@link PatternEncoderMenu#openFor}) ; si l'onglet du paquet n'est pas celui
     * de l'encodeur ; puis, dans {@link PatternEncoderMenu#setGhost}, si la case est hors de l'onglet, si l'objet ou le liquide est vide,
     * s'ils sont tous deux la ou absents, ou si un liquide vise la grille de l'etabli. Rien d'autre que la case n'est touche : ni l'objet
     * porte, ni l'inventaire, ni les motifs.
     */
    public static void apply(ServerPlayer player, PatternEncoderGhostPayload payload) {
        PatternEncoderMenu menu = PatternEncoderMenu.openFor(player, payload.containerId());
        if (menu == null || payload.mode() != menu.mode().ordinal()) {
            return;
        }
        menu.setGhost(payload.slot(), payload.item().orElse(null), payload.fluid().orElse(null));
    }
}

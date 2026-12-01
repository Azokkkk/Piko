package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.PatternAccessMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> serveur : Maj + clic sur un motif de l'inventaire. {@code inventorySlot} est un index de {@code Inventory} : la barre de 0 a 8,
 * l'inventaire de 9 a 35 ({@code slot.getContainerSlot()} cote client), <b>pas</b> l'index de la case dans le menu ({@code slot.index}, ou la
 * case 0 est l'index 9 de l'inventaire). {@code shown} les identifiants des porteurs que l'ecran affiche, dans l'ordre. Le serveur ne range le motif que si tous ces porteurs sont
 * dans un meme groupe ; la liste est bornee au decodage ({@link PatternAccessMenu#MAX_HOLDERS}).
 */
public record PatternAccessQuickMovePayload(int containerId, int inventorySlot, List<Integer> shown) implements CustomPacketPayload {
    public static final Type<PatternAccessQuickMovePayload> TYPE = new Type<>(Piko.id("pattern_access_quick_move"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternAccessQuickMovePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternAccessQuickMovePayload::containerId,
            ByteBufCodecs.VAR_INT, PatternAccessQuickMovePayload::inventorySlot,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(PatternAccessMenu.MAX_HOLDERS)), PatternAccessQuickMovePayload::shown,
            PatternAccessQuickMovePayload::new);

    public PatternAccessQuickMovePayload {
        shown = List.copyOf(shown);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternAccessQuickMovePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    /** Les gardes de {@link PatternAccessMenu#openFor}, puis le rangement ({@link PatternAccessMenu#quickMovePattern}). */
    public static void apply(ServerPlayer player, PatternAccessQuickMovePayload payload) {
        PatternAccessMenu menu = PatternAccessMenu.openFor(player, payload.containerId());
        if (menu != null) {
            menu.quickMovePattern(payload.inventorySlot(), payload.shown());
        }
    }
}

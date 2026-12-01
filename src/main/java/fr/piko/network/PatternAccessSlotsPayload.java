package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.PatternAccessMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : les cases de porteurs qui ont change depuis le dernier envoi, sans renvoyer la liste. La liste est bornee au
 * decodage a toutes les cases du plus grand terminal ({@link PatternAccessMenu#MAX_HOLDERS} porteurs de
 * {@link PatternAccessMenu#SLOTS_PER_HOLDER} cases). Une mise a jour d'un porteur ou d'une case inconnus est ignoree par le client.
 */
public record PatternAccessSlotsPayload(int containerId, List<SlotUpdate> updates) implements CustomPacketPayload {
    /** Mises a jour au plus par paquet : chaque case de chaque porteur, une fois. */
    public static final int MAX_UPDATES = PatternAccessMenu.MAX_HOLDERS * PatternAccessMenu.SLOTS_PER_HOLDER;
    public static final Type<PatternAccessSlotsPayload> TYPE = new Type<>(Piko.id("pattern_access_slots"));

    /** Le nouveau contenu d'une case ({@code stack} est vide quand la case l'est devenue). */
    public record SlotUpdate(int holderId, int slot, ItemStack stack) {
        public static final StreamCodec<RegistryFriendlyByteBuf, SlotUpdate> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, SlotUpdate::holderId,
                ByteBufCodecs.VAR_INT, SlotUpdate::slot,
                ItemStack.OPTIONAL_STREAM_CODEC, SlotUpdate::stack,
                SlotUpdate::new);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PatternAccessSlotsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternAccessSlotsPayload::containerId,
            SlotUpdate.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_UPDATES)), PatternAccessSlotsPayload::updates,
            PatternAccessSlotsPayload::new);

    public PatternAccessSlotsPayload {
        updates = List.copyOf(updates);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Le client range les mises a jour dans la vue du menu d'acces ouvert sous cet identifiant ; sinon le paquet est ignore. */
    public static void handle(PatternAccessSlotsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.patternAccessSlots(payload));
    }
}

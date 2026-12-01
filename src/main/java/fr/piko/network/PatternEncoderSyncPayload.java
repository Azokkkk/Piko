package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.PatternEncoderBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.craft.CraftingMemory;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : ce que l'ecran de l'encodeur affiche et que les cases du menu ne portent pas : l'onglet ({@code mode} est le
 * numero d'un {@link PatternEncoderBlockEntity.Mode}), les cases Substituer et Liquides, les 9 entrees et les 3 sorties du traitement (une case
 * vide est un {@link Optional#empty()}). Les listes sont bornees au decodage : un paquet qui en annonce davantage est refuse.
 */
public record PatternEncoderSyncPayload(int containerId, int mode, boolean substitutes, boolean fluids,
                                        List<Optional<CraftingMemory.Contents.Entry>> inputs,
                                        List<Optional<CraftingMemory.Contents.Entry>> outputs) implements CustomPacketPayload {
    public static final Type<PatternEncoderSyncPayload> TYPE = new Type<>(Piko.id("pattern_encoder_sync"));
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<CraftingMemory.Contents.Entry>> CELL =
            ByteBufCodecs.optional(CraftingMemory.Contents.Entry.STREAM_CODEC);
    public static final StreamCodec<RegistryFriendlyByteBuf, PatternEncoderSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternEncoderSyncPayload::containerId,
            ByteBufCodecs.VAR_INT, PatternEncoderSyncPayload::mode,
            ByteBufCodecs.BOOL, PatternEncoderSyncPayload::substitutes,
            ByteBufCodecs.BOOL, PatternEncoderSyncPayload::fluids,
            CELL.apply(ByteBufCodecs.list(ProcessingPattern.MAX_INPUTS)), PatternEncoderSyncPayload::inputs,
            CELL.apply(ByteBufCodecs.list(ProcessingPattern.MAX_OUTPUTS)), PatternEncoderSyncPayload::outputs,
            PatternEncoderSyncPayload::new);

    public PatternEncoderSyncPayload {
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
    }

    /** L'etat courant de l'encodeur. */
    public static PatternEncoderSyncPayload of(int containerId, PatternEncoderBlockEntity encoder) {
        return new PatternEncoderSyncPayload(containerId, encoder.mode().ordinal(), encoder.substitutes(), encoder.fluids(),
                encoder.processingInputs(),
                encoder.processingOutputs());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PatternEncoderSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.patternEncoder(payload));
    }
}

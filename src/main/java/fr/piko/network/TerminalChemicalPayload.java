package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Clic dans l'onglet Chimie du terminal : remplir la cuve chimique tenue avec {@code chemical}, ou la vider dans le reseau. */
public record TerminalChemicalPayload(int containerId, boolean fill, ResourceLocation chemical) implements CustomPacketPayload {
    public static final Type<TerminalChemicalPayload> TYPE = new Type<>(Piko.id("terminal_chemical"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalChemicalPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalChemicalPayload::containerId,
            ByteBufCodecs.BOOL, TerminalChemicalPayload::fill,
            ResourceLocation.STREAM_CODEC, TerminalChemicalPayload::chemical,
            TerminalChemicalPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalChemicalPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.handleChemical(payload.fill(), payload.chemical());
            }
        });
    }
}

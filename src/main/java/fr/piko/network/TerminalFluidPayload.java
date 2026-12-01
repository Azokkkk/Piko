package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Clic sur une case de liquide du terminal (ou clic droit avec un contenant plein) : remplir le contenant tenu avec {@code fluid}, ou le vider dans le reseau. */
public record TerminalFluidPayload(int containerId, boolean fill, FluidStack fluid) implements CustomPacketPayload {
    public static final Type<TerminalFluidPayload> TYPE = new Type<>(Piko.id("terminal_fluid"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalFluidPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalFluidPayload::containerId,
            ByteBufCodecs.BOOL, TerminalFluidPayload::fill,
            FluidStack.OPTIONAL_STREAM_CODEC, TerminalFluidPayload::fluid,
            TerminalFluidPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalFluidPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.handleFluid(payload.fill(), payload.fluid());
            }
        });
    }
}

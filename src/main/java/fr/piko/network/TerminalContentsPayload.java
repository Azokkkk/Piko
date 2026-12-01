package fr.piko.network;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import fr.piko.Piko;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : etat du reseau affiche par le terminal ouvert, sauf les objets, qui arrivent par morceaux
 * (TerminalItemsPayload). {@code activeJobs} : les unites de calcul qui portent une tache ; {@code craftableFluids} : les liquides que
 * les motifs du reseau fabriquent (a 1 000 mB chacun), au plus {@link #MAX_CRAFTABLE_FLUIDS} : le constructeur coupe ce qui depasse,
 * car un paquet plus long ne se decode pas (le client serait deconnecte).
 */
public record TerminalContentsPayload(int containerId, boolean online, long used, long capacity,
                                      List<ItemStack> craftables, List<FluidStack> fluids, long fluidUsed, long fluidCapacity,
                                      int activeJobs, List<FluidStack> craftableFluids)
        implements CustomPacketPayload {
    public static final int MAX_CRAFTABLE_FLUIDS = 256;
    public static final Type<TerminalContentsPayload> TYPE = new Type<>(Piko.id("terminal_contents"));
    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStack>> STACKS = ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, List<FluidStack>> FLUIDS = FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, List<FluidStack>> CRAFTABLE_FLUIDS =
            FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_CRAFTABLE_FLUIDS));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalContentsPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId());
                buf.writeBoolean(p.online());
                buf.writeVarLong(p.used());
                buf.writeVarLong(p.capacity());
                STACKS.encode(buf, p.craftables());
                FLUIDS.encode(buf, p.fluids());
                buf.writeVarLong(p.fluidUsed());
                buf.writeVarLong(p.fluidCapacity());
                buf.writeVarInt(p.activeJobs());
                CRAFTABLE_FLUIDS.encode(buf, p.craftableFluids());
            },
            buf -> new TerminalContentsPayload(buf.readVarInt(), buf.readBoolean(), buf.readVarLong(), buf.readVarLong(),
                    STACKS.decode(buf), FLUIDS.decode(buf), buf.readVarLong(), buf.readVarLong(),
                    buf.readVarInt(), CRAFTABLE_FLUIDS.decode(buf)));

    public TerminalContentsPayload {
        if (craftableFluids.size() > MAX_CRAFTABLE_FLUIDS) {
            craftableFluids = List.copyOf(craftableFluids.subList(0, MAX_CRAFTABLE_FLUIDS));
        }
    }

    /** FluidStack n'a pas d'egalite par valeur : on compare les liquides a part pour ne renvoyer que les changements. */
    public boolean sameAs(TerminalContentsPayload other) {
        if (other == null || containerId != other.containerId || online != other.online || used != other.used || capacity != other.capacity
                || fluidUsed != other.fluidUsed || fluidCapacity != other.fluidCapacity || activeJobs != other.activeJobs
                || fluids.size() != other.fluids.size() || craftables.size() != other.craftables.size()
                || craftableFluids.size() != other.craftableFluids.size()) {
            return false;
        }
        for (int i = 0; i < fluids.size(); i++) {
            if (!FluidStack.matches(fluids.get(i), other.fluids.get(i))) {
                return false;
            }
        }
        for (int i = 0; i < craftableFluids.size(); i++) {
            if (!FluidStack.matches(craftableFluids.get(i), other.craftableFluids.get(i))) {
                return false;
            }
        }
        for (int i = 0; i < craftables.size(); i++) {
            if (!ItemStack.matches(craftables.get(i), other.craftables.get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalContentsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.terminalContents(payload));
    }
}

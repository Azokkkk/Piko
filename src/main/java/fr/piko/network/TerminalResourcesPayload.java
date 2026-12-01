package fr.piko.network;

import fr.piko.Piko;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : l'experience (en points) et l'energie (en FE) des disques du reseau, pour le panneau du terminal, et les produits
 * chimiques des disques chimiques (onglet Chimie), au plus {@link #MAX_CHEMICALS}, du plus abondant au plus rare. Envoye seulement quand un
 * compte change.
 */
public record TerminalResourcesPayload(int containerId, long experience, long experienceCapacity, long energy, long energyCapacity,
                                       List<Chemical> chemicals, long chemicalUsed, long chemicalCapacity) implements CustomPacketPayload {
    public static final int MAX_CHEMICALS = 512;
    public static final Type<TerminalResourcesPayload> TYPE = new Type<>(Piko.id("terminal_resources"));

    /** Un produit chimique de Mekanism, par son identifiant, et ses mB. */
    public record Chemical(ResourceLocation id, long amount) {
        static final StreamCodec<RegistryFriendlyByteBuf, Chemical> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Chemical::id, ByteBufCodecs.VAR_LONG, Chemical::amount, Chemical::new);
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, List<Chemical>> CHEMICALS = Chemical.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_CHEMICALS));
    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalResourcesPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId());
                buf.writeVarLong(p.experience());
                buf.writeVarLong(p.experienceCapacity());
                buf.writeVarLong(p.energy());
                buf.writeVarLong(p.energyCapacity());
                CHEMICALS.encode(buf, p.chemicals());
                buf.writeVarLong(p.chemicalUsed());
                buf.writeVarLong(p.chemicalCapacity());
            },
            buf -> new TerminalResourcesPayload(buf.readVarInt(), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(), buf.readVarLong(),
                    CHEMICALS.decode(buf), buf.readVarLong(), buf.readVarLong()));

    public TerminalResourcesPayload {
        chemicals = List.copyOf(chemicals.size() > MAX_CHEMICALS ? chemicals.subList(0, MAX_CHEMICALS) : chemicals);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalResourcesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.terminalResources(payload));
    }
}

package fr.piko.network;

import fr.piko.Piko;
import fr.piko.pikocat.PikoCatShoulder;
import fr.piko.pikocat.PikoCatUpgrades;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> clients : le resume du PikoCat sur l'epaule d'un joueur (present, couleur, ameliorations, endormi), de quoi le
 * dessiner. Envoye au joueur et a ceux qui le voient, a chaque changement ; le NBT complet ne part jamais.
 */
public record PikoCatShoulderPayload(int playerId, boolean present, DyeColor color, PikoCatUpgrades upgrades, boolean sleeping)
        implements CustomPacketPayload {
    public static final Type<PikoCatShoulderPayload> TYPE = new Type<>(Piko.id("pikocat_shoulder"));
    public static final StreamCodec<ByteBuf, PikoCatShoulderPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PikoCatShoulderPayload::playerId,
            ByteBufCodecs.BOOL, PikoCatShoulderPayload::present,
            DyeColor.STREAM_CODEC, PikoCatShoulderPayload::color,
            PikoCatUpgrades.STREAM_CODEC, PikoCatShoulderPayload::upgrades,
            ByteBufCodecs.BOOL, PikoCatShoulderPayload::sleeping,
            PikoCatShoulderPayload::new);

    /** Le resume, lu dans le NBT range dans la fiche ; absent si le chat n'est pas sur l'epaule. */
    public static PikoCatShoulderPayload of(ServerPlayer owner) {
        CompoundTag nbt = PikoCatShoulder.stored(owner);
        if (nbt == null) {
            return new PikoCatShoulderPayload(owner.getId(), false, DyeColor.PURPLE, PikoCatUpgrades.EMPTY, false);
        }
        return new PikoCatShoulderPayload(owner.getId(), true, DyeColor.byName(nbt.getString("color"), DyeColor.PURPLE),
                PikoCatUpgrades.load(nbt.getCompound("upgrades")), PikoCatShoulder.sleeping(nbt));
    }

    /** Au joueur et a tous ceux qui le voient. */
    public static void send(ServerPlayer owner) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(owner, of(owner));
    }

    /** A un joueur qui commence a voir le maitre. */
    public static void sendTo(ServerPlayer tracker, ServerPlayer owner) {
        PacketDistributor.sendToPlayer(tracker, of(owner));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PikoCatShoulderPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.pikocatShoulder(payload));
    }
}

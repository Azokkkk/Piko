package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.craft.CraftKey;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : le terminal sans fil {@code containerId} vient de s'ouvrir pour un clic molette sur un objet absent du stock mais
 * fabricable ({@code fr.piko.storage.WirelessPick}) ; le client ouvre l'ecran de quantite du plan de {@code target} par-dessus, et Echap
 * ramene alors au jeu. Il part juste apres l'ouverture du menu, sur la meme connexion : le client a deja l'ecran du terminal quand il
 * le lit. Un identifiant qui n'est pas celui de l'ecran ouvert est ignore.
 */
public record OpenCraftPlanPayload(int containerId, CraftKey target) implements CustomPacketPayload {
    public static final Type<OpenCraftPlanPayload> TYPE = new Type<>(Piko.id("open_craft_plan"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenCraftPlanPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenCraftPlanPayload::containerId,
            CraftKey.STREAM_CODEC, OpenCraftPlanPayload::target,
            OpenCraftPlanPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenCraftPlanPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.openCraftPlan(payload));
    }
}

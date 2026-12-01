package fr.piko.network;

import fr.piko.Piko;
import fr.piko.storage.PatternAccessMenu;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Serveur -> client : la liste complete des porteurs de motifs du reseau que voit le terminal d'acces, avec leurs cases. Elle part a
 * l'ouverture puis seulement quand les porteurs, leurs groupes ou leur visibilite changent ; le reste du temps, les cases qui changent
 * arrivent par {@link PatternAccessSlotsPayload}. Les listes sont bornees au decodage : au plus {@link PatternAccessMenu#MAX_HOLDERS}
 * porteurs de {@link PatternAccessMenu#SLOTS_PER_HOLDER} cases, un paquet qui en annonce davantage est refuse avant d'etre lu.
 * <p>
 * {@code truncated} : le serveur a coupe la liste (plus de porteurs que la borne, ou trop d'octets) ; les porteurs qui manquent ne sont pas
 * dans {@code holders}, et l'ecran le dit au joueur, comme l'ordinateur central le dit d'un reseau coupe ({@code NETWORK_WARNINGS}).
 * <p>
 * Toute pile passe par {@link ItemStack#OPTIONAL_STREAM_CODEC} : une case vide, ou un groupe dont le bloc n'a pas d'objet, est une pile vide,
 * que {@link ItemStack#STREAM_CODEC} refuse d'ecrire.
 */
public record PatternAccessHoldersPayload(int containerId, List<Holder> holders, boolean truncated) implements CustomPacketPayload {
    public static final Type<PatternAccessHoldersPayload> TYPE = new Type<>(Piko.id("pattern_access_holders"));

    /**
     * Un porteur : son identifiant (celui du menu, stable tant qu'il est ouvert), l'icone et le nom de son groupe, s'il est visible, et ses
     * cases dans l'ordre (une pile vide pour une case vide).
     */
    public record Holder(int id, ItemStack icon, Component group, boolean visible, List<ItemStack> slots) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Holder> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Holder::id,
                ItemStack.OPTIONAL_STREAM_CODEC, Holder::icon,
                ComponentSerialization.TRUSTED_STREAM_CODEC, Holder::group,
                ByteBufCodecs.BOOL, Holder::visible,
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(PatternAccessMenu.SLOTS_PER_HOLDER)), Holder::slots,
                Holder::new);

        public Holder {
            slots = List.copyOf(slots);
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, PatternAccessHoldersPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PatternAccessHoldersPayload::containerId,
            Holder.STREAM_CODEC.apply(ByteBufCodecs.list(PatternAccessMenu.MAX_HOLDERS)), PatternAccessHoldersPayload::holders,
            ByteBufCodecs.BOOL, PatternAccessHoldersPayload::truncated,
            PatternAccessHoldersPayload::new);

    public PatternAccessHoldersPayload {
        holders = List.copyOf(holders);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Le client range la liste dans la vue du menu d'acces ouvert sous cet identifiant ; sinon le paquet est ignore. */
    public static void handle(PatternAccessHoldersPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> fr.piko.client.ClientPayloads.patternAccessHolders(payload));
    }
}

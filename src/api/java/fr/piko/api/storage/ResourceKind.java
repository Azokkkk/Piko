package fr.piko.api.storage;

import com.mojang.serialization.Codec;
import fr.piko.api.text.Grouping;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Un type de ressource d'addon que le reseau de stockage range et que le terminal montre : l'ADN ou les donnees de recherche de
 * PikoFarmAddon. Une entree du registre {@code piko:resource_kind} ; ses valeurs {@code T} se comparent par {@code equals}/{@code hashCode}
 * (des records), et se comptent en {@code long}.
 * <p>
 * Le reseau ne sauvegarde rien : chaque stockage ({@link ResourceStore}) garde son contenu, dans le bloc-entite de l'addon. Le codec sert a
 * l'addon pour cela ; le codec reseau porte les valeurs jusqu'au terminal du joueur.
 *
 * @param <T> la valeur d'une ressource : une signature d'ADN, un point de recherche...
 */
public abstract class ResourceKind<T> {
    private final Codec<T> codec;
    private final StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec;

    protected ResourceKind(Codec<T> codec, StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
        this.codec = codec;
        this.streamCodec = streamCodec;
    }

    /** Le codec d'une valeur, pour la sauvegarde d'un stockage d'addon. */
    public final Codec<T> codec() {
        return codec;
    }

    /** Le codec reseau d'une valeur, vers le terminal. */
    public final StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec() {
        return streamCodec;
    }

    /** Le nom d'une valeur, dans l'infobulle et la recherche du terminal. */
    public abstract Component name(T value);

    /** L'objet dessine dans la case du terminal. */
    public abstract ItemStack icon(T value);

    /** La quantite ecrite dans l'infobulle : le nombre groupe par defaut. */
    public Component amountText(T value, long amount) {
        return Component.literal(Grouping.grouped(amount));
    }

    /** Le nom de l'onglet d'un type : la cle {@code resource_kind.<espace>.<nom>}, a traduire par l'addon. */
    public static Component tabName(ResourceLocation id) {
        return Component.translatable("resource_kind." + id.getNamespace() + "." + id.getPath());
    }
}

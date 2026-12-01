package fr.piko.storage;

import fr.piko.api.storage.StoredItem;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Liste des objets d'un disque, telle qu'elle s'ecrit : dans les donnees du monde (DiskData), et autrefois dans
 * l'objet lui-meme, ou un ancien disque la porte encore jusqu'a sa conversion (DiskStore).
 */
public record DiskContents(List<StoredItem> items) {
    public static final DiskContents EMPTY = new DiskContents(List.of());
    public static final Codec<DiskContents> CODEC = StoredItem.CODEC.listOf().xmap(DiskContents::new, DiskContents::items);
    /** Encodage reseau avec acces aux registres (necessaire pour les objets enchantes). */
    public static final StreamCodec<RegistryFriendlyByteBuf, DiskContents> STREAM_CODEC =
            StoredItem.STREAM_CODEC.apply(ByteBufCodecs.list()).map(DiskContents::new, DiskContents::items);

    public DiskContents {
        items = List.copyOf(items);
    }

    public long total() {
        return items.stream().mapToLong(StoredItem::count).sum();
    }
}

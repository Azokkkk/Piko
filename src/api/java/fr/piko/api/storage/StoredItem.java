package fr.piko.api.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/** Un type d'objet stocke (modele a l'unite) et sa quantite. Egalite = meme objet, memes composants, meme quantite. */
public record StoredItem(ItemStack template, long count) {
    public static final Codec<StoredItem> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.SINGLE_ITEM_CODEC.fieldOf("item").forGetter(StoredItem::template),
            Codec.LONG.fieldOf("count").forGetter(StoredItem::count)
    ).apply(instance, StoredItem::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, StoredItem> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, StoredItem::template,
            ByteBufCodecs.VAR_LONG, StoredItem::count,
            StoredItem::new);

    public StoredItem {
        template = template.copyWithCount(1);
    }

    public boolean matches(ItemStack stack) {
        return ItemStack.isSameItemSameComponents(template, stack);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof StoredItem item && item.count == count && matches(item.template);
    }

    @Override
    public int hashCode() {
        return 31 * ItemStack.hashItemAndComponents(template) + Long.hashCode(count);
    }
}

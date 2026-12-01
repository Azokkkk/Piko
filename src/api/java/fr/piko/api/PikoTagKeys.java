package fr.piko.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Les etiquettes que les blocs de l'API lisent. */
public final class PikoTagKeys {
    /** Les cles a molette (etiquette commune {@code c:tools/wrench}) : un bloc de machine les laisse passer au lieu d'ouvrir son ecran. */
    public static final TagKey<Item> WRENCHES = ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));

    private PikoTagKeys() {}
}

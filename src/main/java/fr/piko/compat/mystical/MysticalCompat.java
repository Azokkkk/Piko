package fr.piko.compat.mystical;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;

/**
 * Point d'entree de la compatibilite Mystical Agriculture (les graines des ressources de Piko). Aucune classe de Mystical Agriculture n'est
 * importee ici : le plugin {@link PikoMysticalPlugin} n'est charge que par Mystical Agriculture lui-meme, qui cherche son annotation. Sans
 * lui, rien ne s'enregistre, et les recettes de Piko qui le citent sont ignorees (condition {@code mod_loaded}).
 */
public final class MysticalCompat {
    public static final String MOD_ID = "mysticalagriculture";

    private MysticalCompat() {}

    public static boolean isLoaded() {
        ModList mods = ModList.get();
        return mods != null && mods.isLoaded(MOD_ID);
    }

    /** Un objet de Mystical Agriculture, par son chemin ({@code piko_stellarite_seeds}), ou l'air s'il n'existe pas. */
    public static Item item(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(MOD_ID, path));
    }

    /** Vrai si Mystical Agriculture a enregistre cet objet (donc s'il est la, et la graine de Piko avec lui). */
    public static boolean exists(String path) {
        return item(path) != Items.AIR;
    }
}

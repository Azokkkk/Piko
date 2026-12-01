package fr.piko.compat.mystical;

import com.blakebr0.mysticalagriculture.api.IMysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.MysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.api.crop.CropTextures;
import com.blakebr0.mysticalagriculture.api.crop.CropTier;
import com.blakebr0.mysticalagriculture.api.crop.CropType;
import com.blakebr0.mysticalagriculture.api.lib.LazyIngredient;
import com.blakebr0.mysticalagriculture.api.lib.PluginConfig;
import com.blakebr0.mysticalagriculture.api.registry.ICropRegistry;
import com.google.common.base.Suppliers;
import fr.piko.Piko;
import fr.piko.registry.PikoItems;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * Les graines des ressources de Piko, enregistrees par l'API de Mystical Agriculture (MIT, {@code api/IMysticalAgriculturePlugin.java}).
 * Mystical Agriculture cherche l'annotation {@link MysticalAgriculturePlugin} dans les donnees de scan de chaque mod
 * ({@code registry/PluginRegistry.java}) : sans lui, cette classe n'est jamais chargee.
 *
 * <p>Comme pour ses propres cultures et celles de Mystical Agradditions, il enregistre plante, essence et graine sous son espace de noms
 * ({@code mysticalagriculture:piko_stellarite_seeds}) ; Piko fournit leurs modeles ({@code assets/mysticalagriculture}) et leurs textures. Les
 * recettes des graines (autel d'infusion, retraiteur) sont generees par Mystical Agriculture ({@code DynamicRecipeManager}) ; celles des essences
 * vers les ressources sont dans les donnees de Piko.
 */
@MysticalAgriculturePlugin
public final class PikoMysticalPlugin implements IMysticalAgriculturePlugin {
    /**
     * Le type des graines rares (l'astralium) : sa graine de base, au centre de l'autel d'infusion, est la graine stellaire de fabrication au
     * lieu de la graine de prosperite. C'est ainsi que Mystical Agriculture separe deja ses graines de monstres (graine de soulium). Memes
     * tiges que les graines de ressources.
     */
    public static final CropType STELLAR = new CropType(Piko.id("stellar"), CropType.RESOURCE.getStemModel());

    /** Les cultures enregistrees, par nom de culture ({@code piko_stellarite}). */
    private static final Map<String, Crop> CROPS = new LinkedHashMap<>();

    @Override
    public void configure(PluginConfig config) {
        config.setModId(Piko.MOD_ID);
    }

    @Override
    public void onRegisterCrops(ICropRegistry registry) {
        registry.registerType(STELLAR);
        for (PikoCrops.Crop definition : PikoCrops.ALL) {
            Crop crop = crop(definition);
            CROPS.put(definition.cropName(), crop);
            registry.register(crop);
        }
    }

    @Override
    public void onPostRegisterCrops(ICropRegistry registry) {
        STELLAR.setCraftingSeed(PikoItems.STELLAR_SEED_BASE);
    }

    /** La culture de Mystical Agriculture pour une graine de Piko, ou null si elle n'a pas ete enregistree. */
    public static Crop get(PikoCrops.Crop definition) {
        return CROPS.get(definition.cropName());
    }

    private static Crop crop(PikoCrops.Crop definition) {
        CropTier tier = switch (definition.tier()) {
            case 3 -> CropTier.THREE;
            case 4 -> CropTier.FOUR;
            case 5 -> CropTier.FIVE;
            default -> throw new IllegalArgumentException("palier " + definition.tier());
        };
        String name = definition.name();
        CropTextures textures = new CropTextures(Piko.id("block/mystical/" + name + "_flower"), Piko.id("item/mystical/" + name + "_essence"),
                Piko.id("item/mystical/" + name + "_seeds"));
        Crop crop = new Crop(definition.cropId(), tier, definition.stellar() ? STELLAR : CropType.RESOURCE, textures,
                LazyIngredient.tag(definition.material().location().toString()));
        crop.setDisplayName(Component.translatable("crop.piko." + name));
        // Nos propres classes, pour les noms : « Graines d'orichalque » et non « Graines de Orichalque ». Elles se construisent quand Mystical
        // Agriculture les demande, pendant l'enregistrement des blocs puis des objets.
        crop.setCropBlock(Suppliers.memoize(() -> new PikoCropBlock(crop)), true);
        crop.setEssenceItem(Suppliers.memoize(() -> new PikoEssenceItem(crop)), true);
        crop.setSeedsItem(Suppliers.memoize(() -> new PikoSeedsItem(crop)), true);
        return crop;
    }
}

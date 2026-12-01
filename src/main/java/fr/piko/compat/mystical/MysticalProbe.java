package fr.piko.compat.mystical;

import com.blakebr0.mysticalagriculture.api.MysticalAgricultureAPI;
import com.blakebr0.mysticalagriculture.api.crop.Crop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Ce que les GameTests lisent des cultures de Mystical Agriculture, en types de Minecraft : la classe de test ne nomme ainsi aucune classe de
 * Mystical Agriculture et se charge sans lui. A n'appeler que si {@link MysticalCompat#isLoaded()}.
 */
public final class MysticalProbe {
    private MysticalProbe() {}

    private static Crop crop(PikoCrops.Crop definition) {
        Crop crop = PikoMysticalPlugin.get(definition);
        if (crop == null) {
            throw new IllegalStateException("culture " + definition.cropName() + " non enregistree");
        }
        return crop;
    }

    /** La culture du registre de Mystical Agriculture est bien la notre (le premier enregistre d'un nom garde le nom). */
    public static boolean registered(PikoCrops.Crop definition) {
        return MysticalAgricultureAPI.getCropRegistry().getCropById(definition.cropId()) == crop(definition);
    }

    public static int tier(PikoCrops.Crop definition) {
        return crop(definition).getTier().getValue();
    }

    public static ResourceLocation type(PikoCrops.Crop definition) {
        return crop(definition).getType().getId();
    }

    /** La graine de base au centre de l'autel d'infusion. */
    public static Item craftingSeed(PikoCrops.Crop definition) {
        return crop(definition).getType().getCraftingSeed();
    }

    /** La terre d'essence du palier, sur laquelle la plante pousse meme si la configuration exige la bonne terre. */
    public static Block farmland(PikoCrops.Crop definition) {
        return crop(definition).getTier().getFarmland();
    }

    /** L'essence du palier, 4 fois autour de l'autel d'infusion. */
    public static Item tierEssence(PikoCrops.Crop definition) {
        return crop(definition).getTier().getEssence();
    }

    public static Block cropBlock(PikoCrops.Crop definition) {
        return crop(definition).getCropBlock();
    }

    public static Item essence(PikoCrops.Crop definition) {
        return crop(definition).getEssenceItem();
    }

    public static Item seeds(PikoCrops.Crop definition) {
        return crop(definition).getSeedsItem();
    }
}

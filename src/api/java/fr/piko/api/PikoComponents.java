package fr.piko.api;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Les composants d'objet de Piko dont un addon a besoin. Ce sont des references paresseuses : Piko les enregistre lui-meme, et elles
 * ne se resolvent qu'a l'usage (apres l'enregistrement).
 */
public final class PikoComponents {
    /** L'energie gardee par un bloc casse (en FE), copiee du bloc-entite vers l'objet puis rendue a la pose. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ENERGY =
            DeferredHolder.create(Registries.DATA_COMPONENT_TYPE, ResourceLocation.fromNamespaceAndPath(PikoApi.MOD_ID, "energy"));

    /**
     * Le reglage des faces d'une batterie demontee, copie du bloc-entite vers l'objet comme l'energie (voir
     * {@code fr.piko.api.datagen.PikoEnergyLoot}). Son contenu est propre a Piko : un addon ne fait que le copier.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<?>> ENERGY_FACES =
            DeferredHolder.create(Registries.DATA_COMPONENT_TYPE, ResourceLocation.fromNamespaceAndPath(PikoApi.MOD_ID, "energy_faces"));

    /**
     * Le palier d'un outil ou d'une piece d'armure stellaire de Piko, par son identifiant (voir {@link fr.piko.api.tool.PikoToolTiers}).
     * Les anciennes sauvegardes, qui rangeaient un rang, se lisent toujours.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> TOOL_TIER =
            DeferredHolder.create(Registries.DATA_COMPONENT_TYPE, ResourceLocation.fromNamespaceAndPath(PikoApi.MOD_ID, "tool_tier"));

    private PikoComponents() {}
}

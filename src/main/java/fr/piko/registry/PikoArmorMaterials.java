package fr.piko.registry;

import fr.piko.Piko;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PikoArmorMaterials {
    public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, Piko.MOD_ID);

    /** Comme la netherite, sans usure : l'armure Nova vit de son energie. Texture : textures/models/armor/nova_layer_*.png */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> NOVA = MATERIALS.register("nova", () -> new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.LEGGINGS, 6, ArmorItem.Type.BOOTS, 3,
                    ArmorItem.Type.BODY, 11),
            20, PikoSounds.NOVA_EQUIP, () -> Ingredient.of(PikoItems.COSMIC_ALLOY.get()),
            List.of(new ArmorMaterial.Layer(Piko.id("nova"))), 3.0f, 0.1f));

    /**
     * Armure stellaire, au palier de la stellarite (comme le fer). Les paliers suivants ecrivent leurs valeurs dans les composants de la pile
     * ({@link fr.piko.armor.StellarArmorStats}) ; la texture de chaque palier est choisie par {@link fr.piko.armor.StellarArmorItem}.
     */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> STELLAR = MATERIALS.register("stellar", () -> new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET, 2, ArmorItem.Type.CHESTPLATE, 6, ArmorItem.Type.LEGGINGS, 5, ArmorItem.Type.BOOTS, 2,
                    ArmorItem.Type.BODY, 5),
            14, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(PikoItems.STELLARITE_INGOT.get()),
            List.of(new ArmorMaterial.Layer(Piko.id("stellar_stellarite"))), 0f, 0f));

    private PikoArmorMaterials() {}
}

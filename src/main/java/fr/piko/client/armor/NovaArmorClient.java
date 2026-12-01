package fr.piko.client.armor;

import fr.piko.Piko;
import fr.piko.registry.PikoItems;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Branche le modele 3D de l'armure Nova (une geometrie par piece, voir NovaArmorModels). */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class NovaArmorClient {
    private static final Map<EquipmentSlot, ModelLayerLocation> LAYERS = Map.of(
            EquipmentSlot.HEAD, layer("helmet"), EquipmentSlot.CHEST, layer("chest"),
            EquipmentSlot.LEGS, layer("legs"), EquipmentSlot.FEET, layer("boots"));
    private static final Map<EquipmentSlot, Supplier<LayerDefinition>> DEFINITIONS = Map.of(
            EquipmentSlot.HEAD, NovaArmorModels::helmet, EquipmentSlot.CHEST, NovaArmorModels::chest,
            EquipmentSlot.LEGS, NovaArmorModels::legs, EquipmentSlot.FEET, NovaArmorModels::boots);
    private static final Map<EquipmentSlot, ModelLayerLocation> GLOW_LAYERS = Map.of(
            EquipmentSlot.HEAD, layer("helmet_glow"), EquipmentSlot.CHEST, layer("chest_glow"),
            EquipmentSlot.LEGS, layer("legs_glow"), EquipmentSlot.FEET, layer("boots_glow"));
    private static final Map<EquipmentSlot, Supplier<LayerDefinition>> GLOW_DEFINITIONS = Map.of(
            EquipmentSlot.HEAD, NovaArmorModels::helmetGlow, EquipmentSlot.CHEST, NovaArmorModels::chestGlow,
            EquipmentSlot.LEGS, NovaArmorModels::legsGlow, EquipmentSlot.FEET, NovaArmorModels::bootsGlow);
    private static final Map<EquipmentSlot, HumanoidModel<LivingEntity>> BAKED = new EnumMap<>(EquipmentSlot.class);
    private static final Map<EquipmentSlot, HumanoidModel<LivingEntity>> BAKED_GLOW = new EnumMap<>(EquipmentSlot.class);

    private NovaArmorClient() {}

    private static ModelLayerLocation layer(String piece) {
        return new ModelLayerLocation(Piko.id("nova_" + piece), "main");
    }

    /** Le modele 3D de la piece portee dans ce slot (cree a la premiere utilisation). */
    public static HumanoidModel<LivingEntity> model(EquipmentSlot slot) {
        return BAKED.computeIfAbsent(slot, s -> new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(LAYERS.get(s))));
    }

    /** Geometrie un peu plus grande pour les neons (evite qu'ils soient masques par l'armure). */
    public static HumanoidModel<LivingEntity> glowModel(EquipmentSlot slot) {
        return BAKED_GLOW.computeIfAbsent(slot, s -> new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(GLOW_LAYERS.get(s))));
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        LAYERS.forEach((slot, location) -> event.registerLayerDefinition(location, DEFINITIONS.get(slot)));
        GLOW_LAYERS.forEach((slot, location) -> event.registerLayerDefinition(location, GLOW_DEFINITIONS.get(slot)));
        BAKED.clear();
        BAKED_GLOW.clear();
    }

    @SubscribeEvent
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return model(slot);
            }

            /** La piece en 3D dans l'inventaire, en main, au sol et dans les menus (modele d'objet builtin/entity). */
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return NovaArmorItemRenderer.get();
            }
        }, PikoItems.NOVA_HELMET.get(), PikoItems.NOVA_CHESTPLATE.get(), PikoItems.NOVA_LEGGINGS.get(), PikoItems.NOVA_BOOTS.get());
    }
}

package fr.piko.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.armor.NovaArmorEffects;
import fr.piko.armor.NovaEnergy;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import fr.piko.armor.NovaArmorItem;

/**
 * Neons de l'armure Nova : geometrie legerement gonflee rendue en "translucide emissif" (pleine luminosite,
 * ecrit la profondeur), avec une lente pulsation. Une piece dechargee ne brille plus.
 */
public class NovaGlowLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation GLOW = Piko.id("textures/models/armor/nova_armor_glow.png");


    public NovaGlowLayer(RenderLayerParent<T, M> parent, EntityModelSet models) {
        super(parent);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        float pulse = 0.75f + 0.25f * Mth.sin(ageInTicks * 0.08f);
        int value = (int) (255 * pulse);
        int color = FastColor.ARGB32.color(255, value, value, value);
        for (EquipmentSlot slot : NovaArmorEffects.ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!(stack.getItem() instanceof NovaArmorItem) || NovaEnergy.get(stack) <= 0) {
                continue;
            }
            HumanoidModel<T> model = (HumanoidModel<T>) (HumanoidModel<?>) NovaArmorClient.glowModel(slot);
            getParentModel().copyPropertiesTo(model);
            model.setAllVisible(true);
            model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        }
    }
}

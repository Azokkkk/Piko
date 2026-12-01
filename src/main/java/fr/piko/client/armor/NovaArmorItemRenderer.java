package fr.piko.client.armor;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.armor.NovaArmorItem;
import fr.piko.armor.NovaEnergy;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Les pieces Nova en 3D hors du corps : inventaire, main, sol, cadres, onglets du menu, Station et HUD.
 * Dessine la geometrie de l'armure portee (NovaArmorClient) centree dans un bloc ; les neons s'allument si la piece est chargee.
 * L'angle de vue de chaque contexte vient du modele d'objet (models/item/nova_armor_3d.json).
 */
public class NovaArmorItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation TEXTURE = Piko.id("textures/models/armor/nova_armor.png");
    private static final ResourceLocation GLOW = Piko.id("textures/models/armor/nova_armor_glow.png");

    /** Hauteur du centre de la piece (pixels du modele humanoide, y vers le bas) et echelle pour remplir un bloc. */
    private record Framing(float centerY, float scale) {}

    private static final Map<EquipmentSlot, Framing> FRAMING = Map.of(
            EquipmentSlot.HEAD, new Framing(-4.5f, 1.2f),
            EquipmentSlot.CHEST, new Framing(6f, 0.9f),
            EquipmentSlot.LEGS, new Framing(16.5f, 0.82f),
            EquipmentSlot.FEET, new Framing(21f, 1.3f));

    private static NovaArmorItemRenderer instance;

    private NovaArmorItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static NovaArmorItemRenderer get() {
        if (instance == null) {
            instance = new NovaArmorItemRenderer();
        }
        return instance;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!(stack.getItem() instanceof NovaArmorItem armor)) {
            return;
        }
        EquipmentSlot slot = armor.getEquipmentSlot();
        Framing framing = FRAMING.get(slot);
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        // Repere du modele : y vers le bas et face avant vers -z -> retournement autour de x
        pose.scale(framing.scale(), -framing.scale(), -framing.scale());
        pose.translate(0f, -framing.centerY() / 16f, 0f);
        HumanoidModel<LivingEntity> model = restPose(NovaArmorClient.model(slot));
        model.renderToBuffer(pose, ItemRenderer.getArmorFoilBuffer(buffers, RenderType.armorCutoutNoCull(TEXTURE), stack.hasFoil()),
                light, overlay, -1);
        if (NovaEnergy.get(stack) > 0) {
            restPose(NovaArmorClient.glowModel(slot)).renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(GLOW)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
        }
        pose.popPose();
    }

    /** Le modele est partage avec le rendu sur le corps : on efface la derniere animation (bras, jambes, tete). */
    private static HumanoidModel<LivingEntity> restPose(HumanoidModel<LivingEntity> model) {
        for (ModelPart part : new ModelPart[] {model.head, model.hat, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) {
            part.resetPose();
        }
        model.young = false;
        model.setAllVisible(true);
        return model;
    }
}

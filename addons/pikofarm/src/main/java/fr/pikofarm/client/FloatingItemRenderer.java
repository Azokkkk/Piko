package fr.pikofarm.client;

import fr.pikofarm.machine.FarmModularMachineBlock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.piko.api.client.PikoAnimations;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * L'objet qui flotte sur le dessus d'une machine : l'hologramme du spectrometre (il tourne et monte doucement, toujours lumineux) ou la
 * ressource qui prend forme dans le synthetiseur (elle grandit et pulse quand la machine travaille). Aucune allocation par image.
 */
public final class FloatingItemRenderer implements BlockEntityRenderer<FarmMachineBlockEntity> {
    private final float height;
    private final float scale;
    private final boolean forming;

    public FloatingItemRenderer(float height, float scale, boolean forming) {
        this.height = height;
        this.scale = scale;
        this.forming = forming;
    }

    @Override
    public void render(FarmMachineBlockEntity machine, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        ItemStack stack = machine.shown();
        if (stack.isEmpty() || machine.getLevel() == null) {
            return;
        }
        // sous une baie reliee, le dome est cache (le joint le remplace) : l'objet n'a plus ou flotter
        if (FarmModularMachineBlock.covered(machine.getBlockState())) {
            return;
        }
        boolean lit = machine.getBlockState().getOptionalValue(BlockStateProperties.LIT).orElse(false);
        boolean still = FarmClientConfig.reducedAnimations();
        long time = machine.getLevel().getGameTime();
        float bob = still ? 0 : PikoAnimations.pulse(time, partialTick, 80) * 0.04f;
        float size = scale;
        if (forming) {
            size *= lit ? 0.55f + 0.45f * (still ? 1 : PikoAnimations.pulse(time, partialTick, 40)) : 0.55f;
        }
        pose.pushPose();
        pose.translate(0.5, height + bob, 0.5);
        if (!still) {
            pose.mulPose(Axis.YP.rotationDegrees(((time % 360) + partialTick) * (lit ? 3 : 1)));
        }
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, pose, buffers, machine.getLevel(), (int) machine.getBlockPos().asLong());
        pose.popPose();
    }
}

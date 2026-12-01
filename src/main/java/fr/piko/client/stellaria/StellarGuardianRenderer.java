package fr.piko.client.stellaria;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.piko.Piko;
import fr.piko.stellaria.entity.StellarGuardian;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;

/** Gardien stellaire : modele agrandi, toujours lumineux, teintes plus chaudes une fois enrage. */
public class StellarGuardianRenderer extends MobRenderer<StellarGuardian, StellarGuardianModel> {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/stellar_guardian.png");
    private static final ResourceLocation ENRAGED = Piko.id("textures/entity/stellar_guardian_enraged.png");
    private static final float SCALE = 1.6f;

    public StellarGuardianRenderer(EntityRendererProvider.Context context) {
        super(context, new StellarGuardianModel(context.bakeLayer(StellarGuardianModel.LAYER)), 1.2f);
    }

    @Override
    public ResourceLocation getTextureLocation(StellarGuardian entity) {
        return entity.isEnraged() ? ENRAGED : TEXTURE;
    }

    @Override
    protected void scale(StellarGuardian entity, PoseStack pose, float partialTick) {
        pose.scale(SCALE, SCALE, SCALE);
    }

    @Override
    protected int getBlockLightLevel(StellarGuardian entity, BlockPos pos) {
        return 15;
    }
}

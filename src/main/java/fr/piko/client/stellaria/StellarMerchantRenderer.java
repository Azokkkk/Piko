package fr.piko.client.stellaria;

import fr.piko.Piko;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.WanderingTrader;

/** Marchand stellaire : la silhouette du marchand ambulant, peau bleu pale, grands yeux, robe etoilee. */
public class StellarMerchantRenderer extends WanderingTraderRenderer {
    private static final ResourceLocation TEXTURE = Piko.id("textures/entity/stellar_merchant.png");

    public StellarMerchantRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(WanderingTrader entity) {
        return TEXTURE;
    }
}

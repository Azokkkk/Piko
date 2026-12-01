package fr.piko.stellaria;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.level.Level;

/** Seau de lait d'etoile : il guerit comme le lait, puis allege (Chute lente) ; le seau vide revient, sauf en creatif. */
public class StarMilkBucketItem extends MilkBucketItem {
    /** 30 secondes de Chute lente. */
    public static final int SLOW_FALLING_TICKS = 600;

    public StarMilkBucketItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);  // retire les effets (EffectCures.MILK) et rend le seau vide
        if (!level.isClientSide) {
            entity.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALLING_TICKS));
        }
        return result;
    }
}

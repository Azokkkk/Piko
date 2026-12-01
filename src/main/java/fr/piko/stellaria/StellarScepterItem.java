package fr.piko.stellaria;

import fr.piko.energy.EnergyItems;
import fr.piko.registry.PikoDataComponents;
import fr.piko.stellaria.entity.StarBolt;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Sceptre stellaire, tresor des sanctuaires : chaque clic lance un tir d'etoile ({@link #DAMAGE} degats) pour
 * {@link #SHOT_COST} FE. Il se recharge au chargeur comme l'armure Nova.
 */
public class StellarScepterItem extends Item {
    public static final int CAPACITY = 200_000;
    public static final int SHOT_COST = 2_000;
    public static final float DAMAGE = 8;
    private static final int COOLDOWN = 12;

    public StellarScepterItem(Properties properties) {
        super(properties);
    }

    public static int energy(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.ENERGY.get(), 0);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean free = player.getAbilities().instabuild;
        if (!free && energy(stack) < SHOT_COST) {
            level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.6f);
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide) {
            Vec3 look = player.getLookAngle();
            StarBolt bolt = new StarBolt(level, player, look, DAMAGE);
            bolt.setPos(player.getX() + look.x, player.getEyeY() - 0.2 + look.y, player.getZ() + look.z);
            level.addFreshEntity(bolt);
            if (!free) {
                stack.set(PikoDataComponents.ENERGY.get(), energy(stack) - SHOT_COST);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.8f);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * energy(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(0.85f, 0.6f, 1f);
    }

    /** Une recharge ne change que l'energie : ni l'animation de la main ni le minage en cours ne repartent ({@link EnergyItems}). */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack from, ItemStack to, boolean changed) {
        return changed || !EnergyItems.onlyEnergyChanged(from, to);
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack from, ItemStack to) {
        return !EnergyItems.onlyEnergyChanged(from, to);
    }
}

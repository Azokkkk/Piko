package fr.piko.item;

import fr.piko.energy.EnergyItems;
import fr.piko.registry.PikoDataComponents;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Batterie portable : allumee (accroupi + clic droit), elle recharge depuis l'inventaire ce que le joueur porte et
 * transporte (armure Nova, outils en Surcharge, terminal sans fil...). Elle se recharge elle-meme au Chargeur.
 */
public class PortableBatteryItem extends Item {
    /** Tous les combien de ticks on partage l'energie (une fois par demi-seconde). */
    public static final int PERIOD = 10;

    public enum Tier {
        BASIC(250_000, 1_000), ADVANCED(2_000_000, 4_000), COSMIC(16_000_000, 16_000);

        private final int capacity;
        private final int rate;

        Tier(int capacity, int rate) {
            this.capacity = capacity;
            this.rate = rate;
        }

        public int capacity() {
            return capacity;
        }

        /** FE par tick qu'elle peut donner (et recevoir au Chargeur). */
        public int rate() {
            return rate;
        }
    }

    private final Tier tier;

    public PortableBatteryItem(Tier tier, Properties properties) {
        super(properties.stacksTo(1));
        this.tier = tier;
    }

    public Tier tier() {
        return tier;
    }

    public static boolean active(ItemStack stack) {
        return Boolean.TRUE.equals(stack.get(PikoDataComponents.ACTIVE.get()));
    }

    public static int energy(ItemStack stack) {
        return stack.getOrDefault(PikoDataComponents.ENERGY.get(), 0);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive()) {
            return InteractionResultHolder.pass(stack);
        }
        if (!level.isClientSide) {
            boolean on = !active(stack);
            stack.set(PikoDataComponents.ACTIVE.get(), on);
            player.displayClientMessage(Component.translatable(on ? "message.piko.portable_battery.on" : "message.piko.portable_battery.off")
                    .withStyle(on ? ChatFormatting.AQUA : ChatFormatting.GRAY), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof Player player) || !active(stack) || level.getGameTime() % PERIOD != 0) {
            return;
        }
        int budget = Math.min(energy(stack), tier.rate * PERIOD);
        if (budget <= 0) {
            return;
        }
        // L'armure portee d'abord, puis la main, puis le reste de l'inventaire
        List<ItemStack> targets = new ArrayList<>(player.getInventory().armor);
        targets.add(player.getMainHandItem());
        targets.add(player.getOffhandItem());
        targets.addAll(player.getInventory().items);
        int given = 0;
        for (ItemStack target : targets) {
            if (given >= budget || target.isEmpty() || target == stack || target.getItem() instanceof PortableBatteryItem) {
                continue;
            }
            IEnergyStorage storage = target.getCapability(Capabilities.EnergyStorage.ITEM);
            if (storage != null && storage.canReceive()) {
                given += storage.receiveEnergy(budget - given, false);
            }
        }
        if (given > 0) {
            stack.set(PikoDataComponents.ENERGY.get(), energy(stack) - given);
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return active(stack);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * energy(stack) / tier.capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return Mth.hsvToRgb(0.5f, 0.8f, 1f);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack from, ItemStack to, boolean changed) {
        return changed || from.getItem() != to.getItem();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(active(stack) ? "tooltip.piko.portable_battery.on" : "tooltip.piko.portable_battery.off")
                .withStyle(active(stack) ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
    }

    /** Une recharge ne change que l'energie : le minage en cours ne repart pas ({@link EnergyItems}). */
    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack from, ItemStack to) {
        return !EnergyItems.onlyEnergyChanged(from, to);
    }
}

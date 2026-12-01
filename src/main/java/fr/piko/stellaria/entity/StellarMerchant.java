package fr.piko.stellaria.entity;

import fr.piko.registry.PikoItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ItemLike;

/**
 * Marchand stellaire : un voyageur venu d'ailleurs qui tient sa halte sur une ile. Il ne quitte pas sa plateforme
 * (le vide est tout pres) et se paye en eclats celestes et en celestium.
 */
public class StellarMerchant extends WanderingTrader {
    public StellarMerchant(EntityType<? extends WanderingTrader> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override
    protected void updateTrades() {
        MerchantOffers offers = getOffers();
        offers.add(offer(PikoItems.CELESTIAL_SHARD.get(), 4, new ItemStack(PikoItems.STAR_JELLY.get(), 3), 16));
        offers.add(offer(PikoItems.CELESTIAL_SHARD.get(), 3, new ItemStack(PikoItems.COMET_FLOWER.get(), 4), 16));
        offers.add(offer(PikoItems.CELESTIAL_SHARD.get(), 6, new ItemStack(PikoItems.STARWOOD_SAPLING.get(), 2), 12));
        offers.add(offer(PikoItems.CELESTIAL_SHARD.get(), 8, new ItemStack(PikoItems.STELLAR_LANTERN.get(), 4), 12));
        offers.add(offer(PikoItems.CELESTIUM_INGOT.get(), 1, new ItemStack(Items.ENDER_PEARL, 2), 12));
        offers.add(offer(PikoItems.CELESTIUM_INGOT.get(), 2, new ItemStack(PikoItems.ASTROLABE.get()), 4));
        offers.add(new MerchantOffer(new ItemCost(PikoItems.CELESTIUM_INGOT.get(), 4),
                java.util.Optional.of(new ItemCost(PikoItems.STAR_JELLY.get(), 1)), new ItemStack(PikoItems.SUMMONING_CRYSTAL.get()), 3, 10, 0.05f));
        offers.add(offer(PikoItems.STAR_JELLY.get(), 10, new ItemStack(PikoItems.CELESTIUM_INGOT.get()), 8));
    }

    private static MerchantOffer offer(ItemLike cost, int count, ItemStack result, int uses) {
        return new MerchantOffer(new ItemCost(cost, count), result, uses, 2, 0.05f);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}

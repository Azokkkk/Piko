package fr.piko.test;

import fr.piko.Piko;
import fr.piko.PikoConfig;
import fr.piko.api.PikoRegistries;
import fr.piko.api.energy.BatteryTier;
import fr.piko.api.energy.CableTier;
import fr.piko.api.energy.PikoEnergyTiers;
import fr.piko.api.energy.SolarTier;
import fr.piko.api.pipe.PipeTier;
import fr.piko.battery.BatteryBlock;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.cable.CableBlock;
import fr.piko.generator.SolarPanelBlock;
import fr.piko.generator.SolarPanelBlockEntity;
import fr.piko.pipe.FluidPipeNetwork;
import fr.piko.pipe.SideMode;
import fr.piko.registry.PikoDataComponents;
import fr.piko.pipe.TankBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import fr.piko.pipe.PipeBlock;
import fr.piko.registry.PikoBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les blocs de Piko lisent leur palier dans les registres de l'API, avec les memes nombres qu'avant (aucun changement pour les joueurs). */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class EnergyTierGameTests {
    @GameTest(template = "empty5")
    public static void pikoTiersAreUnchanged(GameTestHelper helper) {
        cable(helper, PikoBlocks.COPPER_CABLE.get(), 1_000);
        cable(helper, PikoBlocks.STEEL_CABLE.get(), 8_000);
        cable(helper, PikoBlocks.COSMIC_CABLE.get(), 64_000);
        cable(helper, PikoBlocks.STELLAR_CABLE.get(), 5_000_000);
        helper.assertTrue(((CableBlock) PikoBlocks.COPPER_CABLE.get()).tier() == PikoRegistries.CABLE_TIERS.get(PikoEnergyTiers.COPPER_CABLE),
                "le cable de cuivre lit piko:copper");

        battery(helper, PikoBlocks.BASIC_BATTERY.get(), 4_000_000, 8_000);
        battery(helper, PikoBlocks.ADVANCED_BATTERY.get(), 32_000_000, 64_000);
        battery(helper, PikoBlocks.COSMIC_BATTERY.get(), 256_000_000, 512_000);
        helper.assertTrue(((BatteryBlock) PikoBlocks.COSMIC_BATTERY.get()).tier()
                == PikoRegistries.BATTERY_TIERS.get(PikoEnergyTiers.COSMIC_BATTERY), "la batterie cosmique lit piko:cosmic");

        solar(helper, PikoBlocks.SOLAR_PANEL.get(), 10_000, PikoConfig.SOLAR_FE_PER_TICK.get());
        solar(helper, PikoBlocks.ADVANCED_SOLAR_PANEL.get(), 50_000, PikoConfig.ADVANCED_SOLAR_FE_PER_TICK.get());
        helper.assertTrue(((SolarPanelBlock) PikoBlocks.SOLAR_PANEL.get()).tier() == PikoRegistries.SOLAR_TIERS.get(PikoEnergyTiers.BASIC_SOLAR),
                "le panneau lit piko:basic");

        PipeTier copper = new PipeTier(1, 2 / 20f, 250, 1_000);
        PipeTier steel = new PipeTier(8, 4 / 20f, 1_000, 4_000);
        PipeTier cosmic = new PipeTier(64, 8 / 20f, 8_000, 16_000);
        for (var pipe : List.of(PikoBlocks.COPPER_ITEM_PIPE, PikoBlocks.COPPER_FLUID_PIPE, PikoBlocks.COPPER_GAS_PIPE)) {
            pipe(helper, pipe.get(), copper);
        }
        for (var pipe : List.of(PikoBlocks.STEEL_ITEM_PIPE, PikoBlocks.STEEL_FLUID_PIPE, PikoBlocks.STEEL_GAS_PIPE)) {
            pipe(helper, pipe.get(), steel);
        }
        for (var pipe : List.of(PikoBlocks.COSMIC_ITEM_PIPE, PikoBlocks.COSMIC_FLUID_PIPE, PikoBlocks.COSMIC_GAS_PIPE)) {
            pipe(helper, pipe.get(), cosmic);
        }
        helper.assertTrue(((PipeBlock) PikoBlocks.STEEL_GAS_PIPE.get()).tier() == PikoRegistries.PIPE_TIERS.get(PikoEnergyTiers.STEEL_PIPE),
                "le tuyau a gaz d'acier lit piko:steel");
        helper.succeed();
    }

    /**
     * Un cable d'addon qui n'est pas un CableBlock, seulement un {@link fr.piko.api.energy.EnergyCable} de palier piko_test:slow : il relie
     * une batterie pleine a une batterie vide, et le reseau qu'il forme ne passe jamais plus de 100 FE par tick.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void cableNetworkUsesTheInterface(GameTestHelper helper) {
        BlockPos west = new BlockPos(1, 1, 2), cable = new BlockPos(2, 1, 2), east = new BlockPos(3, 1, 2);
        helper.setBlock(west, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        helper.setBlock(cable, PikoTestContent.TEST_CABLE.get());
        helper.setBlock(east, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        BatteryBlockEntity full = helper.getBlockEntity(west);
        BatteryBlockEntity empty = helper.getBlockEntity(east);
        full.getEnergy().setStored(1_000_000);
        int[] last = {0};
        helper.onEachTick(() -> {
            int now = empty.getEnergy().getEnergyStored();
            if (now - last[0] > 100) {
                helper.fail("le cable lent a passe " + (now - last[0]) + " FE en un tick");
            }
            last[0] = now;
        });
        helper.succeedWhen(() -> helper.assertTrue(empty.getEnergy().getEnergyStored() >= 1_000,
                "la batterie vide se charge par le cable d'addon : " + empty.getEnergy().getEnergyStored()));
    }

    /** Cuivre, cable lent d'addon (100 FE/t, fait par la fabrique), cuivre : le reseau entier ne passe que 100 FE par tick. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void addonCableLimitsTheNetwork(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 2), PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(1, 1, 2), PikoBlocks.COPPER_CABLE.get());
        helper.setBlock(new BlockPos(2, 1, 2), PikoTestContent.TEST_SLOW_CABLE.get());
        helper.setBlock(new BlockPos(3, 1, 2), PikoBlocks.COPPER_CABLE.get());
        helper.setBlock(new BlockPos(4, 1, 2), PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        BatteryBlockEntity full = helper.getBlockEntity(new BlockPos(0, 1, 2));
        BatteryBlockEntity empty = helper.getBlockEntity(new BlockPos(4, 1, 2));
        full.getEnergy().setStored(1_000_000);
        int[] last = {0};
        helper.onEachTick(() -> {
            int now = empty.getEnergy().getEnergyStored();
            if (now - last[0] > 100) {
                helper.fail("le reseau a passe " + (now - last[0]) + " FE en un tick malgre le cable lent");
            }
            last[0] = now;
        });
        helper.succeedWhen(() -> helper.assertTrue(empty.getEnergy().getEnergyStored() >= 1_000,
                "la batterie vide se charge : " + empty.getEnergy().getEnergyStored()));
    }

    /** La batterie d'addon de palier piko_test:small : 1 000 FE, 2 FE/t en entree comme en sortie. */
    @GameTest(template = "empty5")
    public static void addonBatteryHoldsItsCapacity(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, PikoTestContent.TEST_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.SOUTH));
        BatteryBlockEntity battery = helper.getBlockEntity(pos);
        helper.assertTrue(battery.getEnergy().getMaxEnergyStored() == 1_000, "capacite " + battery.getEnergy().getMaxEnergyStored());
        var back = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), Direction.NORTH);
        helper.assertTrue(back != null && back.receiveEnergy(Integer.MAX_VALUE, false) == 2, "elle recoit 2 FE par tick");
        battery.getEnergy().setStored(1_000);
        var front = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(pos), Direction.SOUTH);
        helper.assertTrue(front != null && front.extractEnergy(Integer.MAX_VALUE, true) == 2, "et en donne 2 par tick");
        var item = new ItemStack(PikoTestContent.TEST_BATTERY_ITEM.get());
        var itemEnergy = item.getCapability(Capabilities.EnergyStorage.ITEM);
        helper.assertTrue(itemEnergy != null && itemEnergy.getMaxEnergyStored() == 1_000, "l'objet aussi porte 1 000 FE");
        helper.succeed();
    }

    /** Cassee avec 600 FE, elle tombe avec son energie ; reposee depuis l'objet tombe, elle a toujours 600 FE. */
    @GameTest(template = "empty5")
    public static void addonBatteryKeepsEnergyWhenBroken(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, PikoTestContent.TEST_BATTERY.get());
        BatteryBlockEntity battery = helper.getBlockEntity(pos);
        battery.getEnergy().setStored(600);
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), battery);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(PikoTestContent.TEST_BATTERY_ITEM.get()), "elle tombe en objet : " + drops);
        ItemStack dropped = drops.getFirst();
        helper.assertTrue(Integer.valueOf(600).equals(dropped.get(PikoDataComponents.ENERGY.get())), "avec son energie : " + dropped.getComponents());
        helper.setBlock(pos, Blocks.AIR);
        helper.setBlock(pos, PikoTestContent.TEST_BATTERY.get());
        BatteryBlockEntity placed = helper.getBlockEntity(pos);
        placed.applyComponentsFromItemStack(dropped);
        helper.assertTrue(placed.getEnergy().getEnergyStored() == 600, "reposee, elle a ses 600 FE : " + placed.getEnergy().getEnergyStored());
        helper.succeed();
    }

    /**
     * Le panneau d'addon de palier piko_test:test produit 7 FE/t au soleil (3 sous la pluie) et rien la nuit. La regle est verifiee pour le
     * jour et la nuit ; le panneau pose verifie celle de l'heure du serveur de test, sans changer l'heure des autres tests.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void addonSolarGenerates(GameTestHelper helper) {
        SolarTier tier = ((SolarPanelBlock) PikoTestContent.TEST_SOLAR.get()).tier();
        helper.assertTrue(SolarPanelBlockEntity.generation(tier, true, false) == 7, "7 FE/t au soleil");
        helper.assertTrue(SolarPanelBlockEntity.generation(tier, true, true) == 3, "la moitie sous la pluie");
        helper.assertTrue(SolarPanelBlockEntity.generation(tier, false, false) == 0, "rien la nuit");
        BlockPos pos = new BlockPos(2, 1, 2);
        helper.setBlock(pos, PikoTestContent.TEST_SOLAR.get());
        SolarPanelBlockEntity panel = helper.getBlockEntity(pos);
        helper.assertTrue(panel.getEnergy().getMaxEnergyStored() == 500, "reserve de 500 FE : " + panel.getEnergy().getMaxEnergyStored());
        var level = helper.getLevel();
        BlockPos above = helper.absolutePos(pos).above();
        int expected = SolarPanelBlockEntity.generation(tier, level.isDay() && level.canSeeSky(above), level.isRainingAt(above));
        int[] start = new int[1];
        helper.startSequence().thenIdle(25).thenExecute(() -> start[0] = panel.getEnergy().getEnergyStored()).thenIdle(20).thenExecute(() -> {
            int gained = panel.getEnergy().getEnergyStored() - start[0];
            helper.assertTrue(gained == 20 * expected, "20 ticks a " + expected + " FE/t : " + gained);
        }).thenSucceed();
    }

    /**
     * Cuivre, tuyau de liquide d'addon (piko_test:wide, 123 mB/t), cuivre : un seul reseau, et l'eau va d'un reservoir a l'autre. Un tuyau a
     * gaz de cuivre pose a cote ne s'y relie pas.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void addonFluidPipeJoinsPikoPipes(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 2), PikoBlocks.TANK.get());
        helper.setBlock(new BlockPos(4, 1, 2), PikoBlocks.TANK.get());
        TankBlockEntity source = helper.getBlockEntity(new BlockPos(0, 1, 2));
        TankBlockEntity target = helper.getBlockEntity(new BlockPos(4, 1, 2));
        source.tank().fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
        pipe(helper, new BlockPos(1, 1, 2), PikoBlocks.COPPER_FLUID_PIPE.get(), Direction.WEST);
        pipe(helper, new BlockPos(2, 1, 2), PikoTestContent.TEST_FLUID_PIPE.get(), null);
        pipe(helper, new BlockPos(3, 1, 2), PikoBlocks.COPPER_FLUID_PIPE.get(), null);
        pipe(helper, new BlockPos(2, 1, 3), PikoBlocks.COPPER_GAS_PIPE.get(), null);
        PipeBlock addon = (PipeBlock) PikoTestContent.TEST_FLUID_PIPE.get();
        helper.assertTrue(addon.tier().fluidRate() == 123, "debit de sortie du tuyau d'addon : " + addon.tier().fluidRate());
        helper.assertTrue(FluidPipeNetwork.of(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 2))).size() == 3,
                "cuivre, addon et cuivre font un seul reseau");
        helper.assertTrue(FluidPipeNetwork.of(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 3))).size() == 1,
                "le tuyau a gaz reste a part");
        helper.succeedWhen(() -> helper.assertTrue(target.tank().getFluid().is(Fluids.WATER) && target.tank().getFluidAmount() >= 500,
                "l'eau arrive : " + target.tank().getFluidAmount()));
    }

    private static void pipe(GameTestHelper helper, BlockPos pos, Block block, Direction extract) {
        helper.setBlock(pos, block);
        PipeBlock pipe = (PipeBlock) block;
        pipe.refresh(helper.getLevel(), helper.absolutePos(pos));
        if (extract != null) {
            pipe.setMode(helper.getLevel(), helper.absolutePos(pos), extract, SideMode.EXTRACT);
        }
    }

    private static void cable(GameTestHelper helper, Object block, int rate) {
        CableTier tier = ((CableBlock) block).tier();
        helper.assertTrue(tier.rate() == rate, block + " : debit " + tier.rate() + " au lieu de " + rate);
    }

    private static void battery(GameTestHelper helper, Object block, int capacity, int rate) {
        BatteryTier tier = ((BatteryBlock) block).tier();
        helper.assertTrue(tier.capacity() == capacity && tier.rate() == rate, block + " : " + tier);
    }

    private static void solar(GameTestHelper helper, Object block, int capacity, int rate) {
        SolarTier tier = ((SolarPanelBlock) block).tier();
        helper.assertTrue(tier.capacity() == capacity && tier.rate() == rate, block + " : " + tier.capacity() + ", " + tier.rate());
    }

    private static void pipe(GameTestHelper helper, Object block, PipeTier expected) {
        helper.assertTrue(((PipeBlock) block).tier().equals(expected), block + " : " + ((PipeBlock) block).tier());
    }
}

package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.block.MachineBlock;
import fr.piko.chem.ChemicalChamberBlockEntity;
import fr.piko.chem.ElectrolyzerBlockEntity;
import fr.piko.chem.GasGeneratorBlockEntity;
import fr.piko.chem.PumpBlockEntity;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.ForgeBlocks;
import fr.piko.forge.ForgeDrainBlockEntity;
import fr.piko.forge.ForgeMenu;
import fr.piko.pipe.PipeBlock;
import fr.piko.pipe.SideMode;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.reactor.ReactorControllerBlockEntity;
import fr.piko.reactor.ThermalPortBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Chimie stellaire : gaz, tuyaux a gaz, bonbonnes, pompe, electrolyse, generateurs, chambres chimiques, vapeur. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ChemistryGameTests {
    private static final FluidStack HYDROGEN = PikoFluids.get(PikoFluid.HYDROGEN).stack(5_000);

    private static void pipe(GameTestHelper helper, BlockPos pos, Block block, Direction extract) {
        helper.setBlock(pos, block);
        PipeBlock pipe = (PipeBlock) block;
        pipe.refresh(helper.getLevel(), helper.absolutePos(pos));
        if (extract != null) {
            pipe.setMode(helper.getLevel(), helper.absolutePos(pos), extract, SideMode.EXTRACT);
        }
    }

    /** Bonbonne d'hydrogene -> tuyau a gaz (extraction) -> bonbonne vide. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void gasPipeCarriesHydrogen(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 1), PikoBlocks.GAS_TANK.get());
        helper.setBlock(new BlockPos(2, 1, 1), PikoBlocks.GAS_TANK.get());
        TankBlockEntity source = helper.getBlockEntity(new BlockPos(0, 1, 1));
        TankBlockEntity target = helper.getBlockEntity(new BlockPos(2, 1, 1));
        source.tank().fill(HYDROGEN.copy(), IFluidHandler.FluidAction.EXECUTE);
        pipe(helper, new BlockPos(1, 1, 1), PikoBlocks.COPPER_GAS_PIPE.get(), Direction.WEST);
        helper.succeedWhen(() -> helper.assertTrue(PikoFluids.of(target.tank().getFluid()) == PikoFluid.HYDROGEN
                && target.tank().getFluidAmount() > 500, "l'hydrogene passe d'une bonbonne a l'autre"));
    }

    /** Un tuyau de liquide n'aspire pas de gaz ; une bonbonne refuse l'eau, un reservoir refuse les gaz. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void liquidsAndGasesStayApart(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 1), PikoBlocks.GAS_TANK.get());
        helper.setBlock(new BlockPos(2, 1, 1), PikoBlocks.TANK.get());
        TankBlockEntity gas = helper.getBlockEntity(new BlockPos(0, 1, 1));
        TankBlockEntity liquid = helper.getBlockEntity(new BlockPos(2, 1, 1));
        gas.tank().fill(HYDROGEN.copy(), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(gas.tank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.SIMULATE) == 0, "la bonbonne refuse l'eau");
        helper.assertTrue(liquid.tank().fill(HYDROGEN.copy(), IFluidHandler.FluidAction.SIMULATE) == 0, "le reservoir refuse l'hydrogene");
        pipe(helper, new BlockPos(1, 1, 1), PikoBlocks.COPPER_FLUID_PIPE.get(), Direction.WEST);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(gas.tank().getFluidAmount() == 5_000, "le tuyau de liquide n'a rien aspire");
            helper.succeed();
        });
    }

    /** Source d'eau -> pompe -> electrolyseur : hydrogene et oxygene, 2 pour 1. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void pumpFeedsElectrolyzer(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.WATER);
        helper.setBlock(new BlockPos(2, 2, 2), PikoBlocks.PUMP.get());
        helper.setBlock(new BlockPos(2, 3, 2), PikoBlocks.ELECTROLYZER.get());
        PumpBlockEntity pump = helper.getBlockEntity(new BlockPos(2, 2, 2));
        ElectrolyzerBlockEntity electrolyzer = helper.getBlockEntity(new BlockPos(2, 3, 2));
        pump.getEnergy().setStored(10_000);
        electrolyzer.getEnergy().setStored(40_000);
        helper.succeedWhen(() -> {
            helper.assertTrue(electrolyzer.hydrogen().getFluidAmount() >= 200, "hydrogene produit");
            helper.assertTrue(electrolyzer.oxygen().getFluidAmount() * 2 == electrolyzer.hydrogen().getFluidAmount(), "2 hydrogene pour 1 oxygene");
            helper.assertBlockPresent(Blocks.WATER, new BlockPos(2, 1, 2));
        });
    }

    /** Le generateur brule l'hydrogene ; il rend moins d'energie que l'electrolyse n'en coute. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hydrogenGeneratorMakesPower(GameTestHelper helper) {
        int perMb = GasGeneratorBlockEntity.Kind.HYDROGEN.output() / GasGeneratorBlockEntity.Kind.HYDROGEN.perTick();
        int cost = ElectrolyzerBlockEntity.ENERGY_PER_TICK / ElectrolyzerBlockEntity.HYDROGEN_PER_TICK;
        helper.assertTrue(perMb < cost, "pas d'energie infinie : " + perMb + " FE/mB rendus pour " + cost + " FE/mB couts");
        helper.setBlock(new BlockPos(1, 1, 1), PikoBlocks.HYDROGEN_GENERATOR.get());
        GasGeneratorBlockEntity generator = helper.getBlockEntity(new BlockPos(1, 1, 1));
        generator.tank().fill(PikoFluids.get(PikoFluid.HYDROGEN).stack(1_000), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            helper.assertTrue(generator.getEnergy().getEnergyStored() >= 750, "il produit de l'energie");
            helper.assertTrue(generator.tank().getFluidAmount() <= 950, "il consomme l'hydrogene");
        });
    }

    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void chambersMultiplyOres(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), PikoBlocks.CHEMICAL_INJECTOR.get());
        helper.setBlock(new BlockPos(3, 1, 3), PikoBlocks.NEBULA_DISSOLVER.get());
        ChemicalChamberBlockEntity injector = helper.getBlockEntity(new BlockPos(1, 1, 1));
        ChemicalChamberBlockEntity dissolver = helper.getBlockEntity(new BlockPos(3, 1, 3));
        for (ChemicalChamberBlockEntity chamber : new ChemicalChamberBlockEntity[] {injector, dissolver}) {
            chamber.getEnergy().setStored(80_000);
            chamber.guiItems().setStackInSlot(ChemicalChamberBlockEntity.INPUT, new ItemStack(Items.IRON_ORE));
            chamber.gas().fill(PikoFluids.get(chamber.kind().gas()).stack(100), IFluidHandler.FluidAction.EXECUTE);
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(injector.guiItems().getStackInSlot(ChemicalChamberBlockEntity.OUTPUT).is(PikoItems.IRON_DUST.get())
                    && injector.guiItems().getStackInSlot(ChemicalChamberBlockEntity.OUTPUT).getCount() == 4, "injecteur : 4 poudres de fer");
            helper.assertTrue(dissolver.guiItems().getStackInSlot(ChemicalChamberBlockEntity.OUTPUT).getCount() == 5, "dissolveur : 5 poudres de fer");
            helper.assertTrue(injector.gas().isEmpty() && dissolver.gas().isEmpty(), "100 mB de gaz par minerai");
        });
    }

    /** Reacteur avec un port thermique (2,2,3) rempli d'eau ; la turbine (2,2,4) recoit la vapeur et produit. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void thermalPortDrivesTurbine(GameTestHelper helper) {
        BlockPos center = new BlockPos(2, 2, 2);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            helper.setBlock(pos, PikoBlocks.REACTOR_CASING.get());
        }
        helper.setBlock(center, Blocks.AIR);
        helper.setBlock(new BlockPos(2, 2, 1), PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        helper.setBlock(new BlockPos(2, 2, 3), PikoBlocks.THERMAL_PORT.get());
        helper.setBlock(new BlockPos(2, 2, 4), PikoBlocks.STEAM_TURBINE.get());
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(new BlockPos(2, 2, 1));
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get()));
        ThermalPortBlockEntity port = helper.getBlockEntity(new BlockPos(2, 2, 3));
        port.water().fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
        GasGeneratorBlockEntity turbine = helper.getBlockEntity(new BlockPos(2, 2, 4));
        helper.succeedWhen(() -> {
            helper.assertTrue(port.water().getFluidAmount() < 4_000, "le port change l'eau en vapeur");
            helper.assertTrue(turbine.getEnergy().getEnergyStored() >= 800, "la turbine produit avec la vapeur");
        });
    }

    /** Deux ports thermiques sur le meme reacteur se partagent ses 40 mB/t de vapeur : ils ne la doublent pas. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void reactorSharesSteam(GameTestHelper helper) {
        BlockPos center = new BlockPos(2, 2, 2);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            helper.setBlock(pos, PikoBlocks.REACTOR_CASING.get());
        }
        helper.setBlock(center, Blocks.AIR);
        helper.setBlock(new BlockPos(2, 2, 1), PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(new BlockPos(2, 2, 1));
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get()));
        BlockPos[] ports = {new BlockPos(2, 2, 3), new BlockPos(3, 2, 2)};
        BlockPos[] turbines = {new BlockPos(2, 2, 4), new BlockPos(4, 2, 2)};
        for (int i = 0; i < 2; i++) {
            helper.setBlock(ports[i], PikoBlocks.THERMAL_PORT.get());
            helper.setBlock(turbines[i], PikoBlocks.STEAM_TURBINE.get());
            helper.<ThermalPortBlockEntity>getBlockEntity(ports[i]).water().fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
        }
        long start = helper.getTick();
        helper.runAfterDelay(60, () -> {
            int used = 0;
            for (BlockPos port : ports) {
                used += 4_000 - helper.<ThermalPortBlockEntity>getBlockEntity(port).water().getFluidAmount();
            }
            long ticks = helper.getTick() - start + 1;
            helper.assertTrue(used > 0, "la vapeur est produite");
            helper.assertTrue(used <= ThermalPortBlockEntity.STEAM_PER_TICK * ticks,
                    "deux ports ne depassent pas 40 mB/t a eux deux (" + used + " mB en " + ticks + " ticks)");
            helper.succeed();
        });
    }

    /**
     * Un tuyau a gaz Piko ne recoit rien qu'on lui pousse, il aspire : regle en extraction cote port thermique (2,2,3), il en tire la
     * vapeur jusqu'a la turbine (2,1,4), qui ne touche pas le port.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void gasPipeDrawsSteamFromThermalPort(GameTestHelper helper) {
        BlockPos center = new BlockPos(2, 2, 2);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            helper.setBlock(pos, PikoBlocks.REACTOR_CASING.get());
        }
        helper.setBlock(center, Blocks.AIR);
        helper.setBlock(new BlockPos(2, 2, 1), PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        helper.setBlock(new BlockPos(2, 2, 3), PikoBlocks.THERMAL_PORT.get());
        helper.setBlock(new BlockPos(2, 1, 4), PikoBlocks.STEAM_TURBINE.get());
        pipe(helper, new BlockPos(2, 2, 4), PikoBlocks.COPPER_GAS_PIPE.get(), Direction.NORTH);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(new BlockPos(2, 2, 1));
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get()));
        ThermalPortBlockEntity port = helper.getBlockEntity(new BlockPos(2, 2, 3));
        port.water().fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
        GasGeneratorBlockEntity turbine = helper.getBlockEntity(new BlockPos(2, 1, 4));
        helper.succeedWhen(() -> {
            helper.assertTrue(port.water().getFluidAmount() < 4_000, "le port change l'eau en vapeur");
            helper.assertTrue(turbine.getEnergy().getEnergyStored() >= 800, "la vapeur passe par le tuyau jusqu'a la turbine");
        });
    }

    private static final BlockPos FORGE_DRAIN = new BlockPos(5, 2, 3);

    /** Forge d'un etage : sol 3x3 (un chauffage sans courant), drain (5,2,3) tourne vers l'est, controleur (3,2,1). */
    private static fr.piko.forge.ForgeControllerBlockEntity smallForge(GameTestHelper helper) {
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), x == 2 && z == 2 ? PikoBlocks.INDUCTION_HEATER.get() : PikoBlocks.FORGE_BRICKS.get());
            }
        }
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                if ((x == 1 || x == 5) != (z == 1 || z == 5)) {
                    helper.setBlock(new BlockPos(x, 2, z), PikoBlocks.FORGE_BRICKS.get());
                }
            }
        }
        helper.setBlock(FORGE_DRAIN, PikoBlocks.FORGE_DRAIN.get().defaultBlockState().setValue(ForgeBlocks.Drain.FACING, Direction.EAST));
        helper.setBlock(new BlockPos(3, 2, 1), PikoBlocks.FORGE_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        return helper.getBlockEntity(new BlockPos(3, 2, 1));
    }

    /** De l'hydrogene au fond de la forge ne bloque pas le drain : il sort le metal, le gaz reste pour chauffer. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeDrainSkipsGas(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        helper.setBlock(new BlockPos(6, 2, 3), PikoBlocks.TANK.get());
        forge.addFluid(PikoFluids.get(PikoFluid.HYDROGEN).stack(2_000));
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_IRON).stack(288));
        TankBlockEntity tank = helper.getBlockEntity(new BlockPos(6, 2, 3));
        helper.succeedWhen(() -> {
            helper.assertTrue(PikoFluids.of(tank.tank().getFluid()) == PikoFluid.MOLTEN_IRON && tank.tank().getFluidAmount() == 288,
                    "le fer sort par le drain malgre l'hydrogene en dessous");
            helper.assertTrue(forge.fluids().stream().anyMatch(stack -> PikoFluids.of(stack) == PikoFluid.HYDROGEN), "l'hydrogene reste dans la forge");
        });
    }

    /**
     * Du plasma au fond de la forge ne bloque pas le drain non plus : comme les gaz, il reste pour chauffer et le metal sort. Avant,
     * le plasma (un liquide) devenait la couche du bas, et une table de moulage, qui le refuse, ne recevait plus rien.
     */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeDrainSkipsPlasma(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        helper.setBlock(new BlockPos(6, 2, 3), PikoBlocks.TANK.get());
        forge.addFluid(PikoFluids.get(PikoFluid.STELLAR_PLASMA).stack(500));
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_IRON).stack(288));
        TankBlockEntity tank = helper.getBlockEntity(new BlockPos(6, 2, 3));
        helper.succeedWhen(() -> {
            helper.assertTrue(PikoFluids.of(tank.tank().getFluid()) == PikoFluid.MOLTEN_IRON && tank.tank().getFluidAmount() == 288,
                    "le fer sort par le drain malgre le plasma en dessous : " + tank.tank().getFluid().getAmount());
            helper.assertTrue(forge.fluids().stream().anyMatch(stack -> PikoFluids.of(stack) == PikoFluid.STELLAR_PLASMA), "le plasma reste dans la forge");
        });
    }

    /** Le drain pousse sur toutes ses faces hors de la forge : un reservoir pose au-dessus de lui recoit le metal, sans rien tourner. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeDrainPushesOnEverySide(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        helper.setBlock(FORGE_DRAIN.above(), PikoBlocks.TANK.get());
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_IRON).stack(288));
        TankBlockEntity tank = helper.getBlockEntity(FORGE_DRAIN.above());
        helper.succeedWhen(() -> helper.assertTrue(PikoFluids.of(tank.tank().getFluid()) == PikoFluid.MOLTEN_IRON && tank.tank().getFluidAmount() == 288,
                "le fer sort par le haut du drain : " + tank.tank().getFluidAmount()));
    }

    /**
     * La cle fixe le drain sur une face, comme le fournisseur : un coup sur sa face du bas, il ne pousse plus que vers le haut ; le reservoir
     * de l'est n'a rien. Le reglage survit a la sauvegarde ; le modele ne tourne pas.
     */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeDrainWrenchFixesASide(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        helper.setBlock(FORGE_DRAIN.above(), PikoBlocks.TANK.get());
        helper.setBlock(FORGE_DRAIN.east(), PikoBlocks.TANK.get());
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_drain_wrench", net.minecraft.world.level.GameType.SURVIVAL);
        PatternProviderSidesGameTests.wrench(helper, player, FORGE_DRAIN, Direction.DOWN);
        ForgeDrainBlockEntity drain = helper.getBlockEntity(FORGE_DRAIN);
        helper.assertTrue(drain.pushSide() == Direction.UP, "un coup en bas : il pousse vers le haut : " + drain.pushSide());
        helper.assertTrue(helper.getBlockState(FORGE_DRAIN).getValue(ForgeBlocks.Drain.FACING) == Direction.EAST, "le modele ne tourne pas");
        var registries = helper.getLevel().registryAccess();
        var saved = drain.saveWithoutMetadata(registries);
        drain.setPushSide(null);
        drain.loadWithComponents(saved, registries);
        helper.assertTrue(drain.pushSide() == Direction.UP, "relu apres sauvegarde");
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_IRON).stack(288));
        TankBlockEntity up = helper.getBlockEntity(FORGE_DRAIN.above());
        TankBlockEntity east = helper.getBlockEntity(FORGE_DRAIN.east());
        helper.succeedWhen(() -> {
            helper.assertTrue(up.tank().getFluidAmount() == 288, "le haut recoit tout : " + up.tank().getFluidAmount());
            helper.assertTrue(east.tank().isEmpty(), "l'est n'a rien");
        });
    }

    /**
     * Reglage « avec un signal », comme le robinet de Tinkers : sans signal, rien ne sort, ni pousse ni tire par un tuyau ; un bloc de
     * redstone pose sur le drain l'ouvre, et le fer sort.
     */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeDrainWaitsForRedstoneSignal(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        helper.setBlock(FORGE_DRAIN.east(), PikoBlocks.TANK.get());
        ForgeDrainBlockEntity drain = helper.getBlockEntity(FORGE_DRAIN);
        drain.setRedstone(ForgeDrainBlockEntity.Redstone.WITH_SIGNAL);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_IRON).stack(288));
        TankBlockEntity tank = helper.getBlockEntity(FORGE_DRAIN.east());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(forge.isFormed(), "forge formee")).thenIdle(20).thenExecute(() -> {
            helper.assertTrue(tank.tank().isEmpty(), "sans signal, rien ne sort : " + tank.tank().getFluidAmount());
            helper.assertTrue(drain.fluids.drain(144, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "un tuyau n'en tire rien non plus");
            helper.setBlock(FORGE_DRAIN.above(), Blocks.REDSTONE_BLOCK);
        }).thenWaitUntil(() -> helper.assertTrue(tank.tank().getFluidAmount() == 288, "avec le signal, le fer sort : " + tank.tank().getFluidAmount()))
                .thenSucceed();
    }

    /** Reglage « sans signal » : un bloc de redstone sur le drain le ferme ; retire, le fer sort. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeDrainStopsOnRedstoneSignal(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        helper.setBlock(FORGE_DRAIN.east(), PikoBlocks.TANK.get());
        helper.setBlock(FORGE_DRAIN.above(), Blocks.REDSTONE_BLOCK);
        ForgeDrainBlockEntity drain = helper.getBlockEntity(FORGE_DRAIN);
        drain.setRedstone(ForgeDrainBlockEntity.Redstone.WITHOUT_SIGNAL);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_IRON).stack(288));
        TankBlockEntity tank = helper.getBlockEntity(FORGE_DRAIN.east());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(forge.isFormed(), "forge formee")).thenIdle(20).thenExecute(() -> {
            helper.assertTrue(tank.tank().isEmpty(), "le signal l'arrete : " + tank.tank().getFluidAmount());
            helper.setBlock(FORGE_DRAIN.above(), Blocks.AIR);
        }).thenWaitUntil(() -> helper.assertTrue(tank.tank().getFluidAmount() == 288, "sans signal, le fer sort : " + tank.tank().getFluidAmount()))
                .thenSucceed();
    }

    /** Par defaut, le drain ignore la redstone, comme avant : un bloc de redstone pose dessus ne l'arrete pas. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeDrainIgnoresRedstoneByDefault(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        helper.setBlock(FORGE_DRAIN.east(), PikoBlocks.TANK.get());
        helper.setBlock(FORGE_DRAIN.above(), Blocks.REDSTONE_BLOCK);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_IRON).stack(288));
        TankBlockEntity tank = helper.getBlockEntity(FORGE_DRAIN.east());
        helper.succeedWhen(() -> helper.assertTrue(tank.tank().getFluidAmount() == 288, "le fer sort malgre le signal : " + tank.tank().getFluidAmount()));
    }

    /**
     * Un clic droit main vide passe au reglage suivant : toujours, avec un signal, sans signal, puis de nouveau toujours. Une pierre en main,
     * le clic la pose contre le drain sans toucher au reglage. Le reglage survit a la sauvegarde ; un drain d'avant (sans la cle) coule
     * toujours.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void forgeDrainClickCyclesRedstone(GameTestHelper helper) {
        smallForge(helper);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_drain_redstone", net.minecraft.world.level.GameType.SURVIVAL);
        ForgeDrainBlockEntity drain = helper.getBlockEntity(FORGE_DRAIN);
        helper.assertTrue(drain.redstone() == ForgeDrainBlockEntity.Redstone.ALWAYS, "toujours, par defaut");
        rightClick(helper, player, FORGE_DRAIN, Direction.EAST);
        helper.assertTrue(drain.redstone() == ForgeDrainBlockEntity.Redstone.WITH_SIGNAL, "un clic : avec un signal : " + drain.redstone());
        rightClick(helper, player, FORGE_DRAIN, Direction.EAST);
        helper.assertTrue(drain.redstone() == ForgeDrainBlockEntity.Redstone.WITHOUT_SIGNAL, "deux clics : sans signal : " + drain.redstone());
        rightClick(helper, player, FORGE_DRAIN, Direction.EAST);
        helper.assertTrue(drain.redstone() == ForgeDrainBlockEntity.Redstone.ALWAYS, "trois clics : de nouveau toujours : " + drain.redstone());

        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        rightClick(helper, player, FORGE_DRAIN, Direction.EAST);
        helper.assertTrue(drain.redstone() == ForgeDrainBlockEntity.Redstone.ALWAYS, "une pierre en main ne change rien : " + drain.redstone());
        helper.assertBlockPresent(Blocks.STONE, FORGE_DRAIN.east());

        var registries = helper.getLevel().registryAccess();
        drain.setRedstone(ForgeDrainBlockEntity.Redstone.WITH_SIGNAL);
        var saved = drain.saveWithoutMetadata(registries);
        drain.setRedstone(ForgeDrainBlockEntity.Redstone.ALWAYS);
        drain.loadWithComponents(saved, registries);
        helper.assertTrue(drain.redstone() == ForgeDrainBlockEntity.Redstone.WITH_SIGNAL, "relu apres sauvegarde : " + drain.redstone());
        saved.remove("redstone");
        drain.loadWithComponents(saved, registries);
        helper.assertTrue(drain.redstone() == ForgeDrainBlockEntity.Redstone.ALWAYS, "un drain d'avant coule toujours : " + drain.redstone());
        helper.succeed();
    }

    /**
     * Le bloc montre le reglage (REDSTONE : le voyant) et son effet (OPEN : le filet de metal), tout de suite : au changement de reglage
     * (en direct ou au clic droit) et quand un levier pose sur le drain bascule.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void forgeDrainStateFollowsRedstone(GameTestHelper helper) {
        smallForge(helper);
        ForgeDrainBlockEntity drain = helper.getBlockEntity(FORGE_DRAIN);
        BlockPos lever = FORGE_DRAIN.above();
        helper.setBlock(lever, Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE,
                net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        assertDrainState(helper, true, ForgeDrainBlockEntity.Redstone.ALWAYS, "par defaut : ouvert, voyant eteint");
        drain.setRedstone(ForgeDrainBlockEntity.Redstone.WITH_SIGNAL);
        assertDrainState(helper, false, ForgeDrainBlockEntity.Redstone.WITH_SIGNAL, "avec un signal, levier baisse : ferme");
        helper.pullLever(lever);
        assertDrainState(helper, true, ForgeDrainBlockEntity.Redstone.WITH_SIGNAL, "le levier leve l'ouvre tout de suite");
        drain.setRedstone(ForgeDrainBlockEntity.Redstone.WITHOUT_SIGNAL);
        assertDrainState(helper, false, ForgeDrainBlockEntity.Redstone.WITHOUT_SIGNAL, "sans signal, levier leve : ferme");
        helper.pullLever(lever);
        assertDrainState(helper, true, ForgeDrainBlockEntity.Redstone.WITHOUT_SIGNAL, "le levier baisse le rouvre");
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_drain_state", net.minecraft.world.level.GameType.SURVIVAL);
        rightClick(helper, player, FORGE_DRAIN, Direction.EAST);
        assertDrainState(helper, true, ForgeDrainBlockEntity.Redstone.ALWAYS, "un clic : toujours, voyant eteint");
        rightClick(helper, player, FORGE_DRAIN, Direction.EAST);
        assertDrainState(helper, false, ForgeDrainBlockEntity.Redstone.WITH_SIGNAL, "deux clics : avec un signal, ferme");
        helper.succeed();
    }

    /**
     * Un drain regle avant cette mise a jour : son reglage est dans le NBT, son etat de bloc est celui par defaut (ouvert, toujours). Relu, il
     * ne touche pas a l'etat pendant le chargement, puis le recale au premier tick, meme hors d'une forge formee (ici, il est seul).
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void forgeDrainStateCatchesUpAfterLoad(GameTestHelper helper) {
        helper.setBlock(FORGE_DRAIN, PikoBlocks.FORGE_DRAIN.get().defaultBlockState().setValue(ForgeBlocks.Drain.FACING, Direction.EAST));
        ForgeDrainBlockEntity drain = helper.getBlockEntity(FORGE_DRAIN);
        var registries = helper.getLevel().registryAccess();
        var saved = drain.saveWithoutMetadata(registries);
        saved.putByte("redstone", (byte) ForgeDrainBlockEntity.Redstone.WITH_SIGNAL.ordinal());
        drain.loadWithComponents(saved, registries);
        assertDrainState(helper, true, ForgeDrainBlockEntity.Redstone.ALWAYS, "pas de setBlock pendant le chargement");
        helper.succeedWhen(() -> assertDrainState(helper, false, ForgeDrainBlockEntity.Redstone.WITH_SIGNAL, "recale au premier tick"));
    }

    /** Filet de securite : un etat de bloc qui ne suit plus le reglage est recale par le controleur de la forge en 20 ticks au plus. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeControllerResyncsDrainState(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        ForgeDrainBlockEntity drain = helper.getBlockEntity(FORGE_DRAIN);
        var stale = helper.getBlockState(FORGE_DRAIN);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(forge.isFormed(), "forge formee")).thenExecute(() -> {
            drain.setRedstone(ForgeDrainBlockEntity.Redstone.WITH_SIGNAL);
            // l'ancien etat remis sans prevenir personne, comme si un changement avait ete manque
            helper.getLevel().setBlock(helper.absolutePos(FORGE_DRAIN), stale, Block.UPDATE_CLIENTS);
            assertDrainState(helper, true, ForgeDrainBlockEntity.Redstone.ALWAYS, "etat perime");
        }).thenExecuteAfter(21, () -> assertDrainState(helper, false, ForgeDrainBlockEntity.Redstone.WITH_SIGNAL, "recale par le controleur"))
                .thenSucceed();
    }

    private static void assertDrainState(GameTestHelper helper, boolean open, ForgeDrainBlockEntity.Redstone mode, String why) {
        var state = helper.getBlockState(FORGE_DRAIN);
        helper.assertTrue(state.getValue(ForgeBlocks.Drain.OPEN) == open && state.getValue(ForgeBlocks.Drain.REDSTONE) == mode, why + " : " + state);
    }

    // clic droit du joueur sur une face du bloc, avec ce qu'il a en main, comme en jeu (le bloc d'abord, puis l'objet)
    private static void rightClick(GameTestHelper helper, ServerPlayer player, BlockPos pos, Direction face) {
        BlockPos at = helper.absolutePos(pos);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at).relative(face, 0.5), face, at, false);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND, hit);
    }

    /**
     * Un drain d'un monde d'avant (sans sides_checked) poussait par sa face FACING seule. Avec seulement son reservoir devant, il passe a toutes
     * les faces ; avec un second reservoir a cote, il garde sa face (sinon le metal partirait aussi la-bas).
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void oldForgeDrainKeepsItsFaceWhenNeeded(GameTestHelper helper) {
        smallForge(helper);
        helper.setBlock(FORGE_DRAIN.east(), PikoBlocks.TANK.get());
        ForgeDrainBlockEntity drain = oldDrain(helper);
        helper.assertTrue(drain.targets().size() == 1 && drain.pushSide() == null, "son reservoir seul : toutes les faces");
        helper.setBlock(FORGE_DRAIN.above(), PikoBlocks.TANK.get());
        drain = oldDrain(helper);
        helper.assertTrue(drain.targets().size() == 1 && drain.pushSide() == Direction.EAST, "un second reservoir : il garde l'est");
        helper.succeed();
    }

    // le drain de la petite forge, relu comme une entite d'un monde d'avant
    private static ForgeDrainBlockEntity oldDrain(GameTestHelper helper) {
        ForgeDrainBlockEntity drain = helper.getBlockEntity(FORGE_DRAIN);
        var registries = helper.getLevel().registryAccess();
        var tag = drain.saveWithoutMetadata(registries);
        tag.remove("sides_checked");
        tag.remove("push_side");
        drain.loadWithComponents(tag, registries);
        return drain;
    }

    /**
     * Le reacteur donne 5 mB/t de plasma, la forge n'en brule que 1 mB/t : elle n'en prend que 1 000 mB, sinon le plasma remplirait
     * ses 4 000 mB et plus rien ne fondrait. Le metal, lui, entre toujours.
     */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeTakesLimitedPlasma(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(forge.isFormed(), "forge formee")).thenExecute(() -> {
            IFluidHandler drain = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(FORGE_DRAIN), Direction.EAST);
            int plasma = drain.fill(PikoFluids.get(PikoFluid.STELLAR_PLASMA).stack(3_000), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(plasma == 1_000, "la forge ne prend que 1 000 mB de plasma : " + plasma);
            helper.assertTrue(drain.fill(PikoFluids.get(PikoFluid.STELLAR_PLASMA).stack(100), IFluidHandler.FluidAction.EXECUTE) == 0,
                    "pas un mB de plus");
            helper.assertTrue(drain.fill(PikoFluids.get(PikoFluid.MOLTEN_IRON).stack(288), IFluidHandler.FluidAction.EXECUTE) == 288,
                    "le metal entre toujours");
        }).thenSucceed();
    }

    /**
     * Maj + clic sur une couche de l'interface la purge (c'est un bouton du menu : son numero est celui de la couche). Une forge
     * bloquee par une couche dont on ne veut plus repart ; les autres couches restent.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void forgePurgesALayer(GameTestHelper helper) {
        fr.piko.forge.ForgeControllerBlockEntity forge = smallForge(helper);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_IRON).stack(288));
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_GOLD).stack(144));
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("piko_forge".getBytes()), "piko_forge"));
        ForgeMenu menu = new ForgeMenu(1, player.getInventory(), helper.absolutePos(new BlockPos(3, 2, 1)));
        helper.assertTrue(menu.clickMenuButton(player, 1), "le bouton de la couche 1 purge");
        helper.assertTrue(forge.fluids().size() == 1 && PikoFluids.of(forge.fluids().getFirst()) == PikoFluid.MOLTEN_IRON,
                "l'or est purge, le fer reste : " + forge.fluids());
        helper.assertFalse(menu.clickMenuButton(player, 5), "une couche qui n'existe pas : rien");
        helper.succeed();
    }

    /** Chauffage sans courant, mais de l'hydrogene dans la forge : elle chauffe quand meme. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void forgeBurnsHydrogen(GameTestHelper helper) {
        for (int x = 2; x <= 4; x++) {
            for (int z = 2; z <= 4; z++) {
                helper.setBlock(new BlockPos(x, 1, z), x == 2 && z == 2 ? PikoBlocks.INDUCTION_HEATER.get() : PikoBlocks.FORGE_BRICKS.get());
            }
        }
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                if ((x == 1 || x == 5) != (z == 1 || z == 5)) {
                    helper.setBlock(new BlockPos(x, 2, z), PikoBlocks.FORGE_BRICKS.get());
                }
            }
        }
        helper.setBlock(new BlockPos(3, 2, 1), PikoBlocks.FORGE_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        fr.piko.forge.ForgeControllerBlockEntity forge = helper.getBlockEntity(new BlockPos(3, 2, 1));
        forge.addFluid(PikoFluids.get(PikoFluid.HYDROGEN).stack(2_000));
        helper.succeedWhen(() -> helper.assertTrue(forge.temperature() >= 900, "l'hydrogene chauffe la forge (" + forge.temperature() + ")"));
    }
}

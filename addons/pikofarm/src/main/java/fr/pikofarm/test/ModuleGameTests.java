package fr.pikofarm.test;

import fr.piko.api.machine.module.MachineModuleBlock;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.disintegrator.DisintegratorBlockEntity;
import fr.pikofarm.machine.module.FarmModuleBlock;
import fr.pikofarm.machine.module.ModuleBayBlock;
import fr.pikofarm.machine.module.ModuleBayBlockEntity;
import fr.pikofarm.machine.module.ModuleBayData;
import fr.pikofarm.machine.FarmModularMachineBlock;
import fr.pikofarm.machine.MachinePort;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.machine.module.ModuleItem;
import fr.pikofarm.logic.RedstoneMode;
import fr.pikofarm.registry.FarmComponents;
import net.minecraft.world.level.block.Blocks;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import fr.pikofarm.research.ResearchTree;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** La baie a modules : un bloc colle a la machine, ou l'on range les modules ; il montre ce qu'il porte. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ModuleGameTests {
    private ModuleGameTests() {}

    static final BlockPos ABOVE = new BlockPos(1, 2, 1);

    private static boolean linked(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(MachineModuleBlock.LINKED);
    }

    /** Pose une baie en {@code pos}, collee a son support par sa face {@code facing} opposee, et y range les modules dans l'ordre. */
    static ModuleBayBlockEntity bay(GameTestHelper helper, BlockPos pos, Direction facing, Item... modules) {
        helper.setBlock(pos, FarmBlocks.MODULE_BAY.get().defaultBlockState().setValue(FarmModuleBlock.FACING, facing));
        ModuleBayBlockEntity bay = (ModuleBayBlockEntity) helper.getBlockEntity(pos);
        for (int i = 0; i < modules.length; i++) {
            ItemStack rest = bay.items().insertItem(i, new ItemStack(modules[i]), false);
            helper.assertTrue(rest.isEmpty(), "la baie prend " + modules[i]);
        }
        return bay;
    }

    @GameTest(template = "empty")
    public static void speedModuleInABayIsFaster(GameTestHelper helper) {
        DisintegratorBlockEntity machine = DisintegratorGameTests.place(helper, DisintegratorGameTests.MACHINE, true);
        bay(helper, ABOVE, Direction.UP, FarmItems.SPEED_MODULE.get());
        machine.items().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 8));
        helper.runAtTickTime(5, () -> helper.assertTrue(linked(helper, ABOVE), "la baie doit etre reliee"));
        helper.runAtTickTime(78, () -> {
            ItemStack out = machine.items().getStackInSlot(1);
            helper.assertTrue(out.is(FarmItems.RAW_MATTER.get()), "avec un module de vitesse, le cycle fait 67 ticks ; obtenu " + out);
            helper.succeed();
        });
    }

    /** Une baie par machine : la seconde reste grise, comme une baie collee a une baie. */
    @GameTest(template = "empty")
    public static void oneBayPerMachine(GameTestHelper helper) {
        DisintegratorGameTests.place(helper, new BlockPos(0, 1, 1), false);
        BlockPos side = new BlockPos(1, 1, 1), top = new BlockPos(0, 2, 1), far = new BlockPos(2, 1, 1);
        bay(helper, side, Direction.EAST);
        bay(helper, top, Direction.UP);
        bay(helper, far, Direction.EAST);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(linked(helper, side) != linked(helper, top), "une seule des deux baies de la machine est reliee");
            helper.assertFalse(linked(helper, far), "une baie contre une baie reste seule");
            helper.succeed();
        });
    }

    /**
     * Deux synthetiseurs empiles, la baie entre eux : elle reste a celui sur lequel on l'a posee, quel que soit l'ordre (un bug signale
     * du 27 novembre : poser un synthetiseur sur la baie l'eteignait).
     */
    @GameTest(template = "empty")
    public static void bayBetweenTwoStackedMachinesStaysWithItsSupport(GameTestHelper helper) {
        BlockPos lower = new BlockPos(1, 1, 1), middle = lower.above(), upper = lower.above(2);
        BlockPos hung = new BlockPos(3, 2, 1);
        helper.setBlock(lower, FarmBlocks.SYNTHESIZER.get());
        bay(helper, middle, Direction.UP, FarmItems.SPEED_MODULE.get());
        // la seconde paire : la baie pend sous la machine du haut (posee contre son dessous)
        helper.setBlock(hung.below(), FarmBlocks.SYNTHESIZER.get());
        helper.setBlock(hung.above(), FarmBlocks.SYNTHESIZER.get());
        bay(helper, hung, Direction.DOWN, FarmItems.SPEED_MODULE.get());
        helper.runAtTickTime(3, () -> {
            helper.assertTrue(linked(helper, middle), "la baie posee sur la machine du bas est reliee");
            helper.setBlock(upper, FarmBlocks.SYNTHESIZER.get());
        });
        helper.runAtTickTime(8, () -> {
            helper.assertTrue(linked(helper, middle), "une machine posee sur la baie ne l'eteint pas");
            helper.assertTrue(modules(helper, lower).contains(helper.absolutePos(middle)), "la machine du bas garde sa baie");
            helper.assertFalse(modules(helper, upper).contains(helper.absolutePos(middle)), "la machine du haut ne la prend pas");
            helper.assertTrue(linked(helper, hung), "la baie pendue sous la machine du haut est reliee");
            helper.assertTrue(modules(helper, hung.above()).contains(helper.absolutePos(hung)), "elle va a la machine du haut");
            helper.assertFalse(modules(helper, hung.below()).contains(helper.absolutePos(hung)), "pas a celle du bas");
            helper.succeed();
        });
    }

    private static java.util.List<BlockPos> modules(GameTestHelper helper, BlockPos machine) {
        return ((fr.pikofarm.machine.FarmMachineBlockEntity) helper.getBlockEntity(machine)).modules().modules();
    }

    /** Une case, un module ; et pas plus de modules d'un type que son plafond (3 vitesse, 3 efficacite, 1 condensateur, 1 precision). */
    @GameTest(template = "empty")
    public static void bayTakesModulesUpToTheirCaps(GameTestHelper helper) {
        ModuleBayBlockEntity bay = bay(helper, new BlockPos(1, 1, 1), Direction.UP, FarmItems.SPEED_MODULE.get(), FarmItems.SPEED_MODULE.get(),
                FarmItems.SPEED_MODULE.get());
        helper.assertValueEqual(bay.items().insertItem(3, new ItemStack(FarmItems.SPEED_MODULE.get()), true).getCount(), 1,
                "un quatrieme module de vitesse est refuse");
        helper.assertValueEqual(bay.items().insertItem(3, new ItemStack(Items.STONE), true).getCount(), 1, "la baie ne prend que des modules");
        ModuleBayBlockEntity other = bay(helper, new BlockPos(1, 1, 0), Direction.UP, FarmItems.CONDENSER_MODULE.get(),
                FarmItems.PRECISION_MODULE.get());
        helper.assertValueEqual(other.items().insertItem(2, new ItemStack(FarmItems.CONDENSER_MODULE.get()), true).getCount(), 1,
                "un seul condensateur");
        helper.assertValueEqual(other.items().insertItem(2, new ItemStack(FarmItems.PRECISION_MODULE.get()), true).getCount(), 1,
                "un seul module de precision");
        helper.assertValueEqual(other.items().insertItem(2, new ItemStack(FarmItems.EFFICIENCY_MODULE.get(), 4), false).getCount(), 3,
                "une case prend un seul module");
        helper.succeed();
    }

    /** La baie montre ce qu'elle porte : ses donnees de modele disent le module de chaque case, dans l'ordre. */
    @GameTest(template = "empty")
    public static void bayModelDataFollowsItems(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        ModuleBayBlockEntity bay = bay(helper, pos, Direction.UP, FarmItems.SPEED_MODULE.get());
        bay.items().insertItem(2, new ItemStack(FarmItems.PRECISION_MODULE.get()), false);
        helper.assertValueEqual(java.util.Arrays.asList(bay.getModelData().get(ModuleBayData.KINDS)),
                java.util.List.of(ModuleKind.SPEED, ModuleKind.NONE, ModuleKind.PRECISION, ModuleKind.NONE), "les cartouches des cases");
        bay.items().extractItem(0, 1, false);
        bay.items().extractItem(2, 1, false);
        helper.assertValueEqual(java.util.Arrays.asList(bay.getModelData().get(ModuleBayData.KINDS)),
                java.util.List.of(ModuleKind.NONE, ModuleKind.NONE, ModuleKind.NONE, ModuleKind.NONE), "les modules retires, les cases se vident");
        helper.succeed();
    }

    /** La baie n'a plus d'etat par case : sa face et sa liaison seulement. */
    @GameTest(template = "empty")
    public static void bayHasTwelveStates(GameTestHelper helper) {
        helper.assertValueEqual(FarmBlocks.MODULE_BAY.get().getStateDefinition().getPossibleStates().size(), 12, "etats de la baie");
        helper.succeed();
    }

    /** La machine compte ses modules sur le bloc-entite de la baie reliee. */
    @GameTest(template = "empty")
    public static void bayCountsFromItsBlockEntity(GameTestHelper helper) {
        DisintegratorBlockEntity machine = DisintegratorGameTests.place(helper, DisintegratorGameTests.MACHINE, true);
        ModuleBayBlockEntity bay = bay(helper, ABOVE, Direction.UP, FarmItems.SPEED_MODULE.get(), FarmItems.SPEED_MODULE.get(),
                FarmItems.PRECISION_MODULE.get());
        helper.runAtTickTime(5, () -> {
            helper.assertValueEqual(bay.count(ModuleKind.SPEED), 2, "deux modules de vitesse dans la baie");
            helper.assertValueEqual(machine.moduleCount(ModuleKind.SPEED), 2, "la machine compte deux modules de vitesse");
            helper.assertValueEqual(machine.moduleCount(ModuleKind.PRECISION), 1, "et un de precision");
            helper.assertValueEqual(machine.moduleCount(ModuleKind.EFFICIENCY), 0, "et aucun d'efficacite");
            helper.succeed();
        });
    }

    /** Une machine a modules a peu d'etats : une seule prise, et pas encore de palier ici (112 = 4 faces x 2 x 2 x 7 prises). */
    @GameTest(template = "empty")
    public static void modularMachineHasFewStates(GameTestHelper helper) {
        int states = FarmBlocks.SPECTROMETER.get().getStateDefinition().getPossibleStates().size();
        int tiers = FarmBlocks.SPECTROMETER.get().getStateDefinition().getProperty("tier") == null ? 1 : 4;
        helper.assertValueEqual(states, 112 * tiers, "etats du spectrometre");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void condenserHalfWithoutResearch(GameTestHelper helper) {
        DisintegratorBlockEntity machine = DisintegratorGameTests.place(helper, DisintegratorGameTests.MACHINE, false);
        helper.assertValueEqual(machine.getEnergy().getMaxEnergyStored(), 10_000, "la reserve de base");
        ModuleBayBlockEntity bay = bay(helper, ABOVE, Direction.UP, FarmItems.CONDENSER_MODULE.get());
        helper.runAtTickTime(5, () -> {
            helper.assertValueEqual(machine.getEnergy().getMaxEnergyStored(), 25_000, "sans la recherche d'energie, le condensateur fait x2,5");
            bay.items().extractItem(0, 1, false);
        });
        helper.runAtTickTime(10, () -> {
            helper.assertValueEqual(machine.getEnergy().getMaxEnergyStored(), 10_000, "le condensateur retire de la baie, la reserve revient");
            helper.succeed();
        });
    }

    /** le serveur et l'ordinateur ne prennent pas de modules, et n'empechent pas non plus une baie voisine de se relier. */
    @GameTest(template = "empty")
    public static void serverAndComputerDoNotBlockModules(GameTestHelper helper) {
        DisintegratorGameTests.place(helper, new BlockPos(0, 1, 1), false);
        bay(helper, new BlockPos(1, 1, 1), Direction.EAST, FarmItems.SPEED_MODULE.get());
        DnaServerGameTests.server(helper, new BlockPos(2, 1, 1), false);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 2), ItemStack.EMPTY, 0);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(linked(helper, new BlockPos(1, 1, 1)), "la baie reste reliee a la machine malgre le serveur et l'ordinateur");
            helper.succeed();
        });
    }

    /** L'energie au-dela de la reserve reduite tient a la relecture : le plein effet du condensateur est connu des le chargement. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void condenserEnergySurvivesReload(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.ENERGY_RESEARCH), 0);
        BlockPos at = new BlockPos(1, 2, 1);
        DisintegratorGameTests.place(helper, at, false);
        bay(helper, new BlockPos(2, 2, 1), Direction.EAST, FarmItems.CONDENSER_MODULE.get());
        int[] full = new int[1];
        helper.runAtTickTime(50, () -> {
            DisintegratorBlockEntity machine = (DisintegratorBlockEntity) helper.getBlockEntity(at);
            full[0] = machine.getEnergy().getMaxEnergyStored();
            helper.assertTrue(full[0] > 25_000, "avec la recherche d'energie, le condensateur fait plus que x2,5 ; obtenu " + full[0]);
            machine.getEnergy().setStored(full[0]);
            FarmTestReload.<BlockEntity>reload(helper, at);
        });
        helper.runAtTickTime(60, () -> {
            DisintegratorBlockEntity machine = (DisintegratorBlockEntity) helper.getBlockEntity(at);
            helper.assertValueEqual(machine.getEnergy().getEnergyStored(), full[0], "l'energie relue n'est pas rognee");
        });
        helper.runAtTickTime(100, () -> {
            DisintegratorBlockEntity machine = (DisintegratorBlockEntity) helper.getBlockEntity(at);
            helper.assertValueEqual(machine.getEnergy().getEnergyStored(), full[0], "ni apres la relecture de la recherche");
            helper.succeed();
        });
    }

    /** Les modules restent dans la baie relue. */
    @GameTest(template = "empty")
    public static void bayKeepsItsModulesOnReload(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        bay(helper, pos, Direction.UP, FarmItems.EFFICIENCY_MODULE.get(), FarmItems.CONDENSER_MODULE.get());
        ModuleBayBlockEntity bay = FarmTestReload.reload(helper, pos);
        helper.assertTrue(bay.items().getStackInSlot(1).is(FarmItems.CONDENSER_MODULE.get()), "le condensateur est relu");
        helper.succeed();
    }

    /** Cassee, la baie rend ses modules. */
    @GameTest(template = "empty")
    public static void brokenBayDropsItsModules(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        bay(helper, pos, Direction.UP, FarmItems.SPEED_MODULE.get(), FarmItems.CONDENSER_MODULE.get());
        helper.destroyBlock(pos);
        helper.runAtTickTime(2, () -> {
            helper.assertItemEntityPresent(FarmItems.SPEED_MODULE.get(), pos, 2);
            helper.assertItemEntityPresent(FarmItems.CONDENSER_MODULE.get(), pos, 2);
            helper.succeed();
        });
    }


    /** Fusion a la Oritech : la machine ouvre une prise sur la face ou une baie reliee la touche, et la referme sans elle. */
    @GameTest(template = "empty")
    public static void machinePortFollowsTheBay(GameTestHelper helper) {
        BlockPos machine = new BlockPos(1, 1, 1);
        DisintegratorGameTests.place(helper, machine, false);
        bay(helper, ABOVE, Direction.UP);
        helper.runAtTickTime(5, () -> {
            helper.assertValueEqual(helper.getBlockState(machine).getValue(FarmModularMachineBlock.PORT), MachinePort.UP, "une prise en haut");
            helper.setBlock(ABOVE, Block.byItem(Items.AIR));
        });
        helper.runAtTickTime(10, () -> {
            helper.assertValueEqual(helper.getBlockState(machine).getValue(FarmModularMachineBlock.PORT), MachinePort.NONE,
                    "la baie partie, la prise se referme");
            bay(helper, new BlockPos(2, 1, 1), Direction.EAST);
        });
        helper.runAtTickTime(15, () -> {
            helper.assertValueEqual(helper.getBlockState(machine).getValue(FarmModularMachineBlock.PORT), MachinePort.EAST, "une prise a l'est");
            helper.succeed();
        });
    }

    // --- les modules ---

    @GameTest(template = "empty")
    public static void pressureCapIsTwo(GameTestHelper helper) {
        ModuleBayBlockEntity bay = bay(helper, new BlockPos(1, 1, 1), Direction.UP, FarmItems.PRESSURE_MODULE.get(),
                FarmItems.PRESSURE_MODULE.get(), FarmItems.STABILITY_MODULE.get());
        helper.assertValueEqual(bay.items().insertItem(3, new ItemStack(FarmItems.PRESSURE_MODULE.get()), true).getCount(), 1,
                "deux modules de pression au plus");
        helper.assertValueEqual(bay.items().insertItem(3, new ItemStack(FarmItems.STABILITY_MODULE.get()), true).getCount(), 0,
                "un second module de stabilite");
        bay.items().insertItem(3, new ItemStack(FarmItems.REDSTONE_MODULE.get()), false);
        helper.assertValueEqual(bay.count(ModuleKind.REDSTONE), 1, "un module redstone");
        helper.succeed();
    }

    /** Un module redstone au mode donne, dans une baie sur un desintegrateur charge, avec 8 x {@code batches} pierres. */
    private static DisintegratorBlockEntity redstoneMachine(GameTestHelper helper, RedstoneMode mode, int batches) {
        DisintegratorBlockEntity machine = DisintegratorGameTests.place(helper, DisintegratorGameTests.MACHINE, true);
        ItemStack module = new ItemStack(FarmItems.REDSTONE_MODULE.get());
        module.set(FarmComponents.REDSTONE_MODE.get(), mode);
        ModuleBayBlockEntity bay = bay(helper, ABOVE, Direction.UP);
        bay.items().insertItem(0, module, false);
        machine.items().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 8 * batches));
        return machine;
    }

    private static int matter(DisintegratorBlockEntity machine) {
        return machine.items().getStackInSlot(1).getCount();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void redstoneRunNeedsSignal(GameTestHelper helper) {
        DisintegratorBlockEntity machine = redstoneMachine(helper, RedstoneMode.RUN, 1);
        BlockPos side = new BlockPos(0, 1, 1);
        helper.runAtTickTime(120, () -> {
            helper.assertValueEqual(matter(machine), 0, "en marche avec un signal : rien sans signal");
            helper.setBlock(side, Blocks.REDSTONE_BLOCK);
        });
        helper.runAtTickTime(240, () -> {
            helper.assertValueEqual(matter(machine), 1, "le signal la met en marche");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void redstoneStopHaltsWithSignal(GameTestHelper helper) {
        BlockPos side = new BlockPos(0, 1, 1);
        helper.setBlock(side, Blocks.REDSTONE_BLOCK);
        DisintegratorBlockEntity machine = redstoneMachine(helper, RedstoneMode.STOP, 1);
        helper.runAtTickTime(120, () -> {
            helper.assertValueEqual(matter(machine), 0, "a l'arret avec un signal");
            helper.setBlock(side, Blocks.AIR);
        });
        helper.runAtTickTime(240, () -> {
            helper.assertValueEqual(matter(machine), 1, "sans signal, elle repart");
            helper.succeed();
        });
    }

    /** Deux fronts montants : deux cycles exactement, pas un de plus. */
    @GameTest(template = "empty", timeoutTicks = 420)
    public static void redstonePulseRunsOneCycle(GameTestHelper helper) {
        DisintegratorBlockEntity machine = redstoneMachine(helper, RedstoneMode.PULSE, 3);
        BlockPos side = new BlockPos(0, 1, 1);
        helper.runAtTickTime(5, () -> helper.setBlock(side, Blocks.REDSTONE_BLOCK));
        helper.runAtTickTime(8, () -> helper.setBlock(side, Blocks.AIR));
        helper.runAtTickTime(11, () -> helper.setBlock(side, Blocks.REDSTONE_BLOCK));
        helper.runAtTickTime(14, () -> helper.setBlock(side, Blocks.AIR));
        helper.runAtTickTime(240, () -> helper.assertValueEqual(matter(machine), 2, "deux impulsions, deux cycles"));
        helper.runAtTickTime(400, () -> {
            helper.assertValueEqual(matter(machine), 2, "pas de troisieme cycle sans impulsion");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void redstoneModeCyclesOnUse(GameTestHelper helper) {
        ItemStack module = new ItemStack(FarmItems.REDSTONE_MODULE.get());
        helper.assertValueEqual(ModuleItem.redstoneMode(module), RedstoneMode.RUN, "neuf : en marche avec un signal");
        helper.assertValueEqual(ModuleItem.cycleRedstoneMode(module), RedstoneMode.STOP, "puis arret");
        helper.assertValueEqual(ModuleItem.cycleRedstoneMode(module), RedstoneMode.PULSE, "puis impulsion");
        helper.assertValueEqual(ModuleItem.cycleRedstoneMode(module), RedstoneMode.RUN, "puis de nouveau marche");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void noRedstoneModuleIgnoresSignal(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 1, 1), Blocks.REDSTONE_BLOCK);
        DisintegratorBlockEntity machine = DisintegratorGameTests.place(helper, DisintegratorGameTests.MACHINE, true);
        machine.items().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 8));
        helper.runAtTickTime(120, () -> {
            helper.assertValueEqual(matter(machine), 1, "sans module redstone, le signal ne compte pas");
            helper.succeed();
        });
    }

    /** L'ecran dit « Arretee par la redstone » : la valeur d'ecran HALTED suit l'arret. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void redstoneHaltIsSentToTheScreen(GameTestHelper helper) {
        BlockPos side = new BlockPos(0, 1, 1);
        helper.setBlock(side, Blocks.REDSTONE_BLOCK);
        DisintegratorBlockEntity machine = redstoneMachine(helper, RedstoneMode.STOP, 1);
        var halted = fr.pikofarm.registry.FarmGuiValues.HALTED;
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.guiValue(halted), 1, "arretee avec un signal");
            helper.setBlock(side, Blocks.AIR);
        });
        helper.runAtTickTime(80, () -> {
            helper.assertValueEqual(machine.guiValue(halted), 0, "repartie sans signal");
            helper.succeed();
        });
    }

    /** un seul module quantique et un seul module de rendement par baie. */
    @GameTest(template = "empty")
    public static void quantumAndYieldCapsAreOne(GameTestHelper helper) {
        ModuleBayBlockEntity bay = bay(helper, new BlockPos(1, 1, 1), Direction.UP, FarmItems.QUANTUM_MODULE.get(), FarmItems.YIELD_MODULE.get());
        helper.assertValueEqual(bay.items().insertItem(2, new ItemStack(FarmItems.QUANTUM_MODULE.get()), true).getCount(), 1,
                "un second module quantique est refuse");
        helper.assertValueEqual(bay.items().insertItem(2, new ItemStack(FarmItems.YIELD_MODULE.get()), true).getCount(), 1,
                "un second module de rendement est refuse");
        helper.assertValueEqual(bay.count(ModuleKind.QUANTUM), 1, "un module quantique");
        helper.assertValueEqual(bay.count(ModuleKind.YIELD), 1, "un module de rendement");
        helper.succeed();
    }

    /**
     * un monde se relit sans changement. La baie sauve ses objets par identifiant ; l'ordre des types (couleurs de l'ecran,
     * modeles) garde les sept modules en tete, et les deux nouveaux viennent apres.
     */
    @GameTest(template = "empty")
    public static void bayKeepsLotTwoModules(GameTestHelper helper) {
        helper.assertValueEqual(java.util.Arrays.asList(ModuleKind.values()), java.util.List.of(ModuleKind.NONE, ModuleKind.SPEED,
                ModuleKind.EFFICIENCY, ModuleKind.CONDENSER, ModuleKind.PRECISION, ModuleKind.PRESSURE, ModuleKind.STABILITY,
                ModuleKind.REDSTONE, ModuleKind.QUANTUM, ModuleKind.YIELD), "les numeros des types");
        helper.assertValueEqual(java.util.Arrays.asList(ModuleKind.MODULES), java.util.List.of(ModuleKind.SPEED, ModuleKind.EFFICIENCY,
                ModuleKind.CONDENSER, ModuleKind.PRECISION, ModuleKind.PRESSURE, ModuleKind.STABILITY, ModuleKind.REDSTONE,
                ModuleKind.QUANTUM, ModuleKind.YIELD), "l'ordre des modules");
        BlockPos pos = new BlockPos(1, 1, 1);
        ModuleBayBlockEntity bay = bay(helper, pos, Direction.UP);
        // une baie sauvee par vitesse en case 0, pression en case 1, redstone en case 3
        net.minecraft.nbt.CompoundTag saved;
        try {
            saved = net.minecraft.nbt.TagParser.parseTag("{items:{Size:4,Items:["
                    + "{Slot:0,id:\"pikofarm:speed_module\",count:1},{Slot:1,id:\"pikofarm:pressure_module\",count:1},"
                    + "{Slot:3,id:\"pikofarm:redstone_module\",count:1}]}}");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        bay.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertValueEqual(java.util.Arrays.asList(bay.kinds()), java.util.List.of(ModuleKind.SPEED, ModuleKind.PRESSURE, ModuleKind.NONE,
                ModuleKind.REDSTONE), "les modules du lot 2 sont relus");
        helper.succeed();
    }
    /**
     * Revue finale la chambre de fusion se sert de la pression (mutations) et de la stabilite (moins de rates). La baie
     * ne les passe pas a l'orange devant elle, et les textes le disent.
     */
    @GameTest(template = "empty")
    public static void chamberUsesPressureAndStability(GameTestHelper helper) {
        net.minecraft.world.level.block.state.BlockState chamber = FarmBlocks.FUSION_CHAMBER.get().defaultBlockState();
        helper.assertFalse(fr.pikofarm.machine.module.ModuleUse.idle(ModuleKind.PRESSURE, chamber), "la pression sert a la chambre");
        helper.assertFalse(fr.pikofarm.machine.module.ModuleUse.idle(ModuleKind.STABILITY, chamber), "la stabilite sert a la chambre");
        helper.assertTrue(fr.pikofarm.machine.module.ModuleUse.idle(ModuleKind.PRECISION, chamber), "la precision ne lui sert pas");
        helper.assertTrue(fr.pikofarm.machine.module.ModuleUse.idle(ModuleKind.PRESSURE, FarmBlocks.SEQUENCER.get().defaultBlockState()),
                "la pression ne sert pas au sequenceur");
        net.minecraft.locale.Language lang = net.minecraft.locale.Language.getInstance();
        for (String key : java.util.List.of("item.pikofarm.module.pressure.effect", "item.pikofarm.module.stability.effect",
                "gui.pikofarm.module_bay.pressure_idle", "gui.pikofarm.module_bay.stability_idle")) {
            helper.assertTrue(lang.getOrDefault(key).toLowerCase(java.util.Locale.ROOT).contains("fusion chamber"),
                    key + " nomme la chambre : " + lang.getOrDefault(key));
        }
        helper.succeed();
    }
}

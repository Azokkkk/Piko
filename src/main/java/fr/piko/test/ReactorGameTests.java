package fr.piko.test;

import fr.piko.Piko;
import fr.piko.battery.BatteryBlock;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.block.MachineBlock;
import fr.piko.cable.CableBlock;
import fr.piko.PikoConfig;
import fr.piko.menu.GuiValue;
import fr.piko.reactor.ReactorControllerBlockEntity;
import fr.piko.reactor.ReactorScan;
import fr.piko.reactor.ReactorStructure;
import fr.piko.reactor.ThermalPortBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntPredicate;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import fr.piko.registry.PikoDataComponents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Cube 3x3x3 centre en (2,2,2) ; controleur en (2,2,1) facade au nord ; port en (2,2,3) avec une batterie derriere.
 * Lot 6 : le reacteur est un cube creux de 3 a 9 de cote, qui produit base x (cote - 2)².
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ReactorGameTests {
    private static final BlockPos CENTER = new BlockPos(2, 2, 2);
    private static final BlockPos CONTROLLER = new BlockPos(2, 2, 1);
    private static final BlockPos PORT = new BlockPos(2, 2, 3);
    private static final BlockPos BATTERY = new BlockPos(2, 2, 4);

    private static void build(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-1, -1, -1), CENTER.offset(1, 1, 1))) {
            helper.setBlock(pos, pos.getY() == 3 ? PikoBlocks.REACTOR_GLASS.get() : PikoBlocks.REACTOR_CASING.get());
        }
        helper.setBlock(CENTER, Blocks.AIR);
        helper.setBlock(CONTROLLER, PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        helper.setBlock(PORT, PikoBlocks.REACTOR_PORT.get());
        helper.setBlock(BATTERY, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.SOUTH));
    }

    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void reactorBurnsFusionCellsAndFeedsPort(GameTestHelper helper) {
        build(helper);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(CONTROLLER);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get(), 2));
        BatteryBlockEntity battery = helper.getBlockEntity(BATTERY);
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isFormed(), "structure complete");
            helper.assertTrue(reactor.guiItems().getStackInSlot(0).getCount() == 1, "une cellule consommee");
            helper.assertBlockProperty(CONTROLLER, MachineBlock.LIT, true);
            helper.assertTrue(battery.getEnergy().getEnergyStored() > 0, "le port alimente la batterie");
        });
    }

    /**
     * Un cable pose contre le port d'energie s'y raccorde : comme ceux des autres mods (Mekanism), il cherche la capacite d'energie
     * du voisin, et le port n'en avait pas. Le courant passe ensuite par le cable jusqu'a une batterie.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void cableConnectsToEnergyPort(GameTestHelper helper) {
        build(helper);
        BlockPos batteryPos = BATTERY.east();
        helper.setBlock(batteryPos, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        helper.setBlock(BATTERY, Block.updateFromNeighbourShapes(PikoBlocks.COPPER_CABLE.get().defaultBlockState(), helper.getLevel(),
                helper.absolutePos(BATTERY)));
        helper.assertTrue(helper.getBlockState(BATTERY).getValue(CableBlock.CONNECTIONS.get(Direction.NORTH)), "le cable se raccorde au port d'energie");
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(CONTROLLER);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get()));
        BatteryBlockEntity battery = helper.getBlockEntity(batteryPos);
        helper.succeedWhen(() -> helper.assertTrue(battery.getEnergy().getEnergyStored() > 0, "le courant passe par le cable jusqu'a la batterie"));
    }

    @GameTest(template = "empty5")
    public static void brokenStructureDoesNotRun(GameTestHelper helper) {
        build(helper);
        helper.setBlock(CENTER.offset(1, 1, 1), Blocks.STONE);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(CONTROLLER);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get(), 2));
        helper.runAfterDelay(30, () -> {
            helper.assertFalse(reactor.isFormed(), "structure incomplete");
            helper.assertTrue(reactor.guiItems().getStackInSlot(0).getCount() == 2, "aucune cellule consommee");
            helper.assertTrue(reactor.getEnergy().getEnergyStored() == 0, "aucune energie");
            helper.succeed();
        });
    }

    // --- Reacteur modulable ---

    private static int base() {
        return PikoConfig.REACTOR_BASE_FE_PER_TICK.get();
    }

    /** Un cube creux de reacteur (coque de carcasse) a partir de {@code min}, et son controleur. */
    private static void cube(GameTestHelper helper, BlockPos min, int sx, int sy, int sz, BlockPos controller, Direction facing) {
        for (BlockPos pos : BlockPos.betweenClosed(min, min.offset(sx - 1, sy - 1, sz - 1))) {
            boolean shell = pos.getX() == min.getX() || pos.getX() == min.getX() + sx - 1 || pos.getY() == min.getY()
                    || pos.getY() == min.getY() + sy - 1 || pos.getZ() == min.getZ() || pos.getZ() == min.getZ() + sz - 1;
            helper.setBlock(pos, shell ? PikoBlocks.REACTOR_CASING.get() : Blocks.AIR);
        }
        helper.setBlock(controller, PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, facing));
    }

    /**
     * Un 3x3x3 sans port ni voisin (rien ne prend son energie) : il allume sa cellule, puis on remplit sa reserve et le test en retire
     * {@code eachTick} a chaque tick (prendre de l'energie, de la vapeur). {@code running} : il tourne (on prend ce qu'il donne) ou il est
     * en veille (reserve pleine) ; {@code check} recoit les ticks de cellule uses en 40 ticks.
     */
    private static void burnWithReserveFull(GameTestHelper helper, Consumer<ReactorControllerBlockEntity> eachTick, boolean running,
            IntPredicate check) {
        BlockPos controller = new BlockPos(2, 2, 1);
        cube(helper, new BlockPos(1, 1, 1), 3, 3, 3, controller, Direction.NORTH);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controller);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get()));
        boolean[] draining = {false};
        // le test prend sa part apres le tick du reacteur : la place du tick suivant est ce qui a ete pris
        helper.onEachTick(() -> {
            if (draining[0]) {
                eachTick.accept(reactor);
            }
        });
        int[] burn = {0};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(reactor.isRunning(), "la cellule est allumee")).thenExecute(() -> {
            reactor.getEnergy().forceInsert(reactor.getEnergy().getMaxEnergyStored());
            draining[0] = true;
        }).thenIdle(2).thenExecute(() -> burn[0] = reactor.guiValue(GuiValue.BURN)).thenIdle(40).thenExecute(() -> {
            helper.assertTrue(reactor.guiValue(GuiValue.BURN) > 0, "la cellule est toujours en cours");
            helper.assertTrue(reactor.isRunning() == running, running ? "il tourne : on prend son energie" : "en veille : sa reserve est pleine");
            helper.assertBlockProperty(controller, MachineBlock.LIT, running);
            int worn = burn[0] - reactor.guiValue(GuiValue.BURN);
            helper.assertTrue(check.test(worn), "ticks de cellule uses en 40 ticks : " + worn);
        }).thenSucceed();
    }

    /** Reserve pleine et personne pour la prendre : en veille, la cellule en cours ne s'use pas (elle brulait pour rien, 27 novembre 2026). */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void fullReserveKeepsTheCell(GameTestHelper helper) {
        burnWithReserveFull(helper, reactor -> { }, false, worn -> worn == 0);
    }

    /** On prend la moitie de la production a chaque tick : la cellule s'use deux fois moins vite (20 ticks de cellule en 40). */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void cellWearsWithTheEnergyTaken(GameTestHelper helper) {
        burnWithReserveFull(helper, reactor -> reactor.getEnergy().forceExtract(PikoConfig.REACTOR_BASE_FE_PER_TICK.get() / 2), true,
                worn -> worn >= 19 && worn <= 21);
    }

    /**
     * Reserve pleine, un port thermique prend la moitie de la vapeur (20 mB sur 40) : le reacteur tourne pour elle, et la cellule s'use
     * de cette moitie (20 ticks de cellule en 40).
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void steamWearsTheCellAtFullReserve(GameTestHelper helper) {
        burnWithReserveFull(helper, reactor -> reactor.claimSteam(ThermalPortBlockEntity.STEAM_PER_TICK / 2), true,
                worn -> worn >= 19 && worn <= 21);
    }

    /** 5x5x5, controleur decentre sur la face nord, port sur une arete : 9 fois la base, cellule de 400 ticks, la batterie recoit. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void reactor5OffCentre(GameTestHelper helper) {
        BlockPos controller = new BlockPos(2, 4, 1);
        cube(helper, new BlockPos(1, 1, 1), 5, 5, 5, controller, Direction.NORTH);
        BlockPos port = new BlockPos(5, 1, 3);
        helper.setBlock(port, PikoBlocks.REACTOR_PORT.get());
        BlockPos batteryPos = new BlockPos(6, 1, 3);
        helper.setBlock(batteryPos, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controller);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get(), 2));
        BatteryBlockEntity battery = helper.getBlockEntity(batteryPos);
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.side() == 5, "cote 5 : " + reactor.side() + " " + reactor.lastScan());
            helper.assertTrue(reactor.rate() == base() * 9, "9 fois la base : " + reactor.rate());
            helper.assertTrue(reactor.cellTicks() == 400, "400 ticks par cellule : " + reactor.cellTicks());
            helper.assertTrue(reactor.isRunning(), "il tourne");
            helper.assertTrue(battery.getEnergy().getEnergyStored() > 0, "le port d'arete alimente la batterie");
        });
    }

    /** 9x9x9 dans un gabarit de 11 : 49 fois la base, cellule de 240 ticks. */
    @GameTest(template = "empty11", timeoutTicks = 100)
    public static void reactor9Forms(GameTestHelper helper) {
        BlockPos controller = new BlockPos(5, 5, 1);
        cube(helper, new BlockPos(1, 1, 1), 9, 9, 9, controller, Direction.NORTH);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controller);
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.side() == 9, "cote 9 : " + reactor.side() + " " + reactor.lastScan());
            helper.assertTrue(reactor.rate() == base() * 49, "49 fois la base : " + reactor.rate());
            helper.assertTrue(reactor.cellTicks() == 240, "240 ticks par cellule : " + reactor.cellTicks());
            helper.assertTrue(reactor.getEnergy().getMaxEnergyStored() == base() * 49 * 200, "10 s de reserve : " + reactor.getEnergy().getMaxEnergyStored());
        });
    }

    /** Un pave 5x5x4 n'est pas un reacteur. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void cuboidRefused(GameTestHelper helper) {
        BlockPos controller = new BlockPos(3, 3, 1);
        cube(helper, new BlockPos(1, 1, 1), 5, 5, 4, controller, Direction.NORTH);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controller);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get()));
        helper.runAfterDelay(30, () -> {
            helper.assertFalse(reactor.isFormed(), "pas forme");
            helper.assertTrue(reactor.side() == 0, "pas de cote");
            helper.assertTrue(reactor.lastScan().result() == ReactorScan.Result.NOT_CUBE, "pas un cube : " + reactor.lastScan());
            helper.assertTrue(reactor.guiItems().getStackInSlot(0).getCount() == 1, "la cellule reste");
            helper.succeed();
        });
    }

    /** Un joueur casse un bloc de coque d'un reacteur forme : en moins de 25 ticks il s'arrete, et la mesure donne le bloc manquant. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void brokenShellStops(GameTestHelper helper) {
        build(helper);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(CONTROLLER);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get(), 2));
        BlockPos broken = CENTER.above();
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_casse_coque", GameType.SURVIVAL);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(reactor.isRunning(), "le reacteur tourne"))
                .thenExecute(() -> player.gameMode.destroyBlock(helper.absolutePos(broken)))
                .thenIdle(25)
                .thenExecute(() -> {
                    helper.assertBlockPresent(Blocks.AIR, broken);
                    helper.assertFalse(reactor.isFormed(), "il n'est plus forme");
                    ReactorScan scan = reactor.lastScan();
                    helper.assertTrue(scan.result() == ReactorScan.Result.MISSING_BLOCK, "bloc manquant : " + scan);
                    helper.assertTrue(helper.absolutePos(broken).equals(scan.problem()), "a la place du bloc casse : " + scan.problem());
                })
                .thenSucceed();
    }

    /** Deux controleurs sur la meme coque : seul celui de plus petite position tourne. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void twoControllersOneRuns(GameTestHelper helper) {
        build(helper);
        helper.setBlock(BATTERY, Blocks.AIR);
        helper.setBlock(PORT, PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.SOUTH));
        ReactorControllerBlockEntity first = helper.getBlockEntity(CONTROLLER);
        ReactorControllerBlockEntity second = helper.getBlockEntity(PORT);
        first.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get(), 2));
        second.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get(), 2));
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(first.isRunning(), "le plus petit tourne");
            helper.assertFalse(second.isRunning(), "l'autre attend");
            helper.assertTrue(second.lastScan().result() == ReactorScan.Result.OTHER_CONTROLLER, "un autre dirige : " + second.lastScan());
            helper.assertTrue(helper.absolutePos(CONTROLLER).equals(second.lastScan().problem()), "et c'est le premier");
            helper.assertTrue(second.guiItems().getStackInSlot(0).getCount() == 2, "ses cellules restent");
            helper.succeed();
        });
    }

    /**
     * Un joueur casse le controleur d'un 5x5x5 qui garde 100 MFE (plus que les 20 MFE d'un controleur neuf), puis le repose : l'objet
     * porte les 100 MFE et le bloc repose les garde tous.
     */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void movedControllerKeepsItsEnergy(GameTestHelper helper) {
        BlockPos controller = new BlockPos(3, 3, 1);
        cube(helper, new BlockPos(1, 1, 1), 5, 5, 5, controller, Direction.NORTH);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controller);
        ServerPlayer player = AutocraftGameTests.survivalWithPickaxe(helper, "piko_reacteur_deplace");
        int stored = 100_000_000;
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(reactor.side() == 5, "5x5x5 forme : " + reactor.lastScan()))
                .thenExecute(() -> {
                    reactor.getEnergy().setStored(stored);
                    helper.assertTrue(reactor.getEnergy().getEnergyStored() == stored, "100 MFE dans la reserve de 180 MFE");
                    helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(controller)), "le controleur est casse");
                    List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(),
                            e -> e.getItem().is(PikoItems.REACTOR_CONTROLLER.get()));
                    helper.assertTrue(drops.size() == 1, "un controleur tombe : " + drops.size());
                    ItemStack item = drops.getFirst().getItem().copy();
                    drops.getFirst().discard();
                    helper.assertTrue(Integer.valueOf(stored).equals(item.get(PikoDataComponents.ENERGY.get())), "l'objet porte les 100 MFE");
                    player.setItemInHand(InteractionHand.MAIN_HAND, item);
                    BlockPos below = helper.absolutePos(controller.below());
                    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(below), Direction.UP, below, false);
                    helper.assertTrue(item.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(), "le controleur est repose");
                    ReactorControllerBlockEntity placed = helper.getBlockEntity(controller);
                    helper.assertTrue(placed.getEnergy().getEnergyStored() == stored, "repose, il garde ses 100 MFE : " + placed.getEnergy().getEnergyStored());
                })
                .thenSucceed();
    }

    /**
     * Deux 3x3x3 accoles par un mur : le controleur de A est dans ce mur, sa facade dans la chambre de B. Il dirige A, pas B : B tourne
     * aussi (comme avant le lot 6). Un controleur ne compte que si sa chambre est celle du cube mesure.
     */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void neighbourControllerInSharedWall(GameTestHelper helper) {
        BlockPos controllerA = new BlockPos(2, 2, 2);
        BlockPos controllerB = new BlockPos(3, 2, 3);
        cube(helper, new BlockPos(0, 1, 1), 3, 3, 3, controllerA, Direction.EAST);
        cube(helper, new BlockPos(2, 1, 1), 3, 3, 3, controllerB, Direction.SOUTH);
        helper.setBlock(controllerA, PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        ReactorControllerBlockEntity a = helper.getBlockEntity(controllerA);
        ReactorControllerBlockEntity b = helper.getBlockEntity(controllerB);
        helper.succeedWhen(() -> {
            helper.assertTrue(a.isFormed(), "A est forme : " + a.lastScan());
            helper.assertTrue(b.isFormed(), "B est forme aussi : " + b.lastScan());
        });
    }

    /** Un controleur sauvegarde avant le lot 6 (1,5 MFE, cellule a 300 ticks) se charge sans perte, puis sa reserve grandit. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void oldReactorTagLoads(GameTestHelper helper) {
        build(helper);
        helper.setBlock(BATTERY, Blocks.AIR);
        helper.setBlock(PORT, PikoBlocks.REACTOR_CASING.get());
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(CONTROLLER);
        CompoundTag old = new CompoundTag();
        old.putInt("energy", 1_500_000);
        old.putInt("burn", 300);
        old.putBoolean("deuterium", false);
        reactor.loadWithComponents(old, helper.getLevel().registryAccess());
        helper.assertTrue(reactor.getEnergy().getEnergyStored() == 1_500_000, "1,5 MFE gardes : " + reactor.getEnergy().getEnergyStored());
        helper.assertTrue(reactor.guiValue(fr.piko.menu.GuiValue.BURN) == 300, "la cellule en cours continue");
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isRunning(), "il reprend");
            helper.assertTrue(reactor.getEnergy().getMaxEnergyStored() == base() * 200, "reserve de 10 s : " + reactor.getEnergy().getMaxEnergyStored());
            helper.assertTrue(reactor.getEnergy().getEnergyStored() > 1_500_000, "rien n'est perdu : " + reactor.getEnergy().getEnergyStored());
        });
    }

    /**
     * La vapeur suit la taille : un 5x5x5 chauffe 40 x 9 mB/t. Sans cellule, rien : le port thermique demande meme reacteur en veille,
     * une chambre vide ne doit pas donner de vapeur gratuite.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void steamScales(GameTestHelper helper) {
        BlockPos controller = new BlockPos(3, 3, 1);
        cube(helper, new BlockPos(1, 1, 1), 5, 5, 5, controller, Direction.NORTH);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controller);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(reactor.isFormed(), "forme")).thenExecute(() -> {
            helper.assertTrue(reactor.claimSteam(10_000) == 0, "sans cellule, pas de vapeur");
            reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get()));
        }).thenWaitUntil(() -> {
            helper.assertTrue(reactor.guiValue(GuiValue.BURN) > 0, "la cellule est chargee");
            int granted = reactor.claimSteam(10_000);
            helper.assertTrue(granted == ThermalPortBlockEntity.STEAM_PER_TICK * 9, "360 mB/t : " + granted);
        }).thenSucceed();
    }

    /** Une case non chargee : la mesure ne conclut rien (le controleur garde alors son etat). */
    @GameTest(template = "empty5")
    public static void unloadedPositionConcludesNothing(GameTestHelper helper) {
        build(helper);
        var level = helper.getLevel();
        BlockPos corner = helper.absolutePos(CENTER.offset(1, 1, 1));
        ReactorStructure.View partial = new ReactorStructure.View() {
            @Override
            public boolean loaded(BlockPos pos) {
                return !pos.equals(corner);
            }

            @Override
            public BlockState state(BlockPos pos) {
                return level.getBlockState(pos);
            }

            @Override
            public BlockEntity entity(BlockPos pos) {
                return level.getBlockEntity(pos);
            }
        };
        ReactorScan scan = ReactorStructure.scan(partial, helper.absolutePos(CONTROLLER), Direction.NORTH);
        helper.assertTrue(scan.result() == ReactorScan.Result.UNLOADED, "rien de conclu : " + scan);
        helper.assertTrue(ReactorStructure.scan(level, helper.absolutePos(CONTROLLER), Direction.NORTH).result() == ReactorScan.Result.FORMED,
                "tout charge : forme");
        helper.succeed();
    }

    /** La vitre : 1 coque et 4 verres teintes donnent 4 vitres. */
    @GameTest(template = "empty")
    public static void reactorGlassRecipe(GameTestHelper helper) {
        ItemStack glass = new ItemStack(Items.TINTED_GLASS);
        List<ItemStack> grid = List.of(
                ItemStack.EMPTY, glass, ItemStack.EMPTY,
                glass, new ItemStack(PikoItems.REACTOR_CASING.get()), glass,
                ItemStack.EMPTY, glass, ItemStack.EMPTY);
        var level = helper.getLevel();
        CraftingInput input = CraftingInput.of(3, 3, grid);
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipe.isPresent(), "la recette existe");
        ItemStack result = recipe.get().value().assemble(input, level.registryAccess());
        helper.assertTrue(result.is(PikoItems.REACTOR_GLASS.get()) && result.getCount() == 4, "4 vitres : " + result);
        helper.succeed();
    }

    /** L'ecran : un 5x5x5 montre son cote et l'energie d'une cellule ; casse, il montre le defaut et sa position. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void reactorGuiValues(GameTestHelper helper) {
        BlockPos controller = new BlockPos(3, 3, 1);
        cube(helper, new BlockPos(1, 1, 1), 5, 5, 5, controller, Direction.NORTH);
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controller);
        BlockPos broken = new BlockPos(5, 5, 5);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(reactor.isFormed(), "forme"))
                .thenExecute(() -> {
                    helper.assertTrue(reactor.guiValue(GuiValue.REACTOR_SIZE) == 5, "cote 5 : " + reactor.guiValue(GuiValue.REACTOR_SIZE));
                    int kfe = reactor.guiValue(GuiValue.CELL_KFE);
                    helper.assertTrue(kfe == base() * 9 * 400 / 1000, "360 000 kFE par cellule : " + kfe);
                    helper.assertTrue(reactor.guiValue(GuiValue.REACTOR_PROBLEM) == 0, "aucun defaut");
                    helper.setBlock(broken, Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertFalse(reactor.isFormed(), "casse"))
                .thenExecute(() -> {
                    helper.assertTrue(reactor.guiValue(GuiValue.REACTOR_SIZE) == 0, "plus de cote");
                    helper.assertTrue(reactor.guiValue(GuiValue.REACTOR_PROBLEM) == ReactorScan.Result.MISSING_BLOCK.ordinal(),
                            "bloc manquant : " + reactor.guiValue(GuiValue.REACTOR_PROBLEM));
                    BlockPos abs = helper.absolutePos(broken);
                    helper.assertTrue(reactor.guiValue(GuiValue.PROBLEM_X) == abs.getX() && reactor.guiValue(GuiValue.PROBLEM_Y) == abs.getY()
                            && reactor.guiValue(GuiValue.PROBLEM_Z) == abs.getZ(), "position du defaut : " + reactor.lastScan().problem());
                })
                .thenSucceed();
    }

    /** Cable stellaire : un 3x3x3, son port, 3 cables stellaires et une batterie cosmique ; plus de 64 000 FE passent en un tick. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void stellarCableCarriesReactor(GameTestHelper helper) {
        BlockPos controller = new BlockPos(2, 2, 1);
        cube(helper, new BlockPos(1, 1, 1), 3, 3, 3, controller, Direction.NORTH);
        BlockPos port = new BlockPos(2, 2, 3);
        helper.setBlock(port, PikoBlocks.REACTOR_PORT.get());
        for (int z = 4; z <= 6; z++) {
            helper.setBlock(new BlockPos(2, 2, z), PikoBlocks.STELLAR_CABLE.get());
        }
        BlockPos batteryPos = new BlockPos(3, 2, 6);
        helper.setBlock(batteryPos, PikoBlocks.COSMIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controller);
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoItems.FUSION_CELL.get(), 2));
        BatteryBlockEntity battery = helper.getBlockEntity(batteryPos);
        int[] last = {-1};
        helper.succeedWhen(() -> {
            int now = battery.getEnergy().getEnergyStored();
            int moved = last[0] < 0 ? 0 : now - last[0];
            last[0] = now;
            helper.assertTrue(moved > 64_000, "plus que le cable cosmique en un tick : " + moved);
        });
    }
}

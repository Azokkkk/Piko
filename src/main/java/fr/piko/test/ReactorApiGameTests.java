package fr.piko.test;

import fr.piko.Piko;
import fr.piko.PikoConfig;
import fr.piko.api.reactor.PikoReactorFuels;
import fr.piko.block.MachineBlock;
import fr.piko.reactor.ReactorControllerBlockEntity;
import fr.piko.registry.PikoBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** L'API du Reacteur Stellaire : combustibles, pieces de coque, evenement de tick, valeurs d'ecran. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ReactorApiGameTests {
    static final BlockPos CENTER = new BlockPos(2, 2, 2);
    static final BlockPos CONTROLLER = new BlockPos(2, 2, 1);

    /** Un reacteur 3x3x3 (chambre de 1), controleur au nord. */
    static ReactorControllerBlockEntity build(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(CENTER.offset(-1, -1, -1), CENTER.offset(1, 1, 1))) {
            helper.setBlock(pos, PikoBlocks.REACTOR_CASING.get());
        }
        helper.setBlock(CENTER, Blocks.AIR);
        helper.setBlock(CONTROLLER, PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        return helper.getBlockEntity(CONTROLLER);
    }

    static int base() {
        return PikoConfig.REACTOR_BASE_FE_PER_TICK.get();
    }

    /** Un reacteur sauvegarde avant le lot, en pleine cellule au deuterium : il la finit au deuterium (x1,5). */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void oldDeuteriumSaveKeepsBurning(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        CompoundTag old = new CompoundTag();
        old.putInt("burn", 100);
        old.putBoolean("deuterium", true);
        reactor.loadWithComponents(old, helper.getLevel().registryAccess());
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isRunning(), "il brule");
            helper.assertTrue(reactor.burningFuel() != null && reactor.burningFuel().is(PikoReactorFuels.DEUTERIUM_FUSION_CELL),
                    "au deuterium : " + reactor.burningFuel());
            helper.assertTrue(reactor.rate() == base() * 3 / 2, "x1,5 : " + reactor.rate());
            CompoundTag saved = reactor.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.assertTrue(saved.getString("burning_fuel").equals("piko:deuterium_fusion_cell"), "reecrit au nouveau format : " + saved);
        });
    }

    /** Une cellule brule et deux attendent : une sauvegarde puis un rechargement gardent les deux de la case. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void savedCellsSurviveAReload(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        reactor.guiItems().setStackInSlot(0, new ItemStack(fr.piko.registry.PikoItems.FUSION_CELL.get(), 3));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(reactor.isRunning(), "il brule"))
                .thenExecute(() -> {
                    helper.assertTrue(reactor.guiItems().getStackInSlot(0).getCount() == 2, "deux en attente");
                    CompoundTag saved = reactor.saveWithoutMetadata(helper.getLevel().registryAccess());
                    reactor.loadWithComponents(saved, helper.getLevel().registryAccess());
                    helper.assertTrue(reactor.guiItems().getStackInSlot(0).getCount() == 2,
                            "toujours deux apres le rechargement : " + reactor.guiItems().getStackInSlot(0) + " / " + saved);
                    helper.assertTrue(reactor.burningFuel() != null && reactor.burningFuel().is(PikoReactorFuels.FUSION_CELL), "toujours la fusion");
                })
                .thenSucceed();
    }

    /** Une sauvegarde d'avant le lot (la case sous « fuel », le drapeau du deuterium) garde ses cinq cellules, aussi apres un aller-retour. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void oldSaveKeepsItsCells(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        net.neoforged.neoforge.items.ItemStackHandler slot = new net.neoforged.neoforge.items.ItemStackHandler(1);
        slot.setStackInSlot(0, new ItemStack(fr.piko.registry.PikoItems.DEUTERIUM_FUSION_CELL.get(), 5));
        CompoundTag old = new CompoundTag();
        old.put("fuel", slot.serializeNBT(helper.getLevel().registryAccess()));
        old.putInt("burn", 100);
        old.putBoolean("deuterium", true);
        reactor.loadWithComponents(old, helper.getLevel().registryAccess());
        helper.assertTrue(reactor.guiItems().getStackInSlot(0).getCount() == 5, "cinq cellules lues : " + reactor.guiItems().getStackInSlot(0));
        CompoundTag saved = reactor.saveWithoutMetadata(helper.getLevel().registryAccess());
        reactor.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertTrue(reactor.guiItems().getStackInSlot(0).getCount() == 5, "cinq apres l'aller-retour : " + saved);
        // le reacteur n'est pas encore forme (tick 0) : le combustible se lit dans la sauvegarde
        helper.assertTrue(saved.getString("burning_fuel").equals("piko:deuterium_fusion_cell"), "toujours le deuterium : " + saved);
        helper.succeed();
    }

    /** Un combustible inconnu (addon retire) qui brule : garde par son identifiant, brule a x1, reecrit tel quel. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void unknownFuelIdIsKept(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        CompoundTag old = new CompoundTag();
        old.putInt("burn", 50);
        old.putString("burning_fuel", "absent:cell");
        reactor.loadWithComponents(old, helper.getLevel().registryAccess());
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isRunning(), "il brule");
            helper.assertTrue(reactor.burningFuel() == null, "combustible inconnu");
            helper.assertTrue(reactor.rate() == base(), "x1 : " + reactor.rate());
            CompoundTag saved = reactor.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.assertTrue(saved.getString("burning_fuel").equals("absent:cell"), "identifiant garde : " + saved);
        });
    }

    /** La cellule d'essai (energie x4, duree x0,5) brule dans un 3x3x3 : 4 fois la base, 300 ticks. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void addonFuelBurns(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        helper.assertTrue(reactor.guiItems().isItemValid(0, new ItemStack(PikoTestContent.TEST_CELL.get())), "la case accepte la cellule d'essai");
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoTestContent.TEST_CELL.get()));
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isRunning(), "il brule");
            helper.assertTrue(reactor.burningFuel() != null && reactor.burningFuel().is(PikoTestContent.TEST_CELL_FUEL.getKey()),
                    "la cellule d'essai : " + reactor.burningFuel());
            helper.assertTrue(reactor.rate() == base() * 4, "x4 : " + reactor.rate());
            helper.assertTrue(reactor.cellTicks() == 300, "300 ticks : " + reactor.cellTicks());
            helper.assertTrue(reactor.guiValue(fr.piko.menu.GuiValue.REACTOR_FUEL)
                    == fr.piko.api.PikoRegistries.REACTOR_FUELS.getId(PikoTestContent.TEST_CELL_FUEL.get()) + 1, "combustible synchronise");
        });
    }

    /** La piece d'essai remplace une carcasse : le reacteur se forme, et la compte. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void addonHullPieceFormsTheReactor(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        BlockPos piece = CENTER.east();
        helper.setBlock(piece, PikoTestContent.TEST_STABILIZER.get());
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isFormed(), "forme avec la piece d'essai : " + reactor.lastScan().result());
            helper.assertTrue(reactor.modifierCount(PikoTestContent.TEST_STABILIZER_MODIFIER.getKey()) == 1, "une piece d'essai");
            helper.assertTrue(reactor.modifierPositions(PikoTestContent.TEST_STABILIZER_MODIFIER.getKey()).equals(java.util.List.of(helper.absolutePos(piece))),
                    "sa position");
        });
    }

    /** On remplace la piece d'essai par de la pierre : le reacteur se reverifie vite (crochet de coque) et n'est plus forme. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void breakingAnAddonPieceUnforms(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        BlockPos piece = CENTER.east();
        helper.setBlock(piece, PikoTestContent.TEST_STABILIZER.get());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(reactor.isFormed(), "forme")).thenExecute(() -> helper.setBlock(piece, Blocks.STONE))
                .thenIdle(25).thenExecute(() -> {
                    helper.assertFalse(reactor.isFormed(), "plus forme");
                    helper.assertTrue(reactor.lastScan().result() == fr.piko.reactor.ReactorScan.Result.MISSING_BLOCK
                            && helper.absolutePos(piece).equals(reactor.lastScan().problem()), "le defaut est a la place de la piece : " + reactor.lastScan());
                }).thenSucceed();
    }

    /** Une piece d'addon dans la chambre n'est pas de la coque : la chambre n'est pas vide. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void modifierInsideChamberIsRefused(GameTestHelper helper) {
        BlockPos min = new BlockPos(1, 1, 1);
        for (BlockPos pos : BlockPos.betweenClosed(min, min.offset(4, 4, 4))) {
            boolean shell = pos.getX() == 1 || pos.getX() == 5 || pos.getY() == 1 || pos.getY() == 5 || pos.getZ() == 1 || pos.getZ() == 5;
            helper.setBlock(pos, shell ? PikoBlocks.REACTOR_CASING.get() : Blocks.AIR);
        }
        BlockPos controller = new BlockPos(3, 3, 1);
        helper.setBlock(controller, PikoBlocks.REACTOR_CONTROLLER.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        // hors des trois marches de la mesure (sinon la chambre semble plus courte : pas un cube)
        helper.setBlock(new BlockPos(2, 2, 3), PikoTestContent.TEST_STABILIZER.get());
        ReactorControllerBlockEntity reactor = helper.getBlockEntity(controller);
        helper.runAfterDelay(30, () -> {
            helper.assertFalse(reactor.isFormed(), "pas forme");
            helper.assertTrue(reactor.lastScan().result() == fr.piko.reactor.ReactorScan.Result.CHAMBER_NOT_EMPTY, "chambre pas vide : " + reactor.lastScan());
            helper.succeed();
        });
    }

    /** Pose l'ecouteur d'essai du reacteur de ce test (par la position absolue de son controleur, propre a ce test). */
    private static void onTick(GameTestHelper helper, java.util.function.Consumer<fr.piko.api.reactor.ReactorTickEvent> listener) {
        BlockPos pos = helper.absolutePos(CONTROLLER);
        PikoTestContent.REACTOR_TICKS.put(pos, listener);
    }

    private static boolean testCellBurns(fr.piko.api.reactor.ReactorTickEvent event) {
        return event.view().burningFuel() != null && event.view().burningFuel().is(PikoTestContent.TEST_CELL_FUEL.getKey());
    }

    /** Un ecouteur double la production : l'ecran montre 2 x 4 x la base, et l'energie monte. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void tickEventCanChangeProduction(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        onTick(helper, event -> {
            if (testCellBurns(event)) {
                event.setProduction(event.production() * 2);
            }
        });
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoTestContent.TEST_CELL.get()));
        helper.succeedWhen(() -> {
            helper.assertTrue(reactor.isRunning(), "il brule");
            helper.assertTrue(reactor.guiValue(fr.piko.menu.GuiValue.GENERATION) == base() * 8, "production doublee : "
                    + reactor.guiValue(fr.piko.menu.GuiValue.GENERATION));
            helper.assertTrue(reactor.getEnergy().getEnergyStored() > 0, "l'energie monte");
        });
    }

    /** Une production enorme remplit la reserve sans deborder ; une production negative ne retire rien. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void productionIsClamped(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        long[] production = {Long.MAX_VALUE};
        onTick(helper, event -> {
            if (testCellBurns(event)) {
                event.setProduction(production[0]);
            }
        });
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoTestContent.TEST_CELL.get(), 2));
        int[] half = {0};
        // le premier tick remplit la reserve et le met en veille : on la vide de moitie pour qu'il tourne avec la production negative
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(reactor.guiValue(fr.piko.menu.GuiValue.BURN) > 0, "il brule");
            helper.assertTrue(reactor.guiValue(fr.piko.menu.GuiValue.GENERATION) == Integer.MAX_VALUE, "borne haute : "
                    + reactor.guiValue(fr.piko.menu.GuiValue.GENERATION));
        }).thenExecute(() -> {
            helper.assertTrue(reactor.getEnergy().getEnergyStored() == reactor.getEnergy().getMaxEnergyStored(), "reserve pleine, sans deborder");
            helper.assertTrue(!reactor.isRunning(), "pleine, elle le met en veille");
            reactor.getEnergy().forceExtract(reactor.getEnergy().getMaxEnergyStored() / 2);
            half[0] = reactor.getEnergy().getEnergyStored();
            production[0] = -5;
        }).thenIdle(5).thenExecute(() -> {
            helper.assertTrue(reactor.isRunning(), "il tourne : sa reserve a de la place");
            helper.assertTrue(reactor.getEnergy().getEnergyStored() == half[0], "rien n'est retire : " + reactor.getEnergy().getEnergyStored());
            helper.assertTrue(reactor.guiValue(fr.piko.menu.GuiValue.GENERATION) == 0, "borne basse");
        }).thenSucceed();
    }

    /** L'ecouteur pose la valeur d'ecran d'essai (73) quand la cellule d'essai brule ; sinon elle vaut 0. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void screenValueReachesTheMenu(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        onTick(helper, event -> {
            if (testCellBurns(event)) {
                event.setScreenValue(PikoTestContent.STABILITY, 73);
            }
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(reactor.isFormed(), "forme")).thenIdle(2).thenExecute(() -> {
            helper.assertTrue(reactor.guiValue(PikoTestContent.STABILITY) == 0, "0 sans cellule d'essai");
            reactor.guiItems().setStackInSlot(0, new ItemStack(PikoTestContent.TEST_CELL.get()));
        }).thenWaitUntil(() -> helper.assertTrue(reactor.guiValue(PikoTestContent.STABILITY) == 73, "73 avec la cellule d'essai : "
                + reactor.guiValue(PikoTestContent.STABILITY))).thenSucceed();
    }

    /** pause(100) : le reacteur ne brule plus, garde sa cellule en cours et ses cellules de reserve, et la pause est sauvegardee. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void pauseStopsBurningAndIsSaved(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        boolean[] paused = {false};
        onTick(helper, event -> {
            if (!paused[0] && testCellBurns(event)) {
                paused[0] = true;
                event.pause(100);
            }
        });
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoTestContent.TEST_CELL.get(), 2));
        int[] burn = {0};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(paused[0], "pause posee")).thenIdle(2).thenExecute(() -> {
            helper.assertFalse(reactor.isRunning(), "en pause");
            burn[0] = reactor.guiValue(fr.piko.menu.GuiValue.BURN);
        }).thenIdle(20).thenExecute(() -> {
            helper.assertFalse(reactor.isRunning(), "toujours en pause");
            helper.assertTrue(reactor.guiValue(fr.piko.menu.GuiValue.BURN) == burn[0] && burn[0] > 0, "la cellule en cours attend : " + burn[0]);
            helper.assertTrue(reactor.guiItems().getStackInSlot(0).getCount() == 1, "la cellule de reserve reste");
            CompoundTag saved = reactor.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.assertTrue(saved.getInt("pause") > 50, "pause sauvegardee : " + saved.getInt("pause"));
            reactor.loadWithComponents(saved, helper.getLevel().registryAccess());
            helper.assertFalse(reactor.isRunning(), "en pause apres rechargement");
        }).thenWaitUntil(() -> helper.assertTrue(reactor.isRunning(), "il repart apres la pause")).thenSucceed();
    }

    /**
     * Reserve pleine et la cellule perdue : la suivante attend (rien ne prend l'energie) ; un port thermique demande de la vapeur, elle
     * s'allume quand meme, et le reacteur tourne pour la vapeur.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void steamDemandLightsTheNextCell(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        int[] lost = {0};
        onTick(helper, event -> {
            if (lost[0] == 0 && testCellBurns(event)) {
                lost[0] = 1;
                event.loseCell();
                reactor.getEnergy().forceInsert(reactor.getEnergy().getMaxEnergyStored());
            }
        });
        boolean[] asking = {false};
        helper.onEachTick(() -> {
            if (asking[0]) {
                reactor.claimSteam(10);
            }
        });
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoTestContent.TEST_CELL.get(), 2));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(lost[0] == 1, "cellule perdue")).thenIdle(5).thenExecute(() -> {
            helper.assertTrue(reactor.guiItems().getStackInSlot(0).getCount() == 1, "reserve pleine : la seconde attend");
            helper.assertFalse(reactor.isRunning(), "en veille");
            asking[0] = true;
        }).thenWaitUntil(() -> {
            helper.assertTrue(reactor.guiItems().getStackInSlot(0).isEmpty(), "la vapeur demandee allume la seconde");
            helper.assertTrue(reactor.isRunning(), "il tourne pour la vapeur");
            helper.assertTrue(reactor.getEnergy().getEnergyStored() == reactor.getEnergy().getMaxEnergyStored(), "reserve toujours pleine");
        }).thenSucceed();
    }

    /** loseCell : la cellule en cours est perdue, la suivante part au tick d'apres. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void loseCellEndsTheCell(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        int[] lost = {0};
        onTick(helper, event -> {
            if (lost[0] == 0 && testCellBurns(event)) {
                lost[0] = 1;
                event.loseCell();
            }
        });
        reactor.guiItems().setStackInSlot(0, new ItemStack(PikoTestContent.TEST_CELL.get(), 2));
        helper.succeedWhen(() -> {
            helper.assertTrue(lost[0] == 1, "cellule perdue");
            helper.assertTrue(reactor.guiItems().getStackInSlot(0).isEmpty(), "la seconde cellule est chargee");
            helper.assertTrue(reactor.isRunning(), "il brule la seconde");
        });
    }

    /** Un bouton d'addon (>= 1000) va a l'ecouteur ; les autres non. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void buttonEventReachesTheAddon(GameTestHelper helper) {
        ReactorControllerBlockEntity reactor = build(helper);
        BlockPos pos = helper.absolutePos(CONTROLLER);
        int[] seen = {0};
        PikoTestContent.REACTOR_BUTTONS.put(pos, event -> {
            if (event.id() == 1000) {
                seen[0]++;
                event.setHandled();
            }
        });
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        helper.assertTrue(reactor.menuButton(player, 1000), "bouton 1000 traite");
        helper.assertFalse(reactor.menuButton(player, 1001), "bouton 1001 pas traite");
        helper.assertFalse(reactor.menuButton(player, 999), "bouton 999 : pas un bouton d'addon");
        helper.assertTrue(seen[0] == 1, "l'ecouteur l'a vu une fois : " + seen[0]);
        helper.succeed();
    }
}

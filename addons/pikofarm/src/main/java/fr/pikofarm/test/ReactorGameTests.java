package fr.pikofarm.test;

import fr.piko.api.reactor.ReactorButtonEvent;
import fr.piko.api.reactor.ReactorFuel;
import fr.piko.api.reactor.ReactorModifier;
import fr.piko.api.reactor.ReactorTickEvent;
import fr.piko.api.reactor.ReactorView;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.reactor.CooledStabilizerBlockEntity;
import fr.pikofarm.reactor.FarmReactor;
import fr.pikofarm.reactor.ReactorState;
import fr.pikofarm.registry.FarmAttachments;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * La cellule de Pikoium et l'instabilite du reacteur : un reacteur d'essai (ReactorView) dont la BE d'un tonneau tient
 * l'etat de l'addon, et des ReactorTickEvent construits a la main, postes sur le bus de NeoForge comme Piko les poste.
 */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ReactorGameTests {
    static final BlockPos CONTROLLER = new BlockPos(1, 1, 1);

    private ReactorGameTests() {}

    /** Un reacteur forme de cote {@code side} : ce qui brule, la cellule chargee, et les places de ses stabilisateurs. */
    record TestView(Level level, BlockPos pos, int side, @Nullable Holder<ReactorFuel> burningFuel, ItemStack loadedFuel,
                    List<BlockPos> stabilizers, List<BlockPos> cooled) implements ReactorView {
        TestView(Level level, BlockPos pos, int side, @Nullable Holder<ReactorFuel> burningFuel, ItemStack loadedFuel) {
            this(level, pos, side, burningFuel, loadedFuel, List.of(), List.of());
        }

        @Override
        public boolean isFormed() {
            return true;
        }

        @Override
        public boolean isRunning() {
            return burningFuel != null;
        }

        @Override
        public int modifierCount(ResourceKey<ReactorModifier> modifier) {
            return modifierPositions(modifier).size();
        }

        @Override
        public List<BlockPos> modifierPositions(ResourceKey<ReactorModifier> modifier) {
            return modifier.equals(FarmReactor.STABILIZER.getKey()) ? stabilizers
                    : modifier.equals(FarmReactor.COOLED_STABILIZER.getKey()) ? cooled : List.of();
        }

        @Override
        public long baseProduction() {
            return 1000;
        }
    }

    /** Le controleur d'essai : un tonneau, dont la BE porte l'attachment comme celle du vrai controleur. */
    static BlockEntity controller(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, Blocks.BARREL);
        return helper.getBlockEntity(CONTROLLER);
    }

    static Holder<ReactorFuel> pikoium() {
        return ReactorFuel.of(new ItemStack(FarmItems.PIKOIUM_CELL.get())).orElseThrow();
    }

    /** Un tick de 1 000 FE d'un 9 x 9 x 9 qui brule une cellule de Pikoium, poste sur le bus. */
    static ReactorTickEvent tick(GameTestHelper helper) {
        return tick(helper, new TestView(helper.getLevel(), helper.absolutePos(CONTROLLER), 9, pikoium(),
                new ItemStack(FarmItems.PIKOIUM_CELL.get())));
    }

    static ReactorTickEvent tick(GameTestHelper helper, ReactorView view) {
        ReactorTickEvent event = new ReactorTickEvent(view, 1000);
        NeoForge.EVENT_BUS.post(event);
        return event;
    }

    /** la cellule de Pikoium est un combustible : production x4, vapeur et duree d'une cellule de fusion. */
    @GameTest(template = "empty")
    public static void pikoiumCellIsAReactorFuel(GameTestHelper helper) {
        Holder<ReactorFuel> fuel = pikoium();
        helper.assertTrue(fuel.is(FarmReactor.PIKOIUM_CELL.getKey()), "le combustible pikofarm:pikoium_cell");
        helper.assertTrue(fuel.value().energy() == 4 && fuel.value().steam() == 1 && fuel.value().duration() == 1, "x4, x1, x1 : " + fuel.value());
        helper.succeed();
    }

    /** Review Focus 1 : un reacteur a la cellule de deuterium n'est pas touche : production, ecran, cellule, et pas d'etat pose. */
    @GameTest(template = "empty")
    public static void reactorWithoutPikoiumIsUntouched(GameTestHelper helper) {
        BlockEntity controller = controller(helper);
        ItemStack deuterium = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("piko", "deuterium_fusion_cell")));
        ReactorTickEvent event = tick(helper, new TestView(helper.getLevel(), helper.absolutePos(CONTROLLER), 9,
                ReactorFuel.of(deuterium).orElseThrow(), deuterium));
        helper.assertValueEqual(event.production(), 1000L, "la production reste");
        helper.assertTrue(event.screenValues().isEmpty() && !event.cellLost() && event.pauseTicks() == 0, "rien d'autre");
        helper.assertFalse(controller.hasData(FarmAttachments.REACTOR_STATE), "aucun etat pose");
        helper.succeed();
    }

    /** la production de ce tick suit la puissance (25 % : le quart) ; l'ecran recoit la puissance et la stabilite (x10). */
    @GameTest(template = "empty")
    public static void powerScalesProduction(GameTestHelper helper) {
        BlockEntity controller = controller(helper);
        helper.assertValueEqual(tick(helper).production(), 1000L, "100 % par defaut");
        controller.setData(FarmAttachments.REACTOR_STATE, ReactorState.DEFAULT.withPower(25));
        ReactorTickEvent event = tick(helper);
        helper.assertValueEqual(event.production(), 250L, "25 % : le quart");
        helper.assertValueEqual(event.screenValues().get(FarmGuiValues.REACTOR_POWER.getKey()), 25, "la puissance a l'ecran");
        int shown = event.screenValues().get(FarmGuiValues.REACTOR_STABILITY.getKey());
        helper.assertTrue(shown >= 990, "la stabilite x10 a l'ecran : " + shown);
        helper.succeed();
    }

    /** sous 30, un avertissement, au plus une fois par 30 secondes ; rien d'autre ne change. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void warningUnderThirty(GameTestHelper helper) {
        BlockEntity controller = controller(helper);
        controller.setData(FarmAttachments.REACTOR_STATE, ReactorState.DEFAULT.withStability(25));
        long[] first = new long[1];
        helper.runAtTickTime(1, () -> {
            ReactorTickEvent event = tick(helper);
            first[0] = controller.getData(FarmAttachments.REACTOR_STATE).warnedAt();
            helper.assertValueEqual(first[0], helper.getLevel().getGameTime(), "averti a ce tick");
            helper.assertTrue(!event.cellLost() && event.pauseTicks() == 0, "pas d'arret");
        });
        helper.runAtTickTime(21, () -> {
            tick(helper);
            helper.assertValueEqual(controller.getData(FarmAttachments.REACTOR_STATE).warnedAt(), first[0], "pas deux fois en 30 s");
            helper.succeed();
        });
    }

    /** sous 10, l'arret d'urgence : la cellule perdue, 6 000 ticks de pause, la stabilite a 50, aucun bloc change autour. */
    @GameTest(template = "empty")
    public static void emergencyStopUnderTen(GameTestHelper helper) {
        BlockEntity controller = controller(helper);
        controller.setData(FarmAttachments.REACTOR_STATE, ReactorState.DEFAULT.withStability(5));
        List<BlockState> before = blocks(helper);
        ReactorTickEvent event = tick(helper);
        ReactorState state = controller.getData(FarmAttachments.REACTOR_STATE);
        helper.assertTrue(event.cellLost(), "la cellule est perdue");
        helper.assertValueEqual(event.pauseTicks(), 6000, "6 000 ticks de pause");
        helper.assertTrue(state.stability() == 50, "la stabilite remise a 50 : " + state);
        helper.assertValueEqual(state.stoppedUntil(), helper.getLevel().getGameTime() + 6000, "arrete jusqu'a");
        helper.assertTrue(blocks(helper).equals(before), "aucun bloc change");
        helper.succeed();
    }

    /** Une cellule de Pikoium chargee, rien ne brule (pause, reserve pleine) : ni arret, ni avertissement, l'ecran seulement. */
    @GameTest(template = "empty")
    public static void loadedCellOnlyShowsTheScreen(GameTestHelper helper) {
        BlockEntity controller = controller(helper);
        controller.setData(FarmAttachments.REACTOR_STATE, ReactorState.DEFAULT.withStability(5));
        ReactorTickEvent event = tick(helper, new TestView(helper.getLevel(), helper.absolutePos(CONTROLLER), 9, null,
                new ItemStack(FarmItems.PIKOIUM_CELL.get())));
        ReactorState state = controller.getData(FarmAttachments.REACTOR_STATE);
        helper.assertTrue(!event.cellLost() && event.pauseTicks() == 0, "pas d'arret d'urgence a vide");
        helper.assertTrue(state.stability() == 5 && state.warnedAt() < 0 && state.stoppedUntil() <= 0, "etat inchange : " + state);
        helper.assertValueEqual(event.screenValues().get(FarmGuiValues.REACTOR_STABILITY.getKey()), 50, "la stabilite a l'ecran");
        helper.assertValueEqual(event.screenValues().get(FarmGuiValues.REACTOR_POWER.getKey()), 100, "la puissance a l'ecran");
        helper.succeed();
    }

    /** Une cellule de Pikoium chargee sans bruler : la stabilite ne bouge pas, seconde apres seconde (cible 0 d'un 9 x 9 x 9 nu). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void loadedCellKeepsStability(GameTestHelper helper) {
        BlockEntity controller = controller(helper);
        controller.setData(FarmAttachments.REACTOR_STATE, ReactorState.DEFAULT.withStability(60));
        TestView view = new TestView(helper.getLevel(), helper.absolutePos(CONTROLLER), 9, null, new ItemStack(FarmItems.PIKOIUM_CELL.get()));
        for (int t = 1; t <= 61; t++) {
            helper.runAtTickTime(t, () -> tick(helper, view));
        }
        helper.runAtTickTime(62, () -> {
            helper.assertTrue(controller.getData(FarmAttachments.REACTOR_STATE).stability() == 60,
                    "toujours 60 : " + controller.getData(FarmAttachments.REACTOR_STATE));
            helper.succeed();
        });
    }

    /** Une cellule de deuterium brule, une de Pikoium attend : la puissance ne touche pas le deuterium, l'arret ne le detruit pas. */
    @GameTest(template = "empty")
    public static void deuteriumBurnsAtFullPowerBesideLoadedPikoium(GameTestHelper helper) {
        BlockEntity controller = controller(helper);
        controller.setData(FarmAttachments.REACTOR_STATE, ReactorState.DEFAULT.withPower(25).withStability(5));
        ItemStack deuterium = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("piko", "deuterium_fusion_cell")));
        ReactorTickEvent event = tick(helper, new TestView(helper.getLevel(), helper.absolutePos(CONTROLLER), 9,
                ReactorFuel.of(deuterium).orElseThrow(), new ItemStack(FarmItems.PIKOIUM_CELL.get())));
        helper.assertValueEqual(event.production(), 1000L, "le deuterium a pleine puissance");
        helper.assertTrue(!event.cellLost() && event.pauseTicks() == 0, "la cellule de deuterium n'est pas perdue");
        helper.succeed();
    }

    // --- le panneau de l'ecran ---

    /** Un bouton d'addon de l'ecran du reacteur, comme le poste Piko ; vrai si PikoFarm l'a pris. */
    private static boolean press(ReactorView view, Player player, int id) {
        ReactorButtonEvent event = new ReactorButtonEvent(view, player, id);
        NeoForge.EVENT_BUS.post(event);
        return event.isHandled();
    }

    /** les boutons - et + (1000, 1001) changent la puissance de 25, entre 25 et 100 ; un autre bouton d'addon n'est pas pris. */
    @GameTest(template = "empty")
    public static void powerButtonsStepByTwentyFive(GameTestHelper helper) {
        BlockEntity controller = controller(helper);
        TestView view = new TestView(helper.getLevel(), helper.absolutePos(CONTROLLER), 9, pikoium(), ItemStack.EMPTY);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(press(view, player, FarmReactor.POWER_DOWN), "le bouton - est a PikoFarm");
        helper.assertValueEqual(controller.getData(FarmAttachments.REACTOR_STATE).power(), 75, "100 - 25");
        for (int i = 0; i < 3; i++) {
            press(view, player, FarmReactor.POWER_DOWN);
        }
        helper.assertValueEqual(controller.getData(FarmAttachments.REACTOR_STATE).power(), 25, "jamais sous 25");
        helper.assertTrue(press(view, player, FarmReactor.POWER_UP), "le bouton + est a PikoFarm");
        helper.assertValueEqual(controller.getData(FarmAttachments.REACTOR_STATE).power(), 50, "25 + 25");
        helper.assertTrue(!press(view, player, ReactorButtonEvent.FIRST_ADDON_ID + 2), "un autre bouton d'addon n'est pas pris");
        helper.assertValueEqual(controller.getData(FarmAttachments.REACTOR_STATE).power(), 50, "inchangee");
        helper.succeed();
    }

    // --- les stabilisateurs ---

    private static final BlockPos STABILIZER = new BlockPos(2, 1, 1);

    /** Un stabilisateur refroidi en {@link #STABILIZER}, avec {@code coolant} mB de liquide de refroidissement. */
    private static CooledStabilizerBlockEntity cooled(GameTestHelper helper, int coolant) {
        helper.setBlock(STABILIZER, FarmBlocks.COOLED_REACTOR_STABILIZER.get());
        CooledStabilizerBlockEntity stabilizer = (CooledStabilizerBlockEntity) helper.getBlockEntity(STABILIZER);
        if (coolant > 0) {
            stabilizer.tank().fill(new FluidStack(coolant(), coolant), IFluidHandler.FluidAction.EXECUTE);
        }
        return stabilizer;
    }

    private static Fluid coolant() {
        return BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath("piko", "coolant"));
    }

    /** Le 9 x 9 x 9 au Pikoium, avec ce stabilisateur refroidi ; {@code burning} : la cellule brule, sinon elle n'est que chargee. */
    private static TestView withCooled(GameTestHelper helper, boolean burning) {
        return new TestView(helper.getLevel(), helper.absolutePos(CONTROLLER), 9, burning ? pikoium() : null,
                new ItemStack(FarmItems.PIKOIUM_CELL.get()), List.of(), List.of(helper.absolutePos(STABILIZER)));
    }

    /** les deux stabilisateurs sont des pieces de coque du reacteur (piko:reactor_modifier). */
    @GameTest(template = "empty")
    public static void stabilizersAreReactorModifiers(GameTestHelper helper) {
        helper.assertTrue(ReactorModifier.of(FarmBlocks.REACTOR_STABILIZER.get().defaultBlockState())
                .map(h -> h.is(FarmReactor.STABILIZER.getKey())).orElse(false), "le stabilisateur");
        helper.assertTrue(ReactorModifier.of(FarmBlocks.COOLED_REACTOR_STABILIZER.get().defaultBlockState())
                .map(h -> h.is(FarmReactor.COOLED_STABILIZER.getKey())).orElse(false), "le stabilisateur refroidi");
        helper.succeed();
    }

    /** le reservoir de 4 000 mB du refroidi, par sa capacite de bloc, refuse l'eau et prend le liquide de refroidissement. */
    @GameTest(template = "empty")
    public static void cooledStabilizerAcceptsOnlyCoolant(GameTestHelper helper) {
        cooled(helper, 0);
        IFluidHandler tank = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(STABILIZER), Direction.UP);
        helper.assertTrue(tank != null, "le reservoir est une capacite du bloc");
        helper.assertValueEqual(tank.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE), 0, "l'eau est refusee");
        helper.assertValueEqual(tank.fill(new FluidStack(coolant(), 5000), IFluidHandler.FluidAction.EXECUTE), 4000, "4 000 mB au plus");
        helper.succeed();
    }

    /** pendant qu'une cellule de Pikoium brule, le refroidi perd 10 mB par seconde ; chargee seulement, il garde tout. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cooledStabilizerDrainsWhileBurning(GameTestHelper helper) {
        controller(helper);
        CooledStabilizerBlockEntity stabilizer = cooled(helper, 1000);
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (!done[0] && helper.getLevel().getGameTime() % 20 == 0) {
                done[0] = true;
                tick(helper, withCooled(helper, false));
                helper.assertValueEqual(stabilizer.tank().getFluidAmount(), 1000, "chargee, rien ne part");
                tick(helper, withCooled(helper, true));
                helper.assertValueEqual(stabilizer.tank().getFluidAmount(), 990, "10 mB pour cette seconde");
                tick(helper, withCooled(helper, true));
                helper.assertValueEqual(stabilizer.tank().getFluidAmount(), 990, "pas deux fois dans la meme seconde");
                helper.succeed();
            }
        });
    }

    /** Review Focus 5 : un refroidi a sec ne compte pas (+0) ; rempli, il compte (+8). */
    @GameTest(template = "empty")
    public static void dryCooledStabilizerGivesNothing(GameTestHelper helper) {
        CooledStabilizerBlockEntity stabilizer = cooled(helper, 0);
        helper.assertValueEqual(FarmReactor.cooledStabilizers(withCooled(helper, true)), 0, "a sec : rien");
        stabilizer.tank().fill(new FluidStack(coolant(), 100), IFluidHandler.FluidAction.EXECUTE);
        helper.assertValueEqual(FarmReactor.cooledStabilizers(withCooled(helper, true)), 1, "rempli : il compte");
        helper.succeed();
    }

    /** un vrai Reacteur Stellaire de Piko (3 x 3 x 3, pose par identifiants) se forme avec les deux stabilisateurs et les compte. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void realReactorCountsStabilizers(GameTestHelper helper) {
        BlockPos center = new BlockPos(2, 2, 2), controller = new BlockPos(2, 2, 1);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            helper.setBlock(pos, FarmTestNetworks.piko("reactor_casing"));
        }
        helper.setBlock(center, Blocks.AIR);
        helper.setBlock(center.east(), FarmBlocks.REACTOR_STABILIZER.get());
        helper.setBlock(center.west(), FarmBlocks.COOLED_REACTOR_STABILIZER.get());
        helper.setBlock(controller, FarmTestNetworks.piko("reactor_controller").defaultBlockState()
                .trySetValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        helper.succeedWhen(() -> {
            ReactorView view = (ReactorView) helper.getBlockEntity(controller);
            helper.assertTrue(view.isFormed(), "le reacteur se forme avec ses stabilisateurs");
            helper.assertValueEqual(FarmReactor.stabilizers(view), 1, "un stabilisateur");
            helper.assertValueEqual(view.modifierCount(FarmReactor.COOLED_STABILIZER.getKey()), 1, "un stabilisateur refroidi");
        });
    }

    /** Les 27 blocs du gabarit, dans l'ordre. */
    private static List<BlockState> blocks(GameTestHelper helper) {
        List<BlockState> all = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(2, 2, 2))) {
            all.add(helper.getBlockState(pos));
        }
        return all;
    }
}

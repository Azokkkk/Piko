package fr.piko.test;

import fr.piko.Piko;
import fr.piko.cable.CableSockets;
import fr.piko.registry.PikoBlocks;
import fr.piko.storage.DataCableBlock;
import fr.piko.storage.TerminalBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les terminaux (terminal, terminal de fabrication, terminal d'acces aux motifs) : une prise au dos et une sur le dessus quand un cable de
 * donnees y tend son bras, jamais devant l'ecran ni sur les flancs ; elles tournent avec l'ecran, et un monde d'avant les retrouve.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class TerminalSocketGameTests {
    static final BlockPos CENTER = CableConnectionGameTests.CENTER;

    private static List<Block> terminals() {
        return List.of(PikoBlocks.TERMINAL.get(), PikoBlocks.CRAFTING_TERMINAL.get(), PikoBlocks.PATTERN_ACCESS_TERMINAL.get());
    }

    /**
     * Le terminal tourne au nord (l'ecran regarde le nord, le dos le sud), un cable de donnees sur chacune de ses six faces : deux prises, au
     * dos et dessus, dans les deux ordres de pose. Le cable du dos casse, sa prise s'en va ; celle du dessus reste.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void terminalSocketsFollowDataCables(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Block terminal : terminals()) {
            for (boolean blockFirst : new boolean[] {true, false}) {
                BlockState state = place(helper, terminal, Direction.NORTH, blockFirst);
                for (Direction side : Direction.values()) {
                    boolean expected = side == Direction.SOUTH || side == Direction.UP;
                    if (TerminalBlock.socket(state, side) != expected) {
                        wrong.add(name(terminal) + " " + side.getName() + (blockFirst ? "" : " (cables d'abord)"));
                    }
                }
                helper.setBlock(CENTER.south(), Blocks.AIR);
                BlockState after = helper.getBlockState(CENTER);
                if (TerminalBlock.socket(after, Direction.SOUTH) || !TerminalBlock.socket(after, Direction.UP)) {
                    wrong.add(name(terminal) + " apres la casse du cable du dos");
                }
            }
        }
        CableConnectionGameTests.clear(helper);
        helper.assertTrue(wrong.isEmpty(), "prises fausses : " + wrong);
        helper.succeed();
    }

    /** L'ecran tourne vers l'est : le dos passe a l'ouest, la prise le suit sans attendre. Le dessus garde la sienne. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void terminalSocketsTurnWithTheScreen(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Block terminal : terminals()) {
            place(helper, terminal, Direction.NORTH, true);
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(CENTER);
            for (Direction facing : List.of(Direction.EAST, Direction.SOUTH, Direction.WEST)) {
                level.setBlock(pos, level.getBlockState(pos).setValue(TerminalBlock.FACING, facing), Block.UPDATE_ALL);
                BlockState turned = level.getBlockState(pos);
                for (Direction side : Direction.values()) {
                    boolean expected = side == facing.getOpposite() || side == Direction.UP;
                    if (TerminalBlock.socket(turned, side) != expected) {
                        wrong.add(name(terminal) + " ecran " + facing.getName() + " : " + side.getName());
                    }
                }
            }
        }
        CableConnectionGameTests.clear(helper);
        helper.assertTrue(wrong.isEmpty(), "prises fausses apres rotation : " + wrong);
        helper.succeed();
    }

    /** Un terminal pose sur une machine (MOUNTED) a les memes prises. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void mountedTerminalKeepsItsSockets(GameTestHelper helper) {
        CableConnectionGameTests.clear(helper);
        ServerLevel level = helper.getLevel();
        helper.setBlock(CENTER.below(), PikoBlocks.STORAGE_CONTROLLER.get());
        helper.setBlock(CENTER, PikoBlocks.TERMINAL.get().defaultBlockState().setValue(TerminalBlock.FACING, Direction.NORTH));
        for (Direction side : List.of(Direction.SOUTH, Direction.UP)) {
            BlockPos pos = helper.absolutePos(CENTER.relative(side));
            level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(PikoBlocks.DATA_CABLE.get().defaultBlockState(), level, pos));
        }
        BlockState state = helper.getBlockState(CENTER);
        helper.assertTrue(state.getValue(TerminalBlock.MOUNTED), "le terminal n'est pas emboite sur l'ordinateur central");
        helper.assertTrue(TerminalBlock.socket(state, Direction.SOUTH) && TerminalBlock.socket(state, Direction.UP),
                "un terminal emboite perd ses prises");
        CableConnectionGameTests.clear(helper);
        helper.succeed();
    }

    /**
     * Un monde d'avant : le terminal n'a pas de prises, ses cables si. Le cable du dos est celui d'un reseau en ligne, qui se revoit a chaque
     * passage ({@link DataCableBlock#RECHECK_TICKS}) et fait revoir ses prises au terminal au bout de son bras.
     */
    @GameTest(template = "empty5", timeoutTicks = DataCableBlock.RECHECK_TICKS + 80)
    public static void oldWorldTerminalFindsItsSockets(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        // le cable du reseau en (1, 1, 1) ; le terminal au sud de lui, l'ecran au sud : son dos regarde le cable
        BlockPos terminal = new BlockPos(1, 1, 2);
        ServerLevel level = helper.getLevel();
        helper.setBlock(terminal, PikoBlocks.TERMINAL.get().defaultBlockState().setValue(TerminalBlock.FACING, Direction.SOUTH));
        BlockPos top = helper.absolutePos(terminal.above());
        level.setBlockAndUpdate(top, Block.updateFromNeighbourShapes(PikoBlocks.DATA_CABLE.get().defaultBlockState(), level, top));
        BlockState old = helper.getBlockState(terminal);
        for (Direction side : Direction.values()) {
            old = old.setValue(CableSockets.SOCKETS.get(side), false);
        }
        level.setBlock(helper.absolutePos(terminal), old, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        helper.assertFalse(TerminalBlock.socket(helper.getBlockState(terminal), Direction.NORTH), "l'etat d'avant a deja ses prises");
        helper.succeedWhen(() -> {
            BlockState now = helper.getBlockState(terminal);
            helper.assertTrue(TerminalBlock.socket(now, Direction.NORTH), "prise du dos toujours absente");
            helper.assertTrue(TerminalBlock.socket(now, Direction.UP), "prise du dessus toujours absente");
        });
    }

    /**
     * La forme, pour chaque terminal et chaque orientation : avec ses prises, elle couvre le bras du cable (6 x 6 pixels) au dos et dessus, du
     * bord de la case jusqu'au corps ; sans elles, rien ne depasse au dos (la forme d'avant).
     */
    @GameTest(template = "empty5")
    public static void terminalShapeMeetsCables(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Block terminal : terminals()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockState bare = terminal.defaultBlockState().setValue(TerminalBlock.FACING, facing);
                BlockState plugged = bare;
                for (Direction side : Direction.values()) {
                    plugged = plugged.setValue(CableSockets.SOCKETS.get(side), true);
                }
                Direction back = facing.getOpposite();
                VoxelShape with = shape(helper, plugged);
                VoxelShape without = shape(helper, bare);
                if (Shapes.joinIsNotEmpty(TransferSocketGameTests.box(back, 0, 3, 5, 11, 5, 11), with, BooleanOp.ONLY_FIRST)) {
                    wrong.add(name(terminal) + " " + facing.getName() + " : la prise du dos ne couvre pas le bras");
                }
                if (Shapes.joinIsNotEmpty(TransferSocketGameTests.box(Direction.UP, 0, 1, 5, 11, 5, 11), with, BooleanOp.ONLY_FIRST)) {
                    wrong.add(name(terminal) + " " + facing.getName() + " : la prise du dessus ne couvre pas le bras");
                }
                if (Shapes.joinIsNotEmpty(TransferSocketGameTests.box(back, 0, 2.9, 0, 16, 0, 16), without, BooleanOp.AND)) {
                    wrong.add(name(terminal) + " " + facing.getName() + " : sans prise, la forme depasse au dos");
                }
                if (Shapes.joinIsNotEmpty(TransferSocketGameTests.box(facing, 0, 2.9, 0, 16, 0, 16), with, BooleanOp.AND)) {
                    wrong.add(name(terminal) + " " + facing.getName() + " : la forme depasse devant l'ecran");
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "formes fausses : " + wrong);
        helper.succeed();
    }

    /**
     * Pose {@code terminal} au centre, l'ecran tourne vers {@code facing}, et un cable de donnees sur ses six faces (le bloc d'abord, ou les
     * cables d'abord, poses comme par un joueur). Rend l'etat du terminal.
     */
    static BlockState place(GameTestHelper helper, Block terminal, Direction facing, boolean blockFirst) {
        CableConnectionGameTests.clear(helper);
        ServerLevel level = helper.getLevel();
        BlockState state = terminal.defaultBlockState().setValue(TerminalBlock.FACING, facing);
        if (blockFirst) {
            helper.setBlock(CENTER, state);
        }
        for (Direction side : Direction.values()) {
            BlockPos pos = helper.absolutePos(CENTER.relative(side));
            level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(PikoBlocks.DATA_CABLE.get().defaultBlockState(), level, pos));
        }
        if (!blockFirst) {
            helper.setBlock(CENTER, state);
        }
        return helper.getBlockState(CENTER);
    }

    private static VoxelShape shape(GameTestHelper helper, BlockState state) {
        return state.getShape(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), CollisionContext.empty());
    }

    private static String name(Block block) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
    }
}

package fr.piko.test;

import fr.piko.Piko;
import fr.piko.cable.CableSockets;
import fr.piko.registry.PikoBlocks;
import fr.piko.storage.TransferBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les blocs de transfert (importeur, exportateur, acces d'energie, interface d'inventaire) : une prise sur chaque face ou un cable tend son
 * bras, jamais sur la face collee a la cible ; une forme qui laisse un anneau libre autour de la cible (le joueur la vise encore) et qui couvre
 * le bras du cable sur une face a prise.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class TransferSocketGameTests {
    static final BlockPos CENTER = CableConnectionGameTests.CENTER;
    /** Les faces du bloc tourne au nord qui recoivent un cable dans les essais. */
    static final List<Direction> CABLED = List.of(Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN, Direction.SOUTH);

    private static List<Block> transfers() {
        return List.of(PikoBlocks.IMPORTER.get(), PikoBlocks.EXPORTER.get(), PikoBlocks.ENERGY_ACCESS.get(), PikoBlocks.INVENTORY_INTERFACE.get());
    }

    /** Un coffre au nord, le bloc de transfert colle a lui, des cables de donnees sur ses cinq autres faces : cinq prises, pas au nord. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void transferSocketsFollowDataCables(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Block transfer : transfers()) {
            for (boolean blockFirst : new boolean[] {true, false}) {
                BlockState state = place(helper, transfer, PikoBlocks.DATA_CABLE.get(), blockFirst);
                for (Direction side : Direction.values()) {
                    boolean expected = CABLED.contains(side);
                    if (TransferBlock.socket(state, side) != expected) {
                        wrong.add(name(transfer) + " " + side.getName() + (blockFirst ? "" : " (cables d'abord)"));
                    }
                }
                // le cable de l'est casse : sa prise s'en va, les autres restent
                helper.setBlock(CENTER.east(), Blocks.AIR);
                BlockState after = helper.getBlockState(CENTER);
                if (TransferBlock.socket(after, Direction.EAST) || !TransferBlock.socket(after, Direction.WEST)) {
                    wrong.add(name(transfer) + " apres la casse du cable de l'est");
                }
            }
        }
        CableConnectionGameTests.clear(helper);
        helper.assertTrue(wrong.isEmpty(), "prises fausses : " + wrong);
        helper.succeed();
    }

    /** L'acces d'energie recoit l'energie des cables de cuivre : une prise pour eux aussi. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void energyAccessSocketsFollowCopperCables(GameTestHelper helper) {
        BlockState state = place(helper, PikoBlocks.ENERGY_ACCESS.get(), PikoBlocks.COPPER_CABLE.get(), true);
        for (Direction side : CABLED) {
            helper.assertTrue(TransferBlock.socket(state, side), "pas de prise pour le cable de cuivre " + side.getName());
        }
        helper.assertFalse(TransferBlock.socket(state, Direction.NORTH), "une prise sur la face collee a la cible");
        CableConnectionGameTests.clear(helper);
        helper.succeed();
    }

    /**
     * La cle tourne le bloc vers un cable : sa nouvelle face collee perd sa prise ; retourne vers le coffre, la prise revient (l'ancienne face
     * collee a un cable).
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void wrenchRotationMovesSockets(GameTestHelper helper) {
        place(helper, PikoBlocks.IMPORTER.get(), PikoBlocks.DATA_CABLE.get(), true);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(CENTER);
        level.setBlock(pos, level.getBlockState(pos).setValue(TransferBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
        helper.assertFalse(TransferBlock.socket(level.getBlockState(pos), Direction.EAST), "une prise montree sur la face collee");
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    BlockState east = level.getBlockState(pos);
                    helper.assertFalse(east.getValue(CableSockets.SOCKETS.get(Direction.EAST)), "une prise reste sur la face collee");
                    helper.assertTrue(TransferBlock.socket(east, Direction.SOUTH), "la prise du sud a disparu");
                    level.setBlock(pos, east.setValue(TransferBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(TransferBlock.socket(level.getBlockState(pos), Direction.EAST), "la prise de l'est n'est pas revenue");
                    CableConnectionGameTests.clear(helper);
                })
                .thenSucceed();
    }

    /** Un monde d'avant : le bloc n'a pas de prises, ses cables si. Il les retrouve de lui-meme en moins de RECHECK_TICKS. */
    @GameTest(template = "empty7", timeoutTicks = TransferBlock.RECHECK_TICKS + 60)
    public static void oldWorldTransferFindsItsSockets(GameTestHelper helper) {
        BlockState state = place(helper, PikoBlocks.EXPORTER.get(), PikoBlocks.DATA_CABLE.get(), true);
        BlockState old = state;
        for (Direction side : Direction.values()) {
            old = old.setValue(CableSockets.SOCKETS.get(side), false);
        }
        helper.getLevel().setBlock(helper.absolutePos(CENTER), old, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        helper.assertFalse(TransferBlock.socket(helper.getBlockState(CENTER), Direction.WEST), "l'etat d'avant a deja ses prises");
        helper.succeedWhen(() -> {
            BlockState now = helper.getBlockState(CENTER);
            for (Direction side : CABLED) {
                helper.assertTrue(TransferBlock.socket(now, side), "prise toujours absente : " + side.getName());
            }
        });
    }

    /**
     * La forme, pour chaque tete et chaque orientation, toutes prises montrees : rien dans l'anneau de 3 pixels autour de la face collee (le
     * joueur y vise la cible) ; et sur chaque autre face, la prise couvre le bras du cable (6 x 6 pixels) du bord de la case jusqu'au moyeu.
     */
    @GameTest(template = "empty5")
    public static void transferShapeFreesTargetAndMeetsCables(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (Block transfer : transfers()) {
            for (Direction facing : Direction.values()) {
                BlockState state = transfer.defaultBlockState().setValue(TransferBlock.FACING, facing);
                for (Direction side : Direction.values()) {
                    state = state.setValue(CableSockets.SOCKETS.get(side), side != facing);
                }
                VoxelShape shape = state.getShape(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), CollisionContext.empty());
                VoxelShape ring = Shapes.or(box(facing, 0, 1, 0, 3, 0, 16), box(facing, 0, 1, 13, 16, 0, 16),
                        box(facing, 0, 1, 0, 16, 0, 3), box(facing, 0, 1, 0, 16, 13, 16));
                if (Shapes.joinIsNotEmpty(shape, ring, BooleanOp.AND)) {
                    wrong.add(name(transfer) + " " + facing.getName() + " : la tete couvre l'anneau de la cible");
                }
                for (Direction side : Direction.values()) {
                    if (side != facing && Shapes.joinIsNotEmpty(box(side, 0, 4, 5, 11, 5, 11), shape, BooleanOp.ONLY_FIRST)) {
                        wrong.add(name(transfer) + " " + facing.getName() + " : la prise " + side.getName() + " ne couvre pas le bras");
                    }
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "formes fausses : " + wrong);
        helper.succeed();
    }

    /**
     * Pose un coffre au nord du centre, {@code transfer} au centre tourne vers lui, et un cable {@code cable} sur ses cinq autres faces (le bloc
     * d'abord, ou les cables d'abord, poses comme par un joueur). Rend l'etat du bloc.
     */
    static BlockState place(GameTestHelper helper, Block transfer, Block cable, boolean blockFirst) {
        CableConnectionGameTests.clear(helper);
        ServerLevel level = helper.getLevel();
        helper.setBlock(CENTER.north(), Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH));
        BlockState state = transfer.defaultBlockState().setValue(TransferBlock.FACING, Direction.NORTH);
        if (blockFirst) {
            helper.setBlock(CENTER, state);
        }
        for (Direction side : CABLED) {
            BlockPos pos = helper.absolutePos(CENTER.relative(side));
            level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(cable.defaultBlockState(), level, pos));
        }
        if (!blockFirst) {
            helper.setBlock(CENTER, state);
        }
        return helper.getBlockState(CENTER);
    }

    /**
     * Boite collee a la face {@code side} : profondeur [near, far] depuis cette face, [a0, a1] et [b0, b1] sur les deux autres axes (dans
     * l'ordre x, y, z).
     */
    static VoxelShape box(Direction side, double near, double far, double a0, double a1, double b0, double b1) {
        boolean negative = side.getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        double min = negative ? near : 16 - far;
        double max = negative ? far : 16 - near;
        return switch (side.getAxis()) {
            case X -> Block.box(min, a0, b0, max, a1, b1);
            case Y -> Block.box(a0, min, b0, a1, max, b1);
            case Z -> Block.box(a0, b0, min, a1, b1, max);
        };
    }

    private static String name(Block block) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
    }
}

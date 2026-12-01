package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.energy.EnergyCable;
import fr.piko.api.storage.NetworkBlock;
import fr.piko.cable.CableBlock;
import fr.piko.registry.PikoBlocks;
import fr.piko.storage.DataCableBlock;
import fr.piko.storage.TransferBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les cables se relient a tous les blocs qui le doivent, sur leurs six faces, quel que soit l'ordre de pose : le cable de donnees a chaque bloc du
 * reseau de stockage, le cable d'energie a chaque bloc qui expose de l'energie par cette face. Un bloc de transfert n'est pas relie par sa face
 * collee a sa cible (FACING). Un cable pose a la main a ses bras vers les voisins deja la ({@link Block#updateFromNeighbourShapes}, comme la
 * pose d'un joueur) ; un bloc pose apres lui met a jour son bras par la mise a jour de forme des voisins.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class CableConnectionGameTests {
    static final BlockPos CENTER = new BlockPos(3, 3, 3);

    /** Tous les blocs du reseau de stockage connus du registre, sauf les cables eux-memes. */
    private static List<Block> networkBlocks() {
        return BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof NetworkBlock && !(block instanceof DataCableBlock)).toList();
    }

    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void dataCableReachesEveryNetworkBlockOnSixFaces(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        for (Block block : networkBlocks()) {
            for (boolean blockFirst : new boolean[] {true, false}) {
                missing.addAll(placeAround(helper, block.defaultBlockState(), PikoBlocks.DATA_CABLE.get(), blockFirst, side -> true));
            }
        }
        helper.assertTrue(missing.isEmpty(), "cables de donnees sans bras vers le bloc : " + missing);
        helper.succeed();
    }

    /**
     * Le cable d'energie se relie a chaque bloc de Piko qui expose de l'energie par une face, et seulement par celles-la. Les blocs sont ceux du
     * registre de Piko qui ont une entite (la capacite d'energie vient d'elle).
     */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void energyCableReachesEveryPoweredBlockOnSixFaces(GameTestHelper helper) {
        List<String> missing = new ArrayList<>();
        int checked = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!Piko.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(block).getNamespace()) || !(block instanceof EntityBlock)
                    || block instanceof EnergyCable) {
                continue;
            }
            clear(helper);
            helper.setBlock(CENTER, block.defaultBlockState());
            BlockState placed = helper.getBlockState(CENTER);
            if (!placed.is(block)) {
                continue;
            }
            List<Direction> powered = new ArrayList<>();
            for (Direction side : Direction.values()) {
                if (helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(CENTER), side) != null) {
                    powered.add(side);
                }
            }
            if (powered.isEmpty()) {
                continue;
            }
            checked++;
            for (boolean blockFirst : new boolean[] {true, false}) {
                missing.addAll(placeAround(helper, block.defaultBlockState(), PikoBlocks.COPPER_CABLE.get(), blockFirst, powered::contains));
            }
        }
        clear(helper);
        helper.assertTrue(checked >= 20, "blocs a energie essayes : " + checked);
        helper.assertTrue(missing.isEmpty(), "cables d'energie sans bras vers le bloc : " + missing);
        helper.succeed();
    }

    /**
     * Pose {@code state} au centre et un cable sur chacune de ses faces (le bloc d'abord, ou les cables d'abord), puis rend la liste des faces
     * dont le cable n'a pas de bras vers le bloc alors qu'il le devrait ({@code expected}), ou en a un alors qu'il ne le devrait pas.
     */
    static List<String> placeAround(GameTestHelper helper, BlockState state, Block cable, boolean blockFirst,
                                    java.util.function.Predicate<Direction> expected) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        List<Direction> sides = new ArrayList<>();
        for (Direction side : Direction.values()) {
            if (!(state.getBlock() instanceof TransferBlock) || state.getValue(TransferBlock.FACING) != side) {
                sides.add(side);
            }
        }
        if (blockFirst) {
            helper.setBlock(CENTER, state);
        }
        for (Direction side : sides) {
            BlockPos pos = helper.absolutePos(CENTER.relative(side));
            level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(cable.defaultBlockState(), level, pos));
        }
        if (!blockFirst) {
            helper.setBlock(CENTER, state);
        }
        List<String> wrong = new ArrayList<>();
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        for (Direction side : sides) {
            BlockState placed = helper.getBlockState(CENTER.relative(side));
            boolean arm = placed.getValue(CableBlock.CONNECTIONS.get(side.getOpposite()));
            if (arm != expected.test(side)) {
                wrong.add(name + " " + side.getName() + (blockFirst ? "" : " (cable d'abord)") + (arm ? " : bras en trop" : ""));
            }
        }
        return wrong;
    }

    static void clear(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 1, 1), new BlockPos(5, 5, 5))) {
            helper.setBlock(pos, Blocks.AIR.defaultBlockState());
        }
    }
}

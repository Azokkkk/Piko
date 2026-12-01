package fr.pikofarm.machine.chamber;

import fr.piko.api.machine.MachineTier;
import fr.pikofarm.logic.ChamberShape;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * La lecture du cube de la chambre de fusion ou du fabricateur Piko dans le monde, place par place dans l'ordre de {@link ChamberShape#positions} : les
 * coeurs aux coins et aux aretes, le controleur et cinq vitres aux centres des faces, de l'air au centre. Le premier defaut arrete la
 * lecture et se dit avec ses coordonnees.
 */
public final class ChamberStructure {
    /** Ce que donne la lecture : formee ou non, le palier du coeur le plus faible, le premier defaut. */
    public record Result(boolean formed, MachineTier tier, Optional<Component> defect) {
        static Result defect(String kind, BlockPos pos) {
            return new Result(false, MachineTier.BASE,
                    Optional.of(Component.translatable("gui.pikofarm.chamber.defect." + kind, pos.getX(), pos.getY(), pos.getZ())));
        }
    }

    private ChamberStructure() {}

    /** Les 26 places de la coque d'un cube (coeurs, vitres et controleur), sans son centre. */
    public static List<BlockPos> shell(BlockPos center) {
        return ChamberShape.positions(center).stream().filter(pos -> !pos.equals(center)).toList();
    }

    /**
     * Le multibloc forme (chambre ou fabricateur) dont la coque contient {@code pos} (un coeur ou une vitre), cherchee parmi les controleurs a 2 blocs au plus ; vide
     * sinon. Elle sert au clic droit sur la coque et aux capacites qu'elle porte (objets, energie). Rien ne leve.
     */
    public static Optional<ShellMachineBlockEntity> controllerOf(Level level, BlockPos pos) {
        if (level == null) {
            return Optional.empty();
        }
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) {
            if (!level.isLoaded(at)) {
                continue;
            }
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof FusionChamberBlock && state.getValue(FusionChamberBlock.FORMED)) {
                BlockPos center = at.relative(state.getValue(FusionChamberBlock.FACING).getOpposite());
                ChamberShape.Role role = ChamberShape.role(center, pos);
                // l'usine universelle (5 x 5 x 5) a son propre index (FactoryStructure) : elle n'est pas un cube de 3
                if ((role == ChamberShape.Role.CORE || role == ChamberShape.Role.FACE) && level.getBlockEntity(at) instanceof ShellMachineBlockEntity machine
                        && machine.radius() == 1) {
                    return Optional.of(machine);
                }
            }
        }
        return Optional.empty();
    }

    /** Le cube de la chambre de fusion : un seul controleur (de chambre ou de fabricateur, qui en herite), coeurs de tout palier. */
    public static Result check(Level level, BlockPos controller, Direction facing) {
        return check(level, controller, facing, block -> block instanceof FusionChamberBlock, MachineTier.BASE);
    }

    /**
     * Le cube du controleur en {@code controller}, tourne vers {@code facing} (l'exterieur) : son centre est derriere lui.
     * {@code isController} dit quels blocs sont des controleurs de ce multibloc ; {@code minTier} est le palier de coeur exige.
     */
    public static Result check(Level level, BlockPos controller, Direction facing, Predicate<Block> isController, MachineTier minTier) {
        BlockPos center = controller.relative(facing.getOpposite());
        MachineTier weakest = MachineTier.ULTIMATE;
        for (BlockPos pos : ChamberShape.positions(center)) {
            // une place hors des troncons charges ne se lit pas (la lire chargerait le troncon)
            if (!level.isLoaded(pos)) {
                return Result.defect("unloaded", pos);
            }
            BlockState state = level.getBlockState(pos);
            switch (ChamberShape.role(center, pos)) {
                case CORE -> {
                    if (state.getBlock() instanceof MachineCoreBlock core) {
                        if (core.tier().ordinal() < minTier.ordinal()) {
                            return Result.defect("core_tier", pos);
                        }
                        weakest = core.tier().ordinal() < weakest.ordinal() ? core.tier() : weakest;
                    } else {
                        return Result.defect(isController.test(state.getBlock()) ? "misplaced" : "core", pos);
                    }
                }
                case FACE -> {
                    if (pos.equals(controller)) {
                        continue;
                    }
                    if (isController.test(state.getBlock())) {
                        return Result.defect("controllers", pos);
                    }
                    if (!(state.getBlock() instanceof ContainmentGlassBlock)) {
                        return Result.defect("face", pos);
                    }
                }
                case CENTER -> {
                    if (!state.isAir()) {
                        return Result.defect("center", pos);
                    }
                }
                default -> {}
            }
        }
        return new Result(true, weakest, Optional.empty());
    }
}

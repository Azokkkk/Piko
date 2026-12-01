package fr.pikofarm.machine.factory;

import fr.piko.api.machine.MachineTier;
import fr.pikofarm.logic.FactoryShape;
import fr.pikofarm.machine.chamber.ChamberStructure;
import fr.pikofarm.machine.chamber.ContainmentGlassBlock;
import fr.pikofarm.machine.chamber.FusionChamberBlock;
import fr.pikofarm.machine.chamber.MachineCoreBlock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * La lecture du cube de l'usine universelle dans le monde, place par place dans l'ordre de {@link FactoryShape#positions} : des
 * coeurs stellaires aux coins et aux aretes, des boitiers d'usine ou des vitres aux faces, le controleur au centre de l'une d'elles, de
 * l'air dedans. Le premier defaut arrete la lecture et se dit avec ses coordonnees, avec les mots de la chambre quand ils conviennent.
 * <p>
 * Les usines formees se rangent dans un index par monde (place de la coque vers son controleur) : la coque porte l'energie du
 * controleur, qui peut etre a 4 blocs d'elle, trop loin pour la chercher autour d'elle a chaque demande.
 */
public final class FactoryStructure {
    private static final Map<Level, Map<BlockPos, BlockPos>> INDEX = new WeakHashMap<>();

    private FactoryStructure() {}

    private static ChamberStructure.Result defect(String key, BlockPos pos) {
        return new ChamberStructure.Result(false, MachineTier.BASE,
                Optional.of(Component.translatable(key, pos.getX(), pos.getY(), pos.getZ())));
    }

    private static ChamberStructure.Result chamberDefect(String kind, BlockPos pos) {
        return defect("gui.pikofarm.chamber.defect." + kind, pos);
    }

    /** Le cube du controleur en {@code controller}, tourne vers {@code facing} (l'exterieur) : son centre est a 2 blocs derriere lui. */
    public static ChamberStructure.Result check(Level level, BlockPos controller, Direction facing) {
        BlockPos center = controller.relative(facing.getOpposite(), FactoryShape.RADIUS);
        for (BlockPos pos : FactoryShape.positions(center)) {
            // une place hors des troncons charges ne se lit pas (la lire chargerait le troncon)
            if (!level.isLoaded(pos)) {
                return chamberDefect("unloaded", pos);
            }
            BlockState state = level.getBlockState(pos);
            // tout controleur de multibloc (chambre, fabricateur, usine) compte comme controleur
            boolean isController = state.getBlock() instanceof FusionChamberBlock;
            switch (FactoryShape.role(center, pos)) {
                case CORE -> {
                    if (state.getBlock() instanceof MachineCoreBlock core) {
                        if (core.tier().ordinal() < MachineTier.ULTIMATE.ordinal()) {
                            return chamberDefect("core_tier", pos);
                        }
                    } else {
                        return chamberDefect(isController ? "misplaced" : "core", pos);
                    }
                }
                case FACE -> {
                    if (pos.equals(controller)) {
                        continue;
                    }
                    if (isController) {
                        return chamberDefect("controllers", pos);
                    }
                    if (!(state.getBlock() instanceof UniversalFactoryCasingBlock) && !(state.getBlock() instanceof ContainmentGlassBlock)) {
                        return defect("gui.pikofarm.factory.defect.face", pos);
                    }
                }
                case INSIDE -> {
                    if (!state.isAir()) {
                        return defect("gui.pikofarm.factory.defect.inside", pos);
                    }
                }
                default -> {}
            }
        }
        return new ChamberStructure.Result(true, MachineTier.ULTIMATE, Optional.empty());
    }

    /** La coque de l'usine du controleur {@code controller} : vide si elle est defaite ou cassee. */
    static synchronized void index(Level level, BlockPos controller, List<BlockPos> shell) {
        Map<BlockPos, BlockPos> places = INDEX.computeIfAbsent(level, l -> new HashMap<>());
        BlockPos at = controller.immutable();
        places.values().removeIf(at::equals);
        for (BlockPos pos : shell) {
            places.put(pos.immutable(), at);
        }
        if (places.isEmpty()) {
            INDEX.remove(level);
        }
    }

    /** L'usine formee dont la coque contient {@code pos} (coeur, boitier ou vitre), vide sinon. Rien ne leve. */
    public static Optional<UniversalFactoryBlockEntity> controllerOf(Level level, BlockPos pos) {
        if (level == null) {
            return Optional.empty();
        }
        BlockPos controller;
        synchronized (FactoryStructure.class) {
            Map<BlockPos, BlockPos> places = INDEX.get(level);
            controller = places == null ? null : places.get(pos);
        }
        if (controller == null || !level.isLoaded(controller)) {
            return Optional.empty();
        }
        return level.getBlockEntity(controller) instanceof UniversalFactoryBlockEntity factory && !factory.isRemoved() && factory.formed()
                ? Optional.of(factory) : Optional.empty();
    }
}

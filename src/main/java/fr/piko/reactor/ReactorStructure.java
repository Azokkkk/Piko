package fr.piko.reactor;

import fr.piko.block.MachineBlock;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Mesure du Reacteur Stellaire : un cube creux de 3 a 9 de cote, dont la coque est faite de {@link ReactorPart} et la chambre d'air.
 * Le controleur est sur une face ; la chambre commence juste derriere lui. On mesure la chambre en avancant dans l'air depuis cette case
 * (le long de la face et vers l'interieur, 7 cases au plus), puis on verifie qu'elle est un cube, toute en air, et que la coque est complete.
 * Le premier defaut trouve est garde, avec sa position.
 */
public final class ReactorStructure {
    /** Cote de la chambre : de 1 (reacteur 3x3x3) a 7 (9x9x9). */
    public static final int MAX_CHAMBER = 7;

    private ReactorStructure() {}

    /** Ce que la mesure lit du monde : le niveau, ou une vue partielle dans les tests. */
    public interface View {
        boolean loaded(BlockPos pos);

        BlockState state(BlockPos pos);

        @Nullable
        BlockEntity entity(BlockPos pos);

        static View of(Level level) {
            return new View() {
                @Override
                public boolean loaded(BlockPos pos) {
                    return level.isLoaded(pos);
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
        }
    }

    /** Une case non chargee : la mesure s'arrete sans rien conclure. */
    private static final class Unloaded extends RuntimeException {
        Unloaded() {
            super(null, null, false, false);
        }
    }

    private static BlockState read(View view, BlockPos pos) {
        if (!view.loaded(pos)) {
            throw new Unloaded();
        }
        return view.state(pos);
    }

    private static boolean air(View view, BlockPos pos) {
        return read(view, pos).isAir();
    }

    /** Un bloc de coque : une piece de Piko, ou une piece d'addon (piko:reactor_modifier). */
    private static boolean part(View view, BlockPos pos) {
        BlockState state = read(view, pos);
        return state.getBlock() instanceof ReactorPart || fr.piko.api.reactor.ReactorModifier.of(state).isPresent();
    }

    public static ReactorScan scan(Level level, BlockPos controller, Direction facing) {
        return scan(View.of(level), controller, facing);
    }

    public static ReactorScan scan(View view, BlockPos controller, Direction facing) {
        try {
            return measure(view, controller, facing);
        } catch (Unloaded e) {
            return ReactorScan.failure(ReactorScan.Result.UNLOADED, null);
        }
    }

    /** Une marche dans l'air depuis la case de depart, sans la compter : 0 a {@code MAX_CHAMBER} cases (une de plus : trop grand). */
    private static int walk(View view, BlockPos start, Direction direction) {
        int steps = 0;
        BlockPos pos = start.relative(direction);
        while (steps <= MAX_CHAMBER && air(view, pos)) {
            steps++;
            pos = pos.relative(direction);
        }
        return steps;
    }

    private static ReactorScan measure(View view, BlockPos controller, Direction facing) {
        Direction inward = facing.getOpposite();
        BlockPos start = controller.relative(inward);
        if (!air(view, start)) {
            return ReactorScan.failure(ReactorScan.Result.NO_CHAMBER, start);
        }
        // Les deux axes de la face du controleur, et la profondeur
        Direction[] across = facing.getAxis() == Direction.Axis.Y
                ? new Direction[] {Direction.EAST, Direction.SOUTH}
                : new Direction[] {facing.getClockWise(), Direction.UP};
        Direction a = across[0];
        Direction b = across[1];
        int aPos = walk(view, start, a);
        int aNeg = walk(view, start, a.getOpposite());
        int bPos = walk(view, start, b);
        int bNeg = walk(view, start, b.getOpposite());
        int depth = 1 + walk(view, start, inward);
        int width = 1 + aPos + aNeg;
        int height = 1 + bPos + bNeg;
        if (width != height || height != depth) {
            return notCube(view, start, a, b, inward, aPos, aNeg, bPos, bNeg, width, height, depth);
        }
        int side = width;
        if (side > MAX_CHAMBER) {
            return ReactorScan.failure(ReactorScan.Result.TOO_BIG, null);
        }
        BlockPos corner1 = start.relative(a, -aNeg).relative(b, -bNeg);
        BlockPos corner2 = start.relative(a, aPos).relative(b, bPos).relative(inward, side - 1);
        BlockPos chamberMin = new BlockPos(Math.min(corner1.getX(), corner2.getX()), Math.min(corner1.getY(), corner2.getY()),
                Math.min(corner1.getZ(), corner2.getZ()));
        BlockPos chamberMax = chamberMin.offset(side - 1, side - 1, side - 1);
        for (BlockPos pos : BlockPos.betweenClosed(chamberMin, chamberMax)) {
            if (!air(view, pos)) {
                return ReactorScan.failure(ReactorScan.Result.CHAMBER_NOT_EMPTY, pos.immutable());
            }
        }
        BlockPos min = chamberMin.offset(-1, -1, -1);
        BlockPos max = chamberMax.offset(1, 1, 1);
        List<BlockPos> ports = new ArrayList<>();
        java.util.Map<net.minecraft.resources.ResourceKey<fr.piko.api.reactor.ReactorModifier>, List<BlockPos>> modifiers = new java.util.LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            boolean shell = pos.getX() == min.getX() || pos.getX() == max.getX() || pos.getY() == min.getY() || pos.getY() == max.getY()
                    || pos.getZ() == min.getZ() || pos.getZ() == max.getZ();
            if (!shell) {
                continue;
            }
            BlockState state = read(view, pos);
            if (!(state.getBlock() instanceof ReactorPart)) {
                var modifier = fr.piko.api.reactor.ReactorModifier.of(state).flatMap(net.minecraft.core.Holder::unwrapKey);
                if (modifier.isEmpty()) {
                    return ReactorScan.failure(ReactorScan.Result.MISSING_BLOCK, pos.immutable());
                }
                modifiers.computeIfAbsent(modifier.get(), key -> new ArrayList<>()).add(pos.immutable());
                continue;
            }
            if (state.getBlock() instanceof ReactorControllerBlock && before(pos, controller) && runs(state, pos, chamberMin, chamberMax)) {
                return ReactorScan.failure(ReactorScan.Result.OTHER_CONTROLLER, pos.immutable());
            }
            if (view.entity(pos) instanceof ReactorLinked) {
                ports.add(pos.immutable());
            }
        }
        java.util.Map<net.minecraft.resources.ResourceKey<fr.piko.api.reactor.ReactorModifier>, List<BlockPos>> found = new java.util.LinkedHashMap<>();
        modifiers.forEach((key, positions) -> found.put(key, List.copyOf(positions)));
        return new ReactorScan(ReactorScan.Result.FORMED, side + 2, min, max, null, List.copyOf(ports), java.util.Collections.unmodifiableMap(found));
    }

    /**
     * Les trois mesures different. Un trou dans la coque allonge une mesure (l'air continue dehors) : si deux mesures s'accordent (cote n)
     * et que la troisieme est plus longue, on regarde ou serait la paroi sur cette marche ; une case d'air bordee de coque, avec le dehors
     * juste apres, est le trou a montrer au joueur. Sinon, ce n'est pas un cube.
     */
    private static ReactorScan notCube(View view, BlockPos start, Direction a, Direction b, Direction inward,
                                       int aPos, int aNeg, int bPos, int bNeg, int width, int height, int depth) {
        BlockPos hole = null;
        if (height == depth && width > height) {
            hole = firstNonNull(candidate(view, start, a, b, height - aNeg, aPos), candidate(view, start, a.getOpposite(), b, height - aPos, aNeg));
        } else if (width == depth && height > width) {
            hole = firstNonNull(candidate(view, start, b, a, width - bNeg, bPos), candidate(view, start, b.getOpposite(), a, width - bPos, bNeg));
        } else if (width == height && depth > width) {
            hole = candidate(view, start, inward, a, width, depth - 1);
        }
        if (hole != null) {
            return ReactorScan.failure(ReactorScan.Result.MISSING_BLOCK, hole);
        }
        boolean tooBig = Math.min(width, Math.min(height, depth)) > MAX_CHAMBER;
        return ReactorScan.failure(tooBig ? ReactorScan.Result.TOO_BIG : ReactorScan.Result.NOT_CUBE, null);
    }

    @Nullable
    private static BlockPos firstNonNull(@Nullable BlockPos first, @Nullable BlockPos second) {
        return first != null ? first : second;
    }

    /** La case a {@code k} pas sur la marche (qui en a fait {@code steps}) est-elle un trou : coque des deux cotes, et pas apres ? */
    @Nullable
    private static BlockPos candidate(View view, BlockPos start, Direction direction, Direction side, int k, int steps) {
        if (k < 1 || k > steps) {
            return null;
        }
        BlockPos pos = start.relative(direction, k);
        BlockPos beyond = pos.relative(direction);
        boolean wall = part(view, pos.relative(side)) && part(view, pos.relative(side.getOpposite()));
        boolean outside = !(part(view, beyond.relative(side)) && part(view, beyond.relative(side.getOpposite())));
        return wall && outside ? pos.immutable() : null;
    }

    /**
     * Ce controleur de la coque dirigerait-il ce cube : sa chambre (la case derriere lui) est-elle dans celle-ci ? Un controleur sur une
     * arete, tourne vers l'interieur, ou celui d'un reacteur voisin dans un mur commun ne gene pas.
     */
    private static boolean runs(BlockState state, BlockPos pos, BlockPos chamberMin, BlockPos chamberMax) {
        BlockPos behind = chamber(pos, state.getValue(MachineBlock.FACING));
        return behind.getX() >= chamberMin.getX() && behind.getX() <= chamberMax.getX() && behind.getY() >= chamberMin.getY()
                && behind.getY() <= chamberMax.getY() && behind.getZ() >= chamberMin.getZ() && behind.getZ() <= chamberMax.getZ();
    }

    /** Ordre des controleurs : x, puis y, puis z (le plus petit dirige le reacteur). */
    private static boolean before(BlockPos p, BlockPos q) {
        if (p.getX() != q.getX()) {
            return p.getX() < q.getX();
        }
        if (p.getY() != q.getY()) {
            return p.getY() < q.getY();
        }
        return p.getZ() < q.getZ();
    }

    /** Une case de la chambre : celle juste derriere le controleur. */
    public static BlockPos chamber(BlockPos controller, Direction facing) {
        return controller.relative(facing.getOpposite());
    }
}

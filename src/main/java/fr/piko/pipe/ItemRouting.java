package fr.piko.pipe;

import fr.piko.pipe.TravellingItem.Target;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Trouve ou envoyer un objet : parcours en largeur des tuyaux d'objets relies, a la recherche des inventaires
 * les plus proches (en nombre de tuyaux) qui l'acceptent. Les cotes en extraction ne recoivent rien.
 */
public final class ItemRouting {
    public static final int MAX_PIPES = 1024;

    /** Chemin trouve : directions de tuyau en tuyau, inventaire d'arrivee, quantite qu'il accepte. */
    public record Route(Deque<Direction> steps, Target target, int accepted) {}

    private ItemRouting() {}

    /** Les meilleures routes (meme distance minimale) depuis {@code start}, sauf vers {@code exclude}. */
    public static List<Route> nearest(Level level, BlockPos start, ItemStack stack, @Nullable Target exclude) {
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        parent.put(start, start);
        List<BlockPos> layer = List.of(start);
        while (!layer.isEmpty() && parent.size() < MAX_PIPES) {
            List<Route> found = new ArrayList<>();
            List<BlockPos> next = new ArrayList<>();
            for (BlockPos pipe : layer) {
                BlockState state = level.getBlockState(pipe);
                if (!(state.getBlock() instanceof ItemPipeBlock)) {
                    continue;
                }
                for (Direction direction : Direction.values()) {
                    PipeSide side = state.getValue(PipeBlock.SIDES.get(direction));
                    BlockPos neighbor = pipe.relative(direction);
                    if (side == PipeSide.NONE || !level.isLoaded(neighbor)) {
                        continue;
                    }
                    if (level.getBlockEntity(pipe) instanceof ItemPipeBlockEntity entity && !entity.allows(direction, stack)) {
                        continue;
                    }
                    if (level.getBlockState(neighbor).getBlock() instanceof ItemPipeBlock) {
                        if (!parent.containsKey(neighbor)) {
                            parent.put(neighbor, pipe);
                            next.add(neighbor);
                        }
                        continue;
                    }
                    Target target = new Target(neighbor, direction.getOpposite());
                    if (side == PipeSide.EXTRACT || target.equals(exclude)) {
                        continue;
                    }
                    int accepted = accepted(level, target, stack);
                    if (accepted > 0) {
                        found.add(new Route(path(parent, start, pipe), target, accepted));
                    }
                }
            }
            if (!found.isEmpty()) {
                return found;
            }
            layer = next;
        }
        return List.of();
    }

    /** Route vers un inventaire precis (retour a la source), s'il est joignable et accepte encore l'objet. */
    @Nullable
    public static Route toward(Level level, BlockPos start, ItemStack stack, Target wanted) {
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        parent.put(start, start);
        Deque<BlockPos> queue = new ArrayDeque<>(List.of(start));
        BlockPos last = wanted.pos().relative(wanted.side());
        while (!queue.isEmpty() && parent.size() < MAX_PIPES) {
            BlockPos pipe = queue.poll();
            if (pipe.equals(last)) {
                int accepted = accepted(level, wanted, stack);
                return accepted > 0 ? new Route(path(parent, start, pipe), wanted, accepted) : null;
            }
            BlockState state = level.getBlockState(pipe);
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = pipe.relative(direction);
                if (state.getBlock() instanceof ItemPipeBlock && state.getValue(PipeBlock.SIDES.get(direction)) != PipeSide.NONE
                        && level.isLoaded(neighbor) && level.getBlockState(neighbor).getBlock() instanceof ItemPipeBlock
                        && !parent.containsKey(neighbor)) {
                    parent.put(neighbor, pipe);
                    queue.add(neighbor);
                }
            }
        }
        return null;
    }

    /** Combien de l'objet l'inventaire prendrait (insertion simulee). */
    public static int accepted(Level level, Target target, ItemStack stack) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, target.pos(), target.side());
        if (handler == null) {
            return 0;
        }
        return stack.getCount() - ItemHandlerHelper.insertItem(handler, stack.copy(), true).getCount();
    }

    private static Deque<Direction> path(Map<BlockPos, BlockPos> parent, BlockPos start, BlockPos end) {
        Deque<Direction> steps = new ArrayDeque<>();
        BlockPos current = end;
        while (!current.equals(start)) {
            BlockPos previous = parent.get(current);
            steps.addFirst(Direction.fromDelta(current.getX() - previous.getX(), current.getY() - previous.getY(), current.getZ() - previous.getZ()));
            current = previous;
        }
        return steps;
    }
}

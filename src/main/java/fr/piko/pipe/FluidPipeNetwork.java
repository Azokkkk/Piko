package fr.piko.pipe;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Reseau de tuyaux de liquide relies (les deux cotes connectes). Un seul liquide, reparti entre les tuyaux
 * au prorata de leur contenance. Chaque tick : aspiration des cotes en extraction, livraison equitable aux
 * sorties, puis reequilibrage des parts. Le reseau n'est qu'une vue : le liquide vit dans les tuyaux.
 */
public final class FluidPipeNetwork {
    public static final int MAX_PIPES = 1024;
    private static final Map<Level, Map<BlockPos, FluidPipeNetwork>> CACHE = new WeakHashMap<>();

    private record Port(BlockPos pos, Direction face, int rate) {}

    private final List<BlockPos> pipes;
    /** Reseau de tuyaux a gaz (ne porte que des gaz) ou de liquide (refuse les gaz). */
    private final boolean gas;
    private final List<Port> outputs;
    private final List<Port> extractions;
    private long lastTick = -1;
    /** Les parts ont ete reequilibrees depuis la construction (apres une fusion, elles peuvent etre inegales). */
    private boolean balanced;

    private FluidPipeNetwork(List<BlockPos> pipes, boolean gas, List<Port> outputs, List<Port> extractions) {
        this.pipes = pipes;
        this.gas = gas;
        this.outputs = outputs;
        this.extractions = extractions;
    }

    public static FluidPipeNetwork of(Level level, BlockPos pipe) {
        Map<BlockPos, FluidPipeNetwork> byPos = CACHE.computeIfAbsent(level, l -> new HashMap<>());
        FluidPipeNetwork network = byPos.get(pipe);
        if (network == null) {
            network = build(level, pipe);
            for (BlockPos pos : network.pipes) {
                byPos.put(pos, network);
            }
        }
        return network;
    }

    public static void invalidate(Level level) {
        CACHE.remove(level);
    }

    private static FluidPipeNetwork build(Level level, BlockPos start) {
        Set<BlockPos> seen = new LinkedHashSet<>(List.of(start));
        Deque<BlockPos> queue = new ArrayDeque<>(List.of(start));
        List<Port> outputs = new ArrayList<>();
        List<Port> extractions = new ArrayList<>();
        boolean gas = level.getBlockState(start).getBlock() instanceof FluidPipeBlock first && first.gas();
        while (!queue.isEmpty() && seen.size() < MAX_PIPES) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof FluidPipeBlock block)) {
                continue;
            }
            for (Direction direction : Direction.values()) {
                PipeSide side = state.getValue(PipeBlock.SIDES.get(direction));
                BlockPos neighbor = pos.relative(direction);
                if (side == PipeSide.NONE || !level.isLoaded(neighbor)) {
                    continue;
                }
                BlockState other = level.getBlockState(neighbor);
                if (other.getBlock() instanceof FluidPipeBlock otherPipe && otherPipe.gas() == gas) {
                    if (other.getValue(PipeBlock.SIDES.get(direction.getOpposite())) != PipeSide.NONE && seen.add(neighbor)) {
                        queue.add(neighbor);
                    }
                } else {
                    Port port = new Port(neighbor, direction.getOpposite(), block.tier().fluidRate());
                    (side == PipeSide.EXTRACT ? extractions : outputs).add(port);
                }
            }
        }
        return new FluidPipeNetwork(List.copyOf(seen), gas, outputs, extractions);
    }

    /** Nombre de tuyaux du reseau (pour l'analyseur). */
    public int size() {
        return pipes.size();
    }

    /** Ce que contient le reseau en ce moment : le liquide (ou gaz) et la quantite totale dans ses tuyaux. */
    public FluidStack contents(Level level) {
        FluidStack fluid = FluidStack.EMPTY;
        long total = 0;
        for (BlockPos pos : pipes) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipe && !pipe.share().isEmpty()) {
                fluid = fluid.isEmpty() ? pipe.share() : fluid;
                total += pipe.share().getAmount();
            }
        }
        return fluid.isEmpty() ? FluidStack.EMPTY : fluid.copyWithAmount((int) Math.min(Integer.MAX_VALUE, total));
    }

    /** Contenance totale des tuyaux charges. */
    public long capacity(Level level) {
        long capacity = 0;
        for (BlockPos pos : pipes) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipe) {
                capacity += pipe.tier().fluidCapacity();
            }
        }
        return capacity;
    }

    /** Une seule fois par tick de jeu, quel que soit le tuyau qui appelle. */
    public void tick(Level level) {
        long now = level.getGameTime();
        if (now == lastTick) {
            return;
        }
        lastTick = now;
        List<FluidPipeBlockEntity> entities = new ArrayList<>();
        FluidStack fluid = FluidStack.EMPTY;
        long total = 0;
        long capacity = 0;
        for (BlockPos pos : pipes) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof FluidPipeBlockEntity pipe) {
                entities.add(pipe);
                capacity += pipe.tier().fluidCapacity();
                if (!pipe.share().isEmpty()) {
                    total += pipe.share().getAmount();
                    fluid = fluid.isEmpty() ? pipe.share() : fluid;
                }
            }
        }
        if (entities.isEmpty()) {
            return;
        }
        long before = total;
        // Aspiration
        for (Port port : extractions) {
            int room = (int) Math.min(port.rate(), capacity - total);
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, port.pos(), port.face());
            if (room <= 0 || handler == null) {
                continue;
            }
            FluidStack offered = fluid.isEmpty()
                    ? handler.drain(room, IFluidHandler.FluidAction.SIMULATE)
                    : handler.drain(fluid.copyWithAmount(room), IFluidHandler.FluidAction.SIMULATE);
            if (offered.isEmpty() || fr.piko.registry.PikoFluids.isGas(offered) != gas) {
                continue; // un tuyau a gaz n'aspire que des gaz, un tuyau de liquide jamais
            }
            FluidStack drained = handler.drain(offered, IFluidHandler.FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                fluid = fluid.isEmpty() ? drained.copyWithAmount(1) : fluid;
                total += drained.getAmount();
            }
        }
        // Livraison : part egale pour chaque sortie qui accepte, puis le reste a qui en veut encore
        if (total > 0 && !outputs.isEmpty()) {
            List<IFluidHandler> takers = new ArrayList<>();
            for (Port port : outputs) {
                IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, port.pos(), port.face());
                if (handler != null && handler.fill(fluid.copyWithAmount(1), IFluidHandler.FluidAction.SIMULATE) > 0) {
                    takers.add(handler);
                }
            }
            for (int i = 0; i < takers.size() && total > 0; i++) {
                int share = (int) Math.max(1, total / (takers.size() - i));
                total -= takers.get(i).fill(fluid.copyWithAmount(share), IFluidHandler.FluidAction.EXECUTE);
            }
            for (IFluidHandler taker : takers) {
                if (total <= 0) {
                    break;
                }
                total -= taker.fill(fluid.copyWithAmount((int) Math.min(Integer.MAX_VALUE, total)), IFluidHandler.FluidAction.EXECUTE);
            }
        }
        if (total == before && balanced) {
            return;
        }
        balanced = true;
        // Reequilibrage : chaque tuyau garde une part proportionnelle a sa contenance
        long left = total;
        for (int i = 0; i < entities.size(); i++) {
            FluidPipeBlockEntity pipe = entities.get(i);
            long part = i == entities.size() - 1 ? left : total * pipe.tier().fluidCapacity() / capacity;
            left -= part;
            pipe.setShare(part <= 0 || fluid.isEmpty() ? FluidStack.EMPTY : fluid.copyWithAmount((int) part));
        }
    }
}

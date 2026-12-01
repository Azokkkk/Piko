package fr.piko.cable;

import fr.piko.api.energy.EnergyCable;
import fr.piko.energy.EnergyHelper;
import fr.piko.energy.PikoEnergyStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Un ensemble de cables relies. Les cables ne stockent rien : l'energie recue est immediatement
 * repartie entre tous les blocs branches (sauf celui qui l'envoie), dans la limite du debit du reseau.
 * Le reseau allume aussi ses cables (POWERED) tant que du courant y passe.
 */
public final class CableNetwork {
    public static final int MAX_CABLES = 4096;
    /** Ticks sans transfert avant que les cables s'eteignent. */
    public static final int IDLE_TICKS = 20;

    private record Endpoint(BlockPos pos, Direction side) {}

    private final Set<BlockPos> cables;
    private final List<Endpoint> endpoints;
    private final int rate;
    @Nullable
    private final BlockPos anchor;
    private long tick = -1;
    private int movedThisTick;
    private boolean distributing;
    private long lastTransfer;
    /** Etat affiche par tous les cables ; null si melange (cable ajoute a un reseau allume...). */
    @Nullable
    private Boolean shownPowered;

    private CableNetwork(Set<BlockPos> cables, @Nullable BlockPos anchor, List<Endpoint> endpoints, int rate, @Nullable Boolean shownPowered,
                         long now) {
        this.cables = cables;
        this.endpoints = endpoints;
        this.rate = rate;
        this.anchor = anchor;
        this.shownPowered = shownPowered;
        this.lastTransfer = now;
    }

    public static CableNetwork build(Level level, BlockPos start) {
        Set<BlockPos> cables = CableNetworkGraph.connectedComponent(start,
                pos -> level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof EnergyCable, MAX_CABLES);
        int rate = Integer.MAX_VALUE;
        int lit = 0;
        // l'ancre recoit le tick qui eteint le reseau : un cable de Piko de preference, car un cable d'addon peut ignorer ce tick
        BlockPos anchor = null;
        List<Endpoint> endpoints = new ArrayList<>();
        for (BlockPos cable : cables) {
            BlockState state = level.getBlockState(cable);
            if (state.getBlock() instanceof EnergyCable block) {
                if (anchor == null || state.getBlock() instanceof CableBlock && !(level.getBlockState(anchor).getBlock() instanceof CableBlock)) {
                    anchor = cable;
                }
                rate = Math.min(rate, block.cableTier().rate());
                lit += state.hasProperty(CableBlock.POWERED) && state.getValue(CableBlock.POWERED) ? 1 : 0;
            }
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = cable.relative(direction);
                if (!cables.contains(neighbor)) {
                    endpoints.add(new Endpoint(neighbor, direction.getOpposite()));
                }
            }
        }
        Boolean shown = lit == 0 ? Boolean.FALSE : lit == cables.size() ? Boolean.TRUE : null;
        CableNetwork network = new CableNetwork(cables, anchor, endpoints, cables.isEmpty() ? 0 : rate, shown, level.getGameTime());
        if (shown != Boolean.FALSE) {
            network.scheduleCheck(level); // eteint des cables restes allumes (rechargement, reseau modifie)
        }
        return network;
    }

    public Set<BlockPos> cables() {
        return cables;
    }

    public int rate() {
        return rate;
    }

    /** Repartit {@code amount} FE entre les blocs branches. {@code source} (le bloc emetteur) est exclu. */
    public int distribute(Level level, @Nullable BlockPos source, int amount, boolean simulate) {
        return distribute(level, source, null, amount, simulate);
    }

    /**
     * Repartit {@code amount} FE entre les blocs branches, a parts egales ; {@code source} (le bloc emetteur) est exclu. Les machines sont servies
     * d'abord, les reserves de Piko (batteries, acces d'energie) prennent le reste, comme les stockages de Flux Networks qui passent toujours en
     * dernier. Si l'emetteur est lui-meme une reserve ({@code from}), le reseau ne la ramene pas dans elle-meme et ne donne a une autre batterie
     * que jusqu'a l'equilibre ({@link PikoEnergyStore#allowance}) : deux batteries sur un meme cable ne se renvoient pas l'energie.
     */
    public int distribute(Level level, @Nullable BlockPos source, @Nullable PikoEnergyStore from, int amount, boolean simulate) {
        if (distributing || amount <= 0) {
            return 0;
        }
        long now = level.getGameTime();
        if (now != tick) {
            tick = now;
            movedThisTick = 0;
        }
        int budget = Math.min(amount, rate - movedThisTick);
        if (budget <= 0) {
            return 0;
        }
        distributing = true;
        try {
            List<EnergyHelper.Target> machines = new ArrayList<>();
            List<EnergyHelper.Target> stores = new ArrayList<>();
            for (Endpoint endpoint : endpoints) {
                if (endpoint.pos().equals(source) || !level.isLoaded(endpoint.pos())) {
                    continue;
                }
                IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, endpoint.pos(), endpoint.side());
                if (storage == null || !storage.canReceive()) {
                    continue;
                }
                if (storage instanceof PikoEnergyStore store) {
                    long allowance = from == null ? Long.MAX_VALUE : PikoEnergyStore.allowance(from, store);
                    if (allowance > 0) {
                        stores.add(new EnergyHelper.Target(storage, allowance));
                    }
                } else {
                    machines.add(new EnergyHelper.Target(storage));
                }
            }
            int sent;
            if (simulate) {
                sent = EnergyHelper.simulateShare(machines, budget);
                sent += EnergyHelper.simulateShare(stores, budget - sent);
            } else {
                sent = EnergyHelper.shareEvenly(machines, budget);
                sent += EnergyHelper.shareEvenly(stores, budget - sent);
                movedThisTick += sent;
                if (sent > 0) {
                    markActive(level, now);
                }
            }
            return sent;
        } finally {
            distributing = false;
        }
    }

    private void markActive(Level level, long now) {
        lastTransfer = now;
        if (shownPowered != Boolean.TRUE) {
            show(level, true);
            scheduleCheck(level);
        }
    }

    /** Appele par le tick programme du cable d'ancrage : eteint le reseau apres {@link #IDLE_TICKS} sans courant. */
    public void refreshGlow(Level level) {
        if (shownPowered == Boolean.FALSE) {
            return;
        }
        if (level.getGameTime() - lastTransfer >= IDLE_TICKS) {
            show(level, false);
        } else {
            scheduleCheck(level);
        }
    }

    private void scheduleCheck(Level level) {
        if (anchor != null && level.getBlockState(anchor).getBlock() instanceof EnergyCable) {
            level.scheduleTick(anchor, level.getBlockState(anchor).getBlock(), IDLE_TICKS);
        }
    }

    private void show(Level level, boolean powered) {
        shownPowered = powered;
        for (BlockPos pos : cables) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof EnergyCable && state.hasProperty(CableBlock.POWERED) && state.getValue(CableBlock.POWERED) != powered) {
                // Pas de mise a jour des voisins : seul l'aspect change
                level.setBlock(pos, state.setValue(CableBlock.POWERED, powered), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }
}

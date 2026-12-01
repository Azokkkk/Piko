package fr.piko.energy;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class EnergyHelper {
    private EnergyHelper() {}

    /** Pousse l'energie de {@code from} vers les blocs voisins capables de la recevoir. Retourne le total envoye. */
    public static int pushToNeighbors(Level level, BlockPos pos, IEnergyStorage from, int maxPerSide, Iterable<Direction> sides) {
        int total = 0;
        for (Direction side : sides) {
            if (from.getEnergyStored() <= 0) {
                break;
            }
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(side), side.getOpposite());
            if (target == null || !target.canReceive()) {
                continue;
            }
            int offer = from.extractEnergy(maxPerSide, true);
            int accepted = target.receiveEnergy(offer, false);
            if (accepted > 0) {
                total += from.extractEnergy(accepted, false);
            }
        }
        return total;
    }

    /** Un voisin a servir, et ce qu'il peut recevoir au plus (l'equilibre entre deux batteries, voir {@link PikoEnergyStore#allowance}). */
    public record Target(IEnergyStorage storage, long limit) {
        public Target(IEnergyStorage storage) {
            this(storage, Long.MAX_VALUE);
        }
    }

    /**
     * Donne {@code amount} FE aux cibles a parts egales, comme {@code EmitUtils.sendToAcceptors} de Mekanism : ce qu'une cible refuse (pleine,
     * ou a sa limite) est repartage entre les autres. Le reste de la division va aux premieres. Donne vraiment ; renvoie le total donne.
     */
    public static int shareEvenly(List<Target> targets, int amount) {
        int count = targets.size();
        long[] limit = new long[count];
        boolean[] closed = new boolean[count];
        int open = 0;
        for (int i = 0; i < count; i++) {
            limit[i] = targets.get(i).limit();
            closed[i] = limit[i] <= 0;
            open += closed[i] ? 0 : 1;
        }
        int remaining = Math.max(0, amount);
        while (remaining > 0 && open > 0) {
            int share = remaining / open;
            int extra = remaining % open;
            boolean refused = false;
            int rank = 0;
            for (int i = 0; i < count && remaining > 0; i++) {
                if (closed[i]) {
                    continue;
                }
                int wanted = share + (rank++ < extra ? 1 : 0);
                if (wanted == 0) {
                    continue;
                }
                int offer = (int) Math.min(wanted, limit[i]);
                int accepted = targets.get(i).storage().receiveEnergy(offer, false);
                remaining -= accepted;
                limit[i] -= accepted;
                if (accepted < wanted) {
                    closed[i] = true;
                    open--;
                    refused = true;
                }
            }
            if (!refused) {
                break; // chacun a pris toute sa part : tout est donne
            }
        }
        return Math.max(0, amount) - remaining;
    }

    /** Ce que {@link #shareEvenly} donnerait, a peu pres : un seul passage simule, chaque cible pour sa part. */
    public static int simulateShare(List<Target> targets, int amount) {
        int remaining = Math.max(0, amount);
        for (int i = 0; i < targets.size() && remaining > 0; i++) {
            int share = Math.max(1, remaining / (targets.size() - i));
            int offer = (int) Math.min(share, targets.get(i).limit());
            if (offer > 0) {
                remaining -= targets.get(i).storage().receiveEnergy(offer, true);
            }
        }
        return Math.max(0, amount) - remaining;
    }

    /** Affichage compact : 950 FE, 12,5 kFE, 1,2 MFE. */
    public static String format(long fe) {
        return fr.piko.api.text.EnergyText.format(fe);
    }
}

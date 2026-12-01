package fr.piko.cable;

import fr.piko.energy.PikoEnergyStore;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Ce qu'un bloc voisin voit d'un cable : une entree qui redistribue aussitot sur le reseau. Si l'envoyeur est une reserve de Piko (une
 * batterie, un acces d'energie), le reseau le sait : il ne la ramene pas dans elle-meme, et entre batteries il ne donne que jusqu'a l'equilibre.
 */
public record CableEnergyPort(Level level, BlockPos pos, @Nullable Direction side) implements IEnergyStorage {
    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        BlockPos source = side == null ? null : pos.relative(side);
        PikoEnergyStore from = null;
        if (source != null && level.isLoaded(source)
                && level.getCapability(Capabilities.EnergyStorage.BLOCK, source, side.getOpposite()) instanceof PikoEnergyStore store) {
            from = store;
        }
        return CableNetworkManager.get(level, pos).distribute(level, source, from, toReceive, simulate);
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        return 0;
    }

    @Override
    public int getMaxEnergyStored() {
        return CableNetworkManager.get(level, pos).rate();
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return true;
    }
}

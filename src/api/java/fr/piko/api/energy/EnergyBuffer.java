package fr.piko.api.energy;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.IntTag;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Reserve d'energie FE d'un bloc Piko.
 * maxReceive / maxExtract limitent les echanges avec l'exterieur ; le bloc lui-meme
 * produit avec {@link #forceInsert} et consomme avec {@link #forceExtract}.
 */
public class EnergyBuffer implements IEnergyStorage, INBTSerializable<IntTag> {
    private int capacity;
    private int maxReceive;
    private final int maxExtract;
    private final Runnable onChanged;
    private int stored;

    public EnergyBuffer(int capacity, int maxReceive, int maxExtract, Runnable onChanged) {
        this.capacity = capacity;
        this.maxReceive = maxReceive;
        this.maxExtract = maxExtract;
        this.onChanged = onChanged;
    }

    /** Change la contenance (amelioration de capacite) ; l'energie en trop est perdue si elle diminue. */
    public void resize(int newCapacity, int newMaxReceive) {
        capacity = Math.max(0, newCapacity);
        maxReceive = Math.max(0, newMaxReceive);
        if (stored > capacity) {
            setStored(capacity);
        }
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        return insert(Math.min(maxReceive, toReceive), simulate);
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        return extract(Math.min(maxExtract, toExtract), simulate);
    }

    /** Production interne (generateurs) : ignore maxReceive. */
    public int forceInsert(int amount) {
        return insert(amount, false);
    }

    /** Consommation interne (machines) : ignore maxExtract. */
    public int forceExtract(int amount) {
        return extract(amount, false);
    }

    private int insert(int amount, boolean simulate) {
        int accepted = Math.max(0, Math.min(capacity - stored, amount));
        if (!simulate && accepted > 0) {
            setStored(stored + accepted);
        }
        return accepted;
    }

    private int extract(int amount, boolean simulate) {
        int given = Math.max(0, Math.min(stored, amount));
        if (!simulate && given > 0) {
            setStored(stored - given);
        }
        return given;
    }

    public void setStored(int value) {
        int clamped = Math.max(0, Math.min(capacity, value));
        if (clamped != stored) {
            stored = clamped;
            onChanged.run();
        }
    }

    @Override
    public int getEnergyStored() {
        return stored;
    }

    @Override
    public int getMaxEnergyStored() {
        return capacity;
    }

    public int getSpace() {
        return capacity - stored;
    }

    @Override
    public boolean canExtract() {
        return maxExtract > 0;
    }

    @Override
    public boolean canReceive() {
        return maxReceive > 0;
    }

    /** Vue limitee a un sens (ex. une batterie : entree sur les cotes, sortie a l'avant). */
    public IEnergyStorage view(boolean allowReceive, boolean allowExtract) {
        EnergyBuffer self = this;
        return new IEnergyStorage() {
            @Override
            public int receiveEnergy(int toReceive, boolean simulate) {
                return allowReceive ? self.receiveEnergy(toReceive, simulate) : 0;
            }

            @Override
            public int extractEnergy(int toExtract, boolean simulate) {
                return allowExtract ? self.extractEnergy(toExtract, simulate) : 0;
            }

            @Override
            public int getEnergyStored() {
                return self.getEnergyStored();
            }

            @Override
            public int getMaxEnergyStored() {
                return self.getMaxEnergyStored();
            }

            @Override
            public boolean canExtract() {
                return allowExtract && self.canExtract();
            }

            @Override
            public boolean canReceive() {
                return allowReceive && self.canReceive();
            }
        };
    }

    @Override
    public IntTag serializeNBT(HolderLookup.Provider provider) {
        return IntTag.valueOf(stored);
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, IntTag tag) {
        stored = Math.max(0, Math.min(capacity, tag.getAsInt()));
    }
}

package fr.piko.storage;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.energy.PikoEnergyStore;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * L'acces d'energie : ses faces rangent dans les disques d'energie du reseau ce qu'elles recoivent ; sa face de sortie ne recoit rien (pas de
 * boucle par un cable), et pousse l'energie des disques dans la machine qu'elle touche, au plus {@value #RATE} FE par tick. Avec une batterie,
 * l'acces est une reserve comme une autre ({@link PikoEnergyStore}) : ils s'equilibrent, l'un ne remplit l'autre que jusqu'a son niveau. Une machine pleine
 * n'est pas relue a chaque tick : l'acces attend {@value #IDLE_TICKS} ticks avant de reessayer.
 * <p>
 * Les disques ne demandent pas que le reseau soit en ligne : c'est d'eux que l'ordinateur central se rallume. Leur liste se relit au plus une
 * fois par tick, quel que soit le nombre de cables qui poussent.
 */
public class EnergyAccessBlockEntity extends PikoBlockEntity {
    /** FE poussees par tick au plus par la face de sortie : la sortie d'une batterie cosmique. */
    /** Le debit de la batterie cosmique (256 MFE / 500), en FE par tick. */
    public static final int RATE = 512_000;
    public static final int IDLE_TICKS = 20;

    private final IEnergyStorage input = new Face(true);
    private final IEnergyStorage output = new Face(false);
    @Nullable
    private CounterDisks disks;
    private long disksAt = Long.MIN_VALUE;
    private int idle;

    public EnergyAccessBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.ENERGY_ACCESS.get(), pos, state);
    }

    public Direction front() {
        return getBlockState().getValue(TransferBlock.FACING);
    }

    /** L'energie que voit un voisin par cette face : la sortie ne fait que donner, les autres faces ne font que recevoir. */
    public IEnergyStorage energy(@Nullable Direction side) {
        return side == front() ? output : input;
    }

    private CounterDisks disks() {
        long now = level == null ? 0 : level.getGameTime();
        if (disks == null || disksAt != now) {
            disks = level == null ? new CounterDisks(CounterDisks.Kind.ENERGY, java.util.List.of())
                    : CounterDisks.of(level, StorageNetworkManager.graph(level, worldPosition), CounterDisks.Kind.ENERGY);
            disksAt = now;
        }
        return disks;
    }

    @Override
    public void serverTick() {
        if (idle > 0) {
            idle--;
            return;
        }
        Direction front = front();
        IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(front), front.getOpposite());
        if (target == null || !target.canReceive()) {
            idle = IDLE_TICKS;
            return;
        }
        CounterDisks disks = disks();
        int offer = (int) disks.extract(RATE, true);
        if (target instanceof PikoEnergyStore store && output instanceof PikoEnergyStore self) {
            // une batterie collee a la sortie : jusqu'au niveau des disques, pas plus (PikoEnergyStore)
            offer = (int) Math.min(offer, PikoEnergyStore.allowance(self, store));
        }
        int accepted = offer <= 0 ? 0 : target.receiveEnergy(offer, false);
        if (accepted > 0) {
            disks.extract(accepted, false);
        } else {
            idle = IDLE_TICKS;
        }
    }

    /**
     * Une face de l'acces, vue des voisins : elle recoit seulement, ou donne seulement. C'est une reserve de Piko, celle de tout le reseau : un
     * cable ne ramene pas a un acces l'energie qu'un autre acces du meme reseau vient de sortir, et le reseau ne donne jamais a un acces.
     */
    private final class Face implements IEnergyStorage, PikoEnergyStore {
        private final boolean receives;

        Face(boolean receives) {
            this.receives = receives;
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            if (!receives || amount <= 0 || level == null || level.isClientSide) {
                return 0;
            }
            int accepted = (int) disks().insert(amount, simulate);
            if (accepted > 0 && !simulate) {
                idle = 0; // de l'energie qui arrive : la machine de la sortie peut en vouloir
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            if (receives || amount <= 0 || level == null || level.isClientSide) {
                return 0;
            }
            return (int) disks().extract(Math.min(amount, RATE), simulate);
        }

        @Override
        public int getEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, level == null || level.isClientSide ? 0 : disks().amount());
        }

        @Override
        public int getMaxEnergyStored() {
            return (int) Math.min(Integer.MAX_VALUE, level == null || level.isClientSide ? 0 : disks().capacity());
        }

        @Override
        public boolean canExtract() {
            return !receives;
        }

        @Override
        public Object store() {
            // le graphe est le meme objet pour tous les blocs du reseau, jusqu'a la prochaine pose ou casse
            return level == null ? EnergyAccessBlockEntity.this : StorageNetworkManager.graph(level, worldPosition);
        }

        @Override
        public long stored() {
            return level == null || level.isClientSide ? 0 : disks().amount();
        }

        @Override
        public long capacity() {
            return level == null || level.isClientSide ? 0 : disks().capacity();
        }

        @Override
        public boolean canReceive() {
            return receives;
        }
    }
}

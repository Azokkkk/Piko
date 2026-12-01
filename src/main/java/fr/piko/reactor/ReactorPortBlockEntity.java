package fr.piko.reactor;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.api.energy.EnergyBuffer;
import fr.piko.energy.EnergyHelper;
import fr.piko.registry.PikoBlockEntities;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Port d'energie : sort l'energie du controleur vers l'exterieur du cube, tout ce que les voisins acceptent a chaque tick. */
public class ReactorPortBlockEntity extends PikoBlockEntity implements ReactorLinked {
    private final ReactorLink link = new ReactorLink();
    /**
     * Ce que voient les cables : la reserve du controleur, qu'on vide sans la remplir. Sans cette capacite, aucun cable (de Piko ou d'un
     * autre mod) ne se raccorde au port. Le meme objet sert toujours et lit le controleur a chaque appel : un cable qui le garde en
     * cache suit le reacteur meme forme apres coup.
     */
    private final IEnergyStorage energy = new IEnergyStorage() {
        @Nullable
        private EnergyBuffer reserve() {
            ReactorControllerBlockEntity controller = level == null ? null : link.find(level, worldPosition);
            return controller == null ? null : controller.getEnergy();
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            EnergyBuffer reserve = reserve();
            return reserve == null ? 0 : reserve.extractEnergy(toExtract, simulate);
        }

        @Override
        public int getEnergyStored() {
            EnergyBuffer reserve = reserve();
            return reserve == null ? 0 : reserve.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            EnergyBuffer reserve = reserve();
            return reserve == null ? 0 : reserve.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };

    public ReactorPortBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.REACTOR_PORT.get(), pos, state);
    }

    public IEnergyStorage energy() {
        return energy;
    }

    @Override
    public void linkReactor(BlockPos controller) {
        link.link(controller);
    }

    @Override
    public void serverTick() {
        ReactorControllerBlockEntity controller = link.find(level, worldPosition);
        if (controller == null || controller.getEnergy().getEnergyStored() <= 0) {
            return;
        }
        List<Direction> outside = new ArrayList<>();
        for (Direction direction : Direction.values()) {
            if (!controller.contains(worldPosition.relative(direction))) {
                outside.add(direction);
            }
        }
        EnergyHelper.pushToNeighbors(level, worldPosition, controller.getEnergy(), Integer.MAX_VALUE, outside);
    }
}

package fr.pikofarm.machine;

import fr.piko.api.machine.module.ModuleHost;
import fr.piko.api.machine.module.ModuleLinks;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Une machine de PikoFarm qui prend des modules : le desintegrateur, le spectrometre et le synthetiseur. Le Serveur ADN et
 * l'ordinateur de recherche n'en prennent pas et ne sont donc pas des hotes : un module pose contre eux et contre une machine
 * se relie a la machine. A chaque nouvelle liaison, la machine ouvre sa prise sur la face que touche sa baie reliee
 * ({@link FarmModularMachineBlock#PORT}).
 */
public abstract class FarmModularBlockEntity extends FarmMachineBlockEntity implements ModuleHost {
    protected FarmModularBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int capacity, int input) {
        super(type, pos, state, slots, capacity, input);
    }

    @Override
    public void setModules(ModuleLinks.Links links) {
        super.setModules(links);
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        Set<BlockPos> linked = Set.copyOf(links.all());
        MachinePort port = MachinePort.NONE;
        for (Direction direction : Direction.values()) {
            if (linked.contains(worldPosition.relative(direction))) {
                port = MachinePort.of(direction);
                break;
            }
        }
        BlockState next = state.hasProperty(FarmModularMachineBlock.PORT) ? state.setValue(FarmModularMachineBlock.PORT, port) : state;
        if (next != state) {
            level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
        }
    }
}

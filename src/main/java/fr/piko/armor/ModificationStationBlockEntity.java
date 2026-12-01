package fr.piko.armor;

import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.machine.MachineItemHandler;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Garde la piece d'armure et le module poses sur la station. */
public class ModificationStationBlockEntity extends PikoBlockEntity {
    private final MachineItemHandler items = new MachineItemHandler(2,
            (slot, stack) -> slot == ModificationStationMenu.ARMOR_SLOT ? stack.getItem() instanceof NovaArmorItem
                    : fr.piko.api.nova.NovaModule.forItem(stack).isPresent(),
            slot -> slot == ModificationStationMenu.ARMOR_SLOT ? 1 : 64,
            slot -> setChanged());

    public ModificationStationBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.MODIFICATION_STATION.get(), pos, state);
    }

    public MachineItemHandler items() {
        return items;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
        }
    }
}

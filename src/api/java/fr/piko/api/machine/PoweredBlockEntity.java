package fr.piko.api.machine;

import fr.piko.api.energy.EnergyBuffer;
import fr.piko.api.PikoComponents;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Bloc qui stocke des FE. L'energie est conservee dans l'objet quand on casse le bloc. */
public abstract class PoweredBlockEntity extends PikoBlockEntity {
    protected final EnergyBuffer energy;

    protected PoweredBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int capacity, int maxReceive, int maxExtract) {
        super(type, pos, state);
        this.energy = new EnergyBuffer(capacity, maxReceive, maxExtract, this::setChanged);
    }

    public EnergyBuffer getEnergy() {
        return energy;
    }

    /** Allume le voyant de la facade (POWERED) quand le bloc a du courant ou travaille. Appele apres chaque tick serveur. */
    public void updatePoweredState() {
        BlockState state = getBlockState();
        if (level == null || !state.hasProperty(BlockStateProperties.POWERED)) {
            return;
        }
        boolean powered = shouldBePowered(state, energy.getEnergyStored());
        if (state.getValue(BlockStateProperties.POWERED) != powered) {
            level.setBlock(worldPosition, state.setValue(BlockStateProperties.POWERED, powered), Block.UPDATE_CLIENTS);
        }
    }

    /** Le voyant d'un etat : allume s'il y a du courant, ou si le bloc travaille ({@code LIT}, quand il a cette propriete). */
    public static boolean shouldBePowered(BlockState state, int stored) {
        return stored > 0 || state.getOptionalValue(BlockStateProperties.LIT).orElse(false);
    }

    /** Ce que les autres blocs voient sur la face {@code side}. Par defaut : la reserve entiere. */
    @Nullable
    public IEnergyStorage getEnergyCapability(@Nullable Direction side) {
        return energy;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("energy", energy.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("energy", Tag.TAG_INT)) {
            energy.deserializeNBT(registries, (IntTag) tag.get("energy"));
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (energy.getEnergyStored() > 0) {
            components.set(PikoComponents.ENERGY.get(), energy.getEnergyStored());
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Integer stored = input.get(PikoComponents.ENERGY.get());
        if (stored != null) {
            energy.setStored(stored);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("energy");
    }
}

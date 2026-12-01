package fr.piko.compat.create;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import fr.piko.api.energy.EnergyBuffer;
import fr.piko.energy.EnergyHelper;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Tourne a 128 tr/min (256 su) tant qu'il a de l'energie : 30 FE par tick.
 * Demarre quand il a une seconde de reserve, s'arrete quand il n'a plus de quoi tenir un tick
 * (evite d'allumer/eteindre le reseau Create a chaque tick).
 */
public class ElectricMotorBlockEntity extends GeneratingKineticBlockEntity {
    public static final int RPM = 128;
    public static final int ENERGY_PER_TICK = 30;
    public static final int CAPACITY = 20_000;
    private static final int START_THRESHOLD = ENERGY_PER_TICK * 20;

    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, 2_000, 0, this::setChanged);
    private boolean powered;

    public ElectricMotorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public EnergyBuffer energy() {
        return energy;
    }

    public Direction shaftSide() {
        return PikoCreateContent.shaftSide(getBlockState());
    }

    public boolean isPowered() {
        return powered;
    }

    @Override
    public float getGeneratedSpeed() {
        return powered ? RPM : 0;
    }

    @Override
    public void initialize() {
        super.initialize();
        if (!hasSource() || getGeneratedSpeed() > getTheoreticalSpeed()) {
            updateGeneratedRotation();
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        boolean shouldRun = powered ? energy.getEnergyStored() >= ENERGY_PER_TICK : energy.getEnergyStored() >= START_THRESHOLD;
        if (shouldRun) {
            energy.forceExtract(ENERGY_PER_TICK);
        }
        if (shouldRun != powered) {
            powered = shouldRun;
            updateGeneratedRotation();
            setChanged();
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("energy", energy.serializeNBT(registries));
        tag.putBoolean("powered", powered);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("energy", Tag.TAG_INT)) {
            energy.deserializeNBT(registries, (IntTag) tag.get("energy"));
        }
        powered = tag.getBoolean("powered");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.literal("    ").append(Component.translatable("gui.piko.energy",
                EnergyHelper.format(energy.getEnergyStored()), EnergyHelper.format(energy.getMaxEnergyStored()))).withStyle(ChatFormatting.AQUA));
        return true;
    }
}

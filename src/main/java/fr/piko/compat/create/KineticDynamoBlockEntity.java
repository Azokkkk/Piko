package fr.piko.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import fr.piko.api.energy.EnergyBuffer;
import fr.piko.energy.EnergyHelper;
import java.util.Arrays;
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
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Convertit la rotation Create en FE : |tr/min| x 0,5 FE par tick (256 tr/min = 128 FE/t). */
public class KineticDynamoBlockEntity extends KineticBlockEntity {
    public static final int CAPACITY = 50_000;
    public static final int MAX_OUTPUT = 4_000;
    public static final double FE_PER_RPM = 0.5;

    private final EnergyBuffer energy = new EnergyBuffer(CAPACITY, 0, MAX_OUTPUT, this::setChanged);
    private int generation;

    public KineticDynamoBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static int generationFor(float speed) {
        return (int) Math.floor(Math.abs(speed) * FE_PER_RPM);
    }

    public EnergyBuffer energy() {
        return energy;
    }

    public IEnergyStorage output() {
        return energy;
    }

    public Direction shaftSide() {
        return PikoCreateContent.shaftSide(getBlockState());
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) {
            return;
        }
        generation = isOverStressed() ? 0 : generationFor(getSpeed());
        if (generation > 0) {
            energy.forceInsert(generation);
        }
        Direction shaft = shaftSide();
        List<Direction> outputs = Arrays.stream(Direction.values()).filter(side -> side != shaft).toList();
        EnergyHelper.pushToNeighbors(level, worldPosition, energy, MAX_OUTPUT, outputs);
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.put("energy", energy.serializeNBT(registries));
        tag.putInt("generation", generation);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (tag.contains("energy", Tag.TAG_INT)) {
            energy.deserializeNBT(registries, (IntTag) tag.get("energy"));
        }
        generation = tag.getInt("generation");
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.literal("    ").append(Component.translatable("gui.piko.generation", generationFor(getSpeed())))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.literal("    ").append(Component.translatable("gui.piko.energy",
                EnergyHelper.format(energy.getEnergyStored()), EnergyHelper.format(energy.getMaxEnergyStored()))).withStyle(ChatFormatting.GRAY));
        return true;
    }
}

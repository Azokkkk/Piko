package fr.piko.pipe;

import fr.piko.api.pipe.PipeTier;
import fr.piko.api.machine.PikoBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Base d'un tuyau : le mode de chacun des 6 cotes, sauvegarde ; la synchro client sert au rendu des sous-classes. */
public abstract class PipeBlockEntity extends PikoBlockEntity {
    private final SideMode[] modes = new SideMode[6];

    protected PipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        java.util.Arrays.fill(modes, SideMode.NORMAL);
    }

    public PipeTier tier() {
        return ((PipeBlock) getBlockState().getBlock()).tier();
    }

    public SideMode mode(Direction side) {
        return modes[side.get3DDataValue()];
    }

    public void setMode(Direction side, SideMode mode) {
        modes[side.get3DDataValue()] = mode;
        setChanged();
    }

    /** Previent les clients (objets en transit, niveau de liquide). */
    protected void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        byte[] saved = new byte[6];
        for (int i = 0; i < 6; i++) {
            saved[i] = (byte) modes[i].ordinal();
        }
        tag.putByteArray("modes", saved);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        byte[] saved = tag.getByteArray("modes");
        for (int i = 0; i < 6 && i < saved.length; i++) {
            modes[i] = SideMode.values()[Math.floorMod(saved[i], SideMode.values().length)];
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

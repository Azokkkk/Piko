package fr.pikofarm.machine.module;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.neoforged.neoforge.client.model.data.ModelData;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import fr.pikofarm.registry.FarmBlockEntities;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Les quatre cases de la baie a modules. Une case prend un module, et la baie pas plus de modules d'un type que son plafond. A chaque
 * changement, les cases partent au client (ses donnees de modele montrent les cartouches, R28) et la machine reliee recompte ses
 * modules.
 */
public class ModuleBayBlockEntity extends BlockEntity implements MenuProvider {
    private final ItemStackHandler items = new ItemStackHandler(ModuleBayBlock.SLOT_COUNT) {
        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            ModuleKind kind = ModuleKind.of(stack);
            return kind != ModuleKind.NONE && countElsewhere(slot, kind) < kind.cap();
        }

        @Override
        protected void onContentsChanged(int slot) {
            changed();
        }
    };

    public ModuleBayBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.MODULE_BAY.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    private int countElsewhere(int slot, ModuleKind kind) {
        int count = 0;
        for (int i = 0; i < items.getSlots(); i++) {
            if (i != slot && ModuleKind.of(items.getStackInSlot(i)) == kind) {
                count++;
            }
        }
        return count;
    }

    /** Le nombre de modules de ce type dans la baie (le client le connait aussi : les cases lui sont envoyees). */
    public int count(ModuleKind kind) {
        int count = 0;
        for (int i = 0; i < items.getSlots(); i++) {
            if (ModuleKind.of(items.getStackInSlot(i)) == kind) {
                count++;
            }
        }
        return count;
    }

    /** Le premier module de ce type dans la baie (une copie), ou vide. */
    public Optional<ItemStack> first(ModuleKind kind) {
        for (int i = 0; i < items.getSlots(); i++) {
            if (ModuleKind.of(items.getStackInSlot(i)) == kind) {
                return Optional.of(items.getStackInSlot(i).copy());
            }
        }
        return Optional.empty();
    }

    /** Le module de chaque case, dans l'ordre ({@link ModuleKind#NONE} pour une case vide) ; une copie. */
    public ModuleKind[] kinds() {
        ModuleKind[] kinds = new ModuleKind[ModuleBayBlock.SLOT_COUNT];
        for (int i = 0; i < kinds.length; i++) {
            kinds[i] = i < items.getSlots() ? ModuleKind.of(items.getStackInSlot(i)) : ModuleKind.NONE;
        }
        return kinds;
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(ModuleBayData.KINDS, kinds()).build();
    }

    private void changed() {
        setChanged();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            requestModelDataUpdate();
            return;
        }
        // les cases partent au client, qui refait le maillage du troncon avec les cartouches
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        host().ifPresent(FarmMachineBlockEntity::modulesChanged);
    }

    /** La machine voisine qui a relie cette baie, s'il y en a une ; connue du client aussi. */
    public Optional<FarmMachineBlockEntity> host() {
        if (level == null) {
            return Optional.empty();
        }
        for (Direction direction : Direction.values()) {
            if (level.getBlockEntity(worldPosition.relative(direction)) instanceof FarmMachineBlockEntity machine
                    && machine.linkedModules().contains(worldPosition)) {
                return Optional.of(machine);
            }
        }
        return Optional.empty();
    }

    /** Les modules tombent quand la baie est cassee (des copies : la baie s'en va). */
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i).copy());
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
        if (tag.contains("items", Tag.TAG_COMPOUND)) {
            items.deserializeNBT(registries, tag.getCompound("items"));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.put("items", items.serializeNBT(registries));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Cote client : de nouvelles cases, un nouveau maillage (les cartouches suivent). */
    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        refreshClientModel();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        refreshClientModel();
    }

    private void refreshClientModel() {
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL_IMMEDIATE);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ModuleBayMenu(id, inventory, this);
    }
}

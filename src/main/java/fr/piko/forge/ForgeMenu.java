package fr.piko.forge;

import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoMenus;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** Interface de la forge : 9 emplacements a fondre, temperature, contenance (les couches viennent de l'entite synchronisee). */
public class ForgeMenu extends AbstractContainerMenu {
    public static final int TEMPERATURE = 0;
    public static final int TARGET = 1;
    public static final int CAPACITY = 2;
    public static final int HEIGHT = 3;
    public static final int PROGRESS = 4;
    private static final int DATA = PROGRESS + ForgeControllerBlockEntity.SLOTS;

    private final BlockPos pos;
    private final ContainerLevelAccess access;
    private final ContainerData data;

    public static ForgeMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        return new ForgeMenu(id, inventory, buffer.readBlockPos());
    }

    public ForgeMenu(int id, Inventory inventory, BlockPos pos) {
        super(PikoMenus.FORGE.get(), id);
        this.pos = pos;
        this.access = ContainerLevelAccess.create(inventory.player.level(), pos);
        ForgeControllerBlockEntity forge = inventory.player.level().getBlockEntity(pos) instanceof ForgeControllerBlockEntity entity ? entity : null;
        IItemHandler items = forge != null ? forge.items() : new ItemStackHandler(ForgeControllerBlockEntity.SLOTS);
        this.data = forge == null || inventory.player.level().isClientSide ? new SimpleContainerData(DATA) : new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case TEMPERATURE -> forge.temperature();
                    case TARGET -> forge.targetTemperature();
                    case CAPACITY -> forge.capacity();
                    case HEIGHT -> forge.height();
                    default -> forge.progress(index - PROGRESS);
                };
            }

            @Override
            public void set(int index, int value) {}

            @Override
            public int getCount() {
                return DATA;
            }
        };
        for (int i = 0; i < ForgeControllerBlockEntity.SLOTS; i++) {
            addSlot(new SlotItemHandler(items, i, 62 + (i % 3) * 18, 18 + (i / 3) * 18));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 102 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 160));
        }
        addDataSlots(data);
    }

    public BlockPos pos() {
        return pos;
    }

    public int value(int index) {
        return data.get(index);
    }

    @Nullable
    public ForgeControllerBlockEntity forge(Player player) {
        return player.level().getBlockEntity(pos) instanceof ForgeControllerBlockEntity forge ? forge : null;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int forgeSlots = ForgeControllerBlockEntity.SLOTS;
        boolean moved = index < forgeSlots
                ? moveItemStackTo(stack, forgeSlots, slots.size(), true)
                : moveItemStackTo(stack, 0, forgeSlots, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        slot.setChanged();
        return original;
    }

    /**
     * Bouton n : purger la couche n (Maj + clic dans l'ecran). Le paquet de bouton de Minecraft suffit : pas de paquet Piko de plus,
     * donc pas de version du reseau a monter. Le serveur ne l'appelle que pour un menu ouvert et encore valide.
     */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        ForgeControllerBlockEntity forge = forge(player);
        return forge != null && forge.purge(id);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, PikoBlocks.FORGE_CONTROLLER.get());
    }
}

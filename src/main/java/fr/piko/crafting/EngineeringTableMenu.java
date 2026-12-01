package fr.piko.crafting;

import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoMenus;
import fr.piko.registry.PikoRecipeTypes;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Etabli d'ingenieur : grille 3x3 rangee dans l'entite, resultat d'une recette d'ingenieur sinon d'une recette
 * d'etabli. Le resultat a son propre emplacement pour consommer la bonne recette (pas de duplication).
 */
public class EngineeringTableMenu extends AbstractContainerMenu {
    public static final int RESULT = 0;
    public static final int GRID_START = 1;
    public static final int INVENTORY_START = 10;
    private static final int INVENTORY_END = 46;

    private final ContainerLevelAccess access;
    private final Player player;
    private final Grid grid;
    private final ResultContainer result = new ResultContainer();
    @Nullable
    private Recipe<CraftingInput> current;

    public static EngineeringTableMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        return new EngineeringTableMenu(id, inventory, buffer.readBlockPos());
    }

    public EngineeringTableMenu(int id, Inventory inventory, BlockPos pos) {
        super(PikoMenus.ENGINEERING_TABLE.get(), id);
        this.player = inventory.player;
        this.access = ContainerLevelAccess.create(player.level(), pos);
        NonNullList<ItemStack> items = player.level().getBlockEntity(pos) instanceof EngineeringTableBlockEntity table
                ? table.grid() : NonNullList.withSize(9, ItemStack.EMPTY);
        this.grid = new Grid(items, () -> {
            if (player.level().getBlockEntity(pos) instanceof EngineeringTableBlockEntity table) {
                table.setChanged();
            }
            slotsChanged(null);
        });
        addSlot(new ResultSlot(result, 124, 35));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                addSlot(new Slot(grid, col + row * 3, 30 + col * 18, 17 + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
        slotsChanged(null);
    }

    /** Recette d'ingenieur en priorite, sinon recette d'etabli normale. */
    @Override
    public void slotsChanged(@Nullable Container container) {
        Level level = player.level();
        CraftingInput input = grid.asCraftInput();
        Optional<? extends RecipeHolder<? extends Recipe<CraftingInput>>> found = level.getRecipeManager()
                .getRecipeFor(PikoRecipeTypes.ENGINEERING.get(), input, level);
        if (found.isEmpty()) {
            found = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
        }
        current = found.map(holder -> (Recipe<CraftingInput>) holder.value()).orElse(null);
        result.setItem(0, current == null ? ItemStack.EMPTY : current.assemble(input, level.registryAccess()));
    }

    /** Fabrique une fois : un objet de chaque case, plus les restes de la recette (seau vide...). */
    private void craft() {
        if (current == null) {
            return;
        }
        CraftingInput.Positioned positioned = grid.asPositionedCraftInput();
        CraftingInput input = positioned.input();
        List<ItemStack> remaining = current.getRemainingItems(input);
        for (int y = 0; y < input.height(); y++) {
            for (int x = 0; x < input.width(); x++) {
                int slot = x + positioned.left() + (y + positioned.top()) * 3;
                grid.removeItem(slot, 1);
                ItemStack rest = remaining.get(x + y * input.width());
                if (rest.isEmpty()) {
                    continue;
                }
                if (grid.getItem(slot).isEmpty()) {
                    grid.setItem(slot, rest);
                } else if (!player.getInventory().add(rest)) {
                    player.drop(rest, false);
                }
            }
        }
        slotsChanged(null);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (index == RESULT) {
            // Maj + clic : fabrique tant que la recette tient (le surplus tombe au sol plutot que d'etre perdu)
            for (int i = 0; i < 64 && slot.hasItem(); i++) {
                ItemStack made = slot.getItem().copy();
                made.onCraftedBy(player.level(), player, made.getCount());
                craft();
                if (!player.getInventory().add(made)) {
                    player.drop(made, false);
                    break;
                }
            }
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < INVENTORY_START
                ? moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)
                : moveItemStackTo(stack, GRID_START, INVENTORY_START, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, PikoBlocks.ENGINEERING_TABLE.get());
    }

    /** Case du resultat : on ne peut que prendre ; prendre consomme la grille. */
    private class ResultSlot extends Slot {
        ResultSlot(Container container, int x, int y) {
            super(container, 0, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public void onTake(Player taker, ItemStack stack) {
            stack.onCraftedBy(taker.level(), taker, stack.getCount());
            craft();
        }
    }

    /** La grille 3x3, adossee a la liste de l'entite. */
    private static final class Grid implements CraftingContainer {
        private final NonNullList<ItemStack> items;
        private final Runnable changed;

        Grid(NonNullList<ItemStack> items, Runnable changed) {
            this.items = items;
            this.changed = changed;
        }

        @Override
        public int getWidth() {
            return 3;
        }

        @Override
        public int getHeight() {
            return 3;
        }

        @Override
        public List<ItemStack> getItems() {
            return List.copyOf(items);
        }

        @Override
        public int getContainerSize() {
            return 9;
        }

        @Override
        public boolean isEmpty() {
            return items.stream().allMatch(ItemStack::isEmpty);
        }

        @Override
        public ItemStack getItem(int slot) {
            return items.get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack taken = items.get(slot).split(amount);
            setChanged();
            return taken;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            ItemStack taken = items.get(slot);
            items.set(slot, ItemStack.EMPTY);
            return taken;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            items.set(slot, stack);
            setChanged();
        }

        @Override
        public void setChanged() {
            changed.run();
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            items.replaceAll(stack -> ItemStack.EMPTY);
        }

        @Override
        public void fillStackedContents(StackedContents contents) {
            items.forEach(contents::accountSimpleStack);
        }
    }
}

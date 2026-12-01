package fr.piko.test;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Le bac d'essai du bloc {@code piko_test:test_bin} : une seule case qui garde des milliers d'objets et n'en rend qu'une pile par prise, comme
 * un tiroir. « Menteur », il promet une pile a la simulation et ne rend rien pour de vrai : un importeur ne doit pas tourner sans fin dessus.
 * Un bac par position absolue (les GameTests tournent cote a cote).
 */
public final class TestBin implements IItemHandler {
    private static final Map<BlockPos, TestBin> BINS = new ConcurrentHashMap<>();

    private Item item = Items.AIR;
    private int count;
    private boolean lying;
    private int pulls;

    private TestBin() {}

    /** Le bac pose en {@code pos} (position absolue). */
    public static TestBin at(BlockPos pos) {
        return BINS.computeIfAbsent(pos.immutable(), p -> new TestBin());
    }

    /** Remplit le bac de {@code count} {@code item} ; {@code lying} : il promet sans jamais rendre. Remet le compte des prises a zero. */
    public void fill(Item item, int count, boolean lying) {
        this.item = item;
        this.count = count;
        this.lying = lying;
        this.pulls = 0;
    }

    /** Ce que le bac garde. */
    public int count() {
        return count;
    }

    /** Combien de prises (simulees ou non) on lui a demande. */
    public int pulls() {
        return pulls;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return count <= 0 ? ItemStack.EMPTY : new ItemStack(item, Math.min(count, item.getDefaultMaxStackSize()));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || count > 0 && !stack.is(item)) {
            return stack;
        }
        if (!simulate) {
            item = stack.getItem();
            count += stack.getCount();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        pulls++;
        int given = Math.min(amount, Math.min(count, item.getDefaultMaxStackSize()));
        if (given <= 0 || lying && !simulate) {
            return ItemStack.EMPTY;
        }
        if (!simulate && !lying) {
            count -= given;
        }
        return new ItemStack(item, given);
    }

    @Override
    public int getSlotLimit(int slot) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return count <= 0 || stack.is(item);
    }
}

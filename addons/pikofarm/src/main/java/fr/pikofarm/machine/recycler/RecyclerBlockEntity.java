package fr.pikofarm.machine.recycler;

import fr.piko.api.menu.GuiValueType;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.machine.FarmRecipeBlockEntity;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.registry.FarmRecipes;
import fr.pikofarm.registry.FarmTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Le recycleur : 40 FE/t, recettes {@code pikofarm:recycling} (2 dechets de matiere : 1 matiere brute en 100 ticks ; 1 matiere
 * instable : 1 dechet de matiere en 300 ticks). Le dechet d'ADN n'est pas une recette : relie, 1 dechet d'ADN donne 25 donnees de
 * recherche au reseau en 100 ticks ; seul, le recycleur le refuse (« Reseau necessaire ») et l'automatisation ne l'y verse pas. Des
 * donnees que le reseau ne prend pas attendent (au plus {@link #MAX_PENDING}) : au-dela, le recycleur s'arrete, rien ne se perd.
 */
public class RecyclerBlockEntity extends FarmRecipeBlockEntity {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    public static final int CAPACITY = 15_000;
    public static final int ENERGY = 40;
    public static final int DNA_TICKS = 100;
    public static final int DNA_DATA = 25;
    public static final long MAX_PENDING = 4L * DNA_DATA;

    public static final int STATE_IDLE = 0;
    public static final int STATE_WORKING = 1;
    public static final int STATE_NETWORK = 2;
    public static final int STATE_DATA_FULL = 3;
    private static final int REFRESH_TICKS = 20;

    private long pending;
    private boolean networked;
    private int clock;
    private int state;

    public RecyclerBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.RECYCLER.get(), pos, state, new int[] {INPUT}, OUTPUT, CAPACITY, ENERGY, FarmRecipes.RECYCLING,
                FarmRecipes.RECYCLING_TICKS);
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return slot == INPUT && stack.is(FarmTags.Items.RECYCLABLE);
    }

    @Override
    protected boolean acceptsFromAutomation(int slot, ItemStack stack) {
        return networked || !stack.is(FarmItems.DNA_WASTE.get());
    }

    public int state() {
        return state;
    }

    @Override
    protected void work() {
        if (clock++ % REFRESH_TICKS == 0) {
            networked = FarmNetwork.find(level, worldPosition).isPresent();
        }
        if (pending > 0) {
            pending = FarmNetwork.flushData(level, worldPosition, pending);
        }
        ItemStack input = items.getStackInSlot(INPUT);
        if (!input.is(FarmItems.DNA_WASTE.get())) {
            super.work();
            state = running() ? STATE_WORKING : STATE_IDLE;
            return;
        }
        networked = FarmNetwork.find(level, worldPosition).isPresent();
        boolean room = pending + DNA_DATA <= MAX_PENDING;
        state = !networked ? STATE_NETWORK : room ? STATE_WORKING : STATE_DATA_FULL;
        if (cycle(networked && room, DNA_TICKS, ENERGY)) {
            items.setStackInSlot(INPUT, input.copyWithCount(input.getCount() - 1));
            pending = FarmNetwork.flushData(level, worldPosition, pending + DNA_DATA);
            FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.FIRST_RECYCLING, null);
            cycleCompleted();
            setChanged();
        }
    }

    @Override
    protected void complete(fr.piko.api.machine.MachineRecipe done) {
        super.complete(done);
        FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.FIRST_RECYCLING, null);
    }

    @Override
    public int guiValue(Holder<GuiValueType> value) {
        if (value.is(FarmGuiValues.RECYCLING_STATE.getKey())) {
            return state;
        }
        return super.guiValue(value);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("pending", pending);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pending = Math.clamp(tag.getLong("pending"), 0, MAX_PENDING);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new RecyclerMenu(id, inventory, this);
    }
}

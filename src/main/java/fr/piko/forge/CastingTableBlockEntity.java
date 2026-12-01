package fr.piko.forge;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.machine.AutomationItemHandler;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Table de moulage : un metal verse (drain, tuyau) + un moule -> un lingot (144 mB) ou un bloc (1 296 mB),
 * apres 3 secondes de refroidissement. Seul moyen d'obtenir les lingots d'alliage.
 */
public class CastingTableBlockEntity extends PikoBlockEntity implements MachineGuiHost {
    public static final int MOLD = 0;
    public static final int OUTPUT = 1;
    public static final int COOLING = 60;
    private static final MachineLayout LAYOUT = new MachineLayout(
            List.of(SlotSpec.input(MOLD, 44, 35), SlotSpec.output(OUTPUT, 116, 35)), MachineLayout.Progress.ARROW, 90, 35, true, false);

    private final MachineItemHandler items = new MachineItemHandler(2,
            (slot, stack) -> slot == MOLD && (stack.is(PikoItems.INGOT_MOLD.get()) || stack.is(PikoItems.BLOCK_MOLD.get())),
            slot -> slot == MOLD ? 1 : 64, slot -> changed());
    private final IItemHandler automation = new AutomationItemHandler(items, slot -> slot == MOLD, slot -> slot == OUTPUT);
    private final FluidTank tank = new FluidTank(fr.piko.api.forge.CastingRecipe.MAX_COST, stack -> castFor(stack.getFluid()) != null) {
        /** Comme dans Tinkers : la table ne prend que ce que le moule coule, et rien sans moule. */
        @Override
        public int fill(FluidStack resource, FluidAction action) {
            Cast cast = resource.isEmpty() ? null : castFor(resource.getFluid());
            int room = cast == null ? 0 : cast.cost() - getFluidAmount();
            if (room <= 0 || resource.isEmpty() || !isFluidValid(resource)) {
                return 0;
            }
            return super.fill(resource.copyWithAmount(Math.min(resource.getAmount(), room)), action);
        }

        @Override
        protected void onContentsChanged() {
            changed();
        }
    };
    private int progress;

    public CastingTableBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.CASTING_TABLE.get(), pos, state);
    }

    public FluidTank tank() {
        return tank;
    }

    public IItemHandler automationItems() {
        return automation;
    }

    public ItemStack output() {
        return items.getStackInSlot(OUTPUT);
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Un moulage possible : ce qu'il coule, et ce qu'il coute en mB. */
    private record Cast(ItemStack result, int cost) {}

    /**
     * Ce que le moule pose coule avec ce liquide : la recette piko:casting du moule et du liquide (la premiere par identifiant), sinon le
     * lingot (144 mB) ou le bloc (1 296 mB) des caracteristiques du liquide (carte piko:fluid_traits) ; null si rien.
     */
    @Nullable
    private Cast castFor(net.minecraft.world.level.material.Fluid fluid) {
        ItemStack mold = items.getStackInSlot(MOLD);
        if (mold.isEmpty() || fluid == net.minecraft.world.level.material.Fluids.EMPTY) {
            return null;
        }
        if (level != null) {
            var recipe = level.getRecipeManager().getAllRecipesFor(fr.piko.api.forge.ForgeRecipeTypes.CASTING.get()).stream()
                    .filter(holder -> holder.value().matches(mold, fluid)).min(ForgeRecipes.BY_ID);
            if (recipe.isPresent()) {
                return new Cast(recipe.get().value().result(), recipe.get().value().fluid().getAmount());
            }
        }
        fr.piko.api.fluid.FluidTraits traits = PikoFluids.traits(fluid);
        if (traits == null) {
            return null;
        }
        boolean block = mold.is(PikoItems.BLOCK_MOLD.get());
        java.util.Optional<Item> item = mold.is(PikoItems.INGOT_MOLD.get()) ? traits.ingot() : block ? traits.block() : java.util.Optional.empty();
        return item.map(result -> new Cast(new ItemStack(result), block ? ForgeRecipes.BLOCK : ForgeRecipes.INGOT)).orElse(null);
    }

    @Override
    public void serverTick() {
        Cast cast = castFor(tank.getFluid().getFluid());
        boolean working = cast != null && tank.getFluidAmount() >= cast.cost() && items.fitsInOutput(OUTPUT, cast.result());
        if (!working) {
            progress = 0;
        } else if (++progress >= COOLING) {
            progress = 0;
            tank.drain(cast.cost(), IFluidHandler.FluidAction.EXECUTE);
            items.addToOutput(OUTPUT, cast.result().copy());
        }
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != working) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, working), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return items;
    }

    @Override
    public MachineLayout guiLayout() {
        return LAYOUT;
    }

    @Override
    public int guiValue(GuiValue value) {
        return switch (value) {
            case PROGRESS -> progress;
            case MAX_PROGRESS -> COOLING;
            case FLUID -> tank.getFluidAmount();
            case MAX_FLUID -> tank.getCapacity();
            case FLUID_KIND -> GuiValue.kindOf(tank.getFluid());
            default -> 0;
        };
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
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        tank.readFromNBT(registries, tag.getCompound("tank"));
        progress = tag.getInt("progress");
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

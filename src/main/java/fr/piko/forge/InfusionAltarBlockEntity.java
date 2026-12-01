package fr.piko.forge;

import fr.piko.api.infusion.InfusionType;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.fluid.PikoFluid;
import fr.piko.machine.AutomationItemHandler;
import fr.piko.machine.MachineItemHandler;
import fr.piko.api.machine.UpgradeMath;
import fr.piko.machine.UpgradeSlots;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoFluids;
import fr.piko.tool.Infusions;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import fr.piko.tool.UpgradableGear;
import fr.piko.tool.relic.Relic;
import fr.piko.tool.relic.RelicItem;
import fr.piko.tool.relic.Relics;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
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
 * Autel d'impregnation. Un outil Piko ou une piece d'armure stellaire pose ici :
 * - monte d'un niveau avec 432 mB du metal du niveau suivant, ou a defaut 3 de ses lingots dans la case de catalyseur ;
 * - ou recoit une impregnation (liquide du reservoir ou catalyseur) qui convient a la piece, s'il lui reste un emplacement
 *   et ne l'a pas deja.
 * 10 secondes, 50 FE/t. Sans operation possible, rien n'est consomme. Cartes de vitesse et d'efficacite (cases ajoutees apres
 * l'outil et le catalyseur), avec les effets des machines de traitement : une piece a la fois, plus vite.
 */
public class InfusionAltarBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int TOOL = 0;
    public static final int CATALYST = 1;
    public static final int SPEED_SLOT = 2, EFFICIENCY_SLOT = 3;
    public static final int UPGRADE_COST = 432;
    /** Lingots du palier suivant, dans la case de catalyseur, qui valent les 432 mB fondus. */
    public static final int UPGRADE_INGOTS = 3;
    public static final int TICKS = 200;
    public static final int ENERGY_PER_TICK = 50;
    private static final MachineLayout LAYOUT = new MachineLayout(
            List.of(SlotSpec.input(CATALYST, 44, 35), SlotSpec.input(TOOL, 116, 35), UpgradeSlots.spec(SPEED_SLOT, fr.piko.machine.PikoUpgradeTypes.SPEED),
                    UpgradeSlots.spec(EFFICIENCY_SLOT, fr.piko.machine.PikoUpgradeTypes.EFFICIENCY)), MachineLayout.Progress.ARROW, 90, 35, true);

    private final MachineItemHandler items;
    private final IItemHandler automation;
    private final FluidTank tank = new FluidTank(2_000, InfusionAltarBlockEntity::usefulFluid) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private int progress;
    /** Une relique vient d'etre echangee : tant que ni l'epee ni la case ne changent d'ailleurs, l'autel ne rechange pas (pas de va-et-vient). */
    private boolean relicSwapped;
    /** Vrai pendant {@link #apply} : ses propres changements de cases ne remettent pas {@link #relicSwapped} a faux. */
    private boolean applying;

    /**
     * Ce que l'autel va faire : monter de niveau, une impregnation, ou poser une relique ; {@code fromCatalyst} : avec la case de catalyseur
     * (lingots, catalyseur ou relique).
     */
    private record Operation(@Nullable ToolTier upgrade, @Nullable Holder<InfusionType> infusion, boolean fromCatalyst, @Nullable Relic relic) {
        Operation(@Nullable ToolTier upgrade, @Nullable Holder<InfusionType> infusion, boolean fromCatalyst) {
            this(upgrade, infusion, fromCatalyst, null);
        }
    }

    public InfusionAltarBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.INFUSION_ALTAR.get(), pos, state, 20_000, 1_000, 0);
        this.items = new MachineItemHandler(4, InfusionAltarBlockEntity::isItemValid, InfusionAltarBlockEntity::slotLimit, slot -> {
            if (!applying && (slot == TOOL || slot == CATALYST)) {
                relicSwapped = false;
            }
            setChanged();
        });
        // les cartes ne sont ni une entree ni une sortie pour les tuyaux
        this.automation = new AutomationItemHandler(items, slot -> slot == TOOL || slot == CATALYST, slot -> slot == TOOL && current() == null) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return pipeMayInsert(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return pipeMayInsert(slot, stack) && super.isItemValid(slot, stack);
            }
        };
    }

    private static boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case TOOL -> stack.getItem() instanceof UpgradableGear;
            case CATALYST -> InfusionType.forCatalyst(stack).isPresent() || ToolTier.forIngot(stack) != null || stack.getItem() instanceof RelicItem;
            case SPEED_SLOT -> UpgradeSlots.accepts(fr.piko.machine.PikoUpgradeTypes.SPEED, stack);
            case EFFICIENCY_SLOT -> UpgradeSlots.accepts(fr.piko.machine.PikoUpgradeTypes.EFFICIENCY, stack);
            default -> false;
        };
    }

    private static int slotLimit(int slot) {
        return switch (slot) {
            case TOOL -> 1;
            case SPEED_SLOT -> UpgradeSlots.limit(fr.piko.machine.PikoUpgradeTypes.SPEED);
            case EFFICIENCY_SLOT -> UpgradeSlots.limit(fr.piko.machine.PikoUpgradeTypes.EFFICIENCY);
            default -> 64;
        };
    }

    /** La duree d'une operation, raccourcie par les cartes de vitesse ({@link #TICKS} sans carte). */
    public int ticks() {
        return UpgradeMath.ticks(TICKS, items.getStackInSlot(SPEED_SLOT).getCount());
    }

    /** L'energie par tick : plus avec la vitesse, moins avec l'efficacite. */
    public int energyPerTick() {
        return UpgradeMath.energyPerTick(ENERGY_PER_TICK, items.getStackInSlot(SPEED_SLOT).getCount(),
                items.getStackInSlot(EFFICIENCY_SLOT).getCount());
    }

    /**
     * Par automatisme, un lingot n'entre dans la case de catalyseur que s'il fait monter la piece posee : aucun automatisme ne peut
     * ressortir cette case, un coffre melange la bloquerait. A la main, tout lingot de palier entre.
     */
    private boolean pipeMayInsert(int slot, ItemStack stack) {
        if (slot == CATALYST && stack.getItem() instanceof RelicItem relic) {
            // une relique n'entre par tuyau que si elle change celle de l'epee : sinon rien ne la ressortirait
            ItemStack sword = items.getStackInSlot(TOOL);
            return Relics.accepts(sword) && Relics.of(sword).orElse(null) != relic.relic();
        }
        if (slot != CATALYST || ToolTier.forIngot(stack) == null || InfusionType.forCatalyst(stack).isPresent()) {
            return true;
        }
        ItemStack gear = items.getStackInSlot(TOOL);
        ToolTier known = gear.getItem() instanceof UpgradableGear ? ToolStats.knownTier(gear) : null;
        ToolTier next = known != null ? known.next() : null;
        return next != null && stack.is(next.repairItem());
    }

    private static boolean usefulFluid(FluidStack stack) {
        if (InfusionType.forFluid(stack).isPresent()) {
            return true;
        }
        PikoFluid fluid = PikoFluids.of(stack);
        for (ToolTier tier : ToolTier.values()) {
            if (fluid != null && tier.metal() == fluid) {
                return true;
            }
        }
        return false;
    }

    public FluidTank tank() {
        return tank;
    }

    public IItemHandler automationItems() {
        return automation;
    }

    @Nullable
    private Operation current() {
        ItemStack gear = items.getStackInSlot(TOOL);
        if (!(gear.getItem() instanceof UpgradableGear)) {
            return null;
        }
        // un palier inconnu (garde tel quel) ne monte pas et ne prend pas d'impregnation : les deux reecrivent le palier
        if (ToolStats.knownTier(gear) == null) {
            return null;
        }
        ToolTier tier = ToolStats.tier(gear);
        ToolTier next = tier.next();
        ItemStack catalyst = items.getStackInSlot(CATALYST);
        if (catalyst.getItem() instanceof RelicItem relicItem && Relics.accepts(gear) && !relicSwapped
                && Relics.of(gear).orElse(null) != relicItem.relic()) {
            return new Operation(null, null, true, relicItem.relic());
        }
        if (next != null) {
            // le metal fondu passe avant les lingots : avec les deux, une seule montee et les lingots restent
            if (PikoFluids.of(tank.getFluid()) == next.metal() && tank.getFluidAmount() >= UPGRADE_COST) {
                return new Operation(next, null, false);
            }
            if (catalyst.is(next.repairItem()) && catalyst.getCount() >= UPGRADE_INGOTS) {
                return new Operation(next, null, true);
            }
        }
        Infusions infusions = PikoToolItem.infusions(gear);
        if (infusions.size() >= tier.infusionSlots()) {
            return null;
        }
        Holder<InfusionType> byFluid = InfusionType.forFluid(tank.getFluid()).orElse(null);
        if (byFluid != null && byFluid.value().fits(gear) && !infusions.has(key(byFluid)) && tank.getFluidAmount() >= byFluid.value().amount()) {
            return new Operation(null, byFluid, false);
        }
        Holder<InfusionType> byCatalyst = InfusionType.forCatalyst(catalyst).orElse(null);
        if (byCatalyst != null && byCatalyst.value().fits(gear) && !infusions.has(key(byCatalyst))) {
            return new Operation(null, byCatalyst, true);
        }
        return null;
    }

    private static ResourceLocation key(Holder<InfusionType> infusion) {
        return infusion.unwrapKey().orElseThrow().location();
    }

    @Override
    public void serverTick() {
        Operation operation = current();
        int perTick = energyPerTick();
        boolean working = operation != null && energy.getEnergyStored() >= perTick;
        if (operation == null) {
            progress = 0;
        } else if (working) {
            energy.forceExtract(perTick);
            if (++progress >= ticks()) {
                progress = 0;
                apply(operation);
            }
        }
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != working) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, working), Block.UPDATE_CLIENTS);
        }
    }

    private void apply(Operation operation) {
        ItemStack tool = items.getStackInSlot(TOOL).copy();
        UpgradableGear gear = (UpgradableGear) tool.getItem();
        applying = true;
        if (operation.relic() != null) {
            ItemStack previous = Relics.set(tool, operation.relic());
            items.getStackInSlot(CATALYST).shrink(1);
            if (previous != null) {
                items.setStackInSlot(CATALYST, previous);
            }
            relicSwapped = previous != null;
        } else if (operation.upgrade() != null) {
            gear.applyTier(tool, operation.upgrade());
            if (operation.fromCatalyst()) {
                items.getStackInSlot(CATALYST).shrink(UPGRADE_INGOTS);
            } else {
                tank.drain(UPGRADE_COST, IFluidHandler.FluidAction.EXECUTE);
            }
        } else {
            Holder<InfusionType> infusion = operation.infusion();
            tool.set(PikoDataComponents.INFUSIONS.get(), PikoToolItem.infusions(tool).with(key(infusion)));
            gear.applyTier(tool, ToolStats.tier(tool));
            if (operation.fromCatalyst()) {
                items.getStackInSlot(CATALYST).shrink(1);
            } else {
                tank.drain(infusion.value().amount(), IFluidHandler.FluidAction.EXECUTE);
            }
        }
        items.setStackInSlot(TOOL, tool);
        applying = false;
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.4f);
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1f, 1f);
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
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            case PROGRESS -> progress;
            case MAX_PROGRESS -> ticks();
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
        tag.putBoolean("relic_swapped", relicSwapped);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        tank.readFromNBT(registries, tag.getCompound("tank"));
        progress = tag.getInt("progress");
        relicSwapped = tag.getBoolean("relic_swapped");
    }
}

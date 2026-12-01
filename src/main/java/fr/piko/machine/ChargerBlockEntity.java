package fr.piko.machine;

import fr.piko.api.machine.UpgradeMath;
import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Recharge les objets a energie (armure Nova, batteries...). Un objet plein passe dans le slot de sortie. Cartes (cases ajoutees
 * apres l'entree et la sortie) : la vitesse multiplie le debit de charge comme elle accelere une machine (x10 a 8 cartes), sans perte ; la
 * capacite double la reserve et l'entree d'energie par carte.
 */
public class ChargerBlockEntity extends PoweredBlockEntity implements MachineGuiHost {
    public static final int CAPACITY = 100_000;
    public static final int MAX_RECEIVE = 10_000;
    public static final int CHARGE_RATE = 5_000;
    public static final int INPUT = 0, OUTPUT = 1, SPEED_SLOT = 2, CAPACITY_SLOT = 3;
    private static final int LIT_GRACE = 10;
    private static final MachineLayout LAYOUT = new MachineLayout(
            List.of(SlotSpec.input(INPUT, 56, 35), SlotSpec.output(OUTPUT, 116, 35), UpgradeSlots.spec(SPEED_SLOT, PikoUpgradeTypes.SPEED),
                    UpgradeSlots.spec(CAPACITY_SLOT, PikoUpgradeTypes.CAPACITY)), MachineLayout.Progress.ARROW, 80, 35, false);

    private final MachineItemHandler items;
    private final IItemHandler automation;
    private int litTicks;

    public ChargerBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.CHARGER.get(), pos, state, CAPACITY, MAX_RECEIVE, 0);
        this.items = new MachineItemHandler(4, ChargerBlockEntity::isItemValid, ChargerBlockEntity::slotLimit, slot -> setChanged());
        // les cartes ne sont ni une entree ni une sortie pour les tuyaux
        this.automation = new AutomationItemHandler(items, slot -> slot == INPUT, slot -> slot == OUTPUT);
    }

    private static boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case INPUT -> stack.getCapability(Capabilities.EnergyStorage.ITEM) != null;
            case SPEED_SLOT -> UpgradeSlots.accepts(PikoUpgradeTypes.SPEED, stack);
            case CAPACITY_SLOT -> UpgradeSlots.accepts(PikoUpgradeTypes.CAPACITY, stack);
            default -> false;
        };
    }

    private static int slotLimit(int slot) {
        return switch (slot) {
            case SPEED_SLOT -> UpgradeSlots.limit(PikoUpgradeTypes.SPEED);
            case CAPACITY_SLOT -> UpgradeSlots.limit(PikoUpgradeTypes.CAPACITY);
            default -> 1;
        };
    }

    /** Le debit de charge, en FE/t : 5 000, fois la vitesse des cartes. */
    public int chargeRate() {
        return (int) Math.round(CHARGE_RATE * UpgradeMath.speedMultiplier(items.getStackInSlot(SPEED_SLOT).getCount()));
    }

    private void applyCapacity() {
        UpgradeSlots.applyCapacity(energy, CAPACITY, MAX_RECEIVE, items.getStackInSlot(CAPACITY_SLOT).getCount());
    }

    public IItemHandler automationItems() {
        return automation;
    }

    @Override
    public void serverTick() {
        applyCapacity();
        // Reste « en charge » quelques ticks apres le dernier transfert : pas de clignotement si le courant arrive par a-coups
        litTicks = charge() ? LIT_GRACE : Math.max(0, litTicks - 1);
        BlockState state = getBlockState();
        boolean lit = litTicks > 0;
        if (state.getValue(MachineBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    /** Recharge l'objet pose ; vrai si de l'energie a ete transmise ce tick. */
    private boolean charge() {
        ItemStack stack = items.getStackInSlot(INPUT);
        if (stack.isEmpty()) {
            return false;
        }
        IEnergyStorage target = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        if (target == null) {
            return false;
        }
        int given = target.receiveEnergy(Math.min(chargeRate(), energy.getEnergyStored()), false);
        if (given > 0) {
            energy.forceExtract(given);
            setChanged();
        }
        if (target.getEnergyStored() >= target.getMaxEnergyStored() && items.getStackInSlot(OUTPUT).isEmpty()) {
            items.setStackInSlot(OUTPUT, stack.copy());
            items.setStackInSlot(INPUT, ItemStack.EMPTY);
        }
        return given > 0;
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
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
        IEnergyStorage target = items.getStackInSlot(INPUT).getCapability(Capabilities.EnergyStorage.ITEM);
        return switch (value) {
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            // Progression en millièmes pour eviter les debordements avec les gros objets
            case PROGRESS -> target == null || target.getMaxEnergyStored() == 0 ? 0
                    : (int) (1000L * target.getEnergyStored() / target.getMaxEnergyStored());
            case MAX_PROGRESS -> 1000;
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompound("items"));
        }
        // la reserve sauvee peut depasser la contenance de base (cartes de capacite) : on l'agrandit, puis on relit l'energie
        applyCapacity();
        if (tag.contains("energy", net.minecraft.nbt.Tag.TAG_INT)) {
            energy.deserializeNBT(registries, (net.minecraft.nbt.IntTag) tag.get("energy"));
        }
    }
}

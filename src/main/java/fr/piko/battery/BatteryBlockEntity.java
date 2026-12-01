package fr.piko.battery;

import fr.piko.api.energy.BatteryTier;
import com.mojang.logging.LogUtils;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.energy.EnergyHelper;
import fr.piko.energy.FaceConfig;
import fr.piko.energy.FaceMode;
import fr.piko.energy.PikoEnergyStore;
import fr.piko.energy.RelativeSide;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoDataComponents;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.slf4j.Logger;

/**
 * Batterie : chaque face recoit, donne, fait les deux ou rien ({@link FaceMode}), reglee a l'ecran et rangee par face relative a l'avant
 * ({@link FaceConfig}) : le reglage tourne avec le bloc et suit l'objet demonte, avec l'energie. Une face desactivee n'expose rien.
 * <p>
 * A chaque tick, la batterie pousse par ses faces qui donnent, au plus son debit, a parts egales entre ses voisins (comme l'ejecteur de
 * Mekanism) : les machines d'abord, les reserves de Piko ensuite. Vers une autre batterie, elle ne donne que jusqu'a l'equilibre
 * ({@link PikoEnergyStore#allowance}) : deux batteries en « entree et sortie » face a face ne se renvoient pas l'energie.
 */
public class BatteryBlockEntity extends PoweredBlockEntity implements MachineGuiHost, MenuButtonHost {
    /** Boutons de l'ecran : {@code BUTTON_NEXT + i} passe la face relative i au mode suivant, {@code BUTTON_PREVIOUS + i} au precedent. */
    public static final int BUTTON_NEXT = 0, BUTTON_PREVIOUS = 6;
    private static final IItemHandlerModifiable NO_ITEMS = new ItemStackHandler(0);
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String FACES = "faces";

    private final BatteryTier tier;
    // une vue par mode, partagee par les faces de ce mode (OFF : aucune)
    private final Face[] views = new Face[FaceMode.values().length];
    private FaceConfig faces = FaceConfig.DEFAULT;

    public BatteryBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, ((BatteryBlock) state.getBlock()).tier());
    }

    private BatteryBlockEntity(BlockPos pos, BlockState state, BatteryTier tier) {
        super(PikoBlockEntities.BATTERY.get(), pos, state, tier.capacity(), tier.rate(), tier.rate());
        this.tier = tier;
        for (FaceMode mode : FaceMode.values()) {
            views[mode.ordinal()] = mode == FaceMode.OFF ? null : new Face(mode);
        }
    }

    public BatteryTier tier() {
        return tier;
    }

    public Direction front() {
        return getBlockState().getValue(BatteryBlock.FACING);
    }

    public FaceConfig faces() {
        return faces;
    }

    /** Le mode de la face du monde {@code side}. */
    public FaceMode mode(Direction side) {
        return faces.mode(front(), side);
    }

    public void setFaces(FaceConfig faces) {
        if (faces.equals(this.faces)) {
            return;
        }
        this.faces = faces;
        setChanged();
        if (level != null && !level.isClientSide) {
            // les cables voisins se raccordent ou se detachent, et les caches de capacites des autres mods se relisent
            level.invalidateCapabilities(worldPosition);
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            state.updateNeighbourShapes(level, worldPosition, Block.UPDATE_ALL);
        }
    }

    @Nullable
    @Override
    public IEnergyStorage getEnergyCapability(@Nullable Direction side) {
        if (side == null) {
            return energy;
        }
        return views[mode(side).ordinal()];
    }

    @Override
    public void serverTick() {
        if (energy.getEnergyStored() > 0) {
            push(faces.givingSides(front()));
        }
        int charge = BatteryBlock.chargeLevel(energy.getEnergyStored(), energy.getMaxEnergyStored());
        BlockState state = getBlockState();
        if (state.getValue(BatteryBlock.CHARGE) != charge) {
            level.setBlock(worldPosition, state.setValue(BatteryBlock.CHARGE, charge), Block.UPDATE_CLIENTS);
        }
    }

    /** Pousse au plus le debit par les faces qui donnent : les machines (et les cables) d'abord, les reserves de Piko ensuite. */
    private void push(List<Direction> sides) {
        if (sides.isEmpty()) {
            return;
        }
        Face self = views[FaceMode.BOTH.ordinal()];
        List<EnergyHelper.Target> machines = new ArrayList<>(sides.size());
        List<EnergyHelper.Target> stores = new ArrayList<>(sides.size());
        for (Direction side : sides) {
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(side), side.getOpposite());
            if (target == null || !target.canReceive()) {
                continue;
            }
            if (target instanceof PikoEnergyStore store) {
                long allowance = PikoEnergyStore.allowance(self, store);
                if (allowance > 0) {
                    stores.add(new EnergyHelper.Target(target, allowance));
                }
            } else {
                machines.add(new EnergyHelper.Target(target));
            }
        }
        int budget = Math.min(tier.rate(), energy.getEnergyStored());
        int sent = EnergyHelper.shareEvenly(machines, budget);
        sent += EnergyHelper.shareEvenly(stores, budget - sent);
        if (sent > 0) {
            energy.forceExtract(sent);
        }
    }

    @Override
    public boolean menuButton(Player player, int id) {
        RelativeSide[] sides = RelativeSide.values();
        if (id >= BUTTON_NEXT && id < BUTTON_NEXT + sides.length) {
            RelativeSide side = sides[id - BUTTON_NEXT];
            setFaces(faces.with(side, faces.mode(side).next()));
            return true;
        }
        if (id >= BUTTON_PREVIOUS && id < BUTTON_PREVIOUS + sides.length) {
            RelativeSide side = sides[id - BUTTON_PREVIOUS];
            setFaces(faces.with(side, faces.mode(side).previous()));
            return true;
        }
        return false;
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return NO_ITEMS;
    }

    @Override
    public MachineLayout guiLayout() {
        return MachineLayout.energyOnly();
    }

    @Override
    public GuiPanel guiPanel() {
        return GuiPanel.BATTERY;
    }

    @Override
    public int guiValue(GuiValue value) {
        return switch (value) {
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            case ENERGY_FACES -> faces.pack();
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        FaceConfig.CODEC.encodeStart(NbtOps.INSTANCE, faces).ifSuccess(encoded -> tag.put(FACES, encoded));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // une batterie d'avant les faces reglables n'a pas de reglage : celui par defaut est le sien (l'avant sort)
        faces = tag.contains(FACES) ? FaceConfig.CODEC.parse(NbtOps.INSTANCE, tag.get(FACES))
                .resultOrPartial(error -> LOGGER.warn("Faces de batterie illisibles en {} : {}", worldPosition, error))
                .orElse(FaceConfig.DEFAULT) : FaceConfig.DEFAULT;
    }

    /** Le client recoit le reglage des faces : le rendu les colore. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        FaceConfig.CODEC.encodeStart(NbtOps.INSTANCE, faces).ifSuccess(encoded -> tag.put(FACES, encoded));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!faces.equals(FaceConfig.DEFAULT)) {
            components.set(PikoDataComponents.ENERGY_FACES.get(), faces);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        faces = input.getOrDefault(PikoDataComponents.ENERGY_FACES.get(), FaceConfig.DEFAULT);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(FACES);
    }

    /** Ce qu'un voisin voit d'une face de la batterie : recevoir et donner selon son mode, et la reserve entiere derriere. */
    private final class Face implements IEnergyStorage, PikoEnergyStore {
        private final FaceMode mode;

        Face(FaceMode mode) {
            this.mode = mode;
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            return mode.receives() ? energy.receiveEnergy(amount, simulate) : 0;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return mode.gives() ? energy.extractEnergy(amount, simulate) : 0;
        }

        @Override
        public int getEnergyStored() {
            return energy.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return energy.getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return mode.gives();
        }

        @Override
        public boolean canReceive() {
            return mode.receives();
        }

        @Override
        public Object store() {
            return BatteryBlockEntity.this;
        }

        @Override
        public long stored() {
            return energy.getEnergyStored();
        }

        @Override
        public long capacity() {
            return energy.getMaxEnergyStored();
        }
    }
}

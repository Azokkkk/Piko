package fr.piko.storage;

import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import java.util.Set;
import net.minecraft.resources.ResourceKey;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Point d'acces sans fil (le point d'acces d'AE2, {@code WirelessAccessPointBlockEntity}, lu puis reecrit) : un bloc du reseau de stockage
 * d'ou se compte aussi la portee des terminaux sans fil relies a ce reseau ({@link WirelessReach}). {@value #BASE_RANGE} blocs, plus
 * {@value #AMPLIFIER_RANGE} par amplificateur de portee ({@value #MAX_AMPLIFIERS} au plus).
 * <p>
 * Toutes les {@value #PERIOD} ticks, il paie sa consommation a l'energie du reseau ({@link NetworkEnergy}) : en ligne et paye, il est en
 * service ({@link MachineBlock#POWERED}, qui se sauvegarde avec le monde) ; sinon il ne compte plus pour la portee.
 */
public class WirelessAccessPointBlockEntity extends PikoBlockEntity implements NetworkMember {
    private static final Set<ResourceKey<NetworkRole>> NETWORK_ROLES = Set.of(PikoNetworkRoles.ACCESS_POINT);
    public static final int PERIOD = 20;
    public static final int BASE_RANGE = 64;
    public static final int AMPLIFIER_RANGE = 64;
    public static final int MAX_AMPLIFIERS = 4;
    public static final int ENERGY_PER_TICK = 25;
    public static final int AMPLIFIER_ENERGY_PER_TICK = 25;

    private int amplifiers;

    public WirelessAccessPointBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.WIRELESS_ACCESS_POINT.get(), pos, state);
    }

    public int amplifiers() {
        return amplifiers;
    }

    /** Sa portee en blocs, amplificateurs compris. */
    public int range() {
        return range(amplifiers);
    }

    public static int range(int amplifiers) {
        return BASE_RANGE + AMPLIFIER_RANGE * amplifiers;
    }

    /** Ce qu'il prend au reseau, en FE par tick, amplificateurs compris. */
    public int energyPerTick() {
        return energyPerTick(amplifiers);
    }

    public static int energyPerTick(int amplifiers) {
        return ENERGY_PER_TICK + AMPLIFIER_ENERGY_PER_TICK * amplifiers;
    }

    /** En service : en ligne, et il a paye sa derniere periode. */
    public boolean isActive() {
        return getBlockState().getValue(MachineBlock.POWERED);
    }

    /** Ajoute un amplificateur ; faux s'il en a deja {@value #MAX_AMPLIFIERS}. */
    public boolean addAmplifier() {
        if (amplifiers >= MAX_AMPLIFIERS) {
            return false;
        }
        amplifiers++;
        setChanged();
        return true;
    }

    /** Retire un amplificateur ; faux s'il n'en a pas. */
    public boolean removeAmplifier() {
        if (amplifiers <= 0) {
            return false;
        }
        amplifiers--;
        setChanged();
        return true;
    }

    @Override
    public void serverTick() {
        // les points d'acces d'un meme monde ne paient pas tous au meme tick
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), PERIOD) != 0) {
            return;
        }
        long cost = (long) energyPerTick() * PERIOD;
        boolean active = StorageNetworkManager.isOnline(level, worldPosition) && NetworkEnergy.extract(level, worldPosition, cost, true) >= cost;
        if (active) {
            NetworkEnergy.extract(level, worldPosition, cost, false);
        }
        BlockState state = getBlockState();
        BlockState shown = state.setValue(MachineBlock.POWERED, active).setValue(MachineBlock.LIT, active);
        if (shown != state) {
            level.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS);
        }
    }

    /** Casse : ses amplificateurs tombent (le bloc, lui, vient de sa table de butin). */
    @Override
    public void dropContents(Level level, BlockPos pos) {
        if (amplifiers > 0) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(PikoItems.RANGE_AMPLIFIER.get(), amplifiers));
            amplifiers = 0;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("amplifiers", amplifiers);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        amplifiers = Math.max(0, Math.min(MAX_AMPLIFIERS, tag.getInt("amplifiers")));
    }

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return NETWORK_ROLES;
    }
}

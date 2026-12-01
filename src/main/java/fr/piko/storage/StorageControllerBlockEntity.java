package fr.piko.storage;

import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import java.util.Set;
import net.minecraft.resources.ResourceKey;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.registry.PikoBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Ordinateur central : le reseau ne fonctionne que s'il est alimente (20 FE/t), par cable ou par les disques d'energie du reseau, ou il se sert
 * une fois par seconde. Un reseau a plusieurs ordinateurs (deux reseaux joints) est en ligne si l'un d'eux est alimente : voir
 * {@link StorageNetworkManager}. Sa reserve au-dela d'une minute de consommation fait partie de l'energie du reseau, que le premier
 * ordinateur partage a chaque tick ({@link NetworkEnergy}).
 */
public class StorageControllerBlockEntity extends PoweredBlockEntity implements MachineGuiHost, NetworkMember {
    private static final Set<ResourceKey<NetworkRole>> NETWORK_ROLES = Set.of(PikoNetworkRoles.CONTROLLER);
    public static final int CAPACITY = 50_000;
    public static final int ENERGY_PER_TICK = 20;
    /** Bits de {@link GuiValue#NETWORK_WARNINGS} : le reseau est coupe au plafond, ou il a plusieurs ordinateurs centraux. */
    public static final int WARNING_TRUNCATED = 1, WARNING_CONTROLLERS = 2;
    private static final IItemHandlerModifiable NO_ITEMS = new ItemStackHandler(0);

    private boolean online;
    private int statsCooldown;
    private int used;
    private int capacity;
    // le reseau est plus grand que StorageNetworkManager.MAX_MEMBERS : il est coupe, et l'ecran le dit. Relu avec les statistiques
    private boolean truncated;
    // plusieurs ordinateurs centraux dans le reseau : l'ecran le dit. Relu avec les statistiques
    private boolean severalControllers;

    public StorageControllerBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.STORAGE_CONTROLLER.get(), pos, state, CAPACITY, 2_000, 0);
    }

    public boolean isOnline() {
        return online;
    }

    @Override
    public void serverTick() {
        boolean powered = energy.getEnergyStored() >= ENERGY_PER_TICK;
        if (powered) {
            energy.forceExtract(ENERGY_PER_TICK);
        }
        boolean changed = powered != online;
        if (changed) {
            online = powered;
            BlockState state = getBlockState();
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, online), Block.UPDATE_CLIENTS);
        }
        StorageNetworkManager.Graph current = StorageNetworkManager.graph(level, worldPosition);
        if (worldPosition.equals(current.controller())) {
            // le premier ordinateur du reseau partage l'energie du reseau : ses blocs qui consomment, puis ses voisins
            NetworkEnergy.tick(level, worldPosition, current);
        }
        if (--statsCooldown <= 0 || changed) {
            statsCooldown = 20;
            StorageNetworkManager.Graph graph = StorageNetworkManager.graph(level, worldPosition);
            // le passage regulier des cables est celui du premier ordinateur du reseau ; celui dont l'energie change le fait tout de suite
            if (changed || worldPosition.equals(graph.controller())) {
                lightCables(graph);
            }
            // les disques d'energie du reseau le nourrissent sans cable : un ordinateur a sec se rallume au passage suivant
            CounterDisks.topUp(level, worldPosition, energy);
            StorageNetwork network = StorageNetworkManager.find(level, worldPosition);
            used = network == null ? 0 : (int) Math.min(Integer.MAX_VALUE, network.used());
            capacity = network == null ? 0 : (int) Math.min(Integer.MAX_VALUE, network.capacity());
            truncated = graph.truncated();
            severalControllers = graph.severalControllers();
        }
    }

    /**
     * Allume ou eteint les cables de donnees du reseau (les nouveaux cables s'allument au passage suivant), selon l'etat du reseau et non le
     * sien : avec deux ordinateurs, l'un eteint, chacun ecrirait sinon son etat a son tour, et les cables clignoteraient.
     */
    private void lightCables(StorageNetworkManager.Graph graph) {
        boolean networkOnline = StorageNetworkManager.isOnline(level, worldPosition);
        for (BlockPos pos : graph.members()) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DataCableBlock && state.getValue(DataCableBlock.POWERED) != networkOnline) {
                DataCableBlock.show(level, pos, state, networkOnline);
            }
        }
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
    public int guiValue(GuiValue value) {
        return switch (value) {
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            case STORAGE_USED -> used;
            case STORAGE_CAPACITY -> capacity;
            case NETWORK_WARNINGS -> (truncated ? WARNING_TRUNCATED : 0) | (severalControllers ? WARNING_CONTROLLERS : 0);
            default -> 0;
        };
    }

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return NETWORK_ROLES;
    }
}

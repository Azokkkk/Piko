package fr.piko.storage;

import fr.piko.PikoConfig;
import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.registry.PikoAttachments;
import fr.piko.registry.PikoBlockEntities;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Chargeur sans fil : un bloc du reseau de stockage qui recharge a distance ce que portent ses joueurs (Flux Networks, {@code FluxControllerHandler},
 * relu puis reecrit). Le proprietaire est lie en le posant ; les autres se lient eux-memes. Un joueur est charge s'il est dans la liste du
 * chargeur et que son lien ({@link PikoAttachments#WIRELESS_CHARGER}) designe ce chargeur.
 * <p>
 * Toutes les {@value #PERIOD} ticks : les joueurs lies, en ligne et a portee ; la demande de chaque objet pour la periode (son debit par tick
 * fois la periode, au plus sa place) ; le budget du chargeur (FE/t fois la periode) partage a parts egales entre les joueurs ; ce que le
 * reseau peut payer, perte comprise ; la charge ; puis le prelevement de ce qui a ete donne, perte comprise. Rien n'est donne qui ne soit paye.
 */
public class WirelessChargerBlockEntity extends PikoBlockEntity {
    public static final int PERIOD = 10;
    /** Reglages par defaut (config serveur) : ce qu'en disent JEI, le Codex et le guide. */
    public static final int DEFAULT_FE_PER_TICK = 10_000;
    public static final int DEFAULT_LOSS_PERCENT = 10;

    @Nullable
    private UUID owner;
    private String ownerName = "";
    // les joueurs lies et leur nom (pour l'etat, quand ils sont hors ligne), dans l'ordre ou ils se sont lies
    private final Map<UUID, String> linked = new LinkedHashMap<>();
    private long lastGiven;

    public WirelessChargerBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.WIRELESS_CHARGER.get(), pos, state);
    }

    private GlobalPos here() {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    /** Le joueur qui a pose le chargeur : il en est le proprietaire, et il y est lie. */
    public void setOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
        link(player);
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    public boolean isOwner(Player player) {
        return player.getUUID().equals(owner);
    }

    /** Lie le joueur s'il ne l'etait pas a ce chargeur, le delie sinon ; renvoie vrai s'il est maintenant lie. */
    public boolean toggleLink(Player player) {
        if (linked.containsKey(player.getUUID()) && WirelessCharging.linkedTo(player, here())) {
            linked.remove(player.getUUID());
            player.removeData(PikoAttachments.WIRELESS_CHARGER);
            setChanged();
            return false;
        }
        link(player);
        return true;
    }

    private void link(Player player) {
        linked.put(player.getUUID(), player.getGameProfile().getName());
        player.setData(PikoAttachments.WIRELESS_CHARGER, here());
        setChanged();
    }

    /** Retire tous les joueurs lies sauf le proprietaire ; renvoie combien. */
    public int removeOthers() {
        int before = linked.size();
        linked.keySet().removeIf(id -> !id.equals(owner));
        int removed = before - linked.size();
        if (removed > 0) {
            setChanged();
        }
        return removed;
    }

    public Set<UUID> linked() {
        return linked.keySet();
    }

    /** Les noms des joueurs lies, dans l'ordre ou ils se sont lies. */
    public List<String> linkedNames() {
        return List.copyOf(linked.values());
    }

    /** Les FE donnees au dernier passage. */
    public long lastGiven() {
        return lastGiven;
    }

    /** Arrete par un signal de redstone. */
    public boolean stopped() {
        return level.hasNeighborSignal(worldPosition);
    }

    @Override
    public void serverTick() {
        // les chargeurs d'un meme monde ne passent pas tous au meme tick
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), PERIOD) != 0) {
            return;
        }
        boolean running = !stopped() && StorageNetworkManager.isOnline(level, worldPosition);
        lastGiven = running ? chargePlayers() : 0;
        BlockState state = getBlockState();
        BlockState shown = state.setValue(MachineBlock.POWERED, running).setValue(MachineBlock.LIT, lastGiven > 0);
        if (shown != state) {
            level.setBlock(worldPosition, shown, Block.UPDATE_CLIENTS);
        }
    }

    /** Un objet a charger et ce qu'il peut prendre pendant la periode. */
    private record Target(IEnergyStorage storage, long demand) {}

    private long chargePlayers() {
        MinecraftServer server = level.getServer();
        if (server == null || linked.isEmpty()) {
            return 0;
        }
        GlobalPos here = here();
        int range = PikoConfig.WIRELESS_CHARGER_RANGE.get();
        List<List<Target>> players = new ArrayList<>();
        List<Long> demands = new ArrayList<>();
        for (UUID id : List.copyOf(linked.keySet())) {
            ServerPlayer player = WirelessCharging.online(server, id);
            if (player == null || !player.isAlive()) {
                continue;
            }
            if (!WirelessCharging.linkedTo(player, here)) {
                // lie a un autre chargeur depuis : il quitte cette liste
                linked.remove(id);
                setChanged();
                continue;
            }
            if (!WirelessCharging.inRange(here, player, range)) {
                continue;
            }
            List<Target> targets = targets(player);
            long demand = targets.stream().mapToLong(Target::demand).sum();
            if (demand > 0) {
                players.add(targets);
                demands.add(demand);
            }
        }
        if (players.isEmpty()) {
            return 0;
        }
        int loss = PikoConfig.WIRELESS_CHARGER_LOSS_PERCENT.get();
        long wanted = Math.min((long) PikoConfig.WIRELESS_CHARGER_FE_PER_TICK.get() * PERIOD,
                demands.stream().mapToLong(Long::longValue).sum());
        long available = NetworkEnergy.extract(level, worldPosition, ChargeShare.cost(wanted, loss), true);
        long[] shares = ChargeShare.split(Math.min(wanted, ChargeShare.givable(available, loss)),
                demands.stream().mapToLong(Long::longValue).toArray());
        long given = 0;
        for (int i = 0; i < players.size(); i++) {
            given += give(players.get(i), shares[i]);
        }
        if (given > 0) {
            NetworkEnergy.extract(level, worldPosition, ChargeShare.cost(given, loss), false);
        }
        return given;
    }

    /** Les objets a FE du joueur qui peuvent encore en prendre, dans l'ordre de charge. */
    private static List<Target> targets(Player player) {
        List<Target> targets = new ArrayList<>();
        for (ItemStack stack : WirelessCharging.targets(player)) {
            IEnergyStorage storage = stack.getCapability(Capabilities.EnergyStorage.ITEM);
            if (storage == null || !storage.canReceive()) {
                continue;
            }
            // son debit par appel, une fois par tick de la periode, sans depasser la place qui lui reste
            long perCall = storage.receiveEnergy(Integer.MAX_VALUE, true);
            long space = (long) storage.getMaxEnergyStored() - storage.getEnergyStored();
            long demand = Math.min(perCall * PERIOD, space > 0 ? space : perCall);
            if (demand > 0) {
                targets.add(new Target(storage, demand));
            }
        }
        return targets;
    }

    /** Donne au plus {@code share} FE aux objets, dans l'ordre ; renvoie ce qu'ils ont pris. */
    private static long give(List<Target> targets, long share) {
        long given = 0;
        for (Target target : targets) {
            long want = Math.min(share - given, target.demand());
            long taken = 0;
            for (int call = 0; call < PERIOD && taken < want; call++) {
                int got = target.storage().receiveEnergy((int) Math.min(want - taken, Integer.MAX_VALUE), false);
                if (got <= 0) {
                    break;
                }
                taken += got;
            }
            given += taken;
            if (given >= share) {
                break;
            }
        }
        return given;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (owner != null) {
            tag.putUUID("owner", owner);
            tag.putString("owner_name", ownerName);
        }
        ListTag players = new ListTag();
        linked.forEach((id, name) -> {
            CompoundTag player = new CompoundTag();
            player.putUUID("id", id);
            player.putString("name", name);
            players.add(player);
        });
        tag.put("linked", players);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("owner_name");
        linked.clear();
        for (Tag entry : tag.getList("linked", Tag.TAG_COMPOUND)) {
            CompoundTag player = (CompoundTag) entry;
            if (player.hasUUID("id")) {
                linked.put(player.getUUID("id"), player.getString("name"));
            }
        }
    }
}

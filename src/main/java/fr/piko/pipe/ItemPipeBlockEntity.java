package fr.piko.pipe;

import fr.piko.filter.PikoFilter;
import fr.piko.filter.PikoFilterItem;
import fr.piko.pipe.ItemRouting.Route;
import fr.piko.pipe.TravellingItem.Target;
import fr.piko.registry.PikoBlockEntities;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Tuyau d'objets : aspire ses cotes en extraction toutes les 10 ticks, fait avancer les objets en transit
 * et les livre (ou les redirige, les renvoie a la source, ou les lache au sol en dernier recours).
 */
public class ItemPipeBlockEntity extends PipeBlockEntity {
    public static final int EXTRACT_INTERVAL = 10;

    private final List<TravellingItem> items = new ArrayList<>();
    /** Filtre pose sur chaque cote (null : aucun). */
    private final PikoFilter[] filters = new PikoFilter[6];
    private int cooldown;
    private int roundRobin;

    public ItemPipeBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.ITEM_PIPE.get(), pos, state);
    }

    public List<TravellingItem> items() {
        return items;
    }

    @javax.annotation.Nullable
    public PikoFilter filter(Direction side) {
        return filters[side.get3DDataValue()];
    }

    /** Pose (ou retire, avec null) le filtre d'un cote. */
    public void setFilter(Direction side, @javax.annotation.Nullable PikoFilter filter) {
        filters[side.get3DDataValue()] = filter;
        setChanged();
        sync();
    }

    /** Le cote laisse-t-il passer cet objet ? */
    public boolean allows(Direction side, ItemStack stack) {
        PikoFilter filter = filter(side);
        return filter == null || filter.allows(stack);
    }

    @Override
    public void serverTick() {
        boolean changed = false;
        if (--cooldown <= 0) {
            cooldown = EXTRACT_INTERVAL;
            for (Direction side : Direction.values()) {
                if (getBlockState().getValue(PipeBlock.SIDES.get(side)) == PipeSide.EXTRACT) {
                    changed |= extract(side);
                }
            }
        }
        float speed = tier().itemSpeed();
        List<TravellingItem> arrived = new ArrayList<>();
        for (TravellingItem item : items) {
            item.progress += speed;
            if (item.progress >= 1) {
                arrived.add(item);
            }
        }
        if (!arrived.isEmpty()) {
            items.removeAll(arrived);
            arrived.forEach(this::arrive);
            changed = true;
        }
        if (changed) {
            setChanged();
            sync();
        }
    }

    /** Cote client : on fait avancer les objets pour l'affichage entre deux synchros. */
    public void clientTick() {
        float speed = tier().itemSpeed();
        for (TravellingItem item : items) {
            item.progress = Math.min(1, item.progress + speed);
        }
    }

    private boolean extract(Direction side) {
        BlockPos sourcePos = worldPosition.relative(side);
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, sourcePos, side.getOpposite());
        if (handler == null) {
            return false;
        }
        Target source = new Target(sourcePos, side.getOpposite());
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack simulated = handler.extractItem(slot, tier().itemBatch(), true);
            if (simulated.isEmpty() || !allows(side, simulated)) {
                continue;
            }
            Route route = pick(ItemRouting.nearest(level, worldPosition, simulated, source));
            if (route == null) {
                continue;
            }
            ItemStack taken = handler.extractItem(slot, route.accepted(), false);
            if (!taken.isEmpty()) {
                accept(new TravellingItem(taken, side, firstExit(route), 0, route.steps(), route.target(), source));
                return true;
            }
        }
        return false;
    }

    /** A distance egale, on alterne entre les destinations. */
    @Nullable
    private Route pick(List<Route> routes) {
        if (routes.isEmpty()) {
            return null;
        }
        return routes.get(Math.floorMod(roundRobin++, routes.size()));
    }

    private static Direction firstExit(Route route) {
        return route.steps().isEmpty() ? route.target().side().getOpposite() : route.steps().peekFirst();
    }

    /** Un objet entre dans ce tuyau (venant d'un voisin ou d'une aspiration). */
    public void accept(TravellingItem item) {
        items.add(item);
        setChanged();
        sync();
    }

    private void arrive(TravellingItem item) {
        if (item.steps.isEmpty()) {
            deliver(item);
            return;
        }
        Direction step = item.steps.pollFirst();
        if (getBlockState().getValue(PipeBlock.SIDES.get(step)) != PipeSide.NONE
                && level.getBlockEntity(worldPosition.relative(step)) instanceof ItemPipeBlockEntity next) {
            item.from = step.getOpposite();
            item.to = item.steps.isEmpty() ? item.target.side().getOpposite() : item.steps.peekFirst();
            item.progress = 0;
            next.accept(item);
        } else {
            reroute(item, null);
        }
    }

    private void deliver(TravellingItem item) {
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, item.target.pos(), item.target.side());
        ItemStack rest = handler == null ? item.stack : ItemHandlerHelper.insertItem(handler, item.stack, false);
        if (!rest.isEmpty()) {
            item.stack = rest;
            reroute(item, item.target);
        }
    }

    /** La route ne tient plus : autre destination, sinon retour a la source, sinon au sol. */
    private void reroute(TravellingItem item, @Nullable Target failed) {
        Route route = pick(ItemRouting.nearest(level, worldPosition, item.stack, failed));
        if (route == null) {
            route = ItemRouting.toward(level, worldPosition, item.stack, item.source);
        }
        if (route == null) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, item.stack);
            return;
        }
        item.steps.clear();
        item.steps.addAll(route.steps());
        item.target = route.target();
        item.from = item.to.getOpposite();
        item.to = firstExit(route);
        item.progress = 0.5f; // repart du centre du tuyau
        items.add(item);
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (TravellingItem item : items) {
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, item.stack);
        }
        items.clear();
        for (int i = 0; i < 6; i++) {
            if (filters[i] != null) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, PikoFilterItem.stackOf(filters[i]));
                filters[i] = null;
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (TravellingItem item : items) {
            list.add(item.save(registries));
        }
        tag.put("items", list);
        CompoundTag saved = new CompoundTag();
        for (Direction side : Direction.values()) {
            PikoFilter filter = filter(side);
            if (filter != null) {
                PikoFilter.CODEC.encodeStart(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), filter)
                        .result().ifPresent(t -> saved.put(side.getName(), t));
            }
        }
        tag.put("filters", saved);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.clear();
        for (Tag entry : tag.getList("items", Tag.TAG_COMPOUND)) {
            items.add(TravellingItem.load((CompoundTag) entry, registries));
        }
        CompoundTag saved = tag.getCompound("filters");
        for (Direction side : Direction.values()) {
            filters[side.get3DDataValue()] = saved.contains(side.getName())
                    ? PikoFilter.CODEC.parse(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), saved.get(side.getName()))
                    .result().orElse(null) : null;
        }
    }
}

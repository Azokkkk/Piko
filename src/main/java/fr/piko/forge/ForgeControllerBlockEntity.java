package fr.piko.forge;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PikoBlockEntity;
import fr.piko.fluid.PikoFluid;
import fr.piko.api.forge.AlloyRecipe;
import fr.piko.api.forge.MeltingRecipe;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoFluids;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Coeur de la Forge Stellaire :
 * - verifie la structure chaque seconde ; une forge incomplete se met en pause sans perdre son metal ;
 * - chauffe : 600 degres + 400 par chauffage alimente (2 400 max), +800 avec du plasma (1 mB/t) ;
 * - fond ses 9 emplacements quand la temperature suffit ; allie les metaux aux proportions prevues ;
 * - les drains poussent la couche du bas (144 mB/t) vers le bloc qu'ils touchent ; les gaz et le plasma restent dedans ;
 * - elle ne garde que {@link #PLASMA_LIMIT} mB de plasma.
 */
public class ForgeControllerBlockEntity extends PikoBlockEntity {
    public static final int SLOTS = 9;
    public static final int AMBIENT = 20;
    public static final int MELT_TICKS = 40;
    public static final int DRAIN_RATE = 144;
    private static final int ALLOY_UNITS_PER_TICK = 8;
    /**
     * Plasma que la forge accepte au plus : le port a plasma en donne 5 mB/t, la forge n'en brule que 1 mB/t (et 12 mB par lingot
     * d'astralium). Sans limite, le plasma remplirait la forge en quelques minutes et plus rien ne fondrait.
     */
    public static final int PLASMA_LIMIT = 1_000;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final int[] progress = new int[SLOTS];
    private final List<FluidStack> fluids = new ArrayList<>();
    private int temperature = AMBIENT;
    private int target = AMBIENT;
    @Nullable
    private ForgeStructure.Formed formed;
    /** Copie client de la forme (pour le rendu des couches). */
    private BlockPos clientInterior;
    private int clientHeight;
    private int checkCooldown;
    private boolean dirty;
    private int plasmaDebt;

    public ForgeControllerBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.FORGE_CONTROLLER.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    public List<FluidStack> fluids() {
        return fluids;
    }

    public int temperature() {
        return temperature;
    }

    public int targetTemperature() {
        return target;
    }

    public int progress(int slot) {
        return progress[slot];
    }

    public boolean isFormed() {
        return level != null && level.isClientSide ? clientHeight > 0 : formed != null;
    }

    public int capacity() {
        return level != null && level.isClientSide ? clientHeight * ForgeStructure.CAPACITY_PER_LAYER : formed == null ? 0 : formed.capacity();
    }

    public int height() {
        return level != null && level.isClientSide ? clientHeight : formed == null ? 0 : formed.height();
    }

    @Nullable
    public BlockPos interiorMin() {
        return level != null && level.isClientSide ? clientInterior : formed == null ? null : formed.interiorMin();
    }

    public int stored() {
        return fluids.stream().mapToInt(FluidStack::getAmount).sum();
    }

    /** La couche que sortent les drains : la plus basse qui soit du metal (les gaz et le plasma restent, ils chauffent la forge). */
    public FluidStack bottom() {
        int index = outlet();
        return index < 0 ? FluidStack.EMPTY : fluids.get(index);
    }

    private int outlet() {
        for (int i = 0; i < fluids.size(); i++) {
            if (!PikoFluids.isGas(fluids.get(i)) && PikoFluids.of(fluids.get(i)) != PikoFluid.STELLAR_PLASMA) {
                return i;
            }
        }
        return -1;
    }

    /** Pour les tests : impose une temperature (la forge continue ensuite de chauffer ou de refroidir). */
    public void setTemperature(int celsius) {
        temperature = celsius;
    }

    @Override
    public void serverTick() {
        if (--checkCooldown <= 0) {
            checkCooldown = 20;
            revalidate();
        }
        if (formed == null) {
            temperature = Math.max(AMBIENT, temperature - 5);
            setLit(false);
            return;
        }
        heat();
        melt();
        alloy();
        pushDrains();
        if (dirty && level.getGameTime() % 4 == 0) {
            dirty = false;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void revalidate() {
        Direction facing = getBlockState().getValue(MachineBlock.FACING);
        ForgeStructure.Formed now = ForgeStructure.detect(level, worldPosition, facing);
        boolean changed = (now == null) != (formed == null) || now != null && (!now.interiorMin().equals(formed.interiorMin()) || now.height() != formed.height());
        formed = now;
        if (now != null) {
            for (BlockPos drain : now.drains()) {
                if (level.getBlockEntity(drain) instanceof ForgeDrainBlockEntity entity) {
                    entity.link(worldPosition);
                    // filet et voyant du drain : un filet de securite, s'il n'a pas vu passer un changement de signal
                    entity.syncState();
                }
            }
        }
        if (changed) {
            dirty = true;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Les chauffages que compte le bloc chauffant en {@code pos} (source de chaleur de type bloc du registre), 0 s'il n'en est pas un
     * ou si son compte (code d'addon) leve.
     */
    public static long blockHeaters(net.minecraft.server.level.ServerLevel server, BlockPos pos) {
        if (fr.piko.api.forge.ForgeHeatSource.ofBlock(server.getBlockState(pos)).map(net.minecraft.core.Holder::value).orElse(null)
                instanceof fr.piko.api.forge.ForgeHeatSource.Block block) {
            return Math.max(0, fr.piko.addon.AddonCalls.get(block.heater(), "heaters", () -> block.heater().heaters(server, pos), 0));
        }
        return 0;
    }

    /**
     * Les sources de chaleur (piko:forge_heat_source), en deux passes dans l'ordre des identifiants. Passe 1 : les blocs du sol, puis les
     * liquides qui chauffent seuls (l'hydrogene : 4 mB/t, un chauffage). Passe 2, s'il y a au moins un chauffage : les liquides qui attisent
     * (le plasma : 1 mB/t, +800 ; l'oxygene : 2 mB/t, +300).
     */
    private void heat() {
        long powered = 0;
        long bonus = 0;
        net.minecraft.server.level.ServerLevel server = (net.minecraft.server.level.ServerLevel) level;
        for (BlockPos pos : formed.heaters()) {
            powered += blockHeaters(server, pos);
        }
        List<net.minecraft.core.Holder<fr.piko.api.forge.ForgeHeatSource>> sources = fr.piko.api.forge.ForgeHeatSource.inIdOrder();
        for (var holder : sources) {
            if (holder.value() instanceof fr.piko.api.forge.ForgeHeatSource.Fluid fluid && fluid.heaters() > 0 && burn(fluid)) {
                powered += fluid.heaters();
                bonus += fluid.celsius();
            }
        }
        if (powered > 0) {
            for (var holder : sources) {
                if (holder.value() instanceof fr.piko.api.forge.ForgeHeatSource.Fluid fluid && fluid.heaters() == 0 && burn(fluid)) {
                    bonus += fluid.celsius();
                }
            }
        }
        target = powered == 0 ? AMBIENT : (int) Math.min(Integer.MAX_VALUE, Math.min(2400L, 600L + 400L * powered) + bonus);
        temperature += temperature < target ? Math.min(10, target - temperature) : -Math.min(5, temperature - target);
        setLit(temperature >= 600);
    }

    /** Brule le tick d'une source liquide s'il en reste assez : vrai si elle a brule. */
    private boolean burn(fr.piko.api.forge.ForgeHeatSource.Fluid source) {
        net.minecraft.world.level.material.Fluid fluid = source.fluid().get();
        if (amount(fluid) < source.perTick()) {
            return false;
        }
        take(fluid, source.perTick());
        return true;
    }

    private void setLit(boolean lit) {
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    private void melt() {
        for (int slot = 0; slot < SLOTS; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            Optional<MeltingRecipe> melting = stack.isEmpty() ? Optional.empty()
                    : ForgeRecipes.melting(level, stack).map(net.minecraft.world.item.crafting.RecipeHolder::value);
            // la temperature de fonte est celle du liquide produit (carte piko:fluid_traits)
            int celsius = melting.map(recipe -> ForgeRecipes.meltingCelsius(recipe.result())).orElse(0);
            if (melting.isEmpty() || temperature < celsius) {
                progress[slot] = 0;
                continue;
            }
            // Plus la forge est chaude, plus ca fond vite
            progress[slot] += 1 + (temperature - celsius) / 200;
            FluidStack result = melting.get().result();
            if (progress[slot] >= MELT_TICKS && stored() + result.getAmount() <= formed.capacity()) {
                progress[slot] = 0;
                add(result.copy());
                items.extractItem(slot, 1, false);
            }
        }
    }

    private void alloy() {
        // les alliages de datapack, dans l'ordre de leur identifiant ; les quantites sont des parts
        for (var holder : ForgeRecipes.alloys(level)) {
            AlloyRecipe alloy = holder.value();
            if (temperature < alloy.celsius()) {
                continue;
            }
            int units = ALLOY_UNITS_PER_TICK;
            for (FluidStack part : alloy.inputs()) {
                units = Math.min(units, amount(part.getFluid()) / part.getAmount());
            }
            if (alloy.plasma() > 0 && amount(PikoFluid.STELLAR_PLASMA) < 1) {
                units = 0;
            }
            if (units <= 0) {
                continue;
            }
            for (FluidStack part : alloy.inputs()) {
                take(part.getFluid(), units * part.getAmount());
            }
            int produced = units * alloy.result().getAmount();
            add(alloy.result().copyWithAmount(produced));
            if (alloy.plasma() > 0) {
                plasmaDebt += produced * alloy.plasma();
                take(PikoFluid.STELLAR_PLASMA, plasmaDebt / ForgeRecipes.INGOT);
                plasmaDebt %= ForgeRecipes.INGOT;
            }
        }
    }

    /**
     * Chaque drain ouvert pousse jusqu'a {@value #DRAIN_RATE} mB de la couche du bas par tick, partages entre ses cibles dans leur ordre ; un
     * drain ferme par son reglage redstone ne pousse rien.
     */
    private void pushDrains() {
        for (BlockPos drain : formed.drains()) {
            if (!(level.getBlockEntity(drain) instanceof ForgeDrainBlockEntity entity) || !entity.open()) {
                continue;
            }
            int budget = DRAIN_RATE;
            for (IFluidHandler target : entity.targets()) {
                if (bottom().isEmpty() || budget <= 0) {
                    break;
                }
                int filled = target.fill(bottom().copyWithAmount(Math.min(budget, bottom().getAmount())), IFluidHandler.FluidAction.EXECUTE);
                drainBottom(filled, IFluidHandler.FluidAction.EXECUTE);
                budget -= filled;
            }
        }
    }

    /** Quantite d'un liquide (ou gaz) dans la forge. */
    private int amount(PikoFluid fluid) {
        return amount(PikoFluids.get(fluid).source().get());
    }

    /** Quantite d'un liquide quelconque (celui d'un addon compris), lu comme sa source. */
    private int amount(net.minecraft.world.level.material.Fluid fluid) {
        return fluids.stream().filter(stack -> stack.getFluid().isSame(fluid)).mapToInt(FluidStack::getAmount).sum();
    }

    private int take(PikoFluid fluid, int amount) {
        return take(PikoFluids.get(fluid).source().get(), amount);
    }

    /** Retire jusqu'a {@code amount} mB d'un liquide ; renvoie ce qui a ete retire. */
    private int take(net.minecraft.world.level.material.Fluid fluid, int amount) {
        int taken = 0;
        for (int i = 0; i < fluids.size() && taken < amount; i++) {
            FluidStack stack = fluids.get(i);
            if (stack.getFluid().isSame(fluid)) {
                int part = Math.min(stack.getAmount(), amount - taken);
                stack.shrink(part);
                taken += part;
            }
        }
        fluids.removeIf(FluidStack::isEmpty);
        dirty |= taken > 0;
        return taken;
    }

    private void add(FluidStack stack) {
        for (FluidStack existing : fluids) {
            if (FluidStack.isSameFluidSameComponents(existing, stack)) {
                existing.grow(stack.getAmount());
                dirty = true;
                return;
            }
        }
        fluids.add(stack.copy());
        dirty = true;
    }

    /** Verse un liquide dans la forge (drain) ; limite par la contenance, et par {@link #PLASMA_LIMIT} pour le plasma. */
    public int fill(FluidStack resource, IFluidHandler.FluidAction action) {
        int accepted = Math.min(resource.getAmount(), capacity() - stored());
        if (PikoFluids.of(resource) == PikoFluid.STELLAR_PLASMA) {
            accepted = Math.min(accepted, PLASMA_LIMIT - amount(PikoFluid.STELLAR_PLASMA));
        }
        if (accepted > 0 && action.execute()) {
            add(resource.copyWithAmount(accepted));
        }
        return Math.max(0, accepted);
    }

    /** Retire de la couche que sortent les drains (voir {@link #bottom()}). */
    public FluidStack drainBottom(int amount, IFluidHandler.FluidAction action) {
        int index = outlet();
        if (index < 0 || amount <= 0) {
            return FluidStack.EMPTY;
        }
        FluidStack bottom = fluids.get(index);
        FluidStack drained = bottom.copyWithAmount(Math.min(amount, bottom.getAmount()));
        if (action.execute()) {
            bottom.shrink(drained.getAmount());
            fluids.removeIf(FluidStack::isEmpty);
            dirty = true;
        }
        return drained;
    }

    /** Clic sur une couche dans l'interface : elle passe en bas (c'est elle que les drains sortent). */
    public void moveToBottom(int index) {
        if (index > 0 && index < fluids.size()) {
            fluids.addFirst(fluids.remove(index));
            dirty = true;
        }
    }

    /** Maj + clic sur une couche dans l'interface : elle est purgee (perdue). Debloque une forge pleine d'une couche inutile. */
    public boolean purge(int index) {
        if (index < 0 || index >= fluids.size()) {
            return false;
        }
        fluids.remove(index);
        dirty = true;
        return true;
    }

    /** Pour les tests et le tuto : ajoute directement du metal fondu. */
    public void addFluid(FluidStack stack) {
        add(stack);
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < SLOTS; slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(slot));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        ListTag list = new ListTag();
        for (FluidStack stack : fluids) {
            list.add(stack.save(registries));
        }
        tag.put("fluids", list);
        tag.putInt("temperature", temperature);
        if (formed != null) {
            tag.putLong("interior", formed.interiorMin().asLong());
            tag.putInt("height", formed.height());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.deserializeNBT(registries, tag.getCompound("items"));
        fluids.clear();
        for (Tag entry : tag.getList("fluids", Tag.TAG_COMPOUND)) {
            FluidStack.parse(registries, entry).ifPresent(fluids::add);
        }
        temperature = tag.getInt("temperature");
        clientHeight = tag.getInt("height");
        clientInterior = tag.contains("interior") ? BlockPos.of(tag.getLong("interior")) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (FluidStack stack : fluids) {
            list.add(stack.save(registries));
        }
        tag.put("fluids", list);
        tag.putInt("temperature", temperature);
        if (formed != null) {
            tag.putLong("interior", formed.interiorMin().asLong());
            tag.putInt("height", formed.height());
        }
        tag.put("items", items.serializeNBT(registries));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Le rendu des couches deborde du bloc : boite qui couvre toute la forge. */
    public AABB renderBox() {
        BlockPos min = interiorMin();
        if (min == null) {
            return new AABB(worldPosition);
        }
        return new AABB(min.getX() - 1, min.getY() - 1, min.getZ() - 1, min.getX() + 4, min.getY() + height() + 1, min.getZ() + 4);
    }
}

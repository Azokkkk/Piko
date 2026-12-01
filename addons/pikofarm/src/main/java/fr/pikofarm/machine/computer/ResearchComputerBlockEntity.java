package fr.pikofarm.machine.computer;

import fr.piko.api.menu.MenuButtonHost;
import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.NetworkStorage;
import fr.piko.api.storage.PikoNetworkRoles;
import fr.piko.api.storage.ResourceStorageHost;
import fr.piko.api.storage.ResourceStore;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import fr.pikofarm.machine.FarmNetwork;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlockEntities;
import fr.pikofarm.registry.FarmComponents;
import fr.pikofarm.registry.FarmKinds;
import fr.pikofarm.registry.FarmRoles;
import fr.pikofarm.research.ResearchDiskItem;
import fr.pikofarm.research.ResearchNode;
import fr.pikofarm.research.ResearchState;
import fr.pikofarm.research.ResearchTree;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * L'ordinateur de recherche : un bloc du reseau qui tient le disque de recherche et les donnees, et mene une recherche a la
 * fois, 600 ticks a 50 FE/t. Les objets deposes sont pris au depart : consommes, ou gardes puis rendus a la fin.
 */
public class ResearchComputerBlockEntity extends FarmMachineBlockEntity implements NetworkMember, ResourceStorageHost, MenuButtonHost {
    public static final int DISK = 0;
    public static final int DEPOSITS = 3;
    public static final int CAPACITY = 40_000;
    private static final Set<ResourceKey<NetworkRole>> ROLES = Set.of(FarmRoles.RESEARCH_COMPUTER.getKey(), PikoNetworkRoles.RESOURCE_STORAGE);

    private final ResearchDataStore data = new ResearchDataStore(this::setChanged);
    private final List<ItemStack> held = new ArrayList<>();
    /** Les objets consommes par la recherche en cours : ils ressortent si l'ordinateur est casse avant la fin. */
    private final List<ItemStack> paid = new ArrayList<>();
    @Nullable
    private String current;
    private int progress;
    @Nullable
    private UUID starter;

    private int viewData;
    private int viewKnown = 1;

    public ResearchComputerBlockEntity(BlockPos pos, BlockState state) {
        super(FarmBlockEntities.RESEARCH_COMPUTER.get(), pos, state, 1 + DEPOSITS, CAPACITY, ResearchNode.ENERGY * 4);
    }

    // --- le reseau ---

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return ROLES;
    }

    @Override
    public List<ResourceStore<?>> resourceStores() {
        return List.of(data);
    }

    /** Le noeud en cours de recherche, ou null. */
    @Nullable
    public String currentResearch() {
        return current;
    }

    public ResearchDataStore dataStore() {
        return data;
    }

    /** Ce que garde le disque pose ; rien sans disque. */
    public ResearchState diskState() {
        ItemStack disk = items.getStackInSlot(DISK);
        return disk.getItem() instanceof ResearchDiskItem ? ResearchDiskItem.state(disk) : ResearchState.NONE;
    }

    public boolean hasDisk() {
        return items.getStackInSlot(DISK).getItem() instanceof ResearchDiskItem;
    }

    /** Note une matiere decouverte sur le disque ; faux sans disque. */
    public boolean discover(ResourceLocation resource) {
        if (!hasDisk()) {
            return false;
        }
        writeDisk(diskState().withDiscovered(resource));
        return true;
    }

    /** Note une mutation reussie sur le disque ; faux sans disque. */
    public boolean recordMutation(ResourceLocation recipe) {
        if (!hasDisk()) {
            return false;
        }
        writeDisk(diskState().withMutation(recipe));
        return true;
    }

    private void writeDisk(ResearchState state) {
        ItemStack disk = items.getStackInSlot(DISK).copy();
        disk.set(FarmComponents.RESEARCH.get(), state);
        items.setStackInSlot(DISK, disk);
    }

    // --- les cases ---

    @Override
    protected boolean isInputSlot(int slot) {
        return slot > DISK && slot <= DEPOSITS;
    }

    @Override
    protected boolean isOutputSlot(int slot) {
        return false;
    }

    @Override
    protected boolean isItemValid(int slot, ItemStack stack) {
        return slot == DISK ? stack.getItem() instanceof ResearchDiskItem : isInputSlot(slot);
    }

    // --- la recherche ---

    @Nullable
    public String current() {
        return current;
    }

    /** Lance un noeud ; rend la raison du refus, vide si la recherche demarre. Rien n'est pris en cas de refus. */
    public Optional<Component> start(String id) {
        return start(id, null);
    }

    public Optional<Component> start(String id, @Nullable Player player) {
        try {
            Optional<ResearchNode> found = ResearchTree.node(id);
            if (found.isEmpty()) {
                return refuse("unknown");
            }
            ResearchNode node = found.get();
            if (!hasDisk()) {
                return refuse("no_disk");
            }
            if (current != null) {
                return refuse("busy");
            }
            if (FarmNetwork.researching(level, worldPosition, node.id(), this)) {
                return refuse("elsewhere");
            }
            ResearchState known = diskState().union(FarmNetwork.research(level, worldPosition));
            if (known.has(node.id())) {
                return refuse("done");
            }
            for (String parent : node.parents()) {
                if (!known.has(parent)) {
                    return Optional.of(Component.translatable("research.pikofarm.refused.parent", Component.translatable("research.pikofarm." + parent)));
                }
            }
            if (takeData(node.dataCost(), true) < node.dataCost()) {
                return Optional.of(Component.translatable("research.pikofarm.refused.data", node.dataCost()));
            }
            if (!hasItems(node.items())) {
                return refuse("items");
            }
            takeData(node.dataCost(), false);
            takeItems(node);
            current = node.id();
            progress = 0;
            starter = player == null ? null : player.getUUID();
            setChanged();
            return Optional.empty();
        } catch (RuntimeException e) {
            PikoFarm.LOGGER.warn("PikoFarm : recherche {} non lancee", id, e);
            return refuse("error");
        }
    }

    private static Optional<Component> refuse(String why) {
        return Optional.of(Component.translatable("research.pikofarm.refused." + why));
    }

    /** Les donnees du reseau voisin, ou les siennes sans reseau. */
    private long takeData(long amount, boolean simulate) {
        if (amount <= 0) {
            return 0;
        }
        Optional<NetworkStorage> network = FarmNetwork.find(level, worldPosition);
        if (network.isPresent()) {
            return network.get().extractResource(FarmKinds.RESEARCH_DATA.get(), Unit.INSTANCE, amount, simulate);
        }
        return data.extract(Unit.INSTANCE, amount, simulate);
    }

    private boolean hasItems(List<SizedIngredient> wanted) {
        for (SizedIngredient ingredient : wanted) {
            int count = 0;
            for (int slot = 1; slot <= DEPOSITS; slot++) {
                ItemStack stack = items.getStackInSlot(slot);
                if (ingredient.ingredient().test(stack)) {
                    count += stack.getCount();
                }
            }
            if (count < ingredient.count()) {
                return false;
            }
        }
        return true;
    }

    private void takeItems(ResearchNode node) {
        for (SizedIngredient ingredient : node.items()) {
            int left = ingredient.count();
            for (int slot = 1; slot <= DEPOSITS && left > 0; slot++) {
                ItemStack stack = items.getStackInSlot(slot);
                if (ingredient.ingredient().test(stack)) {
                    ItemStack taken = items.extractItem(slot, left, false);
                    left -= taken.getCount();
                    if (!node.consumesItems()) {
                        held.add(taken);
                    } else if (!taken.isEmpty()) {
                        paid.add(taken);
                    }
                }
            }
        }
    }

    @Override
    protected void work() {
        if (level != null && level.getGameTime() % 20 == 0) {
            refreshView();
        }
        if (current == null || !hasDisk() || energy.getEnergyStored() < ResearchNode.ENERGY) {
            setLit(false);
            return;
        }
        energy.forceExtract(ResearchNode.ENERGY);
        progress++;
        if (progress >= ResearchNode.TICKS) {
            finish();
        }
        setLit(current != null);
        setChanged();
    }

    private void finish() {
        String done = current;
        writeDisk(diskState().withNode(done));
        current = null;
        progress = 0;
        paid.clear();
        giveBack();
        FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.FIRST_RESEARCH, starter);
        if (ResearchTree.MATTER_SYNTHESIS.equals(done)) {
            FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.RANK_TWO, starter);
        }
        if (ResearchTree.QUANTUM_RESEARCH.equals(done)) {
            FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.RANK_THREE, starter);
        }
        if (ResearchTree.PIKO_TECHNOLOGY.equals(done)) {
            FarmAdvancements.awardNear(level, worldPosition, FarmAdvancements.PIKO_TECHNOLOGY, starter);
        }
        starter = null;
    }

    /** Les objets gardes reviennent dans les cases de depot, ou au sol s'il n'y a pas la place. */
    private void giveBack() {
        for (ItemStack stack : held) {
            ItemStack left = stack;
            for (int slot = 1; slot <= DEPOSITS && !left.isEmpty(); slot++) {
                left = items.insertItem(slot, left, false);
            }
            if (!left.isEmpty() && level != null) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, left);
            }
        }
        held.clear();
    }

    @Override
    public boolean menuButton(Player player, int id) {
        List<ResearchNode> nodes = ResearchTree.nodes();
        if (id < 0 || id >= nodes.size()) {
            return false;
        }
        start(nodes.get(id).id(), player).ifPresent(reason -> player.displayClientMessage(reason, true));
        return true;
    }

    @Override
    protected int progress() {
        return progress;
    }

    @Override
    protected int maxProgress() {
        return current == null ? 0 : ResearchNode.TICKS;
    }

    @Override
    protected int energyPerTick() {
        return current == null ? 0 : ResearchNode.ENERGY;
    }

    /** Ce que l'ecran montre et que le client ne peut pas calculer : les donnees disponibles et les recherches connues du reseau. */
    private void refreshView() {
        try {
            viewData = (int) Math.min(Integer.MAX_VALUE, takeData(Integer.MAX_VALUE, true));
            ResearchState known = diskState().union(FarmNetwork.research(level, worldPosition));
            int bits = 0;
            List<ResearchNode> nodes = ResearchTree.nodes();
            for (int i = 0; i < nodes.size() && i < 31; i++) {
                if (known.has(nodes.get(i).id())) {
                    bits |= 1 << i;
                }
            }
            viewKnown = bits;
        } catch (RuntimeException e) {
            PikoFarm.LOGGER.debug("PikoFarm : vue de l'ordinateur de recherche non relue", e);
        }
    }

    @Override
    public int guiValue(net.minecraft.core.Holder<fr.piko.api.menu.GuiValueType> value) {
        if (value.is(fr.pikofarm.registry.FarmGuiValues.RESEARCH_DATA.getKey())) {
            return viewData;
        }
        if (value.is(fr.pikofarm.registry.FarmGuiValues.RESEARCH_KNOWN.getKey())) {
            return viewKnown;
        }
        if (value.is(fr.pikofarm.registry.FarmGuiValues.RESEARCH_CURRENT.getKey())) {
            return currentIndex() + 1;
        }
        return super.guiValue(value);
    }

    /** Le numero du noeud en cours (son bouton), -1 sans recherche ; pour l'ecran. */
    public int currentIndex() {
        return current == null ? -1 : ResearchTree.index(current);
    }

    // --- la sauvegarde ---

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("data", data.used());
        if (current != null) {
            tag.putString("current", current);
            tag.putInt("progress", progress);
        }
        if (starter != null) {
            tag.putUUID("starter", starter);
        }
        if (!held.isEmpty()) {
            tag.put("held", ItemStack.OPTIONAL_CODEC.listOf().encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), held)
                    .result().orElseThrow());
        }
        if (!paid.isEmpty()) {
            ItemStack.OPTIONAL_CODEC.listOf().encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), paid).result()
                    .ifPresent(list -> tag.put("paid", list));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        data.load(tag.getLong("data"));
        current = tag.contains("current", Tag.TAG_STRING) && ResearchTree.node(tag.getString("current")).isPresent()
                ? tag.getString("current") : null;
        progress = tag.getInt("progress");
        starter = tag.hasUUID("starter") ? tag.getUUID("starter") : null;
        held.clear();
        if (tag.contains("held")) {
            ItemStack.OPTIONAL_CODEC.listOf().parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("held"))
                    .result().ifPresent(list -> list.stream().filter(s -> !s.isEmpty()).forEach(held::add));
        }
        paid.clear();
        if (tag.contains("paid")) {
            ItemStack.OPTIONAL_CODEC.listOf().parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("paid"))
                    .result().ifPresent(list -> list.stream().filter(s -> !s.isEmpty()).forEach(paid::add));
        }
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        // les donnees payees pour une recherche inachevee suivent l'objet : casser l'ordinateur ne les perd pas
        long refund = current == null ? 0 : ResearchTree.node(current).map(ResearchNode::dataCost).orElse(0);
        long kept = Math.min(ResearchDataStore.CAPACITY, data.used() + refund);
        if (kept > 0) {
            components.set(FarmComponents.RESEARCH_DATA.get(), kept);
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Long stored = input.get(FarmComponents.RESEARCH_DATA.get());
        if (stored != null) {
            data.load(stored);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("data");
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        super.dropContents(level, pos);
        held.forEach(stack -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack));
        held.clear();
        // casse en pleine recherche : ses objets consommes ressortent (ses donnees reviennent dans l'objet, collectImplicitComponents)
        paid.forEach(stack -> Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack));
        paid.clear();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ResearchComputerMenu(id, inventory, this);
    }
}

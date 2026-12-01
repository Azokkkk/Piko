package fr.piko.reactor;

import fr.piko.PikoConfig;
import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.machine.AutomationItemHandler;
import fr.piko.machine.MachineItemHandler;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoDataComponents;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**
 * Reacteur Stellaire : un cube creux de 3 a 9 de cote. Avec n = cote - 2, il produit base x n² FE/t (100 000 par defaut) et une
 * cellule dure arrondi(2 400 / (n + 3)) ticks ; une cellule au deuterium donne x1,5 pendant deux fois plus longtemps. Les combustibles
 * viennent du registre piko:reactor_fuel (ceux des addons compris, voir {@link ReactorMath}). Sa reserve tient 10 s de production.
 * L'energie sort, sans limite, par la facade du controleur et par les ports de la coque. Une cellule ne s'use que de ce qu'on prend :
 * l'energie, ou la vapeur des ports thermiques (la plus demandee des deux) ; prise a moitie, elle dure deux fois plus longtemps.
 * Reserve pleine et rien a donner, le reacteur est en veille et garde sa cellule ; une demande (de la place, un port) la rallume.
 */
public class ReactorControllerBlockEntity extends PoweredBlockEntity implements MachineGuiHost, fr.piko.api.reactor.ReactorView,
        fr.piko.api.menu.MenuButtonHost {
    /** Reserve de depart (un 3x3x3 a la base par defaut) ; elle suit ensuite la taille du reacteur. */
    public static final int CAPACITY = 20_000_000;
    /** Duree d'une cellule dans un 3x3x3. */
    public static final int TICKS_PER_CELL = ReactorMath.TICKS_PER_CELL;
    /** Reserve : 10 s de production. */
    public static final int RESERVE_TICKS = 200;
    /** Verification d'un reacteur forme ; un incomplet se verifie toutes les 20 ticks, comme un forme dont la coque a change. */
    public static final int FORMED_CHECK_TICKS = 100;
    /** Le controleur reste allume 1 s apres sa derniere energie donnee : un consommateur qui tire par a-coups ne le fait pas clignoter. */
    public static final int LIT_IDLE_TICKS = 20;
    public static final int FORMED = 1;
    public static final int INCOMPLETE = 2;
    private static final MachineLayout LAYOUT = new MachineLayout(
            List.of(SlotSpec.fuel(0, 80, 44)), MachineLayout.Progress.FLAME, 81, 25, false);

    private final MachineItemHandler fuel;
    private final IItemHandler automation;
    private ReactorScan scan = ReactorScan.NONE;
    private boolean measured;
    /** Un bloc de la coque a change : verification au prochain multiple de 20 ticks. */
    private boolean dirty;
    private int burnTime;
    /** La part de tick de cellule deja usee (energie prise / production, voir {@link #wear}). */
    private double burnPart;
    /** Le tick de la derniere usure, et la part deja usee pendant ce tick (energie et vapeur : la plus grande des deux compte). */
    private long wearTick = -1;
    private double tickWear;
    /** Dernier tick ou un port a demande (vapeur, plasma), et ou de la vapeur a ete donnee ; ticks sans rien donner (voir LIT). */
    private long demanded = -100;
    private long steamGranted = -100;
    private int idleTicks = LIT_IDLE_TICKS;
    /**
     * L'identifiant du combustible de la cellule en cours (ou de la derniere), garde en texte : un combustible inconnu (addon retire) est
     * reecrit tel quel et brule a x1. Null : jamais charge (x1, comme la cellule de fusion).
     */
    @Nullable
    private String fuelId;
    /** Ticks de pause restants, poses par un addon (ReactorTickEvent#pause) : rien ne brule. */
    private int pause;
    /** Les FE du dernier tick (apres les ecouteurs de ReactorTickEvent), pour l'ecran. */
    private int generation;
    /** Les valeurs d'ecran d'addon du dernier tick (ReactorTickEvent#setScreenValue). */
    private java.util.Map<net.minecraft.resources.ResourceKey<fr.piko.api.menu.GuiValueType>, Integer> addonValues = java.util.Map.of();
    /** Vapeur deja donnee aux ports thermiques pendant ce tick (voir {@link #claimSteam}). */
    private long steamTick = -1;
    private int steamGiven;
    /** Cote client : la boite du reacteur forme (coque comprise), pour les particules ; null s'il n'est pas forme. */
    @Nullable
    private BlockPos boxMin, boxMax;

    public ReactorControllerBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.REACTOR_CONTROLLER.get(), pos, state, CAPACITY, 0, Integer.MAX_VALUE);
        this.fuel = new MachineItemHandler(1, (slot, stack) -> fr.piko.api.reactor.ReactorFuel.of(stack).isPresent(), slot -> 64,
                slot -> setChanged());
        this.automation = new AutomationItemHandler(fuel, slot -> true, slot -> false);
    }

    public IItemHandler automationItems() {
        return automation;
    }

    public boolean isFormed() {
        return scan.formed();
    }

    /** Cote du cube (3 a 9), ou 0 si le reacteur n'est pas forme. */
    public int side() {
        return scan.formed() ? scan.side() : 0;
    }

    /** Derniere mesure : forme, ou le premier defaut trouve et sa position. */
    public ReactorScan lastScan() {
        return scan;
    }

    /** Les positions des pieces de coque d'addon de ce genre (piko:reactor_modifier), dans l'ordre de la mesure ; vide s'il n'est pas forme. */
    public List<BlockPos> modifierPositions(net.minecraft.resources.ResourceKey<fr.piko.api.reactor.ReactorModifier> modifier) {
        return scan.formed() ? scan.modifiers().getOrDefault(modifier, List.of()) : List.of();
    }

    /** Le nombre de pieces de coque d'addon de ce genre dans le reacteur forme. */
    public int modifierCount(net.minecraft.resources.ResourceKey<fr.piko.api.reactor.ReactorModifier> modifier) {
        return modifierPositions(modifier).size();
    }

    /** La position est dans le cube du reacteur forme, coque comprise. */
    public boolean contains(BlockPos pos) {
        return scan.contains(pos);
    }

    /** Cote de la chambre (1 a 7) ; 1 quand le reacteur n'est pas forme. */
    private int chamber() {
        return Math.max(1, side() - 2);
    }

    /**
     * Il brule une cellule en ce moment : une cellule chargee, pas en pause, et quelqu'un pour prendre (de la place dans la reserve, ou
     * de la vapeur donnee a ce tick ou au precedent). Reserve pleine et rien a donner, il est en veille.
     */
    @Override
    public boolean isRunning() {
        return cellLoaded() && (energy.getSpace() > 0 || recent(steamGranted));
    }

    /** Une cellule est chargee et le reacteur n'est pas en pause : les ports y prennent vapeur et plasma, meme reserve pleine. */
    boolean cellLoaded() {
        return isFormed() && burnTime > 0 && pause <= 0;
    }

    /** Un port veut travailler (vapeur, plasma) : une cellule s'allume au prochain tick, meme reserve pleine. */
    void demand() {
        demanded = level.getGameTime();
    }

    /** Ce tick ou le precedent (les ports tournent avant ou apres le controleur). */
    private boolean recent(long tick) {
        return level != null && level.getGameTime() - tick <= 1;
    }

    @Override
    public Level level() {
        return level;
    }

    @Override
    public BlockPos pos() {
        return worldPosition;
    }

    @Override
    public net.minecraft.world.item.ItemStack loadedFuel() {
        return fuel.getStackInSlot(0).copy();
    }

    @Override
    public long baseProduction() {
        return rate();
    }

    /** Un bouton d'addon (a partir de 1000) : l'evenement ReactorButtonEvent le porte aux addons. */
    @Override
    public boolean menuButton(net.minecraft.world.entity.player.Player player, int id) {
        if (id < fr.piko.api.reactor.ReactorButtonEvent.FIRST_ADDON_ID || level == null || level.isClientSide) {
            return false;
        }
        return net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new fr.piko.api.reactor.ReactorButtonEvent(this, player, id)).isHandled();
    }

    /** Le combustible de la cellule en cours (ou de la derniere), s'il est connu du registre. */
    @Nullable
    private net.minecraft.core.Holder<fr.piko.api.reactor.ReactorFuel> knownFuel() {
        net.minecraft.resources.ResourceLocation id = fuelId == null ? null : net.minecraft.resources.ResourceLocation.tryParse(fuelId);
        return id == null ? null : fr.piko.api.PikoRegistries.REACTOR_FUELS.getHolder(id).orElse(null);
    }

    /** Les multiplicateurs de la cellule en cours : ceux de son combustible, x1 s'il est inconnu ou absent. */
    private fr.piko.api.reactor.ReactorFuel fuel() {
        var known = knownFuel();
        return known == null ? ReactorMath.BASE : known.value();
    }

    /** Le combustible qui brule en ce moment, s'il est connu du registre ; null sinon. */
    @Nullable
    public net.minecraft.core.Holder<fr.piko.api.reactor.ReactorFuel> burningFuel() {
        return isRunning() ? knownFuel() : null;
    }

    private long production(fr.piko.api.reactor.ReactorFuel withFuel) {
        return ReactorMath.production(PikoConfig.REACTOR_BASE_FE_PER_TICK.get(), chamber(), withFuel);
    }

    /** FE par tick : base x n² x energie du combustible ; 0 si le reacteur n'est pas forme. */
    public int rate() {
        return isFormed() ? (int) Math.min(Integer.MAX_VALUE, production(fuel())) : 0;
    }

    /** Energie d'une cellule (la cellule en cours) : production x duree. */
    public long cellEnergy() {
        return (long) rate() * cellTicks();
    }

    /** Duree de la cellule en cours (voir {@link ReactorMath#cellTicks}). */
    public int cellTicks() {
        return ReactorMath.cellTicks(chamber(), fuel());
    }

    public Direction facing() {
        return getBlockState().getValue(MachineBlock.FACING);
    }

    /**
     * Un port thermique demande {@code wanted} mB de vapeur ; la chaleur du reacteur n'en fait que
     * {@link ThermalPortBlockEntity#STEAM_PER_TICK} x n² par tick (x vapeur du combustible qui brule, x1,5 au deuterium), partages entre tous
     * ses ports, et seulement avec une cellule chargee. La cellule s'use de la part prise (la moitie de la vapeur, un demi-tick) ; la
     * demande allume la cellule suivante, meme reserve pleine. Renvoie ce qui est accorde.
     */
    public int claimSteam(int wanted) {
        long now = level.getGameTime();
        if (now != steamTick) {
            steamTick = now;
            steamGiven = 0;
        }
        if (wanted > 0) {
            demanded = now;
        }
        if (!cellLoaded()) {
            return 0;
        }
        int budget = ReactorMath.steam(ThermalPortBlockEntity.STEAM_PER_TICK * chamber() * chamber(), fuel());
        int granted = Math.max(0, Math.min(wanted, budget - steamGiven));
        if (granted > 0) {
            steamGiven += granted;
            steamGranted = now;
            wearTo(now, (double) steamGiven / budget);
            setChanged();
        }
        return granted;
    }

    /** Un bloc de la coque a change (voir {@link ReactorRegistry}). */
    void markDirty() {
        dirty = true;
    }

    /** Reserve : 10 s de production de la cellule de fusion ; jamais moins que l'energie deja stockee. */
    private int reserve() {
        return (int) Math.min(Integer.MAX_VALUE, Math.max(production(ReactorMath.BASE) * RESERVE_TICKS, energy.getEnergyStored()));
    }

    /**
     * Mesure le cube. Une case non chargee ne conclut rien : l'etat precedent reste. Forme, le reacteur s'inscrit au registre du niveau,
     * ajuste sa reserve et donne son adresse aux ports de sa coque.
     */
    private void measure() {
        ReactorScan result = ReactorStructure.scan(level, worldPosition, facing());
        measured = true;
        dirty = false;
        if (result.result() == ReactorScan.Result.UNLOADED) {
            return;
        }
        boolean changed = !result.equals(scan);
        scan = result;
        if (scan.formed()) {
            ReactorRegistry.put(level, worldPosition, scan);
            energy.resize(reserve(), 0);
            for (BlockPos pos : scan.ports()) {
                if (level.getBlockEntity(pos) instanceof ReactorLinked port) {
                    port.linkReactor(worldPosition);
                }
            }
        } else {
            ReactorRegistry.remove(level, worldPosition);
        }
        if (changed) {
            setChanged();
            // la boite change : le client la recoit pour ses particules
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Cote client : la boite du reacteur (coque comprise), ou null. */
    @Nullable
    public BlockPos boxMin() {
        return boxMin;
    }

    @Nullable
    public BlockPos boxMax() {
        return boxMax;
    }

    @Override
    public void serverTick() {
        long now = level.getGameTime();
        boolean due = isFormed() ? now % FORMED_CHECK_TICKS == 0 || (dirty && now % 20 == 0) : now % 20 == 0;
        if (!measured || due) {
            measure();
        }
        if (pause > 0) {
            pause--;
        }
        // une cellule s'allume quand on peut prendre : de la place dans la reserve, ou un port qui demande
        if (isFormed() && pause <= 0 && burnTime <= 0 && (energy.getSpace() > 0 || recent(demanded)) && !fuel.getStackInSlot(0).isEmpty()) {
            fuelId = fr.piko.api.reactor.ReactorFuel.of(fuel.getStackInSlot(0)).flatMap(net.minecraft.core.Holder::unwrapKey)
                    .map(key -> key.location().toString()).orElse(null);
            fuel.extractItem(0, 1, false);
            burnTime = cellTicks();
            burnPart = 0;
        }
        long production = isRunning() ? rate() : 0;
        if (isFormed()) {
            // les addons lisent le reacteur et changent ce tick (production, valeurs d'ecran, cellule perdue, pause)
            var event = net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new fr.piko.api.reactor.ReactorTickEvent(this, production));
            production = event.production();
            if (event.cellLost() && burnTime > 0) {
                burnTime = 0;
                burnPart = 0;
                setChanged();
            }
            if (event.pauseTicks() > pause) {
                pause = event.pauseTicks();
                setChanged();
            }
            addonValues = java.util.Map.copyOf(event.screenValues());
        } else {
            addonValues = java.util.Map.of();
        }
        boolean running = isRunning();
        generation = running ? fr.piko.api.reactor.ReactorTickEvent.clamp(production) : 0;
        if (running) {
            int taken = energy.forceInsert(generation);
            // une production nulle ou negative (posee par un addon) use un tick entier, comme avant
            wearTo(now, generation <= 0 ? 1 : (double) taken / generation);
            setChanged();
        }
        idleTicks = running ? 0 : Math.min(idleTicks + 1, LIT_IDLE_TICKS);
        boolean lit = cellLoaded() && idleTicks < LIT_IDLE_TICKS;
        fr.piko.energy.EnergyHelper.pushToNeighbors(level, worldPosition, energy, Integer.MAX_VALUE, List.of(facing()));
        BlockState state = getBlockState();
        if (state.getValue(MachineBlock.LIT) != lit) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Use la cellule jusqu'a la part {@code share} (0 a 1) de ce tick : toute la production prise, un tick ; la moitie, un demi-tick.
     * L'energie et la vapeur du meme tick ne s'ajoutent pas : la plus grande des deux parts compte.
     */
    private void wearTo(long now, double share) {
        if (now != wearTick) {
            wearTick = now;
            tickWear = 0;
        }
        if (share <= tickWear) {
            return;
        }
        burnPart += share - tickWear;
        tickWear = share;
        int whole = (int) burnPart;
        burnTime = Math.max(0, burnTime - whole);
        burnPart -= whole;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) {
            ReactorRegistry.remove(level, worldPosition);
        }
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), fuel.getStackInSlot(0));
    }

    @Override
    public IItemHandlerModifiable guiItems() {
        return fuel;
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
            case BURN -> burnTime;
            case MAX_BURN -> cellTicks();
            case GENERATION -> generation;
            case MULTIBLOCK -> isFormed() ? FORMED : INCOMPLETE;
            case REACTOR_SIZE -> side();
            case REACTOR_PROBLEM -> isFormed() ? 0 : scan.result().ordinal();
            case PROBLEM_X -> scan.problem() == null ? 0 : scan.problem().getX();
            case PROBLEM_Y -> scan.problem() == null ? 0 : scan.problem().getY();
            case PROBLEM_Z -> scan.problem() == null ? 0 : scan.problem().getZ();
            case CELL_KFE -> (int) Math.min(Integer.MAX_VALUE, cellEnergy() / 1000);
            case REACTOR_FUEL -> {
                var burning = burningFuel();
                yield burning == null ? 0 : fr.piko.api.PikoRegistries.REACTOR_FUELS.getId(burning.value()) + 1;
            }
            default -> 0;
        };
    }

    /** Les valeurs de Piko, puis celles qu'un addon a posees au dernier tick (0 pour une valeur que personne ne pose). */
    @Override
    public int guiValue(net.minecraft.core.Holder<fr.piko.api.menu.GuiValueType> value) {
        Integer addon = value.unwrapKey().map(addonValues::get).orElse(null);
        return addon != null ? addon : MachineGuiHost.super.guiValue(value);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("fuel", fuel.serializeNBT(registries));
        tag.putInt("burn", burnTime);
        if (burnPart > 0) {
            tag.putDouble("burn_part", burnPart);
        }
        if (pause > 0) {
            tag.putInt("pause", pause);
        }
        // « fuel » reste la case (comme avant l'API A5) : le combustible qui brule a sa propre cle
        if (fuelId != null) {
            tag.putString("burning_fuel", fuelId);
            // l'ancien drapeau, pour un retour a un jar d'avant l'API A5
            tag.putBoolean("deuterium", fr.piko.api.reactor.PikoReactorFuels.DEUTERIUM_FUSION_CELL.location().toString().equals(fuelId));
        }
        tag.putInt("capacity", energy.getMaxEnergyStored());
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        // l'energie de l'objet peut depasser les 20 MFE d'un controleur neuf (un grand reacteur deplace) : la reserve grandit d'abord
        Integer stored = input.get(PikoDataComponents.ENERGY.get());
        if (stored != null) {
            energy.resize(Math.max(energy.getMaxEnergyStored(), stored), 0);
        }
        super.applyImplicitComponents(input);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        // la reserve d'abord : l'energie sauvegardee doit y tenir (un ancien 3x3x3 n'a pas de « capacity » : 2 MFE au plus, ca tient)
        energy.resize(Math.max(CAPACITY, tag.getInt("capacity")), 0);
        super.loadAdditional(tag, registries);
        if (tag.contains("fuel", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            fuel.deserializeNBT(registries, tag.getCompound("fuel"));
        }
        burnTime = tag.getInt("burn");
        burnPart = tag.getDouble("burn_part");
        pause = tag.getInt("pause");
        if (tag.contains("burning_fuel", net.minecraft.nbt.Tag.TAG_STRING)) {
            fuelId = tag.getString("burning_fuel");
        } else if (tag.contains("deuterium")) {
            // ancien format (avant l'API A5) : le drapeau du deuterium
            fuelId = (tag.getBoolean("deuterium") ? fr.piko.api.reactor.PikoReactorFuels.DEUTERIUM_FUSION_CELL
                    : fr.piko.api.reactor.PikoReactorFuels.FUSION_CELL).location().toString();
        } else {
            fuelId = null;
        }
        // la boite ne vient que de l'etiquette de mise a jour (jamais de la sauvegarde)
        boxMin = tag.contains("box_min") ? BlockPos.of(tag.getLong("box_min")) : null;
        boxMax = tag.contains("box_max") ? BlockPos.of(tag.getLong("box_max")) : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        if (scan.formed()) {
            tag.putLong("box_min", scan.min().asLong());
            tag.putLong("box_max", scan.max().asLong());
        }
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}

package fr.piko.storage;

import fr.piko.api.storage.NetworkMember;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.PikoNetworkRoles;
import java.util.Set;
import net.minecraft.resources.ResourceKey;

import fr.piko.block.MachineBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineLayout;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoDataComponents;
import fr.piko.storage.craft.ClusterScan;
import fr.piko.storage.craft.CoreRules;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Coeur de fabrication : l'unite de calcul d'une grappe. Il garde une tache a la fois ; sa memoire est celle de toutes les memoires de
 * la grappe (lue au lancement seulement : une tache en cours continue quand la grappe change de forme, tant que le coeur existe) et
 * il lance, a chaque passage, jusqu'a 1 + coprocesseurs operations ({@link CoreRules}). Toute la logique de la tache est celle de
 * {@link CpuLogic}.
 * <p>
 * Il a une batterie (100 000 FE) qui paie la tache : {@link CoreRules#drainPerTick} FE a chaque tick tant qu'elle tourne, et 20 FE par
 * operation lancee. La tache se met en pause, et le dit ({@link #pauseReason}), quand la grappe n'est plus valide (plusieurs coeurs,
 * ou plus de 512 blocs) ou que la batterie ne paie plus rien ; elle reprend toute seule. Aucune operation ne part a credit. Il montre
 * sa tache sur les ecrans de fabrication de sa grappe, qu'il rafraichit a chaque passage tant qu'il en a une (bail des ecrans).
 * <p>
 * Son mode de selection (tout, joueurs seulement, automatismes seulement ; un bouton de son ecran le fait tourner) ne joue que dans le
 * choix automatique de l'unite ({@link CpuSelection}) : designe a la main, le coeur est pris quel que soit le mode. Il est sauvegarde
 * dans le bloc, pas dans l'objet.
 */
public class CraftingCoreBlockEntity extends PoweredBlockEntity implements CraftingCpu, MachineGuiHost, MenuButtonHost, NetworkMember {
    private static final Set<ResourceKey<NetworkRole>> NETWORK_ROLES = Set.of(PikoNetworkRoles.CRAFTING_CPU);
    /** Le bouton de l'ecran : passe au mode de selection suivant. Tout autre identifiant est ignore. */
    public static final int BUTTON_CYCLE_MODE = 0;
    private static final IItemHandlerModifiable NO_ITEMS = new ItemStackHandler(0);

    // la tache, son repartiteur et le nom : tout ce que l'unite de calcul fait d'une tache est la
    private final CpuLogic logic = new CpuLogic(this, this);
    // la grappe lue pendant ce tick : une grappe incomplete (un chunk voisin non charge) n'est pas gardee par CraftingClusters, et
    // quatre lectures par tick la reparcourraient quatre fois
    @Nullable
    private ClusterScan.Cluster cluster;
    private long clusterTime;
    private int clusterGeneration;
    // pour les tests : combien de fois la grappe a ete relue (au plus une fois par tick)
    private int clusterLookups;
    // l'etat en ligne du reseau, relu au plus une fois par passage (CpuLogic.DISPATCH_TICKS ticks) et garde pour les ticks entre deux :
    // un reseau a cheval sur un chunk non charge n'est pas mis en cache, le reparcourir a chaque tick serait du lag. Transitoire.
    private boolean networkOnline;
    private long networkOnlineAt = -CpuLogic.DISPATCH_TICKS;
    // pour les tests : combien de fois le coeur a demande au reseau s'il est en ligne
    private int onlineChecks;
    // vrai si le prelevement d'energie de ce tick a echoue : la batterie ne paie pas meme le tick en cours
    private boolean drawFailed;
    // vrai si le dernier passage a montre une tache sur les ecrans : le passage suivant sans tache les vide une fois (puis plus rien).
    // Transitoire, jamais sauvegarde : un coeur charge ne vide rien, le bail des ecrans s'en charge.
    private boolean monitorsShown;
    // les demandes que le coeur accepte quand l'unite est choisie automatiquement ; il ne suit pas l'objet du bloc
    private CpuSelection.Mode mode = CpuSelection.Mode.ANY;

    public CraftingCoreBlockEntity(BlockPos pos, BlockState state) {
        super(PikoBlockEntities.CRAFTING_CORE.get(), pos, state, CoreRules.ENERGY_CAPACITY, CoreRules.MAX_INPUT, 0);
    }

    // l'etat qu'on lui a donne date d'avant la mise a jour de FORMED par la pose du bloc
    @Override
    public void onLoad() {
        super.onLoad();
        CraftingClusters.alignState(this);
        logic.register();
    }

    // le registre retient l'unite, donc son monde : on la retire des deux facons dont elle quitte le jeu
    @Override
    public void setRemoved() {
        logic.unregister();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        logic.unregister();
    }

    /**
     * La grappe du bloc, la meme pour tout ce qui la lit pendant un tick (la pause, les coprocesseurs, la memoire, les ecrans). Elle est
     * relue au tick suivant, ou des qu'une piece est posee ou retiree ({@link CraftingClusters#generation}).
     */
    public ClusterScan.Cluster cluster() {
        Level level = getLevel();
        if (level == null) {
            return ClusterScan.Cluster.EMPTY;
        }
        long time = level.getGameTime();
        if (cluster == null || time != clusterTime || clusterGeneration != CraftingClusters.generation()) {
            cluster = CraftingClusters.cluster(level, worldPosition);
            clusterLookups++;
            clusterTime = time;
            clusterGeneration = CraftingClusters.generation();
        }
        return cluster;
    }

    /** Les relectures de la grappe depuis le chargement : pour les tests, qui verifient qu'un coeur libre n'en fait aucune. */
    public int clusterLookups() {
        return clusterLookups;
    }

    /** Les fois ou le coeur a demande au reseau s'il est en ligne depuis le chargement : pour les tests, qui verifient que ce n'est pas a chaque tick. */
    public int onlineChecks() {
        return onlineChecks;
    }

    @Override
    public int coprocessors() {
        return cluster().coprocessors();
    }

    @Override
    public boolean isCore() {
        return true;
    }

    @Override
    public CpuSelection.Mode selectionMode() {
        return mode;
    }

    /**
     * L'etat du coeur : sa grappe (plusieurs coeurs, trop grande), puis sa batterie sous le minimum qui tient un passage et lance une
     * operation ({@link CoreRules#minimumEnergy}). Un coeur sans energie reste en service : il refuse seulement les lancements.
     */
    @Override
    public CpuSelection.Health health() {
        CpuSelection.Health fromCluster = clusterHealth();
        if (fromCluster != CpuSelection.Health.OK) {
            return fromCluster;
        }
        return energy.getEnergyStored() < CoreRules.minimumEnergy(coprocessors()) ? CpuSelection.Health.NO_ENERGY : CpuSelection.Health.OK;
    }

    @Nullable
    @Override
    public Component customName() {
        return logic.customName();
    }

    @Override
    public BlockPos cpuPos() {
        return getBlockPos();
    }

    @Override
    public Component cpuName() {
        Component named = logic.customName();
        if (named != null) {
            return named;
        }
        BlockPos pos = getBlockPos();
        return Component.translatable("gui.piko.craft.cpu.core_at", pos.getX(), pos.getY(), pos.getZ());
    }

    /** La capacite de la grappe si elle est formee (un seul coeur, 512 blocs au plus), sinon 0. Lue au lancement d'une tache seulement. */
    @Override
    public long memoryCapacity() {
        ClusterScan.Cluster cluster = cluster();
        return cluster.formed() ? cluster.capacity() : 0;
    }

    @Nullable
    @Override
    public CraftingJob job() {
        return logic.job();
    }

    @Override
    public void start(CraftingJob job) {
        logic.start(job);
    }

    @Override
    public void cancel(@Nullable ServerPlayer by) {
        logic.cancel(by);
    }

    @Override
    public void memoryChanged() {
        logic.memoryChanged();
    }

    /** Pourquoi le coeur ne lance aucune operation, ou {@code null} : plusieurs coeurs, grappe trop grande, puis batterie vide. */
    @Nullable
    public Component pauseReason() {
        Component fromCluster = clusterPause();
        if (fromCluster != null) {
            return fromCluster;
        }
        if (drawFailed || CoreRules.operations(coprocessors(), energy.getEnergyStored()) == 0) {
            return Component.translatable("gui.piko.craft.reason.core_no_energy");
        }
        return null;
    }

    // ce que la grappe dit du coeur : OK si elle est valide, sinon ce qui la rend invalide
    private CpuSelection.Health clusterHealth() {
        ClusterScan.Cluster cluster = cluster();
        if (cluster.cores().size() > 1) {
            return CpuSelection.Health.MULTIPLE_CORES;
        }
        return cluster.tooBig() ? CpuSelection.Health.CLUSTER_TOO_BIG : CpuSelection.Health.OK;
    }

    // la grappe n'est pas valide : le coeur ne travaille pas, et ne prend rien a sa batterie
    @Nullable
    private Component clusterPause() {
        CpuSelection.Health health = clusterHealth();
        return health == CpuSelection.Health.OK ? null : health.reason();
    }

    @Override
    public void serverTick() {
        ServerLevel serverLevel = (ServerLevel) level;
        drawFailed = false;
        CraftingJob job = logic.job();
        if (job != null) {
            if (job.state() == CraftingJob.State.RESTITUTION) {
                logic.tick(serverLevel, 0, null); // la restitution ne demande ni energie ni grappe
            } else {
                work(serverLevel, job);
            }
        }
        if (serverLevel.getGameTime() % CpuLogic.DISPATCH_TICKS == 0) {
            updateMonitors(serverLevel);
        }
        if (serverLevel.getGameTime() % 20 == 0) {
            CounterDisks.topUp(serverLevel, worldPosition, energy); // les disques d'energie du reseau, sans cable
        }
        // l'etat se relit ici, jamais dans le constructeur : l'entite est creee apres la pose du bloc, avec un etat qui date d'avant
        BlockState state = getBlockState();
        boolean running = logic.job() != null && logic.job().state() != CraftingJob.State.RESTITUTION;
        if (state.getValue(MachineBlock.LIT) != running) {
            level.setBlock(worldPosition, state.setValue(MachineBlock.LIT, running), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Montre la tache sur les ecrans de la grappe : la cible, et ce qu'il en reste a recevoir. Cette quantite ne baisse donc qu'au retour
     * du produit final, pas au lancement d'une operation. Le coeur les rafraichit a chaque passage tant qu'il a une tache, quel que soit
     * son etat (en pause aussi), si sa grappe est formee (avec deux coeurs, aucun n'a la main sur les ecrans) : un ecran n'envoie rien
     * au client tant que sa valeur ne change pas, mais chaque passage prolonge son bail ({@link CraftingMonitorBlockEntity#LEASE_TICKS}).
     * <p>
     * Un seul passage vide les ecrans quand la tache se termine ou est annulee (ou passe en restitution). Sans tache et sans rien a vider,
     * le coeur ne regarde jamais sa grappe : un ecran qu'il n'atteint pas (sorti de la grappe, charge avec l'affichage d'avant, repris
     * d'un autre coeur) se vide par son bail, pas par lui.
     */
    private void updateMonitors(ServerLevel level) {
        CraftingJob job = logic.job();
        CraftKey key = job == null || job.state() == CraftingJob.State.RESTITUTION ? null : job.target();
        if (key == null && !monitorsShown) {
            return;
        }
        monitorsShown = key != null;
        ClusterScan.Cluster cluster = cluster();
        if (!cluster.formed()) {
            return;
        }
        long amount = key == null ? 0 : Math.max(0, job.amount() - job.memory().get(key));
        for (BlockPos pos : cluster.monitors()) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof CraftingMonitorBlockEntity monitor) {
                monitor.setDisplay(key, amount);
            }
        }
    }

    /**
     * Le reseau du coeur est-il en ligne ? Lu une fois par passage, et garde pour les ticks suivants : une coupure du reseau est vue au plus
     * {@value CpuLogic#DISPATCH_TICKS} ticks plus tard, ce qui coute au plus quelques FE.
     */
    private boolean networkOnline(ServerLevel level) {
        long time = level.getGameTime();
        if (time - networkOnlineAt >= CpuLogic.DISPATCH_TICKS) {
            networkOnlineAt = time;
            networkOnline = StorageNetworkManager.isOnline(level, worldPosition);
            onlineChecks++;
        }
        return networkOnline;
    }

    /**
     * Un tick de tache en cours. Elle coute {@link CoreRules#drainPerTick} FE a chaque tick, sauf quand la grappe est invalide, que le
     * reseau est hors ligne ({@link #networkOnline}) ou que la tache est finie : la pause ne vient pas de l'energie et ne la consomme pas.
     * Une batterie qui ne paie pas le tick le note (« sans energie ») ; sinon le passage lance au plus {@link CoreRules#operations}
     * operations, a 20 FE chacune.
     */
    private void work(ServerLevel level, CraftingJob job) {
        if (!job.finished() && clusterPause() == null && networkOnline(level)) {
            int drain = CoreRules.drainPerTick(coprocessors());
            if (energy.getEnergyStored() >= drain) {
                energy.forceExtract(drain);
            } else {
                drawFailed = true;
            }
        }
        int launched = logic.tick(level, CoreRules.operations(coprocessors(), energy.getEnergyStored()), pauseReason());
        if (launched > 0) {
            energy.forceExtract(CoreRules.ENERGY_PER_OPERATION * launched);
        }
    }

    /**
     * Un joueur va casser le bloc (appele par {@link CraftingCoreBlock}, cote serveur, avant le retrait) : la tache suit les regles de
     * {@link CpuLogic#beforePlayerBreak}, comme celle du processeur. Le coeur ne garde rien d'autre a verser.
     */
    void beforePlayerBreak(Player player, BlockState state) {
        logic.beforePlayerBreak(player, state, network -> {});
    }

    /** Le bouton de mode fait tourner le choix : tout, joueurs seulement, automatismes seulement ; un autre identifiant (forge) n'est pas le notre. */
    @Override
    public boolean menuButton(Player player, int id) {
        if (id != BUTTON_CYCLE_MODE) {
            return false;
        }
        mode = mode.next();
        setChanged();
        return true;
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
        return GuiPanel.CORE;
    }

    @Override
    public int guiValue(GuiValue value) {
        return switch (value) {
            case ENERGY -> energy.getEnergyStored();
            case MAX_ENERGY -> energy.getMaxEnergyStored();
            case CLUSTER_HEALTH -> health().ordinal();
            case CLUSTER_SIZE -> cluster().members().size();
            case CAPACITY -> (int) Math.min(Integer.MAX_VALUE, memoryCapacity());
            case COPROCESSORS -> coprocessors();
            case SELECTION_MODE -> mode.ordinal();
            default -> 0;
        };
    }

    /**
     * La memoire de la tache suit le butin ({@link PikoDataComponents#CRAFTING_MEMORY}), sauf si la regle {@code doTileDrops} est
     * coupee : le bloc fait alors tomber l'objet lui-meme, avec la memoire ({@link CpuLogic#dropLeftMemory}).
     */
    @Override
    public void dropContents(Level level, BlockPos pos) {
        logic.dropLeftMemory(level, pos);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        logic.collectComponents(components);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        logic.applyComponents(input.get(DataComponents.CUSTOM_NAME), input.get(PikoDataComponents.CRAFTING_MEMORY.get()));
    }

    // la memoire est dans le composant : la tache ne doit pas suivre l'objet une seconde fois par le NBT du bloc ; le mode de selection ne vit
    // que dans le bloc, la copie du bloc avec ses donnees ne le garde pas
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        CpuLogic.removeComponentsFromTag(tag);
        tag.remove("mode");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (mode != CpuSelection.Mode.ANY) {
            tag.putString("mode", mode.name());
        }
        logic.save(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // un nom inconnu (ecrit a la main) ou absent : tout
        mode = CpuSelection.Mode.byName(tag.getString("mode"));
        logic.load(tag, registries);
    }

    @Override
    public Set<ResourceKey<NetworkRole>> networkRoles() {
        return NETWORK_ROLES;
    }
}

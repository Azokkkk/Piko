package fr.piko.storage;

import fr.piko.api.storage.StoredItem;

import fr.piko.api.storage.StackKey;

import com.mojang.logging.LogUtils;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.MenuType;
import fr.piko.network.CraftJobsPayload;
import fr.piko.network.CraftPlanPayload;
import fr.piko.network.TerminalContentsPayload;
import fr.piko.network.TerminalItemsPayload;
import fr.piko.network.TerminalJobsPayload;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftPlan;
import fr.piko.storage.craft.CraftRateLimiter;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.PatternHolder;
import fr.piko.stellaria.StellariaAdvancements;
import io.netty.buffer.Unpooled;
import java.util.Map;
import fr.piko.registry.PikoMenus;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.LongSupplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/**
 * Menu du terminal : seul l'inventaire du joueur est un vrai slot ; le contenu du reseau est envoye
 * au client par paquet et les clics reviennent sous forme d'actions.
 */
public class TerminalMenu extends AbstractContainerMenu {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final int COLUMNS = 9;
    public static final int ROWS = 6;
    public static final int INVENTORY_Y = 140;

    public static final int EXTRACT_STACK = 0;
    public static final int EXTRACT_HALF = 1;
    public static final int EXTRACT_TO_INVENTORY = 2;
    public static final int INSERT_ALL = 3;
    public static final int INSERT_ONE = 4;
    public static final int CRAFT_MANY = 6;
    public static final int CRAFT_MANY_COUNT = 16;
    /** Boutons du panneau d'experience ({@link #clickMenuButton}) : un niveau, dix niveaux, tout prendre, deposer ses niveaux. */
    public static final int XP_TAKE_LEVEL = 100;
    public static final int XP_TAKE_TEN = 101;
    public static final int XP_TAKE_ALL = 102;
    public static final int XP_DEPOSIT = 103;
    /** Ticks entre deux envois des taches ; la cadence des plans et des lancements est celle du joueur, voir {@link CraftRateLimiter}. */
    public static final int JOBS_INTERVAL_TICKS = 10;
    /** Les problemes du terminal sans fil, a leur numero synchronise : 0 pour aucun ({@link #problemIndex}). Les nouveaux vont a la fin. */
    private static final List<String> PROBLEMS = java.util.Arrays.asList(null, "unlinked", "too_far", "empty", "other_dimension", "unloaded");

    private final BlockPos pos;
    private final Player player;
    private final Inventory inventory;
    private final int rows;
    private final int inventoryY;
    /** Ce que le client sait du reseau (cote serveur, il reste vide) : tenu par le menu pour que les paquets arrivent meme sous JEI. */
    private final TerminalView view = new TerminalView();
    /** Ou le joueur porte le terminal sans fil (case d'inventaire ou d'accessoire), fixe a l'ouverture ; null pour le terminal pose. */
    @Nullable
    private final TerminalLocator wireless;
    /**
     * La case d'inventaire qui porte le terminal sans fil, fixee a l'ouverture ; -1 pour un terminal pose ou porte en accessoire. Elle est
     * verrouillee.
     */
    private final int lockedSlot;
    /**
     * Le probleme du terminal sans fil vu du serveur ({@link #problemIndex}), donnee vanilla du menu : le client n'a pas toujours l'objet a
     * jour (la main secondaire et les accessoires ne sont pas des cases du menu, le vanilla ne les envoie pas tant qu'il est ouvert), il lit
     * donc celle-ci.
     */
    private final DataSlot problem = DataSlot.standalone();
    /**
     * D'ou se compte la portee du terminal sans fil, vu du serveur ({@link WirelessReach.Reach}) : la sorte de la source la plus proche, la
     * distance du joueur et sa portee, en blocs. Le voile « hors de portee » les montre. Une donnee de menu tient sur 16 bits : la distance
     * s'arrete a {@link Short#MAX_VALUE}.
     */
    private final DataSlot reachSource = DataSlot.standalone();
    private final DataSlot reachDistance = DataSlot.standalone();
    private final DataSlot reachRange = DataSlot.standalone();
    private int syncCooldown;
    /** Dernier prelevement d'energie du terminal sans fil (une fois par seconde, quel que soit le nombre de clics). */
    private long lastDrain = -20;
    @Nullable
    private TerminalContentsPayload lastSent;
    private fr.piko.network.TerminalResourcesPayload lastResources;
    private fr.piko.network.TerminalAddonResourcesPayload lastAddonResources;
    /** La derniere ligne des taches envoyee ({@link #sendsJobStrip}) ; {@code null} : rien n'est encore parti. */
    @Nullable
    private TerminalJobsPayload lastJobs;
    /** Objets deja envoyes au client : il ne recoit que les changements, par morceaux. */
    private final TerminalItemSync itemSync = new TerminalItemSync();
    /** Taille d'un morceau d'objets, bien sous le 1 Mio d'un paquet de mod vers le client. */
    private static final int CHUNK_BYTES = 256 * 1024;
    private static final int CHUNKS_PER_TICK = 2;
    /** L'ecran des taches est ouvert : les taches partent toutes les {@link #JOBS_INTERVAL_TICKS} ticks. */
    private boolean watchingJobs;
    private long nextJobsSend;

    public TerminalMenu(int containerId, Inventory inventory, BlockPos pos) {
        this(containerId, inventory, pos, (TerminalLocator) null);
    }

    /** Le terminal sans fil tenu dans cette main (le clic droit), ou le terminal pose si {@code hand} est null. */
    public TerminalMenu(int containerId, Inventory inventory, BlockPos pos, @Nullable InteractionHand hand) {
        this(containerId, inventory, pos, hand == null ? null : TerminalLocator.of(inventory, hand));
    }

    /** Le terminal sans fil porte en {@code wireless} (n'importe quelle case d'inventaire, ou un accessoire), ou le terminal pose si null. */
    public TerminalMenu(int containerId, Inventory inventory, BlockPos pos, @Nullable TerminalLocator wireless) {
        this(PikoMenus.TERMINAL.get(), containerId, inventory, pos, wireless, ROWS, INVENTORY_Y);
    }

    /**
     * Pour les terminaux qui ajoutent des cases (grille de fabrication) : {@code rows} lignes de grille de reseau, et l'inventaire du
     * joueur a {@code inventoryY}. Les 36 cases du joueur sont les premieres du menu.
     */
    protected TerminalMenu(MenuType<?> type, int containerId, Inventory inventory, BlockPos pos, @Nullable TerminalLocator wireless,
                           int rows, int inventoryY) {
        super(type, containerId);
        this.pos = pos;
        this.player = inventory.player;
        this.inventory = inventory;
        this.wireless = wireless;
        this.lockedSlot = wireless == null ? -1 : wireless.inventorySlot();
        this.rows = rows;
        this.inventoryY = inventoryY;
        // la case qui porte le terminal sans fil (dans les trois rangees ou dans la barre, voir lockedMenuSlot) ne se prend ni ne se remplit
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(inventorySlot(inventory, col + row * 9 + 9, 8 + col * 18, inventoryY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(inventorySlot(inventory, col, 8 + col * 18, inventoryY + 58));
        }
        addDataSlot(problem);
        addDataSlot(reachSource);
        addDataSlot(reachDistance);
        addDataSlot(reachRange);
        if (!player.level().isClientSide) {
            syncReach(); // la valeur qui part a l'ouverture
        }
    }

    /** La case de menu de la case d'inventaire {@code index} : verrouillee si elle porte le terminal sans fil de ce menu. */
    private Slot inventorySlot(Inventory inventory, int index, int x, int y) {
        return index == lockedSlot ? new LockedSlot(inventory, index, x, y) : new Slot(inventory, index, x, y);
    }

    /**
     * La case du terminal sans fil ouvert : aucun clic ne la prend ni ne la remplit (clic, Maj, Q, double clic, glisser). La touche numerique
     * ou F qui la viserait depuis une autre case est refusee par {@link #clicked}, car le {@code SWAP} vanilla ne lui demande pas son avis.
     * Dans les trois rangees, aucune touche numerique ne part d'elle (elles partent de la barre ou de la seconde main) ; celle qui la vise
     * est refusee par la case elle-meme.
     */
    private static final class LockedSlot extends Slot {
        LockedSlot(Inventory inventory, int index, int x, int y) {
            super(inventory, index, x, y);
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

    /**
     * Le {@code SWAP} vanilla (touche numerique, ou F pour la main secondaire) deplace l'objet de la case {@code button} vers la case survolee
     * sans demander l'avis de sa case d'origine : il est refuse quand {@code button} est la case verrouillee. Le reste passe au vanilla, dont
     * les autres clics respectent deja {@link Slot#mayPickup} et {@link Slot#mayPlace}.
     */
    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (clickType == ClickType.SWAP && lockedSlot >= 0 && button == lockedSlot) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    /**
     * L'objet a l'emplacement du terminal sans fil (sa case verrouillee, ou sa case d'accessoire) ; {@link ItemStack#EMPTY} pour un terminal
     * pose.
     */
    protected ItemStack held() {
        return wireless == null ? ItemStack.EMPTY : wireless.get(player);
    }

    /**
     * Ce qui coupe un terminal sans fil de son reseau, comme {@link WirelessTerminalItem#problem} (cle de message) : {@code "unlinked"} si
     * l'objet tenu n'est pas un terminal sans fil relie a la position de ce menu, sinon {@code "too_far"} ou {@code "empty"} ; {@code null} si
     * tout va bien, et toujours pour un terminal pose. Le client lit ce que le serveur voit, recu par une donnee du menu.
     */
    @Nullable
    public String wirelessProblem() {
        if (wireless == null) {
            return null;
        }
        if (player.level().isClientSide) {
            return problemOf(problem.get());
        }
        return wirelessReach().problem();
    }

    /**
     * Cote serveur, ce que le terminal sans fil atteint ({@link WirelessReach}) : {@code unlinked} si l'objet tenu n'est pas un terminal sans
     * fil relie a la position de ce menu. Un terminal pose atteint toujours son reseau.
     */
    private WirelessReach.Reach wirelessReach() {
        if (wireless == null) {
            return new WirelessReach.Reach(null, WirelessReach.Source.CONTROLLER, 0, WirelessReach.CONTROLLER_RANGE, 0);
        }
        ItemStack held = held();
        GlobalPos link = held.getItem() instanceof WirelessTerminalItem ? WirelessTerminalItem.link(held) : null;
        if (link == null || !link.pos().equals(pos)) {
            return new WirelessReach.Reach("unlinked", WirelessReach.Source.CONTROLLER, 0, WirelessReach.CONTROLLER_RANGE, 0);
        }
        return WirelessReach.of(held, player);
    }

    /** Cote serveur : le probleme et d'ou se compte la portee, dans les donnees du menu que le client lit. */
    private void syncReach() {
        WirelessReach.Reach reach = wirelessReach();
        problem.set(problemIndex(reach.problem()));
        reachSource.set(reach.source().ordinal());
        reachDistance.set(Math.min(reach.distance(), Short.MAX_VALUE));
        reachRange.set(Math.min(reach.range(), Short.MAX_VALUE));
    }

    /**
     * Ce qui dit, sous le probleme du terminal sans fil, d'ou se compte la portee ({@link WirelessReach#detail}) : la source la plus proche,
     * sa distance et sa portee pour « hors de portee » ; {@code null} sans probleme ou pour un probleme qui n'a rien a ajouter.
     */
    @Nullable
    public Component wirelessDetail() {
        if (wireless == null) {
            return null;
        }
        if (!player.level().isClientSide) {
            WirelessReach.Reach reach = wirelessReach();
            return WirelessReach.detail(reach.problem(), reach.source(), reach.distance(), reach.range());
        }
        WirelessReach.Source[] sources = WirelessReach.Source.values();
        WirelessReach.Source source = sources[Math.floorMod(reachSource.get(), sources.length)];
        return WirelessReach.detail(problemOf(problem.get()), source, reachDistance.get(), reachRange.get());
    }

    /** Le numero d'un probleme du terminal sans fil ({@link #wirelessProblem}), tel qu'il part au client : 0 pour aucun. */
    public static int problemIndex(@Nullable String problem) {
        int index = PROBLEMS.indexOf(problem);
        return index < 0 ? PROBLEMS.indexOf("unlinked") : index;
    }

    /** Le probleme d'un numero recu ({@link #problemIndex}) ; un numero inconnu se lit « non relie ». */
    @Nullable
    public static String problemOf(int index) {
        return index >= 0 && index < PROBLEMS.size() ? PROBLEMS.get(index) : "unlinked";
    }

    /** Les prochains envois partent des le tick suivant au lieu d'attendre : a appeler apres avoir change le stock du reseau. */
    protected void syncSoon() {
        syncCooldown = 0;
    }

    /**
     * La case d'inventaire qui porte le terminal sans fil de ce menu, fixee a l'ouverture : la case choisie de la barre pour la main
     * principale, {@link Inventory#SLOT_OFFHAND} pour l'autre main, n'importe quelle case de l'inventaire pour un terminal ouvert par la
     * touche, -1 pour un terminal pose ou porte en accessoire. Elle n'est jamais un ingredient.
     */
    public int lockedSlot() {
        return lockedSlot;
    }

    /**
     * La case du menu qui montre la case verrouillee : 27 a 35 pour la barre (cases 0 a 8), 0 a 26 pour les trois rangees (cases 9 a 35) ;
     * -1 si elle n'est pas dans le menu (seconde main, accessoire, terminal pose).
     */
    public int lockedMenuSlot() {
        return menuSlotOf(lockedSlot);
    }

    /** La case du menu d'une case de l'inventaire du joueur (voir {@link #lockedMenuSlot}) ; -1 hors des 36 cases. */
    public static int menuSlotOf(int inventorySlot) {
        if (inventorySlot >= 0 && inventorySlot < 9) {
            return 27 + inventorySlot;
        }
        return inventorySlot >= 9 && inventorySlot < 36 ? inventorySlot - 9 : -1;
    }

    /** Ou le joueur porte le terminal sans fil de ce menu ; null pour un terminal pose. */
    @Nullable
    public TerminalLocator terminalLocator() {
        return wireless;
    }

    /** Lignes visibles de la grille du reseau. */
    public int rows() {
        return rows;
    }

    /** Ordonnee de l'inventaire du joueur dans l'ecran (sa premiere ligne). */
    public int inventoryY() {
        return inventoryY;
    }

    /** Ce que le client sait du reseau, mis a jour par les paquets du terminal. */
    public TerminalView view() {
        return view;
    }

    public static TerminalMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        return new TerminalMenu(containerId, inventory, pos, readLocator(buf));
    }

    /**
     * Le terminal ouvert de ce joueur (sous-classes comprises), s'il a cet identifiant et que le joueur peut s'en servir (ni spectateur, ni
     * trop loin, bloc toujours la ; pour un terminal sans fil, objet toujours relie, a portee et charge) ; sinon {@code null}. C'est la garde
     * commune des paquets de fabrication du client, comme {@link StockKeeperMenu#openFor} : le vanilla ne ferme le menu qu'au tick du
     * joueur, et un paquet traite avant ne doit rien calculer ni lancer. Elle passe avant la cadence : un paquet refuse ici ne l'use pas.
     */
    @Nullable
    public static TerminalMenu openFor(ServerPlayer player, int containerId) {
        return player.containerMenu instanceof TerminalMenu menu && menu.containerId == containerId && !player.isSpectator()
                && menu.stillValid(player) ? menu : null;
    }

    /** Vrai pendant que l'ecran des taches est ouvert : {@link #broadcastChanges} envoie alors les taches. */
    public boolean watchingJobs() {
        return watchingJobs;
    }

    /** Donnees d'ouverture : position d'un bloc du reseau, et l'emplacement du terminal sans fil s'il y en a un. */
    public static void write(RegistryFriendlyByteBuf buf, BlockPos pos, @Nullable TerminalLocator wireless) {
        buf.writeBlockPos(pos);
        buf.writeBoolean(wireless != null);
        if (wireless != null) {
            TerminalLocator.STREAM_CODEC.encode(buf, wireless);
        }
    }

    /** L'emplacement du terminal sans fil que {@link #write} a ecrit apres la position ; null pour un terminal pose. */
    @Nullable
    static TerminalLocator readLocator(RegistryFriendlyByteBuf buf) {
        return buf.readBoolean() ? TerminalLocator.STREAM_CODEC.decode(buf) : null;
    }

    /**
     * Le reseau du bloc (ou de la liaison du terminal sans fil), ou null s'il n'en reste pas ; le menu de fabrication en a besoin. Un terminal
     * sans fil qui a un probleme ({@link #wirelessProblem}) n'a pas de reseau : vue vide, rien n'en sort ni n'y entre, seul l'inventaire
     * compte. Sans cela, une liaison vers une autre dimension trouverait un reseau a la meme position dans celle du joueur.
     */
    @Nullable
    protected StorageNetwork network() {
        return wirelessProblem() != null ? null : StorageNetworkManager.find(networkLevel(), pos);
    }

    /**
     * Le niveau du reseau : celui du joueur pour un terminal pose, celui de l'ordinateur central relie pour un terminal sans fil (une carte
     * interdimensionnelle l'ouvre depuis une autre dimension).
     */
    protected Level networkLevel() {
        ItemStack held = held();
        return wireless == null || !(held.getItem() instanceof WirelessTerminalItem) ? player.level()
                : WirelessReach.networkLevel(WirelessTerminalItem.link(held), player.level());
    }

    /**
     * Le terminal sans fil se decharge une fois par seconde, seulement quand il atteint son reseau ({@link #wirelessProblem} nul), de ce que
     * coute ce qui le relie ({@link WirelessReach.Reach#cost} : plus par la carte de portee).
     */
    @Override
    public void broadcastChanges() {
        long now = player.level().getGameTime();
        if (wireless != null && player instanceof ServerPlayer && now - lastDrain >= 20) {
            WirelessReach.Reach reach = wirelessReach();
            if (reach.problem() == null) {
                lastDrain = now;
                ItemStack held = held();
                held.set(fr.piko.registry.PikoDataComponents.ENERGY.get(), Math.max(0, WirelessTerminalItem.energy(held) - reach.cost() * 20));
            }
        }
        if (!player.level().isClientSide) {
            syncReach(); // apres la decharge, qui peut le vider
        }
        super.broadcastChanges();
        if (player instanceof ServerPlayer serverPlayer && --syncCooldown <= 0) {
            syncCooldown = 10;
            sync(serverPlayer);
            if (itemSync.pending()) {
                syncCooldown = 1; // un gros reseau arrive au tick suivant, pas dans une demi-seconde
            }
        }
        if (watchingJobs && player instanceof ServerPlayer serverPlayer && now >= nextJobsSend) {
            nextJobsSend = now + JOBS_INTERVAL_TICKS;
            PacketDistributor.sendToPlayer(serverPlayer, jobs());
        }
    }

    /**
     * Le paquet de contenu que {@link #sync} envoie : etat, jauges, fabricables, liquides et nombre d'unites de calcul qui portent une
     * tache. Les liquides fabricables sont coupes a {@link TerminalContentsPayload#MAX_CRAFTABLE_FLUIDS} par le paquet lui-meme : le
     * client ne decode pas davantage (il serait deconnecte).
     */
    public TerminalContentsPayload contents() {
        return contents(network());
    }

    private TerminalContentsPayload contents(@Nullable StorageNetwork network) {
        if (network == null) {
            return new TerminalContentsPayload(containerId, false, 0, 0, List.of(), List.of(), 0, 0, 0, List.of());
        }
        boolean active = network.isActive();
        int activeJobs = 0;
        for (CraftingCpu cpu : network.cpus()) {
            if (!cpu.isIdle()) {
                activeJobs++;
            }
        }
        // les porteurs de motifs ne sont parcourus qu'une fois pour les objets et les liquides fabricables
        StorageNetwork.Craftables craftable = active ? network.craftableKeys() : StorageNetwork.Craftables.NONE;
        return new TerminalContentsPayload(containerId, active, network.used(), network.capacity(),
                craftable.items(), active ? network.fluids() : List.of(), network.fluidUsed(), network.fluidCapacity(),
                activeJobs, craftable.fluids());
    }

    /** L'experience et l'energie des disques du reseau, pour le panneau du terminal (tout a 0 sans reseau). */
    public fr.piko.network.TerminalResourcesPayload resources() {
        return resources(network());
    }

    private fr.piko.network.TerminalResourcesPayload resources(@Nullable StorageNetwork network) {
        if (network == null) {
            return new fr.piko.network.TerminalResourcesPayload(containerId, 0, 0, 0, 0, List.of(), 0, 0);
        }
        List<fr.piko.network.TerminalResourcesPayload.Chemical> chemicals = new java.util.ArrayList<>();
        if (network.isActive()) {
            network.chemicals().forEach((id, amount) -> chemicals.add(new fr.piko.network.TerminalResourcesPayload.Chemical(id, amount)));
            chemicals.sort(java.util.Comparator.comparingLong(fr.piko.network.TerminalResourcesPayload.Chemical::amount).reversed());
        }
        return new fr.piko.network.TerminalResourcesPayload(containerId, network.experience(), network.experienceCapacity(), network.energy(),
                network.energyCapacity(), chemicals, network.chemicalUsed(), network.chemicalCapacity());
    }

    /**
     * Vrai pour les terminaux qui montrent la ligne des taches en cours (le terminal de fabrication, pose ou sans fil) : eux seuls recoivent
     * {@link TerminalJobsPayload}. Le terminal ordinaire n'en a pas l'usage.
     */
    public boolean sendsJobStrip() {
        return false;
    }

    /**
     * Les taches en cours du reseau pour la ligne du terminal de fabrication, vues par le joueur du menu : il sait lesquelles sont les
     * siennes, et le nom de qui a lance les autres. Vide sans reseau.
     */
    public TerminalJobsPayload terminalJobs() {
        return terminalJobs(network());
    }

    private TerminalJobsPayload terminalJobs(@Nullable StorageNetwork network) {
        if (network == null) {
            return new TerminalJobsPayload(containerId, List.of());
        }
        return TerminalJobsPayload.of(containerId, network.cpus(), player.getUUID(), this::playerName);
    }

    /**
     * Le nom d'un joueur, pour dire qui a lance une tache : le joueur du menu lui-meme, un joueur connecte, ou celui que le cache des profils
     * du serveur a garde ; {@link TerminalJobsPayload#UNKNOWN_NAME} sinon.
     */
    private String playerName(java.util.UUID id) {
        if (id.equals(player.getUUID())) {
            return player.getGameProfile().getName();
        }
        net.minecraft.server.MinecraftServer server = player.getServer();
        if (server == null) {
            return TerminalJobsPayload.UNKNOWN_NAME;
        }
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) {
            return online.getGameProfile().getName();
        }
        net.minecraft.server.players.GameProfileCache profiles = server.getProfileCache();
        return profiles == null ? TerminalJobsPayload.UNKNOWN_NAME
                : profiles.get(id).map(com.mojang.authlib.GameProfile::getName).orElse(TerminalJobsPayload.UNKNOWN_NAME);
    }

    private void sync(ServerPlayer serverPlayer) {
        StorageNetwork network = network();
        TerminalContentsPayload payload = contents(network);
        if (!payload.sameAs(lastSent)) {
            lastSent = payload;
            PacketDistributor.sendToPlayer(serverPlayer, payload);
        }
        if (sendsJobStrip()) {
            TerminalJobsPayload jobs = terminalJobs(network);
            if (!jobs.equals(lastJobs)) {
                lastJobs = jobs;
                PacketDistributor.sendToPlayer(serverPlayer, jobs);
            }
        }
        fr.piko.network.TerminalResourcesPayload resources = resources(network);
        if (!resources.equals(lastResources)) {
            lastResources = resources;
            PacketDistributor.sendToPlayer(serverPlayer, resources);
        }
        fr.piko.network.TerminalAddonResourcesPayload addon = addonResources(containerId, network);
        if (!addon.equals(lastAddonResources)) {
            lastAddonResources = addon;
            PacketDistributor.sendToPlayer(serverPlayer, addon);
        }
        Map<StackKey, Long> items = network != null && network.isActive() ? network.counts() : Map.of();
        RegistryFriendlyByteBuf scratch = new RegistryFriendlyByteBuf(Unpooled.buffer(), serverPlayer.registryAccess());
        for (List<StoredItem> chunk : itemSync.next(items, item -> encodedSize(scratch, item), CHUNK_BYTES, CHUNKS_PER_TICK)) {
            PacketDistributor.sendToPlayer(serverPlayer, new TerminalItemsPayload(containerId, chunk));
        }
        scratch.release();
    }

    /**
     * Les ressources d'addon que le terminal montre : un bloc par type enregistre dont le reseau a une capacite, ses valeurs les plus
     * abondantes d'abord. Rien sans reseau ; un reseau hors ligne garde son remplissage, sans contenu, comme les objets.
     */
    public static fr.piko.network.TerminalAddonResourcesPayload addonResources(int containerId, @Nullable fr.piko.api.storage.NetworkStorage network) {
        List<fr.piko.network.TerminalAddonResourcesPayload.KindContents> kinds = new ArrayList<>();
        if (network != null) {
            for (fr.piko.api.storage.ResourceKind<?> kind : fr.piko.api.PikoRegistries.RESOURCE_KINDS) {
                long capacity = network.resourceCapacity(kind);
                if (capacity > 0) {
                    kinds.add(fr.piko.network.TerminalAddonResourcesPayload.KindContents.of(kind, network.resourceUsed(kind), capacity,
                            network.resources(kind)));
                }
            }
        }
        return new fr.piko.network.TerminalAddonResourcesPayload(containerId, kinds);
    }

    private static int encodedSize(RegistryFriendlyByteBuf scratch, StoredItem item) {
        scratch.clear();
        StoredItem.STREAM_CODEC.encode(scratch, item);
        return scratch.readableBytes();
    }

    /**
     * Les boutons du panneau d'experience (le paquet de clic de bouton de Minecraft). « +1 niveau » et « +10 niveaux » ne prennent que ce qui
     * manque jusqu'au niveau vise, ou ce que les disques ont ; « Deposer » range tous les points du joueur, et lui rend ce qui ne tient pas.
     */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < XP_TAKE_LEVEL || id > XP_DEPOSIT || !(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        StorageNetwork network = network();
        if (network == null || !network.isActive()) {
            return false;
        }
        long points = PlayerExperience.points(serverPlayer);
        if (points > Integer.MAX_VALUE) {
            return false; // des niveaux donnes par commande, au-dela de ce que Minecraft compte : on n'y touche pas
        }
        long wanted = switch (id) {
            case XP_TAKE_LEVEL -> ExperienceMath.pointsForLevel(serverPlayer.experienceLevel + 1) - points;
            case XP_TAKE_TEN -> ExperienceMath.pointsForLevel(serverPlayer.experienceLevel + 10) - points;
            case XP_TAKE_ALL -> Long.MAX_VALUE;
            default -> 0;
        };
        if (id == XP_DEPOSIT) {
            PlayerExperience.set(serverPlayer, points - network.insertExperience(points, false));
        } else {
            // un joueur garde au plus Integer.MAX_VALUE points : le reste ne sort pas des disques
            long room = Integer.MAX_VALUE - points;
            PlayerExperience.set(serverPlayer, points + network.extractExperience(Math.max(0, Math.min(wanted, room)), false));
        }
        syncSoon();
        return true;
    }

    /** Clic dans la grille du terminal (cote serveur). */
    public void handleAction(int action, ItemStack template) {
        StorageNetwork network = network();
        if (network == null || !network.isActive()) {
            return;
        }
        ItemStack carried = getCarried();
        switch (action) {
            case EXTRACT_STACK -> {
                if (carried.isEmpty()) {
                    setCarried(network.extract(template, template.getMaxStackSize(), false));
                } else if (ItemStack.isSameItemSameComponents(carried, template) && carried.getCount() < carried.getMaxStackSize()) {
                    carried.grow(network.extract(template, carried.getMaxStackSize() - carried.getCount(), false).getCount());
                }
            }
            case EXTRACT_HALF -> {
                if (carried.isEmpty()) {
                    int available = network.extract(template, template.getMaxStackSize(), true).getCount();
                    setCarried(network.extract(template, Math.max(1, (available + 1) / 2), false));
                }
            }
            case EXTRACT_TO_INVENTORY -> {
                ItemStack taken = network.extract(template, template.getMaxStackSize(), false);
                ItemStack rest = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(
                        new net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper(player.getInventory()), taken, false);
                giveBack(network, rest);
            }
            case INSERT_ALL -> setCarried(network.insert(carried.copy(), false));
            // la quantite se calcule apres la cadence : un lancement refuse ne parcourt pas les motifs du reseau
            case CRAFT_MANY -> player.displayClientMessage(
                    launchCraft(CraftKey.of(template), () -> CRAFT_MANY_COUNT * primaryCountOf(network, CraftKey.of(template)), null).message(), true);
            case INSERT_ONE -> {
                if (!carried.isEmpty() && network.insert(carried.copyWithCount(1), false).isEmpty()) {
                    carried.shrink(1);
                }
            }
            default -> {
                return;
            }
        }
        syncSoon();
        broadcastChanges();
    }

    /**
     * Plan d'une fabrication de {@code amount} exemplaires de {@code target} (ramene a [1, {@link CraftingService#MAX_AMOUNT}] ; en mB
     * pour un liquide) pour l'ecran de confirmation. {@code null} si la cible est vide, si le joueur a deja fait accepter une demande il
     * y a moins de {@link CraftRateLimiter#COOLDOWN_TICKS} ticks (le calcul d'un plan n'est pas gratuit, un client ne peut pas
     * l'enchainer, ni en rouvrant un terminal), ou si le reseau est hors ligne. La cadence passe avant tout : une demande refusee ne
     * cherche meme pas le reseau.
     */
    @Nullable
    public CraftPlanPayload requestPlan(CraftKey target, long amount) {
        if (target.isEmpty() || !CraftRateLimiter.tryPlan(player.getUUID(), player.level().getGameTime())) {
            return null;
        }
        StorageNetwork network = network();
        if (network == null || !network.isActive()) {
            return null;
        }
        long wanted = clampAmount(amount);
        CraftPlan plan = CraftingService.plan(networkLevel(), network, target, wanted);
        return CraftPlanPayload.of(containerId, target, wanted, plan, network.cpus(), network.cpuNames());
    }

    /** Le plan de {@code amount} exemplaires de cet objet (la quantite de {@code template} ne compte pas) : voir {@link #requestPlan(CraftKey, long)}. */
    @Nullable
    public CraftPlanPayload requestPlan(ItemStack template, long amount) {
        return requestPlan(CraftKey.of(template), amount);
    }

    /**
     * Lance la fabrication de {@code amount} exemplaires de {@code target} (ramene a [1, {@link CraftingService#MAX_AMOUNT}] ; en mB
     * pour un liquide), pour le joueur du menu. {@code cpu} : l'unite choisie, qui doit etre une unite libre de ce reseau ; {@code null}
     * pour le choix automatique d'un joueur ({@link CpuSelection#automatic}).
     * Un lancement par {@link CraftRateLimiter#COOLDOWN_TICKS} ticks et par joueur : le suivant est refuse
     * ({@link CraftingService.Status#TOO_FAST}) avant tout calcul, car chaque lancement recalcule le plan.
     */
    public CraftingService.Launch launchCraft(CraftKey target, long amount, @Nullable BlockPos cpu) {
        return launchCraft(target, () -> amount, cpu);
    }

    /** Lance la fabrication de {@code amount} exemplaires de cet objet : voir {@link #launchCraft(CraftKey, long, BlockPos)}. */
    public CraftingService.Launch launchCraft(ItemStack template, long amount, @Nullable BlockPos cpu) {
        return launchCraft(CraftKey.of(template), amount, cpu);
    }

    /** {@code amount} n'est demande qu'une fois le lancement accepte par la cadence. */
    private CraftingService.Launch launchCraft(CraftKey target, LongSupplier amount, @Nullable BlockPos cpu) {
        if (!CraftRateLimiter.tryLaunch(player.getUUID(), player.level().getGameTime())) {
            return new CraftingService.Launch(CraftingService.Status.TOO_FAST, Component.translatable("gui.piko.craft.too_fast"), null);
        }
        StorageNetwork network = network();
        if (network == null) {
            return new CraftingService.Launch(CraftingService.Status.OFFLINE, Component.translatable("gui.piko.craft.offline"), null);
        }
        CraftingService.Launch launch = CraftingService.launch(networkLevel(), network, target, clampAmount(amount.getAsLong()), cpu, player.getUUID(),
                CpuSelection.Requester.PLAYER);
        // seul un lancement demarre donne le progres, et seulement ici : tous les terminaux d'un joueur passent par ce menu, alors que le
        // mainteneur (un automatisme, sans joueur) lance par CraftingService directement
        if (launch.status() == CraftingService.Status.STARTED && player instanceof ServerPlayer serverPlayer) {
            StellariaAdvancements.award(serverPlayer, "autocraft_launch");
        }
        return launch;
    }

    /** Ouvre ou ferme l'ecran des taches : pendant qu'il est ouvert, {@link #broadcastChanges} envoie les taches. */
    public void watchJobs(boolean watching) {
        watchingJobs = watching;
        nextJobsSend = 0; // le premier envoi part au tick suivant
    }

    /** Une ligne par unite de calcul du reseau, libre ou non (aucune si le terminal n'a plus de reseau). */
    public CraftJobsPayload jobs() {
        StorageNetwork network = network();
        long now = player.level().getGameTime();
        return network == null ? CraftJobsPayload.of(containerId, List.of(), now)
                : CraftJobsPayload.of(containerId, network.cpus(), network.cpuNames(), now);
    }

    /**
     * Annule la tache de l'unite de calcul a cette position. {@code false}, sans rien faire, si ce n'est pas une unite de
     * ce reseau : un client ne peut pas viser un bloc quelconque.
     */
    public boolean cancelCraft(BlockPos cpu) {
        StorageNetwork network = network();
        if (network == null) {
            return false;
        }
        for (CraftingCpu unit : network.cpus()) {
            if (unit.cpuPos().equals(cpu)) {
                unit.cancel(player instanceof ServerPlayer serverPlayer ? serverPlayer : null);
                return true;
            }
        }
        return false;
    }

    private static long clampAmount(long amount) {
        return Math.max(1, Math.min(amount, CraftingService.MAX_AMOUNT));
    }

    /**
     * Ce que donne une fabrication du motif que le planificateur essaie en premier pour cette sortie principale (priorite la
     * plus haute, puis l'ordre des porteurs) ; 1 sans motif : le lancement repond alors « aucun motif ».
     */
    private static long primaryCountOf(StorageNetwork network, CraftKey key) {
        long count = 1;
        int best = Integer.MIN_VALUE;
        boolean found = false;
        for (PatternHolder holder : network.patternHolders()) {
            for (Pattern pattern : holder.heldPatterns()) {
                if (pattern.primaryOutput().equals(key) && (!found || holder.patternPriority() > best)) {
                    found = true;
                    best = holder.patternPriority();
                    count = pattern.primaryCount();
                }
            }
        }
        return count;
    }

    /**
     * Onglet Liquides : remplit le contenant tenu (seau, bonbonne...) avec {@code fluid}, ou le vide dans les disques
     * de liquides. Une pile de seaux vides : on en remplit un, il va dans l'inventaire.
     */
    public void handleFluid(boolean fill, FluidStack fluid) {
        StorageNetwork network = network();
        ItemStack carried = getCarried();
        if (network == null || !network.isActive() || carried.isEmpty()) {
            return;
        }
        ItemStack one = carried.copyWithCount(1);
        var result = fill
                ? FluidUtil.tryFillContainer(one, new NetworkFluidHandler(network, fluid), Integer.MAX_VALUE, player, true)
                : FluidUtil.tryEmptyContainer(one, new NetworkFluidHandler(network, FluidStack.EMPTY), Integer.MAX_VALUE, player, true);
        if (!result.isSuccess()) {
            return;
        }
        if (carried.getCount() == 1) {
            setCarried(result.getResult());
        } else {
            carried.shrink(1);
            if (!player.getInventory().add(result.getResult())) {
                player.drop(result.getResult(), false);
            }
        }
        syncSoon();
        broadcastChanges();
    }

    /** Onglet Chimie : remplit la cuve chimique tenue avec {@code chemical}, ou la vide dans les disques chimiques (rien sans Mekanism). */
    public void handleChemical(boolean fill, net.minecraft.resources.ResourceLocation chemical) {
        StorageNetwork network = network();
        ItemStack carried = getCarried();
        if (network == null || !network.isActive() || carried.isEmpty()) {
            return;
        }
        if (fr.piko.compat.mekanism.MekanismCompat.terminalChemical(carried, network, fill, chemical)) {
            setCarried(carried);
            syncSoon();
            broadcastChanges();
        }
    }

    /** Remet dans le reseau ce qui n'a pas pu aller ailleurs, puis dans l'inventaire ; en dernier recours, le lache au sol : la regle de {@link TerminalCrafting#giveBack}. */
    private void giveBack(StorageNetwork network, ItemStack rest) {
        if (player instanceof ServerPlayer serverPlayer) {
            TerminalCrafting.giveBack(serverPlayer, network, rest, true);
        } else if (!rest.isEmpty()) {
            LOGGER.error("Terminal : {} ne peut pas etre remis, le joueur {} n'est pas un joueur du serveur", rest, player);
        }
    }

    /** Maj-clic dans l'inventaire du joueur : envoie la pile dans le reseau. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (player.level().isClientSide()) {
            return ItemStack.EMPTY; // le reseau n'existe que cote serveur
        }
        Slot slot = slots.get(index);
        StorageNetwork network = network();
        // la case verrouillee : le clic vanilla la refuse deja, un appel direct aussi
        if (!slot.hasItem() || !slot.mayPickup(player) || network == null || !network.isActive()) {
            return ItemStack.EMPTY;
        }
        ItemStack remainder = network.insert(slot.getItem().copy(), false);
        slot.set(remainder);
        syncSoon();
        return ItemStack.EMPTY;
    }

    /**
     * Terminal sans fil : l'objet de son emplacement (case verrouillee ou accessoire), relie a ce reseau, a portee et charge ; il se ferme
     * sinon, donc aussi quand l'objet quitte cet emplacement. Terminal pose : 8 blocs.
     */
    @Override
    public boolean stillValid(Player player) {
        if (wireless != null) {
            ItemStack held = held();
            return held.getItem() instanceof WirelessTerminalItem && WirelessTerminalItem.link(held) != null
                    && WirelessTerminalItem.link(held).pos().equals(pos) && WirelessTerminalItem.problem(held, player) == null;
        }
        return player.level().getBlockState(pos).getBlock() instanceof TerminalBlock
                && player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0;
    }
}

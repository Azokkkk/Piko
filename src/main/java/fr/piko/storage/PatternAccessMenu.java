package fr.piko.storage;

import fr.piko.network.PatternAccessClickPayload;
import fr.piko.network.PatternAccessHoldersPayload;
import fr.piko.network.PatternAccessSlotsPayload;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoMenus;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Menu du terminal d'acces aux motifs : seul l'inventaire du joueur est fait de vraies cases. Les cases des porteurs sont distantes : le
 * serveur envoie la liste des porteurs du reseau ({@link #fullUpdate}), puis seulement les cases qui changent ({@link #slotUpdates}), et
 * le client renvoie des clics que le serveur valide un par un ({@link #clickHolderSlot}, {@link #quickMovePattern}).
 * <p>
 * Chaque porteur a un identifiant propre au menu, donne a sa decouverte, un par position : il ne change pas tant que le menu est ouvert, meme
 * si le porteur disparait un instant (chunk decharge, cable casse puis repose) et revient. Le terminal montre un porteur par rangees de
 * {@value #SLOTS_PER_HOLDER} cases : un fournisseur agrandi (une rangee par page ouverte) en a jusqu'a {@value #ROWS_PER_HOLDER}, chacune avec son
 * identifiant (celui du porteur fois {@value #ROWS_PER_HOLDER}, plus le numero de la rangee). Le client ne connait que les identifiants des listes
 * que le serveur lui a envoyees. Avant chaque geste, le serveur relit le porteur a sa
 * position : charge, toujours un {@link PatternAccessHost}, toujours dans le graphe du terminal. Un porteur casse entre-temps n'est plus touche.
 * <p>
 * Seuls des motifs entrent ({@link PikoItems#CRAFTING_PATTERN}, {@link PikoItems#PROCESSING_PATTERN}), et la case du porteur a le dernier mot :
 * son filtre et sa limite d'un motif s'appliquent, le processeur refuse donc un motif de traitement. Rien n'est jamais perdu ni double : un
 * motif va dans une case du porteur, dans l'inventaire du joueur, ou revient d'ou il vient.
 */
public class PatternAccessMenu extends AbstractContainerMenu {
    /** Porteurs au plus dans la liste ; les suivants sont omis. */
    public static final int MAX_HOLDERS = 256;
    public static final int SLOTS_PER_HOLDER = 9;
    /** Rangees au plus d'un porteur : les quatre pages d'un fournisseur agrandi. */
    public static final int ROWS_PER_HOLDER = 4;
    /** Ticks entre deux lectures de la liste des porteurs ; les cases, elles, sont comparees a chaque tick. */
    public static final int REFRESH_TICKS = 20;
    public static final int INVENTORY_Y = 140;
    /** Les cases de l'inventaire du joueur que le terminal sert : la barre et les trois rangees, pas l'armure ni la seconde main. */
    private static final int INVENTORY_SLOTS = 36;
    /**
     * Octets au plus d'un envoi, bien sous le 1 Mio d'un paquet de mod vers le client ; le reste de la liste est omis (le paquet le dit par
     * {@link PatternAccessHoldersPayload#truncated()}), celui des cases attend le tick suivant. Voir {@link #limitSendBytes}.
     */
    static final int MAX_SEND_BYTES = 512 * 1024;

    /**
     * Une rangee de porteur telle que le client la connait : ses cases sont la copie temoin dont {@link #slotUpdates} voit ce qui a change. La
     * rangee {@code row} montre les cases {@code row * SLOTS_PER_HOLDER} a {@code row * SLOTS_PER_HOLDER + 8} du porteur.
     */
    private record Known(int id, BlockPos pos, int row, ItemStack icon, Component group, boolean visible, ItemStack[] slots) {
        boolean sameShape(Known other) {
            return id == other.id && ItemStack.isSameItem(icon, other.icon) && group.equals(other.group) && visible == other.visible;
        }

        PatternAccessHoldersPayload.Holder holder() {
            return new PatternAccessHoldersPayload.Holder(id, icon, group, visible, List.of(slots));
        }
    }

    /** Ce qu'une lecture des porteurs a vu ; {@code overLimit} : il y en avait plus que {@link #MAX_HOLDERS}, les derniers ne sont pas dans la liste. */
    private record Listing(List<Known> holders, boolean overLimit) {}

    private final BlockPos pos;
    private final Player player;
    /** Ce que le client sait des porteurs : les paquets y arrivent meme quand un autre ecran couvre le terminal. Le serveur n'y range rien. */
    private final PatternAccessView view = new PatternAccessView();
    /**
     * Un identifiant par position, dans l'ordre de decouverte, jamais oublie pendant la session du menu : un porteur qui revient retrouve le sien
     * (l'ecran epingle ses porteurs par identifiant). La carte ne grossit qu'avec les positions de porteurs vues pendant la session.
     */
    private final Map<BlockPos, Integer> ids = new HashMap<>();
    private int nextId;
    /** La liste telle que le client la connait, par identifiant ; {@code null} tant qu'aucune liste n'est partie. */
    @Nullable
    private Map<Integer, Known> sent;
    /** Ce que la derniere lecture a vu, en entier : la liste envoyee peut en etre une partie (borne d'octets), pas de quoi la renvoyer a chaque lecture. */
    private Listing lastRead = new Listing(List.of(), false);
    private int maxSendBytes = MAX_SEND_BYTES;
    private long nextRefresh;
    // le graphe du terminal et ses porteurs en ensemble : le meme objet tant que le reseau ne change pas
    @Nullable
    private StorageNetworkManager.Graph graph;
    private Set<BlockPos> graphHolders = Set.of();

    public PatternAccessMenu(int containerId, Inventory inventory, BlockPos pos) {
        super(PikoMenus.PATTERN_ACCESS.get(), containerId);
        this.pos = pos;
        this.player = inventory.player;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
    }

    public PatternAccessView view() {
        return view;
    }

    public static PatternAccessMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new PatternAccessMenu(containerId, inventory, buf.readBlockPos());
    }

    /**
     * Le menu d'acces ouvert de ce joueur, s'il a cet identifiant et que le joueur peut s'en servir (ni spectateur, ni trop loin) ; sinon
     * {@code null}. C'est la garde commune des paquets du client : un autre menu ou un autre identifiant ne mene a rien.
     */
    @Nullable
    public static PatternAccessMenu openFor(ServerPlayer player, int containerId) {
        return player.containerMenu instanceof PatternAccessMenu menu && menu.containerId == containerId && !player.isSpectator()
                && menu.stillValid(player) ? menu : null;
    }

    // -- ce que le serveur envoie --------------------------------------------------------------------------------------------------

    /**
     * La liste complete des porteurs, si elle a change depuis l'envoi precedent (ou si aucune n'est partie) ; {@code null} sinon. Elle est relue
     * au plus toutes les {@value #REFRESH_TICKS} ticks : entre deux lectures, la reponse est {@code null}. Changer, c'est qu'un porteur est
     * apparu ou a disparu, que son groupe a change, ou que sa visibilite a change : le contenu des cases n'y compte pas, {@link #slotUpdates}
     * s'en charge. La liste part avec les cases du moment, que {@link #slotUpdates} compare ensuite.
     * <p>
     * La liste est bornee : au plus {@value #MAX_HOLDERS} porteurs, et au plus {@link #MAX_SEND_BYTES} octets. Ce qui depasse est omis, et le
     * paquet le dit ({@link PatternAccessHoldersPayload#truncated()}) : l'ecran previent le joueur qu'il ne voit pas tout.
     */
    @Nullable
    public PatternAccessHoldersPayload fullUpdate() {
        Level level = player.level();
        if (level.isClientSide || level.getGameTime() < nextRefresh) {
            return null;
        }
        nextRefresh = level.getGameTime() + REFRESH_TICKS;
        Listing read = read(level);
        if (sent != null && sameShape(lastRead, read)) {
            return null;
        }
        lastRead = read;
        boolean cut = read.overLimit();
        Map<Integer, Known> next = new LinkedHashMap<>();
        RegistryFriendlyByteBuf scratch = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            int bytes = 0;
            for (Known known : read.holders()) {
                bytes += encodedSize(scratch, known.holder());
                if (bytes > maxSendBytes) {
                    cut = true;
                    break;
                }
                next.put(known.id(), known);
            }
        } finally {
            scratch.release();
        }
        sent = next;
        return new PatternAccessHoldersPayload(containerId, next.values().stream().map(Known::holder).toList(), cut);
    }

    /**
     * Les cases qui ont change depuis l'envoi precedent, pour les porteurs de la derniere liste envoyee ; vide si rien n'a bouge. Comparees a
     * chaque tick, et rangees dans le temoin des qu'elles partent : le meme changement n'est envoye qu'une fois. Un envoi trop gros garde le
     * reste des changements pour le tick suivant.
     */
    public List<PatternAccessSlotsPayload.SlotUpdate> slotUpdates() {
        Level level = player.level();
        if (level.isClientSide || sent == null) {
            return List.of();
        }
        List<PatternAccessSlotsPayload.SlotUpdate> updates = new ArrayList<>();
        RegistryFriendlyByteBuf scratch = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            int bytes = 0;
            search:
            for (Known known : sent.values()) {
                PatternAccessHost host = hostOf(known);
                if (host == null) {
                    continue;
                }
                IItemHandler slots = rowOf(host, known.row());
                for (int i = 0; i < SLOTS_PER_HOLDER; i++) {
                    ItemStack now = i < slots.getSlots() ? slots.getStackInSlot(i) : ItemStack.EMPTY;
                    if (ItemStack.matches(known.slots()[i], now)) {
                        continue;
                    }
                    PatternAccessSlotsPayload.SlotUpdate update = new PatternAccessSlotsPayload.SlotUpdate(known.id(), i, now.copy());
                    bytes += encodedSize(scratch, update);
                    if (bytes > maxSendBytes && !updates.isEmpty()) {
                        break search;
                    }
                    known.slots()[i] = now.copy();
                    updates.add(update);
                }
            }
        } finally {
            scratch.release();
        }
        return updates;
    }

    /** La liste complete si elle a change, puis les cases changees s'il y en a : une liste qui part porte deja les cases du moment. */
    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (player instanceof ServerPlayer serverPlayer) {
            PatternAccessHoldersPayload full = fullUpdate();
            if (full != null) {
                send(serverPlayer, full);
            }
            List<PatternAccessSlotsPayload.SlotUpdate> updates = slotUpdates();
            if (!updates.isEmpty()) {
                send(serverPlayer, new PatternAccessSlotsPayload(containerId, updates));
            }
        }
    }

    /** L'envoi d'un paquet au joueur ; un test le remplace pour voir ce qui part, et dans quel ordre. */
    void send(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    /**
     * Change la borne d'octets d'un envoi ({@link #MAX_SEND_BYTES} par defaut). Seuls les tests s'en servent : couper la liste ou reporter des
     * cases autrement demanderait des motifs de plusieurs centaines de Kio.
     */
    void limitSendBytes(int bytes) {
        maxSendBytes = bytes;
    }

    private static boolean sameShape(Listing before, Listing after) {
        if (before.overLimit() != after.overLimit() || before.holders().size() != after.holders().size()) {
            return false;
        }
        for (int i = 0; i < before.holders().size(); i++) {
            if (!before.holders().get(i).sameShape(after.holders().get(i))) {
                return false;
            }
        }
        return true;
    }

    private static int encodedSize(RegistryFriendlyByteBuf scratch, PatternAccessHoldersPayload.Holder holder) {
        scratch.clear();
        PatternAccessHoldersPayload.Holder.STREAM_CODEC.encode(scratch, holder);
        return scratch.readableBytes();
    }

    private static int encodedSize(RegistryFriendlyByteBuf scratch, PatternAccessSlotsPayload.SlotUpdate update) {
        scratch.clear();
        PatternAccessSlotsPayload.SlotUpdate.STREAM_CODEC.encode(scratch, update);
        return scratch.readableBytes();
    }

    /**
     * Les porteurs du reseau du terminal, dans l'ordre de leurs identifiants, au plus {@value #MAX_HOLDERS} (le reste est dit par
     * {@link Listing#overLimit()}) : chacun avec son identifiant (donne a sa premiere lecture), son groupe, sa visibilite et ses cases du moment.
     * Un porteur dont la case n'est pas chargee n'y est pas. Le graphe donne
     * ses porteurs dans l'ordre du parcours du bloc qui l'a calcule, et ce bloc n'est pas toujours le meme : sans le tri par identifiant, la liste
     * changerait d'ordre (et repartirait, ses rangees sautant d'une place) sans qu'aucun porteur n'ait bouge.
     */
    private Listing read(Level level) {
        Map<BlockPos, PatternAccessHost> present = new LinkedHashMap<>();
        for (BlockPos holderPos : holdersOfGraph(level)) {
            if (level.isLoaded(holderPos) && level.getBlockEntity(holderPos) instanceof PatternAccessHost host) {
                BlockPos at = holderPos.immutable();
                ids.computeIfAbsent(at, p -> nextId++);
                present.put(at, host);
            }
        }
        List<BlockPos> ordered = new ArrayList<>(present.keySet());
        ordered.sort(Comparator.comparingInt(ids::get));
        List<Known> out = new ArrayList<>();
        boolean overLimit = false;
        for (BlockPos at : ordered) {
            PatternAccessHost host = present.get(at);
            PatternAccessGroup group = host.accessGroup();
            int rows = rowsOf(host);
            if (out.size() + rows > MAX_HOLDERS) {
                overLimit = true;
                break;
            }
            for (int row = 0; row < rows; row++) {
                IItemHandler slots = rowOf(host, row);
                ItemStack[] copy = new ItemStack[SLOTS_PER_HOLDER];
                for (int i = 0; i < SLOTS_PER_HOLDER; i++) {
                    copy[i] = i < slots.getSlots() ? slots.getStackInSlot(i).copy() : ItemStack.EMPTY;
                }
                out.add(new Known(ids.get(at) * ROWS_PER_HOLDER + row, at, row, group.icon().copyWithCount(1), group.name(), host.accessVisible(),
                        copy));
            }
        }
        return new Listing(out, overLimit);
    }

    /** Les rangees d'un porteur : une par tranche de {@value #SLOTS_PER_HOLDER} cases, au moins une, au plus {@value #ROWS_PER_HOLDER}. */
    static int rowsOf(PatternAccessHost host) {
        int slots = host.accessSlots().getSlots();
        return Math.max(1, Math.min(ROWS_PER_HOLDER, (slots + SLOTS_PER_HOLDER - 1) / SLOTS_PER_HOLDER));
    }

    /** Les cases de la rangee {@code row} d'un porteur : jusqu'a {@value #SLOTS_PER_HOLDER}, moins pour une derniere rangee incomplete. */
    static IItemHandler rowOf(PatternAccessHost host, int row) {
        IItemHandler all = host.accessSlots();
        int first = row * SLOTS_PER_HOLDER;
        return new RowSlots(all, first, Math.max(0, Math.min(SLOTS_PER_HOLDER, all.getSlots() - first)));
    }

    /** Une rangee de cases d'un porteur, vue comme une poignee a part : la case {@code i} est sa case {@code first + i}. */
    private record RowSlots(IItemHandler all, int first, int size) implements IItemHandler {
        @Override
        public int getSlots() {
            return size;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot >= 0 && slot < size ? all.getStackInSlot(first + slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot >= 0 && slot < size ? all.insertItem(first + slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= 0 && slot < size ? all.extractItem(first + slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot >= 0 && slot < size ? all.getSlotLimit(first + slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot >= 0 && slot < size && all.isItemValid(first + slot, stack);
        }
    }

    private List<BlockPos> holdersOfGraph(Level level) {
        StorageNetworkManager.Graph current = StorageNetworkManager.graph(level, pos);
        if (current != graph) {
            graph = current;
            graphHolders = new HashSet<>(current.holders());
        }
        return current.holders();
    }

    /**
     * Le porteur que ce temoin decrit, relu a sa position : charge, toujours un porteur de motifs, toujours dans le graphe du terminal tel que
     * {@link #holdersOfGraph} l'a vu en dernier (a chaque lecture de la liste et a chaque geste : un reseau a cheval sur un chunk non charge n'est pas
     * garde en cache, on ne le recalcule pas pour chaque case).
     */
    @Nullable
    private PatternAccessHost hostOf(Known known) {
        Level level = player.level();
        BlockPos at = known.pos();
        if (!graphHolders.contains(at) || !level.isLoaded(at)) {
            return null;
        }
        return level.getBlockEntity(at) instanceof PatternAccessHost host ? host : null;
    }

    // -- les gestes du joueur ------------------------------------------------------------------------------------------------------

    /**
     * Un clic du joueur sur la case {@code slot} du porteur {@code holderId}. Un porteur inconnu, casse ou plus dans le graphe, une case hors
     * de [0, {@value #SLOTS_PER_HOLDER}) ou une action inconnue ne font rien.
     * <ul>
     * <li>{@link PatternAccessClickPayload#PICKUP}, curseur vide : le motif de la case passe au curseur.</li>
     * <li>{@code PICKUP}, un motif au curseur : dans une case vide, un seul entre ; dans une case pleine, les deux s'echangent si le curseur
     * n'en porte qu'un et que la case l'accepte. Tout autre objet au curseur : rien.</li>
     * <li>{@link PatternAccessClickPayload#QUICK_MOVE} : le motif va dans l'inventaire ; ce qui n'y entre pas retourne dans la case.</li>
     * </ul>
     */
    public void clickHolderSlot(int holderId, int slot, int action) {
        if (player.level().isClientSide || sent == null || slot < 0 || slot >= SLOTS_PER_HOLDER) {
            return;
        }
        holdersOfGraph(player.level());
        Known known = sent.get(holderId);
        PatternAccessHost host = known == null ? null : hostOf(known);
        IItemHandler slots = host == null ? null : rowOf(host, known.row());
        if (slots == null || slot >= slots.getSlots()) {
            return;
        }
        switch (action) {
            case PatternAccessClickPayload.PICKUP -> pickup(slots, slot);
            case PatternAccessClickPayload.QUICK_MOVE -> quickMoveToInventory(slots, slot);
            default -> {}
        }
    }

    private void pickup(IItemHandler slots, int slot) {
        ItemStack carried = getCarried();
        ItemStack inSlot = slots.getStackInSlot(slot);
        if (carried.isEmpty()) {
            if (!inSlot.isEmpty()) {
                setCarried(slots.extractItem(slot, inSlot.getCount(), false));
            }
            return;
        }
        if (!isPattern(carried)) {
            return;
        }
        if (inSlot.isEmpty()) {
            if (slots.insertItem(slot, carried.copyWithCount(1), false).isEmpty()) {
                carried.shrink(1);
            }
            return;
        }
        if (carried.getCount() != 1 || !slots.isItemValid(slot, carried)) {
            return;
        }
        // echange : la case rend son motif, que le curseur remplace ; la case a dit valider le motif du curseur, l'insertion ne peut pas echouer
        ItemStack old = slots.extractItem(slot, inSlot.getCount(), false);
        if (slots.insertItem(slot, carried.copy(), false).isEmpty()) {
            setCarried(old);
        } else {
            giveBack(slots, slot, old);
        }
    }

    private void quickMoveToInventory(IItemHandler slots, int slot) {
        ItemStack inSlot = slots.getStackInSlot(slot);
        if (inSlot.isEmpty()) {
            return;
        }
        // on ne retire de la case que ce que l'inventaire prend : le reste n'a pas bouge
        int fits = inSlot.getCount() - ItemHandlerHelper.insertItemStacked(mainInventory(), inSlot.copy(), true).getCount();
        if (fits <= 0) {
            return;
        }
        ItemStack left = ItemHandlerHelper.insertItemStacked(mainInventory(), slots.extractItem(slot, fits, false), false);
        if (!left.isEmpty()) {
            giveBack(slots, slot, left);
        }
    }

    /**
     * Les 36 cases de l'inventaire du joueur et rien d'autre (ni armure, ni seconde main). Pas de {@code PlayerMainInvWrapper} : il
     * rediffuse le menu ouvert a chaque insertion, meme simulee.
     */
    private IItemHandler mainInventory() {
        return new RangedWrapper(new InvWrapper(player.getInventory()), 0, INVENTORY_SLOTS);
    }

    /**
     * Rend un motif a sa case, sinon au joueur (inventaire, puis au sol a ses pieds) : jamais perdu. N'arrive que si la case refuse ce qu'elle
     * contenait a l'instant (un motif de traitement dans un processeur, range avant que sa case le refuse).
     */
    private void giveBack(IItemHandler slots, int slot, ItemStack stack) {
        ItemStack rest = slots.insertItem(slot, stack, false);
        if (!rest.isEmpty()) {
            rest = ItemHandlerHelper.insertItemStacked(mainInventory(), rest, false);
        }
        if (!rest.isEmpty()) {
            Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), rest);
        }
    }

    /**
     * Maj + clic sur le motif de la case d'inventaire {@code inventorySlot} : un index de {@link Inventory} (la barre de 0 a 8, puis l'inventaire
     * de 9 a 35), celui que rend {@code slot.getContainerSlot()} cote client, <b>pas</b> l'index de la case dans ce menu ({@code slot.index} :
     * la case 0 du menu est l'index 9 de l'inventaire, la barre est aux cases 27 a 35 du menu). Un motif entre dans la premiere case libre qui
     * l'accepte, parmi les porteurs {@code shown} (ceux que l'ecran affiche) dans cet ordre. Rien ne bouge si la case n'est pas dans
     * l'inventaire ou ne porte pas un motif, si un identifiant est inconnu ou son porteur casse, ou si ces porteurs ne sont pas tous dans un
     * meme groupe : un seul groupe affiche, sinon on ne sait pas ou ranger. Le groupe d'un assembleur moleculaire (des fournisseurs devant
     * un assembleur) n'accepte qu'un motif d'etabli, comme dans AE2 : un motif de traitement ne bouge pas.
     */
    public void quickMovePattern(int inventorySlot, List<Integer> shown) {
        if (player.level().isClientSide || sent == null || inventorySlot < 0 || inventorySlot >= INVENTORY_SLOTS || shown.isEmpty()
                || shown.size() > MAX_HOLDERS) {
            return;
        }
        Inventory inventory = player.getInventory();
        ItemStack stack = inventory.getItem(inventorySlot);
        if (!isPattern(stack)) {
            return;
        }
        holdersOfGraph(player.level());
        List<IItemHandler> rows = new ArrayList<>();
        PatternAccessGroup group = null;
        boolean assembled = false;
        for (int id : new LinkedHashSet<>(shown)) {
            Known known = sent.get(id);
            PatternAccessHost host = known == null ? null : hostOf(known);
            if (host == null) {
                return;
            }
            PatternAccessGroup hostGroup = host.accessGroup();
            if (group != null && !group.sameAs(hostGroup)) {
                return;
            }
            group = hostGroup;
            assembled |= host instanceof PatternProviderBlockEntity provider && provider.assembler() != null;
            rows.add(rowOf(host, known.row()));
        }
        if (assembled && !stack.is(PikoItems.CRAFTING_PATTERN.get())) {
            return;
        }
        ItemStack one = stack.copyWithCount(1);
        for (IItemHandler slots : rows) {
            for (int i = 0; i < Math.min(SLOTS_PER_HOLDER, slots.getSlots()); i++) {
                if (slots.getStackInSlot(i).isEmpty() && slots.insertItem(i, one, true).isEmpty()) {
                    if (slots.insertItem(i, one, false).isEmpty()) {
                        ItemStack left = stack.copy();
                        left.shrink(1);
                        inventory.setItem(inventorySlot, left);
                    }
                    return;
                }
            }
        }
    }

    /**
     * Un objet-motif (de fabrication, de traitement, ou d'addon : {@link fr.piko.api.autocraft.PatternItem}), seul objet que le terminal
     * d'acces et le fournisseur acceptent ; l'ecran s'en sert pour ne proposer que ceux-la.
     */
    public static boolean isPattern(ItemStack stack) {
        return stack.is(PikoItems.CRAFTING_PATTERN.get()) || stack.is(PikoItems.PROCESSING_PATTERN.get())
                || stack.getItem() instanceof fr.piko.api.autocraft.PatternItem;
    }

    /** Un Maj + clic vanilla ne range rien : il faut le paquet de rangement, qui sait quels porteurs l'ecran montre. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).getBlock() instanceof PatternAccessTerminalBlock && player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0;
    }
}

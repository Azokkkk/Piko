package fr.piko.storage;

import fr.piko.api.storage.StackKey;

import fr.piko.registry.PikoMenus;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Menu du terminal de fabrication : celui du terminal (onglets, recherche, paquets), plus la grille 3 x 3 de son hote (le bloc, ou l'objet
 * tenu pour le terminal sans fil, {@link WirelessCraftingTerminalMenu}) et la case resultat. Cases : 0 a 35 le joueur, {@link #GRID_FIRST} a
 * {@link #GRID_FIRST} + 8 la grille, {@link #RESULT_SLOT} le resultat. Le resultat est un apercu de {@link GridCraft#find} (avec la derniere
 * recette que l'hote a fabriquee, comme la boucle) : il ne se prend ni ne se remplit par les chemins du vanilla, et {@link #clicked}
 * l'intercepte avant eux pour lancer la boucle de {@link TerminalCrafting}. Cote client, il n'y a pas d'hote : la grille est une copie locale
 * que le serveur tient a jour case par case.
 */
public class CraftingTerminalMenu extends TerminalMenu {
    /** Quatre lignes de grille de reseau, au lieu de six : la grille 3 x 3 a besoin de la place ; l'ecran fait 242 px de haut (160 + 82). */
    public static final int ROWS = 4;
    public static final int INVENTORY_Y = 160;
    public static final int GRID_FIRST = 36;
    /**
     * La grille 3 x 3 est decalee de 3 px sous la jauge de remplissage du terminal (y = 91 et 92) ; son bas est en 147, et l'etiquette de
     * l'inventaire en 149.
     */
    public static final int GRID_X = 26;
    public static final int GRID_Y = 95;
    public static final int RESULT_SLOT = 45;
    public static final int RESULT_X = 116;
    public static final int RESULT_Y = 113;

    /** Boutons du menu (clickMenuButton) : Espace + clic sur le resultat, et les deux boutons qui vident la grille. Les autres vont au terminal (les boutons d'experience). */
    public static final int BUTTON_CRAFT_ALL = 0;
    public static final int BUTTON_CLEAR_TO_NETWORK = 1;
    public static final int BUTTON_CLEAR_TO_INVENTORY = 2;

    private final BlockPos pos;
    private final Player user;
    /** Vrai pour le terminal sans fil : sa grille est celle de l'objet tenu, qui ne prend pas tout. */
    private final boolean heldGrid;
    /**
     * L'hote de la grille (cote serveur : le bloc s'il a toujours son entite, ou l'objet tenu) : sa grille est celle des cases, et sa revision
     * dit quand recalculer le resultat. Nul cote client.
     */
    @Nullable
    private final CraftingGridHost host;
    private final ItemStackHandler grid;
    private final ResultContainer result = new ResultContainer();
    /** La revision du bloc que le resultat affiche ; -1 : pas encore calcule. */
    private int shownRevision = -1;
    /**
     * La recette de la grille que le joueur n'a pas le droit de fabriquer (regle doLimitedCrafting), ou {@code null} : le resultat est vide.
     * Tant que la grille ne change pas, on ne la cherche plus, on ne reteste que le droit.
     */
    @Nullable
    private RecipeHolder<?> hiddenRecipe;
    /** Le nombre de fois que le resultat a ete cherche dans les recettes : les tests y lisent qu'une recette cachee n'est pas cherchee a chaque tick. */
    private int previewSearches;

    public CraftingTerminalMenu(int containerId, Inventory inventory, BlockPos pos) {
        this(PikoMenus.CRAFTING_TERMINAL.get(), containerId, inventory, pos, (TerminalLocator) null, blockAt(inventory.player, pos));
    }

    /** Comme {@link #CraftingTerminalMenu(MenuType, int, Inventory, BlockPos, TerminalLocator, CraftingGridHost)}, le terminal tenu dans {@code hand}. */
    protected CraftingTerminalMenu(MenuType<?> type, int containerId, Inventory inventory, BlockPos pos, @Nullable InteractionHand hand,
                                   @Nullable CraftingGridHost host) {
        this(type, containerId, inventory, pos, hand == null ? null : TerminalLocator.of(inventory, hand), host);
    }

    /**
     * Pour un terminal de fabrication dont la grille vit ailleurs que dans un bloc (le terminal sans fil) : {@code host} porte la grille cote
     * serveur, {@code null} cote client ; {@code wireless} est l'emplacement du terminal sans fil (case d'inventaire ou accessoire), ou
     * {@code null}.
     */
    protected CraftingTerminalMenu(MenuType<?> type, int containerId, Inventory inventory, BlockPos pos, @Nullable TerminalLocator wireless,
                                   @Nullable CraftingGridHost host) {
        super(type, containerId, inventory, pos, wireless, ROWS, INVENTORY_Y);
        this.pos = pos;
        this.user = inventory.player;
        this.heldGrid = wireless != null;
        this.host = host;
        this.grid = host != null ? host.grid() : new ItemStackHandler(CraftingGridHost.SLOTS);
        for (int i = 0; i < CraftingGridHost.SLOTS; i++) {
            addSlot(new GridSlot(grid, i, GRID_X + (i % 3) * 18, GRID_Y + (i / 3) * 18, host, heldGrid));
        }
        addSlot(new Slot(result, 0, RESULT_X, RESULT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        });
        refreshResult();
    }

    /** Le terminal de fabrication, pose ou sans fil, montre la ligne des taches en cours : il en recoit le paquet. */
    @Override
    public boolean sendsJobStrip() {
        return true;
    }

    /**
     * Une case de la grille. Le vanilla change parfois la pile d'une case sur place, sans passer par le gestionnaire : le sac prend ou rend
     * son contenu au clic droit ({@code overrideOtherStackedOnMe}, {@code overrideStackedOnOther}, l'evenement {@code ItemStackedOnOtherEvent}
     * de NeoForge), puis le menu appelle {@code slot.setChanged()}. Le {@code setChanged} de {@link SlotItemHandler} ne previent personne : ici,
     * il previent l'hote ({@link CraftingGridHost#gridTouched}), sans quoi l'objet tenu garderait l'ancienne pile (doublement ou perte) et le
     * bloc ne serait pas sauve. Cote client, sans hote, rien de plus.
     * <p>
     * La grille de l'objet tenu refuse ce que {@link HeldCraftingGrid#accepts} refuse. Le client n'a pas d'hote, donc pas de gestionnaire qui
     * le dise : la case le sait par {@code held} (le menu est celui du terminal sans fil) et predit le meme refus que le serveur. Le terminal
     * pose accepte tout.
     */
    private static final class GridSlot extends SlotItemHandler {
        @Nullable
        private final CraftingGridHost host;
        private final boolean held;

        GridSlot(ItemStackHandler grid, int index, int x, int y, @Nullable CraftingGridHost host, boolean held) {
            super(grid, index, x, y);
            this.host = host;
            this.held = held;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return super.mayPlace(stack) && (!held || HeldCraftingGrid.accepts(stack));
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (host != null) {
                host.gridTouched();
            }
        }
    }

    /** Donnees d'ouverture : la position du bloc, rien d'autre (le terminal sans fil a son menu, {@link WirelessCraftingTerminalMenu}). */
    public static CraftingTerminalMenu fromNetwork(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new CraftingTerminalMenu(containerId, inventory, buf.readBlockPos());
    }

    /** L'entite du terminal de fabrication a cette position, cote serveur seulement ; {@code null} cote client ou sans entite. */
    @Nullable
    private static CraftingGridHost blockAt(Player player, BlockPos pos) {
        return !player.level().isClientSide && player.level().getBlockEntity(pos) instanceof CraftingTerminalBlockEntity found ? found : null;
    }

    /**
     * Le resultat suit la grille de l'hote : recalcule quand sa revision a change (une grille changee par un autre menu compte), et quand le
     * joueur obtient la recette que la regle lui cachait ({@link TerminalCrafting#unlocked}), pour qu'elle apparaisse des qu'il l'obtient
     * (la recette cachee est retenue : on ne la cherche pas a chaque tick). Meme recherche, meme derniere recette, meme droit et meme
     * controle des fonctionnalites ({@link TerminalCrafting#enabled}) que la boucle : l'apercu est ce que le clic fabrique.
     */
    private void refreshResult() {
        if (host == null) {
            return;
        }
        boolean gridChanged = host.revision() != shownRevision;
        if (!gridChanged && !(hiddenRecipe != null && user instanceof ServerPlayer player && TerminalCrafting.unlocked(player, hiddenRecipe))) {
            return;
        }
        shownRevision = host.revision();
        previewSearches++;
        GridCraft.Preview preview = GridCraft.preview(user.level(), host.gridStacks(), host.lastRecipe(),
                recipe -> !(user instanceof ServerPlayer player) || TerminalCrafting.unlocked(player, recipe));
        hiddenRecipe = preview.refusedRecipe();
        result.setItem(0, TerminalCrafting.enabled(user.level(), preview.result()) ? preview.result() : ItemStack.EMPTY);
    }

    /**
     * La grille de ce menu accepte-t-elle cette pile ? Celle de l'objet tenu refuse ce que {@link HeldCraftingGrid#accepts} refuse, celle du
     * bloc accepte tout. Aussi cote client, qui n'a pas d'hote : le gestionnaire de JEI le demande pour ne pas promettre un « + » qui laisserait
     * une case vide.
     */
    public boolean gridAccepts(ItemStack stack) {
        return !heldGrid || HeldCraftingGrid.accepts(stack);
    }

    /** Pour les tests : combien de recherches de recette l'apercu a faites depuis l'ouverture du menu. */
    public int previewSearches() {
        return previewSearches;
    }

    /**
     * Un clic sur la case resultat ne passe jamais par le vanilla : clic gauche ou droit (boutons 0 et 1), une fabrication au curseur ;
     * Maj + clic, une pile de resultat dans l'inventaire ; tout autre type de clic (SWAP, THROW, CLONE, PICKUP_ALL, QUICK_CRAFT) ou tout
     * autre bouton (ceux d'un client forge) ne fait rien. Cote client, rien non plus : la fabrication est celle du serveur, qui renvoie le
     * curseur et les cases. Les autres cases passent au vanilla.
     */
    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId != RESULT_SLOT) {
            super.clicked(slotId, button, clickType, player);
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || host == null) {
            return;
        }
        if (button != 0 && button != 1) {
            return; // seuls le clic gauche et le clic droit fabriquent (le vanilla n'envoie pas d'autre bouton pour PICKUP et QUICK_MOVE)
        }
        switch (clickType) {
            case PICKUP -> craft(serverPlayer, TerminalCrafting.cursor(this), 1);
            case QUICK_MOVE -> {
                refreshResult();
                ItemStack shown = result.getItem(0);
                if (!shown.isEmpty()) {
                    craft(serverPlayer, TerminalCrafting.inventory(serverPlayer), TerminalCrafting.shiftCrafts(shown));
                }
            }
            default -> {} // SWAP, THROW, CLONE, PICKUP_ALL, QUICK_CRAFT : rien ne se prend, rien ne tombe
        }
    }

    /**
     * Les boutons : {@link #BUTTON_CRAFT_ALL} fabrique de quoi remplir l'inventaire (au plus {@link TerminalCrafting#MAX_CRAFTS}),
     * {@link #BUTTON_CLEAR_TO_NETWORK} et {@link #BUTTON_CLEAR_TO_INVENTORY} vident la grille. Les autres identifiants (les boutons
     * d'experience) vont au terminal ({@link TerminalMenu#clickMenuButton}), qui refuse ce qu'il ne connait pas et tout appel hors du serveur.
     */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || host == null || id > BUTTON_CLEAR_TO_INVENTORY) {
            return super.clickMenuButton(player, id);
        }
        switch (id) {
            case BUTTON_CRAFT_ALL -> {
                refreshResult();
                ItemStack shown = result.getItem(0);
                if (!shown.isEmpty()) {
                    craft(serverPlayer, TerminalCrafting.inventory(serverPlayer),
                            Math.min(TerminalCrafting.MAX_CRAFTS, TerminalCrafting.shiftCrafts(shown) * Inventory.INVENTORY_SIZE));
                }
            }
            case BUTTON_CLEAR_TO_NETWORK -> clearGrid(serverPlayer, true);
            case BUTTON_CLEAR_TO_INVENTORY -> clearGrid(serverPlayer, false);
            default -> {
                return false;
            }
        }
        return true;
    }

    /** La boucle de fabrication, puis l'apercu et l'envoi du reseau suivent : le reseau est cherche une seule fois par clic. */
    private void craft(ServerPlayer player, TerminalCrafting.CraftSink sink, int maxCrafts) {
        TerminalCrafting.craft(player, host, network(), sink, maxCrafts);
        refreshResult();
        syncSoon();
    }

    /**
     * Vide la grille : chaque pile sort de sa case avant d'etre remise (reseau puis inventaire, ou l'inverse), et ce qui ne tient nulle
     * part tombe aux pieds du joueur.
     */
    private void clearGrid(ServerPlayer player, boolean networkFirst) {
        StorageNetwork network = network();
        for (int i = 0; i < CraftingGridHost.SLOTS; i++) {
            ItemStack stack = grid.getStackInSlot(i);
            if (!stack.isEmpty()) {
                grid.setStackInSlot(i, ItemStack.EMPTY);
                TerminalCrafting.giveBack(player, network, stack, networkFirst);
            }
        }
        refreshResult();
        syncSoon();
    }

    /**
     * Le « + » de JEI ({@link fr.piko.network.CraftingTerminalFillPayload}) : remplit la grille d'un jeu de la recette, puis, si
     * {@code sets} &gt; 1 et que chaque case de la recette est remplie, du plus de jeux entiers possible (J4, K12). L'ordre est celui de
     * {@link TerminalTransfer#analyse} (J5) : une case dont la pile convient la garde ; les autres piles de la grille sont mises de cote et
     * servent d'abord, puis le reseau (s'il est en ligne), puis les 36 cases de l'inventaire hors {@link #lockedSlot()}. Les piles mises de
     * cote qui n'ont pas servi vont au reseau, puis a l'inventaire, puis dans leur case si elle est restee vide, puis aux pieds du joueur :
     * rien ne se perd. Une alternative que la grille refuse ({@link CraftingGridHost#mayHold}) est sautee comme une alternative absente du
     * reseau : une case dont toutes les alternatives sont refusees reste vide, et un seul jeu est pose. Un seau plein introuvable est fait
     * d'un seau vide de ces reserves et de 1 000 mB du reseau, jamais cree. Le travail se fait sur une copie des
     * neuf cases, que l'hote reprend d'un coup. Sans hote, rien.
     */
    public void fill(ServerPlayer player, List<List<ItemStack>> cases, int sets) {
        if (host == null) {
            return;
        }
        StorageNetwork network = network();
        List<List<ItemStack>> wanted = TerminalTransfer.ones(cases.subList(0, Math.min(cases.size(), CraftingGridHost.SLOTS)));
        List<ItemStack> cells = new ArrayList<>(CraftingGridHost.SLOTS);
        for (ItemStack stack : host.gridStacks()) {
            cells.add(stack.copy());
        }

        // une case dont la pile convient la garde ; toute autre pile est mise de cote, avec sa case d'origine
        List<Displaced> displaced = new ArrayList<>();
        for (int i = 0; i < cells.size(); i++) {
            ItemStack stack = cells.get(i);
            if (!stack.isEmpty() && !(i < wanted.size() && TerminalTransfer.keeps(stack, wanted.get(i)))) {
                displaced.add(new Displaced(stack, i));
                cells.set(i, ItemStack.EMPTY);
            }
        }
        FillSources sources = new FillSources(player.getInventory(), displaced, network != null && network.isActive() ? network : null, host::mayHold);

        // un jeu : chaque case vide de la recette prend un exemplaire, mises de cote puis reseau puis inventaire
        boolean complete = true;
        for (int i = 0; i < wanted.size(); i++) {
            if (wanted.get(i).isEmpty() || !cells.get(i).isEmpty()) {
                continue;
            }
            cells.set(i, sources.takeOne(wanted.get(i)));
            complete &= !cells.get(i).isEmpty();
        }

        // les jeux suivants, seulement si aucune case de la recette n'est restee vide : chaque case qui s'empile va jusqu'a s
        if (sets > 1 && complete) {
            List<ItemStack> posed = new ArrayList<>();
            for (int i = 0; i < wanted.size(); i++) {
                if (!wanted.get(i).isEmpty()) {
                    posed.add(cells.get(i));
                }
            }
            int target = TerminalTransfer.wholeSets(posed, sources::available, sets);
            for (ItemStack cell : posed) {
                if (cell.getMaxStackSize() > 1 && cell.getCount() < target) {
                    sources.complete(cell, target - cell.getCount());
                }
            }
        }

        // les piles mises de cote qui restent : reseau, inventaire, leur case si elle est restee vide, sinon aux pieds du joueur
        for (Displaced rest : displaced) {
            if (rest.stack().isEmpty()) {
                continue;
            }
            ItemStack left = TerminalCrafting.store(player, network, rest.stack(), true);
            if (left.isEmpty()) {
                continue;
            }
            if (cells.get(rest.origin()).isEmpty()) {
                cells.set(rest.origin(), left);
            } else {
                player.drop(left, false);
            }
        }
        host.replaceGrid(cells);
        refreshResult();
        syncSoon();
    }

    /** Une pile de la grille qui ne convient pas a sa case, et cette case : elle sert d'abord ailleurs, puis y revient si rien d'autre ne la prend. */
    private record Displaced(ItemStack stack, int origin) {}

    /**
     * Les reserves d'un remplissage, dans l'ordre ou elles servent : les piles mises de cote, le reseau en ligne (son contenu est lu une fois,
     * a la premiere demande, puis tenu a jour), puis les 36 cases de l'inventaire sans la case verrouillee. Dans chaque reserve, l'alternative
     * la plus abondante d'abord ({@link TerminalTransfer#pick}), comme l'analyse du client.
     */
    private final class FillSources {
        private final Inventory inventory;
        private final List<Displaced> displaced;
        @Nullable
        private final StorageNetwork network;
        /** Ce que la grille accepte : une alternative qu'elle refuse n'est jamais choisie, dans aucune reserve. */
        private final Predicate<ItemStack> mayHold;
        @Nullable
        private Map<StackKey, Long> snapshot;

        FillSources(Inventory inventory, List<Displaced> displaced, @Nullable StorageNetwork network, Predicate<ItemStack> mayHold) {
            this.inventory = inventory;
            this.displaced = displaced;
            this.network = network;
            this.mayHold = mayHold;
        }

        /** Un exemplaire d'une des alternatives que la grille accepte, ou vide si aucune reserve n'en a (ou si elle les refuse toutes). */
        ItemStack takeOne(List<ItemStack> offered) {
            List<ItemStack> alternatives = offered.stream().filter(mayHold).toList();
            int index = TerminalTransfer.pick(alternatives, this::displacedCount);
            if (index >= 0) {
                return fromDisplaced(alternatives.get(index), 1);
            }
            if (network != null) {
                Map<StackKey, Long> stock = snapshot();
                // une extraction vide (le reseau a change depuis sa lecture) met l'alternative a 0, et on choisit de nouveau
                while ((index = TerminalTransfer.pick(alternatives, stack -> stock.getOrDefault(new StackKey(stack), 0L))) >= 0) {
                    ItemStack alternative = alternatives.get(index);
                    ItemStack taken = network.extract(alternative, 1, false);
                    if (!taken.isEmpty()) {
                        stock.merge(new StackKey(alternative), -1L, Long::sum);
                        return taken;
                    }
                    stock.put(new StackKey(alternative), 0L);
                }
            }
            index = TerminalTransfer.pick(alternatives, this::inventoryCount);
            return index >= 0 ? fromInventory(alternatives.get(index), 1) : filledBucket(alternatives);
        }

        /**
         * Aucune reserve n'a le seau plein demande : un seau vide (mis de cote, du reseau, puis de l'inventaire) prend 1 000 mB du reseau en
         * ligne. Jamais de seau cree ; vide s'il manque le liquide ou le seau vide. Le liquide est verifie avant de prendre le seau, sur le
         * meme tick du serveur : le retrait qui suit le trouve.
         */
        private ItemStack filledBucket(List<ItemStack> alternatives) {
            if (network == null) {
                return ItemStack.EMPTY;
            }
            for (ItemStack alternative : alternatives) {
                FluidStack fluid = BucketFluids.fluidOf(alternative.copyWithCount(1));
                if (fluid.isEmpty() || network.extractFluid(fluid, BucketFluids.BUCKET, true).getAmount() < BucketFluids.BUCKET) {
                    continue;
                }
                if (emptyBucket().isEmpty()) {
                    return ItemStack.EMPTY;
                }
                network.extractFluid(fluid, BucketFluids.BUCKET, false);
                return alternative.copyWithCount(1);
            }
            return ItemStack.EMPTY;
        }

        /** Un seau vide pris aux piles mises de cote, sinon au reseau, sinon a l'inventaire ; vide s'il n'y en a nulle part. */
        private ItemStack emptyBucket() {
            ItemStack bucket = new ItemStack(Items.BUCKET);
            ItemStack taken = fromDisplaced(bucket, 1);
            if (taken.isEmpty()) {
                taken = network.extract(bucket, 1, false);
                if (!taken.isEmpty()) {
                    snapshot().merge(new StackKey(bucket), -1L, Long::sum);
                }
            }
            return taken.isEmpty() ? fromInventory(bucket, 1) : taken;
        }

        /**
         * Ajoute jusqu'a {@code count} exemplaires a {@code cell}, aux memes sources dans le meme ordre. Une source qui rend moins que prevu
         * laisse ce qu'elle a donne dans la case, et la suivante prend le relais : le jeu peut rester incomplet (K11).
         */
        void complete(ItemStack cell, int count) {
            int missing = count;
            ItemStack taken = fromDisplaced(cell, missing);
            cell.grow(taken.getCount());
            missing -= taken.getCount();
            if (missing > 0 && network != null) {
                taken = network.extract(cell.copyWithCount(1), missing, false);
                cell.grow(taken.getCount());
                StackKey key = new StackKey(cell);
                if (taken.getCount() < missing) {
                    snapshot().put(key, 0L);
                } else {
                    snapshot().merge(key, (long) -taken.getCount(), Long::sum);
                }
                missing -= taken.getCount();
            }
            if (missing > 0) {
                cell.grow(fromInventory(cell, missing).getCount());
            }
        }

        /** Ce que les trois reserves ont encore de cet objet : de quoi compter les jeux entiers. */
        long available(ItemStack stack) {
            return displacedCount(stack) + (network == null ? 0 : Math.max(0, snapshot().getOrDefault(new StackKey(stack), 0L)))
                    + inventoryCount(stack);
        }

        private Map<StackKey, Long> snapshot() {
            if (snapshot == null) {
                snapshot = new HashMap<>(network.counts());
            }
            return snapshot;
        }

        private long displacedCount(ItemStack stack) {
            long total = 0;
            for (Displaced pile : displaced) {
                if (ItemStack.isSameItemSameComponents(pile.stack(), stack)) {
                    total += pile.stack().getCount();
                }
            }
            return total;
        }

        /** Jusqu'a {@code count} exemplaires pris aux piles mises de cote de cet objet, la premiere d'abord. */
        private ItemStack fromDisplaced(ItemStack template, int count) {
            int got = 0;
            for (Displaced pile : displaced) {
                if (got < count && ItemStack.isSameItemSameComponents(pile.stack(), template)) {
                    int part = Math.min(count - got, pile.stack().getCount());
                    pile.stack().shrink(part);
                    got += part;
                }
            }
            return template.copyWithCount(got);
        }

        private long inventoryCount(ItemStack stack) {
            long total = 0;
            for (int slot = 0; slot < inventory.items.size(); slot++) {
                ItemStack have = inventory.items.get(slot);
                if (slot != lockedSlot() && ItemStack.isSameItemSameComponents(have, stack)) {
                    total += have.getCount();
                }
            }
            return total;
        }

        /** Jusqu'a {@code count} exemplaires pris aux 36 cases de l'inventaire (sans la case verrouillee), la premiere d'abord. */
        private ItemStack fromInventory(ItemStack template, int count) {
            int got = 0;
            for (int slot = 0; slot < inventory.items.size() && got < count; slot++) {
                if (slot != lockedSlot() && ItemStack.isSameItemSameComponents(inventory.items.get(slot), template)) {
                    got += inventory.removeItem(slot, count - got).getCount();
                }
            }
            return template.copyWithCount(got);
        }
    }

    @Override
    public void broadcastChanges() {
        refreshResult();
        super.broadcastChanges();
    }

    /**
     * Maj + clic : une case de la grille part dans l'inventaire, puis au reseau (ce qui ne tient nulle part reste dans la grille) ; une case
     * du joueur part au reseau, comme dans le terminal ; le resultat est traite par {@link #clicked}, jamais ici.
     */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < GRID_FIRST) {
            return super.quickMoveStack(player, index);
        }
        if (index == RESULT_SLOT || player.level().isClientSide()) {
            return ItemStack.EMPTY; // le reseau n'existe que cote serveur
        }
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack left = slot.getItem().copy();
        moveItemStackTo(left, 0, GRID_FIRST, false);
        StorageNetwork network = network();
        if (!left.isEmpty() && network != null && network.isActive()) {
            left = network.insert(left, false);
        }
        slot.set(left);
        syncSoon();
        return ItemStack.EMPTY;
    }

    /** Le bloc porte toujours son entite, et le joueur est a 8 blocs au plus. */
    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof CraftingTerminalBlockEntity && player.distanceToSqr(Vec3.atCenterOf(pos)) <= 64.0;
    }
}

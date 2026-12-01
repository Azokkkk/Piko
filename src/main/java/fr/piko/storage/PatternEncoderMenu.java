package fr.piko.storage;

import fr.piko.api.storage.StackKey;

import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.network.PatternEncoderNetworkPayload;
import fr.piko.network.PatternEncoderSyncPayload;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoMenus;
import fr.piko.storage.PatternEncoderBlockEntity.Mode;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import fr.piko.storage.craft.PatternHolder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Encodeur : deux onglets. L'etabli a sa grille 3x3 fantome (clic avec un objet = copie, main vide = vide la case) ; le traitement a
 * 12 cases fantomes (9 entrees, 3 sorties) qui ne sont pas des cases du menu : le client envoie ses clics par
 * {@code PatternEncoderSlotPayload}, et le serveur lit l'objet en main sans jamais le modifier. S'y ajoutent le motif vierge, la
 * sortie et les boutons. Le client ne voit l'onglet et les cases de traitement que par {@code PatternEncoderSyncPayload}.
 * <p>
 * Colle a un bloc du reseau ({@link PatternEncoderBlockEntity#network}), le menu envoie au client, une fois par seconde et seulement quand
 * elle change, la liste de ce que ce reseau sait fabriquer ({@link PatternEncoderNetworkPayload}) : l'ecran marque les ingredients deja
 * automatises, et le « + » de JEI les colore. Le serveur choisit alors l'alternative de chaque case du « + » ({@link #preference}).
 * Sans reseau voisin, rien ne change : pas de marque, et le choix d'avant (l'inventaire du joueur, puis la premiere).
 */
public class PatternEncoderMenu extends AbstractContainerMenu {
    public static final int ENCODE = 0;
    public static final int MODE_CRAFTING = 1;
    public static final int MODE_PROCESSING = 2;
    public static final int TOGGLE_SUBSTITUTE = 3;
    public static final int CYCLE_OUTPUTS = 4;
    public static final int CLEAR = 5;
    public static final int TOGGLE_FLUIDS = 6;
    /** Cases fantomes du traitement : 9 entrees (0 a 8) puis 3 sorties (9 a 11). */
    public static final int PROCESSING_SLOTS = PatternEncoderBlockEntity.PROCESSING_INPUTS + PatternEncoderBlockEntity.PROCESSING_OUTPUTS;
    /** Un objet : 1 ou 16 par cran ; un liquide : 100 ou 1 000 mB. */
    private static final int ITEM_STEP = 1, ITEM_STEP_FAST = 16, FLUID_STEP = 100, FLUID_STEP_FAST = 1000;
    /** Un conteneur plein de liquide donne ce liquide en cette quantite, quelle que soit sa contenance. */
    private static final int CONTAINER_FLUID = 1000;

    // coin haut gauche des objets : la grille (ou les entrees), la colonne de resultat (l'apercu ou les sorties), le motif vierge et la sortie
    public static final int GRID_X = 26, GRID_Y = 35, RESULT_X = 107, BLANK_X = 146, BLANK_Y = 35, OUTPUT_X = 146, OUTPUT_Y = 71;
    public static final int INVENTORY_Y = 120;
    private static final int INVENTORY_START = 11;
    /** L'etat du reseau voisin part au plus une fois par seconde, comme le contenu du terminal. */
    private static final int NETWORK_INTERVAL_TICKS = 20;

    /** Une action sur une case de traitement, dans l'ordre de son numero sur le reseau. */
    public enum SlotAction {
        LEFT, RIGHT, WHEEL_UP, WHEEL_DOWN, WHEEL_UP_FAST, WHEEL_DOWN_FAST;

        private static final SlotAction[] ALL = values();

        /** L'action de ce numero, ou null s'il n'y en a pas : un paquet forge ne fait pas d'exception. */
        @Nullable
        public static SlotAction of(int id) {
            return id >= 0 && id < ALL.length ? ALL[id] : null;
        }
    }

    private final ContainerLevelAccess access;
    private final Container grid;
    @Nullable
    private final PatternEncoderBlockEntity encoder;
    private final Player player;
    /** Derniere revision envoyee a ce joueur (-1 : rien encore, l'ouverture envoie tout). */
    private int sentRevision = -1;
    // ce que le client sait de l'encodeur, par le paquet de synchronisation (le serveur lit l'encodeur lui-meme)
    private Mode viewMode = Mode.CRAFTING;
    private boolean viewSubstitutes;
    private boolean viewFluids = true;
    private List<Optional<CraftingMemory.Contents.Entry>> viewCells = emptyCells();
    // ce que le client sait du reseau voisin ; sur le serveur, ce qui lui a ete envoye
    private boolean viewLinked;
    private Set<CraftKey> viewCraftables = Set.of();
    private int networkCooldown;
    @Nullable
    private PatternEncoderNetworkPayload sentNetwork;
    // le choix des alternatives, lu au plus une fois par tick : un client qui enverrait mille « + » dans le meme tick ne fait pas relire mille
    // fois le stock du reseau (le terminal de fabrication, lui, n'en accepte qu'un par tick)
    @Nullable
    private EncoderFill.Preference preference;
    private long preferenceTick = Long.MIN_VALUE;

    public static PatternEncoderMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new PatternEncoderMenu(id, inventory, buf.readBlockPos());
    }

    public PatternEncoderMenu(int id, Inventory inventory, BlockPos pos) {
        super(PikoMenus.PATTERN_ENCODER.get(), id);
        this.player = inventory.player;
        this.access = ContainerLevelAccess.create(player.level(), pos);
        this.encoder = !player.level().isClientSide && player.level().getBlockEntity(pos) instanceof PatternEncoderBlockEntity be ? be : null;
        this.grid = encoder != null ? new GridView(encoder) : new SimpleContainer(9);
        IItemHandler items = encoder != null ? encoder.items() : new ItemStackHandler(2);
        for (int i = 0; i < 9; i++) {
            addSlot(new Slot(grid, i, GRID_X + (i % 3) * 18, GRID_Y + (i / 3) * 18) {
                @Override
                public boolean mayPickup(Player p) {
                    return false;
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                /** Dans l'onglet traitement, la grille d'etabli n'est ni dessinee ni cliquable. */
                @Override
                public boolean isActive() {
                    return mode() == Mode.CRAFTING;
                }
            });
        }
        addSlot(new SlotItemHandler(items, PatternEncoderBlockEntity.BLANK, BLANK_X, BLANK_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(PikoItems.BLANK_PATTERN.get());
            }
        });
        addSlot(new SlotItemHandler(items, PatternEncoderBlockEntity.OUTPUT, OUTPUT_X, OUTPUT_Y) {
            /** On y pose un motif deja grave, de l'un ou l'autre type, pour le regraver sans prendre de vierge. */
            @Override
            public boolean mayPlace(ItemStack stack) {
                return PatternEncoderBlockEntity.isEngraved(stack);
            }
        });
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
        }
    }

    /**
     * Le menu d'encodeur ouvert de ce joueur, s'il a cet identifiant et que le joueur peut s'en servir (ni spectateur, ni trop loin) ;
     * sinon {@code null}. C'est la garde commune des paquets du client : un autre menu ou un autre identifiant ne mene a rien.
     */
    @Nullable
    public static PatternEncoderMenu openFor(ServerPlayer player, int containerId) {
        return player.containerMenu instanceof PatternEncoderMenu menu && menu.containerId == containerId && !player.isSpectator()
                && menu.stillValid(player) ? menu : null;
    }

    /** Coin haut gauche (en pixels du panneau) de l'objet d'une case de traitement, de 0 a 11. */
    public static int cellX(int cell) {
        return cell < PatternEncoderBlockEntity.PROCESSING_INPUTS ? GRID_X + (cell % 3) * 18 : RESULT_X;
    }

    public static int cellY(int cell) {
        return cell < PatternEncoderBlockEntity.PROCESSING_INPUTS ? GRID_Y + (cell / 3) * 18 : GRID_Y + (cell - PatternEncoderBlockEntity.PROCESSING_INPUTS) * 18;
    }

    private static List<Optional<CraftingMemory.Contents.Entry>> emptyCells() {
        return Collections.nCopies(PROCESSING_SLOTS, Optional.empty());
    }

    /**
     * Cette pile peut-elle etre gravee dans un motif ? C'est {@link PatternStacks#encodable}, juge avec les registres du monde du joueur : le
     * client (cases, JEI) et le serveur en jugent pareil, et le serveur ne croit que lui-meme.
     */
    public boolean mayEncode(ItemStack stack) {
        return PatternStacks.encodable(stack, player.level().registryAccess());
    }

    /** Le meme predicat pour un liquide : un {@link FluidStack} porte des composants comme un objet, et un client modifie en envoie ce qu'il veut. */
    public boolean mayEncode(FluidStack fluid) {
        return PatternStacks.encodable(fluid, player.level().registryAccess());
    }

    // le meme jugement pour une cle, sans rien dire au joueur : sert au choix d'une alternative, la pose dit ensuite ce qu'elle refuse
    private boolean encodable(CraftKey key) {
        return switch (key) {
            case CraftKey.ItemKey item -> mayEncode(item.stack().stack());
            case CraftKey.FluidKey fluid -> mayEncode(fluid.template());
            case CraftKey.ChemicalKey chemical -> MekanismCompat.accepts(chemical.id());
        };
    }

    // vrai si la pile peut entrer dans un motif ; sinon le joueur (cote serveur) le lit dans la barre d'action, avec le nom de la pile
    private boolean allow(ItemStack stack) {
        return allowed(mayEncode(stack), stack.getHoverName());
    }

    private boolean allow(FluidStack fluid) {
        return allowed(mayEncode(fluid), fluid.getHoverName());
    }

    // une ressource tiree d'un paquet ou de la main : l'objet ou le liquide de sa cle
    private boolean allow(CraftKey key) {
        return switch (key) {
            case CraftKey.ItemKey item -> allow(item.stack().stack());
            case CraftKey.FluidKey fluid -> allow(fluid.template());
            // un produit chimique : connu de Mekanism et pas radioactif, comme pour les disques chimiques
            case CraftKey.ChemicalKey chemical -> {
                boolean ok = MekanismCompat.accepts(chemical.id());
                if (!ok && player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.displayClientMessage(Component.translatable("message.piko.encoder.radioactive", chemical.name()), true);
                }
                yield ok;
            }
        };
    }

    private boolean allowed(boolean ok, Component name) {
        if (!ok) {
            tell(name);
        }
        return ok;
    }

    // dit au joueur (cote serveur, dans la barre d'action) qu'une pile ne peut pas etre gravee dans un motif
    private void tell(Component name) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable("message.piko.encoder.refused", name), true);
        }
    }

    /** L'onglet affiche : celui de l'encodeur sur le serveur, celui que le serveur a envoye sur le client. */
    public Mode mode() {
        return encoder != null ? encoder.mode() : viewMode;
    }

    public boolean substitutes() {
        return encoder != null ? encoder.substitutes() : viewSubstitutes;
    }

    public boolean fluids() {
        return encoder != null ? encoder.fluids() : viewFluids;
    }

    /** Une case de traitement, de 0 a 11 (9 entrees puis 3 sorties) ; vide hors de ces bornes. */
    public Optional<CraftingMemory.Contents.Entry> processingCell(int cell) {
        if (cell < 0 || cell >= PROCESSING_SLOTS) {
            return Optional.empty();
        }
        return encoder != null ? encoder.processing(cell) : viewCells.get(cell);
    }

    /** Cote client : ce que le serveur vient d'envoyer. Les listes sont completees ou coupees a 9 entrees et 3 sorties. */
    public void applySync(PatternEncoderSyncPayload payload) {
        viewMode = Mode.of(payload.mode());
        viewSubstitutes = payload.substitutes();
        viewFluids = payload.fluids();
        List<Optional<CraftingMemory.Contents.Entry>> cells = new ArrayList<>(emptyCells());
        for (int i = 0; i < PatternEncoderBlockEntity.PROCESSING_INPUTS && i < payload.inputs().size(); i++) {
            cells.set(i, payload.inputs().get(i));
        }
        for (int i = 0; i < PatternEncoderBlockEntity.PROCESSING_OUTPUTS && i < payload.outputs().size(); i++) {
            cells.set(PatternEncoderBlockEntity.PROCESSING_INPUTS + i, payload.outputs().get(i));
        }
        viewCells = List.copyOf(cells);
    }

    /**
     * Ce que le reseau voisin sait fabriquer, recu du serveur. Le serveur s'en sert aussi : il garde ce qu'il a envoye, et le menu
     * repond alors pareil des deux cotes.
     */
    public void applyNetwork(PatternEncoderNetworkPayload payload) {
        viewLinked = payload.linked();
        viewCraftables = payload.linked() ? Set.copyOf(payload.craftables()) : Set.of();
    }

    /** Vrai si l'encodeur lit un reseau en ligne (un bloc du reseau lui est colle), d'apres le dernier etat envoye. */
    public boolean linked() {
        return viewLinked;
    }

    /** Vrai si le reseau voisin a un motif dont c'est la sortie principale (d'apres le dernier etat envoye). Toujours faux sans reseau. */
    public boolean craftable(CraftKey key) {
        return key != null && viewCraftables.contains(key);
    }

    public boolean craftable(ItemStack stack) {
        return !stack.isEmpty() && craftable(CraftKey.of(stack));
    }

    /**
     * Cote serveur : l'etat du reseau voisin, tel qu'il partirait au client. Hors ligne (aucun reseau voisin en ligne) : rien de fabricable.
     */
    public PatternEncoderNetworkPayload networkState() {
        StorageNetwork network = encoder != null ? encoder.network() : null;
        return network == null ? PatternEncoderNetworkPayload.offline(containerId)
                : PatternEncoderNetworkPayload.fitting(containerId, true, craftablesOf(network), player.level().registryAccess());
    }

    /**
     * Les sorties principales des motifs portes par le reseau (processeurs, fournisseurs), une fois chacune, dans l'ordre des porteurs : les
     * objets, les liquides et les produits chimiques. Comme pour le terminal, une sortie secondaire n'y est pas.
     */
    static List<CraftKey> craftablesOf(StorageNetwork network) {
        Set<CraftKey> keys = new LinkedHashSet<>();
        for (PatternHolder holder : network.patternHolders()) {
            for (Pattern pattern : holder.heldPatterns()) {
                CraftKey output = pattern.primaryOutput();
                if (output != null && !ProcessingPattern.isEmpty(output)) {
                    keys.add(output);
                }
            }
        }
        return List.copyOf(keys);
    }

    /**
     * Cote serveur : l'ordre du choix des alternatives du « + » de JEI. Avec un reseau voisin en ligne : ce qu'il sait fabriquer, puis
     * ce qu'il a en stock (objets, liquides, produits chimiques), puis ce que le joueur a dans son inventaire, puis la premiere. Sans reseau :
     * l'inventaire, puis la premiere, comme avant. Le reseau (ses motifs, son stock) est relu au plus une fois par tick ; l'inventaire, a chaque
     * question.
     */
    public EncoderFill.Preference preference() {
        long now = player.level().getGameTime();
        if (preference == null || preferenceTick != now) {
            preference = readPreference();
            preferenceTick = now;
        }
        return preference;
    }

    private EncoderFill.Preference readPreference() {
        Predicate<CraftKey> inInventory = key -> key instanceof CraftKey.ItemKey item
                && player.getInventory().contains(have -> ItemStack.isSameItemSameComponents(have, item.stack().stack()));
        StorageNetwork network = encoder != null ? encoder.network() : null;
        if (network == null) {
            return new EncoderFill.Preference(key -> false, key -> false, inInventory);
        }
        Set<CraftKey> craftables = new HashSet<>(craftablesOf(network));
        Map<StackKey, Long> items = network.counts();
        Map<ResourceLocation, Long> chemicals = network.chemicals();
        Predicate<CraftKey> inNetwork = key -> switch (key) {
            case CraftKey.ItemKey item -> items.getOrDefault(item.stack(), 0L) > 0;
            case CraftKey.FluidKey fluid -> network.fluidAmount(fluid.template()) > 0;
            case CraftKey.ChemicalKey chemical -> chemicals.getOrDefault(chemical.id(), 0L) > 0;
        };
        return new EncoderFill.Preference(craftables::contains, inNetwork, inInventory);
    }

    /** Les 9 objets de la grille (cote client, pour l'apercu de la recette). */
    public List<ItemStack> gridItems() {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            out.add(slots.get(i).getItem());
        }
        return out;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (encoder != null && player instanceof ServerPlayer serverPlayer && encoder.revision() != sentRevision) {
            sentRevision = encoder.revision();
            PacketDistributor.sendToPlayer(serverPlayer, PatternEncoderSyncPayload.of(containerId, encoder));
        }
        if (encoder != null && player instanceof ServerPlayer serverPlayer && --networkCooldown <= 0) {
            networkCooldown = NETWORK_INTERVAL_TICKS;
            PatternEncoderNetworkPayload state = networkState();
            if (!state.equals(sentNetwork)) {
                sentNetwork = state;
                applyNetwork(state);
                PacketDistributor.sendToPlayer(serverPlayer, state);
            }
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= 0 && slotId < 9) {
            // la grille d'etabli est inactive dans l'onglet traitement : un clic force n'y fait rien
            if (mode() == Mode.CRAFTING) {
                ItemStack carried = getCarried();
                // une pile que le motif ne peut pas garder (boite pleine, motif grave...) n'entre pas : la case ne change pas
                if (carried.isEmpty() || allow(carried)) {
                    grid.setItem(slotId, carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
                }
            }
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (encoder == null) {
            return false;
        }
        return switch (id) {
            case ENCODE -> encode();
            case MODE_CRAFTING -> change(() -> encoder.setMode(Mode.CRAFTING));
            case MODE_PROCESSING -> change(() -> encoder.setMode(Mode.PROCESSING));
            // chaque reglage appartient a son onglet : depuis l'autre, il ne fait rien
            case TOGGLE_SUBSTITUTE -> encoder.mode() == Mode.CRAFTING && change(encoder::toggleSubstitutes);
            case TOGGLE_FLUIDS -> encoder.mode() == Mode.CRAFTING && change(encoder::toggleFluids);
            case CYCLE_OUTPUTS -> encoder.mode() == Mode.PROCESSING && change(encoder::cycleOutputs);
            case CLEAR -> change(encoder::clear);
            default -> false;
        };
    }

    // « Encoder » : si rien ne se grave parce qu'une pile du motif est refusee (une case d'avant la regle, le resultat d'une recette qui recopie un
    // contenu), le joueur le lit, avec le nom de la pile, au lieu d'un bouton qui ne fait rien. Le nom vient de la meme passe que la gravure :
    // un clic rate ne cherche la recette qu'une fois
    private boolean encode() {
        if (encoder.encode()) {
            return true;
        }
        Component refused = encoder.lastRefused();
        if (refused != null) {
            tell(refused);
        }
        return false;
    }

    // vrai si l'action a change quelque chose
    private boolean change(Runnable action) {
        int before = encoder.revision();
        action.run();
        return encoder.revision() != before;
    }

    /**
     * Un clic ou un cran de molette sur une case de traitement. L'objet en main est lu sur le menu du joueur et n'est jamais modifie :
     * la case n'est qu'une consigne, rien n'est pris au joueur. Une case hors de [0, 12) est ignoree.
     * <ul>
     * <li>clic gauche avec un objet : cet objet, de la quantite de la pile (au plus le maximum de la cle). Un seau plein est un objet ;</li>
     * <li>clic droit avec un conteneur plein : son liquide, 1 000 mB ; avec une cuve chimique pleine : son produit chimique, 1 000 mB ; avec un
     * autre objet : cet objet, x1 ;</li>
     * <li>l'un ou l'autre main vide : la case est videe ;</li>
     * <li>molette sur une case remplie : objet +-1 (Maj : +-16), liquide ou produit chimique +-100 mB (Maj : +-1 000 mB), dans [1, maximum].
     * Case vide : rien.</li>
     * </ul>
     * Une ressource que le motif ne peut pas garder ({@link #mayEncode}) ne change pas la case : le joueur en est prevenu.
     */
    public void slotAction(ServerPlayer player, int slot, SlotAction action) {
        if (encoder == null || slot < 0 || slot >= PROCESSING_SLOTS) {
            return;
        }
        ItemStack carried = player.containerMenu.getCarried();
        switch (action) {
            case LEFT -> setFromHand(slot, carried.isEmpty() ? null : leftClickEntry(carried));
            case RIGHT -> setFromHand(slot, carried.isEmpty() ? null : rightClickEntry(carried));
            case WHEEL_UP, WHEEL_DOWN, WHEEL_UP_FAST, WHEEL_DOWN_FAST -> wheel(slot, action);
        }
    }

    // pose la ressource tiree de la main (null : main vide, la case se vide) ; une ressource que le motif ne peut pas garder n'est pas posee
    private void setFromHand(int slot, @Nullable CraftingMemory.Contents.Entry entry) {
        if (entry != null && !allow(entry.key())) {
            return;
        }
        encoder.setProcessing(slot, entry);
    }

    /**
     * Fixe la quantite exacte d'une case de traitement remplie : 0 ou moins la vide, sinon la quantite est ramenee au maximum de sa cle.
     * Une case vide ou hors de [0, 12) est ignoree : la saisie ne cree jamais de ressource, elle regle ce qui est deja la.
     */
    public void setAmount(int slot, long amount) {
        if (encoder == null || slot < 0 || slot >= PROCESSING_SLOTS) {
            return;
        }
        encoder.processing(slot).ifPresent(entry -> encoder.setProcessing(slot, amount <= 0 ? null : new CraftingMemory.Contents.Entry(entry.key(), amount)));
    }

    /**
     * Remplit la grille de l'etabli (transfert de JEI) : l'onglet passe a l'etabli, chaque case recoit 1 objet de {@code grid} (vide si
     * la liste est plus courte ; ce qui depasse 9 cases est ignore). Une pile que le motif ne peut pas garder ({@link #mayEncode}) est sautee :
     * sa case reste vide, les autres sont remplies (le client a deja ecarte ce qu'il savait refuse, le serveur ne le croit pas). Seules les
     * cases fantomes changent : ni l'objet porte, ni l'inventaire, ni les motifs, ni le traitement ne sont touches.
     */
    public void fillCrafting(List<ItemStack> grid) {
        if (encoder == null) {
            return;
        }
        encoder.setMode(Mode.CRAFTING);
        for (int i = 0; i < 9; i++) {
            ItemStack wanted = i < grid.size() && !grid.get(i).isEmpty() ? grid.get(i).copyWithCount(1) : ItemStack.EMPTY;
            if (!wanted.isEmpty() && !allow(wanted)) {
                wanted = ItemStack.EMPTY;
            }
            if (!ItemStack.matches(encoder.grid().get(i), wanted)) {
                encoder.setGrid(i, wanted);
            }
        }
    }

    /**
     * Le « + » de JEI vers l'etabli, avec les alternatives de chaque case : le serveur choisit, dans chaque case, l'alternative la
     * mieux placee selon {@link #preference} parmi celles que le motif peut garder, puis remplit la grille ({@link #fillCrafting}). Une case
     * vide (liste vide) reste vide ; au-dela de 9 cases, le reste est ignore.
     */
    public void fillCraftingChoices(List<List<ItemStack>> cases) {
        if (encoder == null) {
            return;
        }
        EncoderFill.Preference preference = preference();
        List<ItemStack> grid = new ArrayList<>(9);
        for (int i = 0; i < 9 && i < cases.size(); i++) {
            grid.add(EncoderFill.pick(cases.get(i), preference, this::mayEncode));
        }
        fillCrafting(grid);
    }

    /**
     * Le « + » de JEI vers le traitement, avec les alternatives de chaque entree : le serveur choisit selon {@link #preference}
     * ({@link EncoderFill#condenseChoices}), additionne les cles identiques, puis remplit ({@link #fillProcessing}). Les sorties n'ont pas de
     * choix. Si les choix donnent plus d'entrees differentes que les 9 cases du motif, rien n'est rempli et le joueur le lit dans la barre
     * d'action : couper la derniere entree sans rien dire graverait un motif auquel il manque un ingredient.
     */
    public void fillProcessingChoices(List<List<CraftingMemory.Contents.Entry>> inputs, List<CraftingMemory.Contents.Entry> outputs) {
        if (encoder == null) {
            return;
        }
        List<CraftingMemory.Contents.Entry> chosen = EncoderFill.condenseChoices(inputs, preference(), this::encodable);
        if (chosen.size() > PatternEncoderBlockEntity.PROCESSING_INPUTS) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.displayClientMessage(Component.translatable("message.piko.encoder.too_many_inputs", chosen.size(),
                        PatternEncoderBlockEntity.PROCESSING_INPUTS), true);
            }
            return;
        }
        fillProcessing(chosen, outputs);
    }

    /**
     * Remplit le traitement (transfert de JEI) : l'onglet passe au traitement et ses 12 cases sont remplacees. Les cles vides (air,
     * liquide vide) sont retirees, ainsi que les objets et les liquides que le motif ne peut pas garder ({@link #mayEncode}), les quantites ramenees dans [1,
     * maximum de la cle], les ressources tassees vers la premiere case ; ce qui depasse 9 entrees ou 3 sorties est ignore. Les cases de
     * l'etabli et les vraies cases ne sont pas touchees.
     */
    public void fillProcessing(List<CraftingMemory.Contents.Entry> inputs, List<CraftingMemory.Contents.Entry> outputs) {
        if (encoder == null) {
            return;
        }
        encoder.setMode(Mode.PROCESSING);
        fillCells(0, PatternEncoderBlockEntity.PROCESSING_INPUTS, inputs);
        fillCells(PatternEncoderBlockEntity.PROCESSING_INPUTS, PatternEncoderBlockEntity.PROCESSING_OUTPUTS, outputs);
    }

    private void fillCells(int from, int count, List<CraftingMemory.Contents.Entry> entries) {
        List<CraftingMemory.Contents.Entry> kept = new ArrayList<>();
        for (CraftingMemory.Contents.Entry entry : entries) {
            CraftingMemory.Contents.Entry clamped = EncoderFill.clamp(entry);
            if (clamped != null && !allow(clamped.key())) {
                continue;
            }
            if (clamped != null && kept.size() < count) {
                kept.add(clamped);
            }
        }
        for (int i = 0; i < count; i++) {
            encoder.setProcessing(from + i, i < kept.size() ? kept.get(i) : null);
        }
    }

    /**
     * Un objet ou un liquide glisse depuis JEI sur une case de l'onglet courant : la grille de l'etabli (0 a 8, des objets seulement, x1) ou
     * les 12 cases du traitement (la quantite du paquet, ramenee dans [1, maximum de la cle]). Exactement un des deux est attendu : un objet
     * ou un liquide vide, les deux a la fois, aucun, un liquide sur la grille, une case hors de l'onglet ou un objet ou un liquide que le motif ne
     * peut pas garder ({@link #mayEncode}) ne font rien. La case est remplacee ; ni l'objet porte, ni l'inventaire, ni les motifs ne sont touches.
     */
    public void setGhost(int slot, @Nullable ItemStack item, @Nullable FluidStack fluid) {
        boolean hasItem = item != null && !item.isEmpty();
        boolean hasFluid = fluid != null && !fluid.isEmpty();
        if (encoder == null || hasItem == hasFluid || hasItem && !allow(item) || hasFluid && !allow(fluid)) {
            return;
        }
        if (encoder.mode() == Mode.CRAFTING) {
            ItemStack wanted = hasItem ? item.copyWithCount(1) : ItemStack.EMPTY;
            if (hasItem && slot >= 0 && slot < 9 && !ItemStack.matches(encoder.grid().get(slot), wanted)) {
                encoder.setGrid(slot, wanted);
            }
            return;
        }
        if (slot >= 0 && slot < PROCESSING_SLOTS) {
            encoder.setProcessing(slot, EncoderFill.clamp(hasItem ? new CraftingMemory.Contents.Entry(CraftKey.of(item), item.getCount())
                    : new CraftingMemory.Contents.Entry(CraftKey.of(fluid), fluid.getAmount())));
        }
    }

    // l'objet en main (un seau plein est un objet), de la quantite de la pile
    private static CraftingMemory.Contents.Entry leftClickEntry(ItemStack carried) {
        CraftKey key = CraftKey.of(carried);
        return new CraftingMemory.Contents.Entry(key, Math.min(carried.getCount(), ProcessingPattern.maxAmount(key)));
    }

    // le liquide d'un conteneur plein, sinon le produit chimique d'une cuve chimique pleine, sinon l'objet x1
    private static CraftingMemory.Contents.Entry rightClickEntry(ItemStack carried) {
        return FluidUtil.getFluidContained(carried).map(fluid -> new CraftingMemory.Contents.Entry(CraftKey.of(fluid), CONTAINER_FLUID))
                .orElseGet(() -> {
                    ResourceLocation chemical = MekanismCompat.chemicalIn(carried);
                    return chemical != null ? new CraftingMemory.Contents.Entry(CraftKey.chemical(chemical), CONTAINER_FLUID)
                            : new CraftingMemory.Contents.Entry(CraftKey.of(carried), 1);
                });
    }

    private void wheel(int slot, SlotAction action) {
        Optional<CraftingMemory.Contents.Entry> current = encoder.processing(slot);
        if (current.isEmpty()) {
            return;
        }
        CraftingMemory.Contents.Entry entry = current.get();
        boolean fast = action == SlotAction.WHEEL_UP_FAST || action == SlotAction.WHEEL_DOWN_FAST;
        boolean up = action == SlotAction.WHEEL_UP || action == SlotAction.WHEEL_UP_FAST;
        long step = entry.key().inMillibuckets() ? (fast ? FLUID_STEP_FAST : FLUID_STEP) : (fast ? ITEM_STEP_FAST : ITEM_STEP);
        long next = Math.max(1, Math.min(ProcessingPattern.maxAmount(entry.key()), entry.amount() + (up ? step : -step)));
        encoder.setProcessing(slot, new CraftingMemory.Contents.Entry(entry.key(), next));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index < 9 || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;
        if (index < INVENTORY_START) {
            moved = moveItemStackTo(stack, INVENTORY_START, slots.size(), true);
        } else if (stack.is(PikoItems.BLANK_PATTERN.get())) {
            moved = moveItemStackTo(stack, 9, 10, false);
        } else {
            moved = PatternEncoderBlockEntity.isEngraved(stack) && moveItemStackTo(stack, 10, 11, false);
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, PikoBlocks.PATTERN_ENCODER.get());
    }

    /** Vue « Container » de la grille de l'encodeur (cote serveur). */
    private static final class GridView extends SimpleContainer {
        private final PatternEncoderBlockEntity encoder;

        GridView(PatternEncoderBlockEntity encoder) {
            super(9);
            this.encoder = encoder;
        }

        @Override
        public ItemStack getItem(int slot) {
            return encoder.grid().get(slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            encoder.setGrid(slot, stack);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            return ItemStack.EMPTY;
        }
    }
}

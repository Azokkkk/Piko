package fr.piko.filter;

import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoMenus;
import fr.piko.storage.PatternStacks;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Reglage d'un filtre tenu en main : {@value PikoFilter#SIZE} cases « fantomes » (un clic y copie l'objet tenu sans le consommer, main vide
 * pour vider la case ; clic droit main vide sur une case remplie : l'etiquette suivante de son objet), un bouton liste blanche / liste noire et
 * un bouton « composants exacts ». Tout est ecrit dans l'objet filtre.
 * <p>
 * L'ecran lit les etiquettes par des valeurs synchronisees ({@link #tagIndex}) : le rang de l'etiquette parmi celles du modele, que le client
 * connait aussi (les etiquettes sont envoyees par le serveur). Pas de paquet a nous : le clic est celui de Minecraft.
 */
public class PikoFilterMenu extends AbstractContainerMenu {
    public static final int TOGGLE = 0;
    public static final int TOGGLE_EXACT = 1;
    public static final int COLUMNS = 9;
    public static final int GHOST_Y = 30;
    public static final int BUTTON_Y = 70;
    public static final int INVENTORY_Y = 104;
    /** Valeur d'une case dont l'etiquette n'est plus parmi celles de son objet (pack de donnees change) : l'ecran montre « # » sans nom. */
    public static final int UNKNOWN_TAG = 999;
    private final Player player;
    private final InteractionHand hand;
    private final SimpleContainer ghosts = new SimpleContainer(PikoFilter.SIZE);
    private final PikoFilter.SlotTag[] tags = new PikoFilter.SlotTag[PikoFilter.SIZE];
    private final DataSlot[] tagIndex = new DataSlot[PikoFilter.SIZE];
    private final DataSlot blacklist = DataSlot.standalone();
    private final DataSlot exact = DataSlot.standalone();

    public static PikoFilterMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        return new PikoFilterMenu(id, inventory, buf.readEnum(InteractionHand.class));
    }

    public PikoFilterMenu(int id, Inventory inventory, InteractionHand hand) {
        super(PikoMenus.PIPE_FILTER.get(), id);
        this.player = inventory.player;
        this.hand = hand;
        PikoFilter filter = PikoFilterItem.filter(player.getItemInHand(hand));
        for (int i = 0; i < PikoFilter.SIZE; i++) {
            ghosts.setItem(i, filter.get(i).copy());
            tags[i] = filter.tag(i);
            addSlot(new Slot(ghosts, i, 8 + (i % COLUMNS) * 18, GHOST_Y + (i / COLUMNS) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            });
            tagIndex[i] = addDataSlot(DataSlot.standalone());
        }
        blacklist.set(filter.blacklist() ? 1 : 0);
        exact.set(filter.exact() ? 1 : 0);
        addDataSlot(blacklist);
        addDataSlot(exact);
        refreshTagIndex();
        int locked = hand == InteractionHand.MAIN_HAND ? inventory.selected : -1;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            int index = col;
            addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58) {
                @Override
                public boolean mayPickup(Player player) {
                    return index != locked; // le filtre en cours de reglage ne bouge pas
                }
            });
        }
    }

    public boolean isBlacklist() {
        return blacklist.get() == 1;
    }

    public boolean isExact() {
        return exact.get() == 1;
    }

    /**
     * L'etiquette de la case telle que l'ecran la voit : {@code null} sans etiquette ; une etiquette au nom vide si elle n'est plus parmi
     * celles de son objet ({@link #UNKNOWN_TAG}).
     */
    @Nullable
    public PikoFilter.SlotTag shownTag(int slot) {
        int index = tagIndex[slot].get();
        if (index <= 0) {
            return null;
        }
        List<PikoFilter.SlotTag> choices = PikoFilter.WORLD.tagsOf(ghosts.getItem(slot));
        return index <= choices.size() ? choices.get(index - 1).at(slot) : null;
    }

    /** Vrai si la case porte une etiquette (connue ou non). */
    public boolean hasTag(int slot) {
        return tagIndex[slot].get() > 0;
    }

    // le rang de chaque etiquette parmi celles de son modele (0 : aucune)
    private void refreshTagIndex() {
        for (int i = 0; i < PikoFilter.SIZE; i++) {
            int index = 0;
            if (tags[i] != null) {
                List<PikoFilter.SlotTag> choices = PikoFilter.WORLD.tagsOf(ghosts.getItem(i));
                index = UNKNOWN_TAG;
                for (int c = 0; c < choices.size(); c++) {
                    if (choices.get(c).sameTag(tags[i])) {
                        index = c + 1;
                        break;
                    }
                }
            }
            tagIndex[i].set(index);
        }
    }

    // le modele que le filtre garde de cette pile : un exemplaire. Une pile que PatternStacks refuse (elle porte un contenu, un motif grave, ou
    // pese trop) donne l'objet nu : hors mode exact le filtre ne compare que l'objet, rien ne change pour le joueur et rien ne se refuse, comme a
    // la lecture d'un filtre deja en service. Sans cela, le filtre garderait une copie qui pourrait entrer dans un objet qui entre dans un
    // filtre... (voir PatternStacks)
    private ItemStack model(ItemStack stack) {
        return PatternStacks.encodable(stack, player.level().registryAccess()) ? stack.copyWithCount(1) : PatternStacks.bare(stack);
    }

    private void save() {
        refreshTagIndex();
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof PikoFilterItem)) {
            return;
        }
        PikoFilter filter = new PikoFilter(List.of(), List.of(), isBlacklist(), isExact());
        for (int i = 0; i < PikoFilter.SIZE; i++) {
            filter = filter.with(i, ghosts.getItem(i)).withTag(i, tags[i]);
        }
        held.set(PikoDataComponents.PIPE_FILTER.get(), filter);
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= 0 && slotId < PikoFilter.SIZE) {
            ItemStack carried = getCarried();
            ItemStack ghost = ghosts.getItem(slotId);
            if (carried.isEmpty() && type == ClickType.PICKUP && button == 1) {
                // clic droit main vide : l'etiquette suivante de l'objet de la case (aucune, puis chacune, puis aucune)
                if (!ghost.isEmpty()) {
                    tags[slotId] = PikoFilter.nextTag(tags[slotId], PikoFilter.WORLD.tagsOf(ghost));
                    save();
                }
                return;
            }
            ghosts.setItem(slotId, carried.isEmpty() ? ItemStack.EMPTY : model(carried));
            tags[slotId] = null;
            save();
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == TOGGLE) {
            blacklist.set(isBlacklist() ? 0 : 1);
            save();
            return true;
        }
        if (id == TOGGLE_EXACT) {
            exact.set(isExact() ? 0 : 1);
            save();
            return true;
        }
        return false;
    }

    /** Maj + clic dans l'inventaire : copie l'objet dans la premiere case libre du filtre. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= PikoFilter.SIZE && slots.get(index).hasItem()) {
            ItemStack stack = slots.get(index).getItem();
            for (int i = 0; i < PikoFilter.SIZE; i++) {
                if (tags[i] == null && ItemStack.isSameItem(ghosts.getItem(i), stack)) {
                    return ItemStack.EMPTY;
                }
            }
            for (int i = 0; i < PikoFilter.SIZE; i++) {
                if (ghosts.getItem(i).isEmpty()) {
                    ghosts.setItem(i, model(stack));
                    tags[i] = null;
                    save();
                    break;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.getItemInHand(hand).getItem() instanceof PikoFilterItem;
    }
}

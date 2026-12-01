package fr.piko.client.screen;

import fr.piko.network.PatternAccessClickPayload;
import fr.piko.network.PatternAccessQuickMovePayload;
import fr.piko.storage.Pattern;
import fr.piko.storage.PatternAccessMenu;
import fr.piko.storage.PatternAccessView;
import fr.piko.storage.PatternAccessView.Filter;
import fr.piko.storage.PatternAccessView.Header;
import fr.piko.storage.PatternAccessView.HolderRow;
import fr.piko.storage.PatternAccessView.Row;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Terminal d'acces aux motifs : les porteurs du reseau en groupes, six rangees a la fois. Un en-tete montre l'icone et le nom du groupe
 * (« (n) » quand il a plusieurs porteurs) ; un porteur montre ses neuf cases, chacune avec l'icone du produit de son motif. Un motif qu'on ne
 * sait plus lire (sans composant, sans sortie, ou dont la recette a disparu) montre l'objet lui-meme sous un voile rouge.
 * <p>
 * Il ne retient rien du reseau : tout ce que le serveur envoie vit dans {@link PatternAccessMenu#view()}. L'ecran ne refait ses rangees que
 * quand cette vue, la recherche ou le filtre ont change, pas a chaque image. Un clic sur une case envoie un paquet que le serveur valide ;
 * rien ne bouge ici avant sa reponse.
 */
public class PatternAccessScreen extends AbstractContainerScreen<PatternAccessMenu> {
    /** Les rangees de la liste : six de 18 px, la premiere en (8, 18). */
    private static final int ROWS = 6;
    private static final int GRID_X = 8;
    private static final int GRID_Y = 18;
    private static final int CELL = 18;
    private static final int GRID_W = PatternAccessMenu.SLOTS_PER_HOLDER * CELL;
    private static final int SCROLL_X = 174;
    private static final int SCROLL_W = 6;
    // en-tete : titre, recherche, filtre (de gauche a droite)
    private static final int SEARCH_X = 57;
    private static final int SEARCH_W = 70;
    private static final int FILTER_X = 130;
    private static final int FILTER_W = 60;
    /** Le voile d'un motif illisible, par-dessus l'objet. */
    private static final int UNREADABLE_VEIL = 0x7FFF0000;
    /** La largeur de l'info-bulle d'un conseil. */
    private static final int HINT_WIDTH = 170;
    /** Le nom d'un groupe commence a droite de son icone, dans le bandeau. */
    private static final int HEADER_TEXT_X = 21;
    /** La largeur que prend le nom d'un groupe : il s'arrete avant la gemme du bandeau (qui finit a 170), 138 px, de quoi montrer « Processeur de fabrication » entier. */
    private static final int HEADER_TEXT_W = GRID_W - HEADER_TEXT_X - 3;

    /** Le filtre est une preference de l'ecran pour la session : le terminal se rouvre comme on l'a laisse. */
    private static Filter filter = Filter.VISIBLE;

    private EditBox search;
    private PikoButton filterButton;
    private List<Row> rows = List.of();
    /** La revision de la vue que {@link #rows} reflete ; -1 : rien n'est encore calcule. */
    private int shownRevision = -1;
    /** Vrai une fois les porteurs epingles pour la premiere liste recue (voir {@link PatternAccessView#pin}). */
    private boolean pinnedFirstList;
    private int scroll;
    private boolean draggingScrollbar;

    public PatternAccessScreen(PatternAccessMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 195;
        imageHeight = PatternAccessMenu.INVENTORY_Y + 82;
        inventoryLabelY = PatternAccessMenu.INVENTORY_Y - 10;
    }

    @Override
    protected void init() {
        super.init();
        filterButton = addRenderableWidget(new PikoButton(leftPos + FILTER_X, topPos + 3, FILTER_W, 12, filterLabel(), b -> {
            filter = filter.next();
            b.setMessage(filterLabel());
            b.setTooltip(filterTooltip());
            scroll = 0;
            rebuild(true);
        }));
        filterButton.setTooltip(filterTooltip());
        // l'ecran est reconstruit quand la fenetre change de taille : la recherche en cours doit survivre
        String previous = search == null ? "" : search.getValue();
        search = addRenderableWidget(new EditBox(font, leftPos + SEARCH_X + 3, topPos + 5, SEARCH_W - 6, 10, Component.translatable("gui.piko.terminal.search")));
        search.setBordered(false);
        search.setTextColor(PikoGui.TEXT);
        search.setHint(Component.translatable("gui.piko.terminal.search").withColor(PikoGui.TEXT_DIM));
        search.setValue(previous);
        search.setResponder(text -> {
            scroll = 0;
            rebuild(true);
        });
        rebuild(false);
    }

    private static Component filterLabel() {
        return Component.translatable("gui.piko.access.filter." + filter.name().toLowerCase(Locale.ROOT));
    }

    private static Tooltip filterTooltip() {
        return Tooltip.create(Component.translatable("gui.piko.access.filter." + filter.name().toLowerCase(Locale.ROOT) + ".tooltip"));
    }

    // -- les rangees ---------------------------------------------------------------------------------------------------------------

    /** Les rangees se refont quand le menu a recu du neuf, pas a chaque image. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view().revision() != shownRevision) {
            rebuild(false);
        }
    }

    /**
     * Refait les rangees depuis la vue. {@code repin} : la recherche ou le filtre vient de changer, la vue epingle de nouveau les porteurs que
     * ses rangees montrent (« Pas pleins » les garde). La premiere liste recue epingle aussi : c'est la que le filtre s'applique pour la
     * premiere fois.
     */
    private void rebuild(boolean repin) {
        PatternAccessView view = menu.view();
        String text = search == null ? "" : search.getValue();
        if (repin || !pinnedFirstList && view.holderCount() > 0) {
            view.pin(text, filter);
            pinnedFirstList = view.holderCount() > 0;
        }
        rows = view.rows(text, filter);
        shownRevision = view.revision();
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    private int maxScroll() {
        return Math.max(0, rows.size() - ROWS);
    }

    /** Les identifiants des porteurs que la liste montre (toute la liste, pas seulement les six rangees visibles), dans l'ordre. */
    private List<Integer> shownHolders() {
        List<Integer> ids = new ArrayList<>();
        for (Row row : rows) {
            if (row instanceof HolderRow holder) {
                ids.add(holder.holderId());
            }
        }
        return ids;
    }

    /** La case d'un porteur : son identifiant et son numero de case. */
    private record Cell(int holderId, int slot) {}

    /** La rangee de la liste sous la souris ; {@code null} hors de la liste, ou sous sa derniere rangee. */
    @Nullable
    private Row rowAt(double mouseX, double mouseY) {
        int x = (int) Math.floor(mouseX - leftPos - GRID_X);
        int y = (int) Math.floor(mouseY - topPos - GRID_Y);
        if (x < 0 || y < 0 || x >= GRID_W || y >= ROWS * CELL) {
            return null;
        }
        int index = scroll + y / CELL;
        return index < rows.size() ? rows.get(index) : null;
    }

    @Nullable
    private Cell cellAt(double mouseX, double mouseY) {
        int column = (int) Math.floor(mouseX - leftPos - GRID_X) / CELL;
        return rowAt(mouseX, mouseY) instanceof HolderRow holder ? new Cell(holder.holderId(), column) : null;
    }

    // -- le dessin -----------------------------------------------------------------------------------------------------------------

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        PikoGui.panel(g, x, y, imageWidth, imageHeight);
        PikoGui.field(g, x + SEARCH_X, y + 2, SEARCH_W, 14);
        // le fond de la liste, puis ses rangees : un en-tete est un bandeau, un porteur neuf cases
        g.fill(x + GRID_X, y + GRID_Y, x + GRID_X + GRID_W, y + GRID_Y + ROWS * CELL, PikoGui.SLOT);
        for (int r = 0; r < ROWS && scroll + r < rows.size(); r++) {
            int rowY = y + GRID_Y + r * CELL;
            if (rows.get(scroll + r) instanceof Header) {
                PikoGui.band(g, x + GRID_X, rowY + 1, GRID_W, 16);
            } else {
                for (int col = 0; col < PatternAccessMenu.SLOTS_PER_HOLDER; col++) {
                    PikoGui.slot(g, x + GRID_X + col * CELL, rowY, PikoGui.BORDER);
                }
            }
        }
        int trackHeight = ROWS * CELL;
        g.fill(x + SCROLL_X, y + GRID_Y, x + SCROLL_X + SCROLL_W, y + GRID_Y + trackHeight, PikoGui.SLOT);
        int thumbHeight = maxScroll() == 0 ? trackHeight : Math.max(12, trackHeight * ROWS / (ROWS + maxScroll()));
        int thumbY = maxScroll() == 0 ? 0 : (trackHeight - thumbHeight) * scroll / maxScroll();
        g.fill(x + SCROLL_X, y + GRID_Y + thumbY, x + SCROLL_X + SCROLL_W, y + GRID_Y + thumbY + thumbHeight, PikoGui.ACCENT);
        for (Slot slot : menu.slots) {
            PikoGui.slot(g, x + slot.x - 1, y + slot.y - 1, PikoGui.BORDER);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        PatternAccessView view = menu.view();
        // « aucun porteur » seulement quand le serveur l'a dit : avant sa premiere liste, la grille reste muette (pas de clignotement a l'ouverture)
        if (rows.isEmpty() && view.listReceived()) {
            Component empty = Component.translatable("gui.piko.access.empty");
            g.drawCenteredString(font, empty, leftPos + GRID_X + GRID_W / 2, topPos + GRID_Y + ROWS * CELL / 2 - 4, PikoGui.TEXT_DIM);
        }
        for (int r = 0; r < ROWS && scroll + r < rows.size(); r++) {
            int rowX = leftPos + GRID_X;
            int rowY = topPos + GRID_Y + r * CELL;
            switch (rows.get(scroll + r)) {
                case Header header -> renderHeader(g, header, rowX, rowY);
                case HolderRow holder -> renderHolder(g, view, holder.holderId(), rowX, rowY);
            }
        }
        Cell hovered = cellAt(mouseX, mouseY);
        ItemStack stack = hovered == null ? ItemStack.EMPTY : slotStack(view, hovered);
        if (!stack.isEmpty() && menu.getCarried().isEmpty()) {
            List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(minecraft, stack));
            if (!view.readable(hovered.holderId(), hovered.slot(), minecraft.level)) {
                lines.add(Component.translatable("gui.piko.access.unreadable").withColor(PikoGui.RED));
            }
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        } else if (rowAt(mouseX, mouseY) instanceof Header header && font.width(headerText(header.name(), header.count())) > HEADER_TEXT_W) {
            g.renderTooltip(font, headerText(header.name(), header.count()), mouseX, mouseY); // le nom du groupe, en entier : il ne tient pas dans le bandeau
        } else {
            renderTooltip(g, mouseX, mouseY);
        }
    }

    private static ItemStack slotStack(PatternAccessView view, Cell cell) {
        List<ItemStack> slots = view.slots(cell.holderId());
        return cell.slot() < slots.size() ? slots.get(cell.slot()) : ItemStack.EMPTY;
    }

    /** Le nom du groupe et, s'il a plusieurs porteurs, leur nombre : « Broyeur (2) ». */
    private static Component headerText(Component name, int count) {
        return count > 1 ? Component.translatable("gui.piko.access.count", name, PikoGui.grouped(count)) : name;
    }

    /** L'icone du groupe, et son nom (coupe par « ... » s'il ne tient pas, le nombre jamais : l'infobulle donne le nom en entier). */
    private void renderHeader(GuiGraphics g, Header header, int x, int y) {
        g.renderItem(header.icon(), x + 2, y + 1);
        g.drawString(font, headerLabel(header), x + HEADER_TEXT_X, y + 5, PikoGui.TEXT, false);
    }

    /**
     * Ce que le bandeau montre : « nom (n) » s'il tient dans {@link #HEADER_TEXT_W} ; sinon c'est le nom seul qui est coupe, pour que le
     * nombre de porteurs reste lisible (deux processeurs sans nom : « Processeur de fabri... (2) »).
     */
    private Component headerLabel(Header header) {
        Component full = headerText(header.name(), header.count());
        if (font.width(full) <= HEADER_TEXT_W) {
            return full;
        }
        if (header.count() <= 1) {
            return cut(header.name(), HEADER_TEXT_W);
        }
        int countWidth = font.width(full) - font.width(header.name());
        return headerText(cut(header.name(), HEADER_TEXT_W - countWidth), header.count());
    }

    /** Un texte qui ne tient pas dans {@code width} est coupe, avec « ... » ; son style (un nom donne a l'enclume) est garde. */
    private Component cut(Component text, int width) {
        if (font.width(text) <= width) {
            return text;
        }
        FormattedText head = font.substrByWidth(text, Math.max(0, width - font.width(CommonComponents.ELLIPSIS)));
        return Component.literal(head.getString()).setStyle(text.getStyle()).append(CommonComponents.ELLIPSIS);
    }

    /**
     * Les neuf cases d'un porteur : le produit du motif (sa sortie principale) pour un motif lisible ; l'objet lui-meme sous un voile rouge
     * pour un motif qu'on ne lit plus.
     */
    private void renderHolder(GuiGraphics g, PatternAccessView view, int holderId, int x, int y) {
        List<ItemStack> slots = view.slots(holderId);
        for (int col = 0; col < slots.size(); col++) {
            ItemStack stack = slots.get(col);
            if (stack.isEmpty()) {
                continue;
            }
            int itemX = x + col * CELL + 1;
            int itemY = y + 1;
            Optional<Pattern> pattern = view.readable(holderId, col, minecraft.level) ? Pattern.of(stack) : Optional.empty();
            if (pattern.isPresent()) {
                PikoGui.key(g, pattern.get().primaryOutput(), itemX, itemY);
            } else {
                g.renderItem(stack, itemX, itemY);
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(itemX, itemY, itemX + 16, itemY + 16, UNREADABLE_VEIL);
                g.pose().popPose();
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, Component.translatable("gui.piko.access.title"), titleLabelX, titleLabelY, PikoGui.TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
        if (menu.view().truncated()) {
            Component cut = Component.translatable("gui.piko.access.truncated");
            g.drawString(font, cut, imageWidth - 8 - font.width(cut), inventoryLabelY, PikoGui.RED, false);
        }
    }

    // -- la souris et le clavier -----------------------------------------------------------------------------------------------------

    /**
     * Un clic sur une case de porteur : le serveur prend ou pose le motif du curseur, ou, avec Maj, le range dans l'inventaire. Le clic ne
     * change rien ici, la reponse du serveur le fait.
     */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Cell cell = cellAt(mouseX, mouseY);
        if (cell != null) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
                PacketDistributor.sendToServer(new PatternAccessClickPayload(menu.containerId, cell.holderId(), cell.slot(),
                        hasShiftDown() ? PatternAccessClickPayload.QUICK_MOVE : PatternAccessClickPayload.PICKUP));
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && onScrollbar(mouseX, mouseY)) {
            draggingScrollbar = true;
            scrollTo(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean onScrollbar(double mouseX, double mouseY) {
        return mouseX >= leftPos + SCROLL_X && mouseX < leftPos + SCROLL_X + SCROLL_W && mouseY >= topPos + GRID_Y && mouseY < topPos + GRID_Y + ROWS * CELL;
    }

    /** Le defilement qui met le haut du curseur de la barre sous la souris. */
    private void scrollTo(double mouseY) {
        double fraction = (mouseY - topPos - GRID_Y) / (ROWS * CELL);
        scroll = Math.max(0, Math.min(maxScroll(), (int) Math.round(fraction * (maxScroll() + ROWS) - ROWS / 2.0)));
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScrollbar) {
            scrollTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScrollbar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(scrollY)));
        return true;
    }

    /**
     * Maj + clic sur une case de l'inventaire : le motif part vers le premier porteur libre des porteurs affiches, si tous sont dans un meme
     * groupe (le serveur verifie). Jamais le clic vanille, qui ne rangerait rien ici.
     */
    @Override
    protected void slotClicked(@Nullable Slot slot, int slotId, int mouseButton, ClickType type) {
        if (type == ClickType.QUICK_MOVE) {
            if (slot != null) {
                quickMove(slot);
            }
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    /**
     * Range le motif de cette case d'inventaire. On envoie l'index d'{@code Inventory} de la case ({@link Slot#getContainerSlot()}), jamais
     * son index dans le menu ({@link Slot#index}), que le serveur ne lit pas de la meme facon.
     */
    public void quickMove(Slot slot) {
        List<Integer> shown = shownHolders();
        if (!shown.isEmpty() && PatternAccessMenu.isPattern(slot.getItem())) {
            PacketDistributor.sendToServer(new PatternAccessQuickMovePayload(menu.containerId, slot.getContainerSlot(), shown));
        }
    }

    /** Le conseil du Maj + clic, sous le nom d'un motif de l'inventaire, la ou il sert. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (!PatternAccessMenu.isPattern(stack)) {
            return lines;
        }
        lines = new ArrayList<>(lines);
        for (FormattedText line : font.getSplitter().splitLines(Component.translatable("gui.piko.access.quick_move"), HINT_WIDTH, Style.EMPTY)) {
            lines.add(Component.literal(line.getString()).withColor(PikoGui.TEXT_DIM));
        }
        return lines;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (search.isFocused() && keyCode != GLFW.GLFW_KEY_ESCAPE) {
            search.keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // -- acces en lecture et en ecriture, pour les tests ---------------------------------------------

    /** Ecrit dans le champ de recherche, comme le ferait le joueur. */
    public void setSearch(String text) {
        search.setValue(text);
    }

    /** Les rangees telles que l'ecran les montre. */
    public List<Row> rows() {
        return rows;
    }

    /** Le contenu d'une case de porteur de la liste, par rangee de la liste ; une pile vide si la rangee n'est pas un porteur. */
    public ItemStack accessSlot(int rowIndex, int slot) {
        if (rowIndex < 0 || rowIndex >= rows.size() || !(rows.get(rowIndex) instanceof HolderRow holder)) {
            return ItemStack.EMPTY;
        }
        List<ItemStack> slots = menu.view().slots(holder.holderId());
        return slot >= 0 && slot < slots.size() ? slots.get(slot) : ItemStack.EMPTY;
    }

    /** Le centre d'une case de porteur a l'ecran, par rangee de la liste. */
    public int[] cellCenter(int rowIndex, int slot) {
        return new int[] {leftPos + GRID_X + slot * CELL + CELL / 2, topPos + GRID_Y + (rowIndex - scroll) * CELL + CELL / 2};
    }
}

package fr.pikofarm.client;

import static fr.pikofarm.machine.server.DnaServerLayout.LIST_H;
import static fr.pikofarm.machine.server.DnaServerLayout.LIST_W;
import static fr.pikofarm.machine.server.DnaServerLayout.LIST_X;
import static fr.pikofarm.machine.server.DnaServerLayout.LIST_Y;
import static fr.pikofarm.machine.server.DnaServerLayout.ROW;
import static fr.pikofarm.machine.server.DnaServerLayout.ROWS;
import static fr.pikofarm.machine.server.DnaServerLayout.SEARCH_H;
import static fr.pikofarm.machine.server.DnaServerLayout.SEARCH_X;
import static fr.pikofarm.machine.server.DnaServerLayout.SEARCH_Y;
import static fr.pikofarm.machine.server.DnaServerLayout.STATUS_H;

import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaDiskItem;
import fr.pikofarm.dna.DnaKind;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.AnalysisMath;
import fr.pikofarm.logic.DnaSearch;
import fr.pikofarm.machine.server.DnaServerBlockEntity;
import fr.pikofarm.machine.server.DnaServerLayout;
import fr.pikofarm.machine.server.DnaServerMenu;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.resource.ResourceCatalog;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.lwjgl.glfw.GLFW;

/**
 * Le Serveur ADN : quatre baies a voyant (magenta qui respire quand le disque est partage au reseau), une barre de recherche et la liste
 * des signatures de tous les disques. Chaque ligne montre l'objet de la matiere, son nom, sa qualite et sa classe ; un clic la rend en
 * fiole. La recherche est celle du terminal de Piko (nom, identifiant, « @mod », sans accents) ; un clic droit la vide. Sous la liste, la
 * ligne du partage au reseau et le nombre de signatures. La liste ne se refait que si un disque change.
 */
public class DnaServerScreen extends FarmScreen<DnaServerMenu> {
    /** La place du texte d'une ligne : apres l'icone, avant la barre de defilement. */
    private static final int TEXT_X = 22, TEXT_W = LIST_W - TEXT_X - 6;
    private static final float NAME_SCALE = 0.75f, DETAIL_SCALE = 0.6f, STATUS_SCALE = 0.6f;
    private static final int SCROLL_W = 5;
    private final List<Row> rows = new ArrayList<>();
    private List<Row> shown = List.of();
    private final List<ItemStack> seen = new ArrayList<>();
    private int scroll;
    private boolean draggingScroll;
    private EditBox search;
    private Component count = Component.empty();
    private final Component empty = Component.translatable("gui.pikofarm.dna_server.empty");
    private final Component noMatch = Component.translatable("gui.pikofarm.dna_server.no_match");
    private final Component shared = Component.translatable("gui.pikofarm.dna_server.shared");
    private final Component notShared = Component.translatable("gui.pikofarm.dna_server.not_shared");
    private final Component sharedTooltip = Component.translatable("gui.pikofarm.dna_server.shared.tooltip");
    private final Component locked = Component.translatable("gui.pikofarm.dna_server.locked");

    /** Une ligne : l'objet de la matiere, son nom coupe a la largeur, la qualite et la classe, l'infobulle et ce que voit la recherche. */
    private record Row(int button, ItemStack icon, Component name, Component detail, Component info, DnaSearch.Entry entry) {}

    public DnaServerScreen(DnaServerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, false);
        imageHeight = 166 + DnaServerLayout.INVENTORY_OFFSET;
        inventoryLabelY = imageHeight - 94;
        titleLabelX = 34;
        // la liste occupe la place du titre de l'inventaire
        inventoryLabel = false;
        energyAt(DnaServerLayout.ENERGY_X, DnaServerLayout.ENERGY_Y, DnaServerLayout.ENERGY_W, DnaServerLayout.ENERGY_H);
    }

    @Override
    protected void init() {
        super.init();
        // l'ecran se refait quand la fenetre change de taille : la recherche en cours survit
        String previous = search == null ? "" : search.getValue();
        search = addRenderableWidget(new EditBox(font, leftPos + SEARCH_X + 4, topPos + SEARCH_Y + 2, LIST_W - 8, SEARCH_H - 2,
                Component.translatable("gui.pikofarm.dna_server.search")));
        search.setBordered(false);
        search.setMaxLength(50);
        search.setTextColor(PikoGui.TEXT);
        search.setHint(Component.translatable("gui.pikofarm.dna_server.search").withColor(PikoGui.TEXT_DIM));
        search.setValue(previous);
        search.setResponder(text -> {
            scroll = 0;
            refilter();
        });
        refilter();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        boolean changed = seen.size() != DnaServerBlockEntity.BAYS;
        for (int bay = 0; bay < DnaServerBlockEntity.BAYS && !changed; bay++) {
            changed = !ItemStack.matches(seen.get(bay), menu.getSlot(bay).getItem());
        }
        if (!changed) {
            return;
        }
        seen.clear();
        rows.clear();
        for (int bay = 0; bay < DnaServerBlockEntity.BAYS; bay++) {
            ItemStack disk = menu.getSlot(bay).getItem();
            seen.add(disk.copy());
            List<Dna> entries = DnaDiskItem.contents(disk).entries();
            for (int i = 0; i < entries.size(); i++) {
                rows.add(row(bay * DnaServerBlockEntity.BUTTONS_PER_DISK + i, entries.get(i)));
            }
        }
        refilter();
    }

    private Row row(int button, Dna dna) {
        ItemStack product = ResourceCatalog.get().product(dna.resource());
        // une matiere que ce monde ne sait pas produire montre sa fiole
        ItemStack icon = product.isEmpty() ? DnaVialItem.of(dna) : product.copyWithCount(1);
        Component name = DnaKind.resourceName(dna.resource());
        // la qualite en magenta, puis sa classe et les drapeaux de la signature (stabilisee, optimisee, fusionnee) dans la couleur du texte
        MutableComponent detail = Component.empty()
                .append(Component.translatable("gui.pikofarm.dna_server.quality", dna.quality()).withColor(MAGENTA_RGB))
                .append(" · ")
                .append(Component.translatable("quality.pikofarm." + AnalysisMath.qualityClass(dna.quality())));
        if (dna.stabilised()) {
            detail.append(Component.translatable("resource.pikofarm.dna.stabilised"));
        }
        if (dna.optimised()) {
            detail.append(Component.translatable("resource.pikofarm.dna.optimised"));
        }
        if (dna.fused()) {
            detail.append(Component.translatable("resource.pikofarm.dna.fused"));
        }
        String itemId = product.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(product.getItem()).toString();
        String modId = product.isEmpty() ? dna.resource().getNamespace() : BuiltInRegistries.ITEM.getKey(product.getItem()).getNamespace();
        String modName = ModList.get().getModContainerById(modId).map(mod -> mod.getModInfo().getDisplayName()).orElse(modId);
        // les textes de la recherche sont replies une fois ici, pas a chaque touche
        DnaSearch.Entry entry = new DnaSearch.Entry(DnaSearch.fold(name.getString()), itemId, dna.resource().toString(), modId,
                DnaSearch.fold(modName));
        Component cut = Component.literal(PikoGui.ellipsize(font, name, (int) (TEXT_W / NAME_SCALE)).getString());
        return new Row(button, icon, cut, detail, DnaVialItem.info(dna), entry);
    }

    private void refilter() {
        String query = DnaSearch.fold(search == null ? "" : search.getValue());
        shown = query.isEmpty() ? List.copyOf(rows) : rows.stream().filter(row -> DnaSearch.matchesFolded(query, row.entry())).toList();
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
        String total = PikoGui.grouped(rows.size());
        count = !query.isEmpty() ? Component.translatable("gui.pikofarm.dna_server.count.filtered", PikoGui.grouped(shown.size()), total)
                : rows.size() == 1 ? Component.translatable("gui.pikofarm.dna_server.count.one")
                : Component.translatable("gui.pikofarm.dna_server.count", total);
    }

    private int maxScroll() {
        return Math.max(0, shown.size() - ROWS);
    }

    /** La ligne sous la souris, dans {@link #shown} ; -1 hors des lignes (la barre de defilement n'en fait pas partie). */
    private int rowAt(double mouseX, double mouseY) {
        for (int i = 0; i < ROWS && scroll + i < shown.size(); i++) {
            if (isHovering(LIST_X + 1, LIST_Y + 2 + i * ROW, LIST_W - 2 - (maxScroll() > 0 ? SCROLL_W : 0), ROW, mouseX, mouseY)) {
                return scroll + i;
            }
        }
        return -1;
    }

    @Override
    protected void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        boolean sharing = menu.value(FarmGuiValues.SHARING) == 1;
        float breath = still() ? 1 : PikoAnimations.pulse(gameTime(), partialTick, 50);
        for (int bay = 0; bay < DnaServerBlockEntity.BAYS; bay++) {
            boolean disk = !menu.getSlot(bay).getItem().isEmpty();
            int color = !disk ? 0xFF323C46 : sharing ? PikoAnimations.lerpColor(MAGENTA_DEEP, MAGENTA_LIGHT, breath) : 0xFF6E788C;
            int y = topPos + DnaServerLayout.bayY(bay) + 6;
            g.fill(leftPos + 27, y, leftPos + 31, y + 4, color);
        }
        PikoGui.field(g, leftPos + SEARCH_X, topPos + SEARCH_Y, LIST_W, SEARCH_H);
        if (search != null && search.isFocused()) {
            g.fill(leftPos + SEARCH_X + 1, topPos + SEARCH_Y + SEARCH_H - 1, leftPos + SEARCH_X + LIST_W - 1, topPos + SEARCH_Y + SEARCH_H, MAGENTA);
        }
        int x = leftPos + LIST_X, y = topPos + LIST_Y;
        PikoGui.field(g, x, y, LIST_W, LIST_H);
        if (shown.isEmpty()) {
            small(g, rows.isEmpty() ? empty : noMatch, x + 4, y + 5, PikoGui.TEXT_DIM, 0.75f);
        }
        int hovered = rowAt(mouseX, mouseY);
        int rowW = LIST_W - 2 - (maxScroll() > 0 ? SCROLL_W : 0);
        for (int i = 0; i < ROWS && scroll + i < shown.size(); i++) {
            int index = scroll + i;
            int ry = y + 2 + i * ROW;
            if (index == hovered) {
                g.fill(x + 1, ry, x + 1 + rowW, ry + ROW, 0x40E24FA6);
            } else if (index % 2 == 1) {
                g.fill(x + 1, ry, x + 1 + rowW, ry + ROW, 0x0CFFFFFF);
            }
            Row row = shown.get(index);
            g.renderItem(row.icon(), x + 3, ry + 1);
            small(g, row.name(), x + TEXT_X, ry + 2.5f, index == hovered ? MAGENTA_LIGHT : PikoGui.TEXT, NAME_SCALE);
            small(g, row.detail(), x + TEXT_X, ry + 10.5f, PikoGui.TEXT_DIM, DETAIL_SCALE);
        }
        if (maxScroll() > 0) {
            int trackY = y + 2, trackH = ROWS * ROW;
            int barH = Math.max(8, trackH * ROWS / shown.size());
            int barY = trackY + (trackH - barH) * scroll / maxScroll();
            g.fill(x + LIST_W - 4, trackY, x + LIST_W - 2, trackY + trackH, 0x30FFFFFF);
            g.fill(x + LIST_W - 4, barY, x + LIST_W - 2, barY + barH, draggingScroll ? MAGENTA_LIGHT : MAGENTA);
        }
        // la ligne du partage : un trait la separe des signatures ; a droite, combien de signatures la liste montre
        int sy = y + 2 + ROWS * ROW;
        g.fill(x + 1, sy, x + LIST_W - 1, sy + 1, 0x30FFFFFF);
        if (!sharing) {
            g.fill(x + 1, sy + 1, x + LIST_W - 1, sy + STATUS_H, 0x60000000);
        }
        small(g, sharing ? shared : notShared, x + 3, sy + 2.5f, sharing ? MAGENTA_LIGHT : PikoGui.RED, STATUS_SCALE);
        small(g, count, x + LIST_W - 3 - font.width(count) * STATUS_SCALE, sy + 2.5f, PikoGui.TEXT_DIM, STATUS_SCALE);
    }

    @Override
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        int row = rowAt(mouseX, mouseY);
        if (row >= 0) {
            g.renderTooltip(font, shown.get(row).info(), mouseX, mouseY);
            return true;
        }
        // la ligne d'etat : pourquoi le serveur partage, ou pourquoi il ne partage pas
        if (isHovering(LIST_X, LIST_Y + 2 + ROWS * ROW, LIST_W / 2, STATUS_H, mouseX, mouseY)) {
            g.renderTooltip(font, menu.value(FarmGuiValues.SHARING) == 1 ? sharedTooltip : locked, mouseX, mouseY);
            return true;
        }
        return false;
    }

    private boolean overScrollbar(double mouseX, double mouseY) {
        return isHovering(LIST_X + LIST_W - 1 - SCROLL_W, LIST_Y + 2, SCROLL_W, ROWS * ROW, mouseX, mouseY);
    }

    private void scrollTo(double mouseY) {
        int trackH = ROWS * ROW, barH = Math.max(8, trackH * ROWS / Math.max(1, shown.size()));
        double position = (mouseY - topPos - LIST_Y - 2 - barH / 2.0) / Math.max(1, trackH - barH);
        scroll = (int) Math.round(Math.max(0, Math.min(1, position)) * maxScroll());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // un clic hors de la recherche la quitte : les touches reviennent a l'ecran (E le ferme)
        if (search.isFocused() && !search.isMouseOver(mouseX, mouseY)) {
            unfocusSearch();
        }
        if (button == 1 && isHovering(SEARCH_X, SEARCH_Y, LIST_W, SEARCH_H, mouseX, mouseY)) {
            search.setValue("");
            setFocused(search);
            search.setFocused(true);
            return true;
        }
        if (button == 0 && !onModulesTab()) {
            if (maxScroll() > 0 && overScrollbar(mouseX, mouseY)) {
                draggingScroll = true;
                scrollTo(mouseY);
                return true;
            }
            int row = rowAt(mouseX, mouseY);
            if (row >= 0) {
                press(shown.get(row).button());
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScroll) {
            scrollTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingScroll = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (isHovering(LIST_X, LIST_Y, LIST_W, LIST_H, mouseX, mouseY)) {
            scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(scrollY)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (search.isFocused()) {
            // Echap quitte la recherche sans fermer l'ecran (un second Echap le ferme) ; les autres touches s'y tapent, E compris
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                unfocusSearch();
            } else {
                search.keyPressed(keyCode, scanCode, modifiers);
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void unfocusSearch() {
        setFocused(null);
        search.setFocused(false);
    }
}

package fr.piko.client.screen;

import fr.piko.Piko;
import fr.piko.PikoClientConfig;
import fr.piko.client.screen.TerminalGrid.Cell;
import fr.piko.client.screen.TerminalGrid.ChemicalCell;
import fr.piko.client.screen.TerminalGrid.FluidCell;
import fr.piko.client.screen.TerminalGrid.ItemCell;
import fr.piko.client.screen.TerminalGrid.ResourceCell;
import fr.piko.api.PikoRegistries;
import fr.piko.api.storage.ResourceKind;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.network.CraftJobsPayload;
import fr.piko.network.TerminalActionPayload;
import fr.piko.network.TerminalJobsPayload;
import fr.piko.registry.PikoItems;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.TerminalSort;
import fr.piko.storage.TerminalTabs;
import fr.piko.storage.TerminalView;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.JobStrip;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Terminal de stockage : une seule grille pour les objets, les liquides et la chimie du reseau, avec recherche, filtre de sortes, tri et
 * defilement. Sa taille (lignes et colonnes), son tri et son filtre sont des reglages du joueur ({@link PikoClientConfig}), changes par la
 * barre a gauche du terminal et le bouton de l'en-tete. Il ne retient rien du reseau : tout ce que le serveur envoie vit dans
 * {@link TerminalMenu#view()}, qui le recoit meme quand un autre ecran (JEI) couvre le terminal.
 */
public class TerminalScreen extends AbstractContainerScreen<TerminalMenu> {
    private static final int GRID_X = 8;
    /** La hauteur de l'en-tete : la ligne des taches, ou la grille sans elle, commence dessous. */
    private static final int HEADER_HEIGHT = 18;
    private static final int CELL = TerminalLayout.CELL;
    /** La ligne des taches en cours (terminal de fabrication) : une rangee de cases, et 2 px avant la grille. */
    private static final int STRIP_HEIGHT = CELL + 2;
    /** Le compte d'une case de la ligne des taches est remonte de 2 px : la barre d'avancement prend le bas de la case. */
    private static final int STRIP_COUNT_Y = 9;
    /** La largeur du terminal a 9 colonnes : le bas (inventaire, grille de fabrication) est dessine pour elle, puis centre. */
    private static final int BASE_WIDTH = TerminalLayout.width(TerminalLayout.MIN_COLUMNS);
    // en-tete : titre, bouton des taches, bouton des sortes, recherche (de gauche a droite) ; la recherche s'allonge avec la grille
    private static final int TITLE_W = 50;
    private static final int JOBS_X = 56;
    private static final int JOBS_W = 38;
    private static final int TYPES_X = 96;
    private static final int SEARCH_X = 113;
    /** La barre de reglages, a gauche du terminal : tri, sens, lignes, colonnes. */
    private static final int TOOL_SIZE = 16;
    private static final int TOOL_STEP = 18;
    private static final int TOOLBAR_PADDING = 3;
    private static final int TOOLBAR_WIDTH = TOOL_SIZE + 2 * TOOLBAR_PADDING;
    private static final int TOOLBAR_HEIGHT = 2 * TOOLBAR_PADDING + 4 * TOOL_STEP - (TOOL_STEP - TOOL_SIZE);
    private static final int TOOLBAR_GAP = 2;
    /** La pastille des taches en cours : sa hauteur, et l'echelle de son chiffre (celle des quantites des cases). */
    private static final int BADGE_HEIGHT = 6;
    private static final float BADGE_TEXT_SCALE = 0.6f;
    /** L'echelle voulue du nombre d'un objet dans sa case ; l'ecran la cale sur la grille de pixels ({@link PikoGui#snapScale}). */
    private static final float COUNT_SCALE = 0.6f;
    /**
     * L'espace qu'on garde entre « Inventaire » et le stockage (voir StorageLabelFit) : une espace. Plus large, « Inventaire » tomberait des que
     * le stockage a cinq chiffres (« Stockage : 61 / 65 536 » tient tout juste a cote avec 4 px).
     */
    private static final int STORAGE_LABEL_GAP = 4;

    private EditBox search;
    private final TerminalGrid grid = new TerminalGrid();
    /** Les cases affichees, filtrees, cherchees et triees, telles que la vue du menu les avait a {@link #shownRevision}. */
    private List<Cell> cells = List.of();
    /** La revision de la vue du menu que {@link #cells} reflete ; -1 : rien n'est encore calcule. */
    private int shownRevision = -1;
    /** L'ordre est fige tant que Maj est tenu (voir {@link TerminalSort#frozen}) ; il se refait des que Maj est lache. */
    private boolean frozen;
    private int scroll;
    private boolean draggingScroll;
    /** Le bord gauche de l'etiquette du stockage, telle que {@link #renderLabels} l'a dessinee (son infobulle dit les trois stockages). */
    private int storageLabelX = Integer.MAX_VALUE;
    /** Les lignes et colonnes affichees, d'apres le reglage du joueur et la taille de l'ecran (recalculees a chaque {@link #init}). */
    private TerminalLayout layout;
    /** La position d'origine de chaque case du menu, pour la grille de taille d'origine : {@link #init} les decale quand elle change. */
    private final int[] slotX;
    private final int[] slotY;
    private TerminalToolButton typesButton;
    private final List<TerminalToolButton> tools = new ArrayList<>();
    private PikoButton jobsButton;
    /** Le nombre de taches que l'infobulle du bouton « Taches » annonce. */
    private int tooltipJobs = -1;
    /** L'experience et l'energie des disques du reseau, a gauche de la barre de reglages. */
    private final TerminalResourcePanel resources;
    /** Le bouton « mes taches / taches du reseau », au bout gauche de la ligne des taches ; {@code null} sans ligne. */
    @Nullable
    private TerminalToolButton stripButton;

    public TerminalScreen(TerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = BASE_WIDTH;
        imageHeight = baseHeight();
        inventoryLabelY = menu.inventoryY() - 10 + stripHeight();
        resources = new TerminalResourcePanel(menu);
        slotX = new int[menu.slots.size()];
        slotY = new int[menu.slots.size()];
        for (int i = 0; i < menu.slots.size(); i++) {
            slotX[i] = menu.slots.get(i).x;
            slotY[i] = menu.slots.get(i).y;
        }
        layout = new TerminalLayout(menu.rows(), TerminalLayout.MIN_COLUMNS);
    }

    /** La hauteur du terminal avec ses lignes d'origine (et sa ligne des taches) : la taille de l'ecran se calcule a partir d'elle. */
    private int baseHeight() {
        return menu.inventoryY() + 82 + stripHeight();
    }

    /**
     * Vrai pour le terminal qui montre, entre l'en-tete et la grille, la ligne des taches en cours (le terminal de fabrication, pose ou sans
     * fil). Valeur fixe : elle sert des le constructeur. Le serveur ne l'envoie qu'a ces terminaux (TerminalMenu#sendsJobStrip).
     */
    protected boolean showsJobStrip() {
        return false;
    }

    private int stripHeight() {
        return showsJobStrip() ? STRIP_HEIGHT : 0;
    }

    /**
     * Le haut de la grille, depuis le haut du terminal : sous l'en-tete, et sous la ligne des taches quand le terminal en a une. Toute
     * position de la grille (cases, survol, clics, defilement, jauge, voile hors ligne, JEI) part d'ici.
     */
    public int gridY() {
        return HEADER_HEIGHT + stripHeight();
    }

    /** Le reglage des lignes de ce terminal ; le terminal de fabrication a le sien. */
    protected ModConfigSpec.IntValue rowsSetting() {
        return PikoClientConfig.ROWS;
    }

    /** Le reglage des colonnes de ce terminal ; le terminal de fabrication a le sien. */
    protected ModConfigSpec.IntValue columnsSetting() {
        return PikoClientConfig.COLUMNS;
    }

    /** Le decalage du bas du terminal (inventaire, grille de fabrication) vers la droite : il reste centre sous une grille plus large. */
    protected int bottomX() {
        return (layout.columns() - TerminalLayout.MIN_COLUMNS) * CELL / 2;
    }

    /** Le decalage du bas du terminal vers le bas : les lignes ajoutees a la grille, et la ligne des taches. */
    protected int bottomY() {
        return (layout.rows() - menu.rows()) * CELL + stripHeight();
    }

    @Override
    protected void init() {
        layout = TerminalLayout.of(rowsSetting().get(), columnsSetting().get(), width, height, menu.rows(), baseHeight());
        imageWidth = TerminalLayout.width(layout.columns());
        imageHeight = menu.inventoryY() + 82 + bottomY();
        inventoryLabelX = 8 + bottomX();
        inventoryLabelY = menu.inventoryY() - 10 + bottomY();
        // les cases suivent la grille (le serveur ne regarde jamais leur position)
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            slot.x = slotX[i] + bottomX();
            slot.y = slotY[i] + bottomY();
        }
        super.init();
        boolean chemicals = MekanismCompat.isLoaded();
        if (!chemicals && PikoClientConfig.TYPES.get() == TerminalSort.Types.CHEMICALS) {
            PikoClientConfig.set(PikoClientConfig.TYPES, TerminalSort.Types.ALL);
        }
        typesButton = addRenderableWidget(new TerminalToolButton(leftPos + TYPES_X, topPos + 3, 15, 12, () -> typeSymbol(types()), null,
                () -> settingTooltip("gui.piko.terminal.types", typesName(tab())),
                (backwards, wrap) -> {
                    TerminalTabs.Tab next = TerminalTabs.next(tab(), backwards, chemicals, kindIds());
                    PikoClientConfig.set(PikoClientConfig.TYPES, next.types());
                    PikoClientConfig.set(PikoClientConfig.RESOURCE_KIND, next.kind() == null ? "" : next.kind().toString());
                    scroll = 0;
                    refilter(false);
                }));
        jobsButton = addRenderableWidget(new PikoButton(leftPos + JOBS_X, topPos + 3, JOBS_W, 12, Component.translatable("gui.piko.terminal.jobs"),
                b -> minecraft.setScreen(new CraftJobsScreen(this))));
        tooltipJobs = -1;
        updateJobsTooltip();
        // l'ecran est reconstruit au retour d'un ecran de plan ou de taches, et quand la taille change : la recherche en cours survit
        String previous = search == null ? "" : search.getValue();
        int searchWidth = imageWidth - 5 - SEARCH_X;
        search = addRenderableWidget(new EditBox(font, leftPos + SEARCH_X + 3, topPos + 5, searchWidth - 6, 10, Component.translatable("gui.piko.terminal.search")));
        search.setBordered(false);
        search.setTextColor(PikoGui.TEXT);
        search.setHint(Component.translatable("gui.piko.terminal.search").withColor(PikoGui.TEXT_DIM));
        search.setValue(previous);
        search.setResponder(text -> {
            scroll = 0;
            refilter(false);
        });
        addTools();
        addStripButton();
        refilter(false);
        resources.init(toolbarX(), topPos).forEach(this::addRenderableWidget);
    }

    /** La barre de reglages : tri, sens du tri, lignes, colonnes (dans cet ordre, de haut en bas). */
    private void addTools() {
        tools.clear();
        int x = toolbarX() + TOOLBAR_PADDING;
        int y = topPos + TOOLBAR_PADDING;
        tools.add(new TerminalToolButton(x, y, TOOL_SIZE, TOOL_SIZE, () -> sortSymbol(order()), null,
                () -> settingTooltip("gui.piko.terminal.sort", Component.translatable("gui.piko.terminal.sort." + lower(order()))),
                (backwards, wrap) -> {
                    // une nouvelle cle part dans son sens naturel (le nom de A a Z, pas de Z a A) ; le bouton du sens le retourne ensuite
                    TerminalSort.Order next = order().next(backwards);
                    PikoClientConfig.set(PikoClientConfig.SORT, next);
                    PikoClientConfig.set(PikoClientConfig.DIRECTION, next.natural());
                    tools.forEach(TerminalToolButton::refresh);
                    refilter(false);
                }).icon(() -> sortIcon(order())));
        tools.add(new TerminalToolButton(x, y + TOOL_STEP, TOOL_SIZE, TOOL_SIZE,
                () -> direction() == TerminalSort.Direction.DESCENDING ? "↓" : "↑", null,
                () -> settingTooltip("gui.piko.terminal.direction", Component.translatable("gui.piko.terminal.direction." + lower(direction()))),
                (backwards, wrap) -> {
                    PikoClientConfig.set(PikoClientConfig.DIRECTION, direction().next(backwards));
                    refilter(false);
                }).icon(() -> sortIcon(direction())));
        tools.add(new TerminalToolButton(x, y + 2 * TOOL_STEP, TOOL_SIZE, TOOL_SIZE, () -> "↕", () -> Integer.toString(layout.rows()),
                () -> sizeTooltip("rows", layout.rows(), rowsSetting().get() == PikoClientConfig.FILL, maxRows() > TerminalLayout.MIN_ROWS),
                (backwards, wrap) -> resize(rowsSetting(), TerminalLayout.step(rowsSetting().get(), TerminalLayout.MIN_ROWS, maxRows(), backwards, wrap))));
        tools.add(new TerminalToolButton(x, y + 3 * TOOL_STEP, TOOL_SIZE, TOOL_SIZE, () -> "↔", () -> Integer.toString(layout.columns()),
                () -> sizeTooltip("columns", layout.columns(), columnsSetting().get() == PikoClientConfig.FILL,
                        maxColumns() > TerminalLayout.MIN_COLUMNS),
                (backwards, wrap) -> resize(columnsSetting(),
                        TerminalLayout.step(columnsSetting().get(), TerminalLayout.MIN_COLUMNS, maxColumns(), backwards, wrap))));
        tools.forEach(this::addRenderableWidget);
    }

    /** Le bouton de la ligne des taches, dans sa premiere case : clic, molette ou clic droit passent de mes taches a celles du reseau. */
    private void addStripButton() {
        stripButton = null;
        if (!showsJobStrip()) {
            return;
        }
        stripButton = addRenderableWidget(new TerminalToolButton(leftPos + GRID_X + 1, topPos + HEADER_HEIGHT + 1, TOOL_SIZE, TOOL_SIZE,
                () -> stripMode() == JobStrip.Mode.MINE ? "☺" : "☷", null,
                () -> settingTooltip("gui.piko.terminal.job_strip", Component.translatable("gui.piko.terminal.job_strip." + lower(stripMode()))),
                // la molette s'arrete aux bouts : vers le haut le reseau, vers le bas mes taches
                (backwards, wrap) -> PikoClientConfig.set(PikoClientConfig.JOB_STRIP,
                        wrap ? stripMode().next() : backwards ? JobStrip.Mode.MINE : JobStrip.Mode.NETWORK)));
    }

    private int maxRows() {
        return TerminalLayout.maxRows(height, menu.rows(), baseHeight());
    }

    private int maxColumns() {
        return TerminalLayout.maxColumns(width);
    }

    /** Un nouveau nombre de lignes ou de colonnes : l'ecran se refait a la nouvelle taille (comme AE2 quand son style change). */
    private void resize(ModConfigSpec.IntValue setting, int value) {
        if (setting.get() != value) {
            PikoClientConfig.set(setting, value);
            rebuildWidgets();
        }
    }

    private int toolbarX() {
        return leftPos - TOOLBAR_GAP - TOOLBAR_WIDTH;
    }

    private Rect2i toolbarArea() {
        return new Rect2i(toolbarX(), topPos, TOOLBAR_WIDTH, TOOLBAR_HEIGHT);
    }

    /** Les zones hors du terminal ou JEI ne pose rien : la barre de reglages, le panneau d'experience et d'energie. */
    public List<Rect2i> extraAreas() {
        List<Rect2i> areas = new ArrayList<>(resources.areas());
        areas.add(toolbarArea());
        return areas;
    }

    /** Un clic sur la barre de reglages ou le panneau d'experience n'est pas un clic hors de l'ecran : l'objet tenu ne tombe pas. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button) && !resources.contains(mouseX, mouseY)
                && !toolbarArea().contains((int) mouseX, (int) mouseY);
    }

    private static JobStrip.Mode stripMode() {
        return PikoClientConfig.JOB_STRIP.get();
    }

    /** La sorte montree : celle du reglage, ou Tout quand le type d'addon choisi n'est pas (ou plus) dans le reseau. */
    private TerminalSort.Types types() {
        return tab().types();
    }

    private TerminalTabs.Tab tab() {
        return TerminalTabs.resolve(PikoClientConfig.TYPES.get(), PikoClientConfig.RESOURCE_KIND.get(), MekanismCompat.isLoaded(), kindIds());
    }

    /** Les types de ressource d'addon que le reseau stocke (une capacite non nulle), chacun son onglet. */
    private List<ResourceLocation> kindIds() {
        List<ResourceLocation> ids = new ArrayList<>();
        for (var contents : menu.view().addonResources()) {
            ResourceLocation id = PikoRegistries.RESOURCE_KINDS.getKey(contents.kind());
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    /** Le type d'addon de l'onglet montre ; {@code null} hors d'un onglet de ressource. */
    @Nullable
    private ResourceKind<?> tabKind() {
        ResourceLocation id = tab().kind();
        return id == null ? null : PikoRegistries.RESOURCE_KINDS.get(id);
    }

    private static Component typesName(TerminalTabs.Tab tab) {
        return tab.kind() != null ? Component.translatable("gui.piko.terminal.types.resources", ResourceKind.tabName(tab.kind()))
                : Component.translatable("gui.piko.terminal.types." + lower(tab.types()));
    }

    private static TerminalSort.Order order() {
        return PikoClientConfig.SORT.get();
    }

    private static TerminalSort.Direction direction() {
        return PikoClientConfig.DIRECTION.get();
    }

    private static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /** Le symbole du filtre de sortes : tout, objets, liquides, chimie, un type de ressource d'addon. */
    private static String typeSymbol(TerminalSort.Types types) {
        return switch (types) {
            case ALL -> "✱";
            case ITEMS -> "▦";
            case FLUIDS -> "≋";
            case CHEMICALS -> "⚗";
            case RESOURCES -> "◆";
        };
    }

    private static String sortSymbol(TerminalSort.Order order) {
        return switch (order) {
            case AMOUNT -> "#";
            case NAME -> "Az";
            case MOD -> "@";
        };
    }

    /** L'icone d'un bouton de tri : sa cle (quantite, nom, mod) ou son sens (decroissant, croissant), generes par script. */
    private static ResourceLocation sortIcon(Enum<?> value) {
        return Piko.id("textures/gui/terminal/sort_" + lower(value) + ".png");
    }

    /** « Trier par : Nom », puis le geste des boutons de reglage. */
    private static Tooltip settingTooltip(String key, Component value) {
        return Tooltip.create(Component.translatable(key, value).append("\n")
                .append(Component.translatable("gui.piko.terminal.setting.hint").withColor(PikoGui.TEXT_DIM)));
    }

    /** « Lignes : 8 (plein ecran) », puis le geste ; sans place pour grandir, l'infobulle le dit. */
    private static Tooltip sizeTooltip(String kind, int shown, boolean fill, boolean canGrow) {
        MutableComponent text = Component.translatable("gui.piko.terminal." + kind + (fill ? ".fill" : ""), shown).append("\n");
        text.append(Component.translatable(canGrow ? "gui.piko.terminal.size.hint" : "gui.piko.terminal." + kind + ".no_room")
                .withColor(PikoGui.TEXT_DIM));
        return Tooltip.create(text);
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        List<Component> lines = menu.getCarried().isEmpty() ? resources.tooltip(mouseX, mouseY) : null;
        if (lines == null && menu.getCarried().isEmpty() && overStorage(mouseX, mouseY)) {
            lines = storageTooltip();
        }
        if (lines != null) {
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
            return;
        }
        super.renderTooltip(g, mouseX, mouseY);
    }

    /** La souris est sur la jauge sous la grille ou sur l'etiquette du stockage. */
    private boolean overStorage(int mouseX, int mouseY) {
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        int barY = gridY() + layout.rows() * CELL;
        boolean bar = x >= GRID_X && x < GRID_X + layout.columns() * CELL && y >= barY && y < barY + 4;
        int right = imageWidth - 8;
        boolean label = x >= storageLabelX && x < right && y >= inventoryLabelY - 1 && y < inventoryLabelY + 9;
        return bar || label;
    }

    /** Les trois stockages du reseau : objets, liquides, chimie (ces deux-la s'il y a des disques). */
    private List<Component> storageTooltip() {
        TerminalView view = menu.view();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.piko.terminal.storage.items", PikoGui.grouped(view.used()), PikoGui.grouped(view.capacity())));
        if (view.fluidCapacity() > 0) {
            lines.add(Component.translatable("gui.piko.terminal.storage.fluids", PikoGui.grouped(view.fluidUsed() / 1000),
                    PikoGui.grouped(view.fluidCapacity() / 1000)));
        }
        if (view.chemicalCapacity() > 0) {
            lines.add(Component.translatable("gui.piko.terminal.storage.chemicals", PikoGui.grouped(view.chemicalUsed() / 1000),
                    PikoGui.grouped(view.chemicalCapacity() / 1000)));
        }
        return lines;
    }

    /** L'infobulle du bouton « Taches » dit combien de taches tournent ; sans tache, le bouton n'en a pas. */
    private void updateJobsTooltip() {
        int jobs = menu.view().activeJobs();
        if (jobs != tooltipJobs) {
            tooltipJobs = jobs;
            jobsButton.setTooltip(jobs <= 0 ? null : Tooltip.create(jobs == 1
                    ? Component.translatable("gui.piko.terminal.jobs.active.one")
                    : Component.translatable("gui.piko.terminal.jobs.active", PikoGui.grouped(jobs))));
        }
    }

    /** Le titre, ou {@link #shortTitle()} s'il est trop long pour l'en-tete (un terminal sans fil porte le nom de son objet). */
    private Component shownTitle() {
        return font.width(title) <= TITLE_W - 6 ? title : shortTitle();
    }

    /** Ce que dit l'en-tete quand le titre ne tient pas : le nom du terminal pose. Les terminaux plus longs donnent le leur. */
    protected Component shortTitle() {
        return PikoItems.TERMINAL.get().getDescription();
    }

    /** Combien d'exemplaires de cet objet le terminal connait dans le reseau, d'apres ce que le serveur lui a envoye. */
    public long knownCount(ItemStack template) {
        return menu.view().count(template);
    }

    /** Les lignes et colonnes affichees. */
    public int shownRows() {
        return layout.rows();
    }

    public int shownColumns() {
        return layout.columns();
    }

    /** Les cases affichees, dans l'ordre : un objet, un liquide ({@link FluidStack}) ou l'identifiant d'un produit chimique. */
    public List<Object> shownCells() {
        List<Object> shown = new ArrayList<>(cells.size());
        for (Cell cell : cells) {
            shown.add(switch (cell) {
                case ItemCell item -> item.template();
                case FluidCell fluid -> fluid.entry().fluid();
                case ChemicalCell chemical -> chemical.id();
                case ResourceCell resource -> resource.value();
            });
        }
        return shown;
    }

    /** Les cases se recalculent quand le menu a recu du neuf (dans l'ordre fige tant que Maj est tenu), et quand Maj est lache. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (menu.view().revision() != shownRevision) {
            refilter(hasShiftDown());
        } else if (frozen && !hasShiftDown()) {
            refilter(false);
        }
        updateJobsTooltip();
        resources.update();
    }

    private void refilter(boolean freeze) {
        TerminalView view = menu.view();
        shownRevision = view.revision();
        String query = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        cells = grid.build(view, query, types(), tabKind(), order(), direction(), freeze ? cells : null);
        frozen = freeze;
        scroll = Math.max(0, Math.min(scroll, maxScroll()));
    }

    private int maxScroll() {
        int columns = layout.columns();
        return Math.max(0, (cells.size() + columns - 1) / columns - layout.rows());
    }

    /** Le rang de la case sous la souris dans {@link #cells} (au-dela de la fin pour une case vide) ; -1 hors de la grille. */
    private int cellAt(double mouseX, double mouseY) {
        int x = (int) Math.floor(mouseX) - leftPos - GRID_X;
        int y = (int) Math.floor(mouseY) - topPos - gridY();
        if (x < 0 || y < 0 || x >= layout.columns() * CELL || y >= layout.rows() * CELL) {
            return -1;
        }
        return (scroll + y / CELL) * layout.columns() + x / CELL;
    }

    @Nullable
    private Cell cell(int index) {
        return index >= 0 && index < cells.size() ? cells.get(index) : null;
    }

    /** Ce qu'il y a sous la souris dans la grille, pour JEI (touches R et U) : un objet ou un liquide, et le coin de sa case. */
    public record Hovered(Object ingredient, int x, int y) {}

    /**
     * La grille est dessinee a la main, sans vraies cases : JEI demande ici ce qu'il y a sous la souris. La chimie n'y est pas, JEI ne la
     * connait que par Mekanism. {@code null} hors de la grille ou sur une case vide.
     */
    @Nullable
    public Hovered hovered(double mouseX, double mouseY) {
        StripCell strip = stripCellAt(mouseX, mouseY);
        if (strip != null) {
            return strip.job() == null ? null : ingredient(strip.job().product(), strip.x(), strip.y());
        }
        int index = cellAt(mouseX, mouseY);
        Cell cell = cell(index);
        if (cell == null) {
            return null;
        }
        int x = leftPos + GRID_X + (index % layout.columns()) * CELL + 1;
        int y = topPos + gridY() + (index / layout.columns() - scroll) * CELL + 1;
        return switch (cell) {
            case ItemCell item -> new Hovered(item.template().copyWithCount(1), x, y);
            // un seau : la quantite de la case peut etre nulle (liquide seulement fabricable), et JEI refuse un liquide vide
            case FluidCell fluid -> new Hovered(fluid.entry().fluid().copyWithAmount(FluidType.BUCKET_VOLUME), x, y);
            case ChemicalCell chemical -> null;
            case ResourceCell resource -> null; // JEI ne connait pas les ressources d'addon
        };
    }

    /** Ce que JEI lit du produit d'une tache : l'objet, ou un seau du liquide ; rien pour la chimie (comme la grille). */
    @Nullable
    private static Hovered ingredient(CraftKey key, int x, int y) {
        return switch (key) {
            case CraftKey.ItemKey item -> new Hovered(item.stack().stack().copyWithCount(1), x, y);
            case CraftKey.FluidKey fluid -> new Hovered(fluid.template().copyWithAmount(FluidType.BUCKET_VOLUME), x, y);
            case CraftKey.ChemicalKey chemical -> null;
        };
    }

    // --- ligne des taches en cours (terminal de fabrication) ---

    /**
     * Une case de la ligne des taches sous la souris : sa tache ({@code null} pour la case « +n »), et le coin de son icone, a l'ecran.
     */
    private record StripCell(@Nullable TerminalJobsPayload.Entry job, int x, int y) {}

    /**
     * Ce que la ligne montre : les taches du reglage du joueur (les siennes ou celles du reseau), autant que de cases apres le bouton (une
     * colonne de la grille chacune), la derniere disant « +n » quand elles ne tiennent pas. Vide sans ligne.
     */
    private JobStrip.Shown<TerminalJobsPayload.Entry> stripCells() {
        if (!showsJobStrip()) {
            return new JobStrip.Shown<>(List.of(), 0);
        }
        return JobStrip.shown(menu.view().jobs(), stripMode(), TerminalJobsPayload.Entry::mine, layout.columns() - 1);
    }

    /** Le coin haut gauche de la case de rang {@code index} de la ligne (la premiere apres le bouton), depuis le haut gauche du terminal. */
    private static int stripCellX(int index) {
        return GRID_X + (index + 1) * CELL;
    }

    /** La case de la ligne sous la souris (une tache, ou « +n ») ; {@code null} ailleurs, sur le bouton et sur une case vide. */
    @Nullable
    private StripCell stripCellAt(double mouseX, double mouseY) {
        if (!showsJobStrip()) {
            return null;
        }
        int x = (int) Math.floor(mouseX) - leftPos - GRID_X - CELL;
        int y = (int) Math.floor(mouseY) - topPos - HEADER_HEIGHT;
        if (x < 0 || y < 0 || y >= CELL) {
            return null;
        }
        int index = x / CELL;
        JobStrip.Shown<TerminalJobsPayload.Entry> shown = stripCells();
        boolean more = shown.hidden() > 0 && index == shown.cells().size();
        if (index > shown.cells().size() || index == shown.cells().size() && !more) {
            return null;
        }
        return new StripCell(more ? null : shown.cells().get(index), leftPos + stripCellX(index) + 1, topPos + HEADER_HEIGHT + 1);
    }

    /** Le fond de la ligne : un creux sous toutes ses cases, une case par tache, au contour violet quand elle attend (comme l'ecran des taches). */
    private void renderStripBg(GuiGraphics g, int x, int y) {
        if (!showsJobStrip()) {
            return;
        }
        PikoGui.field(g, x + stripCellX(0), y + HEADER_HEIGHT, (layout.columns() - 1) * CELL, CELL);
        JobStrip.Shown<TerminalJobsPayload.Entry> shown = stripCells();
        for (int i = 0; i < shown.cells().size(); i++) {
            boolean waiting = shown.cells().get(i).state() == CraftJobsPayload.STATE_WAITING;
            int cx = x + stripCellX(i);
            PikoGui.slot(g, cx, y + HEADER_HEIGHT, waiting ? PikoGui.VIOLET : PikoGui.BORDER);
            if (waiting) {
                g.fill(cx + 1, y + HEADER_HEIGHT + 1, cx + CELL - 1, y + HEADER_HEIGHT + CELL - 1, 0x40B07CFF);
            }
        }
        if (shown.hidden() > 0) {
            PikoGui.slot(g, x + stripCellX(shown.cells().size()), y + HEADER_HEIGHT, PikoGui.BORDER);
        }
    }

    /**
     * Les taches de la ligne : l'icone du produit, ce qu'il reste a fabriquer en petit au coin (abrege comme la grille : un nombre, ou des
     * seaux pour un liquide), et une barre de 2 px en bas, les operations lancees sur leur total. La case « +n » compte les autres.
     */
    private void renderStrip(GuiGraphics g) {
        if (!showsJobStrip()) {
            return;
        }
        JobStrip.Shown<TerminalJobsPayload.Entry> shown = stripCells();
        int y = topPos + HEADER_HEIGHT + 1;
        for (int i = 0; i < shown.cells().size(); i++) {
            TerminalJobsPayload.Entry job = shown.cells().get(i);
            int x = leftPos + stripCellX(i) + 1;
            PikoGui.key(g, job.product(), x, y);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(x, y + 14, x + 16, y + 16, PikoGui.SLOT);
            g.fill(x, y + 14, x + JobStrip.progress(job.done(), job.total(), 16), y + 16, PikoGui.ACCENT);
            if (job.remaining() > 0) {
                String count = job.product().inMillibuckets() ? FluidLabel.of(job.remaining()) : PikoGui.shortCount(job.remaining());
                g.pose().scale(0.6f, 0.6f, 1f);
                g.drawString(font, count, (int) ((x + 17) / 0.6f) - font.width(count), (int) ((y + STRIP_COUNT_Y) / 0.6f), 0xFFFFFFFF, true);
            }
            g.pose().popPose();
        }
        if (shown.hidden() > 0) {
            String more = "+" + PikoGui.shortCount(shown.hidden());
            int x = leftPos + stripCellX(shown.cells().size()) + 1;
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawString(font, more, x + 8 - font.width(more) / 2, y + 4, PikoGui.TEXT, false);
            g.pose().popPose();
        }
    }

    /**
     * L'infobulle d'une case de la ligne (main vide seulement, comme la grille) : le produit et la quantite demandee, ce qu'il en reste,
     * les operations, l'etat, qui l'a lancee ; la case « +n » compte les autres. {@code null} hors de la ligne.
     */
    @Nullable
    private List<Component> stripTooltip(int mouseX, int mouseY) {
        StripCell cell = stripCellAt(mouseX, mouseY);
        if (cell == null || !menu.getCarried().isEmpty()) {
            return null;
        }
        TerminalJobsPayload.Entry job = cell.job();
        if (job == null) {
            int hidden = stripCells().hidden();
            return List.of(Component.translatable(hidden == 1 ? "gui.piko.terminal.job_strip.more.one" : "gui.piko.terminal.job_strip.more",
                            PikoGui.grouped(hidden)),
                    Component.translatable("gui.piko.terminal.job_strip.more.hint").withColor(PikoGui.TEXT_DIM));
        }
        CraftKey product = job.product();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.empty().append(PikoGui.amount(product, job.amount())).append(" × ").append(product.name()));
        lines.add(Component.translatable("gui.piko.terminal.job_strip.remaining", PikoGui.amount(product, job.remaining())).withColor(PikoGui.ACCENT));
        if (job.total() > 0) {
            lines.add(Component.translatable("gui.piko.craft.jobs.progress", PikoGui.grouped(job.done()), PikoGui.grouped(job.total()))
                    .withColor(PikoGui.TEXT_DIM));
        }
        lines.add(switch (job.state()) {
            case CraftJobsPayload.STATE_WAITING -> Component.translatable("gui.piko.terminal.job_strip.waiting").withColor(PikoGui.VIOLET);
            case CraftJobsPayload.STATE_AWAITING -> Component.translatable("gui.piko.terminal.job_strip.awaiting").withColor(PikoGui.ACCENT);
            default -> Component.translatable("gui.piko.craft.jobs.running").withColor(PikoGui.ACCENT);
        });
        lines.add((job.automatic() ? Component.translatable("gui.piko.terminal.job_strip.automation")
                : Component.translatable("gui.piko.terminal.job_strip.launched_by", job.launcher().get())).withColor(PikoGui.TEXT_DIM));
        lines.add(Component.translatable("gui.piko.terminal.job_strip.hint").withColor(PikoGui.TEXT_DIM));
        return lines;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderJobsBadge(g);
        renderStrip(g);
        for (int row = 0; row < layout.rows(); row++) {
            for (int col = 0; col < layout.columns(); col++) {
                Cell cell = cell((scroll + row) * layout.columns() + col);
                if (cell == null) {
                    continue;
                }
                int x = leftPos + GRID_X + col * CELL + 1;
                int y = topPos + gridY() + row * CELL + 1;
                switch (cell) {
                    case ItemCell item -> renderItem(g, item, x, y);
                    case FluidCell fluid -> renderFluid(g, fluid.entry(), x, y);
                    case ChemicalCell chemical -> renderChemical(g, chemical, x, y);
                    case ResourceCell resource -> renderResource(g, resource, x, y);
                }
            }
        }
        List<Component> lines = stripTooltip(mouseX, mouseY);
        if (lines == null) {
            lines = cellTooltip(cellAt(mouseX, mouseY));
        }
        if (lines != null) {
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        } else {
            renderTooltip(g, mouseX, mouseY);
        }
    }

    private void renderItem(GuiGraphics g, ItemCell item, int x, int y) {
        g.renderItem(item.template(), x, y);
        if (craftable(item.template())) {
            PikoGui.craftableCorner(g, x, y);
        }
        renderCount(g, item.amount(), x, y);
    }

    /** Une ressource d'addon : l'icone que son type donne, et sa quantite comme celle d'un objet. */
    private void renderResource(GuiGraphics g, ResourceCell resource, int x, int y) {
        g.renderItem(resource.icon(), x, y);
        renderCount(g, resource.amount(), x, y);
    }

    /** La quantite d'une case comptee a l'unite (un objet, une ressource d'addon) ; rien a 0. */
    private void renderCount(GuiGraphics g, long amount, int x, int y) {
        if (amount == 0) {
            return;
        }
        // l'echelle nette la plus proche de 0,6 (voir PikoGui.snapScale) ; a l'echelle d'interface 1, rien n'est plus petit que 1 : le nombre
        // s'ecrit alors a trois signes, comme celui d'un liquide
        float scale = PikoGui.snapScale(COUNT_SCALE, PikoGui.guiScale());
        String count = PikoGui.cellCount(amount, scale);
        if (scale >= 1) {
            amountLabel(g, count, x, y);
            return;
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, count, (int) ((x + 17) / scale) - font.width(count), (int) ((y + 11) / scale), 0xFFFFFFFF, true);
        g.pose().popPose();
    }

    /**
     * Un liquide ou un gaz dans sa case, sa quantite en seaux abregee a trois signes (« .75 », « 3 », « 12K », voir {@link FluidLabel}), a
     * l'echelle 1 ; l'infobulle dit la quantite exacte en mB. Un liquide que le reseau fabrique porte le coin violet des objets fabricables
     * (sans stock, sa case n'a pas de quantite). Toutes les quantites sont celles du stock ({@link TerminalView.FluidEntry#amount()}),
     * jamais celles de la pile modele.
     */
    private void renderFluid(GuiGraphics g, TerminalView.FluidEntry entry, int x, int y) {
        PikoGui.fluid(g, entry.fluid(), x, y);
        if (craftable(entry.fluid())) {
            PikoGui.craftableCorner(g, x, y);
        }
        if (entry.amount() > 0) {
            amountLabel(g, FluidLabel.of(entry.amount()), x, y);
        }
    }

    /** Un produit de Mekanism dans sa case, sa quantite en seaux abregee comme les liquides ; l'infobulle dit les mB. */
    private void renderChemical(GuiGraphics g, ChemicalCell chemical, int x, int y) {
        fr.piko.compat.mekanism.MekanismCompatClient.render(g, chemical.id(), x, y);
        amountLabel(g, FluidLabel.of(chemical.amount()), x, y);
    }

    /** Comme le compte d'un objet du vanilla : au coin bas droit de la case, a l'echelle 1, par-dessus l'icone. */
    private void amountLabel(GuiGraphics g, String count, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.drawString(font, count, x + 17 - font.width(count), y + 9, 0xFFFFFFFF, true);
        g.pose().popPose();
    }

    /**
     * L'infobulle de la case de rang {@code index} : celle de l'objet (main vide seulement, comme le vanilla), du liquide ou du produit
     * chimique. Avec un contenant plein en main, la grille dit qu'un clic droit le vide dans le reseau (comme AE2). {@code null} : rien.
     */
    @Nullable
    private List<Component> cellTooltip(int index) {
        if (index < 0) {
            return null;
        }
        ItemStack carried = menu.getCarried();
        Component store = storeHint(carried, cell(index));
        if (store != null) {
            return List.of(store);
        }
        return switch (cell(index)) {
            case null -> null;
            case ItemCell item -> {
                if (!carried.isEmpty()) {
                    yield null;
                }
                List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(minecraft, item.template()));
                lines.add(Component.translatable("gui.piko.terminal.stock", PikoGui.grouped(item.amount())).withColor(PikoGui.ACCENT));
                if (craftable(item.template())) {
                    lines.add(Component.translatable("gui.piko.terminal.craft").withColor(PikoGui.VIOLET));
                }
                yield lines;
            }
            case FluidCell fluid -> {
                TerminalView.FluidEntry entry = fluid.entry();
                List<Component> lines = new ArrayList<>();
                lines.add(entry.fluid().getHoverName());
                lines.add(Component.translatable("gui.piko.terminal.fluid_stock", PikoGui.grouped(entry.amount())).withColor(PikoGui.ACCENT));
                if (craftable(entry.fluid())) {
                    lines.add(Component.translatable("gui.piko.terminal.fluid_craft").withColor(PikoGui.VIOLET));
                }
                if (entry.amount() > 0) {
                    lines.add(Component.translatable("gui.piko.terminal.fluid_hint").withColor(PikoGui.TEXT_DIM)); // rien a verser dans un conteneur sans stock
                }
                yield lines;
            }
            case ChemicalCell chemical -> List.of(MekanismCompat.name(chemical.id()),
                    Component.translatable("gui.piko.terminal.fluid_stock", PikoGui.grouped(chemical.amount())).withColor(PikoGui.ACCENT),
                    Component.translatable("gui.piko.terminal.chemical_hint").withColor(PikoGui.TEXT_DIM));
            case ResourceCell resource -> carried.isEmpty() ? List.of(resource.name(),
                    Component.translatable("gui.piko.terminal.stock", resource.amountText()).withColor(PikoGui.ACCENT)) : null;
        };
    }

    /** « Clic droit : verser l'eau dans le reseau » quand le contenant tenu est plein et que la grille montre sa sorte ; sinon {@code null}. */
    @Nullable
    private Component storeHint(ItemStack carried, @Nullable Cell cell) {
        if (emptiesFluid(carried, cell)) {
            FluidStack inside = FluidUtil.getFluidContained(carried).orElse(FluidStack.EMPTY);
            return Component.translatable("gui.piko.terminal.fluid_store", inside.getHoverName()).withColor(PikoGui.ACCENT);
        }
        if (emptiesChemical(carried, cell)) {
            return Component.translatable("gui.piko.terminal.chemical_store").withColor(PikoGui.ACCENT);
        }
        return null;
    }

    /** Un clic droit avec ce contenant plein le vide dans les disques de liquides : la grille montre les liquides, la case n'est pas chimique. */
    private boolean emptiesFluid(ItemStack carried, @Nullable Cell cell) {
        return !carried.isEmpty() && types().shows(TerminalSort.Types.FLUIDS) && !(cell instanceof ChemicalCell)
                && FluidUtil.getFluidContained(carried).isPresent();
    }

    /** Un clic droit avec cette cuve chimique pleine la vide dans les disques chimiques (avec Mekanism). */
    private boolean emptiesChemical(ItemStack carried, @Nullable Cell cell) {
        return !carried.isEmpty() && MekanismCompat.isLoaded() && types().shows(TerminalSort.Types.CHEMICALS) && !(cell instanceof FluidCell)
                && MekanismCompat.holdsChemical(carried);
    }

    /**
     * La pastille des taches en cours : au coin haut droit du bouton « Taches », a cheval sur son bord haut, la ou le libelle n'a pas
     * d'encre (ses lettres les plus hautes sont a gauche). Rien tant qu'aucune tache ne tourne.
     */
    private void renderJobsBadge(GuiGraphics g) {
        int jobs = menu.view().activeJobs();
        if (jobs <= 0) {
            return;
        }
        // l'echelle et la place du chiffre sont calees sur la grille de pixels de l'ecran : un chiffre net a toutes les echelles d'interface ;
        // a l'echelle 1, le chiffre est en taille normale et la pastille grandit pour lui
        double guiScale = PikoGui.guiScale();
        float scale = PikoGui.snapScale(BADGE_TEXT_SCALE, guiScale);
        String text = PikoGui.cellCount(jobs, scale);
        float textWidth = font.width(text) * scale;
        int height = Math.max(BADGE_HEIGHT, Math.round(8 * scale));
        int width = Math.max(height, (int) Math.ceil(textWidth) + 4);
        int right = jobsButton.getX() + jobsButton.getWidth() + 1;
        int left = right - width;
        int top = jobsButton.getY() - 3;
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        // coins coupes : une pastille, pas un rectangle
        g.fill(left + 1, top, right - 1, top + height, PikoGui.ACCENT);
        g.fill(left, top + 1, right, top + height - 1, PikoGui.ACCENT);
        g.pose().translate(PikoGui.snapToPixel(left + (width - textWidth) / 2f, guiScale), PikoGui.snapToPixel(top + (height - 8 * scale) / 2f, guiScale), 0);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, text, 0, 0, PikoGui.SLOT, false);
        g.pose().popPose();
    }

    private int scrollX() {
        return GRID_X + layout.columns() * CELL + 4;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        PikoGui.panel(g, x, y, imageWidth, imageHeight);
        Rect2i toolbar = toolbarArea();
        PikoGui.panel(g, toolbar.getX(), toolbar.getY(), toolbar.getWidth(), toolbar.getHeight());
        resources.render(g, font);
        PikoGui.field(g, x + SEARCH_X, y + 2, imageWidth - 5 - SEARCH_X, 14);
        for (int row = 0; row < layout.rows(); row++) {
            for (int col = 0; col < layout.columns(); col++) {
                PikoGui.slot(g, x + GRID_X + col * CELL, y + gridY() + row * CELL, PikoGui.BORDER);
            }
        }
        renderStripBg(g, x, y);
        int trackTop = y + gridY();
        int trackHeight = layout.rows() * CELL;
        g.fill(x + scrollX(), trackTop, x + scrollX() + 6, trackTop + trackHeight, PikoGui.SLOT);
        g.fill(x + scrollX(), trackTop + thumbY(), x + scrollX() + 6, trackTop + thumbY() + thumbHeight(), PikoGui.ACCENT);
        // Jauge de remplissage : le stockage de la sorte montree (les objets quand tout est montre ; l'infobulle dit les trois)
        TerminalView view = menu.view();
        int barY = y + gridY() + layout.rows() * CELL + 1;
        int barWidth = layout.columns() * CELL;
        g.fill(x + GRID_X, barY, x + GRID_X + barWidth, barY + 2, PikoGui.SLOT);
        ResourceKind<?> kind = tabKind();
        long shownCapacity = switch (types()) {
            case FLUIDS -> view.fluidCapacity();
            case CHEMICALS -> view.chemicalCapacity();
            case RESOURCES -> kind == null ? 0 : view.resourceCapacity(kind);
            default -> view.capacity();
        };
        long shownUsed = switch (types()) {
            case FLUIDS -> view.fluidUsed();
            case CHEMICALS -> view.chemicalUsed();
            case RESOURCES -> kind == null ? 0 : view.resourceUsed(kind);
            default -> view.used();
        };
        if (shownCapacity > 0) {
            g.fillGradient(x + GRID_X, barY, x + GRID_X + (int) (barWidth * shownUsed / shownCapacity), barY + 2, PikoGui.VIOLET, PikoGui.ACCENT);
        }
        for (int i = 0; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            PikoGui.slot(g, x + slot.x - 1, y + slot.y - 1, PikoGui.BORDER);
        }
    }

    private int thumbHeight() {
        int trackHeight = layout.rows() * CELL;
        return maxScroll() == 0 ? trackHeight : Math.max(12, trackHeight * layout.rows() / (layout.rows() + maxScroll()));
    }

    private int thumbY() {
        return maxScroll() == 0 ? 0 : (layout.rows() * CELL - thumbHeight()) * scroll / maxScroll();
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, shownTitle(), titleLabelX, titleLabelY, PikoGui.TEXT, false);
        // rien ne tourne : la ligne garde sa place (la grille ne saute pas a chaque fin de tache) et le dit
        if (showsJobStrip() && stripCells().cells().isEmpty() && stripCells().hidden() == 0) {
            g.drawString(font, Component.translatable("gui.piko.terminal.job_strip.empty"), GRID_X + CELL + 4, HEADER_HEIGHT + 5, PikoGui.TEXT_DIM, false);
        }
        TerminalView view = menu.view();
        boolean fluids = types() == TerminalSort.Types.FLUIDS;
        boolean chemicals = types() == TerminalSort.Types.CHEMICALS;
        ResourceKind<?> kind = tabKind();
        Component storage = kind != null ? Component.translatable("gui.piko.resource_storage", ResourceKind.tabName(tab().kind()),
                PikoGui.grouped(view.resourceUsed(kind)), PikoGui.grouped(view.resourceCapacity(kind)))
                : chemicals ? Component.translatable("gui.piko.chemical_storage", PikoGui.grouped(view.chemicalUsed() / 1000),
                PikoGui.grouped(view.chemicalCapacity() / 1000))
                : fluids ? Component.translatable("gui.piko.fluid_storage", PikoGui.grouped(view.fluidUsed() / 1000),
                PikoGui.grouped(view.fluidCapacity() / 1000))
                : Component.translatable("gui.piko.storage", PikoGui.grouped(view.used()), PikoGui.grouped(view.capacity()));
        // Les milliers groupes allongent l'etiquette du stockage : elle perd « Inventaire » a sa gauche, puis son prefixe (voir StorageLabelFit).
        // Elle reste calee a droite du terminal : plus large, il lui laisse la place que l'inventaire centre ne prend pas
        int right = imageWidth - 8;
        StorageLabelFit fit = StorageLabelFit.of(font.width(storage), right - inventoryLabelX, font.width(playerInventoryTitle), STORAGE_LABEL_GAP);
        if (fit == StorageLabelFit.BESIDE_INVENTORY) {
            g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
        } else if (fit == StorageLabelFit.NUMBERS_ONLY && !fluids && !chemicals && kind == null) { // l'etiquette des liquides n'a pas de prefixe : elle reste telle quelle
            storage = Component.translatable("gui.piko.storage.short", PikoGui.grouped(view.used()), PikoGui.grouped(view.capacity()));
        }
        storageLabelX = right - font.width(storage);
        g.drawString(font, storage, storageLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
        // un terminal sans fil coupe de son reseau (hors de portee, non relie, decharge) dit pourquoi ; sinon, le reseau lui-meme est hors ligne
        String problem = menu.wirelessProblem();
        if (!view.online() || problem != null) {
            Component offline = Component.translatable(problem != null ? "gui.piko.terminal.wireless." + problem : "gui.piko.terminal.offline");
            // le voile est centre sur la grille : 40 a 66 pour les 6 lignes du terminal ordinaire ; dessous, d'ou se compte la portee
            // (WirelessReach.detail), coupe a la largeur de la grille, et le voile grandit d'autant
            int middle = gridY() + layout.rows() * CELL / 2 - 1;
            int gridWidth = layout.columns() * CELL;
            Component detail = problem != null ? menu.wirelessDetail() : null;
            var lines = detail == null ? List.<net.minecraft.util.FormattedCharSequence>of() : font.split(detail, gridWidth - 8);
            int half = 13 + lines.size() * 5;
            g.fill(GRID_X, middle - half, GRID_X + gridWidth, middle + half, 0xCC16191D);
            int y = middle - 4 - lines.size() * 5;
            g.drawCenteredString(font, offline, GRID_X + gridWidth / 2, y, 0xFFFF6A6A);
            for (var line : lines) {
                y += 10;
                g.drawCenteredString(font, line, GRID_X + gridWidth / 2, y, 0xFFE0B8B8);
            }
        }
        // la case du terminal sans fil ouvert ne se prend pas : un voile sombre la couvre, objet compris, comme dans AE2, dans la barre comme
        // dans les trois rangees (la main secondaire et les accessoires ne sont pas des cases du menu)
        int locked = menu.lockedMenuSlot();
        if (locked >= 0) {
            var slot = menu.getSlot(locked);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x80000000);
            g.pose().popPose();
        }
    }

    /** La barre de defilement, a droite de la grille (sa largeur et la hauteur de la grille). */
    private boolean overScrollbar(double mouseX, double mouseY) {
        double x = mouseX - leftPos - scrollX();
        double y = mouseY - topPos - gridY();
        return x >= 0 && x < 6 && y >= 0 && y < layout.rows() * CELL;
    }

    /** Le curseur de la barre suit la souris : son milieu sous elle. */
    private void scrollTo(double mouseY) {
        int travel = layout.rows() * CELL - thumbHeight();
        if (travel <= 0) {
            return;
        }
        double position = mouseY - topPos - gridY() - thumbHeight() / 2.0;
        scroll = (int) Math.round(Math.max(0, Math.min(1, position / travel)) * maxScroll());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // un clic hors de la recherche la quitte : les touches reviennent au terminal (R et U de JEI, E qui le ferme)
        if (search.isFocused() && !search.isMouseOver(mouseX, mouseY)) {
            unfocusSearch();
        }
        if (button == 0 && maxScroll() > 0 && overScrollbar(mouseX, mouseY)) {
            draggingScroll = true;
            scrollTo(mouseY);
            return true;
        }
        StripCell strip = stripCellAt(mouseX, mouseY);
        if (strip != null) {
            // une case de tache ouvre l'ecran des taches sur son unite, la case « +n » sur toutes ; jamais avec un objet en main
            if (button == 0 && menu.getCarried().isEmpty()) {
                minecraft.setScreen(new CraftJobsScreen(this, strip.job() == null ? null : strip.job().cpu()));
            }
            return true;
        }
        int index = cellAt(mouseX, mouseY);
        if (index < 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        Cell cell = cell(index);
        ItemStack carried = menu.getCarried();
        // clic droit avec un contenant plein, n'importe ou sur la grille : il se vide dans le reseau (comme AE2)
        if (button == 1 && emptiesFluid(carried, cell)) {
            PacketDistributor.sendToServer(new fr.piko.network.TerminalFluidPayload(menu.containerId, false, FluidStack.EMPTY));
            return true;
        }
        if (button == 1 && emptiesChemical(carried, cell)) {
            sendChemical(false, ResourceLocation.fromNamespaceAndPath("mekanism", "empty"));
            return true;
        }
        // une case vide se comporte selon la sorte montree : l'ancien onglet liquides (ou chimie) quand la grille ne montre qu'elle
        boolean chemical = cell instanceof ChemicalCell || cell == null && types() == TerminalSort.Types.CHEMICALS;
        boolean fluid = cell instanceof FluidCell || cell == null && types() == TerminalSort.Types.FLUIDS;
        // un objet tenu qui ne peut pas contenir la sorte de la case (un diamant sur l'eau) se range dans le reseau, comme sur une case
        // d'objet : AE2 fait de meme
        if (!carried.isEmpty() && (button == 0 || button == 1)
                && (chemical && !MekanismCompat.chemicalContainer(carried) || fluid && FluidUtil.getFluidHandler(carried).isEmpty())) {
            itemClick(button, null);
            return true;
        }
        if (cell instanceof ResourceCell || cell == null && types() == TerminalSort.Types.RESOURCES) {
            // une ressource d'addon ne sort pas par le terminal : un objet tenu se range dans le reseau, comme ailleurs sur la grille
            if (!carried.isEmpty() && (button == 0 || button == 1)) {
                itemClick(button, null);
            }
            return true;
        }
        if (chemical) {
            chemicalClick((ChemicalCell) cell);
            return true;
        }
        if (fluid) {
            fluidClick(button, cell == null ? null : ((FluidCell) cell).entry());
            return true;
        }
        if (button == 0 || button == 1) {
            itemClick(button, (ItemCell) cell);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Une case chimique : une cuve chimique pleine se vide dans le reseau ; vide, elle se remplit du produit de la case. */
    private void chemicalClick(@Nullable ChemicalCell cell) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty()) {
            return;
        }
        if (MekanismCompat.holdsChemical(carried)) {
            sendChemical(false, ResourceLocation.fromNamespaceAndPath("mekanism", "empty"));
        } else if (cell != null) {
            sendChemical(true, cell.id());
        }
    }

    private void sendChemical(boolean fill, ResourceLocation chemical) {
        PacketDistributor.sendToServer(new fr.piko.network.TerminalChemicalPayload(menu.containerId, fill, chemical));
    }

    /** Une case de liquide avale tout clic, quel que soit le bouton : jamais la logique des objets (voir {@link FluidCellClick}). */
    private void fluidClick(int button, @Nullable TerminalView.FluidEntry entry) {
        ItemStack carried = menu.getCarried();
        switch (FluidCellClick.of(button, hasControlDown(), carried.isEmpty(), entry != null && craftable(entry.fluid()))) {
            case OPEN_PLAN -> minecraft.setScreen(new CraftPlanScreen(this, CraftKey.of(entry.fluid()), CraftPlanScreen.FLUID_START));
            case FILL_OR_EMPTY -> {
                // Contenant plein : on le vide dans le reseau ; vide : on le remplit avec le liquide de la case
                if (FluidUtil.getFluidContained(carried).isPresent()) {
                    PacketDistributor.sendToServer(new fr.piko.network.TerminalFluidPayload(menu.containerId, false, FluidStack.EMPTY));
                } else if (entry != null) {
                    PacketDistributor.sendToServer(new fr.piko.network.TerminalFluidPayload(menu.containerId, true, entry.fluid().copyWithAmount(1)));
                }
            }
            case NOTHING -> {}
        }
    }

    /** Une case d'objet (ou une case vide) : deposer ce qu'on tient, prendre, ou demander une fabrication. */
    private void itemClick(int button, @Nullable ItemCell item) {
        ItemStack carried = menu.getCarried();
        if (!carried.isEmpty()) {
            send(button == 0 ? TerminalMenu.INSERT_ALL : TerminalMenu.INSERT_ONE, ItemStack.EMPTY);
        } else if (item != null) {
            boolean craftable = craftable(item.template());
            if (craftable && hasControlDown()) {
                if (hasShiftDown()) {
                    send(TerminalMenu.CRAFT_MANY, item.template());
                } else {
                    openPlan(item.template());
                }
            } else if (craftable && item.amount() == 0) {
                openPlan(item.template()); // rien a retirer : un clic simple sur un objet a 0 mene au plan
            } else if (item.amount() > 0) {
                int action = hasShiftDown() ? TerminalMenu.EXTRACT_TO_INVENTORY
                        : button == 1 ? TerminalMenu.EXTRACT_HALF : TerminalMenu.EXTRACT_STACK;
                send(action, item.template());
            }
        }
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

    private void openPlan(ItemStack template) {
        minecraft.setScreen(new CraftPlanScreen(this, template));
    }

    private boolean craftable(ItemStack stack) {
        return menu.view().craftable(stack);
    }

    private boolean craftable(FluidStack fluid) {
        return menu.view().craftable(fluid);
    }

    private void send(int action, ItemStack template) {
        PacketDistributor.sendToServer(new TerminalActionPayload(menu.containerId, action, template));
    }

    /** La molette regle le bouton qu'elle survole (les lignes, les colonnes, le tri...) ; ailleurs, elle fait defiler la grille. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        for (TerminalToolButton tool : allTools()) {
            if (tool.isMouseOver(mouseX, mouseY)) {
                tool.scroll(scrollY);
                return true;
            }
        }
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(scrollY)));
        return true;
    }

    private List<TerminalToolButton> allTools() {
        List<TerminalToolButton> all = new ArrayList<>(tools);
        all.add(typesButton);
        if (stripButton != null) {
            all.add(stripButton);
        }
        return all;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (search.isFocused()) {
            // Echap quitte la recherche sans fermer le terminal (un second Echap le ferme) ; les autres touches s'y tapent, E compris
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
        // la recherche a pu prendre la saisie sans passer par l'ecran : on la lui retire aussi
        search.setFocused(false);
    }
}

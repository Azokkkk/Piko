package fr.piko.client.screen;

import fr.piko.battery.BatteryBlockEntity;
import fr.piko.energy.FaceConfig;
import fr.piko.energy.RelativeSide;
import fr.piko.energy.EnergyHelper;
import fr.piko.client.armor.NovaWidgets;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineLayout;
import fr.piko.menu.MachineMenu;
import fr.piko.api.menu.SlotSpec;
import fr.piko.block.PushSides;
import fr.piko.storage.CraftingCoreBlockEntity;
import fr.piko.storage.HolderSettings;
import fr.piko.storage.MolecularAssemblerBlockEntity;
import fr.piko.storage.PatternProviderBlockEntity;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.craft.CoreRules;
import fr.piko.storage.craft.CpuSelection;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.client.gui.components.Tooltip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class MachineScreen extends fr.piko.api.client.PikoScreen<MachineMenu> {
    private static final int BAR_X = MachineLayout.ENERGY_BAR_X, BAR_Y = MachineLayout.ENERGY_BAR_Y;
    private static final int BAR_W = MachineLayout.ENERGY_BAR_W, BAR_H = MachineLayout.ENERGY_BAR_H;
    private static final int FLUID_X = 70, FLUID_Y = 17, FLUID_W = 16, FLUID_H = 52;
    private static final int OUTPUT_X = 122;
    private static final int THIRD_X = 142;
    // reglages d'un porteur de motifs : le fournisseur les met dans la colonne a droite de sa grille, le processeur sous la sienne
    private static final int HOLDER_ROW_H = 13, HOLDER_STEP_W = 14, HOLDER_RIGHT = 168;
    // la colonne du fournisseur commence sous sa case d'amelioration (y 6 a 22)
    private static final int PROVIDER_X = 66, PROVIDER_Y = 24, PROCESSOR_X = 8, PROCESSOR_Y = 73;
    /**
     * Le bouton « Terminal d'acces » est sur toute la largeur du panneau (de PROCESSOR_X a HOLDER_RIGHT) : son texte ne tient pas dans la colonne du
     * fournisseur, et un texte reduit a une echelle non entiere ne serait pas net. Sous la priorite pour le processeur ; pour le fournisseur, sous
     * sa grille et ses pages, donc sous le mode bloquant, la face de poussee et le texte des motifs ignores.
     */
    private static final int ACCESS_X = PROCESSOR_X, ACCESS_PROVIDER_Y = 95;
    /** Les boutons des pages du fournisseur : sous sa grille (qui finit a y 70), de x 8 a 62 comme elle. */
    private static final int PAGE_X = 8, PAGE_Y = 74, PAGE_W = 12, PAGE_H = 11, PAGE_STEP = 14;
    /** Largeur des infobulles de la face de poussee et des pages fermees. */
    private static final int PROVIDER_TOOLTIP_W = 170;
    /** La priorite du lecteur de disques : sous sa jauge de stockage (y 64 a 70), alignee sur elle. */
    private static final int DRIVE_X = 26, DRIVE_Y = 74;
    /** Lignes de la colonne du fournisseur pour le compte des motifs ignores : sous les boutons, loin au-dessus de l'inventaire. */
    private static final int IGNORED_LINES = 2;
    /** Largeur de l'explication des motifs ignores dans son infobulle. */
    private static final int IGNORED_TOOLTIP_W = 160;
    // le coeur : ses lignes de texte (a droite de la jauge d'energie) puis le bouton de son mode de selection
    private static final int CORE_X = 26, CORE_CLUSTER_Y = 18, CORE_MEMORY_Y = 30, CORE_COPROCESSORS_Y = 42, CORE_MODE_Y = 56;
    private static final int CORE_MODE_W = 120, CORE_MODE_H = 14;
    // l'assembleur : sa barre de progression, entre sa grille (cadres de x 25 a 79) et son tampon (de 93 a 147) : 3 pixels de chaque cote ; et
    // l'explication du tampon dans une infobulle
    private static final int ASSEMBLER_BAR_X = 83, ASSEMBLER_BAR_Y = 17, ASSEMBLER_BAR_W = 6, ASSEMBLER_BAR_H = 52;
    private static final int ASSEMBLER_BUFFER_TOOLTIP_W = 160;
    /**
     * Lignes des remarques sur le reseau de l'ordinateur central (trop grand, plusieurs ordinateurs) : elles tiennent entre le titre et le texte
     * de stockage (y 54). Les deux remarques a la fois en prennent quatre, resserrees.
     */
    private static final int NETWORK_WARNING_LINES = 3;
    /**
     * Le patron de la batterie, a droite de sa jauge : le dessus, puis gauche, avant, droite et arriere (vus de devant), puis le dessous. Il
     * finit avec la jauge (y 17 a 69).
     */
    private static final int FACES_X = 62, FACES_Y = 17, FACES_PITCH = 18;
    private final List<FaceButton> faceButtons = new ArrayList<>();
    private PikoButton blockingButton;
    private PikoButton pushButton;
    private final List<PikoButton> pageButtons = new ArrayList<>();
    /** Les pages ouvertes pour lesquelles les infobulles des pages sont faites : refaites seulement quand elles changent. */
    private int pageTooltipsFor = -1;
    private PikoButton accessButton;
    private PikoButton modeButton;
    /** Machine a paliers : la case « Trier », a droite du titre de l'inventaire, avant la carte de capacite. */
    private static final int SORT_X = 108, SORT_Y = 71, SORT_W = 40, SORT_H = 11;
    /** L'etat de la carte de fabrication de l'exportateur : une ligne centree sous son filtre (y 35 a 51), au-dessus de l'inventaire (y 72). */
    private static final int CARD_STATE_Y = 58;
    private static final int CARD_TOOLTIP_W = 170;
    private PikoCheckBox sortBox;
    /** Le panneau des extensions d'addon, pour l'ecran du reacteur seulement. */
    private final @org.jetbrains.annotations.Nullable ReactorScreenPanel reactorPanel;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, titleWithTier(menu, title));
        this.imageWidth = 176;
        this.imageHeight = 166 + menu.host().guiExtraHeight();
        this.inventoryLabelY = imageHeight - 94;
        this.reactorPanel = menu.host() instanceof fr.piko.reactor.ReactorControllerBlockEntity ? new ReactorScreenPanel(menu) : null;
    }

    /** Une machine montee d'un palier le dit dans son titre : « Broyeur (Elite) ». */
    private static Component titleWithTier(MachineMenu menu, Component title) {
        return menu.host() instanceof ProcessingMachineBlockEntity machine ? PikoGui.tierTitle(title, machine.tier()) : title;
    }

    private GuiPanel panel() {
        return menu.host().guiPanel();
    }

    private int holderX() {
        return switch (panel()) {
            case PROVIDER -> PROVIDER_X;
            case DRIVE -> DRIVE_X;
            default -> PROCESSOR_X;
        };
    }

    private int holderY() {
        return switch (panel()) {
            case PROVIDER -> PROVIDER_Y;
            case DRIVE -> DRIVE_Y;
            default -> PROCESSOR_Y;
        };
    }

    private int accessY() {
        return panel() == GuiPanel.PROVIDER ? ACCESS_PROVIDER_Y : holderY() + HOLDER_ROW_H + 2;
    }

    /** Un motif d'etabli que le fournisseur ignore, en ce moment : le fournisseur le dit lui-meme (IGNORED_PATTERNS), pas seulement le motif. */
    private boolean ignoredHere(ItemStack stack) {
        return panel() == GuiPanel.PROVIDER && menu.value(GuiValue.IGNORED_PATTERNS) > 0 && PatternProviderBlockEntity.ignores(stack);
    }

    // sous les trois rangees de boutons du fournisseur : priorite, mode bloquant, face de poussee
    private int ignoredY() {
        return holderY() + 3 * (HOLDER_ROW_H + 3) + 2;
    }

    /** Le compte des motifs d'etabli que le fournisseur ignore, a la largeur de sa colonne ; vide s'il n'y en a pas (ou pour un processeur). */
    private List<FormattedCharSequence> ignoredText() {
        int ignored = menu.value(GuiValue.IGNORED_PATTERNS);
        if (panel() != GuiPanel.PROVIDER || ignored <= 0) {
            return List.of();
        }
        Component text = ignored == 1 ? Component.translatable("gui.piko.provider.ignored.one") : Component.translatable("gui.piko.provider.ignored", ignored);
        List<FormattedCharSequence> lines = font.split(text, HOLDER_RIGHT - holderX());
        return lines.subList(0, Math.min(IGNORED_LINES, lines.size()));
    }

    /** Pourquoi ils sont ignores : en violet, coupee en lignes lisibles. */
    private List<Component> ignoredTooltip() {
        return wrapped(Component.translatable("gui.piko.provider.ignored.tooltip"), IGNORED_TOOLTIP_W, PikoGui.VIOLET);
    }

    /** Ce texte coupe en lignes de cette largeur, a cette couleur : pour une infobulle. */
    private List<Component> wrapped(Component text, int width, int color) {
        Style style = Style.EMPTY.withColor(color & 0xFFFFFF);
        List<Component> lines = new ArrayList<>();
        for (FormattedText part : font.getSplitter().splitLines(text, width, style)) {
            lines.add(Component.literal(part.getString()).withStyle(style));
        }
        return lines;
    }

    /** Une case du tampon de l'assembleur : de la 10e a la 18e case de la machine. */
    private boolean isAssemblerBufferSlot(int index) {
        return panel() == GuiPanel.ASSEMBLER && index >= MolecularAssemblerBlockEntity.GRID_SLOTS
                && index < MolecularAssemblerBlockEntity.GRID_SLOTS + MolecularAssemblerBlockEntity.BUFFER_VIEW;
    }

    /** La progression de la fabrication en cours, de 0 a 100. */
    private int assemblerPercent() {
        int max = menu.value(GuiValue.MAX_PROGRESS);
        return max <= 0 ? 0 : Mth.clamp(menu.value(GuiValue.PROGRESS) * 100 / max, 0, 100);
    }

    /**
     * Un motif d'etabli pose dans le fournisseur : son infobulle dit aussi pourquoi il est ignore. Une pile du tampon de l'assembleur dit qui la
     * reprendra.
     */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot != null && hoveredSlot.index < menu.layout().slots().size() && menu.layout().slots().get(hoveredSlot.index).page() != 0
                && closedPageShown()) {
            lines = new ArrayList<>(lines);
            lines.addAll(wrapped(Component.translatable("gui.piko.provider.page.closed"), PROVIDER_TOOLTIP_W, PikoGui.RED));
        } else if (hoveredSlot != null && hoveredSlot.index < menu.layout().slots().size() && ignoredHere(stack)) {
            lines = new ArrayList<>(lines);
            lines.addAll(ignoredTooltip());
        } else if (hoveredSlot != null && isAssemblerBufferSlot(hoveredSlot.index)) {
            lines = new ArrayList<>(lines);
            lines.addAll(wrapped(Component.translatable("gui.piko.assembler.buffer"), ASSEMBLER_BUFFER_TOOLTIP_W, PikoGui.TEXT_DIM));
        }
        return lines;
    }

    @Override
    protected void init() {
        super.init();
        blockingButton = null;
        pushButton = null;
        pageButtons.clear();
        pageTooltipsFor = -1;
        accessButton = null;
        modeButton = null;
        sortBox = null;
        if (menu.layout().progress() == MachineLayout.Progress.COLUMNS && menu.host() instanceof ProcessingMachineBlockEntity machine
                && machine.kind().sorts()) {
            // a la hauteur du titre de l'inventaire, qui descend avec un ecran plus haut (deux entrees par colonne)
            sortBox = addRenderableWidget(new PikoCheckBox(leftPos + SORT_X, topPos + SORT_Y + menu.host().guiExtraHeight(), SORT_W, SORT_H,
                    Component.translatable("gui.piko.machine.sort"), () -> send(ProcessingMachineBlockEntity.SORT_BUTTON)));
            sortBox.setTooltip(Tooltip.create(Component.translatable("gui.piko.machine.sort.tooltip")));
        }
        faceButtons.clear();
        switch (panel()) {
            case HOLDER, PROVIDER, DRIVE -> initHolderButtons();
            case CORE -> initCoreButtons();
            case BATTERY -> initFaceButtons();
            case NONE, ASSEMBLER, EXPORTER, IMPORTER -> {}
        }
    }

    /** Les six faces de la batterie, en patron de cube ; chaque bouton envoie le mode suivant (clic gauche) ou precedent (clic droit). */
    private void initFaceButtons() {
        for (RelativeSide side : RelativeSide.values()) {
            int column = switch (side) {
                case LEFT -> 0;
                case FRONT, TOP, BOTTOM -> 1;
                case RIGHT -> 2;
                case BACK -> 3;
            };
            int row = switch (side) {
                case TOP -> 0;
                case BOTTOM -> 2;
                default -> 1;
            };
            faceButtons.add(addRenderableWidget(new FaceButton(leftPos + FACES_X + column * FACES_PITCH, topPos + FACES_Y + row * FACES_PITCH, side,
                    () -> FaceConfig.unpack(menu.value(GuiValue.ENERGY_FACES)).mode(side),
                    button -> send((button == 1 ? BatteryBlockEntity.BUTTON_PREVIOUS : BatteryBlockEntity.BUTTON_NEXT) + side.ordinal()))));
        }
    }

    /**
     * La priorite de chaque porteur et du lecteur de disques ; le mode bloquant du fournisseur, et pour les porteurs la visibilite dans le
     * terminal d'acces aux motifs.
     */
    private void initHolderButtons() {
        int x = holderX();
        int y = holderY();
        PikoButton down = addRenderableWidget(new PikoButton(leftPos + x, topPos + y, HOLDER_STEP_W, HOLDER_ROW_H, Component.literal("-"),
                b -> send(hasShiftDown() ? HolderSettings.PRIORITY_DOWN_10 : HolderSettings.PRIORITY_DOWN)));
        down.setTooltip(Tooltip.create(Component.translatable("gui.piko.holder.priority.down")));
        PikoButton up = addRenderableWidget(new PikoButton(leftPos + HOLDER_RIGHT - HOLDER_STEP_W, topPos + y, HOLDER_STEP_W, HOLDER_ROW_H,
                Component.literal("+"), b -> send(hasShiftDown() ? HolderSettings.PRIORITY_UP_10 : HolderSettings.PRIORITY_UP)));
        up.setTooltip(Tooltip.create(Component.translatable("gui.piko.holder.priority.up")));
        if (panel() == GuiPanel.PROVIDER) {
            blockingButton = addRenderableWidget(new PikoButton(leftPos + x, topPos + y + HOLDER_ROW_H + 3, HOLDER_RIGHT - x, HOLDER_ROW_H,
                    blockingLabel(), b -> send(HolderSettings.TOGGLE_BLOCKING)));
            blockingButton.setTooltip(Tooltip.create(Component.translatable("gui.piko.holder.blocking.tooltip")));
            pushButton = addRenderableWidget(new PikoButton(leftPos + x, topPos + y + 2 * (HOLDER_ROW_H + 3), HOLDER_RIGHT - x, HOLDER_ROW_H,
                    pushLabel(), b -> send(HolderSettings.CYCLE_PUSH_SIDE)));
            pushButton.setTooltip(Tooltip.create(Component.translatable("gui.piko.provider.push.tooltip")));
            for (int page = 1; page <= menu.layout().pages(); page++) {
                int shown = page;
                pageButtons.add(addRenderableWidget(new PikoButton(leftPos + PAGE_X + (page - 1) * PAGE_STEP, topPos + PAGE_Y, PAGE_W, PAGE_H,
                        Component.literal(String.valueOf(page)), b -> menu.setPage(shown))));
            }
            updatePageButtons();
        }
        if (panel() == GuiPanel.DRIVE) {
            down.setTooltip(Tooltip.create(Component.translatable("gui.piko.drive.priority.tooltip")));
            up.setTooltip(Tooltip.create(Component.translatable("gui.piko.drive.priority.tooltip")));
            return;
        }
        accessButton = addRenderableWidget(new PikoButton(leftPos + ACCESS_X, topPos + accessY(), HOLDER_RIGHT - ACCESS_X, HOLDER_ROW_H,
                accessLabel(), b -> send(HolderSettings.TOGGLE_ACCESS_VISIBLE)));
        accessButton.setTooltip(Tooltip.create(Component.translatable("gui.piko.holder.access.tooltip")));
    }

    /** Le coeur : un bouton, qui fait tourner son mode de selection. */
    private void initCoreButtons() {
        modeButton = addRenderableWidget(new PikoButton(leftPos + CORE_X, topPos + CORE_MODE_Y, CORE_MODE_W, CORE_MODE_H, modeLabel(),
                b -> send(CraftingCoreBlockEntity.BUTTON_CYCLE_MODE)));
        modeButton.setTooltip(Tooltip.create(Component.translatable("gui.piko.core.mode.tooltip")));
    }

    private void send(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private Component modeLabel() {
        return Component.translatable(switch (CpuSelection.Mode.byId(menu.value(GuiValue.SELECTION_MODE))) {
            case ANY -> "gui.piko.core.mode.any";
            case PLAYERS_ONLY -> "gui.piko.core.mode.players";
            case AUTOMATION_ONLY -> "gui.piko.core.mode.automation";
        });
    }

    private Component accessLabel() {
        return Component.translatable(menu.value(GuiValue.ACCESS_VISIBLE) != 0 ? "gui.piko.holder.access.on" : "gui.piko.holder.access.off");
    }

    private Component pushLabel() {
        Direction side = PushSides.byId(menu.value(GuiValue.PUSH_SIDE));
        return side == null ? Component.translatable("gui.piko.provider.push.all")
                : Component.translatable("gui.piko.provider.push.side", PushSides.name(side));
    }

    /**
     * Les pages du fournisseur : une par page ouverte (1 + ses ameliorations de capacite), plus les pages fermees qui gardent des motifs, en
     * rouge, pour les reprendre. Une seule page ouverte et rien ailleurs : pas de bouton. La page montree est en couleur ; si elle se ferme
     * vide, l'ecran revient a la premiere.
     */
    private void updatePageButtons() {
        int open = menu.value(GuiValue.PAGES_OPEN);
        int used = menu.value(GuiValue.PAGES_USED);
        if (!pageVisible(menu.page(), open, used)) {
            menu.setPage(1);
        }
        boolean any = false;
        for (int page = 2; page <= pageButtons.size(); page++) {
            any |= pageVisible(page, open, used);
        }
        for (int i = 0; i < pageButtons.size(); i++) {
            int page = i + 1;
            PikoButton button = pageButtons.get(i);
            button.visible = any && pageVisible(page, open, used);
            button.accent(page > open ? PikoGui.RED : page == menu.page() ? PikoGui.ACCENT : PikoGui.TEXT);
            if (open != pageTooltipsFor) {
                button.setTooltip(page > open ? Tooltip.create(Component.translatable("gui.piko.provider.page.closed")) : null);
            }
        }
        pageTooltipsFor = open;
    }

    private static boolean pageVisible(int page, int open, int used) {
        return page <= Math.max(1, open) || (used & 1 << (page - 1)) != 0;
    }

    /** La page montree est fermee : il y manque une amelioration de capacite. */
    private boolean closedPageShown() {
        return panel() == GuiPanel.PROVIDER && menu.page() > menu.value(GuiValue.PAGES_OPEN);
    }

    private Component blockingLabel() {
        return Component.translatable(menu.value(GuiValue.BLOCKING) != 0 ? "gui.piko.holder.blocking.on" : "gui.piko.holder.blocking.off");
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (blockingButton != null) {
            blockingButton.setMessage(blockingLabel());
        }
        if (pushButton != null) {
            pushButton.setMessage(pushLabel());
        }
        if (!pageButtons.isEmpty()) {
            updatePageButtons();
        }
        if (accessButton != null) {
            accessButton.setMessage(accessLabel());
        }
        if (modeButton != null) {
            modeButton.setMessage(modeLabel());
        }
        if (sortBox != null) {
            sortBox.setChecked(menu.value(GuiValue.SORTING) != 0);
        }
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (reactorPanel != null) {
            reactorPanel.renderTooltip(g, font, mouseX, mouseY, leftPos, topPos, imageWidth);
        }
        List<FormattedCharSequence> ignored = ignoredText();
        if (!ignored.isEmpty() && isHovering(holderX(), ignoredY(), HOLDER_RIGHT - holderX(), ignored.size() * 9, mouseX, mouseY)) {
            g.renderComponentTooltip(font, ignoredTooltip(), mouseX, mouseY);
        }

        for (FaceButton face : faceButtons) {
            if (face.isHovered()) {
                g.renderComponentTooltip(font, List.of(Component.translatable("gui.piko.face.tooltip", face.getMessage(),
                                Component.translatable(face.mode().translationKey())).withColor(face.mode().color() & 0xFFFFFF),
                        Component.translatable("gui.piko.face.hint").withColor(PikoGui.TEXT_DIM & 0xFFFFFF)), mouseX, mouseY);
            }
        }
        if (menu.layout().energyBar() && isHovering(BAR_X, BAR_Y, BAR_W, BAR_H, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.piko.energy",
                    EnergyHelper.format(menu.value(GuiValue.ENERGY)), EnergyHelper.format(menu.value(GuiValue.MAX_ENERGY))), mouseX, mouseY);
        }
        if (panel() == GuiPanel.ASSEMBLER && isHovering(ASSEMBLER_BAR_X, ASSEMBLER_BAR_Y, ASSEMBLER_BAR_W, ASSEMBLER_BAR_H, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.piko.assembler.progress", assemblerPercent()), mouseX, mouseY);
        }
        if (menu.layout().fluidGauge() && isHovering(FLUID_X, FLUID_Y, FLUID_W, FLUID_H, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.piko.fluid", fluidName(menu.value(GuiValue.FLUID_KIND)),
                    menu.value(GuiValue.FLUID), menu.value(GuiValue.MAX_FLUID)), mouseX, mouseY);
        }
        if (menu.layout().thirdGauge() && isHovering(THIRD_X, FLUID_Y, FLUID_W, FLUID_H, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.piko.fluid", fluidName(menu.value(GuiValue.FLUID3_KIND)),
                    menu.value(GuiValue.FLUID3), menu.value(GuiValue.MAX_FLUID3)), mouseX, mouseY);
        }
        if (menu.layout().outputGauge() && isHovering(OUTPUT_X, FLUID_Y, FLUID_W, FLUID_H, mouseX, mouseY)) {
            g.renderTooltip(font, Component.translatable("gui.piko.fluid", fluidName(menu.value(GuiValue.FLUID2_KIND)),
                    menu.value(GuiValue.FLUID2), menu.value(GuiValue.MAX_FLUID2)), mouseX, mouseY);
        }
        if (menu.getCarried().isEmpty() && hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < menu.layout().slots().size()) {
            SlotSpec spec = menu.layout().slots().get(hoveredSlot.index);
            if (spec.role() != SlotSpec.Role.UPGRADE && (panel() == GuiPanel.EXPORTER || panel() == GuiPanel.IMPORTER)) {
                String key = panel() == GuiPanel.EXPORTER ? "gui.piko.exporter.filter_slot" : "gui.piko.importer.filter_slot";
                g.renderComponentTooltip(font, wrapped(Component.translatable(key), CARD_TOOLTIP_W, PikoGui.TEXT), mouseX, mouseY);
            } else if (spec.role() == SlotSpec.Role.UPGRADE && transferSpeedSlot(spec)) {
                g.renderComponentTooltip(font, wrapped(Component.translatable("gui.piko.transfer.speed_slot"), CARD_TOOLTIP_W, PikoGui.TEXT), mouseX, mouseY);
            } else if (spec.role() == SlotSpec.Role.UPGRADE && panel() == GuiPanel.EXPORTER) {
                g.renderComponentTooltip(font, wrapped(Component.translatable("gui.piko.exporter.card_slot"), CARD_TOOLTIP_W, PikoGui.TEXT), mouseX, mouseY);
            } else if (spec.role() == SlotSpec.Role.UPGRADE && panel() == GuiPanel.PROVIDER) {
                g.renderComponentTooltip(font, wrapped(Component.translatable("gui.piko.provider.capacity_slot"), PROVIDER_TOOLTIP_W, PikoGui.TEXT),
                        mouseX, mouseY);
            } else if (spec.role() == SlotSpec.Role.UPGRADE) {
                g.renderTooltip(font, Component.translatable(cardSlotKey(spec)), mouseX, mouseY);
            }
        }
        if (panel() == GuiPanel.EXPORTER && menu.value(GuiValue.CRAFT_STATE) != 0 && isHovering(8, CARD_STATE_Y - 1, imageWidth - 16, 10, mouseX, mouseY)) {
            g.renderComponentTooltip(font, wrapped(Component.translatable("gui.piko.exporter.card.tooltip"), CARD_TOOLTIP_W, PikoGui.TEXT_DIM), mouseX, mouseY);
        }
    }

    @Override
    protected void renderMachineBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        PikoGui.panel(g, x, y, imageWidth, imageHeight);
        if (reactorPanel != null) {
            reactorPanel.render(g, leftPos, topPos, imageWidth, mouseX, mouseY, partialTick);
        }
        MachineLayout layout = menu.layout();

        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (!slot.isActive()) {
                continue;
            }
            int color = PikoGui.BORDER;
            if (i < layout.slots().size()) {
                color = switch (layout.slots().get(i).role()) {
                    case OUTPUT -> PikoGui.ACCENT;
                    case UPGRADE -> PikoGui.VIOLET;
                    default -> PikoGui.BORDER;
                };
                // un motif d'etabli que le fournisseur ignore
                if (ignoredHere(slot.getItem())) {
                    color = PikoGui.VIOLET;
                }
                // une page fermee du fournisseur : ses motifs ne servent plus
                if (layout.slots().get(i).page() != 0 && closedPageShown()) {
                    color = PikoGui.RED;
                }
            }
            PikoGui.slot(g, x + slot.x - 1, y + slot.y - 1, color);
        }

        if (layout.energyBar()) {
            PikoGui.verticalBar(g, x + BAR_X, y + BAR_Y, BAR_W, BAR_H,
                    menu.value(GuiValue.ENERGY), menu.value(GuiValue.MAX_ENERGY), 0xFFFFB347, 0xFFFF5A3C);
        }
        int storageCapacity = menu.value(GuiValue.STORAGE_CAPACITY);
        if (storageCapacity > 0) {
            int used = menu.value(GuiValue.STORAGE_USED);
            g.fill(x + 26, y + 64, x + 168, y + 70, PikoGui.BORDER);
            g.fill(x + 27, y + 65, x + 167, y + 69, PikoGui.SLOT);
            g.fillGradient(x + 27, y + 65, x + 27 + (int) (140L * used / storageCapacity), y + 69, PikoGui.VIOLET, PikoGui.ACCENT);
        }

        switch (layout.progress()) {
            case ARROW -> PikoGui.arrow(g, x + layout.progressX(), y + layout.progressY(),
                    menu.value(GuiValue.PROGRESS), menu.value(GuiValue.MAX_PROGRESS));
            case FLAME -> PikoGui.flame(g, x + layout.progressX(), y + layout.progressY(),
                    menu.value(GuiValue.BURN), menu.value(GuiValue.MAX_BURN));
            case COLUMNS -> renderColumnArrows(g, layout);
            case NONE -> {}
        }
        if (panel() == GuiPanel.ASSEMBLER) {
            // la progression monte dans un tube de verre, du violet au cyan
            PikoGui.verticalBar(g, x + ASSEMBLER_BAR_X, y + ASSEMBLER_BAR_Y, ASSEMBLER_BAR_W, ASSEMBLER_BAR_H,
                    menu.value(GuiValue.PROGRESS), menu.value(GuiValue.MAX_PROGRESS), PikoGui.ACCENT, PikoGui.VIOLET);
        }

        if (layout.fluidGauge()) {
            gauge(g, x + FLUID_X, y + FLUID_Y, menu.value(GuiValue.FLUID_KIND), menu.value(GuiValue.FLUID), menu.value(GuiValue.MAX_FLUID));
        }
        if (layout.outputGauge()) {
            gauge(g, x + OUTPUT_X, y + FLUID_Y, menu.value(GuiValue.FLUID2_KIND), menu.value(GuiValue.FLUID2), menu.value(GuiValue.MAX_FLUID2));
        }
        if (layout.thirdGauge()) {
            gauge(g, x + THIRD_X, y + FLUID_Y, menu.value(GuiValue.FLUID3_KIND), menu.value(GuiValue.FLUID3), menu.value(GuiValue.MAX_FLUID3));
        }
    }

    /**
     * L'etat de la carte de fabrication de l'exportateur, centre sous le filtre : cyan quand une pile se fabrique, rouge quand un lancement est
     * refuse, gris sinon. Rien sans carte. Un texte trop long est coupe avec « … ».
     */
    private void renderCraftingCard(GuiGraphics g) {
        if (menu.value(GuiValue.FILTER_BLOCKED) != 0) {
            // un filtre Piko en liste noire : l'exportateur n'exporte rien, il le dit a la place de l'etat de la carte
            centeredLine(g, Component.translatable("gui.piko.exporter.blacklist"), PikoGui.RED);
            return;
        }
        int state = menu.value(GuiValue.CRAFT_STATE);
        if (state == 0) {
            return;
        }
        fr.piko.storage.StockKeeperBlockEntity.LineState line = fr.piko.storage.StockKeeperBlockEntity.LineState.byId(state);
        // un liquide (seau ou bonbonne dans le filtre, ou liquide d'un filtre Piko) se compte en mB
        boolean fluid = menu.value(GuiValue.CRAFT_FLUID) != 0;
        String amount = PikoGui.grouped(menu.value(GuiValue.CRAFT_AMOUNT)) + (fluid ? "\u00a0mB" : "");
        Component text = switch (line) {
            case RUNNING -> Component.translatable("gui.piko.exporter.card.running", amount);
            case MISSING -> Component.translatable("gui.piko.exporter.card.missing");
            case NO_CPU -> Component.translatable("gui.piko.exporter.card.no_cpu");
            case NO_PATTERN -> Component.translatable("gui.piko.exporter.card.no_pattern");
            case OFFLINE -> Component.translatable("gui.piko.exporter.card.offline");
            case TOO_COMPLEX -> Component.translatable("gui.piko.exporter.card.too_complex");
            case EMPTY, SATISFIED -> Component.translatable("gui.piko.exporter.card.ready");
        };
        int color = switch (line) {
            case RUNNING -> PikoGui.ACCENT;
            case EMPTY, SATISFIED -> PikoGui.TEXT_DIM;
            default -> PikoGui.RED;
        };
        centeredLine(g, text, color);
    }

    /** Une ligne centree sous la case du filtre (exportateur, importeur) ; un texte trop long est coupe avec « … ». */
    private void centeredLine(GuiGraphics g, Component text, int color) {
        int width = imageWidth - 16;
        FormattedText shown = font.width(text) <= width ? text
                : FormattedText.composite(font.substrByWidth(text, width - font.width("…")), FormattedText.of("…"));
        FormattedCharSequence line1 = net.minecraft.locale.Language.getInstance().getVisualOrder(shown);
        g.drawString(font, line1, (imageWidth - font.width(line1)) / 2, CARD_STATE_Y, color, false);
    }

    /**
     * Le nom d'une case de carte vide, selon son role : chaque carte a sa hauteur dans la colonne de droite ({@code UpgradeSlots#spec}) :
     * vitesse, efficacite, ejection ou capacite.
     */
    /** La case des cartes de vitesse de l'importateur ou de l'exportateur (suggestion n° 13). */
    private boolean transferSpeedSlot(SlotSpec spec) {
        return panel() == GuiPanel.IMPORTER && spec.index() == fr.piko.storage.ImporterBlockEntity.SPEED_SLOT
                || panel() == GuiPanel.EXPORTER && spec.index() == fr.piko.storage.ExporterBlockEntity.SPEED_SLOT;
    }

    private static String cardSlotKey(SlotSpec spec) {
        int y = spec.y();
        if (y == MachineLayout.SPEED_UPGRADE_Y) {
            return "gui.piko.speed_slot";
        }
        if (y == MachineLayout.EJECT_UPGRADE_Y) {
            return "gui.piko.eject_slot";
        }
        if (y == MachineLayout.CAPACITY_UPGRADE_Y) {
            return "gui.piko.capacity_slot";
        }
        return "gui.piko.efficiency_slot";
    }

    /** L'importeur : sans filtre ou avec un filtre vide, il aspire tout ; avec un filtre Piko regle, son mode et le nombre de cases reglees. */
    private void renderImporterFilter(GuiGraphics g) {
        fr.piko.filter.PikoFilter filter = fr.piko.filter.PikoFilterItem.filterOf(menu.slots.get(fr.piko.storage.ImporterBlockEntity.FILTER_SLOT).getItem());
        if (filter == null) {
            centeredLine(g, Component.translatable("gui.piko.importer.no_filter"), PikoGui.TEXT_DIM);
            return;
        }
        if (filter.isEmpty()) {
            centeredLine(g, Component.translatable("gui.piko.importer.empty_filter"), PikoGui.TEXT_DIM);
            return;
        }
        centeredLine(g, Component.translatable("gui.piko.importer.filtered",
                Component.translatable(filter.blacklist() ? "gui.piko.filter.blacklist" : "gui.piko.filter.whitelist"), filter.count()), PikoGui.ACCENT);
    }

    /**
     * Les fleches des colonnes d'une machine a paliers, sous chaque entree. Le premier traitement donne sa progression comme au palier de base ;
     * les autres en pour mille (une valeur d'ecran tient sur 32 bits, pas leurs deux compteurs).
     */
    /** Une fleche par colonne, sous sa derniere entree (la fonderie et le transmutateur en ont deux l'une sous l'autre). */
    private void renderColumnArrows(GuiGraphics g, MachineLayout layout) {
        int process = 0;
        List<SlotSpec> slots = layout.slots();
        for (int i = 0; i < slots.size(); i++) {
            SlotSpec spec = slots.get(i);
            if (spec.role() != SlotSpec.Role.INPUT || i + 1 < slots.size() && slots.get(i + 1).role() == SlotSpec.Role.INPUT
                    && slots.get(i + 1).x() == spec.x()) {
                continue;
            }
            int progress = process == 0 ? menu.value(GuiValue.PROGRESS) : menu.value(GuiValue.process(process));
            int max = process == 0 ? menu.value(GuiValue.MAX_PROGRESS) : 1000;
            PikoGui.arrowDown(g, leftPos + spec.x(), topPos + spec.y() + MachineLayout.SLOT_SIZE + 2, progress, max);
            process++;
        }
    }

    /**
     * Jauge de liquide a la couleur du liquide : celle de la carte piko:fluid_traits (liquides de Piko et d'addons), le bleu de l'eau,
     * le degrade orange de la lave et du vide, ou la teinte du client pour un autre liquide.
     */
    private static void gauge(GuiGraphics g, int x, int y, int kind, int amount, int max) {
        net.minecraft.world.level.material.Fluid fluid = GuiValue.fluidOf(kind);
        fr.piko.api.fluid.FluidTraits traits = fr.piko.registry.PikoFluids.traits(fluid);
        boolean lava = fluid == net.minecraft.world.level.material.Fluids.EMPTY || fluid.isSame(net.minecraft.world.level.material.Fluids.LAVA);
        int top = traits != null ? traits.color()
                : fluid.isSame(net.minecraft.world.level.material.Fluids.WATER) ? 0xFF4F8CFF
                : lava ? 0xFFFFB347
                : net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions.of(fluid).getTintColor() | 0xFF000000;
        int bottom = lava && traits == null ? 0xFFD9381E : (top & 0xFEFEFE) >> 1 | 0xFF000000;
        PikoGui.verticalBar(g, x, y, FLUID_W, FLUID_H, amount, max, top, bottom);
    }

    private static Component fluidName(int kind) {
        net.minecraft.world.level.material.Fluid fluid = GuiValue.fluidOf(kind);
        return fluid == net.minecraft.world.level.material.Fluids.EMPTY ? Component.translatable("block.minecraft.lava")
                : fluid.getFluidType().getDescription();
    }

    /** Ou le titre s'arrete : avant la case d'ejection, en haut a droite (« Four electrique (ultime) » l'atteindrait), sinon avant le bord. */
    private int titleRight() {
        boolean ejectSlot = menu.layout().slots().stream()
                .anyMatch(spec -> spec.role() == SlotSpec.Role.UPGRADE && spec.y() == MachineLayout.EJECT_UPGRADE_Y);
        return ejectSlot ? MachineLayout.UPGRADE_X - 3 : imageWidth - 6;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        PikoGui.title(g, font, title, titleLabelX, titleLabelY, titleRight() - titleLabelX);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);

        int storageCapacity = menu.value(GuiValue.STORAGE_CAPACITY);
        if (storageCapacity > 0) {
            // les milliers sont groupes comme partout : l'etiquette s'allonge, et perd son prefixe « Stockage : » avant de depasser le cadre
            // (jamais d'echelle non entiere)
            Component storage = Component.translatable("gui.piko.storage", PikoGui.grouped(menu.value(GuiValue.STORAGE_USED)), PikoGui.grouped(storageCapacity));
            if (font.width(storage) > imageWidth - 26 - 8) {
                storage = Component.translatable("gui.piko.storage.short", PikoGui.grouped(menu.value(GuiValue.STORAGE_USED)), PikoGui.grouped(storageCapacity));
            }
            g.drawString(font, storage, 26, 54, PikoGui.TEXT, false);
        }

        int multiblock = menu.value(GuiValue.MULTIBLOCK);
        if (multiblock != 0) {
            boolean formed = multiblock == fr.piko.reactor.ReactorControllerBlockEntity.FORMED;
            Component status = Component.translatable(formed ? "gui.piko.reactor.formed" : "gui.piko.reactor.incomplete");
            g.drawString(font, status, 100, 48, formed ? PikoGui.ACCENT : PikoGui.RED, false);
            renderReactor(g);
        }

        int status = menu.value(GuiValue.STATUS);
        if (status != 0) {
            Component text = Component.translatable("gui.piko.status." + status, fr.piko.energy.EnergyHelper.format(menu.value(GuiValue.DETAIL)),
                    menu.value(GuiValue.LINK_X), menu.value(GuiValue.LINK_Y), menu.value(GuiValue.LINK_Z), menu.value(GuiValue.DETAIL));
            int line = 0;
            for (var part : font.split(text, imageWidth - 34)) {
                if (line == GuiValue.STATUS_LINES) {
                    break;
                }
                g.drawString(font, part, 26, 22 + line++ * 11, line == 1 ? PikoGui.ACCENT : PikoGui.TEXT, false);
            }
        }

        int networkWarnings = menu.value(GuiValue.NETWORK_WARNINGS);
        if (networkWarnings != 0) {
            renderNetworkWarnings(g, networkWarnings);
        }

        switch (panel()) {
            case HOLDER, PROVIDER, DRIVE -> renderHolderSettings(g);
            case CORE -> renderCore(g);
            case EXPORTER -> renderCraftingCard(g);
            case IMPORTER -> renderImporterFilter(g);
            case NONE, ASSEMBLER -> {}
        }

        int generation = menu.value(GuiValue.GENERATION);
        if (generation > 0) {
            Component text = Component.translatable("gui.piko.generation", generation);
            g.drawString(font, text, imageWidth - 10 - font.width(text), 19, PikoGui.ACCENT, false);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (reactorPanel != null) {
            reactorPanel.tick();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (reactorPanel != null && reactorPanel.mouseClicked(mouseX, mouseY, button, leftPos, topPos, imageWidth)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Un clic sur le panneau des extensions n'est pas un clic hors de l'ecran : l'objet tenu ne tombe pas. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return (reactorPanel == null || !reactorPanel.contains(mouseX, mouseY, left, top, imageWidth))
                && super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }

    /** La place du panneau des extensions du reacteur, que JEI laisse libre ; vide pour les autres machines ou panneau ferme. */
    public List<net.minecraft.client.renderer.Rect2i> reactorPanelArea() {
        return reactorPanel == null ? List.of() : reactorPanel.area(leftPos, topPos, imageWidth);
    }

    /** Colonne gauche du reacteur (x 26 a 78, cinq lignes) : taille, production et energie par cellule ; ou le defaut et sa position. */
    private void renderReactor(GuiGraphics g) {
        int size = menu.value(GuiValue.REACTOR_SIZE);
        int problem = menu.value(GuiValue.REACTOR_PROBLEM);
        int width = 78 - 26;
        List<FormattedCharSequence> lines = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        if (size > 0) {
            long cell = menu.value(GuiValue.CELL_KFE) * 1000L;
            int ticks = Math.max(1, menu.value(GuiValue.MAX_BURN));
            addLines(lines, colors, Component.translatable("gui.piko.reactor.size", size, size, size), width, PikoGui.ACCENT);
            addLines(lines, colors, Component.translatable("gui.piko.reactor.production"), width, PikoGui.TEXT_DIM);
            addLines(lines, colors, Component.literal(reactorEnergy(cell / ticks) + "/t"), width, PikoGui.TEXT);
            addLines(lines, colors, Component.translatable("gui.piko.reactor.cell"), width, PikoGui.TEXT_DIM);
            addLines(lines, colors, Component.literal(reactorEnergy(cell)), width, PikoGui.TEXT);
        } else if (problem > 0) {
            addLines(lines, colors, Component.translatable("gui.piko.reactor.problem." + problem), width, PikoGui.RED);
            if (problem == fr.piko.reactor.ReactorScan.Result.MISSING_BLOCK.ordinal()
                    || problem == fr.piko.reactor.ReactorScan.Result.CHAMBER_NOT_EMPTY.ordinal()
                    || problem == fr.piko.reactor.ReactorScan.Result.NO_CHAMBER.ordinal()
                    || problem == fr.piko.reactor.ReactorScan.Result.OTHER_CONTROLLER.ordinal()) {
                addLines(lines, colors, Component.translatable("gui.piko.reactor.at", menu.value(GuiValue.PROBLEM_X), menu.value(GuiValue.PROBLEM_Y),
                        menu.value(GuiValue.PROBLEM_Z)), width, PikoGui.TEXT);
            }
        }
        for (int line = 0; line < Math.min(lines.size(), 5); line++) {
            g.drawString(font, lines.get(line), 26, 19 + line * 10, colors.get(line), false);
        }
    }

    private void addLines(List<FormattedCharSequence> lines, List<Integer> colors, Component text, int width, int color) {
        for (FormattedCharSequence part : font.split(text, width)) {
            lines.add(part);
            colors.add(color);
        }
    }

    /** Energie du reacteur : en GFE a partir du milliard (une cellule d'un 9x9x9), sinon comme partout. */
    private static String reactorEnergy(long fe) {
        return fe >= 1_000_000_000L ? String.format("%.2f GFE", fe / 1_000_000_000.0) : EnergyHelper.format(fe);
    }

    /**
     * Les remarques rouges sur le reseau de l'ordinateur central, au-dessus de la barre de stockage. Plusieurs ordinateurs centraux : deux
     * reseaux joints (par un cable ou un assembleur), en ligne si l'un d'eux est alimente, et leurs lecteurs mis en commun. Puis un reseau plus
     * grand que {@link StorageNetworkManager#MAX_MEMBERS} blocs : le parcours l'a coupe, et les blocs au-dela n'en font plus partie. Trois lignes
     * au plus, espacees de 11 ; s'il en faut plus (les deux remarques), quatre lignes resserrees (de y 18 a 53, avant le texte de stockage).
     */
    private void renderNetworkWarnings(GuiGraphics g, int warnings) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        if ((warnings & StorageControllerBlockEntity.WARNING_CONTROLLERS) != 0) {
            lines.addAll(font.split(Component.translatable("gui.piko.storage.several_controllers"), imageWidth - 34));
        }
        if ((warnings & StorageControllerBlockEntity.WARNING_TRUNCATED) != 0) {
            Component text = Component.translatable("gui.piko.storage.too_big", PikoGui.grouped(StorageNetworkManager.MAX_MEMBERS));
            lines.addAll(font.split(text, imageWidth - 34));
        }
        boolean tight = lines.size() > NETWORK_WARNING_LINES;
        int top = tight ? 18 : 22;
        int step = tight ? 9 : 11;
        int shown = Math.min(lines.size(), tight ? NETWORK_WARNING_LINES + 1 : NETWORK_WARNING_LINES);
        for (int line = 0; line < shown; line++) {
            g.drawString(font, lines.get(line), 26, top + line * step, PikoGui.RED, false);
        }
    }

    /** La ligne de priorite entre ses deux boutons ; pour le fournisseur, le compte des motifs d'etabli qu'il ignore, sous ses boutons. */
    private void renderHolderSettings(GuiGraphics g) {
        int x = holderX();
        int y = holderY();
        Component priority = Component.translatable("gui.piko.holder.priority", menu.value(GuiValue.PRIORITY));
        g.drawString(font, priority, (x + HOLDER_RIGHT) / 2 - font.width(priority) / 2, y + (HOLDER_ROW_H - 8) / 2 + 1, PikoGui.TEXT, false);
        int line = 0;
        for (FormattedCharSequence part : ignoredText()) {
            g.drawString(font, part, x, ignoredY() + line++ * 9, PikoGui.VIOLET, false);
        }
    }

    /**
     * Le coeur, a droite de sa jauge d'energie : son etat (grappe formee et sa taille ; sinon ce qui l'empeche de travailler, en rouge : plusieurs
     * coeurs, grappe trop grande, batterie vide), la memoire qu'il offre aux taches, ses coprocesseurs avec les operations qu'il lance a chaque
     * passage (aucune tant qu'il ne peut pas travailler). Un texte trop long pour la place se reduit ({@link NovaWidgets#scaledText}) au lieu
     * de deborder.
     */
    private void renderCore(GuiGraphics g) {
        // un peu en retrait du cadre du panneau, que le texte le plus long frolerait sinon
        int width = imageWidth - CORE_X - 12;
        CpuSelection.Health health = CpuSelection.Health.byId(menu.value(GuiValue.CLUSTER_HEALTH));
        if (health == CpuSelection.Health.OK) {
            int blocks = menu.value(GuiValue.CLUSTER_SIZE);
            NovaWidgets.scaledText(g, font, Component.translatable(blocks == 1 ? "gui.piko.core.cluster.one" : "gui.piko.core.cluster.many",
                    PikoGui.grouped(blocks)), CORE_X, CORE_CLUSTER_Y, width, PikoGui.ACCENT, 1f);
        } else {
            // les raisons s'ecrivent en minuscules (elles suivent « Hors service : » ou « En attente : ») ; seule, celle-ci commence la ligne
            String reason = health.reason().getString();
            String sentence = reason.isEmpty() ? reason : Character.toUpperCase(reason.charAt(0)) + reason.substring(1);
            NovaWidgets.scaledText(g, font, Component.literal(sentence), CORE_X, CORE_CLUSTER_Y, width, PikoGui.RED, 1f);
        }
        NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.core.memory", PikoGui.grouped(menu.value(GuiValue.CAPACITY))),
                CORE_X, CORE_MEMORY_Y, width, PikoGui.TEXT, 1f);
        int coprocessors = menu.value(GuiValue.COPROCESSORS);
        int operations = health == CpuSelection.Health.OK ? CoreRules.parallelism(coprocessors) : 0;
        NovaWidgets.scaledText(g, font, Component.translatable(operations == 1 ? "gui.piko.core.coprocessors.one" : "gui.piko.core.coprocessors.many",
                PikoGui.grouped(coprocessors), PikoGui.grouped(operations)), CORE_X, CORE_COPROCESSORS_Y, width, PikoGui.TEXT, 1f);
    }
}

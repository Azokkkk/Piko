package fr.piko.client.screen;

import fr.piko.network.PatternEncoderSlotPayload;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.PatternEncoderBlockEntity;
import fr.piko.storage.PatternEncoderBlockEntity.Mode;
import fr.piko.storage.PatternEncoderMenu;
import fr.piko.storage.PatternEncoderMenu.SlotAction;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Ecran de l'encodeur : deux onglets. L'etabli montre la grille 3x3, l'apercu du resultat (recette trouvee cote client) et les cases
 * Substituer et Liquides. Le traitement montre 9 entrees et 3 sorties, objets ou liquides, que le joueur regle par des clics et la molette : ce ne
 * sont pas des cases du menu, le client envoie ses gestes au serveur et recoit les cases dans {@code PatternEncoderSyncPayload}.
 * Le motif vierge, le motif grave et les trois boutons (Encoder, Tourner les sorties, Vider) sont communs aux deux onglets.
 * <p>
 * Encodeur colle a un reseau : un ingredient que ce reseau sait deja fabriquer porte le coin violet des fabricables du terminal,
 * son infobulle le dit, et une ligne au-dessus de l'inventaire compte les ingredients deja automatises de l'onglet. Le resultat (ou la sortie
 * principale) porte la meme marque si le reseau a deja un motif pour lui. Sans reseau, la ligne dit « Hors reseau » et rien n'est marque.
 */
public class PatternEncoderScreen extends AbstractContainerScreen<PatternEncoderMenu> {
    private static final int WIDTH = 176, HEIGHT = 202;
    private static final int TABS_Y = 19, TAB_H = 12, ROW_Y = 91, ROW_H = 13;
    /** Les 16 pixels d'un objet. */
    private static final int ICON = 16;
    /** Taille normale du texte d'une quantite dans une case, reduite si la ligne la plus large depasse les 16 pixels. */
    private static final float AMOUNT_SCALE = 0.55f;
    private static final int TOOLTIP_WIDTH = 190;
    private PikoButton craftingTab, processingTab, encode, cycle, clear;
    private PikoCheckBox substitutes, fluids;
    private CraftingPattern preview;

    public PatternEncoderScreen(PatternEncoderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        inventoryLabelY = PatternEncoderMenu.INVENTORY_Y - 12;
    }

    @Override
    protected void init() {
        super.init();
        craftingTab = addRenderableWidget(new PikoButton(leftPos + 8, topPos + TABS_Y, 52, TAB_H, Component.translatable("gui.piko.encoder.tab.crafting"),
                b -> press(PatternEncoderMenu.MODE_CRAFTING)));
        processingTab = addRenderableWidget(new PikoButton(leftPos + 62, topPos + TABS_Y, 64, TAB_H, Component.translatable("gui.piko.encoder.tab.processing"),
                b -> press(PatternEncoderMenu.MODE_PROCESSING)));
        encode = addRenderableWidget(new PikoButton(leftPos + 8, topPos + ROW_Y, 48, ROW_H, Component.translatable("gui.piko.encoder.encode"),
                b -> press(PatternEncoderMenu.ENCODE)));
        // le milieu de la rangee change avec l'onglet : la case Substituer (etabli) ou le bouton qui tourne les sorties (traitement)
        substitutes = addRenderableWidget(new PikoCheckBox(leftPos + 62, topPos + ROW_Y, 72, ROW_H, Component.translatable("gui.piko.encoder.substitutes"),
                () -> press(PatternEncoderMenu.TOGGLE_SUBSTITUTE)));
        substitutes.setTooltip(Tooltip.create(Component.translatable("gui.piko.encoder.substitutes.tooltip")));
        // la rangee est pleine : la case Liquides se met sous l'apercu du resultat, entre la fleche et le motif grave
        fluids = addRenderableWidget(new PikoCheckBox(leftPos + 86, topPos + 74, 56, ROW_H, Component.translatable("gui.piko.encoder.fluids"),
                () -> press(PatternEncoderMenu.TOGGLE_FLUIDS)));
        fluids.setTooltip(Tooltip.create(Component.translatable("gui.piko.encoder.fluids.tooltip")));
        cycle = addRenderableWidget(new PikoButton(leftPos + 60, topPos + ROW_Y, 76, ROW_H, Component.translatable("gui.piko.encoder.cycle"),
                b -> press(PatternEncoderMenu.CYCLE_OUTPUTS)));
        cycle.setTooltip(Tooltip.create(Component.translatable("gui.piko.encoder.cycle.tooltip")));
        clear = addRenderableWidget(new PikoButton(leftPos + 138, topPos + ROW_Y, 30, ROW_H, Component.translatable("gui.piko.encoder.clear"),
                b -> press(PatternEncoderMenu.CLEAR)));
        clear.setTooltip(Tooltip.create(Component.translatable("gui.piko.encoder.clear.tooltip")));
    }

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    private boolean processing() {
        return menu.mode() == Mode.PROCESSING;
    }

    /** Les boutons et la case suivent l'onglet et ce que le serveur dit : un bouton grise n'a rien a faire. */
    private void updateWidgets() {
        boolean processing = processing();
        // un motif grave dans la sortie est remplace sans vierge ; une sortie vide en prend un
        boolean room = menu.slots.get(10).hasItem() ? PatternEncoderBlockEntity.isEngraved(menu.slots.get(10).getItem()) : menu.slots.get(9).hasItem();
        int inputs = filled(0, PatternEncoderBlockEntity.PROCESSING_INPUTS);
        int outputs = filled(PatternEncoderBlockEntity.PROCESSING_INPUTS, PatternEncoderMenu.PROCESSING_SLOTS);
        encode.active = (processing ? complete() : preview != null) && room;
        craftingTab.accent(processing ? PikoGui.ACCENT : PikoGui.VIOLET);
        processingTab.accent(processing ? PikoGui.VIOLET : PikoGui.ACCENT);
        substitutes.visible = !processing;
        substitutes.setChecked(menu.substitutes());
        fluids.visible = !processing;
        fluids.setChecked(menu.fluids());
        cycle.visible = processing;
        cycle.active = outputs > 1;
        clear.active = processing ? inputs + outputs > 0 : menu.gridItems().stream().anyMatch(stack -> !stack.isEmpty());
    }

    // de quoi graver un motif de traitement : au moins une entree et une sortie
    private boolean complete() {
        return filled(0, PatternEncoderBlockEntity.PROCESSING_INPUTS) > 0
                && filled(PatternEncoderBlockEntity.PROCESSING_INPUTS, PatternEncoderMenu.PROCESSING_SLOTS) > 0;
    }

    // le nombre de cases de traitement remplies dans [from, to)
    private int filled(int from, int to) {
        int count = 0;
        for (int cell = from; cell < to; cell++) {
            if (menu.processingCell(cell).isPresent()) {
                count++;
            }
        }
        return count;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        preview = processing() ? null : PatternEncoderBlockEntity.preview(minecraft.level, menu.gridItems());
        updateWidgets();
        super.render(g, mouseX, mouseY, partialTick);
        if (preview != null) {
            int x = leftPos + PatternEncoderMenu.RESULT_X;
            int y = topPos + PatternEncoderMenu.GRID_Y + 18;
            g.renderItem(preview.result(), x, y);
            g.renderItemDecorations(font, preview.result(), x, y);
            if (menu.craftable(preview.result())) {
                PikoGui.craftableCorner(g, x, y);
            }
            if (isHovering(PatternEncoderMenu.RESULT_X, PatternEncoderMenu.GRID_Y + 18, ICON, ICON, mouseX, mouseY)) {
                List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, preview.result()));
                if (menu.craftable(preview.result())) {
                    lines.add(Component.translatable("gui.piko.encoder.already_pattern").withColor(PikoGui.VIOLET));
                }
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
            }
        }
        renderCraftableCorners(g);
        // l'onglet courant est souligne, en plus de son texte violet
        PikoButton tab = processing() ? processingTab : craftingTab;
        g.fill(tab.getX() + 3, tab.getY() + tab.getHeight() - 2, tab.getX() + tab.getWidth() - 3, tab.getY() + tab.getHeight() - 1, PikoGui.VIOLET);
        int cell = cellAt(mouseX, mouseY);
        if (cell >= 0) {
            int x = leftPos + PatternEncoderMenu.cellX(cell);
            int y = topPos + PatternEncoderMenu.cellY(cell);
            g.fillGradient(RenderType.guiOverlay(), x, y, x + ICON, y + ICON, 0x80FFFFFF, 0x80FFFFFF, 0);
            renderCellTooltip(g, cell, mouseX, mouseY);
        } else {
            renderTooltip(g, mouseX, mouseY);
        }
    }

    /**
     * Le coin violet des ingredients que le reseau voisin sait deja fabriquer : les cases de la grille de l'etabli, ou les entrees et la sortie
     * principale du traitement. Apres les objets des cases, pour passer par-dessus.
     */
    private void renderCraftableCorners(GuiGraphics g) {
        if (!menu.linked()) {
            return;
        }
        if (!processing()) {
            for (int i = 0; i < 9; i++) {
                var slot = menu.slots.get(i);
                if (menu.craftable(slot.getItem())) {
                    PikoGui.craftableCorner(g, leftPos + slot.x, topPos + slot.y);
                }
            }
            return;
        }
        for (int cell = 0; cell <= PatternEncoderBlockEntity.PROCESSING_INPUTS; cell++) {
            Optional<CraftingMemory.Contents.Entry> entry = menu.processingCell(cell);
            if (entry.isPresent() && menu.craftable(entry.get().key())) {
                PikoGui.craftableCorner(g, leftPos + PatternEncoderMenu.cellX(cell), topPos + PatternEncoderMenu.cellY(cell));
            }
        }
    }

    /** L'infobulle d'un objet de la grille de l'etabli dit, encodeur relie, si le reseau voisin le fabrique deja. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (menu.linked() && hoveredSlot != null && hoveredSlot.index < 9) {
            lines = new ArrayList<>(lines);
            lines.add(craftableLine(menu.craftable(stack)));
        }
        return lines;
    }

    // « Fabricable par le reseau » (violet) ou « Aucun motif dans le reseau » (gris)
    private static Component craftableLine(boolean craftable) {
        return craftable ? Component.translatable("gui.piko.encoder.craftable").withColor(PikoGui.VIOLET)
                : Component.translatable("gui.piko.encoder.not_craftable").withColor(PikoGui.TEXT_DIM);
    }

    /**
     * La ligne au-dessus de l'inventaire : hors reseau, « Hors reseau » ; relie, combien des ingredients distincts de l'onglet le reseau sait deja
     * fabriquer (« Automatises : 3 / 5 »), ou « Relie au reseau » si l'onglet est vide.
     */
    private Component networkLine() {
        if (!menu.linked()) {
            return Component.translatable("gui.piko.encoder.offline").withColor(PikoGui.TEXT_DIM);
        }
        Set<CraftKey> ingredients = new LinkedHashSet<>();
        if (processing()) {
            for (int cell = 0; cell < PatternEncoderBlockEntity.PROCESSING_INPUTS; cell++) {
                menu.processingCell(cell).ifPresent(entry -> ingredients.add(entry.key()));
            }
        } else {
            menu.gridItems().stream().filter(stack -> !stack.isEmpty()).forEach(stack -> ingredients.add(CraftKey.of(stack)));
        }
        if (ingredients.isEmpty()) {
            return Component.translatable("gui.piko.encoder.linked").withColor(PikoGui.TEXT_DIM);
        }
        long automated = ingredients.stream().filter(menu::craftable).count();
        return Component.translatable("gui.piko.encoder.automated", automated, ingredients.size()).withColor(PikoGui.VIOLET);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        PikoGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        boolean processing = processing();
        int middleRow = PatternEncoderMenu.GRID_Y + 18;
        for (int i = 0; i < 9; i++) {
            PikoGui.slot(g, leftPos + PatternEncoderMenu.GRID_X - 1 + (i % 3) * 18, topPos + PatternEncoderMenu.GRID_Y - 1 + (i / 3) * 18, PikoGui.BORDER);
        }
        if (processing) {
            PikoGui.arrow(g, leftPos + 84, topPos + middleRow, complete() ? 1 : 0, 1);
            // la sortie principale (la premiere) a le cadre violet du resultat d'une recette
            for (int i = 0; i < PatternEncoderBlockEntity.PROCESSING_OUTPUTS; i++) {
                PikoGui.slot(g, leftPos + PatternEncoderMenu.RESULT_X - 1, topPos + PatternEncoderMenu.GRID_Y - 1 + i * 18, i == 0 ? PikoGui.VIOLET : PikoGui.ACCENT);
            }
            for (int cell = 0; cell < PatternEncoderMenu.PROCESSING_SLOTS; cell++) {
                int x = leftPos + PatternEncoderMenu.cellX(cell);
                int y = topPos + PatternEncoderMenu.cellY(cell);
                Optional<CraftingMemory.Contents.Entry> entry = menu.processingCell(cell);
                if (entry.isPresent()) {
                    PikoGui.key(g, entry.get().key(), x, y);
                    renderAmount(g, entry.get(), x, y);
                }
            }
        } else {
            PikoGui.arrow(g, leftPos + 84, topPos + middleRow, preview != null ? 1 : 0, 1);
            PikoGui.slot(g, leftPos + PatternEncoderMenu.RESULT_X - 1, topPos + middleRow - 1, PikoGui.VIOLET);
        }
        PikoGui.slot(g, leftPos + PatternEncoderMenu.BLANK_X - 1, topPos + PatternEncoderMenu.BLANK_Y - 1, PikoGui.BORDER);
        PikoGui.slot(g, leftPos + PatternEncoderMenu.OUTPUT_X - 1, topPos + PatternEncoderMenu.OUTPUT_Y - 1, PikoGui.ACCENT);
        for (int i = 11; i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            PikoGui.slot(g, leftPos + slot.x - 1, topPos + slot.y - 1, PikoGui.BORDER);
        }
    }

    /**
     * La quantite en bas a droite de la case, comme celle d'un objet empile. Un objet seul n'en porte pas. Un liquide s'ecrit
     * « 64000 mB » : trop long pour une ligne, il passe sur deux (le nombre, puis l'unite). On ne coupe qu'aux espaces, jamais au
     * milieu d'un nombre (« 6400 » sur « 0 mB » se lirait 6400), et le texte est reduit pour que sa ligne la plus large tienne
     * dans les 16 pixels de la case : 5 chiffres mesurent 30 pixels, plus que les 29 que donnerait la taille normale.
     */
    private void renderAmount(GuiGraphics g, CraftingMemory.Contents.Entry entry, int x, int y) {
        if (!entry.key().inMillibuckets() && entry.amount() == 1) {
            return;
        }
        Component text = entry.key().amountText(entry.amount());
        int word = 0;
        for (String part : text.getString().split(" ")) {
            word = Math.max(word, font.width(part));
        }
        // la largeur permise est celle du plus long mot : le nombre tient toujours sur sa ligne, l'unite passe a la suivante
        List<FormattedCharSequence> lines = font.split(text, word + 1);
        int widest = 1;
        for (FormattedCharSequence line : lines) {
            widest = Math.max(widest, font.width(line));
        }
        // l'echelle nette la plus proche de AMOUNT_SCALE (PikoGui.snapScale, comme la grille du terminal : 2/3 a l'echelle d'interface 3),
        // reduite au cran inferieur (PikoGui.fitScale) seulement si le texte ne tient pas ; pas de plafond avant l'arrondi, qui ferait
        // tomber 0,55 a 1/3 a l'echelle 3 ; 1 a l'echelle d'interface 1
        double guiScale = PikoGui.guiScale();
        float scale = Math.min(PikoGui.snapScale(AMOUNT_SCALE, guiScale), PikoGui.fitScale(ICON / (float) widest, guiScale));
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.pose().scale(scale, scale, 1f);
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            // la derniere ligne reste en bas de la case, les autres s'empilent au-dessus
            float top = y + ICON + 0.4f - 9 * scale - (lines.size() - 1 - i) * 8 * scale;
            g.drawString(font, line, (int) ((x + ICON + 1) / scale) - font.width(line), (int) (top / scale), 0xFFFFFFFF, true);
        }
        g.pose().popPose();
    }

    /** L'infobulle d'une case de traitement : ce qu'elle contient, son role, et les gestes (clic gauche, clic droit, molette). */
    private void renderCellTooltip(GuiGraphics g, int cell, int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        menu.processingCell(cell).ifPresent(entry -> {
            lines.addAll(PikoGui.tooltip(entry.key()));
            Component exact = entry.key().amountText(entry.amount());
            lines.add((entry.key().inMillibuckets() ? Component.empty() : Component.literal("× ")).append(exact).withColor(PikoGui.ACCENT));
            // encodeur relie : une entree dit si le reseau la fabrique deja, la sortie principale si le reseau a deja un motif pour elle
            if (menu.linked() && cell < PatternEncoderBlockEntity.PROCESSING_INPUTS) {
                lines.add(craftableLine(menu.craftable(entry.key())));
            } else if (cell == PatternEncoderBlockEntity.PROCESSING_INPUTS && menu.craftable(entry.key())) {
                lines.add(Component.translatable("gui.piko.encoder.already_pattern").withColor(PikoGui.VIOLET));
            }
        });
        if (cell >= PatternEncoderBlockEntity.PROCESSING_INPUTS) {
            boolean primary = cell == PatternEncoderBlockEntity.PROCESSING_INPUTS;
            lines.add(Component.translatable(primary ? "gui.piko.encoder.output.primary" : "gui.piko.encoder.output.secondary")
                    .withColor(primary ? PikoGui.VIOLET : PikoGui.TEXT));
        }
        lines.add(Component.translatable("gui.piko.encoder.cell.set").withColor(PikoGui.TEXT_DIM));
        if (menu.processingCell(cell).isPresent()) {
            // le clic milieu ne fait rien sur une case vide : on ne l'annonce pas
            lines.add(Component.translatable("gui.piko.encoder.cell.middle").withColor(PikoGui.TEXT_DIM));
        }
        lines.add(Component.translatable("gui.piko.encoder.cell.wheel").withColor(PikoGui.TEXT_DIM));
        lines.add(Component.translatable("gui.piko.encoder.cell.empty").withColor(PikoGui.TEXT_DIM));
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) {
            wrapped.addAll(font.split(line, TOOLTIP_WIDTH));
        }
        g.renderTooltip(font, wrapped, mouseX, mouseY);
    }

    /** La case de traitement sous la souris (0 a 11), ou -1 : hors de l'onglet traitement il n'y en a pas. */
    private int cellAt(double mouseX, double mouseY) {
        if (!processing()) {
            return -1;
        }
        for (int cell = 0; cell < PatternEncoderMenu.PROCESSING_SLOTS; cell++) {
            if (isHovering(PatternEncoderMenu.cellX(cell), PatternEncoderMenu.cellY(cell), ICON, ICON, mouseX, mouseY)) {
                return cell;
            }
        }
        return -1;
    }

    private void send(int cell, SlotAction action) {
        PacketDistributor.sendToServer(new PatternEncoderSlotPayload(menu.containerId, cell, action.ordinal()));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int cell = cellAt(mouseX, mouseY);
        if (cell >= 0 && (button == 0 || button == 1)) {
            send(cell, button == 0 ? SlotAction.LEFT : SlotAction.RIGHT);
            return true;
        }
        if (cell >= 0 && minecraft.options.keyPickItem.matchesMouse(button)) {
            // la touche « choisir le bloc » (le clic milieu) ouvre la saisie exacte ; le menu reste ouvert derriere, on y revient par setScreen(parent)
            menu.processingCell(cell).ifPresent(entry -> minecraft.setScreen(new PatternAmountScreen(this, cell, entry.key(), entry.amount())));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int cell = cellAt(mouseX, mouseY);
        // Maj + molette devient une molette horizontale sur macOS : on lit l'axe qui bouge
        double wheel = scrollY != 0 ? scrollY : scrollX;
        if (cell >= 0 && wheel != 0) {
            // une case vide n'a rien a regler : pas de paquet pour rien
            if (menu.processingCell(cell).isPresent()) {
                boolean up = wheel > 0;
                send(cell, hasShiftDown() ? (up ? SlotAction.WHEEL_UP_FAST : SlotAction.WHEEL_DOWN_FAST) : (up ? SlotAction.WHEEL_UP : SlotAction.WHEEL_DOWN));
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, PikoGui.TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
        Component line = networkLine();
        g.drawString(font, line, imageWidth - 8 - font.width(line), inventoryLabelY, PikoGui.TEXT_DIM, false);
    }
}

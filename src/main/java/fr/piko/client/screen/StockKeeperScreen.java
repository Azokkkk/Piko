package fr.piko.client.screen;

import fr.piko.network.StockKeeperAmountPayload;
import fr.piko.network.StockKeeperSlotPayload;
import fr.piko.network.StockKeeperSyncPayload.LineView;
import fr.piko.storage.StockKeeperBlockEntity;
import fr.piko.storage.StockKeeperMenu;
import fr.piko.storage.craft.CraftKey;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Ecran du mainteneur de stock : six lignes, chacune une case fantome (la cle : un objet ou un liquide), un champ « vise », un champ
 * « lot » et l'etat de la ligne. La case n'est pas une case du menu : un clic en copie la cle depuis la main du joueur (sans rien lui
 * prendre) et le client envoie son geste par {@link StockKeeperSlotPayload} ; les champs envoient leur valeur par
 * {@link StockKeeperAmountPayload} a Entree, a la perte du focus et a la fermeture, et la molette les regle. Ce que l'ecran montre vient
 * de {@code StockKeeperSyncPayload}, lu dans le menu.
 */
public class StockKeeperScreen extends AbstractContainerScreen<StockKeeperMenu> {
    private static final int WIDTH = 230, HEIGHT = 234;
    private static final int ROWS = StockKeeperBlockEntity.LINES;
    private static final int FIRST_ROW_Y = 20, ROW_STEP = 20;
    private static final int KEY_X = 8;
    private static final int TARGET_X = 30, TARGET_W = 46, BATCH_X = 82, BATCH_W = 40, FIELD_H = 14;
    private static final int STATE_X = 128, STATE_W = 94;
    private static final int ICON = 16;
    /** Les titres des colonnes, juste sous l'en-tete et au-dessus des champs. */
    private static final int LABEL_Y = 14;
    /** Un champ de texte est haut de 8 pixels : le texte non encadre se dessine a son bord haut, on le centre dans le cadre de 14. */
    private static final int BOX_H = 8;
    private static final int TOOLTIP_WIDTH = 190;
    private static final int[] FIELD_X = {TARGET_X, BATCH_X};
    private static final int[] FIELD_W = {TARGET_W, BATCH_W};
    private static final String ELLIPSIS = "…";

    private final AmountBox[][] boxes = new AmountBox[ROWS][2];
    // ce que chaque champ montre de la derniere synchronisation, et ce qu'il attend du serveur (voir StockKeeperFields.Echo)
    private final StockKeeperFields.Echo[][] echoes = new StockKeeperFields.Echo[ROWS][2];
    private final CraftKey[] shownKeys = new CraftKey[ROWS];
    // le temps de l'ecran, en ticks : l'attente d'un echo s'y mesure
    private int ticks;

    public StockKeeperScreen(StockKeeperMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = WIDTH;
        imageHeight = HEIGHT;
        inventoryLabelX = StockKeeperMenu.INVENTORY_X;
        inventoryLabelY = StockKeeperMenu.INVENTORY_Y - 10;
        titleLabelY = 4;
    }

    @Override
    protected void init() {
        super.init();
        for (int row = 0; row < ROWS; row++) {
            for (int field = 0; field < 2; field++) {
                int r = row;
                int f = field;
                // le texte est centre dans le cadre ; un clic n'importe ou dans le cadre donne le focus au champ
                AmountBox box = new AmountBox(font, leftPos + FIELD_X[field] + 3, topPos + fieldY(row) + (FIELD_H - BOX_H) / 2, FIELD_W[field] - 6, BOX_H,
                        Component.translatable(field == StockKeeperAmountPayload.FIELD_TARGET ? "gui.piko.keeper.target" : "gui.piko.keeper.batch"),
                        leftPos + FIELD_X[field], topPos + fieldY(row), FIELD_W[field], FIELD_H, () -> commit(r, f));
                box.setBordered(false);
                box.setTextColor(PikoGui.TEXT);
                box.setMaxLength(StockKeeperFields.MAX_DIGITS);
                box.setFilter(StockKeeperFields::digitsOnly);
                boxes[row][field] = addRenderableWidget(box);
            }
            shownKeys[row] = null;
            echoes[row][0] = new StockKeeperFields.Echo();
            echoes[row][1] = new StockKeeperFields.Echo();
        }
        refreshBoxes();
    }

    private static int rowY(int row) {
        return FIRST_ROW_Y + row * ROW_STEP;
    }

    private static int fieldY(int row) {
        return rowY(row) + (ROW_STEP - FIELD_H) / 2;
    }

    private List<LineView> lines() {
        return menu.lines();
    }

    // ------------------------------------------------------------------------------------------ les champs

    @Override
    protected void containerTick() {
        super.containerTick();
        ticks++;
        refreshBoxes();
    }

    /**
     * Les champs montrent ce que le serveur a envoye : cache sans cle, reecrit quand la valeur (ou la cle) a change, sauf pendant qu'on le
     * tape. Ce que le joueur vient de regler (valide ou molette) n'est pas reecrit tant que l'echo de sa derniere valeur n'est pas arrive : ni
     * clignotement, ni cran perdu quand l'echo d'un cran arrive entre deux crans ({@link StockKeeperFields.Echo}).
     */
    private void refreshBoxes() {
        List<LineView> lines = lines();
        for (int row = 0; row < ROWS; row++) {
            LineView line = lines.get(row);
            CraftKey key = line.key().orElse(null);
            for (int field = 0; field < 2; field++) {
                AmountBox box = boxes[row][field];
                boolean has = key != null;
                if (!has && box.isFocused()) {
                    box.setFocused(false);
                }
                box.visible = has;
                box.active = has;
                if (!has) {
                    echoes[row][field].clear();
                    continue;
                }
                long value = field == StockKeeperAmountPayload.FIELD_TARGET ? line.target() : line.batch();
                if (!box.isFocused() && echoes[row][field].rewrite(value, !key.equals(shownKeys[row]), ticks)) {
                    box.setValue(Long.toString(value));
                    box.moveCursorToStart(false);
                }
            }
            shownKeys[row] = key;
        }
    }

    /** Valide un champ : sa valeur part au serveur si elle a change. Vide, il reprend la valeur que le serveur a donnee. */
    private void commit(int row, int field) {
        LineView line = lines().get(row);
        if (line.key().isEmpty()) {
            return;
        }
        AmountBox box = boxes[row][field];
        // ce que le serveur sait deja : sa valeur, ou la derniere que le joueur lui a envoyee si son echo n'est pas encore la
        long known = echoes[row][field].known(field == StockKeeperAmountPayload.FIELD_TARGET ? line.target() : line.batch());
        long value = StockKeeperFields.parse(box.getValue());
        if (value < 0) {
            box.setValue(Long.toString(known));
            return;
        }
        box.setValue(Long.toString(value));
        if (value != known) {
            sendAmount(row, field, value);
        }
    }

    private void sendAmount(int row, int field, long value) {
        echoes[row][field].sent(value, ticks);
        PacketDistributor.sendToServer(new StockKeeperAmountPayload(menu.containerId, row, field, value));
    }

    @Nullable
    private AmountBox focusedBox() {
        return getFocused() instanceof AmountBox box && box.isFocused() ? box : null;
    }

    /** Ferme l'ecran en validant ce que le joueur tapait : le paquet part avant celui de la fermeture du menu. */
    @Override
    public void onClose() {
        setFocused(null);
        super.onClose();
    }

    // ------------------------------------------------------------------------------------------ la souris et le clavier

    /** La ligne dont la case fantome est sous la souris, ou -1. */
    private int keyRowAt(double mouseX, double mouseY) {
        for (int row = 0; row < ROWS; row++) {
            if (isHovering(KEY_X - 1, rowY(row) + 1, ICON + 2, ICON + 2, mouseX, mouseY)) {
                return row;
            }
        }
        return -1;
    }

    /** Le champ sous la souris, {@code {ligne, champ}}, ou {@code null} : seul un champ d'une ligne remplie compte. */
    @Nullable
    private int[] fieldAt(double mouseX, double mouseY) {
        for (int row = 0; row < ROWS; row++) {
            if (lines().get(row).key().isEmpty()) {
                continue;
            }
            for (int field = 0; field < 2; field++) {
                if (isHovering(FIELD_X[field], fieldY(row), FIELD_W[field], FIELD_H, mouseX, mouseY)) {
                    return new int[] {row, field};
                }
            }
        }
        return null;
    }

    /** La ligne dont l'etat est sous la souris, ou -1. */
    private int stateRowAt(double mouseX, double mouseY) {
        for (int row = 0; row < ROWS; row++) {
            if (isHovering(STATE_X, fieldY(row), STATE_W, FIELD_H, mouseX, mouseY)) {
                return row;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int row = keyRowAt(mouseX, mouseY);
        if (row >= 0 && (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
            // le champ qu'on tapait est valide avant que la cle change ; la main n'est jamais touchee : le geste part tel quel au serveur
            setFocused(null);
            PacketDistributor.sendToServer(new StockKeeperSlotPayload(menu.containerId, row,
                    button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? StockKeeperSlotPayload.LEFT : StockKeeperSlotPayload.RIGHT));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // Maj + molette devient une molette horizontale sur macOS : on lit l'axe qui bouge
        double wheel = scrollY != 0 ? scrollY : scrollX;
        int[] hit = fieldAt(mouseX, mouseY);
        if (hit != null && wheel != 0) {
            wheelOn(hit[0], hit[1], wheel > 0);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Un cran de molette sur un champ : la valeur tapee (ou, sinon, celle du serveur) change, s'ecrit dans le champ et part au serveur. */
    private void wheelOn(int row, int field, boolean up) {
        LineView line = lines().get(row);
        AmountBox box = boxes[row][field];
        long current = StockKeeperFields.parse(box.getValue());
        if (current < 0) {
            current = echoes[row][field].known(field == StockKeeperAmountPayload.FIELD_TARGET ? line.target() : line.batch());
        }
        long next = StockKeeperFields.wheel(current, line.key().orElseThrow().inMillibuckets(), hasShiftDown(), up);
        if (next != current) {
            box.setValue(Long.toString(next));
            sendAmount(row, field, next);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        AmountBox focused = focusedBox();
        if (focused != null && keyCode != GLFW.GLFW_KEY_ESCAPE) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                setFocused(null); // la perte du focus valide le champ
            } else {
                // tout va au champ : « E » ne ferme pas l'ecran et un chiffre ne change pas de case de la barre
                focused.keyPressed(keyCode, scanCode, modifiers);
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ------------------------------------------------------------------------------------------ le dessin

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int row = keyRowAt(mouseX, mouseY);
        if (row >= 0) {
            tooltip(g, keyTooltip(row), mouseX, mouseY);
            return;
        }
        int[] field = fieldAt(mouseX, mouseY);
        if (field != null) {
            tooltip(g, amountTooltip(field[0], field[1]), mouseX, mouseY);
            return;
        }
        int stateRow = stateRowAt(mouseX, mouseY);
        List<Component> stateTooltip = stateRow >= 0 ? stateTooltip(stateRow) : List.of();
        if (!stateTooltip.isEmpty()) {
            tooltip(g, stateTooltip, mouseX, mouseY);
            return;
        }
        renderTooltip(g, mouseX, mouseY);
    }

    private void tooltip(GuiGraphics g, List<Component> lines, int mouseX, int mouseY) {
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) {
            wrapped.addAll(font.split(line, TOOLTIP_WIDTH));
        }
        g.renderTooltip(font, wrapped, mouseX, mouseY);
    }

    /** La cle de la ligne (son infobulle d'objet, ou le nom du liquide), puis le geste : de quoi reussir une case vide sans notice. */
    private List<Component> keyTooltip(int row) {
        List<Component> lines = new ArrayList<>();
        lines().get(row).key().ifPresent(key -> lines.addAll(PikoGui.tooltip(key)));
        lines.add(Component.translatable("gui.piko.keeper.slot").withColor(PikoGui.TEXT_DIM));
        return lines;
    }

    /** Le nom du champ, la quantite en entier (les milliers groupes, « mB » pour un liquide), puis la molette. */
    private List<Component> amountTooltip(int row, int field) {
        LineView line = lines().get(row);
        long value = field == StockKeeperAmountPayload.FIELD_TARGET ? line.target() : line.batch();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(field == StockKeeperAmountPayload.FIELD_TARGET ? "gui.piko.keeper.target" : "gui.piko.keeper.batch")
                .withColor(PikoGui.ACCENT));
        lines.add(PikoGui.amount(line.key().orElseThrow(), value).copy().withColor(PikoGui.TEXT));
        lines.add(Component.translatable("gui.piko.keeper.amount").withColor(PikoGui.TEXT_DIM));
        return lines;
    }

    /**
     * Ce que dit l'etat d'une ligne : le texte et sa couleur, et le detail (le message du lancement) quand il apprend davantage que le
     * texte. {@code null} : une ligne sans cle n'a pas d'etat.
     */
    @Nullable
    private static Shown stateOf(LineView line) {
        if (line.key().isEmpty()) {
            return null;
        }
        CraftKey key = line.key().get();
        Component detail = line.detail();
        return switch (line.lineState()) {
            // la cle vient d'etre posee : le prochain passage (cinq secondes au plus) dira l'etat, rien a dire d'ici la
            case EMPTY -> new Shown(Component.literal(ELLIPSIS), PikoGui.TEXT_DIM, null);
            case SATISFIED -> new Shown(Component.translatable("gui.piko.keeper.state.satisfied"), PikoGui.ACCENT, null);
            case RUNNING -> new Shown(Component.translatable("gui.piko.keeper.state.running", PikoGui.amount(key, line.count())), PikoGui.ACCENT, null);
            // « manque » a 0 : le stock a change pendant le lancement (ou le lancement a echoue), le message est dans le detail
            // le serveur a ecrit la quantite et le nom de ce qui manque (la cle manquante n'est pas celle de la ligne) : le texte entier est dans l'etat
            case MISSING -> line.count() > 0
                    ? new Shown(Component.translatable("gui.piko.keeper.state.missing", detail), PikoGui.VIOLET, null)
                    : new Shown(detail.getString().isEmpty() ? Component.literal(ELLIPSIS) : detail, PikoGui.VIOLET, null);
            case NO_CPU -> new Shown(Component.translatable("gui.piko.keeper.state.no_cpu"), PikoGui.VIOLET, detail);
            case NO_PATTERN -> new Shown(Component.translatable("gui.piko.keeper.state.no_pattern"), PikoGui.RED, detail);
            case OFFLINE -> new Shown(Component.translatable("gui.piko.keeper.state.offline"), PikoGui.RED, detail);
            case TOO_COMPLEX -> new Shown(Component.translatable("gui.piko.keeper.state.too_complex"), PikoGui.VIOLET, detail);
        };
    }

    private record Shown(Component text, int color, @Nullable Component detail) {}

    /**
     * Le texte entier, puis le detail, puis « nouvel essai dans N s » pour une ligne qui recule apres un echec ; rien si le texte tient dans
     * la colonne, que le detail n'apprend rien et que la ligne n'attend pas.
     */
    private List<Component> stateTooltip(int row) {
        LineView line = lines().get(row);
        Shown shown = stateOf(line);
        if (shown == null) {
            return List.of();
        }
        boolean cut = font.width(shown.text()) > STATE_W;
        Component detail = shown.detail();
        boolean hasDetail = detail != null && !detail.getString().isEmpty() && !detail.getString().equals(shown.text().getString());
        // l'heure du monde du client suit celle du serveur (a la seconde pres) : le compte a rebours se lit sans paquet de plus
        long retry = minecraft == null || minecraft.level == null ? 0 : StockKeeperFields.retrySeconds(line.retryAt(), minecraft.level.getGameTime());
        if (!cut && !hasDetail && retry == 0) {
            return List.of();
        }
        List<Component> lines = new ArrayList<>();
        lines.add(shown.text().copy().withColor(shown.color()));
        if (hasDetail) {
            lines.add(detail.copy().withColor(PikoGui.TEXT_DIM));
        }
        if (retry > 0) {
            lines.add(Component.translatable("gui.piko.keeper.retry", retry).withColor(PikoGui.TEXT_DIM));
        }
        return lines;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        PikoGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        // l'en-tete est plus bas de deux pixels que celui des autres ecrans : les titres des colonnes tiennent entre lui et la premiere ligne
        List<LineView> lines = lines();
        for (int row = 0; row < ROWS; row++) {
            LineView line = lines.get(row);
            int y = topPos + rowY(row);
            PikoGui.slot(g, leftPos + KEY_X - 1, y + 1, line.key().isPresent() ? PikoGui.ACCENT : PikoGui.BORDER);
            if (line.key().isEmpty()) {
                // une case vide s'ouvre d'un clic : le « + » le dit
                g.drawCenteredString(font, "+", leftPos + KEY_X + ICON / 2, y + 2 + (ICON - 8) / 2, PikoGui.TEXT_DIM);
                continue;
            }
            PikoGui.key(g, line.key().get(), leftPos + KEY_X, y + 2);
            for (int field = 0; field < 2; field++) {
                PikoGui.field(g, leftPos + FIELD_X[field], topPos + fieldY(row), FIELD_W[field], FIELD_H);
                if (boxes[row][field] != null && boxes[row][field].isFocused()) {
                    g.renderOutline(leftPos + FIELD_X[field], topPos + fieldY(row), FIELD_W[field], FIELD_H, PikoGui.ACCENT);
                }
            }
        }
        for (var slot : menu.slots) {
            PikoGui.slot(g, leftPos + slot.x - 1, topPos + slot.y - 1, PikoGui.BORDER);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // le voile de la case fantome survolee, comme celui des cases du vanilla : avant l'objet que le curseur porte (qui se dessine apres
        // les etiquettes), pour qu'on voie l'objet qu'on s'apprete a poser
        int hovered = keyRowAt(mouseX, mouseY);
        if (hovered >= 0) {
            g.fillGradient(RenderType.guiOverlay(), KEY_X, rowY(hovered) + 2, KEY_X + ICON, rowY(hovered) + 2 + ICON, 0x80FFFFFF, 0x80FFFFFF, 0);
        }
        g.drawString(font, title, titleLabelX, titleLabelY, PikoGui.TEXT, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
        g.drawString(font, Component.translatable("gui.piko.keeper.target"), TARGET_X + 3, LABEL_Y, PikoGui.TEXT_DIM, false);
        g.drawString(font, Component.translatable("gui.piko.keeper.batch"), BATCH_X + 3, LABEL_Y, PikoGui.TEXT_DIM, false);
        g.drawString(font, Component.translatable("gui.piko.keeper.state"), STATE_X, LABEL_Y, PikoGui.TEXT_DIM, false);
        List<LineView> lines = lines();
        for (int row = 0; row < ROWS; row++) {
            Shown shown = stateOf(lines.get(row));
            if (shown != null) {
                drawState(g, shown, rowY(row) + (ROW_STEP - 8) / 2);
            }
        }
    }

    /** L'etat dans sa colonne, coupe par « … » s'il est plus large (le texte entier est dans l'infobulle). */
    private void drawState(GuiGraphics g, Shown shown, int y) {
        if (font.width(shown.text()) <= STATE_W) {
            g.drawString(font, shown.text(), STATE_X, y, shown.color(), false);
            return;
        }
        String cut = font.plainSubstrByWidth(shown.text().getString(), STATE_W - font.width(ELLIPSIS)) + ELLIPSIS;
        g.drawString(font, cut, STATE_X, y, shown.color(), false);
    }

    /**
     * Un champ de chiffres qui previent l'ecran quand il perd le focus : sa valeur part alors au serveur. Le texte non encadre est haut
     * de 8 pixels alors que son cadre en a 14 : un clic dans le cadre entier (et pas seulement sur le texte) lui donne le focus.
     */
    private static final class AmountBox extends EditBox {
        private final int frameX, frameY, frameWidth, frameHeight;
        private final Runnable onBlur;

        AmountBox(Font font, int x, int y, int width, int height, Component message, int frameX, int frameY, int frameWidth, int frameHeight,
                  Runnable onBlur) {
            super(font, x, y, width, height, message);
            this.frameX = frameX;
            this.frameY = frameY;
            this.frameWidth = frameWidth;
            this.frameHeight = frameHeight;
            this.onBlur = onBlur;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            boolean inFrame = visible && mouseX >= frameX && mouseX < frameX + frameWidth && mouseY >= frameY && mouseY < frameY + frameHeight;
            // dans le cadre : le clic tombe sur le texte (le curseur se place a l'endroit du clic, dans la largeur du champ)
            return super.mouseClicked(inFrame ? Mth.clamp(mouseX, getX(), getX() + width - 1) : mouseX, inFrame ? getY() + 1 : mouseY, button);
        }

        @Override
        public void setFocused(boolean focused) {
            boolean was = isFocused();
            super.setFocused(focused);
            if (was && !focused) {
                onBlur.run();
            }
        }
    }
}

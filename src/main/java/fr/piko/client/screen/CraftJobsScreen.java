package fr.piko.client.screen;

import fr.piko.client.armor.NovaWidgets;
import fr.piko.network.CraftCancelPayload;
import fr.piko.network.CraftJobsPayload;
import fr.piko.network.CraftJobsWatchPayload;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CraftKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Les unites de calcul du reseau, une ligne chacune (nom et duree, memoire et coprocesseurs, etat, produit et progression), et le detail de celle qu'on
 * choisit : ce qu'elle a en memoire, ce qu'elle attend et ce qu'il lui reste a lancer. Tant qu'il est ouvert, le serveur
 * envoie les taches ; Echap revient au terminal, dont le menu reste ouvert.
 */
public class CraftJobsScreen extends Screen implements TerminalChildScreen {
    private static final int W = 262;
    private static final int H = 238;
    private static final int LIST_X = 8;
    private static final int LIST_Y = 21;
    private static final int LIST_W = 238;
    private static final int ROW_H = 42;
    private static final int ROWS = 3;
    private static final int LIST_H = ROW_H * ROWS;
    private static final int TRACK_X = 248;
    private static final int TRACK_W = 6;
    private static final int DETAIL_Y = 150;
    private static final int CELL = 18;
    private static final int CELLS_PER_ROW = 4;
    private static final int CELL_ROWS = 3;
    private static final int DETAIL_W = 76;
    private static final int DETAIL_GAP = 4;
    /**
     * Echelle de la quantite d'une case : l'echelle nette la plus proche de {@code AMOUNT_SCALE_MAX}, comme la grille du terminal
     * ({@link PikoGui#snapScale} : 2/3 a l'echelle d'interface 3), reduite au cran inferieur ({@link PikoGui#fitScale}) seulement si le
     * texte ne tient pas, et jamais sous {@code AMOUNT_SCALE_MIN} : jamais moins d'un pixel de l'ecran par pixel de la police.
     */
    private static final float AMOUNT_SCALE_MAX = 0.6f;
    private static final float AMOUNT_SCALE_MIN = 0.5f;

    private final TerminalScreen parent;
    private List<CraftJobsPayload.Job> jobs = List.of();
    /** L'unite dont on voit le detail ; suivie par sa position, pas par son rang. */
    @Nullable
    private BlockPos selected;
    /** L'unite choisie a l'ouverture : la premiere reception fait defiler la liste jusqu'a elle (rien a faire si elle est deja visible). */
    private boolean revealSelected;
    private PikoButton cancelButton;
    private int listScroll;
    private int detailScroll;
    /** Le serveur nous envoie les taches : a arreter quand l'ecran se ferme, quelle que soit la facon. */
    private boolean watching;

    public CraftJobsScreen(TerminalScreen parent) {
        this(parent, null);
    }

    /**
     * Ouvert sur l'unite de calcul {@code cpu} (une case de la ligne des taches du terminal de fabrication) : son detail est montre des la
     * premiere reception, et la liste defile jusqu'a elle. {@code null}, ou une unite qui n'est plus au reseau : la premiere qui travaille.
     */
    public CraftJobsScreen(TerminalScreen parent, @Nullable BlockPos cpu) {
        super(Component.translatable("gui.piko.craft.jobs.title"));
        this.parent = parent;
        this.selected = cpu;
        this.revealSelected = cpu != null;
    }

    @Override
    public TerminalScreen parent() {
        return parent;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    private int containerId() {
        return parent.getMenu().containerId;
    }

    @Override
    protected void init() {
        cancelButton = addRenderableWidget(new PikoButton(left() + W - 72, top() + H - 24, 64, 14, Component.translatable("gui.piko.craft.jobs.cancel"), b -> cancel())
                .accent(PikoGui.VIOLET));
        if (!watching) {
            watching = true;
            PacketDistributor.sendToServer(new CraftJobsWatchPayload(containerId(), true));
        }
        updateButtons();
    }

    @Override
    public boolean isPauseScreen() {
        return false; // le serveur solo doit continuer : il envoie les taches et la fabrication avance
    }

    @Override
    public void onClose() {
        stopWatching();
        minecraft.setScreen(parent);
    }

    // un ecran remplace sans passer par onClose (menu ferme par le serveur, autre ecran ouvert) ne laisse pas l'envoi ouvert
    @Override
    public void removed() {
        stopWatching();
    }

    private void stopWatching() {
        if (watching) {
            watching = false;
            // plus de connexion (retour au titre) : il n'y a plus rien a prevenir
            if (minecraft != null && minecraft.getConnection() != null) {
                PacketDistributor.sendToServer(new CraftJobsWatchPayload(containerId(), false));
            }
        }
    }

    // --- taches ---

    /** Les taches du serveur ; celles d'un autre terminal ne sont pas pour cet ecran. */
    public void accept(CraftJobsPayload payload) {
        if (payload.containerId() != containerId()) {
            return;
        }
        jobs = payload.jobs();
        if (selected != null && selected().isEmpty()) {
            selected = null; // l'unite n'est plus dans le reseau
        }
        if (selected == null) {
            // la premiere unite qui travaille : c'est elle qu'on est venu voir
            jobs.stream().filter(job -> job.state() != CraftJobsPayload.STATE_IDLE).findFirst().ifPresent(job -> selected = job.pos());
        }
        if (revealSelected) {
            revealSelected = false;
            int index = selected == null ? -1 : indexOf(selected);
            // hors des lignes visibles : elle passe en haut de la liste (ou aussi haut que la fin de la liste le permet)
            if (index >= 0 && (index < listScroll || index >= listScroll + ROWS)) {
                listScroll = Math.min(index, maxListScroll());
            }
        }
        listScroll = Mth.clamp(listScroll, 0, maxListScroll());
        detailScroll = Mth.clamp(detailScroll, 0, maxDetailScroll());
    }

    private int indexOf(BlockPos cpu) {
        for (int i = 0; i < jobs.size(); i++) {
            if (jobs.get(i).pos().equals(cpu)) {
                return i;
            }
        }
        return -1;
    }

    private Optional<CraftJobsPayload.Job> selected() {
        return selected == null ? Optional.empty() : jobs.stream().filter(job -> job.pos().equals(selected)).findFirst();
    }

    private void cancel() {
        if (selected().filter(job -> job.state() != CraftJobsPayload.STATE_IDLE).isPresent()) {
            PacketDistributor.sendToServer(new CraftCancelPayload(containerId(), selected));
        }
    }

    private void updateButtons() {
        cancelButton.active = selected().filter(job -> job.state() != CraftJobsPayload.STATE_IDLE).isPresent();
    }

    // --- defilement ---

    private int maxListScroll() {
        return Math.max(0, jobs.size() - ROWS);
    }

    /** Lignes de cases de la plus longue des trois listes du detail. */
    private int detailRows() {
        return selected().map(job -> Math.max(rows(job.memory().size()), Math.max(rows(job.awaited().size()), rows(job.upcoming().size())))).orElse(0);
    }

    private static int rows(int entries) {
        return (entries + CELLS_PER_ROW - 1) / CELLS_PER_ROW;
    }

    private int maxDetailScroll() {
        return Math.max(0, detailRows() - CELL_ROWS);
    }

    private boolean inList(double mouseX, double mouseY) {
        return mouseX >= left() + LIST_X && mouseX < left() + TRACK_X + TRACK_W && mouseY >= top() + LIST_Y && mouseY < top() + LIST_Y + LIST_H;
    }

    private boolean inDetail(double mouseX, double mouseY) {
        return mouseX >= left() + LIST_X && mouseX < left() + TRACK_X + TRACK_W
                && mouseY >= top() + DETAIL_Y && mouseY < top() + DETAIL_Y + 10 + CELL * CELL_ROWS;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int step = -(int) Math.signum(scrollY);
        if (inList(mouseX, mouseY)) {
            listScroll = Mth.clamp(listScroll + step, 0, maxListScroll());
            return true;
        }
        if (inDetail(mouseX, mouseY)) {
            detailScroll = Mth.clamp(detailScroll + step, 0, maxDetailScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && inList(mouseX, mouseY) && mouseX < left() + LIST_X + LIST_W) {
            int index = listScroll + (int) (mouseY - top() - LIST_Y) / ROW_H;
            if (index < jobs.size()) {
                if (!jobs.get(index).pos().equals(selected)) {
                    detailScroll = 0;
                }
                selected = jobs.get(index).pos();
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    // --- dessin ---

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        updateButtons();
        super.render(g, mouseX, mouseY, partialTick);
        selected().ifPresent(job -> renderDetailTooltip(g, job, mouseX, mouseY));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        PikoGui.panel(g, x, y, W, H);
        g.drawCenteredString(font, title, x + W / 2, y + 7, PikoGui.ACCENT);
        renderList(g, x, y);
        renderDetail(g, x, y);
    }

    private void renderList(GuiGraphics g, int x, int y) {
        int lx = x + LIST_X;
        int ly = y + LIST_Y;
        g.fill(lx - 1, ly - 1, x + TRACK_X + TRACK_W + 1, ly + LIST_H + 1, PikoGui.SLOT);
        g.enableScissor(lx, ly, lx + LIST_W, ly + LIST_H); // rien ne depasse de la liste
        for (int i = 0; i < ROWS && listScroll + i < jobs.size(); i++) {
            renderJob(g, jobs.get(listScroll + i), lx, ly + i * ROW_H);
        }
        g.disableScissor();
        g.fill(x + TRACK_X, ly, x + TRACK_X + TRACK_W, ly + LIST_H, PikoGui.SLOT);
        scrollbar(g, x + TRACK_X, ly, LIST_H, ROWS, maxListScroll(), listScroll);
    }

    /**
     * Une unite, sur quatre lignes : son nom et la duree de sa tache ; sa memoire (occupee / offerte) et ses coprocesseurs ; son etat ; le
     * produit et la progression, avec la barre d'avancement. Une unite que sa grappe met hors service le dit en rouge a la place de l'etat :
     * sauf pendant une restitution, qui se poursuit quoi qu'il arrive a la grappe.
     */
    private void renderJob(GuiGraphics g, CraftJobsPayload.Job job, int x, int y) {
        boolean selectedRow = job.pos().equals(selected);
        g.fill(x, y, x + LIST_W, y + ROW_H - 1, selectedRow ? 0x503EC9D5 : 0x30000000);
        if (selectedRow) {
            g.renderOutline(x, y, LIST_W, ROW_H - 1, PikoGui.ACCENT);
        }
        boolean idle = job.state() == CraftJobsPayload.STATE_IDLE;
        int textX = x + 24;
        int textW = LIST_W - 24 - 5;
        NovaWidgets.scaledText(g, font, job.name(), textX, y + 2, idle ? textW : textW - 34, idle ? PikoGui.TEXT_DIM : PikoGui.TEXT, 1f);
        renderHardware(g, job, textX, y + 11, textW);
        CpuSelection.Health health = CpuSelection.Health.byId(job.health());
        boolean outOfService = !health.inService() && job.state() != CraftJobsPayload.STATE_RESTITUTION;
        Component state = outOfService ? Component.translatable("gui.piko.craft.jobs.out_of_service", health.reason()) : switch (job.state()) {
            case CraftJobsPayload.STATE_RUNNING -> Component.translatable("gui.piko.craft.jobs.running");
            case CraftJobsPayload.STATE_WAITING -> Component.translatable("gui.piko.craft.jobs.waiting", job.reason());
            case CraftJobsPayload.STATE_AWAITING -> Component.translatable("gui.piko.craft.jobs.awaiting", job.reason());
            case CraftJobsPayload.STATE_RESTITUTION -> Component.translatable("gui.piko.craft.jobs.restitution");
            default -> Component.translatable("gui.piko.craft.jobs.idle");
        };
        int stateColor = outOfService ? PikoGui.RED : switch (job.state()) {
            case CraftJobsPayload.STATE_RUNNING, CraftJobsPayload.STATE_AWAITING -> PikoGui.ACCENT;
            case CraftJobsPayload.STATE_WAITING -> PikoGui.VIOLET;
            default -> PikoGui.TEXT_DIM;
        };
        NovaWidgets.scaledText(g, font, state, textX, y + 20, textW, stateColor, 1f);
        if (idle) {
            return;
        }
        if (job.product().isPresent()) {
            CraftKey product = job.product().get();
            PikoGui.key(g, product, x + 3, y + 12);
            // sans produit (restitution) ou en restitution, le depart n'a pas de sens : pas de duree
            if (job.state() != CraftJobsPayload.STATE_RESTITUTION) {
                Component elapsed = Component.translatable("gui.piko.craft.jobs.elapsed", job.elapsedTicks() / 20);
                g.drawString(font, elapsed, x + LIST_W - 5 - font.width(elapsed), y + 2, PikoGui.TEXT_DIM, false);
            }
            // le nombre comme les autres de l'ecran, groupe ; un liquide garde son unite
            Component amount = PikoGui.amount(product, job.amount());
            Component named = Component.empty().append(amount).append(" × ").append(product.name());
            NovaWidgets.scaledText(g, font, named, textX, y + 29, 100, PikoGui.TEXT, 1f);
        }
        if (job.total() > 0) {
            Component progress = Component.translatable("gui.piko.craft.jobs.progress", PikoGui.grouped(job.done()), PikoGui.grouped(job.total()));
            int progressW = Math.min(font.width(progress), textW - 104);
            NovaWidgets.scaledText(g, font, progress, x + LIST_W - 5 - progressW, y + 29, progressW, PikoGui.TEXT_DIM, 1f);
            int barW = x + LIST_W - 5 - textX;
            // deux pixels, sous la derniere ligne de texte dont les queues (le « p » de « operations ») descendent d'un pixel
            g.fill(textX, y + ROW_H - 4, textX + barW, y + ROW_H - 2, PikoGui.SLOT);
            g.fill(textX, y + ROW_H - 4, textX + (int) (barW * Math.min(job.done(), job.total()) / job.total()), y + ROW_H - 2, PikoGui.ACCENT);
        }
    }

    /**
     * Ce que l'unite a pour travailler : sa memoire (ce que la tache y occupe en ce moment, compte par le serveur / ce que l'unite offre, nombres
     * groupes) et, si sa grappe en a, ses coprocesseurs. Une unite qui ne peut pas travailler (hors service, sans energie) ne les compte pas :
     * ils ne servent a rien tant que l'etat, juste dessous, le dit.
     */
    private void renderHardware(GuiGraphics g, CraftJobsPayload.Job job, int x, int y, int width) {
        Component capacity = Component.translatable("gui.piko.craft.jobs.capacity", PikoGui.grouped(job.used()), PikoGui.grouped(job.capacity()));
        g.drawString(font, capacity, x, y, PikoGui.TEXT_DIM, false);
        if (job.coprocessors() > 0 && CpuSelection.Health.byId(job.health()) == CpuSelection.Health.OK) {
            int next = x + font.width(capacity) + 10;
            NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.craft.jobs.coprocessors", PikoGui.grouped(job.coprocessors())), next, y,
                    x + width - next, PikoGui.TEXT_DIM, 1f);
        }
    }

    /** Les trois listes de l'unite choisie, en cases comme au terminal. */
    private void renderDetail(GuiGraphics g, int x, int y) {
        CraftJobsPayload.Job job = selected().orElse(null);
        List<List<CraftJobsPayload.Amount>> columns = job == null ? List.of(List.of(), List.of(), List.of())
                : List.of(job.memory(), job.awaited(), job.upcoming());
        String[] labels = {"gui.piko.craft.jobs.memory", "gui.piko.craft.jobs.awaited", "gui.piko.craft.jobs.upcoming"};
        for (int c = 0; c < 3; c++) {
            int cx = x + LIST_X + c * (DETAIL_W + DETAIL_GAP);
            NovaWidgets.scaledText(g, font, Component.translatable(labels[c]), cx, y + DETAIL_Y, DETAIL_W, PikoGui.ACCENT, 1f);
            int gy = y + DETAIL_Y + 10;
            g.fill(cx, gy, cx + DETAIL_W, gy + CELL * CELL_ROWS, PikoGui.SLOT);
            g.enableScissor(cx, gy, cx + DETAIL_W, gy + CELL * CELL_ROWS);
            List<CraftJobsPayload.Amount> entries = columns.get(c);
            for (int row = 0; row < CELL_ROWS; row++) {
                for (int col = 0; col < CELLS_PER_ROW; col++) {
                    int index = (detailScroll + row) * CELLS_PER_ROW + col;
                    if (index >= entries.size()) {
                        break;
                    }
                    renderAmount(g, entries.get(index), cx + 2 + col * CELL, gy + row * CELL);
                }
            }
            g.disableScissor();
        }
        int trackX = x + TRACK_X;
        int trackY = y + DETAIL_Y + 10;
        g.fill(trackX, trackY, trackX + TRACK_W, trackY + CELL * CELL_ROWS, PikoGui.SLOT);
        scrollbar(g, trackX, trackY, CELL * CELL_ROWS, CELL_ROWS, maxDetailScroll(), detailScroll);
    }

    /**
     * Une case : l'icone, la quantite en petit dans le coin. Un objet s'ecrit abrege (« 1.5k », « 1K » quand le texte ne peut pas etre
     * reduit). Un liquide s'ecrit « n mB », plus long qu'un nombre : il se reduit pour tenir, mais jamais sous {@value #AMOUNT_SCALE_MIN} (en
     * dessous le texte ne se lit plus) ; s'il ne tient pas a cette taille, le nombre est abrege comme au terminal et l'unite passe sur la
     * ligne du dessous. L'echelle est nette (voir {@link #AMOUNT_SCALE_MAX}). Le montant exact est dans l'infobulle.
     */
    private void renderAmount(GuiGraphics g, CraftJobsPayload.Amount amount, int x, int y) {
        PikoGui.slot(g, x, y, PikoGui.BORDER);
        PikoGui.key(g, amount.key(), x + 1, y + 1);
        double guiScale = PikoGui.guiScale();
        float smallest = PikoGui.fitScale(AMOUNT_SCALE_MIN, guiScale);
        List<String> lines = amountLines(amount, smallest);
        int widest = 1;
        for (String line : lines) {
            widest = Math.max(widest, font.width(line));
        }
        // pas de plafond avant l'arrondi : fitScale(0,6) tomberait a 1/3 a l'echelle d'interface 3, sous la taille de la grille du terminal
        float fit = PikoGui.fitScale((CELL - 1) / (float) widest, guiScale);
        float scale = Math.max(smallest, Math.min(PikoGui.snapScale(AMOUNT_SCALE_MAX, guiScale), fit));
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.pose().scale(scale, scale, 1f);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            // la derniere ligne reste au meme endroit, quelle que soit la taille ; les autres s'empilent au-dessus
            float top = y + 16.4f - 9 * scale - (lines.size() - 1 - i) * 8 * scale;
            g.drawString(font, line, (int) ((x + 17) / scale) - font.width(line), (int) (top / scale), 0xFFFFFFFF, true);
        }
        g.pose().popPose();
    }

    // les lignes de la quantite : un objet, le nombre abrege ; un liquide, « n mB » en une ligne s'il se lit a l'echelle minimale (celle de
    // l'ecran, {@code smallest}), sinon le nombre abrege puis l'unite
    private List<String> amountLines(CraftJobsPayload.Amount amount, float smallest) {
        if (!amount.key().inMillibuckets()) {
            return List.of(PikoGui.cellCount(amount.amount(), smallest));
        }
        String exact = PikoGui.amount(amount.key(), amount.amount()).getString();
        if (font.width(exact) * smallest <= CELL - 1) {
            return List.of(exact);
        }
        return List.of(Component.translatable("gui.piko.craft.mb", PikoGui.cellCount(amount.amount(), smallest)).getString().split(" "));
    }

    /** L'objet sous la souris dans une des listes du detail, avec sa quantite exacte. */
    private void renderDetailTooltip(GuiGraphics g, CraftJobsPayload.Job job, int mouseX, int mouseY) {
        int x = left();
        int y = top();
        for (int c = 0; c < 3; c++) {
            int cx = x + LIST_X + c * (DETAIL_W + DETAIL_GAP) + 2;
            int gy = y + DETAIL_Y + 10;
            int col = (mouseX - cx) / CELL;
            if (mouseX < cx || col >= CELLS_PER_ROW || mouseY < gy || mouseY >= gy + CELL * CELL_ROWS) {
                continue;
            }
            List<CraftJobsPayload.Amount> entries = c == 0 ? job.memory() : c == 1 ? job.awaited() : job.upcoming();
            int index = (detailScroll + (mouseY - gy) / CELL) * CELLS_PER_ROW + col;
            if (index < entries.size()) {
                CraftJobsPayload.Amount amount = entries.get(index);
                List<Component> lines = new ArrayList<>(PikoGui.tooltip(amount.key()));
                Component exact = PikoGui.amount(amount.key(), amount.amount());
                lines.add((amount.key().inMillibuckets() ? Component.empty() : Component.literal("× ")).append(exact).withColor(PikoGui.ACCENT));
                g.renderComponentTooltip(font, lines, mouseX, mouseY);
            }
            return;
        }
    }

    /** Le curseur d'une barre de defilement ; rien quand tout tient, la piste vide le dit. */
    private static void scrollbar(GuiGraphics g, int x, int y, int height, int visible, int maxScroll, int scroll) {
        if (maxScroll == 0) {
            return;
        }
        int thumb = Math.max(12, height * visible / (visible + maxScroll));
        int thumbY = (height - thumb) * scroll / maxScroll;
        g.fill(x, y + thumbY, x + TRACK_W, y + thumbY + thumb, PikoGui.ACCENT);
    }
}

package fr.piko.client.screen;

import fr.piko.client.armor.NovaWidgets;
import fr.piko.network.CraftLaunchPayload;
import fr.piko.network.CraftLaunchResultPayload;
import fr.piko.network.CraftPlanPayload;
import fr.piko.network.CraftPlanRequestPayload;
import fr.piko.storage.TerminalTransfer;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftRateLimiter;
import fr.piko.storage.craft.CraftingService;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Plan d'une fabrication, ouvert depuis le terminal pour un objet ou pour un liquide (la quantite est alors en mB) : quantite (un nombre
 * ou un calcul, voir {@link AmountExpression}), calcul par le serveur, liste des ressources (prises du stock, a fabriquer, manquantes),
 * totaux et choix de l'unite de calcul (un coeur ou un processeur ; voir {@link CpuSelection}). Le plan se demande seul a l'ouverture et
 * des que la quantite ne bouge plus ; « Calculer » le redemande (le stock a pu changer). Le menu du terminal reste ouvert derriere :
 * Echap revient au terminal ({@link #parent()}), jamais a la fermeture du menu. Apres un Ctrl + « + » de JEI, plusieurs plans se suivent (J2) : Echap ou un lancement reussi ouvre le suivant, et
 * seule une file vide rend le terminal.
 * <p>
 * Ouvert par le clic molette du terminal sans fil ({@link #returningToGame()}), il n'a pas ete demande depuis le terminal : Echap ou un
 * lancement reussi ferment alors le menu et ramenent au jeu.
 */
public class CraftPlanScreen extends Screen implements TerminalChildScreen {
    private static final int W = 262;
    // 12 px de plus que la liste, les totaux et les boutons n'en demandent : la remarque du bas (le refus d'une unite en cite jusqu'a cinq
    // categories) tient sur trois lignes sans toucher le cadre
    private static final int H = 218;
    private static final int LIST_X = 8;
    private static final int LIST_Y = 62;
    private static final int LIST_W = 238;
    private static final int ROW_H = 18;
    private static final int ROWS = 5;
    private static final int LIST_H = ROW_H * ROWS;
    private static final int TRACK_X = 248;
    private static final int TRACK_W = 6;
    private static final int NOTICE_W = 172;
    /** Lignes de la remarque du bas : au-dela, la troisieme finit par « … » et l'infobulle de la zone donne le texte entier. */
    private static final int NOTICE_LINES = 3;
    /** Largeur de l'infobulle qui donne la remarque entiere. */
    private static final int NOTICE_TOOLTIP_W = 200;
    private static final String ELLIPSIS = "…";
    // colonnes de la liste, relatives a son bord gauche : pris du stock, a fabriquer, manque
    private static final int COL_STOCK = 22;
    private static final int COL_CRAFT = 104;
    private static final int COL_MISSING = 186;
    /** Ticks sans changement de quantite avant que le plan se recalcule seul. */
    private static final int AUTO_COMPUTE_TICKS = 10;
    /** Ticks sans reponse avant de redemander seul : une demande trop rapprochee d'une autre n'a pas de reponse du serveur. */
    private static final int RETRY_TICKS = 40;
    /** Les pas d'un objet, a la pile : Maj tenue, les memes boutons retirent (le libelle suit la touche). */
    private static final int[] DELTAS = {16, 32, 64};
    private static final int[] PRESETS = {1, 16, 64};
    // un liquide se demande en mB : des pas de 100 et 1 000, des raccourcis de 1, 16 et 64 seaux (1 000 mB)
    private static final int[] FLUID_DELTAS = {-1000, -100, 100, 1000};
    private static final int[] FLUID_PRESETS = {1000, 16000, 64000};
    /** La quantite de depart d'un liquide, en mB : un seau (le terminal l'ouvre ainsi). */
    public static final long FLUID_START = 1000;

    private final TerminalScreen parent;
    /** Ce qui est demande : un objet, ou un liquide ; sans quantite (elle est dans le champ). */
    private final CraftKey target;
    /** Les plans qui suivent celui-ci, dans l'ordre ; vide pour un plan seul. */
    private final List<TerminalTransfer.CraftRequest> next;
    /** Quitter ce plan, quand la file est vide, ferme le terminal au lieu d'y revenir (clic molette du terminal sans fil). */
    private boolean toGame;
    private EditBox amountBox;
    private PikoButton computeButton;
    private PikoButton launchButton;
    private PikoButton cpuButton;
    /** Les boutons de pas, dans l'ordre de {@link #DELTAS} (ou {@link #FLUID_DELTAS}) : leur libelle change avec Maj. */
    private final List<PikoButton> deltaButtons = new ArrayList<>();
    /** Le dernier texte calcule et son resultat : le champ se relit plusieurs fois par image. */
    private String evaluatedText;
    private AmountExpression.Result evaluated;
    /** Ce que le champ contient ; garde quand l'ecran est reconstruit (redimensionnement). */
    private String amountText;
    /** Le dernier plan recu pour cet objet, a jour ou non. */
    @Nullable
    private CraftPlanPayload plan;
    /** L'unite designee a la main, ou {@code null} pour le choix automatique d'un joueur. */
    @Nullable
    private BlockPos chosenCpu;
    @Nullable
    private Component message;
    /** Un lancement est parti et le serveur n'a pas encore repondu : pas de second lancement. */
    private boolean launching;
    /**
     * La quantite dont Entree attend le plan pour lancer a son arrivee ({@link CraftPlanEnter}), 0 si elle n'attend rien. Remise a 0 des
     * que la quantite du champ change et a l'arrivee de tout plan : elle ne reste jamais armee pour plus tard.
     */
    private long launchOnPlan;
    /**
     * Ticks client restants avant que « Calculer » se rallume : le serveur n'accepte qu'une demande de plan par
     * {@link CraftRateLimiter#COOLDOWN_TICKS} ticks et ne repond pas aux autres. Garde quand l'ecran est reconstruit.
     */
    private int computeCooldown;
    /** Ticks depuis le dernier changement de quantite : a l'ouverture, le plan est demande au premier tick. */
    private int quietTicks = AUTO_COMPUTE_TICKS;
    /** La quantite de la derniere demande de plan, et les ticks depuis : le calcul seul ne la redemande qu'apres {@link #RETRY_TICKS}. */
    private long requested;
    private int sinceRequest;
    private int scroll;
    private boolean dragging;
    /** La remarque du bas quand elle est coupee (son texte entier) et sa zone a l'ecran : de quoi lui donner son infobulle. Redit a chaque image. */
    @Nullable
    private Component cutNotice;
    private int noticeX, noticeY, noticeH;

    /** Le plan d'un objet, pour un exemplaire au depart. */
    public CraftPlanScreen(TerminalScreen parent, ItemStack target) {
        this(parent, CraftKey.of(target), 1);
    }

    /** Le plan de {@code target} ({@code initialAmount} au depart, ramenee a [1, {@link CraftingService#MAX_AMOUNT}] : des mB pour un liquide). */
    public CraftPlanScreen(TerminalScreen parent, CraftKey target, long initialAmount) {
        this(parent, target, initialAmount, List.of());
    }

    /** Le plan de {@code target}, suivi des plans de {@code next} (un Ctrl + « + » de JEI) : chacun s'ouvre quand on quitte le precedent. */
    public CraftPlanScreen(TerminalScreen parent, CraftKey target, long initialAmount, List<TerminalTransfer.CraftRequest> next) {
        super(Component.translatable("gui.piko.craft.plan.title"));
        this.parent = parent;
        this.target = target;
        this.next = List.copyOf(next);
        this.amountText = Long.toString(Mth.clamp(initialAmount, 1, CraftingService.MAX_AMOUNT));
    }

    /**
     * Le plan ouvert par le clic molette du terminal sans fil, hors du terminal : quand la file est vide, Echap ou un lancement reussi
     * ferment le menu du terminal et ramenent au jeu, au lieu de rendre l'ecran du terminal que le joueur n'a pas demande.
     */
    public CraftPlanScreen returningToGame() {
        toGame = true;
        return this;
    }

    private boolean fluid() {
        return target.inMillibuckets();
    }

    @Override
    public TerminalScreen parent() {
        return parent;
    }

    /** Ce que ce plan demande. */
    public CraftKey target() {
        return target;
    }

    /** La quantite du champ (le resultat du calcul), 0 s'il est vide, invalide ou sous 1. */
    public long requestedAmount() {
        return amount();
    }

    /** Le nombre de plans qui suivent celui-ci dans la file. */
    public int queued() {
        return next.size();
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
        int x = left();
        int y = top();
        amountBox = addRenderableWidget(new EditBox(font, x + 39, y + 25, 56, 10, target.name()));
        amountBox.setBordered(false);
        amountBox.setTextColor(PikoGui.TEXT);
        amountBox.setMaxLength(AmountExpression.MAX_LENGTH);
        amountBox.setFilter(AmountExpression::allowed); // chiffres, operateurs, parentheses : un calcul s'y tape
        amountBox.setValue(amountText);
        amountBox.setHighlightPos(0); // tout est selectionne : taper remplace la quantite
        amountBox.setResponder(text -> {
            // le texte reste tel quel, meme au-dela de la borne : le reecrire casserait un calcul en cours (la ligne sous le nom dit la
            // borne) ; le plan ne se redemande que quand la quantite change
            if (evaluate(text).value() != amount()) {
                quietTicks = 0;
                // une autre quantite : Entree n'attend plus le plan de l'ancienne. Sans cela, revenir plus tard a la quantite attendue
                // lancerait la fabrication a l'arrivee de son plan, sans nouvel appui sur Entree
                launchOnPlan = 0;
            }
            amountText = text;
        });
        setInitialFocus(amountBox);
        computeButton = addRenderableWidget(new PikoButton(x + 190, y + 22, 64, 14, Component.translatable("gui.piko.craft.plan.compute"), b -> compute()));
        deltaButtons.clear();
        int[] deltas = deltas();
        for (int i = 0; i < deltas.length; i++) {
            int delta = deltas[i];
            deltaButtons.add(addRenderableWidget(new PikoButton(x + 8 + i * 28, y + 42, 26, 14, Component.literal(deltaLabel(step(delta))),
                    b -> setAmount(amount() + step(delta)))));
        }
        int[] presets = fluid() ? FLUID_PRESETS : PRESETS;
        for (int i = 0; i < presets.length; i++) {
            int preset = presets[i];
            addRenderableWidget(new PikoButton(x + 182 + i * 24, y + 42, 22, 14, Component.literal(presetLabel(preset)), b -> setAmount(preset)));
        }
        cpuButton = addRenderableWidget(new PikoButton(x + 136, y + 165, 118, 14, cpuLabel(), b -> cycleCpu()));
        cpuButton.setTooltip(Tooltip.create(Component.translatable("gui.piko.craft.plan.cpu.tooltip")));
        launchButton = addRenderableWidget(new PikoButton(x + W - 72, y + H - 23, 64, 16, Component.translatable("gui.piko.craft.plan.launch"), b -> launch()));
        updateButtons();
    }

    @Override
    public boolean isPauseScreen() {
        return false; // le serveur solo doit continuer : il repond au plan et fait avancer la fabrication
    }

    /** Echap : le plan suivant de la file, ou le terminal (le jeu pour un plan du clic molette). */
    @Override
    public void onClose() {
        leave();
    }

    /**
     * Quitte ce plan : le suivant de la file, sinon le terminal ; pour un plan du clic molette ({@link #returningToGame()}), le menu se ferme
     * comme a l'Echap du terminal (le serveur l'apprend, l'ecran se vide).
     */
    private void leave() {
        if (toGame && next.isEmpty() && minecraft.player != null) {
            minecraft.player.closeContainer();
            return;
        }
        minecraft.setScreen(following());
    }

    /** L'ecran qui vient apres celui-ci : le plan suivant de la file, ou le terminal quand elle est vide. */
    private Screen following() {
        if (next.isEmpty()) {
            return parent;
        }
        TerminalTransfer.CraftRequest request = next.getFirst();
        return new CraftPlanScreen(parent, CraftKey.of(request.stack()), request.cases(), next.subList(1, next.size()));
    }

    // --- quantite ---

    private int[] deltas() {
        return fluid() ? FLUID_DELTAS : DELTAS;
    }

    /** Ce qu'un bouton de pas ajoute : son pas, ou son oppose pour un objet quand Maj est tenue (les pas d'un liquide ont deja leurs moins). */
    private int step(int delta) {
        return !fluid() && hasShiftDown() ? -delta : delta;
    }

    /**
     * Le libelle d'un pas : « +16 » (« -16 » avec Maj) ; pour un liquide, un millier s'ecrit « k » (« -1000 » ne tient pas dans les 26 px d'un bouton) :
     * « -1k », « -100 », « +100 », « +1k ».
     */
    private String deltaLabel(int delta) {
        String sign = delta > 0 ? "+" : "-";
        int size = Math.abs(delta);
        return sign + (fluid() && size % 1000 == 0 ? size / 1000 + "k" : Integer.toString(size));
    }

    /** Le libelle d'un raccourci : « 16 » ; pour un liquide, des seaux (1 000 mB), comme l'onglet liquides du terminal : « 1B », « 16B », « 64B ». */
    private String presetLabel(int preset) {
        return fluid() ? PikoGui.shortCount(preset / 1000) + "B" : Integer.toString(preset);
    }

    /** Le calcul d'un texte du champ, borne au maximum du serveur ; le dernier est garde. */
    private AmountExpression.Result evaluate(String text) {
        if (!text.equals(evaluatedText)) {
            evaluated = AmountExpression.evaluate(text, CraftingService.MAX_AMOUNT);
            evaluatedText = text;
        }
        return evaluated;
    }

    /** La quantite saisie (le resultat du calcul, ramene au maximum), 0 si le champ est vide, invalide ou sous 1. */
    private long amount() {
        return evaluate(amountText).value();
    }

    /** Entree : un calcul laisse la place a la quantite qu'il donne (ramenee au maximum) ; un texte invalide reste, a corriger. */
    private void settleCalculation() {
        AmountExpression.Result result = evaluate(amountText);
        if (result.usable() && !amountText.equals(Long.toString(result.value()))) {
            amountBox.setValue(Long.toString(result.value()));
        }
    }

    /**
     * Ce que dit la ligne sous le nom : le resultat d'un calcul (« = 320 »), pourquoi le texte ne se demande pas, ou la borne ; pour un
     * liquide, sinon, la quantite en mB. {@code null} : rien a dire (un nombre seul pour un objet).
     */
    @Nullable
    private Component amountLine() {
        AmountExpression.Result result = evaluate(amountText);
        return switch (result.status()) {
            case INVALID -> Component.translatable("gui.piko.craft.plan.invalid");
            case TOO_SMALL -> Component.translatable("gui.piko.craft.plan.too_small");
            case CAPPED -> Component.translatable("gui.piko.craft.plan.capped", PikoGui.amount(target, result.value()));
            case VALID, EMPTY -> AmountExpression.calculation(amountText) ? Component.translatable("gui.piko.craft.plan.result", PikoGui.amount(target, result.value()))
                    : fluid() ? PikoGui.amount(target, result.value()) : null;
        };
    }

    /** La couleur de cette ligne : grise pour un resultat, violette quand le texte ne se demande pas tel quel. */
    private int amountLineColor() {
        AmountExpression.Status status = evaluate(amountText).status();
        return status == AmountExpression.Status.VALID || status == AmountExpression.Status.EMPTY ? PikoGui.TEXT_DIM : PikoGui.VIOLET;
    }

    private void setAmount(long value) {
        amountBox.setValue(Long.toString(Mth.clamp(value, 1, CraftingService.MAX_AMOUNT)));
    }

    // --- plan ---

    private void compute() {
        long amount = amount();
        if (amount > 0 && !launching && computeCooldown == 0) {
            message = null;
            computeCooldown = CraftRateLimiter.COOLDOWN_TICKS;
            requested = amount;
            sinceRequest = 0;
            PacketDistributor.sendToServer(new CraftPlanRequestPayload(containerId(), target, amount));
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (computeCooldown > 0) {
            computeCooldown--;
        }
        quietTicks = Math.min(quietTicks + 1, AUTO_COMPUTE_TICKS);
        sinceRequest = Math.min(sinceRequest + 1, RETRY_TICKS);
        // la quantite ne bouge plus et son plan manque : on le demande sans attendre un clic sur Calculer
        if (quietTicks >= AUTO_COMPUTE_TICKS && !fresh() && (amount() != requested || sinceRequest >= RETRY_TICKS)) {
            compute();
        }
    }

    /** Un plan du serveur ; celui d'un autre terminal ou d'un autre objet n'est pas pour cet ecran. */
    public void accept(CraftPlanPayload payload) {
        if (payload.containerId() != containerId() || !payload.target().equals(target)) {
            return;
        }
        plan = payload;
        message = null;
        if (chosenCpu != null && payload.cpus().stream().noneMatch(cpu -> cpu.pos().equals(chosenCpu))) {
            chosenCpu = null; // l'unite n'est plus dans le reseau
        }
        scroll = Mth.clamp(scroll, 0, maxScroll());
        // Entree attendait ce plan : il part s'il le peut, sinon il s'affiche comme apres « Calculer ». Dans tous les cas Entree n'attend
        // plus rien : un plan d'une autre quantite desarme aussi le lancement
        boolean launchNow = CraftPlanEnter.launchOnArrival(launchOnPlan, payload.amount(), amount());
        launchOnPlan = 0;
        if (launchNow) {
            launch();
        }
    }

    /** Le plan recu est celui de cet objet et de la quantite que le champ affiche. */
    private boolean fresh() {
        return plan != null && plan.amount() == amount() && plan.target().equals(target);
    }

    private long missing() {
        long total = 0;
        for (CraftPlanPayload.Line line : plan.lines()) {
            total += line.missing();
        }
        return total;
    }

    /**
     * L'unite qui prendrait la tache, comme le serveur la choisira : celle qu'on a designee si elle convient (le mode d'un coeur est alors
     * ignore), sinon, sans designation, le choix automatique d'un joueur. {@code index} vaut -1 si aucune ne convient. Le client rebatit
     * le choix de ce que le plan lui dit des unites : le serveur le refait de toute facon au lancement.
     */
    private CpuSelection.Choice choice() {
        List<CpuSelection.Unit> units = plan.cpus().stream().map(CraftPlanPayload.Cpu::unit).toList();
        if (chosenCpu == null) {
            return CpuSelection.automatic(units, CpuSelection.Requester.PLAYER, plan.memory());
        }
        return CpuSelection.manual(units, indexOf(chosenCpu), plan.memory());
    }

    /** Le rang de l'unite a cette position dans le dernier plan, -1 si elle n'y est pas. */
    private int indexOf(BlockPos pos) {
        for (int i = 0; i < plan.cpus().size(); i++) {
            if (plan.cpus().get(i).pos().equals(pos)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Memoire dont la tache disposerait : celle de l'unite qui la prendrait ; sinon (aucune ne convient) celle de l'unite designee, ou la plus
     * grande des unites en service : le texte dit alors de combien la memoire manque.
     */
    private long availableMemory(CpuSelection.Choice choice) {
        if (choice.index() >= 0) {
            return plan.cpus().get(choice.index()).capacity();
        }
        if (chosenCpu != null) {
            int index = indexOf(chosenCpu);
            return index < 0 ? 0 : plan.cpus().get(index).capacity();
        }
        long best = 0;
        for (CraftPlanPayload.Cpu cpu : plan.cpus()) {
            if (cpu.unit().health().inService()) {
                best = Math.max(best, cpu.capacity());
            }
        }
        return best;
    }

    /** Lancer : plan a jour pour la quantite affichee, complet, assez simple, et une unite qui convient (libre, en service, alimentee, assez grande). */
    private boolean launchable() {
        return !launching && fresh() && !plan.tooComplex() && missing() == 0 && choice().index() >= 0;
    }

    private void launch() {
        if (launchable()) {
            launching = true;
            message = null;
            PacketDistributor.sendToServer(new CraftLaunchPayload(containerId(), target, amount(), Optional.ofNullable(chosenCpu)));
        }
    }

    /**
     * L'issue du lancement : s'il a demarre, le plan suivant de la file ou le terminal ; sinon le message reste sur cet ecran. Un resultat
     * qui arrive alors que cet ecran n'a rien lance est celui d'un plan precedent de la file, quitte par Echap avant la reponse (K2) : il ne
     * fait pas avancer la file et ne s'affiche pas ici.
     */
    public void launched(CraftLaunchResultPayload result) {
        if (result.containerId() != containerId()) {
            return;
        }
        if (!launching) {
            return;
        }
        launching = false;
        if (result.started()) {
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(result.message(), true); // visible une fois au terminal (ou au jeu)
            }
            leave();
        } else {
            message = result.message();
        }
    }

    // --- unite de calcul ---

    /** Automatique, puis chaque unite du dernier plan, puis de nouveau automatique. */
    private void cycleCpu() {
        if (plan == null) {
            return;
        }
        List<BlockPos> options = new ArrayList<>();
        options.add(null);
        plan.cpus().forEach(cpu -> options.add(cpu.pos()));
        int current = Math.max(0, options.indexOf(chosenCpu));
        chosenCpu = options.get((current + 1) % options.size());
    }

    private Component cpuLabel() {
        if (chosenCpu != null && plan != null) {
            for (CraftPlanPayload.Cpu cpu : plan.cpus()) {
                if (cpu.pos().equals(chosenCpu)) {
                    return Component.translatable("gui.piko.craft.plan.cpu", cpu.name());
                }
            }
        }
        return Component.translatable("gui.piko.craft.plan.cpu", Component.translatable("gui.piko.craft.plan.cpu_auto"));
    }

    /** L'unite designee a la main ne peut pas prendre la tache : occupee, hors service, sans energie ou trop petite. */
    private boolean chosenCpuRefused() {
        return chosenCpu != null && plan != null && choice().index() < 0;
    }

    private void updateButtons() {
        computeButton.active = !launching && amount() > 0 && computeCooldown == 0;
        launchButton.active = launchable();
        cpuButton.active = plan != null && !plan.cpus().isEmpty();
        cpuButton.setMessage(cpuLabel());
        cpuButton.accent(chosenCpuRefused() ? PikoGui.TEXT_DIM : PikoGui.ACCENT);
        int[] deltas = deltas();
        for (int i = 0; i < deltaButtons.size(); i++) {
            deltaButtons.get(i).setMessage(Component.literal(deltaLabel(step(deltas[i])))); // « +16 », « -16 » avec Maj
        }
    }

    // --- defilement de la liste ---

    private int maxScroll() {
        return plan == null ? 0 : Math.max(0, plan.lines().size() - ROWS);
    }

    private int thumbHeight() {
        return maxScroll() == 0 ? LIST_H : Math.max(12, LIST_H * ROWS / (ROWS + maxScroll()));
    }

    private boolean inList(double mouseX, double mouseY) {
        return mouseX >= left() + LIST_X && mouseX < left() + TRACK_X + TRACK_W && mouseY >= top() + LIST_Y && mouseY < top() + LIST_Y + LIST_H;
    }

    private void dragTo(double mouseY) {
        int free = LIST_H - thumbHeight();
        if (free > 0) {
            scroll = Mth.clamp((int) Math.round((mouseY - top() - LIST_Y - thumbHeight() / 2.0) / free * maxScroll()), 0, maxScroll());
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (inList(mouseX, mouseY)) {
            scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= left() + TRACK_X && mouseX < left() + TRACK_X + TRACK_W
                && mouseY >= top() + LIST_Y && mouseY < top() + LIST_Y + LIST_H) {
            dragging = true;
            dragTo(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            dragTo(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Entree, ou que soit le focus : « Lancer » si le plan peut partir, sinon « Calculer », puis lancer a l'arrivee du plan
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            settleCalculation(); // le calcul laisse d'abord la place a son resultat
            switch (CraftPlanEnter.of(launchable(), fresh())) {
                case LAUNCH -> launch();
                case REFRESH -> compute();
                case COMPUTE_THEN_LAUNCH -> {
                    launchOnPlan = amount();
                    compute(); // refusee pendant l'attente du serveur : le calcul seul redemande le plan des que le delai est passe
                }
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // --- dessin ---

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        updateButtons();
        cutNotice = null; // le fond le redit, plus bas dans cette image, si la remarque est coupee
        super.render(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        if (mouseX >= x + 36 && mouseX < x + 98 && mouseY >= y + 22 && mouseY < y + 36) {
            // le champ : ce qu'on peut y taper (a la main plutot que par Tooltip : celle d'un champ s'ouvrirait aussi au focus du clavier)
            Component help = Component.translatable(fluid() ? "gui.piko.craft.plan.amount.tooltip.fluid" : "gui.piko.craft.plan.amount.tooltip");
            g.renderTooltip(font, font.split(help, NOTICE_TOOLTIP_W), mouseX, mouseY);
        }
        if (cutNotice != null && mouseX >= noticeX && mouseX < noticeX + NOTICE_W && mouseY >= noticeY && mouseY < noticeY + noticeH) {
            g.renderTooltip(font, font.split(cutNotice, NOTICE_TOOLTIP_W), mouseX, mouseY);
        }
        if (plan != null && inList(mouseX, mouseY) && mouseX < x + TRACK_X) {
            int index = scroll + (mouseY - y - LIST_Y) / ROW_H;
            if (index < plan.lines().size()) {
                CraftKey key = plan.lines().get(index).key();
                if (key instanceof CraftKey.ItemKey) {
                    g.renderTooltip(font, key.icon(), mouseX, mouseY);
                } else {
                    g.renderComponentTooltip(font, PikoGui.tooltip(key), mouseX, mouseY); // un liquide : son nom
                }
            }
        }
    }

    /** Le fond et tout ce qui se dessine sous les boutons : panneau, liste, totaux. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        PikoGui.panel(g, x, y, W, H);
        g.drawCenteredString(font, title, x + W / 2, y + 7, PikoGui.ACCENT);

        PikoGui.slot(g, x + 8, y + 20, PikoGui.ACCENT);
        PikoGui.key(g, target, x + 9, y + 21);
        g.drawString(font, "×", x + 29, y + 26, PikoGui.TEXT_DIM, false);
        PikoGui.field(g, x + 36, y + 22, 62, 14);
        // le nom a droite du champ ; dessous, quand il y a de quoi : le resultat du calcul (« = 320 »), un texte qui ne se demande pas, la
        // borne, ou pour un liquide sa quantite avec son unite et ses milliers groupes. Sans ligne, le nom d'un objet descend au milieu
        Component line = amountLine();
        if (line != null) {
            NovaWidgets.scaledText(g, font, target.name(), x + 104, y + 22, 82, PikoGui.ACCENT, 1f);
            NovaWidgets.scaledText(g, font, line, x + 104, y + 31, 82, amountLineColor(), 1f);
        } else {
            NovaWidgets.scaledText(g, font, target.name(), x + 104, y + 26, 82, PikoGui.ACCENT, 1f);
        }

        boolean fresh = fresh();
        renderList(g, x, y, fresh);
        renderTotals(g, x, y, fresh);
    }

    private void renderList(GuiGraphics g, int x, int y, boolean fresh) {
        int lx = x + LIST_X;
        int ly = y + LIST_Y;
        g.fill(lx - 1, ly - 1, x + TRACK_X + TRACK_W + 1, ly + LIST_H + 1, PikoGui.SLOT);
        List<CraftPlanPayload.Line> lines = plan == null ? List.of() : plan.lines();
        g.enableScissor(lx, ly, lx + LIST_W, ly + LIST_H); // rien ne depasse de la liste
        for (int i = 0; i < ROWS && scroll + i < lines.size(); i++) {
            CraftPlanPayload.Line line = lines.get(scroll + i);
            int ry = ly + i * ROW_H;
            if (i % 2 == 1) {
                g.fill(lx, ry, lx + LIST_W, ry + ROW_H, 0x40000000);
            }
            if (fresh && line.missing() > 0) {
                g.fill(lx, ry, lx + LIST_W, ry + ROW_H, 0x30B07CFF);
            }
            PikoGui.key(g, line.key(), lx + 1, ry + 1);
            // un texte peut passer sur les colonnes vides a sa droite : un liquide s'ecrit « n mB », plus long qu'un nombre
            int stockEnd = line.toCraft() > 0 ? COL_CRAFT : line.missing() > 0 ? COL_MISSING : LIST_W;
            int craftEnd = line.missing() > 0 ? COL_MISSING : LIST_W;
            NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.craft.plan.from_stock", PikoGui.amount(line.key(), line.fromStock())),
                    lx + COL_STOCK, ry + 5, stockEnd - COL_STOCK - 2, fresh && line.fromStock() > 0 ? PikoGui.TEXT : PikoGui.TEXT_DIM, 1f);
            if (line.toCraft() > 0) {
                NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.craft.plan.to_craft", PikoGui.amount(line.key(), line.toCraft())),
                        lx + COL_CRAFT, ry + 5, craftEnd - COL_CRAFT - 2, fresh ? PikoGui.ACCENT : PikoGui.TEXT_DIM, 1f);
            }
            if (line.missing() > 0) {
                NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.craft.plan.missing", PikoGui.amount(line.key(), line.missing())),
                        lx + COL_MISSING, ry + 5, LIST_W - COL_MISSING - 2, fresh ? PikoGui.VIOLET : PikoGui.TEXT_DIM, 1f);
            }
        }
        g.disableScissor();
        // barre de defilement : le curseur n'apparait que s'il y a de quoi defiler
        g.fill(x + TRACK_X, ly, x + TRACK_X + TRACK_W, ly + LIST_H, PikoGui.SLOT);
        if (maxScroll() > 0) {
            int thumb = thumbHeight();
            int thumbY = (LIST_H - thumb) * scroll / maxScroll();
            g.fill(x + TRACK_X, ly + thumbY, x + TRACK_X + TRACK_W, ly + thumbY + thumb, PikoGui.ACCENT);
        }
    }

    private void renderTotals(GuiGraphics g, int x, int y, boolean fresh) {
        int body = fresh ? PikoGui.TEXT : PikoGui.TEXT_DIM;
        CpuSelection.Choice choice = plan == null ? null : choice();
        if (plan != null) {
            long available = availableMemory(choice);
            NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.craft.plan.operations", PikoGui.grouped(plan.operations())), x + 8, y + 156, 118, body, 1f);
            NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.craft.plan.energy", PikoGui.grouped(plan.energy())), x + 130, y + 156, 124, body, 1f);
            NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.craft.plan.memory", PikoGui.grouped(plan.memory()), PikoGui.grouped(available)), x + 8, y + 168, 124,
                    fresh ? (plan.memory() > available ? PikoGui.VIOLET : PikoGui.TEXT) : PikoGui.TEXT_DIM, 1f);
        }
        // une seule ligne sous les totaux : le message du serveur d'abord, puis le plan trop complexe, puis pourquoi aucune unite ne convient,
        // et sinon l'unite qui prendrait la tache
        Component notice = message;
        int color = PikoGui.VIOLET;
        if (notice == null && fresh && plan.tooComplex()) {
            notice = Component.translatable("gui.piko.craft.plan.too_complex");
        } else if (notice == null && choice != null && choice.index() < 0) {
            notice = Component.translatable("gui.piko.craft.plan.no_unit", CpuSelection.explain(choice.refusals(), CpuSelection.Requester.PLAYER));
            color = fresh ? PikoGui.VIOLET : PikoGui.TEXT_DIM;
        } else if (notice == null && choice != null) {
            CraftPlanPayload.Cpu cpu = plan.cpus().get(choice.index());
            notice = Component.translatable(cpu.coprocessors() == 1 ? "gui.piko.craft.plan.unit_info.one" : "gui.piko.craft.plan.unit_info.many",
                    cpu.name(), PikoGui.grouped(cpu.coprocessors()));
            color = fresh ? PikoGui.TEXT : PikoGui.TEXT_DIM;
        }
        if (notice != null) {
            renderNotice(g, notice, x + 8, y + 182, color);
        }
    }

    /**
     * Un texte sous les totaux : deux lignes au plus a taille normale, trois a trois quarts si c'est long (au cran inferieur de la grille de
     * pixels de l'ecran, {@link PikoGui#fitScale} : 0,5 a l'echelle d'interface 2, 2/3 a l'echelle 3). Les lignes qui tiennent dans la
     * hauteur de trois lignes a trois quarts : trois, ou deux a l'echelle 1 ou rien n'est plus petit que 1. Au-dela, la derniere finit par
     * « … » et l'infobulle de la zone ({@link #cutNotice}) montre le texte entier.
     */
    private void renderNotice(GuiGraphics g, Component notice, int x, int y, int color) {
        float scale = font.split(notice, NOTICE_W).size() <= 2 ? 1f : PikoGui.fitScale(0.75f, PikoGui.guiScale());
        int maxLines = scale >= 1 ? 2 : NOTICE_LINES;
        int width = (int) (NOTICE_W / scale);
        List<FormattedText> lines = font.getSplitter().splitLines(notice, width, Style.EMPTY);
        List<FormattedCharSequence> rows = new ArrayList<>();
        for (FormattedText line : PikoGui.firstLines(lines, maxLines, last -> withEllipsis(last, width))) {
            rows.add(Language.getInstance().getVisualOrder(line));
        }
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1f);
        for (int i = 0; i < rows.size(); i++) {
            g.drawString(font, rows.get(i), 0, i * 9, color, false);
        }
        g.pose().popPose();
        if (lines.size() > maxLines) {
            cutNotice = notice;
            noticeX = x;
            noticeY = y;
            noticeH = (int) Math.ceil(rows.size() * 9 * scale);
        }
    }

    /** Cette ligne, raccourcie de la place de « … » (elle tient dans {@code width}), suivie de « … ». */
    private FormattedText withEllipsis(FormattedText line, int width) {
        return FormattedText.composite(font.substrByWidth(line, width - font.width(ELLIPSIS)), FormattedText.of(ELLIPSIS));
    }
}

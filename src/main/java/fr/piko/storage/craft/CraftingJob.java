package fr.piko.storage.craft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.piko.storage.Pattern;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * Une tache de fabrication : sa memoire (les ressources reservees ou deja produites), les operations qui restent a
 * lancer par motif et ce qui est attendu en retour des executants. Elle vit dans l'unite de calcul et se sauvegarde
 * avec elle ; elle ne parle jamais au reseau elle-meme.
 */
public final class CraftingJob {
    public enum State implements StringRepresentable {
        /** La tache avance (ou n'a pas encore ete examinee). */
        RUNNING,
        /** La tache est bloquee ; {@link #reason()} dit pourquoi. */
        WAITING,
        /** La tache est arretee ou terminee : sa memoire retourne au reseau, rien d'autre ne bouge. */
        RESTITUTION;

        public static final Codec<State> CODEC = StringRepresentable.fromEnum(State::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Une ligne {motif, nombre} : la forme sauvegardee des cartes motif -> nombre. */
    private record Step(Pattern pattern, long count) {
        static final Codec<Step> CODEC = RecordCodecBuilder.create(i -> i.group(
                Pattern.CODEC.fieldOf("pattern").forGetter(Step::pattern),
                Codec.LONG.fieldOf("count").forGetter(Step::count)
        ).apply(i, Step::new));
    }

    /**
     * Une ligne {index, budget} : ce que l'etape peut encore prendre de la memoire, par cle. L'index est la place de l'etape dans la
     * liste {@code steps} telle qu'elle est sauvegardee : la ligne ne recopie plus le motif. L'ancien format {motif, budget} (sans
     * index) se lit encore ; il n'est plus ecrit.
     */
    private record BudgetLine(Optional<Integer> index, Optional<Pattern> pattern, List<CraftingMemory.Contents.Entry> amounts) {
        static final Codec<BudgetLine> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.optionalFieldOf("index").forGetter(BudgetLine::index),
                Pattern.CODEC.optionalFieldOf("pattern").forGetter(BudgetLine::pattern),
                CraftingMemory.Contents.Entry.CODEC.listOf().fieldOf("amounts").forGetter(BudgetLine::amounts)
        ).apply(i, BudgetLine::new));

        static BudgetLine of(int index, List<CraftingMemory.Contents.Entry> amounts) {
            return new BudgetLine(Optional.of(index), Optional.empty(), amounts);
        }
    }

    public static final Codec<CraftingJob> CODEC = RecordCodecBuilder.create(i -> i.group(
            CraftKey.CODEC.optionalFieldOf("target").forGetter(job -> Optional.ofNullable(job.target)),
            Codec.LONG.fieldOf("amount").forGetter(job -> job.amount),
            CraftingMemory.Contents.CODEC.fieldOf("memory").forGetter(job -> job.memory.contents()),
            Step.CODEC.listOf().fieldOf("steps").forGetter(job -> job.steps.entrySet().stream()
                    .map(entry -> new Step(entry.getKey(), entry.getValue())).toList()),
            CraftingMemory.Contents.Entry.CODEC.listOf().fieldOf("awaited").forGetter(job -> job.awaited.entrySet().stream()
                    .map(entry -> new CraftingMemory.Contents.Entry(entry.getKey(), entry.getValue())).toList()),
            State.CODEC.fieldOf("state").forGetter(job -> job.state),
            Codec.LONG.fieldOf("done_ops").forGetter(job -> job.doneOps),
            Codec.LONG.fieldOf("total_ops").forGetter(job -> job.totalOps),
            UUIDUtil.CODEC.optionalFieldOf("launcher").forGetter(job -> Optional.ofNullable(job.launcher)),
            Codec.LONG.fieldOf("start_tick").forGetter(job -> job.startTick),
            // absent d'une tache de la phase 1 : le budget de chaque etape est alors ses entrees exactes fois ses operations restantes
            BudgetLine.CODEC.listOf().optionalFieldOf("budgets").forGetter(job -> Optional.of(job.budgetLines())),
            // absent d'une tache d'avant le mainteneur de stock, ou illisible : un neuf est tire, la tache continue sans rien perdre
            UUIDUtil.CODEC.lenientOptionalFieldOf("id").forGetter(job -> Optional.of(job.id))
    ).apply(i, CraftingJob::decoded));

    // tire au hasard a la creation, garde par le codec, et par la restitution : le mainteneur de stock retrouve sa tache par lui
    private final UUID id;
    @Nullable
    private final CraftKey target;
    private final long amount;
    private final CraftingMemory memory;
    // operations restantes par motif, dans l'ordre du plan ; jamais de compteur a 0
    private final Map<Pattern, Long> steps = new LinkedHashMap<>();
    // ce que chaque etape peut encore prendre de la memoire, par cle, pour toutes ses operations restantes : une entree par etape
    private final Map<Pattern, Map<CraftKey, Long>> budgets = new LinkedHashMap<>();
    // ressources que les executants doivent encore rendre ; jamais de compteur a 0
    private final Map<CraftKey, Long> awaited = new LinkedHashMap<>();
    @Nullable
    private final UUID launcher;
    private final long startTick;
    private State state = State.RUNNING;
    // pas sauvegardee : l'unite la recalcule a chaque passage
    @Nullable
    private Component reason;
    // pas sauvegardee non plus : vrai quand la raison dit ce que la tache attend de ses executants (« 4 x Poudre de fer »)
    private boolean awaitingReturn;
    private long doneOps;
    private long totalOps;

    /**
     * @param memory ressources reservees ; la tache en devient proprietaire (l'appelant ne la modifie plus)
     * @param steps  operations par motif ; copiees dans l'ordre, les valeurs <= 0 sont ignorees
     */
    public CraftingJob(CraftKey target, long amount, CraftingMemory memory, Map<Pattern, Long> steps, @Nullable UUID launcher, long startTick) {
        this(target, amount, memory, steps, Map.of(), launcher, startTick);
    }

    /**
     * @param budgets ce que chaque etape peut prendre de la memoire pour toutes ses operations ({@link CraftPlan#consumption()}) ; une
     *                etape qui n'y figure pas a pour budget ses entrees exactes fois ses operations, comme avant la substitution
     */
    public CraftingJob(CraftKey target, long amount, CraftingMemory memory, Map<Pattern, Long> steps,
                       Map<Pattern, Map<CraftKey, Long>> budgets, @Nullable UUID launcher, long startTick) {
        this(target, amount, memory, launcher, startTick, UUID.randomUUID());
        copySteps(steps);
        for (long count : this.steps.values()) {
            totalOps = saturatingAdd(totalOps, count);
        }
        budgets.forEach(this::setBudget);
        fillDefaultBudgets();
    }

    private CraftingJob(@Nullable CraftKey target, long amount, CraftingMemory memory, @Nullable UUID launcher, long startTick, UUID id) {
        this.id = id;
        this.target = target;
        this.amount = amount;
        this.memory = memory;
        this.launcher = launcher;
        this.startTick = startTick;
    }

    /**
     * Tache sans cible, deja en restitution : elle ne fait que rendre cette memoire au reseau. Elle garde l'identifiant de la tache
     * dont elle vient ({@code id}) : le mainteneur de stock qui la cherchait la retrouve, et la voit finie. Une memoire sans tache
     * d'origine (rendue par un objet) en recoit un tire au hasard.
     */
    public static CraftingJob restitution(CraftingMemory memory, UUID id) {
        CraftingJob job = new CraftingJob(null, 0, memory, null, 0, id);
        job.state = State.RESTITUTION;
        return job;
    }

    /**
     * Lit une tache sauvegardee sans jamais perdre ce qu'elle a reserve. Si elle ne se lit pas en entier (motif ou objet
     * d'un mod absent, version plus recente...), elle ne peut plus continuer : seule sa memoire est reprise, dans une tache
     * de restitution, avec ce qui s'en lit. {@code null} si meme la memoire est illisible. Chaque erreur est signalee a
     * {@code onError}. Un resultat partiel de la tache entiere n'est jamais repris : il aurait perdu des etapes sans le dire.
     */
    @Nullable
    public static <T> CraftingJob decodeOrRestitution(DynamicOps<T> ops, T tag, Consumer<String> onError) {
        DataResult<CraftingJob> whole = CODEC.parse(ops, tag);
        if (whole.result().isPresent()) {
            return whole.result().get();
        }
        whole.error().ifPresent(error -> onError.accept("Tache de fabrication illisible, sa memoire est rendue au reseau : " + error.message()));
        // l'identifiant se lit a part, dans le tag brut : la tache entiere ne se lit plus, mais son identifiant, lui, se lit peut-etre
        UUID id = ops.get(tag, "id").flatMap(raw -> UUIDUtil.CODEC.parse(ops, raw)).result().orElseGet(UUID::randomUUID);
        return ops.get(tag, "memory").flatMap(memory -> CraftingMemory.Contents.CODEC.parse(ops, memory))
                .resultOrPartial(onError)
                .map(contents -> restitution(CraftingMemory.of(contents), id))
                .orElse(null);
    }

    /**
     * Ecrit une tache sans jamais perdre ce qu'elle a reserve. Si elle ne s'encode pas en entier (un motif ou un objet que son
     * codec refuse), seule sa memoire est ecrite, dans une tache de restitution, comme {@link #decodeOrRestitution} la
     * relirait. {@code null} si meme la memoire ne s'encode pas : rien n'est ecrit et {@code onError} recoit les deux echecs, le
     * second disant que la memoire est perdue. La tache n'est pas modifiee.
     */
    @Nullable
    public static <T> T encodeOrRestitution(DynamicOps<T> ops, CraftingJob job, Consumer<String> onError) {
        DataResult<T> whole = CODEC.encodeStart(ops, job);
        if (whole.result().isPresent()) {
            return whole.result().get();
        }
        whole.error().ifPresent(error -> onError.accept("Tache de fabrication non ecrite, sa memoire est ecrite seule, en restitution : " + error.message()));
        DataResult<T> memoryOnly = CODEC.encodeStart(ops, restitution(job.memory(), job.id()));
        if (memoryOnly.result().isPresent()) {
            return memoryOnly.result().get();
        }
        memoryOnly.error().ifPresent(error -> onError.accept("MEMOIRE DE TACHE PERDUE : meme la memoire ne s'ecrit pas : " + error.message()));
        return null;
    }

    // lecture du NBT : une valeur incoherente (compteur <= 0) est ecartee plutot que de casser le chargement
    private static CraftingJob decoded(Optional<CraftKey> target, long amount, CraftingMemory.Contents memory, List<Step> steps,
                                       List<CraftingMemory.Contents.Entry> awaited, State state, long doneOps, long totalOps,
                                       Optional<UUID> launcher, long startTick, Optional<List<BudgetLine>> budgets, Optional<UUID> id) {
        CraftingJob job = new CraftingJob(target.orElse(null), amount, CraftingMemory.of(memory), launcher.orElse(null), startTick,
                id.orElseGet(UUID::randomUUID));
        for (Step step : steps) {
            if (step.count() > 0) {
                job.steps.merge(step.pattern(), step.count(), CraftingJob::saturatingAdd);
            }
        }
        for (CraftingMemory.Contents.Entry entry : awaited) {
            if (entry.amount() > 0) {
                job.awaited.merge(entry.key(), entry.amount(), CraftingJob::saturatingAdd);
            }
        }
        for (BudgetLine line : budgets.orElse(List.of())) {
            Pattern step = line.index().isPresent() ? stepAt(steps, line.index().get()) : line.pattern().orElse(null);
            if (step == null) {
                continue; // un index hors de la liste, ou une ligne sans index ni motif : ecartee
            }
            Map<CraftKey, Long> amounts = new LinkedHashMap<>();
            for (CraftingMemory.Contents.Entry entry : line.amounts()) {
                // les montants <= 0 sont ecartes AVANT la fusion : fusionnes d'abord, un montant negatif annulerait un positif
                if (entry.amount() > 0) {
                    amounts.merge(entry.key(), entry.amount(), CraftingJob::saturatingAdd);
                }
            }
            job.setBudget(step, amounts);
        }
        job.fillDefaultBudgets();
        job.state = state;
        job.doneOps = Math.max(0, doneOps);
        job.totalOps = Math.max(0, totalOps);
        return job;
    }

    // le motif de la ligne d'etapes lue a cette place (avant l'ecart des comptes <= 0, comme a l'ecriture) ; null hors de la liste
    @Nullable
    private static Pattern stepAt(List<Step> steps, int index) {
        return index >= 0 && index < steps.size() ? steps.get(index).pattern() : null;
    }

    private void copySteps(Map<Pattern, Long> source) {
        for (Map.Entry<Pattern, Long> entry : source.entrySet()) {
            if (entry.getValue() > 0) {
                steps.merge(entry.getKey(), entry.getValue(), CraftingJob::saturatingAdd);
            }
        }
    }

    // le budget d'une etape qui est encore a lancer ; les valeurs <= 0 sont ecartees
    private void setBudget(Pattern step, Map<CraftKey, Long> amounts) {
        if (!steps.containsKey(step)) {
            return;
        }
        Map<CraftKey, Long> kept = new LinkedHashMap<>();
        amounts.forEach((key, amount) -> {
            if (amount > 0) {
                kept.merge(key, amount, CraftingJob::saturatingAdd);
            }
        });
        budgets.put(step, kept);
    }

    // une etape sans budget (tache de la phase 1, ou etape que le plan ne decrit pas) : ses entrees exactes fois ses operations restantes
    private void fillDefaultBudgets() {
        for (Map.Entry<Pattern, Long> step : steps.entrySet()) {
            if (!budgets.containsKey(step.getKey())) {
                Map<CraftKey, Long> exact = new LinkedHashMap<>();
                step.getKey().inputs().forEach((key, amount) -> {
                    if (amount > 0) {
                        exact.put(key, saturatingMultiply(amount, step.getValue()));
                    }
                });
                budgets.put(step.getKey(), exact);
            }
        }
    }

    // les lignes de budget, chacune a l'index de son etape dans la liste des etapes que le codec ecrit (l'ordre de steps)
    private List<BudgetLine> budgetLines() {
        Map<Pattern, Integer> positions = new HashMap<>();
        for (Pattern step : steps.keySet()) {
            positions.put(step, positions.size());
        }
        List<BudgetLine> lines = new ArrayList<>();
        budgets.forEach((pattern, amounts) -> {
            Integer index = positions.get(pattern);
            if (index != null) {
                lines.add(BudgetLine.of(index, amounts.entrySet().stream()
                        .map(entry -> new CraftingMemory.Contents.Entry(entry.getKey(), entry.getValue())).toList()));
            }
        });
        return lines;
    }

    // les deux facteurs sont strictement positifs
    private static long saturatingMultiply(long a, long b) {
        return a > Long.MAX_VALUE / b ? Long.MAX_VALUE : a * b;
    }

    private static long saturatingAdd(long a, long b) {
        return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
    }

    /**
     * Offre une ressource a la tache. Elle prend au plus ce qui est attendu, le met en memoire et le decompte des attendus ;
     * en simulation, elle dit seulement combien elle prendrait. Renvoie la quantite prise (0 en restitution : une tache
     * arretee n'attend plus rien).
     */
    public long accept(CraftKey key, long amount, boolean simulate) {
        if (state == State.RESTITUTION || amount <= 0) {
            return 0;
        }
        long expected = awaited.getOrDefault(key, 0L);
        long taken = Math.min(expected, amount);
        if (taken <= 0) {
            return 0;
        }
        if (!simulate) {
            memory.add(key, taken);
            if (taken == expected) {
                awaited.remove(key);
            } else {
                awaited.put(key, expected - taken);
            }
        }
        return taken;
    }

    /**
     * Une operation de ce motif est partie chez un executant : une de moins a lancer, ses sorties deviennent attendues.
     * L'appelant a deja retire les entrees de la memoire. Sans effet si le motif n'est plus a lancer.
     */
    public void dispatched(Pattern pattern) {
        long left = steps.getOrDefault(pattern, 0L);
        if (left <= 0) {
            return;
        }
        if (left == 1) {
            steps.remove(pattern);
            budgets.remove(pattern);
        } else {
            steps.put(pattern, left - 1);
        }
        pattern.outputs().forEach((key, count) -> awaited.merge(key, count, CraftingJob::saturatingAdd));
        doneOps = saturatingAdd(doneOps, 1);
        awaitingReturn = false;
    }

    /**
     * Terminee : plus aucune etape a lancer et la cible demandee est en memoire. Des sorties secondaires encore attendues (une sortie
     * « a chance » qui ne tombe pas) ne la retiennent pas, comme dans AE2 : {@link #dropAwaited} les oublie a la fin, et ce qui revient
     * ensuite n'est plus intercepte, donc va au stockage. Une tache arretee ne l'est jamais.
     */
    public boolean finished() {
        return target != null && state != State.RESTITUTION && steps.isEmpty() && memory.get(target) >= amount;
    }

    /**
     * Oublie ce que les executants doivent encore rendre et le rend a l'appelant (pour le journal). La tache n'intercepte plus rien :
     * ce qui revient ensuite va au stockage comme pour n'importe quel objet. La memoire et les etapes ne changent pas.
     */
    public Map<CraftKey, Long> dropAwaited() {
        Map<CraftKey, Long> dropped = new LinkedHashMap<>(awaited);
        awaited.clear();
        return dropped;
    }

    /** Arrete la tache : plus rien a lancer ni a attendre, la memoire reste et passe en restitution. */
    public void stop() {
        steps.clear();
        budgets.clear();
        awaited.clear();
        reason = null;
        awaitingReturn = false;
        state = State.RESTITUTION;
    }

    /** Bloque la tache pour cette raison ; {@code null} la remet en marche. Sans effet en restitution. */
    public void waiting(@Nullable Component reason) {
        if (state == State.RESTITUTION) {
            return;
        }
        this.reason = reason;
        awaitingReturn = false;
        state = reason == null ? State.RUNNING : State.WAITING;
    }

    /**
     * La tache n'a plus rien a lancer pour l'instant et attend ce que ses executants doivent rendre : comme {@link #waiting}, l'etat
     * est {@link State#WAITING} et la raison vaut {@code what} (« 4 x Poudre de fer »), et {@link #awaitingReturn()} passe a vrai.
     * Sans effet en restitution.
     */
    public void awaiting(Component what) {
        if (state == State.RESTITUTION) {
            return;
        }
        reason = what;
        awaitingReturn = true;
        state = State.WAITING;
    }

    /**
     * Vrai si la raison de l'attente est ce que les executants doivent rendre ({@link #awaiting}). Transitoire, comme la raison :
     * remis a faux par {@link #waiting}, {@link #stop} et chaque lancement ; jamais sauvegarde.
     */
    public boolean awaitingReturn() {
        return awaitingReturn;
    }

    /** L'identifiant de la tache, qui ne change pas : il est sauvegarde avec elle, et une restitution la garde. */
    public UUID id() {
        return id;
    }

    /** Ce que la tache fabrique ; {@code null} pour une tache de restitution. */
    @Nullable
    public CraftKey target() {
        return target;
    }

    public long amount() {
        return amount;
    }

    public CraftingMemory memory() {
        return memory;
    }

    /** Vue non modifiable et en direct des operations restantes : la copier avant d'iterer en lancant des operations. */
    public Map<Pattern, Long> steps() {
        return Collections.unmodifiableMap(steps);
    }

    /**
     * Ce que cette etape peut encore prendre de la memoire, par cle, pour toutes ses operations restantes (vue non modifiable et
     * en direct ; vide pour une etape qui n'est plus a lancer). Une operation ne tire que de la memoire dans cette borne : un
     * objet que le plan a donne a une autre etape n'est jamais pris, meme s'il est en memoire.
     */
    public Map<CraftKey, Long> budget(Pattern step) {
        return Collections.unmodifiableMap(budgets.getOrDefault(step, Map.of()));
    }

    /**
     * Une operation de cette etape a sorti {@code taken} de la memoire pour de bon : le budget baisse d'autant, par cle, sans
     * passer sous 0. Sans effet pour une etape qui n'est plus a lancer.
     */
    public void spend(Pattern step, Map<CraftKey, Long> taken) {
        Map<CraftKey, Long> budget = budgets.get(step);
        if (budget == null) {
            return;
        }
        taken.forEach((key, amount) -> {
            if (amount > 0) {
                long left = budget.getOrDefault(key, 0L) - amount;
                if (left > 0) {
                    budget.put(key, left);
                } else {
                    budget.remove(key);
                }
            }
        });
    }

    /** Vue non modifiable et en direct de ce qui est attendu des executants, en unites de la cle (mB pour un liquide). */
    public Map<CraftKey, Long> awaited() {
        return Collections.unmodifiableMap(awaited);
    }

    public State state() {
        return state;
    }

    /** Pourquoi la tache est en attente ; {@code null} sinon, et juste apres un chargement. */
    @Nullable
    public Component reason() {
        return reason;
    }

    public long doneOps() {
        return doneOps;
    }

    public long totalOps() {
        return totalOps;
    }

    @Nullable
    public UUID launcher() {
        return launcher;
    }

    public long startTick() {
        return startTick;
    }
}

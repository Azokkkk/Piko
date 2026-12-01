package fr.piko.storage.craft;

import fr.piko.storage.Pattern;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;

/**
 * Planificateur de fabrication : classe pure, sans {@code Level}.
 * Pour chaque besoin, le stock d'abord, puis les motifs de la cle par priorite decroissante, avec une recette de secours.
 * La cle demandee n'est jamais prise dans le stock : on la fabrique toujours.
 * Une entree d'un motif peut avoir des alternatives : l'objet du motif d'abord, puis la plus abondante, puis on le fabrique.
 * Les sorties secondaires d'un motif vont au surplus du plan : elles servent ensuite comme n'importe quel autre stock.
 * Le calcul est borne (profondeur, nombre de besoins examines) et sature a {@link #CAP}.
 * Une instance sert a un seul calcul.
 */
public final class CraftPlanner {
    public static final int MAX_DEPTH = 16;
    public static final int MAX_NODES = 20_000;
    /** Plafond de toute quantite : une somme ou un produit sature ici, sans jamais deborder. */
    public static final long CAP = Long.MAX_VALUE / 2;
    /** mB d'un seau : ce que couvre un seau plein mis a la place d'une case a liquide. */
    public static final long BUCKET = 1_000;

    /**
     * Ce qu'une unite de {@code alternative} couvre de l'entree {@code input} : un objet a la place d'un liquide est un seau plein, qui en
     * couvre 1 000 mB (un motif ne propose pas d'autre objet pour un liquide) ; toute autre alternative remplace l'entree une pour une.
     */
    public static long coverage(CraftKey input, CraftKey alternative) {
        return input instanceof CraftKey.FluidKey && alternative instanceof CraftKey.ItemKey ? BUCKET : 1;
    }

    /**
     * Un motif propose au planificateur, avec la priorite de son porteur (la plus haute passe en premier).
     * {@code alternatives} donne, pour une entree du motif, les cles qui peuvent la remplacer (dans l'ordre de preference a egalite).
     */
    public record Candidate(Pattern pattern, int priority, Map<CraftKey, List<CraftKey>> alternatives) {
        /** Motif sans substitution. */
        public Candidate(Pattern pattern, int priority) {
            this(pattern, priority, Map.of());
        }
    }

    /** Motif prepare une fois par calcul : {@code inputs()} reconstruit sa table a chaque appel. */
    private record Recipe(Pattern pattern, Map<CraftKey, Long> inputs, long primaryCount, List<Map.Entry<CraftKey, Long>> secondary,
                          Map<CraftKey, List<CraftKey>> alternatives) {}

    /** Totaux modifiables d'une cle. */
    private static final class Tally {
        long fromStock;
        long crafted;
        long missing;

        Tally copy() {
            Tally copy = new Tally();
            copy.fromStock = fromStock;
            copy.crafted = crafted;
            copy.missing = missing;
            return copy;
        }
    }

    /**
     * Ce que le plan a decide jusqu'ici. Un essai de recette de secours travaille sur une copie.
     * Le stock du reseau n'y est pas recopie : ce qui en est pris se lit dans {@code totals}, ce qui reste se deduit.
     */
    private static final class State {
        final Map<Pattern, Long> steps;
        // par motif, ce que ses operations consomment d'apres le plan (son budget a l'execution) ; revient en arriere avec l'etat
        final Map<Pattern, Map<CraftKey, Long>> consumption;
        final Map<CraftKey, Tally> totals;
        final Map<CraftKey, Long> missing;
        // sorties produites par le plan et pas encore consommees (surplus de la sortie principale, autres sorties)
        final Map<CraftKey, Long> surplus;
        // nombre de manques enregistres : seul moyen sur de savoir si un essai en a ajoute, meme quand les quantites saturent
        long missingCount;

        State() {
            steps = new LinkedHashMap<>();
            consumption = new LinkedHashMap<>();
            totals = new LinkedHashMap<>();
            missing = new LinkedHashMap<>();
            surplus = new HashMap<>();
        }

        private State(State other) {
            steps = new LinkedHashMap<>(other.steps);
            consumption = new LinkedHashMap<>();
            for (Map.Entry<Pattern, Map<CraftKey, Long>> entry : other.consumption.entrySet()) {
                consumption.put(entry.getKey(), new LinkedHashMap<>(entry.getValue()));
            }
            totals = new LinkedHashMap<>();
            for (Map.Entry<CraftKey, Tally> entry : other.totals.entrySet()) {
                totals.put(entry.getKey(), entry.getValue().copy());
            }
            missing = new LinkedHashMap<>(other.missing);
            surplus = new HashMap<>(other.surplus);
            missingCount = other.missingCount;
        }

        State copy() {
            return new State(this);
        }

        Tally tally(CraftKey key) {
            return totals.computeIfAbsent(key, k -> new Tally());
        }
    }

    // stock du reseau, en lecture seule : ce qui en est pris se lit dans l'etat, jamais ici
    private final Map<CraftKey, Long> stock;
    private final Map<CraftKey, List<Recipe>> recipes = new HashMap<>();
    private final CraftKey target;
    // cles en cours de fabrication dans la branche courante : une cle deja presente est une boucle
    private final Set<CraftKey> branch = new HashSet<>();
    private State state = new State();
    // jamais restaure par un essai de secours : il borne aussi les essais
    private int nodes;
    private boolean tooComplex;

    private CraftPlanner(Map<CraftKey, Long> stock, List<Candidate> candidates, CraftKey target) {
        this.stock = stock;
        this.target = target;
        // tri stable par priorite decroissante : a egalite, l'ordre de la liste decide
        List<Candidate> sorted = new ArrayList<>(candidates);
        sorted.sort(Comparator.comparingInt(Candidate::priority).reversed());
        // deux processeurs peuvent porter le meme motif : seul le premier compte
        Set<Pattern> seen = new HashSet<>();
        for (Candidate candidate : sorted) {
            Pattern pattern = candidate.pattern();
            if (!seen.add(pattern)) {
                continue;
            }
            Map<CraftKey, Long> outputs = pattern.outputs();
            if (outputs.isEmpty()) {
                continue;
            }
            List<Map.Entry<CraftKey, Long>> entries = new ArrayList<>(outputs.entrySet());
            Map.Entry<CraftKey, Long> primary = entries.get(0);
            if (primary.getValue() <= 0) {
                continue; // un motif qui ne produit rien ne sert a personne
            }
            List<Map.Entry<CraftKey, Long>> secondary = List.copyOf(entries.subList(1, entries.size()));
            recipes.computeIfAbsent(primary.getKey(), k -> new ArrayList<>())
                    .add(new Recipe(pattern, pattern.inputs(), primary.getValue(), secondary, candidate.alternatives()));
        }
    }

    /**
     * Plan pour {@code amount} exemplaires de {@code target}, avec le stock et les motifs du reseau.
     * Les quantites au-dela de {@link #CAP} sont ramenees a {@link #CAP} ; une quantite nulle ou negative donne un plan vide.
     */
    public static CraftPlan plan(Map<CraftKey, Long> stock, List<Candidate> candidates, CraftKey target, long amount) {
        return new CraftPlanner(stock, candidates, target).run(Math.min(amount, CAP));
    }

    private CraftPlan run(long amount) {
        CraftPlan.Node root = amount > 0 ? need(target, amount, 0) : null;
        if (root == null) {
            root = new CraftPlan.Node(target, Math.max(amount, 0), 0, 0, 0, null, 0, List.of());
        }
        State result = state;
        Map<CraftKey, CraftPlan.KeyTotal> totals = new LinkedHashMap<>();
        long memory = 0;
        for (Map.Entry<CraftKey, Tally> entry : result.totals.entrySet()) {
            Tally tally = entry.getValue();
            totals.put(entry.getKey(), new CraftPlan.KeyTotal(tally.fromStock, tally.crafted, tally.missing));
            memory = satAdd(memory, entry.getKey().units(satAdd(tally.fromStock, tally.crafted)));
        }
        long operations = 0;
        long energy = 0;
        for (Map.Entry<Pattern, Long> step : result.steps.entrySet()) {
            operations = satAdd(operations, step.getValue());
            energy = satAdd(energy, satMul(step.getValue(), Math.max(0, step.getKey().energyPerOperation())));
        }
        return new CraftPlan(root, totals, result.steps, result.consumption, operations, energy, memory, result.missing, tooComplex);
    }

    /**
     * Examine un besoin et rend son noeud, ou {@code null} si la borne de noeuds vient de couper le calcul.
     * Le champ {@code state} peut etre remplace pendant l'appel (recette de secours) : ne jamais le garder en local.
     */
    @Nullable
    private CraftPlan.Node need(CraftKey key, long amount, int depth) {
        if (!countNode()) {
            return null;
        }
        // la cle demandee n'est jamais prise dans le stock ; tout autre besoin prend d'abord le surplus du plan, puis le stock
        long fromPlan = key.equals(target) ? 0 : takeFromStock(key, amount);
        long rest = amount - fromPlan;
        if (rest <= 0) {
            return new CraftPlan.Node(key, amount, fromPlan, 0, 0, null, 0, List.of());
        }
        List<Recipe> candidates = recipes.getOrDefault(key, List.of());
        // pas de motif, boucle (cle deja en cours dans la branche) ou trop profond : le reste manque
        if (candidates.isEmpty() || branch.contains(key) || depth > MAX_DEPTH) {
            return missing(key, amount, fromPlan, rest);
        }
        branch.add(key);
        try {
            if (candidates.size() == 1) {
                return craft(key, amount, fromPlan, rest, candidates.get(0), depth);
            }
            return craftWithFallback(key, amount, fromPlan, rest, candidates, depth);
        } finally {
            branch.remove(key);
        }
    }

    /** Prend jusqu'a {@code amount} : le surplus du plan d'abord (deja compte dans les sorties), puis le stock du reseau. */
    private long takeFromStock(CraftKey key, long amount) {
        State st = state;
        long fromSurplus = Math.min(amount, st.surplus.getOrDefault(key, 0L));
        if (fromSurplus > 0) {
            long left = st.surplus.get(key) - fromSurplus;
            if (left > 0) {
                st.surplus.put(key, left);
            } else {
                st.surplus.remove(key);
            }
        }
        long wanted = amount - fromSurplus;
        long fromStock = 0;
        if (wanted > 0) {
            fromStock = Math.min(wanted, stockLeft(st, key));
            if (fromStock > 0) {
                Tally tally = st.tally(key);
                tally.fromStock = satAdd(tally.fromStock, fromStock);
            }
        }
        return fromSurplus + fromStock;
    }

    /** Ce qui reste du stock du reseau pour cette cle, une fois retire ce que le plan en a deja pris. */
    private long stockLeft(State st, CraftKey key) {
        Tally tally = st.totals.get(key);
        return Math.max(0, stock.getOrDefault(key, 0L) - (tally == null ? 0 : tally.fromStock));
    }

    /** Ce que le plan peut encore prendre de cette cle : son surplus et le stock du reseau. */
    private long available(CraftKey key) {
        State st = state;
        return satAdd(st.surplus.getOrDefault(key, 0L), stockLeft(st, key));
    }

    /** Compte un noeud de l'arbre. Vrai si la borne n'est pas atteinte ; sinon le calcul est coupe et le plan reste partiel. */
    private boolean countNode() {
        if (tooComplex || ++nodes > MAX_NODES) {
            tooComplex = true;
            return false;
        }
        return true;
    }

    private CraftPlan.Node missing(CraftKey key, long amount, long fromPlan, long rest) {
        State st = state;
        st.missing.merge(key, rest, CraftPlanner::satAdd);
        Tally tally = st.tally(key);
        tally.missing = satAdd(tally.missing, rest);
        st.missingCount++;
        return new CraftPlan.Node(key, amount, fromPlan, 0, rest, null, 0, List.of());
    }

    /**
     * Essaie chaque motif sur une copie de l'etat et garde le premier qui n'ajoute aucun manque.
     * Si tous en ajoutent, garde l'etat du meilleur (le premier). Si la borne de noeuds coupe un essai, on garde cet essai.
     */
    private CraftPlan.Node craftWithFallback(CraftKey key, long amount, long fromPlan, long rest, List<Recipe> candidates, int depth) {
        State base = state;
        State bestState = null;
        CraftPlan.Node bestNode = null;
        for (Recipe recipe : candidates) {
            state = base.copy();
            CraftPlan.Node node = craft(key, amount, fromPlan, rest, recipe, depth);
            State attempt = state; // un essai interne a pu remplacer l'etat de la copie
            if (attempt.missingCount == base.missingCount || tooComplex) {
                return node; // l'etat de l'essai est deja en place
            }
            if (bestState == null) {
                bestState = attempt;
                bestNode = node;
            }
        }
        state = bestState;
        return bestNode;
    }

    /** Fabrique {@code rest} de {@code key} avec ce motif : resout les ingredients, puis enregistre l'etape et ses sorties. */
    private CraftPlan.Node craft(CraftKey key, long amount, long fromPlan, long rest, Recipe recipe, int depth) {
        long ops = Math.ceilDiv(rest, recipe.primaryCount());
        List<CraftPlan.Node> children = new ArrayList<>();
        // ce que ce motif consomme pour ces operations : ecrit dans l'etat une fois les ingredients resolus (ils peuvent le remplacer)
        Map<CraftKey, Long> consumed = new LinkedHashMap<>();
        for (Map.Entry<CraftKey, Long> input : recipe.inputs().entrySet()) {
            long needed = satMul(input.getValue(), ops);
            if (needed <= 0) {
                continue;
            }
            List<CraftKey> alternatives = recipe.alternatives().get(input.getKey());
            if (alternatives == null || alternatives.isEmpty()) {
                consumed.merge(input.getKey(), needed, CraftPlanner::satAdd);
                CraftPlan.Node child = need(input.getKey(), needed, depth + 1);
                if (child != null) {
                    children.add(child);
                }
            } else {
                substitute(input.getKey(), needed, alternatives, depth + 1, children, consumed);
            }
            if (tooComplex) {
                break;
            }
        }
        State st = state; // apres les ingredients : leur resolution a pu remplacer l'etat
        st.steps.merge(recipe.pattern(), ops, CraftPlanner::satAdd);
        Map<CraftKey, Long> budget = st.consumption.computeIfAbsent(recipe.pattern(), p -> new LinkedHashMap<>());
        consumed.forEach((consumedKey, consumedAmount) -> budget.merge(consumedKey, consumedAmount, CraftPlanner::satAdd));
        long produced = satMul(ops, recipe.primaryCount());
        Tally tally = st.tally(key);
        tally.crafted = satAdd(tally.crafted, produced);
        // le besoin consomme `rest` ; le reste de la sortie principale va au stock du plan
        addSurplus(st, key, produced - rest);
        for (Map.Entry<CraftKey, Long> output : recipe.secondary()) {
            long made = satMul(ops, output.getValue());
            Tally other = st.tally(output.getKey());
            other.crafted = satAdd(other.crafted, made);
            addSurplus(st, output.getKey(), made);
        }
        return new CraftPlan.Node(key, amount, fromPlan, rest, 0, recipe.pattern(), ops, children);
    }

    /**
     * Couvre {@code needed} de {@code key} quand le motif accepte des alternatives, et ajoute un noeud par cle prise :
     * l'objet du motif d'abord (surplus puis stock), puis les alternatives, la plus abondante en premier (a egalite, l'ordre de la liste),
     * et enfin la fabrication de l'objet du motif pour ce qui reste (ou son manque).
     * Une case a liquide ({@code key} un liquide, ses alternatives des seaux pleins) se couvre par seaux entiers : le liquide du stock se
     * prend par 1 000 mB, et chaque seau en couvre 1 000 ({@link #coverage}) ; ce qui reste se fabrique, ou manque, en mB.
     * Comme partout, la cle demandee n'est jamais prise dans le stock : ni comme entree exacte, ni comme alternative.
     * Les noeuds sont comptes comme ceux de {@link #need} ; {@code depth} est la profondeur de l'entree.
     * {@code consumed} recoit ce que le motif consomme : l'objet exact pris, chaque alternative prise (en unites de l'alternative), et le
     * reste sous la cle du motif.
     */
    private void substitute(CraftKey key, long needed, List<CraftKey> alternatives, int depth, List<CraftPlan.Node> children,
                            Map<CraftKey, Long> consumed) {
        long step = 1; // le liquide d'une case a liquide se prend par seaux entiers : une case en demande 1 000 mB, jamais moins
        for (CraftKey alternative : alternatives) {
            step = Math.max(step, coverage(key, alternative));
        }
        long rest = needed;
        long exact = key.equals(target) ? 0 : Math.min(rest, available(key)) / step * step;
        if (exact > 0) {
            if (!countNode()) {
                return;
            }
            long taken = takeAsNode(key, exact, children);
            addConsumed(consumed, key, taken);
            rest -= taken;
        }
        if (rest > 0) {
            for (CraftKey alternative : mostAbundantFirst(key, alternatives)) {
                long per = coverage(key, alternative);
                if (rest < per) {
                    continue;
                }
                if (!countNode()) {
                    return;
                }
                long taken = takeAsNode(alternative, rest / per, children);
                addConsumed(consumed, alternative, taken);
                rest -= taken * per;
                if (rest <= 0) {
                    break;
                }
            }
        }
        if (rest > 0) {
            addConsumed(consumed, key, rest); // le reste est fabrique, ou manque : dans les deux cas sous la cle du motif
            CraftPlan.Node child = need(key, rest, depth); // fabriquer l'objet du motif, ou manque
            if (child != null) {
                children.add(child);
            }
        }
    }

    private static void addConsumed(Map<CraftKey, Long> consumed, CraftKey key, long amount) {
        if (amount > 0) {
            consumed.merge(key, amount, CraftPlanner::satAdd);
        }
    }

    /** Prend jusqu'a {@code amount} de {@code key} dans le stock du plan, en ajoute le noeud et rend la quantite prise. */
    private long takeAsNode(CraftKey key, long amount, List<CraftPlan.Node> children) {
        long taken = takeFromStock(key, amount);
        if (taken > 0) {
            children.add(new CraftPlan.Node(key, taken, taken, 0, 0, null, 0, List.of()));
        }
        return taken;
    }

    /**
     * Les alternatives que le plan peut encore prendre, la plus abondante en premier ; le tri est stable.
     * Sont ecartees la cle de l'entree, la cle demandee (jamais prise dans le stock), les doublons et celles qui sont epuisees.
     */
    private List<CraftKey> mostAbundantFirst(CraftKey key, List<CraftKey> alternatives) {
        record Option(CraftKey key, long available) {}
        List<Option> options = new ArrayList<>();
        Set<CraftKey> seen = new HashSet<>();
        for (CraftKey alternative : alternatives) {
            if (alternative.equals(key) || alternative.equals(target) || !seen.add(alternative)) {
                continue;
            }
            long available = available(alternative);
            if (available > 0) {
                options.add(new Option(alternative, available));
            }
        }
        options.sort(Comparator.comparingLong(Option::available).reversed());
        List<CraftKey> out = new ArrayList<>(options.size());
        for (Option option : options) {
            out.add(option.key());
        }
        return out;
    }

    private static void addSurplus(State st, CraftKey key, long amount) {
        if (amount > 0) {
            st.surplus.merge(key, amount, CraftPlanner::satAdd);
        }
    }

    // les quantites restent dans [0, CAP] : la somme de deux d'entre elles tient dans un long
    private static long satAdd(long a, long b) {
        return Math.min(CAP, a + b);
    }

    private static long satMul(long a, long b) {
        if (a <= 0 || b <= 0) {
            return 0;
        }
        return a > CAP / b ? CAP : Math.min(CAP, a * b);
    }
}

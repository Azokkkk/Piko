package fr.piko.storage.craft;

import fr.piko.storage.Pattern;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;

/**
 * Resultat du planificateur : l'arbre des besoins, les totaux par cle, les etapes a lancer et ce qui manque.
 * Les quantites sont saturees a {@link CraftPlanner#CAP} : jamais de debordement ni de valeur negative.
 *
 * @param root       arbre des besoins, a partir de la cle demandee
 * @param totals     par cle : pris dans le stock, fabrique (surplus compris), manquant ; dans l'ordre de decouverte
 * @param steps      operations par motif, dans l'ordre ou les motifs se terminent : les ingredients avant ce qui les utilise
 * @param consumption par motif, ce que toutes ses operations consomment d'apres le plan, par cle : l'objet exact pris, chaque
 *                   alternative prise, et le reste de la cle fabrique (ou manquant) sous cette cle. C'est le budget de l'etape :
 *                   a l'execution, elle ne prend que cela de la memoire de la tache. Somme de tous les endroits ou le motif sert.
 * @param operations nombre total d'operations (somme de {@code steps})
 * @param energy     energie estimee (FE) : somme des operations par cout d'operation
 * @param memory     memoire de tache necessaire : somme par cle de {@code units(fromStock + crafted)}
 * @param missing    ce qui manque, par cle ; vide si le plan est complet
 * @param tooComplex vrai si la borne de noeuds a coupe le calcul : le plan est alors partiel
 */
public record CraftPlan(Node root, Map<CraftKey, KeyTotal> totals, Map<Pattern, Long> steps, Map<Pattern, Map<CraftKey, Long>> consumption,
                        long operations, long energy, long memory, Map<CraftKey, Long> missing, boolean tooComplex) {
    // vues non modifiables qui gardent l'ordre d'insertion (Map.copyOf le perdrait)
    public CraftPlan {
        totals = Collections.unmodifiableMap(new LinkedHashMap<>(totals));
        steps = Collections.unmodifiableMap(new LinkedHashMap<>(steps));
        Map<Pattern, Map<CraftKey, Long>> consumed = new LinkedHashMap<>();
        consumption.forEach((pattern, amounts) -> consumed.put(pattern, Collections.unmodifiableMap(new LinkedHashMap<>(amounts))));
        consumption = Collections.unmodifiableMap(consumed);
        missing = Collections.unmodifiableMap(new LinkedHashMap<>(missing));
    }

    /** Vrai si rien ne manque et que le calcul est alle au bout. */
    public boolean ok() {
        return missing.isEmpty() && !tooComplex;
    }

    /**
     * Un besoin de l'arbre. {@code requested} = {@code fromStock} + {@code crafted} + {@code missing}.
     * {@code fromStock} compte le stock du plan : le stock du reseau et le surplus d'une fabrication precedente.
     * {@code crafted} est la part du besoin couverte par fabrication (pas la sortie complete des operations).
     * Le manque d'un ingredient se lit sur le noeud de cet ingredient, pas sur le noeud qui le demande.
     */
    public record Node(CraftKey key, long requested, long fromStock, long crafted, long missing, @Nullable Pattern pattern,
                       long operations, List<Node> children) {
        public Node {
            children = List.copyOf(children);
        }
    }

    /** Totaux d'une cle sur tout le plan. {@code crafted} est la quantite produite par les etapes, surplus compris. */
    public record KeyTotal(long fromStock, long crafted, long missing) {}
}

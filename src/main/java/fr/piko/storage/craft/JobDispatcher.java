package fr.piko.storage.craft;

import com.mojang.logging.LogUtils;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.Pattern;
import fr.piko.storage.StorageNetwork;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

/**
 * Lancement des operations d'une tache : a chaque passage, jusqu'a P operations partent chez les executants du reseau
 * (processeur de fabrication, fournisseur de motifs), chacune etant la premiere possible. Sans aucun lancement, la tache dit
 * pourquoi elle attend.
 * <p>
 * Un motif qui substitue peut partir avec d'autres ingredients que les siens : sa grille reelle est tiree de la memoire de la
 * tache et reverifiee par la recette avant l'envoi. Un envoi est tout ou rien : ce que l'executant ne prend pas revient dans la
 * memoire, et l'operation compte comme refusee. Reserve au fil principal du serveur ; une instance par unite de calcul.
 */
public final class JobDispatcher {
    private static final Logger LOGGER = LogUtils.getLogger();

    // un porteur du reseau, ses motifs et sa priorite lus une fois pour tout l'appel ; unready : les etapes pour lesquelles il n'etait pas
    // pret, qu'on ne lui redemande pas dans le meme appel (un porteur occupe ou sans machine ne se libere pas pendant un appel) ;
    // launched : les operations qu'il a recues dans cet appel
    private static final class Carrier {
        final PatternHolder holder;
        final List<Pattern> patterns;
        final int priority;
        final Set<Pattern> unready = new HashSet<>();
        int launched;

        Carrier(PatternHolder holder, List<Pattern> patterns, int priority) {
            this.holder = holder;
            this.patterns = patterns;
            this.priority = priority;
        }
    }

    // bornes les cles fautives retenues pour n'avertir qu'une fois chacune : un porteur qui ment ne remplit pas la memoire du serveur
    private static final int MAX_WARNED = 32;
    // grilles reelles retenues au plus par motif (autant que d'alternatives par entree) : la memoire du repartiteur reste bornee
    static final int MAX_VALIDATED = 32;

    // alternatives des motifs qui substituent : la recette ne change pas pendant une tache, on ne la relit pas a chaque passage
    private final Map<CraftingPattern, Map<CraftKey, List<CraftKey>>> alternatives = new HashMap<>();
    // grilles reelles que la recette a deja confirmees, par motif et par contenu de grille : une etape qui substitue et attend un executant
    // repasse ici a chaque passage, et chaque passage refaisait jusqu'a deux recherches de recette pour la meme grille
    private final Map<CraftingPattern, Set<CraftingPattern>> validatedGrids = new HashMap<>();
    // cles que des porteurs ont rendues en trop pendant cette tache : un seul avertissement chacune, pas un a chaque passage
    private final Set<CraftKey> warnedExcess = new HashSet<>();
    // sorties principales des operations refusees en partie pendant cette tache : un seul avertissement chacune
    private final Set<CraftKey> warnedRefused = new HashSet<>();
    // avertissements de refus partiel ecrits depuis le debut : de quoi verifier qu'il n'y en a qu'un par cle et par tache
    private int refusalWarnings;
    // la derniere etape qui a recu une operation : le passage suivant commence a l'etape d'apres (tourniquet), dans cet appel comme dans
    // les suivants, pour qu'une etape vers une machine a grand tampon ne prenne pas tous les envois pendant que les autres attendent
    @Nullable
    private Pattern lastServed;

    /**
     * Oublie les alternatives retenues, les grilles validees et les cles deja signalees : l'unite l'appelle quand une tache commence ou
     * s'arrete (les recettes ont pu changer entre-temps, et une nouvelle tache a droit a ses propres avertissements).
     */
    public void forget() {
        alternatives.clear();
        validatedGrids.clear();
        warnedExcess.clear();
        warnedRefused.clear();
        lastServed = null;
    }

    /** Nombre d'avertissements de refus partiel ecrits par ce repartiteur. */
    int refusalWarnings() {
        return refusalWarnings;
    }

    /** Lance au plus une operation ({@code maxOps = 1}) : la forme de l'unite de calcul du processeur. */
    public int dispatch(Level level, StorageNetwork network, CraftingJob job) {
        return dispatch(level, network, job, 1);
    }

    /**
     * Lance au plus {@code maxOps} operations et renvoie combien sont parties. Un passage lance au plus une operation : la premiere
     * etape (dans l'ordre de la tache, en tourniquet a partir de celle qui suit la derniere servie : deux etapes vers deux machines
     * recoivent leurs envois a tour de role, meme si l'une a un grand tampon) dont la memoire couvre les entrees dans la limite de son budget, ou dont une grille reelle peut
     * etre tiree de la memoire si son motif substitue, chez le premier porteur libre, ceux de priorite plus haute d'abord ; a egalite,
     * celui qui a recu le moins d'operations dans cet appel, puis l'ordre du reseau. Un porteur pret apres son envoi (un fournisseur
     * devant une machine qui a encore de la place) peut donc en recevoir plusieurs, mais trois fournisseurs de meme priorite en
     * recoivent chacun une avant qu'aucun n'en recoive deux. On refait le passage tant que {@code maxOps} n'est pas atteint, et on
     * s'arrete au premier qui ne lance rien : plus de porteur libre, plus d'etape prete. Les porteurs et leurs motifs ne sont lus qu'une fois. Une etape qui n'a rien
     * lance a un passage (memoire qui ne la couvre pas, aucun porteur libre, operation refusee) est ecartee pour le reste de
     * l'appel : P peut atteindre plusieurs centaines, la retenter autant de fois ne ferait que du lag. Elle sera retentee a l'appel
     * suivant ; les autres etapes continuent d'etre essayees. De meme un porteur qui n'etait pas pret pour une etape (occupe, sans
     * machine, sans energie, qui refuse, ou qui vient de recevoir une operation et se declare occupe) n'est pas interroge de nouveau
     * pour elle dans cet appel : le nombre de questions est de l'ordre des porteurs et des operations, pas de leur produit.
     * <p>
     * Si aucune operation n'est partie, la tache attend et dit pourquoi, dans cet ordre : motif sans porteur, aucune machine (« aucun
     * assembleur » pour un motif d'etabli : un fournisseur qui l'a sans assembleur devant lui le porte quand meme), manque
     * d'energie, machine qui refuse, puis ca avance (un porteur occupe : aucune raison) ou des sorties sont attendues (« en attente de
     * 4 x ... »), et enfin « ingredients absents ». Sinon la tache est en marche.
     */
    public int dispatch(Level level, StorageNetwork network, CraftingJob job, int maxOps) {
        List<Carrier> carriers = new ArrayList<>();
        for (PatternHolder holder : network.patternHolders()) {
            carriers.add(new Carrier(holder, carried(holder), holder.patternPriority()));
        }
        carriers.sort(Comparator.comparingInt((Carrier carrier) -> carrier.priority).reversed()); // tri stable : a egalite, l'ordre du reseau
        Diagnosis why = new Diagnosis();
        Set<Pattern> skipped = new HashSet<>(); // etapes qui n'ont rien lance a un passage de cet appel
        int launched = 0;
        int limit = Math.max(1, maxOps); // au moins un passage : sans lui, aucune raison ne serait posee
        while (launched < limit) {
            why = new Diagnosis(); // seul le dernier passage compte, et il ne sert que s'il n'a rien lance
            if (!pass(level, job, carriers, why, skipped)) {
                break;
            }
            launched++;
        }
        if (launched > 0) {
            job.waiting(null);
        } else {
            report(job, why);
        }
        return launched;
    }

    /**
     * Les motifs que ce porteur a, dormants compris : un motif d'etabli dont le fournisseur n'a plus d'assembleur est quand meme porte, et le
     * fournisseur dit « pas de machine ». Sans cela, la tache accuserait l'absence de tout porteur (« aucun processeur ni fournisseur ne
     * porte... ») alors que le fournisseur est la.
     */
    private static List<Pattern> carried(PatternHolder holder) {
        List<Pattern> dormant = holder.dormantPatterns();
        if (dormant.isEmpty()) {
            return holder.heldPatterns();
        }
        List<Pattern> all = new ArrayList<>(holder.heldPatterns());
        all.addAll(dormant);
        return all;
    }

    // ce qu'un passage a vu des porteurs, pour dire pourquoi rien n'est parti
    private static final class Diagnosis {
        CraftKey unserved; // sortie principale du premier motif pret qu'aucun porteur charge ne porte
        CraftKey noMachine;
        boolean noMachineIsWorkbench; // la premiere etape sans machine est un motif d'etabli : c'est l'assembleur qui manque
        CraftKey refused;
        boolean busy;
        boolean noEnergy;
    }

    // un passage : vrai si une operation est partie ; une etape qui ne part pas est ajoutee a skipped. Les etapes sont essayees en
    // tourniquet, a partir de celle qui suit la derniere servie (la premiere de la tache si elle est finie ou si rien n'est encore parti)
    private boolean pass(Level level, CraftingJob job, List<Carrier> carriers, Diagnosis why, Set<Pattern> skipped) {
        List<Pattern> order = new ArrayList<>(job.steps().keySet());
        int start = lastServed == null ? 0 : order.indexOf(lastServed) + 1; // -1 + 1 : l'etape servie est finie, on repart du debut
        for (int k = 0; k < order.size(); k++) {
            Pattern step = order.get((start + k) % order.size());
            if (skipped.contains(step)) {
                continue;
            }
            Pattern concrete = concrete(level, job, step);
            if (concrete == null) {
                skipped.add(step); // la memoire ne peut que baisser pendant l'appel : elle ne la couvrira pas plus au passage suivant
                continue;
            }
            boolean carried = false;
            carriers:
            for (int index = 0; index < carriers.size(); index++) {
                Carrier carrier = carriers.get(index);
                if (!carrier.patterns.contains(step)) {
                    continue;
                }
                carried = true;
                if (carrier.unready.contains(step)) {
                    continue; // deja dit « pas pret » a un passage de cet appel : un porteur ne se libere pas pendant l'appel
                }
                PatternHolder.Readiness readiness = carrier.holder.readiness(step);
                if (readiness != PatternHolder.Readiness.READY) {
                    carrier.unready.add(step);
                }
                switch (readiness) {
                    case READY -> {
                        if (launch(job, step, concrete, carrier.holder)) {
                            served(carriers, index);
                            lastServed = step;
                            return true;
                        }
                        why.refused = why.refused == null ? step.primaryOutput() : why.refused;
                        break carriers; // la memoire n'est plus celle qui a donne la grille : pas de second porteur pour cette etape
                    }
                    case BUSY -> why.busy = true;
                    case NO_ENERGY -> why.noEnergy = true;
                    case NO_MACHINE -> {
                        if (why.noMachine == null) {
                            why.noMachine = step.primaryOutput();
                            why.noMachineIsWorkbench = step instanceof CraftingPattern;
                        }
                    }
                    case REFUSED -> why.refused = why.refused == null ? step.primaryOutput() : why.refused;
                }
            }
            if (!carried && why.unserved == null) {
                why.unserved = step.primaryOutput();
            }
            skipped.add(step); // aucune operation n'est partie pour cette etape
        }
        return false;
    }

    /**
     * Le porteur {@code index} vient de recevoir une operation : il passe apres ceux de sa priorite qui en ont recu autant que lui. La liste
     * reste rangee par priorite decroissante, puis par operations recues croissantes (a egalite, dans l'ordre ou ils les ont recues ; au
     * depart, l'ordre du reseau) : le passage suivant essaie d'abord le moins servi. Un deplacement dans la liste, pas un tri : de l'ordre
     * du nombre de porteurs par operation.
     */
    private static void served(List<Carrier> carriers, int index) {
        Carrier carrier = carriers.remove(index);
        carrier.launched++;
        int at = index;
        while (at < carriers.size() && carriers.get(at).priority == carrier.priority && carriers.get(at).launched <= carrier.launched) {
            at++;
        }
        carriers.add(at, carrier);
    }

    /**
     * La grille a lancer pour cette etape, ou {@code null} si la memoire ne la couvre pas. Elle ne tire de la memoire que le budget
     * de l'etape ({@link CraftingJob#budget}) : un objet que le plan a donne a une autre etape reste en memoire pour elle, meme
     * s'il est l'objet exact de celle-ci. L'etape elle-meme part si sa grille est celle du motif (et chaque case a liquide a recu son
     * liquide) ; sinon c'est une grille reelle tiree des alternatives du motif (objets substitues, seaux pleins du stock a la place d'un
     * liquide), que la recette reverifie. Les motifs de traitement n'ont pas d'alternative.
     */
    @Nullable
    private Pattern concrete(Level level, CraftingJob job, Pattern step) {
        Map<CraftKey, Long> budget = job.budget(step);
        if (!(step instanceof CraftingPattern crafting)) {
            return covers(job.memory(), budget, step) ? step : null;
        }
        Map<CraftKey, List<CraftKey>> options = crafting.hasAlternatives()
                ? alternatives.computeIfAbsent(crafting, pattern -> pattern.alternatives(level)) : Map.of();
        CraftingPattern real = crafting.allocate(job.memory(), budget, options);
        if (real == null) {
            return null;
        }
        if (ItemStack.listMatches(real.grid(), crafting.grid()) && real.fluidCells() == crafting.fluidCells()) {
            return step; // la grille du motif, avec ses objets exacts et ses liquides : rien a reverifier
        }
        // la grille reelle est revue par la recette : un autre ingredient peut donner un autre resultat, ou aucun
        return validated(crafting, real, grid -> grid.matches(level)) ? real : null;
    }

    /**
     * Le verdict de la recette sur cette grille reelle du motif {@code step} : retenu s'il a deja dit oui, sinon {@code check} (c'est
     * {@link CraftingPattern#matches}) la revoit. Seul un « oui » est retenu, par contenu de grille ({@link CraftingPattern#equals}) : un
     * « non » est redemande (l'etape est de toute facon ecartee pour le reste de l'appel), et la memoire est bornee a {@value #MAX_VALIDATED}
     * grilles par motif. Vide par {@link #forget}.
     */
    boolean validated(CraftingPattern step, CraftingPattern real, Predicate<CraftingPattern> check) {
        Set<CraftingPattern> known = validatedGrids.get(step);
        if (known != null && known.contains(real)) {
            return true;
        }
        if (!check.test(real)) {
            return false;
        }
        Set<CraftingPattern> kept = validatedGrids.computeIfAbsent(step, pattern -> new HashSet<>());
        if (kept.size() < MAX_VALIDATED) {
            kept.add(real);
        }
        return true;
    }

    // la memoire couvre-t-elle les entrees du motif dans la limite du budget de l'etape ?
    private static boolean covers(CraftingMemory memory, Map<CraftKey, Long> budget, Pattern step) {
        for (Map.Entry<CraftKey, Long> input : step.inputs().entrySet()) {
            if (input.getValue() > 0 && Math.min(memory.get(input.getKey()), budget.getOrDefault(input.getKey(), 0L)) < input.getValue()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Retire les entrees de la memoire et les confie au porteur. Vrai si l'operation est partie en entier. Si le porteur rend une
     * partie des entrees, tout ce qu'il rend revient dans la memoire et l'operation n'est pas partie : un reste n'est jamais compte
     * comme un envoi reussi. Le refus partiel est journalise une seule fois par cle et par tache, comme {@link #capped}. Le budget de
     * l'etape baisse de ce qui a quitte la memoire pour de bon : les entrees moins ce que le porteur rend. Ce que le porteur rend est
     * plafonne, cle par cle, a ce qui lui a ete envoye ({@link #capped}).
     */
    private boolean launch(CraftingJob job, Pattern step, Pattern concrete, PatternHolder holder) {
        Map<CraftKey, Long> inputs = concrete.inputs();
        if (!job.memory().takeAll(inputs)) {
            return false; // la memoire ne couvre plus la grille : rien n'a ete retire
        }
        Map<CraftKey, Long> left = capped(step, inputs, holder.run(concrete));
        Map<CraftKey, Long> delivered = new HashMap<>();
        inputs.forEach((key, amount) -> delivered.put(key, amount - left.getOrDefault(key, 0L)));
        job.spend(step, delivered);
        if (left.isEmpty()) {
            job.dispatched(step);
            job.waiting(null);
            return true;
        }
        left.forEach((key, amount) -> job.memory().add(key, amount));
        CraftKey output = step.primaryOutput();
        if (warnedRefused.size() < MAX_WARNED && warnedRefused.add(output)) {
            refusalWarnings++;
            LOGGER.warn("Operation de {} refusee en partie par son executant : {} remis dans la memoire de la tache",
                    output.name().getString(), left);
        }
        return false;
    }

    /**
     * Ce qu'un porteur rend ne peut pas depasser ce qu'il a recu : cle par cle, au plus ce qui est parti, et rien pour une cle qui n'est
     * pas partie. Un porteur qui rend davantage ne fait pas creer d'objets dans la memoire de la tache. Un seul avertissement par cle
     * fautive pour la tache, pas un a chaque passage.
     */
    private Map<CraftKey, Long> capped(Pattern step, Map<CraftKey, Long> sent, Map<CraftKey, Long> returned) {
        Map<CraftKey, Long> kept = new LinkedHashMap<>();
        returned.forEach((key, amount) -> {
            long allowed = sent.getOrDefault(key, 0L);
            if (amount > allowed && warnedExcess.size() < MAX_WARNED && warnedExcess.add(key)) {
                LOGGER.warn("Executant de {} : il rend {} {} alors qu'il en a recu {} ; le surplus est ignore", step.primaryOutput().name().getString(),
                        amount, key.name().getString(), allowed);
            }
            long ok = Math.min(amount, allowed);
            if (ok > 0) {
                kept.put(key, ok);
            }
        });
        return kept;
    }

    // pose sur la tache ce que le passage a vu : une raison, ou « ca avance »
    private static void report(CraftingJob job, Diagnosis why) {
        if (why.unserved != null) {
            job.waiting(Component.translatable("gui.piko.craft.reason.no_executor", why.unserved.name()));
        } else if (why.noMachine != null && !why.busy && why.refused == null) {
            job.waiting(Component.translatable(why.noMachineIsWorkbench ? "gui.piko.craft.reason.no_assembler" : "gui.piko.craft.reason.no_machine",
                    why.noMachine.name()));
        } else if (why.noEnergy && !why.busy) {
            job.waiting(Component.translatable("gui.piko.craft.reason.no_energy"));
        } else if (why.refused != null && !why.busy && job.awaited().isEmpty()) {
            job.waiting(Component.translatable("gui.piko.craft.reason.refused", why.refused.name()));
        } else if (why.busy) {
            job.waiting(null); // un porteur occupe : ca avance, on attend qu'il se libere
        } else if (!job.awaited().isEmpty()) {
            // plus rien a lancer, des executants doivent rendre quelque chose : on dit quoi, la premiere cle dans l'ordre d'insertion
            Map.Entry<CraftKey, Long> first = job.awaited().entrySet().iterator().next();
            job.awaiting(Component.translatable("gui.piko.craft.reason.awaiting", first.getKey().messageAmount(first.getValue()), first.getKey().name()));
        } else {
            job.waiting(Component.translatable("gui.piko.craft.reason.stuck"));
        }
    }
}

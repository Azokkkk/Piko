package fr.piko.storage.craft;

import fr.piko.api.text.Grouping;

import com.mojang.logging.LogUtils;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.Pattern;
import fr.piko.storage.StorageNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.slf4j.Logger;

/**
 * Plan et lancement d'une fabrication sur un reseau. Le plan se calcule toujours cote serveur, sur le stock du moment ;
 * le lancement le recalcule, retire du stock tout ce que le plan y prend, puis confie la tache a une unite de calcul.
 * Reserve au fil principal du serveur.
 */
public final class CraftingService {
    /** Quantite demandee la plus haute : au-dela, le plan n'aurait plus de sens pour un joueur. */
    public static final long MAX_AMOUNT = 1_000_000;
    private static final Logger LOGGER = LogUtils.getLogger();
    // nombre de manques cites dans le message avant « ... »
    private static final int MISSING_SHOWN = 3;
    /**
     * Au-dela de ce temps (5 ms), un plan est ecrit au journal en debug, avec ses deux parts : la photo du reseau (stock et motifs, qui
     * resterait sur le fil du serveur) et le planificateur seul (qui pourrait le quitter). De quoi decider, chiffres d'un vrai serveur a l'appui,
     * s'il faut calculer les plans hors du fil du serveur. Une simple mesure : rien ne change pour le plan.
     */
    static final long SLOW_PLAN_NANOS = 5_000_000L;
    /** Au-dela de ce temps (50 ms, un tick entier), le meme message passe en info : le serveur a perdu un tick pour ce plan. */
    static final long TICK_PLAN_NANOS = 50_000_000L;

    public enum Status {
        STARTED,
        OFFLINE,
        NO_PATTERN,
        MISSING,
        TOO_COMPLEX,
        NO_CPU,
        /**
         * Un retrait rend moins que le plan (le stock a change pendant la reservation elle-meme, le lancement ayant recalcule le
         * plan juste avant) : ce qui avait ete retire est rendu. Un stock qui ne couvre plus le plan est {@link #MISSING}.
         */
        STOCK_CHANGED,
        /** Trop de lancements du meme joueur : refuse avant tout calcul (voir {@link CraftRateLimiter}). Jamais renvoye par {@link #launch}. */
        TOO_FAST
    }

    /**
     * Issue d'un lancement ; {@code plan} est le plan calcule, s'il l'a ete (aussi pour un refus). {@code jobId} et {@code cpuPos} (la tache
     * et l'unite qui la porte) ne sont remplis que pour {@link Status#STARTED} : c'est par eux que le mainteneur de stock suit sa tache.
     */
    public record Launch(Status status, Component message, @Nullable CraftPlan plan, @Nullable UUID jobId, @Nullable BlockPos cpuPos) {
        /** Un refus, ou toute issue sans tache : ni identifiant ni unite. */
        public Launch(Status status, Component message, @Nullable CraftPlan plan) {
            this(status, message, plan, null, null);
        }
    }

    private CraftingService() {}

    /**
     * Plan pour {@code amount} exemplaires de {@code target} (ramene a [1, {@link #MAX_AMOUNT}]), avec le stock et les motifs du reseau.
     * {@code level} sert aux recettes : un motif d'etabli qui substitue propose les alternatives de sa recette.
     */
    public static CraftPlan plan(Level level, StorageNetwork network, CraftKey target, long amount) {
        long start = System.nanoTime();
        Map<CraftKey, Long> stock = stock(network);
        List<CraftPlanner.Candidate> candidates = candidates(level, network);
        long snapshot = System.nanoTime();
        CraftPlan plan = CraftPlanner.plan(stock, candidates, target, clamp(amount));
        long end = System.nanoTime();
        if (end - start > SLOW_PLAN_NANOS) {
            reportSlowPlan(target, clamp(amount), plan, snapshot - start, end - snapshot, stock.size(), candidates.size());
        }
        return plan;
    }

    // le journal d'un plan lent : debug au-dela de 5 ms, info au-dela d'un tick
    private static void reportSlowPlan(CraftKey target, long amount, CraftPlan plan, long snapshotNanos, long plannerNanos, int stockKeys, int patterns) {
        long total = snapshotNanos + plannerNanos;
        String message = "Plan lent : {} x {} en {} ms (photo du reseau {} ms, planificateur {} ms), {} cles en stock, {} motifs, {} etapes{}";
        Object[] args = {amount, target.name().getString(), millis(total), millis(snapshotNanos), millis(plannerNanos), stockKeys, patterns,
                plan.steps().size(), plan.tooComplex() ? ", trop complexe" : ""};
        if (total > TICK_PLAN_NANOS) {
            LOGGER.info(message, args);
        } else {
            LOGGER.debug(message, args);
        }
    }

    private static String millis(long nanos) {
        return String.format(java.util.Locale.ROOT, "%.1f", nanos / 1_000_000.0);
    }

    /** Un lancement de joueur : voir {@link #launch(Level, StorageNetwork, CraftKey, long, BlockPos, UUID, CpuSelection.Requester)}. */
    public static Launch launch(Level level, StorageNetwork network, CraftKey target, long amount, @Nullable BlockPos cpuPos,
                                @Nullable UUID launcher) {
        return launch(level, network, target, amount, cpuPos, launcher, CpuSelection.Requester.PLAYER);
    }

    /**
     * Lance la fabrication : recalcule le plan, choisit l'unite de calcul, retire du stock ce que le plan y prend et lui confie la
     * tache. Si un retrait est incomplet, tout ce qui a ete retire retourne au stockage et rien ne demarre.
     * <p>
     * L'unite est celle de {@code cpuPos} si elle est donnee : elle doit etre une unite de ce reseau, libre, en service, alimentee et
     * assez grande (son mode est ignore), sinon le lancement est refuse ({@link Status#NO_CPU}) ; un client ne peut pas viser un bloc
     * quelconque. Sans position, {@link CpuSelection#automatic} choisit pour {@code requester}.
     */
    public static Launch launch(Level level, StorageNetwork network, CraftKey target, long amount, @Nullable BlockPos cpuPos,
                                @Nullable UUID launcher, CpuSelection.Requester requester) {
        if (!network.isActive()) {
            return new Launch(Status.OFFLINE, Component.translatable("gui.piko.craft.offline"), null);
        }
        if (!isCraftable(network, target)) {
            // un liquide et un produit chimique ont leur texte : « cet objet » ne leur convient pas
            String reason = switch (target) {
                case CraftKey.ItemKey item -> "gui.piko.craft.no_pattern";
                case CraftKey.FluidKey fluid -> "gui.piko.craft.no_pattern.fluid";
                case CraftKey.ChemicalKey chemical -> "gui.piko.craft.no_pattern.chemical";
            };
            return new Launch(Status.NO_PATTERN, Component.translatable(reason), null);
        }
        long wanted = clamp(amount);
        CraftPlan plan = plan(level, network, target, wanted);
        if (plan.tooComplex()) {
            return new Launch(Status.TOO_COMPLEX, Component.translatable("gui.piko.craft.too_complex"), plan);
        }
        if (!plan.ok()) {
            return new Launch(Status.MISSING, Component.translatable("gui.piko.craft.missing", missingList(plan)), plan);
        }
        List<CraftingCpu> cpus = network.cpus();
        CpuSelection.Choice choice = chooseCpu(cpus, cpuPos, requester, plan.memory());
        if (choice.index() < 0) {
            // la memoire est groupee comme toute quantite d'un message du serveur (regle neutre, voir Grouping)
            return new Launch(Status.NO_CPU, Component.translatable("gui.piko.craft.no_cpu", Grouping.grouped(plan.memory()),
                    CpuSelection.explain(choice.refusals(), requester)), plan);
        }
        CraftingCpu cpu = cpus.get(choice.index());
        // la memoire recoit chaque objet des qu'il quitte le stockage : si quelque chose leve une exception, on sait quoi rendre
        CraftingMemory memory = new CraftingMemory();
        CraftingJob job;
        try {
            if (!reserve(level, network, plan, memory, cpu.cpuPos())) {
                return new Launch(Status.STOCK_CHANGED, Component.translatable("gui.piko.craft.stock_changed"), plan);
            }
            job = new CraftingJob(target, wanted, memory, plan.steps(), plan.consumption(), launcher, level.getGameTime());
            cpu.start(job);
        } catch (RuntimeException e) {
            // si l'unite a deja pris la tache, la memoire est a elle : la rendre ici la dupliquerait
            if (cpu.job() == null) {
                giveBack(level, network, memory, cpu.cpuPos());
            }
            throw e;
        }
        return new Launch(Status.STARTED, Component.translatable("gui.piko.craft.started", target.messageAmount(wanted), target.name()), plan,
                job.id(), cpu.cpuPos());
    }

    private static long clamp(long amount) {
        return Math.max(1, Math.min(amount, MAX_AMOUNT));
    }

    /** Le stock du reseau, objets, liquides et produits chimiques (en mB), par cle. */
    private static Map<CraftKey, Long> stock(StorageNetwork network) {
        Map<CraftKey, Long> stock = new HashMap<>();
        network.counts().forEach((key, count) -> stock.merge(new CraftKey.ItemKey(key), count, Long::sum));
        for (FluidStack fluid : network.fluids()) {
            stock.merge(CraftKey.of(fluid), (long) fluid.getAmount(), Long::sum);
        }
        network.chemicals().forEach((id, amount) -> stock.merge(CraftKey.chemical(id), amount, Long::sum));
        return stock;
    }

    /**
     * Les motifs de tous les porteurs du reseau, avec la priorite de leur porteur et, pour un motif qui substitue ou prend des liquides, ses alternatives.
     * Les alternatives se calculent une seule fois par motif : deux porteurs qui portent le meme motif les partagent.
     */
    private static List<CraftPlanner.Candidate> candidates(Level level, StorageNetwork network) {
        List<CraftPlanner.Candidate> out = new ArrayList<>();
        Map<CraftingPattern, Map<CraftKey, List<CraftKey>>> alternatives = new HashMap<>();
        for (PatternHolder holder : network.patternHolders()) {
            int priority = holder.patternPriority();
            for (Pattern pattern : holder.heldPatterns()) {
                if (pattern instanceof CraftingPattern crafting && crafting.hasAlternatives()) {
                    out.add(new CraftPlanner.Candidate(pattern, priority, alternatives.computeIfAbsent(crafting, c -> c.alternatives(level))));
                } else {
                    out.add(new CraftPlanner.Candidate(pattern, priority));
                }
            }
        }
        return out;
    }

    /** Vrai si un motif porte par le reseau a cette cle pour sortie principale (ce que liste {@code craftables()}, mais par cle, liquides compris : le terminal ne liste que des objets). */
    private static boolean isCraftable(StorageNetwork network, CraftKey target) {
        for (PatternHolder holder : network.patternHolders()) {
            for (Pattern pattern : holder.heldPatterns()) {
                if (pattern.primaryOutput().equals(target)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Le choix a la main de l'unite de {@code cpuPos} si elle est donnee (une position hors du reseau ne donne rien), sinon le choix automatique. */
    private static CpuSelection.Choice chooseCpu(List<CraftingCpu> cpus, @Nullable BlockPos cpuPos, CpuSelection.Requester requester, long memory) {
        List<CpuSelection.Unit> units = new ArrayList<>(cpus.size());
        int chosen = -1;
        for (int i = 0; i < cpus.size(); i++) {
            units.add(cpus.get(i).selectionUnit());
            if (cpuPos != null && cpus.get(i).cpuPos().equals(cpuPos)) {
                chosen = i;
            }
        }
        return cpuPos == null ? CpuSelection.automatic(units, requester, memory) : CpuSelection.manual(units, chosen, memory);
    }

    private static Component missingList(CraftPlan plan) {
        MutableComponent list = Component.empty();
        int shown = 0;
        for (Map.Entry<CraftKey, Long> entry : plan.missing().entrySet()) {
            if (shown == MISSING_SHOWN) {
                list.append(", …");
                break;
            }
            if (shown++ > 0) {
                list.append(", ");
            }
            // la quantite d'un message du serveur : milliers groupes, « mB » pour un liquide
            CraftKey key = entry.getKey();
            list.append(key.messageAmount(entry.getValue())).append(key.inMillibuckets() ? " " : " × ").append(key.name());
        }
        return list;
    }

    /**
     * Retire du stock tout ce que le plan y prend ({@code fromStock} de chaque cle) et le met dans {@code memory}, au fur et
     * a mesure. Renvoie {@code false} si un retrait est incomplet, apres avoir rendu au stockage tout ce qui avait ete retire
     * ({@code cpuPos} : ou tombe ce qui ne rentrerait pas). Si un retrait leve une exception, {@code memory} garde ce qui est
     * deja sorti du stockage : l'appelant le rend.
     */
    private static boolean reserve(Level level, StorageNetwork network, CraftPlan plan, CraftingMemory memory, BlockPos cpuPos) {
        for (Map.Entry<CraftKey, CraftPlan.KeyTotal> entry : plan.totals().entrySet()) {
            long wanted = entry.getValue().fromStock();
            if (wanted <= 0) {
                continue;
            }
            if (extract(network, entry.getKey(), wanted, memory) < wanted) {
                giveBack(level, network, memory, cpuPos);
                return false;
            }
        }
        return true;
    }

    /**
     * Retire {@code amount} de cette cle et le met dans {@code into} a chaque retrait ; un appel du reseau peut rendre moins
     * que demande, on recommence jusqu'au compte ou au vide. Renvoie la quantite retiree.
     */
    private static long extract(StorageNetwork network, CraftKey key, long amount, CraftingMemory into) {
        long taken = 0;
        while (taken < amount) {
            int ask = (int) Math.min(amount - taken, Integer.MAX_VALUE);
            int got = switch (key) {
                case CraftKey.ItemKey item -> network.extract(item.stack().stack(), ask, false).getCount();
                case CraftKey.FluidKey fluid -> network.extractFluid(fluid.template(), ask, false).getAmount();
                case CraftKey.ChemicalKey chemical -> (int) network.extractChemical(chemical.id(), ask, false);
            };
            if (got <= 0) {
                break;
            }
            into.add(key, got);
            taken += got;
        }
        return taken;
    }

    /**
     * Rend au stockage tout ce que la memoire contient, sans passer par les taches, et la vide a mesure : si l'appel est
     * repris apres une exception, il ne rend que le reste. Le stockage n'a pas pu changer depuis le retrait (meme tick) : si
     * un objet ne rentre pourtant pas, il tombe en {@code cpuPos} plutot que d'etre perdu. Un liquide qui ne rentre pas ne
     * peut que se signaler dans le journal.
     */
    private static void giveBack(Level level, StorageNetwork network, CraftingMemory taken, BlockPos cpuPos) {
        for (Map.Entry<CraftKey, Long> entry : new ArrayList<>(taken.view().entrySet())) {
            long left = entry.getValue();
            while (left > 0) {
                int chunk = (int) Math.min(left, Integer.MAX_VALUE);
                switch (entry.getKey()) {
                    case CraftKey.ItemKey item -> {
                        ItemStack rest = network.insertToStorage(item.stack().stack().copyWithCount(chunk), false);
                        if (!rest.isEmpty()) {
                            LOGGER.warn("Reservation annulee : {} x {} ne rentrent plus dans le stockage", rest.getCount(), item.name().getString());
                            Containers.dropItemStack(level, cpuPos.getX() + 0.5, cpuPos.getY() + 1, cpuPos.getZ() + 0.5, rest);
                        }
                    }
                    case CraftKey.FluidKey fluid -> {
                        int accepted = network.insertFluidToStorage(fluid.template().copyWithAmount(chunk), false);
                        if (accepted < chunk) {
                            LOGGER.warn("Reservation annulee : {} mB de {} ne rentrent plus dans le stockage et sont perdus",
                                    chunk - accepted, fluid.name().getString());
                        }
                    }
                    case CraftKey.ChemicalKey chemical -> {
                        long accepted = network.insertChemicalToStorage(chemical.id(), chunk, false);
                        if (accepted < chunk) {
                            LOGGER.warn("Reservation annulee : {} mB de {} ne rentrent plus dans le stockage et sont perdus",
                                    chunk - accepted, chemical.id());
                        }
                    }
                }
                taken.take(entry.getKey(), chunk);
                left -= chunk;
            }
        }
    }
}

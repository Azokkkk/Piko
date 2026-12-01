package fr.piko.storage.craft;

import static fr.piko.storage.craft.CraftFixtures.PLANK_ALTS;
import static fr.piko.storage.craft.CraftFixtures.STICKS;
import static fr.piko.storage.craft.CraftFixtures.STICKS_SUB;
import static fr.piko.storage.craft.CraftFixtures.e;
import static fr.piko.storage.craft.CraftFixtures.key;
import static fr.piko.storage.craft.CraftFixtures.proc;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.storage.CraftingPattern;
import fr.piko.storage.Pattern;
import fr.piko.storage.StorageNetwork;
import fr.piko.api.storage.StoredItem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

/**
 * Le repartiteur seul, sans monde : les motifs ci-dessous ne substituent pas, donc aucune recette n'est lue ({@code level} reste
 * nul). La substitution a l'execution est couverte par les GameTests.
 */
class JobDispatcherTest {
    // 1 buche -> 4 planches, puis 2 planches -> 4 batons
    private static final Pattern PLANKS = proc(List.of(e(Items.OAK_LOG, 1)), List.of(e(Items.OAK_PLANKS, 4)));
    private static final Pattern IRON = proc(List.of(e(Items.RAW_IRON, 1)), List.of(e(Items.IRON_INGOT, 1)));

    /** Un porteur dont l'etat est fixe par le test ; il note ce qu'on lui confie. */
    private static final class FakeHolder implements PatternHolder {
        final List<Pattern> held;
        // motifs que le porteur a mais que rien ne fait travailler : voir PatternHolder#dormantPatterns
        List<Pattern> dormant = List.of();
        final int priority;
        Readiness readiness = Readiness.READY;
        // operations qu'il prend avant de se dire occupe : sans limite par defaut (une machine qui a toujours de la place), une pour
        // busyAfterRun (un porteur qui n'a qu'une operation a la fois)
        int room = Integer.MAX_VALUE;
        // ce que le porteur rend de ce qu'on lui confie ; par defaut rien : il prend tout
        Function<Pattern, Map<CraftKey, Long>> remainder = concrete -> Map.of();
        final List<Pattern> runs = new ArrayList<>();
        // combien de fois le repartiteur a demande si le porteur est pret
        int readinessChecks;

        FakeHolder(int priority, Pattern... held) {
            this.priority = priority;
            this.held = List.of(held);
        }

        FakeHolder with(Readiness readiness) {
            this.readiness = readiness;
            return this;
        }

        FakeHolder dormant(Pattern... patterns) {
            this.dormant = List.of(patterns);
            return this;
        }

        FakeHolder busyAfterRun() {
            return room(1);
        }

        FakeHolder room(int operations) {
            this.room = operations;
            return this;
        }

        @Override
        public List<Pattern> heldPatterns() {
            return held;
        }

        @Override
        public List<Pattern> dormantPatterns() {
            return dormant;
        }

        @Override
        public int patternPriority() {
            return priority;
        }

        @Override
        public Readiness readiness(Pattern pattern) {
            readinessChecks++;
            return runs.size() >= room ? Readiness.BUSY : readiness;
        }

        @Override
        public Map<CraftKey, Long> run(Pattern concrete) {
            runs.add(concrete);
            return remainder.apply(concrete);
        }
    }

    private static StorageNetwork network(PatternHolder... holders) {
        return new StorageNetwork() {
            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public ItemStack insert(ItemStack stack, boolean simulate) {
                return stack;
            }

            @Override
            public ItemStack extract(ItemStack template, int amount, boolean simulate) {
                return ItemStack.EMPTY;
            }

            @Override
            public List<StoredItem> list() {
                return List.of();
            }

            @Override
            public long used() {
                return 0;
            }

            @Override
            public long capacity() {
                return 0;
            }

            @Override
            public List<PatternHolder> patternHolders() {
                return List.of(holders);
            }
        };
    }

    private static CraftingJob job(Map<CraftKey, Long> memory, Pattern... steps) {
        CraftingMemory m = new CraftingMemory();
        memory.forEach(m::add);
        Map<Pattern, Long> ordered = new LinkedHashMap<>();
        for (Pattern step : steps) {
            ordered.put(step, 1L);
        }
        return new CraftingJob(key(Items.STICK), 4, m, ordered, null, 0);
    }

    // comme job(..), avec un nombre d'operations par etape
    private static CraftingJob jobOf(Map<CraftKey, Long> memory, Map<Pattern, Long> steps) {
        CraftingMemory m = new CraftingMemory();
        memory.forEach(m::add);
        return new CraftingJob(key(Items.STICK), 4, m, new LinkedHashMap<>(steps), null, 0);
    }

    private static void dispatch(CraftingJob job, PatternHolder... holders) {
        new JobDispatcher().dispatch(null, network(holders), job);
    }

    private static String reasonKey(CraftingJob job) {
        return job.reason() == null ? null : ((TranslatableContents) job.reason().getContents()).getKey();
    }

    @Test
    void launchesTheFirstReadyStepAndAwaitsItsOutputs() {
        FakeHolder holder = new FakeHolder(0, STICKS);
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 3L), STICKS);
        dispatch(job, holder);
        assertEquals(List.of(STICKS), holder.runs, "le motif lui-meme est confie : pas de substitution");
        assertEquals(Map.of(key(Items.OAK_PLANKS), 1L), job.memory().view(), "les entrees sont retirees, pas le reste");
        assertTrue(job.steps().isEmpty());
        assertEquals(Map.of(key(Items.STICK), 4L), job.awaited());
        assertEquals(CraftingJob.State.RUNNING, job.state());
        assertNull(job.reason());
    }

    @Test
    void theFirstStepOfTheTaskWinsAndOnlyOneOperationLeaves() {
        FakeHolder holder = new FakeHolder(0, PLANKS, STICKS);
        CraftingJob job = job(Map.of(key(Items.OAK_LOG), 1L, key(Items.OAK_PLANKS), 2L), PLANKS, STICKS);
        dispatch(job, holder);
        assertEquals(List.of(PLANKS), holder.runs, "une operation par passage, la premiere des etapes");
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.memory().view());
        assertEquals(List.of(STICKS), List.copyOf(job.steps().keySet()));
    }

    @Test
    void aStepWhoseInputsAreMissingIsSkipped() {
        FakeHolder holder = new FakeHolder(0, PLANKS, STICKS);
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), PLANKS, STICKS);
        dispatch(job, holder);
        assertEquals(List.of(STICKS), holder.runs, "les planches n'ont pas leur buche : on passe a la suite");
    }

    @Test
    void theHigherPriorityCarrierComesFirst() {
        FakeHolder low = new FakeHolder(0, STICKS);
        FakeHolder high = new FakeHolder(5, STICKS);
        dispatch(job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS), low, high);
        assertTrue(low.runs.isEmpty());
        assertEquals(List.of(STICKS), high.runs);
    }

    @Test
    void equalPrioritiesKeepTheNetworkOrder() {
        FakeHolder first = new FakeHolder(3, STICKS);
        FakeHolder second = new FakeHolder(3, STICKS);
        dispatch(job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS), first, second);
        assertEquals(List.of(STICKS), first.runs);
        assertTrue(second.runs.isEmpty());
    }

    @Test
    void aBusyCarrierLeavesTheStepToTheNextOne() {
        FakeHolder busy = new FakeHolder(9, STICKS).with(PatternHolder.Readiness.BUSY);
        FakeHolder free = new FakeHolder(0, STICKS);
        dispatch(job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS), busy, free);
        assertTrue(busy.runs.isEmpty());
        assertEquals(List.of(STICKS), free.runs);
    }

    @Test
    void aNonEmptyRemainderGoesBackIntoTheMemoryAndTheStepIsRefused() {
        FakeHolder holder = new FakeHolder(0, STICKS);
        holder.remainder = concrete -> Map.of(key(Items.OAK_PLANKS), 1L); // une planche livree, une refusee
        FakeHolder other = new FakeHolder(0, STICKS);
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        dispatch(job, holder, other);
        assertEquals(List.of(STICKS), holder.runs);
        assertTrue(other.runs.isEmpty(), "ce qui est livre ne peut plus etre repris : pas de second porteur");
        assertEquals(Map.of(key(Items.OAK_PLANKS), 1L), job.memory().view(), "le reste est dans la memoire, rien n'est perdu");
        assertEquals(Map.of(STICKS, 1L), job.steps(), "l'operation n'est pas comptee comme lancee");
        assertTrue(job.awaited().isEmpty(), "aucune sortie n'est attendue");
        assertEquals(0, job.doneOps());
        assertEquals("gui.piko.craft.reason.refused", reasonKey(job));
        assertEquals(CraftingJob.State.WAITING, job.state());
    }

    @Test
    void aRemainderIsCappedToWhatWasSentKeyByKey() {
        // un porteur qui ment : il rend 5 planches alors que 2 sont parties, et 3 diamants qui ne sont jamais partis
        FakeHolder holder = new FakeHolder(0, STICKS);
        holder.remainder = concrete -> Map.of(key(Items.OAK_PLANKS), 5L, key(Items.DIAMOND), 3L);
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        dispatch(job, holder);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.memory().view(), "pas plus que ce qui est parti, et aucune cle qui n'est pas partie");
        assertEquals(0, job.memory().get(key(Items.DIAMOND)), "rien n'est cree de rien");
        assertEquals(Map.of(STICKS, 1L), job.steps());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.budget(STICKS), "rien n'a quitte la memoire pour de bon");
        // un second passage rend encore trop : le plafond tient a chaque fois
        dispatch(job, holder);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.memory().view());
    }

    @Test
    void aWholeRemainderRestoresTheMemoryExactly() {
        FakeHolder holder = new FakeHolder(0, STICKS);
        holder.remainder = Pattern::inputs;
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        dispatch(job, holder);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.memory().view());
        assertEquals(Map.of(STICKS, 1L), job.steps());
        assertTrue(job.awaited().isEmpty());
        assertEquals("gui.piko.craft.reason.refused", reasonKey(job));
    }

    @Test
    void aRefusedStepDoesNotBlockTheNextOne() {
        FakeHolder machine = new FakeHolder(0, IRON);
        machine.remainder = Pattern::inputs;
        FakeHolder workbench = new FakeHolder(0, STICKS);
        CraftingJob job = job(Map.of(key(Items.RAW_IRON), 1L, key(Items.OAK_PLANKS), 2L), IRON, STICKS);
        dispatch(job, machine, workbench);
        assertEquals(List.of(IRON), machine.runs);
        assertEquals(List.of(STICKS), workbench.runs, "l'etape suivante part quand meme");
        assertEquals(Map.of(key(Items.RAW_IRON), 1L), job.memory().view());
        assertNull(job.reason(), "une operation est partie : la tache avance");
    }

    @Test
    void theReasonIsNoExecutorWhenNobodyCarriesTheStep() {
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        dispatch(job, new FakeHolder(0, PLANKS));
        assertEquals("gui.piko.craft.reason.no_executor", reasonKey(job));
        assertEquals(CraftingJob.State.WAITING, job.state());
    }

    @Test
    void theReasonForEachReadiness() {
        Object[][] cases = {
                {PatternHolder.Readiness.NO_ENERGY, "gui.piko.craft.reason.no_energy"},
                {PatternHolder.Readiness.REFUSED, "gui.piko.craft.reason.refused"},
                {PatternHolder.Readiness.BUSY, null},
        };
        for (Object[] c : cases) {
            CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
            FakeHolder holder = new FakeHolder(0, STICKS).with((PatternHolder.Readiness) c[0]);
            dispatch(job, holder);
            assertTrue(holder.runs.isEmpty(), c[0] + " : rien n'est confie");
            assertEquals(c[1], reasonKey(job), "raison pour " + c[0]);
            assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.memory().view(), c[0] + " : la memoire est intacte");
        }
    }

    @Test
    void aProcessingPatternWithoutMachineSaysNoMachine() {
        CraftingJob job = job(Map.of(key(Items.RAW_IRON), 1L), IRON);
        FakeHolder holder = new FakeHolder(0, IRON).with(PatternHolder.Readiness.NO_MACHINE);
        dispatch(job, holder);
        assertTrue(holder.runs.isEmpty(), "rien n'est confie");
        assertEquals("gui.piko.craft.reason.no_machine", reasonKey(job));
        assertEquals(Map.of(key(Items.RAW_IRON), 1L), job.memory().view(), "la memoire est intacte");
    }

    @Test
    void aWorkbenchPatternWithoutMachineSaysNoAssembler() {
        // un motif d'etabli qui n'a pas de machine n'a pas d'assembleur devant son fournisseur : la raison le dit
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        FakeHolder holder = new FakeHolder(0, STICKS).with(PatternHolder.Readiness.NO_MACHINE);
        dispatch(job, holder);
        assertTrue(holder.runs.isEmpty(), "rien n'est confie");
        assertEquals("gui.piko.craft.reason.no_assembler", reasonKey(job));
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.memory().view(), "la memoire est intacte");
    }

    @Test
    void aDormantPatternCountsAsCarriedSoTheReasonIsNotNoExecutor() {
        // le fournisseur porte le motif d'etabli, mais l'assembleur de devant a disparu : il ne le liste plus (held vide), il l'a encore (dormant)
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        FakeHolder provider = new FakeHolder(0).dormant(STICKS).with(PatternHolder.Readiness.NO_MACHINE);
        dispatch(job, provider);
        assertTrue(provider.runs.isEmpty(), "rien n'est confie");
        assertEquals("gui.piko.craft.reason.no_assembler", reasonKey(job));
        assertTrue(provider.readinessChecks > 0, "le porteur a ete interroge : c'est lui qui dit « pas de machine »");
        assertEquals(CraftingJob.State.WAITING, job.state());
    }

    @Test
    void aStepNobodyCarriesStillSaysNoExecutor() {
        // un fournisseur dont les motifs dormants sont d'autres motifs ne porte pas celui-ci
        CraftingJob job = job(Map.of(key(Items.OAK_LOG), 1L), PLANKS);
        dispatch(job, new FakeHolder(0).dormant(STICKS).with(PatternHolder.Readiness.NO_MACHINE));
        assertEquals("gui.piko.craft.reason.no_executor", reasonKey(job));
    }

    @Test
    void aReadyCarrierBeatsADormantOne() {
        // un processeur qui porte le motif d'etabli le lance, meme si un fournisseur n'a plus son assembleur
        FakeHolder processor = new FakeHolder(0, STICKS);
        FakeHolder provider = new FakeHolder(0).dormant(STICKS).with(PatternHolder.Readiness.NO_MACHINE);
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        dispatch(job, provider, processor);
        assertEquals(List.of(STICKS), processor.runs);
        assertTrue(provider.runs.isEmpty());
        assertNull(reasonKey(job), "une operation est partie : la tache avance");
    }

    @Test
    void busyBeatsEveryReasonExceptNoExecutor() {
        // un porteur occupe pour le motif des batons, sans energie pour celui du fer, sans machine pour celui des planches
        FakeHolder busy = new FakeHolder(0, STICKS).with(PatternHolder.Readiness.BUSY);
        FakeHolder noEnergy = new FakeHolder(0, IRON).with(PatternHolder.Readiness.NO_ENERGY);
        FakeHolder noMachine = new FakeHolder(0, PLANKS).with(PatternHolder.Readiness.NO_MACHINE);
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L, key(Items.RAW_IRON), 1L, key(Items.OAK_LOG), 1L), STICKS, IRON, PLANKS);
        dispatch(job, busy, noEnergy, noMachine);
        assertNull(reasonKey(job), "ca avance : on attend le porteur occupe");
        assertEquals(CraftingJob.State.RUNNING, job.state());
    }

    @Test
    void noMachineBeatsNoEnergyAndRefusedBeatsNoMachine() {
        FakeHolder noEnergy = new FakeHolder(0, IRON).with(PatternHolder.Readiness.NO_ENERGY);
        FakeHolder noMachine = new FakeHolder(0, PLANKS).with(PatternHolder.Readiness.NO_MACHINE);
        CraftingJob a = job(Map.of(key(Items.RAW_IRON), 1L, key(Items.OAK_LOG), 1L), IRON, PLANKS);
        dispatch(a, noEnergy, noMachine);
        assertEquals("gui.piko.craft.reason.no_machine", reasonKey(a));

        // une machine qui refuse passe avant « aucune machine » : elle est la, on peut le dire
        FakeHolder refusing = new FakeHolder(0, IRON).with(PatternHolder.Readiness.REFUSED);
        CraftingJob b = job(Map.of(key(Items.RAW_IRON), 1L, key(Items.OAK_LOG), 1L), IRON, PLANKS);
        dispatch(b, refusing, noMachine);
        assertEquals("gui.piko.craft.reason.refused", reasonKey(b));
    }

    @Test
    void aRefusingMachineIsNotTheReasonWhileOutputsAreAwaited() {
        // la tache attend deja des batons d'une operation lancee : elle avance, la machine qui refuse n'est pas la raison
        FakeHolder refusing = new FakeHolder(0, IRON).with(PatternHolder.Readiness.REFUSED);
        CraftingJob job = job(Map.of(key(Items.RAW_IRON), 1L, key(Items.OAK_PLANKS), 2L), IRON, STICKS);
        job.memory().takeAll(STICKS.inputs());
        job.dispatched(STICKS);
        dispatch(job, refusing);
        assertEquals("gui.piko.craft.reason.awaiting", reasonKey(job), "elle attend ses batons : on le dit, la machine qui refuse n'est pas la raison");
        assertEquals(CraftingJob.State.WAITING, job.state());
        assertTrue(job.awaitingReturn());
    }

    @Test
    void stuckWhenNothingIsReadyAndNothingIsAwaited() {
        CraftingJob job = job(Map.of(), STICKS);
        dispatch(job, new FakeHolder(0, STICKS));
        assertEquals("gui.piko.craft.reason.stuck", reasonKey(job));
    }

    @Test
    void awaitedOutputsMeanTheTaskIsAdvancing() {
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS, PLANKS);
        job.memory().takeAll(STICKS.inputs());
        job.dispatched(STICKS);
        dispatch(job, new FakeHolder(0, STICKS, PLANKS));
        assertEquals("gui.piko.craft.reason.awaiting", reasonKey(job), "les batons sont attendus : ce n'est pas 'ingredients absents'");
        assertEquals(CraftingJob.State.WAITING, job.state());
        assertTrue(job.awaitingReturn());
    }

    @Test
    void launchesUpToMaxOpsAcrossCarriers() {
        FakeHolder a = new FakeHolder(0, STICKS).busyAfterRun(), b = new FakeHolder(0, STICKS).busyAfterRun(), c = new FakeHolder(0, STICKS).busyAfterRun();
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 6L), Map.of(STICKS, 3L));
        assertEquals(2, new JobDispatcher().dispatch(null, network(a, b, c), job, 2));
        assertEquals(2, job.doneOps());
        assertEquals(1L, job.steps().get(STICKS));
        assertNull(job.reason());
        assertEquals(1, a.runs.size());
        assertEquals(1, b.runs.size());
        assertTrue(c.runs.isEmpty(), "le troisieme porteur n'a rien recu : P = 2");
    }

    @Test
    void stopsWhenNoCarrierIsLeft() {
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 6L), Map.of(STICKS, 3L));
        assertEquals(2, new JobDispatcher().dispatch(null, network(new FakeHolder(0, STICKS).busyAfterRun(), new FakeHolder(0, STICKS).busyAfterRun()), job, 5));
        assertNull(job.reason(), "au moins une operation est partie : pas de raison");
        assertEquals(CraftingJob.State.RUNNING, job.state());
    }

    @Test
    void theOneArgumentFormLaunchesOneOperation() {
        FakeHolder holder = new FakeHolder(0, STICKS);
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 6L), Map.of(STICKS, 3L));
        assertEquals(1, new JobDispatcher().dispatch(null, network(holder), job));
        assertEquals(1, job.doneOps());
    }

    @Test
    void zeroLaunchedWhenNothingCanStart() {
        CraftingJob job = jobOf(Map.of(), Map.of(STICKS, 3L));
        assertEquals(0, new JobDispatcher().dispatch(null, network(new FakeHolder(0, STICKS)), job, 4));
        assertEquals("gui.piko.craft.reason.stuck", reasonKey(job));
    }

    @Test
    void launchedStepThenAwaitsItsOutput() {
        FakeHolder holder = new FakeHolder(0, STICKS);
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        dispatch(job, holder);
        assertFalse(job.awaitingReturn(), "une operation vient de partir : rien a dire");
        dispatch(job, holder); // plus rien a lancer et personne d'occupe : on attend ce qui doit revenir
        assertTrue(job.awaitingReturn());
        assertEquals("gui.piko.craft.reason.awaiting", reasonKey(job));
        assertEquals(CraftingJob.State.WAITING, job.state());
        Object[] args = ((TranslatableContents) job.reason().getContents()).getArgs();
        assertEquals("4", ((Component) args[0]).getString());
        assertEquals(Items.STICK.getDescription().getString(), ((Component) args[1]).getString());
    }

    @Test
    void aBusyCarrierBeatsTheAwaitingReason() {
        FakeHolder busy = new FakeHolder(0, STICKS, PLANKS).with(PatternHolder.Readiness.BUSY);
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L, key(Items.OAK_LOG), 1L), STICKS, PLANKS);
        job.memory().takeAll(STICKS.inputs());
        job.dispatched(STICKS);
        dispatch(job, busy);
        assertNull(job.reason(), "un porteur occupe : ca avance, on ne dit rien");
        assertEquals(CraftingJob.State.RUNNING, job.state());
        assertFalse(job.awaitingReturn());
    }

    @Test
    void theAwaitingReasonNamesTheFirstAwaitedKeyInInsertionOrder() {
        CraftingJob job = job(Map.of(key(Items.OAK_LOG), 1L, key(Items.OAK_PLANKS), 2L), PLANKS, STICKS);
        job.memory().takeAll(PLANKS.inputs());
        job.dispatched(PLANKS);
        job.memory().takeAll(STICKS.inputs()); // 4 planches attendues d'abord, puis 4 batons
        job.dispatched(STICKS);
        dispatch(job, new FakeHolder(0, PLANKS, STICKS));
        Object[] args = ((TranslatableContents) job.reason().getContents()).getArgs();
        assertEquals("4", ((Component) args[0]).getString());
        assertEquals(Items.OAK_PLANKS.getDescription().getString(), ((Component) args[1]).getString());
    }

    @Test
    void relaunchingClearsTheAwaitingFlag() {
        FakeHolder holder = new FakeHolder(0, STICKS);
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 4L), Map.of(STICKS, 2L));
        job.awaiting(Component.literal("4 x quelque chose"));
        assertTrue(job.awaitingReturn());
        dispatch(job, holder);
        assertFalse(job.awaitingReturn());
        assertEquals(CraftingJob.State.RUNNING, job.state());
    }

    @Test
    void aPartialRefusalWarnsOncePerKeyAndPerJob() {
        FakeHolder holder = new FakeHolder(0, STICKS);
        holder.remainder = concrete -> Map.of(key(Items.OAK_PLANKS), 1L); // une planche livree, une refusee, a chaque fois
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 10L), Map.of(STICKS, 5L));
        JobDispatcher dispatcher = new JobDispatcher();
        StorageNetwork network = network(holder);
        dispatcher.dispatch(null, network, job);
        dispatcher.dispatch(null, network, job);
        dispatcher.dispatch(null, network, job);
        assertEquals(3, holder.runs.size(), "le porteur est bien sollicite a chaque passage");
        assertEquals(1, dispatcher.refusalWarnings(), "mais un seul avertissement pour cette cle");
        dispatcher.forget(); // une autre tache : un nouvel avertissement
        dispatcher.dispatch(null, network, job);
        assertEquals(2, dispatcher.refusalWarnings());
    }

    @Test
    void aRefusedStepIsNotRetriedWithinTheSameCall() {
        // le fer est refuse par sa machine ; les batons partent chez un porteur complaisant : 3 operations en 5 passages possibles
        FakeHolder refusing = new FakeHolder(0, IRON);
        refusing.remainder = Pattern::inputs;
        FakeHolder willing = new FakeHolder(0, STICKS);
        CraftingJob job = jobOf(Map.of(key(Items.RAW_IRON), 1L, key(Items.OAK_PLANKS), 6L), Map.of(IRON, 1L, STICKS, 3L));
        assertEquals(3, new JobDispatcher().dispatch(null, network(refusing, willing), job, 5));
        assertEquals(1, refusing.runs.size(), "le fer refuse n'est confie qu'une fois pour tout l'appel");
        assertEquals(1, refusing.readinessChecks, "et le porteur n'est interroge qu'une fois pour cette etape");
        assertEquals(3, willing.runs.size(), "les autres etapes continuent d'etre essayees");
        assertEquals(Map.of(IRON, 1L), job.steps(), "le fer reste a lancer pour le prochain appel");
        assertEquals(Map.of(key(Items.RAW_IRON), 1L), job.memory().view(), "rien n'est perdu");
        // l'appel suivant le retente
        new JobDispatcher().dispatch(null, network(refusing, willing), job, 5);
        assertEquals(2, refusing.runs.size());
    }

    @Test
    void aStepWithNoReadyHolderIsNotAskedAgainWithinTheSameCall() {
        FakeHolder busy = new FakeHolder(0, IRON).with(PatternHolder.Readiness.BUSY);
        FakeHolder willing = new FakeHolder(0, STICKS);
        CraftingJob job = jobOf(Map.of(key(Items.RAW_IRON), 1L, key(Items.OAK_PLANKS), 6L), Map.of(IRON, 1L, STICKS, 3L));
        assertEquals(3, new JobDispatcher().dispatch(null, network(busy, willing), job, 5));
        assertEquals(1, busy.readinessChecks, "le porteur occupe n'est interroge qu'une fois pour tout l'appel");
        assertTrue(busy.runs.isEmpty());
        assertEquals(3, willing.runs.size());
        assertNull(job.reason(), "des operations sont parties : pas de raison");
    }

    @Test
    void aHolderThatIsNotReadyForAStepIsNotAskedAgainWithinTheSameCall() {
        // P peut atteindre ~500 : trois porteurs de plus haute priorite sont occupes pour les batons, un seul est libre
        FakeHolder busy = new FakeHolder(9, STICKS).with(PatternHolder.Readiness.BUSY);
        FakeHolder noMachine = new FakeHolder(8, STICKS).with(PatternHolder.Readiness.NO_MACHINE);
        FakeHolder noEnergy = new FakeHolder(7, STICKS).with(PatternHolder.Readiness.NO_ENERGY);
        FakeHolder willing = new FakeHolder(0, STICKS);
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 100L), Map.of(STICKS, 50L));
        assertEquals(50, new JobDispatcher().dispatch(null, network(busy, noMachine, noEnergy, willing), job, 50));
        assertEquals(50, willing.runs.size());
        assertEquals(1, busy.readinessChecks, "un porteur occupe n'est interroge qu'une fois pour tout l'appel, pas une fois par passage");
        assertEquals(1, noMachine.readinessChecks);
        assertEquals(1, noEnergy.readinessChecks);
        assertEquals(50, willing.readinessChecks, "le porteur libre est interroge une fois par operation qu'il recoit");
    }

    @Test
    void aHolderBusyAfterItsOperationIsAskedOnceMoreAndThenLeftAlone() {
        // chacun prend une operation puis se declare occupe : 8 porteurs, 8 operations, mais pas 8 x 8 questions
        List<FakeHolder> holders = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            holders.add(new FakeHolder(0, STICKS).busyAfterRun());
        }
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 100L), Map.of(STICKS, 50L));
        assertEquals(8, new JobDispatcher().dispatch(null, network(holders.toArray(new PatternHolder[0])), job, 50));
        int checks = holders.stream().mapToInt(holder -> holder.readinessChecks).sum();
        assertEquals(16, checks, "une question pour envoyer l'operation, une pour le voir occupe : 2 par porteur");
        holders.forEach(holder -> assertEquals(1, holder.runs.size()));
    }

    @Test
    void aHolderStillReadyAfterItsOperationReceivesTheNextOnesInTheSameCall() {
        // un fournisseur devant un four qui a de la place : P = 3, un seul porteur, trois operations
        FakeHolder furnace = new FakeHolder(0, IRON);
        CraftingJob job = jobOf(Map.of(key(Items.RAW_IRON), 64L), Map.of(IRON, 64L));
        assertEquals(3, new JobDispatcher().dispatch(null, network(furnace), job, 3));
        assertEquals(3, furnace.runs.size(), "les trois operations du passage vont au seul porteur");
        assertEquals(3, furnace.readinessChecks, "une question par operation");
        assertEquals(Map.of(key(Items.RAW_IRON), 61L), job.memory().view());
    }

    @Test
    void twoStepsOnTwoMachinesAreServedInTurn() {
        // deux etapes vers deux machines toujours pretes (un four a grand tampon, une scierie) : P = 4, les envois alternent au lieu
        // d'aller tous a la premiere etape de la tache
        FakeHolder furnace = new FakeHolder(0, IRON);
        FakeHolder sawmill = new FakeHolder(0, PLANKS);
        Map<Pattern, Long> steps = new LinkedHashMap<>();
        steps.put(IRON, 64L);
        steps.put(PLANKS, 64L);
        CraftingJob job = jobOf(Map.of(key(Items.RAW_IRON), 64L, key(Items.OAK_LOG), 64L), steps);
        JobDispatcher dispatcher = new JobDispatcher();
        StorageNetwork network = network(furnace, sawmill);
        assertEquals(4, dispatcher.dispatch(null, network, job, 4));
        assertEquals(2, furnace.runs.size(), "le four recoit une operation sur deux");
        assertEquals(2, sawmill.runs.size(), "la scierie aussi");
        // l'appel suivant reprend apres la derniere etape servie : un seul envoi par appel va donc a chaque machine tour a tour
        assertEquals(1, dispatcher.dispatch(null, network, job));
        assertEquals(1, dispatcher.dispatch(null, network, job));
        assertEquals(3, furnace.runs.size());
        assertEquals(3, sawmill.runs.size());
    }

    @Test
    void atEqualPriorityTheLeastServedCarrierComesFirst() {
        // trois porteurs toujours prets : chacun recoit une operation avant qu'aucun n'en recoive deux
        FakeHolder a = new FakeHolder(0, STICKS), b = new FakeHolder(0, STICKS), c = new FakeHolder(0, STICKS);
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 100L), Map.of(STICKS, 50L));
        assertEquals(3, new JobDispatcher().dispatch(null, network(a, b, c), job, 3));
        assertEquals(List.of(1, 1, 1), List.of(a.runs.size(), b.runs.size(), c.runs.size()), "une operation chacun");
        assertEquals(5, new JobDispatcher().dispatch(null, network(a, b, c), job, 5));
        assertEquals(List.of(3, 3, 2), List.of(a.runs.size(), b.runs.size(), c.runs.size()), "puis deux, deux et une : l'ordre du reseau a egalite");
    }

    @Test
    void theHigherPriorityCarrierTakesEveryOperationWhileItIsReady() {
        FakeHolder low = new FakeHolder(0, STICKS);
        FakeHolder high = new FakeHolder(5, STICKS).room(2);
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 100L), Map.of(STICKS, 50L));
        assertEquals(4, new JobDispatcher().dispatch(null, network(low, high), job, 4));
        assertEquals(2, high.runs.size(), "la priorite haute d'abord, tant qu'elle a de la place");
        assertEquals(2, low.runs.size(), "le reste a la priorite basse");
    }

    @Test
    void aCarrierThatFillsUpLeavesTheRestToTheOthers() {
        // a prend deux operations (sa machine est alors pleine), b n'a pas de limite
        FakeHolder a = new FakeHolder(0, STICKS).room(2);
        FakeHolder b = new FakeHolder(0, STICKS);
        CraftingJob job = jobOf(Map.of(key(Items.OAK_PLANKS), 100L), Map.of(STICKS, 50L));
        assertEquals(6, new JobDispatcher().dispatch(null, network(a, b), job, 6));
        assertEquals(2, a.runs.size());
        assertEquals(4, b.runs.size());
        assertEquals(3, a.readinessChecks, "deux envois, puis un « occupe » qui l'ecarte pour le reste de l'appel");
    }

    private static CraftingJob jobWithBudgets(Map<CraftKey, Long> memory, Map<Pattern, Map<CraftKey, Long>> budgets, Pattern... steps) {
        CraftingMemory m = new CraftingMemory();
        memory.forEach(m::add);
        Map<Pattern, Long> ordered = new LinkedHashMap<>();
        for (Pattern step : steps) {
            ordered.put(step, 1L);
        }
        return new CraftingJob(key(Items.STICK), 4, m, ordered, budgets, null, 0);
    }

    @Test
    void anExactItemOutsideTheBudgetIsNotTaken() {
        // la memoire a les 2 planches des batons, mais le plan les a donnees a la cloture : le budget des batons n'en a pas
        FakeHolder holder = new FakeHolder(0, STICKS);
        CraftingJob job = jobWithBudgets(Map.of(key(Items.OAK_PLANKS), 2L), Map.of(STICKS, Map.of()), STICKS);
        dispatch(job, holder);
        assertTrue(holder.runs.isEmpty(), "rien n'est confie");
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.memory().view());
        assertEquals("gui.piko.craft.reason.stuck", reasonKey(job));
    }

    @Test
    void aProcessingStepAlsoStaysWithinItsBudget() {
        FakeHolder holder = new FakeHolder(0, IRON);
        CraftingJob job = jobWithBudgets(Map.of(key(Items.RAW_IRON), 1L), Map.of(IRON, Map.of()), IRON);
        dispatch(job, holder);
        assertTrue(holder.runs.isEmpty());
        CraftingJob funded = jobWithBudgets(Map.of(key(Items.RAW_IRON), 1L), Map.of(IRON, Map.of(key(Items.RAW_IRON), 1L)), IRON);
        dispatch(funded, holder);
        assertEquals(List.of(IRON), holder.runs);
    }

    @Test
    void theStepThatTheMemoryIsFundedForRunsAndTheOtherWaits() {
        // la cloture (4 planches de chene) et les batons (2 planches de chene exactes) se disputent 4 planches ; le plan a donne
        // les 4 a la cloture, les batons ont du bouleau (pas encore la) : seule la cloture part
        Pattern fence = proc(List.of(e(Items.OAK_PLANKS, 4)), List.of(e(Items.OAK_FENCE, 3)));
        FakeHolder holder = new FakeHolder(0, STICKS, fence);
        Map<Pattern, Map<CraftKey, Long>> budgets = Map.of(STICKS, Map.of(key(Items.BIRCH_PLANKS), 2L), fence, Map.of(key(Items.OAK_PLANKS), 4L));
        CraftingJob job = jobWithBudgets(Map.of(key(Items.OAK_PLANKS), 4L), budgets, STICKS, fence);
        dispatch(job, holder);
        assertEquals(List.of(fence), holder.runs, "les batons passent en premier dans la tache, mais ne sont pas finances");
        assertTrue(job.memory().isEmpty());
    }

    @Test
    void anOperationSpendsItsInputsFromTheBudget() {
        FakeHolder holder = new FakeHolder(0, STICKS);
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 4);
        Map<Pattern, Long> steps = new LinkedHashMap<>();
        steps.put(STICKS, 2L);
        CraftingJob job = new CraftingJob(key(Items.STICK), 8, m, steps, null, 0);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 4L), job.budget(STICKS));
        dispatch(job, holder);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.budget(STICKS), "2 planches sorties de la memoire, 2 de moins au budget");
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), job.memory().view());
        dispatch(job, holder);
        assertTrue(job.steps().isEmpty() && job.budget(STICKS).isEmpty());
    }

    @Test
    void aRemainderOnlySpendsWhatWasDelivered() {
        FakeHolder holder = new FakeHolder(0, STICKS);
        holder.remainder = concrete -> Map.of(key(Items.OAK_PLANKS), 1L); // une planche livree, une rendue
        CraftingJob job = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        dispatch(job, holder);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 1L), job.memory().view());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 1L), job.budget(STICKS), "2 au budget, 1 livree : 1 reste");
        CraftingJob whole = job(Map.of(key(Items.OAK_PLANKS), 2L), STICKS);
        FakeHolder refuser = new FakeHolder(0, STICKS);
        refuser.remainder = Pattern::inputs;
        dispatch(whole, refuser);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), whole.budget(STICKS), "rien livre : le budget ne bouge pas");
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), whole.memory().view());
    }

    // la grille que la tache tirerait de sa memoire pour ces batons qui substituent : deux de cette planche, au lieu de celles du motif
    private static CraftingPattern realSticks(Item planks) {
        CraftingMemory memory = new CraftingMemory();
        memory.add(key(planks), 2);
        return STICKS_SUB.allocate(memory, PLANK_ALTS);
    }

    // une grille que la recette ne connait pas : grille identique, resultat different par numero (number + 10 batons), donc des cles differentes
    // (l'egalite d'un motif compte le resultat) ; la recette ne confirme aucune d'elles
    private static CraftingPattern otherGrid(CraftingPattern grid, int number) {
        return new CraftingPattern(grid.grid(), new ItemStack(Items.STICK, number + 10), false);
    }

    /** Un verdict de recette compte : le nombre d'appels, et un verdict fixe. */
    private static final class CountingCheck implements Predicate<CraftingPattern> {
        final boolean verdict;
        int calls;

        CountingCheck(boolean verdict) {
            this.verdict = verdict;
        }

        @Override
        public boolean test(CraftingPattern grid) {
            calls++;
            return verdict;
        }
    }

    @Test
    void validatedGridIsCheckedOnce() {
        JobDispatcher dispatcher = new JobDispatcher();
        CraftingPattern spruce = realSticks(Items.SPRUCE_PLANKS);
        CraftingPattern birch = realSticks(Items.BIRCH_PLANKS);
        CountingCheck check = new CountingCheck(true);
        assertTrue(dispatcher.validated(STICKS_SUB, spruce, check));
        assertTrue(dispatcher.validated(STICKS_SUB, spruce, check));
        assertTrue(dispatcher.validated(STICKS_SUB, realSticks(Items.SPRUCE_PLANKS), check), "la cle est le contenu de la grille, pas l'objet");
        assertEquals(1, check.calls, "la meme grille reelle n'est reverifiee qu'une fois");
        assertTrue(dispatcher.validated(STICKS_SUB, birch, check));
        assertEquals(2, check.calls, "une autre grille reelle du meme motif est verifiee de nouveau");
        assertTrue(dispatcher.validated(STICKS_SUB, birch, check) && dispatcher.validated(STICKS_SUB, spruce, check));
        assertEquals(2, check.calls, "et les deux sont retenues");
    }

    @Test
    void forgetClearsValidatedGrids() {
        JobDispatcher dispatcher = new JobDispatcher();
        CraftingPattern spruce = realSticks(Items.SPRUCE_PLANKS);
        CountingCheck yes = new CountingCheck(true);
        assertTrue(dispatcher.validated(STICKS_SUB, spruce, yes));
        dispatcher.forget();
        assertTrue(dispatcher.validated(STICKS_SUB, spruce, yes));
        assertEquals(2, yes.calls, "une tache nouvelle revoit la recette : forget() a vide les grilles validees");
        // un « non » n'est pas retenu : la recette peut changer (rechargement des donnees), on redemande a chaque passage
        CountingCheck no = new CountingCheck(false);
        CraftingPattern birch = realSticks(Items.BIRCH_PLANKS);
        assertFalse(dispatcher.validated(STICKS_SUB, birch, no));
        assertFalse(dispatcher.validated(STICKS_SUB, birch, no));
        assertEquals(2, no.calls);
    }

    @Test
    void validatedGridsAreKeptPerPatternAndBounded() {
        JobDispatcher dispatcher = new JobDispatcher();
        CraftingPattern spruce = realSticks(Items.SPRUCE_PLANKS);
        CountingCheck check = new CountingCheck(true);
        assertTrue(dispatcher.validated(STICKS_SUB, spruce, check));
        assertTrue(dispatcher.validated(STICKS, spruce, check));
        assertEquals(2, check.calls, "le verdict est retenu par motif : un autre motif a sa propre memoire");
        // au-dela de la borne, un « oui » n'est plus retenu (il est redemande) : la memoire du repartiteur ne croit pas sans fin
        CountingCheck many = new CountingCheck(true);
        int grids = JobDispatcher.MAX_VALIDATED + 5;
        for (int i = 0; i < grids; i++) {
            assertTrue(dispatcher.validated(STICKS_SUB, otherGrid(spruce, i), many));
        }
        assertEquals(grids, many.calls, "des grilles toutes differentes (le resultat change) : chacune est verifiee");
        assertTrue(dispatcher.validated(STICKS_SUB, otherGrid(spruce, 0), many));
        assertEquals(grids, many.calls, "l'une des premieres est retenue");
        assertTrue(dispatcher.validated(STICKS_SUB, otherGrid(spruce, grids - 1), many));
        assertEquals(grids + 1, many.calls, "la derniere, au-dela de la borne, n'a pas ete retenue");
    }
}

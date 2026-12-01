package fr.piko.storage.craft;

import static fr.piko.storage.craft.CraftFixtures.e;
import static fr.piko.storage.craft.CraftFixtures.proc;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.storage.CraftingPattern;
import fr.piko.storage.Pattern;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

class CraftingJobTest {
    static CraftingPattern craft(Map<Integer, Item> cells, Item result, int count) {
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(cells.containsKey(i) ? new ItemStack(cells.get(i)) : ItemStack.EMPTY);
        }
        return new CraftingPattern(grid, new ItemStack(result, count));
    }

    static final CraftingPattern PLANKS = craft(Map.of(0, Items.OAK_LOG), Items.OAK_PLANKS, 4);
    static final CraftingPattern STICKS = craft(Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS), Items.STICK, 4);

    static CraftKey key(Item item) {
        return CraftKey.of(new ItemStack(item));
    }

    // 2 planches en memoire, un seul pas : STICKS (2 planches -> 4 batons), objectif 4 batons
    CraftingJob job() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 2);
        return new CraftingJob(key(Items.STICK), 4, m, new LinkedHashMap<>(Map.of(STICKS, 1L)), null, 0);
    }

    static CraftingJob roundTrip(CraftingJob job) {
        return CraftingJob.CODEC.parse(NbtOps.INSTANCE, CraftingJob.CODEC.encodeStart(NbtOps.INSTANCE, job).getOrThrow()).getOrThrow();
    }

    @Test
    void acceptCapsAtAwaited() {
        CraftingJob j = job();
        assertEquals(Map.of(STICKS, 1L), j.steps());
        j.memory().takeAll(STICKS.inputs());
        j.dispatched(STICKS);
        assertEquals(4, j.accept(key(Items.STICK), 10, true));            // simuler...
        assertEquals(Map.of(key(Items.STICK), 4L), j.awaited());           // ...ne change rien
        assertEquals(4, j.accept(key(Items.STICK), 10, false));
        assertTrue(j.awaited().isEmpty());
        assertEquals(0, j.accept(key(Items.STICK), 1, false));
        assertTrue(j.finished());
    }

    @Test
    void stopClearsEverythingButMemory() {
        CraftingJob j = job();
        j.stop();
        assertEquals(CraftingJob.State.RESTITUTION, j.state());
        assertTrue(j.steps().isEmpty());
        assertEquals(0, j.accept(key(Items.STICK), 4, false));
        assertEquals(2, j.memory().get(key(Items.OAK_PLANKS)));
    }

    @Test
    void codecRoundTrip() {
        CraftingJob j = job();
        j.memory().takeAll(STICKS.inputs());
        j.dispatched(STICKS);
        CraftingJob back = roundTrip(j);
        assertEquals(j.target(), back.target());
        assertEquals(j.awaited(), back.awaited());
        assertEquals(j.steps(), back.steps());
        assertEquals(j.memory().view(), back.memory().view());
        assertEquals(j.doneOps(), back.doneOps());
        assertEquals(j.state(), back.state());
    }

    // --- Regles que le brief ne fixe pas ---

    @Test
    void acceptIgnoresWhatIsNotAwaited() {
        CraftingJob j = job();
        j.memory().takeAll(STICKS.inputs());
        j.dispatched(STICKS);
        assertEquals(0, j.accept(key(Items.DIAMOND), 5, false));
        assertEquals(0, j.accept(key(Items.STICK), 0, false));
        assertEquals(0, j.accept(key(Items.STICK), -3, false));
        assertEquals(Map.of(key(Items.STICK), 4L), j.awaited());
        assertEquals(0, j.memory().get(key(Items.DIAMOND)));
    }

    @Test
    void acceptTakesOnlyWhatIsStillAwaited() {
        CraftingJob j = job();
        j.memory().takeAll(STICKS.inputs());
        j.dispatched(STICKS);
        assertEquals(3, j.accept(key(Items.STICK), 3, false));
        assertEquals(Map.of(key(Items.STICK), 1L), j.awaited());
        assertEquals(3, j.memory().get(key(Items.STICK)));
        assertFalse(j.finished());
        assertEquals(1, j.accept(key(Items.STICK), 7, false));
        assertEquals(4, j.memory().get(key(Items.STICK)));
        assertTrue(j.finished());
    }

    @Test
    void dispatchedCountsDownAndAddsOutputsToAwaited() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_LOG), 2);
        CraftingJob j = new CraftingJob(key(Items.OAK_PLANKS), 8, m, new LinkedHashMap<>(Map.of(PLANKS, 2L)), null, 5);
        assertEquals(2, j.totalOps());
        assertEquals(0, j.doneOps());
        j.memory().takeAll(PLANKS.inputs());
        j.dispatched(PLANKS);
        assertEquals(Map.of(PLANKS, 1L), j.steps());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 4L), j.awaited());
        assertEquals(1, j.doneOps());
        j.memory().takeAll(PLANKS.inputs());
        j.dispatched(PLANKS);
        assertTrue(j.steps().isEmpty());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 8L), j.awaited());
        assertEquals(2, j.doneOps());
        assertEquals(2, j.totalOps());
    }

    @Test
    void dispatchedOfUnknownPatternChangesNothing() {
        CraftingJob j = job();
        j.dispatched(PLANKS);
        assertEquals(Map.of(STICKS, 1L), j.steps());
        assertTrue(j.awaited().isEmpty());
        assertEquals(0, j.doneOps());
    }

    @Test
    void finishedNeedsNoStepLeftAndTheTargetInMemory() {
        CraftingJob j = job();
        assertFalse(j.finished());                       // il reste une etape
        j.memory().takeAll(STICKS.inputs());
        j.dispatched(STICKS);
        assertFalse(j.finished());                       // plus d'etape, mais la cible (4 batons) n'est pas encore en memoire
        j.accept(key(Items.STICK), 4, false);
        assertTrue(j.finished());
        // la cible demandee est plus grande que ce qui est en memoire
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.STICK), 4);
        assertFalse(new CraftingJob(key(Items.STICK), 8, m, new LinkedHashMap<>(), null, 0).finished());
        assertTrue(new CraftingJob(key(Items.STICK), 4, m, new LinkedHashMap<>(), null, 0).finished());
    }

    // 2 planches -> 4 batons et 1 charbon « a chance » : l'operation attend les deux sorties
    private static final Pattern STICKS_AND_CHANCE = proc(List.of(e(Items.OAK_PLANKS, 2)), List.of(e(Items.STICK, 4), e(Items.COAL, 1)));

    // la tache de 4 batons dont l'operation unique est partie : 4 batons et 1 charbon sont attendus
    private static CraftingJob chanceJob() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 2);
        CraftingJob j = new CraftingJob(key(Items.STICK), 4, m, new LinkedHashMap<>(Map.of(STICKS_AND_CHANCE, 1L)), null, 0);
        j.memory().takeAll(STICKS_AND_CHANCE.inputs());
        j.dispatched(STICKS_AND_CHANCE);
        return j;
    }

    @Test
    void finishedEvenIfASecondaryOutputIsStillAwaited() {
        // une sortie a chance qui ne tombe pas ne bloque pas la tache : la cible est la, plus aucune etape (comme AE2)
        CraftingJob j = chanceJob();
        assertEquals(Map.of(key(Items.STICK), 4L, key(Items.COAL), 1L), j.awaited());
        assertFalse(j.finished());                       // la cible n'est pas encore revenue
        j.accept(key(Items.STICK), 4, false);
        assertEquals(Map.of(key(Items.COAL), 1L), j.awaited(), "le charbon est encore attendu");
        assertTrue(j.finished(), "la cible est en memoire et plus rien n'est a lancer");
    }

    @Test
    void notFinishedWhileTheTargetIsIncompleteEvenWithTheSecondaryOutput() {
        CraftingJob j = chanceJob();
        j.accept(key(Items.COAL), 1, false);             // la sortie a chance est tombee, pas toute la cible
        j.accept(key(Items.STICK), 3, false);
        assertFalse(j.finished());
    }

    @Test
    void notFinishedWhileAStepRemainsEvenWithTheTargetInMemory() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.STICK), 4);
        m.add(key(Items.OAK_PLANKS), 2);
        CraftingJob j = new CraftingJob(key(Items.STICK), 4, m, new LinkedHashMap<>(Map.of(STICKS_AND_CHANCE, 1L)), null, 0);
        assertFalse(j.finished(), "il reste une etape a lancer");
    }

    @Test
    void droppingTheAwaitedClearsThemAndReportsWhatWasDropped() {
        CraftingJob j = chanceJob();
        j.accept(key(Items.STICK), 4, false);
        assertEquals(Map.of(key(Items.COAL), 1L), j.dropAwaited(), "ce qui n'est pas venu est rendu a l'appelant, pour le journal");
        assertTrue(j.awaited().isEmpty());
        assertEquals(0, j.accept(key(Items.COAL), 1, false), "ce qui revient ensuite n'est plus pris par la tache");
        assertTrue(j.dropAwaited().isEmpty());
        assertEquals(4, j.memory().get(key(Items.STICK)), "la memoire ne bouge pas");
    }

    @Test
    void stoppedJobIsNeverFinished() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.STICK), 4);
        CraftingJob j = new CraftingJob(key(Items.STICK), 4, m, new LinkedHashMap<>(), null, 0);
        assertTrue(j.finished());
        j.stop();
        assertFalse(j.finished());
        assertEquals(4, j.memory().get(key(Items.STICK)));
    }

    @Test
    void stopAlsoClearsAwaitedAndTheReason() {
        CraftingJob j = job();
        j.memory().takeAll(STICKS.inputs());
        j.dispatched(STICKS);
        j.waiting(Component.literal("attente"));
        j.stop();
        assertTrue(j.awaited().isEmpty());
        assertTrue(j.steps().isEmpty());
        assertNull(j.reason());
        assertEquals(CraftingJob.State.RESTITUTION, j.state());
    }

    @Test
    void waitingSetsAndClearsTheReason() {
        CraftingJob j = job();
        assertEquals(CraftingJob.State.RUNNING, j.state());
        assertNull(j.reason());
        Component reason = Component.literal("manque d'energie");
        j.waiting(reason);
        assertEquals(CraftingJob.State.WAITING, j.state());
        assertSame(reason, j.reason());
        j.waiting(null);
        assertEquals(CraftingJob.State.RUNNING, j.state());
        assertNull(j.reason());
    }

    @Test
    void waitingNeverLeavesRestitution() {
        CraftingJob j = job();
        j.stop();
        j.waiting(null);
        assertEquals(CraftingJob.State.RESTITUTION, j.state());
        j.waiting(Component.literal("x"));
        assertEquals(CraftingJob.State.RESTITUTION, j.state());
        assertNull(j.reason());
    }

    @Test
    void restitutionJobHasNoTargetAndKeepsItsMemory() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_LOG), 3);
        CraftingJob j = CraftingJob.restitution(m, UUID.randomUUID());
        assertNull(j.target());
        assertEquals(CraftingJob.State.RESTITUTION, j.state());
        assertTrue(j.steps().isEmpty());
        assertTrue(j.awaited().isEmpty());
        assertNull(j.launcher());
        assertFalse(j.finished());
        assertEquals(0, j.accept(key(Items.OAK_LOG), 5, false));
        assertEquals(3, j.memory().get(key(Items.OAK_LOG)));
    }

    @Test
    void constructorCopiesTheStepsAndDropsEmptyOnes() {
        Map<Pattern, Long> source = new LinkedHashMap<>();
        source.put(PLANKS, 2L);
        source.put(STICKS, 0L);
        CraftingJob j = new CraftingJob(key(Items.STICK), 4, new CraftingMemory(), Map.copyOf(source), null, 0);
        source.put(PLANKS, 99L);
        assertEquals(Map.of(PLANKS, 2L), j.steps());
        assertEquals(2, j.totalOps());
        assertThrows(UnsupportedOperationException.class, () -> j.steps().clear());
        assertThrows(UnsupportedOperationException.class, () -> j.awaited().clear());
    }

    @Test
    void constructorKeepsTheOrderOfTheSteps() {
        Map<Pattern, Long> steps = new LinkedHashMap<>();
        steps.put(PLANKS, 1L);
        steps.put(STICKS, 1L);
        CraftingJob j = new CraftingJob(key(Items.STICK), 4, new CraftingMemory(), steps, null, 0);
        assertEquals(List.of(PLANKS, STICKS), List.copyOf(j.steps().keySet()));
    }

    @Test
    void codecKeepsLauncherStartTickAndProgress() {
        UUID launcher = UUID.randomUUID();
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_PLANKS), 2);
        m.add(key(Items.OAK_LOG), 1);
        Map<Pattern, Long> steps = new LinkedHashMap<>();
        steps.put(PLANKS, 3L);
        steps.put(STICKS, 5L);
        CraftingJob j = new CraftingJob(key(Items.STICK), 20, m, steps, launcher, 1234);
        j.memory().takeAll(PLANKS.inputs());
        j.dispatched(PLANKS);
        CraftingJob back = roundTrip(j);
        assertEquals(launcher, back.launcher());
        assertEquals(1234, back.startTick());
        assertEquals(20, back.amount());
        assertEquals(1, back.doneOps());
        assertEquals(8, back.totalOps());
        assertEquals(j.steps(), back.steps());
        assertEquals(List.of(PLANKS, STICKS), List.copyOf(back.steps().keySet()));
        assertEquals(j.awaited(), back.awaited());
        assertEquals(List.copyOf(j.memory().view().entrySet()), List.copyOf(back.memory().view().entrySet()));
    }

    @Test
    void codecDoesNotShareStateWithTheOriginal() {
        CraftingJob j = job();
        CraftingJob back = roundTrip(j);
        back.memory().take(key(Items.OAK_PLANKS), 2);
        back.stop();
        assertEquals(2, j.memory().get(key(Items.OAK_PLANKS)));
        assertEquals(Map.of(STICKS, 1L), j.steps());
        assertEquals(CraftingJob.State.RUNNING, j.state());
    }

    @Test
    void codecKeepsRestitutionWithoutTarget() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_LOG), 3);
        CraftingJob back = roundTrip(CraftingJob.restitution(m, UUID.randomUUID()));
        assertNull(back.target());
        assertNull(back.launcher());
        assertEquals(CraftingJob.State.RESTITUTION, back.state());
        assertEquals(m.view(), back.memory().view());
        assertTrue(back.steps().isEmpty());
        assertTrue(back.awaited().isEmpty());
    }

    @Test
    void codecKeepsWaitingStateButNotTheReason() {
        CraftingJob j = job();
        j.waiting(Component.literal("manque d'energie"));
        CraftingJob back = roundTrip(j);
        assertEquals(CraftingJob.State.WAITING, back.state());
        assertNull(back.reason());
    }

    @Test
    void codecRefusesAnUnknownStateInsteadOfThrowing() {
        var tag = (CompoundTag) CraftingJob.CODEC.encodeStart(NbtOps.INSTANCE, job()).getOrThrow();
        tag.putString("state", "exploded");
        assertTrue(CraftingJob.CODEC.parse(NbtOps.INSTANCE, tag).result().isEmpty());
    }

    // --- lecture tolerante : une tache qui ne se lit pas en entier ne perd jamais sa memoire ---

    private static CompoundTag saved(CraftingJob job) {
        return (CompoundTag) CraftingJob.CODEC.encodeStart(NbtOps.INSTANCE, job).getOrThrow();
    }

    @Test
    void tolerantDecodeReadsAHealthyJobAsIs() {
        CraftingJob j = job();
        List<String> errors = new ArrayList<>();
        CraftingJob back = CraftingJob.decodeOrRestitution(NbtOps.INSTANCE, saved(j), errors::add);
        assertEquals(CraftingJob.State.RUNNING, back.state());
        assertEquals(key(Items.STICK), back.target());
        assertEquals(j.steps(), back.steps());
        assertEquals(j.memory().view(), back.memory().view());
        assertTrue(errors.isEmpty());
    }

    // un motif d'un genre inconnu (mod absent, version plus recente) : la tache ne peut plus continuer, mais ce qu'elle garde reste
    @Test
    void tolerantDecodeTurnsAnUnknownPatternKindIntoRestitutionHoldingTheMemory() {
        CompoundTag tag = saved(job());
        tag.getList("steps", Tag.TAG_COMPOUND).getCompound(0).getCompound("pattern").putString("kind", "alien");
        List<String> errors = new ArrayList<>();
        CraftingJob back = CraftingJob.decodeOrRestitution(NbtOps.INSTANCE, tag, errors::add);
        assertEquals(CraftingJob.State.RESTITUTION, back.state());
        assertNull(back.target());
        assertTrue(back.steps().isEmpty());
        assertTrue(back.awaited().isEmpty());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), back.memory().view());
        assertFalse(errors.isEmpty());
    }

    // un objet d'un mod absent dans la memoire : on garde tout le reste de la memoire
    @Test
    void tolerantDecodeKeepsTheReadableEntriesOfTheMemory() {
        CompoundTag tag = saved(job());
        ListTag memory = tag.getList("memory", Tag.TAG_COMPOUND);
        CompoundTag alien = memory.getCompound(0).copy();
        alien.getCompound("key").getCompound("stack").putString("id", "absent_mod:gadget");
        memory.add(alien);
        CraftingJob back = CraftingJob.decodeOrRestitution(NbtOps.INSTANCE, tag, error -> {});
        assertEquals(CraftingJob.State.RESTITUTION, back.state());
        assertEquals(Map.of(key(Items.OAK_PLANKS), 2L), back.memory().view());
    }

    @Test
    void tolerantDecodeGivesUpOnlyWhenEvenTheMemoryIsUnreadable() {
        List<String> errors = new ArrayList<>();
        assertNull(CraftingJob.decodeOrRestitution(NbtOps.INSTANCE, StringTag.valueOf("n'importe quoi"), errors::add));
        assertFalse(errors.isEmpty());
    }

    // --- ecriture tolerante : une tache qui ne s'encode pas en entier ne perd jamais sa memoire ---

    // un motif sans resultat ne s'encode pas (le codec du resultat refuse la pile vide)
    private static CraftingPattern unencodablePattern() {
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(i == 0 ? new ItemStack(Items.OAK_LOG) : ItemStack.EMPTY);
        }
        return new CraftingPattern(grid, ItemStack.EMPTY);
    }

    @Test
    void tolerantEncodeWritesAHealthyJobAsIs() {
        CraftingJob j = job();
        List<String> errors = new ArrayList<>();
        Tag written = CraftingJob.encodeOrRestitution(NbtOps.INSTANCE, j, errors::add);
        assertEquals(saved(j), written);
        assertTrue(errors.isEmpty());
    }

    @Test
    void tolerantEncodeWritesTheMemoryAsRestitutionWhenTheJobDoesNotEncode() {
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_LOG), 3);
        CraftingJob j = new CraftingJob(key(Items.STICK), 4, m, new LinkedHashMap<>(Map.of(unencodablePattern(), 1L)), null, 0);
        assertTrue(CraftingJob.CODEC.encodeStart(NbtOps.INSTANCE, j).result().isEmpty(), "le motif ne s'encode pas");
        List<String> errors = new ArrayList<>();
        Tag written = CraftingJob.encodeOrRestitution(NbtOps.INSTANCE, j, errors::add);
        assertFalse(errors.isEmpty());
        CraftingJob back = CraftingJob.CODEC.parse(NbtOps.INSTANCE, written).getOrThrow();
        assertEquals(CraftingJob.State.RESTITUTION, back.state());
        assertNull(back.target());
        assertTrue(back.steps().isEmpty());
        assertEquals(Map.of(key(Items.OAK_LOG), 3L), back.memory().view());
        assertEquals(Map.of(key(Items.OAK_LOG), 3L), j.memory().view(), "la tache d'origine n'est pas modifiee");
    }

    // meme la memoire ne s'encode pas (une cle sans objet) : rien a ecrire, et l'echec est signale deux fois
    @Test
    void tolerantEncodeGivesUpOnlyWhenEvenTheMemoryDoesNotEncode() {
        CraftingMemory m = new CraftingMemory();
        m.add(CraftKey.of(ItemStack.EMPTY), 1);
        CraftingJob j = new CraftingJob(key(Items.STICK), 4, m, new LinkedHashMap<>(), null, 0);
        List<String> errors = new ArrayList<>();
        assertNull(CraftingJob.encodeOrRestitution(NbtOps.INSTANCE, j, errors::add));
        assertEquals(2, errors.size(), "l'echec de la tache, puis celui de sa memoire");
    }

    // --- Identifiant : le mainteneur de stock retrouve sa tache par lui ---

    @Test
    void jobIdSurvivesCodec() {
        CraftingJob j = job();
        assertNotNull(j.id());
        assertEquals(j.id(), roundTrip(j).id());
        assertEquals(j.id(), saved(j).getUUID("id"), "ecrit sous \"id\"");
        assertFalse(job().id().equals(job().id()), "chaque tache a le sien");
    }

    // une tache sauvegardee avant l'identifiant se relit : elle en recoit un, tire au hasard
    @Test
    void oldJobWithoutIdGetsOne() {
        CompoundTag tag = saved(job());
        tag.remove("id");
        CraftingJob back = CraftingJob.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertNotNull(back.id());
        assertEquals(Map.of(STICKS, 1L), back.steps(), "le reste de la tache est intact");
        // un identifiant illisible vaut un identifiant absent : la tache continue, sans perdre ses etapes
        CompoundTag garbled = saved(job());
        garbled.putString("id", "pas-un-uuid");
        CraftingJob read = CraftingJob.CODEC.parse(NbtOps.INSTANCE, garbled).getOrThrow();
        assertNotNull(read.id());
        assertEquals(Map.of(STICKS, 1L), read.steps());
        assertEquals(CraftingJob.State.RUNNING, read.state());
    }

    // une tache qui ne se lit plus passe en restitution et garde son identifiant : le mainteneur la retrouve, et la voit finie
    @Test
    void restitutionKeepsJobId() {
        CraftingJob j = job();
        CompoundTag tag = saved(j);
        tag.getList("steps", Tag.TAG_COMPOUND).getCompound(0).getCompound("pattern").putString("kind", "alien");
        CraftingJob back = CraftingJob.decodeOrRestitution(NbtOps.INSTANCE, tag, error -> {});
        assertEquals(CraftingJob.State.RESTITUTION, back.state());
        assertEquals(j.id(), back.id());
        // sans identifiant, ou avec un identifiant illisible : un neuf, jamais nul
        CompoundTag without = tag.copy();
        without.remove("id");
        assertNotNull(CraftingJob.decodeOrRestitution(NbtOps.INSTANCE, without, error -> {}).id());
        CompoundTag garbled = tag.copy();
        garbled.putString("id", "pas-un-uuid");
        assertNotNull(CraftingJob.decodeOrRestitution(NbtOps.INSTANCE, garbled, error -> {}).id());
        // l'ecriture de secours (tache qui ne s'encode pas) garde l'identifiant aussi
        CraftingMemory m = new CraftingMemory();
        m.add(key(Items.OAK_LOG), 3);
        CraftingJob unencodable = new CraftingJob(key(Items.STICK), 4, m, new LinkedHashMap<>(Map.of(unencodablePattern(), 1L)), null, 0);
        Tag written = CraftingJob.encodeOrRestitution(NbtOps.INSTANCE, unencodable, error -> {});
        assertEquals(unencodable.id(), CraftingJob.CODEC.parse(NbtOps.INSTANCE, written).getOrThrow().id());
    }

    // --- Budgets : ce que chaque etape peut prendre de la memoire ---

    static CraftingJob twoSteps(Map<Pattern, Map<CraftKey, Long>> budgets) {
        Map<Pattern, Long> steps = new LinkedHashMap<>();
        steps.put(PLANKS, 1L);
        steps.put(STICKS, 3L);
        return new CraftingJob(key(Items.STICK), 12, new CraftingMemory(), steps, budgets, null, 0);
    }

    @Test
    void withoutBudgetsEachStepGetsItsExactInputsTimesItsOperations() {
        // la forme de la phase 1 : 3 fois les batons (2 planches chacun) et 1 fois les planches (1 buche)
        CraftingJob j = twoSteps(Map.of());
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), j.budget(PLANKS));
        assertEquals(Map.of(key(Items.OAK_PLANKS), 6L), j.budget(STICKS));
        CraftingJob legacy = new CraftingJob(key(Items.STICK), 4, new CraftingMemory(), new LinkedHashMap<>(Map.of(STICKS, 2L)), null, 0);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 4L), legacy.budget(STICKS));
    }

    @Test
    void planBudgetsAreKeptAndAnUnlistedStepGetsTheDefault() {
        Map<Pattern, Map<CraftKey, Long>> budgets = new LinkedHashMap<>();
        budgets.put(STICKS, new LinkedHashMap<>(Map.of(key(Items.BIRCH_PLANKS), 4L, key(Items.OAK_PLANKS), 2L)));
        budgets.put(CHEST_NOT_A_STEP, Map.of(key(Items.OAK_LOG), 9L));
        CraftingJob j = twoSteps(budgets);
        assertEquals(Map.of(key(Items.BIRCH_PLANKS), 4L, key(Items.OAK_PLANKS), 2L), j.budget(STICKS));
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), j.budget(PLANKS), "une etape que le plan ne decrit pas : ses entrees exactes");
        assertTrue(j.budget(CHEST_NOT_A_STEP).isEmpty(), "un budget sans etape est ecarte");
    }

    static final CraftingPattern CHEST_NOT_A_STEP = craft(Map.of(0, Items.OAK_PLANKS, 1, Items.OAK_PLANKS, 2, Items.OAK_PLANKS), Items.CHEST, 1);

    @Test
    void spendLowersTheBudgetPerKeyAndDropsEmptyEntries() {
        CraftingJob j = twoSteps(Map.of());
        j.spend(STICKS, Map.of(key(Items.OAK_PLANKS), 2L));
        assertEquals(Map.of(key(Items.OAK_PLANKS), 4L), j.budget(STICKS));
        j.spend(STICKS, Map.of(key(Items.OAK_PLANKS), 4L, key(Items.BIRCH_PLANKS), 3L, key(Items.STICK), 0L));
        assertTrue(j.budget(STICKS).isEmpty(), "a 0 l'entree disparait, jamais negative ; une cle hors budget est ignoree");
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), j.budget(PLANKS), "les autres etapes ne bougent pas");
        j.spend(CHEST_NOT_A_STEP, Map.of(key(Items.OAK_PLANKS), 1L)); // sans effet, sans erreur
    }

    @Test
    void anEmptiedBudgetIsNotRefilledWithTheDefault() {
        // une etape qui a tout depense mais a encore des operations : son budget reste vide, il ne revient pas au defaut
        CraftingJob j = twoSteps(Map.of());
        j.spend(STICKS, Map.of(key(Items.OAK_PLANKS), 6L));
        assertTrue(j.budget(STICKS).isEmpty());
        assertTrue(roundTrip(j).budget(STICKS).isEmpty(), "ni apres une sauvegarde");
    }

    @Test
    void aFinishedStepLosesItsBudgetAndStopClearsThemAll() {
        CraftingJob j = twoSteps(Map.of());
        j.memory().add(key(Items.OAK_LOG), 1);
        j.memory().takeAll(PLANKS.inputs());
        j.dispatched(PLANKS);
        assertTrue(j.budget(PLANKS).isEmpty(), "plus d'operation : plus de budget");
        j.dispatched(STICKS);
        assertEquals(Map.of(key(Items.OAK_PLANKS), 6L), j.budget(STICKS), "il reste 2 operations : le budget ne baisse que par spend");
        j.stop();
        assertTrue(j.budget(STICKS).isEmpty());
    }

    @Test
    void budgetsSurviveASaveAndLoad() {
        Map<Pattern, Map<CraftKey, Long>> budgets = new LinkedHashMap<>();
        budgets.put(STICKS, new LinkedHashMap<>(Map.of(key(Items.BIRCH_PLANKS), 4L, key(Items.SPRUCE_PLANKS), 2L)));
        budgets.put(PLANKS, new LinkedHashMap<>(Map.of(key(Items.OAK_LOG), 1L)));
        CraftingJob j = twoSteps(budgets);
        j.spend(STICKS, Map.of(key(Items.BIRCH_PLANKS), 1L));
        CraftingJob back = roundTrip(j);
        assertEquals(Map.of(key(Items.BIRCH_PLANKS), 3L, key(Items.SPRUCE_PLANKS), 2L), back.budget(STICKS));
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), back.budget(PLANKS));
        assertEquals(List.copyOf(j.steps().entrySet()), List.copyOf(back.steps().entrySet()));
    }

    @Test
    void aSavedJobWithoutBudgetsGetsTheDefaultOnLoad() {
        // une tache de la phase 1 n'a pas le champ « budgets » : chaque etape prend ses entrees exactes fois ses operations restantes
        Map<Pattern, Map<CraftKey, Long>> budgets = Map.of(STICKS, Map.of(key(Items.BIRCH_PLANKS), 6L));
        CompoundTag tag = (CompoundTag) CraftingJob.CODEC.encodeStart(NbtOps.INSTANCE, twoSteps(budgets)).getOrThrow();
        assertTrue(tag.contains("budgets"), "la tache d'aujourd'hui l'ecrit");
        tag.remove("budgets");
        CraftingJob old = CraftingJob.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(Map.of(key(Items.OAK_PLANKS), 6L), old.budget(STICKS));
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), old.budget(PLANKS));
    }

    // les lignes de budget d'un tag, par index d'etape
    private static Map<Integer, ListTag> budgetLinesByIndex(CompoundTag tag) {
        Map<Integer, ListTag> byIndex = new LinkedHashMap<>();
        for (Tag line : tag.getList("budgets", Tag.TAG_COMPOUND)) {
            CompoundTag compound = (CompoundTag) line;
            byIndex.put(compound.getInt("index"), compound.getList("amounts", Tag.TAG_COMPOUND));
        }
        return byIndex;
    }

    private static CompoundTag amountTag(CraftKey key, long amount) {
        return (CompoundTag) CraftingMemory.Contents.Entry.CODEC.encodeStart(NbtOps.INSTANCE, new CraftingMemory.Contents.Entry(key, amount)).getOrThrow();
    }

    // le tag de twoSteps(budgets) (PLANKS a l'index 0, STICKS a l'index 1), dont la ligne de budget de cet index porte ces montants
    private static CompoundTag twoStepsTagWithAmounts(int index, CompoundTag... amounts) {
        CompoundTag tag = saved(twoSteps(Map.of()));
        for (Tag line : tag.getList("budgets", Tag.TAG_COMPOUND)) {
            CompoundTag compound = (CompoundTag) line;
            if (compound.getInt("index") == index) {
                ListTag list = new ListTag();
                for (CompoundTag amount : amounts) {
                    list.add(amount);
                }
                compound.put("amounts", list);
            }
        }
        return tag;
    }

    @Test
    void budgetsAreSavedByStepIndex() {
        // les budgets sont donnes dans l'ordre inverse des etapes : la ligne se repere par son index, pas par sa place
        Map<Pattern, Map<CraftKey, Long>> budgets = new LinkedHashMap<>();
        budgets.put(STICKS, new LinkedHashMap<>(Map.of(key(Items.BIRCH_PLANKS), 4L, key(Items.SPRUCE_PLANKS), 2L)));
        budgets.put(PLANKS, new LinkedHashMap<>(Map.of(key(Items.OAK_LOG), 1L)));
        CraftingJob j = twoSteps(budgets);
        j.spend(STICKS, Map.of(key(Items.BIRCH_PLANKS), 1L));
        CompoundTag tag = saved(j);
        for (Tag line : tag.getList("budgets", Tag.TAG_COMPOUND)) {
            CompoundTag compound = (CompoundTag) line;
            assertTrue(compound.contains("index", Tag.TAG_ANY_NUMERIC), "la ligne porte l'index de son etape");
            assertFalse(compound.contains("pattern"), "et plus le motif, deja ecrit dans les etapes");
        }
        assertEquals(Set.of(0, 1), budgetLinesByIndex(tag).keySet());
        assertEquals(1, budgetLinesByIndex(tag).get(0).size(), "l'index 0 est PLANKS : une buche");
        assertEquals(2, budgetLinesByIndex(tag).get(1).size(), "l'index 1 est STICKS : bouleau et epicea");
        CraftingJob back = roundTrip(j);
        assertEquals(Map.of(key(Items.BIRCH_PLANKS), 3L, key(Items.SPRUCE_PLANKS), 2L), back.budget(STICKS));
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), back.budget(PLANKS));
        assertEquals(List.copyOf(j.steps().entrySet()), List.copyOf(back.steps().entrySet()));
        assertEquals(saved(j), saved(back), "relu puis reecrit : le meme tag");
    }

    @Test
    void budgetsInTheOldFormatStillLoad() {
        Map<Pattern, Map<CraftKey, Long>> budgets = Map.of(STICKS, Map.of(key(Items.BIRCH_PLANKS), 6L), PLANKS, Map.of(key(Items.OAK_LOG), 1L));
        CompoundTag tag = saved(twoSteps(budgets));
        CraftingJob byIndex = CraftingJob.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        // l'ancien format : chaque ligne porte le motif (copie de celui de l'etape) et pas d'index
        ListTag steps = tag.getList("steps", Tag.TAG_COMPOUND);
        for (Tag line : tag.getList("budgets", Tag.TAG_COMPOUND)) {
            CompoundTag compound = (CompoundTag) line;
            compound.put("pattern", steps.getCompound(compound.getInt("index")).getCompound("pattern").copy());
            compound.remove("index");
        }
        CraftingJob old = CraftingJob.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(Map.of(key(Items.BIRCH_PLANKS), 6L), old.budget(STICKS));
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), old.budget(PLANKS));
        assertEquals(byIndex.budget(STICKS), old.budget(STICKS));
        assertEquals(byIndex.budget(PLANKS), old.budget(PLANKS));
        // une fois relue, la tache s'ecrit dans le nouveau format
        CompoundTag rewritten = saved(old);
        assertEquals(Set.of(0, 1), budgetLinesByIndex(rewritten).keySet());
    }

    @Test
    void nonPositiveBudgetAmountsAreDroppedBeforeTheMerge() {
        CraftKey planks = key(Items.OAK_PLANKS);
        // 5 puis -5 : fusionnes d'abord ils feraient 0 et le budget serait perdu
        CraftingJob merged = CraftingJob.CODEC.parse(NbtOps.INSTANCE, twoStepsTagWithAmounts(1, amountTag(planks, 5), amountTag(planks, -5))).getOrThrow();
        assertEquals(Map.of(planks, 5L), merged.budget(STICKS));
        // -5 puis 5 : meme chose dans l'autre ordre
        CraftingJob reversed = CraftingJob.CODEC.parse(NbtOps.INSTANCE, twoStepsTagWithAmounts(1, amountTag(planks, -5), amountTag(planks, 5))).getOrThrow();
        assertEquals(Map.of(planks, 5L), reversed.budget(STICKS));
        // une seule ligne a 0 : un budget vide, qui ne revient pas au defaut
        CraftingJob empty = CraftingJob.CODEC.parse(NbtOps.INSTANCE, twoStepsTagWithAmounts(1, amountTag(planks, 0))).getOrThrow();
        assertTrue(empty.budget(STICKS).isEmpty());
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), empty.budget(PLANKS), "les autres lignes ne bougent pas");
    }

    @Test
    void aBudgetOfAnUnknownStepIsDroppedOnLoad() {
        // on retire la DERNIERE etape du tag : l'index 1 sort de la liste, sa ligne est ecartee, celle de l'index 0 reste
        CompoundTag tag = saved(twoSteps(Map.of()));
        ListTag steps = tag.getList("steps", Tag.TAG_COMPOUND);
        steps.remove(steps.size() - 1);
        assertEquals(2, tag.getList("budgets", Tag.TAG_COMPOUND).size());
        CraftingJob loaded = CraftingJob.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(List.of(PLANKS), List.copyOf(loaded.steps().keySet()));
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), loaded.budget(PLANKS));
        assertTrue(loaded.budget(STICKS).isEmpty());
        assertEquals(Set.of(0), budgetLinesByIndex(saved(loaded)).keySet(), "la ligne ecartee n'est pas reecrite");
    }

    private static ListTag oneAmount(CraftKey key, long amount) {
        ListTag list = new ListTag();
        list.add(amountTag(key, amount));
        return list;
    }

    @Test
    void aBudgetLineWithABadOrMissingIndexIsDropped() {
        CompoundTag tag = saved(twoSteps(Map.of()));
        ListTag lines = tag.getList("budgets", Tag.TAG_COMPOUND);
        CompoundTag negative = new CompoundTag();
        negative.putInt("index", -1);
        negative.put("amounts", oneAmount(key(Items.DIAMOND), 99));
        CompoundTag neither = new CompoundTag();
        neither.put("amounts", oneAmount(key(Items.DIAMOND), 99));
        lines.add(negative);
        lines.add(neither);
        CraftingJob loaded = CraftingJob.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(Map.of(key(Items.OAK_LOG), 1L), loaded.budget(PLANKS));
        assertEquals(Map.of(key(Items.OAK_PLANKS), 6L), loaded.budget(STICKS));
    }
}

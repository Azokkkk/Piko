package fr.piko.test;

import fr.piko.Piko;
import fr.piko.network.CraftJobsPayload;
import fr.piko.network.TerminalJobsPayload;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.Pattern;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingMemory;
import fr.piko.storage.craft.CraftingService.Status;
import fr.piko.test.AutocraftGameTests.StubCpu;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * La ligne des taches en cours du terminal de fabrication, cote serveur : le paquet qui part au client (quelles taches, dans quel ordre, a
 * qui elles sont, qui les a lancees, ses bornes) et les menus qui l'envoient (le terminal de fabrication sans fil, pas le terminal ordinaire).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class JobStripGameTests {
    private static final UUID ALICE = UUID.nameUUIDFromBytes("piko_ligne_alice".getBytes(StandardCharsets.UTF_8));
    private static final UUID BRUNO = UUID.nameUUIDFromBytes("piko_ligne_bruno".getBytes(StandardCharsets.UTF_8));

    /** Les noms que le serveur connait : Alice et Bruno ; un inconnu n'a pas de nom (le paquet dit alors « ? »). */
    @Nullable
    private static String name(UUID id) {
        return id.equals(ALICE) ? "Alice" : id.equals(BRUNO) ? "Bruno" : null;
    }

    /** Planches -> 4 batons : le motif des taches de test. */
    private static Pattern sticks() {
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(i == 0 || i == 3 ? new ItemStack(Items.OAK_PLANKS) : ItemStack.EMPTY);
        }
        return new CraftingPattern(grid, new ItemStack(Items.STICK, 4));
    }

    /** Une tache de {@code amount} batons en {@code operations} operations, lancee par {@code launcher} au tick {@code start}. */
    private static CraftingJob job(long amount, long operations, @Nullable UUID launcher, long start) {
        return new CraftingJob(AutocraftGameTests.key(Items.STICK), amount, new CraftingMemory(), new LinkedHashMap<>(Map.of(sticks(), operations)),
                launcher, start);
    }

    private static StubCpu busy(GameTestHelper helper, int x, CraftingJob job) {
        StubCpu cpu = StubCpu.idle(helper.absolutePos(new BlockPos(x, 1, 4)));
        cpu.start(job);
        return cpu;
    }

    /**
     * Trois taches (Alice, Bruno, un automatisme), une unite libre et une restitution : la ligne a les trois taches, de la plus ancienne a
     * la plus recente. Alice ne voit « a moi » que sur la sienne, Bruno sur la sienne, l'automatisme n'est a personne et n'a pas de nom.
     */
    @GameTest(template = "empty")
    public static void theJobRowSaysWhoseJobItIs(GameTestHelper helper) {
        CraftingJob alice = job(8, 2, ALICE, 30);
        // 3 batons deja revenus des executants, une operation lancee : il en reste 5
        alice.memory().add(AutocraftGameTests.key(Items.STICK), 3);
        alice.dispatched(sticks());
        CraftingJob bruno = job(4, 1, BRUNO, 10);
        bruno.waiting(net.minecraft.network.chat.Component.literal("planches"));
        CraftingJob keeper = job(16, 4, null, 20);
        CraftingMemory leftovers = new CraftingMemory();
        leftovers.add(AutocraftGameTests.key(Items.COAL), 3);
        StubCpu returning = StubCpu.idle(helper.absolutePos(new BlockPos(5, 1, 4)));
        returning.start(CraftingJob.restitution(leftovers, UUID.randomUUID()));
        List<CraftingCpu> cpus = List.of(busy(helper, 0, alice), StubCpu.idle(helper.absolutePos(new BlockPos(1, 1, 4))), busy(helper, 2, bruno),
                returning, busy(helper, 3, keeper));

        TerminalJobsPayload seenByAlice = AutocraftGameTests.wire(helper, TerminalJobsPayload.STREAM_CODEC,
                TerminalJobsPayload.of(3, cpus, ALICE, JobStripGameTests::name));
        List<TerminalJobsPayload.Entry> rows = seenByAlice.jobs();
        helper.assertTrue(seenByAlice.containerId() == 3 && rows.size() == 3, "trois taches, ni l'unite libre ni la restitution : " + rows);
        helper.assertTrue(rows.get(0).cpu().equals(helper.absolutePos(new BlockPos(2, 1, 4)))
                && rows.get(1).cpu().equals(helper.absolutePos(new BlockPos(3, 1, 4)))
                && rows.get(2).cpu().equals(helper.absolutePos(new BlockPos(0, 1, 4))), "Bruno (tick 10), l'automatisme (20), Alice (30)");
        TerminalJobsPayload.Entry mine = rows.get(2);
        helper.assertTrue(mine.mine() && mine.launcher().equals(Optional.of("Alice")) && !mine.automatic(), "la tache d'Alice est a elle : " + mine);
        helper.assertTrue(mine.product().equals(AutocraftGameTests.key(Items.STICK)) && mine.amount() == 8 && mine.remaining() == 5
                && mine.done() == 1 && mine.total() == 2 && mine.state() == CraftJobsPayload.STATE_RUNNING, "8 batons, 5 restants, 1 operation sur 2 : " + mine);
        TerminalJobsPayload.Entry other = rows.get(0);
        helper.assertTrue(!other.mine() && other.launcher().equals(Optional.of("Bruno")) && other.state() == CraftJobsPayload.STATE_WAITING,
                "celle de Bruno n'est pas a Alice, elle attend : " + other);
        TerminalJobsPayload.Entry automatic = rows.get(1);
        helper.assertTrue(!automatic.mine() && automatic.automatic() && automatic.remaining() == 16, "l'automatisme n'est a personne : " + automatic);

        List<TerminalJobsPayload.Entry> seenByBruno = TerminalJobsPayload.of(3, cpus, BRUNO, JobStripGameTests::name).jobs();
        helper.assertTrue(seenByBruno.stream().filter(TerminalJobsPayload.Entry::mine).map(TerminalJobsPayload.Entry::cpu).toList()
                .equals(List.of(helper.absolutePos(new BlockPos(2, 1, 4)))), "Bruno ne voit que la sienne a lui : " + seenByBruno);

        // un lanceur que le serveur ne connait plus reste un joueur : « ? », jamais un automatisme
        CraftingJob stranger = job(1, 1, UUID.randomUUID(), 0);
        TerminalJobsPayload.Entry unknown = TerminalJobsPayload.of(1, List.of(busy(helper, 4, stranger)), ALICE, JobStripGameTests::name).jobs().getFirst();
        helper.assertTrue(!unknown.automatic() && unknown.launcher().equals(Optional.of(TerminalJobsPayload.UNKNOWN_NAME)) && !unknown.mine(),
                "un inconnu : " + unknown);
        helper.succeed();
    }

    /** Une tache relue d'un vieux monde, sans {@code launcher} dans son NBT, se montre comme celle d'un automatisme. */
    @GameTest(template = "empty")
    public static void anOldJobWithoutLauncherIsAnAutomation(GameTestHelper helper) {
        CompoundTag tag = (CompoundTag) CraftingJob.CODEC.encodeStart(NbtOps.INSTANCE, job(8, 2, ALICE, 0)).getOrThrow();
        helper.assertTrue(tag.contains("launcher"), "la tache neuve garde son lanceur");
        tag.remove("launcher");
        CraftingJob old = CraftingJob.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        TerminalJobsPayload.Entry entry = TerminalJobsPayload.of(1, List.of(busy(helper, 0, old)), ALICE, JobStripGameTests::name).jobs().getFirst();
        helper.assertTrue(entry.automatic() && !entry.mine() && entry.amount() == 8, "sans lanceur : un automatisme, a personne : " + entry);
        helper.succeed();
    }

    /** Le paquet ne porte aucun UUID : ni celui du joueur, ni celui des autres lanceurs (le serveur dit lui-meme « a moi »). */
    @GameTest(template = "empty")
    public static void theJobRowCarriesNoUuid(GameTestHelper helper) {
        List<CraftingCpu> cpus = List.of(busy(helper, 0, job(8, 2, ALICE, 0)), busy(helper, 1, job(4, 1, BRUNO, 1)));
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            TerminalJobsPayload.STREAM_CODEC.encode(buf, TerminalJobsPayload.of(1, cpus, ALICE, JobStripGameTests::name));
            for (UUID id : List.of(ALICE, BRUNO)) {
                ByteBuf raw = Unpooled.buffer(16).writeLong(id.getMostSignificantBits()).writeLong(id.getLeastSignificantBits());
                helper.assertTrue(ByteBufUtil.indexOf(raw, buf) < 0, "l'UUID " + id + " ne part pas en binaire");
                raw.release();
                String text = buf.toString(StandardCharsets.UTF_8);
                helper.assertTrue(!text.contains(id.toString()), "ni en texte");
            }
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    /**
     * Les bornes : 70 taches du reseau et une d'Alice, la plus recente : 64 partent, celle d'Alice comprise. Un paquet construit a la main
     * (ou forge) est coupe a 64, son nom a 32 caracteres, son etat inconnu se lit « en cours », son reste ne depasse pas la quantite.
     */
    @GameTest(template = "empty")
    public static void theJobRowIsBounded(GameTestHelper helper) {
        List<CraftingCpu> cpus = new ArrayList<>();
        for (int i = 0; i < 70; i++) {
            cpus.add(busy(helper, i, job(1, 1, BRUNO, i)));
        }
        cpus.add(busy(helper, 70, job(1, 1, ALICE, 1_000)));
        List<TerminalJobsPayload.Entry> sent = AutocraftGameTests.wire(helper, TerminalJobsPayload.STREAM_CODEC,
                TerminalJobsPayload.of(1, cpus, ALICE, JobStripGameTests::name)).jobs();
        helper.assertTrue(sent.size() == TerminalJobsPayload.MAX_JOBS, "64 taches : " + sent.size());
        helper.assertTrue(sent.getLast().mine() && sent.getLast().cpu().equals(helper.absolutePos(new BlockPos(70, 1, 4))),
                "celle d'Alice part, a sa place (la plus recente) : " + sent.getLast());

        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        String longName = "x".repeat(50);
        List<TerminalJobsPayload.Entry> many = new ArrayList<>();
        for (int i = 0; i < 70; i++) {
            many.add(new TerminalJobsPayload.Entry(pos, AutocraftGameTests.key(Items.STICK), 4, 9, 7, 3, 99, false, Optional.of(longName)));
        }
        TerminalJobsPayload forged = AutocraftGameTests.wire(helper, TerminalJobsPayload.STREAM_CODEC, new TerminalJobsPayload(1, many));
        TerminalJobsPayload.Entry first = forged.jobs().getFirst();
        helper.assertTrue(forged.jobs().size() == TerminalJobsPayload.MAX_JOBS, "coupe a 64 : " + forged.jobs().size());
        helper.assertTrue(first.launcher().orElseThrow().length() == TerminalJobsPayload.MAX_NAME, "nom coupe a 32 : " + first.launcher());
        helper.assertTrue(first.state() == CraftJobsPayload.STATE_RUNNING && first.remaining() == 4 && first.done() == 3,
                "etat inconnu en cours, reste et operations bornes : " + first);
        helper.succeed();
    }

    /**
     * Le terminal de fabrication sans fil envoie la ligne, pas le terminal ordinaire. Une fabrication lancee depuis le terminal sans fil
     * d'un joueur y est a lui, sous son nom ; un autre joueur la voit, mais pas comme la sienne.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theWirelessCraftingTerminalSendsTheJobRow(GameTestHelper helper) {
        CraftingTerminalGameTests.WirelessBench bench = CraftingTerminalGameTests.wireless(helper, "piko_ligne_sans_fil", InteractionHand.MAIN_HAND, 0);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        processor.getEnergy().setStored(0); // la tache garde sa reservation sans avancer
        TerminalMenu plain = AutocraftGameTests.terminalMenu(helper, AutocraftGameTests.fakePlayer(helper, "piko_ligne_autre", GameType.SURVIVAL));
        helper.assertTrue(bench.menu().sendsJobStrip() && !plain.sendsJobStrip(), "le terminal de fabrication l'envoie, le terminal ordinaire non");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(bench.menu().terminalJobs().jobs().isEmpty(), "rien ne tourne");
            network.insert(new ItemStack(Items.OAK_LOG), false);
            helper.assertTrue(bench.menu().launchCraft(new ItemStack(Items.STICK), 4, null).status() == Status.STARTED, "la fabrication demarre");
            List<TerminalJobsPayload.Entry> own = AutocraftGameTests.wire(helper, TerminalJobsPayload.STREAM_CODEC, bench.menu().terminalJobs()).jobs();
            helper.assertTrue(own.size() == 1 && own.getFirst().mine() && own.getFirst().launcher().equals(Optional.of("piko_ligne_sans_fil"))
                    && own.getFirst().cpu().equals(processor.getBlockPos()) && own.getFirst().remaining() == 4 && own.getFirst().total() == 2,
                    "sa tache, sous son nom, sur le processeur : " + own);
            List<TerminalJobsPayload.Entry> others = plain.terminalJobs().jobs();
            helper.assertTrue(others.size() == 1 && !others.getFirst().mine() && !others.getFirst().automatic(),
                    "l'autre joueur la voit, lancee par un joueur, pas par lui : " + others);
            bench.menu().cancelCraft(processor.getBlockPos());
        }).thenSucceed();
    }
}

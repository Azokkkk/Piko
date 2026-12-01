package fr.piko.test;

import fr.piko.Piko;
import fr.piko.block.MachineBlock;
import fr.piko.network.StockKeeperAmountPayload;
import fr.piko.network.StockKeeperSlotPayload;
import fr.piko.network.StockKeeperSyncPayload;
import fr.piko.network.StockKeeperSyncPayload.LineView;
import fr.piko.registry.PikoBlocks;
import fr.piko.storage.CraftingCoreBlockEntity;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StockKeeperBlockEntity;
import fr.piko.storage.StockKeeperBlockEntity.LineState;
import fr.piko.storage.StockKeeperBlockEntity.LineStatus;
import fr.piko.storage.StockKeeperMenu;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftPlan;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingJobs;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.CraftingService.Status;
import fr.piko.api.text.Grouping;
import fr.piko.storage.craft.StockRule;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le mainteneur de stock : ses passages, la tache qu'il retrouve, ses etats et son NBT. Meme reseau que {@link StorageGameTests}
 * (ordinateur (0,1,1), cable (1,1,1), lecteur (2,1,1)) ; le mainteneur est {@link #KEEPER}, sur l'ordinateur central. Les passages se
 * font par {@code keeper.pass()} ; seul le test de la spec attend les passages naturels (un toutes les 100 ticks).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StockKeeperGameTests {
    static final BlockPos KEEPER = new BlockPos(0, 2, 1);

    /** Pose un mainteneur sur l'ordinateur central ; ses lignes sont vides. */
    static StockKeeperBlockEntity keeper(GameTestHelper helper) {
        helper.setBlock(KEEPER, PikoBlocks.STOCK_KEEPER.get());
        return helper.getBlockEntity(KEEPER);
    }

    /** Un mainteneur dont la ligne 0 garde cet objet. */
    private static StockKeeperBlockEntity keeper(GameTestHelper helper, Item item, long target, long batch) {
        StockKeeperBlockEntity keeper = keeper(helper);
        line(helper, keeper, 0, AutocraftGameTests.key(item), target, batch);
        return keeper;
    }

    private static void line(GameTestHelper helper, StockKeeperBlockEntity keeper, int line, CraftKey key, long target, long batch) {
        helper.assertTrue(keeper.setKey(line, key), "la cle est acceptee sur la ligne " + line);
        keeper.setAmount(line, false, target);
        keeper.setAmount(line, true, batch);
    }

    private static void stock(GameTestHelper helper, Item item, int count) {
        helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(item, count), false).isEmpty(), count + " x " + item + " en stock");
    }

    /** Les unites du reseau qui portent une tache (une restitution comprise). */
    private static List<CraftingCpu> busy(GameTestHelper helper) {
        return CraftingJobs.in(helper.getLevel(), StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE)).members());
    }

    private static void assertState(GameTestHelper helper, StockKeeperBlockEntity keeper, int line, LineState state, long count) {
        LineStatus status = keeper.status(line);
        helper.assertTrue(status.state() == state && status.count() == count,
                "ligne " + line + " : " + state + " " + count + " attendu, " + status.state() + " " + status.count() + " " + status.detail().getString());
    }

    private static CompoundTag save(GameTestHelper helper, StockKeeperBlockEntity keeper) {
        return keeper.saveWithoutMetadata(helper.getLevel().registryAccess());
    }

    private static void load(GameTestHelper helper, StockKeeperBlockEntity keeper, CompoundTag tag) {
        keeper.loadWithComponents(tag, helper.getLevel().registryAccess());
    }

    /** La ligne 0 d'un tag de mainteneur ecrit par {@link #save} : de quoi y glisser un lien, ou une valeur que seul un monde ecrit a la main aurait. */
    private static CompoundTag firstLine(CompoundTag tag) {
        return tag.getList("lines", Tag.TAG_COMPOUND).getCompound(0);
    }

    // ------------------------------------------------------------------------------------------ les passages

    /**
     * Le test de la spec, avec les passages naturels : un processeur fait des batons ; le mainteneur en garde 8 par lots de 4. Le stock est
     * deja a 8 : un premier passage dit « suffisant » et ne lance rien. On retire les 8 batons : une relance de 4, puis une seconde de 4,
     * deux taches distinctes, et le stock revient a 8.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void keeperRelaunchesBelowThreshold(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        AtomicReference<StockKeeperBlockEntity> keeper = new AtomicReference<>();
        Set<UUID> launched = new HashSet<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.OAK_PLANKS, 20);
            stock(helper, Items.STICK, 8);
            keeper.set(keeper(helper, Items.STICK, 8, 4));
        }).thenWaitUntil(() -> assertState(helper, keeper.get(), 0, LineState.SATISFIED, 0)).thenExecute(() -> {
            helper.assertTrue(busy(helper).isEmpty() && keeper.get().jobId(0) == null, "le stock est atteint : aucune tache");
            ItemStack taken = AutocraftGameTests.live(helper).extract(new ItemStack(Items.STICK), 8, false);
            helper.assertTrue(taken.getCount() == 8, "les 8 batons sont retires du stock");
        }).thenWaitUntil(() -> {
            UUID id = keeper.get().jobId(0);
            if (id != null) {
                launched.add(id);
            }
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.STICK) == 8
                    && keeper.get().status(0).state() == LineState.SATISFIED, "le stock revient a 8 : " + keeper.get().status(0).state());
        }).thenExecute(() -> {
            helper.assertTrue(launched.size() == 2, "une relance de 4, puis une seconde de 4 : " + launched.size() + " tache(s)");
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.OAK_PLANKS) == 20 - 4, "4 batons par lot, 2 planches chacun");
        }).thenSucceed();
    }

    /**
     * Deux passages de suite sur une tache en cours : la seconde ne lance rien, la ligne dit « en cours (8) » et garde l'identifiant de sa
     * tache. Les paves ne couvrent qu'une fois les 8 pierres : une seconde tache ne pourrait que manquer.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void keeperDoesNotDuplicateRunningJob(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 10);
            StockKeeperBlockEntity keeper = keeper(helper, Items.STONE, 8, 8);
            keeper.pass();
            UUID first = keeper.jobId(0);
            helper.assertTrue(first != null && busy(helper).size() == 1 && processor.job() != null && processor.job().id().equals(first),
                    "une tache part, et la ligne la suit : " + first);
            assertState(helper, keeper, 0, LineState.RUNNING, 8);
            keeper.pass();
            helper.assertTrue(busy(helper).size() == 1 && first.equals(keeper.jobId(0)) && processor.job().id().equals(first),
                    "le second passage ne lance rien : " + busy(helper).size() + " tache(s)");
            assertState(helper, keeper, 0, LineState.RUNNING, 8);
        }).thenSucceed();
    }

    /**
     * Le monde est sauvegarde puis recharge en pleine tache : le mainteneur et son unite. La tache est relue (un autre objet, le meme
     * identifiant), le mainteneur la retrouve par lui, et un passage ne lance pas de seconde tache.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void keeperFindsItsJobAfterReload(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 10);
            StockKeeperBlockEntity keeper = keeper(helper, Items.STONE, 8, 8);
            keeper.pass();
            UUID id = keeper.jobId(0);
            CraftingJob before = processor.job();
            helper.assertTrue(id != null && before != null && before.id().equals(id), "la tache est lancee et suivie");
            CompoundTag keeperTag = save(helper, keeper);
            CompoundTag processorTag = processor.saveWithoutMetadata(helper.getLevel().registryAccess());

            // le mainteneur est repose et relit son tag ; l'unite relit le sien : sa tache est un autre objet
            helper.setBlock(KEEPER, Blocks.AIR);
            StockKeeperBlockEntity reloaded = keeper(helper);
            load(helper, reloaded, keeperTag);
            processor.loadWithComponents(processorTag, helper.getLevel().registryAccess());
            CraftingJob after = processor.job();
            helper.assertTrue(after != null && after != before && after.id().equals(id), "la tache est relue avec son identifiant : " + after);
            helper.assertTrue(id.equals(reloaded.jobId(0)), "le mainteneur garde le lien : " + reloaded.jobId(0));
            helper.assertTrue(CraftingJobs.find(helper.getLevel(), id) == processor, "l'unite est retrouvee par l'identifiant");
            helper.assertTrue(CraftingJobs.find(helper.getLevel(), UUID.randomUUID()) == null, "un autre identifiant ne trouve rien");

            reloaded.pass();
            helper.assertTrue(busy(helper).size() == 1 && id.equals(reloaded.jobId(0)) && processor.job().id().equals(id),
                    "aucune seconde tache : " + busy(helper).size());
            assertState(helper, reloaded, 0, LineState.RUNNING, 8);
        }).thenSucceed();
    }

    // ------------------------------------------------------------------------------------------ les etats

    /** Un objet sans motif : « pas de motif », et rien ne part. */
    @GameTest(template = "empty5")
    public static void keeperSaysNoPattern(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            StockKeeperBlockEntity keeper = keeper(helper, Items.DIAMOND, 4, 4);
            keeper.pass();
            assertState(helper, keeper, 0, LineState.NO_PATTERN, 0);
            helper.assertTrue(busy(helper).isEmpty() && keeper.jobId(0) == null, "aucune tache");
            helper.assertTrue(AutocraftGameTests.messageKey(keeper.status(0).detail()).equals("gui.piko.craft.no_pattern"), "le message du lancement");
        }).thenSucceed();
    }

    /** Sans planche, les batons manquent : l'etat porte le manque (2) et le detail dit « 2 » puis le nom de ce qui manque. */
    @GameTest(template = "empty5")
    public static void keeperSaysMissing(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            StockKeeperBlockEntity keeper = keeper(helper, Items.STICK, 4, 4);
            keeper.pass();
            assertState(helper, keeper, 0, LineState.MISSING, 2);
            helper.assertTrue(!keeper.status(0).detail().getString().isEmpty(), "le detail dit quoi");
            helper.assertTrue(keeper.status(0).detail().getString().equals("2 " + AutocraftGameTests.key(Items.OAK_PLANKS).name().getString()),
                    "le detail est la quantite puis le nom de ce qui manque : " + keeper.status(0).detail().getString());
            helper.assertTrue(busy(helper).isEmpty(), "rien n'est parti");
        }).thenSucceed();
    }

    /**
     * Le seul processeur porte la tache d'un joueur : le mainteneur dit « aucune unite libre » et ne lance rien. Le stock couvre les deux
     * demandes, c'est bien l'unite qui manque.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void keeperSaysNoFreeUnit(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = AutocraftMachineGameTests.processorWithSticks(helper, false);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.OAK_PLANKS, 4);
            Launch playerLaunch = CraftingService.launch(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(Items.STICK), 4, null, null);
            helper.assertTrue(playerLaunch.status() == Status.STARTED, "le joueur occupe l'unite : " + playerLaunch.status());
            processor.getEnergy().setStored(0); // la tache du joueur reste en place
            StockKeeperBlockEntity keeper = keeper(helper, Items.STICK, 8, 4);
            keeper.pass();
            assertState(helper, keeper, 0, LineState.NO_CPU, 0);
            helper.assertTrue(AutocraftGameTests.messageKey(keeper.status(0).detail()).equals("gui.piko.craft.no_cpu"), "le message du lancement : " + keeper.status(0).detail());
            helper.assertTrue(busy(helper).size() == 1 && keeper.jobId(0) == null, "aucune seconde tache");
        }).thenSucceed();
    }

    /** Un liquide se lance en mB : 3 000 voulus par lots de 1 000, une tache pour 1 000 mB d'eau. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void fluidLineLaunchesInMillibuckets(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.fluidDisk(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        ProcessingPattern cobbleToWater = new ProcessingPattern(List.of(AutocraftMachineGameTests.entry(Items.COBBLESTONE, 1)),
                List.of(AutocraftMachineGameTests.entry(Fluids.WATER, 1_000)));
        AutocraftMachineGameTests.provider(helper, AutocraftMachineGameTests.PROVIDER_B, Direction.EAST, AutocraftMachineGameTests.processingStack(cobbleToWater));
        helper.setBlock(AutocraftMachineGameTests.MACHINE_B, Blocks.CHEST);
        CraftKey water = CraftKey.of(new FluidStack(Fluids.WATER, 1));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 10);
            StockKeeperBlockEntity keeper = keeper(helper);
            helper.assertTrue(keeper.setKey(0, water), "l'eau est acceptee");
            helper.assertTrue(keeper.line(0).target() == 16_000 && keeper.line(0).batch() == 16_000, "16 000 mB par defaut : " + keeper.line(0));
            keeper.setAmount(0, false, 3_000);
            keeper.setAmount(0, true, 1_000);
            keeper.pass();
            assertState(helper, keeper, 0, LineState.RUNNING, 1_000);
            CraftingJob job = processor.job();
            helper.assertTrue(job != null && water.equals(job.target()) && job.amount() == 1_000, "la tache vise 1 000 mB d'eau : " + job);
            helper.assertTrue(job.id().equals(keeper.jobId(0)), "la ligne suit cette tache");
        }).thenSucceed();
    }

    // ------------------------------------------------------------------------------------------ le choix de l'unite

    /** Sans processeur, avec deux coeurs libres : un mainteneur est un automatisme, il prend le plus lent (CORE_B) et laisse le rapide aux joueurs. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void keeperLaunchesAsAutomation(GameTestHelper helper) {
        CraftingCoreBlockEntity[] cores = AutocraftCoreGameTests.fastAndSlowCores(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            StockKeeperBlockEntity keeper = keeper(helper, Items.STONE, 1, 1);
            keeper.pass();
            assertState(helper, keeper, 0, LineState.RUNNING, 1);
            helper.assertTrue(cores[1].job() != null && cores[0].job() == null, "la tache est sur CORE_B, le plus lent");
            helper.assertTrue(cores[1].job().id().equals(keeper.jobId(0)), "la ligne suit la tache de CORE_B");
        }).thenSucceed();
    }

    /**
     * Le mode d'un coeur compte : avec CORE_B reserve aux joueurs, la tache va sur CORE_A. Puis un montage neuf (la tache du premier est
     * annulee, un mainteneur neuf) ou CORE_A est pris par un joueur et CORE_B reserve : plus d'unite pour un automatisme, et le message
     * dit pourquoi.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void keeperRespectsCoreMode(GameTestHelper helper) {
        CraftingCoreBlockEntity[] cores = AutocraftCoreGameTests.fastAndSlowCores(helper);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_mainteneur_mode", GameType.SURVIVAL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            cores[1].menuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE);
            helper.assertTrue(cores[1].selectionMode() == CpuSelection.Mode.PLAYERS_ONLY, "CORE_B est reserve aux joueurs");
            StockKeeperBlockEntity keeper = keeper(helper, Items.STONE, 1, 1);
            keeper.pass();
            helper.assertTrue(cores[0].job() != null && cores[1].job() == null && cores[0].job().id().equals(keeper.jobId(0)),
                    "la tache est sur CORE_A : CORE_B ne prend pas d'automatisme");

            // montage neuf : plus rien du mainteneur, CORE_A pris par un joueur
            cores[0].cancel(null);
            helper.assertTrue(cores[0].job() == null, "CORE_A est libre");
            helper.setBlock(KEEPER, Blocks.AIR);
            CraftingJob playerJob = AutocraftCoreGameTests.launchOn(helper, Items.STONE, 1, AutocraftCoreGameTests.CORE_A);
            StockKeeperBlockEntity fresh = keeper(helper, Items.STONE, 1, 1);
            helper.assertTrue(fresh.jobId(0) == null, "un mainteneur neuf n'a pas de tache");
            fresh.pass();
            assertState(helper, fresh, 0, LineState.NO_CPU, 0);
            helper.assertTrue(AutocraftGameTests.messageKey(fresh.status(0).detail()).equals("gui.piko.craft.no_cpu"), "le message : " + fresh.status(0).detail());
            helper.assertTrue(cores[0].job() == playerJob && cores[1].job() == null && fresh.jobId(0) == null, "aucune seconde tache");
        }).thenSucceed();
    }

    // ------------------------------------------------------------------------------------------ une unite que le mainteneur ne voit pas

    /**
     * L'unite de la tache est dans un chunk qui ne tourne pas : la ligne attend (« en cours », avec la quantite sauvegardee), sans lancer de
     * seconde tache. Quand l'unite est chargee mais ne porte plus cette tache, le lien est oublie et une tache part.
     */
    @GameTest(template = "empty5")
    public static void keeperWaitsWhileItsCpuIsUnloaded(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            StockKeeperBlockEntity keeper = keeper(helper, Items.STONE, 2, 2);

            // lien vers une unite a 100 000 blocs : son chunk n'est pas charge
            UUID away = UUID.randomUUID();
            CompoundTag tag = save(helper, keeper);
            CompoundTag line = firstLine(tag);
            line.putUUID("job", away);
            line.putLong("cpu", helper.absolutePos(new BlockPos(100_000, 1, 0)).asLong());
            line.putLong("amount", 8);
            load(helper, keeper, tag);
            helper.assertTrue(away.equals(keeper.jobId(0)), "le lien est relu");
            keeper.pass();
            assertState(helper, keeper, 0, LineState.RUNNING, 8);
            helper.assertTrue(busy(helper).isEmpty() && processor.job() == null && away.equals(keeper.jobId(0)), "rien n'est lance, le lien reste");

            // lien vers un bloc charge qui n'est pas une unite : la tache n'existe plus
            UUID gone = UUID.randomUUID();
            line.putUUID("job", gone);
            line.putLong("cpu", helper.absolutePos(new BlockPos(3, 2, 3)).asLong());
            load(helper, keeper, tag);
            keeper.pass();
            helper.assertTrue(processor.job() != null && processor.job().id().equals(keeper.jobId(0)) && !gone.equals(keeper.jobId(0)),
                    "le lien est oublie et une tache part : " + keeper.jobId(0));
            assertState(helper, keeper, 0, LineState.RUNNING, 2);
        }).thenSucceed();
    }

    /**
     * L'unite porte bien la tache de la ligne, mais le registre des unites ne la montre pas (une unite dont le chunk vient de se charger
     * s'y inscrit au tick suivant) : le mainteneur lit l'unite sur son bloc, il garde le lien et ne lance pas de seconde tache.
     */
    @GameTest(template = "empty5")
    public static void keeperFindsItsCpuWithoutTheRegistry(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 10);
            StockKeeperBlockEntity keeper = keeper(helper, Items.STONE, 8, 8);
            keeper.pass();
            UUID id = keeper.jobId(0);
            CraftingJob job = processor.job();
            helper.assertTrue(id != null && job != null && job.id().equals(id), "la tache est lancee et suivie");
            CraftingJobs.unregister(helper.getLevel(), processor);
            try {
                helper.assertTrue(CraftingJobs.find(helper.getLevel(), id) == null, "le registre ne voit plus l'unite");
                keeper.pass();
                assertState(helper, keeper, 0, LineState.RUNNING, 8);
                helper.assertTrue(id.equals(keeper.jobId(0)) && processor.job() == job && job.id().equals(id),
                        "le lien est garde, rien n'est relance : " + keeper.jobId(0));
            } finally {
                CraftingJobs.register(helper.getLevel(), processor);
            }
        }).thenSucceed();
    }

    /**
     * Une tache en restitution (la memoire attend de la place dans le stockage) compte comme finie : le lien est oublie et la ligne passe
     * a la suite au lieu de rester « en cours ». Sans disque, il n'y a plus de stock : la ligne dit ce qui manque.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void keeperForgetsAJobInRestitution(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 10);
            StockKeeperBlockEntity keeper = keeper(helper, Items.STONE, 8, 8);
            keeper.pass();
            assertState(helper, keeper, 0, LineState.RUNNING, 8);
            AutocraftGameTests.removeDisks(helper);
            processor.cancel(null);
            helper.assertTrue(processor.job() != null && processor.job().state() == CraftingJob.State.RESTITUTION, "la tache est en restitution : " + processor.job());
            helper.assertTrue(keeper.jobId(0) != null, "la ligne suit encore sa tache avant le passage");
            keeper.pass();
            helper.assertTrue(keeper.jobId(0) == null, "le lien est oublie : " + keeper.jobId(0));
            helper.assertTrue(keeper.status(0).state() == LineState.MISSING && keeper.status(0).count() > 0,
                    "la ligne est passee a la suite, plus « en cours » : " + keeper.status(0));
            helper.assertTrue(processor.job().state() == CraftingJob.State.RESTITUTION, "la restitution n'a pas ete touchee");
        }).thenSucceed();
    }

    /**
     * Un lancement qui leve une exception ne fait pas tomber le serveur (une exception dans le tick d'un bloc le planterait, et le
     * chargement suivant recommencerait) : la ligne le dit, les autres lignes continuent, et un passage suivant reessaie. Le journal ne le
     * dit qu'une fois par ligne tant qu'elle reste en echec ; ici le rapport est un compte, pour que l'exception voulue du test ne mette pas
     * une erreur avec sa pile dans le journal de chaque passe de tests. Une exception fait reculer la ligne comme tout echec couteux :
     * l'horloge du mainteneur avance d'une minute avant chaque passage, au-dela de tout recul.
     */
    @GameTest(template = "empty5")
    public static void keeperSurvivesALaunchThatThrows(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            keeper(helper);
            int[] launches = {0};
            int[] reported = {0};
            boolean[] failing = {true};
            long[] clock = {helper.getLevel().getGameTime()};
            // un mainteneur de plus sur le meme bloc : le monde ne le voit pas, mais son passage lit le meme reseau
            StockKeeperBlockEntity keeper = new StockKeeperBlockEntity(helper.absolutePos(KEEPER), helper.getBlockState(KEEPER)) {
                @Override
                protected long now() {
                    return clock[0];
                }

                @Override
                protected Launch launch(Level level, StorageNetwork network, CraftKey key, long amount) {
                    launches[0]++;
                    if (failing[0]) {
                        throw new IllegalStateException("exception provoquee par le test");
                    }
                    return super.launch(level, network, key, amount);
                }

                @Override
                protected void reportLaunchFailure(CraftKey key, RuntimeException failure) {
                    reported[0]++;
                }
            };
            keeper.setLevel(helper.getLevel());
            line(helper, keeper, 0, AutocraftGameTests.key(Items.STICK), 4, 4);
            line(helper, keeper, 1, AutocraftGameTests.key(Items.DIAMOND), 4, 4);
            keeper.pass();
            helper.assertTrue(launches[0] == 2, "chaque ligne a tente son lancement : " + launches[0]);
            LineStatus failed = keeper.status(0);
            helper.assertTrue(failed.state() == LineState.MISSING && failed.count() == 0 && AutocraftGameTests.messageKey(failed.detail()).equals("gui.piko.keeper.error"),
                    "la ligne dit que le lancement a echoue : " + failed);
            helper.assertTrue(keeper.status(1).equals(failed) && keeper.jobId(0) == null && busy(helper).isEmpty(), "l'autre ligne aussi, et rien n'est parti");
            helper.assertTrue(reported[0] == 2, "chaque ligne l'a dit au journal, une fois : " + reported[0]);

            // la ligne reste en echec : un passage suivant reessaie sans redire la meme chose
            clock[0] += StockRule.MAX_RETRY_DELAY;
            keeper.pass();
            helper.assertTrue(launches[0] == 4 && reported[0] == 2, "reessaye, pas redit : " + launches[0] + " lancements, " + reported[0] + " rapports");

            // le mal passe : le passage suivant reessaie et la ligne reprend son etat normal
            failing[0] = false;
            clock[0] += StockRule.MAX_RETRY_DELAY;
            keeper.pass();
            helper.assertTrue(launches[0] == 6, "le passage suivant a reessaye : " + launches[0]);
            assertState(helper, keeper, 1, LineState.NO_PATTERN, 0);

            // un nouvel echec est une nouvelle serie : il se redit
            failing[0] = true;
            clock[0] += StockRule.MAX_RETRY_DELAY;
            keeper.pass();
            helper.assertTrue(reported[0] == 4, "une nouvelle serie d'echecs se redit : " + reported[0]);
        }).thenSucceed();
    }

    /**
     * Le recul d'une ligne en echec. Le lancement est remplace par un compte qui rend l'issue voulue, et l'horloge du mainteneur avance de
     * {@value StockKeeperBlockEntity#PERIOD} ticks par passage (une heure a lui, pour parcourir des minutes sans les attendre). Une ligne qui
     * manque toujours relance a 0, 100, 300, 700, 1 500, 2 700 et 3 900 ticks : 100, 200, 400, 800, puis 1 200 au plus. Entre deux essais
     * elle garde son etat et ne recalcule rien. Un lancement reussi remet le recul a 100 ; une autre quantite, un refus sans plan (pas de
     * motif) et le reseau hors ligne aussi.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void keeperBacksOffAFailingLine(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        long[] clock = new long[1];
        long[] start = new long[1];
        List<Long> launches = new ArrayList<>();
        Status[] outcome = {Status.MISSING};
        AtomicReference<StockKeeperBlockEntity> keeper = new AtomicReference<>();
        // les passages, de PERIOD en PERIOD, jusqu'a cette heure (comptee depuis le premier passage)
        java.util.function.LongConsumer passUntil = end -> {
            while (clock[0] - start[0] < end) {
                clock[0] += StockKeeperBlockEntity.PERIOD;
                keeper.get().pass();
            }
        };
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            keeper(helper);
            start[0] = clock[0] = helper.getLevel().getGameTime();
            keeper.set(new StockKeeperBlockEntity(helper.absolutePos(KEEPER), helper.getBlockState(KEEPER)) {
                @Override
                protected long now() {
                    return clock[0];
                }

                @Override
                protected Launch launch(Level level, StorageNetwork network, CraftKey key, long amount) {
                    launches.add(clock[0] - start[0]);
                    return new Launch(outcome[0], Component.literal("issue du test"), null);
                }
            });
            StockKeeperBlockEntity k = keeper.get();
            k.setLevel(helper.getLevel());
            line(helper, k, 0, AutocraftGameTests.key(Items.STICK), 4, 4);

            // une ligne qui manque toujours : le recul double jusqu'a une minute
            k.pass();
            helper.assertTrue(launches.equals(List.of(0L)) && k.retryAt(0) == start[0] + 100, "premier essai, le suivant dans 100 ticks : " + k.retryAt(0));
            int revision = k.revision();
            passUntil.accept(100);
            helper.assertTrue(k.revision() != revision, "le nouvel essai change l'heure montree a l'ecran : la revision monte, meme si l'etat ne change pas");
            revision = k.revision();
            passUntil.accept(200);
            helper.assertTrue(k.revision() == revision && launches.size() == 2, "un passage d'attente ne lance ni ne change rien");
            passUntil.accept(3_900);
            helper.assertTrue(launches.equals(List.of(0L, 100L, 300L, 700L, 1_500L, 2_700L, 3_900L)), "100, 200, 400, 800, 1 200, 1 200 : " + launches);
            helper.assertTrue(k.retryAt(0) == start[0] + 3_900 + StockRule.MAX_RETRY_DELAY, "le recul reste a une minute : " + (k.retryAt(0) - start[0]));
            assertState(helper, k, 0, LineState.MISSING, 0);
            helper.assertTrue(StockKeeperSyncPayload.of(0, k).lines().get(0).retryAt() == k.retryAt(0), "l'ecran recoit l'heure du nouvel essai");

            // la ligne reussit : le recul revient a la normale, le prochain echec reessaie dans 100 ticks, puis 200
            outcome[0] = Status.STARTED;
            passUntil.accept(5_100);
            helper.assertTrue(launches.get(launches.size() - 1) == 5_100 && k.retryAt(0) == 0, "le lancement reussi efface le recul : " + launches);
            assertState(helper, k, 0, LineState.RUNNING, 4);
            outcome[0] = Status.MISSING;
            passUntil.accept(5_500);
            helper.assertTrue(launches.subList(launches.size() - 3, launches.size()).equals(List.of(5_200L, 5_300L, 5_500L)),
                    "apres la reussite : 100 ticks, puis 200 : " + launches);

            // une autre quantite n'attend pas le recul de la precedente
            k.setAmount(0, false, 8);
            helper.assertTrue(k.retryAt(0) == 0, "la quantite change : plus de recul");
            passUntil.accept(5_600);
            helper.assertTrue(launches.get(launches.size() - 1) == 5_600, "relance au passage suivant : " + launches);

            // un refus sans plan (pas de motif) ne recule pas : il reessaie a chaque passage
            outcome[0] = Status.NO_PATTERN;
            passUntil.accept(5_800);
            helper.assertTrue(launches.subList(launches.size() - 2, launches.size()).equals(List.of(5_700L, 5_800L)) && k.retryAt(0) == 0,
                    "pas de motif : un essai par passage, sans recul : " + launches);
            outcome[0] = Status.MISSING;
            passUntil.accept(5_900);
            helper.assertTrue(k.retryAt(0) == start[0] + 6_000, "un nouvel echec recule de nouveau");
            controller.getEnergy().setStored(0);
        }).thenWaitUntil(() -> helper.assertFalse(AutocraftGameTests.live(helper) != null && AutocraftGameTests.live(helper).isActive(), "reseau coupe")).thenExecute(() -> {
            keeper.get().pass();
            assertState(helper, keeper.get(), 0, LineState.OFFLINE, 0);
            helper.assertTrue(keeper.get().retryAt(0) == 0, "hors ligne : le recul est oublie");
            controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        }).thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper) != null && AutocraftGameTests.live(helper).isActive(), "reseau de retour")).thenExecute(() -> {
            int before = launches.size();
            keeper.get().pass();
            helper.assertTrue(launches.size() == before + 1, "le reseau revenu, la ligne relance aussitot : " + launches);
        }).thenSucceed();
    }

    // ------------------------------------------------------------------------------------------ la phase des passages

    /** Un mainteneur qui note le tick de chacun de ses passages (le monde ne le voit pas : le test lui donne ses ticks). */
    private static final class CountingKeeper extends StockKeeperBlockEntity {
        final List<Long> passes = new ArrayList<>();

        CountingKeeper(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public void pass() {
            passes.add(level.getGameTime());
            super.pass();
        }
    }

    /**
     * Des mainteneurs charges ensemble (le demarrage du serveur, l'entree dans un troncon) ne passent pas tous au meme tick, pour toujours :
     * le premier passage d'un mainteneur lu depuis le disque est decale de {@code floorMod(position.hashCode(), PERIOD)} ticks, une phase
     * propre a sa position ; les suivants restent espaces de {@value StockKeeperBlockEntity#PERIOD} ticks.
     */
    @GameTest(template = "empty5", timeoutTicks = 260)
    public static void keepersLoadedTogetherDoNotPassTogether(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(KEEPER);
        BlockState state = PikoBlocks.STOCK_KEEPER.get().defaultBlockState();
        CountingKeeper first = new CountingKeeper(at, state);
        CountingKeeper second = new CountingKeeper(at.east(), state);
        helper.assertTrue(Math.floorMod(at.hashCode(), StockKeeperBlockEntity.PERIOD) != Math.floorMod(at.east().hashCode(), StockKeeperBlockEntity.PERIOD),
                "les deux positions n'ont pas la meme phase");
        // chargees ensemble : une lecture de tag, comme au chargement d'un troncon
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = new StockKeeperBlockEntity(at, state).saveWithoutMetadata(registries);
        long[] startedAt = {-1};
        for (CountingKeeper keeper : List.of(first, second)) {
            keeper.setLevel(helper.getLevel());
            keeper.loadWithComponents(tag, registries);
        }
        helper.startSequence().thenExecuteFor(2 * StockKeeperBlockEntity.PERIOD + 5, () -> {
            if (startedAt[0] < 0) {
                startedAt[0] = helper.getLevel().getGameTime();
            }
            first.serverTick();
            second.serverTick();
        }).thenExecute(() -> {
            for (CountingKeeper keeper : List.of(first, second)) {
                long phase = Math.floorMod(keeper.getBlockPos().hashCode(), StockKeeperBlockEntity.PERIOD);
                helper.assertTrue(keeper.passes.size() >= 2, "au moins deux passages : " + keeper.passes);
                helper.assertTrue(keeper.passes.get(0) == startedAt[0] + phase, "le premier passage est decale de la phase de sa position (" + phase + ") : "
                        + keeper.passes.get(0) + " pour un depart a " + startedAt[0]);
                helper.assertTrue(keeper.passes.get(1) - keeper.passes.get(0) == StockKeeperBlockEntity.PERIOD, "puis un passage toutes les "
                        + StockKeeperBlockEntity.PERIOD + " ticks : " + keeper.passes);
            }
            helper.assertTrue(!first.passes.get(0).equals(second.passes.get(0)), "les deux mainteneurs ne passent pas au meme tick : " + first.passes + " " + second.passes);
        }).thenSucceed();
    }

    /**
     * Un mainteneur qui n'a pas ete lu depuis le disque (un bloc qu'on vient de poser et de regler) passe des son premier tick, comme avant : sa
     * phase n'y change rien, le joueur voit l'etat de ses lignes tout de suite. Le passage suivant est a {@value StockKeeperBlockEntity#PERIOD}
     * ticks, et le monde, lui, ticke le vrai bloc : la ligne posee dans le tick de la pose est evaluee au tick suivant.
     */
    @GameTest(template = "empty5", timeoutTicks = 150)
    public static void aPlacedKeeperPassesAtItsFirstTick(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(KEEPER.above().above());
        if (Math.floorMod(at.hashCode(), StockKeeperBlockEntity.PERIOD) == 0) {
            at = at.east(); // une phase nulle ne distinguerait rien : le voisin a la phase suivante
        }
        CountingKeeper fresh = new CountingKeeper(at, PikoBlocks.STOCK_KEEPER.get().defaultBlockState());
        fresh.setLevel(helper.getLevel());
        long[] startedAt = {-1};
        helper.startSequence().thenExecuteFor(StockKeeperBlockEntity.PERIOD + 3, () -> {
            if (startedAt[0] < 0) {
                startedAt[0] = helper.getLevel().getGameTime();
            }
            fresh.serverTick();
        }).thenExecute(() -> {
            helper.assertTrue(fresh.passes.size() == 2 && fresh.passes.get(0) == startedAt[0] && fresh.passes.get(1) - fresh.passes.get(0) == StockKeeperBlockEntity.PERIOD,
                    "un passage au premier tick, puis un toutes les " + StockKeeperBlockEntity.PERIOD + " ticks : " + fresh.passes + " (depart " + startedAt[0] + ")");
        }).thenExecute(() -> {
            // le vrai bloc, regle dans le tick de sa pose : son premier passage est au tick suivant, la ligne est evaluee (plus « vide »)
            StockKeeperBlockEntity placed = keeper(helper);
            line(helper, placed, 0, AutocraftGameTests.key(Items.STICK), 4, 4);
            assertState(helper, placed, 0, LineState.EMPTY, 0);
        }).thenExecuteAfter(2, () -> {
            StockKeeperBlockEntity placed = helper.getBlockEntity(KEEPER);
            helper.assertTrue(placed.status(0).state() != LineState.EMPTY, "la ligne posee est evaluee au tick suivant : " + placed.status(0).state());
        }).thenSucceed();
    }

    // ------------------------------------------------------------------------------------------ deux joueurs

    /** Un joueur de plus devant le mainteneur de {@code first}, avec son propre menu (identifiant 8) ; ce que le menu envoie s'ajoute a {@code sent}. */
    private static Bench anotherViewer(GameTestHelper helper, Bench first, String name, List<StockKeeperSyncPayload> sent) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, name, GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(0.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        StockKeeperMenu menu = new StockKeeperMenu(8, player.getInventory(), helper.absolutePos(KEEPER)) {
            @Override
            protected void send(ServerPlayer to, StockKeeperSyncPayload payload) {
                sent.add(payload);
            }
        };
        player.containerMenu = menu;
        return new Bench(first.keeper(), player, menu);
    }

    /**
     * Deux joueurs devant le meme mainteneur : le serveur applique les ordres dans l'ordre ou ils arrivent, et le dernier l'emporte, sans qu'un
     * ordre en retard ressuscite une ligne videe. Un regle la quantite pendant que l'autre vide la ligne : vide. Un reglage qui arrive apres le
     * vidage ne cree rien. L'autre y pose un baton et le premier regle sa quantite : le baton, a la quantite du dernier ordre. Les deux menus
     * recoivent le meme etat. Le bloc casse : les deux menus se ferment ({@code stillValid} faux), leurs paquets suivants sont ignores, et rien
     * ne plante.
     */
    @GameTest(template = "empty5")
    public static void twoPlayersAtTheSameKeeperEndOnTheLastOrder(GameTestHelper helper) {
        Bench first = bench(helper, "piko_mainteneur_deux_a");
        List<StockKeeperSyncPayload> sentToFirst = new ArrayList<>();
        List<StockKeeperSyncPayload> sentToSecond = new ArrayList<>();
        Bench second = anotherViewer(helper, first, "piko_mainteneur_deux_b", sentToSecond);
        StockKeeperBlockEntity keeper = first.keeper();
        line(helper, keeper, 0, AutocraftGameTests.key(Items.OAK_PLANKS), 64, 64);

        // le premier regle la quantite pendant que le second vide la ligne : le vidage est le dernier ordre
        amount(first, 0, StockKeeperAmountPayload.FIELD_TARGET, 200);
        click(second, 0, StockKeeperSlotPayload.LEFT);
        helper.assertTrue(keeper.line(0).key() == null, "le dernier ordre vide la ligne : " + keeper.line(0));
        // un reglage en retard ne ressuscite rien
        int revision = keeper.revision();
        amount(first, 0, StockKeeperAmountPayload.FIELD_TARGET, 300);
        amount(first, 0, StockKeeperAmountPayload.FIELD_BATCH, 300);
        helper.assertTrue(keeper.line(0).key() == null && keeper.line(0).target() == 0 && keeper.revision() == revision, "le reglage en retard ne cree rien : " + keeper.line(0));

        // le second y pose un baton, le premier regle sa quantite : le baton, a 500
        second.menu().setCarried(new ItemStack(Items.STICK, 3));
        click(second, 0, StockKeeperSlotPayload.LEFT);
        amount(first, 0, StockKeeperAmountPayload.FIELD_TARGET, 500);
        helper.assertTrue(AutocraftGameTests.key(Items.STICK).equals(keeper.line(0).key()) && keeper.line(0).target() == 500 && keeper.line(0).batch() == 64,
                "le baton, vise a 500 : " + keeper.line(0));
        helper.assertTrue(second.menu().getCarried().getCount() == 3, "la main du second n'a pas bouge");

        // les deux menus voient le meme etat
        first.menu().broadcastChanges();
        second.menu().broadcastChanges();
        helper.assertTrue(first.menu().lines().equals(second.menu().lines()) && AutocraftGameTests.key(Items.STICK).equals(first.menu().lines().get(0).key().orElse(null))
                && first.menu().lines().get(0).target() == 500, "les deux menus montrent le baton a 500 : " + first.menu().lines().get(0) + " " + second.menu().lines().get(0));
        helper.assertTrue(!sentToSecond.isEmpty() && sentToSecond.getLast().revision() == keeper.revision() && sentToSecond.getLast().lines().get(0).target() == 500,
                "le second a recu l'etat final");

        // le bloc casse : les deux menus sont invalides, et plus rien n'est ecoute
        helper.setBlock(KEEPER, Blocks.AIR);
        helper.assertFalse(first.menu().stillValid(first.player()) || second.menu().stillValid(second.player()), "le bloc est casse : les deux menus se ferment");
        helper.assertTrue(StockKeeperMenu.openFor(first.player(), first.menu().containerId) == null && StockKeeperMenu.openFor(second.player(), second.menu().containerId) == null,
                "aucun des deux n'est plus ouvert pour les paquets");
        int broken = keeper.revision();
        amount(first, 0, StockKeeperAmountPayload.FIELD_TARGET, 5);
        click(second, 0, StockKeeperSlotPayload.LEFT);
        first.menu().broadcastChanges();
        second.menu().broadcastChanges();
        helper.assertTrue(keeper.revision() == broken && keeper.line(0).target() == 500 && AutocraftGameTests.key(Items.STICK).equals(keeper.line(0).key()),
                "un mainteneur casse n'est plus touche : " + keeper.line(0));
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------ le NBT et les reglages

    /** Un tag ecrit a la main ou d'une autre version : tout se lit sans exception, les valeurs sont ramenees dans leurs bornes. */
    @GameTest(template = "empty5")
    public static void keeperTagToleratesUnknownValues(GameTestHelper helper) {
        StockKeeperBlockEntity keeper = keeper(helper);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag unknownStack = new CompoundTag();
        unknownStack.putString("id", "piko:n_existe_pas");
        unknownStack.putInt("count", 1);
        CompoundTag unknownKey = new CompoundTag();
        unknownKey.putString("type", "item");
        unknownKey.put("stack", unknownStack);
        CompoundTag first = new CompoundTag();
        first.put("key", unknownKey);
        first.putLong("target", 8);
        first.putLong("batch", 8);

        CompoundTag second = new CompoundTag();
        second.put("key", CraftKey.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), AutocraftGameTests.key(Items.STICK)).getOrThrow());
        second.putLong("target", -5);
        second.putLong("batch", 9_999_999_999L);
        second.putString("job", "pas-un-uuid");
        second.putLong("cpu", 5);
        second.putLong("amount", -3);

        ListTag lines = new ListTag();
        lines.add(first);
        lines.add(second);
        lines.add(new CompoundTag());
        CompoundTag tag = new CompoundTag();
        tag.put("lines", lines);
        load(helper, keeper, tag);

        helper.assertTrue(keeper.line(0).key() == null, "une cle inconnue : la ligne est vide");
        helper.assertTrue(keeper.line(1).key() != null && keeper.line(1).target() == 1 && keeper.line(1).batch() == 1_000_000,
                "des quantites hors bornes sont ramenees : " + keeper.line(1));
        helper.assertTrue(keeper.jobId(1) == null, "un identifiant illisible : pas de tache");
        for (int i = 2; i < StockKeeperBlockEntity.LINES; i++) {
            helper.assertTrue(keeper.line(i).key() == null && keeper.jobId(i) == null, "la ligne " + i + " est vide");
        }
        // un lien sans unite, ou une quantite absente : lu aussi, sans exception
        CompoundTag partial = new CompoundTag();
        ListTag one = new ListTag();
        CompoundTag half = new CompoundTag();
        half.put("key", second.get("key"));
        half.putUUID("job", UUID.randomUUID());
        one.add(half);
        partial.put("lines", one);
        load(helper, keeper, partial);
        helper.assertTrue(keeper.line(0).key() != null && keeper.line(0).target() == 64 && keeper.line(0).batch() == 64, "valeurs par defaut : " + keeper.line(0));
        helper.assertTrue(keeper.jobId(0) == null, "un lien sans unite n'est pas un lien");
        helper.succeed();
    }

    /** Ce que le mainteneur ecrit, il le relit : cles, quantites et lien (tache, unite, quantite en cours). */
    @GameTest(template = "empty5")
    public static void keeperTagRoundTrips(GameTestHelper helper) {
        StockKeeperBlockEntity keeper = keeper(helper);
        CraftKey water = CraftKey.of(new FluidStack(Fluids.WATER, 1));
        line(helper, keeper, 0, AutocraftGameTests.key(Items.STICK), 12, 5);
        line(helper, keeper, 3, water, 5_000, 2_000);
        CompoundTag tag = save(helper, keeper);
        CompoundTag link = firstLine(tag);
        UUID id = UUID.randomUUID();
        link.putUUID("job", id);
        link.putLong("cpu", helper.absolutePos(new BlockPos(3, 1, 3)).asLong());
        link.putLong("amount", 6);

        StockKeeperBlockEntity back = new StockKeeperBlockEntity(helper.absolutePos(KEEPER), helper.getBlockState(KEEPER));
        back.setLevel(helper.getLevel());
        load(helper, back, tag);
        helper.assertTrue(AutocraftGameTests.key(Items.STICK).equals(back.line(0).key()) && back.line(0).target() == 12 && back.line(0).batch() == 5, "ligne 0 : " + back.line(0));
        helper.assertTrue(water.equals(back.line(3).key()) && back.line(3).target() == 5_000 && back.line(3).batch() == 2_000, "ligne 3 : " + back.line(3));
        helper.assertTrue(back.line(1).key() == null && back.line(2).key() == null && back.line(4).key() == null, "les autres sont vides");
        helper.assertTrue(id.equals(back.jobId(0)) && back.jobId(3) == null, "le lien de la ligne 0");
        // ce qui n'est pas sauvegarde : l'etat (le premier passage le recalcule)
        helper.assertTrue(back.status(0).state() == LineState.EMPTY, "pas d'etat avant un passage : " + back.status(0).state());
        CompoundTag again = save(helper, back);
        helper.assertTrue(again.equals(tag), "ecrit de nouveau, le meme tag");
        helper.succeed();
    }

    /** Les regles des lignes : une cle une seule fois, valeurs par defaut, quantites bornees, ligne hors bornes ignoree, revision. */
    @GameTest(template = "empty5")
    public static void keeperLineRules(GameTestHelper helper) {
        StockKeeperBlockEntity keeper = keeper(helper);
        CraftKey planks = AutocraftGameTests.key(Items.OAK_PLANKS);
        CraftKey water = CraftKey.of(new FluidStack(Fluids.WATER, 1));
        int revision = keeper.revision();
        helper.assertTrue(keeper.setKey(0, planks) && keeper.line(0).key().equals(planks), "la planche est en ligne 0");
        helper.assertTrue(keeper.line(0).target() == 64 && keeper.line(0).batch() == 64, "64 / 64 par defaut : " + keeper.line(0));
        helper.assertTrue(keeper.revision() > revision, "la revision monte");
        helper.assertTrue(!keeper.setKey(1, planks) && keeper.line(1).key() == null, "la meme cle sur une autre ligne est refusee");
        helper.assertTrue(keeper.setKey(1, water) && keeper.line(1).target() == 16_000 && keeper.line(1).batch() == 16_000, "16 000 / 16 000 mB pour un liquide");
        helper.assertTrue(!keeper.setKey(2, CraftKey.of(ItemStack.EMPTY)) && keeper.line(2).key() == null, "une cle vide est refusee");
        helper.assertTrue(!keeper.setKey(StockKeeperBlockEntity.LINES, planks) && !keeper.setKey(-1, planks), "une ligne hors bornes est refusee");

        keeper.setAmount(0, false, 0);
        keeper.setAmount(0, true, 5_000_000);
        helper.assertTrue(keeper.line(0).target() == 1 && keeper.line(0).batch() == 1_000_000, "bornes [1, 1 000 000] : " + keeper.line(0));
        keeper.setAmount(2, false, 10);
        keeper.setAmount(-1, true, 10);
        keeper.setAmount(StockKeeperBlockEntity.LINES, true, 10);
        helper.assertTrue(keeper.line(2).key() == null && keeper.line(2).target() == 0, "une ligne vide ou hors bornes ne change pas");
        helper.assertTrue(keeper.line(-1).key() == null && keeper.line(99).key() == null && keeper.jobId(99) == null
                && keeper.status(-1).state() == LineState.EMPTY, "lire hors bornes rend une ligne vide");

        int steady = keeper.revision();
        keeper.setAmount(0, false, 7);
        helper.assertTrue(keeper.revision() > steady, "un nouveau visee fait monter la revision");
        steady = keeper.revision();
        helper.assertTrue(keeper.setKey(0, planks) && keeper.line(0).target() == 7, "la meme cle sur la meme ligne ne change rien");
        keeper.setAmount(0, false, 7);
        helper.assertTrue(keeper.revision() == steady, "rien n'a change : la revision non plus");
        helper.assertTrue(keeper.setKey(0, AutocraftGameTests.key(Items.STICK)) && keeper.line(0).target() == 64 && keeper.line(0).batch() == 64,
                "une cle nouvelle remet les valeurs par defaut");
        helper.assertTrue(keeper.setKey(0, null) && keeper.line(0).key() == null, "null vide la ligne");
        helper.assertTrue(keeper.setKey(2, planks), "la planche est de nouveau libre");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------ le reseau, le voyant et le sens des refus

    /**
     * Reseau hors ligne : toutes les lignes pleines disent « hors ligne », rien ne part, les voyants s'eteignent. Remis en ligne, un lancement
     * allume LIT, et POWERED suit le reseau.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void keeperFollowsTheNetworkState(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        AtomicReference<StockKeeperBlockEntity> keeper = new AtomicReference<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            keeper.set(keeper(helper, Items.STONE, 2, 2));
            line(helper, keeper.get(), 2, AutocraftGameTests.key(Items.OAK_PLANKS), 4, 4);
            controller.getEnergy().setStored(0);
        }).thenWaitUntil(() -> helper.assertFalse(AutocraftGameTests.live(helper) != null && AutocraftGameTests.live(helper).isActive(), "reseau coupe")).thenExecute(() -> {
            keeper.get().pass();
            assertState(helper, keeper.get(), 0, LineState.OFFLINE, 0);
            assertState(helper, keeper.get(), 1, LineState.EMPTY, 0);
            assertState(helper, keeper.get(), 2, LineState.OFFLINE, 0);
            helper.assertTrue(processor.job() == null && busy(helper).isEmpty(), "hors ligne, rien ne part");
            helper.assertFalse(helper.getBlockState(KEEPER).getValue(MachineBlock.POWERED), "POWERED est eteint");
            helper.assertFalse(helper.getBlockState(KEEPER).getValue(MachineBlock.LIT), "LIT est eteint");
            controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        }).thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper) != null && AutocraftGameTests.live(helper).isActive(), "reseau de retour")).thenExecute(() -> {
            keeper.get().pass();
            assertState(helper, keeper.get(), 0, LineState.RUNNING, 2);
            helper.assertTrue(helper.getBlockState(KEEPER).getValue(MachineBlock.POWERED), "POWERED : le reseau est en ligne");
            helper.assertTrue(helper.getBlockState(KEEPER).getValue(MachineBlock.LIT), "LIT : une ligne est en cours");
        }).thenSucceed();
    }

    /**
     * Le sens que chaque issue d'un lancement donne a la ligne. Un retrait incomplet (STOCK_CHANGED) a un plan complet, donc un
     * {@code missing()} vide : la ligne est « manque » a 0, avec le message du lancement, sans jamais lire un manque qui n'existe pas.
     */
    @GameTest(template = "empty5")
    public static void keeperReadsEveryLaunchOutcome(GameTestHelper helper) {
        Component message = Component.translatable("gui.piko.craft.stock_changed");
        CraftPlan complete = plan(Map.of());
        LineStatus stockChanged = LineStatus.of(new Launch(Status.STOCK_CHANGED, message, complete), 4);
        helper.assertTrue(stockChanged.state() == LineState.MISSING && stockChanged.count() == 0 && stockChanged.detail() == message,
                "STOCK_CHANGED : manque a 0 et le message : " + stockChanged);
        LineStatus noPlan = LineStatus.of(new Launch(Status.MISSING, message, null), 4);
        LineStatus emptyMissing = LineStatus.of(new Launch(Status.MISSING, message, complete), 4);
        helper.assertTrue(noPlan.state() == LineState.MISSING && noPlan.count() == 0 && emptyMissing.state() == LineState.MISSING
                && emptyMissing.count() == 0 && emptyMissing.detail() == message, "MISSING sans manque a lire : aucune exception, le message");

        Map<CraftKey, Long> missing = new LinkedHashMap<>();
        missing.put(AutocraftGameTests.key(Items.OAK_PLANKS), 2L);
        missing.put(AutocraftGameTests.key(Items.OAK_LOG), 9L);
        LineStatus first = LineStatus.of(new Launch(Status.MISSING, message, plan(missing)), 4);
        helper.assertTrue(first.state() == LineState.MISSING && first.count() == 2
                && first.detail().getString().equals("2 " + AutocraftGameTests.key(Items.OAK_PLANKS).name().getString()), "MISSING : la premiere entree, quantite puis nom : " + first);

        // ce qui manque est un liquide : la quantite est celle d'un liquide (« n mB », milliers groupes), pas celle d'un objet
        Map<CraftKey, Long> missingFluid = new LinkedHashMap<>();
        missingFluid.put(water(), 1_500L);
        LineStatus fluid = LineStatus.of(new Launch(Status.MISSING, message, plan(missingFluid)), 4);
        helper.assertTrue(fluid.state() == LineState.MISSING && fluid.count() == 1_500, "MISSING d'un liquide : " + fluid);
        // le detail est la quantite elle-meme (le texte « n mB » de la cle), suivie d'un espace et du nom
        helper.assertTrue(fluid.detail().getContents() instanceof TranslatableContents contents && contents.getKey().equals("gui.piko.craft.mb")
                && contents.getArgs().length == 1 && Grouping.grouped(1_500).equals(contents.getArgs()[0]),
                "la quantite d'un liquide manquant s'ecrit « 1 500 mB » : " + fluid.detail());
        helper.assertTrue(fluid.detail().getString().endsWith(" " + water().name().getString()), "puis le nom du liquide : " + fluid.detail().getString());
        // le detail se relit tel quel apres le reseau
        LineView view = new LineView(Optional.of(water()), 4_000, 1_000, fluid.state().ordinal(), fluid.count(), fluid.detail());
        helper.assertTrue(wire(helper, LineView.STREAM_CODEC, view).equals(view), "le detail compose (quantite, espace, nom) se relit a l'identique");

        for (Map.Entry<Status, LineState> expected : Map.of(Status.NO_PATTERN, LineState.NO_PATTERN, Status.NO_CPU, LineState.NO_CPU,
                Status.OFFLINE, LineState.OFFLINE, Status.TOO_COMPLEX, LineState.TOO_COMPLEX, Status.TOO_FAST, LineState.MISSING).entrySet()) {
            LineStatus status = LineStatus.of(new Launch(expected.getKey(), message, null), 4);
            helper.assertTrue(status.state() == expected.getValue() && status.count() == 0 && status.detail() == message, expected.getKey() + " : " + status);
        }
        LineStatus started = LineStatus.of(new Launch(Status.STARTED, message, complete, UUID.randomUUID(), BlockPos.ZERO), 4);
        helper.assertTrue(started.state() == LineState.RUNNING && started.count() == 4, "STARTED : en cours, de la quantite lancee : " + started);

        helper.assertTrue(LineState.byId(LineState.TOO_COMPLEX.ordinal()) == LineState.TOO_COMPLEX && LineState.byId(42) == LineState.EMPTY
                && LineState.byId(-1) == LineState.EMPTY, "byId : hors bornes, vide");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------ l'ecran : menu, paquets et synchronisation

    /** Un mainteneur pose, le joueur factice a 2 blocs et son menu (identifiant 7) : les memes gardes que les vrais paquets. */
    private record Bench(StockKeeperBlockEntity keeper, ServerPlayer player, StockKeeperMenu menu) {}

    private static Bench bench(GameTestHelper helper, String name) {
        StockKeeperBlockEntity keeper = keeper(helper);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, name, GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        StockKeeperMenu menu = new StockKeeperMenu(7, player.getInventory(), helper.absolutePos(KEEPER));
        player.containerMenu = menu;
        return new Bench(keeper, player, menu);
    }

    private static void click(Bench b, int line, int action) {
        StockKeeperSlotPayload.apply(b.player(), new StockKeeperSlotPayload(b.menu().containerId, line, action));
    }

    private static void amount(Bench b, int line, int field, long amount) {
        StockKeeperAmountPayload.apply(b.player(), new StockKeeperAmountPayload(b.menu().containerId, line, field, amount));
    }

    private static CraftKey water() {
        return CraftKey.of(new FluidStack(Fluids.WATER, 1));
    }

    /** Ce que le paquet devient apres avoir ete ecrit puis relu par son codec. */
    private static <T> T wire(GameTestHelper helper, StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            codec.encode(buf, value);
            return codec.decode(buf);
        } finally {
            buf.release();
        }
    }

    /**
     * La case fantome copie la cle de la main, sans jamais toucher a la main : un clic avec des planches pose la planche (64 / 64), un clic
     * droit avec un seau plein pose son liquide (16 000 / 16 000 mB) alors qu'un clic gauche avec le meme seau pose le seau (un objet) ; la
     * meme cle sur une autre ligne est refusee ; main vide, la ligne est videe. Le curseur n'a pas bouge d'un objet.
     */
    @GameTest(template = "empty5")
    public static void keeperSlotPayloadSetsItemOrFluid(GameTestHelper helper) {
        Bench b = bench(helper, "piko_mainteneur_fantome");
        StockKeeperBlockEntity keeper = b.keeper();
        ItemStack planks = new ItemStack(Items.OAK_PLANKS, 12);
        b.menu().setCarried(planks);
        click(b, 0, StockKeeperSlotPayload.LEFT);
        helper.assertTrue(AutocraftGameTests.key(Items.OAK_PLANKS).equals(keeper.line(0).key()) && keeper.line(0).target() == 64 && keeper.line(0).batch() == 64,
                "clic gauche, planches : la cle de la planche, 64 / 64 : " + keeper.line(0));
        helper.assertTrue(b.menu().getCarried() == planks && planks.getCount() == 12, "le curseur porte toujours ses 12 planches");

        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        b.menu().setCarried(bucket);
        click(b, 1, StockKeeperSlotPayload.RIGHT);
        helper.assertTrue(water().equals(keeper.line(1).key()) && keeper.line(1).target() == 16_000 && keeper.line(1).batch() == 16_000,
                "clic droit, seau d'eau : l'eau, 16 000 / 16 000 mB : " + keeper.line(1));
        click(b, 2, StockKeeperSlotPayload.LEFT);
        helper.assertTrue(AutocraftGameTests.key(Items.WATER_BUCKET).equals(keeper.line(2).key()) && keeper.line(2).target() == 64,
                "clic gauche, le meme seau : le seau, un objet : " + keeper.line(2));
        helper.assertTrue(b.menu().getCarried() == bucket && bucket.is(Items.WATER_BUCKET), "le seau n'est pas vide : le curseur n'a pas ete touche");

        // la planche est deja sur la ligne 0 : refusee ailleurs, la ligne 3 reste vide
        b.menu().setCarried(new ItemStack(Items.OAK_PLANKS, 3));
        click(b, 3, StockKeeperSlotPayload.LEFT);
        helper.assertTrue(keeper.line(3).key() == null, "la meme cle sur une autre ligne est refusee");
        // clic droit sans conteneur plein : l'objet, a 1 exemplaire ; un seau vide n'est pas un conteneur plein
        b.menu().setCarried(new ItemStack(Items.STICK, 9));
        click(b, 3, StockKeeperSlotPayload.RIGHT);
        helper.assertTrue(AutocraftGameTests.key(Items.STICK).equals(keeper.line(3).key()), "clic droit, des batons : le baton : " + keeper.line(3));
        b.menu().setCarried(new ItemStack(Items.BUCKET));
        click(b, 4, StockKeeperSlotPayload.RIGHT);
        helper.assertTrue(AutocraftGameTests.key(Items.BUCKET).equals(keeper.line(4).key()), "un seau vide est un objet : " + keeper.line(4));

        // main vide : la ligne est videe, gauche ou droit
        b.menu().setCarried(ItemStack.EMPTY);
        click(b, 0, StockKeeperSlotPayload.LEFT);
        click(b, 1, StockKeeperSlotPayload.RIGHT);
        helper.assertTrue(keeper.line(0).key() == null && keeper.line(1).key() == null && keeper.line(2).key() != null, "main vide : les lignes 0 et 1 sont videes");
        helper.assertTrue(b.menu().getCarried().isEmpty(), "le curseur est toujours vide");
        helper.succeed();
    }

    /**
     * La saisie ramene la quantite dans [1, 1 000 000] (0 et les negatifs deviennent 1, un million est le plafond) ; une ligne hors de
     * [0, 6), un champ inconnu et une ligne vide ne changent rien.
     */
    @GameTest(template = "empty5")
    public static void keeperAmountPayloadIsClamped(GameTestHelper helper) {
        Bench b = bench(helper, "piko_mainteneur_quantites");
        StockKeeperBlockEntity keeper = b.keeper();
        line(helper, keeper, 0, AutocraftGameTests.key(Items.OAK_PLANKS), 10, 10);
        amount(b, 0, StockKeeperAmountPayload.FIELD_TARGET, 0);
        amount(b, 0, StockKeeperAmountPayload.FIELD_BATCH, 5_000_000);
        helper.assertTrue(keeper.line(0).target() == 1 && keeper.line(0).batch() == 1_000_000, "0 devient 1, 5 000 000 devient 1 000 000 : " + keeper.line(0));
        amount(b, 0, StockKeeperAmountPayload.FIELD_TARGET, -42);
        amount(b, 0, StockKeeperAmountPayload.FIELD_BATCH, Long.MIN_VALUE);
        helper.assertTrue(keeper.line(0).target() == 1 && keeper.line(0).batch() == 1, "les negatifs deviennent 1 : " + keeper.line(0));
        amount(b, 0, StockKeeperAmountPayload.FIELD_BATCH, Long.MAX_VALUE);
        helper.assertTrue(keeper.line(0).batch() == 1_000_000, "le plus grand des long est borne : " + keeper.line(0));
        amount(b, 0, StockKeeperAmountPayload.FIELD_TARGET, 250);
        helper.assertTrue(keeper.line(0).target() == 250 && keeper.line(0).batch() == 1_000_000, "une valeur valide passe : " + keeper.line(0));

        int revision = keeper.revision();
        for (int line : new int[] {6, -1, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            amount(b, line, StockKeeperAmountPayload.FIELD_TARGET, 5);
        }
        for (int field : new int[] {2, -1, Integer.MAX_VALUE}) {
            amount(b, 0, field, 5);
        }
        amount(b, 1, StockKeeperAmountPayload.FIELD_TARGET, 5); // la ligne 1 est vide : la saisie ne cree rien
        amount(b, 1, StockKeeperAmountPayload.FIELD_BATCH, 5);
        helper.assertTrue(keeper.revision() == revision && keeper.line(0).target() == 250 && keeper.line(0).batch() == 1_000_000
                && keeper.line(1).key() == null && keeper.line(1).target() == 0, "rien n'a change : " + keeper.line(0) + " " + keeper.line(1));
        helper.succeed();
    }

    /**
     * Un paquet forge ne change rien : un autre identifiant de menu, un autre menu ouvert, un joueur a 20 blocs, un bloc casse (ou un
     * autre mainteneur pose a sa place). Le meme paquet, valide, passe : le test ne depend pas d'un paquet toujours ignore.
     */
    @GameTest(template = "empty5")
    public static void keeperPayloadsIgnoreForeignMenu(GameTestHelper helper) {
        Bench b = bench(helper, "piko_mainteneur_paquet_forge");
        StockKeeperBlockEntity keeper = b.keeper();
        line(helper, keeper, 0, AutocraftGameTests.key(Items.OAK_PLANKS), 8, 8);
        b.menu().setCarried(new ItemStack(Items.STICK, 5));
        int revision = keeper.revision();
        int id = b.menu().containerId;

        StockKeeperSlotPayload.apply(b.player(), new StockKeeperSlotPayload(id + 1, 1, StockKeeperSlotPayload.LEFT));
        StockKeeperSlotPayload.apply(b.player(), new StockKeeperSlotPayload(-1, 1, StockKeeperSlotPayload.LEFT));
        StockKeeperAmountPayload.apply(b.player(), new StockKeeperAmountPayload(id + 1, 0, StockKeeperAmountPayload.FIELD_TARGET, 99));
        StockKeeperAmountPayload.apply(b.player(), new StockKeeperAmountPayload(-1, 0, StockKeeperAmountPayload.FIELD_TARGET, 99));
        for (int line : new int[] {-1, 6, 7, 1000, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            click(b, line, StockKeeperSlotPayload.LEFT);
        }
        for (int action : new int[] {2, 99, -1, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            click(b, 1, action);
        }
        // le joueur a un autre menu ouvert (son inventaire) : l'identifiant du mainteneur n'y mene pas
        b.player().containerMenu = b.player().inventoryMenu;
        click(b, 1, StockKeeperSlotPayload.LEFT);
        amount(b, 0, StockKeeperAmountPayload.FIELD_TARGET, 99);
        b.player().containerMenu = b.menu();
        // a 20 blocs, le mainteneur n'est plus ouvert pour lui
        Vec3 far = helper.absoluteVec(new Vec3(1.5, 1, 22.5));
        b.player().moveTo(far.x, far.y, far.z);
        helper.assertFalse(b.menu().stillValid(b.player()), "le joueur est trop loin");
        click(b, 1, StockKeeperSlotPayload.LEFT);
        amount(b, 0, StockKeeperAmountPayload.FIELD_TARGET, 99);
        helper.assertTrue(keeper.revision() == revision && keeper.line(1).key() == null && keeper.line(0).target() == 8 && keeper.line(0).batch() == 8,
                "aucun changement : " + keeper.line(0) + " " + keeper.line(1));
        helper.assertTrue(b.menu().getCarried().getCount() == 5, "la main n'a pas bouge");

        // le meme paquet, valide, passe
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        b.player().moveTo(near.x, near.y, near.z);
        click(b, 1, StockKeeperSlotPayload.LEFT);
        amount(b, 0, StockKeeperAmountPayload.FIELD_TARGET, 99);
        helper.assertTrue(AutocraftGameTests.key(Items.STICK).equals(keeper.line(1).key()) && keeper.line(0).target() == 99 && keeper.revision() > revision,
                "un paquet valide agit : " + keeper.line(1) + " " + keeper.line(0));

        // le bloc est casse : le menu n'est plus valide, rien ne plante, rien ne change (l'ancien mainteneur est ecarte aussi)
        helper.setBlock(KEEPER, Blocks.AIR);
        helper.assertFalse(b.menu().stillValid(b.player()), "le bloc est casse");
        int broken = keeper.revision();
        click(b, 2, StockKeeperSlotPayload.LEFT);
        amount(b, 0, StockKeeperAmountPayload.FIELD_TARGET, 5);
        helper.assertTrue(keeper.revision() == broken && keeper.line(2).key() == null && keeper.line(0).target() == 99, "un mainteneur casse n'est plus touche");
        // un autre mainteneur, pose a la place : ce n'est pas celui que ce menu a ouvert
        StockKeeperBlockEntity another = keeper(helper);
        helper.assertFalse(b.menu().stillValid(b.player()), "un autre mainteneur est un autre menu");
        click(b, 2, StockKeeperSlotPayload.LEFT);
        helper.assertTrue(another.line(2).key() == null && keeper.line(2).key() == null, "ni l'un ni l'autre n'a change");
        helper.succeed();
    }

    /**
     * Ce que le serveur envoie : six lignes, avec l'etat de chacune (pierre en cours : 8 ; diamant sans motif ; eau en mB), qui se relisent
     * a l'identique. Le decodage est borne : sept lignes sont refusees, et un numero d'etat hors bornes se lit « vide ». Un menu qui n'a pas
     * de mainteneur (le client) montre la derniere synchronisation, completee a six lignes.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void keeperSyncCarriesStatesAndIsBounded(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 10);
            StockKeeperBlockEntity keeper = keeper(helper, Items.STONE, 8, 8);
            line(helper, keeper, 1, AutocraftGameTests.key(Items.DIAMOND), 4, 2);
            line(helper, keeper, 2, water(), 4_000, 1_000);
            keeper.pass();

            StockKeeperSyncPayload sync = StockKeeperSyncPayload.of(7, keeper);
            helper.assertTrue(sync.containerId() == 7 && sync.revision() == keeper.revision() && sync.lines().size() == 6, "six lignes : " + sync.lines().size());
            LineView stone = sync.lines().get(0);
            helper.assertTrue(stone.key().isPresent() && AutocraftGameTests.key(Items.STONE).equals(stone.key().get()) && stone.target() == 8 && stone.batch() == 8
                    && stone.lineState() == LineState.RUNNING && stone.count() == 8, "la pierre est en cours, 8 : " + stone);
            LineView diamond = sync.lines().get(1);
            helper.assertTrue(diamond.lineState() == LineState.NO_PATTERN && diamond.target() == 4 && diamond.batch() == 2
                    && AutocraftGameTests.messageKey(diamond.detail()).equals("gui.piko.craft.no_pattern"), "le diamant n'a pas de motif : " + diamond);
            LineView fluid = sync.lines().get(2);
            helper.assertTrue(fluid.key().isPresent() && water().equals(fluid.key().get()) && fluid.target() == 4_000 && fluid.batch() == 1_000
                    && fluid.lineState() == LineState.NO_PATTERN && AutocraftGameTests.messageKey(fluid.detail()).equals("gui.piko.craft.no_pattern.fluid"),
                    "l'eau est une ligne en mB : " + fluid);
            for (int i = 3; i < 6; i++) {
                helper.assertTrue(sync.lines().get(i).key().isEmpty() && sync.lines().get(i).lineState() == LineState.EMPTY, "la ligne " + i + " est vide");
            }
            helper.assertTrue(wire(helper, StockKeeperSyncPayload.STREAM_CODEC, sync).equals(sync), "le paquet de synchronisation se relit a l'identique");
            StockKeeperSlotPayload slot = new StockKeeperSlotPayload(3, 5, StockKeeperSlotPayload.RIGHT);
            StockKeeperAmountPayload amount = new StockKeeperAmountPayload(3, 4, StockKeeperAmountPayload.FIELD_BATCH, 123_456_789_012L);
            helper.assertTrue(wire(helper, StockKeeperSlotPayload.STREAM_CODEC, slot).equals(slot) && wire(helper, StockKeeperAmountPayload.STREAM_CODEC, amount).equals(amount),
                    "les paquets du client se relisent a l'identique");

            // le decodage est borne : sept lignes ecrites sans borne sont refusees
            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                buf.writeVarInt(1);
                buf.writeVarInt(0);
                LineView.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, Collections.nCopies(7, LineView.EMPTY));
                boolean refused = false;
                try {
                    StockKeeperSyncPayload.STREAM_CODEC.decode(buf);
                } catch (DecoderException e) {
                    refused = true;
                }
                helper.assertTrue(refused, "sept lignes sont refusees au decodage");
            } finally {
                buf.release();
            }
            helper.assertTrue(new LineView(Optional.empty(), 0, 0, 42, 0, Component.empty()).lineState() == LineState.EMPTY
                    && new LineView(Optional.empty(), 0, 0, -1, 0, Component.empty()).lineState() == LineState.EMPTY, "un etat hors bornes se lit « vide »");

            // un menu sans mainteneur (le client) : il montre ce que le serveur a envoye, six lignes meme si le paquet en a moins
            ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_mainteneur_client", GameType.SURVIVAL);
            StockKeeperMenu view = new StockKeeperMenu(8, player.getInventory(), helper.absolutePos(new BlockPos(3, 1, 3)));
            helper.assertTrue(view.lines().size() == 6 && view.lines().stream().allMatch(l -> l.key().isEmpty()), "avant tout paquet : six lignes vides");
            view.applySync(new StockKeeperSyncPayload(8, 1, sync.lines().subList(0, 2)));
            helper.assertTrue(view.lines().size() == 6 && view.lines().get(0).equals(stone) && view.lines().get(1).equals(diamond) && view.lines().get(2).key().isEmpty(),
                    "un paquet court est complete a six lignes");
        }).thenSucceed();
    }

    /** Les envois sont bornes : le menu n'envoie les lignes qu'a l'ouverture, puis seulement quand la revision du mainteneur a monte. */
    @GameTest(template = "empty5")
    public static void keeperMenuSyncsOnlyWhenTheRevisionChanges(GameTestHelper helper) {
        StockKeeperBlockEntity keeper = keeper(helper);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_mainteneur_envois", GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        List<StockKeeperSyncPayload> sent = new ArrayList<>();
        StockKeeperMenu menu = new StockKeeperMenu(9, player.getInventory(), helper.absolutePos(KEEPER)) {
            @Override
            protected void send(ServerPlayer to, StockKeeperSyncPayload payload) {
                sent.add(payload);
            }
        };
        player.containerMenu = menu;
        menu.broadcastChanges();
        helper.assertTrue(sent.size() == 1 && sent.getFirst().containerId() == 9, "l'ouverture envoie tout : " + sent.size());
        menu.broadcastChanges();
        menu.broadcastChanges();
        keeper.pass(); // rien a dire : aucune ligne, le reseau n'existe pas
        menu.broadcastChanges();
        helper.assertTrue(sent.size() == 1, "rien n'a change : toujours un seul envoi (" + sent.size() + ")");

        line(helper, keeper, 0, AutocraftGameTests.key(Items.OAK_PLANKS), 8, 8);
        menu.broadcastChanges();
        menu.broadcastChanges();
        helper.assertTrue(sent.size() == 2 && sent.get(1).lines().get(0).key().isPresent(), "une ligne posee : un envoi de plus (" + sent.size() + ")");
        keeper.setAmount(0, false, 8); // la meme valeur : la revision ne bouge pas
        menu.broadcastChanges();
        helper.assertTrue(sent.size() == 2, "une valeur inchangee n'envoie rien");
        keeper.setAmount(0, false, 9);
        menu.broadcastChanges();
        helper.assertTrue(sent.size() == 3 && sent.get(2).lines().get(0).target() == 9 && sent.get(2).revision() == keeper.revision(), "une valeur changee : un envoi");
        helper.succeed();
    }

    /** Le menu ne porte que les 36 cases du joueur, a (35, 152), et Maj + clic ne deplace rien. */
    @GameTest(template = "empty5")
    public static void keeperMenuHasOnlyThePlayersSlots(GameTestHelper helper) {
        Bench b = bench(helper, "piko_mainteneur_cases");
        helper.assertTrue(b.menu().slots.size() == 36, "36 cases : " + b.menu().slots.size());
        helper.assertTrue(b.menu().slots.get(0).x == 35 && b.menu().slots.get(0).y == 152 && b.menu().slots.get(26).x == 35 + 8 * 18 && b.menu().slots.get(26).y == 152 + 2 * 18,
                "l'inventaire commence en (35, 152) sur trois rangees");
        helper.assertTrue(b.menu().slots.get(27).x == 35 && b.menu().slots.get(27).y == 152 + 58 && b.menu().slots.get(35).x == 35 + 8 * 18, "la barre est dessous");
        b.player().getInventory().setItem(9, new ItemStack(Items.DIAMOND, 3));
        helper.assertTrue(b.menu().quickMoveStack(b.player(), 0).isEmpty() && b.player().getInventory().getItem(9).getCount() == 3, "Maj + clic ne deplace rien");
        helper.succeed();
    }

    /**
     * Le menu se construit depuis le reseau (la position ecrite par le bloc a l'ouverture). Le clic droit lui-meme ne se joue pas ici : un
     * joueur factice ignore {@code openMenu}, l'ecran s'ouvre en jeu par le bloc.
     */
    @GameTest(template = "empty5")
    public static void keeperMenuIsBuiltFromTheNetwork(GameTestHelper helper) {
        StockKeeperBlockEntity keeper = keeper(helper, Items.OAK_PLANKS, 8, 4);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_mainteneur_reseau", GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(1.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            buf.writeBlockPos(helper.absolutePos(KEEPER));
            StockKeeperMenu menu = StockKeeperMenu.fromNetwork(11, player.getInventory(), buf);
            player.containerMenu = menu;
            helper.assertTrue(menu.containerId == 11 && menu.stillValid(player) && StockKeeperMenu.openFor(player, 11) == menu, "le menu est valide et se retrouve par son identifiant");
            helper.assertTrue(AutocraftGameTests.key(Items.OAK_PLANKS).equals(menu.lines().get(0).key().orElse(null)) && menu.lines().get(0).target() == 8
                    && menu.lines().get(0).batch() == 4 && keeper.line(0).target() == 8, "il lit le mainteneur du bloc : " + menu.lines().get(0));
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    /** Un plan qui ne dit que ce qui lui manque. */
    private static CraftPlan plan(Map<CraftKey, Long> missing) {
        return new CraftPlan(null, Map.of(), Map.of(), Map.of(), 0, 0, 0, missing, false);
    }
}

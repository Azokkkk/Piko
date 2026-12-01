package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingClusters;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.CraftingService.Status;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.CriterionTriggerInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les progres de l'autocraft (phase 5) : la branche chargee par le serveur, le progres de la grappe accorde au tick qui suit la vraie pose
 * d'un joueur (par {@code ItemStack.useOn}, dans les deux ordres, jamais pour une pose annulee ou un bloc deja reparti) et le progres du
 * premier lancement, accorde par le code a un joueur et a lui seul.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AutocraftFinishGameTests {
    private static final ResourceLocation LAUNCH = Piko.id("autocraft_launch");

    /** Joueur factice qui note les progres accordes : un {@link FakePlayer} les refuse tous. */
    static final class RecordingPlayer extends FakePlayer {
        final List<ResourceLocation> awarded = new ArrayList<>();
        // cree a la demande : le constructeur parent peut appeler getAdvancements()
        private PlayerAdvancements recorder;
        private final List<AdvancementHolder> heard = new ArrayList<>();

        RecordingPlayer(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name));
        }

        @Override
        public PlayerAdvancements getAdvancements() {
            if (recorder == null) {
                Path path = server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).resolve("_fake.json");
                recorder = new FakePlayerAdvancements(server.getFixerUpper(), server.getPlayerList(), server.getAdvancements(), path, this) {
                    @Override
                    public boolean award(AdvancementHolder holder, String criterion) {
                        awarded.add(holder.id());
                        return true;
                    }
                };
            }
            return recorder;
        }

        /**
         * Ecoute les declencheurs des criteres de ce progres, comme {@code PlayerAdvancements} le fait pour un vrai joueur (un
         * {@link FakePlayer} n'ecoute rien) : un critere que le jeu evalue lui-meme, comme {@code placed_block}, arrive alors aussi a
         * {@code award}. A retirer par {@link #stopListening}, les declencheurs gardent leurs ecouteurs.
         */
        void listen(AdvancementHolder holder) {
            heard.add(holder);
            holder.value().criteria().forEach((name, criterion) -> listen(getAdvancements(), holder, name, criterion));
        }

        private static <T extends CriterionTriggerInstance> void listen(PlayerAdvancements advancements, AdvancementHolder holder, String name,
                Criterion<T> criterion) {
            criterion.trigger().addPlayerListener(advancements, new CriterionTrigger.Listener<>(criterion.triggerInstance(), holder, name));
        }

        void stopListening() {
            for (AdvancementHolder holder : heard) {
                holder.value().criteria().values().forEach(criterion -> criterion.trigger().removePlayerListeners(getAdvancements()));
            }
            heard.clear();
        }
    }

    private static AdvancementHolder advancement(GameTestHelper helper, String id) {
        return helper.getLevel().getServer().getAdvancements().get(Piko.id(id));
    }

    /**
     * Les sept progres de l'autocraft sont charges, chacun a son parent : la branche part de {@code autocraft}, le lancement est le tronc
     * dont pendent le fournisseur, la grappe, le mainteneur et le terminal sans fil, et l'assembleur pend du fournisseur. Le lancement et
     * la grappe n'ont que le critere « done », que seul le code accorde (au lancement, et a la pose d'une piece de grappe), les cinq
     * autres un critere d'objet par objet.
     */
    @GameTest(template = "empty")
    public static void autocraftAdvancementsLoad(GameTestHelper helper) {
        record Expected(String id, String parent, Set<String> criteria) {}
        Set<String> one = Set.of("item_0");
        List<Expected> branch = List.of(
                new Expected("autocraft_pattern", "autocraft", Set.of("item_0", "item_1")),
                new Expected("autocraft_launch", "autocraft_pattern", Set.of("done")),
                new Expected("autocraft_provider", "autocraft_launch", one),
                new Expected("autocraft_assembler", "autocraft_provider", one),
                new Expected("autocraft_cluster", "autocraft_launch", Set.of("done")),
                new Expected("autocraft_keeper", "autocraft_launch", one),
                new Expected("autocraft_wireless", "autocraft_launch", one));
        for (Expected expected : branch) {
            AdvancementHolder holder = advancement(helper, expected.id());
            helper.assertTrue(holder != null, "le progres piko:" + expected.id() + " est charge");
            helper.assertTrue(holder.value().parent().equals(Optional.of(Piko.id(expected.parent()))),
                    expected.id() + " pend de " + expected.parent() + " : " + holder.value().parent());
            helper.assertTrue(holder.value().criteria().keySet().equals(expected.criteria()),
                    expected.id() + " a les criteres " + expected.criteria() + " : " + holder.value().criteria().keySet());
        }
        helper.assertTrue(advancement(helper, "autocraft_launch").value().criteria().get("done").trigger() == CriteriaTriggers.IMPOSSIBLE,
                "le lancement ne se declenche que par le code");
        helper.assertTrue(advancement(helper, "autocraft_cluster").value().criteria().get("done").trigger() == CriteriaTriggers.IMPOSSIBLE,
                "la grappe ne se gagne que par le code, a la pose d'une piece (setPlacedBy)");
        helper.succeed();
    }

    private static final BlockPos CORE = new BlockPos(4, 1, 3);
    private static final BlockPos FIRST_STORAGE = new BlockPos(3, 1, 3);
    private static final BlockPos SECOND_CORE = new BlockPos(2, 1, 3);
    private static final BlockPos SECOND_STORAGE = new BlockPos(3, 1, 4);
    private static final BlockPos ALONE = new BlockPos(0, 1, 0);

    private static final ResourceLocation CLUSTER = Piko.id("autocraft_cluster");
    /**
     * Le progres de la grappe se decide dans une tache du serveur, planifiee a la pose : elle passe d'habitude juste apres le tick ou la pose
     * a eu lieu ({@code MinecraftServer.waitUntilNextTick} lance d'abord les taches en attente). Un serveur en retard peut la garder, mais
     * {@code MinecraftServer.shouldRun} la force des que le compteur depasse son tick de plus de 3 : cinq ticks d'attente garantissent
     * qu'elle a tourne, meme pour conclure que rien n'est tombe.
     */
    private static final int AWARD_TICKS = 5;

    /** Combien de fois le joueur a recu « Le cerveau de l'usine ». */
    private static long clusterAwards(RecordingPlayer player) {
        return player.awarded.stream().filter(CLUSTER::equals).count();
    }

    /** Un joueur qui ecoute le progres de la grappe comme un vrai joueur, loin des poses (sa boite ne gene aucune case). */
    private static RecordingPlayer clusterPlayer(GameTestHelper helper, String name) {
        RecordingPlayer player = new RecordingPlayer(helper.getLevel(), name);
        player.moveTo(helper.absoluteVec(new Vec3(-3, 1, -3)));
        player.listen(advancement(helper, "autocraft_cluster"));
        return player;
    }

    /**
     * Pose {@code item} en {@code pos} comme un joueur : l'objet en main, {@code ItemStack.useOn} sur la case. Cote serveur, NeoForge passe
     * par {@code CommonHooks.onPlaceItemIntoWorld} : il capture les instantanes pendant la pose, lance {@code BlockEvent.EntityPlaceEvent}
     * (qu'une protection peut annuler) et ne rappelle {@code onPlace} qu'apres {@code setPlacedBy}, comme pour un vrai clic. Rend le
     * resultat de la pose.
     */
    private static InteractionResult use(GameTestHelper helper, RecordingPlayer player, BlockPos pos, Item item) {
        BlockPos absolute = helper.absolutePos(pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        return player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    /** Comme {@link #use}, pour une pose qui doit passer : le bloc est la ensuite. */
    private static void place(GameTestHelper helper, RecordingPlayer player, BlockPos pos, Item item) {
        InteractionResult result = use(helper, player, pos, item);
        helper.assertTrue(result.consumesAction(), "la pose de " + item + " en " + pos + " passe : " + result);
        helper.assertBlockPresent(((BlockItem) item).getBlock(), pos);
    }

    /** Rien pendant la pose elle-meme : une protection peut encore l'annuler, le progres attend le tick suivant. */
    private static void nothingYet(GameTestHelper helper, RecordingPlayer player, String what) {
        helper.assertTrue(clusterAwards(player) == 0, what + " : rien pendant la pose, le progres attend le tick suivant : " + player.awarded);
    }

    /**
     * « Le cerveau de l'usine » par la vraie pose d'un joueur, coeur d'abord : le coeur seul ne donne rien (pas de memoire), la memoire
     * collee a lui le donne au tick suivant, une fois. La grappe est bien allumee ensuite (onPlace, rappele apres la pose).
     */
    @GameTest(template = "empty5")
    public static void clusterAdvancementCoreThenMemory(GameTestHelper helper) {
        RecordingPlayer player = clusterPlayer(helper, "finish_cluster_a");
        place(helper, player, CORE, PikoItems.CRAFTING_CORE.get());
        helper.startSequence().thenIdle(AWARD_TICKS).thenExecute(() -> {
            helper.assertTrue(clusterAwards(player) == 0, "un coeur seul ne donne rien : " + player.awarded);
            place(helper, player, FIRST_STORAGE, PikoItems.CRAFTING_STORAGE_1K.get());
            helper.assertTrue(helper.getBlockState(FIRST_STORAGE).getValue(CraftingClusters.FORMED), "la grappe est formee apres la pose");
            nothingYet(helper, player, "memoire contre le coeur");
        }).thenWaitUntil(() -> helper.assertTrue(clusterAwards(player) >= 1, "la memoire posee contre le coeur donne le progres : " + player.awarded))
                .thenIdle(AWARD_TICKS).thenExecute(() -> {
                    helper.assertTrue(clusterAwards(player) == 1, "une seule fois : " + player.awarded);
                    player.stopListening();
                }).thenSucceed();
    }

    /** Memoires d'abord, coeur en dernier : les memoires seules ne donnent rien, le coeur pose contre elles donne le progres, une fois. */
    @GameTest(template = "empty5")
    public static void clusterAdvancementMemoryThenCore(GameTestHelper helper) {
        RecordingPlayer player = clusterPlayer(helper, "finish_cluster_b");
        place(helper, player, FIRST_STORAGE, PikoItems.CRAFTING_STORAGE_1K.get());
        place(helper, player, SECOND_STORAGE, PikoItems.CRAFTING_STORAGE_4K.get());
        helper.startSequence().thenIdle(AWARD_TICKS).thenExecute(() -> {
            helper.assertTrue(clusterAwards(player) == 0, "des memoires sans coeur ne donnent rien : " + player.awarded);
            place(helper, player, CORE, PikoItems.CRAFTING_CORE.get());
            helper.assertTrue(helper.getBlockState(CORE).getValue(CraftingClusters.FORMED), "la grappe est formee apres la pose du coeur");
            nothingYet(helper, player, "coeur contre les memoires");
        }).thenWaitUntil(() -> helper.assertTrue(clusterAwards(player) >= 1, "le coeur contre les memoires donne le progres : " + player.awarded))
                .thenIdle(AWARD_TICKS).thenExecute(() -> {
                    helper.assertTrue(clusterAwards(player) == 1, "une seule fois : " + player.awarded);
                    player.stopListening();
                }).thenSucceed();
    }

    /**
     * Pas de grappe formee avec une memoire, pas de progres : une memoire seule, deux coeurs sans memoire, puis une memoire posee entre les
     * deux coeurs (une grappe a deux coeurs n'est pas formee).
     */
    @GameTest(template = "empty5")
    public static void clusterAdvancementNeedsAFormedCluster(GameTestHelper helper) {
        RecordingPlayer player = clusterPlayer(helper, "finish_cluster_c");
        place(helper, player, ALONE, PikoItems.CRAFTING_STORAGE_1K.get());
        place(helper, player, CORE, PikoItems.CRAFTING_CORE.get());
        place(helper, player, SECOND_CORE, PikoItems.CRAFTING_CORE.get());
        helper.startSequence().thenIdle(AWARD_TICKS).thenExecute(() -> {
            helper.assertTrue(clusterAwards(player) == 0, "une memoire seule, deux coeurs sans memoire : rien : " + player.awarded);
            place(helper, player, FIRST_STORAGE, PikoItems.CRAFTING_STORAGE_1K.get());
            helper.assertFalse(helper.getBlockState(FIRST_STORAGE).getValue(CraftingClusters.FORMED), "deux coeurs : la grappe n'est pas formee");
        }).thenIdle(AWARD_TICKS).thenExecute(() -> {
            helper.assertTrue(clusterAwards(player) == 0, "une memoire entre deux coeurs ne donne rien : " + player.awarded);
            player.stopListening();
        }).thenSucceed();
    }

    /**
     * Une pose annulee par une protection (FTB Chunks, sur un serveur, annule ainsi {@code EntityPlaceEvent} pour un non-membre dans un
     * chunk protege) : la memoire n'est pas posee contre le coeur, elle reste en main, et le progres ne tombe pas, ni pendant la pose ni au
     * tick suivant.
     */
    @GameTest(template = "empty5")
    public static void clusterAdvancementNotForACancelledPlacement(GameTestHelper helper) {
        RecordingPlayer player = clusterPlayer(helper, "finish_cluster_d");
        place(helper, player, CORE, PikoItems.CRAFTING_CORE.get());
        helper.startSequence().thenIdle(AWARD_TICKS).thenExecute(() -> {
            Consumer<BlockEvent.EntityPlaceEvent> protection = event -> {
                if (event.getEntity() == player) {
                    event.setCanceled(true);
                }
            };
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, protection);
            InteractionResult result;
            try {
                result = use(helper, player, FIRST_STORAGE, PikoItems.CRAFTING_STORAGE_1K.get());
            } finally {
                NeoForge.EVENT_BUS.unregister(protection);
            }
            helper.assertFalse(result.consumesAction(), "la protection refuse la pose : " + result);
            helper.assertBlockNotPresent(PikoBlocks.CRAFTING_STORAGE_1K.get(), FIRST_STORAGE);
            helper.assertTrue(player.getMainHandItem().is(PikoItems.CRAFTING_STORAGE_1K.get()) && player.getMainHandItem().getCount() == 1,
                    "la memoire reste en main : " + player.getMainHandItem());
            helper.assertTrue(clusterAwards(player) == 0, "une pose annulee ne donne rien pendant la pose : " + player.awarded);
        }).thenIdle(AWARD_TICKS).thenExecute(() -> {
            helper.assertTrue(clusterAwards(player) == 0, "une pose annulee ne donne rien au tick suivant : " + player.awarded);
            player.stopListening();
        }).thenSucceed();
    }

    /** Une memoire posee contre le coeur puis retiree avant le tick suivant (par un autre mod, une casse) : le progres ne tombe pas. */
    @GameTest(template = "empty5")
    public static void clusterAdvancementNotForABlockGoneBeforeTheNextTick(GameTestHelper helper) {
        RecordingPlayer player = clusterPlayer(helper, "finish_cluster_e");
        place(helper, player, CORE, PikoItems.CRAFTING_CORE.get());
        helper.startSequence().thenIdle(AWARD_TICKS).thenExecute(() -> {
            place(helper, player, FIRST_STORAGE, PikoItems.CRAFTING_STORAGE_1K.get());
            helper.setBlock(FIRST_STORAGE, Blocks.AIR);
            nothingYet(helper, player, "memoire posee puis retiree");
        }).thenIdle(AWARD_TICKS).thenExecute(() -> {
            helper.assertTrue(clusterAwards(player) == 0, "la memoire n'est plus la au tick suivant : rien : " + player.awarded);
            player.stopListening();
        }).thenSucceed();
    }

    /**
     * Le meme joueur et la meme case dans le meme tick (la pose, puis deux appels de plus) : une seule tache planifiee, donc un seul
     * progres. Le faux joueur n'a jamais le progres pour de vrai (il note chaque octroi), un doublon se verrait donc.
     */
    @GameTest(template = "empty5")
    public static void clusterAdvancementPlannedOncePerPlayerAndPlace(GameTestHelper helper) {
        RecordingPlayer player = clusterPlayer(helper, "finish_cluster_f");
        place(helper, player, CORE, PikoItems.CRAFTING_CORE.get());
        helper.startSequence().thenIdle(AWARD_TICKS).thenExecute(() -> {
            place(helper, player, FIRST_STORAGE, PikoItems.CRAFTING_STORAGE_1K.get());
            BlockPos memory = helper.absolutePos(FIRST_STORAGE);
            CraftingClusters.awardFormed(helper.getLevel(), memory, player);
            CraftingClusters.awardFormed(helper.getLevel(), memory, player);
            nothingYet(helper, player, "trois demandes pour la meme case");
        }).thenWaitUntil(() -> helper.assertTrue(clusterAwards(player) >= 1, "la memoire donne le progres : " + player.awarded))
                .thenIdle(AWARD_TICKS).thenExecute(() -> {
                    helper.assertTrue(clusterAwards(player) == 1, "une seule tache pour le meme joueur et la meme case : " + player.awarded);
                    player.stopListening();
                }).thenSucceed();
    }

    /**
     * Le progres « Au travail ! » tombe quand un joueur lance une fabrication depuis un terminal, et seulement quand le lancement a
     * demarre : un manque de matieres ne donne rien, un second lancement refuse pour sa cadence non plus, et un lancement reussi ne le donne
     * qu'une fois. Deux joueurs aux noms uniques : le limiteur de cadence garde ses tables par UUID, partagees par tous les tests.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void launchAwardsAdvancementOnlyWhenStarted(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        RecordingPlayer missing = new RecordingPlayer(helper.getLevel(), "finish_launch_a");
        RecordingPlayer launcher = new RecordingPlayer(helper.getLevel(), "finish_launch_b");
        ItemStack sticks = new ItemStack(Items.STICK);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            Launch refused = AutocraftGameTests.terminalMenu(helper, missing).launchCraft(sticks, 4, null);
            helper.assertTrue(refused.status() == Status.MISSING, "sans buche en stock, le lancement est refuse pour le manque : " + refused.status());
            helper.assertTrue(missing.awarded.isEmpty(), "un lancement refuse ne donne rien : " + missing.awarded);
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(network.insert(new ItemStack(Items.OAK_LOG, 4), false).isEmpty(), "4 buches au reseau");
            Launch started = AutocraftGameTests.terminalMenu(helper, launcher).launchCraft(sticks, 4, null);
            helper.assertTrue(started.status() == Status.STARTED, "avec les buches il demarre : " + started.status() + " " + started.message().getString());
            helper.assertTrue(launcher.awarded.equals(List.of(LAUNCH)), "le joueur recoit piko:autocraft_launch, une fois : " + launcher.awarded);
            Launch tooFast = AutocraftGameTests.terminalMenu(helper, launcher).launchCraft(sticks, 4, null);
            helper.assertTrue(tooFast.status() == Status.TOO_FAST, "un second lancement du meme tick est refuse : " + tooFast.status());
            helper.assertTrue(launcher.awarded.equals(List.of(LAUNCH)), "un refus pour cadence ne le redonne pas : " + launcher.awarded);
            helper.assertTrue(missing.awarded.isEmpty(), "le premier joueur n'a toujours rien : " + missing.awarded);
        }).thenSucceed();
    }

    /**
     * Ctrl + Maj + clic (la voie {@code CRAFT_MANY} du menu) passe par le meme point d'accord que le plan et les terminaux : un lancement
     * refuse faute de buches ne donne rien, celui qui demarre donne le progres, une fois. Noms uniques : le limiteur de cadence garde ses
     * tables par UUID.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void craftManyAwardsAdvancementOnlyWhenStarted(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        RecordingPlayer missing = new RecordingPlayer(helper.getLevel(), "finish_many_a");
        RecordingPlayer launcher = new RecordingPlayer(helper.getLevel(), "finish_many_b");
        ItemStack sticks = new ItemStack(Items.STICK);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            AutocraftGameTests.terminalMenu(helper, missing).handleAction(TerminalMenu.CRAFT_MANY, sticks);
            helper.assertTrue(missing.awarded.isEmpty(), "Ctrl + Maj + clic sans buche en stock ne donne rien : " + missing.awarded);
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(network.insert(new ItemStack(Items.OAK_LOG, 8), false).isEmpty(), "8 buches au reseau");
            AutocraftGameTests.terminalMenu(helper, launcher).handleAction(TerminalMenu.CRAFT_MANY, sticks);
            helper.assertTrue(launcher.awarded.equals(List.of(LAUNCH)), "le lancement de Ctrl + Maj + clic donne piko:autocraft_launch, une fois : " + launcher.awarded);
            helper.assertTrue(missing.awarded.isEmpty(), "le premier joueur n'a toujours rien : " + missing.awarded);
        }).thenSucceed();
    }
}

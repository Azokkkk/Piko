package fr.piko.test;

import fr.piko.Piko;
import fr.piko.block.MachineBlock;
import fr.piko.menu.GuiPanel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineMenu;
import fr.piko.api.menu.MenuButtonHost;
import fr.piko.network.CraftJobsPayload;
import fr.piko.network.CraftPlanPayload;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CpuLogic;
import fr.piko.storage.CraftingClusters;
import fr.piko.storage.CraftingCoreBlockEntity;
import fr.piko.storage.CraftingMonitorBlockEntity;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.MolecularAssemblerBlockEntity;
import fr.piko.storage.Pattern;
import fr.piko.storage.PatternProviderBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.craft.CoreRules;
import fr.piko.storage.craft.CpuNames;
import fr.piko.storage.craft.CpuSelection;
import fr.piko.storage.craft.CpuSelection.Health;
import fr.piko.storage.craft.CpuSelection.Mode;
import fr.piko.storage.craft.CpuSelection.Requester;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftPlan;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingMemory;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.CraftingService.Status;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le coeur de fabrication et sa grappe : decouverte des pieces, etat {@code FORMED}, et le coeur comme unite de calcul. Le reseau est
 * celui de {@link StorageGameTests} (ordinateur (0,1,1), cable (1,1,1), lecteur (2,1,1)) ; la grappe A touche le lecteur.
 * <ul>
 * <li>grappe A : coeur {@link #CORE_A} (3,1,1), memoire {@link #MEM_A} (4,1,1), coprocesseurs en (3,1,2) et (4,1,2) ;</li>
 * <li>grappe B : coeur {@link #CORE_B} (2,2,1), memoire {@link #MEM_B} (2,3,1), qui ne touche pas la grappe A ;</li>
 * <li>les taches « pierre » passent par {@link #stoneProviders} : un coffre ne rend jamais la pierre, donc une operation lancee y reste
 * visible et la tache attend, sans jamais finir.</li>
 * </ul>
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AutocraftCoreGameTests {
    static final BlockPos CORE_A = new BlockPos(3, 1, 1);
    static final BlockPos MEM_A = new BlockPos(4, 1, 1);
    static final BlockPos CORE_B = new BlockPos(2, 2, 1);
    static final BlockPos MEM_B = new BlockPos(2, 3, 1);
    /** Le bail d'un ecran de fabrication : 4 passages du coeur. Un ecran qui montre quelque chose sans qu'on le rafraichisse se vide au-dela. */
    private static final int LEASE = 4 * CpuLogic.DISPATCH_TICKS;
    /** L'ecran de fabrication de la grappe A, contre la memoire : la place du second coeur, qu'aucun test n'utilise avec lui. */
    private static final BlockPos MONITOR_A = new BlockPos(4, 1, 2);
    /** Un second coeur contre la grappe A (a la place d'un coprocesseur) : la grappe n'est plus valide. */
    private static final BlockPos SECOND_CORE = new BlockPos(4, 1, 2);
    /** L'assembleur moleculaire des tests de reglages d'ecran : loin de la grappe A. */
    private static final BlockPos ASSEMBLER = new BlockPos(0, 1, 3);
    /** Les fournisseurs « pierre », dans l'ordre ou {@link #stoneProviders} les pose : chacun sert le coffre au-dessus de lui. */
    private static final List<BlockPos> STONE_SPOTS = List.of(new BlockPos(1, 2, 1), new BlockPos(0, 2, 1), new BlockPos(2, 2, 1));

    /** Pose un coeur, sa batterie pleine. */
    static CraftingCoreBlockEntity core(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, PikoBlocks.CRAFTING_CORE.get());
        CraftingCoreBlockEntity core = helper.getBlockEntity(pos);
        core.getEnergy().setStored(CoreRules.ENERGY_CAPACITY);
        return core;
    }

    static void part(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
    }

    /**
     * Pose les {@code count} premiers fournisseurs « pierre » : chacun porte le motif de traitement 1 pave -> 1 pierre et sert un coffre
     * vanilla qui garde les paves et ne rend rien.
     */
    static void stoneProviders(GameTestHelper helper, int count) {
        ProcessingPattern pattern = new ProcessingPattern(List.of(AutocraftMachineGameTests.entry(Items.COBBLESTONE, 1)),
                List.of(AutocraftMachineGameTests.entry(Items.STONE, 1)));
        for (int i = 0; i < count; i++) {
            AutocraftMachineGameTests.provider(helper, STONE_SPOTS.get(i), Direction.UP, AutocraftMachineGameTests.processingStack(pattern));
            helper.setBlock(STONE_SPOTS.get(i).above(), Blocks.CHEST);
        }
    }

    /** Les paves que les {@code providers} premiers coffres ont recus : une operation lancee y est visible. */
    private static int cobbleInChests(GameTestHelper helper, int providers) {
        int total = 0;
        for (int i = 0; i < providers; i++) {
            ChestBlockEntity chest = helper.getBlockEntity(STONE_SPOTS.get(i).above());
            total += chest.countItem(Items.COBBLESTONE);
        }
        return total;
    }

    /** Met ces objets dans le stockage du reseau. */
    private static void stock(GameTestHelper helper, Item item, int count) {
        helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(item, count), false).isEmpty(), count + " x " + item + " en stock");
    }

    /**
     * Lance {@code amount} exemplaires de {@code item} (la fabrication doit repondre {@code STARTED}) et rend la tache de l'unite : celle
     * de {@code cpu} si elle est donnee, sinon l'unite qui porte cette cible.
     */
    static CraftingJob launchOn(GameTestHelper helper, Item item, long amount, @Nullable BlockPos cpu) {
        return launchOn(helper, item, amount, cpu, Requester.PLAYER);
    }

    /** Comme {@link #launchOn(GameTestHelper, Item, long, BlockPos)}, pour ce demandeur : le choix automatique en depend. */
    static CraftingJob launchOn(GameTestHelper helper, Item item, long amount, @Nullable BlockPos cpu, Requester requester) {
        StorageNetwork network = AutocraftGameTests.live(helper);
        BlockPos unitPos = cpu == null ? null : helper.absolutePos(cpu);
        Launch launch = CraftingService.launch(helper.getLevel(), network, AutocraftGameTests.key(item), amount, unitPos, null, requester);
        helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
        for (CraftingCpu unit : network.cpus()) {
            CraftingJob job = unit.job();
            if ((unitPos == null || unit.cpuPos().equals(unitPos)) && job != null && job.target().equals(AutocraftGameTests.key(item))) {
                return job;
            }
        }
        helper.assertTrue(false, "aucune unite ne porte la tache");
        return null;
    }

    /** La grappe A : un coeur et une memoire 1k. */
    static CraftingCoreBlockEntity clusterA(GameTestHelper helper) {
        CraftingCoreBlockEntity core = core(helper, CORE_A);
        part(helper, MEM_A, PikoBlocks.CRAFTING_STORAGE_1K.get());
        return core;
    }

    /**
     * La cle de traduction de la raison de la tache, ou vide si elle n'en dit aucune (ou si la tache n'existe pas : une etape d'une
     * sequence qui suit un lancement refuse tourne encore une fois, et ne doit pas planter le serveur de test).
     */
    private static String reasonKey(@Nullable CraftingJob job) {
        return job == null || job.reason() == null ? "" : AutocraftGameTests.messageKey(job.reason());
    }

    /** Les operations lancees par la tache, ou -1 si elle n'existe pas (voir {@link #reasonKey}). */
    private static long doneOps(@Nullable CraftingJob job) {
        return job == null ? -1 : job.doneOps();
    }

    private static boolean formed(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(CraftingClusters.FORMED);
    }

    private static void assertFormed(GameTestHelper helper, boolean expected, BlockPos... positions) {
        for (BlockPos pos : positions) {
            helper.assertTrue(formed(helper, pos) == expected, pos + " : FORMED devrait valoir " + expected + " (" + helper.getBlockState(pos) + ")");
        }
    }

    /** La grappe A : un coeur, une memoire 1k, un coprocesseur et un ecran, qui s'allument ensemble et s'eteignent a la casse du coeur. */
    @GameTest(template = "empty5")
    public static void clusterShowsFormed(GameTestHelper helper) {
        BlockPos coprocessor = new BlockPos(3, 1, 2);
        BlockPos monitor = new BlockPos(4, 1, 2);
        part(helper, MEM_A, PikoBlocks.CRAFTING_STORAGE_1K.get());
        part(helper, coprocessor, PikoBlocks.CRAFTING_COPROCESSOR.get());
        part(helper, monitor, PikoBlocks.CRAFTING_MONITOR.get());
        assertFormed(helper, false, MEM_A, coprocessor, monitor);
        core(helper, CORE_A);
        assertFormed(helper, true, CORE_A, MEM_A, coprocessor, monitor);

        helper.setBlock(CORE_A, Blocks.AIR);
        assertFormed(helper, false, MEM_A, coprocessor, monitor);
        core(helper, CORE_A);
        assertFormed(helper, true, CORE_A, MEM_A, coprocessor, monitor);
        helper.succeed();
    }

    /** Sans coeur, une grappe est inerte ; et chaque bloc de grappe est eteint des sa pose (l'etat par defaut ne dit pas « forme »). */
    @GameTest(template = "empty5")
    public static void clusterWithoutCoreIsInert(GameTestHelper helper) {
        part(helper, MEM_A, PikoBlocks.CRAFTING_STORAGE_1K.get());
        part(helper, new BlockPos(3, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        assertFormed(helper, false, MEM_A, new BlockPos(3, 1, 2));
        for (Block block : List.of(PikoBlocks.CRAFTING_CORE.get(), PikoBlocks.CRAFTING_STORAGE_1K.get(), PikoBlocks.CRAFTING_STORAGE_4K.get(),
                PikoBlocks.CRAFTING_STORAGE_16K.get(), PikoBlocks.CRAFTING_STORAGE_64K.get(), PikoBlocks.CRAFTING_COPROCESSOR.get(),
                PikoBlocks.CRAFTING_MONITOR.get())) {
            helper.assertFalse(block.defaultBlockState().getValue(CraftingClusters.FORMED), block + " : eteint par defaut");
        }
        helper.succeed();
    }

    /** Deux coeurs dans la meme grappe : aucune piece ne s'allume, et la grappe se reforme quand l'un des deux part. */
    @GameTest(template = "empty5")
    public static void twoCoresUnformTheCluster(GameTestHelper helper) {
        BlockPos second = new BlockPos(4, 1, 2);
        core(helper, CORE_A);
        part(helper, MEM_A, PikoBlocks.CRAFTING_STORAGE_1K.get());
        assertFormed(helper, true, CORE_A, MEM_A);
        core(helper, second);
        assertFormed(helper, false, CORE_A, MEM_A, second);
        helper.setBlock(second, Blocks.AIR);
        assertFormed(helper, true, CORE_A, MEM_A);
        helper.succeed();
    }

    /** Un cable de donnees n'est pas une piece : deux grappes qu'il separe sont deux grappes, chacune formee. */
    @GameTest(template = "empty5")
    public static void cableSeparatesClusters(GameTestHelper helper) {
        BlockPos coreOne = new BlockPos(3, 1, 1);
        BlockPos coreTwo = new BlockPos(3, 1, 4);
        core(helper, coreOne);
        part(helper, new BlockPos(3, 1, 2), PikoBlocks.CRAFTING_STORAGE_1K.get());
        part(helper, new BlockPos(3, 1, 3), PikoBlocks.DATA_CABLE.get());
        core(helper, coreTwo);
        part(helper, new BlockPos(4, 1, 4), PikoBlocks.CRAFTING_STORAGE_1K.get());
        assertFormed(helper, true, coreOne, new BlockPos(3, 1, 2), coreTwo, new BlockPos(4, 1, 4));
        helper.assertTrue(CraftingClusters.cluster(helper.getLevel(), helper.absolutePos(coreOne)).members().size() == 2,
                "la premiere grappe a deux blocs");
        helper.assertTrue(CraftingClusters.cluster(helper.getLevel(), helper.absolutePos(coreTwo)).members().size() == 2,
                "la seconde aussi");
        helper.succeed();
    }

    /** Les pieces de grappe sont des blocs du reseau de stockage : elles entrent dans son graphe, et en sortent quand on les casse. */
    @GameTest(template = "empty5")
    public static void clusterBlocksJoinTheNetwork(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        core(helper, CORE_A);
        part(helper, MEM_A, PikoBlocks.CRAFTING_STORAGE_1K.get());
        BlockPos cable = helper.absolutePos(StorageGameTests.CABLE);
        var members = StorageNetworkManager.graph(helper.getLevel(), cable).members();
        helper.assertTrue(members.contains(helper.absolutePos(CORE_A)), "le coeur est dans le graphe");
        helper.assertTrue(members.contains(helper.absolutePos(MEM_A)), "la memoire aussi");
        helper.setBlock(MEM_A, Blocks.AIR);
        helper.assertFalse(StorageNetworkManager.graph(helper.getLevel(), cable).members().contains(helper.absolutePos(MEM_A)),
                "casser la memoire la retire du graphe (cache invalide)");
        helper.succeed();
    }

    /**
     * Casser une piece du milieu coupe la grappe en deux : la moitie sans coeur s'eteint, l'autre reste formee. C'est le cas qui exige de
     * reparcourir les voisins de la position cassee, et non la seule position.
     */
    @GameTest(template = "empty5")
    public static void removingAPieceSplitsTheCluster(GameTestHelper helper) {
        BlockPos[] line = {new BlockPos(0, 2, 3), new BlockPos(1, 2, 3), new BlockPos(2, 2, 3), new BlockPos(3, 2, 3), new BlockPos(4, 2, 3)};
        core(helper, line[0]);
        for (int i = 1; i < line.length; i++) {
            part(helper, line[i], PikoBlocks.CRAFTING_STORAGE_4K.get());
        }
        assertFormed(helper, true, line);
        helper.setBlock(line[2], Blocks.AIR);
        assertFormed(helper, true, line[0], line[1]);
        assertFormed(helper, false, line[3], line[4]);
        part(helper, line[2], PikoBlocks.CRAFTING_STORAGE_4K.get());
        assertFormed(helper, true, line);
        helper.succeed();
    }

    /**
     * Le coeur garde FORMED apres ses premiers ticks. L'entite d'un bloc est creee apres sa pose, avec l'etat qu'on posait : celui d'avant
     * que la pose ait allume la grappe. Si elle le gardait, le premier voyant allume (POWERED) reecrirait cet etat dans le monde, et la
     * grappe s'eteindrait. Les entites du coeur et de l'ecran doivent donc connaitre l'etat qu'a le monde.
     */
    @GameTest(template = "empty5")
    public static void formedSurvivesTheFirstTicks(GameTestHelper helper) {
        BlockPos monitor = new BlockPos(4, 1, 2);
        part(helper, MEM_A, PikoBlocks.CRAFTING_STORAGE_1K.get());
        CraftingCoreBlockEntity core = core(helper, CORE_A);
        part(helper, monitor, PikoBlocks.CRAFTING_MONITOR.get());
        assertFormed(helper, true, CORE_A, MEM_A, monitor);
        helper.runAfterDelay(5, () -> {
            assertFormed(helper, true, CORE_A, MEM_A, monitor);
            helper.assertTrue(core.getBlockState().getValue(CraftingClusters.FORMED), "l'entite du coeur connait l'etat du monde");
            helper.assertTrue(helper.getBlockEntity(monitor).getBlockState().getValue(CraftingClusters.FORMED), "l'entite de l'ecran aussi");
            helper.assertTrue(helper.getBlockState(CORE_A).getValue(MachineBlock.POWERED), "la batterie pleine a allume le voyant du coeur");
            helper.succeed();
        });
    }

    /**
     * Poser le coeur allume cinq pieces : la grappe n'est parcourue qu'une fois. Chaque piece qui passe a FORMED repasse par la pose du
     * meme bloc, et ne doit rien relancer (sinon la mise a jour de la derniere repartirait pour chacune des autres). La rangee compte un
     * ecran : sa garde est celle des autres blocs de grappe, et elle est ainsi couverte aussi.
     */
    @GameTest(template = "empty5")
    public static void formedUpdateDoesNotRescan(GameTestHelper helper) {
        for (int x = 0; x < 3; x++) {
            part(helper, new BlockPos(x, 2, 2), PikoBlocks.CRAFTING_STORAGE_1K.get());
        }
        part(helper, new BlockPos(3, 2, 2), PikoBlocks.CRAFTING_MONITOR.get());
        int before = CraftingClusters.scans();
        core(helper, new BlockPos(4, 2, 2));
        assertFormed(helper, true, new BlockPos(0, 2, 2), new BlockPos(1, 2, 2), new BlockPos(2, 2, 2), new BlockPos(3, 2, 2), new BlockPos(4, 2, 2));
        helper.assertTrue(CraftingClusters.scans() - before == 1, "un seul parcours pour la pose du coeur : " + (CraftingClusters.scans() - before));
        helper.succeed();
    }

    /** Chaque bloc de grappe tombe sous sa forme d'objet ; le coeur garde en plus son energie. */
    @GameTest(template = "empty5")
    public static void clusterBlocksDropThemselves(GameTestHelper helper) {
        Map<BlockPos, Item> expected = Map.of(
                new BlockPos(0, 1, 0), PikoItems.CRAFTING_STORAGE_1K.get(), new BlockPos(1, 1, 0), PikoItems.CRAFTING_STORAGE_4K.get(),
                new BlockPos(2, 1, 0), PikoItems.CRAFTING_STORAGE_16K.get(), new BlockPos(3, 1, 0), PikoItems.CRAFTING_STORAGE_64K.get(),
                new BlockPos(4, 1, 0), PikoItems.CRAFTING_COPROCESSOR.get(), new BlockPos(0, 1, 2), PikoItems.CRAFTING_MONITOR.get());
        part(helper, new BlockPos(0, 1, 0), PikoBlocks.CRAFTING_STORAGE_1K.get());
        part(helper, new BlockPos(1, 1, 0), PikoBlocks.CRAFTING_STORAGE_4K.get());
        part(helper, new BlockPos(2, 1, 0), PikoBlocks.CRAFTING_STORAGE_16K.get());
        part(helper, new BlockPos(3, 1, 0), PikoBlocks.CRAFTING_STORAGE_64K.get());
        part(helper, new BlockPos(4, 1, 0), PikoBlocks.CRAFTING_COPROCESSOR.get());
        part(helper, new BlockPos(0, 1, 2), PikoBlocks.CRAFTING_MONITOR.get());
        expected.forEach((pos, item) -> {
            var drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos),
                    helper.getLevel().getBlockEntity(helper.absolutePos(pos)));
            helper.assertTrue(drops.size() == 1 && drops.getFirst().is(item) && drops.getFirst().getCount() == 1, pos + " tombe sous la forme de " + item + " : " + drops);
        });

        CraftingCoreBlockEntity core = core(helper, CORE_A);
        core.getEnergy().setStored(12_345);
        var drops = Block.getDrops(helper.getBlockState(CORE_A), helper.getLevel(), helper.absolutePos(CORE_A), core);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(PikoItems.CRAFTING_CORE.get()), "le coeur tombe : " + drops);
        ItemStack dropped = drops.getFirst();
        helper.assertTrue(Integer.valueOf(12_345).equals(dropped.get(PikoDataComponents.ENERGY.get())), "avec son energie : " + dropped.getComponents());
        helper.succeed();
    }

    // --- Le coeur, unite de calcul ---

    /**
     * Le coeur est une unite de calcul du reseau, avec le processeur : les deux sont dans {@code cpus()}, dans l'ordre d'un parcours
     * depuis l'ordinateur central, quel que soit le bloc qui a calcule le graphe. Un graphe calcule depuis le lecteur decouvre le coeur
     * (contre lui) avant le processeur : sans le rangement, les deux listes ne seraient pas les memes et le numero d'un coeur changerait.
     */
    @GameTest(template = "empty5")
    public static void coreJoinsTheNetworkAsCpu(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        CraftingCoreBlockEntity core = clusterA(helper);
        // lue apres la pose : le reseau rendu par buildNetwork est un instantane
        List<CraftingCpu> cpus = AutocraftGameTests.live(helper).cpus();
        helper.assertTrue(cpus.equals(List.of(processor, core)), "le processeur puis le coeur : " + cpus);
        helper.assertTrue(core.memoryCapacity() == 1_024, "la capacite du coeur est celle de la grappe : " + core.memoryCapacity());
        StorageNetworkManager.invalidate(helper.getLevel());
        StorageNetwork fromDrive = StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(StorageGameTests.DRIVE));
        helper.assertTrue(fromDrive.cpus().equals(cpus), "le meme ordre depuis le lecteur : " + fromDrive.cpus());
        helper.succeed();
    }

    /** Avec deux coprocesseurs, un passage lance trois operations (P = 3), chez trois fournisseurs, puis le suivant trois autres. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void threeOperationsPerPassWithTwoCoprocessors(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 3);
        CraftingCoreBlockEntity core = clusterA(helper);
        part(helper, new BlockPos(3, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        part(helper, new BlockPos(4, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        CraftingJob[] job = new CraftingJob[1];
        long[] first = new long[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(core.coprocessors() == 2, "deux coprocesseurs : " + core.coprocessors());
            stock(helper, Items.COBBLESTONE, 6);
            job[0] = launchOn(helper, Items.STONE, 6, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) > 0, "le premier passage n'a rien lance")).thenExecute(() -> {
            first[0] = helper.getTick();
            helper.assertTrue(job[0].doneOps() == 3, "trois operations au premier passage : " + job[0].doneOps());
            helper.assertTrue(cobbleInChests(helper, 3) == 3, "un pave dans chaque coffre : " + cobbleInChests(helper, 3));
        }).thenWaitUntil(() -> {
            helper.assertTrue(job[0].doneOps() == 6, "les trois autres au passage suivant : " + job[0].doneOps());
            helper.assertTrue(helper.getTick() - first[0] <= 6, "au plus tard 6 ticks apres le premier : " + (helper.getTick() - first[0]));
        }).thenExecute(() -> {
            helper.assertTrue(cobbleInChests(helper, 3) == 6, "six paves partis, pas un de plus : " + cobbleInChests(helper, 3));
            helper.assertTrue(job[0].steps().isEmpty(), "plus rien a lancer");
        }).thenSucceed();
    }

    /** Sans coprocesseur, une operation par passage de 5 ticks, meme avec trois fournisseurs libres. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void oneOperationPerPassWithoutCoprocessor(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 3);
        clusterA(helper);
        CraftingJob[] job = new CraftingJob[1];
        long[] first = new long[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 6);
            job[0] = launchOn(helper, Items.STONE, 6, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) > 0, "le premier passage n'a rien lance")).thenExecute(() -> {
            first[0] = helper.getTick();
            helper.assertTrue(job[0].doneOps() == 1, "une operation au premier passage : " + job[0].doneOps());
        }).thenWaitUntil(() -> {
            helper.assertTrue(job[0].doneOps() == 2, "la seconde au passage suivant, sans en avoir lance trois : " + job[0].doneOps());
            helper.assertTrue(helper.getTick() - first[0] <= 6, "au plus tard 6 ticks apres la premiere : " + (helper.getTick() - first[0]));
        }).thenSucceed();
    }

    // --- Un seul fournisseur devant une machine : les coprocesseurs la remplissent ---

    /** Le four vanilla des tests de parallelisme sur une seule machine, sous {@link #FURNACE_PROVIDER}. */
    private static final BlockPos FURNACE = new BlockPos(1, 1, 0);
    /** Le fournisseur au-dessus du four, fixe sur sa face du bas : il touche la face du haut du four, celle de la case d'entree. */
    private static final BlockPos FURNACE_PROVIDER = new BlockPos(1, 2, 0);

    /**
     * Le reseau, un four vanilla sans combustible (rien ne cuit : on compte ce qui entre dans sa case d'entree) et, au-dessus, un seul
     * fournisseur qui porte le motif 1 fer brut -> 1 lingot. Un cable en (1,2,1) relie le fournisseur au cable du reseau. Rend le fournisseur.
     */
    private static PatternProviderBlockEntity furnaceUnderOneProvider(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        helper.setBlock(FURNACE, Blocks.FURNACE);
        helper.setBlock(new BlockPos(1, 2, 1), PikoBlocks.DATA_CABLE.get());
        ProcessingPattern smelt = new ProcessingPattern(List.of(AutocraftMachineGameTests.entry(Items.RAW_IRON, 1)),
                List.of(AutocraftMachineGameTests.entry(Items.IRON_INGOT, 1)));
        return AutocraftMachineGameTests.provider(helper, FURNACE_PROVIDER, Direction.DOWN, AutocraftMachineGameTests.processingStack(smelt));
    }

    /** La grappe A et ses deux coprocesseurs : P = 3. */
    private static CraftingCoreBlockEntity clusterAWithTwoCoprocessors(GameTestHelper helper) {
        CraftingCoreBlockEntity core = clusterA(helper);
        part(helper, new BlockPos(3, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        part(helper, new BlockPos(4, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        return core;
    }

    /** Les fers bruts dans la case d'entree du four. */
    private static int furnaceInput(GameTestHelper helper) {
        AbstractFurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE);
        return furnace.getItem(0).is(Items.RAW_IRON) ? furnace.getItem(0).getCount() : 0;
    }

    /**
     * Le defaut de l'issue #22 : un four sous un seul fournisseur, un coeur a deux coprocesseurs. Trois minerais partent au premier passage,
     * pas un (le fournisseur acceptait une seule operation par tick), puis trois autres au passage suivant.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void coprocessorsFillOneVanillaFurnace(GameTestHelper helper) {
        furnaceUnderOneProvider(helper);
        clusterAWithTwoCoprocessors(helper);
        CraftingJob[] job = new CraftingJob[1];
        long[] first = new long[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.RAW_IRON, 64);
            job[0] = launchOn(helper, Items.IRON_INGOT, 64, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) > 0, "le premier passage n'a rien lance")).thenExecute(() -> {
            first[0] = helper.getTick();
            helper.assertTrue(job[0].doneOps() == 3, "trois operations au premier passage : " + job[0].doneOps());
            helper.assertTrue(furnaceInput(helper) == 3, "trois minerais dans la case d'entree du four, pas un : " + furnaceInput(helper));
        }).thenWaitUntil(() -> {
            helper.assertTrue(job[0].doneOps() == 6, "trois autres au passage suivant : " + job[0].doneOps());
            helper.assertTrue(helper.getTick() - first[0] <= 6, "au plus tard 6 ticks apres le premier : " + (helper.getTick() - first[0]));
        }).thenExecute(() -> helper.assertTrue(furnaceInput(helper) == 6, "six minerais dans le four : " + furnaceInput(helper))).thenSucceed();
    }

    /**
     * Un four qui a deja 63 minerais n'a de place que pour un : une operation part, les suivantes sont refusees par la simulation, et rien
     * n'est perdu (le reste attend dans la memoire de la tache).
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void aFullFurnaceRefusesTheNextOperation(GameTestHelper helper) {
        furnaceUnderOneProvider(helper);
        AbstractFurnaceBlockEntity furnace = helper.getBlockEntity(FURNACE);
        furnace.setItem(0, new ItemStack(Items.RAW_IRON, 63));
        clusterAWithTwoCoprocessors(helper);
        CraftingJob[] job = new CraftingJob[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.RAW_IRON, 64);
            job[0] = launchOn(helper, Items.IRON_INGOT, 64, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) > 0, "le premier passage n'a rien lance")).thenIdle(2 * CpuLogic.DISPATCH_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(job[0].doneOps() == 1, "une seule operation en trois passages : la case est pleine : " + job[0].doneOps());
                    helper.assertTrue(furnaceInput(helper) == 64, "la case d'entree est pleine : " + furnaceInput(helper));
                    long memory = job[0].memory().get(AutocraftGameTests.key(Items.RAW_IRON));
                    helper.assertTrue(memory == 63, "les 63 autres minerais attendent dans la memoire : " + memory);
                }).thenSucceed();
    }

    /** Le mode bloquant garde son sens : un lot a la fois dans la machine, meme avec P = 3. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void blockingModeStillSendsOneAtATime(GameTestHelper helper) {
        furnaceUnderOneProvider(helper).setBlocking(true);
        clusterAWithTwoCoprocessors(helper);
        CraftingJob[] job = new CraftingJob[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.RAW_IRON, 64);
            job[0] = launchOn(helper, Items.IRON_INGOT, 64, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) > 0, "le premier passage n'a rien lance")).thenExecute(() -> {
            helper.assertTrue(job[0].doneOps() == 1, "mode bloquant : une operation au premier passage : " + job[0].doneOps());
            helper.assertTrue(furnaceInput(helper) == 1, "un seul minerai dans le four : " + furnaceInput(helper));
        }).thenIdle(2 * CpuLogic.DISPATCH_TICKS).thenExecute(() -> {
            helper.assertTrue(job[0].doneOps() == 1, "le four garde son minerai : rien d'autre ne part : " + job[0].doneOps());
            helper.assertTrue(furnaceInput(helper) == 1, "toujours un seul minerai : " + furnaceInput(helper));
        }).thenSucceed();
    }

    /** Le processeur n'a pas de coprocesseur : une operation par passage, meme devant un four qui a de la place. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void processorStaysAtOneOperationPerPass(GameTestHelper helper) {
        furnaceUnderOneProvider(helper);
        StorageGameTests.processor(helper);
        CraftingJob[] job = new CraftingJob[1];
        long[] first = new long[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.RAW_IRON, 64);
            job[0] = launchOn(helper, Items.IRON_INGOT, 64, new BlockPos(1, 1, 2)); // la place du processeur de StorageGameTests.processor
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) > 0, "le premier passage n'a rien lance")).thenExecute(() -> {
            first[0] = helper.getTick();
            helper.assertTrue(job[0].doneOps() == 1, "une operation au premier passage : " + job[0].doneOps());
            helper.assertTrue(furnaceInput(helper) == 1, "un minerai dans le four : " + furnaceInput(helper));
        }).thenWaitUntil(() -> {
            helper.assertTrue(job[0].doneOps() == 2, "la seconde au passage suivant : " + job[0].doneOps());
            helper.assertTrue(helper.getTick() - first[0] <= 6, "au plus tard 6 ticks apres la premiere : " + (helper.getTick() - first[0]));
        }).thenExecute(() -> helper.assertTrue(furnaceInput(helper) == 2, "deux minerais dans le four : " + furnaceInput(helper))).thenSucceed();
    }

    /** Deux grappes, deux coeurs, deux taches a la fois : chacune garde la sienne, et toutes deux vont au bout. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void twoJobsOnTwoClusters(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        CraftingCoreBlockEntity coreA = clusterA(helper);
        CraftingCoreBlockEntity coreB = core(helper, CORE_B);
        part(helper, MEM_B, PikoBlocks.CRAFTING_STORAGE_1K.get());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.OAK_PLANKS, 4);
            // sans unite designee, le processeur prendrait la premiere
            launchOn(helper, Items.STICK, 4, CORE_A);
            launchOn(helper, Items.STICK, 4, CORE_B);
            helper.assertTrue(coreA.job() != null && coreB.job() != null, "les deux coeurs portent une tache en meme temps");
            helper.assertTrue(AutocraftGameTests.live(helper).cpus().stream().filter(cpu -> !cpu.isIdle()).count() == 2, "et rien d'autre ne travaille");
        }).thenWaitUntil(() -> {
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.STICK) == 8, "8 batons en stock");
            helper.assertTrue(coreA.isIdle() && coreB.isIdle(), "les deux coeurs sont libres");
        }).thenSucceed();
    }

    /** Deux coeurs dans la meme grappe : aucun n'a de memoire, aucun ne prend la tache, et le lancement le dit. */
    @GameTest(template = "empty5")
    public static void twoCoreClusterIsInert(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity coreA = clusterA(helper);
        CraftingCoreBlockEntity second = core(helper, SECOND_CORE);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            helper.assertTrue(coreA.memoryCapacity() == 0 && second.memoryCapacity() == 0, "une grappe a deux coeurs n'a pas de memoire");
            Launch launch = CraftingService.launch(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(Items.STONE), 1, null, null);
            helper.assertTrue(launch.status() == Status.NO_CPU, "aucune unite : " + launch.status());
            helper.assertTrue(coreA.job() == null && second.job() == null, "aucun des deux n'a de tache");
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.COBBLESTONE) == 4, "rien n'a ete retire du stock");
        }).thenSucceed();
    }

    /**
     * Un second coeur pose contre la grappe en pleine tache : elle se met en pause, dit pourquoi, et ne prend plus d'energie (la pause vient
     * de la grappe, D4). La tache ne bouge plus, et reprend quand le second coeur part.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void secondCorePausesThenResumes(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        CraftingJob[] job = new CraftingJob[1];
        long[] done = new long[1];
        int[] energy = new int[1];
        AtomicReference<Map<CraftKey, Long>> memory = new AtomicReference<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            job[0] = launchOn(helper, Items.STONE, 4, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) >= 1, "une premiere operation est partie")).thenExecute(() -> {
            core(helper, SECOND_CORE);
        }).thenWaitUntil(() -> helper.assertTrue(reasonKey(job[0]).equals("gui.piko.craft.reason.multiple_cores"), "la raison : " + reasonKey(job[0])))
                .thenExecute(() -> {
                    done[0] = job[0].doneOps();
                    energy[0] = core.getEnergy().getEnergyStored();
                    memory.set(new LinkedHashMap<>(job[0].memory().view()));
                }).thenIdle(10).thenExecute(() -> {
                    helper.assertTrue(reasonKey(job[0]).equals("gui.piko.craft.reason.multiple_cores"), "toujours en pause : " + reasonKey(job[0]));
                    helper.assertTrue(job[0].doneOps() == done[0], "aucune operation ne part : " + job[0].doneOps() + " au lieu de " + done[0]);
                    helper.assertTrue(job[0].memory().view().equals(memory.get()), "la memoire est intacte : " + job[0].memory().view());
                    helper.assertTrue(core.getEnergy().getEnergyStored() == energy[0],
                            "la pause vient de la grappe : rien n'est pris a la batterie (" + energy[0] + " -> " + core.getEnergy().getEnergyStored() + ")");
                    helper.assertTrue(core.job() == job[0], "la tache n'est pas annulee");
                    helper.setBlock(SECOND_CORE, Blocks.AIR);
                }).thenWaitUntil(() -> helper.assertTrue(job[0].doneOps() > done[0], "la tache reprend quand la grappe est valide")).thenSucceed();
    }

    /**
     * La grappe perd de la memoire en pleine tache (D2) : la tache n'est pas annulee, elle continue, et rien ne se perd ni ne se cree. Chaque
     * operation retire un pave de la memoire et compte une operation : leur somme ne change pas.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void jobContinuesWhenClusterShrinks(GameTestHelper helper) {
        BlockPos big = new BlockPos(3, 1, 2);
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        part(helper, big, PikoBlocks.CRAFTING_STORAGE_4K.get());
        CraftingJob[] job = new CraftingJob[1];
        long[] done = new long[1];
        CraftKey cobble = AutocraftGameTests.key(Items.COBBLESTONE);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(core.memoryCapacity() == 1_024 + 4_096, "la grappe a 1k + 4k : " + core.memoryCapacity());
            stock(helper, Items.COBBLESTONE, 1_100);
            CraftPlan plan = CraftingService.plan(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(Items.STONE), 1_100);
            helper.assertTrue(plan.memory() > 1_024, "la tache ne tient pas dans la memoire qui restera : " + plan.memory());
            job[0] = launchOn(helper, Items.STONE, 1_100, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) >= 1, "une premiere operation est partie")).thenExecute(() -> {
            helper.assertTrue(helper.getLevel().destroyBlock(helper.absolutePos(big), true), "la memoire 4k est cassee");
            helper.assertTrue(core.memoryCapacity() == 1_024, "la grappe n'a plus que 1k : " + core.memoryCapacity());
            helper.assertTrue(core.job() == job[0], "la tache n'est pas annulee");
            done[0] = job[0].doneOps();
        }).thenWaitUntil(() -> {
            helper.assertTrue(core.job() == job[0], "toujours la meme tache");
            helper.assertTrue(job[0].doneOps() > done[0], "elle continue : " + job[0].doneOps());
            helper.assertTrue(job[0].memory().get(cobble) + job[0].doneOps() == 1_100,
                    "pave en memoire + operations lancees = 1 100 : " + job[0].memory().get(cobble) + " + " + job[0].doneOps());
        }).thenSucceed();
    }

    /** Casser une memoire en pleine tache ne fait tomber que le bloc, et la tache garde sa memoire. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void breakingStorageMidJobDropsOnlyTheBlock(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        CraftingJob[] job = new CraftingJob[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            job[0] = launchOn(helper, Items.STONE, 4, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) >= 1, "la tache est en cours")).thenExecute(() -> {
            Map<CraftKey, Long> memory = new LinkedHashMap<>(job[0].memory().view());
            long done = job[0].doneOps();
            helper.assertTrue(helper.getLevel().destroyBlock(helper.absolutePos(MEM_A), true), "la memoire est cassee");
            List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds());
            helper.assertTrue(dropped.size() == 1 && dropped.getFirst().getItem().is(PikoItems.CRAFTING_STORAGE_1K.get())
                    && dropped.getFirst().getItem().getCount() == 1, "seul le bloc tombe : " + dropped);
            helper.assertTrue(core.job() == job[0] && job[0].memory().view().equals(memory) && job[0].doneOps() == done,
                    "la tache garde sa memoire : " + job[0].memory().view());
        }).thenSucceed();
    }

    /**
     * Le coeur n'a plus d'energie en pleine tache : la tache se met en pause et le dit, aucune operation ne part a credit, la batterie ne
     * descend jamais sous 0, et la tache reprend quand l'energie revient. 30 FE paient encore une operation (10 FE d'un tick, 20 FE d'une
     * operation) : l'attente est la raison, pas un delai.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void coreWithoutEnergyPausesAndResumes(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.withoutNetworkEnergy(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        CraftingJob[] job = new CraftingJob[1];
        long[] done = new long[1];
        AtomicReference<Map<CraftKey, Long>> memory = new AtomicReference<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            job[0] = launchOn(helper, Items.STONE, 4, CORE_A);
            core.getEnergy().setStored(30);
        }).thenWaitUntil(() -> helper.assertTrue(reasonKey(job[0]).equals("gui.piko.craft.reason.core_no_energy"), "la raison : " + reasonKey(job[0])))
                .thenExecute(() -> {
                    done[0] = job[0].doneOps();
                    memory.set(new LinkedHashMap<>(job[0].memory().view()));
                }).thenIdle(10).thenExecute(() -> {
                    helper.assertTrue(job[0].doneOps() == done[0], "aucune operation a credit : " + job[0].doneOps() + " au lieu de " + done[0]);
                    helper.assertTrue(core.getEnergy().getEnergyStored() < CoreRules.ENERGY_PER_OPERATION,
                            "la batterie est sous le prix d'une operation : la pause est bien celle de l'energie (" + core.getEnergy().getEnergyStored() + " FE)");
                    helper.assertTrue(job[0].memory().view().equals(memory.get()), "la memoire est intacte : " + job[0].memory().view());
                    helper.assertTrue(reasonKey(job[0]).equals("gui.piko.craft.reason.core_no_energy"), "toujours sans energie : " + reasonKey(job[0]));
                    core.getEnergy().setStored(CoreRules.ENERGY_CAPACITY);
                }).thenWaitUntil(() -> helper.assertTrue(job[0].doneOps() > done[0], "la tache reprend quand l'energie revient")).thenSucceed();
    }

    /**
     * Un joueur en survie casse le coeur a la pioche, disques absents : la memoire ne peut pas etre versee, elle part dans l'objet du butin.
     * Repose avec une batterie vide, le bloc la rend dans son reseau : la restitution ne demande pas d'energie.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void brokenCoreKeepsMemoryInItem(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        clusterA(helper);
        ServerPlayer player = AutocraftGameTests.survivalWithPickaxe(helper, "piko_casse_coeur");
        List<ItemStack> disks = new ArrayList<>();
        CraftingCoreBlockEntity[] placed = new CraftingCoreBlockEntity[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            CraftingJob job = launchOn(helper, Items.STONE, 4, CORE_A);
            CraftingMemory.Contents memory = job.memory().contents();
            helper.assertTrue(!memory.entries().isEmpty(), "la tache garde ses paves");
            disks.addAll(AutocraftGameTests.removeDisks(helper));
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(CORE_A)), "le bloc est casse");
            helper.assertTrue(helper.getBlockState(CORE_A).isAir(), "le bloc a disparu");
            List<ItemEntity> items = AutocraftGameTests.itemsOf(helper, PikoItems.CRAFTING_CORE.get());
            helper.assertTrue(items.size() == 1, "un seul objet coeur tombe : " + items.size());
            ItemStack stack = items.getFirst().getItem().copy();
            items.getFirst().discard();
            helper.assertTrue(memory.equals(stack.get(PikoDataComponents.CRAFTING_MEMORY.get())), "l'objet porte la memoire de la tache : "
                    + stack.get(PikoDataComponents.CRAFTING_MEMORY.get()));
            helper.assertTrue(AutocraftGameTests.itemsOf(helper, Items.COBBLESTONE).isEmpty(), "aucun pave en vrac : la memoire n'est que dans l'objet");
            AutocraftGameTests.putDisksBack(helper, disks);
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.COBBLESTONE) == 0, "rien n'a ete verse");
            placed[0] = core(helper, CORE_A);
            placed[0].applyComponentsFromItemStack(stack);
            placed[0].getEnergy().setStored(0);
            helper.assertTrue(placed[0].job() != null && placed[0].job().state() == CraftingJob.State.RESTITUTION, "le bloc repose demarre en restitution");
        }).thenWaitUntil(() -> helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.COBBLESTONE) == 4 && placed[0] != null && placed[0].isIdle(),
                "la memoire doit se vider dans le reseau, sans energie")).thenSucceed();
    }

    /**
     * Une tache en cours se sauvegarde et se relit a l'identique (memoire, etapes, attendus, nom, energie), et le coeur est bien une unite
     * du reseau : le terminal l'annule par sa position, et sa memoire revient au stockage.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void coreJobSurvivesSaveAndLoad(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_coeur_sauve", GameType.SURVIVAL);
        CraftingJob[] job = new CraftingJob[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            ItemStack named = new ItemStack(PikoItems.CRAFTING_CORE.get());
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Fonderie"));
            core.applyComponentsFromItemStack(named);
            stock(helper, Items.COBBLESTONE, 4);
            job[0] = launchOn(helper, Items.STONE, 4, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) >= 1, "la tache est en cours")).thenExecute(() -> {
            Map<CraftKey, Long> memory = new LinkedHashMap<>(job[0].memory().view());
            Map<Pattern, Long> steps = new LinkedHashMap<>(job[0].steps());
            Map<CraftKey, Long> awaited = new LinkedHashMap<>(job[0].awaited());
            int energy = core.getEnergy().getEnergyStored();
            var registries = helper.getLevel().registryAccess();
            CompoundTag tag = core.saveWithoutMetadata(registries);
            CraftingCoreBlockEntity fresh = new CraftingCoreBlockEntity(core.getBlockPos(), core.getBlockState());
            fresh.setLevel(helper.getLevel());
            fresh.loadWithComponents(tag, registries);
            CraftingJob after = fresh.job();
            helper.assertTrue(after != null && after != job[0], "la tache est relue : " + after);
            helper.assertTrue(after.memory().view().equals(memory) && !memory.isEmpty(), "meme memoire : " + after.memory().view());
            helper.assertTrue(after.steps().equals(steps) && List.copyOf(after.steps().keySet()).equals(List.copyOf(steps.keySet())), "memes etapes, dans l'ordre");
            helper.assertTrue(after.awaited().equals(awaited) && after.amount() == 4 && AutocraftGameTests.key(Items.STONE).equals(after.target()),
                    "memes attendus, meme cible");
            helper.assertTrue(fresh.cpuName().getString().equals("Fonderie"), "meme nom : " + fresh.cpuName().getString());
            helper.assertTrue(fresh.getEnergy().getEnergyStored() == energy, "meme energie : " + fresh.getEnergy().getEnergyStored() + " au lieu de " + energy);

            TerminalMenu menu = new TerminalMenu(1, player.getInventory(), helper.absolutePos(StorageGameTests.CONTROLLER));
            helper.assertTrue(menu.cancelCraft(core.getBlockPos()), "le terminal annule la tache du coeur : le coeur est dans les unites du reseau");
            helper.assertTrue(core.job() == null, "le coeur est libre");
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.COBBLESTONE) == memory.get(AutocraftGameTests.key(Items.COBBLESTONE)),
                    "sa memoire est revenue au stockage");
        }).thenSucceed();
    }

    // --- Choix de l'unite, mode et noms ---

    /** Le motif des GameTests de refus : aucun processeur, un coeur A (1k) a deux coprocesseurs, un coeur B (64k) sans. */
    static CraftingCoreBlockEntity[] fastAndSlowCores(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity fast = clusterA(helper);
        part(helper, new BlockPos(3, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        part(helper, new BlockPos(4, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        CraftingCoreBlockEntity slow = core(helper, CORE_B);
        part(helper, MEM_B, PikoBlocks.CRAFTING_STORAGE_64K.get());
        return new CraftingCoreBlockEntity[] {fast, slow};
    }

    /** Un joueur veut la tache la plus rapide : le coeur qui a le plus de coprocesseurs, meme s'il a moins de memoire. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void playerLaunchPicksTheFastestCore(GameTestHelper helper) {
        CraftingCoreBlockEntity[] cores = fastAndSlowCores(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            helper.assertTrue(cores[0].coprocessors() == 2 && cores[1].coprocessors() == 0, "A a deux coprocesseurs, B aucun");
            CraftingJob job = launchOn(helper, Items.STONE, 4, null);
            helper.assertTrue(cores[0].job() == job && cores[1].job() == null, "la tache est sur le coeur de A, le plus rapide");
        }).thenSucceed();
    }

    /** Un automatisme laisse les coeurs rapides aux joueurs : il prend celui qui a le moins de coprocesseurs. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void automationRequestPrefersTheSlowestCore(GameTestHelper helper) {
        CraftingCoreBlockEntity[] cores = fastAndSlowCores(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            CraftingJob job = launchOn(helper, Items.STONE, 4, null, Requester.AUTOMATION);
            helper.assertTrue(cores[1].job() == job && cores[0].job() == null, "la tache est sur le coeur de B, le plus lent");
        }).thenSucceed();
    }

    /** Un refus NO_CPU : la cle du message, puis la cle et le compte de la categorie qui l'explique (jamais un texte : le serveur de test est en en_us). */
    private static void assertRefusal(GameTestHelper helper, Launch launch, String reasonKey, @Nullable String count) {
        helper.assertTrue(launch.status() == Status.NO_CPU, "aucune unite : " + launch.status() + " " + launch.message().getString());
        helper.assertTrue(AutocraftGameTests.messageKey(launch.message()).equals("gui.piko.craft.no_cpu"), "le message : " + launch.message());
        Object[] args = ((TranslatableContents) launch.message().getContents()).getArgs();
        helper.assertTrue(args.length == 2 && args[1] instanceof Component, "la memoire, puis le pourquoi : " + List.of(args));
        Component why = (Component) args[1];
        helper.assertTrue(AutocraftGameTests.messageKey(why).equals(reasonKey), "le pourquoi est " + reasonKey + " : " + why);
        if (count != null) {
            Object[] reasonArgs = ((TranslatableContents) why.getContents()).getArgs();
            helper.assertTrue(reasonArgs.length == 1 && String.valueOf(reasonArgs[0]).equals(count), "pour " + count + " unite(s) : " + List.of(reasonArgs));
        }
    }

    /**
     * Un coeur reserve aux automatismes n'est pas choisi pour un joueur (par le terminal comme par le service), et le refus dit pourquoi ;
     * choisi a la main, il passe outre.
     */
    @GameTest(template = "empty5")
    public static void automationOnlyCoreIsSkippedForPlayers(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_coeur_reserve", GameType.SURVIVAL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            core.menuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE);
            core.menuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE);
            helper.assertTrue(core.selectionMode() == Mode.AUTOMATION_ONLY, "le coeur est reserve aux automatismes : " + core.selectionMode());

            TerminalMenu menu = new TerminalMenu(1, player.getInventory(), helper.absolutePos(StorageGameTests.CONTROLLER));
            assertRefusal(helper, menu.launchCraft(new ItemStack(Items.STONE), 4, null), "gui.piko.craft.cpu.refusal.reserved_automation.one", "1");
            assertRefusal(helper, CraftingService.launch(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(Items.STONE), 4, null, null),
                    "gui.piko.craft.cpu.refusal.reserved_automation.one", "1");
            helper.assertTrue(core.job() == null && StorageGameTests.stock(AutocraftGameTests.live(helper), Items.COBBLESTONE) == 4, "un refus ne retire rien");

            helper.assertTrue(launchOn(helper, Items.STONE, 4, null, Requester.AUTOMATION) == core.job(), "un automatisme la prend");
        }).thenSucceed();
    }

    /** Le meme coeur reserve, choisi a la main par sa position : le choix a la main ignore le mode. */
    @GameTest(template = "empty5")
    public static void manualPickIgnoresTheSelectionMode(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_choix_main", GameType.SURVIVAL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            core.menuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE);
            core.menuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE);
            helper.assertTrue(launchOn(helper, Items.STONE, 4, CORE_A) == core.job(), "le coeur reserve prend la tache d'un joueur qui l'a designe");
        }).thenSucceed();
    }

    /**
     * Un lancement force sur une unite qui ne convient pas est refuse, sans rien retirer du stock ni creer de tache : un coeur occupe, un
     * coeur d'une grappe a deux coeurs (hors service), une position qui n'est pas une unite du reseau.
     */
    @GameTest(template = "empty5")
    public static void forgedLaunchOnBadUnitIsRefused(GameTestHelper helper) {
        BlockPos outside = new BlockPos(4, 4, 4);
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        clusterA(helper);
        core(helper, CORE_B);
        core(helper, MEM_B); // une grappe a deux coeurs : aucun des deux ne travaille
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            CraftingJob busy = launchOn(helper, Items.STONE, 2, CORE_A);
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.COBBLESTONE) == 2, "la premiere tache a pris ses 2 paves");
            Map<BlockPos, String> expected = new LinkedHashMap<>();
            expected.put(CORE_A, "gui.piko.craft.cpu.refusal.busy.one");
            expected.put(CORE_B, "gui.piko.craft.cpu.refusal.out_of_service");
            expected.put(outside, "gui.piko.craft.cpu.refusal.none");
            expected.forEach((pos, reason) -> {
                Launch launch = CraftingService.launch(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(Items.STONE), 2,
                        helper.absolutePos(pos), null);
                assertRefusal(helper, launch, reason, reason.endsWith("none") ? null : "1");
            });
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.COBBLESTONE) == 2, "aucun refus n'a rien retire du stock");
            helper.assertTrue(AutocraftGameTests.live(helper).cpus().stream().filter(cpu -> cpu.job() != null).toList().equals(
                    List.of(helper.getBlockEntity(CORE_A))), "aucune tache de plus : " + AutocraftGameTests.live(helper).cpus());
            helper.assertTrue(((CraftingCoreBlockEntity) helper.getBlockEntity(CORE_A)).job() == busy, "la tache occupee n'a pas bouge");
        }).thenSucceed();
    }

    /**
     * Un coeur dont la batterie est sous le minimum (un passage de 5 ticks et une operation) n'est pas choisi, ni a la main : sa tache
     * serait en pause des le lancement. Au minimum exact, il l'est.
     */
    @GameTest(template = "empty5")
    public static void lowBatteryCoreIsNotChosen(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 2);
            int minimum = (int) CoreRules.minimumEnergy(0);
            core.getEnergy().setStored(minimum - 1);
            helper.assertTrue(core.health() == Health.NO_ENERGY, "sous le minimum : " + core.health());
            assertRefusal(helper, CraftingService.launch(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(Items.STONE), 2, null, null),
                    "gui.piko.craft.cpu.refusal.no_energy", "1");
            assertRefusal(helper, CraftingService.launch(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(Items.STONE), 2,
                    helper.absolutePos(CORE_A), null), "gui.piko.craft.cpu.refusal.no_energy", "1");
            helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.COBBLESTONE) == 2, "un refus ne retire rien");
            core.getEnergy().setStored(minimum);
            helper.assertTrue(core.health() == Health.OK, "au minimum : " + core.health());
            helper.assertTrue(launchOn(helper, Items.STONE, 2, null) == core.job(), "le coeur alimente prend la tache");
        }).thenSucceed();
    }

    /**
     * L'etat du coeur : sa grappe passe avant sa batterie, le minimum d'energie grandit avec les coprocesseurs (10 + 2 FE par tick, cinq
     * ticks, et une operation), et {@code selectionUnit} dit tout cela au choix.
     */
    @GameTest(template = "empty5")
    public static void coreHealthFollowsClusterAndEnergy(GameTestHelper helper) {
        CraftingCoreBlockEntity core = clusterA(helper);
        part(helper, new BlockPos(3, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        int minimum = (int) CoreRules.minimumEnergy(1);
        helper.assertTrue(minimum == 80, "(10 + 2) x 5 + 20 : " + minimum);
        helper.assertTrue(core.health() == Health.OK && core.isCore() && core.selectionMode() == Mode.ANY, "un coeur plein, forme");
        helper.assertTrue(core.selectionUnit().equals(new CpuSelection.Unit(true, Health.OK, 1_024, 1, Mode.ANY)), "ce que le choix en sait : " + core.selectionUnit());
        core.getEnergy().setStored(minimum - 1);
        helper.assertTrue(core.health() == Health.NO_ENERGY && Health.NO_ENERGY.inService(), "79 FE : sans energie, mais en service : " + core.health());
        core.getEnergy().setStored(minimum);
        helper.assertTrue(core.health() == Health.OK, "80 FE : alimente : " + core.health());

        core(helper, SECOND_CORE);
        core.getEnergy().setStored(0);
        helper.assertTrue(core.health() == Health.MULTIPLE_CORES, "deux coeurs : la grappe passe avant la batterie : " + core.health());
        helper.assertTrue(!core.selectionUnit().health().inService(), "hors service");
        helper.setBlock(SECOND_CORE, Blocks.AIR);
        helper.assertTrue(core.health() == Health.NO_ENERGY, "un seul coeur de nouveau, batterie vide : " + core.health());
        core.getEnergy().setStored(CoreRules.ENERGY_CAPACITY);
        helper.assertTrue(core.health() == Health.OK, "rechargee : " + core.health());
        helper.succeed();
    }

    /** Le nom donne a l'enclume est celui du coeur, partout : son nom, la liste des noms, et le butin qui le garde. */
    @GameTest(template = "empty5")
    public static void namedCoreKeepsItsName(GameTestHelper helper) {
        CraftingCoreBlockEntity core = clusterA(helper);
        ItemStack named = new ItemStack(PikoItems.CRAFTING_CORE.get());
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Grand cœur"));
        core.applyComponentsFromItemStack(named);
        helper.assertTrue(core.cpuName().getString().equals("Grand cœur"), "le nom du coeur : " + core.cpuName().getString());
        helper.assertTrue(core.customName() != null && core.customName().getString().equals("Grand cœur"), "le nom donne : " + core.customName());
        helper.assertTrue(CpuNames.names(List.of(core)).getFirst().getString().equals("Grand cœur"), "les ecrans l'affichent : " + CpuNames.names(List.of(core)));
        var drops = Block.getDrops(helper.getBlockState(CORE_A), helper.getLevel(), helper.absolutePos(CORE_A), core);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getHoverName().getString().equals("Grand cœur"), "le butin garde le nom : " + drops);
        helper.succeed();
    }

    /** Un nom (de coeur ou de processeur) attendu : la cle de traduction, et l'argument unique si {@code arg} est donne. */
    private static void assertName(GameTestHelper helper, Component name, String key, @Nullable String arg) {
        helper.assertTrue(AutocraftGameTests.messageKey(name).equals(key), "nom attendu " + key + " : " + name);
        if (arg != null) {
            Object[] args = ((TranslatableContents) name.getContents()).getArgs();
            helper.assertTrue(args.length == 1 && String.valueOf(args[0]).equals(arg), "argument " + arg + " : " + List.of(args));
        }
    }

    /**
     * Les coeurs sans nom sont numerotes dans l'ordre de {@code network.cpus()} (depuis l'ordinateur central : B, au-dessus du lecteur,
     * vient avant A), les deux paquets donnent les memes noms, et nommer un coeur ne change pas le numero des autres.
     */
    @GameTest(template = "empty5")
    public static void unnamedCoresAreNumbered(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        CraftingCoreBlockEntity coreA = clusterA(helper);
        CraftingCoreBlockEntity coreB = core(helper, CORE_B);
        part(helper, MEM_B, PikoBlocks.CRAFTING_STORAGE_1K.get());
        List<CraftingCpu> cpus = AutocraftGameTests.live(helper).cpus();
        helper.assertTrue(cpus.equals(List.of(processor, coreB, coreA)), "le processeur, B puis A : " + cpus);

        List<Component> names = CpuNames.names(cpus);
        assertName(helper, names.get(0), "gui.piko.craft.cpu.processor", null);
        assertName(helper, names.get(1), "gui.piko.craft.cpu.core", "1");
        assertName(helper, names.get(2), "gui.piko.craft.cpu.core", "2");
        helper.assertTrue(AutocraftGameTests.live(helper).cpuNames().stream().map(Component::getString).toList().equals(names.stream().map(Component::getString).toList()),
                "le reseau donne les memes noms : " + AutocraftGameTests.live(helper).cpuNames());
        helper.assertTrue(CraftJobsPayload.of(1, cpus, 0).jobs().stream().map(CraftJobsPayload.Job::name).toList().equals(names), "le paquet des taches");
        CraftPlan plan = CraftingService.plan(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(Items.STONE), 1);
        helper.assertTrue(CraftPlanPayload.of(1, AutocraftGameTests.key(Items.STONE), 1, plan, cpus).cpus().stream().map(CraftPlanPayload.Cpu::name).toList()
                .equals(names), "le paquet du plan");

        ItemStack named = new ItemStack(PikoItems.CRAFTING_CORE.get());
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Fonderie"));
        coreB.applyComponentsFromItemStack(named);
        List<Component> renamed = CpuNames.names(AutocraftGameTests.live(helper).cpus());
        assertName(helper, renamed.get(1), "Fonderie", null);
        assertName(helper, renamed.get(2), "gui.piko.craft.cpu.core", "2");
        helper.succeed();
    }

    /** Le mode tourne par le bouton, ignore un identifiant forge, survit a une sauvegarde, et une valeur inconnue ou absente donne « tout ». */
    @GameTest(template = "empty5")
    public static void selectionModeIsSavedAndButtonCycles(GameTestHelper helper) {
        CraftingCoreBlockEntity core = clusterA(helper);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_mode_coeur", GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(1, player.getInventory(), core);
        helper.assertTrue(core.selectionMode() == Mode.ANY, "tout au depart : " + core.selectionMode());
        for (Mode expected : List.of(Mode.PLAYERS_ONLY, Mode.AUTOMATION_ONLY, Mode.ANY, Mode.PLAYERS_ONLY)) {
            helper.assertTrue(menu.clickMenuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE), "le bouton de mode existe");
            helper.assertTrue(core.selectionMode() == expected, "le mode suivant : " + core.selectionMode() + " au lieu de " + expected);
        }
        for (int forged : new int[] {7, -1, 1, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            helper.assertFalse(menu.clickMenuButton(player, forged), "un identifiant forge est ignore : " + forged);
            helper.assertTrue(core.selectionMode() == Mode.PLAYERS_ONLY, "et ne change rien : " + core.selectionMode());
        }

        menu.clickMenuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE);
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = core.saveWithoutMetadata(registries);
        CraftingCoreBlockEntity fresh = new CraftingCoreBlockEntity(core.getBlockPos(), core.getBlockState());
        fresh.setLevel(helper.getLevel());
        fresh.loadWithComponents(tag, registries);
        helper.assertTrue(fresh.selectionMode() == Mode.AUTOMATION_ONLY, "le mode est sauvegarde : " + fresh.selectionMode());

        tag.putString("mode", "N_IMPORTE");
        fresh.loadWithComponents(tag, registries);
        helper.assertTrue(fresh.selectionMode() == Mode.ANY, "un mode inconnu donne tout : " + fresh.selectionMode());
        tag.remove("mode");
        fresh.loadWithComponents(tag, registries);
        helper.assertTrue(fresh.selectionMode() == Mode.ANY, "un monde d'avant le mode : tout : " + fresh.selectionMode());
        helper.succeed();
    }

    /**
     * Le panneau de chaque hote d'ecran dit s'il a des boutons, et c'est vrai exactement quand l'hote sait les recevoir
     * ({@code MenuButtonHost}) : sans cela, un bouton serait mort. Sa hauteur est celle de l'hote.
     */
    @GameTest(template = "empty5")
    public static void everyButtonPanelHasAButtonHost(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        PatternProviderBlockEntity provider = AutocraftMachineGameTests.provider(helper, STONE_SPOTS.getFirst(), Direction.UP);
        CraftingCoreBlockEntity core = clusterA(helper);
        helper.setBlock(ASSEMBLER, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(ASSEMBLER);
        for (MachineGuiHost host : List.<MachineGuiHost>of(processor, provider, core, assembler)) {
            helper.assertTrue(host.guiPanel().hasButtons() == (host instanceof MenuButtonHost), host.getClass().getSimpleName() + " : boutons "
                    + host.guiPanel().hasButtons() + " mais hote de boutons " + (host instanceof MenuButtonHost));
            helper.assertTrue(host.guiExtraHeight() == host.guiPanel().extraHeight(), host.getClass().getSimpleName() + " : hauteur "
                    + host.guiExtraHeight() + " au lieu de " + host.guiPanel().extraHeight());
        }
        helper.assertTrue(processor.guiPanel() == GuiPanel.HOLDER && provider.guiPanel() == GuiPanel.PROVIDER && core.guiPanel() == GuiPanel.CORE
                && assembler.guiPanel() == GuiPanel.ASSEMBLER, "chaque hote a son panneau : " + processor.guiPanel() + ", " + provider.guiPanel() + ", "
                + core.guiPanel() + ", " + assembler.guiPanel());
        helper.assertTrue(processor.guiExtraHeight() == 32 && provider.guiExtraHeight() == 40 && core.guiExtraHeight() == 0 && assembler.guiExtraHeight() == 0,
                "le processeur a ses 32 px (priorite et terminal d'acces), le fournisseur 40 (et ses pages), le coeur et l'assembleur n'en ajoutent pas");
        helper.assertTrue(GuiPanel.NONE.extraHeight() == 0 && !GuiPanel.NONE.hasButtons() && GuiPanel.ASSEMBLER.extraHeight() == 0
                && !GuiPanel.ASSEMBLER.hasButtons(), "sans panneau et assembleur : ni hauteur ni bouton");
        helper.succeed();
    }

    /** Aucune case de processeur, de fournisseur, de coeur ni d'assembleur ne chevauche une autre, ni la jauge d'energie. */
    @GameTest(template = "empty5")
    public static void slotLayoutsDoNotOverlap(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        PatternProviderBlockEntity provider = AutocraftMachineGameTests.provider(helper, STONE_SPOTS.getFirst(), Direction.UP);
        CraftingCoreBlockEntity core = clusterA(helper);
        helper.setBlock(ASSEMBLER, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(ASSEMBLER);
        for (MachineGuiHost host : List.<MachineGuiHost>of(processor, provider, core, assembler)) {
            helper.assertTrue(host.guiLayout().overlaps().isEmpty(), host.getClass().getSimpleName() + " : " + host.guiLayout().overlaps());
        }
        helper.succeed();
    }

    /** Le plan relit ses unites a l'identique, et un paquet forge est ramene dans ses bornes a la lecture. */
    @GameTest(template = "empty5")
    public static void planPayloadCarriesUnitsAndClamps(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(CORE_A);
        Component name = Component.literal("Grand cœur");
        CraftPlanPayload.Cpu unit = new CraftPlanPayload.Cpu(pos, name, 65_536, 2, true, Health.OK.ordinal(), Mode.PLAYERS_ONLY.ordinal());
        CraftPlanPayload plan = new CraftPlanPayload(1, AutocraftGameTests.key(Items.STONE), 1, List.of(), 0, 0, 0, false, List.of(unit));
        CraftPlanPayload.Cpu back = AutocraftGameTests.wire(helper, CraftPlanPayload.STREAM_CODEC, plan).cpus().getFirst();
        helper.assertTrue(back.pos().equals(pos) && back.name().getString().equals("Grand cœur") && back.capacity() == 65_536 && back.coprocessors() == 2
                && back.idle() && back.health() == Health.OK.ordinal() && back.mode() == Mode.PLAYERS_ONLY.ordinal(), "l'unite revient a l'identique : " + back);

        // un tampon ecrit a la main, comme le ferait un client ou un serveur qui ment : les champs de l'unite hors bornes
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            BlockPos.STREAM_CODEC.encode(buf, pos);
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, name);
            buf.writeVarLong(-5);
            buf.writeVarInt(9_999);
            buf.writeBoolean(false);
            buf.writeVarInt(42);
            buf.writeVarInt(-3);
            CraftPlanPayload.Cpu forged = CraftPlanPayload.Cpu.STREAM_CODEC.decode(buf);
            helper.assertTrue(buf.readableBytes() == 0, "l'unite est lue en entier");
            helper.assertTrue(forged.coprocessors() == 512, "coprocesseurs ramenes a 512 : " + forged.coprocessors());
            helper.assertTrue(forged.health() == Health.OK.ordinal(), "etat inconnu : en service : " + forged.health());
            helper.assertTrue(forged.mode() == Mode.ANY.ordinal(), "mode inconnu : tout : " + forged.mode());
            helper.assertTrue(forged.capacity() == 0, "capacite negative : 0 : " + forged.capacity());
            helper.assertTrue(!forged.idle(), "le reste est lu tel quel");
        } finally {
            buf.release();
        }
        // et a la construction : un serveur qui se trompe n'envoie pas non plus de valeur hors bornes
        CraftPlanPayload.Cpu low = new CraftPlanPayload.Cpu(pos, name, 0, -9, true, -1, 99);
        helper.assertTrue(low.coprocessors() == 0 && low.health() == Health.OK.ordinal() && low.mode() == Mode.ANY.ordinal(), "bornes basses : " + low);
        helper.succeed();
    }

    /**
     * Le plan decrit chaque unite du reseau : sa memoire, ses coprocesseurs, si elle est libre, son etat et son mode. Le processeur n'a pas de
     * coprocesseur, accepte tout, et compte 4 096.
     */
    @GameTest(template = "empty5")
    public static void planPayloadDescribesTheUnits(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        CraftingCoreBlockEntity core = clusterA(helper);
        part(helper, new BlockPos(3, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_plan_unites", GameType.SURVIVAL);
        core.menuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE); // joueurs seulement
        StorageNetwork network = AutocraftGameTests.live(helper);
        CraftPlan plan = CraftingService.plan(helper.getLevel(), network, AutocraftGameTests.key(Items.STONE), 1);
        List<CraftPlanPayload.Cpu> cpus = AutocraftGameTests.wire(helper, CraftPlanPayload.STREAM_CODEC,
                CraftPlanPayload.of(1, AutocraftGameTests.key(Items.STONE), 1, plan, network.cpus())).cpus();
        helper.assertTrue(cpus.size() == 2, "le processeur et le coeur : " + cpus);
        CraftPlanPayload.Cpu processorRow = cpus.get(0);
        helper.assertTrue(processorRow.pos().equals(processor.cpuPos()) && processorRow.capacity() == CraftingProcessorBlockEntity.MEMORY
                && processorRow.coprocessors() == 0 && processorRow.idle() && processorRow.health() == Health.OK.ordinal()
                && processorRow.mode() == Mode.ANY.ordinal(), "le processeur : " + processorRow);
        CraftPlanPayload.Cpu coreRow = cpus.get(1);
        helper.assertTrue(coreRow.pos().equals(core.cpuPos()) && coreRow.capacity() == 1_024 && coreRow.coprocessors() == 1 && coreRow.idle()
                && coreRow.health() == Health.OK.ordinal() && coreRow.mode() == Mode.PLAYERS_ONLY.ordinal(), "le coeur : " + coreRow);
        helper.succeed();
    }

    /**
     * Une ligne par unite dans le paquet des taches, avec sa capacite, ses coprocesseurs et son etat : un coeur dont la grappe n'est pas formee
     * (deux coeurs) a une capacite de 0 et dit pourquoi.
     */
    @GameTest(template = "empty5")
    public static void jobsPayloadCarriesCapacityAndHealth(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        clusterA(helper);
        BlockPos coreA = helper.absolutePos(CORE_A);
        StorageNetwork network = AutocraftGameTests.live(helper);
        CraftJobsPayload.Job valid = jobAt(helper, network, coreA);
        helper.assertTrue(valid.capacity() == 1_024 && valid.coprocessors() == 0 && valid.health() == Health.OK.ordinal(), "grappe valide : " + valid);

        core(helper, SECOND_CORE);
        CraftJobsPayload.Job two = jobAt(helper, network, coreA);
        helper.assertTrue(two.capacity() == 0 && two.health() == Health.MULTIPLE_CORES.ordinal(), "deux coeurs : " + two);

        CraftJobsPayload.Job honest = AutocraftGameTests.wire(helper, CraftJobsPayload.Job.STREAM_CODEC,
                new CraftJobsPayload.Job(coreA, Component.empty(), 66_560, 4_000, 2, Health.CLUSTER_TOO_BIG.ordinal(), CraftJobsPayload.STATE_IDLE,
                        Component.empty(), Optional.empty(), 0, 0, 0, 0, List.of(), List.of(), List.of()));
        helper.assertTrue(honest.capacity() == 66_560 && honest.used() == 4_000 && honest.coprocessors() == 2
                && honest.health() == Health.CLUSTER_TOO_BIG.ordinal(), "dans les bornes : a l'identique : " + honest);
        helper.succeed();
    }

    /**
     * Un tampon de tache ecrit a la main, comme le ferait un client ou un serveur qui ment : la capacite, la memoire occupee, les coprocesseurs et
     * l'etat de l'unite hors bornes sont ramenes dans leurs bornes a la lecture ; le tampon est lu en entier.
     */
    @GameTest(template = "empty5")
    public static void jobsPayloadClampsForgedBuffer(GameTestHelper helper) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            BlockPos.STREAM_CODEC.encode(buf, helper.absolutePos(CORE_A));
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, Component.literal("Fonderie"));
            buf.writeVarLong(-7);      // capacite
            buf.writeVarLong(-9);      // memoire occupee
            buf.writeVarInt(9_999);    // coprocesseurs
            buf.writeVarInt(42);       // etat de l'unite
            buf.writeVarInt(CraftJobsPayload.STATE_RUNNING);
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, Component.empty());
            buf.writeBoolean(false);   // pas de produit
            buf.writeVarLong(5);       // quantite
            buf.writeVarLong(1);       // operations lancees
            buf.writeVarLong(2);       // operations au depart
            buf.writeVarLong(3);       // ticks
            for (int lists = 0; lists < 3; lists++) {
                buf.writeVarInt(0);    // memoire, attendus, a venir
            }
            CraftJobsPayload.Job forged = CraftJobsPayload.Job.STREAM_CODEC.decode(buf);
            helper.assertTrue(buf.readableBytes() == 0, "la tache est lue en entier");
            helper.assertTrue(forged.capacity() == 0, "capacite negative : 0 : " + forged.capacity());
            helper.assertTrue(forged.used() == 0, "memoire occupee negative : 0 : " + forged.used());
            helper.assertTrue(forged.coprocessors() == 512, "coprocesseurs ramenes a 512 : " + forged.coprocessors());
            helper.assertTrue(forged.health() == Health.OK.ordinal(), "etat inconnu : en service : " + forged.health());
            helper.assertTrue(forged.state() == CraftJobsPayload.STATE_RUNNING && forged.amount() == 5 && forged.done() == 1 && forged.total() == 2
                    && forged.elapsedTicks() == 3, "le reste est lu tel quel : " + forged);
        } finally {
            buf.release();
        }
        helper.succeed();
    }

    /**
     * La memoire occupee est comptee par le serveur sur toute la memoire de la tache : le paquet ne porte que {@code MAX_AMOUNTS} entrees, et un
     * total tire de ces entrees seules serait faux au-dela. 40 ressources differentes (1, 2, 3... objets) et 2 500 mB d'eau (3 unites) : 823.
     */
    @GameTest(template = "empty5")
    public static void jobsPayloadCountsTheWholeMemory(GameTestHelper helper) {
        CraftingMemory memory = new CraftingMemory();
        List<Item> items = BuiltInRegistries.ITEM.stream().filter(item -> item != Items.AIR).limit(40).toList();
        helper.assertTrue(items.size() == 40, "40 objets differents");
        for (int i = 0; i < items.size(); i++) {
            memory.add(AutocraftGameTests.key(items.get(i)), i + 1);
        }
        memory.add(CraftKey.of(new FluidStack(Fluids.WATER, 1)), 2_500);
        AutocraftGameTests.StubCpu unit = AutocraftGameTests.StubCpu.idle(helper.absolutePos(CORE_A));
        unit.start(CraftingJob.restitution(memory, java.util.UUID.randomUUID()));
        CraftJobsPayload.Job job = AutocraftGameTests.wire(helper, CraftJobsPayload.STREAM_CODEC, CraftJobsPayload.of(1, List.of(unit), 0)).jobs().getFirst();
        helper.assertTrue(job.memory().size() == CraftJobsPayload.MAX_AMOUNTS, "le paquet ne porte que " + CraftJobsPayload.MAX_AMOUNTS + " entrees : "
                + job.memory().size());
        helper.assertTrue(job.used() == 823, "mais la memoire occupee les compte toutes (40 x 41 / 2 + 3) : " + job.used());
        helper.succeed();
    }

    /**
     * Ce que l'ecran du coeur lit : son etat (la grappe d'abord, puis la batterie), la taille de sa grappe, sa memoire, ses coprocesseurs et le mode
     * de selection, par {@code guiValue}.
     */
    @GameTest(template = "empty5")
    public static void coreGuiValuesDescribeTheCore(GameTestHelper helper) {
        CraftingCoreBlockEntity core = clusterA(helper);
        part(helper, new BlockPos(3, 1, 2), PikoBlocks.CRAFTING_COPROCESSOR.get());
        helper.assertTrue(core.guiValue(GuiValue.CLUSTER_HEALTH) == Health.OK.ordinal() && core.guiValue(GuiValue.CLUSTER_SIZE) == 3
                && core.guiValue(GuiValue.CAPACITY) == 1_024 && core.guiValue(GuiValue.COPROCESSORS) == 1
                && core.guiValue(GuiValue.SELECTION_MODE) == Mode.ANY.ordinal(), "un coeur plein, forme");
        core.getEnergy().setStored(0);
        helper.assertTrue(core.guiValue(GuiValue.CLUSTER_HEALTH) == Health.NO_ENERGY.ordinal(), "batterie vide : l'ecran le dit aussi : "
                + core.guiValue(GuiValue.CLUSTER_HEALTH));
        core(helper, SECOND_CORE);
        core.getEnergy().setStored(0);
        helper.assertTrue(core.guiValue(GuiValue.CLUSTER_HEALTH) == Health.MULTIPLE_CORES.ordinal() && core.guiValue(GuiValue.CAPACITY) == 0,
                "deux coeurs, batterie vide : la grappe passe avant la batterie, et n'offre aucune memoire");
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_valeurs_coeur", GameType.SURVIVAL);
        core.menuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE);
        helper.assertTrue(core.guiValue(GuiValue.SELECTION_MODE) == Mode.PLAYERS_ONLY.ordinal(), "le mode suit le bouton");
        helper.succeed();
    }

    // --- Ecran de fabrication ---

    /** Un ecran de fabrication de la grappe A, a cote de la memoire. */
    private static CraftingMonitorBlockEntity monitorA(GameTestHelper helper) {
        part(helper, MONITOR_A, PikoBlocks.CRAFTING_MONITOR.get());
        return helper.getBlockEntity(MONITOR_A);
    }

    /**
     * Une tache de 8 batons sur le coeur : l'ecran montre la cible et 8 des que la premiere operation est partie (rien n'est encore
     * revenu), puis 4 quand les 4 premiers batons reviennent (la quantite ne baisse qu'au retour du produit final, pas au lancement),
     * et il se vide quand la tache finit.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void monitorDropsWhenProductReturns(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        CraftingCoreBlockEntity core = clusterA(helper);
        CraftingMonitorBlockEntity monitor = monitorA(helper);
        CraftKey stick = AutocraftGameTests.key(Items.STICK);
        CraftingJob[] job = new CraftingJob[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.OAK_PLANKS, 4);
            helper.assertTrue(monitor.displayKey() == null && monitor.displayAmount() == 0, "l'ecran est vide avant la tache");
            job[0] = launchOn(helper, Items.STICK, 8, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) >= 1, "la premiere operation n'est pas partie")).thenExecute(() -> {
            helper.assertTrue(job[0].memory().get(stick) == 0, "rien n'est encore revenu : " + job[0].memory().view());
            helper.assertTrue(stick.equals(monitor.displayKey()) && monitor.displayAmount() == 8,
                    "l'ecran montre 8 batons : " + monitor.displayKey() + " x " + monitor.displayAmount());
        }).thenWaitUntil(() -> {
            helper.assertTrue(job[0].memory().get(stick) == 4, "les 4 premiers batons sont revenus : " + job[0].memory().get(stick));
            helper.assertTrue(monitor.displayAmount() == 4, "l'ecran baisse a 4 : " + monitor.displayAmount());
            helper.assertTrue(stick.equals(monitor.displayKey()), "toujours des batons");
        }).thenWaitUntil(() -> {
            helper.assertTrue(core.isIdle() && StorageGameTests.stock(AutocraftGameTests.live(helper), Items.STICK) == 8, "la tache est finie, 8 batons en stock");
            helper.assertTrue(monitor.displayKey() == null && monitor.displayAmount() == 0, "l'ecran est vide : " + monitor.displayKey());
        }).thenSucceed();
    }

    /**
     * L'ecran n'envoie une mise a jour au client que quand ce qu'il montre change : une tache de pierre (le coeur ne recoit rien en retour,
     * le coffre garde tout) garde la meme valeur. Pendant plus de deux baux (40 ticks de passages) le coeur la rafraichit sans rien envoyer :
     * l'ecran la montre encore, et il n'est pas parti une mise a jour de plus.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void monitorSendsUpdatesOnlyOnChange(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        clusterA(helper);
        CraftingMonitorBlockEntity monitor = monitorA(helper);
        int[] sent = new int[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            launchOn(helper, Items.STONE, 4, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(monitor.updatesSent() >= 1, "l'ecran n'a rien recu")).thenExecute(() -> {
            sent[0] = monitor.updatesSent();
            helper.assertTrue(sent[0] == 1 && monitor.displayKey().equals(AutocraftGameTests.key(Items.STONE)) && monitor.displayAmount() == 4,
                    "un seul envoi : la pierre x 4 (" + sent[0] + ", " + monitor.displayKey() + " x " + monitor.displayAmount() + ")");
        }).thenIdle(2 * LEASE).thenExecute(() -> {
            helper.assertTrue(monitor.updatesSent() == sent[0], "aucun envoi de plus sans changement : " + monitor.updatesSent() + " au lieu de " + sent[0]);
            helper.assertTrue(monitor.displayKey() != null && monitor.displayAmount() == 4, "toujours 4 pierres, plus longtemps que le bail : "
                    + monitor.displayKey() + " x " + monitor.displayAmount());
        }).thenSucceed();
    }

    /**
     * Un ecran charge avec un affichage d'avant (NBT) dans une grappe dont le coeur est libre : personne ne le rafraichit, il se vide tout seul
     * quand le bail est passe (ni avant, ni bien apres), et le client en est prevenu par un paquet.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void monitorNobodyRefreshesEmptiesWithinTheLease(GameTestHelper helper) {
        clusterA(helper);
        CraftingMonitorBlockEntity monitor = monitorA(helper);
        CraftKey stick = AutocraftGameTests.key(Items.STICK);
        var registries = helper.getLevel().registryAccess();
        CraftingMonitorBlockEntity old = new CraftingMonitorBlockEntity(monitor.getBlockPos(), monitor.getBlockState());
        old.setDisplay(stick, 3);
        CompoundTag saved = old.saveCustomOnly(registries);
        // comme un chunk qui se recharge : l'affichage vient du NBT, et le client le recoit avec le chunk
        monitor.loadWithComponents(saved, registries);
        CraftingMonitorBlockEntity client = new CraftingMonitorBlockEntity(monitor.getBlockPos(), monitor.getBlockState());
        client.handleUpdateTag(saved, registries);
        helper.assertTrue(stick.equals(monitor.displayKey()) && stick.equals(client.displayKey()), "l'affichage d'avant est charge, serveur et client");
        long loaded = helper.getLevel().getGameTime();
        helper.startSequence().thenIdle(LEASE / 2).thenExecute(() -> helper.assertTrue(monitor.displayKey() != null,
                "le bail n'est pas passe : l'ecran montre encore sa valeur")).thenWaitUntil(() -> helper.assertTrue(monitor.displayKey() == null,
                "personne ne le rafraichit : il doit se vider")).thenExecute(() -> {
                    long elapsed = helper.getLevel().getGameTime() - loaded;
                    helper.assertTrue(elapsed >= LEASE && elapsed <= LEASE + 3, "vide quand le bail est passe : " + elapsed + " ticks pour un bail de " + LEASE);
                    helper.assertTrue(monitor.updatesSent() == 1, "un envoi au client : " + monitor.updatesSent());
                    client.onDataPacket(null, updatePacket(helper, monitor), registries);
                    helper.assertTrue(client.displayKey() == null && client.displayAmount() == 0, "le client est prevenu et vide : " + client.displayKey());
                }).thenSucceed();
    }

    /**
     * Un ecran quitte la grappe pendant la tache et y revient apres elle : le passage qui vide les ecrans ne l'a pas atteint, il garde la
     * tache finie. Remis dans la grappe (formee de nouveau) il ne doit pas la garder : personne ne l'a rafraichi, son bail le vide.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void monitorDetachedDuringTheJobStillEmptiesAfterIt(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        CraftingMonitorBlockEntity monitor = monitorA(helper);
        CraftKey stone = AutocraftGameTests.key(Items.STONE);
        long[] detached = new long[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            launchOn(helper, Items.STONE, 4, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(stone.equals(monitor.displayKey()), "l'ecran montre la tache")).thenExecute(() -> {
            // l'ecran ne touche que la memoire : sans elle il est seul, hors de la grappe
            helper.setBlock(MEM_A, Blocks.AIR);
            assertFormed(helper, false, MONITOR_A);
            detached[0] = helper.getLevel().getGameTime();
            core.cancel(null);
            helper.assertTrue(core.job() == null, "la tache est annulee, sa memoire est rendue");
        }).thenIdle(8).thenExecute(() -> {
            helper.assertTrue(stone.equals(monitor.displayKey()), "le passage du coeur n'a pas atteint l'ecran : il garde la tache finie");
            helper.setBlock(MEM_A, PikoBlocks.CRAFTING_STORAGE_1K.get());
            assertFormed(helper, true, MONITOR_A);
        }).thenWaitUntil(() -> helper.assertTrue(monitor.displayKey() == null, "l'ecran revenu dans la grappe se vide par son bail")).thenExecute(() -> {
            long elapsed = helper.getLevel().getGameTime() - detached[0];
            helper.assertTrue(elapsed <= LEASE + 3, "dans le bail : " + elapsed + " ticks depuis la tache annulee");
        }).thenSucceed();
    }

    /**
     * Ce que le client recoit (le tag de mise a jour) porte l'affichage ; un tag sans affichage, ou dont la cle ne se lit pas, se lit
     * comme un ecran vide, sans exception : une valeur restee d'avant ne doit pas survivre a un envoi vide.
     */
    @GameTest(template = "empty5")
    public static void monitorDisplayTravelsAndToleratesBadTags(GameTestHelper helper) {
        CraftingMonitorBlockEntity monitor = monitorA(helper);
        CraftKey stick = AutocraftGameTests.key(Items.STICK);
        monitor.setDisplay(stick, 7);
        var registries = helper.getLevel().registryAccess();
        CraftingMonitorBlockEntity client = new CraftingMonitorBlockEntity(monitor.getBlockPos(), monitor.getBlockState());
        client.handleUpdateTag(monitor.getUpdateTag(registries), registries);
        helper.assertTrue(stick.equals(client.displayKey()) && client.displayAmount() == 7, "le tag de mise a jour porte l'affichage : "
                + client.displayKey() + " x " + client.displayAmount());

        CompoundTag unreadable = new CompoundTag();
        unreadable.putString("display", "pas une cle");
        unreadable.putLong("amount", 5);
        client.handleUpdateTag(unreadable, registries);
        helper.assertTrue(client.displayKey() == null && client.displayAmount() == 0, "une cle illisible : ecran vide : " + client.displayKey());

        client.handleUpdateTag(monitor.getUpdateTag(registries), registries);
        helper.assertTrue(client.displayKey() != null, "l'affichage est revenu");
        client.handleUpdateTag(new CompoundTag(), registries);
        helper.assertTrue(client.displayKey() == null && client.displayAmount() == 0, "un tag vide vide l'ecran");

        CompoundTag withoutAmount = monitor.getUpdateTag(registries);
        withoutAmount.remove("amount");
        client.handleUpdateTag(withoutAmount, registries);
        helper.assertTrue(stick.equals(client.displayKey()) && client.displayAmount() == 0, "sans quantite : 0 : " + client.displayAmount());
        // le NBT n'a que les cles de l'affichage (donc jamais le compteur des tests) ; vide, il garde la quantite : le tag n'est jamais vide
        helper.assertTrue(monitor.saveCustomOnly(registries).getAllKeys().equals(Set.of("display", "amount")),
                "un ecran qui montre quelque chose : display et amount : " + monitor.saveCustomOnly(registries).getAllKeys());
        monitor.setDisplay(null, 0);
        helper.assertTrue(monitor.saveCustomOnly(registries).getAllKeys().equals(Set.of("amount")),
                "un ecran vide : amount seulement : " + monitor.saveCustomOnly(registries).getAllKeys());
        helper.succeed();
    }

    /** Le paquet de mise a jour de cet ecran, relu comme le client le recoit. */
    private static ClientboundBlockEntityDataPacket updatePacket(GameTestHelper helper, CraftingMonitorBlockEntity monitor) {
        return AutocraftGameTests.wire(helper, ClientboundBlockEntityDataPacket.STREAM_CODEC, ClientboundBlockEntityDataPacket.create(monitor));
    }

    /**
     * Le client ne lit que ce qu'il recoit par onDataPacket, qui ignore un tag vide : un ecran qui se vide doit donc envoyer un tag qui ne
     * l'est pas, sinon la tache finie resterait dessinee sur la vitre jusqu'au prochain envoi du chunk.
     */
    @GameTest(template = "empty5")
    public static void monitorEmptyingReachesTheClient(GameTestHelper helper) {
        CraftingMonitorBlockEntity monitor = monitorA(helper);
        CraftKey stick = AutocraftGameTests.key(Items.STICK);
        var registries = helper.getLevel().registryAccess();
        CraftingMonitorBlockEntity client = new CraftingMonitorBlockEntity(monitor.getBlockPos(), monitor.getBlockState());
        monitor.setDisplay(stick, 7);
        client.onDataPacket(null, updatePacket(helper, monitor), registries);
        helper.assertTrue(stick.equals(client.displayKey()) && client.displayAmount() == 7, "le client montre 7 batons : "
                + client.displayKey() + " x " + client.displayAmount());
        monitor.setDisplay(null, 0);
        client.onDataPacket(null, updatePacket(helper, monitor), registries);
        helper.assertTrue(client.displayKey() == null && client.displayAmount() == 0, "le client est vide apres le paquet : "
                + client.displayKey() + " x " + client.displayAmount());
        helper.succeed();
    }

    /**
     * Un coeur libre ne lit jamais sa grappe (une grappe incomplete serait reparcourue a chaque passage, jusqu'a 513 blocs), meme si un
     * ecran garde un affichage : c'est le bail de l'ecran qui le vide. Quand une tache s'y montre le coeur relit, et il se tait de nouveau
     * apres le passage qui suit l'annulation.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void idleCoreNeverReadsItsCluster(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        CraftingMonitorBlockEntity monitor = monitorA(helper);
        monitor.setDisplay(AutocraftGameTests.key(Items.STICK), 3);
        int[] lookups = new int[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            lookups[0] = core.clusterLookups();
        }).thenIdle(40).thenExecute(() -> {
            helper.assertTrue(core.clusterLookups() == lookups[0], "libre : la grappe n'est jamais relue (" + lookups[0] + " -> " + core.clusterLookups() + ")");
            helper.assertTrue(monitor.displayKey() == null, "l'affichage force est parti par le bail de l'ecran");
            stock(helper, Items.COBBLESTONE, 4);
            launchOn(helper, Items.STONE, 4, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(monitor.displayKey() != null && core.clusterLookups() > lookups[0],
                "la tache se montre sur l'ecran, le coeur relit sa grappe")).thenExecute(() -> core.cancel(null))
                .thenWaitUntil(() -> helper.assertTrue(monitor.displayKey() == null, "la tache annulee vide l'ecran")).thenExecute(() -> {
                    lookups[0] = core.clusterLookups();
                }).thenIdle(40).thenExecute(() -> helper.assertTrue(core.clusterLookups() == lookups[0],
                        "de nouveau libre : la grappe n'est plus relue (" + lookups[0] + " -> " + core.clusterLookups() + ")")).thenSucceed();
    }

    /**
     * Le coeur d'une grappe a deux coeurs (non formee : il ne peut pas vider les ecrans) ne garde pas pour autant de quoi relire sa grappe a
     * chaque passage une fois sa tache finie : un seul passage de nettoyage, puis plus rien.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void idleCoreOfATwoCoreClusterStopsReadingItsCluster(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        CraftingMonitorBlockEntity monitor = monitorA(helper);
        int[] lookups = new int[1];
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            launchOn(helper, Items.STONE, 4, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(monitor.displayKey() != null, "la tache se montre")).thenExecute(() -> {
            core(helper, new BlockPos(3, 1, 2));
            helper.assertTrue(core.cluster().cores().size() == 2, "la grappe a deux coeurs");
            core.cancel(null);
        }).thenIdle(LEASE).thenExecute(() -> {
            lookups[0] = core.clusterLookups();
        }).thenIdle(40).thenExecute(() -> helper.assertTrue(core.clusterLookups() == lookups[0],
                "libre, grappe invalide : la grappe n'est plus relue (" + lookups[0] + " -> " + core.clusterLookups() + ")")).thenSucceed();
    }

    // --- Casse du coeur sans joueur, regle doTileDrops, reseau hors ligne ---

    /** Un coeur libre de lancer : la grappe A en marche, une tache de 4 pierres lancee. Rend la tache, sa memoire est celle du lancement. */
    private static CraftingJob busyCoreA(GameTestHelper helper) {
        stock(helper, Items.COBBLESTONE, 4);
        CraftingJob job = launchOn(helper, Items.STONE, 4, CORE_A);
        helper.assertTrue(!job.memory().contents().entries().isEmpty(), "la tache garde ses paves");
        return job;
    }

    /**
     * Ce que la casse d'un coeur laisse apres une tache : un seul objet coeur, qui porte exactement la memoire de la tache, aucun pave en vrac,
     * et rien de verse dans le stockage (le stock etait vide apres le lancement : les paves ne sont que dans l'objet).
     */
    private static void assertMemoryDroppedOnce(GameTestHelper helper, CraftingMemory.Contents memory) {
        List<ItemEntity> items = AutocraftGameTests.itemsOf(helper, PikoItems.CRAFTING_CORE.get());
        helper.assertTrue(items.size() == 1 && items.getFirst().getItem().getCount() == 1, "un seul objet coeur tombe : " + items.size());
        helper.assertTrue(memory.equals(items.getFirst().getItem().get(PikoDataComponents.CRAFTING_MEMORY.get())), "l'objet porte la memoire de la tache : "
                + items.getFirst().getItem().get(PikoDataComponents.CRAFTING_MEMORY.get()));
        helper.assertTrue(AutocraftGameTests.itemsOf(helper, Items.COBBLESTONE).isEmpty(), "aucun pave en vrac : la memoire n'est que dans l'objet");
        helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.COBBLESTONE) == 0, "rien n'est verse dans le stockage");
        helper.assertTrue(helper.getBlockState(CORE_A).isAir(), "le bloc a disparu");
    }

    /**
     * Le coeur est casse sans joueur (une explosion, la machine d'un autre mod : meme chemin) alors que les disques sont la : rien n'est verse
     * au stockage, le butin est calcule avant le retrait du bloc et garde toute la memoire, une seule fois.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void brokenCoreWithoutPlayerKeepsItsMemoryOnce(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        clusterA(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            CraftingMemory.Contents memory = busyCoreA(helper).memory().contents();
            helper.assertTrue(helper.getLevel().destroyBlock(helper.absolutePos(CORE_A), true), "le bloc est detruit");
            assertMemoryDroppedOnce(helper, memory);
        }).thenSucceed();
    }

    /**
     * Meme casse, regle {@code doTileDrops} coupee : le butin ne tombe pas, mais la memoire non plus n'est pas perdue : c'est le bloc qui fait
     * tomber l'objet, une seule fois, avec la memoire (le comportement voulu, comme pour le processeur).
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void brokenCoreWithBlockDropsOffStillDropsItsMemory(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        clusterA(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            CraftingMemory.Contents memory = busyCoreA(helper).memory().contents();
            AutocraftGameTests.withBlockDrops(helper, false,
                    () -> helper.assertTrue(helper.getLevel().destroyBlock(helper.absolutePos(CORE_A), true), "le bloc est detruit"));
            assertMemoryDroppedOnce(helper, memory);
        }).thenSucceed();
    }

    /**
     * Un joueur en survie casse le coeur a la pioche, regle {@code doTileDrops} coupee, disques absents (la memoire ne peut pas etre versee) :
     * l'objet tombe une seule fois avec la memoire, rien n'est verse ni lache en vrac.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void playerBreakWithBlockDropsOffStillDropsTheMemory(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        stoneProviders(helper, 1);
        clusterA(helper);
        ServerPlayer player = AutocraftGameTests.survivalWithPickaxe(helper, "piko_coeur_sans_butin");
        List<ItemStack> disks = new ArrayList<>();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            CraftingMemory.Contents memory = busyCoreA(helper).memory().contents();
            disks.addAll(AutocraftGameTests.removeDisks(helper));
            AutocraftGameTests.withBlockDrops(helper, false,
                    () -> helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(CORE_A)), "le bloc est casse"));
            AutocraftGameTests.putDisksBack(helper, disks);
            assertMemoryDroppedOnce(helper, memory);
        }).thenSucceed();
    }

    /**
     * Le reseau est hors ligne (l'ordinateur central n'a plus d'energie, puis il est retire) pendant une tache : la tache attend sans rien
     * prendre a la batterie du coeur (la pause ne vient pas de l'energie, D4 et C19), et le prelevement reprend avec le reseau. Le dernier
     * etat en ligne vu par le coeur a au plus un passage de retard : l'attente de {@code DISPATCH_TICKS + 1} ticks le laisse se rafraichir. Le
     * reseau en ligne n'a pas d'energie a donner : la batterie du coeur ne fait que descendre.
     */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void offlineNetworkDoesNotDrainTheCore(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.withoutNetworkEnergy(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        CraftingJob[] job = new CraftingJob[1];
        int[] energy = new int[1];
        String offline = "gui.piko.craft.reason.offline";
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            job[0] = launchOn(helper, Items.STONE, 4, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) >= 1 && core.getEnergy().getEnergyStored() < CoreRules.ENERGY_CAPACITY,
                "la tache tourne et paie")).thenExecute(() -> {
                    // 1) l'ordinateur central n'a plus d'energie
                    controller.getEnergy().setStored(0);
                }).thenWaitUntil(() -> helper.assertTrue(reasonKey(job[0]).equals(offline), "la tache attend le reseau : " + reasonKey(job[0])))
                .thenIdle(CpuLogic.DISPATCH_TICKS + 1).thenExecute(() -> energy[0] = core.getEnergy().getEnergyStored()).thenIdle(20).thenExecute(() -> {
                    helper.assertTrue(core.getEnergy().getEnergyStored() == energy[0],
                            "reseau sans energie : la batterie du coeur ne bouge pas en 20 ticks (" + energy[0] + " -> " + core.getEnergy().getEnergyStored() + ")");
                    helper.assertTrue(core.job() == job[0], "la tache n'est pas annulee");
                    StorageGameTests.withoutNetworkEnergy(helper);
                }).thenWaitUntil(() -> helper.assertTrue(core.getEnergy().getEnergyStored() < energy[0], "le prelevement reprend avec le reseau"))
                .thenExecute(() -> {
                    // 2) l'ordinateur central est retire
                    helper.setBlock(StorageGameTests.CONTROLLER, Blocks.AIR);
                }).thenWaitUntil(() -> helper.assertTrue(reasonKey(job[0]).equals(offline), "sans ordinateur central : " + reasonKey(job[0])))
                .thenIdle(CpuLogic.DISPATCH_TICKS + 1).thenExecute(() -> energy[0] = core.getEnergy().getEnergyStored()).thenIdle(20).thenExecute(() ->
                        helper.assertTrue(core.getEnergy().getEnergyStored() == energy[0],
                                "sans ordinateur central : la batterie ne bouge pas en 20 ticks (" + energy[0] + " -> " + core.getEnergy().getEnergyStored() + ")"))
                .thenSucceed();
    }

    /**
     * Le coeur ne demande pas au reseau s'il est en ligne a chaque tick : un reseau a cheval sur un chunk non charge n'est pas mis en cache, et
     * le reparcourir a chaque tick, pour chaque coeur, serait du lag. Il le lit une fois par passage ({@code DISPATCH_TICKS} ticks), et le
     * prelevement, lui, continue a chaque tick (le reseau n'a pas d'energie a donner : la batterie du coeur le montre).
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void coreAsksTheNetworkOncePerPass(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.withoutNetworkEnergy(helper);
        stoneProviders(helper, 1);
        CraftingCoreBlockEntity core = clusterA(helper);
        CraftingJob[] job = new CraftingJob[1];
        int[] checks = new int[1];
        int[] energy = new int[1];
        int window = 4 * CpuLogic.DISPATCH_TICKS;
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 4);
            job[0] = launchOn(helper, Items.STONE, 4, CORE_A);
        }).thenWaitUntil(() -> helper.assertTrue(doneOps(job[0]) >= 1, "la tache tourne")).thenExecute(() -> {
            checks[0] = core.onlineChecks();
            energy[0] = core.getEnergy().getEnergyStored();
        }).thenIdle(window).thenExecute(() -> {
            int asked = core.onlineChecks() - checks[0];
            helper.assertTrue(asked >= 1 && asked <= window / CpuLogic.DISPATCH_TICKS + 1,
                    "au plus une lecture par passage : " + asked + " en " + window + " ticks");
            int spent = energy[0] - core.getEnergy().getEnergyStored();
            helper.assertTrue(spent >= CoreRules.drainPerTick(0) * (window - 2),
                    "le prelevement continue a chaque tick : " + spent + " FE en " + window + " ticks");
        }).thenSucceed();
    }

    /**
     * Le mode de selection vit dans le bloc, pas dans l'objet : la copie du bloc avec ses donnees (pick-block en creatif) ne le garde pas,
     * comme elle ne garde ni la tache ni le nom (portes par les composants). Le bloc, lui, le sauvegarde.
     */
    @GameTest(template = "empty5")
    public static void selectionModeDoesNotTravelInTheItemTag(GameTestHelper helper) {
        CraftingCoreBlockEntity core = clusterA(helper);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_mode_objet", GameType.SURVIVAL);
        helper.assertTrue(core.menuButton(player, CraftingCoreBlockEntity.BUTTON_CYCLE_MODE), "le mode change");
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = core.saveWithoutMetadata(registries);
        helper.assertTrue(saved.getString("mode").equals(Mode.PLAYERS_ONLY.name()), "le bloc sauvegarde son mode : " + saved);
        CompoundTag forTheItem = saved.copy();
        core.removeComponentsFromTag(forTheItem);
        helper.assertFalse(forTheItem.contains("mode"), "l'objet ne porte pas le mode : " + forTheItem);
        helper.assertFalse(forTheItem.contains("job") || forTheItem.contains("CustomName"), "ni la tache ni le nom (deja dans les composants) : " + forTheItem);
        helper.succeed();
    }

    // --- Plafond du reseau ---

    /** Pose un cube de {@code side} cables de donnees, son coin le plus bas en {@code corner} (relatif au test), sans mise a jour de voisins ; {@code AIR} le retire. */
    private static void cube(GameTestHelper helper, BlockPos corner, int side, BlockState state) {
        for (int x = 0; x < side; x++) {
            for (int y = 0; y < side; y++) {
                for (int z = 0; z < side; z++) {
                    helper.getLevel().setBlock(helper.absolutePos(corner.offset(x, y, z)), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Une colonne de cables de donnees de (1,2,1) a (1,{@code top},1) : elle rattache ce qui est au-dessus du test au cable du reseau. */
    private static void column(GameTestHelper helper, int top, BlockState state) {
        for (int y = 2; y <= top; y++) {
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(1, y, 1)), state, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Un reseau de plus de 2 048 blocs (le plafond d'avant la phase 3, que les grappes rendent facile a depasser) garde son ordinateur central
     * et son coeur, vus depuis un bloc eloigne : un cube de 13 x 13 x 13 cables (2 197) au-dessus du test, relie au reseau par une colonne. Du
     * coin le plus loin, le parcours depasse 2 048 blocs avant d'atteindre l'ordinateur central. Il n'est pas coupe.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void networkAboveTheOldCapKeepsItsCore(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingCoreBlockEntity core = clusterA(helper);
        ((StorageControllerBlockEntity) helper.getBlockEntity(StorageGameTests.CONTROLLER)).getEnergy().setStored(0); // pas de cables allumes un a un
        BlockPos corner = new BlockPos(-5, 12, -5);
        int side = 13;
        BlockState cable = PikoBlocks.DATA_CABLE.get().defaultBlockState();
        try {
            column(helper, 11, cable);
            cube(helper, corner, side, cable);
            BlockPos farthest = helper.absolutePos(corner.offset(side - 1, side - 1, side - 1));
            StorageNetworkManager.Graph graph = StorageNetworkManager.graph(helper.getLevel(), farthest);
            helper.assertTrue(graph.members().size() > 2_048, "le reseau depasse l'ancien plafond : " + graph.members().size() + " blocs");
            helper.assertTrue(!graph.truncated(), "il n'est pas coupe : " + graph.members().size() + " blocs");
            helper.assertTrue(graph.controller() != null && graph.controller().equals(helper.absolutePos(StorageGameTests.CONTROLLER)),
                    "le coin le plus loin trouve l'ordinateur central : " + graph.controller());
            StorageNetwork network = StorageNetworkManager.find(helper.getLevel(), farthest);
            helper.assertTrue(network != null && network.cpus().equals(List.of(core)), "et le coeur est une unite de ce reseau : " + (network == null ? null : network.cpus()));
        } finally {
            cube(helper, corner, side, Blocks.AIR.defaultBlockState());
            column(helper, 11, Blocks.AIR.defaultBlockState());
        }
        helper.succeed();
    }

    /**
     * Un reseau au-dessus du plafond de 8 192 blocs (un cube de 21 x 21 x 21 cables, 9 261) est coupe, et le dit : le graphe a son drapeau
     * {@code truncated}, l'ordinateur central le donne a son ecran ({@code NETWORK_WARNINGS}), et le journal recoit un seul avertissement
     * par reseau coupe, meme quand le graphe est recalcule. Une fois le cube retire, le drapeau revient a 0.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void networkAboveTheCapIsTruncatedAndSaysSo(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        controller.getEnergy().setStored(0);
        BlockPos corner = new BlockPos(-9, 12, -9);
        int side = 21;
        BlockState cable = PikoBlocks.DATA_CABLE.get().defaultBlockState();
        BlockPos controllerPos = helper.absolutePos(StorageGameTests.CONTROLLER);
        int[] warnings = new int[1];
        helper.assertTrue(controller.guiValue(GuiValue.NETWORK_WARNINGS) == 0, "un petit reseau n'est pas coupe");
        helper.assertTrue(!StorageNetworkManager.graph(helper.getLevel(), controllerPos).truncated(), "son graphe non plus");
        helper.startSequence().thenExecute(() -> {
            warnings[0] = StorageNetworkManager.truncationWarnings();
            column(helper, 11, cable);
            cube(helper, corner, side, cable);
            StorageNetworkManager.Graph graph = StorageNetworkManager.graph(helper.getLevel(), controllerPos);
            helper.assertTrue(graph.truncated(), "le graphe est coupe : " + graph.members().size() + " blocs");
            helper.assertTrue(graph.members().size() == StorageNetworkManager.MAX_MEMBERS, "au plafond exactement : " + graph.members().size());
            helper.assertTrue(controllerPos.equals(graph.controller()), "l'ordinateur central est dans la partie gardee");
            helper.assertTrue(StorageNetworkManager.truncationWarnings() == warnings[0] + 1, "un avertissement : " + (StorageNetworkManager.truncationWarnings() - warnings[0]));
            // le graphe recalcule (le cache est vide apres une pose) ne fait pas un second avertissement
            StorageNetworkManager.invalidate(helper.getLevel());
            helper.assertTrue(StorageNetworkManager.graph(helper.getLevel(), controllerPos).truncated(), "recalcule, il est toujours coupe");
            helper.assertTrue(StorageNetworkManager.truncationWarnings() == warnings[0] + 1, "toujours un seul avertissement : " + (StorageNetworkManager.truncationWarnings() - warnings[0]));
        }).thenWaitUntil(() -> helper.assertTrue(controller.guiValue(GuiValue.NETWORK_WARNINGS) == StorageControllerBlockEntity.WARNING_TRUNCATED, "l'ecran de l'ordinateur central le dit"))
                .thenExecute(() -> {
                    cube(helper, corner, side, Blocks.AIR.defaultBlockState());
                    column(helper, 11, Blocks.AIR.defaultBlockState());
                }).thenWaitUntil(() -> helper.assertTrue(controller.guiValue(GuiValue.NETWORK_WARNINGS) == 0, "le cube retire, l'ecran ne le dit plus"))
                .thenExecute(() -> {
                    helper.assertTrue(!StorageNetworkManager.graph(helper.getLevel(), controllerPos).truncated(), "le graphe n'est plus coupe");
                    helper.assertTrue(StorageNetworkManager.truncationWarnings() == warnings[0] + 1, "et rien d'autre n'a ete ecrit au journal");
                }).thenSucceed();
    }

    /** La ligne de cette unite dans le paquet des taches, relu comme le client le lit. */
    private static CraftJobsPayload.Job jobAt(GameTestHelper helper, StorageNetwork network, BlockPos pos) {
        return AutocraftGameTests.wire(helper, CraftJobsPayload.STREAM_CODEC, CraftJobsPayload.of(1, network.cpus(), 0)).jobs().stream()
                .filter(job -> job.pos().equals(pos)).findFirst().orElseThrow();
    }
}

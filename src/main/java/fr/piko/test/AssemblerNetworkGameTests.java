package fr.piko.test;

import fr.piko.Piko;
import fr.piko.cable.CableBlock;
import fr.piko.menu.GuiValue;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingClusters;
import fr.piko.storage.CraftingCoreBlockEntity;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.DataCableBlock;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.ExporterBlockEntity;
import fr.piko.storage.MolecularAssemblerBlockEntity;
import fr.piko.storage.PatternProviderBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StockKeeperBlockEntity;
import fr.piko.storage.StockKeeperBlockEntity.LineState;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.TransferBlock;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.CraftingService.Status;
import fr.piko.storage.craft.PatternHolder.Readiness;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * L'assembleur moleculaire est un bloc du reseau, comme celui d'AE2 : un simple passage, relie sur ses six faces. Le montage d'un joueur sur
 * un serveur (19/11) : ordinateur central et lecteur, cable de donnees, assembleur, fournisseur tourne vers l'assembleur, grappe et mainteneur de
 * l'autre cote du fournisseur. Avant, le reseau s'arretait a l'assembleur : le fournisseur, la grappe et le mainteneur n'avaient pas
 * d'ordinateur central (« Reseau hors ligne »).
 * <ul>
 * <li>ordinateur (0,1,1), cable (1,1,1), lecteur (2,1,1) : le reseau de {@link StorageGameTests} ;</li>
 * <li>terminal {@link #TERMINAL} (1,2,1) sur le cable, processeur {@link #PROCESSOR} (1,1,0) contre lui : le cote de l'ordinateur ;</li>
 * <li>cable {@link #BRIDGE} (3,1,1), assembleur {@link #ASSEMBLER} (4,1,1), fournisseur {@link #PROVIDER} (5,1,1) tourne vers l'ouest (vers
 * l'assembleur), avec le motif des dalles de chene (3 planches, 6 dalles) ;</li>
 * <li>la grappe de l'autre cote du fournisseur : coeur {@link #CORE} (6,1,1), memoire 4k (6,1,2), memoire 16k (6,2,1), coprocesseur
 * (6,1,0), ecran (6,2,2) ; le mainteneur {@link #KEEPER} (6,1,3) touche la memoire 4k.</li>
 * </ul>
 * L'energie y passe aussi, comme dans AE2 : l'assembleur garde sa batterie, que le reseau remplit sans cable ({@code NetworkEnergy}).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AssemblerNetworkGameTests {
    static final BlockPos TERMINAL = new BlockPos(1, 2, 1);
    static final BlockPos PROCESSOR = new BlockPos(1, 1, 0);
    static final BlockPos BRIDGE = new BlockPos(3, 1, 1);
    static final BlockPos ASSEMBLER = new BlockPos(4, 1, 1);
    static final BlockPos PROVIDER = new BlockPos(5, 1, 1);
    static final BlockPos CORE = new BlockPos(6, 1, 1);
    static final BlockPos STORAGE_4K = new BlockPos(6, 1, 2);
    static final BlockPos STORAGE_16K = new BlockPos(6, 2, 1);
    static final BlockPos COPROCESSOR = new BlockPos(6, 1, 0);
    static final BlockPos MONITOR = new BlockPos(6, 2, 2);
    static final BlockPos KEEPER = new BlockPos(6, 1, 3);
    private static final int FULL = 10_000;

    /** Les blocs du montage, poses ; l'assembleur et le coeur ont leur batterie pleine, le processeur aussi. */
    private record Layout(MolecularAssemblerBlockEntity assembler, PatternProviderBlockEntity provider, CraftingCoreBlockEntity core,
                          CraftingProcessorBlockEntity processor, StockKeeperBlockEntity keeper) {}

    /** Le motif d'etabli des dalles de chene : trois planches sur la ligne du haut font 6 dalles. */
    private static ItemStack slabPattern(GameTestHelper helper) {
        return StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 1, Items.OAK_PLANKS, 2, Items.OAK_PLANKS));
    }

    /** Pose le montage d'un joueur (voir la classe). */
    private static Layout playerLayout(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        helper.setBlock(TERMINAL, PikoBlocks.TERMINAL.get());
        helper.setBlock(PROCESSOR, PikoBlocks.CRAFTING_PROCESSOR.get());
        CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
        processor.getEnergy().setStored(processor.getEnergy().getMaxEnergyStored());
        helper.setBlock(BRIDGE, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(ASSEMBLER, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(ASSEMBLER);
        assembler.getEnergy().setStored(FULL);
        PatternProviderBlockEntity provider = AutocraftMachineGameTests.provider(helper, PROVIDER, Direction.WEST, slabPattern(helper));
        CraftingCoreBlockEntity core = AutocraftCoreGameTests.core(helper, CORE);
        helper.setBlock(STORAGE_4K, PikoBlocks.CRAFTING_STORAGE_4K.get());
        helper.setBlock(STORAGE_16K, PikoBlocks.CRAFTING_STORAGE_16K.get());
        helper.setBlock(COPROCESSOR, PikoBlocks.CRAFTING_COPROCESSOR.get());
        helper.setBlock(MONITOR, PikoBlocks.CRAFTING_MONITOR.get());
        helper.setBlock(KEEPER, PikoBlocks.STOCK_KEEPER.get());
        StockKeeperBlockEntity keeper = helper.getBlockEntity(KEEPER);
        return new Layout(assembler, provider, core, processor, keeper);
    }

    /** L'ordinateur central que le graphe de ce bloc trouve, ou {@code null}. */
    private static BlockPos controllerSeenFrom(GameTestHelper helper, BlockPos pos) {
        return StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(pos)).controller();
    }

    private static void assertSeesController(GameTestHelper helper, BlockPos pos, String what) {
        BlockPos seen = controllerSeenFrom(helper, pos);
        helper.assertTrue(helper.absolutePos(StorageGameTests.CONTROLLER).equals(seen), what + " voit l'ordinateur central : " + seen);
    }

    private static boolean connects(BlockState cable, Direction side) {
        return cable.getValue(CableBlock.CONNECTIONS.get(side));
    }

    /**
     * Le montage d'un joueur, de bout en bout : le fournisseur, le coeur et le mainteneur voient l'ordinateur central, au travers de l'assembleur.
     * Une fabrication de 12 dalles lancee depuis le vrai terminal (le menu du bloc, comme un paquet du client) prend le coeur (le joueur
     * prefere l'unite qui a le plus de coprocesseurs), passe par l'assembleur (deux grilles), et les 12 dalles arrivent au reseau ; les 6
     * planches sont consommees, rien ne tombe, rien ne reste. L'assembleur part vide, sans cable d'energie : le reseau le nourrit.
     */
    @GameTest(template = "empty7", timeoutTicks = 300)
    public static void playerLayoutCraftsSlabsThroughTheAssembler(GameTestHelper helper) {
        Layout layout = playerLayout(helper);
        layout.assembler().getEnergy().setStored(0);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_assembleur_reseau", GameType.SURVIVAL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            assertSeesController(helper, PROVIDER, "le fournisseur");
            assertSeesController(helper, CORE, "le coeur");
            assertSeesController(helper, KEEPER, "le mainteneur");
            helper.assertTrue(StorageNetworkManager.isOnline(helper.getLevel(), helper.absolutePos(KEEPER)), "le reseau du mainteneur est en ligne");
            helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(Items.OAK_PLANKS, 6), false).isEmpty(), "6 planches en stock");
            TerminalMenu menu = new TerminalMenu(1, player.getInventory(), helper.absolutePos(TERMINAL));
            Launch launch = menu.launchCraft(new ItemStack(Items.OAK_SLAB), 12, null);
            helper.assertTrue(launch.status() == Status.STARTED, "le terminal lance les 12 dalles : " + launch.status() + " " + launch.message().getString());
            helper.assertTrue(layout.core().job() != null, "la tache est sur le coeur");
            helper.assertTrue(layout.processor().isIdle(), "pas sur le processeur");
        }).thenWaitUntil(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_SLAB) == 12, "les 12 dalles ne sont pas au reseau : " + StorageGameTests.stock(network, Items.OAK_SLAB));
            helper.assertTrue(layout.core().isIdle(), "la tache du coeur n'est pas finie");
        }).thenExecute(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_PLANKS) == 0, "les 6 planches sont consommees : " + StorageGameTests.stock(network, Items.OAK_PLANKS));
            helper.assertTrue(layout.assembler().buffer().isEmpty() && !layout.assembler().isBusy(), "le tampon est vide : " + layout.assembler().buffer());
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Le mainteneur du montage (dalles de chene, 64 visees, lots de 5) est en ligne : son passage lance un lot de 5, que l'assembleur
     * fabrique (une grille : 6 dalles). Avant, il disait « Reseau hors ligne ».
     */
    @GameTest(template = "empty7", timeoutTicks = 300)
    public static void stockKeeperBehindTheAssemblerIsOnline(GameTestHelper helper) {
        Layout layout = playerLayout(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(Items.OAK_PLANKS, 3), false).isEmpty(), "3 planches en stock");
            StockKeeperBlockEntity keeper = layout.keeper();
            helper.assertTrue(keeper.setKey(0, AutocraftGameTests.key(Items.OAK_SLAB)), "la ligne garde les dalles");
            keeper.setAmount(0, false, 64);
            keeper.setAmount(0, true, 5);
            keeper.pass();
            StockKeeperBlockEntity.LineStatus status = keeper.status(0);
            helper.assertTrue(status.state() == LineState.RUNNING && status.count() == 5,
                    "le mainteneur lance un lot de 5 : " + status.state() + " " + status.count() + " " + status.detail().getString());
            // un automatisme prefere l'unite qui a le moins de coprocesseurs : ici le processeur, de l'autre cote de l'assembleur
            helper.assertTrue(layout.processor().job() != null || layout.core().job() != null, "la tache est sur une unite du reseau");
        }).thenWaitUntil(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_SLAB) == 6, "les 6 dalles d'une grille ne sont pas au reseau : " + StorageGameTests.stock(network, Items.OAK_SLAB));
        }).thenExecute(() -> helper.assertTrue(StorageGameTests.stock(AutocraftGameTests.live(helper), Items.OAK_PLANKS) == 0, "les 3 planches sont consommees"))
                .thenSucceed();
    }

    /**
     * Casser l'assembleur coupe de nouveau le reseau en deux : le graphe en cache est oublie (l'assembleur invalide le reseau a sa casse comme
     * a sa pose). Le fournisseur, le coeur et le mainteneur n'ont plus d'ordinateur central, le cable n'a plus de bras vers la case vide. Reposer
     * l'assembleur les relie de nouveau.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void brokenAssemblerSplitsTheNetworkAgain(GameTestHelper helper) {
        playerLayout(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            assertSeesController(helper, PROVIDER, "avec l'assembleur, le fournisseur");
            helper.assertTrue(StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(PROVIDER)).members().contains(helper.absolutePos(ASSEMBLER)),
                    "l'assembleur est un membre du reseau");
            helper.setBlock(ASSEMBLER, Blocks.AIR);
            helper.assertTrue(controllerSeenFrom(helper, PROVIDER) == null, "sans l'assembleur, le fournisseur n'a plus d'ordinateur central");
            helper.assertTrue(controllerSeenFrom(helper, CORE) == null, "le coeur non plus");
            helper.assertFalse(StorageNetworkManager.isOnline(helper.getLevel(), helper.absolutePos(KEEPER)), "le mainteneur est hors ligne");
            helper.assertFalse(connects(helper.getBlockState(BRIDGE), Direction.EAST), "le cable n'a plus de bras vers la case vide");
            helper.setBlock(ASSEMBLER, PikoBlocks.MOLECULAR_ASSEMBLER.get());
            assertSeesController(helper, PROVIDER, "l'assembleur repose, le fournisseur");
            assertSeesController(helper, KEEPER, "et le mainteneur");
        }).thenSucceed();
    }

    /**
     * Un cable de donnees montre son bras vers un assembleur : pose avant lui (le cable se met a jour quand l'assembleur arrive, et perd son
     * bras quand il part) ou apres lui (la pose d'un joueur, par {@code getStateForPlacement}).
     */
    @GameTest(template = "empty5")
    public static void dataCableShowsItsArmTowardsAnAssembler(GameTestHelper helper) {
        BlockPos cable = new BlockPos(1, 1, 1);
        BlockPos assembler = new BlockPos(2, 1, 1);
        helper.setBlock(cable, PikoBlocks.DATA_CABLE.get());
        helper.assertFalse(connects(helper.getBlockState(cable), Direction.EAST), "rien a l'est : pas de bras");
        helper.setBlock(assembler, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        helper.assertTrue(connects(helper.getBlockState(cable), Direction.EAST), "l'assembleur pose a l'est : le cable a son bras");
        helper.setBlock(assembler, Blocks.AIR);
        helper.assertFalse(connects(helper.getBlockState(cable), Direction.EAST), "l'assembleur parti : plus de bras");

        BlockPos placed = new BlockPos(1, 1, 3);
        helper.setBlock(new BlockPos(2, 1, 3), PikoBlocks.MOLECULAR_ASSEMBLER.get());
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_cable_assembleur", GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.DATA_CABLE.get()));
        // la case visee est vide (remplacable) : la pose se fait sur elle, comme le fait AutocraftFinishGameTests.place
        BlockPos absolute = helper.absolutePos(placed);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        InteractionResult result = player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(result.consumesAction(), "le joueur pose le cable : " + result);
        helper.assertBlockPresent(PikoBlocks.DATA_CABLE.get(), placed);
        helper.assertTrue(connects(helper.getBlockState(placed), Direction.EAST), "pose a cote d'un assembleur : le cable a son bras vers lui");
        helper.succeed();
    }

    /**
     * Un monde d'avant : un cable pose contre un assembleur quand celui-ci n'etait pas un bloc du reseau garde son etat sans bras vers lui
     * (rien ne recalcule la forme d'un bloc au chargement). Le cable d'un reseau en ligne se revoit a chaque passage
     * ({@code DataCableBlock.RECHECK_TICKS}) : son bras revient sans qu'on touche a rien.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void staleCableArmComesBackOnline(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        BlockPos cable = new BlockPos(3, 1, 1);
        helper.setBlock(new BlockPos(4, 1, 1), PikoBlocks.MOLECULAR_ASSEMBLER.get());
        helper.setBlock(cable, PikoBlocks.DATA_CABLE.get());
        // l'etat d'un monde d'avant : un bras vers le lecteur, aucun vers l'assembleur ; ecrit sans mise a jour de forme
        BlockState stale = PikoBlocks.DATA_CABLE.get().defaultBlockState().setValue(CableBlock.CONNECTIONS.get(Direction.WEST), true);
        helper.getLevel().setBlock(helper.absolutePos(cable), stale, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        helper.assertFalse(connects(helper.getBlockState(cable), Direction.EAST), "le cable garde l'etat d'avant");
        helper.succeedWhen(() -> {
            BlockState state = helper.getBlockState(cable);
            helper.assertTrue(connects(state, Direction.EAST), "le bras vers l'assembleur n'est pas revenu");
            helper.assertTrue(connects(state, Direction.WEST) && !connects(state, Direction.NORTH), "les autres bras ne bougent pas");
        });
    }

    /**
     * Un simple passage : l'assembleur est un membre du reseau, mais ni ordinateur, ni lecteur, ni unite de calcul, ni porteur de motifs.
     * Colle a une grappe, il n'en fait pas partie : la grappe garde ses deux blocs (coeur et memoire) et reste formee ; le coeur, relie au
     * reseau par l'assembleur, est la seule unite.
     */
    @GameTest(template = "empty5")
    public static void assemblerIsAPureConduit(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        BlockPos assembler = new BlockPos(3, 1, 1);
        BlockPos core = new BlockPos(4, 1, 1);
        BlockPos memory = new BlockPos(4, 1, 2);
        helper.setBlock(assembler, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        AutocraftCoreGameTests.core(helper, core);
        helper.setBlock(memory, PikoBlocks.CRAFTING_STORAGE_1K.get());
        StorageNetworkManager.Graph graph = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CONTROLLER));
        BlockPos absolute = helper.absolutePos(assembler);
        helper.assertTrue(graph.members().contains(absolute), "l'assembleur est un membre du reseau");
        helper.assertTrue(graph.members().contains(helper.absolutePos(core)), "le coeur est relie par lui");
        helper.assertTrue(helper.absolutePos(StorageGameTests.CONTROLLER).equals(graph.controller()), "l'ordinateur central reste l'ordinateur : " + graph.controller());
        helper.assertTrue(graph.drives().equals(List.of(helper.absolutePos(StorageGameTests.DRIVE))), "un seul lecteur : " + graph.drives());
        helper.assertTrue(graph.cpus().equals(List.of(helper.absolutePos(core))), "une seule unite, le coeur : " + graph.cpus());
        helper.assertTrue(graph.holders().isEmpty(), "aucun porteur de motifs : " + graph.holders());
        var cluster = CraftingClusters.cluster(helper.getLevel(), helper.absolutePos(core));
        helper.assertTrue(cluster.members().size() == 2 && !cluster.members().contains(absolute), "la grappe n'a que le coeur et la memoire : " + cluster.members());
        helper.assertTrue(helper.getBlockState(core).getValue(CraftingClusters.FORMED), "et elle reste formee");
        helper.succeed();
    }

    /**
     * L'energie passe par le reseau, comme dans AE2 : un assembleur vide, relie a un reseau en ligne, se remplit sans cable d'energie, et le
     * fournisseur le dit pret. Le fournisseur qui le sert garde ses regles : un motif d'etabli va a l'assembleur, un motif de traitement n'a pas
     * de machine (l'assembleur n'a pas de poignee d'objets), et le terminal d'acces le range sous l'assembleur.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void assemblerOnTheNetworkRunsOnNetworkEnergy(GameTestHelper helper) {
        Layout layout = playerLayout(helper);
        ProcessingPattern ore = new ProcessingPattern(List.of(AutocraftMachineGameTests.entry(Items.IRON_ORE, 1)),
                List.of(AutocraftMachineGameTests.entry(Items.RAW_IRON, 2)));
        layout.provider().guiItems().setStackInSlot(1, AutocraftMachineGameTests.processingStack(ore));
        layout.assembler().getEnergy().setStored(0);
        CraftingPattern slabs = slabPattern(helper).get(PikoDataComponents.CRAFTING_PATTERN.get());
        helper.assertTrue(layout.provider().readiness(slabs) == Readiness.NO_ENERGY, "un assembleur vide : pas d'energie : " + layout.provider().readiness(slabs));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            assertSeesController(helper, PROVIDER, "le fournisseur");
            helper.assertTrue(layout.provider().heldPatterns().equals(List.of(slabs, ore)), "le fournisseur porte ses deux motifs : " + layout.provider().heldPatterns());
            helper.assertTrue(layout.provider().readiness(ore) == Readiness.NO_MACHINE, "un motif de traitement n'a pas de machine : " + layout.provider().readiness(ore));
            helper.assertTrue(layout.provider().accessGroup().name().equals(PikoBlocks.MOLECULAR_ASSEMBLER.get().getName()),
                    "le terminal d'acces le range sous l'assembleur : " + layout.provider().accessGroup().name().getString());
        }).thenWaitUntil(() -> helper.assertTrue(layout.assembler().getEnergy().getEnergyStored() == FULL,
                "le reseau remplit sa batterie : " + layout.assembler().getEnergy().getEnergyStored()))
                .thenExecute(() -> helper.assertTrue(layout.provider().readiness(slabs) == Readiness.READY, "il est pret : " + layout.provider().readiness(slabs)))
                .thenSucceed();
    }

    /**
     * Deux ordinateurs centraux relies par un seul assembleur (un monde d'avant : deux reseaux voisins, qu'un assembleur joint depuis le
     * correctif). L'ordinateur eteint a la plus petite position : c'est le premier du graphe, la pire place. Avant la revue, l'ordinateur garde
     * etait le premier trouve par le parcours, donc celui du bloc qui demandait le graphe : vu du cote eteint, le reseau etait hors ligne, et
     * chaque ordinateur allumait les cables selon son propre etat, a tour de role.
     * <ul>
     * <li>a chaque tick, le reseau est oublie puis demande d'abord par un bloc different : il est en ligne vu de partout, le premier ordinateur
     * ne change pas, et les deux cables restent allumes (rien ne clignote) ;</li>
     * <li>le journal a un seul avertissement pour ce reseau, et l'ecran des deux ordinateurs dit « Plusieurs ordinateurs centraux » ;</li>
     * <li>un objet depose du cote eteint va dans le lecteur de l'autre cote ;</li>
     * <li>l'assembleur casse, les deux reseaux se separent : le cote eteint est hors ligne et son cable s'eteint, l'autre reste en ligne avec
     * son objet, et les ecrans ne disent plus rien.</li>
     * </ul>
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void twoControllersThroughAnAssemblerStayOnline(GameTestHelper helper) {
        int warnings = StorageNetworkManager.controllerWarnings();
        BlockPos unpowered = new BlockPos(0, 1, 1);
        BlockPos cableB = new BlockPos(1, 1, 1);
        BlockPos assembler = new BlockPos(2, 1, 1);
        BlockPos cableA = new BlockPos(3, 1, 1);
        BlockPos powered = new BlockPos(4, 1, 1);
        BlockPos drive = new BlockPos(3, 1, 2);
        helper.setBlock(unpowered, PikoBlocks.STORAGE_CONTROLLER.get());
        helper.setBlock(cableB, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(assembler, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        helper.setBlock(cableA, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(powered, PikoBlocks.STORAGE_CONTROLLER.get());
        helper.setBlock(drive, PikoBlocks.DISK_DRIVE.get());
        StorageControllerBlockEntity off = helper.getBlockEntity(unpowered);
        StorageControllerBlockEntity on = helper.getBlockEntity(powered);
        on.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        DiskDriveBlockEntity disks = helper.getBlockEntity(drive);
        disks.disks().setStackInSlot(0, new ItemStack(PikoItems.DISK_1K.get()));
        List<BlockPos> all = List.of(unpowered, cableB, assembler, cableA, powered, drive);
        BlockPos first = helper.absolutePos(unpowered);
        int[] turn = new int[1];
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(StorageNetworkManager.isOnline(helper.getLevel(), helper.absolutePos(cableA)), "le reseau s'allume");
            helper.assertBlockProperty(cableA, DataCableBlock.POWERED, true);
            helper.assertBlockProperty(cableB, DataCableBlock.POWERED, true);
        }).thenExecute(() -> {
            StorageNetworkManager.Graph graph = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(powered));
            helper.assertTrue(graph.controllers().equals(List.of(first, helper.absolutePos(powered))), "deux ordinateurs, l'eteint en premier : " + graph.controllers());
            helper.assertTrue(graph.severalControllers(), "le graphe le sait");
        }).thenExecuteFor(60, () -> {
            // a chaque tick : le reseau est oublie, puis le premier a le demander change (l'ordinateur eteint, un cable, l'assembleur...)
            StorageNetworkManager.invalidate(helper.getLevel());
            BlockPos asker = all.get(turn[0]++ % all.size());
            StorageNetworkManager.Graph graph = StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(asker));
            helper.assertTrue(first.equals(graph.controller()), "le premier ordinateur ne change pas, demande depuis " + asker + " : " + graph.controller());
            for (BlockPos pos : all) {
                helper.assertTrue(StorageNetworkManager.isOnline(helper.getLevel(), helper.absolutePos(pos)), "en ligne vu de " + pos + ", demande depuis " + asker);
            }
            StorageNetwork network = StorageNetworkManager.find(helper.getLevel(), first);
            helper.assertTrue(network != null && network.isActive(), "le reseau vu de l'ordinateur eteint est actif");
            helper.assertBlockProperty(cableA, DataCableBlock.POWERED, true);
            helper.assertBlockProperty(cableB, DataCableBlock.POWERED, true);
        }).thenExecute(() -> {
            helper.assertTrue(StorageNetworkManager.controllerWarnings() == warnings + 1,
                    "un seul avertissement au journal pour ce reseau : " + (StorageNetworkManager.controllerWarnings() - warnings));
            StorageNetwork network = StorageNetworkManager.find(helper.getLevel(), first);
            helper.assertTrue(network.insert(new ItemStack(Items.DIAMOND, 3), false).isEmpty(), "3 diamants deposes du cote eteint");
            helper.assertTrue(StorageGameTests.stock(StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(powered)), Items.DIAMOND) == 3,
                    "ils sont dans le lecteur de l'autre cote");
        }).thenWaitUntil(() -> {
            helper.assertTrue(on.guiValue(GuiValue.NETWORK_WARNINGS) == StorageControllerBlockEntity.WARNING_CONTROLLERS,
                    "l'ecran de l'ordinateur allume le dit : " + on.guiValue(GuiValue.NETWORK_WARNINGS));
            helper.assertTrue(off.guiValue(GuiValue.NETWORK_WARNINGS) == StorageControllerBlockEntity.WARNING_CONTROLLERS,
                    "celui de l'ordinateur eteint aussi : " + off.guiValue(GuiValue.NETWORK_WARNINGS));
        }).thenExecute(() -> {
            helper.setBlock(assembler, Blocks.AIR);
            helper.assertTrue(StorageNetworkManager.graph(helper.getLevel(), first).controllers().equals(List.of(first)), "le cote eteint n'a plus que son ordinateur");
            helper.assertFalse(StorageNetworkManager.isOnline(helper.getLevel(), helper.absolutePos(cableB)), "le cote eteint est hors ligne");
            helper.assertTrue(StorageNetworkManager.isOnline(helper.getLevel(), helper.absolutePos(cableA)), "l'autre cote reste en ligne");
        }).thenWaitUntil(() -> {
            helper.assertBlockProperty(cableB, DataCableBlock.POWERED, false);
            helper.assertBlockProperty(cableA, DataCableBlock.POWERED, true);
            helper.assertTrue(on.guiValue(GuiValue.NETWORK_WARNINGS) == 0 && off.guiValue(GuiValue.NETWORK_WARNINGS) == 0, "les ecrans ne disent plus rien");
        }).thenExecute(() -> {
            StorageNetwork side = StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(powered));
            helper.assertTrue(StorageGameTests.stock(side, Items.DIAMOND) == 3, "les diamants restent dans le lecteur : " + StorageGameTests.stock(side, Items.DIAMOND));
            helper.assertTrue(StorageNetworkManager.controllerWarnings() == warnings + 1, "et rien d'autre n'a ete ecrit au journal");
        }).thenSucceed();
    }

    /**
     * Un importeur et un exportateur tournes vers un assembleur ne font rien, comme avant : l'assembleur n'offre ni objets ni liquides. Ils
     * sont sur le reseau par le lecteur ; l'importeur ne vide pas le tampon de l'assembleur, l'exportateur ne lui donne aucune planche.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void importerAndExporterFacingAnAssemblerMoveNothing(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        BlockPos assemblerPos = new BlockPos(3, 1, 2);
        helper.setBlock(assemblerPos, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(assemblerPos);
        assembler.getEnergy().setStored(FULL);
        assembler.guiItems().setStackInSlot(MolecularAssemblerBlockEntity.GRID_SLOTS, new ItemStack(Items.STICK, 4));
        // l'importeur touche le lecteur au nord, l'exportateur a l'ouest : les deux sont sur le reseau sans l'assembleur
        helper.setBlock(new BlockPos(2, 1, 2), PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.EAST));
        BlockPos exporterPos = new BlockPos(3, 1, 1);
        helper.setBlock(exporterPos, PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.SOUTH));
        ExporterBlockEntity exporter = helper.getBlockEntity(exporterPos);
        exporter.filter().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(AutocraftGameTests.live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(Items.OAK_PLANKS, 16), false).isEmpty(), "16 planches en stock");
        }).thenIdle(3 * fr.piko.storage.ImporterBlockEntity.INTERVAL + 1).thenExecute(() -> {
            StorageNetwork network = AutocraftGameTests.live(helper);
            List<ItemStack> buffer = assembler.buffer();
            helper.assertTrue(buffer.size() == 1 && buffer.getFirst().is(Items.STICK) && buffer.getFirst().getCount() == 4,
                    "l'importeur ne prend rien au tampon : " + buffer);
            helper.assertTrue(StorageGameTests.stock(network, Items.STICK) == 0, "aucun baton au reseau");
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_PLANKS) == 16, "l'exportateur ne sort aucune planche : " + StorageGameTests.stock(network, Items.OAK_PLANKS));
            helper.assertTrue(assembler.grid().isEmpty(), "l'assembleur n'a recu aucune grille");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }
}

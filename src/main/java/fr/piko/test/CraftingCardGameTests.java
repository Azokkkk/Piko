package fr.piko.test;

import fr.piko.Piko;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineMenu;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.ExporterBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.storage.StockKeeperBlockEntity.LineState;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TransferBlock;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.CraftingJobs;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * La carte de fabrication de l'exportateur. Meme reseau que {@link StorageGameTests} (ordinateur (0,1,1), cable (1,1,1), lecteur (2,1,1)) et
 * processeur en (1,1,2) ; l'exportateur est sur l'ordinateur, tourne vers le haut, sa cible (un coffre ou un reservoir) au-dessus. Les batons
 * se font au processeur (2 planches, 4 batons, 10 ticks) ; la pierre passe par un fournisseur dont la « machine » est un coffre, qui ne rend
 * jamais rien : sa tache reste en cours.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class CraftingCardGameTests {
    static final BlockPos EXPORTER = new BlockPos(0, 2, 1);
    static final BlockPos TARGET = new BlockPos(0, 3, 1);

    /** Pose l'exportateur, tourne vers sa cible (un coffre), avec ce filtre et, si {@code card}, une carte de fabrication. */
    private static ExporterBlockEntity exporter(GameTestHelper helper, ItemStack filter, boolean card) {
        helper.setBlock(EXPORTER, PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        if (helper.getLevel().getBlockState(helper.absolutePos(TARGET)).isAir()) {
            helper.setBlock(TARGET, Blocks.CHEST);
        }
        ExporterBlockEntity exporter = helper.getBlockEntity(EXPORTER);
        exporter.filter().setStackInSlot(ExporterBlockEntity.FILTER_SLOT, filter);
        if (card) {
            exporter.filter().setStackInSlot(ExporterBlockEntity.CARD_SLOT, new ItemStack(PikoItems.CRAFTING_CARD.get()));
        }
        return exporter;
    }

    private static ChestBlockEntity chest(GameTestHelper helper) {
        return helper.getBlockEntity(TARGET);
    }

    private static void stock(GameTestHelper helper, Item item, int count) {
        helper.assertTrue(AutocraftGameTests.live(helper).insert(new ItemStack(item, count), false).isEmpty(), count + " x " + item + " en stock");
    }

    private static long stockOf(GameTestHelper helper, Item item) {
        return StorageGameTests.stock(AutocraftGameTests.live(helper), item);
    }

    /** Les unites du reseau qui portent une tache (une restitution comprise). */
    private static List<CraftingCpu> busy(GameTestHelper helper) {
        return CraftingJobs.in(helper.getLevel(), StorageNetworkManager.graph(helper.getLevel(), helper.absolutePos(StorageGameTests.CABLE)).members());
    }

    private static void online(GameTestHelper helper) {
        helper.assertTrue(AutocraftGameTests.live(helper) != null && AutocraftGameTests.live(helper).isActive(), "reseau en ligne");
    }

    private static void assertCard(GameTestHelper helper, ExporterBlockEntity exporter, LineState state, int amount) {
        helper.assertTrue(exporter.cardState() == state && exporter.guiValue(GuiValue.CRAFT_STATE) == state.ordinal()
                        && exporter.guiValue(GuiValue.CRAFT_AMOUNT) == amount,
                "carte : " + state + " " + amount + " attendu, " + exporter.cardState() + " " + exporter.guiValue(GuiValue.CRAFT_AMOUNT));
    }

    // ------------------------------------------------------------------------------------------ fabriquer ce qui manque

    /**
     * Objet absent, motif present : le reseau n'a aucun baton, le processeur sait les faire et 32 planches en couvrent une pile. La carte lance
     * une tache de 64 batons ; elle arrive dans le reseau, l'exportateur la sort dans le coffre. Les 32 planches sont consommees.
     */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void cardCraftsMissingItem(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        ExporterBlockEntity exporter = exporter(helper, new ItemStack(Items.STICK), true);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> {
            stock(helper, Items.OAK_PLANKS, 32);
            helper.assertTrue(stockOf(helper, Items.STICK) == 0, "aucun baton en stock");
        }).thenWaitUntil(() -> helper.assertTrue(exporter.craftJob() != null, "la carte lance une fabrication")).thenExecute(() -> {
            assertCard(helper, exporter, LineState.RUNNING, 64);
            helper.assertTrue(busy(helper).size() == 1 && busy(helper).get(0).job().id().equals(exporter.craftJob()),
                    "une tache, celle que la carte suit : " + busy(helper).size());
        }).thenWaitUntil(() -> helper.assertTrue(chest(helper).countItem(Items.STICK) == 64, "64 batons dans le coffre : " + chest(helper).countItem(Items.STICK)))
                .thenExecute(() -> helper.assertTrue(stockOf(helper, Items.OAK_PLANKS) == 0, "les 32 planches sont consommees : " + stockOf(helper, Items.OAK_PLANKS)))
                .thenSucceed();
    }

    /**
     * Export continu : 64 planches couvrent deux piles. La premiere sortie, le reseau est de nouveau vide et la carte lance la seconde, une
     * autre tache. Le coffre recoit 128 batons ; ensuite il n'y a plus de planches et la carte dit « ingredients manquants ».
     */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void cardKeepsExporting(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        ExporterBlockEntity exporter = exporter(helper, new ItemStack(Items.STICK), true);
        Set<UUID> jobs = new HashSet<>();
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, Items.OAK_PLANKS, 64)).thenWaitUntil(() -> {
            if (exporter.craftJob() != null) {
                jobs.add(exporter.craftJob());
            }
            helper.assertTrue(chest(helper).countItem(Items.STICK) == 128, "128 batons dans le coffre : " + chest(helper).countItem(Items.STICK));
        }).thenWaitUntil(() -> assertCard(helper, exporter, LineState.MISSING, 0)).thenExecute(() -> {
            helper.assertTrue(jobs.size() == 2, "deux piles, deux taches : " + jobs.size());
            helper.assertTrue(stockOf(helper, Items.OAK_PLANKS) == 0 && busy(helper).isEmpty(), "plus de planches, plus de tache");
        }).thenSucceed();
    }

    /**
     * 10 planches ne couvrent pas une pile (32) : la carte lance une seule fabrication a la fois (4 batons, 2 planches), jusqu'au bout des
     * planches. Le coffre recoit 20 batons.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void cardCraftsOneAtATimeWhenShort(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        ExporterBlockEntity exporter = exporter(helper, new ItemStack(Items.STICK), true);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, Items.OAK_PLANKS, 10))
                .thenWaitUntil(() -> helper.assertTrue(exporter.craftJob() != null, "la carte lance une fabrication"))
                .thenExecute(() -> assertCard(helper, exporter, LineState.RUNNING, 1))
                .thenWaitUntil(() -> helper.assertTrue(chest(helper).countItem(Items.STICK) == 20, "20 batons dans le coffre : " + chest(helper).countItem(Items.STICK)))
                .thenWaitUntil(() -> assertCard(helper, exporter, LineState.MISSING, 0))
                .thenExecute(() -> helper.assertTrue(stockOf(helper, Items.OAK_PLANKS) == 0, "toutes les planches sont utilisees"))
                .thenSucceed();
    }

    // ------------------------------------------------------------------------------------------ ne pas fabriquer

    /**
     * Une seule demande a la fois : la tache de pierre ne finit jamais (sa machine est un coffre). Six passages de l'exportateur plus tard, c'est
     * toujours la meme tache, la seule du reseau, et la carte dit « 64 en cours ».
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void cardDoesNotDuplicateRequest(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        ExporterBlockEntity exporter = exporter(helper, new ItemStack(Items.STONE), true);
        AtomicReference<UUID> first = new AtomicReference<>();
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, Items.COBBLESTONE, 100))
                .thenWaitUntil(() -> helper.assertTrue(exporter.craftJob() != null, "la carte lance une fabrication"))
                .thenExecute(() -> first.set(exporter.craftJob()))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(first.get().equals(exporter.craftJob()), "toujours la meme tache : " + exporter.craftJob());
                    helper.assertTrue(busy(helper).size() == 1, "une seule tache dans le reseau : " + busy(helper).size());
                    assertCard(helper, exporter, LineState.RUNNING, 64);
                    helper.assertTrue(stockOf(helper, Items.COBBLESTONE) == 100 - 64, "une seule pile de paves reservee : " + stockOf(helper, Items.COBBLESTONE));
                }).thenSucceed();
    }

    /**
     * Pas de fabrication tant qu'il y a du stock, ni quand la cible est pleine. D'abord un coffre plein de terre et aucun baton : rien n'est
     * lance, la carte est « prete ». Puis le coffre vide et 400 batons en stock : l'exportateur les sort, toujours sans tache.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void cardIgnoresStockAndFullTarget(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        helper.setBlock(TARGET, Blocks.CHEST);
        for (int slot = 0; slot < chest(helper).getContainerSize(); slot++) {
            chest(helper).setItem(slot, new ItemStack(Items.DIRT, 64));
        }
        ExporterBlockEntity exporter = exporter(helper, new ItemStack(Items.STICK), true);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, Items.OAK_PLANKS, 64)).thenIdle(40).thenExecute(() -> {
            helper.assertTrue(exporter.craftJob() == null && busy(helper).isEmpty(), "coffre plein : aucune fabrication");
            assertCard(helper, exporter, LineState.SATISFIED, 0);
            chest(helper).clearContent();
            stock(helper, Items.STICK, 400);
        }).thenIdle(40).thenExecute(() -> {
            helper.assertTrue(chest(helper).countItem(Items.STICK) > 0, "l'exportateur sort les batons du stock");
            helper.assertTrue(exporter.craftJob() == null && busy(helper).isEmpty(), "du stock : aucune fabrication");
            assertCard(helper, exporter, LineState.SATISFIED, 0);
            helper.assertTrue(stockOf(helper, Items.OAK_PLANKS) == 64, "les planches ne bougent pas");
        }).thenSucceed();
    }

    /**
     * Unite occupee : le processeur, seule unite, porte une tache de pierre qui ne finit pas. La carte dit « aucune unite libre » et ne lance
     * rien. On annule la tache de pierre : au nouvel essai (au plus {@value ExporterBlockEntity#RETRY_TICKS} ticks), la carte lance ses batons
     * et le coffre recoit une pile.
     */
    @GameTest(template = "empty5", timeoutTicks = 700)
    public static void cardWaitsForBusyCpu(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = AutocraftMachineGameTests.processorWithSticks(helper, false);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        AtomicReference<ExporterBlockEntity> exporter = new AtomicReference<>();
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> {
            stock(helper, Items.COBBLESTONE, 20);
            stock(helper, Items.OAK_PLANKS, 32);
            Launch stone = CraftingService.launch(helper.getLevel(), AutocraftGameTests.live(helper), AutocraftGameTests.key(Items.STONE), 8, null, null);
            helper.assertTrue(stone.status() == CraftingService.Status.STARTED && processor.job() != null, "le processeur est occupe : " + stone.status());
            exporter.set(exporter(helper, new ItemStack(Items.STICK), true));
        }).thenWaitUntil(() -> assertCard(helper, exporter.get(), LineState.NO_CPU, 0)).thenIdle(30).thenExecute(() -> {
            helper.assertTrue(exporter.get().craftJob() == null && busy(helper).size() == 1, "rien n'est lance tant que l'unite est occupee");
            assertCard(helper, exporter.get(), LineState.NO_CPU, 0);
            processor.cancel(null);
        }).thenWaitUntil(() -> helper.assertTrue(processor.job() == null, "la tache de pierre est annulee"))
                .thenWaitUntil(() -> helper.assertTrue(exporter.get().craftJob() != null, "l'unite est libre : la carte lance ses batons"))
                .thenWaitUntil(() -> helper.assertTrue(chest(helper).countItem(Items.STICK) == 64, "64 batons dans le coffre : " + chest(helper).countItem(Items.STICK)))
                .thenSucceed();
    }

    /**
     * Carte retiree en pleine tache : la tache finit seule et sa pile est exportee, mais aucune autre ne part, meme apres le delai des essais.
     * Remise, la carte relance une pile, une nouvelle tache.
     */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void cardRemovedStopsCrafting(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        ExporterBlockEntity exporter = exporter(helper, new ItemStack(Items.STICK), true);
        AtomicReference<UUID> first = new AtomicReference<>();
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, Items.OAK_PLANKS, 96))
                .thenWaitUntil(() -> helper.assertTrue(exporter.craftJob() != null, "la carte lance une fabrication")).thenExecute(() -> {
                    first.set(exporter.craftJob());
                    exporter.filter().setStackInSlot(ExporterBlockEntity.CARD_SLOT, ItemStack.EMPTY);
                    helper.assertTrue(exporter.guiValue(GuiValue.CRAFT_STATE) == 0, "sans carte, l'ecran ne montre rien");
                }).thenWaitUntil(() -> helper.assertTrue(chest(helper).countItem(Items.STICK) == 64, "la tache finit et sa pile sort : " + chest(helper).countItem(Items.STICK)))
                .thenIdle(ExporterBlockEntity.RETRY_TICKS + 50).thenExecute(() -> {
                    helper.assertTrue(chest(helper).countItem(Items.STICK) == 64 && busy(helper).isEmpty() && exporter.craftJob() == null,
                            "sans carte, plus rien n'est lance : " + chest(helper).countItem(Items.STICK) + " batons, " + busy(helper).size() + " tache(s)");
                    helper.assertTrue(stockOf(helper, Items.OAK_PLANKS) == 96 - 32, "une seule pile de planches consommee : " + stockOf(helper, Items.OAK_PLANKS));
                    assertCard(helper, exporter, LineState.EMPTY, 0);
                    exporter.filter().setStackInSlot(ExporterBlockEntity.CARD_SLOT, new ItemStack(PikoItems.CRAFTING_CARD.get()));
                }).thenWaitUntil(() -> helper.assertTrue(exporter.craftJob() != null && !exporter.craftJob().equals(first.get()),
                        "la carte remise relance une pile"))
                .thenSucceed();
    }

    /**
     * Un filtre Piko : une etiquette « #c:ingots » (pas fabriquee : on ne sait pas lequel de ses objets faire), un diamant (pas de motif) et des
     * batons. La carte essaie les cases nommees a tour de role : le diamant est refuse, puis, apres l'attente d'un refus, les batons se
     * fabriquent et sortent. Aucun lingot ni diamant n'apparait.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void cardCraftsTheNamedItemsOfAPikoFilterInTurn(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        fr.piko.filter.PikoFilter piko = fr.piko.filter.PikoFilter.EMPTY.with(0, new ItemStack(Items.IRON_INGOT))
                .withTag(0, new fr.piko.filter.PikoFilter.SlotTag(0, net.minecraft.resources.ResourceLocation.parse("c:ingots"), false))
                .with(1, new ItemStack(Items.DIAMOND)).with(2, new ItemStack(Items.STICK));
        ExporterBlockEntity exporter = exporter(helper, fr.piko.filter.PikoFilterItem.stackOf(piko), true);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, Items.OAK_PLANKS, 32))
                .thenWaitUntil(() -> helper.assertTrue(exporter.cardState() == LineState.NO_PATTERN, "le diamant n'a pas de motif : " + exporter.cardState()))
                .thenWaitUntil(() -> helper.assertTrue(exporter.craftJob() != null, "puis la carte lance les batons"))
                .thenExecute(() -> assertCard(helper, exporter, LineState.RUNNING, 64))
                .thenWaitUntil(() -> helper.assertTrue(chest(helper).countItem(Items.STICK) == 64, "64 batons dans le coffre : " + chest(helper).countItem(Items.STICK)))
                .thenExecute(() -> {
                    helper.assertTrue(stockOf(helper, Items.OAK_PLANKS) == 0, "les planches sont consommees");
                    helper.assertTrue(chest(helper).countItem(Items.DIAMOND) == 0 && chest(helper).countItem(Items.IRON_INGOT) == 0, "ni diamant ni lingot");
                    helper.assertTrue(exporter.guiValue(GuiValue.CRAFT_FLUID) == 0, "des objets : pas de mB a l'ecran");
                }).thenSucceed();
    }

    // ------------------------------------------------------------------------------------------ liquides

    /**
     * Un liquide : un seau d'eau dans le filtre, un reservoir de Piko en cible, et un motif « charbon -> 1 000 mB d'eau » dont la machine est un
     * coffre. Le reseau n'a pas d'eau : la carte lance 16 000 mB (seize operations, seize charbons). Quand les seize charbons sont partis, on
     * rend l'eau au reseau comme la machine le ferait ; la tache finit, l'eau va aux disques et l'exportateur remplit le reservoir.
     */
    @GameTest(template = "empty5", timeoutTicks = 700)
    public static void cardCraftsFluid(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        AutocraftMachineGameTests.fluidDisk(helper);
        AutocraftMachineGameTests.provider(helper, AutocraftMachineGameTests.PROVIDER_B, Direction.EAST, AutocraftMachineGameTests.processingStack(
                new ProcessingPattern(List.of(AutocraftMachineGameTests.entry(Items.COAL, 1)), List.of(AutocraftMachineGameTests.entry(Fluids.WATER, 1000)))));
        helper.setBlock(AutocraftMachineGameTests.MACHINE_B, Blocks.CHEST);
        helper.setBlock(TARGET, PikoBlocks.TANK.get());
        ExporterBlockEntity exporter = exporter(helper, new ItemStack(Items.WATER_BUCKET), true);
        TankBlockEntity tank = helper.getBlockEntity(TARGET);
        ChestBlockEntity machine = helper.getBlockEntity(AutocraftMachineGameTests.MACHINE_B);
        FluidStack water = new FluidStack(Fluids.WATER, 1);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, Items.COAL, 20))
                .thenWaitUntil(() -> helper.assertTrue(exporter.craftJob() != null, "la carte lance une fabrication d'eau"))
                .thenExecute(() -> assertCard(helper, exporter, LineState.RUNNING, ExporterBlockEntity.FLUID_CRAFT_BATCH))
                .thenWaitUntil(() -> helper.assertTrue(machine.countItem(Items.COAL) == 16, "16 charbons envoyes a la machine : " + machine.countItem(Items.COAL)))
                .thenExecute(() -> helper.assertTrue(AutocraftGameTests.live(helper).insertFluid(new FluidStack(Fluids.WATER, 16_000), false) == 16_000,
                        "la machine rend 16 000 mB d'eau"))
                .thenWaitUntil(() -> helper.assertTrue(tank.tank().getFluidAmount() == 16_000, "le reservoir recoit 16 000 mB : " + tank.tank().getFluidAmount()))
                .thenExecute(() -> {
                    helper.assertTrue(stockOf(helper, Items.COAL) == 4, "16 charbons consommes : " + stockOf(helper, Items.COAL));
                    helper.assertTrue(AutocraftGameTests.live(helper).fluidAmount(water) == 0, "toute l'eau est sortie du reseau");
                }).thenSucceed();
    }

    // ------------------------------------------------------------------------------------------ case, menu et sauvegarde

    /**
     * La case de la carte ne prend qu'une carte, une seule ; un Maj + clic depuis l'inventaire y range la carte, pas dans le filtre (qui prend
     * tout). Le filtre garde son objet.
     */
    @GameTest(template = "empty5")
    public static void cardSlotTakesTheCard(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ExporterBlockEntity exporter = exporter(helper, ItemStack.EMPTY, false);
        var items = exporter.filter();
        helper.assertFalse(items.isItemValid(ExporterBlockEntity.CARD_SLOT, new ItemStack(Items.STONE)), "la case de la carte refuse la pierre");
        helper.assertTrue(items.insertItem(ExporterBlockEntity.CARD_SLOT, new ItemStack(Items.STONE), false).getCount() == 1, "la pierre est rendue");
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_carte_fabrication", GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(PikoItems.CRAFTING_CARD.get(), 1));
        MachineMenu menu = new MachineMenu(1, player.getInventory(), exporter);
        int hotbar0 = menu.slots.size() - 9;
        menu.quickMoveStack(player, hotbar0);
        helper.assertTrue(exporter.hasCard(), "le Maj + clic range la carte dans sa case");
        helper.assertTrue(items.getStackInSlot(ExporterBlockEntity.FILTER_SLOT).isEmpty(), "le filtre reste vide");
        helper.assertTrue(items.getSlotLimit(ExporterBlockEntity.CARD_SLOT) == 1, "une seule carte");
        helper.assertTrue(exporter.guiLayout().overlaps().isEmpty(), "aucune case ne se chevauche : " + exporter.guiLayout().overlaps());
        helper.succeed();
    }

    /**
     * Le lien de la carte se sauvegarde : relu en pleine tache, l'exportateur la retrouve, et ses passages suivants n'en lancent pas d'autre. Un
     * exportateur d'avant la carte (filtre d'une seule case, sans lien) se relit avec son filtre, sans carte ni lien.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void cardLinkSurvivesReload(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        AutocraftCoreGameTests.stoneProviders(helper, 1);
        ExporterBlockEntity exporter = exporter(helper, new ItemStack(Items.STONE), true);
        AtomicReference<UUID> first = new AtomicReference<>();
        var registries = helper.getLevel().registryAccess();
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, Items.COBBLESTONE, 100))
                .thenWaitUntil(() -> helper.assertTrue(exporter.craftJob() != null, "la carte lance une fabrication")).thenExecute(() -> {
                    first.set(exporter.craftJob());
                    CompoundTag saved = exporter.saveWithoutMetadata(registries);
                    exporter.loadWithComponents(new CompoundTag(), registries);
                    helper.assertTrue(exporter.craftJob() == null, "un tag vide n'a pas de lien");
                    exporter.loadWithComponents(saved, registries);
                    helper.assertTrue(first.get().equals(exporter.craftJob()) && exporter.hasCard(), "relu : la carte et sa tache");
                }).thenIdle(40).thenExecute(() -> {
                    helper.assertTrue(first.get().equals(exporter.craftJob()) && busy(helper).size() == 1, "toujours une seule tache : " + busy(helper).size());
                    // l'ancien format : un filtre d'une case
                    CompoundTag old = new CompoundTag();
                    ItemStackHandler oneSlot = new ItemStackHandler(1);
                    oneSlot.setStackInSlot(0, new ItemStack(Items.STONE));
                    old.put("filter", oneSlot.serializeNBT(registries));
                    exporter.loadWithComponents(old, registries);
                    helper.assertTrue(exporter.filter().getSlots() == 3 && exporter.filter().getStackInSlot(ExporterBlockEntity.FILTER_SLOT).is(Items.STONE),
                            "l'ancien filtre se relit dans la premiere case");
                    helper.assertTrue(!exporter.hasCard() && exporter.craftJob() == null, "sans carte ni lien");
                    // le bloc du test ne garde aucune tache
                    for (CraftingCpu cpu : busy(helper)) {
                        cpu.cancel(null);
                    }
                }).thenSucceed();
    }
}

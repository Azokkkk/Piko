package fr.piko.test;

import static fr.piko.test.AutocraftGameTests.fakePlayer;
import static fr.piko.test.AutocraftGameTests.key;
import static fr.piko.test.AutocraftGameTests.live;
import static fr.piko.test.AutocraftGameTests.messageKey;
import static fr.piko.test.AutocraftGameTests.putDisksBack;
import static fr.piko.test.AutocraftGameTests.registerUntilEnd;
import static fr.piko.test.AutocraftGameTests.removeDisks;
import static fr.piko.test.AutocraftGameTests.withRegistered;
import static fr.piko.test.AutocraftGameTests.wire;

import fr.piko.Piko;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineMenu;
import fr.piko.menu.SyncedInts;
import fr.piko.chem.ChemicalChamberBlockEntity;
import fr.piko.fluid.PikoFluid;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.network.CraftJobsPayload;
import fr.piko.network.CraftLaunchPayload;
import fr.piko.network.CraftPlanPayload;
import fr.piko.network.CraftPlanRequestPayload;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.ExporterBlockEntity;
import fr.piko.storage.HolderSettings;
import fr.piko.storage.Pattern;
import fr.piko.storage.PatternProviderBlockEntity;
import fr.piko.storage.ProcessingPattern;
import fr.piko.api.storage.StoredItem;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.TransferBlock;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftPlan;
import fr.piko.storage.craft.CraftingJob;
import fr.piko.storage.craft.CraftingJobs;
import fr.piko.storage.craft.CraftingMemory;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.CraftingService.Status;
import fr.piko.storage.craft.PatternHolder.Readiness;
import fr.piko.test.AutocraftGameTests.StubCpu;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Fabrication automatique avec machines : substitution a l'execution et repartiteur commun. Meme reseau que
 * {@link AutocraftGameTests} : ordinateur (0,1,1), cable (1,1,1), lecteur (2,1,1), processeur (1,1,2).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AutocraftMachineGameTests {
    /** Fournisseur A, au-dessus du cable : il sert la machine en (1,3,1). */
    static final BlockPos PROVIDER_A = new BlockPos(1, 2, 1);
    /** Fournisseur B, contre le lecteur : il sert la machine en (4,1,1). */
    static final BlockPos PROVIDER_B = new BlockPos(3, 1, 1);
    /** La machine servie par B : un coffre vanilla, qui montre ce qu'on lui envoie. */
    static final BlockPos MACHINE_B = new BlockPos(4, 1, 1);
    /** Le processeur du reseau, unite de calcul des taches de ces tests. */
    private static final BlockPos PROCESSOR = new BlockPos(1, 1, 2);

    static CraftingMemory.Contents.Entry entry(Item item, long amount) {
        return new CraftingMemory.Contents.Entry(key(item), amount);
    }

    static CraftingMemory.Contents.Entry entry(Fluid fluid, long millibuckets) {
        return new CraftingMemory.Contents.Entry(CraftKey.of(new FluidStack(fluid, 1)), millibuckets);
    }

    /** L'objet « motif de traitement » qui porte ce motif. */
    static ItemStack processingStack(ProcessingPattern pattern) {
        ItemStack stack = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        stack.set(PikoDataComponents.PROCESSING_PATTERN.get(), pattern);
        return stack;
    }

    /** Pose un fournisseur tourne vers {@code facing} et range ses motifs dans les premieres cases. */
    static PatternProviderBlockEntity provider(GameTestHelper helper, BlockPos pos, Direction facing, ItemStack... patterns) {
        helper.setBlock(pos, PikoBlocks.PATTERN_PROVIDER.get().defaultBlockState().setValue(TransferBlock.FACING, facing));
        PatternProviderBlockEntity provider = helper.getBlockEntity(pos);
        for (int i = 0; i < patterns.length; i++) {
            provider.guiItems().setStackInSlot(i, patterns[i]);
        }
        return provider;
    }

    /** Minerai de fer -> 2 fers bruts. */
    private static ProcessingPattern oreToRawIron() {
        return new ProcessingPattern(List.of(entry(Items.IRON_ORE, 1)), List.of(entry(Items.RAW_IRON, 2)));
    }

    /** Charbon -> un seau d'eau de liquide : un intermediaire, pas un objet que le terminal peut lancer. */
    private static ProcessingPattern coalToWater() {
        return new ProcessingPattern(List.of(entry(Items.COAL, 1)), List.of(entry(Fluids.WATER, 1000)));
    }

    /** 2 minerais et 1 charbon -> 1 fer brut : deux entrees, pour voir qu'elles partent ensemble. */
    private static ProcessingPattern oreAndCoalToRawIron() {
        return new ProcessingPattern(List.of(entry(Items.IRON_ORE, 2), entry(Items.COAL, 1)), List.of(entry(Items.RAW_IRON, 1)));
    }

    /** 1 minerai -> 1 fer brut : une entree par operation, pour compter les operations. */
    static ProcessingPattern oneOreToRawIron() {
        return new ProcessingPattern(List.of(entry(Items.IRON_ORE, 1)), List.of(entry(Items.RAW_IRON, 1)));
    }

    /** Reseau, processeur (l'unite de calcul : ses motifs d'etabli ne servent pas ici) et fournisseur B tourne vers l'est avec ce motif. */
    static PatternProviderBlockEntity networkWithProviderB(GameTestHelper helper, ProcessingPattern pattern) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        return provider(helper, PROVIDER_B, Direction.EAST, processingStack(pattern));
    }

    /** Pose un coffre vide devant B. */
    private static ChestBlockEntity chestInFrontOfB(GameTestHelper helper) {
        helper.setBlock(MACHINE_B, Blocks.CHEST);
        return helper.getBlockEntity(MACHINE_B);
    }

    /** Met ce stock dans le reseau et lance {@code amount} fers bruts ; rend la tache, qui est sur le processeur. */
    static CraftingJob launchRawIron(GameTestHelper helper, long amount, ItemStack... stock) {
        StorageNetwork network = live(helper);
        for (ItemStack stack : stock) {
            helper.assertTrue(network.insert(stack, false).isEmpty(), "en stock : " + stack);
        }
        Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.RAW_IRON), amount, null, null);
        helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
        CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
        helper.assertTrue(processor.job() != null, "le processeur porte la tache");
        return processor.job();
    }

    /** La tache dit pourquoi elle attend, par la cle de traduction de sa raison ; vide si elle ne dit rien. */
    private static String reasonKey(CraftingJob job) {
        return job.reason() == null ? "" : messageKey(job.reason());
    }

    /** Le motif grave avec la case « substituer » cochee : le meme motif, la meme grille et le meme resultat. */
    static ItemStack substituting(ItemStack engraved) {
        CraftingPattern pattern = engraved.get(PikoDataComponents.CRAFTING_PATTERN.get());
        ItemStack out = engraved.copy();
        out.set(PikoDataComponents.CRAFTING_PATTERN.get(), new CraftingPattern(pattern.grid(), pattern.result(), true));
        return out;
    }

    /**
     * Le processeur du reseau, avec pour seul motif celui des batons (2 planches de chene -> 4 batons), sans ou avec la
     * substitution : {@link StorageGameTests#processor} y met aussi buche -> planches, qui fabriquerait les planches de chene.
     */
    static CraftingProcessorBlockEntity processorWithSticks(GameTestHelper helper, boolean substitutes) {
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        for (int i = 0; i < CraftingProcessorBlockEntity.PATTERNS; i++) {
            processor.guiItems().setStackInSlot(i, ItemStack.EMPTY);
        }
        ItemStack sticks = StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS));
        processor.guiItems().setStackInSlot(0, substitutes ? substituting(sticks) : sticks);
        return processor;
    }

    /** Une grille de batons faite de cet objet, deux fois, comme celle du motif (colonne de gauche). */
    private static List<ItemStack> sticksGrid(Item item) {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            cells.add(i == 0 || i == 3 ? new ItemStack(item) : ItemStack.EMPTY);
        }
        return cells;
    }

    /**
     * Le motif des batons est grave « substituer » (planches de chene), le stock n'a que 2 planches de bouleau : la tache les
     * tire de sa memoire, la recette confirme la grille reelle, et 4 batons sortent. Les planches de bouleau sont consommees.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void substitutionWithPlanks(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = processorWithSticks(helper, true);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.insert(new ItemStack(Items.BIRCH_PLANKS, 2), false).isEmpty(), "2 planches de bouleau en stock");
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
            helper.assertTrue(StorageGameTests.stock(network, Items.BIRCH_PLANKS) == 0, "les planches de bouleau sont reservees");
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle(), "la tache n'est pas finie")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.STICK) == 4, "4 batons ranges : " + StorageGameTests.stock(network, Items.STICK));
            helper.assertTrue(StorageGameTests.stock(network, Items.BIRCH_PLANKS) == 0, "les planches de bouleau sont consommees");
            helper.assertTrue(StorageGameTests.stock(network, Items.OAK_PLANKS) == 0, "aucune planche de chene n'est apparue");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Le processeur porte les batons (substitution) et une cloture sans substitution ; le stock a 4 planches pour la cloture et 2
     * planches d'une autre essence. Le plan donne les 4 premieres a la cloture et les 2 autres aux batons. A l'execution, les
     * batons ne doivent prendre que ce que le plan leur a donne, meme si la memoire a d'autres planches (plus abondantes, ou celles
     * de leur propre motif) : sinon la cloture manque de planches pour toujours. La tache finit : 3 clotures, 2 batons de reste,
     * plus aucune planche.
     */
    private static void fenceChain(GameTestHelper helper, Item fencePlanks, Item fence, Item otherPlanks) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = processorWithSticks(helper, true);
        // cloture : 4 planches et 2 batons, 3 clotures par fabrication
        processor.guiItems().setStackInSlot(1, StorageGameTests.pattern(helper, Map.of(
                0, fencePlanks, 1, Items.STICK, 2, fencePlanks, 3, fencePlanks, 4, Items.STICK, 5, fencePlanks)));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.insert(new ItemStack(fencePlanks, 4), false).isEmpty(), "4 planches pour la cloture en stock");
            helper.assertTrue(network.insert(new ItemStack(otherPlanks, 2), false).isEmpty(), "2 autres planches en stock");
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(fence), 3, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "le plan est accepte : " + launch.status() + " " + launch.message().getString());
            helper.assertTrue(launch.plan().totals().get(key(fencePlanks)).fromStock() == 4
                            && launch.plan().totals().get(key(otherPlanks)).fromStock() == 2,
                    "le plan donne 4 planches a la cloture et 2 autres aux batons : " + launch.plan().totals());
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle(), "la tache n'est pas finie")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(StorageGameTests.stock(network, fence) == 3, "3 clotures : " + StorageGameTests.stock(network, fence));
            helper.assertTrue(StorageGameTests.stock(network, Items.STICK) == 2, "2 batons de reste : " + StorageGameTests.stock(network, Items.STICK));
            helper.assertTrue(StorageGameTests.stock(network, fencePlanks) == 0 && StorageGameTests.stock(network, otherPlanks) == 0,
                    "toutes les planches sont utilisees");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /** Les planches de la cloture ne sont pas celles des batons : les batons ne prennent pas le bouleau, plus abondant en memoire. */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void substitutionNeverTakesWhatAnotherStepReserved(GameTestHelper helper) {
        fenceChain(helper, Items.BIRCH_PLANKS, Items.BIRCH_FENCE, Items.SPRUCE_PLANKS);
    }

    /**
     * Les planches de la cloture sont celles que les batons ont pour objet exact (chene), et la memoire les a : les batons ne les
     * prennent pas, le plan leur a donne du bouleau.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void exactItemsOfAStepAreNotTakenFromAnotherStepsBudget(GameTestHelper helper) {
        fenceChain(helper, Items.OAK_PLANKS, Items.OAK_FENCE, Items.BIRCH_PLANKS);
    }

    /** Meme montage, motif sans la case « substituer » : le plan ne prend pas le bouleau et dit qu'il manque 2 planches de chene. */
    @GameTest(template = "empty5")
    public static void noSubstitutionWithoutTheBox(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        processorWithSticks(helper, false);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.insert(new ItemStack(Items.BIRCH_PLANKS, 2), false).isEmpty(), "2 planches de bouleau en stock");
            CraftPlan plan = CraftingService.plan(helper.getLevel(), network, key(Items.STICK), 4);
            helper.assertTrue(plan.missing().equals(Map.of(key(Items.OAK_PLANKS), 2L)), "il manque 2 planches de chene : " + plan.missing());
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.STICK), 4, null, null);
            helper.assertTrue(launch.status() == Status.MISSING, "le lancement refuse : " + launch.status());
            helper.assertTrue(StorageGameTests.stock(network, Items.BIRCH_PLANKS) == 2, "le bouleau n'a pas bouge");
        }).thenSucceed();
    }

    /** Les alternatives viennent de la recette (le tag des planches), pas d'une liste ecrite ; la grille reelle est reverifiee par elle. */
    @GameTest(template = "empty5")
    public static void alternativesComeFromTheRecipe(GameTestHelper helper) {
        ItemStack engraved = StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS));
        CraftingPattern sticks = engraved.get(PikoDataComponents.CRAFTING_PATTERN.get());
        CraftingPattern sticksSub = substituting(engraved).get(PikoDataComponents.CRAFTING_PATTERN.get());
        List<CraftKey> alternatives = sticksSub.alternatives(helper.getLevel()).get(key(Items.OAK_PLANKS));
        helper.assertTrue(alternatives != null, "la planche de chene a des alternatives");
        helper.assertTrue(alternatives.contains(key(Items.BIRCH_PLANKS)) && alternatives.contains(key(Items.SPRUCE_PLANKS)),
                "le bouleau et l'epicea en font partie : " + alternatives);
        helper.assertFalse(alternatives.contains(key(Items.OAK_PLANKS)), "pas l'objet du motif lui-meme");
        helper.assertTrue(alternatives.size() <= CraftingPattern.MAX_ALTERNATIVES, "au plus 32 alternatives : " + alternatives.size());
        helper.assertTrue(sticks.alternatives(helper.getLevel()).isEmpty(), "un motif qui ne substitue pas n'a pas d'alternative");
        // le plan ne compte que sur un remplacant que la recette refait a l'identique : la grille reelle passe toujours matches
        for (CraftKey alternative : alternatives) {
            Item item = ((CraftKey.ItemKey) alternative).stack().stack().getItem();
            helper.assertTrue(new CraftingPattern(sticksGrid(item), sticks.result()).matches(helper.getLevel()),
                    "la grille faite de " + alternative.name().getString() + " passe la recette");
        }

        CraftingPattern birch = new CraftingPattern(sticksGrid(Items.BIRCH_PLANKS), sticks.result());
        helper.assertTrue(birch.matches(helper.getLevel()), "une grille de batons en bouleau donne les memes 4 batons");
        helper.assertFalse(new CraftingPattern(birch.grid(), new ItemStack(Items.STICK, 3)).matches(helper.getLevel()),
                "un autre nombre n'est pas le meme resultat");
        helper.assertFalse(new CraftingPattern(birch.grid(), new ItemStack(Items.OAK_PLANKS, 4)).matches(helper.getLevel()),
                "un autre objet n'est pas le meme resultat");
        helper.assertFalse(new CraftingPattern(sticksGrid(Items.DIAMOND), sticks.result()).matches(helper.getLevel()),
                "des diamants ne font pas de batons : pas de recette");
        helper.assertFalse(new CraftingPattern(List.of(), sticks.result()).matches(helper.getLevel()), "une grille vide n'a pas de recette");
        helper.succeed();
    }

    /**
     * Le fournisseur est un porteur du reseau comme le processeur : il porte ses motifs de traitement, compte les motifs d'etabli
     * qu'il ignore, et ses sorties d'objets rejoignent la liste des objets fabricables. Un motif dont la sortie principale est un
     * liquide sert d'intermediaire : il n'y ajoute rien (il n'a pas d'icone d'objet a lancer depuis le terminal).
     */
    @GameTest(template = "empty5")
    public static void providerJoinsTheNetwork(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ProcessingPattern ore = oreToRawIron();
        ItemStack sticks = StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS));
        PatternProviderBlockEntity provider = provider(helper, PROVIDER_B, Direction.EAST, processingStack(ore), sticks);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.patternHolders().equals(List.of(provider)), "le fournisseur est l'unique porteur : " + network.patternHolders());
            helper.assertTrue(network.cpus().isEmpty(), "un fournisseur n'est pas une unite de calcul : " + network.cpus());
            helper.assertTrue(provider.heldPatterns().equals(List.of(ore)), "il porte le motif de traitement seul : " + provider.heldPatterns());
            helper.assertTrue(provider.ignoredPatterns() == 1, "le motif d'etabli est ignore : " + provider.ignoredPatterns());
            List<ItemStack> craftables = network.craftables();
            helper.assertTrue(craftables.size() == 1 && craftables.getFirst().is(Items.RAW_IRON), "fers bruts fabricables : " + craftables);
            provider.guiItems().setStackInSlot(2, processingStack(coalToWater()));
            helper.assertTrue(provider.heldPatterns().size() == 2, "le motif d'eau est porte : " + provider.heldPatterns());
            craftables = live(helper).craftables();
            helper.assertTrue(craftables.size() == 1 && craftables.getFirst().is(Items.RAW_IRON), "l'eau n'ajoute rien : " + craftables);
        }).thenSucceed();
    }

    /** Les porteurs suivent l'ordre du parcours : le processeur (contre le cable) avant le fournisseur (contre le lecteur). */
    @GameTest(template = "empty5")
    public static void providerFollowsTheProcessorInDiscoveryOrder(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        PatternProviderBlockEntity provider = provider(helper, PROVIDER_B, Direction.EAST, processingStack(oreToRawIron()));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.patternHolders().equals(List.of(processor, provider)),
                    "processeur puis fournisseur : " + network.patternHolders());
            helper.assertTrue(network.cpus().equals(List.of(processor)), "seul le processeur calcule : " + network.cpus());
        }).thenSucceed();
    }

    /** Neuf cases d'une piece : motifs d'etabli et de traitement, ni motif vierge ni autre objet. */
    @GameTest(template = "empty5")
    public static void providerSlotsTakeBothPatternKinds(GameTestHelper helper) {
        PatternProviderBlockEntity provider = provider(helper, PROVIDER_B, Direction.EAST);
        ItemStack sticks = StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS));
        ItemStack processing = processingStack(oreToRawIron());
        var slots = provider.guiItems();
        helper.assertTrue(PatternProviderBlockEntity.SLOTS == 9 && slots.getSlots() == PatternProviderBlockEntity.MAX_SLOTS + 1,
                "neuf cases par page, quatre pages, et l'amelioration");
        helper.assertTrue(slots.isItemValid(0, sticks), "un motif d'etabli entre");
        helper.assertTrue(slots.isItemValid(0, processing), "un motif de traitement entre");
        helper.assertFalse(slots.isItemValid(0, new ItemStack(PikoItems.BLANK_PATTERN.get())), "un motif vierge n'entre pas");
        helper.assertFalse(slots.isItemValid(0, new ItemStack(Items.DIRT)), "de la terre n'entre pas");
        for (int slot = 0; slot < PatternProviderBlockEntity.MAX_SLOTS; slot++) {
            helper.assertTrue(slots.getSlotLimit(slot) == 1, "une piece par case : " + slot);
        }
        helper.assertTrue(slots.insertItem(0, sticks, false).isEmpty(), "le premier motif se pose");
        helper.assertFalse(slots.insertItem(0, sticks.copy(), false).isEmpty(), "pas de second motif dans la meme case");
        helper.assertFalse(slots.insertItem(0, processing, false).isEmpty(), "ni d'un autre genre");
        helper.assertTrue(slots.insertItem(1, processing, false).isEmpty(), "la case suivante le prend");
        helper.succeed();
    }

    /**
     * Le fournisseur lit ses cases par {@link Pattern#of} : un motif d'etabli, un motif de traitement, et un objet qui porte les deux
     * composants est lu comme un motif d'etabli (le composant de fabrication prime), donc ignore. Un motif de traitement sans entree
     * ou sans sortie n'est pas porte : il n'a pas de sortie principale, et le reseau n'en tirerait rien.
     */
    @GameTest(template = "empty5")
    public static void providerReadsBothKindsThroughPatternOf(GameTestHelper helper) {
        ProcessingPattern ore = oreToRawIron();
        ItemStack sticks = StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS));
        CraftingPattern sticksPattern = sticks.get(PikoDataComponents.CRAFTING_PATTERN.get());
        ItemStack both = processingStack(ore);
        both.set(PikoDataComponents.CRAFTING_PATTERN.get(), sticksPattern);
        helper.assertTrue(Pattern.of(sticks).orElseThrow() == sticksPattern, "le motif d'etabli est lu");
        helper.assertTrue(Pattern.of(processingStack(ore)).orElseThrow().equals(ore), "le motif de traitement est lu");
        helper.assertTrue(Pattern.of(both).orElseThrow() instanceof CraftingPattern, "avec les deux composants, celui de fabrication prime");
        helper.assertTrue(Pattern.of(new ItemStack(PikoItems.CRAFTING_PATTERN.get())).isEmpty(), "un motif d'etabli sans composant n'est rien");
        helper.assertTrue(Pattern.of(new ItemStack(Items.DIRT)).isEmpty(), "de la terre n'est pas un motif");

        ItemStack noInput = processingStack(new ProcessingPattern(List.of(), List.of(entry(Items.RAW_IRON, 1))));
        ItemStack noOutput = processingStack(new ProcessingPattern(List.of(entry(Items.IRON_ORE, 1)), List.of()));
        PatternProviderBlockEntity provider = provider(helper, PROVIDER_B, Direction.EAST, sticks, processingStack(ore), both, noInput, noOutput);
        helper.assertTrue(provider.heldPatterns().equals(List.of(ore)), "seul le motif de traitement complet est porte : " + provider.heldPatterns());
        helper.assertTrue(provider.ignoredPatterns() == 2, "les deux motifs d'etabli (dont celui a deux composants) sont ignores : " + provider.ignoredPatterns());
        helper.succeed();
    }

    /** Pose pleine (un cube), tournee vers sa machine : la cible est la case devant elle, dans les six directions. */
    @GameTest(template = "empty5")
    public static void providerFacesItsMachine(GameTestHelper helper) {
        PatternProviderBlockEntity up = provider(helper, PROVIDER_A, Direction.UP);
        PatternProviderBlockEntity east = provider(helper, PROVIDER_B, Direction.EAST);
        helper.assertTrue(up.target().equals(helper.absolutePos(new BlockPos(1, 3, 1))), "A sert la case au-dessus : " + up.target());
        helper.assertTrue(east.target().equals(helper.absolutePos(new BlockPos(4, 1, 1))), "B sert la case a l'est : " + east.target());
        helper.assertTrue(Block.isShapeFullBlock(helper.getBlockState(PROVIDER_B).getShape(helper.getLevel(), helper.absolutePos(PROVIDER_B))),
                "le fournisseur est un cube plein");
        helper.succeed();
    }

    /** Priorite bornee a [-99, 99], mode bloquant et motifs survivent a la sauvegarde ; un ancien bloc sans ces champs les lit a 0 et faux. */
    @GameTest(template = "empty5")
    public static void providerSettingsSurviveSaveAndLoad(GameTestHelper helper) {
        ProcessingPattern ore = oreToRawIron();
        PatternProviderBlockEntity provider = provider(helper, PROVIDER_B, Direction.EAST, processingStack(ore));
        helper.assertTrue(provider.patternPriority() == 0 && !provider.blocking(), "par defaut : priorite 0, mode bloquant coupe");
        provider.setPriority(500);
        helper.assertTrue(provider.patternPriority() == 99, "borne haute : " + provider.patternPriority());
        provider.setPriority(-500);
        helper.assertTrue(provider.patternPriority() == -99, "borne basse : " + provider.patternPriority());
        provider.setPriority(7);
        provider.setBlocking(true);
        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = provider.saveWithoutMetadata(registries);
        provider.setPriority(0);
        provider.setBlocking(false);
        provider.guiItems().setStackInSlot(0, ItemStack.EMPTY);
        provider.loadWithComponents(saved, registries);
        helper.assertTrue(provider.patternPriority() == 7 && provider.blocking(), "reglages relus : " + provider.patternPriority() + " " + provider.blocking());
        helper.assertTrue(provider.heldPatterns().equals(List.of(ore)), "motifs relus : " + provider.heldPatterns());

        CompoundTag old = saved.copy();
        old.remove("priority");
        old.remove("blocking");
        provider.loadWithComponents(old, registries);
        helper.assertTrue(provider.patternPriority() == 0 && !provider.blocking(), "ancien bloc : priorite 0, mode bloquant coupe");
        helper.assertTrue(provider.heldPatterns().equals(List.of(ore)), "ses motifs sont intacts");

        CompoundTag crazy = saved.copy();
        crazy.putInt("priority", 1_000_000);
        provider.loadWithComponents(crazy, registries);
        helper.assertTrue(provider.patternPriority() == 99, "une priorite editee a la main est bornee : " + provider.patternPriority());
        helper.succeed();
    }

    /** Casser le fournisseur laisse tomber ses motifs et le bloc, rien d'autre. */
    @GameTest(template = "empty5")
    public static void brokenProviderDropsItsPatterns(GameTestHelper helper) {
        ItemStack sticks = StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS));
        provider(helper, PROVIDER_B, Direction.EAST, sticks, processingStack(oreToRawIron()));
        // helper.destroyBlock ne laisse pas tomber le butin du bloc (il casse sans butin) : on passe par le monde, comme une explosion
        helper.assertTrue(helper.getLevel().destroyBlock(helper.absolutePos(PROVIDER_B), true), "le bloc est detruit");
        List<ItemEntity> items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds());
        long patterns = items.stream().filter(e -> e.getItem().is(PikoItems.CRAFTING_PATTERN.get()) || e.getItem().is(PikoItems.PROCESSING_PATTERN.get())).count();
        long blocks = items.stream().filter(e -> e.getItem().is(PikoItems.PATTERN_PROVIDER.get())).count();
        helper.assertTrue(patterns == 2, "deux motifs au sol : " + patterns);
        helper.assertTrue(blocks == 1, "un fournisseur au sol : " + blocks);
        helper.assertTrue(items.size() == 3, "rien d'autre : " + items);
        helper.assertTrue(items.stream().allMatch(e -> e.getItem().getCount() == 1), "une piece chacun");
        helper.succeed();
    }

    /**
     * Le fournisseur B sert un coffre : le motif {minerai 2, charbon 1} -> {fer brut 1} part en une seule operation. Le coffre recoit
     * les trois objets, la memoire de la tache est vide et la tache attend 1 fer brut.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void providerSendsAllInputsAtOnce(GameTestHelper helper) {
        networkWithProviderB(helper, oreAndCoalToRawIron());
        ChestBlockEntity chest = chestInFrontOfB(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            CraftingJob job = launchRawIron(helper, 1, new ItemStack(Items.IRON_ORE, 2), new ItemStack(Items.COAL));
            helper.assertTrue(job.memory().get(key(Items.IRON_ORE)) == 2 && job.memory().get(key(Items.COAL)) == 1, "la memoire a les entrees : " + job.memory().view());
        }).thenWaitUntil(() -> {
            helper.assertTrue(chest.countItem(Items.IRON_ORE) == 2 && chest.countItem(Items.COAL) == 1,
                    "le coffre n'a pas tout recu : " + chest.countItem(Items.IRON_ORE) + " minerais, " + chest.countItem(Items.COAL) + " charbon");
        }).thenExecute(() -> {
            CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
            CraftingJob job = processor.job();
            helper.assertTrue(job.memory().isEmpty(), "la memoire est vide : " + job.memory().view());
            helper.assertTrue(job.awaited().equals(Map.of(key(Items.RAW_IRON), 1L)), "la tache attend 1 fer brut : " + job.awaited());
            helper.assertTrue(job.steps().isEmpty(), "plus rien a lancer : " + job.steps());
            int stacks = 0;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                stacks += chest.getItem(i).isEmpty() ? 0 : 1;
            }
            helper.assertTrue(stacks == 2, "deux piles dans le coffre, rien d'autre : " + stacks);
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Rien devant B : la tache dit « aucune machine » et garde ses entrees. Un bloc du reseau devant B (un cable, un autre
     * fournisseur) n'est pas une machine non plus. Puis un coffre : tout part.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void providerWithoutMachineSaysSo(GameTestHelper helper) {
        networkWithProviderB(helper, oreAndCoalToRawIron());
        Map<CraftKey, Long> inputs = Map.of(key(Items.IRON_ORE), 2L, key(Items.COAL), 1L);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchRawIron(helper, 1, new ItemStack(Items.IRON_ORE, 2), new ItemStack(Items.COAL));
        }).thenIdle(20).thenExecute(() -> {
            CraftingJob job = ((CraftingProcessorBlockEntity) helper.getBlockEntity(PROCESSOR)).job();
            helper.assertTrue(reasonKey(job).equals("gui.piko.craft.reason.no_machine"), "rien devant B : " + reasonKey(job));
            helper.assertTrue(job.memory().view().equals(inputs), "la memoire est intacte : " + job.memory().view());
            helper.setBlock(MACHINE_B, PikoBlocks.DATA_CABLE.get());
        }).thenIdle(10).thenExecute(() -> {
            CraftingJob job = ((CraftingProcessorBlockEntity) helper.getBlockEntity(PROCESSOR)).job();
            helper.assertTrue(reasonKey(job).equals("gui.piko.craft.reason.no_machine"), "un cable devant B : " + reasonKey(job));
            helper.assertTrue(job.memory().view().equals(inputs), "memoire intacte devant un cable : " + job.memory().view());
            provider(helper, MACHINE_B, Direction.UP);
        }).thenIdle(10).thenExecute(() -> {
            CraftingJob job = ((CraftingProcessorBlockEntity) helper.getBlockEntity(PROCESSOR)).job();
            helper.assertTrue(reasonKey(job).equals("gui.piko.craft.reason.no_machine"), "un autre fournisseur devant B : " + reasonKey(job));
            helper.assertTrue(job.memory().view().equals(inputs), "memoire intacte devant un fournisseur : " + job.memory().view());
            helper.setBlock(MACHINE_B, Blocks.CHEST);
        }).thenWaitUntil(() -> {
            // une etape qui a echoue plus haut n'a pas pose le coffre : on le dit, au lieu de planter le serveur de test sur un cast
            helper.assertTrue(helper.getBlockEntity(MACHINE_B) instanceof ChestBlockEntity, "le coffre n'est pas pose");
            ChestBlockEntity chest = helper.getBlockEntity(MACHINE_B);
            helper.assertTrue(chest.countItem(Items.IRON_ORE) == 2 && chest.countItem(Items.COAL) == 1, "le coffre n'a pas encore tout recu");
        }).thenExecute(() -> {
            CraftingJob job = ((CraftingProcessorBlockEntity) helper.getBlockEntity(PROCESSOR)).job();
            helper.assertTrue(job.memory().isEmpty(), "la memoire est vide : " + job.memory().view());
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /** Un coffre plein de pierre refuse les entrees : la tache dit « la machine refuse », sa memoire et le coffre ne changent pas. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void refusingMachineSaysSo(GameTestHelper helper) {
        networkWithProviderB(helper, oreAndCoalToRawIron());
        ChestBlockEntity chest = chestInFrontOfB(helper);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, new ItemStack(Items.STONE, 64));
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchRawIron(helper, 1, new ItemStack(Items.IRON_ORE, 2), new ItemStack(Items.COAL));
        }).thenIdle(20).thenExecute(() -> {
            CraftingJob job = ((CraftingProcessorBlockEntity) helper.getBlockEntity(PROCESSOR)).job();
            helper.assertTrue(reasonKey(job).equals("gui.piko.craft.reason.refused"), "la machine refuse : " + reasonKey(job));
            helper.assertTrue(job.memory().view().equals(Map.of(key(Items.IRON_ORE), 2L, key(Items.COAL), 1L)),
                    "la memoire est intacte : " + job.memory().view());
            helper.assertTrue(job.awaited().isEmpty() && job.steps().size() == 1, "rien n'est parti : " + job.steps() + " " + job.awaited());
            helper.assertTrue(chest.countItem(Items.STONE) == 64 * chest.getContainerSize(), "le coffre n'a pas change : " + chest.countItem(Items.STONE));
            helper.assertTrue(chest.countItem(Items.IRON_ORE) == 0 && chest.countItem(Items.COAL) == 0, "pas d'entree dans le coffre");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Mode bloquant : le motif {minerai 1} -> {fer brut 1} est demande deux fois. Le fournisseur envoie un minerai, puis attend que la
     * machine n'en ait plus : le coffre garde un minerai, la memoire l'autre. Le coffre vide, le second part.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void blockingModeWaitsForTheMachineToEmpty(GameTestHelper helper) {
        PatternProviderBlockEntity provider = networkWithProviderB(helper, oneOreToRawIron());
        provider.setBlocking(true);
        ChestBlockEntity chest = chestInFrontOfB(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchRawIron(helper, 2, new ItemStack(Items.IRON_ORE, 2));
        }).thenIdle(40).thenExecute(() -> {
            CraftingJob job = ((CraftingProcessorBlockEntity) helper.getBlockEntity(PROCESSOR)).job();
            helper.assertTrue(chest.countItem(Items.IRON_ORE) == 1, "un seul minerai dans le coffre : " + chest.countItem(Items.IRON_ORE));
            helper.assertTrue(job.memory().view().equals(Map.of(key(Items.IRON_ORE), 1L)), "l'autre attend en memoire : " + job.memory().view());
            chest.clearContent();
        }).thenIdle(20).thenExecute(() -> {
            CraftingJob job = ((CraftingProcessorBlockEntity) helper.getBlockEntity(PROCESSOR)).job();
            helper.assertTrue(chest.countItem(Items.IRON_ORE) == 1, "le coffre vide, un minerai de nouveau : " + chest.countItem(Items.IRON_ORE));
            helper.assertTrue(job.memory().isEmpty(), "la memoire est vide : " + job.memory().view());
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /** Sans le mode bloquant, le meme montage envoie les deux minerais l'un apres l'autre, sans attendre que le coffre se vide. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void nonBlockingModeSendsBoth(GameTestHelper helper) {
        PatternProviderBlockEntity provider = networkWithProviderB(helper, oneOreToRawIron());
        helper.assertFalse(provider.blocking(), "le mode bloquant est coupe par defaut");
        ChestBlockEntity chest = chestInFrontOfB(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchRawIron(helper, 2, new ItemStack(Items.IRON_ORE, 2));
        }).thenIdle(20).thenExecute(() -> {
            CraftingJob job = ((CraftingProcessorBlockEntity) helper.getBlockEntity(PROCESSOR)).job();
            helper.assertTrue(chest.countItem(Items.IRON_ORE) == 2, "deux minerais dans le coffre : " + chest.countItem(Items.IRON_ORE));
            helper.assertTrue(job.memory().isEmpty(), "la memoire est vide : " + job.memory().view());
        }).thenSucceed();
    }

    /**
     * Le mode bloquant regarde les entrees de TOUS les motifs du fournisseur : deux motifs A (minerai -> fer brut) et B (charbon ->
     * diamant), et une machine qui garde du charbon, entree de B seulement. L'envoi d'une operation de A est refuse, et celui de B aussi
     * (la machine n'est pas vide de ce que le fournisseur lui donne) ; avec le coffre vide ou sans le mode bloquant, tout est pret.
     */
    @GameTest(template = "empty5")
    public static void blockingModeWatchesTheInputsOfEveryPattern(GameTestHelper helper) {
        ProcessingPattern a = oneOreToRawIron();
        ProcessingPattern b = new ProcessingPattern(List.of(entry(Items.COAL, 1)), List.of(entry(Items.DIAMOND, 1)));
        PatternProviderBlockEntity provider = provider(helper, PROVIDER_B, Direction.EAST, processingStack(a), processingStack(b));
        provider.setBlocking(true);
        ChestBlockEntity chest = chestInFrontOfB(helper);
        helper.assertTrue(provider.readiness(a) == Readiness.READY, "coffre vide : A est pret : " + provider.readiness(a));
        chest.setItem(0, new ItemStack(Items.COAL));
        helper.assertTrue(provider.readiness(a) == Readiness.REFUSED, "du charbon (entree de B) dans la machine : A est refuse : " + provider.readiness(a));
        helper.assertTrue(provider.readiness(b) == Readiness.REFUSED, "et B aussi : " + provider.readiness(b));
        chest.clearContent();
        chest.setItem(0, new ItemStack(Items.IRON_ORE));
        helper.assertTrue(provider.readiness(b) == Readiness.REFUSED, "du minerai (entree de A) dans la machine : B est refuse : " + provider.readiness(b));
        chest.clearContent();
        helper.assertTrue(provider.readiness(b) == Readiness.READY, "le coffre est vide : B est pret : " + provider.readiness(b));
        chest.setItem(0, new ItemStack(Items.COAL));
        provider.setBlocking(false);
        helper.assertTrue(provider.readiness(a) == Readiness.READY, "sans le mode bloquant, A part malgre le charbon : " + provider.readiness(a));
        helper.succeed();
    }

    /**
     * Apres un envoi, le fournisseur reste pret tant que la machine a de la place, jusqu'a {@value PatternProviderBlockEntity#MAX_OPS_PER_TICK}
     * envois dans le meme tick : il est alors occupe, et de nouveau pret au tick suivant. Avant ce changement, il etait occupe des le premier envoi.
     */
    @GameTest(template = "empty5")
    public static void operationsPerTickAreCapped(GameTestHelper helper) {
        ProcessingPattern pattern = oreAndCoalToRawIron();
        PatternProviderBlockEntity provider = networkWithProviderB(helper, pattern);
        ChestBlockEntity chest = chestInFrontOfB(helper);
        int max = PatternProviderBlockEntity.MAX_OPS_PER_TICK;
        for (int i = 1; i <= max; i++) {
            helper.assertTrue(provider.readiness(pattern) == Readiness.READY, "pret avant l'envoi " + i + " : " + provider.readiness(pattern));
            helper.assertTrue(provider.run(pattern).isEmpty(), "l'envoi " + i + " est entre en entier dans le coffre");
        }
        helper.assertTrue(chest.countItem(Items.IRON_ORE) == 2 * max && chest.countItem(Items.COAL) == max,
                "le coffre a recu toutes les entrees : " + chest.countItem(Items.IRON_ORE) + " minerais, " + chest.countItem(Items.COAL) + " charbons");
        helper.assertTrue(provider.readiness(pattern) == Readiness.BUSY, "occupe apres " + max + " envois au meme tick : " + provider.readiness(pattern));
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(provider.readiness(pattern) == Readiness.READY, "pret au tick suivant : " + provider.readiness(pattern));
            helper.succeed();
        });
    }

    // --- Retour des sorties : tirage par le fournisseur, ou ejection poussee par la machine ---

    /** Ce que la memoire de la tache de cette unite contient de cet objet. */
    private static long held(StubCpu cpu, Item item) {
        return cpu.job().memory().get(key(item));
    }

    /** Le lecteur du reseau recoit un disque de liquides (64 seaux) : sans lui, le reseau ne range aucun liquide. */
    static void fluidDisk(GameTestHelper helper) {
        DiskDriveBlockEntity drive = helper.getBlockEntity(StorageGameTests.DRIVE);
        drive.disks().setStackInSlot(2, new ItemStack(PikoItems.FLUID_DISK_64.get()));
    }

    /** La poignee d'objets du fournisseur B vue du dehors, par le monde, comme un entonnoir ou un tuyau la verrait. */
    private static IItemHandler providerItems(GameTestHelper helper, @Nullable Direction side) {
        IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(PROVIDER_B), side);
        helper.assertTrue(items != null, "le fournisseur offre une poignee d'objets sur la face " + side);
        return items;
    }

    private static IFluidHandler providerFluids(GameTestHelper helper, @Nullable Direction side) {
        IFluidHandler fluids = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(PROVIDER_B), side);
        helper.assertTrue(fluids != null, "le fournisseur offre une poignee de liquides sur la face " + side);
        return fluids;
    }

    /** Aucune pile dans aucune case : la machine (ou le coffre) est vide. */
    private static boolean isEmpty(IItemHandler items) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Un broyeur puis un four electrique, chacun derriere son fournisseur : A (en haut) sert le broyeur, B (a l'est) le four. Le motif
     * du broyeur fait {minerai 1} -> {poudre 2}, celui du four {poudre 1} -> {lingot 1}. Avec 1 minerai en stock, on demande 2 lingots :
     * la tache envoie le minerai, tire les poudres, les envoie au four deux fois, tire les lingots, et finit. Rien ne reste dans les
     * machines ni au sol ; les poudres, intermediaires, ont toutes ete consommees.
     */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void chainCrusherThenFurnace(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        Item dust = PikoItems.IRON_DUST.get();
        provider(helper, PROVIDER_A, Direction.UP, processingStack(new ProcessingPattern(List.of(entry(Items.IRON_ORE, 1)), List.of(entry(dust, 2)))));
        provider(helper, PROVIDER_B, Direction.EAST, processingStack(new ProcessingPattern(List.of(entry(dust, 1)), List.of(entry(Items.IRON_INGOT, 1)))));
        helper.setBlock(new BlockPos(1, 3, 1), PikoBlocks.CRUSHER.get());
        helper.setBlock(MACHINE_B, PikoBlocks.ELECTRIC_FURNACE.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(new BlockPos(1, 3, 1));
        ProcessingMachineBlockEntity furnace = helper.getBlockEntity(MACHINE_B);
        crusher.getEnergy().setStored(20_000);
        furnace.getEnergy().setStored(20_000);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.insert(new ItemStack(Items.IRON_ORE), false).isEmpty(), "1 minerai en stock");
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(Items.IRON_INGOT), 2, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
            helper.assertTrue(processor.job() != null, "le processeur porte la tache");
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle(), "la tache n'est pas finie")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.IRON_INGOT) == 2, "2 lingots ranges : " + StorageGameTests.stock(network, Items.IRON_INGOT));
            helper.assertTrue(StorageGameTests.stock(network, dust) == 0, "aucune poudre de reste : " + StorageGameTests.stock(network, dust));
            helper.assertTrue(StorageGameTests.stock(network, Items.IRON_ORE) == 0, "le minerai est parti");
            helper.assertTrue(isEmpty(crusher.guiItems()), "le broyeur est vide");
            helper.assertTrue(isEmpty(furnace.guiItems()), "le four est vide");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Un motif {minerai} -> {fer brut, gravier}, le gravier etant une sortie « a chance » qui ne tombe pas. Le coffre rend le fer brut
     * seulement : la tache a sa cible, plus rien a lancer, elle se termine malgre le gravier encore attendu (comme AE2). Le fer brut est
     * au stockage, l'unite est libre. Le gravier qui arrive plus tard, par la poignee du fournisseur, n'est plus intercepte : il va au
     * stockage, et rien ne tombe au sol.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void taskFinishesWithoutItsChanceOutput(GameTestHelper helper) {
        networkWithProviderB(helper, new ProcessingPattern(List.of(entry(Items.IRON_ORE, 1)),
                List.of(entry(Items.RAW_IRON, 1), entry(Items.GRAVEL, 1))));
        ChestBlockEntity chest = chestInFrontOfB(helper);
        CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            CraftingJob job = launchRawIron(helper, 1, new ItemStack(Items.IRON_ORE));
            helper.assertTrue(job.steps().size() == 1, "une operation a lancer : " + job.steps());
        }).thenWaitUntil(() -> helper.assertTrue(chest.countItem(Items.IRON_ORE) == 1, "le minerai n'est pas parti dans le coffre")).thenExecute(() -> {
            CraftingJob job = processor.job();
            helper.assertTrue(job.awaited().equals(Map.of(key(Items.RAW_IRON), 1L, key(Items.GRAVEL), 1L)), "le fer brut et le gravier sont attendus : " + job.awaited());
            chest.clearContent();
            chest.setItem(0, new ItemStack(Items.RAW_IRON)); // la machine a fini : elle rend le fer brut, jamais le gravier
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle(), "la tache n'est pas finie")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(StorageGameTests.stock(network, Items.RAW_IRON) == 1, "le fer brut est au stockage : " + StorageGameTests.stock(network, Items.RAW_IRON));
            helper.assertTrue(StorageGameTests.stock(network, Items.GRAVEL) == 0, "le gravier n'est jamais venu");
            helper.assertTrue(chest.isEmpty(), "le coffre est vide");
            helper.assertTrue(providerItems(helper, null).insertItem(0, new ItemStack(Items.GRAVEL), false).isEmpty(), "le gravier arrive en retard : le reseau le prend");
            helper.assertTrue(StorageGameTests.stock(network, Items.GRAVEL) == 1, "il va au stockage : " + StorageGameTests.stock(network, Items.GRAVEL));
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * B tire d'un coffre de 3 fers bruts ce qu'une tache attend, soit 2. Le troisieme reste dans le coffre ; rien ne va au stockage ni
     * au sol, et plus rien ne bouge ensuite, la tache n'attendant plus rien.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void pullReturnsAwaitedOutputs(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        provider(helper, PROVIDER_B, Direction.EAST, processingStack(oreToRawIron()));
        ChestBlockEntity chest = chestInFrontOfB(helper);
        chest.setItem(0, new ItemStack(Items.RAW_IRON, 3));
        StubCpu cpu = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), Items.RAW_IRON, 2);
        registerUntilEnd(helper, cpu);
        Runnable settled = () -> {
            helper.assertTrue(held(cpu, Items.RAW_IRON) == 2, "la memoire de la tache a 2 fers bruts : " + held(cpu, Items.RAW_IRON));
            helper.assertTrue(chest.countItem(Items.RAW_IRON) == 1, "1 fer brut reste dans le coffre : " + chest.countItem(Items.RAW_IRON));
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.RAW_IRON) == 0, "rien au stockage");
            helper.assertTrue(cpu.job().awaited().isEmpty(), "la tache n'attend plus rien : " + cpu.job().awaited());
            helper.assertEntityNotPresent(EntityType.ITEM);
        };
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(held(cpu, Items.RAW_IRON) == 2, "la tache n'a pas ses 2 fers bruts : " + held(cpu, Items.RAW_IRON)))
                .thenExecute(settled).thenIdle(30).thenExecute(settled).thenSucceed();
    }

    /**
     * Un passage tire au plus 16 objets par cle : le coffre a 40 fers bruts, la tache en attend 30. Le premier passage en prend 16 pile,
     * le second les 14 autres, et le suivant ne prend rien (plus rien d'attendu). Il reste 10 dans le coffre.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void pullIsBoundedPerPass(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        provider(helper, PROVIDER_B, Direction.EAST, processingStack(oreToRawIron()));
        ChestBlockEntity chest = chestInFrontOfB(helper);
        chest.setItem(0, new ItemStack(Items.RAW_IRON, 40));
        StubCpu cpu = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), Items.RAW_IRON, 30);
        registerUntilEnd(helper, cpu);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(held(cpu, Items.RAW_IRON) > 0, "rien n'est encore tire")).thenExecute(() -> {
            helper.assertTrue(held(cpu, Items.RAW_IRON) == PatternProviderBlockEntity.PULL_ITEMS,
                    "le premier passage prend 16 objets : " + held(cpu, Items.RAW_IRON));
            helper.assertTrue(chest.countItem(Items.RAW_IRON) == 24, "24 restent dans le coffre : " + chest.countItem(Items.RAW_IRON));
        }).thenWaitUntil(() -> helper.assertTrue(held(cpu, Items.RAW_IRON) == 30, "la tache n'a pas ses 30 fers bruts : " + held(cpu, Items.RAW_IRON)))
                .thenIdle(30).thenExecute(() -> {
                    helper.assertTrue(held(cpu, Items.RAW_IRON) == 30 && chest.countItem(Items.RAW_IRON) == 10,
                            "30 en memoire, 10 dans le coffre : " + held(cpu, Items.RAW_IRON) + " " + chest.countItem(Items.RAW_IRON));
                    helper.assertTrue(StorageGameTests.stock(live(helper), Items.RAW_IRON) == 0, "rien au stockage");
                    helper.assertEntityNotPresent(EntityType.ITEM);
                }).thenSucceed();
    }

    /**
     * Quatre motifs, quatre sorties attendues par quatre taches : un passage ne tire que 3 cles, dans l'ordre des motifs. Le quatrieme
     * produit attend le passage suivant.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void pullTakesAtMostThreeKeysPerPass(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        Item[] outputs = {Items.RAW_IRON, Items.RAW_GOLD, Items.RAW_COPPER, Items.DIAMOND};
        ItemStack[] patterns = new ItemStack[outputs.length];
        StubCpu[] cpus = new StubCpu[outputs.length];
        for (int i = 0; i < outputs.length; i++) {
            patterns[i] = processingStack(new ProcessingPattern(List.of(entry(Items.COAL, 1)), List.of(entry(outputs[i], 1))));
            cpus[i] = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), outputs[i], 1);
        }
        provider(helper, PROVIDER_B, Direction.EAST, patterns);
        ChestBlockEntity chest = chestInFrontOfB(helper);
        for (int i = 0; i < outputs.length; i++) {
            chest.setItem(i, new ItemStack(outputs[i]));
        }
        registerUntilEnd(helper, cpus);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(held(cpus[0], outputs[0]) > 0, "rien n'est encore tire")).thenExecute(() -> {
            helper.assertTrue(held(cpus[0], outputs[0]) == 1 && held(cpus[1], outputs[1]) == 1 && held(cpus[2], outputs[2]) == 1,
                    "les trois premieres cles sont tirees");
            helper.assertTrue(held(cpus[3], outputs[3]) == 0 && chest.countItem(outputs[3]) == 1, "la quatrieme attend le passage suivant");
        }).thenWaitUntil(() -> helper.assertTrue(held(cpus[3], outputs[3]) == 1, "la quatrieme cle n'est pas encore tiree")).thenExecute(() -> {
            helper.assertTrue(chest.isEmpty(), "le coffre est vide");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Quatre motifs, quatre sorties attendues par quatre taches, mais le coffre ne contient que la quatrieme : elle est tiree des le
     * premier passage. Les trois premieres cles attendues, que cette machine n'a pas, ne comptent pas dans les trois cles d'un passage
     * (sinon la quatrieme ne serait jamais tiree, et la tache qui l'attend ne finirait jamais).
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void pullSkipsKeysTheMachineDoesNotHold(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        Item[] outputs = {Items.RAW_IRON, Items.RAW_GOLD, Items.RAW_COPPER, Items.DIAMOND};
        ItemStack[] patterns = new ItemStack[outputs.length];
        StubCpu[] cpus = new StubCpu[outputs.length];
        for (int i = 0; i < outputs.length; i++) {
            patterns[i] = processingStack(new ProcessingPattern(List.of(entry(Items.COAL, 1)), List.of(entry(outputs[i], 1))));
            cpus[i] = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), outputs[i], 1);
        }
        provider(helper, PROVIDER_B, Direction.EAST, patterns);
        ChestBlockEntity chest = chestInFrontOfB(helper);
        chest.setItem(0, new ItemStack(Items.DIAMOND));
        registerUntilEnd(helper, cpus);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(held(cpus[3], Items.DIAMOND) == 1, "le diamant, seul dans le coffre, n'est pas tire : " + held(cpus[3], Items.DIAMOND)))
                .thenExecute(() -> {
                    helper.assertTrue(chest.isEmpty(), "le coffre est vide");
                    helper.assertTrue(held(cpus[0], Items.RAW_IRON) == 0 && held(cpus[1], Items.RAW_GOLD) == 0 && held(cpus[2], Items.RAW_COPPER) == 0,
                            "les autres taches n'ont rien : elles attendent toujours");
                    helper.assertTrue(StorageGameTests.stock(live(helper), Items.DIAMOND) == 0, "rien au stockage");
                    helper.assertEntityNotPresent(EntityType.ITEM);
                }).thenSucceed();
    }

    /**
     * Quatre motifs, quatre sorties attendues, et la machine montre les trois premieres... dans ses cases d'entree, d'ou la poignee
     * d'automatisme ne laisse rien sortir (un assembleur de circuits a trois entrees : un four vu de cote est le meme cas). Seule la quatrieme, dans sa
     * sortie, peut etre tiree. Une cle que la machine garde ne compte pas dans les trois d'un passage : sinon la quatrieme ne serait jamais
     * tiree, et la tache qui l'attend ne finirait jamais. Les trois entrees restent en place.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void pullSkipsKeysTheMachineKeeps(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        Item[] outputs = {Items.RAW_IRON, Items.RAW_GOLD, Items.RAW_COPPER, Items.DIAMOND};
        ItemStack[] patterns = new ItemStack[outputs.length];
        StubCpu[] cpus = new StubCpu[outputs.length];
        for (int i = 0; i < outputs.length; i++) {
            patterns[i] = processingStack(new ProcessingPattern(List.of(entry(Items.COAL, 1)), List.of(entry(outputs[i], 1))));
            cpus[i] = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), outputs[i], 1);
        }
        provider(helper, PROVIDER_B, Direction.EAST, patterns);
        helper.setBlock(MACHINE_B, PikoBlocks.CIRCUIT_ASSEMBLER.get());
        ProcessingMachineBlockEntity machine = helper.getBlockEntity(MACHINE_B);
        for (int i = 0; i < 3; i++) {
            machine.guiItems().setStackInSlot(i, new ItemStack(outputs[i])); // les entrees sont les cases 0 a 2
        }
        int output = machine.kind().outputSlot();
        machine.guiItems().setStackInSlot(output, new ItemStack(Items.DIAMOND));
        registerUntilEnd(helper, cpus);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(held(cpus[3], Items.DIAMOND) == 1,
                        "le diamant de la sortie n'est pas tire : " + held(cpus[3], Items.DIAMOND)))
                .thenExecute(() -> {
                    helper.assertTrue(machine.guiItems().getStackInSlot(output).isEmpty(), "la sortie est vide");
                    for (int i = 0; i < 3; i++) {
                        helper.assertTrue(machine.guiItems().getStackInSlot(i).is(outputs[i]) && held(cpus[i], outputs[i]) == 0,
                                "l'entree " + i + " reste en place, sa tache attend toujours");
                    }
                    helper.assertTrue(StorageGameTests.stock(live(helper), Items.DIAMOND) == 0, "rien au stockage");
                    helper.assertEntityNotPresent(EntityType.ITEM);
                }).thenSucceed();
    }

    /**
     * Meme regle pour un liquide : trois sorties d'objets attendues (que le reservoir n'a pas, il n'a pas de poignee d'objets) puis de
     * l'eau, que le reservoir contient : l'eau est tiree des le premier passage.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void pullSkipsKeysATankDoesNotHold(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        Item[] outputs = {Items.RAW_IRON, Items.RAW_GOLD, Items.RAW_COPPER};
        List<ItemStack> patterns = new ArrayList<>();
        List<StubCpu> cpus = new ArrayList<>();
        for (Item output : outputs) {
            patterns.add(processingStack(new ProcessingPattern(List.of(entry(Items.COAL, 1)), List.of(entry(output, 1)))));
            cpus.add(StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), output, 1));
        }
        patterns.add(processingStack(coalToWater()));
        StubCpu water = StubCpu.awaitingFluid(helper.absolutePos(StorageGameTests.DRIVE), Fluids.WATER, 500);
        cpus.add(water);
        provider(helper, PROVIDER_B, Direction.EAST, patterns.toArray(new ItemStack[0]));
        helper.setBlock(MACHINE_B, PikoBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(MACHINE_B);
        tank.tank().fill(new FluidStack(Fluids.WATER, 800), IFluidHandler.FluidAction.EXECUTE);
        CraftKey waterKey = CraftKey.of(new FluidStack(Fluids.WATER, 1));
        registerUntilEnd(helper, cpus.toArray(new StubCpu[0]));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(water.job().memory().get(waterKey) == 500, "l'eau n'est pas tiree : " + water.job().memory().get(waterKey)))
                .thenExecute(() -> {
                    helper.assertTrue(tank.tank().getFluidAmount() == 300, "300 mB restent dans le reservoir : " + tank.tank().getFluidAmount());
                    helper.assertEntityNotPresent(EntityType.ITEM);
                }).thenSucceed();
    }

    /**
     * Une sortie liquide est tiree comme un objet : un reservoir de 800 mB d'eau devant B, un motif dont l'eau est une sortie, une
     * tache qui en attend 500. La tache a 500 mB, le reservoir 300, et rien n'est range dans les disques.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void pullReturnsFluidOutputs(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        provider(helper, PROVIDER_B, Direction.EAST, processingStack(coalToWater()));
        helper.setBlock(MACHINE_B, PikoBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(MACHINE_B);
        tank.tank().fill(new FluidStack(Fluids.WATER, 800), IFluidHandler.FluidAction.EXECUTE);
        StubCpu cpu = StubCpu.awaitingFluid(helper.absolutePos(StorageGameTests.DRIVE), Fluids.WATER, 500);
        CraftKey water = CraftKey.of(new FluidStack(Fluids.WATER, 1));
        registerUntilEnd(helper, cpu);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(cpu.job().memory().get(water) == 500, "la tache n'a pas ses 500 mB : " + cpu.job().memory().get(water)))
                .thenIdle(20).thenExecute(() -> {
                    helper.assertTrue(cpu.job().memory().get(water) == 500, "500 mB en memoire : " + cpu.job().memory().get(water));
                    helper.assertTrue(tank.tank().getFluidAmount() == 300, "300 mB restent dans le reservoir : " + tank.tank().getFluidAmount());
                    helper.assertTrue(live(helper).fluidAmount(new FluidStack(Fluids.WATER, 1)) == 0, "rien dans les disques de liquides");
                }).thenSucceed();
    }

    /**
     * Un broyeur avec l'amelioration d'ejection, a cote d'un fournisseur SANS motif tourne ailleurs : le fournisseur ne tire donc rien.
     * C'est le broyeur qui pousse ses 2 poudres dans la poignee du fournisseur, qui les transmet au reseau ; la tache qui les attend
     * les intercepte. La sortie du broyeur est vide et rien ne va au stockage.
     */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void ejectionReturnsOutputs(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        PatternProviderBlockEntity provider = provider(helper, PROVIDER_B, Direction.NORTH);
        helper.assertTrue(provider.heldPatterns().isEmpty(), "le fournisseur n'a aucun motif");
        helper.setBlock(MACHINE_B, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(MACHINE_B);
        crusher.getEnergy().setStored(crusher.getEnergy().getMaxEnergyStored());
        crusher.guiItems().setStackInSlot(0, new ItemStack(Items.IRON_ORE));
        crusher.guiItems().setStackInSlot(crusher.kind().ejectSlot(), new ItemStack(PikoItems.EJECT_UPGRADE.get()));
        Item dust = PikoItems.IRON_DUST.get();
        StubCpu cpu = StubCpu.awaiting(helper.absolutePos(StorageGameTests.DRIVE), dust, 2);
        registerUntilEnd(helper, cpu);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(held(cpu, dust) == 2, "la tache n'a pas ses 2 poudres : " + held(cpu, dust))).thenExecute(() -> {
            helper.assertTrue(crusher.guiItems().getStackInSlot(crusher.kind().outputSlot()).isEmpty(), "la sortie du broyeur est vide");
            helper.assertTrue(cpu.job().awaited().isEmpty(), "la tache n'attend plus rien : " + cpu.job().awaited());
            helper.assertTrue(StorageGameTests.stock(live(helper), dust) == 0, "rien au stockage");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Le fournisseur ne tire que ce qui est attendu et que le reseau peut prendre. Sans tache qui attend ce fer brut (une autre tache
     * attend des diamants), le coffre de 5 ne bouge pas en 30 ticks. Puis une tache attend 2 fers bruts, mais le reseau est hors
     * ligne : rien ne part non plus (le coffre garde ses 5, la memoire reste vide, rien ne tombe). Le courant revenu, les 2 partent.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void pullLeavesWhatCannotBeRouted(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        provider(helper, PROVIDER_B, Direction.EAST, processingStack(oreToRawIron()));
        ChestBlockEntity chest = chestInFrontOfB(helper);
        chest.setItem(0, new ItemStack(Items.RAW_IRON, 5));
        BlockPos drive = helper.absolutePos(StorageGameTests.DRIVE);
        StubCpu diamonds = StubCpu.awaiting(drive, Items.DIAMOND, 2);
        StubCpu ironLater = StubCpu.idle(drive);
        registerUntilEnd(helper, diamonds, ironLater);
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenIdle(30).thenExecute(() -> {
            helper.assertTrue(chest.countItem(Items.RAW_IRON) == 5, "personne n'attend de fer brut : le coffre garde ses 5 : " + chest.countItem(Items.RAW_IRON));
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.RAW_IRON) == 0, "rien au stockage");
            helper.assertEntityNotPresent(EntityType.ITEM);
            ironLater.start(StubCpu.awaiting(drive, Items.RAW_IRON, 2).job());
            controller.getEnergy().setStored(0);
        }).thenWaitUntil(() -> helper.assertFalse(live(helper).isActive(), "le reseau est encore en ligne")).thenIdle(30).thenExecute(() -> {
            helper.assertTrue(chest.countItem(Items.RAW_IRON) == 5, "hors ligne, le coffre garde ses 5 : " + chest.countItem(Items.RAW_IRON));
            helper.assertTrue(ironLater.job().memory().isEmpty(), "hors ligne, la memoire est vide : " + ironLater.job().memory().view());
            helper.assertTrue(ironLater.job().awaited().get(key(Items.RAW_IRON)) == 2, "la tache attend toujours ses 2 fers bruts");
            helper.assertEntityNotPresent(EntityType.ITEM);
            controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        }).thenWaitUntil(() -> helper.assertTrue(held(ironLater, Items.RAW_IRON) == 2, "le courant est revenu, la tache n'a pas encore ses 2 fers bruts")).thenExecute(() -> {
            helper.assertTrue(chest.countItem(Items.RAW_IRON) == 3, "3 fers bruts restent dans le coffre : " + chest.countItem(Items.RAW_IRON));
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Ce que le fournisseur offre aux entonnoirs, tuyaux et ejections, sur toutes les faces : une case toujours vide, dont on ne retire
     * rien. Une insertion n'est acceptee que si le reseau la range tout de suite : sans place (disques retires) ou hors ligne, la pile
     * entiere est rendue ; avec des disques, elle entre. Meme regle pour un liquide : sans disque de liquides, 0 ; avec, tout entre.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void providerRefusesInsertionWhenNetworkFull(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        provider(helper, PROVIDER_B, Direction.EAST);
        StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
        List<ItemStack> disks = new ArrayList<>();
        FluidStack water = new FluidStack(Fluids.WATER, 1_000);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            for (Direction side : Direction.values()) {
                providerItems(helper, side);
                providerFluids(helper, side);
            }
            providerItems(helper, null);
            providerFluids(helper, null);
            IItemHandler items = providerItems(helper, Direction.WEST);
            IFluidHandler fluids = providerFluids(helper, Direction.WEST);
            helper.assertTrue(items.getSlots() == 1 && items.getStackInSlot(0).isEmpty(), "une seule case, vide");
            helper.assertTrue(fluids.getTanks() == 1 && fluids.getFluidInTank(0).isEmpty(), "un seul reservoir, vide");
            disks.addAll(removeDisks(helper));
            helper.assertFalse(items.isItemValid(0, new ItemStack(Items.DIRT)), "sans disque, la terre n'est pas valide");
            helper.assertTrue(items.insertItem(0, new ItemStack(Items.DIRT, 4), true).getCount() == 4, "simulation : 4 terres rendues");
            helper.assertTrue(items.insertItem(0, new ItemStack(Items.DIRT, 4), false).getCount() == 4, "sans disque, les 4 terres sont rendues");
            helper.assertTrue(items.extractItem(0, 64, false).isEmpty(), "rien ne sort de la case");
            helper.assertTrue(fluids.fill(water.copy(), IFluidHandler.FluidAction.EXECUTE) == 0, "sans disque de liquides, 0 mB");
            putDisksBack(helper, disks);
        }).thenExecute(() -> {
            IItemHandler items = providerItems(helper, Direction.WEST);
            IFluidHandler fluids = providerFluids(helper, Direction.WEST);
            helper.assertTrue(items.isItemValid(0, new ItemStack(Items.DIRT)), "avec les disques, la terre est valide");
            helper.assertTrue(items.insertItem(0, new ItemStack(Items.DIRT, 4), true).isEmpty(), "simulation : tout entre");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.DIRT) == 0, "la simulation ne range rien");
            helper.assertTrue(items.insertItem(0, new ItemStack(Items.DIRT, 4), false).isEmpty(), "les 4 terres entrent");
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.DIRT) == 4, "4 terres au stockage : " + StorageGameTests.stock(live(helper), Items.DIRT));
            helper.assertTrue(items.extractItem(0, 64, false).isEmpty() && items.getStackInSlot(0).isEmpty(), "la case reste vide, rien n'en sort");
            helper.assertTrue(fluids.fill(water.copy(), IFluidHandler.FluidAction.EXECUTE) == 0, "toujours pas de disque de liquides : 0 mB");
            fluidDisk(helper);
            helper.assertTrue(fluids.fill(water.copy(), IFluidHandler.FluidAction.SIMULATE) == 1_000, "avec un disque, la simulation accepte 1 000 mB");
            helper.assertTrue(fluids.fill(water.copy(), IFluidHandler.FluidAction.EXECUTE) == 1_000, "1 000 mB entrent");
            helper.assertTrue(live(helper).fluidAmount(water) == 1_000, "1 000 mB au stockage : " + live(helper).fluidAmount(water));
            helper.assertTrue(fluids.drain(1_000, IFluidHandler.FluidAction.EXECUTE).isEmpty()
                    && fluids.drain(water.copy(), IFluidHandler.FluidAction.EXECUTE).isEmpty(), "rien ne sort du reservoir");
            controller.getEnergy().setStored(0);
        }).thenWaitUntil(() -> helper.assertFalse(live(helper).isActive(), "le reseau est encore en ligne")).thenExecute(() -> {
            IItemHandler items = providerItems(helper, Direction.WEST);
            IFluidHandler fluids = providerFluids(helper, Direction.WEST);
            helper.assertFalse(items.isItemValid(0, new ItemStack(Items.DIRT)), "hors ligne, la terre n'est pas valide");
            helper.assertTrue(items.insertItem(0, new ItemStack(Items.DIRT, 4), false).getCount() == 4, "hors ligne, les 4 terres sont rendues");
            helper.assertTrue(fluids.fill(water.copy(), IFluidHandler.FluidAction.EXECUTE) == 0, "hors ligne, 0 mB");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Un reseau qui promet de prendre ce qu'on lui tire, puis le refuse a l'execution (l'etat a change entre la simulation et le
     * versement). Le broyeur a 2 poudres dans sa sortie, qui refuse toute insertion, et la poudre n'est l'ingredient d'aucune de ses
     * recettes : elle ne peut donc pas y retourner. Rien ne se perd pour autant : les 2 poudres tombent a la position du fournisseur.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void pullSpillsWhatNeitherNetworkNorMachineTakes(GameTestHelper helper) {
        Item dust = PikoItems.IRON_DUST.get();
        PatternProviderBlockEntity provider = provider(helper, PROVIDER_B, Direction.EAST,
                processingStack(new ProcessingPattern(List.of(entry(Items.IRON_ORE, 1)), List.of(entry(dust, 2)))));
        helper.setBlock(MACHINE_B, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(MACHINE_B);
        crusher.guiItems().setStackInSlot(crusher.kind().outputSlot(), new ItemStack(dust, 2));
        StorageNetwork lying = new StorageNetwork() {
            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public ItemStack insert(ItemStack stack, boolean simulate) {
                return simulate ? ItemStack.EMPTY : stack; // promet en simulation, refuse en vrai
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
            public Map<CraftKey, Long> awaited() {
                return Map.of(key(dust), 2L);
            }
        };
        provider.pullAwaited(lying);
        helper.assertTrue(crusher.guiItems().getStackInSlot(crusher.kind().outputSlot()).isEmpty(), "les poudres sont sorties du broyeur");
        int onTheGround = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds(), e -> e.getItem().is(dust))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        helper.assertTrue(onTheGround == 2, "les 2 poudres sont tombees, rien n'est perdu : " + onTheGround);
        helper.succeed();
    }

    /**
     * Les attendus du reseau sont la somme de ceux des taches que l'interception servirait : deux taches de diamants s'additionnent, une
     * tache d'un autre reseau, une unite sans tache et une tache arretee ne comptent pas. Un liquide s'y compte en mB, et ce qu'une
     * tache recoit en sort.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void networkSumsTheAwaitedOfItsTasks(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        BlockPos inside = helper.absolutePos(StorageGameTests.DRIVE);
        StubCpu diamonds = StubCpu.awaiting(inside, Items.DIAMOND, 3);
        StubCpu moreDiamonds = StubCpu.awaiting(inside, Items.DIAMOND, 2);
        StubCpu emeralds = StubCpu.awaiting(helper.absolutePos(StorageGameTests.CONTROLLER), Items.EMERALD, 4);
        StubCpu water = StubCpu.awaitingFluid(inside, Fluids.WATER, 500);
        StubCpu elsewhere = StubCpu.awaiting(helper.absolutePos(new BlockPos(8, 1, 1)), Items.GOLD_INGOT, 9);
        StubCpu idle = StubCpu.idle(inside);
        StubCpu stopped = StubCpu.awaiting(inside, Items.COAL, 5);
        stopped.cancel(null);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(live(helper).awaited().isEmpty(), "sans tache inscrite, rien n'est attendu : " + live(helper).awaited());
            withRegistered(helper, () -> {
                StorageNetwork network = live(helper);
                helper.assertTrue(CraftingJobs.hasBusyUnit(helper.getLevel()), "une unite a une tache");
                Map<CraftKey, Long> expected = Map.of(key(Items.DIAMOND), 5L, key(Items.EMERALD), 4L, CraftKey.of(new FluidStack(Fluids.WATER, 1)), 500L);
                helper.assertTrue(network.awaited().equals(expected), "somme des taches du reseau : " + network.awaited());
                helper.assertTrue(network.insert(new ItemStack(Items.DIAMOND, 4), false).isEmpty(), "4 diamants entrent");
                helper.assertTrue(network.awaited().get(key(Items.DIAMOND)) == 1L, "ce que les taches ont recu n'est plus attendu : " + network.awaited());
            }, diamonds, moreDiamonds, emeralds, water, elsewhere, idle, stopped);
        }).thenSucceed();
    }

    /** Un menu de cette machine, ouvert par ce joueur : par lui passent les boutons que le serveur recoit. */
    private static MachineMenu menuOf(ServerPlayer player, MachineGuiHost host) {
        return new MachineMenu(1, player.getInventory(), host);
    }

    /** Le paquet de bouton de menu, tel que le serveur le traite : vrai si le bouton existe pour cette machine. */
    private static boolean menuButton(MachineMenu menu, ServerPlayer player, int id) {
        return menu.clickMenuButton(player, id);
    }

    /** Ce que l'ecran lit des valeurs, une fois passees par les deux fois 16 bits du reseau (une priorite negative comprise). */
    private static SyncedInts overTheWire(MachineGuiHost host) {
        SyncedInts server = SyncedInts.server(host);
        SyncedInts client = SyncedInts.client();
        for (int i = 0; i < server.getCount(); i++) {
            client.set(i, server.get(i));
        }
        return client;
    }

    /**
     * Les boutons de priorite du fournisseur : douze pas de 10 vers le haut s'arretent a 99, trente vers le bas a -99, un pas de 1
     * bouge d'un cran. Un identifiant inconnu est ignore et ne change rien. Le mode bloquant se bascule. Le tout survit a une
     * sauvegarde complete du bloc, et ce que l'ecran lit traverse le reseau (priorite negative comprise).
     */
    @GameTest(template = "empty5")
    public static void priorityButtonsClampAndSave(GameTestHelper helper) {
        PatternProviderBlockEntity provider = provider(helper, PROVIDER_B, Direction.EAST, processingStack(oreToRawIron()),
                StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS)));
        ServerPlayer player = fakePlayer(helper, "piko_reglages_fournisseur", GameType.SURVIVAL);
        MachineMenu menu = menuOf(player, provider);
        for (int i = 0; i < 12; i++) {
            helper.assertTrue(menuButton(menu, player, HolderSettings.PRIORITY_UP_10), "+10 est un bouton du fournisseur");
        }
        helper.assertTrue(provider.patternPriority() == 99, "12 x +10 s'arretent a 99 : " + provider.patternPriority());
        for (int i = 0; i < 30; i++) {
            helper.assertTrue(menuButton(menu, player, HolderSettings.PRIORITY_DOWN_10), "-10 est un bouton du fournisseur");
        }
        helper.assertTrue(provider.patternPriority() == -99, "30 x -10 s'arretent a -99 : " + provider.patternPriority());
        helper.assertTrue(menuButton(menu, player, HolderSettings.PRIORITY_UP), "+1");
        helper.assertTrue(provider.patternPriority() == -98, "+1 : " + provider.patternPriority());
        helper.assertTrue(menuButton(menu, player, HolderSettings.PRIORITY_DOWN), "-1");
        helper.assertTrue(provider.patternPriority() == -99, "-1 : " + provider.patternPriority());

        // le 5 est le bouton du terminal d'acces, le 6 celui de la face : le premier numero inconnu est le 7
        for (int unknown : new int[] {99, -1, 7, 1000, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            helper.assertFalse(menuButton(menu, player, unknown), "un identifiant inconnu est ignore : " + unknown);
        }
        helper.assertTrue(provider.patternPriority() == -99 && !provider.blocking(), "rien n'a change");

        helper.assertTrue(menuButton(menu, player, HolderSettings.TOGGLE_BLOCKING), "le fournisseur a un mode bloquant");
        helper.assertTrue(provider.blocking(), "bascule : bloquant");
        helper.assertTrue(menuButton(menu, player, HolderSettings.TOGGLE_BLOCKING) && !provider.blocking(), "bascule : coupe");
        helper.assertTrue(menuButton(menu, player, HolderSettings.TOGGLE_BLOCKING) && provider.blocking(), "bascule : bloquant");

        helper.assertTrue(menu.value(GuiValue.PRIORITY) == -99 && menu.value(GuiValue.BLOCKING) == 1 && menu.value(GuiValue.IGNORED_PATTERNS) == 1,
                "valeurs du menu : " + menu.value(GuiValue.PRIORITY) + " " + menu.value(GuiValue.BLOCKING) + " " + menu.value(GuiValue.IGNORED_PATTERNS));
        SyncedInts client = overTheWire(provider);
        helper.assertTrue(client.value(GuiValue.PRIORITY) == -99 && client.value(GuiValue.BLOCKING) == 1 && client.value(GuiValue.IGNORED_PATTERNS) == 1,
                "valeurs recues par le client : " + client.value(GuiValue.PRIORITY) + " " + client.value(GuiValue.BLOCKING) + " " + client.value(GuiValue.IGNORED_PATTERNS));

        var registries = helper.getLevel().registryAccess();
        BlockEntity copy = BlockEntity.loadStatic(provider.getBlockPos(), provider.getBlockState(), provider.saveWithFullMetadata(registries), registries);
        helper.assertTrue(copy instanceof PatternProviderBlockEntity, "le bloc se relit");
        PatternProviderBlockEntity loaded = (PatternProviderBlockEntity) copy;
        helper.assertTrue(loaded.patternPriority() == -99 && loaded.blocking(), "reglages gardes : " + loaded.patternPriority() + " " + loaded.blocking());
        helper.assertTrue(loaded.heldPatterns().equals(provider.heldPatterns()) && loaded.ignoredPatterns() == 1, "les motifs aussi");
        helper.succeed();
    }

    /**
     * Le processeur a lui aussi la priorite, mais pas le mode bloquant : ce bouton est ignore et l'ecran n'a rien a en lire. La
     * priorite est bornee et survit a la sauvegarde du bloc.
     */
    @GameTest(template = "empty5")
    public static void processorTakesPriorityButtonsOnly(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        ServerPlayer player = fakePlayer(helper, "piko_reglages_processeur", GameType.SURVIVAL);
        MachineMenu menu = menuOf(player, processor);
        helper.assertTrue(processor.patternPriority() == 0, "priorite 0 au depart");
        for (int i = 0; i < 12; i++) {
            helper.assertTrue(menuButton(menu, player, HolderSettings.PRIORITY_UP_10), "+10");
        }
        helper.assertTrue(processor.patternPriority() == 99, "borne haute : " + processor.patternPriority());
        helper.assertTrue(menuButton(menu, player, HolderSettings.PRIORITY_DOWN) && processor.patternPriority() == 98, "-1 : " + processor.patternPriority());
        helper.assertFalse(menuButton(menu, player, HolderSettings.TOGGLE_BLOCKING), "le processeur n'a pas de mode bloquant");
        helper.assertFalse(menuButton(menu, player, 99), "identifiant inconnu");
        helper.assertTrue(processor.patternPriority() == 98, "rien d'autre n'a bouge");
        helper.assertTrue(menu.value(GuiValue.PRIORITY) == 98 && menu.value(GuiValue.BLOCKING) == 0 && menu.value(GuiValue.IGNORED_PATTERNS) == 0,
                "le processeur lit sa priorite seule");
        helper.assertTrue(overTheWire(processor).value(GuiValue.PRIORITY) == 98, "et le client la recoit");

        var registries = helper.getLevel().registryAccess();
        CompoundTag saved = processor.saveWithoutMetadata(registries);
        helper.assertTrue(saved.getInt("priority") == 98, "ecrite dans le bloc");
        for (int i = 0; i < 20; i++) {
            menuButton(menu, player, HolderSettings.PRIORITY_DOWN_10);
        }
        helper.assertTrue(processor.patternPriority() == -99, "borne basse : " + processor.patternPriority());
        processor.loadWithComponents(saved, registries);
        helper.assertTrue(processor.patternPriority() == 98, "relue : " + processor.patternPriority());
        helper.succeed();
    }

    /** Un processeur d'avant le reglage n'a pas de "priority" : il la lit a 0, et ses motifs et sa tache restent intacts. */
    @GameTest(template = "empty5")
    public static void oldProcessorHasPriorityZero(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        var registries = helper.getLevel().registryAccess();
        CompoundTag clean = processor.saveWithoutMetadata(registries);
        CraftingMemory memory = new CraftingMemory();
        memory.add(key(Items.OAK_PLANKS), 4);
        CraftingPattern sticks = StorageGameTests.pattern(helper, Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS))
                .get(PikoDataComponents.CRAFTING_PATTERN.get());
        List<Pattern> held = processor.heldPatterns();
        try {
            processor.start(new CraftingJob(key(Items.STICK), 4, memory, new java.util.LinkedHashMap<>(Map.of(sticks, 1L)), null, 0));
            processor.setPriority(42);
            CompoundTag saved = processor.saveWithoutMetadata(registries);
            helper.assertTrue(saved.getInt("priority") == 42 && saved.contains("job"), "ecrite : " + saved);
            CompoundTag old = saved.copy();
            old.remove("priority");
            processor.loadWithComponents(old, registries);
            helper.assertTrue(processor.patternPriority() == 0, "ancien bloc : priorite 0, pas 42 : " + processor.patternPriority());
            helper.assertTrue(processor.heldPatterns().equals(held), "ses motifs sont intacts : " + processor.heldPatterns());
            helper.assertTrue(processor.job() != null && processor.job().target().equals(key(Items.STICK)) && processor.job().amount() == 4
                            && processor.job().memory().get(key(Items.OAK_PLANKS)) == 4, "sa tache est intacte : " + processor.job());
            CompoundTag crazy = saved.copy();
            crazy.putInt("priority", Integer.MAX_VALUE);
            processor.loadWithComponents(crazy, registries);
            helper.assertTrue(processor.patternPriority() == 99, "une priorite ecrite a la main est bornee : " + processor.patternPriority());
        } finally {
            processor.loadWithComponents(clean, registries); // le bloc du test ne garde aucune tache
        }
        helper.succeed();
    }

    /** Un bloc qui n'a pas de reglages (l'exportateur) ignore tous les identifiants. */
    @GameTest(template = "empty5")
    public static void machineWithoutSettingsIgnoresButtons(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        helper.setBlock(new BlockPos(0, 2, 1), PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        ExporterBlockEntity exporter = helper.getBlockEntity(new BlockPos(0, 2, 1));
        ServerPlayer player = fakePlayer(helper, "piko_reglages_exportateur", GameType.SURVIVAL);
        MachineMenu menu = menuOf(player, exporter);
        for (int id = -1; id <= 6; id++) {
            helper.assertFalse(menuButton(menu, player, id), "l'exportateur n'a aucun bouton : " + id);
        }
        helper.succeed();
    }

    /**
     * Chaque valeur garde son numero : l'ordre que SyncedInts transporte ne bouge pas, et une valeur ajoutee a la fin (la suivante)
     * ne casse rien ici. Les valeurs d'origine sont verifiees par leurs extremites, celles des porteurs puis du coeur une a une.
     */
    @GameTest(template = "empty5")
    public static void holderGuiValuesAreAppended(GameTestHelper helper) {
        helper.assertTrue(GuiValue.ENERGY.ordinal() == 0 && GuiValue.LINK_Z.ordinal() == 23, "l'ordre d'avant est le meme");
        GuiValue[] appended = {GuiValue.PRIORITY, GuiValue.BLOCKING, GuiValue.IGNORED_PATTERNS, GuiValue.CLUSTER_HEALTH, GuiValue.CLUSTER_SIZE,
                GuiValue.CAPACITY, GuiValue.COPROCESSORS, GuiValue.SELECTION_MODE, GuiValue.NETWORK_WARNINGS, GuiValue.ACCESS_VISIBLE};
        for (int i = 0; i < appended.length; i++) {
            helper.assertTrue(appended[i].ordinal() == 24 + i, appended[i] + " devrait avoir le numero " + (24 + i) + " : " + appended[i].ordinal());
        }
        helper.succeed();
    }

    /**
     * Deux fournisseurs portent chacun un motif qui fait des fers bruts, depuis du minerai (A) et depuis du gravier (B), et le stock a de
     * quoi les deux : seule la priorite, reglee par les boutons, decide. B a 5 et A a -5 : le plan n'a que le motif de B. On inverse :
     * il n'a que celui de A. (Un test de non-regression : le planificateur lit la priorite des porteurs depuis les taches 2 a 5.)
     */
    @GameTest(template = "empty5")
    public static void holderPriorityReachesThePlanner(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ProcessingPattern fromOre = oreToRawIron();
        ProcessingPattern fromGravel = new ProcessingPattern(List.of(entry(Items.GRAVEL, 1)), List.of(entry(Items.RAW_IRON, 1)));
        PatternProviderBlockEntity a = provider(helper, PROVIDER_A, Direction.UP, processingStack(fromOre));
        PatternProviderBlockEntity b = provider(helper, PROVIDER_B, Direction.EAST, processingStack(fromGravel));
        ServerPlayer player = fakePlayer(helper, "piko_priorite_planificateur", GameType.SURVIVAL);
        MachineMenu menuA = menuOf(player, a);
        MachineMenu menuB = menuOf(player, b);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.insert(new ItemStack(Items.IRON_ORE, 4), false).isEmpty(), "du minerai en stock");
            helper.assertTrue(network.insert(new ItemStack(Items.GRAVEL, 4), false).isEmpty(), "du gravier en stock");
            for (int i = 0; i < 5; i++) {
                menuA.clickMenuButton(player, HolderSettings.PRIORITY_DOWN);
                menuB.clickMenuButton(player, HolderSettings.PRIORITY_UP);
            }
            helper.assertTrue(a.patternPriority() == -5 && b.patternPriority() == 5, "A a -5 et B a 5");
            CraftPlan plan = CraftingService.plan(helper.getLevel(), network, key(Items.RAW_IRON), 1);
            helper.assertTrue(plan.ok(), "le plan est complet : " + plan.missing());
            helper.assertTrue(plan.steps().keySet().equals(java.util.Set.of(fromGravel)), "le plan n'a que le motif de B (priorite 5) : " + plan.steps());
            for (int i = 0; i < 10; i++) {
                menuA.clickMenuButton(player, HolderSettings.PRIORITY_UP);
                menuB.clickMenuButton(player, HolderSettings.PRIORITY_DOWN);
            }
            helper.assertTrue(a.patternPriority() == 5 && b.patternPriority() == -5, "A a 5 et B a -5");
            plan = CraftingService.plan(helper.getLevel(), network, key(Items.RAW_IRON), 1);
            helper.assertTrue(plan.steps().keySet().equals(java.util.Set.of(fromOre)), "le plan n'a que le motif de A (priorite 5) : " + plan.steps());
        }).thenSucceed();
    }

    // --- Liquides de bout en bout : un gaz en entree d'un motif, de la memoire de la tache jusqu'aux ecrans ---

    /** L'oxygene, en pile de {@code millibuckets} mB. */
    private static FluidStack oxygen(int millibuckets) {
        return PikoFluids.get(PikoFluid.OXYGEN).stack(millibuckets);
    }

    private static CraftKey oxygenKey() {
        return CraftKey.of(oxygen(1));
    }

    /** Minerai de fer + 100 mB d'oxygene -> 4 poudres de fer : ce que fait l'injecteur chimique en une operation. */
    private static ProcessingPattern oreAndOxygenToDust() {
        return new ProcessingPattern(List.of(entry(Items.IRON_ORE, 1), entry(oxygen(1).getFluid(), 100)), List.of(entry(PikoItems.IRON_DUST.get(), 4)));
    }

    /**
     * Reseau, processeur (l'unite de calcul), disque de liquides, et fournisseur A tourne vers le haut avec le motif de l'injecteur.
     * La case (1,3,1), devant A, reste vide : chaque test y met ou non la machine.
     */
    private static PatternProviderBlockEntity networkWithOxygenProvider(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        fluidDisk(helper);
        return provider(helper, PROVIDER_A, Direction.UP, processingStack(oreAndOxygenToDust()));
    }

    /** Met 1 minerai et 1 000 mB d'oxygene dans le reseau. */
    private static void stockOreAndOxygen(GameTestHelper helper, StorageNetwork network) {
        helper.assertTrue(network.insert(new ItemStack(Items.IRON_ORE), false).isEmpty(), "1 minerai en stock");
        helper.assertTrue(network.insertFluid(oxygen(1_000), false) == 1_000, "1 000 mB d'oxygene en stock");
    }

    /**
     * Un injecteur chimique devant A (80 000 FE), le motif {minerai 1, oxygene 100 mB} -> {poudre 4}, 1 minerai et 1 000 mB d'oxygene
     * en stock : on demande 4 poudres. La tache envoie le minerai et le gaz ensemble, tire les 4 poudres, et finit. Le reseau garde
     * 900 mB d'oxygene, l'injecteur a tout consomme (reservoir et entree vides), et rien ne tombe au sol.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void fluidInputPattern(GameTestHelper helper) {
        networkWithOxygenProvider(helper);
        BlockPos injectorPos = new BlockPos(1, 3, 1);
        helper.setBlock(injectorPos, PikoBlocks.CHEMICAL_INJECTOR.get());
        ChemicalChamberBlockEntity injector = helper.getBlockEntity(injectorPos);
        injector.getEnergy().setStored(80_000);
        CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
        Item dust = PikoItems.IRON_DUST.get();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            stockOreAndOxygen(helper, network);
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(dust), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
            helper.assertTrue(processor.job() != null, "le processeur porte la tache");
            helper.assertTrue(processor.job().memory().get(oxygenKey()) == 100 && processor.job().memory().get(key(Items.IRON_ORE)) == 1,
                    "la memoire a le gaz et le minerai : " + processor.job().memory().view());
            helper.assertTrue(network.fluidAmount(oxygen(1)) == 900, "900 mB restent au stockage : " + network.fluidAmount(oxygen(1)));
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle(), "la tache n'est pas finie")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(StorageGameTests.stock(network, dust) == 4, "4 poudres rangees : " + StorageGameTests.stock(network, dust));
            helper.assertTrue(StorageGameTests.stock(network, Items.IRON_ORE) == 0, "le minerai est parti");
            helper.assertTrue(network.fluidAmount(oxygen(1)) == 900, "900 mB d'oxygene au reseau : " + network.fluidAmount(oxygen(1)));
            helper.assertTrue(injector.gas().isEmpty(), "le reservoir de l'injecteur est vide : " + injector.gas().getFluidAmount());
            helper.assertTrue(isEmpty(injector.guiItems()), "l'injecteur est vide");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Meme montage, mais rien devant le fournisseur : la tache garde le minerai et le gaz en memoire et dit « aucune machine ». Sa
     * charge utile est lisible par le client, quantites en mB comprises. On l'annule : le gaz et le minerai retournent au reseau (1 000
     * mB et 1 minerai), tout de suite, et l'unite est libre.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void cancelledFluidJobGivesBackTheGas(GameTestHelper helper) {
        networkWithOxygenProvider(helper);
        CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
        Item dust = PikoItems.IRON_DUST.get();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            stockOreAndOxygen(helper, network);
            Launch launch = CraftingService.launch(helper.getLevel(), network, key(dust), 4, null, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
            helper.assertTrue(network.fluidAmount(oxygen(1)) == 900, "100 mB sont sortis du stockage : " + network.fluidAmount(oxygen(1)));
        }).thenIdle(20).thenExecute(() -> {
            CraftingJob job = processor.job();
            helper.assertTrue(reasonKey(job).equals("gui.piko.craft.reason.no_machine"), "rien devant A : " + reasonKey(job));
            helper.assertTrue(job.memory().view().equals(Map.of(key(Items.IRON_ORE), 1L, oxygenKey(), 100L)), "la memoire est intacte : " + job.memory().view());
            CraftJobsPayload.Job sent = wire(helper, CraftJobsPayload.STREAM_CODEC, CraftJobsPayload.of(1, live(helper).cpus(), helper.getLevel().getGameTime())).jobs().getFirst();
            helper.assertTrue(sent.product().equals(Optional.of(key(dust))), "le produit est la poudre : " + sent.product());
            helper.assertTrue(sent.memory().contains(new CraftJobsPayload.Amount(oxygenKey(), 100)), "le gaz en memoire, en mB : " + sent.memory());
            helper.assertTrue(sent.upcoming().equals(List.of(new CraftJobsPayload.Amount(key(dust), 4))), "4 poudres a venir : " + sent.upcoming());
            processor.cancel(null);
            StorageNetwork network = live(helper);
            helper.assertTrue(network.fluidAmount(oxygen(1)) == 1_000, "1 000 mB d'oxygene au reseau : " + network.fluidAmount(oxygen(1)));
            helper.assertTrue(StorageGameTests.stock(network, Items.IRON_ORE) == 1, "1 minerai au reseau : " + StorageGameTests.stock(network, Items.IRON_ORE));
            helper.assertTrue(processor.isIdle(), "l'unite est libre");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Le plan de la fabrication de 4 poudres passe par le paquet, comme du serveur au client : la ligne de l'oxygene porte la cle du
     * gaz (pas une icone, un gaz n'en a pas) et les 100 mB pris du stock, qu'elle ecrit par {@code amountText} en « n mB ». La ligne
     * du minerai porte 1 objet, celle de la poudre 4 a fabriquer ; rien ne manque.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void planLinesCarryFluids(GameTestHelper helper) {
        networkWithOxygenProvider(helper);
        Item dust = PikoItems.IRON_DUST.get();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            stockOreAndOxygen(helper, network);
            CraftPlan plan = CraftingService.plan(helper.getLevel(), network, key(dust), 4);
            helper.assertTrue(plan.ok(), "le plan est complet : " + plan.missing());
            CraftPlanPayload sent = wire(helper, CraftPlanPayload.STREAM_CODEC,
                    CraftPlanPayload.of(5, key(dust), 4, plan, network.cpus()));
            helper.assertTrue(sent.lines().size() == 3, "oxygene, minerai, poudre : " + sent.lines());
            CraftPlanPayload.Line gas = sent.lines().stream().filter(line -> line.key().equals(oxygenKey())).findFirst().orElse(null);
            helper.assertTrue(gas != null, "une ligne de cle oxygene : " + sent.lines());
            helper.assertTrue(gas.fromStock() == 100 && gas.toCraft() == 0 && gas.missing() == 0, "100 mB pris du stock : " + gas);
            helper.assertTrue(messageKey(gas.key().amountText(gas.fromStock())).equals("gui.piko.craft.mb"), "la quantite s'ecrit en mB");
            CraftPlanPayload.Line ore = sent.lines().stream().filter(line -> line.key().equals(key(Items.IRON_ORE))).findFirst().orElse(null);
            helper.assertTrue(ore != null && ore.fromStock() == 1 && ore.missing() == 0, "un minerai pris du stock : " + ore);
            CraftPlanPayload.Line made = sent.lines().stream().filter(line -> line.key().equals(key(dust))).findFirst().orElse(null);
            helper.assertTrue(made != null && made.toCraft() == 4 && made.fromStock() == 0, "4 poudres a fabriquer : " + made);
        }).thenSucceed();
    }

    /**
     * Le fournisseur envoie le minerai, le coffre devant lui ne rend jamais le fer brut : l'ecran des taches dit ce que la tache
     * attend (« 1 × Fer brut »), avec l'etat « en attente de retours » et non « en cours ».
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void jobsScreenSaysWhatTheJobAwaits(GameTestHelper helper) {
        networkWithProviderB(helper, oneOreToRawIron());
        chestInFrontOfB(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            launchRawIron(helper, 1, new ItemStack(Items.IRON_ORE));
        }).thenWaitUntil(() -> {
            StorageNetwork network = live(helper);
            CraftJobsPayload.Job line = CraftJobsPayload.of(0, network.cpus(), helper.getLevel().getGameTime()).jobs().getFirst();
            helper.assertTrue(line.state() == CraftJobsPayload.STATE_AWAITING, "la tache attend des retours : etat " + line.state());
            helper.assertTrue(messageKey(line.reason()).equals("gui.piko.craft.reason.awaiting"), "la raison dit ce qui est attendu : " + messageKey(line.reason()));
            Object[] args = ((TranslatableContents) line.reason().getContents()).getArgs();
            helper.assertTrue(args.length == 2 && ((Component) args[0]).getString().equals("1")
                    && ((Component) args[1]).getString().equals(key(Items.RAW_IRON).name().getString()), "1 fer brut : " + Arrays.toString(args));
        }).thenSucceed();
    }

    // --- Terminal : demander un liquide (plan et lancement en mB, comme pour un objet) ---

    /** Un pave -> 1 000 mB d'eau : un motif dont la sortie principale est un liquide, que le terminal peut donc demander. */
    private static ProcessingPattern cobbleToWater() {
        return new ProcessingPattern(List.of(entry(Items.COBBLESTONE, 1)), List.of(entry(Fluids.WATER, 1000)));
    }

    private static CraftKey waterKey() {
        return CraftKey.of(new FluidStack(Fluids.WATER, 1));
    }

    /**
     * Reseau, processeur aux batons (l'unite de calcul), disque de liquides, et fournisseur B tourne vers l'est avec le motif
     * « pave -> eau » ; la suite attend le reseau en ligne, puis y met 8 paves.
     */
    private static GameTestSequence waterNetwork(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        processorWithSticks(helper, false);
        fluidDisk(helper);
        provider(helper, PROVIDER_B, Direction.EAST, processingStack(cobbleToWater()));
        return helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(
                () -> helper.assertTrue(live(helper).insert(new ItemStack(Items.COBBLESTONE, 8), false).isEmpty(), "8 paves en stock"));
    }

    /**
     * Le terminal demande 4 000 mB d'eau : le plan porte la cle du liquide (une {@code FluidKey}) et la quantite en mB, et il survit
     * au paquet. Chaque operation du motif rend 1 000 mB, donc le plan prend 4 paves du stock et fabrique 4 000 mB d'eau.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void fluidPlanRequestIsInMillibuckets(GameTestHelper helper) {
        TerminalMenu menu = AutocraftGameTests.terminalMenu(helper, fakePlayer(helper, "piko_plan_eau", GameType.SURVIVAL));
        waterNetwork(helper).thenExecute(() -> {
            CraftPlanPayload asked = menu.requestPlan(waterKey(), 4_000);
            helper.assertTrue(asked != null, "le plan d'un liquide est calcule");
            CraftPlanPayload plan = wire(helper, CraftPlanPayload.STREAM_CODEC, asked);
            helper.assertTrue(plan.target() instanceof CraftKey.FluidKey && plan.target().equals(waterKey()), "la cible est l'eau : " + plan.target());
            helper.assertTrue(plan.amount() == 4_000 && plan.containerId() == 1, "4 000 mB, pour ce menu : " + plan.amount());
            CraftPlanPayload.Line cobble = plan.lines().stream().filter(line -> line.key().equals(key(Items.COBBLESTONE))).findFirst().orElse(null);
            helper.assertTrue(cobble != null && cobble.fromStock() == 4 && cobble.missing() == 0, "4 paves a prendre : " + cobble);
            CraftPlanPayload.Line water = plan.lines().stream().filter(line -> line.key().equals(waterKey())).findFirst().orElse(null);
            helper.assertTrue(water != null && water.toCraft() == 4_000 && water.fromStock() == 0, "4 000 mB d'eau a fabriquer : " + water);
        }).thenSucceed();
    }

    /**
     * Le terminal lance 1 000 mB d'eau sur le choix automatique : la tache de l'unite a pour cible l'eau, pour quantite 1 000, et le
     * pave qu'elle consomme est sorti du stock.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void fluidLaunchFromTerminal(GameTestHelper helper) {
        TerminalMenu menu = AutocraftGameTests.terminalMenu(helper, fakePlayer(helper, "piko_lance_eau", GameType.SURVIVAL));
        waterNetwork(helper).thenExecute(() -> {
            Launch launch = menu.launchCraft(waterKey(), 1_000, null);
            helper.assertTrue(launch.status() == Status.STARTED, "la fabrication demarre : " + launch.status() + " " + launch.message().getString());
            CraftingProcessorBlockEntity processor = helper.getBlockEntity(PROCESSOR);
            helper.assertTrue(processor.job() != null && processor.job().target().equals(waterKey()) && processor.job().amount() == 1_000,
                    "la tache fabrique 1 000 mB d'eau : " + processor.job());
            helper.assertTrue(StorageGameTests.stock(live(helper), Items.COBBLESTONE) == 7, "un pave est parti : " + StorageGameTests.stock(live(helper), Items.COBBLESTONE));
            // le message dit la quantite en mB, milliers groupes par la regle neutre du serveur, et non « 1000 × Eau »
            helper.assertTrue(messageKey(launch.message()).equals("gui.piko.craft.started"), "le message du lancement : " + launch.message().getString());
            Object[] args = ((TranslatableContents) launch.message().getContents()).getArgs();
            helper.assertTrue(args.length == 2 && args[0] instanceof Component amount && messageKey(amount).equals("gui.piko.craft.mb")
                    && ((TranslatableContents) amount.getContents()).getArgs()[0].equals("1\u202f000"), "1 000 mB : " + Arrays.toString(args));
            // un liquide sans motif est refuse dans les mots d'un liquide
            Launch none = CraftingService.launch(helper.getLevel(), live(helper), CraftKey.of(new FluidStack(Fluids.LAVA, 1)), 1_000, null, null);
            helper.assertTrue(none.status() == Status.NO_PATTERN && messageKey(none.message()).equals("gui.piko.craft.no_pattern.fluid"),
                    "aucun motif de lave : " + none.status() + " " + messageKey(none.message()));
        }).thenSucceed();
    }

    /**
     * 2 000 mB d'eau sont en stock, et on en demande 1 000 : la cle demandee est toujours fabriquee, jamais prise dans le stock. Le plan
     * lit {@code fromStock == 0} et {@code toCraft == 1000} pour l'eau, et prend un pave du stock pour la fabriquer.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void requestedFluidIsAlwaysCrafted(GameTestHelper helper) {
        TerminalMenu menu = AutocraftGameTests.terminalMenu(helper, fakePlayer(helper, "piko_eau_en_stock", GameType.SURVIVAL));
        waterNetwork(helper).thenExecute(() -> {
            helper.assertTrue(live(helper).insertFluid(new FluidStack(Fluids.WATER, 2_000), false) == 2_000, "2 000 mB d'eau en stock");
            CraftPlanPayload plan = menu.requestPlan(waterKey(), 1_000);
            helper.assertTrue(plan != null, "le plan est calcule");
            CraftPlanPayload.Line water = plan.lines().stream().filter(line -> line.key().equals(waterKey())).findFirst().orElse(null);
            helper.assertTrue(water != null && water.fromStock() == 0 && water.toCraft() == 1_000 && water.missing() == 0, "l'eau est fabriquee : " + water);
            CraftPlanPayload.Line cobble = plan.lines().stream().filter(line -> line.key().equals(key(Items.COBBLESTONE))).findFirst().orElse(null);
            helper.assertTrue(cobble != null && cobble.fromStock() == 1, "un pave a prendre : " + cobble);
        }).thenSucceed();
    }

    /**
     * La demande de plan d'un liquide traverse le fil, et un paquet forge ne fait rien : menu d'un autre identifiant, liquide vide. Les
     * deux paquets passent par leur {@code apply} (les gardes du vrai paquet) ; une demande ignoree n'use pas la cadence du joueur,
     * preuve que le menu n'a rien calcule. Le serveur ramene la quantite dans [1, 1 000 000] mB.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void planRequestPayloadCarriesFluidKey(GameTestHelper helper) {
        ServerPlayer player = fakePlayer(helper, "piko_paquet_eau", GameType.SURVIVAL);
        TerminalMenu menu = AutocraftGameTests.terminalMenu(helper, player);
        player.containerMenu = menu;
        CraftPlanRequestPayload request = wire(helper, CraftPlanRequestPayload.STREAM_CODEC, new CraftPlanRequestPayload(7, waterKey(), 16_000));
        helper.assertTrue(request.containerId() == 7 && request.target() instanceof CraftKey.FluidKey && request.target().equals(waterKey())
                && request.amount() == 16_000, "la demande de plan relue : " + request);
        CraftLaunchPayload launch = wire(helper, CraftLaunchPayload.STREAM_CODEC, new CraftLaunchPayload(7, waterKey(), 1_000, Optional.empty()));
        helper.assertTrue(launch.containerId() == 7 && launch.target().equals(waterKey()) && launch.amount() == 1_000 && launch.cpu().isEmpty(),
                "le lancement relu : " + launch);
        waterNetwork(helper).thenExecute(() -> {
            CraftKey emptyFluid = new CraftKey.FluidKey(FluidStack.EMPTY);
            CraftPlanRequestPayload.apply(player, new CraftPlanRequestPayload(menu.containerId + 1, waterKey(), 1_000));
            CraftPlanRequestPayload.apply(player, new CraftPlanRequestPayload(menu.containerId, emptyFluid, 1_000));
            CraftLaunchPayload.apply(player, new CraftLaunchPayload(menu.containerId + 1, waterKey(), 1_000, Optional.empty()));
            CraftLaunchPayload.apply(player, new CraftLaunchPayload(menu.containerId, emptyFluid, 1_000, Optional.empty()));
            CraftPlanPayload tiny = menu.requestPlan(waterKey(), 0);
            helper.assertTrue(tiny != null && tiny.amount() == 1, "les paquets forges n'ont pas use la cadence du plan ; 0 devient 1 mB");
            helper.assertTrue(menu.launchCraft(waterKey(), 1_000, null).status() == Status.STARTED, "ni celle du lancement");
        }).thenIdle(10).thenExecute(() -> {
            CraftPlanPayload big = menu.requestPlan(waterKey(), 5_000_000);
            helper.assertTrue(big != null && big.amount() == 1_000_000, "5 000 000 mB deviennent 1 000 000 : " + (big == null ? null : big.amount()));
        }).thenSucceed();
    }
}

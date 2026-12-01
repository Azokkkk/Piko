package fr.piko.test;

import fr.piko.Piko;
import fr.piko.filter.PikoFilter;
import fr.piko.filter.PikoFilter.SlotTag;
import fr.piko.filter.PikoFilterItem;
import fr.piko.filter.PikoFilterMenu;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineMenu;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.ExporterBlockEntity;
import fr.piko.storage.ImporterBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.TransferBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Le filtre Piko dans l'importeur et l'exportateur, et les mondes d'avant. Meme reseau que {@link StorageGameTests} (ordinateur
 * (0,1,1), cable (1,1,1), lecteur (2,1,1)) ; l'importeur est sur le cable, l'exportateur sur l'ordinateur, tous deux tournes vers le haut,
 * leur cible (un coffre ou un reservoir) au-dessus.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PikoFilterGameTests {
    static final BlockPos IMPORTER = new BlockPos(1, 2, 1);
    static final BlockPos SOURCE = new BlockPos(1, 3, 1);
    static final BlockPos EXPORTER = new BlockPos(0, 2, 1);
    static final BlockPos TARGET = new BlockPos(0, 3, 1);
    static final ResourceLocation ORES = ResourceLocation.parse("c:ores");
    static final ResourceLocation INGOTS = ResourceLocation.parse("c:ingots");
    static final ResourceLocation WATER = ResourceLocation.parse("c:water");

    private static ImporterBlockEntity importer(GameTestHelper helper, boolean tank) {
        helper.setBlock(IMPORTER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(SOURCE, tank ? PikoBlocks.TANK.get() : Blocks.CHEST);
        return helper.getBlockEntity(IMPORTER);
    }

    private static ExporterBlockEntity exporter(GameTestHelper helper, boolean tank) {
        helper.setBlock(EXPORTER, PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(TARGET, tank ? PikoBlocks.TANK.get() : Blocks.CHEST);
        return helper.getBlockEntity(EXPORTER);
    }

    private static ItemStack filter(PikoFilter filter) {
        return PikoFilterItem.stackOf(filter);
    }

    private static ItemStack named(Item item, String name) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        return stack;
    }

    private static StorageNetwork live(GameTestHelper helper) {
        return AutocraftGameTests.live(helper);
    }

    private static void online(GameTestHelper helper) {
        helper.assertTrue(live(helper) != null && live(helper).isActive(), "reseau en ligne");
    }

    private static void stock(GameTestHelper helper, ItemStack stack) {
        helper.assertTrue(live(helper).insert(stack.copy(), false).isEmpty(), stack + " en stock");
    }

    private static long stockOf(GameTestHelper helper, Item item) {
        return StorageGameTests.stock(live(helper), item);
    }

    private static int count(ChestBlockEntity chest, Item item) {
        return chest.countItem(item);
    }

    // ------------------------------------------------------------------------------------------------------------- importeur

    /**
     * Un importeur d'avant le filtre : sa balise n'a rien d'autre que ce que l'ancien code ecrivait (pas de {@code filter}). Relu, il n'a pas de
     * filtre et aspire tout : fer et terre.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void oldImporterWithoutFilterTakesEverything(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ImporterBlockEntity importer = importer(helper, false);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag old = importer.saveWithoutMetadata(registries);
        old.remove("filter");
        importer.loadWithComponents(old, registries);
        helper.assertTrue(importer.filter() == null, "pas de filtre");
        ChestBlockEntity chest = helper.getBlockEntity(SOURCE);
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 20));
        chest.setItem(5, new ItemStack(Items.DIRT, 10));
        helper.succeedWhen(() -> {
            helper.assertTrue(chest.isEmpty(), "le coffre est vide");
            helper.assertTrue(stockOf(helper, Items.IRON_INGOT) == 20 && stockOf(helper, Items.DIRT) == 10, "tout est dans le reseau");
        });
    }

    /**
     * Un filtre Piko vide (aucune case reglee, liste blanche) dans l'importeur laisse tout passer, comme l'absence de filtre : il ne bloque
     * pas tout comme le ferait une liste blanche vide sur un tuyau.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void importerWithAnEmptyFilterTakesEverything(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ImporterBlockEntity importer = importer(helper, false);
        importer.filterSlot().setStackInSlot(ImporterBlockEntity.FILTER_SLOT, filter(PikoFilter.EMPTY));
        helper.assertTrue(importer.filter() == null, "un filtre vide agit comme l'absence de filtre");
        ChestBlockEntity chest = helper.getBlockEntity(SOURCE);
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 20));
        chest.setItem(5, new ItemStack(Items.DIRT, 10));
        helper.succeedWhen(() -> {
            helper.assertTrue(chest.isEmpty(), "le coffre est vide");
            helper.assertTrue(stockOf(helper, Items.IRON_INGOT) == 20 && stockOf(helper, Items.DIRT) == 10, "tout est dans le reseau");
            helper.assertTrue(importer.filterSlot().getStackInSlot(ImporterBlockEntity.FILTER_SLOT).is(PikoItems.PIPE_FILTER.get()),
                    "le filtre vide reste dans sa case");
        });
    }

    /** Un filtre « #c:ores » (pose sur un minerai de fer) : l'importeur prend le fer et l'or bruts en minerai, et laisse la pierre. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void importerWithAnOreTagLeavesTheStone(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ImporterBlockEntity importer = importer(helper, false);
        PikoFilter ores = PikoFilter.EMPTY.with(0, new ItemStack(Items.IRON_ORE)).withTag(0, new SlotTag(0, ORES, false));
        importer.filterSlot().setStackInSlot(ImporterBlockEntity.FILTER_SLOT, filter(ores));
        ChestBlockEntity chest = helper.getBlockEntity(SOURCE);
        chest.setItem(0, new ItemStack(Items.STONE, 8));
        chest.setItem(1, new ItemStack(Items.IRON_ORE, 8));
        chest.setItem(2, new ItemStack(Items.GOLD_ORE, 8));
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(stockOf(helper, Items.IRON_ORE) == 8 && stockOf(helper, Items.GOLD_ORE) == 8, "les minerais entrent dans le reseau");
            helper.assertTrue(count(chest, Items.IRON_ORE) == 0 && count(chest, Items.GOLD_ORE) == 0, "et quittent le coffre");
        }).thenIdle(30).thenExecute(() -> {
            helper.assertTrue(count(chest, Items.STONE) == 8, "la pierre reste dans le coffre : " + count(chest, Items.STONE));
            helper.assertTrue(stockOf(helper, Items.STONE) == 0, "aucune pierre dans le reseau");
        }).thenSucceed();
    }

    /** Liste noire « terre » : tout passe sauf la terre. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void importerWithABlacklistLeavesTheDirt(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ImporterBlockEntity importer = importer(helper, false);
        importer.filterSlot().setStackInSlot(0, filter(PikoFilter.EMPTY.with(4, new ItemStack(Items.DIRT)).withBlacklist(true)));
        ChestBlockEntity chest = helper.getBlockEntity(SOURCE);
        chest.setItem(0, new ItemStack(Items.DIRT, 8));
        chest.setItem(1, new ItemStack(Items.IRON_INGOT, 8));
        chest.setItem(2, new ItemStack(Items.COBBLESTONE, 8));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(stockOf(helper, Items.IRON_INGOT) == 8 && stockOf(helper, Items.COBBLESTONE) == 8,
                "le fer et la pierre entrent")).thenIdle(30).thenExecute(() -> {
            helper.assertTrue(count(chest, Items.DIRT) == 8 && stockOf(helper, Items.DIRT) == 0, "la terre reste dans le coffre");
        }).thenSucceed();
    }

    /** Un filtre « seau de lave » laisse l'eau du reservoir ; un filtre « seau d'eau » la prend. */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void importerFiltersFluids(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.fluidDisk(helper);
        ImporterBlockEntity importer = importer(helper, true);
        importer.filterSlot().setStackInSlot(0, filter(PikoFilter.EMPTY.with(0, new ItemStack(Items.LAVA_BUCKET))));
        TankBlockEntity tank = helper.getBlockEntity(SOURCE);
        tank.tank().fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
        FluidStack water = new FluidStack(Fluids.WATER, 1);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenIdle(40).thenExecute(() -> {
            helper.assertTrue(tank.tank().getFluidAmount() == 4_000, "la lave seule passe : l'eau reste : " + tank.tank().getFluidAmount());
            helper.assertTrue(live(helper).fluidAmount(water) == 0, "aucune eau dans le reseau");
            importer.filterSlot().setStackInSlot(0, filter(PikoFilter.EMPTY.with(0, new ItemStack(Items.WATER_BUCKET))));
        }).thenWaitUntil(() -> helper.assertTrue(tank.tank().isEmpty() && live(helper).fluidAmount(water) == 4_000,
                "l'eau passe : " + tank.tank().getFluidAmount())).thenSucceed();
    }

    /** La case de l'importeur ne prend qu'un objet filtre ; il se sauvegarde, et tombe quand on casse l'importeur. */
    @GameTest(template = "empty5")
    public static void importerSlotTakesOnlyAFilterAndKeepsIt(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ImporterBlockEntity importer = importer(helper, false);
        var slot = importer.filterSlot();
        helper.assertFalse(slot.isItemValid(0, new ItemStack(Items.DIRT)), "la case refuse la terre");
        helper.assertTrue(slot.insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1, "la terre est rendue");
        PikoFilter dirt = PikoFilter.EMPTY.with(0, new ItemStack(Items.DIRT));
        helper.assertTrue(slot.insertItem(0, filter(dirt), false).isEmpty(), "le filtre entre");
        helper.assertTrue(dirt.equals(importer.filter()), "et regle l'importeur");
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_importeur_filtre", GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(1, player.getInventory(), importer);
        helper.assertTrue(menu.slots.get(0).getItem().is(PikoItems.PIPE_FILTER.get()), "l'ecran montre le filtre dans sa case");
        helper.assertTrue(importer.guiLayout().overlaps().isEmpty(), "aucune case ne se chevauche");
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag saved = importer.saveWithoutMetadata(registries);
        helper.setBlock(IMPORTER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        ImporterBlockEntity reloaded = helper.getBlockEntity(IMPORTER);
        reloaded.loadWithComponents(saved, registries);
        helper.assertTrue(dirt.equals(reloaded.filter()), "relu, il garde son filtre");
        helper.destroyBlock(IMPORTER);
        helper.assertItemEntityPresent(PikoItems.PIPE_FILTER.get(), IMPORTER, 2);
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------------------- exportateur

    /**
     * Un exportateur d'avant le filtre Piko : sa balise {@code filter} (un lingot de fer nu, ecrit comme l'ancien code l'ecrivait). Il envoie le
     * fer nu, exactement comme avant : ni le fer nomme (composants differents), ni l'or.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void oldExporterWithABareItemKeepsItsExactBehaviour(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ExporterBlockEntity exporter = exporter(helper, false);
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        ItemStackHandler oldSlots = new ItemStackHandler(2);
        oldSlots.setStackInSlot(ExporterBlockEntity.FILTER_SLOT, new ItemStack(Items.IRON_INGOT));
        CompoundTag old = exporter.saveWithoutMetadata(registries);
        old.put("filter", oldSlots.serializeNBT(registries));
        old.remove("filter_next");
        exporter.loadWithComponents(old, registries);
        helper.assertTrue(exporter.filter().getStackInSlot(0).is(Items.IRON_INGOT), "le filtre se relit");
        ChestBlockEntity chest = helper.getBlockEntity(TARGET);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> {
            stock(helper, new ItemStack(Items.IRON_INGOT, 20));
            stock(helper, named(Items.IRON_INGOT, "Fer nomme").copyWithCount(5));
            stock(helper, new ItemStack(Items.GOLD_INGOT, 10));
        }).thenWaitUntil(() -> helper.assertTrue(count(chest, Items.IRON_INGOT) == 20, "20 lingots de fer : " + count(chest, Items.IRON_INGOT)))
                .thenIdle(40).thenExecute(() -> {
                    helper.assertTrue(count(chest, Items.IRON_INGOT) == 20 && count(chest, Items.GOLD_INGOT) == 0, "ni or, ni fer nomme");
                    helper.assertTrue(stockOf(helper, Items.IRON_INGOT) == 5, "les 5 lingots nommes restent au reseau");
                    helper.assertTrue(exporter.guiValue(GuiValue.FILTER_BLOCKED) == 0, "rien de bloque");
                }).thenSucceed();
    }

    /**
     * Un exportateur a filtre Piko qui fait fabriquer un liquide, ses deux rangs a 0 (un filtre d'une seule case) : relu, il compte encore en
     * mB. La balise {@code craft_fluid} s'ecrivait seulement quand un rang n'etait pas 0.
     */
    @GameTest(template = "empty5")
    public static void exporterKeepsItsFluidCraftAfterReload(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ExporterBlockEntity exporter = exporter(helper, true);
        exporter.filter().setStackInSlot(ExporterBlockEntity.FILTER_SLOT, filter(PikoFilter.EMPTY.with(0, new ItemStack(Items.WATER_BUCKET))));
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        CompoundTag tag = exporter.saveWithoutMetadata(registries);
        tag.putBoolean("craft_fluid", true);
        tag.remove("filter_next");
        tag.remove("craft_next");
        exporter.loadWithComponents(tag, registries);
        helper.assertTrue(exporter.guiValue(GuiValue.CRAFT_FLUID) == 1, "la fabrication suivie est un liquide");
        CompoundTag saved = exporter.saveWithoutMetadata(registries);
        helper.assertTrue(saved.getBoolean("craft_fluid"), "la balise s'ecrit meme avec les deux rangs a 0 : " + saved);
        // un exportateur neuf (comme apres un rechargement du troncon), relu depuis la balise sauvegardee
        ExporterBlockEntity reloaded = new ExporterBlockEntity(helper.absolutePos(EXPORTER), exporter.getBlockState());
        reloaded.loadWithComponents(saved, registries);
        helper.assertTrue(reloaded.guiValue(GuiValue.CRAFT_FLUID) == 1, "relu, il compte encore en mB");
        helper.succeed();
    }

    /** Deux objets dans le filtre : l'exportateur les envoie a tour de role, 16 de l'un puis 16 de l'autre. */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void exporterSendsTheEntriesOfAFilterInTurn(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ExporterBlockEntity exporter = exporter(helper, false);
        exporter.filter().setStackInSlot(0, filter(PikoFilter.EMPTY.with(0, new ItemStack(Items.IRON_INGOT)).with(7, new ItemStack(Items.GOLD_INGOT))));
        ChestBlockEntity chest = helper.getBlockEntity(TARGET);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> {
            stock(helper, new ItemStack(Items.IRON_INGOT, 32));
            stock(helper, new ItemStack(Items.GOLD_INGOT, 32));
            stock(helper, new ItemStack(Items.DIRT, 32));
        }).thenWaitUntil(() -> helper.assertTrue(count(chest, Items.IRON_INGOT) + count(chest, Items.GOLD_INGOT) >= 32, "deux passages"))
                .thenExecute(() -> helper.assertTrue(count(chest, Items.IRON_INGOT) == 16 && count(chest, Items.GOLD_INGOT) == 16,
                        "a tour de role : 16 et 16, pas 32 du premier : " + count(chest, Items.IRON_INGOT) + " " + count(chest, Items.GOLD_INGOT)))
                .thenWaitUntil(() -> helper.assertTrue(count(chest, Items.IRON_INGOT) == 32 && count(chest, Items.GOLD_INGOT) == 32, "tout est sorti"))
                .thenExecute(() -> helper.assertTrue(count(chest, Items.DIRT) == 0 && stockOf(helper, Items.DIRT) == 32, "la terre reste"))
                .thenSucceed();
    }

    /**
     * Une etiquette et le mode « objet seul » : « #c:ingots » envoie l'or (le modele est du fer) ; une epee nue dans le filtre envoie l'epee
     * nommee du reseau. La terre reste.
     */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void exporterFollowsTagsAndIgnoresComponents(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ExporterBlockEntity exporter = exporter(helper, false);
        PikoFilter piko = PikoFilter.EMPTY.with(0, new ItemStack(Items.IRON_INGOT)).withTag(0, new SlotTag(0, INGOTS, false))
                .with(1, new ItemStack(Items.DIAMOND_SWORD));
        exporter.filter().setStackInSlot(0, filter(piko));
        ChestBlockEntity chest = helper.getBlockEntity(TARGET);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> {
            stock(helper, new ItemStack(Items.GOLD_INGOT, 5));
            stock(helper, new ItemStack(Items.DIRT, 3));
            stock(helper, named(Items.DIAMOND_SWORD, "Excalibur"));
        }).thenWaitUntil(() -> {
            helper.assertTrue(count(chest, Items.GOLD_INGOT) == 5, "l'or porte l'etiquette c:ingots : " + count(chest, Items.GOLD_INGOT));
            helper.assertTrue(count(chest, Items.DIAMOND_SWORD) == 1, "l'epee nommee passe pour une epee : " + count(chest, Items.DIAMOND_SWORD));
        }).thenIdle(30).thenExecute(() -> helper.assertTrue(count(chest, Items.DIRT) == 0 && stockOf(helper, Items.DIRT) == 3, "la terre reste"))
                .thenSucceed();
    }

    /** Composants exacts : l'epee nue du filtre ne fait pas sortir l'epee nommee. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void exactExporterLeavesOtherVariants(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ExporterBlockEntity exporter = exporter(helper, false);
        exporter.filter().setStackInSlot(0, filter(PikoFilter.EMPTY.with(0, new ItemStack(Items.DIAMOND_SWORD)).withExact(true)));
        ChestBlockEntity chest = helper.getBlockEntity(TARGET);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, named(Items.DIAMOND_SWORD, "Excalibur")))
                .thenIdle(50).thenExecute(() -> helper.assertTrue(count(chest, Items.DIAMOND_SWORD) == 0, "l'epee nommee reste au reseau"))
                .thenExecute(() -> stock(helper, new ItemStack(Items.DIAMOND_SWORD)))
                .thenWaitUntil(() -> helper.assertTrue(count(chest, Items.DIAMOND_SWORD) == 1, "l'epee nue sort"))
                .thenExecute(() -> helper.assertTrue(stockOf(helper, Items.DIAMOND_SWORD) == 1, "la nommee est toujours la"))
                .thenSucceed();
    }

    /** Une liste noire sur un exportateur n'exporte rien (« tout sauf ceci » viderait le reseau), et l'ecran le dit. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void blacklistExporterExportsNothing(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ExporterBlockEntity exporter = exporter(helper, false);
        exporter.filter().setStackInSlot(0, filter(PikoFilter.EMPTY.with(0, new ItemStack(Items.DIRT)).withBlacklist(true)));
        ChestBlockEntity chest = helper.getBlockEntity(TARGET);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> stock(helper, new ItemStack(Items.IRON_INGOT, 10)))
                .thenIdle(50).thenExecute(() -> {
                    helper.assertTrue(chest.isEmpty(), "rien ne sort");
                    helper.assertTrue(exporter.guiValue(GuiValue.FILTER_BLOCKED) == 1, "l'ecran dit la liste noire");
                }).thenSucceed();
    }

    /** Un seau d'eau dans le filtre Piko : l'exportateur remplit le reservoir ; une etiquette de liquide « c:water » aussi. */
    @GameTest(template = "empty5", timeoutTicks = 300)
    public static void exporterSendsTheFluidsOfAFilter(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.fluidDisk(helper);
        ExporterBlockEntity exporter = exporter(helper, true);
        exporter.filter().setStackInSlot(0, filter(PikoFilter.EMPTY.with(0, new ItemStack(Items.DIRT)).with(1, new ItemStack(Items.WATER_BUCKET))));
        TankBlockEntity tank = helper.getBlockEntity(TARGET);
        helper.startSequence().thenWaitUntil(() -> online(helper))
                .thenExecute(() -> helper.assertTrue(live(helper).insertFluid(new FluidStack(Fluids.WATER, 3_000), false) == 3_000, "3 000 mB d'eau"))
                .thenWaitUntil(() -> helper.assertTrue(tank.tank().getFluidAmount() == 3_000, "le reservoir recoit l'eau : " + tank.tank().getFluidAmount()))
                .thenExecute(() -> {
                    exporter.filter().setStackInSlot(0, filter(PikoFilter.EMPTY.with(3, new ItemStack(Items.WATER_BUCKET)).withTag(3, new SlotTag(0, WATER, true))));
                    helper.assertTrue(live(helper).insertFluid(new FluidStack(Fluids.WATER, 2_000), false) == 2_000, "2 000 mB de plus");
                })
                .thenWaitUntil(() -> helper.assertTrue(tank.tank().getFluidAmount() == 5_000, "l'etiquette c:water l'envoie aussi : " + tank.tank().getFluidAmount()))
                .thenSucceed();
    }

    // ------------------------------------------------------------------------------------------------------------- ecran du filtre

    /**
     * L'ecran du filtre : un clic y pose le modele ; clic droit main vide : les etiquettes de l'objet, une a une, puis plus aucune ; le bouton
     * « composants exacts » ; et un nouveau modele repart sans etiquette. Tout est ecrit dans l'objet tenu.
     */
    @GameTest(template = "empty")
    public static void filterMenuCyclesTheTagsOfASlot(GameTestHelper helper) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_filtre_etiquettes", GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.PIPE_FILTER.get()));
        PikoFilterMenu menu = new PikoFilterMenu(3, player.getInventory(), InteractionHand.MAIN_HAND);
        player.containerMenu = menu;
        menu.setCarried(new ItemStack(Items.IRON_ORE, 5));
        menu.clicked(10, 0, ClickType.PICKUP, player);
        menu.setCarried(ItemStack.EMPTY);
        PikoFilter filter = PikoFilterItem.filter(player.getMainHandItem());
        helper.assertTrue(filter.get(10).is(Items.IRON_ORE) && filter.tag(10) == null, "le modele est pose, sans etiquette");
        List<SlotTag> choices = PikoFilter.WORLD.tagsOf(new ItemStack(Items.IRON_ORE));
        helper.assertTrue(choices.stream().anyMatch(t -> t.id().equals(ORES)), "le minerai de fer porte c:ores : " + choices);
        for (SlotTag expected : choices) {
            menu.clicked(10, 1, ClickType.PICKUP, player);
            SlotTag tag = PikoFilterItem.filter(player.getMainHandItem()).tag(10);
            helper.assertTrue(tag != null && tag.sameTag(expected), "clic droit : " + expected.id() + " attendu, " + tag);
            helper.assertTrue(menu.hasTag(10) && menu.shownTag(10) != null && menu.shownTag(10).sameTag(expected), "l'ecran voit la meme etiquette");
        }
        menu.clicked(10, 1, ClickType.PICKUP, player);
        helper.assertTrue(PikoFilterItem.filter(player.getMainHandItem()).tag(10) == null && !menu.hasTag(10), "apres la derniere : aucune");
        menu.clicked(10, 1, ClickType.PICKUP, player);
        helper.assertTrue(PikoFilterItem.filter(player.getMainHandItem()).tag(10) != null, "et on recommence");
        menu.setCarried(new ItemStack(Items.STONE));
        menu.clicked(10, 0, ClickType.PICKUP, player);
        menu.setCarried(ItemStack.EMPTY);
        helper.assertTrue(PikoFilterItem.filter(player.getMainHandItem()).tag(10) == null, "un nouveau modele repart sans etiquette");
        menu.clicked(5, 1, ClickType.PICKUP, player);
        helper.assertTrue(PikoFilterItem.filter(player.getMainHandItem()).count() == 1, "clic droit sur une case vide : rien");
        menu.clickMenuButton(player, PikoFilterMenu.TOGGLE_EXACT);
        menu.clickMenuButton(player, PikoFilterMenu.TOGGLE);
        PikoFilter after = PikoFilterItem.filter(player.getMainHandItem());
        helper.assertTrue(after.exact() && after.blacklist() && menu.isExact() && menu.isBlacklist(), "les deux boutons");
        helper.assertTrue(menu.slots.size() == PikoFilter.SIZE + 36, "18 cases fantomes et l'inventaire");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------------------- casse et objets

    /** Casse de l'exportateur : son filtre Piko tombe comme un objet, avec son reglage. */
    @GameTest(template = "empty5")
    public static void brokenExporterDropsItsPikoFilter(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ExporterBlockEntity exporter = exporter(helper, false);
        PikoFilter piko = PikoFilter.EMPTY.with(0, new ItemStack(Items.IRON_INGOT)).withTag(0, new SlotTag(0, INGOTS, false));
        exporter.filter().setStackInSlot(0, filter(piko));
        helper.destroyBlock(EXPORTER);
        helper.assertTrue(helper.getEntities(EntityType.ITEM, EXPORTER, 2).stream()
                .anyMatch(e -> piko.equals(PikoFilterItem.filterOf(e.getItem()))), "le filtre tombe, avec son etiquette");
        helper.succeed();
    }
}

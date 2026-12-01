package fr.piko.test;

import static fr.piko.test.AutocraftGameTests.fakePlayer;
import static fr.piko.test.AutocraftGameTests.key;
import static fr.piko.test.AutocraftGameTests.live;

import fr.piko.Piko;
import fr.piko.network.CraftingTerminalFillPayload;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingPattern;
import fr.piko.storage.CraftingProcessorBlockEntity;
import fr.piko.storage.CraftingTerminalMenu;
import fr.piko.storage.MolecularAssemblerBlockEntity;
import fr.piko.storage.PatternEncoderBlockEntity;
import fr.piko.storage.PatternEncoderMenu;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.craft.CraftRateLimiter;
import fr.piko.storage.craft.CraftingService;
import fr.piko.storage.craft.CraftingService.Launch;
import fr.piko.storage.craft.CraftingService.Status;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les liquides du reseau a la place des seaux (fiche 6) : la case « Liquides » de l'encodeur, le gateau fait au lait du reseau par le
 * processeur et par l'assembleur moleculaire, le liquide puis les seaux pleins, l'ancien motif qui prend les seaux, la boucle du terminal
 * qui remplit ses seaux vides, le « + » de JEI qui remplit un seau vide, et l'assembleur casse qui ne laisse tomber aucun seau.
 * Le lait liquide de NeoForge est active par Piko : avec ou sans Create, il existe.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class BucketFluidGameTests {
    private static final BlockPos ENCODER = new BlockPos(3, 1, 3);
    /** Les cases de seaux de lait du gateau : la rangee du haut. */
    private static final int MILK_CELLS = 0b111;

    private static FluidStack milk(int millibuckets) {
        return new FluidStack(NeoForgeMod.MILK.get(), millibuckets);
    }

    private static long milkIn(StorageNetwork network) {
        return network.fluidAmount(milk(1));
    }

    private static long stock(GameTestHelper helper, Item item) {
        return StorageGameTests.stock(live(helper), item);
    }

    /** Le gateau : trois seaux de lait, deux sucres autour d'un oeuf, trois bles. */
    private static ItemStack cakeCell(int i) {
        return switch (i) {
            case 0, 1, 2 -> new ItemStack(Items.MILK_BUCKET);
            case 3, 5 -> new ItemStack(Items.SUGAR);
            case 4 -> new ItemStack(Items.EGG);
            default -> new ItemStack(Items.WHEAT);
        };
    }

    private static List<ItemStack> cakeGrid() {
        List<ItemStack> cells = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            cells.add(cakeCell(i));
        }
        return cells;
    }

    /** Un encodeur pose, un joueur a cote et son menu ouvert, la grille du gateau et des motifs vierges. */
    private record Encoder(PatternEncoderBlockEntity encoder, ServerPlayer player, PatternEncoderMenu menu) {
        boolean press(int button) {
            return menu.clickMenuButton(player, button);
        }

        CraftingPattern engraved() {
            return encoder.items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT).get(PikoDataComponents.CRAFTING_PATTERN.get());
        }
    }

    private static Encoder cakeEncoder(GameTestHelper helper, String name) {
        helper.setBlock(ENCODER, PikoBlocks.PATTERN_ENCODER.get());
        PatternEncoderBlockEntity encoder = helper.getBlockEntity(ENCODER);
        ServerPlayer player = fakePlayer(helper, name, GameType.SURVIVAL);
        Vec3 near = helper.absoluteVec(new Vec3(3.5, 1, 2.5));
        player.moveTo(near.x, near.y, near.z);
        PatternEncoderMenu menu = new PatternEncoderMenu(9, player.getInventory(), helper.absolutePos(ENCODER));
        player.containerMenu = menu;
        List<ItemStack> grid = cakeGrid();
        for (int i = 0; i < 9; i++) {
            encoder.grid().set(i, grid.get(i));
        }
        encoder.items().setStackInSlot(PatternEncoderBlockEntity.BLANK, new ItemStack(PikoItems.BLANK_PATTERN.get(), 4));
        return new Encoder(encoder, player, menu);
    }

    /** Le motif du gateau grave par les boutons de l'encodeur, la case Liquides cochee (son reglage d'un encodeur neuf). */
    private static ItemStack engravedCake(GameTestHelper helper) {
        Encoder bench = cakeEncoder(helper, "piko_seau_graveur");
        helper.assertTrue(bench.encoder().fluids(), "Liquides est cochee sur un encodeur neuf");
        helper.assertTrue(bench.press(PatternEncoderMenu.ENCODE), "le motif du gateau est grave");
        ItemStack stack = bench.encoder().items().getStackInSlot(PatternEncoderBlockEntity.OUTPUT).copy();
        helper.assertTrue(bench.engraved() != null && bench.engraved().fluidCells() == MILK_CELLS, "les trois seaux de lait prennent le lait du reseau");
        return stack;
    }

    /** Les ingredients secs de {@code cakes} gateaux, au reseau. */
    private static void dryIngredients(StorageNetwork network, int cakes) {
        network.insert(new ItemStack(Items.SUGAR, 2 * cakes), false);
        network.insert(new ItemStack(Items.EGG, cakes), false);
        network.insert(new ItemStack(Items.WHEAT, 3 * cakes), false);
    }

    /** Le reseau avec un disque de liquides et le processeur, qui ne porte que {@code pattern}. */
    private static CraftingProcessorBlockEntity processorWith(GameTestHelper helper, ItemStack pattern) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.fluidDisk(helper);
        CraftingProcessorBlockEntity processor = StorageGameTests.processor(helper);
        for (int i = 0; i < CraftingProcessorBlockEntity.PATTERNS; i++) {
            processor.guiItems().setStackInSlot(i, ItemStack.EMPTY);
        }
        processor.guiItems().setStackInSlot(0, pattern);
        return processor;
    }

    private static void launchCake(GameTestHelper helper) {
        Launch launch = CraftingService.launch(helper.getLevel(), live(helper), key(Items.CAKE), 1, null, null);
        helper.assertTrue(launch.status() == Status.STARTED, "le gateau est lance : " + launch.status() + " " + launch.message().getString());
    }

    /** La case Liquides : cochee par defaut, gravee seulement dans l'onglet etabli, et cochee sur un encodeur sauve avant elle. */
    @GameTest(template = "empty5")
    public static void encoderEngravesTheFluidCells(GameTestHelper helper) {
        Encoder b = cakeEncoder(helper, "piko_seau_encodeur");
        helper.assertTrue(b.encoder().fluids() && b.menu().fluids(), "cochee par defaut");
        helper.assertTrue(b.press(PatternEncoderMenu.ENCODE) && b.engraved().fluidCells() == MILK_CELLS, "les trois seaux de lait : " + b.engraved());
        helper.assertTrue(b.press(PatternEncoderMenu.TOGGLE_FLUIDS) && !b.encoder().fluids(), "decochee");
        helper.assertTrue(b.press(PatternEncoderMenu.ENCODE) && b.engraved().fluidCells() == 0, "sans liquide, les seaux restent des seaux");

        // une grille sans seau n'a aucune case de liquide, cochee ou non
        b.press(PatternEncoderMenu.TOGGLE_FLUIDS);
        b.press(PatternEncoderMenu.CLEAR);
        b.encoder().setGrid(0, new ItemStack(Items.OAK_PLANKS));
        b.encoder().setGrid(3, new ItemStack(Items.OAK_PLANKS));
        helper.assertTrue(b.press(PatternEncoderMenu.ENCODE) && b.engraved().result().is(Items.STICK) && b.engraved().fluidCells() == 0,
                "des batons : aucune case de liquide : " + b.engraved());

        // l'onglet traitement n'a pas de case Liquides
        b.press(PatternEncoderMenu.MODE_PROCESSING);
        helper.assertFalse(b.press(PatternEncoderMenu.TOGGLE_FLUIDS), "dans l'onglet traitement, Liquides ne fait rien");
        helper.assertTrue(b.encoder().fluids(), "toujours cochee");

        // le reglage se sauve ; un encodeur d'avant la case (sans la cle) la trouve cochee
        var registries = helper.getLevel().registryAccess();
        b.press(PatternEncoderMenu.MODE_CRAFTING);
        b.press(PatternEncoderMenu.TOGGLE_FLUIDS);
        CompoundTag saved = b.encoder().saveWithoutMetadata(registries);
        helper.assertTrue(saved.contains("fluids") && !saved.getBoolean("fluids"), "decochee, sauvee : " + saved);
        b.encoder().loadWithComponents(saved, registries);
        helper.assertFalse(b.encoder().fluids(), "relue decochee");
        saved.remove("fluids");
        b.encoder().loadWithComponents(saved, registries);
        helper.assertTrue(b.encoder().fluids(), "un ancien encodeur la trouve cochee");
        helper.succeed();
    }

    /**
     * Le processeur fait un gateau au lait du reseau : 3 000 mB sont pris, aucun seau ne sort ni ne nait, le gateau est range. Le motif
     * est celui que grave l'encodeur, Liquides cochee.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void processorBakesACakeWithNetworkMilk(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = processorWith(helper, engravedCake(helper));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.insertFluid(milk(3_000), false) == 3_000, "3 000 mB de lait au reseau");
            dryIngredients(network, 1);
            launchCake(helper);
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle() && stock(helper, Items.CAKE) == 1, "le gateau n'est pas range")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(milkIn(network) == 0, "le lait est bu : " + milkIn(network));
            helper.assertTrue(stock(helper, Items.BUCKET) == 0 && stock(helper, Items.MILK_BUCKET) == 0,
                    "aucun seau au reseau : " + stock(helper, Items.BUCKET) + " vides, " + stock(helper, Items.MILK_BUCKET) + " de lait");
            helper.assertTrue(stock(helper, Items.SUGAR) == 0 && stock(helper, Items.EGG) == 0 && stock(helper, Items.WHEAT) == 0, "le reste est consomme");
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /** Le lait d'abord, puis les seaux pleins : 2 000 mB et un seau de lait font le gateau, et seul le vrai seau rend un seau vide. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void networkMilkFirstThenFullBuckets(GameTestHelper helper) {
        CraftingProcessorBlockEntity processor = processorWith(helper, engravedCake(helper));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insertFluid(milk(2_000), false);
            helper.assertTrue(network.insert(new ItemStack(Items.MILK_BUCKET, 2), false).isEmpty(), "2 seaux de lait au reseau");
            dryIngredients(network, 1);
            launchCake(helper);
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle() && stock(helper, Items.CAKE) == 1, "le gateau n'est pas range")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(milkIn(network) == 0, "tout le lait liquide sert d'abord : " + milkIn(network));
            helper.assertTrue(stock(helper, Items.MILK_BUCKET) == 1, "un seul seau de lait pris : " + stock(helper, Items.MILK_BUCKET));
            helper.assertTrue(stock(helper, Items.BUCKET) == 1, "son seau vide revient : " + stock(helper, Items.BUCKET));
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /** Un motif d'avant la case (ou grave sans elle) prend les seaux pleins, pas le lait : les trois seaux vides reviennent au reseau. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void oldPatternTakesTheBuckets(GameTestHelper helper) {
        Map<Integer, Item> cells = Map.of(0, Items.MILK_BUCKET, 1, Items.MILK_BUCKET, 2, Items.MILK_BUCKET, 3, Items.SUGAR, 4, Items.EGG,
                5, Items.SUGAR, 6, Items.WHEAT, 7, Items.WHEAT, 8, Items.WHEAT);
        ItemStack old = StorageGameTests.pattern(helper, cells);
        helper.assertTrue(old.get(PikoDataComponents.CRAFTING_PATTERN.get()).fluidCells() == 0, "le motif n'a aucune case de liquide");
        CraftingProcessorBlockEntity processor = processorWith(helper, old);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insertFluid(milk(3_000), false);
            network.insert(new ItemStack(Items.MILK_BUCKET, 3), false);
            dryIngredients(network, 1);
            launchCake(helper);
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle() && stock(helper, Items.CAKE) == 1, "le gateau n'est pas range")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(milkIn(network) == 3_000, "le lait liquide n'est pas touche : " + milkIn(network));
            helper.assertTrue(stock(helper, Items.MILK_BUCKET) == 0 && stock(helper, Items.BUCKET) == 3,
                    "les 3 seaux de lait sont vides : " + stock(helper, Items.BUCKET));
        }).thenSucceed();
    }

    /** Par le fournisseur et l'assembleur moleculaire : le meme gateau, au lait du reseau, sans aucun seau. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void assemblerBakesACakeWithNetworkMilk(GameTestHelper helper) {
        ItemStack cake = engravedCake(helper);
        CraftingProcessorBlockEntity processor = processorWith(helper, ItemStack.EMPTY);
        AutocraftMachineGameTests.provider(helper, AutocraftAssemblerGameTests.PROVIDER, Direction.EAST, cake);
        helper.setBlock(AutocraftAssemblerGameTests.ASSEMBLER, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(AutocraftAssemblerGameTests.ASSEMBLER);
        assembler.getEnergy().setStored(assembler.getEnergy().getMaxEnergyStored());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insertFluid(milk(3_000), false);
            dryIngredients(network, 1);
            launchCake(helper);
        }).thenWaitUntil(() -> helper.assertTrue(processor.isIdle() && stock(helper, Items.CAKE) == 1, "le gateau n'est pas range")).thenExecute(() -> {
            helper.assertTrue(milkIn(live(helper)) == 0, "le lait est bu : " + milkIn(live(helper)));
            helper.assertTrue(stock(helper, Items.BUCKET) == 0 && stock(helper, Items.MILK_BUCKET) == 0, "aucun seau au reseau");
            helper.assertTrue(assembler.buffer().isEmpty() && !assembler.isBusy(), "l'assembleur a tout rendu : " + assembler.buffer());
            helper.assertEntityNotPresent(EntityType.ITEM);
        }).thenSucceed();
    }

    /**
     * Un assembleur casse en pleine fabrication d'une grille au lait du reseau : le lait revient au reseau par le fournisseur, les
     * ingredients secs tombent, et aucun seau (ni plein ni vide) ne tombe.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void brokenAssemblerGivesItsMilkBackWithoutBucket(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.fluidDisk(helper);
        AutocraftMachineGameTests.provider(helper, AutocraftAssemblerGameTests.PROVIDER, Direction.EAST);
        helper.setBlock(AutocraftAssemblerGameTests.ASSEMBLER, PikoBlocks.MOLECULAR_ASSEMBLER.get());
        MolecularAssemblerBlockEntity assembler = helper.getBlockEntity(AutocraftAssemblerGameTests.ASSEMBLER);
        assembler.getEnergy().setStored(assembler.getEnergy().getMaxEnergyStored());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(live(helper).isActive(), "reseau")).thenExecute(() -> {
            helper.assertTrue(assembler.accept(cakeGrid(), MILK_CELLS, Direction.WEST), "la grille au lait est acceptee");
            helper.getLevel().destroyBlock(helper.absolutePos(AutocraftAssemblerGameTests.ASSEMBLER), true);
        }).thenIdle(2).thenExecute(() -> {
            helper.assertTrue(milkIn(live(helper)) == 3_000, "le lait revient au reseau : " + milkIn(live(helper)));
            helper.assertTrue(dropped(helper, Items.MILK_BUCKET) == 0 && dropped(helper, Items.BUCKET) == 0, "aucun seau ne tombe");
            helper.assertTrue(dropped(helper, Items.SUGAR) == 2 && dropped(helper, Items.EGG) == 1 && dropped(helper, Items.WHEAT) == 3,
                    "les ingredients secs tombent");
        }).thenSucceed();
    }

    private static int dropped(GameTestHelper helper, Item item) {
        return AutocraftGameTests.itemsOf(helper, item).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    /**
     * La boucle du terminal (« tout fabriquer ») : chaque seau de lait vide garde sa case et s'y remplit du lait du reseau (3 000 mB, un
     * gateau). Sans lait, le seau vide est rendu et la case reprend un seau plein du reseau (il n'y en a qu'un) : un deuxieme gateau, puis
     * la grille n'a plus que ce seau, la boucle s'arrete. Aucun seau n'est cree : 3 de la grille plus 1 du reseau, 4 a la fin.
     */
    @GameTest(template = "empty5")
    public static void terminalRefillsItsBucketsWithNetworkMilk(GameTestHelper helper) {
        CraftingTerminalGameTests.Bench b = CraftingTerminalGameTests.bench(helper, "piko_seau_terminal");
        AutocraftMachineGameTests.fluidDisk(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(b.network().isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.insertFluid(milk(3_000), false) == 3_000, "3 000 mB de lait au reseau");
            network.insert(new ItemStack(Items.MILK_BUCKET), false);
            dryIngredients(network, 2);
            Map<Integer, ItemStack> grid = new HashMap<>();
            for (int i = 0; i < 9; i++) {
                grid.put(i, cakeCell(i));
            }
            CraftingTerminalGameTests.grid(b, grid);
            helper.assertTrue(b.menu().clickMenuButton(b.player(), CraftingTerminalMenu.BUTTON_CRAFT_ALL), "tout fabriquer");

            helper.assertTrue(held(b.player(), Items.CAKE) == 2, "deux gateaux : " + held(b.player(), Items.CAKE));
            helper.assertTrue(milkIn(network) == 0 && stock(helper, Items.MILK_BUCKET) == 0, "le lait et le seau plein du reseau sont pris");
            helper.assertTrue(held(b.player(), Items.BUCKET) == 3, "les 3 seaux vides du deuxieme gateau sont rendus : " + held(b.player(), Items.BUCKET));
            helper.assertTrue(cell(b, 0).is(Items.MILK_BUCKET) && cell(b, 1).isEmpty() && cell(b, 2).isEmpty(),
                    "la case 0 a repris le seau plein du reseau : " + cell(b, 0) + " " + cell(b, 1) + " " + cell(b, 2));
            helper.assertTrue(held(b.player(), Items.MILK_BUCKET) == 0 && stock(helper, Items.BUCKET) == 0, "aucun autre seau");
        }).thenSucceed();
    }

    private static ItemStack cell(CraftingTerminalGameTests.Bench b, int index) {
        return b.terminal().grid().getStackInSlot(index);
    }

    private static int held(ServerPlayer player, Item item) {
        int total = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /**
     * Le « + » de JEI pour le gateau : un seau de lait du reseau d'abord, puis, faute de seau plein, un seau vide du reseau puis un de
     * l'inventaire, chacun rempli de 1 000 mB du lait du reseau. Le terminal ne cree aucun seau.
     */
    @GameTest(template = "empty5")
    public static void jeiFillFillsEmptyBucketsWithNetworkMilk(GameTestHelper helper) {
        CraftingTerminalGameTests.Bench b = CraftingTerminalGameTests.bench(helper, "piko_seau_jei");
        AutocraftMachineGameTests.fluidDisk(helper);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(b.network().isActive(), "reseau")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insertFluid(milk(2_500), false);
            network.insert(new ItemStack(Items.MILK_BUCKET), false);
            network.insert(new ItemStack(Items.BUCKET), false);
            dryIngredients(network, 1);
            b.player().getInventory().items.set(9, new ItemStack(Items.BUCKET));
            List<List<ItemStack>> cases = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                cases.add(List.of(cakeCell(i)));
            }
            CraftRateLimiter.forget(b.player().getUUID());
            CraftingTerminalFillPayload.apply(b.player(), new CraftingTerminalFillPayload(7, cases, 1));

            for (int i = 0; i < 9; i++) {
                helper.assertTrue(ItemStack.isSameItem(cell(b, i), cakeCell(i)) && cell(b, i).getCount() == 1, "case " + i + " : " + cell(b, i));
            }
            helper.assertTrue(milkIn(network) == 500, "deux seaux remplis : 2 000 mB pris : " + milkIn(network));
            helper.assertTrue(stock(helper, Items.MILK_BUCKET) == 0 && stock(helper, Items.BUCKET) == 0, "le seau plein et le seau vide du reseau sont pris");
            helper.assertTrue(held(b.player(), Items.BUCKET) == 0, "le seau vide de l'inventaire est pris");
            helper.assertTrue(b.menu().getSlot(CraftingTerminalMenu.RESULT_SLOT).getItem().is(Items.CAKE), "l'apercu montre le gateau");
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).isEmpty(), "rien ne tombe");
        }).thenSucceed();
    }
}

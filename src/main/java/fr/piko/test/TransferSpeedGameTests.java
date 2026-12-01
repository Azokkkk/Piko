package fr.piko.test;

import fr.piko.Piko;
import fr.piko.compat.mekanism.MekanismChemicals;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.filter.PikoFilter;
import fr.piko.filter.PikoFilterItem;
import fr.piko.menu.MachineMenu;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.ExporterBlockEntity;
import fr.piko.storage.ImporterBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.TransferBlock;
import fr.piko.storage.TransferSpeed;
import java.util.List;
import java.util.function.LongSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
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
 * L'Amelioration de vitesse dans l'importateur et l'exportateur. Un passage toutes les 10 ticks, comme avant ; ce
 * qu'il deplace suit la table des machines (16, 24 ... 160 objets ; 1 000 ... 10 000 mB), 8 cartes au plus.
 * <p>
 * Le reseau de {@link StorageGameTests#buildNetwork} ; le bloc de transfert au-dessus du cable (importateur) ou de l'ordinateur (exportateur),
 * tourne vers le haut, sa source ou sa cible au-dessus de lui.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class TransferSpeedGameTests {
    static final BlockPos IMPORTER = StorageGameTests.CABLE.above();
    static final BlockPos SOURCE = IMPORTER.above();
    static final BlockPos EXPORTER = StorageGameTests.CONTROLLER.above();
    static final BlockPos TARGET = EXPORTER.above();

    private static ItemStack cards(int count) {
        return new ItemStack(PikoItems.SPEED_UPGRADE.get(), count);
    }

    private static ImporterBlockEntity importer(GameTestHelper helper, int cards) {
        helper.setBlock(IMPORTER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        ImporterBlockEntity importer = helper.getBlockEntity(IMPORTER);
        if (cards > 0) {
            importer.guiItems().setStackInSlot(ImporterBlockEntity.SPEED_SLOT, cards(cards));
        }
        return importer;
    }

    private static ExporterBlockEntity exporter(GameTestHelper helper, ItemStack filter, int cards) {
        helper.setBlock(EXPORTER, PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        ExporterBlockEntity exporter = helper.getBlockEntity(EXPORTER);
        exporter.filter().setStackInSlot(ExporterBlockEntity.FILTER_SLOT, filter);
        if (cards > 0) {
            exporter.filter().setStackInSlot(ExporterBlockEntity.SPEED_SLOT, cards(cards));
        }
        return exporter;
    }

    /** Un disque de liquides de 64 seaux en plus, dans la troisieme case du lecteur. */
    private static void fluidDisk(GameTestHelper helper) {
        DiskDriveBlockEntity drive = helper.getBlockEntity(StorageGameTests.DRIVE);
        drive.disks().setStackInSlot(2, new ItemStack(PikoItems.FLUID_DISK_64.get()));
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos, Item item, int stacks) {
        helper.setBlock(pos, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(pos);
        for (int i = 0; i < stacks; i++) {
            chest.setItem(i, new ItemStack(item, 64));
        }
        return chest;
    }

    private static void online(GameTestHelper helper) {
        helper.assertTrue(AutocraftGameTests.live(helper) != null && AutocraftGameTests.live(helper).isActive(), "reseau en ligne");
    }

    /**
     * Le premier passage qui deplace quelque chose : {@code moved} (ce qui a bouge depuis le debut) doit alors valoir {@code expected}. Un
     * passage tient dans un tick ; on lit a chaque tick, donc jamais deux passages a la fois.
     */
    private static void firstPass(GameTestHelper helper, LongSupplier moved, long expected, String what) {
        long[] seen = {-1};
        helper.onEachTick(() -> {
            long now = moved.getAsLong();
            if (seen[0] < 0 && now > 0) {
                seen[0] = now;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0] >= 0, what + " : rien n'a encore bouge");
            helper.assertTrue(seen[0] == expected, what + " : " + seen[0] + " au premier passage au lieu de " + expected);
        });
    }

    // ------------------------------------------------------------------------------------------------ importateur

    private static void importerPulls(GameTestHelper helper, int cards, int expected) {
        StorageGameTests.buildNetwork(helper);
        importer(helper, cards);
        ChestBlockEntity source = chest(helper, SOURCE, Items.IRON_INGOT, 5);
        firstPass(helper, () -> 320 - source.countItem(Items.IRON_INGOT), expected, cards + " carte(s)");
    }

    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void importerPullsSixteenWithoutCards(GameTestHelper helper) {
        importerPulls(helper, 0, 16);
    }

    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void importerPullsTwentyFourWithOneCard(GameTestHelper helper) {
        importerPulls(helper, 1, 24);
    }

    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void importerPullsOneHundredSixtyWithEightCards(GameTestHelper helper) {
        importerPulls(helper, 8, 160);
    }

    /** Un bac d'une case (10 000 pierres, une pile par prise, comme un tiroir) rend 160 pierres par passage avec 8 cartes. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void importerDrainsOneBigSlot(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        importer(helper, 8);
        helper.setBlock(SOURCE, PikoTestContent.TEST_BIN.get());
        TestBin bin = TestBin.at(helper.absolutePos(SOURCE));
        bin.fill(Items.STONE, 10_000, false);
        firstPass(helper, () -> 10_000 - bin.count(), 160, "le bac");
    }

    /** Un bac qui promet une pile mais ne rend rien : l'importateur ne tourne pas sans fin, le reseau ne gagne rien, le serveur continue. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void importerSurvivesABinThatGivesNothing(GameTestHelper helper) {
        StorageNetwork network = StorageGameTests.buildNetwork(helper);
        importer(helper, 8);
        helper.setBlock(SOURCE, PikoTestContent.TEST_BIN.get());
        TestBin bin = TestBin.at(helper.absolutePos(SOURCE));
        bin.fill(Items.STONE, 10_000, true);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenIdle(25).thenExecute(() -> {
            helper.assertTrue(bin.pulls() > 0, "l'importateur a bien essaye");
            helper.assertTrue(bin.pulls() <= 3 * ImporterBlockEntity.MAX_PULLS_PER_SLOT, "il s'arrete : " + bin.pulls() + " prises");
            helper.assertTrue(StorageGameTests.stock(network, Items.STONE) == 0, "rien n'entre");
        }).thenSucceed();
    }

    /** Un reservoir de 32 000 mB d'eau : 10 000 mB au premier passage avec 8 cartes. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void importerDrainsMoreFluid(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        fluidDisk(helper);
        importer(helper, 8);
        helper.setBlock(SOURCE, PikoBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(SOURCE);
        tank.tank().fill(new FluidStack(Fluids.WATER, 32_000), IFluidHandler.FluidAction.EXECUTE);
        firstPass(helper, () -> 32_000 - tank.tank().getFluidAmount(), 10_000, "l'eau");
    }

    // ------------------------------------------------------------------------------------------------ exportateur

    /** 500 lingots en stock, 8 cartes : 160 dans le coffre au premier passage, jamais plus de 64 par case. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void exporterSendsOneHundredSixtyWithEightCards(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        exporter(helper, new ItemStack(Items.IRON_INGOT), 8);
        ChestBlockEntity target = chest(helper, TARGET, Items.IRON_INGOT, 0);
        helper.startSequence().thenWaitUntil(() -> online(helper))
                .thenExecute(() -> AutocraftGameTests.live(helper).insert(new ItemStack(Items.IRON_INGOT, 500), false));
        firstPass(helper, () -> {
            for (int i = 0; i < target.getContainerSize(); i++) {
                helper.assertTrue(target.getItem(i).getCount() <= 64, "une pile par case au plus");
            }
            return target.countItem(Items.IRON_INGOT);
        }, 160, "les lingots");
    }

    /** Une epee (qui ne s'empile pas) dans le filtre, 20 en stock : 1 par passage sans carte, 10 avec 8 cartes, une par case. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void exporterSendsTenUnstackables(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        exporter(helper, new ItemStack(Items.IRON_SWORD), 8);
        ChestBlockEntity target = chest(helper, TARGET, Items.IRON_SWORD, 0);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> {
            for (int i = 0; i < 20; i++) {
                AutocraftGameTests.live(helper).insert(new ItemStack(Items.IRON_SWORD), false);
            }
        });
        firstPass(helper, () -> target.countItem(Items.IRON_SWORD), 10, "les epees");
    }

    /** Un filtre Piko fer + or, 8 cartes : 160 lingots de fer au premier passage, puis 160 d'or au suivant (le tour de role tient). */
    @GameTest(template = "empty5", timeoutTicks = 120)
    public static void exporterFilterKeepsItsTurns(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        PikoFilter both = PikoFilter.EMPTY.with(0, new ItemStack(Items.IRON_INGOT)).with(1, new ItemStack(Items.GOLD_INGOT));
        exporter(helper, PikoFilterItem.stackOf(both), 8);
        ChestBlockEntity target = chest(helper, TARGET, Items.IRON_INGOT, 0);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> {
            AutocraftGameTests.live(helper).insert(new ItemStack(Items.IRON_INGOT, 500), false);
            AutocraftGameTests.live(helper).insert(new ItemStack(Items.GOLD_INGOT, 500), false);
        }).thenWaitUntil(() -> helper.assertTrue(target.countItem(Items.IRON_INGOT) + target.countItem(Items.GOLD_INGOT) > 0, "un passage"))
                .thenExecute(() -> helper.assertTrue(target.countItem(Items.IRON_INGOT) == 160 && target.countItem(Items.GOLD_INGOT) == 0,
                        "premier passage : 160 fer : " + target.countItem(Items.IRON_INGOT) + " / " + target.countItem(Items.GOLD_INGOT)))
                .thenWaitUntil(() -> helper.assertTrue(target.countItem(Items.GOLD_INGOT) > 0, "un second passage"))
                .thenExecute(() -> helper.assertTrue(target.countItem(Items.IRON_INGOT) == 160 && target.countItem(Items.GOLD_INGOT) == 160,
                        "second passage : 160 or : " + target.countItem(Items.IRON_INGOT) + " / " + target.countItem(Items.GOLD_INGOT)))
                .thenSucceed();
    }

    /**
     * Relecture : un filtre Piko hors mode exact qui nomme l'epee en fer, 20 epees toutes differentes (usure 1 a 20) dans le reseau, 8 cartes :
     * 10 epees au premier passage, pas une seule (ce qu'un passage envoie se partage entre les variantes d'une meme case du filtre).
     */
    @GameTest(template = "empty5", timeoutTicks = 120)
    public static void exporterSpreadsTheBudgetOverVariants(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        exporter(helper, PikoFilterItem.stackOf(PikoFilter.EMPTY.with(0, new ItemStack(Items.IRON_SWORD))), 8);
        ChestBlockEntity target = chest(helper, TARGET, Items.IRON_SWORD, 0);
        helper.startSequence().thenWaitUntil(() -> online(helper)).thenExecute(() -> {
            for (int i = 0; i < 20; i++) {
                ItemStack sword = new ItemStack(Items.IRON_SWORD);
                sword.setDamageValue(i + 1);
                helper.assertTrue(AutocraftGameTests.live(helper).insert(sword, false).isEmpty(), "l'epee " + i + " entre au reseau");
            }
        });
        firstPass(helper, () -> target.countItem(Items.IRON_SWORD), 10, "les epees toutes differentes");
    }

    /** Un seau d'eau dans le filtre, 20 000 mB en stock, 8 cartes : 10 000 mB dans le reservoir au premier passage. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void exporterSendsMoreFluid(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        fluidDisk(helper);
        exporter(helper, new ItemStack(Items.WATER_BUCKET), 8);
        helper.setBlock(TARGET, PikoBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(TARGET);
        helper.startSequence().thenWaitUntil(() -> online(helper))
                .thenExecute(() -> AutocraftGameTests.live(helper).insertFluid(new FluidStack(Fluids.WATER, 20_000), false));
        firstPass(helper, () -> tank.tank().getFluidAmount(), 10_000, "l'eau");
    }

    // ------------------------------------------------------------------------------------------------ chimie (Mekanism)

    /** Avec Mekanism : 8 cartes, 10 000 mB d'hydrogene au premier passage, a l'import puis a l'export. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void importerMovesMoreChemicals(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        InventoryInterfaceGameTests.network(helper, ChemicalDiskGameTests.chemicalDisk(helper, ChemicalDiskGameTests.HYDROGEN, 0));
        helper.setBlock(ChemicalDiskGameTests.TRANSFER, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.EAST));
        ImporterBlockEntity importer = helper.getBlockEntity(ChemicalDiskGameTests.TRANSFER);
        importer.guiItems().setStackInSlot(ImporterBlockEntity.SPEED_SLOT, cards(8));
        ChemicalDiskGameTests.tank(helper, Direction.WEST);
        long poured = MekanismChemicals.fill(helper.getLevel(), helper.absolutePos(ChemicalDiskGameTests.TANK), Direction.UP,
                ChemicalDiskGameTests.HYDROGEN, 30_000);
        helper.assertTrue(poured == 30_000, "la cuve a recu l'hydrogene : " + poured);
        firstPass(helper, () -> 30_000 - ChemicalDiskGameTests.inTank(helper, ChemicalDiskGameTests.HYDROGEN), 10_000, "l'hydrogene importe");
    }

    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void exporterMovesMoreChemicals(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        InventoryInterfaceGameTests.network(helper, ChemicalDiskGameTests.chemicalDisk(helper, ChemicalDiskGameTests.HYDROGEN, 30_000));
        helper.setBlock(ChemicalDiskGameTests.TRANSFER, PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.EAST));
        ChemicalDiskGameTests.tank(helper, Direction.EAST);
        ItemStack filter = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ChemicalDiskGameTests.BASIC_TANK));
        helper.assertTrue(MekanismChemicals.fill(filter, ChemicalDiskGameTests.HYDROGEN, 1) == 1, "le filtre tient de l'hydrogene");
        ExporterBlockEntity exporter = helper.getBlockEntity(ChemicalDiskGameTests.TRANSFER);
        exporter.filter().setStackInSlot(ExporterBlockEntity.FILTER_SLOT, filter);
        exporter.filter().setStackInSlot(ExporterBlockEntity.SPEED_SLOT, cards(8));
        firstPass(helper, () -> ChemicalDiskGameTests.inTank(helper, ChemicalDiskGameTests.HYDROGEN), 10_000, "l'hydrogene exporte");
    }

    // ------------------------------------------------------------------------------------------------ carte de fabrication

    /**
     * Avec 8 cartes de vitesse, la carte de fabrication marche comme avant : aucun baton en stock, le processeur sait les faire ; elle lance
     * une tache de 64 batons, et l'exportateur la sort dans le coffre.
     */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void craftingCardStillWorksWithSpeedCards(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        AutocraftMachineGameTests.processorWithSticks(helper, false);
        ExporterBlockEntity exporter = exporter(helper, new ItemStack(Items.STICK), 8);
        exporter.filter().setStackInSlot(ExporterBlockEntity.CARD_SLOT, new ItemStack(PikoItems.CRAFTING_CARD.get()));
        ChestBlockEntity target = chest(helper, TARGET, Items.STICK, 0);
        helper.startSequence().thenWaitUntil(() -> online(helper))
                .thenExecute(() -> AutocraftGameTests.live(helper).insert(new ItemStack(Items.OAK_PLANKS, 32), false))
                .thenWaitUntil(() -> helper.assertTrue(exporter.craftJob() != null, "la carte lance une fabrication"))
                .thenWaitUntil(() -> helper.assertTrue(target.countItem(Items.STICK) == 64, "64 batons dans le coffre : " + target.countItem(Items.STICK)))
                .thenSucceed();
    }

    // ------------------------------------------------------------------------------------------------ case, sauvegarde, infobulle

    /**
     * La case de vitesse ne prend que l'Amelioration de vitesse, 8 au plus ; sur l'exportateur, la carte de fabrication n'y va pas, et la
     * vitesse ne va pas dans la case de la carte. Un Maj + clic de 10 cartes en range 8 dans la case de vitesse. Aucune case ne se chevauche.
     */
    @GameTest(template = "empty5")
    public static void speedSlotTakesEightCards(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ImporterBlockEntity importer = importer(helper, 0);
        ExporterBlockEntity exporter = exporter(helper, ItemStack.EMPTY, 0);
        var in = importer.guiItems();
        var out = exporter.filter();
        helper.assertFalse(in.isItemValid(ImporterBlockEntity.SPEED_SLOT, new ItemStack(Items.STONE)), "l'importateur refuse la pierre");
        helper.assertFalse(out.isItemValid(ExporterBlockEntity.SPEED_SLOT, new ItemStack(PikoItems.CRAFTING_CARD.get())),
                "la case de vitesse refuse la carte de fabrication");
        helper.assertFalse(out.isItemValid(ExporterBlockEntity.CARD_SLOT, cards(1)), "la case de la carte refuse la vitesse");
        helper.assertFalse(in.isItemValid(ImporterBlockEntity.FILTER_SLOT, cards(1)), "le filtre de l'importateur refuse la vitesse");
        helper.assertTrue(in.getSlotLimit(ImporterBlockEntity.SPEED_SLOT) == 8 && out.getSlotLimit(ExporterBlockEntity.SPEED_SLOT) == 8, "8 au plus");
        helper.assertTrue(in.insertItem(ImporterBlockEntity.SPEED_SLOT, cards(10), false).getCount() == 2, "10 proposees, 8 prises");
        helper.assertTrue(importer.speedCards() == 8, "l'importateur compte 8 cartes : " + importer.speedCards());

        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_cartes_vitesse", GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, cards(10));
        MachineMenu menu = new MachineMenu(1, player.getInventory(), exporter);
        menu.quickMoveStack(player, menu.slots.size() - 9);
        helper.assertTrue(out.getStackInSlot(ExporterBlockEntity.SPEED_SLOT).getCount() == 8, "le Maj + clic en range 8 dans la case de vitesse");
        helper.assertTrue(exporter.speedCards() == 8, "l'exportateur compte 8 cartes");
        helper.assertTrue(importer.guiLayout().overlaps().isEmpty() && exporter.guiLayout().overlaps().isEmpty(), "aucune case ne se chevauche");
        helper.succeed();
    }

    /** Relecture : Maj + clic de 16 cartes de vitesse dans un exportateur neuf : 8 dans la case de vitesse, 8 restent au joueur, le filtre reste vide. */
    @GameTest(template = "empty5")
    public static void spareSpeedCardsStayWithThePlayer(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ExporterBlockEntity exporter = exporter(helper, ItemStack.EMPTY, 0);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_cartes_en_trop", GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, cards(16));
        MachineMenu menu = new MachineMenu(1, player.getInventory(), exporter);
        menu.quickMoveStack(player, menu.slots.size() - 9);
        helper.assertTrue(exporter.filter().getStackInSlot(ExporterBlockEntity.SPEED_SLOT).getCount() == 8, "8 dans la case de vitesse");
        helper.assertTrue(exporter.filter().getStackInSlot(ExporterBlockEntity.FILTER_SLOT).isEmpty(),
                "le filtre reste vide : " + exporter.filter().getStackInSlot(ExporterBlockEntity.FILTER_SLOT));
        helper.assertTrue(player.getInventory().countItem(PikoItems.SPEED_UPGRADE.get()) == 8,
                "8 restent au joueur : " + player.getInventory().countItem(PikoItems.SPEED_UPGRADE.get()));
        helper.succeed();
    }

    /**
     * Un importateur d'avant (une case : le filtre) et un exportateur d'avant (deux cases : filtre et carte) se relisent sans perte, la case de
     * vitesse vide. Casser un bloc fait tomber ses cartes.
     */
    @GameTest(template = "empty5", timeoutTicks = 40)
    public static void oldTransferBlocksLoad(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        var registries = helper.getLevel().registryAccess();
        ImporterBlockEntity importer = importer(helper, 0);
        ItemStackHandler oneSlot = new ItemStackHandler(1);
        oneSlot.setStackInSlot(0, PikoFilterItem.stackOf(PikoFilter.EMPTY.with(0, new ItemStack(Items.DIRT))));
        CompoundTag oldImporter = new CompoundTag();
        oldImporter.put("filter", oneSlot.serializeNBT(registries));
        importer.loadWithComponents(oldImporter, registries);
        helper.assertTrue(importer.guiItems().getSlots() == 2 && importer.filter() != null, "l'ancien filtre se relit");
        helper.assertTrue(importer.speedCards() == 0, "sans carte");

        ExporterBlockEntity exporter = exporter(helper, ItemStack.EMPTY, 0);
        ItemStackHandler twoSlots = new ItemStackHandler(2);
        twoSlots.setStackInSlot(0, new ItemStack(Items.STONE));
        twoSlots.setStackInSlot(1, new ItemStack(PikoItems.CRAFTING_CARD.get()));
        CompoundTag oldExporter = new CompoundTag();
        oldExporter.put("filter", twoSlots.serializeNBT(registries));
        exporter.loadWithComponents(oldExporter, registries);
        helper.assertTrue(exporter.filter().getSlots() == 3 && exporter.filter().getStackInSlot(0).is(Items.STONE) && exporter.hasCard(),
                "l'ancien filtre et la carte se relisent");
        helper.assertTrue(exporter.speedCards() == 0, "sans carte de vitesse");

        importer.guiItems().setStackInSlot(ImporterBlockEntity.SPEED_SLOT, cards(5));
        CompoundTag saved = importer.saveWithoutMetadata(registries);
        importer.guiItems().setStackInSlot(ImporterBlockEntity.SPEED_SLOT, ItemStack.EMPTY);
        importer.loadWithComponents(saved, registries);
        helper.assertTrue(importer.speedCards() == 5, "les cartes se relisent : " + importer.speedCards());
        helper.destroyBlock(IMPORTER);
        helper.assertItemEntityCountIs(PikoItems.SPEED_UPGRADE.get(), IMPORTER, 2.0, 5);
        helper.succeed();
    }

    /** L'infobulle de l'Amelioration de vitesse dit ce qu'elle fait dans les blocs de transfert ; la case vide de chaque bloc a son texte. */
    @GameTest(template = "empty5")
    public static void speedCardTooltipNamesTransfers(GameTestHelper helper) {
        List<Component> lines = cards(1).getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.Default.NORMAL);
        String expected = Component.translatable("item.piko.speed_upgrade.transfer").getString();
        helper.assertFalse(expected.equals("item.piko.speed_upgrade.transfer"), "la cle a un texte");
        helper.assertTrue(lines.stream().map(Component::getString).anyMatch(expected::equals), "la ligne des blocs de transfert : " + lines);
        helper.assertTrue(expected.contains(String.valueOf(TransferSpeed.amount(ImporterBlockEntity.BATCH, TransferSpeed.MAX_CARDS))),
                "le texte dit 160, comme la table : " + expected);
        String slot = Component.translatable("gui.piko.transfer.speed_slot").getString();
        helper.assertFalse(slot.equals("gui.piko.transfer.speed_slot"), "la case vide a son texte");
        helper.succeed();
    }
}

package fr.piko.test;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.ExporterBlockEntity;
import fr.piko.storage.NetworkEnergy;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.api.storage.StoredItem;
import fr.piko.storage.TransferBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Ordinateur (0,1,1) - cable (1,1,1) - lecteur (2,1,1) ; importeur/exportateur au-dessus du cable, coffre au-dessus. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StorageGameTests {
    static final BlockPos CONTROLLER = new BlockPos(0, 1, 1);
    static final BlockPos CABLE = new BlockPos(1, 1, 1);
    static final BlockPos DRIVE = new BlockPos(2, 1, 1);

    static StorageNetwork buildNetwork(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, PikoBlocks.STORAGE_CONTROLLER.get());
        helper.setBlock(CABLE, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(DRIVE, PikoBlocks.DISK_DRIVE.get());
        StorageControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
        controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        DiskDriveBlockEntity drive = helper.getBlockEntity(DRIVE);
        drive.disks().setStackInSlot(0, new ItemStack(PikoItems.DISK_1K.get()));
        drive.disks().setStackInSlot(1, new ItemStack(PikoItems.DISK_4K.get()));
        return StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(CABLE));
    }

    /**
     * Le reseau n'a aucune energie a donner ({@link NetworkEnergy}) : pas de disque d'energie, et l'ordinateur central ne garde que sa minute
     * (de quoi rester en ligne 1 200 ticks). Ses unites vivent alors sur leur seule batterie : pour les tests qui la mesurent.
     */
    static void withoutNetworkEnergy(GameTestHelper helper) {
        StorageControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
        controller.getEnergy().setStored(NetworkEnergy.CONTROLLER_KEEP);
    }

    @GameTest(template = "empty")
    public static void networkStoresAndReturnsItems(GameTestHelper helper) {
        StorageNetwork network = buildNetwork(helper);
        helper.assertTrue(network != null, "le cable doit trouver l'ordinateur central");
        helper.assertTrue(network.capacity() == 1_024 + 4_096, "capacite = 1k + 4k");
        helper.succeedWhen(() -> {
            helper.assertTrue(network.isActive(), "reseau alimente");
            helper.assertTrue(network.insert(new ItemStack(Items.DIAMOND, 64), false).isEmpty(), "64 diamants acceptes");
            helper.assertTrue(network.list().getFirst().count() == 64, "le terminal voit 64 diamants");
            ItemStack back = network.extract(new ItemStack(Items.DIAMOND), 40, false);
            helper.assertTrue(back.getCount() == 40 && network.used() == 24, "40 retires, 24 restants");
        });
    }

    @GameTest(template = "empty")
    public static void offlineNetworkRefusesItems(GameTestHelper helper) {
        StorageNetwork network = buildNetwork(helper);
        StorageControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
        controller.getEnergy().setStored(0);
        helper.runAfterDelay(3, () -> {
            helper.assertFalse(network.isActive(), "sans energie le reseau est hors ligne");
            helper.assertTrue(network.insert(new ItemStack(Items.DIAMOND, 5), false).getCount() == 5, "rien n'entre hors ligne");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void importerAndExporterMoveItems(GameTestHelper helper) {
        StorageNetwork network = buildNetwork(helper);
        BlockPos importer = CABLE.above();
        BlockPos chestIn = importer.above();
        helper.setBlock(importer, PikoBlocks.IMPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(chestIn, Blocks.CHEST);
        ChestBlockEntity input = helper.getBlockEntity(chestIn);
        input.setItem(0, new ItemStack(Items.IRON_INGOT, 32));

        BlockPos exporter = CONTROLLER.above();
        BlockPos chestOut = exporter.above();
        helper.setBlock(exporter, PikoBlocks.EXPORTER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(chestOut, Blocks.CHEST);
        ExporterBlockEntity exporterEntity = helper.getBlockEntity(exporter);
        exporterEntity.filter().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));
        ChestBlockEntity output = helper.getBlockEntity(chestOut);

        helper.succeedWhen(() -> {
            helper.assertTrue(input.isEmpty(), "l'importeur vide le coffre d'entree");
            helper.assertTrue(output.countItem(Items.IRON_INGOT) == 32, "l'exportateur remplit le coffre de sortie : " + output.countItem(Items.IRON_INGOT));
        });
    }

    /** Terminal sans fil relie a l'ordinateur : il retire des objets a distance, consomme son energie et se ferme hors de portee. */
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void wirelessTerminalReachesNetwork(GameTestHelper helper) {
        StorageNetwork network = buildNetwork(helper);
        net.minecraft.server.level.ServerPlayer player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("piko_sans_fil".getBytes()), "piko_sans_fil"));
        net.minecraft.world.phys.Vec3 near = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        ItemStack terminal = new ItemStack(PikoItems.WIRELESS_TERMINAL.get());
        terminal.set(fr.piko.registry.PikoDataComponents.ENERGY.get(), 1_000);
        terminal.set(fr.piko.registry.PikoDataComponents.WIRELESS_LINK.get(),
                net.minecraft.core.GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(CONTROLLER)));
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, terminal);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(network.isActive(), "reseau alimente")).thenExecute(() -> {
            network.insert(new ItemStack(Items.EMERALD, 5), false);
            fr.piko.storage.TerminalMenu menu = new fr.piko.storage.TerminalMenu(1, player.getInventory(), helper.absolutePos(CONTROLLER),
                    net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(menu.stillValid(player), "a portee et charge : le terminal s'ouvre");
            menu.handleAction(fr.piko.storage.TerminalMenu.EXTRACT_TO_INVENTORY, new ItemStack(Items.EMERALD));
            helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 5, "les 5 emeraudes arrivent dans l'inventaire");
            menu.broadcastChanges();
            helper.assertTrue(fr.piko.storage.WirelessTerminalItem.energy(player.getMainHandItem()) < 1_000, "il consomme son energie");
            player.moveTo(near.x + 100, near.y, near.z);
            helper.assertFalse(menu.stillValid(player), "a 100 blocs, il se ferme");
        }).thenSucceed();
    }

    // --- Fabrication automatique : processeur en (1,1,2), contre le cable ---

    static ItemStack pattern(GameTestHelper helper, java.util.Map<Integer, net.minecraft.world.item.Item> cells) {
        java.util.List<ItemStack> grid = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) {
            grid.add(cells.containsKey(i) ? new ItemStack(cells.get(i)) : ItemStack.EMPTY);
        }
        fr.piko.storage.CraftingPattern encoded = fr.piko.storage.PatternEncoderBlockEntity.preview(helper.getLevel(), grid);
        helper.assertTrue(encoded != null, "la grille correspond a une recette");
        ItemStack stack = new ItemStack(PikoItems.CRAFTING_PATTERN.get());
        stack.set(fr.piko.registry.PikoDataComponents.CRAFTING_PATTERN.get(), encoded);
        return stack;
    }

    static fr.piko.storage.CraftingProcessorBlockEntity processor(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 2), PikoBlocks.CRAFTING_PROCESSOR.get());
        fr.piko.storage.CraftingProcessorBlockEntity processor = helper.getBlockEntity(new BlockPos(1, 1, 2));
        processor.getEnergy().setStored(20_000);
        processor.guiItems().setStackInSlot(0, pattern(helper, java.util.Map.of(0, Items.OAK_LOG)));
        processor.guiItems().setStackInSlot(1, pattern(helper, java.util.Map.of(0, Items.OAK_PLANKS, 3, Items.OAK_PLANKS)));
        return processor;
    }

    static long stock(StorageNetwork network, net.minecraft.world.item.Item item) {
        return network.list().stream().filter(s -> s.template().is(item)).mapToLong(StoredItem::count).sum();
    }

    @GameTest(template = "empty")
    public static void encoderWritesPattern(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), PikoBlocks.PATTERN_ENCODER.get());
        fr.piko.storage.PatternEncoderBlockEntity encoder = helper.getBlockEntity(new BlockPos(1, 1, 1));
        encoder.grid().set(4, new ItemStack(Items.OAK_LOG));
        encoder.items().setStackInSlot(fr.piko.storage.PatternEncoderBlockEntity.BLANK, new ItemStack(PikoItems.BLANK_PATTERN.get(), 2));
        helper.assertTrue(encoder.encode(), "le motif est grave");
        ItemStack out = encoder.items().getStackInSlot(fr.piko.storage.PatternEncoderBlockEntity.OUTPUT);
        fr.piko.storage.CraftingPattern pattern = out.get(fr.piko.registry.PikoDataComponents.CRAFTING_PATTERN.get());
        helper.assertTrue(pattern != null && pattern.result().is(Items.OAK_PLANKS) && pattern.result().getCount() == 4, "4 planches de chene");
        helper.assertTrue(encoder.items().getStackInSlot(fr.piko.storage.PatternEncoderBlockEntity.BLANK).getCount() == 1, "un motif vierge consomme");
        helper.assertFalse(encoder.encode(), "sortie occupee : pas de second motif");
        helper.succeed();
    }
}

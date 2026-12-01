package fr.piko.test;

import fr.piko.Piko;
import fr.piko.menu.MachineMenu;
import fr.piko.pipe.TankBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.api.storage.StackKey;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.HolderSettings;
import fr.piko.storage.InterfaceFilter;
import fr.piko.storage.InventoryInterfaceBlock;
import fr.piko.storage.InventoryInterfaceBlockEntity;
import fr.piko.storage.InventoryInterfaceBlockEntity.Access;
import fr.piko.storage.InventoryInterfaceBlockEntity.Status;
import fr.piko.storage.InventoryInterfaceMenu;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.TransferBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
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

/**
 * Interface d'inventaire : ordinateur (0,1,1) - cable (1,1,1) - lecteur (2,1,1) ; l'interface au-dessus du cable, tournee vers le haut,
 * colle un coffre (1,3,1). Le joueur passe par le terminal et par l'ecran de l'interface, comme en jeu.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class InventoryInterfaceGameTests {
    static final BlockPos CONTROLLER = new BlockPos(0, 1, 1);
    static final BlockPos CABLE = new BlockPos(1, 1, 1);
    static final BlockPos DRIVE = new BlockPos(2, 1, 1);
    static final BlockPos INTERFACE = new BlockPos(1, 2, 1);
    static final BlockPos TARGET = new BlockPos(1, 3, 1);

    /** Le reseau, avec ces disques dans le lecteur. */
    static void network(GameTestHelper helper, ItemStack... disks) {
        helper.setBlock(CONTROLLER, PikoBlocks.STORAGE_CONTROLLER.get());
        helper.setBlock(CABLE, PikoBlocks.DATA_CABLE.get());
        helper.setBlock(DRIVE, PikoBlocks.DISK_DRIVE.get());
        StorageControllerBlockEntity controller = helper.getBlockEntity(CONTROLLER);
        controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        DiskDriveBlockEntity drive = helper.getBlockEntity(DRIVE);
        for (int i = 0; i < disks.length; i++) {
            drive.disks().setStackInSlot(i, disks[i]);
        }
    }

    /** L'interface au-dessus du cable, tournee vers le haut, et un coffre contre elle. */
    static ChestBlockEntity chestInterface(GameTestHelper helper, ItemStack... contents) {
        helper.setBlock(INTERFACE, PikoBlocks.INVENTORY_INTERFACE.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(TARGET, Blocks.CHEST);
        ChestBlockEntity chest = helper.getBlockEntity(TARGET);
        for (int i = 0; i < contents.length; i++) {
            chest.setItem(i, contents[i]);
        }
        return chest;
    }

    static StorageNetwork find(GameTestHelper helper) {
        return StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(CABLE));
    }

    static long count(GameTestHelper helper, Item item) {
        StorageNetwork network = find(helper);
        return network == null ? 0 : network.counts().getOrDefault(new StackKey(new ItemStack(item)), 0L);
    }

    static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, name, GameType.SURVIVAL);
        var near = helper.absoluteVec(new net.minecraft.world.phys.Vec3(1.5, 2, 3.5));
        player.moveTo(near.x, near.y, near.z);
        return player;
    }

    static TerminalMenu terminal(GameTestHelper helper, ServerPlayer player) {
        return new TerminalMenu(1, player.getInventory(), helper.absolutePos(CONTROLLER));
    }

    static InventoryInterfaceMenu interfaceMenu(GameTestHelper helper, ServerPlayer player) {
        InventoryInterfaceBlockEntity entity = helper.getBlockEntity(INTERFACE);
        return new InventoryInterfaceMenu(2, player.getInventory(), entity);
    }

    /** Ce que contient le coffre, en nombre de cet objet. */
    static int inChest(ChestBlockEntity chest, Item item) {
        return chest.countItem(item);
    }

    static long onDisks(GameTestHelper helper, Item item) {
        DiskDriveBlockEntity drive = helper.getBlockEntity(DRIVE);
        long total = 0;
        var server = helper.getLevel().getServer();
        for (int i = 0; i < drive.disks().getSlots(); i++) {
            ItemStack disk = drive.disks().getStackInSlot(i);
            if (!disk.isEmpty()) {
                total += fr.piko.storage.DiskStore.data(server, disk).items().count(new ItemStack(item));
            }
        }
        return total;
    }

    /** Le terminal montre le coffre comme un disque, et le joueur en retire les objets dans son inventaire. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void terminalShowsTheChestAndTakesFromIt(GameTestHelper helper) {
        network(helper);
        ChestBlockEntity chest = chestInterface(helper, new ItemStack(Items.IRON_INGOT, 32));
        ServerPlayer player = player(helper, "piko_interface_retrait");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.IRON_INGOT) == 32, "le terminal voit les 32 lingots du coffre"))
                .thenExecute(() -> {
                    terminal(helper, player).handleAction(TerminalMenu.EXTRACT_TO_INVENTORY, new ItemStack(Items.IRON_INGOT));
                    helper.assertTrue(player.getInventory().countItem(Items.IRON_INGOT) == 32, "le joueur recoit les 32 lingots");
                    helper.assertTrue(inChest(chest, Items.IRON_INGOT) == 0, "le coffre est vide");
                    helper.assertTrue(count(helper, Items.IRON_INGOT) == 0, "le terminal le voit tout de suite");
                })
                .thenSucceed();
    }

    /** Le joueur range depuis le terminal : la priorite la plus haute recoit l'objet, et le lecteur a sa priorite dans son ecran. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void storingFollowsThePriorities(GameTestHelper helper) {
        network(helper, new ItemStack(PikoItems.DISK_1K.get()));
        ChestBlockEntity chest = chestInterface(helper);
        ServerPlayer player = player(helper, "piko_interface_priorite");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.<InventoryInterfaceBlockEntity>getBlockEntity(INTERFACE).status() == Status.LINKED, "interface reliee"))
                .thenExecute(() -> {
                    InventoryInterfaceMenu settings = interfaceMenu(helper, player);
                    for (int i = 0; i < 5; i++) {
                        helper.assertTrue(settings.clickMenuButton(player, HolderSettings.PRIORITY_UP), "bouton +");
                    }
                    settings.broadcastChanges();
                    helper.assertTrue(settings.priority() == 5, "priorite 5 : " + settings.priority());
                    TerminalMenu terminal = terminal(helper, player);
                    terminal.setCarried(new ItemStack(Items.DIAMOND, 16));
                    terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
                    helper.assertTrue(terminal.getCarried().isEmpty(), "tout est range");
                    helper.assertTrue(inChest(chest, Items.DIAMOND) == 16, "le coffre (priorite 5) recoit les diamants");
                    helper.assertTrue(onDisks(helper, Items.DIAMOND) == 0, "le disque (priorite 0) n'a rien");

                    MachineMenu driveScreen = new MachineMenu(3, player.getInventory(), helper.<DiskDriveBlockEntity>getBlockEntity(DRIVE));
                    helper.assertTrue(driveScreen.clickMenuButton(player, HolderSettings.PRIORITY_UP_10), "le lecteur a ses boutons de priorite");
                    helper.assertTrue(helper.<DiskDriveBlockEntity>getBlockEntity(DRIVE).priority() == 10, "lecteur en priorite 10");
                    terminal.setCarried(new ItemStack(Items.DIAMOND, 16));
                    terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
                    helper.assertTrue(onDisks(helper, Items.DIAMOND) == 16, "le disque (priorite 10) passe maintenant avant le coffre");
                    helper.assertTrue(inChest(chest, Items.DIAMOND) == 16, "le coffre n'a pas bouge");
                })
                .thenSucceed();
    }

    /** Le reseau prend d'abord dans la priorite la plus basse : le coffre de priorite 5 garde ses lingots tant que le disque en a. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void takingStartsWithTheLowestPriority(GameTestHelper helper) {
        ItemStack disk = new ItemStack(PikoItems.DISK_1K.get());
        network(helper, disk);
        ChestBlockEntity chest = chestInterface(helper, new ItemStack(Items.IRON_INGOT, 10));
        helper.<InventoryInterfaceBlockEntity>getBlockEntity(INTERFACE).setPriority(5);
        DiskDriveBlockEntity drive = helper.getBlockEntity(DRIVE);
        var data = fr.piko.storage.DiskStore.data(helper.getLevel().getServer(), drive.disks().getStackInSlot(0));
        data.items().insert(new ItemStack(Items.IRON_INGOT), 10, 1_024, false);
        fr.piko.storage.DiskStore.written(drive.disks().getStackInSlot(0), data);
        ServerPlayer player = player(helper, "piko_interface_retrait_bas");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.IRON_INGOT) == 20, "le coffre et le disque sont vus"))
                .thenExecute(() -> {
                    // « prendre la moitie » : 10 lingots sur les 20 du reseau
                    TerminalMenu terminal = terminal(helper, player);
                    terminal.handleAction(TerminalMenu.EXTRACT_HALF, new ItemStack(Items.IRON_INGOT));
                    helper.assertTrue(terminal.getCarried().getCount() == 10, "10 lingots en main : " + terminal.getCarried());
                    helper.assertTrue(onDisks(helper, Items.IRON_INGOT) == 0, "le disque (priorite 0) se vide d'abord");
                    helper.assertTrue(inChest(chest, Items.IRON_INGOT) == 10, "le coffre (priorite 5) garde les siens");
                })
                .thenSucceed();
    }

    /** A priorite egale, ce qui a deja l'objet passe d'abord ; un objet nouveau va aux disques avant les coffres. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void equalPrioritiesPreferWhatAlreadyHasTheItem(GameTestHelper helper) {
        network(helper, new ItemStack(PikoItems.DISK_1K.get()));
        ChestBlockEntity chest = chestInterface(helper, new ItemStack(Items.COBBLESTONE, 1));
        ServerPlayer player = player(helper, "piko_interface_preference");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.COBBLESTONE) == 1, "le coffre est vu"))
                .thenExecute(() -> {
                    TerminalMenu terminal = terminal(helper, player);
                    terminal.setCarried(new ItemStack(Items.COBBLESTONE, 10));
                    terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
                    helper.assertTrue(inChest(chest, Items.COBBLESTONE) == 11, "la pierre rejoint celle du coffre");
                    terminal.setCarried(new ItemStack(Items.DIRT, 5));
                    terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
                    helper.assertTrue(onDisks(helper, Items.DIRT) == 5, "la terre, nouvelle, va au disque");
                    helper.assertTrue(inChest(chest, Items.DIRT) == 0, "pas dans le coffre");
                })
                .thenSucceed();
    }

    /** Lecture seule : le reseau prend mais ne range pas. Ecriture seule : il range, mais le coffre ne se montre plus. */
    @GameTest(template = "empty5", timeoutTicks = 120)
    public static void accessModesLimitTheNetwork(GameTestHelper helper) {
        network(helper);
        ChestBlockEntity chest = chestInterface(helper, new ItemStack(Items.GOLD_INGOT, 5));
        ServerPlayer player = player(helper, "piko_interface_acces");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.GOLD_INGOT) == 5, "le coffre est vu"))
                .thenExecute(() -> {
                    InventoryInterfaceMenu settings = interfaceMenu(helper, player);
                    helper.assertTrue(settings.clickMenuButton(player, InventoryInterfaceMenu.CYCLE_ACCESS), "bouton d'acces");
                    helper.assertTrue(helper.<InventoryInterfaceBlockEntity>getBlockEntity(INTERFACE).access() == Access.READ_ONLY, "lecture seule");
                    TerminalMenu terminal = terminal(helper, player);
                    terminal.setCarried(new ItemStack(Items.GOLD_INGOT, 3));
                    terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
                    helper.assertTrue(terminal.getCarried().getCount() == 3, "en lecture seule, rien n'entre");
                    helper.assertTrue(count(helper, Items.GOLD_INGOT) == 5, "mais le coffre se voit");

                    settings.clickMenuButton(player, InventoryInterfaceMenu.CYCLE_ACCESS);
                    helper.assertTrue(helper.<InventoryInterfaceBlockEntity>getBlockEntity(INTERFACE).access() == Access.WRITE_ONLY, "ecriture seule");
                    helper.assertTrue(count(helper, Items.GOLD_INGOT) == 0, "en ecriture seule, le coffre ne se montre plus");
                    terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
                    helper.assertTrue(terminal.getCarried().isEmpty() && inChest(chest, Items.GOLD_INGOT) == 8, "il range");
                    helper.assertTrue(find(helper).extract(new ItemStack(Items.GOLD_INGOT), 8, false).isEmpty(), "et ne rend rien");
                })
                .thenSucceed();
    }

    /** Le filtre se regle par ses cases fantomes : en liste blanche, seul le fer passe ; en liste noire, tout sauf le fer. */
    @GameTest(template = "empty5", timeoutTicks = 120)
    public static void ghostFilterChoosesWhatPasses(GameTestHelper helper) {
        network(helper, new ItemStack(PikoItems.DISK_1K.get()));
        ChestBlockEntity chest = chestInterface(helper, new ItemStack(Items.GOLD_INGOT, 3), new ItemStack(Items.IRON_INGOT, 2));
        ServerPlayer player = player(helper, "piko_interface_filtre");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.GOLD_INGOT) == 3, "le coffre est vu"))
                .thenExecute(() -> {
                    InventoryInterfaceMenu settings = interfaceMenu(helper, player);
                    settings.setCarried(new ItemStack(Items.IRON_INGOT, 7));
                    settings.clicked(0, 0, ClickType.PICKUP, player);
                    helper.assertTrue(settings.getCarried().getCount() == 7, "la case fantome ne prend pas l'objet tenu");
                    settings.setCarried(ItemStack.EMPTY);
                    InterfaceFilter filter = helper.<InventoryInterfaceBlockEntity>getBlockEntity(INTERFACE).filter();
                    helper.assertTrue(filter.whitelists(new ItemStack(Items.IRON_INGOT)) && filter.count() == 1, "le fer est dans le filtre");
                })
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.GOLD_INGOT) == 0 && count(helper, Items.IRON_INGOT) == 2,
                        "en liste blanche, seul le fer se voit"))
                .thenExecute(() -> {
                    TerminalMenu terminal = terminal(helper, player);
                    terminal.setCarried(new ItemStack(Items.GOLD_INGOT, 4));
                    terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
                    helper.assertTrue(inChest(chest, Items.GOLD_INGOT) == 3 && onDisks(helper, Items.GOLD_INGOT) == 4, "l'or va au disque");
                    terminal.setCarried(new ItemStack(Items.IRON_INGOT, 4));
                    terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
                    helper.assertTrue(inChest(chest, Items.IRON_INGOT) == 6, "le fer va au coffre, que son filtre nomme");
                    interfaceMenu(helper, player).clickMenuButton(player, InventoryInterfaceMenu.TOGGLE_BLACKLIST);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.IRON_INGOT) == 0 && count(helper, Items.GOLD_INGOT) == 3 + 4,
                        "en liste noire, le fer du coffre se cache et son or se voit (avec celui du disque)"))
                .thenSucceed();
    }

    /** Partitionner : le filtre devient la liste blanche de ce que le coffre contient. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void partitionCopiesTheChest(GameTestHelper helper) {
        network(helper);
        chestInterface(helper, new ItemStack(Items.GOLD_INGOT, 3), new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.GOLD_INGOT, 1));
        ServerPlayer player = player(helper, "piko_interface_partition");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.GOLD_INGOT) == 4, "le coffre est vu"))
                .thenExecute(() -> {
                    InventoryInterfaceMenu settings = interfaceMenu(helper, player);
                    settings.clickMenuButton(player, InventoryInterfaceMenu.TOGGLE_BLACKLIST);
                    helper.assertTrue(settings.clickMenuButton(player, InventoryInterfaceMenu.PARTITION), "bouton Partitionner");
                    InterfaceFilter filter = helper.<InventoryInterfaceBlockEntity>getBlockEntity(INTERFACE).filter();
                    helper.assertTrue(filter.count() == 2 && !filter.blacklist(), "deux objets, en liste blanche : " + filter);
                    helper.assertTrue(filter.whitelists(new ItemStack(Items.GOLD_INGOT)) && filter.whitelists(new ItemStack(Items.IRON_INGOT)), "or et fer");
                    helper.assertTrue(ItemStack.isSameItem(settings.getSlot(0).getItem(), new ItemStack(Items.GOLD_INGOT)), "l'ecran montre le filtre");
                })
                .thenSucceed();
    }

    /** Une interface contre un bloc de son propre reseau (un fournisseur de motifs) est refusee : voyant rouge, et rien n'y entre. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void interfaceAgainstItsOwnNetworkIsRefused(GameTestHelper helper) {
        network(helper);
        helper.setBlock(INTERFACE, PikoBlocks.INVENTORY_INTERFACE.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(TARGET, PikoBlocks.PATTERN_PROVIDER.get());
        ServerPlayer player = player(helper, "piko_interface_boucle");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(helper.<InventoryInterfaceBlockEntity>getBlockEntity(INTERFACE).status() == Status.SAME_NETWORK,
                        "le fournisseur fait partie du reseau"))
                .thenWaitUntil(() -> helper.assertBlockProperty(INTERFACE, InventoryInterfaceBlock.ERROR, true))
                .thenExecute(() -> {
                    helper.assertBlockProperty(INTERFACE, InventoryInterfaceBlock.LIT, false);
                    TerminalMenu terminal = terminal(helper, player);
                    terminal.setCarried(new ItemStack(Items.DIAMOND, 4));
                    terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
                    helper.assertTrue(terminal.getCarried().getCount() == 4, "rien ne part dans le fournisseur");
                })
                .thenSucceed();
    }

    /** Un coffre vide a la main pendant que le terminal le croit plein : le retrait lit le vrai coffre, rien ne se cree. */
    @GameTest(template = "empty5", timeoutTicks = 120)
    public static void staleMemoryNeverCreatesItems(GameTestHelper helper) {
        network(helper);
        ChestBlockEntity chest = chestInterface(helper, new ItemStack(Items.EMERALD, 10));
        ServerPlayer player = player(helper, "piko_interface_memoire");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.EMERALD) == 10, "le coffre est vu"))
                .thenExecute(() -> {
                    chest.clearContent();
                    terminal(helper, player).handleAction(TerminalMenu.EXTRACT_TO_INVENTORY, new ItemStack(Items.EMERALD));
                    helper.assertTrue(player.getInventory().countItem(Items.EMERALD) == 0, "aucune emeraude ne sort d'un coffre vide");
                })
                .thenWaitUntil(() -> helper.assertTrue(count(helper, Items.EMERALD) == 0, "la relecture corrige le terminal"))
                .thenSucceed();
    }

    /** Contre un reservoir : son liquide se voit dans l'onglet Liquides, se prend et se range. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void tankShowsItsFluid(GameTestHelper helper) {
        network(helper);
        helper.setBlock(INTERFACE, PikoBlocks.INVENTORY_INTERFACE.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
        helper.setBlock(TARGET, PikoBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(TARGET);
        tank.tank().fill(new FluidStack(Fluids.WATER, 5_000), IFluidHandler.FluidAction.EXECUTE);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(find(helper).fluidAmount(new FluidStack(Fluids.WATER, 1)) == 5_000, "l'eau du reservoir se voit"))
                .thenExecute(() -> {
                    StorageNetwork network = find(helper);
                    helper.assertTrue(network.extractFluid(new FluidStack(Fluids.WATER, 1), 1_000, false).getAmount() == 1_000, "1 000 mB pris");
                    helper.assertTrue(tank.tank().getFluidAmount() == 4_000, "le reservoir en a 4 000");
                    helper.assertTrue(network.insertFluid(new FluidStack(Fluids.WATER, 500), false) == 500, "500 mB ranges");
                    helper.assertTrue(tank.tank().getFluidAmount() == 4_500, "le reservoir en a 4 500");
                })
                .thenSucceed();
    }

    /** La facade s'allume quand l'interface est reliee a un reseau en marche, et s'eteint quand le coffre disparait. */
    @GameTest(template = "empty5", timeoutTicks = 120)
    public static void lightFollowsTheLink(GameTestHelper helper) {
        network(helper);
        chestInterface(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertBlockProperty(INTERFACE, InventoryInterfaceBlock.LIT, true))
                .thenExecute(() -> helper.setBlock(TARGET, Blocks.AIR))
                .thenWaitUntil(() -> helper.assertBlockProperty(INTERFACE, InventoryInterfaceBlock.LIT, false))
                .thenExecute(() -> helper.assertTrue(helper.<InventoryInterfaceBlockEntity>getBlockEntity(INTERFACE).status() == Status.NO_TARGET, "plus rien a relier"))
                .thenSucceed();
    }

    /** Les reglages de l'interface et la priorite du lecteur se sauvegardent ; un bloc d'avant (sans ces champs) prend les valeurs par defaut. */
    @GameTest(template = "empty5")
    public static void settingsSurviveSavingAndOldWorlds(GameTestHelper helper) {
        network(helper, new ItemStack(PikoItems.DISK_1K.get()));
        chestInterface(helper);
        var registries = helper.getLevel().registryAccess();
        InventoryInterfaceBlockEntity entity = helper.getBlockEntity(INTERFACE);
        entity.setPriority(7);
        entity.setAccess(Access.READ_ONLY);
        entity.setFilter(InterfaceFilter.EMPTY.with(4, new ItemStack(Items.IRON_INGOT)).withBlacklist(true));
        CompoundTag saved = entity.saveWithoutMetadata(registries);
        InventoryInterfaceBlockEntity copy = new InventoryInterfaceBlockEntity(entity.getBlockPos(), entity.getBlockState());
        copy.loadWithComponents(saved, registries);
        helper.assertTrue(copy.priority() == 7 && copy.access() == Access.READ_ONLY, "priorite et acces relus");
        helper.assertTrue(copy.filter().equals(entity.filter()), "filtre relu");
        InventoryInterfaceBlockEntity old = new InventoryInterfaceBlockEntity(entity.getBlockPos(), entity.getBlockState());
        old.loadWithComponents(new CompoundTag(), registries);
        helper.assertTrue(old.priority() == 0 && old.access() == Access.READ_WRITE && old.filter().isEmpty(), "valeurs par defaut");

        DiskDriveBlockEntity drive = helper.getBlockEntity(DRIVE);
        drive.setPriority(-12);
        CompoundTag driveTag = drive.saveWithoutMetadata(registries);
        DiskDriveBlockEntity driveCopy = new DiskDriveBlockEntity(drive.getBlockPos(), drive.getBlockState());
        driveCopy.loadWithComponents(driveTag, registries);
        helper.assertTrue(driveCopy.priority() == -12 && !driveCopy.disks().getStackInSlot(0).isEmpty(), "priorite et disques du lecteur relus");
        driveTag.remove("priority");
        DiskDriveBlockEntity oldDrive = new DiskDriveBlockEntity(drive.getBlockPos(), drive.getBlockState());
        oldDrive.loadWithComponents(driveTag, registries);
        helper.assertTrue(oldDrive.priority() == 0 && !oldDrive.disks().getStackInSlot(0).isEmpty(), "un lecteur d'avant : priorite 0, disques gardes");
        helper.succeed();
    }
}

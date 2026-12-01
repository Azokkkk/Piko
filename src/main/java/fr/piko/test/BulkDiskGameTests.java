package fr.piko.test;

import com.mojang.serialization.JsonOps;
import fr.piko.Piko;
import fr.piko.registry.PikoItems;
import fr.piko.storage.BulkDiskItem;
import fr.piko.storage.BulkDiskMenu;
import fr.piko.storage.DiskDriveBlockEntity;
import fr.piko.storage.DiskStore;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.TerminalMenu;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Disque massif : le joueur choisit son objet dans la case fantome (clic droit dans le vide, disque en main), le range dans le
 * lecteur et remplit le reseau depuis le terminal. Meme reseau que les tests de l'interface : ordinateur - cable - lecteur.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class BulkDiskGameTests {
    static ServerPlayer player(GameTestHelper helper, String name) {
        return InventoryInterfaceGameTests.player(helper, name);
    }

    /** Le joueur prend le disque en main, ouvre son ecran et clique la case fantome avec cet objet. */
    static void choose(GameTestHelper helper, ServerPlayer player, ItemStack disk, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, disk);
        BulkDiskMenu menu = new BulkDiskMenu(1, player.getInventory(), InteractionHand.MAIN_HAND);
        menu.setCarried(new ItemStack(item, 3));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().getCount() == 3, "la case fantome ne prend pas l'objet tenu");
        menu.setCarried(ItemStack.EMPTY);
        helper.assertTrue(ItemStack.isSameItem(BulkDiskItem.chosen(disk), new ItemStack(item)), "objet choisi : " + BulkDiskItem.chosen(disk));
    }

    /** Attend que le reseau soit en ligne, puis joue {@code body} : avant, le terminal ne range rien et un refus ne prouverait rien. */
    static void whenOnline(GameTestHelper helper, Runnable body) {
        helper.startSequence()
                .thenWaitUntil(() -> {
                    StorageNetwork network = InventoryInterfaceGameTests.find(helper);
                    helper.assertTrue(network != null && network.isActive(), "reseau en ligne");
                })
                .thenExecute(body)
                .thenSucceed();
    }

    static DiskDriveBlockEntity drive(GameTestHelper helper) {
        return helper.getBlockEntity(InventoryInterfaceGameTests.DRIVE);
    }

    static long stored(GameTestHelper helper, ItemStack disk, Item item) {
        return DiskStore.data(helper.getLevel().getServer(), disk).items().count(new ItemStack(item));
    }

    /** Le joueur range {@code stacks} piles de 64 depuis le terminal. */
    static void storeFromTerminal(GameTestHelper helper, ServerPlayer player, Item item, int stacks) {
        TerminalMenu terminal = InventoryInterfaceGameTests.terminal(helper, player);
        for (int i = 0; i < stacks; i++) {
            terminal.setCarried(new ItemStack(item, 64));
            terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
            helper.assertTrue(terminal.getCarried().isEmpty(), "pile " + i + " rangee");
        }
    }

    /** Sans objet choisi, le disque massif n'accepte rien : la pierre reste en main. */
    @GameTest(template = "empty5")
    public static void withoutChoiceItAcceptsNothing(GameTestHelper helper) {
        InventoryInterfaceGameTests.network(helper, new ItemStack(PikoItems.BULK_DISK.get()));
        ServerPlayer player = player(helper, "piko_massif_vide");
        whenOnline(helper, () -> {
            TerminalMenu terminal = InventoryInterfaceGameTests.terminal(helper, player);
            terminal.setCarried(new ItemStack(Items.COBBLESTONE, 10));
            terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
            helper.assertTrue(terminal.getCarried().getCount() == 10, "rien n'entre");
        });
    }

    /**
     * Choisi par sa case fantome, il garde bien plus que 65 536 pierres, passe avant le disque ordinaire qui en a deja, et reste hors de la
     * jauge du terminal ; son infobulle montre ce qu'il garde.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void chosenItemHasNoLimit(GameTestHelper helper) {
        ServerPlayer player = player(helper, "piko_massif_plein");
        ItemStack bulk = new ItemStack(PikoItems.BULK_DISK.get());
        choose(helper, player, bulk, Items.COBBLESTONE);
        ItemStack ordinary = new ItemStack(PikoItems.DISK_1K.get());
        InventoryInterfaceGameTests.network(helper, ordinary, player.getMainHandItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ItemStack inDrive = drive(helper).disks().getStackInSlot(1);
        ItemStack ordinaryInDrive = drive(helper).disks().getStackInSlot(0);
        var data = DiskStore.data(helper.getLevel().getServer(), ordinaryInDrive);
        data.items().insert(new ItemStack(Items.COBBLESTONE), 5, 1_024, false);
        DiskStore.written(ordinaryInDrive, data);

        whenOnline(helper, () -> chosenItemHasNoLimitOnline(helper, player, inDrive, ordinaryInDrive));
    }

    private static void chosenItemHasNoLimitOnline(GameTestHelper helper, ServerPlayer player, ItemStack inDrive, ItemStack ordinaryInDrive) {
        storeFromTerminal(helper, player, Items.COBBLESTONE, 1_100);
        helper.assertTrue(stored(helper, inDrive, Items.COBBLESTONE) == 1_100 * 64, "70 400 pierres : " + stored(helper, inDrive, Items.COBBLESTONE));
        helper.assertTrue(stored(helper, ordinaryInDrive, Items.COBBLESTONE) == 5, "le disque ordinaire garde ses 5 pierres");
        StorageNetwork network = InventoryInterfaceGameTests.find(helper);
        helper.assertTrue(network.used() == 5 && network.capacity() == 1_024, "jauge : disque ordinaire seul, " + network.used() + "/" + network.capacity());
        helper.assertTrue(ItemStack.isSameItem(BulkDiskItem.content(inDrive), new ItemStack(Items.COBBLESTONE)), "l'infobulle montre la pierre");
        helper.assertTrue(DiskStore.summary(inDrive).total() == 1_100 * 64, "et son total");

        // un objet que le disque massif n'a pas choisi va au disque ordinaire
        TerminalMenu terminal = InventoryInterfaceGameTests.terminal(helper, player);
        terminal.setCarried(new ItemStack(Items.DIRT, 7));
        terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
        helper.assertTrue(stored(helper, ordinaryInDrive, Items.DIRT) == 7 && stored(helper, inDrive, Items.DIRT) == 0, "la terre va au disque ordinaire");
    }

    /** Changer l'objet d'un disque plein : il refuse tout, se vide normalement, puis prend le nouvel objet. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void changingTheItemEmptiesItFirst(GameTestHelper helper) {
        ServerPlayer player = player(helper, "piko_massif_change");
        ItemStack bulk = new ItemStack(PikoItems.BULK_DISK.get());
        choose(helper, player, bulk, Items.COBBLESTONE);
        InventoryInterfaceGameTests.network(helper, new ItemStack(PikoItems.DISK_1K.get()), player.getMainHandItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        whenOnline(helper, () -> changingTheItemOnline(helper, player));
    }

    private static void changingTheItemOnline(GameTestHelper helper, ServerPlayer player) {
        storeFromTerminal(helper, player, Items.COBBLESTONE, 2);

        // le joueur retire le disque du lecteur, change son objet, et le remet
        ItemStack taken = drive(helper).disks().getStackInSlot(1);
        drive(helper).disks().setStackInSlot(1, ItemStack.EMPTY);
        choose(helper, player, taken, Items.DIRT);
        helper.assertTrue(BulkDiskItem.mismatched(taken), "il garde encore la pierre");
        drive(helper).disks().setStackInSlot(1, player.getMainHandItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ItemStack inDrive = drive(helper).disks().getStackInSlot(1);

        TerminalMenu terminal = InventoryInterfaceGameTests.terminal(helper, player);
        terminal.setCarried(new ItemStack(Items.DIRT, 4));
        terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
        helper.assertTrue(stored(helper, inDrive, Items.DIRT) == 0, "tant qu'il n'est pas vide, la terre va ailleurs");
        terminal.setCarried(new ItemStack(Items.COBBLESTONE, 4));
        terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
        helper.assertTrue(stored(helper, inDrive, Items.COBBLESTONE) == 128, "et la pierre aussi : il n'accepte plus rien");

        for (int i = 0; i < 3; i++) {
            terminal.setCarried(ItemStack.EMPTY);
            terminal.handleAction(TerminalMenu.EXTRACT_STACK, new ItemStack(Items.COBBLESTONE));
        }
        helper.assertTrue(stored(helper, inDrive, Items.COBBLESTONE) == 0, "il se vide normalement");
        helper.assertTrue(!BulkDiskItem.mismatched(inDrive) && BulkDiskItem.content(inDrive).isEmpty(), "vide, il n'est plus en attente");
        terminal.setCarried(new ItemStack(Items.DIRT, 4));
        terminal.handleAction(TerminalMenu.INSERT_ALL, ItemStack.EMPTY);
        helper.assertTrue(stored(helper, inDrive, Items.DIRT) == 4, "il prend maintenant la terre");
    }

    /** Un disque massif ne se choisit pas lui-meme, et Maj + clic dans l'inventaire choisit l'objet. */
    @GameTest(template = "empty5")
    public static void ghostSlotRefusesBulkDisksAndTakesShiftClicks(GameTestHelper helper) {
        ServerPlayer player = player(helper, "piko_massif_case");
        ItemStack bulk = new ItemStack(PikoItems.BULK_DISK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, bulk);
        player.getInventory().setItem(9, new ItemStack(Items.GLOWSTONE_DUST, 12));
        BulkDiskMenu menu = new BulkDiskMenu(1, player.getInventory(), InteractionHand.MAIN_HAND);
        menu.setCarried(new ItemStack(PikoItems.BULK_DISK.get()));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(BulkDiskItem.chosen(bulk).isEmpty(), "un disque massif ne devient pas l'objet d'un autre");
        menu.setCarried(ItemStack.EMPTY);
        // case 1 du menu = case 9 de l'inventaire (premiere case de la reserve)
        menu.quickMoveStack(player, 1);
        helper.assertTrue(ItemStack.isSameItem(BulkDiskItem.chosen(bulk), new ItemStack(Items.GLOWSTONE_DUST)), "Maj + clic choisit la poudre");
        helper.assertTrue(player.getInventory().getItem(9).getCount() == 12, "sans la prendre");
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(BulkDiskItem.chosen(bulk).isEmpty(), "main vide : le choix est retire");
        helper.succeed();
    }

    /** Le choix se sauvegarde ; un disque sans ce champ n'a pas d'objet ; la recette existe. */
    @GameTest(template = "empty5")
    public static void choiceSurvivesSavingAndHasARecipe(GameTestHelper helper) {
        var ops = RegistryOps.create(JsonOps.INSTANCE, helper.getLevel().registryAccess());
        BulkDiskItem.Choice choice = new BulkDiskItem.Choice(new ItemStack(Items.REDSTONE, 40));
        var json = BulkDiskItem.Choice.CODEC.encodeStart(ops, choice).getOrThrow();
        BulkDiskItem.Choice back = BulkDiskItem.Choice.CODEC.parse(ops, json).getOrThrow();
        helper.assertTrue(back.equals(choice) && back.template().getCount() == 1, "choix relu, un exemplaire : " + back.template());
        var none = BulkDiskItem.Choice.CODEC.parse(ops, BulkDiskItem.Choice.CODEC.encodeStart(ops, BulkDiskItem.Choice.NONE).getOrThrow()).getOrThrow();
        helper.assertTrue(none.template().isEmpty(), "pas de choix, relu vide");
        helper.assertTrue(BulkDiskItem.chosen(new ItemStack(PikoItems.BULK_DISK.get())).isEmpty(), "un disque neuf n'a pas d'objet");
        helper.assertTrue(helper.getLevel().getRecipeManager().byKey(Piko.id("circuit_assembly/bulk_disk")).isPresent(), "recette du disque massif");
        helper.assertTrue(helper.getLevel().getRecipeManager().byKey(Piko.id("inventory_interface")).isPresent(), "recette de l'interface");
        helper.succeed();
    }
}

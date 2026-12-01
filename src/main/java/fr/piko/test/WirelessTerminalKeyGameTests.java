package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.compat.curios.CuriosSlots;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingTerminalMenu;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TerminalLocator;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.WirelessCraftingTerminalMenu;
import fr.piko.storage.WirelessTerminalItem;
import fr.piko.storage.WirelessTerminals;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * La touche d'ouverture du terminal sans fil ({@link WirelessTerminals#openByKey}) et le terminal porte ailleurs qu'en main
 * ({@link TerminalLocator}) : une case quelconque de l'inventaire, ou une case d'accessoire de Curios. Les regles qui empechent de doubler
 * un objet suivent l'emplacement : la case d'inventaire est verrouillee ou qu'elle soit, et la pile prise a l'ouverture doit rester a sa
 * place (K1), sinon le menu n'est plus valide et ne decharge ni n'ecrit plus rien d'autre. Le reseau est celui de
 * {@link StorageGameTests#buildNetwork}. Les tests d'accessoire reussissent tout de suite sans Curios ({@code -Ppiko.curios=true} le charge).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class WirelessTerminalKeyGameTests {
    /**
     * Un joueur factice qui note ce que la touche lui fait ouvrir (NeoForge refuse {@code openMenu} a un {@code FakePlayer}, l'appel arrive
     * quand meme ici) et le dernier message de sa barre d'action.
     */
    private static final class KeyPlayer extends FakePlayer {
        int opened;
        @Nullable
        MenuProvider provider;
        @Nullable
        Consumer<RegistryFriendlyByteBuf> clientData;
        @Nullable
        Component lastMessage;

        KeyPlayer(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        }

        @Override
        public OptionalInt openMenu(MenuProvider menu, Consumer<RegistryFriendlyByteBuf> extraDataWriter) {
            opened++;
            provider = menu;
            clientData = extraDataWriter;
            return OptionalInt.empty();
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
            lastMessage = message;
        }
    }

    /** Un joueur en survie, inventaire vide, a 2 blocs de l'ordinateur central. */
    private static KeyPlayer player(GameTestHelper helper, String name) {
        KeyPlayer player = new KeyPlayer(helper.getLevel(), name);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().selected = 0;
        Vec3 near = helper.absoluteVec(new Vec3(0.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        return player;
    }

    /** Un terminal sans fil (simple ou de fabrication) relie a l'ordinateur central du reseau de test, avec cette energie. */
    private static ItemStack linked(GameTestHelper helper, Item item, int energy) {
        ItemStack stack = new ItemStack(item);
        stack.set(PikoDataComponents.ENERGY.get(), energy);
        stack.set(PikoDataComponents.WIRELESS_LINK.get(), GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(StorageGameTests.CONTROLLER)));
        return stack;
    }

    private static boolean online(GameTestHelper helper) {
        return StorageNetworkManager.isOnline(helper.getLevel(), helper.absolutePos(StorageGameTests.CONTROLLER));
    }

    /**
     * La touche : un menu doit s'ouvrir, une fois de plus qu'avant ; il est cree par le fournisseur (identifiant 7) et devient le menu du
     * joueur, comme le ferait {@code openMenu}.
     */
    private static TerminalMenu pressKey(GameTestHelper helper, KeyPlayer player) {
        int before = player.opened;
        helper.assertTrue(WirelessTerminals.openByKey(player), "la touche ouvre un terminal : " + key(player.lastMessage));
        helper.assertTrue(player.opened == before + 1 && player.provider != null, "un menu demande : " + player.opened);
        AbstractContainerMenu menu = player.provider.createMenu(7, player.getInventory(), player);
        helper.assertTrue(menu instanceof TerminalMenu, "un menu de terminal : " + menu);
        player.containerMenu = menu;
        return (TerminalMenu) menu;
    }

    /** Ce que le client recoit a l'ouverture : l'emplacement qu'il lit pour creer son menu (voile, case verrouillee). */
    @Nullable
    private static TerminalLocator clientLocator(GameTestHelper helper, KeyPlayer player, boolean crafting) {
        RegistryFriendlyByteBuf data = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        player.clientData.accept(data);
        TerminalMenu client = crafting ? WirelessCraftingTerminalMenu.fromNetwork(8, player.getInventory(), data)
                : TerminalMenu.fromNetwork(8, player.getInventory(), data);
        return client.terminalLocator();
    }

    /** Ferme le menu ouvert par la touche, comme le joueur. */
    private static void close(KeyPlayer player) {
        player.containerMenu.removed(player);
        player.containerMenu = player.inventoryMenu;
    }

    private static String key(@Nullable Component component) {
        return component != null && component.getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(component);
    }

    private static int countIn(Inventory inventory, Item item) {
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(item)) {
                count += inventory.getItem(i).getCount();
            }
        }
        return count;
    }

    private static int itemEntities(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds()).size();
    }

    /** La premiere case de la grille rangee sur l'objet ; vide sans composant. */
    private static ItemStack storedCell(ItemStack terminal, int index) {
        ItemContainerContents stored = terminal.get(PikoDataComponents.CRAFTING_GRID.get());
        return stored == null || index >= stored.getSlots() ? ItemStack.EMPTY : stored.getStackInSlot(index);
    }

    /**
     * La touche ouvre le terminal simple range dans une rangee de l'inventaire (case 20), sans qu'il soit tenu : sa case est verrouillee
     * (case 11 du menu), aucun clic ni touche numerique ne la prend, et le client recoit la meme case. Il se decharge une fois par seconde
     * (200 FE). Une seconde pression, menu ouvert, ne fait rien. Deplace en case 21 (un mod de tri), le menu n'est plus valide et ne
     * decharge plus rien.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void keyOpensTheTerminalFromAnInventoryRow(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        KeyPlayer player = player(helper, "piko_touche_rangee");
        Inventory inventory = player.getInventory();
        ItemStack terminal = linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 100_000);
        inventory.setItem(20, terminal);
        inventory.setItem(0, new ItemStack(Items.STONE));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            TerminalMenu menu = pressKey(helper, player);
            helper.assertFalse(menu instanceof CraftingTerminalMenu, "le terminal simple ouvre le terminal simple");
            helper.assertTrue(new TerminalLocator.InInventory(20).equals(menu.terminalLocator()), "l'emplacement : " + menu.terminalLocator());
            helper.assertTrue(menu.lockedSlot() == 20 && menu.lockedMenuSlot() == 11, "la case verrouillee : " + menu.lockedSlot() + ", " + menu.lockedMenuSlot());
            helper.assertTrue(new TerminalLocator.InInventory(20).equals(clientLocator(helper, player, false)), "le client recoit la case 20");
            helper.assertTrue(menu.wirelessProblem() == null && menu.contents().online(), "le reseau est la : " + menu.wirelessProblem());
            helper.assertFalse(menu.getSlot(11).mayPickup(player) || menu.getSlot(11).mayPlace(new ItemStack(Items.DIRT)), "la case ne se prend ni ne se remplit");

            Runnable unmoved = () -> {
                helper.assertTrue(inventory.getItem(20) == terminal, "le terminal reste en case 20 : " + inventory.getItem(20));
                helper.assertTrue(inventory.getItem(0).is(Items.STONE) && inventory.getItem(0).getCount() == 1, "la pierre reste en case 0 : " + inventory.getItem(0));
                helper.assertTrue(menu.getCarried().isEmpty(), "curseur vide : " + menu.getCarried());
                helper.assertTrue(player.getOffhandItem().isEmpty(), "seconde main vide : " + player.getOffhandItem());
                helper.assertTrue(countIn(inventory, PikoItems.WIRELESS_TERMINAL.get()) == 1, "un seul terminal");
                helper.assertTrue(itemEntities(helper) == 0, "rien par terre : " + itemEntities(helper));
            };
            for (ClickType type : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.THROW, ClickType.PICKUP_ALL)) {
                menu.clicked(11, 0, type, player);
                unmoved.run();
            }
            // la touche numerique 1 (la pierre) ou F, la souris sur la case verrouillee : la case refuse
            menu.clicked(11, 0, ClickType.SWAP, player);
            unmoved.run();
            menu.clicked(11, Inventory.SLOT_OFFHAND, ClickType.SWAP, player);
            unmoved.run();
            inventory.setItem(0, ItemStack.EMPTY);
            menu.clicked(11, 0, ClickType.SWAP, player);
            helper.assertTrue(inventory.getItem(20) == terminal && inventory.getItem(0).isEmpty(), "vers une case vide de la barre non plus");

            menu.broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(terminal) == 100_000 - 200, "une seconde de decharge : " + WirelessTerminalItem.energy(terminal));
            helper.assertTrue(menu.stillValid(player), "le menu reste valide");
            helper.assertFalse(WirelessTerminals.openByKey(player), "menu deja ouvert : la touche ne fait rien");
            helper.assertTrue(player.opened == 1, "rien d'autre ne s'ouvre : " + player.opened);

            // deplace par un mod de tri : le menu n'est plus valide, et la pile deplacee n'est plus dechargee
            inventory.setItem(20, ItemStack.EMPTY);
            inventory.setItem(21, terminal);
            helper.assertFalse(menu.stillValid(player), "deplace : le menu n'est plus valide");
            helper.assertTrue("unlinked".equals(menu.wirelessProblem()) && !menu.contents().online(), "deplace : plus de reseau : " + menu.wirelessProblem());
        }).thenIdle(21).thenExecute(() -> {
            TerminalMenu menu = (TerminalMenu) player.containerMenu;
            menu.broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(terminal) == 100_000 - 200, "deplace : plus de decharge : " + WirelessTerminalItem.energy(terminal));
            close(player);
            helper.assertTrue(inventory.getItem(21) == terminal && countIn(inventory, PikoItems.WIRELESS_TERMINAL.get()) == 1, "un seul terminal, en case 21");
        }).thenSucceed();
    }

    /**
     * L'ordre de recherche : la seconde main passe avant la barre, et la main principale avant la seconde main, quelle que soit la sorte du
     * terminal. Un terminal simple qui refuserait (non relie) est saute pour le suivant qui s'ouvre ; s'il est seul, il dit pourquoi, en
     * rouge, et rien ne s'ouvre. Sans terminal : « Aucun terminal sans fil », et rien ne s'ouvre.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void keySearchesHandsBeforeTheHotbar(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        KeyPlayer player = player(helper, "piko_touche_ordre");
        Inventory inventory = player.getInventory();
        inventory.setItem(0, new ItemStack(Items.DIRT));
        inventory.setItem(4, linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 100_000));
        inventory.setItem(Inventory.SLOT_OFFHAND, linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 100_000));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            TerminalMenu menu = pressKey(helper, player);
            helper.assertTrue(menu instanceof WirelessCraftingTerminalMenu && menu.lockedSlot() == Inventory.SLOT_OFFHAND && menu.lockedMenuSlot() == -1,
                    "la seconde main avant la barre : " + menu.terminalLocator());
            helper.assertTrue(new TerminalLocator.InInventory(Inventory.SLOT_OFFHAND).equals(clientLocator(helper, player, true)), "le client recoit la case 40");
            close(player);

            ItemStack main = linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 100_000);
            inventory.setItem(0, main);
            menu = pressKey(helper, player);
            helper.assertTrue(!(menu instanceof CraftingTerminalMenu) && menu.lockedSlot() == 0, "la main principale d'abord : " + menu.terminalLocator());
            close(player);

            // non relie, le terminal de la main refuserait : la touche prend le suivant qui s'ouvre
            main.remove(PikoDataComponents.WIRELESS_LINK.get());
            menu = pressKey(helper, player);
            helper.assertTrue(menu instanceof WirelessCraftingTerminalMenu && menu.lockedSlot() == Inventory.SLOT_OFFHAND, "le terminal qui refuse est saute : " + menu.terminalLocator());
            close(player);

            // seul, il dit pourquoi et rien ne s'ouvre
            inventory.setItem(4, ItemStack.EMPTY);
            inventory.setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);
            int opened = player.opened;
            helper.assertFalse(WirelessTerminals.openByKey(player), "le terminal non relie ne s'ouvre pas");
            helper.assertTrue(player.opened == opened && "message.piko.wireless.unlinked".equals(key(player.lastMessage)), "il dit pourquoi : " + key(player.lastMessage));

            inventory.setItem(0, ItemStack.EMPTY);
            helper.assertFalse(WirelessTerminals.openByKey(player), "sans terminal, rien ne s'ouvre");
            helper.assertTrue(player.opened == opened && "message.piko.wireless.none".equals(key(player.lastMessage)), "aucun terminal : " + key(player.lastMessage));
            helper.assertTrue(player.containerMenu == player.inventoryMenu, "aucun menu ouvert");
        }).thenSucceed();
    }

    /**
     * Le terminal de fabrication ouvert par la touche depuis une rangee (case 30) garde sa grille sur sa pile (K1) : deux planches posees
     * sont ecrites sur elle. Deplace en case 12, le menu n'est plus valide, n'a plus de reseau, ne decharge plus ; le fermer ne rend rien
     * (la grille reste sur l'objet, rien dans l'inventaire ni par terre). Rouvert depuis la case 12, il retrouve ses planches. Retire de
     * l'inventaire, le menu n'est plus valide non plus.
     */
    @GameTest(template = "empty5", timeoutTicks = 80)
    public static void craftingTerminalFromTheInventoryKeepsItsGridOnItsStack(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        KeyPlayer player = player(helper, "piko_touche_fabrication");
        Inventory inventory = player.getInventory();
        ItemStack terminal = linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 100_000);
        inventory.setItem(30, terminal);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            TerminalMenu opened = pressKey(helper, player);
            helper.assertTrue(opened instanceof WirelessCraftingTerminalMenu, "le menu de fabrication sans fil : " + opened);
            WirelessCraftingTerminalMenu menu = (WirelessCraftingTerminalMenu) opened;
            helper.assertTrue(menu.lockedSlot() == 30 && menu.lockedMenuSlot() == 21, "la case verrouillee : " + menu.lockedSlot());
            helper.assertTrue(new TerminalLocator.InInventory(30).equals(clientLocator(helper, player, true)), "le client recoit la case 30");
            helper.assertFalse(menu.getSlot(21).mayPickup(player), "la case 30 ne se prend pas");
            menu.clicked(21, 0, ClickType.QUICK_MOVE, player);
            helper.assertTrue(inventory.getItem(30) == terminal, "Maj-clic : le terminal reste en case 30");

            menu.getSlot(CraftingTerminalMenu.GRID_FIRST).set(new ItemStack(Items.OAK_PLANKS, 2));
            helper.assertTrue(storedCell(terminal, 0).is(Items.OAK_PLANKS) && storedCell(terminal, 0).getCount() == 2,
                    "la grille est ecrite sur la pile : " + storedCell(terminal, 0));
            menu.broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(terminal) == 100_000 - 200, "une seconde de decharge : " + WirelessTerminalItem.energy(terminal));

            inventory.setItem(30, ItemStack.EMPTY);
            inventory.setItem(12, terminal);
            helper.assertFalse(menu.stillValid(player), "deplace : le menu n'est plus valide");
            helper.assertTrue("unlinked".equals(menu.wirelessProblem()) && !menu.contents().online(), "deplace : plus de reseau : " + menu.wirelessProblem());
        }).thenIdle(21).thenExecute(() -> {
            WirelessCraftingTerminalMenu menu = (WirelessCraftingTerminalMenu) player.containerMenu;
            menu.broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(terminal) == 100_000 - 200, "deplace : plus de decharge : " + WirelessTerminalItem.energy(terminal));
            close(player);
            helper.assertTrue(countIn(inventory, Items.OAK_PLANKS) == 0 && itemEntities(helper) == 0, "fermer ne rend rien : la grille reste sur l'objet");
            helper.assertTrue(storedCell(terminal, 0).getCount() == 2, "l'objet garde ses 2 planches : " + storedCell(terminal, 0));

            TerminalMenu reopened = pressKey(helper, player);
            helper.assertTrue(reopened instanceof WirelessCraftingTerminalMenu && reopened.lockedSlot() == 12, "rouvert depuis la case 12 : " + reopened.lockedSlot());
            ItemStack cell = reopened.getSlot(CraftingTerminalMenu.GRID_FIRST).getItem();
            helper.assertTrue(cell.is(Items.OAK_PLANKS) && cell.getCount() == 2, "il retrouve ses planches : " + cell);
            inventory.setItem(12, ItemStack.EMPTY);
            helper.assertFalse(reopened.stillValid(player), "retire : le menu n'est plus valide");
            close(player);
            helper.assertTrue(countIn(inventory, Items.OAK_PLANKS) == 0 && itemEntities(helper) == 0, "toujours rien de rendu");
        }).thenSucceed();
    }

    /**
     * Avec Curios : le terminal de fabrication porte dans la case « charme » (le tag {@code curios:charm} l'y admet, le fichier
     * {@code curios/entities} donne la case au joueur) passe avant celui de la main. Le menu n'a pas de case verrouillee ; le client recoit la
     * case d'accessoire. La grille et la decharge vont sur la pile de Curios elle-meme. Retire de la case, le menu n'est plus valide et n'a
     * plus de reseau ; la touche ouvre alors celui de la main. Sans Curios, le test reussit tout de suite.
     */
    @GameTest(template = "empty5", timeoutTicks = 80)
    public static void accessoryTerminalOpensFirst(GameTestHelper helper) {
        if (!CuriosSlots.isLoaded()) {
            helper.succeed();
            return;
        }
        StorageGameTests.buildNetwork(helper);
        KeyPlayer player = player(helper, "piko_touche_accessoire");
        Inventory inventory = player.getInventory();
        inventory.setItem(0, linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 100_000));
        // Curios ne cree les cases d'un joueur qu'a la premiere lecture de son inventaire, ce que fait son tick ; le joueur factice ne tique
        // pas : un tick de Curios, a la main
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(player));
        IItemHandler curios = CuriosSlots.of(player);
        helper.assertTrue(curios != null && curios.getSlots() > 0, "le joueur a des cases d'accessoire : " + (curios == null ? "aucune capacite" : curios.getSlots()));
        int slot = -1;
        for (int i = 0; i < curios.getSlots() && slot < 0; i++) {
            if (curios.insertItem(i, linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 100_000), false).isEmpty()) {
                slot = i;
            }
        }
        helper.assertTrue(slot >= 0, "une case d'accessoire accepte le terminal de fabrication");
        int accessory = slot;
        ItemStack worn = curios.getStackInSlot(accessory);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            TerminalMenu opened = pressKey(helper, player);
            helper.assertTrue(opened instanceof WirelessCraftingTerminalMenu, "l'accessoire avant la main : " + opened.terminalLocator());
            helper.assertTrue(new TerminalLocator.InAccessory(accessory).equals(opened.terminalLocator()), "l'emplacement : " + opened.terminalLocator());
            helper.assertTrue(opened.lockedSlot() == -1 && opened.lockedMenuSlot() == -1, "pas de case verrouillee : " + opened.lockedSlot());
            helper.assertTrue(new TerminalLocator.InAccessory(accessory).equals(clientLocator(helper, player, true)), "le client recoit la case d'accessoire");
            helper.assertTrue(opened.wirelessProblem() == null && opened.contents().online(), "le reseau est la : " + opened.wirelessProblem());
            ItemStack live = CuriosSlots.get(player, accessory);
            helper.assertTrue(live == worn, "Curios rend la pile elle-meme, pas une copie");

            opened.getSlot(CraftingTerminalMenu.GRID_FIRST).set(new ItemStack(Items.OAK_PLANKS, 2));
            helper.assertTrue(storedCell(worn, 0).getCount() == 2, "la grille est ecrite sur la pile portee : " + storedCell(worn, 0));
            opened.broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(worn) == 100_000 - 200, "une seconde de decharge : " + WirelessTerminalItem.energy(worn));

            ItemStack taken = CuriosSlots.of(player).extractItem(accessory, 1, false);
            helper.assertTrue(taken == worn || ItemStack.isSameItemSameComponents(taken, worn), "la pile sort de la case");
            helper.assertFalse(opened.stillValid(player), "retire : le menu n'est plus valide");
            helper.assertTrue("unlinked".equals(opened.wirelessProblem()) && !opened.contents().online(), "retire : plus de reseau");
            close(player);
            helper.assertTrue(countIn(inventory, Items.OAK_PLANKS) == 0 && itemEntities(helper) == 0, "fermer ne rend rien");

            TerminalMenu main = pressKey(helper, player);
            helper.assertTrue(!(main instanceof CraftingTerminalMenu) && main.lockedSlot() == 0, "puis la main : " + main.terminalLocator());
            close(player);
        }).thenSucceed();
    }
}

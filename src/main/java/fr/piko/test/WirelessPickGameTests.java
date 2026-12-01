package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.CraftingTerminalMenu;
import fr.piko.storage.StorageNetwork;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TerminalLocator;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.WirelessCraftingTerminalMenu;
import fr.piko.storage.WirelessPick;
import fr.piko.storage.WirelessTerminalItem;
import fr.piko.storage.craft.CraftRateLimiter;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le clic molette avec un terminal sans fil sur soi, cote serveur ({@link WirelessPick#apply}) : la pile tiree du stock, l'inventaire plein
 * qui ne perd rien, le terminal hors de portee qui ne prend rien, et l'objet fabricable qui ouvre le terminal (puis, cote client, le plan).
 * La partie client (l'evenement du clic molette, l'ecran du plan) ne se teste pas ici. Le reseau est celui de
 * {@link StorageGameTests#buildNetwork}, ses motifs ceux de {@link StorageGameTests#processor} (planches et batons).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class WirelessPickGameTests {
    /**
     * Un joueur factice dont {@code openMenu} fait ce que ferait celui d'un vrai joueur (NeoForge le refuse a un {@code FakePlayer}) : le menu
     * est cree (identifiant 7) et devient le sien. Il garde le dernier message de sa barre d'action.
     */
    private static final class PickPlayer extends FakePlayer {
        int opened;
        @Nullable
        Component lastMessage;

        PickPlayer(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        }

        @Override
        public OptionalInt openMenu(MenuProvider menu, Consumer<RegistryFriendlyByteBuf> extraDataWriter) {
            opened++;
            AbstractContainerMenu created = menu.createMenu(7, getInventory(), this);
            if (created != null) {
                containerMenu = created;
            }
            return OptionalInt.of(7);
        }

        @Override
        public void displayClientMessage(Component message, boolean actionBar) {
            lastMessage = message;
        }
    }

    /** Un joueur en survie, inventaire vide, a 2 blocs de l'ordinateur central ; sa cadence de clic molette est remise a zero. */
    private static PickPlayer player(GameTestHelper helper, String name) {
        PickPlayer player = new PickPlayer(helper.getLevel(), name);
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().selected = 0;
        Vec3 near = helper.absoluteVec(new Vec3(0.5, 1, 3.5));
        player.moveTo(near.x, near.y, near.z);
        CraftRateLimiter.forget(player.getUUID());
        return player;
    }

    private static ItemStack linked(GameTestHelper helper, Item item, int energy) {
        ItemStack stack = new ItemStack(item);
        stack.set(PikoDataComponents.ENERGY.get(), energy);
        stack.set(PikoDataComponents.WIRELESS_LINK.get(), GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(StorageGameTests.CONTROLLER)));
        return stack;
    }

    @Nullable
    private static StorageNetwork live(GameTestHelper helper) {
        return StorageNetworkManager.find(helper.getLevel(), helper.absolutePos(StorageGameTests.CONTROLLER));
    }

    private static boolean online(GameTestHelper helper) {
        StorageNetwork network = live(helper);
        return network != null && network.isActive();
    }

    /** Un clic molette ; la cadence est remise a zero d'abord, pour enchainer les essais dans le meme tick. */
    private static WirelessPick.Result pick(PickPlayer player, ItemStack picked) {
        CraftRateLimiter.forget(player.getUUID());
        return WirelessPick.apply(player, picked);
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

    /**
     * 100 pierres en stock, le terminal simple en case 20, de la terre en main (case 0) : le clic molette met une pile de 64 pierres dans la
     * case 1, la premiere vide de la barre, qui devient la case choisie ; le stock baisse d'autant et le terminal paie 200 FE. Barre pleine
     * ensuite : la terre tenue part dans les rangees, les 36 pierres restantes prennent sa place. Rien d'ecrase, rien au sol. Une pierre
     * renommee en stock n'est pas la pierre nue. Deux clics dans le meme tick : le second est ignore (cadence).
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void stockGoesToTheHand(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        PickPlayer player = player(helper, "piko_molette_stock");
        Inventory inventory = player.getInventory();
        ItemStack terminal = linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 100_000);
        inventory.setItem(20, terminal);
        inventory.setItem(0, new ItemStack(Items.DIRT, 5));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.STONE, 100), false);
            WirelessPick.Result result = pick(player, new ItemStack(Items.STONE));
            helper.assertTrue(result == WirelessPick.Result.TAKEN, "la pierre est prise : " + result + ", " + key(player.lastMessage));
            helper.assertTrue(inventory.selected == 1 && inventory.getItem(1).is(Items.STONE) && inventory.getItem(1).getCount() == 64,
                    "64 pierres en case 1, choisie : " + inventory.selected + ", " + inventory.getItem(1));
            helper.assertTrue(inventory.getItem(0).is(Items.DIRT) && inventory.getItem(0).getCount() == 5, "la terre reste en case 0 : " + inventory.getItem(0));
            helper.assertTrue(StorageGameTests.stock(network, Items.STONE) == 36, "36 pierres restent : " + StorageGameTests.stock(network, Items.STONE));
            helper.assertTrue(WirelessTerminalItem.energy(terminal) == 100_000 - 200, "une seconde d'ouverture payee : " + WirelessTerminalItem.energy(terminal));
            helper.assertTrue(inventory.getItem(20) == terminal, "le terminal n'a pas bouge");

            // la cadence : un second clic dans le meme tick ne fait rien
            helper.assertTrue(WirelessPick.apply(player, new ItemStack(Items.STONE)) == WirelessPick.Result.IGNORED, "le second clic du tick est ignore");

            // barre pleine (les 64 pierres de la case 1 sont remplacees, comme si on les avait posees), la terre en main : elle part dans la
            // premiere case vide des rangees (9), la pierre prend sa place
            for (int slot = 1; slot < 9; slot++) {
                inventory.setItem(slot, new ItemStack(Items.COBBLESTONE));
            }
            inventory.selected = 0;
            result = pick(player, new ItemStack(Items.STONE));
            helper.assertTrue(result == WirelessPick.Result.TAKEN, "la pierre est prise, barre pleine : " + result);
            helper.assertTrue(inventory.selected == 0 && inventory.getItem(0).is(Items.STONE) && inventory.getItem(0).getCount() == 36,
                    "les 36 dernieres en case 0 : " + inventory.getItem(0));
            helper.assertTrue(inventory.getItem(9).is(Items.DIRT) && inventory.getItem(9).getCount() == 5, "la terre en case 9 : " + inventory.getItem(9));
            helper.assertTrue(countIn(inventory, Items.COBBLESTONE) == 8 && countIn(inventory, Items.DIRT) == 5, "rien d'ecrase");
            helper.assertTrue(StorageGameTests.stock(network, Items.STONE) == 0, "le stock est vide");
            helper.assertTrue(itemEntities(helper) == 0, "rien par terre : " + itemEntities(helper));

            // composants exacts : une pierre renommee en stock ne sort pas pour la pierre nue (ni fabricable : rien)
            ItemStack named = new ItemStack(Items.STONE, 10);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Pierre de Piko"));
            network.insert(named, false);
            inventory.setItem(10, ItemStack.EMPTY);
            player.lastMessage = null;
            result = pick(player, new ItemStack(Items.STONE));
            helper.assertTrue(result == WirelessPick.Result.MISSING && player.lastMessage == null,
                    "la pierre nue n'est pas en stock, et rien n'est dit : " + result + ", " + key(player.lastMessage));
            helper.assertTrue(StorageGameTests.stock(network, Items.STONE) == 10 && countIn(inventory, Items.STONE) == 36, "la pierre renommee reste");
        }).thenSucceed();
    }

    /**
     * Les 36 cases pleines (le terminal en case 20, de la terre partout ailleurs) : « Inventaire plein », rien ne sort du reseau, rien ne
     * change dans l'inventaire, rien au sol, et le terminal ne paie rien.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void fullInventoryLosesNothing(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        PickPlayer player = player(helper, "piko_molette_plein");
        Inventory inventory = player.getInventory();
        ItemStack terminal = linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 100_000);
        for (int slot = 0; slot < 36; slot++) {
            inventory.setItem(slot, slot == 20 ? terminal : new ItemStack(Items.DIRT, 3));
        }
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.STONE, 100), false);
            WirelessPick.Result result = pick(player, new ItemStack(Items.STONE));
            helper.assertTrue(result == WirelessPick.Result.FULL && "message.piko.wireless.pick.full".equals(key(player.lastMessage)),
                    "inventaire plein : " + result + ", " + key(player.lastMessage));
            helper.assertTrue(StorageGameTests.stock(network, Items.STONE) == 100, "les 100 pierres restent : " + StorageGameTests.stock(network, Items.STONE));
            helper.assertTrue(countIn(inventory, Items.STONE) == 0 && countIn(inventory, Items.DIRT) == 35 * 3, "l'inventaire n'a pas change");
            helper.assertTrue(inventory.getItem(20) == terminal && inventory.selected == 0, "le terminal et la case choisie n'ont pas bouge");
            helper.assertTrue(WirelessTerminalItem.energy(terminal) == 100_000, "rien paye : " + WirelessTerminalItem.energy(terminal));
            helper.assertTrue(itemEntities(helper) == 0, "rien par terre : " + itemEntities(helper));
        }).thenSucceed();
    }

    /**
     * Hors de portee (100 blocs), puis decharge, puis non relie, puis sans terminal : rien ne sort du reseau, et le message dit pourquoi.
     * Creatif, spectateur ou un menu deja ouvert : ignore. Un modele vide : ignore.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void outOfReachTakesNothing(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        PickPlayer player = player(helper, "piko_molette_portee");
        Inventory inventory = player.getInventory();
        ItemStack terminal = linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 100_000);
        inventory.setItem(20, terminal);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            network.insert(new ItemStack(Items.STONE, 100), false);
            Runnable untouched = () -> {
                helper.assertTrue(StorageGameTests.stock(network, Items.STONE) == 100, "les 100 pierres restent : " + StorageGameTests.stock(network, Items.STONE));
                helper.assertTrue(countIn(inventory, Items.STONE) == 0, "aucune pierre dans l'inventaire");
                helper.assertTrue(player.containerMenu == player.inventoryMenu && player.opened == 0, "aucun menu ouvert");
            };
            Vec3 near = player.position();
            player.moveTo(near.x + 100, near.y, near.z);
            WirelessPick.Result result = pick(player, new ItemStack(Items.STONE));
            helper.assertTrue(result == WirelessPick.Result.NO_REACH && "message.piko.wireless.too_far.controller".equals(key(player.lastMessage)),
                    "hors de portee : " + result + ", " + key(player.lastMessage));
            helper.assertTrue(WirelessTerminalItem.energy(terminal) == 100_000, "rien paye hors de portee");
            untouched.run();

            player.moveTo(near.x, near.y, near.z);
            terminal.set(PikoDataComponents.ENERGY.get(), 0);
            result = pick(player, new ItemStack(Items.STONE));
            helper.assertTrue(result == WirelessPick.Result.NO_REACH && "message.piko.wireless.empty".equals(key(player.lastMessage)),
                    "decharge : " + result + ", " + key(player.lastMessage));
            untouched.run();

            inventory.setItem(20, new ItemStack(PikoItems.WIRELESS_TERMINAL.get()));
            result = pick(player, new ItemStack(Items.STONE));
            helper.assertTrue(result == WirelessPick.Result.NO_REACH && "message.piko.wireless.unlinked".equals(key(player.lastMessage)),
                    "non relie : " + result + ", " + key(player.lastMessage));
            untouched.run();

            inventory.setItem(20, ItemStack.EMPTY);
            result = pick(player, new ItemStack(Items.STONE));
            helper.assertTrue(result == WirelessPick.Result.NO_TERMINAL && "message.piko.wireless.none".equals(key(player.lastMessage)),
                    "sans terminal : " + result + ", " + key(player.lastMessage));
            untouched.run();

            // a portee et charge, mais en creatif, en spectateur, menu ouvert ou modele vide : ignore, sans message
            inventory.setItem(20, linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 100_000));
            player.lastMessage = null;
            helper.assertTrue(pick(player, ItemStack.EMPTY) == WirelessPick.Result.IGNORED, "modele vide ignore");
            player.setGameMode(GameType.CREATIVE);
            helper.assertTrue(pick(player, new ItemStack(Items.STONE)) == WirelessPick.Result.IGNORED, "creatif ignore");
            player.setGameMode(GameType.SPECTATOR);
            helper.assertTrue(pick(player, new ItemStack(Items.STONE)) == WirelessPick.Result.IGNORED, "spectateur ignore");
            player.setGameMode(GameType.SURVIVAL);
            player.containerMenu = new TerminalMenu(3, inventory, helper.absolutePos(StorageGameTests.CONTROLLER));
            helper.assertTrue(pick(player, new ItemStack(Items.STONE)) == WirelessPick.Result.IGNORED, "menu ouvert ignore");
            player.containerMenu = player.inventoryMenu;
            helper.assertTrue(player.lastMessage == null, "aucun message : " + key(player.lastMessage));
            untouched.run();
        }).thenSucceed();
    }

    /**
     * Des planches fabricables (motif du processeur) mais aucune en stock : le clic molette ouvre le terminal trouve, ici celui de
     * fabrication en case 25 (son menu, sur cette case), sans rien prendre. Avec le terminal simple seul : le menu du terminal simple. Un
     * objet ni en stock ni fabricable : aucun menu, aucun message.
     */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void craftableItemOpensTheTerminal(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.processor(helper);
        PickPlayer player = player(helper, "piko_molette_plan");
        Inventory inventory = player.getInventory();
        inventory.setItem(25, linked(helper, PikoItems.WIRELESS_CRAFTING_TERMINAL.get(), 100_000));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            StorageNetwork network = live(helper);
            helper.assertTrue(network.craftables().stream().anyMatch(stack -> stack.is(Items.OAK_PLANKS)), "les planches sont fabricables");

            player.lastMessage = null;
            WirelessPick.Result result = pick(player, new ItemStack(Items.DIAMOND_BLOCK));
            helper.assertTrue(result == WirelessPick.Result.MISSING && player.lastMessage == null,
                    "ni en stock ni fabricable : rien n'est dit, comme le vanilla : " + result + ", " + key(player.lastMessage));
            helper.assertTrue(player.opened == 0 && player.containerMenu == player.inventoryMenu, "aucun menu pour le bloc de diamant");

            result = pick(player, new ItemStack(Items.OAK_PLANKS));
            helper.assertTrue(result == WirelessPick.Result.PLAN, "le plan est demande : " + result + ", " + key(player.lastMessage));
            helper.assertTrue(player.opened == 1 && player.containerMenu instanceof WirelessCraftingTerminalMenu menu
                            && new TerminalLocator.InInventory(25).equals(menu.terminalLocator()) && menu.containerId == 7,
                    "le terminal de fabrication s'ouvre sur sa case : " + player.containerMenu);
            helper.assertTrue(countIn(inventory, Items.OAK_PLANKS) == 0 && StorageGameTests.stock(network, Items.OAK_PLANKS) == 0, "rien n'est pris");
            // menu ouvert : un nouveau clic molette ne fait rien
            helper.assertTrue(pick(player, new ItemStack(Items.OAK_PLANKS)) == WirelessPick.Result.IGNORED && player.opened == 1, "menu ouvert : ignore");
            player.containerMenu.removed(player);
            player.containerMenu = player.inventoryMenu;

            // le terminal simple seul : son menu
            inventory.setItem(25, ItemStack.EMPTY);
            inventory.setItem(3, linked(helper, PikoItems.WIRELESS_TERMINAL.get(), 100_000));
            result = pick(player, new ItemStack(Items.STICK));
            helper.assertTrue(result == WirelessPick.Result.PLAN && player.opened == 2 && player.containerMenu instanceof TerminalMenu menu
                            && !(menu instanceof CraftingTerminalMenu) && new TerminalLocator.InInventory(3).equals(menu.terminalLocator()),
                    "le terminal simple s'ouvre : " + result + ", " + player.containerMenu);
            player.containerMenu.removed(player);
            player.containerMenu = player.inventoryMenu;
            helper.assertTrue(itemEntities(helper) == 0, "rien par terre : " + itemEntities(helper));
        }).thenSucceed();
    }
}

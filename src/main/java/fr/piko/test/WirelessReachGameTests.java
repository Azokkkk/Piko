package fr.piko.test;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.block.MachineBlock;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.StorageNetworkManager;
import fr.piko.storage.TerminalMenu;
import fr.piko.storage.WirelessAccessPointBlockEntity;
import fr.piko.storage.WirelessCraftingTerminalMenu;
import fr.piko.storage.WirelessReach;
import fr.piko.storage.WirelessTerminalItem;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * La portee des terminaux sans fil ({@link WirelessReach}) : le reseau de {@link StorageGameTests#buildNetwork} (ordinateur central en
 * (0,1,1), cable, lecteur), un point d'acces pose sur le cable, et des joueurs factices deplaces le long de l'axe x, a la hauteur de
 * l'ordinateur central : leur distance a lui est leur abscisse relative. Le terminal simple et le terminal de fabrication sans fil sont
 * essayes tous les deux.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class WirelessReachGameTests {
    static final BlockPos ACCESS_POINT = new BlockPos(1, 2, 1);

    /** Un joueur factice en survie, inventaire vide, dans {@code level}, avec un terminal sans fil relie dans la main. */
    private static ServerPlayer player(GameTestHelper helper, ServerLevel level, String name, Item item) {
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.getInventory().selected = 0;
        ItemStack terminal = new ItemStack(item);
        terminal.set(PikoDataComponents.ENERGY.get(), 100_000);
        terminal.set(PikoDataComponents.WIRELESS_LINK.get(), GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(StorageGameTests.CONTROLLER)));
        player.setItemInHand(InteractionHand.MAIN_HAND, terminal);
        at(helper, player, 2);
        return player;
    }

    private static ServerPlayer player(GameTestHelper helper, String name, Item item) {
        return player(helper, helper.getLevel(), name, item);
    }

    /** Le joueur a {@code distance} blocs de l'ordinateur central, sur l'axe x, a sa hauteur (dans la dimension du joueur). */
    private static void at(GameTestHelper helper, ServerPlayer player, double distance) {
        Vec3 controller = Vec3.atCenterOf(helper.absolutePos(StorageGameTests.CONTROLLER));
        player.moveTo(controller.x + distance, controller.y, controller.z);
    }

    private static ItemStack held(ServerPlayer player) {
        return player.getMainHandItem();
    }

    private static WirelessReach.Reach reach(ServerPlayer player) {
        return WirelessReach.of(held(player), player);
    }

    /** Le point d'acces pose sur le cable du reseau, avec {@code amplifiers} amplificateurs. */
    private static WirelessAccessPointBlockEntity accessPoint(GameTestHelper helper, int amplifiers) {
        helper.setBlock(ACCESS_POINT, PikoBlocks.WIRELESS_ACCESS_POINT.get());
        WirelessAccessPointBlockEntity point = helper.getBlockEntity(ACCESS_POINT);
        for (int i = 0; i < amplifiers; i++) {
            helper.assertTrue(point.addAmplifier(), "amplificateur " + (i + 1));
        }
        return point;
    }

    private static boolean online(GameTestHelper helper) {
        return StorageNetworkManager.isOnline(helper.getLevel(), helper.absolutePos(StorageGameTests.CONTROLLER));
    }

    private static boolean powered(GameTestHelper helper) {
        return helper.getBlockState(ACCESS_POINT).getValue(MachineBlock.POWERED);
    }

    /** La cle de traduction d'un texte, et ses arguments. */
    private static String key(Component component) {
        return component != null && component.getContents() instanceof TranslatableContents t ? t.getKey() : String.valueOf(component);
    }

    private static Object[] args(Component component) {
        return ((TranslatableContents) component.getContents()).getArgs();
    }

    /**
     * Sans point d'acces, rien ne change : 64 blocs autour de l'ordinateur central, 10 FE/t. Au-dela, « hors de portee », compte depuis
     * l'ordinateur central (sa distance et sa portee, dans le voile et dans le message du terminal simple, qui refuse de s'ouvrir).
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void controllerKeepsItsRange(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ServerPlayer player = player(helper, "piko_portee_central", PikoItems.WIRELESS_TERMINAL.get());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            at(helper, player, 30);
            WirelessReach.Reach near = reach(player);
            helper.assertTrue(near.problem() == null && near.cost() == WirelessTerminalItem.COST_PER_TICK, "a 30 blocs : " + near);
            at(helper, player, 63.5);
            helper.assertTrue(reach(player).problem() == null, "a 63,5 blocs : " + reach(player));
            at(helper, player, 70);
            WirelessReach.Reach far = reach(player);
            helper.assertTrue("too_far".equals(far.problem()) && far.source() == WirelessReach.Source.CONTROLLER && far.distance() == 70
                    && far.range() == WirelessReach.CONTROLLER_RANGE, "a 70 blocs : " + far);
            Component detail = WirelessReach.detail(far.problem(), far.source(), far.distance(), far.range());
            helper.assertTrue("gui.piko.terminal.wireless.from_controller".equals(key(detail)) && List.of(args(detail)).equals(List.of(70, 64)),
                    "le voile dit d'ou se compte la portee : " + detail);
            helper.assertTrue("message.piko.wireless.too_far.controller".equals(key(WirelessReach.message(far))), "et le message aussi");
            var result = held(player).use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(result.getResult() == InteractionResult.FAIL, "le terminal simple refuse de s'ouvrir : " + result.getResult());
        }).thenSucceed();
    }

    /**
     * Un point d'acces en service (2 amplificateurs : 192 blocs) porte les deux terminaux sans fil bien au-dela de l'ordinateur central :
     * a 150 blocs, le terminal simple reste ouvert et le terminal de fabrication voit le reseau. A 250 blocs, « hors de portee » se compte
     * depuis le point d'acces, le plus proche (249 blocs, portee 192), et le menu l'envoie au client.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void accessPointCarriesBothTerminals(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        WirelessAccessPointBlockEntity point = accessPoint(helper, 2);
        ServerPlayer simple = player(helper, "piko_portee_simple", PikoItems.WIRELESS_TERMINAL.get());
        ServerPlayer crafter = player(helper, "piko_portee_fabrication", PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        BlockPos controller = helper.absolutePos(StorageGameTests.CONTROLLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(powered(helper), "point d'acces en service")).thenExecute(() -> {
            helper.assertTrue(point.range() == 192 && point.energyPerTick() == 75, "portee et consommation : " + point.range() + ", "
                    + point.energyPerTick());
            at(helper, simple, 150);
            at(helper, crafter, 150);
            WirelessReach.Reach reach = reach(simple);
            helper.assertTrue(reach.problem() == null && reach.source() == WirelessReach.Source.ACCESS_POINT, "a 150 blocs, par le point d'acces : "
                    + reach);
            TerminalMenu plain = new TerminalMenu(8, simple.getInventory(), controller, InteractionHand.MAIN_HAND);
            helper.assertTrue(plain.stillValid(simple), "le terminal simple reste ouvert a 150 blocs");
            WirelessCraftingTerminalMenu menu = new WirelessCraftingTerminalMenu(9, crafter.getInventory(), controller, InteractionHand.MAIN_HAND);
            helper.assertTrue(menu.wirelessProblem() == null && menu.contents().online(), "le terminal de fabrication voit le reseau : "
                    + menu.wirelessProblem());

            at(helper, crafter, 250);
            helper.assertTrue("too_far".equals(menu.wirelessProblem()) && !menu.contents().online(), "a 250 blocs : " + menu.wirelessProblem());
            Component detail = menu.wirelessDetail();
            helper.assertTrue("gui.piko.terminal.wireless.from_access_point".equals(key(detail)) && List.of(args(detail)).equals(List.of(249, 192)),
                    "depuis le point d'acces, le plus proche : " + detail);
            // ce que le client recoit : le probleme, la sorte de la source, sa distance et sa portee (donnees 0 a 3 du menu)
            int[] sent = new int[4];
            menu.addSlotListener(new net.minecraft.world.inventory.ContainerListener() {
                @Override
                public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu m, int slot, ItemStack stack) {
                }

                @Override
                public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu m, int index, int value) {
                    if (index < sent.length) {
                        sent[index] = value;
                    }
                }
            });
            helper.assertTrue(sent[0] == TerminalMenu.problemIndex("too_far") && sent[1] == WirelessReach.Source.ACCESS_POINT.ordinal()
                    && sent[2] == 249 && sent[3] == 192, "envoye au client : " + java.util.Arrays.toString(sent));
        }).thenSucceed();
    }

    /**
     * Le point d'acces casse, sa portee s'en va : a 100 blocs, le joueur que portait le point d'acces (1 amplificateur, 128 blocs) est hors
     * de portee de l'ordinateur central. L'amplificateur tombe au sol.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void brokenAccessPointTakesItsRange(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        accessPoint(helper, 1);
        ServerPlayer player = player(helper, "piko_portee_casse", PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(powered(helper), "point d'acces en service")).thenExecute(() -> {
            at(helper, player, 100);
            helper.assertTrue(reach(player).problem() == null, "a 100 blocs, par le point d'acces : " + reach(player));
            helper.destroyBlock(ACCESS_POINT);
            WirelessReach.Reach after = reach(player);
            helper.assertTrue("too_far".equals(after.problem()) && after.source() == WirelessReach.Source.CONTROLLER && after.distance() == 100,
                    "casse : hors de portee de l'ordinateur central : " + after);
            List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2),
                    e -> e.getItem().is(PikoItems.RANGE_AMPLIFIER.get()));
            helper.assertTrue(dropped.size() == 1 && dropped.getFirst().getItem().getCount() == 1, "l'amplificateur tombe : " + dropped.size());
            dropped.forEach(ItemEntity::discard);
        }).thenSucceed();
    }

    /**
     * Sans energie a donner, le point d'acces ne se met pas en service et ne compte pas : hors de portee, depuis l'ordinateur central. Le
     * reseau rechargé, il se met en service et le joueur est a portee. Quatre amplificateurs au plus.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void accessPointWithoutEnergyDoesNotCount(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        StorageGameTests.withoutNetworkEnergy(helper);
        WirelessAccessPointBlockEntity point = accessPoint(helper, 3);
        helper.assertTrue(point.addAmplifier() && !point.addAmplifier() && point.amplifiers() == 4, "quatre amplificateurs au plus");
        helper.assertTrue(point.removeAmplifier() && point.amplifiers() == 3, "un se reprend");
        ServerPlayer player = player(helper, "piko_portee_sans_energie", PikoItems.WIRELESS_TERMINAL.get());
        helper.startSequence().thenIdle(41).thenExecute(() -> {
            helper.assertFalse(powered(helper), "sans energie, hors service");
            helper.assertTrue(online(helper), "le reseau, lui, est en ligne");
            at(helper, player, 100);
            WirelessReach.Reach reach = reach(player);
            helper.assertTrue("too_far".equals(reach.problem()) && reach.source() == WirelessReach.Source.CONTROLLER, "il ne compte pas : " + reach);
            helper.assertTrue("message.piko.access_point.inactive".equals(key(fr.piko.storage.WirelessAccessPointBlock.status(point).get(1))),
                    "son etat le dit");
            StorageControllerBlockEntity controller = helper.getBlockEntity(StorageGameTests.CONTROLLER);
            controller.getEnergy().setStored(StorageControllerBlockEntity.CAPACITY);
        }).thenWaitUntil(() -> helper.assertTrue(powered(helper), "recharge : en service")).thenExecute(() -> {
            WirelessReach.Reach reach = reach(player);
            helper.assertTrue(reach.problem() == null && reach.source() == WirelessReach.Source.ACCESS_POINT, "a portee : " + reach);
        }).thenSucceed();
    }

    /**
     * D'une autre dimension (le Nether), le terminal n'atteint son reseau qu'avec la carte interdimensionnelle : sans carte ou avec la carte
     * de portee illimitee, « autre dimension ». Avec elle, le terminal de fabrication voit le reseau de l'Overworld et se decharge de
     * 50 FE/t.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void otherDimensionNeedsTheInterdimensionalCard(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "le Nether existe");
        ServerPlayer player = player(helper, nether, "piko_portee_nether", PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        BlockPos controller = helper.absolutePos(StorageGameTests.CONTROLLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            at(helper, player, 0);
            helper.assertTrue("other_dimension".equals(reach(player).problem()), "sans carte : " + reach(player));
            held(player).set(PikoDataComponents.WIRELESS_RANGE_CARD.get(), WirelessReach.CARD_DIMENSION);
            helper.assertTrue("other_dimension".equals(reach(player).problem()), "carte de portee illimitee : " + reach(player));
            helper.assertTrue("gui.piko.terminal.wireless.other_dimension.detail".equals(key(WirelessReach.detail("other_dimension",
                    WirelessReach.Source.CONTROLLER, 0, 0))), "le voile dit quelle carte il faut");
            held(player).set(PikoDataComponents.WIRELESS_RANGE_CARD.get(), WirelessReach.CARD_ALL);
            WirelessReach.Reach reach = reach(player);
            helper.assertTrue(reach.problem() == null && reach.cost() == WirelessReach.COST_OTHER_DIMENSION, "carte interdimensionnelle : " + reach);
            WirelessCraftingTerminalMenu menu = new WirelessCraftingTerminalMenu(9, player.getInventory(), controller, InteractionHand.MAIN_HAND);
            helper.assertTrue(menu.wirelessProblem() == null && menu.contents().online(), "le reseau de l'Overworld, depuis le Nether : "
                    + menu.wirelessProblem());
            int before = WirelessTerminalItem.energy(held(player));
            menu.broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(held(player)) == before - WirelessReach.COST_OTHER_DIMENSION * 20,
                    "50 FE/t : " + (before - WirelessTerminalItem.energy(held(player))));
        }).thenSucceed();
    }

    /**
     * Dans la dimension de l'ordinateur central, la carte de portee illimitee porte le terminal a 5 000 blocs, pour 20 FE/t ; sans elle, hors
     * de portee. Une liaison vers une base non chargee dit « base non chargee » sans jamais charger son chunk.
     */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void infiniteCardAndUnloadedBase(GameTestHelper helper) {
        StorageGameTests.buildNetwork(helper);
        ServerPlayer player = player(helper, "piko_portee_illimitee", PikoItems.WIRELESS_TERMINAL.get());
        BlockPos controller = helper.absolutePos(StorageGameTests.CONTROLLER);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(online(helper), "reseau en ligne")).thenExecute(() -> {
            at(helper, player, 5_000);
            helper.assertTrue("too_far".equals(reach(player).problem()), "sans carte : " + reach(player));
            held(player).set(PikoDataComponents.WIRELESS_RANGE_CARD.get(), WirelessReach.CARD_DIMENSION);
            WirelessReach.Reach reach = reach(player);
            helper.assertTrue(reach.problem() == null && reach.cost() == WirelessReach.COST_CARD, "avec la carte : " + reach);
            TerminalMenu menu = new TerminalMenu(8, player.getInventory(), controller, InteractionHand.MAIN_HAND);
            helper.assertTrue(menu.stillValid(player) && menu.contents().online(), "le terminal simple voit le reseau a 5 000 blocs");
            int before = WirelessTerminalItem.energy(held(player));
            menu.broadcastChanges();
            helper.assertTrue(WirelessTerminalItem.energy(held(player)) == before - WirelessReach.COST_CARD * 20,
                    "20 FE/t : " + (before - WirelessTerminalItem.energy(held(player))));

            // une base qu'aucun joueur ne tient chargee, a 30 000 blocs : le joueur a cote, avec la carte
            BlockPos away = controller.offset(30_000, 0, 0);
            helper.assertFalse(helper.getLevel().isLoaded(away), "la base lointaine n'est pas chargee");
            held(player).set(PikoDataComponents.WIRELESS_LINK.get(), GlobalPos.of(helper.getLevel().dimension(), away));
            at(helper, player, 30_010);
            helper.assertTrue("unloaded".equals(reach(player).problem()), "base non chargee : " + reach(player));
            helper.assertFalse(helper.getLevel().isLoaded(away), "et son chunk n'a pas ete charge");
        }).thenSucceed();
    }

    /**
     * Les recettes des cartes : le terminal de la grille garde sa liaison, son energie et son nom, et prend la carte. La carte
     * interdimensionnelle sur un terminal qui avait la carte de portee illimitee la rend ; la carte de portee illimitee ne va pas sur un
     * terminal qui a mieux. Le terminal de fabrication fait d'un terminal muni d'une carte la garde.
     */
    @GameTest(template = "empty5")
    public static void cardRecipesKeepTheTerminal(GameTestHelper helper) {
        Level level = helper.getLevel();
        ItemStack terminal = new ItemStack(PikoItems.WIRELESS_TERMINAL.get());
        GlobalPos link = GlobalPos.of(level.dimension(), helper.absolutePos(StorageGameTests.CONTROLLER));
        terminal.set(PikoDataComponents.WIRELESS_LINK.get(), link);
        terminal.set(PikoDataComponents.ENERGY.get(), 12_345);
        terminal.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Poche"));

        CraftingInput first = CraftingInput.of(2, 1, List.of(terminal, new ItemStack(PikoItems.INFINITE_RANGE_CARD.get())));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, first, level);
        helper.assertTrue(recipe.isPresent(), "terminal + carte de portee illimitee : une recette");
        ItemStack withCard = recipe.get().value().assemble(first, level.registryAccess());
        helper.assertTrue(withCard.is(PikoItems.WIRELESS_TERMINAL.get()) && WirelessReach.card(withCard) == WirelessReach.CARD_DIMENSION
                && link.equals(WirelessTerminalItem.link(withCard)) && WirelessTerminalItem.energy(withCard) == 12_345
                && "Poche".equals(withCard.getHoverName().getString()), "il garde tout et prend la carte : " + withCard.getComponents());

        CraftingInput again = CraftingInput.of(2, 1, List.of(withCard, new ItemStack(PikoItems.INFINITE_RANGE_CARD.get())));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, again, level).isEmpty(), "pas deux fois la meme carte");

        CraftingInput upgrade = CraftingInput.of(2, 1, List.of(withCard, new ItemStack(PikoItems.INTERDIMENSIONAL_RANGE_CARD.get())));
        CraftingRecipe second = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, upgrade, level).orElseThrow().value();
        ItemStack interdimensional = second.assemble(upgrade, level.registryAccess());
        helper.assertTrue(WirelessReach.card(interdimensional) == WirelessReach.CARD_ALL && link.equals(WirelessTerminalItem.link(interdimensional)),
                "carte interdimensionnelle : " + interdimensional.getComponents());
        var remaining = second.getRemainingItems(upgrade);
        helper.assertTrue(remaining.get(0).isEmpty() && remaining.get(1).is(PikoItems.INFINITE_RANGE_CARD.get()),
                "la carte de portee illimitee revient : " + remaining);

        CraftingInput downgrade = CraftingInput.of(2, 1, List.of(interdimensional, new ItemStack(PikoItems.INFINITE_RANGE_CARD.get())));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, downgrade, level).isEmpty(), "pas de carte moindre");

        CraftingInput crafting = CraftingInput.of(3, 1, List.of(withCard, new ItemStack(net.minecraft.world.item.Items.CRAFTING_TABLE),
                new ItemStack(PikoItems.ADVANCED_CIRCUIT.get())));
        ItemStack craftingTerminal = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, crafting, level).orElseThrow().value()
                .assemble(crafting, level.registryAccess());
        helper.assertTrue(craftingTerminal.is(PikoItems.WIRELESS_CRAFTING_TERMINAL.get()) && WirelessReach.card(craftingTerminal) == WirelessReach.CARD_DIMENSION,
                "le terminal de fabrication garde la carte : " + craftingTerminal.getComponents());
        helper.succeed();
    }
}

package fr.piko.test;

import static fr.piko.test.EnergyDiskGameTests.energyDisk;
import static fr.piko.test.EnergyDiskGameTests.stored;
import static fr.piko.test.InventoryInterfaceGameTests.network;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.PikoConfig;
import fr.piko.armor.NovaEnergy;
import fr.piko.block.MachineBlock;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.StorageControllerBlockEntity;
import fr.piko.storage.WirelessChargerBlock;
import fr.piko.storage.WirelessChargerBlockEntity;
import fr.piko.storage.WirelessCharging;
import fr.piko.storage.WirelessTerminalItem;
import fr.piko.api.text.Grouping;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Chargeur sans fil : le reseau (ordinateur central, cable, lecteur avec un disque d'energie de 4 M), et le chargeur pose sur le
 * cable. Les joueurs sont des joueurs factices, que le chargeur trouve dans {@link WirelessCharging#TEST_PLAYERS} (ils ne sont pas dans la
 * liste des joueurs du serveur).
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class WirelessChargerGameTests {
    static final BlockPos CHARGER = new BlockPos(1, 2, 1);

    /** Un joueur factice en survie, inventaire vide, debout pres du chargeur, que le chargeur sait trouver. */
    static ServerPlayer player(GameTestHelper helper, ServerLevel level, String name) {
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.getInventory().clearContent();
        player.removeData(fr.piko.registry.PikoAttachments.WIRELESS_CHARGER);
        player.moveTo(helper.absoluteVec(new Vec3(2.5, 2, 2.5)));
        WirelessCharging.TEST_PLAYERS.put(player.getUUID(), player);
        return player;
    }

    static ServerPlayer player(GameTestHelper helper, String name) {
        return player(helper, helper.getLevel(), name);
    }

    static ServerPlayer withTerminal(ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.WIRELESS_TERMINAL.get()));
        return player;
    }

    static int terminal(ServerPlayer player) {
        return WirelessTerminalItem.energy(player.getMainHandItem());
    }

    /** Le chargeur sur le cable du reseau, pose par {@code owner}. */
    static WirelessChargerBlockEntity charger(GameTestHelper helper, BlockPos pos, ServerPlayer owner) {
        helper.setBlock(pos, PikoBlocks.WIRELESS_CHARGER.get());
        WirelessChargerBlockEntity charger = helper.getBlockEntity(pos);
        charger.setOwner(owner);
        return charger;
    }

    static WirelessChargerBlockEntity charger(GameTestHelper helper, ServerPlayer owner) {
        return charger(helper, CHARGER, owner);
    }

    /** L'ordinateur central sous sa minute de reserve (24 000 FE), qu'il garde : le chargeur n'a que ce que les disques portent. */
    static void disksOnly(GameTestHelper helper) {
        StorageControllerBlockEntity controller = helper.getBlockEntity(InventoryInterfaceGameTests.CONTROLLER);
        controller.getEnergy().setStored(20_000);
    }

    /** Le terminal sans fil du proprietaire se charge, et le reseau paie ce qu'il donne, perte de 10 % comprise. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void chargesTheWirelessTerminal(GameTestHelper helper) {
        network(helper, energyDisk(helper, 1_000_000));
        ServerPlayer player = withTerminal(player(helper, "piko_chargeur_terminal"));
        charger(helper, player);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(terminal(player) >= 40_000, "le terminal se charge : " + terminal(player)))
                .thenExecute(() -> {
                    long given = terminal(player);
                    helper.assertTrue(1_000_000 - stored(helper) >= given + given / 10,
                            "le reseau a paye " + (1_000_000 - stored(helper)) + " FE pour " + given + " FE donnes");
                    helper.assertBlockProperty(CHARGER, MachineBlock.LIT, true);
                })
                .thenSucceed();
    }

    /** L'armure Nova portee se charge, au plus du budget d'un passage (10 000 FE/t pendant 10 ticks). */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void chargesNovaArmor(GameTestHelper helper) {
        network(helper, energyDisk(helper, 4_000_000));
        ServerPlayer player = player(helper, "piko_chargeur_armure");
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(PikoItems.NOVA_CHESTPLATE.get()));
        WirelessChargerBlockEntity charger = charger(helper, player);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(NovaEnergy.get(player.getItemBySlot(EquipmentSlot.CHEST)) > 0, "le plastron se charge"))
                .thenExecute(() -> helper.assertTrue(charger.lastGiven() <= 10_000L * WirelessChargerBlockEntity.PERIOD,
                        "un passage donne au plus son budget : " + charger.lastGiven()))
                .thenWaitUntil(() -> helper.assertTrue(NovaEnergy.get(player.getItemBySlot(EquipmentSlot.CHEST)) >= 200_000,
                        "le plastron continue de se charger : " + NovaEnergy.get(player.getItemBySlot(EquipmentSlot.CHEST))))
                .thenSucceed();
    }

    /**
     * Portee reglee a 16 blocs le temps du test : le joueur a 4 blocs se charge ; celui a 40 blocs, celui d'une autre dimension et celui qui
     * n'est pas lie restent a zero.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void outOfRangeIsNotCharged(GameTestHelper helper) {
        int range = PikoConfig.WIRELESS_CHARGER_RANGE.get();
        PikoConfig.WIRELESS_CHARGER_RANGE.set(16);
        network(helper, energyDisk(helper, 4_000_000));
        ServerPlayer near = withTerminal(player(helper, "piko_chargeur_pres"));
        ServerPlayer far = withTerminal(player(helper, "piko_chargeur_loin"));
        far.moveTo(helper.absoluteVec(new Vec3(42.5, 2, 2.5)));
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        ServerPlayer elsewhere = withTerminal(player(helper, nether == null ? helper.getLevel() : nether, "piko_chargeur_ailleurs"));
        ServerPlayer stranger = withTerminal(player(helper, "piko_chargeur_inconnu"));
        WirelessChargerBlockEntity charger = charger(helper, near);
        charger.toggleLink(far);
        charger.toggleLink(elsewhere);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(terminal(near) >= 40_000, "le joueur proche se charge : " + terminal(near)))
                .thenExecute(() -> {
                    PikoConfig.WIRELESS_CHARGER_RANGE.set(range);
                    helper.assertTrue(nether != null, "le Nether existe");
                    helper.assertTrue(terminal(far) == 0, "le joueur a 40 blocs n'est pas charge : " + terminal(far));
                    helper.assertTrue(terminal(elsewhere) == 0, "le joueur du Nether n'est pas charge : " + terminal(elsewhere));
                    helper.assertTrue(terminal(stranger) == 0, "le joueur non lie n'est pas charge : " + terminal(stranger));
                })
                .thenSucceed();
    }

    /** Disque d'energie vide : rien n'est donne, le chargeur ne s'allume pas. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void emptyNetworkChargesNothing(GameTestHelper helper) {
        network(helper, energyDisk(helper, 0));
        disksOnly(helper);
        ServerPlayer player = withTerminal(player(helper, "piko_chargeur_vide"));
        charger(helper, player);
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(terminal(player) == 0, "rien n'est donne : " + terminal(player));
                    helper.assertBlockProperty(CHARGER, MachineBlock.LIT, false);
                    helper.assertBlockProperty(CHARGER, MachineBlock.POWERED, true);
                })
                .thenSucceed();
    }

    /** Deux joueurs lies : les deux se chargent. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void chargesSeveralPlayers(GameTestHelper helper) {
        network(helper, energyDisk(helper, 4_000_000));
        ServerPlayer owner = withTerminal(player(helper, "piko_chargeur_hote"));
        ServerPlayer friend = withTerminal(player(helper, "piko_chargeur_ami"));
        WirelessChargerBlockEntity charger = charger(helper, owner);
        helper.assertTrue(charger.toggleLink(friend), "l'ami se lie");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(terminal(owner) >= 20_000 && terminal(friend) >= 20_000,
                        "les deux terminaux se chargent : " + terminal(owner) + " et " + terminal(friend)))
                .thenSucceed();
    }

    /**
     * 33 000 FE dans le reseau : le chargeur donne au plus 30 000 FE (la perte est payee en plus), puis s'arrete ; rien n'est donne qui
     * n'ait ete pris aux disques.
     */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void noInfiniteCharge(GameTestHelper helper) {
        network(helper, energyDisk(helper, 33_000));
        disksOnly(helper);
        ServerPlayer player = withTerminal(player(helper, "piko_chargeur_fini"));
        charger(helper, player);
        int[] before = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(terminal(player) > 0, "le terminal se charge"))
                .thenIdle(60)
                .thenExecute(() -> before[0] = terminal(player))
                .thenIdle(30)
                .thenExecute(() -> {
                    long given = terminal(player);
                    helper.assertTrue(given == before[0], "la charge s'est arretee : " + before[0] + " puis " + given);
                    helper.assertTrue(given <= 30_000, "au plus 30 000 FE donnes : " + given);
                    helper.assertTrue(stored(helper) <= 33_000 - (given + given / 10),
                            "le disque a paye : il reste " + stored(helper) + " FE pour " + given + " FE donnes");
                    helper.assertBlockProperty(CHARGER, MachineBlock.LIT, false);
                })
                .thenSucceed();
    }

    /** Un joueur lie a un autre chargeur n'est plus charge par le premier, meme s'il reste dans sa liste ; revenu, il l'est de nouveau. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void linkingElsewhereUnlinks(GameTestHelper helper) {
        network(helper, energyDisk(helper, 4_000_000));
        ServerPlayer player = withTerminal(player(helper, "piko_chargeur_volage"));
        WirelessChargerBlockEntity first = charger(helper, player);
        WirelessChargerBlockEntity second = charger(helper, new BlockPos(3, 2, 3), player);
        helper.assertTrue(first.linked().contains(player.getUUID()), "il reste dans la liste du premier");
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(terminal(player) == 0, "le premier ne le charge plus : " + terminal(player));
                    helper.assertTrue(first.toggleLink(player), "il revient au premier");
                })
                .thenWaitUntil(() -> helper.assertTrue(terminal(player) > 0, "le premier le charge de nouveau"))
                .thenExecute(() -> helper.assertTrue(second.lastGiven() == 0, "le second, hors reseau, ne donne rien"))
                .thenSucceed();
    }

    /** Un signal de redstone arrete le chargeur ; sans signal, il reprend. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void redstoneStopsTheCharger(GameTestHelper helper) {
        network(helper, energyDisk(helper, 4_000_000));
        ServerPlayer player = withTerminal(player(helper, "piko_chargeur_redstone"));
        charger(helper, player);
        helper.setBlock(CHARGER.above(), Blocks.REDSTONE_BLOCK);
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(terminal(player) == 0, "arrete par la redstone : " + terminal(player));
                    helper.assertBlockProperty(CHARGER, MachineBlock.POWERED, false);
                    helper.setBlock(CHARGER.above(), Blocks.AIR);
                })
                .thenWaitUntil(() -> helper.assertTrue(terminal(player) > 0, "il reprend sans signal"))
                .thenSucceed();
    }

    /** L'etat dit le debit avec ses milliers groupes (« 10 000 FE/t »), comme les autres messages du serveur. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void statusGroupsTheRate(GameTestHelper helper) {
        network(helper, energyDisk(helper, 1_000_000));
        ServerPlayer player = player(helper, "piko_chargeur_etat");
        WirelessChargerBlockEntity charger = charger(helper, player);
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    List<Component> lines = WirelessChargerBlock.status(charger, helper.getLevel(), helper.absolutePos(CHARGER));
                    helper.assertTrue(lines.size() == 4, "proprietaire, joueurs, reseau, dernier passage : " + lines);
                    Object rate = ((TranslatableContents) lines.get(2).getContents()).getArgs()[1];
                    helper.assertTrue(Grouping.grouped(WirelessChargerBlockEntity.DEFAULT_FE_PER_TICK).equals(rate), "debit groupe : " + rate);
                })
                .thenSucceed();
    }

    /**
     * Recharger un objet tenu ne change que son energie : ni l'animation de la main ni le minage en cours ne repartent (le jeu compare sinon
     * tous les composants, a chaque passage du chargeur). Un autre objet, lui, relance l'animation.
     */
    @GameTest(template = "empty5")
    public static void chargingAHeldItemKeepsMiningAndHand(GameTestHelper helper) {
        for (Item item : List.of(PikoItems.PICKAXE.get(), PikoItems.WIRELESS_TERMINAL.get(), PikoItems.WIRELESS_CRAFTING_TERMINAL.get(),
                PikoItems.STELLAR_SCEPTER.get(), PikoItems.BASIC_PORTABLE_BATTERY.get(), PikoItems.NOVA_CHESTPLATE.get())) {
            ItemStack before = new ItemStack(item);
            before.set(PikoDataComponents.ENERGY.get(), 1_000);
            ItemStack after = before.copy();
            after.set(PikoDataComponents.ENERGY.get(), 3_000);
            helper.assertTrue(!item.shouldCauseReequipAnimation(before, after, false), "la main ne sursaute pas : " + item);
            helper.assertTrue(!item.shouldCauseBlockBreakReset(before, after), "le minage continue : " + item);
            helper.assertTrue(item.shouldCauseReequipAnimation(before, new ItemStack(Items.STICK), false), "un autre objet la relance : " + item);
        }
        helper.succeed();
    }

    /** Accroupi, main vide, une torche dans la seconde main : le geste lie quand meme le joueur, et la torche reste en main. */
    @GameTest(template = "empty5")
    public static void offhandItemDoesNotBlockTheLink(GameTestHelper helper) {
        network(helper, energyDisk(helper, 4_000_000));
        WirelessChargerBlockEntity charger = charger(helper, player(helper, "piko_chargeur_proprio"));
        ServerPlayer friend = player(helper, "piko_chargeur_torche");
        friend.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        friend.setShiftKeyDown(true);
        BlockPos pos = helper.absolutePos(CHARGER);
        friend.gameMode.useItemOn(friend, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        helper.assertTrue(charger.linked().contains(friend.getUUID()), "le joueur est lie");
        helper.assertTrue(friend.getOffhandItem().is(Items.TORCH), "la torche reste en main");
        helper.succeed();
    }

    /** Une pile de plusieurs objets a energie ne se charge pas : la partager doublerait l'energie (des objets d'autres mods s'empilent). */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void stackedItemsAreNotCharged(GameTestHelper helper) {
        network(helper, energyDisk(helper, 4_000_000));
        ServerPlayer player = player(helper, "piko_chargeur_pile");
        ItemStack pile = new ItemStack(PikoItems.WIRELESS_TERMINAL.get());
        pile.setCount(2);
        player.getInventory().setItem(9, pile);
        WirelessChargerBlockEntity charger = charger(helper, player);
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(WirelessTerminalItem.energy(player.getInventory().getItem(9)) == 0, "la pile reste vide");
                    helper.assertTrue(charger.lastGiven() == 0, "rien n'est donne : " + charger.lastGiven());
                })
                .thenSucceed();
    }

    /** Un objet presque plein ne prend que sa place dans le partage : le reste du passage va a l'autre joueur. */
    @GameTest(template = "empty5", timeoutTicks = 200)
    public static void nearlyFullItemLeavesTheRestToOthers(GameTestHelper helper) {
        network(helper, energyDisk(helper, 4_000_000));
        ServerPlayer full = withTerminal(player(helper, "piko_chargeur_presque_plein"));
        full.getMainHandItem().set(PikoDataComponents.ENERGY.get(), WirelessTerminalItem.CAPACITY - 1_000);
        ServerPlayer empty = player(helper, "piko_chargeur_plastron_vide");
        empty.setItemSlot(EquipmentSlot.CHEST, new ItemStack(PikoItems.NOVA_CHESTPLATE.get()));
        WirelessChargerBlockEntity charger = charger(helper, full);
        helper.assertTrue(charger.toggleLink(empty), "le second joueur se lie");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(NovaEnergy.get(empty.getItemBySlot(EquipmentSlot.CHEST)) > 0, "le plastron se charge"))
                .thenExecute(() -> {
                    helper.assertTrue(terminal(full) == WirelessTerminalItem.CAPACITY, "le terminal est plein : " + terminal(full));
                    helper.assertTrue(NovaEnergy.get(empty.getItemBySlot(EquipmentSlot.CHEST)) == 99_000,
                            "le plastron a le reste du passage : " + NovaEnergy.get(empty.getItemBySlot(EquipmentSlot.CHEST)));
                })
                .thenSucceed();
    }

    /** L'objet tenu est aussi dans la barre d'action : il n'est compte qu'une fois, dix appels par passage au plus. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void heldItemIsChargedOnce(GameTestHelper helper) {
        network(helper, energyDisk(helper, 4_000_000));
        ServerPlayer player = withTerminal(player(helper, "piko_chargeur_une_fois"));
        charger(helper, player);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(terminal(player) > 0, "le terminal se charge"))
                .thenExecute(() -> helper.assertTrue(terminal(player) == WirelessTerminalItem.RATE * WirelessChargerBlockEntity.PERIOD,
                        "un passage, dix appels : " + terminal(player)))
                .thenSucceed();
    }
}

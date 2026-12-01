package fr.piko.storage;

import com.mojang.authlib.GameProfile;
import fr.piko.Piko;
import fr.piko.network.PatternAccessHoldersPayload;
import fr.piko.network.PatternAccessSlotsPayload;
import fr.piko.network.PatternAccessSlotsPayload.SlotUpdate;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingMemory;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Ce que le menu du terminal d'acces envoie au client : l'ordre et le compte des paquets de {@code broadcastChanges}, et les bornes d'octets.
 * Cette classe est dans le paquet de {@link PatternAccessMenu}, dont l'envoi ({@code send}) et la borne ({@code limitSendBytes}) ne sont pas
 * publics : c'est la seule facon de les atteindre sans passer par un paquet reel, qu'un joueur factice ne recoit pas. Le reseau est minimal :
 * le terminal en (0,1,1), puis trois fournisseurs de suite, chacun avec un motif de traitement a lui en case 0.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class PatternAccessMenuGameTests {
    private static final BlockPos ACCESS = new BlockPos(0, 1, 1);

    /** Un menu qui note ce qu'il enverrait au lieu de l'envoyer. */
    private static class RecordingMenu extends PatternAccessMenu {
        final List<CustomPacketPayload> sent = new ArrayList<>();

        RecordingMenu(int containerId, Inventory inventory, BlockPos pos) {
            super(containerId, inventory, pos);
        }

        @Override
        void send(ServerPlayer player, CustomPacketPayload payload) {
            sent.add(payload);
        }
    }

    private static ItemStack pattern(Item input, Item output) {
        ItemStack stack = new ItemStack(PikoItems.PROCESSING_PATTERN.get());
        stack.set(PikoDataComponents.PROCESSING_PATTERN.get(), new ProcessingPattern(
                List.of(new CraftingMemory.Contents.Entry(CraftKey.of(new ItemStack(input)), 1)),
                List.of(new CraftingMemory.Contents.Entry(CraftKey.of(new ItemStack(output)), 1))));
        return stack;
    }

    /** Le terminal et trois fournisseurs de suite (devant rien : chacun est son propre groupe), le premier a l'est du terminal. */
    private static List<PatternProviderBlockEntity> network(GameTestHelper helper) {
        helper.setBlock(ACCESS, PikoBlocks.PATTERN_ACCESS_TERMINAL.get());
        Item[][] markers = {{Items.IRON_ORE, Items.RAW_IRON}, {Items.COPPER_ORE, Items.RAW_COPPER}, {Items.GOLD_ORE, Items.RAW_GOLD}};
        List<PatternProviderBlockEntity> providers = new ArrayList<>();
        for (int i = 0; i < markers.length; i++) {
            BlockPos at = ACCESS.east(i + 1);
            helper.setBlock(at, PikoBlocks.PATTERN_PROVIDER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.UP));
            PatternProviderBlockEntity provider = helper.getBlockEntity(at);
            provider.guiItems().setStackInSlot(0, pattern(markers[i][0], markers[i][1]));
            providers.add(provider);
        }
        return providers;
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
    }

    private static int encodedSize(GameTestHelper helper, PatternAccessHoldersPayload.Holder holder) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        PatternAccessHoldersPayload.Holder.STREAM_CODEC.encode(buf, holder);
        return buf.readableBytes();
    }

    /**
     * {@code broadcastChanges} envoie la liste complete la premiere fois (qui porte deja les cases du moment : pas de mise a jour de case
     * derriere), puis rien tant que rien ne change, puis une mise a jour de case quand une case change, une seule fois. Quand la liste et des
     * cases partent ensemble, la liste passe en premier : un menu dont les deux reponses sont forcees les envoie dans cet ordre.
     */
    @GameTest(template = "empty5")
    public static void broadcastChangesSendsTheListThenTheSlots(GameTestHelper helper) {
        List<PatternProviderBlockEntity> providers = network(helper);
        ServerPlayer player = player(helper, "piko_acces_envoi");
        RecordingMenu menu = new RecordingMenu(7, player.getInventory(), helper.absolutePos(ACCESS));

        menu.broadcastChanges();
        helper.assertTrue(menu.sent.size() == 1 && menu.sent.getFirst() instanceof PatternAccessHoldersPayload full && full.holders().size() == 3
                && !full.truncated(), "la premiere fois, la liste des trois fournisseurs seule : " + menu.sent);
        menu.broadcastChanges();
        helper.assertTrue(menu.sent.size() == 1, "rien n'a change : rien ne part : " + menu.sent.size() + " paquets");

        ItemStack added = pattern(Items.COAL, Items.CHARCOAL);
        providers.get(1).accessSlots().insertItem(3, added.copy(), false);
        menu.broadcastChanges();
        helper.assertTrue(menu.sent.size() == 2 && menu.sent.get(1) instanceof PatternAccessSlotsPayload slots && slots.containerId() == 7
                && slots.updates().size() == 1 && slots.updates().getFirst().slot() == 3 && ItemStack.matches(slots.updates().getFirst().stack(), added),
                "une case change : une seule mise a jour : " + menu.sent);
        menu.broadcastChanges();
        helper.assertTrue(menu.sent.size() == 2, "puis plus rien : " + menu.sent.size() + " paquets");

        RecordingMenu forced = new RecordingMenu(8, player.getInventory(), helper.absolutePos(ACCESS)) {
            @Override
            public PatternAccessHoldersPayload fullUpdate() {
                return new PatternAccessHoldersPayload(8, List.of(), false);
            }

            @Override
            public List<SlotUpdate> slotUpdates() {
                return List.of(new SlotUpdate(0, 0, ItemStack.EMPTY));
            }
        };
        forced.broadcastChanges();
        helper.assertTrue(forced.sent.size() == 2 && forced.sent.get(0) instanceof PatternAccessHoldersPayload && forced.sent.get(1) instanceof PatternAccessSlotsPayload,
                "la liste d'abord, les cases ensuite : " + forced.sent);
        helper.succeed();
    }

    /**
     * La borne d'octets : avec une borne qui laisse passer deux fournisseurs sur trois, la liste n'en porte que deux et le dit
     * ({@code truncated}), alors qu'une liste entiere ne le dit pas ; la liste coupee ne repart pas a chaque lecture. Les mises a jour de cases
     * sont reportees au tick suivant quand elles ne tiennent pas ensemble (une seule passe toujours, pour que ca avance), et un porteur que
     * la liste n'a pas ne donne aucune mise a jour.
     */
    @GameTest(template = "empty5", timeoutTicks = 80)
    public static void sendBoundCutsTheListAndPostponesSlotUpdates(GameTestHelper helper) {
        List<PatternProviderBlockEntity> providers = network(helper);
        ServerPlayer player = player(helper, "piko_acces_borne");
        BlockPos access = helper.absolutePos(ACCESS);

        PatternAccessHoldersPayload whole = new PatternAccessMenu(7, player.getInventory(), access).fullUpdate();
        helper.assertTrue(whole != null && whole.holders().size() == 3 && !whole.truncated(), "sans borne : trois fournisseurs, liste entiere");
        int twoHolders = encodedSize(helper, whole.holders().get(0)) + encodedSize(helper, whole.holders().get(1));

        PatternAccessMenu menu = new PatternAccessMenu(7, player.getInventory(), access);
        menu.limitSendBytes(twoHolders);
        PatternAccessHoldersPayload cut = menu.fullUpdate();
        helper.assertTrue(cut != null && cut.truncated() && cut.holders().size() == 2
                && cut.holders().get(0).id() == whole.holders().get(0).id() && cut.holders().get(1).id() == whole.holders().get(1).id(),
                "la liste coupee porte les deux premiers et le dit : " + cut);

        // les mises a jour : chaque porteur envoye change sa case 1, et le troisieme, absent de la liste, aussi
        for (PatternProviderBlockEntity provider : providers) {
            provider.accessSlots().insertItem(1, pattern(Items.COAL, Items.CHARCOAL), false);
        }
        menu.limitSendBytes(1);
        List<SlotUpdate> first = menu.slotUpdates();
        List<SlotUpdate> second = menu.slotUpdates();
        helper.assertTrue(first.size() == 1 && second.size() == 1, "une mise a jour par tick quand elles ne tiennent pas ensemble : " + first.size() + " puis " + second.size());
        Set<Integer> ids = new HashSet<>(List.of(first.getFirst().holderId(), second.getFirst().holderId()));
        helper.assertTrue(ids.equals(new HashSet<>(List.of(cut.holders().get(0).id(), cut.holders().get(1).id()))) && first.getFirst().slot() == 1
                && second.getFirst().slot() == 1, "les deux porteurs de la liste, chacun leur case 1 : " + first + " " + second);
        helper.assertTrue(menu.slotUpdates().isEmpty(), "le porteur que la liste n'a pas ne donne rien, et rien ne reste a envoyer");

        // la liste coupee, relue sans que rien change, ne repart pas
        helper.runAfterDelay(PatternAccessMenu.REFRESH_TICKS + 1, () -> {
            helper.assertTrue(menu.fullUpdate() == null, "la meme liste coupee ne repart pas a chaque lecture");
            helper.succeed();
        });
    }
}

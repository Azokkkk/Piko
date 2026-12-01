package fr.piko.storage;

import fr.piko.api.storage.StoredItem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.network.TerminalContentsPayload;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/** Ce que le client d'un terminal retient du reseau : le paquet de contenu, puis les differences d'objets. */
class TerminalViewTest {
    private static TerminalContentsPayload contents(boolean online, List<ItemStack> craftables, int activeJobs) {
        return new TerminalContentsPayload(1, online, 10, 100, craftables, List.of(), 0, 0, activeJobs, List.of());
    }

    private static TerminalContentsPayload fluids(List<FluidStack> fluids, List<FluidStack> craftableFluids) {
        return new TerminalContentsPayload(1, true, 0, 0, List.of(), fluids, 3_000, 64_000, 0, craftableFluids);
    }

    @Test
    void appliesContentsThenItemDiffs() {
        TerminalView view = new TerminalView();
        view.update(contents(true, List.of(new ItemStack(Items.STICK)), 2));
        view.updateItems(List.of(new StoredItem(new ItemStack(Items.OAK_PLANKS), 12)));
        assertEquals(12, view.count(new ItemStack(Items.OAK_PLANKS)));
        assertTrue(view.craftable(new ItemStack(Items.STICK)));
        assertFalse(view.craftable(new ItemStack(Items.OAK_PLANKS)));
        assertEquals(2, view.activeJobs());
        assertTrue(view.online());
        assertEquals(10, view.used());
        assertEquals(100, view.capacity());
        view.updateItems(List.of(new StoredItem(new ItemStack(Items.OAK_PLANKS), 0))); // 0 = retire
        assertEquals(0, view.count(new ItemStack(Items.OAK_PLANKS)));
        assertTrue(view.stock().isEmpty());
    }

    @Test
    void stockIsReadOnlyAndKeepsArrivalOrder() {
        TerminalView view = new TerminalView();
        view.updateItems(List.of(new StoredItem(new ItemStack(Items.COAL), 5), new StoredItem(new ItemStack(Items.STICK), 5)));
        view.updateItems(List.of(new StoredItem(new ItemStack(Items.COAL), 9)));
        assertEquals(List.of(Items.COAL, Items.STICK), view.stock().keySet().stream().map(key -> key.stack().getItem()).toList());
        assertThrows(UnsupportedOperationException.class, () -> view.stock().clear());
    }

    @Test
    void craftableFluidsAppearAtZero() {
        TerminalView view = new TerminalView();
        view.update(fluids(List.of(new FluidStack(Fluids.WATER, 3_000)),
                List.of(new FluidStack(Fluids.WATER, 1_000), new FluidStack(Fluids.LAVA, 1_000))));
        List<TerminalView.FluidEntry> entries = view.fluidEntries();
        assertEquals(2, entries.size());
        assertTrue(FluidStack.isSameFluidSameComponents(entries.get(0).fluid(), new FluidStack(Fluids.WATER, 1)));
        assertEquals(3_000, entries.get(0).amount());
        assertTrue(FluidStack.isSameFluidSameComponents(entries.get(1).fluid(), new FluidStack(Fluids.LAVA, 1)),
                "l'entree du liquide fabricable dit encore quel liquide c'est : une pile a 0 mB serait vide");
        assertFalse(entries.get(1).fluid().isEmpty());
        assertEquals(0, entries.get(1).amount(), "le liquide fabricable absent du stock est a 0");
        assertTrue(view.craftable(entries.get(1).fluid()));
        assertTrue(view.craftable(new FluidStack(Fluids.LAVA, 500)));
        assertTrue(view.craftable(new FluidStack(Fluids.WATER, 1)));
        assertFalse(view.craftable(new FluidStack(Fluids.EMPTY, 1)));
        assertEquals(1, view.fluids().size(), "les liquides en stock restent seuls dans fluids()");
        assertEquals(3_000, view.fluidUsed());
        assertEquals(64_000, view.fluidCapacity());
    }

    @Test
    void fluidAbsentFromBothListsIsNotCraftable() {
        TerminalView view = new TerminalView();
        view.update(fluids(List.of(new FluidStack(Fluids.WATER, 3_000)), List.of()));
        assertFalse(view.craftable(new FluidStack(Fluids.WATER, 1)));
        assertEquals(1, view.fluidEntries().size());
        assertEquals(3_000, view.fluidEntries().getFirst().amount());
    }

    @Test
    void revisionMovesOnEveryUpdate() {
        TerminalView view = new TerminalView();
        int start = view.revision();
        view.update(contents(true, List.of(), 0));
        int afterUpdate = view.revision();
        assertTrue(afterUpdate > start);
        view.updateItems(List.of(new StoredItem(new ItemStack(Items.STICK), 1)));
        assertTrue(view.revision() > afterUpdate);
    }

    @Test
    void craftableFluidsAreCutAtTheWireBound() {
        List<FluidStack> many = new java.util.ArrayList<>();
        for (int i = 0; i < TerminalContentsPayload.MAX_CRAFTABLE_FLUIDS + 40; i++) {
            many.add(new FluidStack(Fluids.WATER, 1_000));
        }
        TerminalContentsPayload payload = fluids(List.of(), many);
        assertEquals(TerminalContentsPayload.MAX_CRAFTABLE_FLUIDS, payload.craftableFluids().size(),
                "un paquet plus long ne se decode pas : le client serait deconnecte");
    }

    /** Un acces aux registres du jeu pour lire et ecrire des piles de liquides, comme le fait un vrai paquet. */
    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
    }

    /** Le debut d'un paquet de contenu (sans objet ni liquide en stock) jusqu'a la liste des liquides fabricables, dont on donne la taille. */
    private static RegistryFriendlyByteBuf bufferWithCraftableFluidCount(int count) {
        RegistryFriendlyByteBuf buf = buffer();
        buf.writeVarInt(1); // containerId
        buf.writeBoolean(true);
        buf.writeVarLong(0);
        buf.writeVarLong(0);
        buf.writeVarInt(0); // fabricables : aucun objet
        buf.writeVarInt(0); // liquides en stock : aucun
        buf.writeVarLong(0);
        buf.writeVarLong(0);
        buf.writeVarInt(0); // taches actives
        buf.writeVarInt(count);
        return buf;
    }

    @Test
    void aBufferForgedWithTooManyCraftableFluidsFailsToDecode() {
        RegistryFriendlyByteBuf forged = bufferWithCraftableFluidCount(TerminalContentsPayload.MAX_CRAFTABLE_FLUIDS + 1);
        assertThrows(DecoderException.class, () -> TerminalContentsPayload.STREAM_CODEC.decode(forged),
                "la borne de 256 tient au decodage : un client qui recevrait plus serait deconnecte, un serveur forge ne le fait pas allouer");
        forged.release();
    }

    @Test
    void theWireBoundItselfRoundTrips() {
        List<FluidStack> bound = new java.util.ArrayList<>();
        for (int i = 0; i < TerminalContentsPayload.MAX_CRAFTABLE_FLUIDS; i++) {
            bound.add(new FluidStack(i % 2 == 0 ? Fluids.WATER : Fluids.LAVA, 1_000));
        }
        TerminalContentsPayload sent = new TerminalContentsPayload(7, true, 1, 2, List.of(), List.of(), 3, 4, 5, bound);
        RegistryFriendlyByteBuf buf = buffer();
        TerminalContentsPayload.STREAM_CODEC.encode(buf, sent);
        TerminalContentsPayload received = TerminalContentsPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "le paquet est relu en entier");
        buf.release();
        assertEquals(TerminalContentsPayload.MAX_CRAFTABLE_FLUIDS, received.craftableFluids().size());
        assertEquals(5, received.activeJobs());
        assertTrue(received.sameAs(sent));
        // la liste coupee par le constructeur s'encode et se relit aussi : l'envoi ne leve jamais d'erreur
        TerminalContentsPayload cut = new TerminalContentsPayload(7, true, 1, 2, List.of(), List.of(), 3, 4, 5,
                java.util.Collections.nCopies(TerminalContentsPayload.MAX_CRAFTABLE_FLUIDS + 40, new FluidStack(Fluids.WATER, 1_000)));
        RegistryFriendlyByteBuf cutBuf = buffer();
        TerminalContentsPayload.STREAM_CODEC.encode(cutBuf, cut);
        assertEquals(TerminalContentsPayload.MAX_CRAFTABLE_FLUIDS, TerminalContentsPayload.STREAM_CODEC.decode(cutBuf).craftableFluids().size());
        cutBuf.release();
    }

    @Test
    void anOfflineNetworkClearsWhatTheOnlineOneListed() {
        TerminalView view = new TerminalView();
        view.update(contents(true, List.of(new ItemStack(Items.STICK)), 1));
        view.update(new TerminalContentsPayload(1, false, 0, 0, List.of(), List.of(), 0, 0, 0, List.of()));
        assertFalse(view.online());
        assertFalse(view.craftable(new ItemStack(Items.STICK)));
        assertEquals(0, view.activeJobs());
        assertTrue(view.craftables().isEmpty());
    }

    @Test
    void addonResourcesUpdateTheView() {
        TerminalView view = new TerminalView();
        fr.piko.test.SampleResources.SampleKind kind = new fr.piko.test.SampleResources.SampleKind();
        fr.piko.test.SampleResources.SampleKind absent = new fr.piko.test.SampleResources.SampleKind();
        int before = view.revision();
        view.updateAddonResources(new fr.piko.network.TerminalAddonResourcesPayload(1, List.of(new fr.piko.network.TerminalAddonResourcesPayload.KindContents(
                kind, 30, 100, List.of(new fr.piko.network.TerminalAddonResourcesPayload.Entry(new fr.piko.test.SampleResources.Sample("a"), 30))))));
        assertTrue(view.revision() != before, "la grille se recalcule");
        assertEquals(1, view.addonResources().size());
        assertEquals(30, view.resourceUsed(kind));
        assertEquals(100, view.resourceCapacity(kind));
        assertEquals(0, view.resourceCapacity(absent));
    }
}

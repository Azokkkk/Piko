package fr.piko.storage.craft;

import fr.piko.api.autocraft.ChemicalPort;
import static fr.piko.storage.craft.CraftFixtures.key;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.junit.jupiter.api.Test;

/** Le transfert vers une machine sur de vraies poignees NeoForge (aucun monde) : simulation ensemble, envoi tout ou rien, tirage. */
class MachineTransferTest {
    private static final CraftKey WATER = CraftKey.of(new FluidStack(Fluids.WATER, 1));

    @Test
    void allFitsTogether() {
        ItemStackHandler h = new ItemStackHandler(2);
        assertTrue(MachineTransfer.fits(h, null, Map.of(key(Items.IRON_ORE), 1L, key(Items.COAL), 1L)));
        assertTrue(MachineTransfer.insert(h, null, Map.of(key(Items.IRON_ORE), 1L, key(Items.COAL), 1L)).isEmpty());
    }

    @Test
    void twoKeysCompetingForOneSlotAreRefused() {
        assertFalse(MachineTransfer.fits(new ItemStackHandler(1), null, Map.of(key(Items.IRON_ORE), 1L, key(Items.COAL), 1L)));
    }

    @Test
    void tooManyForTheSlotIsRefused() {
        ItemStackHandler h = new ItemStackHandler(1);
        h.setStackInSlot(0, new ItemStack(Items.IRON_ORE, 60));
        assertFalse(MachineTransfer.fits(h, null, Map.of(key(Items.IRON_ORE), 5L)));
    }

    @Test
    void fluidAndItemTogether() {
        FluidTank tank = new FluidTank(1_000);
        Map<CraftKey, Long> in = Map.of(key(Items.IRON_ORE), 1L, CraftKey.of(new FluidStack(Fluids.WATER, 1)), 100L);
        assertTrue(MachineTransfer.fits(new ItemStackHandler(1), tank, in));
        assertFalse(MachineTransfer.fits(new ItemStackHandler(1), null, in));
        tank.fill(new FluidStack(Fluids.LAVA, 900), IFluidHandler.FluidAction.EXECUTE);
        assertFalse(MachineTransfer.fits(new ItemStackHandler(1), tank, in));
    }

    @Test
    void lyingHandlerRemainderIsReturned() {
        ItemStackHandler liar = new ItemStackHandler(1) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return simulate ? ItemStack.EMPTY : stack;
            }
        };
        assertEquals(Map.of(key(Items.IRON_ORE), 1L), MachineTransfer.insert(liar, null, Map.of(key(Items.IRON_ORE), 1L)));
    }

    @Test
    void holdsAnyIgnoresComponents() {
        ItemStackHandler h = new ItemStackHandler(1);
        ItemStack named = new ItemStack(Items.IRON_ORE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("x"));
        h.setStackInSlot(0, named);
        assertTrue(MachineTransfer.holdsAny(h, null, List.of(key(Items.IRON_ORE))));
        assertFalse(MachineTransfer.holdsAny(h, null, List.of(key(Items.COAL))));
    }

    @Test
    void pullTakesOnlyWhatTheRouterAccepts() {
        ItemStackHandler h = new ItemStackHandler(1);
        h.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 10));
        assertEquals(3, MachineTransfer.pull(h, null, key(Items.RAW_IRON), 16, (k, n, sim) -> Math.min(n, 3), s -> fail()));
        assertEquals(7, h.getStackInSlot(0).getCount());
    }

    @Test
    void pullPutsBackWhatTheRouterRefusesOnExecute() {
        ItemStackHandler h = new ItemStackHandler(1);
        h.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 10));
        assertEquals(2, MachineTransfer.pull(h, null, key(Items.RAW_IRON), 16, (k, n, sim) -> sim ? Math.min(n, 5) : Math.min(n, 2), s -> fail()));
        assertEquals(8, h.getStackInSlot(0).getCount());
    }

    @Test
    void pullNeverPutsBackIntoAnotherSlot() {
        // la case 0 (une sortie, comme celle d'un four) refuse toute insertion ; la case 1 est une entree qui accepte tout : l'objet qu'on
        // y remettrait serait retraite par la machine
        ItemStackHandler h = new ItemStackHandler(2) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return slot == 0 ? stack : super.insertItem(slot, stack, simulate);
            }
        };
        h.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 10));
        List<ItemStack> spilled = new ArrayList<>();
        // le routeur promet 5 en simulation et n'en prend que 2 en vrai : 3 sortis de la case 0 ne peuvent pas y retourner
        assertEquals(2, MachineTransfer.pull(h, null, key(Items.RAW_IRON), 16, (k, n, sim) -> sim ? Math.min(n, 5) : Math.min(n, 2), spilled::add));
        assertTrue(h.getStackInSlot(1).isEmpty(), "jamais dans une autre case d'entree");
        assertEquals(3, spilled.stream().mapToInt(ItemStack::getCount).sum(), "ils sont deverses, rien ne se perd");
        assertEquals(5, h.getStackInSlot(0).getCount());
    }

    @Test
    void pullPutsBackIntoTheOriginSlotWhenItAccepts() {
        // deux cases qui acceptent tout : ce que le routeur refuse retourne dans la case d'ou on l'a pris, pas dans la voisine
        ItemStackHandler h = new ItemStackHandler(2);
        h.setStackInSlot(1, new ItemStack(Items.RAW_IRON, 10));
        List<ItemStack> spilled = new ArrayList<>();
        assertEquals(2, MachineTransfer.pull(h, null, key(Items.RAW_IRON), 16, (k, n, sim) -> sim ? Math.min(n, 5) : Math.min(n, 2), spilled::add));
        assertTrue(h.getStackInSlot(0).isEmpty());
        assertEquals(8, h.getStackInSlot(1).getCount());
        assertTrue(spilled.isEmpty());
    }

    @Test
    void heldKeysAreOnlyWhatTheMachineExactlyHolds() {
        ItemStackHandler h = new ItemStackHandler(3);
        h.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 2));
        ItemStack named = new ItemStack(Items.RAW_GOLD);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("x"));
        h.setStackInSlot(2, named);
        List<CraftKey> candidates = List.of(key(Items.RAW_COPPER), key(Items.RAW_GOLD), key(Items.RAW_IRON), key(Items.DIAMOND));
        // l'or nomme n'est pas la cle « or » : une cle qu'on ne peut pas tirer ne compte pas comme tenue
        assertEquals(java.util.Set.of(key(Items.RAW_IRON)), MachineTransfer.heldKeys(h, null, candidates));
        assertTrue(MachineTransfer.heldKeys(new ItemStackHandler(2), null, candidates).isEmpty());
        assertTrue(MachineTransfer.heldKeys(null, null, candidates).isEmpty());
    }

    @Test
    void heldKeysSeeFluidsToo() {
        FluidTank t = new FluidTank(4_000);
        t.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE);
        CraftKey lava = CraftKey.of(new FluidStack(Fluids.LAVA, 1));
        assertEquals(java.util.Set.of(WATER), MachineTransfer.heldKeys(null, t, List.of(lava, WATER, key(Items.RAW_IRON))));
    }

    @Test
    void heldKeysCountOnlyWhatTheMachineLetsOut() {
        // une machine dont les trois premieres cases sont des entrees : on les voit, on n'en retire rien (comme un four vu de cote)
        ItemStackHandler h = new ItemStackHandler(4) {
            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return slot < 3 ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
            }
        };
        h.setStackInSlot(0, new ItemStack(Items.RAW_IRON));
        h.setStackInSlot(1, new ItemStack(Items.RAW_GOLD));
        h.setStackInSlot(2, new ItemStack(Items.RAW_COPPER));
        h.setStackInSlot(3, new ItemStack(Items.DIAMOND));
        List<CraftKey> candidates = List.of(key(Items.RAW_IRON), key(Items.RAW_GOLD), key(Items.RAW_COPPER), key(Items.DIAMOND));
        assertEquals(java.util.Set.of(key(Items.DIAMOND)), MachineTransfer.heldKeys(h, null, candidates));
        // une autre case du meme objet, elle extractible : la cle compte
        h.setStackInSlot(0, new ItemStack(Items.DIAMOND));
        assertEquals(java.util.Set.of(key(Items.DIAMOND)), MachineTransfer.heldKeys(h, null, candidates));
        // la simulation ne retire rien
        assertEquals(1, h.getStackInSlot(3).getCount());
    }

    @Test
    void heldKeysCountOnlyALiquidTheTankLetsOut() {
        FluidTank sealed = new FluidTank(4_000) {
            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                return FluidStack.EMPTY;
            }
        };
        sealed.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE);
        assertTrue(MachineTransfer.heldKeys(null, sealed, List.of(WATER)).isEmpty());
        FluidTank open = new FluidTank(4_000);
        open.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(java.util.Set.of(WATER), MachineTransfer.heldKeys(null, open, List.of(WATER)));
        assertEquals(100, open.getFluidAmount());
    }

    @Test
    void pullFluid() {
        FluidTank t = new FluidTank(4_000);
        t.fill(new FluidStack(Fluids.WATER, 2_000), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(1_000, MachineTransfer.pull(null, t, CraftKey.of(new FluidStack(Fluids.WATER, 1)), 1_000, (k, n, sim) -> n, s -> fail()));
        assertEquals(1_000, t.getFluidAmount());
    }

    /** Une poignee qui note chaque insertion : case, quantite et simulation. */
    private static final class RecordingHandler extends ItemStackHandler {
        final List<String> calls = new ArrayList<>();

        RecordingHandler(int slots) {
            super(slots);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            calls.add((simulate ? "sim " : "run ") + slot + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + " x" + stack.getCount());
            return super.insertItem(slot, stack, simulate);
        }
    }

    @Test
    void insertReplaysExactlyTheSimulatedSlots() {
        // la case 0 (deja du fer) prend 4 sur les 10 fer, la case 1 (vide) le reste, le charbon va en case 2
        RecordingHandler h = new RecordingHandler(3);
        h.setStackInSlot(0, new ItemStack(Items.IRON_ORE, 60));
        Map<CraftKey, Long> in = new LinkedHashMap<>();
        in.put(key(Items.IRON_ORE), 10L);
        in.put(key(Items.COAL), 1L);
        assertTrue(MachineTransfer.insert(h, null, in).isEmpty());
        List<String> sim = h.calls.stream().filter(c -> c.startsWith("sim")).toList();
        List<String> run = h.calls.stream().filter(c -> c.startsWith("run")).toList();
        // une seule simulation par case et par cle ; la case 0 (du fer) n'est pas proposee au charbon, la case 1 est deja reservee
        assertEquals(List.of("sim 0 iron_ore x10", "sim 1 iron_ore x6", "sim 2 coal x1"), sim);
        // l'envoi reel rejoue les memes cases dans le meme ordre, avec ce que chaque case a accepte
        assertEquals(List.of("run 0 iron_ore x4", "run 1 iron_ore x6", "run 2 coal x1"), run);
        assertEquals(64, h.getStackInSlot(0).getCount());
        assertEquals(6, h.getStackInSlot(1).getCount());
        assertEquals(Items.COAL, h.getStackInSlot(2).getItem());
    }

    @Test
    void insertTopsUpExistingStacksBeforeEmptySlots() {
        // comme ItemHandlerHelper.insertItemStacked : la pile deja la (case 1) est completee avant la case vide (case 0)
        ItemStackHandler h = new ItemStackHandler(2);
        h.setStackInSlot(1, new ItemStack(Items.IRON_ORE, 10));
        assertTrue(MachineTransfer.insert(h, null, Map.of(key(Items.IRON_ORE), 5L)).isEmpty());
        assertTrue(h.getStackInSlot(0).isEmpty());
        assertEquals(15, h.getStackInSlot(1).getCount());
    }

    @Test
    void leftoverStackAndEmptySlotServeTwoInputs() {
        // machine a deux cases dont l'une garde un reste de fer : le fer complete sa pile, le charbon prend la case vide, dans les deux ordres
        for (boolean ironFirst : new boolean[] {true, false}) {
            ItemStackHandler h = new ItemStackHandler(2);
            h.setStackInSlot(1, new ItemStack(Items.IRON_ORE, 10));
            Map<CraftKey, Long> in = new LinkedHashMap<>();
            if (ironFirst) {
                in.put(key(Items.IRON_ORE), 5L);
            }
            in.put(key(Items.COAL), 1L);
            if (!ironFirst) {
                in.put(key(Items.IRON_ORE), 5L);
            }
            assertTrue(MachineTransfer.fits(h, null, in), "fer d'abord : " + ironFirst);
            assertTrue(MachineTransfer.insert(h, null, in).isEmpty(), "fer d'abord : " + ironFirst);
            assertEquals(Items.COAL, h.getStackInSlot(0).getItem());
            assertEquals(1, h.getStackInSlot(0).getCount());
            assertEquals(15, h.getStackInSlot(1).getCount());
        }
    }

    @Test
    void emptySlotClaimedByOneKeyIsNotOfferedToAnother() {
        // un reste de fer en case 1, mais le charbon et le bois se disputent l'unique case vide : refuse, rien n'est envoye
        ItemStackHandler h = new ItemStackHandler(2);
        h.setStackInSlot(1, new ItemStack(Items.IRON_ORE, 10));
        Map<CraftKey, Long> in = new LinkedHashMap<>();
        in.put(key(Items.COAL), 1L);
        in.put(key(Items.STICK), 1L);
        assertFalse(MachineTransfer.fits(h, null, in));
        assertEquals(in, MachineTransfer.insert(h, null, in));
        assertTrue(h.getStackInSlot(0).isEmpty());
    }

    @Test
    void refusedInsertSendsNothingAndReturnsEverything() {
        ItemStackHandler h = new ItemStackHandler(1);
        Map<CraftKey, Long> in = new LinkedHashMap<>();
        in.put(key(Items.IRON_ORE), 1L);
        in.put(key(Items.COAL), 2L);
        assertEquals(in, MachineTransfer.insert(h, null, in));
        assertTrue(h.getStackInSlot(0).isEmpty());
    }

    @Test
    void lyingFluidHandlerShortfallIsReturned() {
        // la simulation promet tout, l'envoi reel ne prend que la moitie : le manque revient
        FluidTank liar = new FluidTank(1_000) {
            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return action.simulate() ? resource.getAmount() : super.fill(resource.copyWithAmount(resource.getAmount() / 2), action);
            }
        };
        assertEquals(Map.of(WATER, 50L), MachineTransfer.insert(null, liar, Map.of(WATER, 100L)));
        assertEquals(50, liar.getFluidAmount());
    }

    /** Une machine a plusieurs reservoirs (comme un bassin) : un remplissage va dans le premier reservoir qui l'accepte. */
    private static final class MultiTank implements IFluidHandler {
        final List<FluidTank> tanks;

        MultiTank(FluidTank... tanks) {
            this.tanks = List.of(tanks);
        }

        @Override
        public int getTanks() {
            return tanks.size();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tanks.get(tank).getFluid();
        }

        @Override
        public int getTankCapacity(int tank) {
            return tanks.get(tank).getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tanks.get(tank).isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            for (FluidTank tank : tanks) {
                int filled = tank.fill(resource, action);
                if (filled > 0) {
                    return filled;
                }
            }
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            for (FluidTank tank : tanks) {
                FluidStack drained = tank.drain(resource, action);
                if (!drained.isEmpty()) {
                    return drained;
                }
            }
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            for (FluidTank tank : tanks) {
                FluidStack drained = tank.drain(maxDrain, action);
                if (!drained.isEmpty()) {
                    return drained;
                }
            }
            return FluidStack.EMPTY;
        }
    }

    // le liquide le plus proche de l'eau pour NeoForge sans en charger un autre : l'eau courante est un autre liquide
    private static final CraftKey FLOWING = CraftKey.of(new FluidStack(Fluids.FLOWING_WATER, 1));

    @Test
    void twoFluidsIntoASingleTankAreRefused() {
        FluidTank tank = new FluidTank(4_000);
        Map<CraftKey, Long> in = new LinkedHashMap<>();
        in.put(WATER, 100L);
        in.put(CraftKey.of(new FluidStack(Fluids.LAVA, 1)), 100L);
        assertFalse(MachineTransfer.fits(null, tank, in));
        assertEquals(in, MachineTransfer.insert(null, tank, in));
        assertTrue(tank.getFluid().isEmpty());
    }

    @Test
    void twoFluidsAreRefusedWhenOnlyOneTankIsFree() {
        // deux reservoirs, mais l'un contient de la lave : l'eau et l'autre liquide se disputent le seul reservoir vide
        FluidTank lava = new FluidTank(1_000);
        lava.fill(new FluidStack(Fluids.LAVA, 500), IFluidHandler.FluidAction.EXECUTE);
        FluidTank empty = new FluidTank(1_000);
        MultiTank basin = new MultiTank(lava, empty);
        Map<CraftKey, Long> in = new LinkedHashMap<>();
        in.put(WATER, 100L);
        in.put(FLOWING, 100L);
        assertFalse(MachineTransfer.fits(null, basin, in));
        assertEquals(in, MachineTransfer.insert(null, basin, in));
        assertEquals(500, lava.getFluidAmount());
        assertTrue(empty.getFluid().isEmpty());
    }

    @Test
    void twoFluidsGoIntoTwoEmptyTanks() {
        FluidTank first = new FluidTank(1_000);
        FluidTank second = new FluidTank(1_000);
        MultiTank basin = new MultiTank(first, second);
        Map<CraftKey, Long> in = new LinkedHashMap<>();
        in.put(WATER, 100L);
        in.put(CraftKey.of(new FluidStack(Fluids.LAVA, 1)), 200L);
        assertTrue(MachineTransfer.fits(null, basin, in));
        assertTrue(MachineTransfer.insert(null, basin, in).isEmpty());
        assertTrue(first.getFluid().is(Fluids.WATER));
        assertEquals(100, first.getFluidAmount());
        assertTrue(second.getFluid().is(Fluids.LAVA));
        assertEquals(200, second.getFluidAmount());
    }

    @Test
    void aTankHoldingTheFluidWithRoomTakesIt() {
        FluidTank tank = new FluidTank(1_000);
        tank.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE);
        assertTrue(MachineTransfer.fits(null, tank, Map.of(WATER, 400L)));
        assertTrue(MachineTransfer.insert(null, tank, Map.of(WATER, 400L)).isEmpty());
        assertEquals(900, tank.getFluidAmount());
        // plus de place pour 600 de plus : le liquide ne se coupe pas, il est refuse en entier
        assertFalse(MachineTransfer.fits(null, tank, Map.of(WATER, 600L)));
    }

    @Test
    void theTankHoldingAFluidServesItWhileAnotherFluidTakesTheEmptyTank() {
        FluidTank water = new FluidTank(1_000);
        water.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE);
        FluidTank empty = new FluidTank(1_000);
        MultiTank basin = new MultiTank(empty, water); // le reservoir vide vient en premier : le plan ne doit pas lui donner l'eau
        Map<CraftKey, Long> in = new LinkedHashMap<>();
        in.put(WATER, 100L);
        in.put(CraftKey.of(new FluidStack(Fluids.LAVA, 1)), 100L);
        assertTrue(MachineTransfer.fits(null, basin, in));
    }

    @Test
    void theHandlerHasTheLastWordOnAFluid() {
        // le reservoir a la place, mais la poignee ne promet pas tout en simulation : refuse
        FluidTank stingy = new FluidTank(1_000) {
            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return super.fill(resource.copyWithAmount(resource.getAmount() - 1), action);
            }
        };
        assertFalse(MachineTransfer.fits(null, stingy, Map.of(WATER, 100L)));
    }

    @Test
    void pullSpillsWhatCannotGoBackIntoTheMachine() {
        // la machine rend la pile mais n'accepte plus rien : les 3 objets refuses par le routeur partent dans le deversoir
        ItemStackHandler h = new ItemStackHandler(1) {
            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return stack;
            }
        };
        h.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 10));
        List<ItemStack> spilled = new ArrayList<>();
        assertEquals(2, MachineTransfer.pull(h, null, key(Items.RAW_IRON), 16, (k, n, sim) -> sim ? Math.min(n, 5) : Math.min(n, 2), spilled::add));
        assertEquals(5, h.getStackInSlot(0).getCount());
        assertEquals(3, spilled.stream().mapToInt(ItemStack::getCount).sum());
        assertTrue(spilled.stream().allMatch(s -> s.is(Items.RAW_IRON)));
    }

    @Test
    void pullPutsBackFluidTheRouterRefuses() {
        FluidTank t = new FluidTank(4_000);
        t.fill(new FluidStack(Fluids.WATER, 2_000), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(400, MachineTransfer.pull(null, t, WATER, 1_000, (k, n, sim) -> Math.min(n, 400), s -> fail()));
        assertEquals(1_600, t.getFluidAmount());
    }

    @Test
    void pullFluidThatCannotGoBackIsNotSpilledAsAnItem() {
        // un reste de liquide ne peut pas tomber au sol : il est journalise, jamais envoye au deversoir d'objets
        FluidTank t = new FluidTank(4_000) {
            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return 0;
            }
        };
        t.setFluid(new FluidStack(Fluids.WATER, 2_000));
        assertEquals(400, MachineTransfer.pull(null, t, WATER, 1_000, (k, n, sim) -> sim ? n : Math.min(n, 400), s -> fail()));
        assertEquals(1_000, t.getFluidAmount());
    }

    @Test
    void pullTakesNothingWhenTheRouterRefusesInSimulation() {
        ItemStackHandler h = new ItemStackHandler(1);
        h.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 10));
        assertEquals(0, MachineTransfer.pull(h, null, key(Items.RAW_IRON), 16, (k, n, sim) -> {
            assertTrue(sim, "un routeur qui refuse en simulation ne doit pas etre appele pour de vrai");
            return 0;
        }, s -> fail()));
        assertEquals(10, h.getStackInSlot(0).getCount());
    }

    private static final ResourceLocation HYDROGEN = ResourceLocation.fromNamespaceAndPath("mekanism", "hydrogen");
    private static final CraftKey GAS = CraftKey.chemical(HYDROGEN);

    /** Une machine a un seul reservoir chimique, d'une capacite donnee, qui laisse sortir ce qu'elle contient. */
    private static final class Tank implements ChemicalPort {
        final long capacity;
        ResourceLocation id;
        long amount;

        Tank(long capacity) {
            this.capacity = capacity;
        }

        @Override
        public long insert(ResourceLocation chemical, long wanted, boolean simulate) {
            if (id != null && !id.equals(chemical)) {
                return 0;
            }
            long taken = Math.min(wanted, capacity - amount);
            if (!simulate && taken > 0) {
                id = chemical;
                amount += taken;
            }
            return taken;
        }

        @Override
        public long extract(ResourceLocation chemical, long wanted, boolean simulate) {
            if (!chemical.equals(id)) {
                return 0;
            }
            long out = Math.min(wanted, amount);
            if (!simulate) {
                amount -= out;
                if (amount == 0) {
                    id = null;
                }
            }
            return out;
        }

        @Override
        public boolean holds(ResourceLocation chemical) {
            return chemical.equals(id) && amount > 0;
        }
    }

    @Test
    void chemicalGoesInWithTheItems() {
        ItemStackHandler h = new ItemStackHandler(1);
        Tank tank = new Tank(1_000);
        Map<CraftKey, Long> in = new LinkedHashMap<>();
        in.put(key(Items.COPPER_INGOT), 1L);
        in.put(GAS, 10L);
        assertTrue(MachineTransfer.fits(h, null, tank, in));
        assertTrue(MachineTransfer.insert(h, null, tank, in).isEmpty());
        assertEquals(1, h.getStackInSlot(0).getCount());
        assertEquals(10, tank.amount);
    }

    @Test
    void chemicalThatDoesNotFitSendsNothing() {
        ItemStackHandler h = new ItemStackHandler(1);
        Tank tank = new Tank(5);
        Map<CraftKey, Long> in = new LinkedHashMap<>();
        in.put(key(Items.COPPER_INGOT), 1L);
        in.put(GAS, 10L);
        assertFalse(MachineTransfer.fits(h, null, tank, in));
        assertEquals(in, MachineTransfer.insert(h, null, tank, in));
        assertTrue(h.getStackInSlot(0).isEmpty());
        assertEquals(0, tank.amount);
        // sans poignee chimique, la machine ne prend pas de produit chimique
        assertFalse(MachineTransfer.fits(h, null, null, Map.of(GAS, 1L)));
    }

    @Test
    void chemicalIsPulledAsFarAsTheRouterTakes() {
        Tank tank = new Tank(1_000);
        tank.insert(HYDROGEN, 300, false);
        assertEquals(java.util.Set.of(GAS), MachineTransfer.heldKeys(null, null, tank, List.of(GAS, WATER)));
        assertTrue(MachineTransfer.holdsAny(null, null, tank, List.of(GAS)));
        assertEquals(200, MachineTransfer.pull(null, null, tank, GAS, 1_000, (k, n, sim) -> Math.min(n, 200), s -> fail()));
        assertEquals(100, tank.amount);
    }

    @Test
    void chemicalTheRouterDropsAfterwardsGoesBack() {
        Tank tank = new Tank(1_000);
        tank.insert(HYDROGEN, 300, false);
        assertEquals(50, MachineTransfer.pull(null, null, tank, GAS, 1_000, (k, n, sim) -> sim ? n : Math.min(n, 50), s -> fail()));
        assertEquals(250, tank.amount);
    }
}

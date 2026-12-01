package fr.piko.test;

import fr.piko.Piko;
import fr.piko.machine.MachineKind;
import fr.piko.api.machine.MachineTier;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.menu.MachineMenu;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Des paliers pour toutes les machines de traitement. La fonderie et le transmutateur ont des colonnes a deux entrees, l'assembleur
 * de circuits fait des lots. Une machine sauvee au format d'avant (le NBT que le code du 22 novembre 2026 ecrit, des objets dans chaque case)
 * retrouve chaque objet a sa case ; les cases ajoutees ne servent ni aux tuyaux ni aux entonnoirs tant que le palier ne les ouvre pas.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class MachineTierAllGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, name, GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.closeContainer();
        return player;
    }

    private static void useOn(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos absolute = helper.absolutePos(pos);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false));
    }

    private static HolderLookup.Provider registries(GameTestHelper helper) {
        return helper.getLevel().registryAccess();
    }

    private static ProcessingMachineBlockEntity machine(GameTestHelper helper, Block block, MachineTier tier) {
        helper.setBlock(CENTER, block.defaultBlockState().setValue(MachineTier.PROPERTY, tier));
        return helper.getBlockEntity(CENTER);
    }

    private static IItemHandler pipe(GameTestHelper helper) {
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CENTER), Direction.UP);
    }

    // ---- sauvegardes d'avant ----

    /**
     * L'inventaire d'une machine tel que {@code MachineItemHandler.serializeNBT} l'ecrit aujourd'hui ({@code ItemStackHandler} de NeoForge :
     * {@code Items}, une entree par case non vide avec {@code Slot}, {@code id} et {@code count}, puis {@code Size}), ecrit a la main pour ne
     * pas dependre du code d'apres (les composants d'un outil ou d'une batterie viennent de l'objet). On verifie qu'il est bien celui qu'ecrit un
     * {@code ItemStackHandler} de cette taille.
     */
    static CompoundTag todayItems(GameTestHelper helper, int size, Map<Integer, ItemStack> stacks) {
        List<String> entries = new ArrayList<>();
        ItemStackHandler reference = new ItemStackHandler(size);
        for (Map.Entry<Integer, ItemStack> entry : new TreeMap<>(stacks).entrySet()) {
            ItemStack stack = entry.getValue();
            if (stack.getComponentsPatch().isEmpty()) {
                entries.add("{Slot:" + entry.getKey() + ",id:\"" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + "\",count:" + stack.getCount() + "}");
            } else {
                // un outil, une batterie : ses composants, tels que l'objet les ecrit
                CompoundTag slot = new CompoundTag();
                slot.putInt("Slot", entry.getKey());
                entries.add(stack.save(registries(helper), slot).toString());
            }
            reference.setStackInSlot(entry.getKey(), stack.copy());
        }
        CompoundTag tag;
        try {
            tag = TagParser.parseTag("{Items:[" + String.join(",", entries) + "],Size:" + size + "}");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        helper.assertTrue(tag.equals(reference.serializeNBT(registries(helper))), "le format d'aujourd'hui : " + tag + " / "
                + reference.serializeNBT(registries(helper)));
        return tag;
    }

    /** Une pile par case, de 0 a size - 1. */
    static Map<Integer, ItemStack> everySlot(Item... items) {
        Map<Integer, ItemStack> stacks = new TreeMap<>();
        for (int slot = 0; slot < items.length; slot++) {
            stacks.put(slot, new ItemStack(items[slot], 1 + slot % 5));
        }
        return stacks;
    }

    /** Chaque case sauvee a retrouve sa pile, toutes les autres sont vides. */
    static void assertSlots(GameTestHelper helper, IItemHandler items, Map<Integer, ItemStack> expected, int slotCount, String where) {
        helper.assertTrue(items.getSlots() == slotCount, where + " : " + items.getSlots() + " cases au lieu de " + slotCount);
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack want = expected.getOrDefault(slot, ItemStack.EMPTY);
            ItemStack got = items.getStackInSlot(slot);
            helper.assertTrue(ItemStack.matches(want, got), where + " : case " + slot + ", " + got + " au lieu de " + want);
        }
    }

    /**
     * Charge dans la machine le NBT d'aujourd'hui, verifie chaque case, puis la sauve et la relit (format d'apres), et verifie encore apres
     * 20 ticks sans energie (le tri, s'il y en a un, est eteint dans la sauvegarde : rien ne doit bouger).
     */
    private static void loadToday(GameTestHelper helper, ProcessingMachineBlockEntity machine, CompoundTag tag, Map<Integer, ItemStack> stacks,
                                  String where, Runnable more) {
        machine.loadWithComponents(tag, registries(helper));
        int slotCount = machine.kind().slotCount();
        assertSlots(helper, machine.guiItems(), stacks, slotCount, where);
        helper.assertTrue(machine.progress(0) == 37, where + " : la progression, " + machine.progress(0));
        CompoundTag after = machine.saveWithoutMetadata(registries(helper));
        for (int slot = 0; slot < slotCount; slot++) {
            machine.guiItems().setStackInSlot(slot, ItemStack.EMPTY);
        }
        machine.loadWithComponents(after, registries(helper));
        assertSlots(helper, machine.guiItems(), stacks, slotCount, where + ", resauvee");
        more.run();
        helper.runAfterDelay(20, () -> {
            assertSlots(helper, machine.guiItems(), stacks, slotCount, where + ", 20 ticks plus tard");
            helper.succeed();
        });
    }

    private static CompoundTag machineTag(CompoundTag items) {
        CompoundTag tag = new CompoundTag();
        tag.put("items", items);
        tag.putInt("progress", 37);
        tag.put("energy", IntTag.valueOf(0));
        return tag;
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void anAlloySmelterSavedTodayKeepsEverySlot(GameTestHelper helper) {
        ProcessingMachineBlockEntity smelter = machine(helper, PikoBlocks.ALLOY_SMELTER.get(), MachineTier.BASE);
        // entrees 0 et 1, sortie 2, cartes 3 a 6 : sept cases, toutes pleines
        Map<Integer, ItemStack> stacks = everySlot(Items.IRON_INGOT, Items.COAL, PikoItems.STEEL_INGOT.get(), PikoItems.SPEED_UPGRADE.get(),
                PikoItems.EFFICIENCY_UPGRADE.get(), PikoItems.EJECT_UPGRADE.get(), PikoItems.CAPACITY_UPGRADE.get());
        stacks.put(5, new ItemStack(PikoItems.EJECT_UPGRADE.get()));
        loadToday(helper, smelter, machineTag(todayItems(helper, 7, stacks)), stacks, "fonderie", () -> {});
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aTransmuterSavedTodayKeepsEverySlot(GameTestHelper helper) {
        ProcessingMachineBlockEntity transmuter = machine(helper, PikoBlocks.TRANSMUTER.get(), MachineTier.BASE);
        Map<Integer, ItemStack> stacks = everySlot(PikoItems.STELLARITE_DUST.get(), Items.DIAMOND, PikoItems.NEBULA_CRYSTAL.get(),
                PikoItems.SPEED_UPGRADE.get(), PikoItems.EFFICIENCY_UPGRADE.get(), PikoItems.EJECT_UPGRADE.get(), PikoItems.CAPACITY_UPGRADE.get());
        stacks.put(5, new ItemStack(PikoItems.EJECT_UPGRADE.get()));
        loadToday(helper, transmuter, machineTag(todayItems(helper, 7, stacks)), stacks, "transmutateur", () -> {});
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aCircuitAssemblerSavedTodayKeepsEverySlot(GameTestHelper helper) {
        ProcessingMachineBlockEntity assembler = machine(helper, PikoBlocks.CIRCUIT_ASSEMBLER.get(), MachineTier.BASE);
        Map<Integer, ItemStack> stacks = everySlot(Items.REDSTONE, Items.COPPER_INGOT, Items.GOLD_NUGGET, PikoItems.BASIC_CIRCUIT.get(),
                PikoItems.SPEED_UPGRADE.get(), PikoItems.EFFICIENCY_UPGRADE.get(), PikoItems.EJECT_UPGRADE.get(), PikoItems.CAPACITY_UPGRADE.get());
        stacks.put(6, new ItemStack(PikoItems.EJECT_UPGRADE.get()));
        loadToday(helper, assembler, machineTag(todayItems(helper, 8, stacks)), stacks, "assembleur de circuits", () -> {});
    }

    /** Le broyeur ultime d'aujourd'hui (18 cases, sept traitements, tri eteint) : la formule a plusieurs entrees ne deplace rien. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void anUltimateCrusherSavedTodayKeepsEverySlot(GameTestHelper helper) {
        ProcessingMachineBlockEntity crusher = machine(helper, PikoBlocks.CRUSHER.get(), MachineTier.ULTIMATE);
        Map<Integer, ItemStack> stacks = new TreeMap<>();
        stacks.put(0, new ItemStack(Items.COBBLESTONE, 3));
        stacks.put(1, new ItemStack(Items.GRAVEL, 2));
        stacks.put(2, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 4));
        stacks.put(3, new ItemStack(PikoItems.EFFICIENCY_UPGRADE.get(), 2));
        stacks.put(4, new ItemStack(PikoItems.EJECT_UPGRADE.get()));
        stacks.put(5, new ItemStack(PikoItems.CAPACITY_UPGRADE.get(), 3));
        for (int process = 1; process < 7; process++) {
            stacks.put(4 + 2 * process, new ItemStack(Items.COBBLESTONE, process));
            stacks.put(5 + 2 * process, new ItemStack(Items.GRAVEL, process + 1));
        }
        CompoundTag tag = machineTag(todayItems(helper, 18, stacks));
        tag.putIntArray("processes", new int[] {1, 2, 3, 4, 5, 6});
        tag.putBoolean("sorting", false);
        loadToday(helper, crusher, tag, stacks, "broyeur ultime", () -> {
            helper.assertTrue(crusher.progress(6) == 6 && !crusher.sorting(), "les progressions et le tri");
        });
    }

    // ---- le kit et l'ecran ----

    @GameTest(template = "empty")
    public static void kitRaisesTheMultiInputMachines(GameTestHelper helper) {
        ServerPlayer player = player(helper, "piko_palier_plusieurs");
        for (Block block : List.<Block>of(PikoBlocks.ALLOY_SMELTER.get(), PikoBlocks.TRANSMUTER.get(), PikoBlocks.CIRCUIT_ASSEMBLER.get())) {
            helper.setBlock(CENTER, block);
            ProcessingMachineBlockEntity machine = helper.getBlockEntity(CENTER);
            machine.guiItems().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 5));
            machine.guiItems().setStackInSlot(machine.kind().speedSlot(), new ItemStack(PikoItems.SPEED_UPGRADE.get(), 2));
            ItemStack kit = new ItemStack(PikoItems.ADVANCED_TIER_KIT.get(), 2);
            useOn(helper, player, kit, CENTER);
            helper.assertTrue(helper.getBlockState(CENTER).getValue(MachineTier.PROPERTY) == MachineTier.ADVANCED, block + " : avance");
            helper.assertTrue(kit.getCount() == 1, block + " : un kit consomme");
            helper.assertTrue(machine.guiItems().getStackInSlot(0).getCount() == 5
                    && machine.guiItems().getStackInSlot(machine.kind().speedSlot()).getCount() == 2, block + " : objets et cartes gardes");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void twoInputColumnsMakeTheScreenTaller(GameTestHelper helper) {
        ServerPlayer player = player(helper, "piko_palier_ecran_haut");
        ProcessingMachineBlockEntity smelter = machine(helper, PikoBlocks.ALLOY_SMELTER.get(), MachineTier.ULTIMATE);
        MachineMenu menu = new MachineMenu(1, player.getInventory(), smelter);
        // 7 colonnes de deux entrees et une sortie, plus les quatre cartes, puis l'inventaire du joueur, une rangee plus bas
        helper.assertTrue(smelter.guiExtraHeight() == 18, "une rangee de plus : " + smelter.guiExtraHeight());
        helper.assertTrue(menu.slots.get(7 * 3 + 4).y == 84 + 18, "l'inventaire descend : " + menu.slots.get(7 * 3 + 4).y);
        helper.assertFalse(menu.clickMenuButton(player, ProcessingMachineBlockEntity.SORT_BUTTON), "pas de case Trier a deux entrees");

        ProcessingMachineBlockEntity assembler = machine(helper, PikoBlocks.CIRCUIT_ASSEMBLER.get(), MachineTier.ULTIMATE);
        MachineMenu same = new MachineMenu(2, player.getInventory(), assembler);
        helper.assertTrue(assembler.guiExtraHeight() == 0 && assembler.guiLayout().equals(MachineKind.of(fr.piko.machine.PikoMachineTypes.CIRCUIT_ASSEMBLER).layout())
                && same.slots.size() == 8 + 36, "l'assembleur ultime garde l'ecran de base");
        helper.assertFalse(same.clickMenuButton(player, ProcessingMachineBlockEntity.SORT_BUTTON), "ni de case Trier en lots");
        helper.succeed();
    }

    // ---- les traitements ----

    /** 4 lingots de fer et 1 charbon donnent 4 lingots d'acier en 200 ticks : sept colonnes, sept fois. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void anUltimateAlloySmelterMakesSevenAlloysAtOnce(GameTestHelper helper) {
        ProcessingMachineBlockEntity smelter = machine(helper, PikoBlocks.ALLOY_SMELTER.get(), MachineTier.ULTIMATE);
        smelter.getEnergy().setStored(140_000);
        MachineKind kind = smelter.kind();
        for (int process = 0; process < 7; process++) {
            // la seconde colonne a ses ingredients dans l'autre ordre : la recette ne regarde pas la case
            boolean swap = process == 1;
            smelter.guiItems().setStackInSlot(kind.processInput(process, swap ? 1 : 0), new ItemStack(Items.IRON_INGOT, 4));
            smelter.guiItems().setStackInSlot(kind.processInput(process, swap ? 0 : 1), new ItemStack(Items.COAL, 1));
        }
        helper.runAfterDelay(230, () -> {
            for (int process = 0; process < 7; process++) {
                ItemStack out = smelter.guiItems().getStackInSlot(kind.processOutput(process));
                helper.assertTrue(out.is(PikoItems.STEEL_INGOT.get()) && out.getCount() == 4, "colonne " + (process + 1) + " : " + out);
                helper.assertTrue(smelter.guiItems().getStackInSlot(kind.processInput(process, 0)).isEmpty()
                        && smelter.guiItems().getStackInSlot(kind.processInput(process, 1)).isEmpty(), "colonne " + (process + 1) + " videe");
            }
            helper.succeed();
        });
    }

    /** 2 redstone, 1 cuivre et 1 pepite d'or donnent 3 circuits en 300 ticks : a l'ultime, 7 lots d'un coup dans les memes cases. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void anUltimateCircuitAssemblerMakesSevenLots(GameTestHelper helper) {
        ProcessingMachineBlockEntity assembler = machine(helper, PikoBlocks.CIRCUIT_ASSEMBLER.get(), MachineTier.ULTIMATE);
        assembler.getEnergy().setStored(140_000);
        assembler.guiItems().setStackInSlot(0, new ItemStack(Items.REDSTONE, 20));
        assembler.guiItems().setStackInSlot(1, new ItemStack(Items.COPPER_INGOT, 9));
        assembler.guiItems().setStackInSlot(2, new ItemStack(Items.GOLD_NUGGET, 7));
        helper.runAfterDelay(320, () -> {
            ItemStack out = assembler.guiItems().getStackInSlot(assembler.kind().outputSlot());
            helper.assertTrue(out.is(PikoItems.BASIC_CIRCUIT.get()) && out.getCount() == 21, "7 lots, 21 circuits : " + out);
            helper.assertTrue(assembler.guiItems().getStackInSlot(0).getCount() == 6 && assembler.guiItems().getStackInSlot(1).getCount() == 2
                    && assembler.guiItems().getStackInSlot(2).isEmpty(), "7 lots consommes, le reste attend");
            // 40 FE/t par lot, 300 ticks : 7 lots coutent 84 000 FE, comme 7 assembleurs
            helper.assertTrue(assembler.getEnergy().getEnergyStored() == 140_000 - 84_000, "l'energie : " + assembler.getEnergy().getEnergyStored());
            helper.succeed();
        });
    }

    /** Un assembleur avance avec deux lots seulement fait deux lots ; une sortie presque pleine limite les lots a la place qu'elle a. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCircuitAssemblerMakesTheLotsItCan(GameTestHelper helper) {
        ProcessingMachineBlockEntity assembler = machine(helper, PikoBlocks.CIRCUIT_ASSEMBLER.get(), MachineTier.ADVANCED);
        assembler.getEnergy().setStored(60_000);
        assembler.guiItems().setStackInSlot(0, new ItemStack(Items.REDSTONE, 4));
        assembler.guiItems().setStackInSlot(1, new ItemStack(Items.COPPER_INGOT, 5));
        assembler.guiItems().setStackInSlot(2, new ItemStack(Items.GOLD_NUGGET, 5));
        assembler.guiItems().setStackInSlot(assembler.kind().outputSlot(), new ItemStack(PikoItems.BASIC_CIRCUIT.get(), 55));
        helper.runAfterDelay(320, () -> {
            ItemStack out = assembler.guiItems().getStackInSlot(assembler.kind().outputSlot());
            // deux lots de redstone, et la place de trois lots (9 circuits) : deux lots, 6 circuits
            helper.assertTrue(out.getCount() == 61, "deux lots : " + out);
            helper.assertTrue(assembler.guiItems().getStackInSlot(0).isEmpty() && assembler.guiItems().getStackInSlot(1).getCount() == 3,
                    "deux lots consommes");
            helper.succeed();
        });
    }

    /**
     * Un assembleur avance dont la sortie est pleine attend avec un seul lot ; des qu'on vide sa sortie, il refait ses lots : trois lots,
     * 9 circuits (avant, il gardait le lot unique calcule quand la sortie etait pleine).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aCircuitAssemblerRaisesItsLotsWhenItsOutputIsEmptied(GameTestHelper helper) {
        ProcessingMachineBlockEntity assembler = machine(helper, PikoBlocks.CIRCUIT_ASSEMBLER.get(), MachineTier.ADVANCED);
        assembler.getEnergy().setStored(60_000);
        assembler.guiItems().setStackInSlot(0, new ItemStack(Items.REDSTONE, 6));
        assembler.guiItems().setStackInSlot(1, new ItemStack(Items.COPPER_INGOT, 3));
        assembler.guiItems().setStackInSlot(2, new ItemStack(Items.GOLD_NUGGET, 3));
        int output = assembler.kind().outputSlot();
        assembler.guiItems().setStackInSlot(output, new ItemStack(PikoItems.BASIC_CIRCUIT.get(), 63));
        helper.runAfterDelay(10, () -> assembler.guiItems().setStackInSlot(output, ItemStack.EMPTY));
        helper.runAfterDelay(330, () -> {
            ItemStack out = assembler.guiItems().getStackInSlot(output);
            helper.assertTrue(out.is(PikoItems.BASIC_CIRCUIT.get()) && out.getCount() == 9, "sortie videe : trois lots, 9 circuits : " + out);
            helper.assertTrue(assembler.guiItems().getStackInSlot(0).isEmpty() && assembler.guiItems().getStackInSlot(2).isEmpty(),
                    "les trois lots sont consommes");
            helper.succeed();
        });
    }

    // ---- tuyaux et entonnoirs ----

    /** Fonderie de base : les cases ajoutees (traitements 2 a 7) ne prennent ni ne donnent rien ; les cartes non plus. */
    @GameTest(template = "empty")
    public static void pipesDoNotSeeTheNewSlotsOfABaseMachine(GameTestHelper helper) {
        ProcessingMachineBlockEntity smelter = machine(helper, PikoBlocks.ALLOY_SMELTER.get(), MachineTier.BASE);
        MachineKind kind = smelter.kind();
        IItemHandler pipe = pipe(helper);
        for (int slot = kind.inputs() + 5; slot < kind.slotCount(); slot++) {
            helper.assertTrue(pipe.insertItem(slot, new ItemStack(Items.IRON_INGOT), false).getCount() == 1, "case " + slot + " fermee au tuyau");
            helper.assertFalse(pipe.isItemValid(slot, new ItemStack(Items.IRON_INGOT)), "case " + slot + " refusee");
        }
        for (int slot = kind.speedSlot(); slot <= kind.capacitySlot(); slot++) {
            helper.assertTrue(pipe.insertItem(slot, new ItemStack(PikoItems.SPEED_UPGRADE.get()), false).getCount() == 1, "carte " + slot);
        }
        // comme un tuyau : 200 lingots ne remplissent que les deux entrees
        ItemStack rest = ItemHandlerHelper.insertItemStacked(pipe, new ItemStack(Items.IRON_INGOT, 64), false);
        rest = ItemHandlerHelper.insertItemStacked(pipe, new ItemStack(Items.IRON_INGOT, 64), false);
        rest = ItemHandlerHelper.insertItemStacked(pipe, new ItemStack(Items.IRON_INGOT, 64), false);
        helper.assertTrue(rest.getCount() == 64 && smelter.guiItems().getStackInSlot(0).getCount() + smelter.guiItems().getStackInSlot(1).getCount() == 128,
                "seulement les deux entrees : reste " + rest.getCount());
        for (int slot = kind.inputs() + 5; slot < kind.slotCount(); slot++) {
            helper.assertTrue(smelter.guiItems().getStackInSlot(slot).isEmpty(), "case " + slot + " vide");
            helper.assertTrue(pipe.extractItem(slot, 64, false).isEmpty(), "rien ne sort de la case " + slot);
        }
        helper.assertTrue(pipe.extractItem(0, 64, false).isEmpty(), "jamais d'une entree");
        helper.succeed();
    }

    /** Fonderie avancee : les deux entrees des traitements 2 et 3 s'ouvrent, pas celles du 4 ; les sorties ne prennent rien. */
    @GameTest(template = "empty")
    public static void pipesFillTheTwoInputsOfEachProcessOfTheTier(GameTestHelper helper) {
        ProcessingMachineBlockEntity smelter = machine(helper, PikoBlocks.ALLOY_SMELTER.get(), MachineTier.ADVANCED);
        MachineKind kind = smelter.kind();
        IItemHandler pipe = pipe(helper);
        for (int process = 1; process < 7; process++) {
            for (int i = 0; i < 2; i++) {
                int slot = kind.processInput(process, i);
                boolean open = process < 3;
                helper.assertTrue(pipe.insertItem(slot, new ItemStack(Items.IRON_INGOT), false).isEmpty() == open,
                        "traitement " + (process + 1) + ", entree " + (i + 1) + (open ? " ouverte" : " fermee"));
            }
            helper.assertTrue(pipe.insertItem(kind.processOutput(process), new ItemStack(Items.IRON_INGOT), false).getCount() == 1,
                    "une sortie ne prend rien");
        }
        smelter.guiItems().setStackInSlot(kind.processOutput(2), new ItemStack(PikoItems.STEEL_INGOT.get(), 4));
        helper.assertTrue(pipe.extractItem(kind.processOutput(2), 4, false).getCount() == 4, "on vide la sortie du traitement 3");
        helper.assertTrue(pipe.extractItem(kind.processInput(2, 1), 1, false).isEmpty(), "jamais d'une entree");
        helper.succeed();
    }

    /** L'assembleur ultime n'a pas de case de plus : ses trois entrees prennent, ses cartes et sa sortie non. */
    @GameTest(template = "empty")
    public static void anUltimateCircuitAssemblerKeepsItsPipeSlots(GameTestHelper helper) {
        ProcessingMachineBlockEntity assembler = machine(helper, PikoBlocks.CIRCUIT_ASSEMBLER.get(), MachineTier.ULTIMATE);
        IItemHandler pipe = pipe(helper);
        helper.assertTrue(pipe.getSlots() == 8, "huit cases, comme avant : " + pipe.getSlots());
        helper.assertTrue(pipe.insertItem(0, new ItemStack(Items.REDSTONE), false).isEmpty(), "une entree prend");
        for (int slot = 3; slot < 8; slot++) {
            helper.assertTrue(pipe.insertItem(slot, new ItemStack(PikoItems.SPEED_UPGRADE.get()), false).getCount() == 1, "case " + slot + " fermee");
        }
        helper.succeed();
    }

    /** Un entonnoir sous une fonderie ultime vide la sortie de la septieme colonne. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHopperEmptiesTheLastColumn(GameTestHelper helper) {
        ProcessingMachineBlockEntity smelter = machine(helper, PikoBlocks.ALLOY_SMELTER.get(), MachineTier.ULTIMATE);
        smelter.guiItems().setStackInSlot(smelter.kind().processOutput(6), new ItemStack(PikoItems.STEEL_INGOT.get(), 1));
        helper.setBlock(CENTER.below(), net.minecraft.world.level.block.Blocks.HOPPER);
        helper.succeedWhen(() -> {
            BlockEntity below = helper.getBlockEntity(CENTER.below());
            net.minecraft.world.level.block.entity.HopperBlockEntity hopper = (net.minecraft.world.level.block.entity.HopperBlockEntity) below;
            boolean found = false;
            for (int i = 0; i < hopper.getContainerSize(); i++) {
                found |= hopper.getItem(i).is(PikoItems.STEEL_INGOT.get());
            }
            helper.assertTrue(found, "l'entonnoir prend l'acier de la septieme colonne");
        });
    }
}

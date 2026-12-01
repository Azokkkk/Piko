package fr.piko.test;

import fr.piko.Piko;
import fr.piko.machine.MachineKind;
import fr.piko.api.machine.MachineTier;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.menu.MachineMenu;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Lot 4 : les paliers des machines de traitement (fiche 10 B). Un kit de palier, au clic droit, fait monter la machine d'un palier sans la
 * casser ; chaque palier ajoute des traitements qui travaillent en meme temps ; le tri repartit les entrees ; la machine cassee garde son
 * palier ; une machine d'avant les paliers retrouve tout.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class MachineTierGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, name, GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.closeContainer();
        return player;
    }

    /** Un clic droit du joueur sur le dessus du bloc, comme le paquet du client : le kit passe avant l'ecran de la machine. */
    private static void useOn(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos absolute = helper.absolutePos(pos);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false));
    }

    /** Ce que le kit avance repond, avant tout le reste, a un clic droit sur le dessus du bloc. */
    private static InteractionResult kitAnswer(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        ItemStack kit = new ItemStack(PikoItems.ADVANCED_TIER_KIT.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, kit);
        BlockPos absolute = helper.absolutePos(pos);
        UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false));
        return kit.onItemUseFirst(context);
    }

    private static MachineTier tier(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(MachineTier.PROPERTY);
    }

    private static ProcessingMachineBlockEntity machine(GameTestHelper helper, Block block, MachineTier tier) {
        helper.setBlock(CENTER, block.defaultBlockState().setValue(MachineTier.PROPERTY, tier));
        return helper.getBlockEntity(CENTER);
    }

    private static HolderLookup.Provider registries(GameTestHelper helper) {
        return helper.getLevel().registryAccess();
    }

    private static int count(ProcessingMachineBlockEntity machine, int slot) {
        return machine.guiItems().getStackInSlot(slot).getCount();
    }

    @GameTest(template = "empty")
    public static void kitRaisesTheMachineOneTierAtATime(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(CENTER);
        crusher.getEnergy().setStored(5_000);
        crusher.guiItems().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 10));
        crusher.guiItems().setStackInSlot(crusher.kind().speedSlot(), new ItemStack(PikoItems.SPEED_UPGRADE.get(), 3));
        ServerPlayer player = player(helper, "piko_palier_kit");

        ItemStack advanced = new ItemStack(PikoItems.ADVANCED_TIER_KIT.get(), 2);
        useOn(helper, player, advanced, CENTER);
        helper.assertTrue(tier(helper, CENTER) == MachineTier.ADVANCED, "le kit avance : " + tier(helper, CENTER));
        helper.assertTrue(advanced.getCount() == 1, "un kit consomme : " + advanced.getCount());
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "le kit ne laisse pas l'ecran de la machine s'ouvrir");
        helper.assertTrue(crusher.getEnergy().getEnergyStored() == 5_000 && count(crusher, 0) == 10
                        && count(crusher, crusher.kind().speedSlot()) == 3,
                "la machine garde son energie, ses objets et ses cartes");
        helper.assertTrue(helper.getBlockEntity(CENTER) == crusher, "le meme bloc, la meme machine");

        // un kit ultime sur une machine avancee : refuse, il faut passer par l'elite
        ItemStack ultimate = new ItemStack(PikoItems.ULTIMATE_TIER_KIT.get());
        useOn(helper, player, ultimate, CENTER);
        helper.assertTrue(tier(helper, CENTER) == MachineTier.ADVANCED && ultimate.getCount() == 1, "un palier a la fois");
        // un second kit avance : deja a ce palier, rien ne change
        useOn(helper, player, advanced, CENTER);
        helper.assertTrue(tier(helper, CENTER) == MachineTier.ADVANCED && advanced.getCount() == 1, "deja avancee");
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "un kit refuse n'ouvre pas non plus l'ecran");

        useOn(helper, player, new ItemStack(PikoItems.ELITE_TIER_KIT.get()), CENTER);
        useOn(helper, player, ultimate, CENTER);
        helper.assertTrue(tier(helper, CENTER) == MachineTier.ULTIMATE && ultimate.isEmpty(), "puis elite, puis ultime");
        helper.succeed();
    }

    /** Lot A : sur une autre machine a energie de Piko, le kit dit qu'elle n'a pas de paliers, au lieu d'ouvrir son ecran sans un mot. */
    @GameTest(template = "empty")
    public static void kitSpeaksOnEveryPikoMachine(GameTestHelper helper) {
        ServerPlayer player = player(helper, "piko_palier_autres");
        for (Block block : List.<Block>of(PikoBlocks.COMBUSTION_GENERATOR.get(), PikoBlocks.CHARGER.get(), PikoBlocks.BASIC_BATTERY.get())) {
            helper.setBlock(CENTER, block);
            ItemStack kit = new ItemStack(PikoItems.ADVANCED_TIER_KIT.get());
            useOn(helper, player, kit, CENTER);
            helper.assertTrue(kit.getCount() == 1, block + " : le kit reste");
            helper.assertTrue(player.containerMenu == player.inventoryMenu, block + " : le kit n'ouvre pas l'ecran");
            helper.assertBlockPresent(block, CENTER);
            helper.assertTrue(kitAnswer(helper, player, CENTER) == InteractionResult.FAIL, block + " : le kit refuse, et rien d'autre ne se fait");
        }
        // un bloc qui n'est pas une machine de Piko : le kit laisse passer le clic droit (le coffre s'ouvrirait)
        helper.setBlock(CENTER, Blocks.CHEST);
        helper.assertTrue(kitAnswer(helper, player, CENTER) == InteractionResult.PASS, "le kit laisse le coffre s'ouvrir");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anOpenScreenClosesWhenTheTierChanges(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.ELECTRIC_FURNACE.get());
        ProcessingMachineBlockEntity furnace = helper.getBlockEntity(CENTER);
        ServerPlayer viewer = player(helper, "piko_palier_ecran");
        MachineMenu menu = new MachineMenu(1, viewer.getInventory(), furnace);
        // le joueur factice ignore teleportTo (sa connexion ne fait rien) : on le pose a cote de la machine
        Vec3 near = helper.absoluteVec(Vec3.atCenterOf(CENTER)).add(0, 1, 0);
        viewer.setPos(near.x, near.y, near.z);
        helper.assertTrue(menu.stillValid(viewer), "l'ecran est ouvert");
        useOn(helper, player(helper, "piko_palier_ecran_kit"), new ItemStack(PikoItems.ADVANCED_TIER_KIT.get()), CENTER);
        helper.assertFalse(menu.stillValid(viewer), "l'ecran d'un palier ne sert plus : il se ferme, le suivant montrera les trois traitements");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anUltimateFurnaceSmeltsSevenAtOnce(GameTestHelper helper) {
        ProcessingMachineBlockEntity furnace = machine(helper, PikoBlocks.ELECTRIC_FURNACE.get(), MachineTier.ULTIMATE);
        furnace.getEnergy().setStored(140_000);
        IItemHandler pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CENTER), Direction.UP);
        helper.assertTrue(pipe != null && pipe.insertItem(0, new ItemStack(Items.RAW_IRON, 7), false).isEmpty(), "le tuyau pose 7 minerais");
        MachineKind kind = furnace.kind();
        // 100 ticks pour une cuisson : avec le tri, les sept traitements cuisent ensemble ; un four de base n'en aurait cuit qu'un
        helper.runAfterDelay(125, () -> {
            for (int process = 0; process < 7; process++) {
                ItemStack out = furnace.guiItems().getStackInSlot(kind.processOutput(process));
                helper.assertTrue(out.is(Items.IRON_INGOT) && out.getCount() == 1, "traitement " + (process + 1) + " : " + out);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sortingCanBeTurnedOffFromTheScreen(GameTestHelper helper) {
        ProcessingMachineBlockEntity furnace = machine(helper, PikoBlocks.ELECTRIC_FURNACE.get(), MachineTier.ULTIMATE);
        furnace.getEnergy().setStored(140_000);
        helper.assertTrue(furnace.sorting(), "le tri est allume d'office");
        ServerPlayer player = player(helper, "piko_palier_tri");
        MachineMenu menu = new MachineMenu(1, player.getInventory(), furnace);
        helper.assertTrue(menu.clickMenuButton(player, ProcessingMachineBlockEntity.SORT_BUTTON), "le bouton Trier existe");
        helper.assertFalse(furnace.sorting(), "le tri est eteint");
        furnace.guiItems().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 7));
        MachineKind kind = furnace.kind();
        helper.runAfterDelay(125, () -> {
            helper.assertTrue(count(furnace, kind.processOutput(0)) == 1 && count(furnace, 0) == 6, "sans tri, seul le premier traitement cuit");
            for (int process = 1; process < 7; process++) {
                helper.assertTrue(furnace.guiItems().getStackInSlot(kind.processInput(process)).isEmpty(), "rien n'est reparti");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void theEnergyReserveGrowsWithTheTier(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(CENTER);
        helper.assertTrue(crusher.getEnergy().getMaxEnergyStored() == 20_000, "base : 20 000 FE");
        ServerPlayer player = player(helper, "piko_palier_energie");
        useOn(helper, player, new ItemStack(PikoItems.ADVANCED_TIER_KIT.get()), CENTER);
        useOn(helper, player, new ItemStack(PikoItems.ELITE_TIER_KIT.get()), CENTER);
        useOn(helper, player, new ItemStack(PikoItems.ULTIMATE_TIER_KIT.get()), CENTER);
        helper.assertTrue(crusher.getEnergy().getMaxEnergyStored() == 140_000, "ultime : 140 000 FE, " + crusher.getEnergy().getMaxEnergyStored());
        helper.assertTrue(crusher.getEnergy().receiveEnergy(10_000, false) == 7_000, "et 7 000 FE/t d'entree");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBrokenMachineKeepsItsTierAndEnergy(GameTestHelper helper) {
        ProcessingMachineBlockEntity crusher = machine(helper, PikoBlocks.CRUSHER.get(), MachineTier.ELITE);
        crusher.getEnergy().setStored(90_000);
        MachineKind kind = crusher.kind();
        crusher.guiItems().setStackInSlot(kind.processInput(4), new ItemStack(Items.COBBLESTONE, 5));
        crusher.guiItems().setStackInSlot(kind.processOutput(4), new ItemStack(Items.GRAVEL, 4));
        helper.getLevel().destroyBlock(helper.absolutePos(CENTER), true);

        helper.assertItemEntityPresent(Items.COBBLESTONE, CENTER, 2.0);
        helper.assertItemEntityPresent(Items.GRAVEL, CENTER, 2.0);
        ItemStack dropped = helper.getEntities(EntityType.ITEM, CENTER, 2.0).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(PikoItems.CRUSHER.get())).findFirst().orElse(ItemStack.EMPTY);
        BlockItemStateProperties state = dropped.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        helper.assertTrue(MachineTier.ELITE.getSerializedName().equals(state.properties().get("tier")), "l'objet garde le palier : " + dropped);
        helper.assertTrue(dropped.getOrDefault(PikoDataComponents.ENERGY.get(), 0) == 90_000, "et l'energie : " + dropped);

        // reposee par le joueur sur un bloc plein : elite, avec ses 90 000 FE (plus que la reserve d'un broyeur de base)
        helper.setBlock(CENTER.below(), Blocks.STONE);
        ServerPlayer player = player(helper, "piko_palier_repose");
        useOn(helper, player, dropped.copy(), CENTER.below());
        helper.assertBlockPresent(PikoBlocks.CRUSHER.get(), CENTER);
        helper.assertTrue(tier(helper, CENTER) == MachineTier.ELITE, "reposee elite : " + tier(helper, CENTER));
        ProcessingMachineBlockEntity placed = helper.getBlockEntity(CENTER);
        helper.assertTrue(placed.getEnergy().getEnergyStored() == 90_000, "90 000 FE : " + placed.getEnergy().getEnergyStored());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void everyTieredMachineKeepsItsTierWhenBroken(GameTestHelper helper) {
        // les 7 machines a paliers : le four a alliage, l'assembleur de circuits et le transmutateur perdaient leur palier a la casse
        List<Block> machines = List.of(PikoBlocks.CRUSHER.get(), PikoBlocks.PURIFIER.get(), PikoBlocks.ELECTRIC_FURNACE.get(),
                PikoBlocks.ALLOY_SMELTER.get(), PikoBlocks.ELECTRIC_PRESS.get(), PikoBlocks.CIRCUIT_ASSEMBLER.get(),
                PikoBlocks.TRANSMUTER.get());
        List<String> lost = new java.util.ArrayList<>();
        for (Block block : machines) {
            ProcessingMachineBlockEntity machine = machine(helper, block, MachineTier.ELITE);
            machine.getEnergy().setStored(1_000);
            helper.getLevel().destroyBlock(helper.absolutePos(CENTER), true);
            List<ItemEntity> drops = helper.getEntities(EntityType.ITEM, CENTER, 2.0);
            ItemStack dropped = drops.stream().map(ItemEntity::getItem).filter(stack -> stack.is(block.asItem())).findFirst()
                    .orElse(ItemStack.EMPTY);
            BlockItemStateProperties state = dropped.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
            if (!MachineTier.ELITE.getSerializedName().equals(state.properties().get("tier"))) {
                lost.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
            }
            if (dropped.getOrDefault(fr.piko.registry.PikoDataComponents.ENERGY.get(), 0) != 1_000) {
                lost.add(BuiltInRegistries.BLOCK.getKey(block).getPath() + " (energie)");
            }
            drops.forEach(ItemEntity::discard);
        }
        helper.assertTrue(lost.isEmpty(), "ces machines perdent leur palier ou leur energie a la casse : " + lost);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBaseMachineItemStacksWithNewOnes(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        helper.getLevel().destroyBlock(helper.absolutePos(CENTER), true);
        ItemStack dropped = helper.getEntities(EntityType.ITEM, CENTER, 2.0).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(PikoItems.CRUSHER.get())).findFirst().orElse(ItemStack.EMPTY);
        helper.assertTrue(ItemStack.isSameItemSameComponents(dropped, new ItemStack(PikoItems.CRUSHER.get())),
                "un broyeur de base n'a pas de palier dans son objet : " + dropped.getComponentsPatch());
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aMachineSavedBeforeTiersFindsItsItems(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(CENTER);
        // une sauvegarde d'avant : six cases (entree, sortie, quatre cartes), une seule progression
        ItemStackHandler old = new ItemStackHandler(6);
        old.setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 10));
        old.setStackInSlot(1, new ItemStack(Items.GRAVEL, 3));
        old.setStackInSlot(2, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 2));
        old.setStackInSlot(5, new ItemStack(PikoItems.CAPACITY_UPGRADE.get(), 1));
        CompoundTag tag = new CompoundTag();
        tag.put("items", old.serializeNBT(registries(helper)));
        tag.putInt("progress", 37);
        tag.put("energy", IntTag.valueOf(30_000));
        crusher.loadWithComponents(tag, registries(helper));

        helper.assertTrue(tier(helper, CENTER) == MachineTier.BASE, "palier de base");
        helper.assertTrue(crusher.guiItems().getSlots() == MachineKind.of(fr.piko.machine.PikoMachineTypes.CRUSHER).slotCount(), "toutes les cases : " + crusher.guiItems().getSlots());
        helper.assertTrue(count(crusher, 0) == 10 && count(crusher, 1) == 3 && count(crusher, 2) == 2 && count(crusher, 5) == 1,
                "les objets sont a leur place");
        helper.assertTrue(crusher.progress(0) == 37, "la progression : " + crusher.progress(0));
        helper.assertTrue(crusher.getEnergy().getEnergyStored() == 30_000, "l'energie, au-dela de 20 000 grace a la carte de capacite");
        helper.assertTrue(crusher.sorting(), "le tri allume");
        helper.succeed();
    }

    /** Ce que la machine garde sans savoir le placer (section unknown) tombe au sol avec le reste quand on la casse. */
    @GameTest(template = "empty")
    public static void unplacedItemsDropWhenBroken(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CIRCUIT_ASSEMBLER.get());
        ProcessingMachineBlockEntity assembler = helper.getBlockEntity(CENTER);
        CompoundTag items = new CompoundTag();
        items.putInt("v", 1);
        net.minecraft.nbt.ListTag processes = new net.minecraft.nbt.ListTag();
        CompoundTag process = new CompoundTag();
        process.putInt("p", 2); // l'assembleur n'a pas de colonnes : ce traitement ne trouve pas de case
        process.put("output", new ItemStack(Items.DIAMOND, 7).save(registries(helper)));
        processes.add(process);
        items.put("processes", processes);
        CompoundTag tag = new CompoundTag();
        tag.put("items", items);
        assembler.loadWithComponents(tag, registries(helper));
        helper.getLevel().destroyBlock(helper.absolutePos(CENTER), true);
        int diamonds = helper.getEntities(EntityType.ITEM, CENTER, 2.0).stream().map(ItemEntity::getItem)
                .filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(diamonds == 7, "les diamants gardes hors des cases tombent au sol : " + diamonds);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void processesAndSortingSurviveASave(GameTestHelper helper) {
        ProcessingMachineBlockEntity crusher = machine(helper, PikoBlocks.CRUSHER.get(), MachineTier.ELITE);
        MachineKind kind = crusher.kind();
        crusher.guiItems().setStackInSlot(kind.processInput(3), new ItemStack(Items.COBBLESTONE, 5));
        crusher.guiItems().setStackInSlot(kind.processOutput(3), new ItemStack(Items.GRAVEL, 4));
        ServerPlayer player = player(helper, "piko_palier_sauvegarde");
        new MachineMenu(1, player.getInventory(), crusher).clickMenuButton(player, ProcessingMachineBlockEntity.SORT_BUTTON);
        CompoundTag tag = crusher.saveWithoutMetadata(registries(helper));

        crusher.guiItems().setStackInSlot(kind.processInput(3), ItemStack.EMPTY);
        crusher.guiItems().setStackInSlot(kind.processOutput(3), ItemStack.EMPTY);
        new MachineMenu(1, player.getInventory(), crusher).clickMenuButton(player, ProcessingMachineBlockEntity.SORT_BUTTON);
        crusher.loadWithComponents(tag, registries(helper));
        helper.assertTrue(count(crusher, kind.processInput(3)) == 5 && count(crusher, kind.processOutput(3)) == 4, "le traitement 4 retrouve ses objets");
        helper.assertFalse(crusher.sorting(), "le tri reste eteint");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void pipesFillOnlyTheProcessesOfTheTier(GameTestHelper helper) {
        ProcessingMachineBlockEntity crusher = machine(helper, PikoBlocks.CRUSHER.get(), MachineTier.ADVANCED);
        MachineKind kind = crusher.kind();
        IItemHandler pipe = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CENTER), Direction.UP);
        helper.assertTrue(pipe.insertItem(kind.processInput(2), new ItemStack(Items.COBBLESTONE), false).isEmpty(), "le traitement 3 prend");
        helper.assertTrue(pipe.insertItem(kind.processInput(3), new ItemStack(Items.COBBLESTONE), false).getCount() == 1,
                "le traitement 4 n'existe pas au palier avance");
        helper.assertTrue(pipe.insertItem(kind.processOutput(2), new ItemStack(Items.COBBLESTONE), false).getCount() == 1, "une sortie ne prend rien");
        crusher.guiItems().setStackInSlot(kind.processOutput(2), new ItemStack(Items.GRAVEL, 2));
        helper.assertTrue(pipe.extractItem(kind.processOutput(2), 2, false).getCount() == 2, "on retire de la sortie du traitement 3");
        helper.assertTrue(pipe.extractItem(kind.processInput(2), 1, false).isEmpty(), "jamais d'une entree");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aHopperEmptiesEveryProcess(GameTestHelper helper) {
        ProcessingMachineBlockEntity crusher = machine(helper, PikoBlocks.CRUSHER.get(), MachineTier.ULTIMATE);
        MachineKind kind = crusher.kind();
        crusher.guiItems().setStackInSlot(kind.processOutput(0), new ItemStack(Items.GRAVEL, 1));
        crusher.guiItems().setStackInSlot(kind.processOutput(6), new ItemStack(Items.SAND, 1));
        helper.setBlock(CENTER.below(), Blocks.HOPPER);
        helper.succeedWhen(() -> {
            HopperBlockEntity hopper = helper.getBlockEntity(CENTER.below());
            List<ItemStack> held = java.util.stream.IntStream.range(0, hopper.getContainerSize()).mapToObj(hopper::getItem).toList();
            helper.assertTrue(held.stream().anyMatch(stack -> stack.is(Items.GRAVEL)) && held.stream().anyMatch(stack -> stack.is(Items.SAND)),
                    "l'entonnoir prend la sortie du premier et du septieme traitement : " + held);
        });
    }
}

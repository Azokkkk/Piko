package fr.piko.test;

import fr.piko.Piko;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.machine.ChargerBlockEntity;
import fr.piko.machine.DistillerBlockEntity;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineGuiHost;
import fr.piko.menu.MachineMenu;
import fr.piko.api.menu.SlotSpec;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Lot C : des cartes d'amelioration pour le chargeur, le distillateur et l'autel d'impregnation. Leurs cases viennent apres les cases
 * d'avant : une machine sauvee au format d'aujourd'hui retrouve chaque objet a sa case ; les tuyaux et les entonnoirs n'y posent ni n'y prennent
 * rien ; Maj + clic y range une carte.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class MachineUpgradeCardGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    private static HolderLookup.Provider registries(GameTestHelper helper) {
        return helper.getLevel().registryAccess();
    }

    private static <T extends PoweredBlockEntity & MachineGuiHost> T place(GameTestHelper helper, Block block) {
        helper.setBlock(CENTER, block);
        return helper.getBlockEntity(CENTER);
    }

    private static IItemHandler pipe(GameTestHelper helper) {
        return helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CENTER), Direction.UP);
    }

    /** Charge le NBT d'aujourd'hui, verifie chaque case, la resauve et la relit, puis verifie encore 20 ticks plus tard (sans energie). */
    private static void loadToday(GameTestHelper helper, PoweredBlockEntity machine, IItemHandler items, CompoundTag tag, Map<Integer, ItemStack> stacks,
                                  int slotCount, String where) {
        machine.loadWithComponents(tag, registries(helper));
        MachineTierAllGameTests.assertSlots(helper, items, stacks, slotCount, where);
        CompoundTag after = machine.saveWithoutMetadata(registries(helper));
        machine.loadWithComponents(after, registries(helper));
        MachineTierAllGameTests.assertSlots(helper, items, stacks, slotCount, where + ", resauvee");
        helper.runAfterDelay(20, () -> {
            MachineTierAllGameTests.assertSlots(helper, items, stacks, slotCount, where + ", 20 ticks plus tard");
            helper.succeed();
        });
    }

    // ---- sauvegardes d'avant ----

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aChargerSavedTodayKeepsItsItems(GameTestHelper helper) {
        ChargerBlockEntity charger = place(helper, PikoBlocks.CHARGER.get());
        // aujourd'hui : l'objet a charger (0) et l'objet charge (1)
        Map<Integer, ItemStack> stacks = new TreeMap<>();
        stacks.put(0, new ItemStack(PikoItems.COSMIC_PORTABLE_BATTERY.get()));
        stacks.put(1, new ItemStack(PikoItems.BASIC_PORTABLE_BATTERY.get()));
        CompoundTag tag = new CompoundTag();
        tag.put("items", MachineTierAllGameTests.todayItems(helper, 2, stacks));
        tag.put("energy", IntTag.valueOf(0));
        loadToday(helper, charger, charger.guiItems(), tag, stacks, 4, "chargeur");
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aDistillerSavedTodayKeepsItsItemsAndTanks(GameTestHelper helper) {
        DistillerBlockEntity distiller = place(helper, PikoBlocks.DISTILLER.get());
        Map<Integer, ItemStack> stacks = new TreeMap<>(Map.of(0, new ItemStack(Items.PACKED_ICE, 12)));
        CompoundTag tag = new CompoundTag();
        tag.put("items", MachineTierAllGameTests.todayItems(helper, 1, stacks));
        FluidTank water = new FluidTank(DistillerBlockEntity.TANK);
        water.fill(new FluidStack(Fluids.WATER, 3_000), IFluidHandler.FluidAction.EXECUTE);
        tag.put("water", water.writeToNBT(registries(helper), new CompoundTag()));
        tag.put("output", new FluidTank(DistillerBlockEntity.TANK).writeToNBT(registries(helper), new CompoundTag()));
        tag.putInt("progress", 12);
        tag.put("energy", IntTag.valueOf(0));
        loadToday(helper, distiller, distiller.guiItems(), tag, stacks, 4, "distillateur");
        helper.assertTrue(distiller.water().getFluidAmount() == 3_000, "l'eau : " + distiller.water().getFluidAmount());
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void anAltarSavedTodayKeepsItsItems(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = place(helper, PikoBlocks.INFUSION_ALTAR.get());
        // aujourd'hui : la piece (0) et le catalyseur (1)
        Map<Integer, ItemStack> stacks = new TreeMap<>();
        stacks.put(InfusionAltarBlockEntity.TOOL, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE));
        stacks.put(InfusionAltarBlockEntity.CATALYST, new ItemStack(PikoItems.STELLAR_STEEL_INGOT.get(), 5));
        CompoundTag tag = new CompoundTag();
        tag.put("items", MachineTierAllGameTests.todayItems(helper, 2, stacks));
        tag.put("tank", new FluidTank(2_000).writeToNBT(registries(helper), new CompoundTag()));
        tag.putInt("progress", 0);
        tag.put("energy", IntTag.valueOf(0));
        loadToday(helper, altar, altar.guiItems(), tag, stacks, 4, "autel");
    }

    // ---- l'effet des cartes ----

    @GameTest(template = "empty")
    public static void speedCardsChargeFasterAndCapacityCardsHoldMore(GameTestHelper helper) {
        ChargerBlockEntity charger = place(helper, PikoBlocks.CHARGER.get());
        charger.getEnergy().setStored(100_000);
        charger.guiItems().setStackInSlot(ChargerBlockEntity.INPUT, new ItemStack(PikoItems.COSMIC_PORTABLE_BATTERY.get()));
        charger.serverTick();
        IEnergyStorage battery = charger.guiItems().getStackInSlot(ChargerBlockEntity.INPUT).getCapability(Capabilities.EnergyStorage.ITEM);
        helper.assertTrue(battery.getEnergyStored() == 5_000, "sans carte : 5 000 FE/t, " + battery.getEnergyStored());

        charger.guiItems().setStackInSlot(ChargerBlockEntity.SPEED_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 2));
        helper.assertTrue(charger.chargeRate() == 10_000, "deux cartes de vitesse : x2, " + charger.chargeRate());
        charger.serverTick();
        battery = charger.guiItems().getStackInSlot(ChargerBlockEntity.INPUT).getCapability(Capabilities.EnergyStorage.ITEM);
        helper.assertTrue(battery.getEnergyStored() == 15_000, "puis 10 000 FE en un tick : " + battery.getEnergyStored());
        helper.assertTrue(charger.getEnergy().getEnergyStored() == 85_000, "sans perte : le chargeur donne ce qu'il perd");
        charger.guiItems().setStackInSlot(ChargerBlockEntity.SPEED_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 8));
        helper.assertTrue(charger.chargeRate() == 50_000, "huit cartes : x10, " + charger.chargeRate());

        charger.guiItems().setStackInSlot(ChargerBlockEntity.CAPACITY_SLOT, new ItemStack(PikoItems.CAPACITY_UPGRADE.get(), 2));
        charger.serverTick();
        helper.assertTrue(charger.getEnergy().getMaxEnergyStored() == 400_000, "deux cartes de capacite : x4, " + charger.getEnergy().getMaxEnergyStored());
        charger.getEnergy().setStored(0);
        helper.assertTrue(charger.getEnergy().receiveEnergy(100_000, false) == 40_000, "et l'entree x4");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDistillerWithSpeedCardsDistillsFaster(GameTestHelper helper) {
        DistillerBlockEntity distiller = place(helper, PikoBlocks.DISTILLER.get());
        distiller.getEnergy().setStored(20_000);
        distiller.water().fill(new FluidStack(Fluids.WATER, 4_000), IFluidHandler.FluidAction.EXECUTE);
        distiller.guiItems().setStackInSlot(DistillerBlockEntity.SPEED_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 2));
        distiller.guiItems().setStackInSlot(DistillerBlockEntity.EFFICIENCY_SLOT, new ItemStack(PikoItems.EFFICIENCY_UPGRADE.get(), 1));
        helper.assertTrue(distiller.ticks() == 50 && distiller.guiValue(GuiValue.MAX_PROGRESS) == 50, "x2 : 50 ticks, " + distiller.ticks());
        // 40 FE/t, x2 pour la vitesse, -15 % pour l'efficacite
        helper.assertTrue(distiller.energyPerTick() == 68, "68 FE/t : " + distiller.energyPerTick());
        distiller.guiItems().setStackInSlot(DistillerBlockEntity.INPUT, new ItemStack(Items.PACKED_ICE, 1));
        // 100 ticks sans carte : a 60 ticks, la glace est deja distillee
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(distiller.guiItems().getStackInSlot(DistillerBlockEntity.INPUT).isEmpty()
                    && distiller.output().getFluidAmount() == 1_000, "le refrigerant en 50 ticks : " + distiller.output().getFluidAmount());
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void altarCardsShortenAnOperation(GameTestHelper helper) {
        InfusionAltarBlockEntity altar = place(helper, PikoBlocks.INFUSION_ALTAR.get());
        helper.assertTrue(altar.ticks() == InfusionAltarBlockEntity.TICKS && altar.energyPerTick() == InfusionAltarBlockEntity.ENERGY_PER_TICK,
                "sans carte : 200 ticks a 50 FE/t");
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.SPEED_SLOT, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 8));
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.EFFICIENCY_SLOT, new ItemStack(PikoItems.EFFICIENCY_UPGRADE.get(), 8));
        helper.assertTrue(altar.ticks() == 20 && altar.guiValue(GuiValue.MAX_PROGRESS) == 20, "x10 : 20 ticks, " + altar.ticks());
        // 50 x 10 x 0,85^8 = 136 FE/t : une operation coute 2 720 FE au lieu de 10 000
        helper.assertTrue(altar.energyPerTick() == 136, "136 FE/t : " + altar.energyPerTick());
        helper.succeed();
    }

    // ---- tuyaux, entonnoirs, Maj + clic ----

    /** Les cases de cartes de chaque machine, et une piece que les tuyaux posent dans chaque machine. */
    private record Case(Block block, List<Integer> cards, int input, ItemStack accepted) {}

    private static List<Case> cases() {
        return List.of(
                new Case(PikoBlocks.CHARGER.get(), List.of(ChargerBlockEntity.SPEED_SLOT, ChargerBlockEntity.CAPACITY_SLOT), ChargerBlockEntity.INPUT,
                        new ItemStack(PikoItems.BASIC_PORTABLE_BATTERY.get())),
                new Case(PikoBlocks.DISTILLER.get(), List.of(DistillerBlockEntity.SPEED_SLOT, DistillerBlockEntity.EFFICIENCY_SLOT,
                        DistillerBlockEntity.CAPACITY_SLOT), DistillerBlockEntity.INPUT, new ItemStack(Items.PACKED_ICE)),
                new Case(PikoBlocks.INFUSION_ALTAR.get(), List.of(InfusionAltarBlockEntity.SPEED_SLOT, InfusionAltarBlockEntity.EFFICIENCY_SLOT),
                        InfusionAltarBlockEntity.TOOL, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.STELLARITE)));
    }

    @GameTest(template = "empty")
    public static void pipesNeverTouchTheCardSlots(GameTestHelper helper) {
        for (Case c : cases()) {
            helper.setBlock(CENTER, c.block());
            MachineGuiHost machine = (MachineGuiHost) helper.getBlockEntity(CENTER);
            IItemHandler pipe = pipe(helper);
            String where = c.block().getName().getString();
            for (ItemStack card : List.of(new ItemStack(PikoItems.SPEED_UPGRADE.get(), 8), new ItemStack(PikoItems.EFFICIENCY_UPGRADE.get(), 8),
                    new ItemStack(PikoItems.CAPACITY_UPGRADE.get(), 4))) {
                for (int slot : c.cards()) {
                    helper.assertTrue(pipe.insertItem(slot, card.copy(), false).getCount() == card.getCount(), where + " : case " + slot + " fermee");
                    helper.assertFalse(pipe.isItemValid(slot, card), where + " : case " + slot + " refusee au tuyau");
                }
                // comme un tuyau ou un entonnoir, qui essaie toutes les cases
                helper.assertTrue(ItemHandlerHelper.insertItemStacked(pipe, card.copy(), false).getCount() == card.getCount(),
                        where + " : la carte reste dans le tuyau");
            }
            for (int slot : c.cards()) {
                helper.assertTrue(machine.guiItems().getStackInSlot(slot).isEmpty(), where + " : case " + slot + " vide");
            }
            // posees a la main, les cartes ne ressortent pas par les tuyaux
            machine.guiItems().setStackInSlot(c.cards().getFirst(), new ItemStack(PikoItems.SPEED_UPGRADE.get(), 3));
            for (int slot = 0; slot < pipe.getSlots(); slot++) {
                helper.assertTrue(!pipe.extractItem(slot, 64, true).is(PikoItems.SPEED_UPGRADE.get()), where + " : rien ne sort de la case " + slot);
            }
            // l'entree de toujours prend encore
            helper.assertTrue(pipe.insertItem(c.input(), c.accepted().copy(), false).isEmpty(), where + " : l'entree prend");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void shiftClickPutsACardInItsSlot(GameTestHelper helper) {
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_cartes_majclic", GameType.SURVIVAL);
        for (Case c : cases()) {
            helper.setBlock(CENTER, c.block());
            MachineGuiHost machine = (MachineGuiHost) helper.getBlockEntity(CENTER);
            String where = c.block().getName().getString();
            helper.assertTrue(machine.guiLayout().overlaps().isEmpty(), where + " : " + machine.guiLayout().overlaps());
            helper.assertTrue(machine.guiLayout().slots().stream().filter(slot -> slot.role() == SlotSpec.Role.UPGRADE).count() == c.cards().size(),
                    where + " : une case par carte a l'ecran");
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(PikoItems.SPEED_UPGRADE.get(), 10));
            MachineMenu menu = new MachineMenu(1, player.getInventory(), machine);
            int hotbar = machine.guiLayout().slots().size() + 27;
            menu.quickMoveStack(player, hotbar);
            int speed = c.cards().getFirst();
            helper.assertTrue(machine.guiItems().getStackInSlot(speed).getCount() == 8, where + " : 8 cartes de vitesse posees, "
                    + machine.guiItems().getStackInSlot(speed));
            helper.assertTrue(player.getInventory().getItem(0).getCount() == 2, where + " : 2 restent au joueur");
        }
        helper.succeed();
    }
}

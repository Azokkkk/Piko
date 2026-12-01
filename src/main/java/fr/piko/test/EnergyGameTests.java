package fr.piko.test;

import fr.piko.Piko;
import fr.piko.battery.BatteryBlock;
import fr.piko.battery.BatteryBlockEntity;
import fr.piko.block.MachineBlock;
import fr.piko.cable.CableBlock;
import fr.piko.generator.CombustionGeneratorBlockEntity;
import fr.piko.generator.GeothermalGeneratorBlockEntity;
import fr.piko.generator.SolarPanelBlockEntity;
import fr.piko.machine.ProcessingMachineBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class EnergyGameTests {
    private static final BlockPos CENTER = new BlockPos(1, 1, 1);

    @GameTest(template = "empty")
    public static void combustionMakesEnergyFromCoal(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.COMBUSTION_GENERATOR.get());
        CombustionGeneratorBlockEntity generator = helper.getBlockEntity(CENTER);
        generator.guiItems().setStackInSlot(0, new ItemStack(Items.COAL));
        helper.succeedWhen(() -> {
            helper.assertTrue(generator.getEnergy().getEnergyStored() >= 800, "energie = " + generator.getEnergy().getEnergyStored());
            helper.assertTrue(generator.guiItems().getStackInSlot(0).isEmpty(), "le charbon doit etre consomme");
            helper.assertBlockProperty(CENTER, MachineBlock.LIT, true);
        });
    }

    @GameTest(template = "empty")
    public static void geothermalUsesLava(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.GEOTHERMAL_GENERATOR.get());
        GeothermalGeneratorBlockEntity generator = helper.getBlockEntity(CENTER);
        generator.guiItems().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET));
        helper.succeedWhen(() -> {
            helper.assertTrue(generator.tank().getFluidAmount() == 900, "lave = " + generator.tank().getFluidAmount());
            helper.assertTrue(generator.guiItems().getStackInSlot(1).is(Items.BUCKET), "seau vide attendu en sortie");
            helper.assertTrue(generator.getEnergy().getEnergyStored() > 0, "doit produire");
        });
    }

    /** La lave va au generateur geothermique : dans le generateur a combustion, un seau valait 5 fois plus. */
    @GameTest(template = "empty")
    public static void combustionRefusesLava(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.COMBUSTION_GENERATOR.get());
        CombustionGeneratorBlockEntity generator = helper.getBlockEntity(CENTER);
        helper.assertFalse(generator.guiItems().isItemValid(0, new ItemStack(Items.LAVA_BUCKET)), "le seau de lave est refuse");
        helper.assertTrue(generator.guiItems().isItemValid(0, new ItemStack(Items.COAL)), "le charbon reste accepte");
        // Un seau deja dans l'emplacement (partie d'avant la retouche) ne brule pas non plus
        generator.guiItems().setStackInSlot(0, new ItemStack(Items.LAVA_BUCKET));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(generator.getEnergy().getEnergyStored() == 0, "aucune energie tiree de la lave");
            helper.assertTrue(generator.guiItems().getStackInSlot(0).is(Items.LAVA_BUCKET), "le seau reste en place");
            helper.succeed();
        });
    }

    /**
     * Un panneau couvert ne produit rien. Le panneau lit la lumiere du ciel ({@code canSeeSky}), que le moteur de lumiere met a jour apres
     * la pose d'un bloc, et il ne decide de sa production qu'une fois tous les 20 ticks : pose dans le meme tick que la pierre, il pouvait
     * lire l'ancienne lumiere et produire pour tout un cycle. La pierre se pose donc d'abord, et le panneau seulement quand le ciel ne
     * l'eclaire plus (attente bornee par le delai du test).
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void solarNeedsSky(GameTestHelper helper) {
        BlockPos cover = CENTER.above();
        helper.startSequence().thenExecute(() -> helper.setBlock(cover, Blocks.STONE))
                .thenWaitUntil(() -> helper.assertFalse(helper.getLevel().canSeeSky(helper.absolutePos(cover)), "le moteur de lumiere n'a pas traite la pierre"))
                .thenExecute(() -> helper.setBlock(CENTER, PikoBlocks.SOLAR_PANEL.get()))
                .thenIdle(45)
                .thenExecute(() -> {
                    SolarPanelBlockEntity panel = helper.getBlockEntity(CENTER);
                    helper.assertTrue(panel.getEnergy().getEnergyStored() == 0, "un panneau couvert ne produit rien");
                }).thenSucceed();
    }

    /**
     * Le dessus du panneau solaire est sa face au soleil : il n'expose pas d'energie (le panneau ne pousse que par ses cotes et dessous). Un
     * cable de cuivre pose dessus ne tend donc pas son bras vers lui ; ceux des cotes et du dessous, si.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void solarPanelTopTakesNoCable(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        for (boolean blockFirst : new boolean[] {true, false}) {
            wrong.addAll(CableConnectionGameTests.placeAround(helper, PikoBlocks.SOLAR_PANEL.get().defaultBlockState(),
                    PikoBlocks.COPPER_CABLE.get(), blockFirst, side -> side != Direction.UP));
        }
        BlockPos panel = helper.absolutePos(CableConnectionGameTests.CENTER);
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, panel, Direction.UP) == null,
                "le dessus du panneau expose de l'energie");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, panel, Direction.NORTH) != null,
                "le flanc nord du panneau n'expose plus d'energie");
        CableConnectionGameTests.clear(helper);
        helper.assertTrue(wrong.isEmpty(), "bras faux autour du panneau : " + wrong);
        helper.succeed();
    }

    /**
     * Un monde d'avant : le cable pose sur un panneau garde son bras vers lui (rien ne recalcule la forme d'un bloc au chargement). Le panneau
     * le fait revoir au cable au premier passage de son entite : le bras s'en va, celui du cote reste.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void oldCableLeavesSolarPanelTop(GameTestHelper helper) {
        CableConnectionGameTests.clear(helper);
        BlockPos center = CableConnectionGameTests.CENTER;
        helper.setBlock(center, PikoBlocks.SOLAR_PANEL.get());
        BlockState stale = PikoBlocks.COPPER_CABLE.get().defaultBlockState().setValue(CableBlock.CONNECTIONS.get(Direction.DOWN), true)
                .setValue(CableBlock.CONNECTIONS.get(Direction.EAST), true);
        helper.getLevel().setBlock(helper.absolutePos(center.above()), stale, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        helper.setBlock(center.above().east(), PikoBlocks.COPPER_CABLE.get());
        helper.succeedWhen(() -> {
            BlockState cable = helper.getBlockState(center.above());
            helper.assertFalse(cable.getValue(CableBlock.CONNECTIONS.get(Direction.DOWN)), "le cable garde son bras vers le dessus du panneau");
            helper.assertTrue(cable.getValue(CableBlock.CONNECTIONS.get(Direction.EAST)), "le cable a perdu son bras vers son voisin");
        });
    }

    @GameTest(template = "empty")
    public static void cableMovesEnergyToBattery(GameTestHelper helper) {
        BlockPos generatorPos = new BlockPos(0, 1, 1);
        BlockPos batteryPos = new BlockPos(2, 1, 1);
        helper.setBlock(generatorPos, PikoBlocks.COMBUSTION_GENERATOR.get());
        helper.setBlock(CENTER, PikoBlocks.COPPER_CABLE.get());
        helper.setBlock(batteryPos, PikoBlocks.BASIC_BATTERY.get());
        CombustionGeneratorBlockEntity generator = helper.getBlockEntity(generatorPos);
        BatteryBlockEntity battery = helper.getBlockEntity(batteryPos);
        generator.guiItems().setStackInSlot(0, new ItemStack(Items.COAL));
        helper.succeedWhen(() -> helper.assertTrue(battery.getEnergy().getEnergyStored() > 0, "la batterie doit recevoir de l'energie"));
    }

    @GameTest(template = "empty")
    public static void batteryOutputsOnlyFromFront(GameTestHelper helper) {
        BlockPos front = new BlockPos(2, 1, 1);
        BlockPos back = new BlockPos(0, 1, 1);
        helper.setBlock(CENTER, PikoBlocks.BASIC_BATTERY.get().defaultBlockState().setValue(BatteryBlock.FACING, Direction.EAST));
        helper.setBlock(front, PikoBlocks.CRUSHER.get());
        helper.setBlock(back, PikoBlocks.CRUSHER.get());
        BatteryBlockEntity battery = helper.getBlockEntity(CENTER);
        battery.getEnergy().setStored(50_000);
        ProcessingMachineBlockEntity frontMachine = helper.getBlockEntity(front);
        ProcessingMachineBlockEntity backMachine = helper.getBlockEntity(back);
        helper.succeedWhen(() -> {
            helper.assertTrue(frontMachine.getEnergy().getEnergyStored() > 0, "la machine devant doit etre alimentee");
            helper.assertTrue(backMachine.getEnergy().getEnergyStored() == 0, "la machine derriere ne doit rien recevoir");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void crusherCrushesStellariteOre(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(CENTER);
        crusher.getEnergy().setStored(20_000);
        crusher.guiItems().setStackInSlot(0, new ItemStack(PikoItems.STELLARITE_ORE.get()));
        int output = crusher.kind().outputSlot();
        helper.succeedWhen(() -> {
            ItemStack result = crusher.guiItems().getStackInSlot(output);
            helper.assertTrue(result.is(PikoItems.STELLARITE_DUST.get()) && result.getCount() == 2, "2 poudres attendues, obtenu " + result);
            helper.assertTrue(crusher.guiItems().getStackInSlot(0).isEmpty(), "le minerai doit etre consomme");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void alloySmelterMakesSteel(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.ALLOY_SMELTER.get());
        ProcessingMachineBlockEntity smelter = helper.getBlockEntity(CENTER);
        smelter.getEnergy().setStored(20_000);
        smelter.guiItems().setStackInSlot(0, new ItemStack(Items.COAL));
        smelter.guiItems().setStackInSlot(1, new ItemStack(Items.IRON_INGOT, 4));
        int output = smelter.kind().outputSlot();
        // Un quart de charbon par lingot, comme au haut fourneau
        helper.succeedWhen(() -> {
            ItemStack result = smelter.guiItems().getStackInSlot(output);
            helper.assertTrue(result.is(PikoItems.STEEL_INGOT.get()) && result.getCount() == 4, "4 lingots d'acier attendus, obtenu " + result);
            helper.assertTrue(smelter.guiItems().getStackInSlot(0).isEmpty() && smelter.guiItems().getStackInSlot(1).isEmpty(),
                    "le charbon et les 4 fers sont consommes");
        });
    }

    @GameTest(template = "empty")
    public static void hopperOnlyFillsInputs(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(CENTER);
        IItemHandler automation = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(CENTER), Direction.UP);
        helper.assertTrue(automation != null, "inventaire automatisable attendu");
        ItemStack ore = new ItemStack(Items.IRON_ORE);
        helper.assertTrue(automation.insertItem(crusher.kind().outputSlot(), ore, false).getCount() == 1, "la sortie refuse l'insertion");
        helper.assertTrue(automation.insertItem(crusher.kind().speedSlot(), new ItemStack(PikoItems.SPEED_UPGRADE.get()), false).getCount() == 1,
                "les ameliorations ne s'inserent pas par entonnoir");
        helper.assertTrue(automation.insertItem(0, ore, false).isEmpty(), "l'entree accepte le minerai");
        helper.assertTrue(automation.extractItem(0, 1, false).isEmpty(), "on ne retire pas depuis l'entree");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void machineDropsContentsAndKeepsEnergy(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        ProcessingMachineBlockEntity crusher = helper.getBlockEntity(CENTER);
        crusher.getEnergy().setStored(5_000);
        crusher.guiItems().setStackInSlot(0, new ItemStack(Items.COBBLESTONE, 10));
        helper.getLevel().destroyBlock(helper.absolutePos(CENTER), true);

        helper.assertItemEntityPresent(Items.COBBLESTONE, CENTER, 2.0);
        boolean energyKept = helper.getEntities(EntityType.ITEM, CENTER, 2.0).stream()
                .map(ItemEntity::getItem)
                .anyMatch(stack -> stack.is(PikoItems.CRUSHER.get()) && stack.getOrDefault(PikoDataComponents.ENERGY.get(), 0) == 5_000);
        helper.assertTrue(energyKept, "le broyeur lache doit garder ses 5000 FE");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void wrenchRotatesMachine(GameTestHelper helper) {
        helper.setBlock(CENTER, PikoBlocks.CRUSHER.get());
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.WRENCH.get()));
        BlockPos absolute = helper.absolutePos(CENTER);
        PikoItems.WRENCH.get().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false)));
        helper.assertBlockProperty(CENTER, MachineBlock.FACING, Direction.EAST);
        helper.succeed();
    }
}

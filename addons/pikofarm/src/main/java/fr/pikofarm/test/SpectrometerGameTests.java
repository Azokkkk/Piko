package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaDiskItem;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.computer.ResearchComputerBlockEntity;
import fr.pikofarm.machine.server.DnaServerBlockEntity;
import fr.pikofarm.machine.spectrometer.SpectrometerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.research.ResearchTree;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpectrometerGameTests {
    private static final BlockPos ALONE = new BlockPos(1, 1, 1);
    private static final BlockPos ON_CABLE = new BlockPos(1, 2, 1);

    private SpectrometerGameTests() {}

    static SpectrometerBlockEntity spectrometer(GameTestHelper helper, BlockPos pos, ItemStack input) {
        helper.setBlock(pos, FarmBlocks.SPECTROMETER.get());
        SpectrometerBlockEntity machine = (SpectrometerBlockEntity) helper.getBlockEntity(pos);
        machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored());
        machine.items().setStackInSlot(SpectrometerBlockEntity.INPUT, input);
        return machine;
    }

    private static Item piko(String name) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("piko", name));
    }

    private static Optional<Dna> output(SpectrometerBlockEntity machine) {
        return DnaVialItem.dna(machine.items().getStackInSlot(SpectrometerBlockEntity.OUTPUT));
    }

    private static void assertVial(GameTestHelper helper, SpectrometerBlockEntity machine, String resource, int min, int max) {
        Dna dna = output(machine).orElse(null);
        helper.assertTrue(dna != null && dna.resource().equals(PikoFarm.id(resource)), "une fiole de " + resource + " attendue, obtenu " + dna);
        helper.assertTrue(dna.quality() >= min && dna.quality() <= max, "qualite hors de [" + min + ", " + max + "] : " + dna.quality());
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void eightIronIngotsMakeAVial(GameTestHelper helper) {
        SpectrometerBlockEntity machine = spectrometer(helper, ALONE, new ItemStack(Items.IRON_INGOT, 10));
        helper.runAtTickTime(390, () -> helper.assertTrue(output(machine).isEmpty(), "400 ticks par analyse"));
        helper.runAtTickTime(420, () -> {
            assertVial(helper, machine, "iron", 40, 65);
            helper.assertValueEqual(machine.items().getStackInSlot(SpectrometerBlockEntity.INPUT).getCount(), 2, "8 lingots analyses");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void rawAndOreGiveTheSameDna(GameTestHelper helper) {
        SpectrometerBlockEntity raw = spectrometer(helper, ALONE, new ItemStack(Items.RAW_IRON, 8));
        SpectrometerBlockEntity ore = spectrometer(helper, new BlockPos(1, 2, 1), new ItemStack(Items.DEEPSLATE_IRON_ORE, 8));
        SpectrometerBlockEntity dust = spectrometer(helper, new BlockPos(1, 1, 0), new ItemStack(piko("iron_dust"), 8));
        helper.runAtTickTime(420, () -> {
            assertVial(helper, raw, "iron", 40, 65);
            assertVial(helper, ore, "iron", 40, 65);
            assertVial(helper, dust, "iron", 40, 65);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void precisionModuleRaisesQuality(GameTestHelper helper) {
        SpectrometerBlockEntity machine = spectrometer(helper, ALONE, new ItemStack(Items.GOLD_INGOT, 8));
        ModuleGameTests.bay(helper, ModuleGameTests.ABOVE, net.minecraft.core.Direction.UP, FarmItems.PRECISION_MODULE.get());
        helper.runAtTickTime(420, () -> {
            assertVial(helper, machine, "gold", 45, 70);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void rankTwoIsRefused(GameTestHelper helper) {
        SpectrometerBlockEntity machine = spectrometer(helper, ALONE, new ItemStack(Items.DIAMOND, 8));
        helper.runAtTickTime(420, () -> {
            helper.assertTrue(output(machine).isEmpty(), "le diamant (rang II) attend le lot 2");
            helper.assertValueEqual(machine.items().getStackInSlot(SpectrometerBlockEntity.INPUT).getCount(), 8, "rien n'est consomme");
            helper.assertValueEqual(machine.state(), SpectrometerBlockEntity.STATE_RANK, "etat : rang trop haut");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void notReplicableIsRefused(GameTestHelper helper) {
        SpectrometerBlockEntity machine = spectrometer(helper, ALONE, new ItemStack(Items.DRAGON_EGG, 8));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SpectrometerBlockEntity.STATE_NOT_REPLICABLE, "l'oeuf du dragon ne se copie pas");
            helper.assertValueEqual(machine.guiValue(FarmGuiValues.ANALYSIS_STATE),
                    SpectrometerBlockEntity.STATE_NOT_REPLICABLE, "l'ecran voit l'etat");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void analysedAlloyIsCappedAtEighty(GameTestHelper helper) {
        SpectrometerBlockEntity machine = spectrometer(helper, ALONE, new ItemStack(piko("steel_ingot"), 8));
        ModuleGameTests.bay(helper, ModuleGameTests.ABOVE, net.minecraft.core.Direction.UP, FarmItems.PRECISION_MODULE.get());
        helper.runAtTickTime(420, () -> {
            assertVial(helper, machine, "steel", 45, 70);
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 950)
    public static void newResourceGivesHundredDataThenKnownGivesTen(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchComputerBlockEntity computer = ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(), 0);
        SpectrometerBlockEntity machine = spectrometer(helper, ON_CABLE, new ItemStack(Items.IRON_INGOT, 16));
        helper.runAtTickTime(430, () -> {
            helper.assertValueEqual(computer.dataStore().used(), 100L, "une matiere nouvelle : 100 donnees");
            helper.assertTrue(fr.pikofarm.research.ResearchDiskItem.state(computer.items().getStackInSlot(0)).discovered()
                    .contains(PikoFarm.id("iron")), "le fer est note sur le disque");
            machine.items().setStackInSlot(SpectrometerBlockEntity.OUTPUT, ItemStack.EMPTY);
        });
        helper.runAtTickTime(860, () -> {
            helper.assertValueEqual(computer.dataStore().used(), 110L, "une matiere connue : 10 de plus");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 500)
    public static void vialGoesToNetworkWithExtraction(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION), 0);
        DnaServerBlockEntity server = DnaServerGameTests.server(helper, new BlockPos(1, 1, 2), true);
        SpectrometerBlockEntity machine = spectrometer(helper, ON_CABLE, new ItemStack(Items.IRON_INGOT, 8));
        helper.runAtTickTime(430, () -> {
            helper.assertTrue(output(machine).isEmpty(), "la fiole ne reste pas dans la sortie");
            helper.assertValueEqual(DnaDiskItem.contents(server.items().getStackInSlot(0)).entries().size(), 1, "elle est sur le disque");
            helper.succeed();
        });
    }

    /** I5 : relie, la fiole restee en sortie (disques pleins un moment) part au reseau des qu'il peut la prendre. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void linkedSpectrometerEmptiesItsOutputIntoTheNetwork(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        ResearchGameTests.computer(helper, new BlockPos(1, 1, 0), ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION), 0);
        DnaServerBlockEntity server = DnaServerGameTests.server(helper, new BlockPos(1, 1, 2), true);
        SpectrometerBlockEntity machine = spectrometer(helper, ON_CABLE, ItemStack.EMPTY);
        machine.items().setStackInSlot(SpectrometerBlockEntity.OUTPUT, DnaVialItem.of(new Dna(PikoFarm.id("iron"), 55)));
        helper.succeedWhen(() -> {
            helper.assertTrue(output(machine).isEmpty(), "la fiole quitte la sortie");
            helper.assertValueEqual(DnaDiskItem.contents(server.items().getStackInSlot(0)).entries().size(), 1, "elle est sur le disque");
        });
    }

    /** I6 : l'automatisation ne remplit l'entree qu'avec ce qui s'analyse ici (une matiere connue, du rang I). */
    @GameTest(template = "empty")
    public static void automationOnlyFeedsCopiableItems(GameTestHelper helper) {
        spectrometer(helper, ALONE, ItemStack.EMPTY);
        var handler = helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK,
                helper.absolutePos(ALONE), net.minecraft.core.Direction.UP);
        helper.assertTrue(handler != null, "le spectrometre s'ouvre a l'automatisation");
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            // un baton : aucune ferme ne le fait (la pierre, elle, se copie depuis le lot 5 quand Mystical est la)
            helper.assertValueEqual(handler.insertItem(slot, new ItemStack(Items.STICK, 8), false).getCount(), 8, "le baton ne s'analyse pas");
        }
        int taken = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            taken += 8 - handler.insertItem(slot, new ItemStack(Items.IRON_INGOT, 8), false).getCount();
        }
        helper.assertValueEqual(taken, 8, "le fer entre");
        helper.succeed();
    }

    /** Une tremie sous le spectrometre en vide la fiole : la sortie s'ouvre a l'automatisation, la machine repart (carte tutoriel). */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hopperTakesTheVialOut(GameTestHelper helper) {
        SpectrometerBlockEntity machine = spectrometer(helper, ON_CABLE, ItemStack.EMPTY);
        machine.items().setStackInSlot(SpectrometerBlockEntity.OUTPUT, DnaVialItem.of(new Dna(PikoFarm.id("gold"), 50)));
        helper.setBlock(ALONE, net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.HopperBlock.FACING, net.minecraft.core.Direction.EAST));
        helper.succeedWhen(() -> {
            var hopper = (net.minecraft.world.level.block.entity.HopperBlockEntity) helper.getBlockEntity(ALONE);
            boolean held = false;
            for (int slot = 0; slot < hopper.getContainerSize(); slot++) {
                held |= hopper.getItem(slot).is(FarmItems.DNA_VIAL.get());
            }
            helper.assertTrue(held, "la tremie tient la fiole");
            helper.assertTrue(machine.items().getStackInSlot(SpectrometerBlockEntity.OUTPUT).isEmpty(), "la sortie est vide");
        });
    }
}

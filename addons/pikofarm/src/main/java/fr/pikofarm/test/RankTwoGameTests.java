package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.computer.ResearchComputerBlockEntity;
import fr.pikofarm.machine.spectrometer.SpectrometerBlockEntity;
import fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchTree;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Le rang II : la recherche Synthese de la matiere sur le reseau, le catalyseur cristallin, le module de pression. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RankTwoGameTests {
    /** Contre le cable du reseau de test, a l'est ; la baie se pose dessus, l'ordinateur de recherche sur le cable. */
    private static final BlockPos ON_CABLE = new BlockPos(2, 1, 1);
    private static final BlockPos ABOVE = new BlockPos(2, 2, 1);
    private static final BlockPos COMPUTER = new BlockPos(1, 2, 1);
    private static final BlockPos ALONE = new BlockPos(1, 1, 1);
    private static final Dna QUARTZ = new Dna(PikoFarm.id("quartz"), 60);
    private static final Dna DIAMOND = new Dna(PikoFarm.id("diamond"), 60);

    private RankTwoGameTests() {}

    /** Le reseau de test et un ordinateur dont le disque connait la synthese de la matiere (et ses parents). */
    static ResearchComputerBlockEntity rankTwoNetwork(GameTestHelper helper) {
        FarmTestNetworks.build(helper);
        return ResearchGameTests.computer(helper, COMPUTER, ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS,
                ResearchTree.ENERGY_RESEARCH, ResearchTree.MATTER_SYNTHESIS), 0);
    }

    private static SpectrometerBlockEntity spectrometer(GameTestHelper helper, BlockPos pos, ItemStack input) {
        helper.setBlock(pos, FarmBlocks.SPECTROMETER.get());
        SpectrometerBlockEntity machine = (SpectrometerBlockEntity) helper.getBlockEntity(pos);
        machine.getEnergy().setStored(machine.getEnergy().getMaxEnergyStored());
        machine.items().setStackInSlot(SpectrometerBlockEntity.INPUT, input);
        return machine;
    }

    private static SynthesizerBlockEntity synthesizer(GameTestHelper helper, Dna dna, ItemStack catalyst) {
        SynthesizerBlockEntity machine = SynthesizerGameTests.synthesizer(helper, ON_CABLE, DnaVialItem.of(dna), 8, false);
        machine.items().setStackInSlot(SynthesizerBlockEntity.CATALYST, catalyst);
        return machine;
    }

    /** Seul, le spectrometre reste au rang I : le quartz est refuse, rien n'est pris. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void standaloneSpectrometerRefusesQuartz(GameTestHelper helper) {
        SpectrometerBlockEntity machine = spectrometer(helper, ALONE, new ItemStack(Items.QUARTZ, 8));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SpectrometerBlockEntity.STATE_RANK, "rang II refuse sans reseau");
            helper.assertValueEqual(machine.items().getStackInSlot(SpectrometerBlockEntity.INPUT).getCount(), 8, "le quartz reste");
            helper.succeed();
        });
    }

    /** Sur un reseau qui a la synthese de la matiere, le quartz s'analyse, 4 par 4. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void networkedSpectrometerAnalysesQuartz(GameTestHelper helper) {
        rankTwoNetwork(helper);
        SpectrometerBlockEntity machine = spectrometer(helper, ON_CABLE, new ItemStack(Items.QUARTZ, 8));
        helper.runAtTickTime(40, () -> helper.assertValueEqual(machine.state(), SpectrometerBlockEntity.STATE_WORKING, "le quartz s'analyse"));
        helper.runAtTickTime(450, () -> {
            ItemStack vial = machine.items().getStackInSlot(SpectrometerBlockEntity.OUTPUT);
            helper.assertValueEqual(DnaVialItem.dna(vial).map(Dna::resource).orElse(null), QUARTZ.resource(), "une fiole de quartz");
            helper.assertValueEqual(machine.items().getStackInSlot(SpectrometerBlockEntity.INPUT).getCount(), 4, "4 quartz pris");
            helper.succeed();
        });
    }

    /** Le quartz demande le catalyseur cristallin : le carbone est refuse, le cristallin accepte. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void rankTwoSynthesisNeedsCrystalCatalyst(GameTestHelper helper) {
        rankTwoNetwork(helper);
        SynthesizerBlockEntity machine = synthesizer(helper, QUARTZ, new ItemStack(FarmItems.CARBON_CATALYST.get()));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_NO_CATALYST, "le carbone ne sert pas au quartz");
            machine.items().setStackInSlot(SynthesizerBlockEntity.CATALYST, new ItemStack(FarmItems.CRYSTAL_CATALYST.get()));
        });
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_WORKING, "le cristallin, si");
            helper.succeed();
        });
    }

    /** Le diamant demande un module de pression dans la baie reliee. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void diamondNeedsPressureModule(GameTestHelper helper) {
        rankTwoNetwork(helper);
        SynthesizerBlockEntity machine = synthesizer(helper, DIAMOND, new ItemStack(FarmItems.CRYSTAL_CATALYST.get()));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_MODULE, "module de pression necessaire");
            ModuleGameTests.bay(helper, ABOVE, Direction.UP, FarmItems.PRESSURE_MODULE.get());
        });
        helper.runAtTickTime(80, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_WORKING, "avec le module, le diamant se synthetise");
            helper.succeed();
        });
    }

    /** Review Focus 4 : le disque retire, la synthese du rang II s'arrete (sans perdre sa progression) et le dit. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void rankTwoStopsWithoutResearch(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = rankTwoNetwork(helper);
        SynthesizerBlockEntity machine = synthesizer(helper, QUARTZ, new ItemStack(FarmItems.CRYSTAL_CATALYST.get()));
        int[] paused = new int[1];
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_WORKING, "le quartz se synthetise");
            computer.items().setStackInSlot(ResearchComputerBlockEntity.DISK, ItemStack.EMPTY);
        });
        helper.runAtTickTime(120, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_RANK, "sans la recherche, le rang II s'arrete");
            paused[0] = machine.guiValue(fr.piko.api.menu.PikoGuiValueIds.PROGRESS);
            helper.assertTrue(paused[0] > 0, "la progression est gardee");
        });
        helper.runAtTickTime(160, () -> {
            helper.assertValueEqual(machine.guiValue(fr.piko.api.menu.PikoGuiValueIds.PROGRESS), paused[0], "la synthese ne progresse plus");
            helper.succeed();
        });
    }

    /** le catalyseur du Nether existe, l'orichalque se copie au rang II, 4 lingots par analyse. */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void orichalcumIsActiveWithItsCatalyst(GameTestHelper helper) {
        rankTwoNetwork(helper);
        net.minecraft.world.item.Item ingot = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("piko", "orichalcum_ingot"));
        SpectrometerBlockEntity machine = spectrometer(helper, ON_CABLE, new ItemStack(ingot, 8));
        helper.runAtTickTime(40, () -> {
            helper.assertTrue(fr.pikofarm.resource.ResourceCatalog.get().definition(PikoFarm.id("orichalcum")).isPresent(),
                    "l'orichalque a sa definition");
            helper.assertValueEqual(machine.state(), SpectrometerBlockEntity.STATE_WORKING, "l'orichalque s'analyse");
        });
        helper.runAtTickTime(450, () -> {
            ItemStack vial = machine.items().getStackInSlot(SpectrometerBlockEntity.OUTPUT);
            helper.assertValueEqual(DnaVialItem.dna(vial).map(Dna::resource).orElse(null), PikoFarm.id("orichalcum"), "une fiole d'orichalque");
            helper.assertValueEqual(machine.items().getStackInSlot(SpectrometerBlockEntity.INPUT).getCount(), 4, "4 lingots pris");
            helper.succeed();
        });
    }

    /** Revue finale : relie, le synthetiseur rend au reseau un catalyseur qui ne sert pas a l'ADN en cours et y prend le bon. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void networkSwapsTheWrongCatalyst(GameTestHelper helper) {
        rankTwoNetwork(helper);
        // le reseau doit ranger des objets : un lecteur contre le cable, a cote de la machine
        FarmTestNetworks.addDrive(helper, new BlockPos(1, 1, 2));
        SynthesizerBlockEntity machine = synthesizer(helper, QUARTZ, new ItemStack(FarmItems.CARBON_CATALYST.get()));
        helper.runAtTickTime(5, () -> helper.assertTrue(fr.pikofarm.machine.FarmNetwork.find(helper.getLevel(), helper.absolutePos(ON_CABLE))
                .orElseThrow().insert(new ItemStack(FarmItems.CRYSTAL_CATALYST.get()), false).isEmpty(), "le reseau range le cristallin"));
        helper.runAtTickTime(60, () -> {
            helper.assertTrue(machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST).is(FarmItems.CRYSTAL_CATALYST.get()),
                    "le cristallin pris au reseau : " + machine.items().getStackInSlot(SynthesizerBlockEntity.CATALYST));
            helper.assertValueEqual(fr.pikofarm.machine.FarmNetwork.find(helper.getLevel(), helper.absolutePos(ON_CABLE)).orElseThrow()
                    .extract(new ItemStack(FarmItems.CARBON_CATALYST.get()), 1, true).getCount(), 1, "le carbone rendu au reseau");
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_WORKING, "le quartz se synthetise");
            helper.succeed();
        });
    }

    /** le diamant synthetique (stabilite 85) demande lui aussi le module de pression. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void syntheticDiamondNeedsPressure(GameTestHelper helper) {
        rankTwoNetwork(helper);
        SynthesizerBlockEntity machine = synthesizer(helper, new Dna(fr.pikofarm.datagen.FarmResources.SYNTHETIC_DIAMOND, 60),
                new ItemStack(FarmItems.CRYSTAL_CATALYST.get()));
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_MODULE, "module de pression necessaire");
            ModuleGameTests.bay(helper, ABOVE, Direction.UP, FarmItems.PRESSURE_MODULE.get());
        });
        helper.runAtTickTime(80, () -> {
            helper.assertValueEqual(machine.state(), SynthesizerBlockEntity.STATE_WORKING, "avec le module, il se synthetise");
            helper.assertValueEqual(machine.guiValue(fr.piko.api.menu.PikoGuiValueIds.MAX_PROGRESS), fr.pikofarm.logic.SynthesisMath.ticks(85, 1.0),
                    "stabilite 85");
            helper.succeed();
        });
    }
}

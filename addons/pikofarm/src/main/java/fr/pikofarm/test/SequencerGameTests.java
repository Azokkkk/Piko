package fr.pikofarm.test;

import fr.piko.api.machine.MachineTier;
import fr.piko.api.menu.PikoGuiValueIds;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.SequencerMath.Operation;
import fr.pikofarm.machine.computer.ResearchComputerBlockEntity;
import fr.pikofarm.machine.sequencer.SequencerBlockEntity;
import fr.pikofarm.machine.synthesizer.SynthesizerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmGuiValues;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchDiskItem;
import fr.pikofarm.research.ResearchTree;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Le sequenceur d'ADN : purification, optimisation, stabilisation, copie ; les donnees se prennent au reseau, au depart. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SequencerGameTests {
    /** Contre le cable du reseau de test ; l'ordinateur de recherche se pose sur le cable. */
    private static final BlockPos ON_CABLE = new BlockPos(2, 1, 1);
    private static final BlockPos COMPUTER = new BlockPos(1, 2, 1);
    private static final BlockPos ALONE = new BlockPos(1, 1, 1);

    private SequencerGameTests() {}

    private static Dna iron(int quality) {
        return new Dna(PikoFarm.id("iron"), quality);
    }

    /** Le reseau de test et un ordinateur qui connait la synthese de la matiere (et ses parents), avec {@code data} donnees. */
    static ResearchComputerBlockEntity network(GameTestHelper helper, long data) {
        FarmTestNetworks.build(helper);
        return ResearchGameTests.computer(helper, COMPUTER, ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS,
                ResearchTree.ENERGY_RESEARCH, ResearchTree.MATTER_SYNTHESIS), data);
    }

    /** Un sequenceur plein d'energie, a ce palier, sur cette operation, qui ne rate jamais (sauf hasard donne ensuite). */
    static SequencerBlockEntity sequencer(GameTestHelper helper, BlockPos pos, MachineTier tier, Operation operation, ItemStack input,
                                          ItemStack medium) {
        SequencerBlockEntity machine = TierGameTests.place(helper, pos, FarmBlocks.SEQUENCER.get(), tier);
        machine.select(operation);
        machine.useRandom(WasteGameTests.neverFails());
        machine.items().setStackInSlot(SequencerBlockEntity.INPUT, input);
        machine.items().setStackInSlot(SequencerBlockEntity.MEDIUM, medium);
        return machine;
    }

    private static Dna dnaIn(SequencerBlockEntity machine, int slot) {
        return DnaVialItem.dna(machine.items().getStackInSlot(slot)).orElse(null);
    }

    /** Au palier de base, la purification donne +10 jusqu'a 90 : 85 devient 90 (100 donnees), puis une fiole a 90 ne demarre plus. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void purifyAddsTenUpToCap(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = network(helper, 1_000);
        SequencerBlockEntity machine = sequencer(helper, ON_CABLE, MachineTier.BASE, Operation.PURIFY, DnaVialItem.of(iron(85)), ItemStack.EMPTY);
        helper.runAtTickTime(480, () -> {
            helper.assertValueEqual(dnaIn(machine, SequencerBlockEntity.OUTPUT), iron(90), "85 devient 90 (plafond de base)");
            helper.assertValueEqual(computer.dataStore().used(), 900L, "100 donnees prises");
            machine.items().setStackInSlot(SequencerBlockEntity.INPUT, machine.items().getStackInSlot(SequencerBlockEntity.OUTPUT));
            machine.items().setStackInSlot(SequencerBlockEntity.OUTPUT, ItemStack.EMPTY);
        });
        helper.runAtTickTime(540, () -> {
            helper.assertValueEqual(machine.state(), SequencerBlockEntity.STATE_NO_EFFECT, "deja au plafond");
            helper.assertValueEqual(machine.guiValue(PikoGuiValueIds.PROGRESS), 0, "rien ne demarre");
            helper.assertValueEqual(computer.dataStore().used(), 900L, "rien n'est pris");
            helper.succeed();
        });
    }

    /** Au palier ultime, la purification donne +20 : 70 devient 90. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void ultimatePurifiesByTwenty(GameTestHelper helper) {
        network(helper, 1_000);
        SequencerBlockEntity machine = sequencer(helper, ON_CABLE, MachineTier.ULTIMATE, Operation.PURIFY, DnaVialItem.of(iron(70)), ItemStack.EMPTY);
        helper.runAtTickTime(480, () -> {
            helper.assertValueEqual(dnaIn(machine, SequencerBlockEntity.OUTPUT), iron(90), "70 devient 90");
            helper.succeed();
        });
    }

    /** L'optimisation marque l'ADN une seule fois (200 donnees) ; une fiole deja optimisee ne demarre pas. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void optimiseOnce(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = network(helper, 1_000);
        SequencerBlockEntity machine = sequencer(helper, ON_CABLE, MachineTier.BASE, Operation.OPTIMISE, DnaVialItem.of(iron(60)), ItemStack.EMPTY);
        helper.runAtTickTime(480, () -> {
            helper.assertValueEqual(dnaIn(machine, SequencerBlockEntity.OUTPUT), new Dna(PikoFarm.id("iron"), 60, false, true), "optimise");
            helper.assertValueEqual(computer.dataStore().used(), 800L, "200 donnees prises");
            machine.items().setStackInSlot(SequencerBlockEntity.INPUT, machine.items().getStackInSlot(SequencerBlockEntity.OUTPUT));
            machine.items().setStackInSlot(SequencerBlockEntity.OUTPUT, ItemStack.EMPTY);
        });
        helper.runAtTickTime(540, () -> {
            helper.assertValueEqual(machine.state(), SequencerBlockEntity.STATE_NO_EFFECT, "deja optimise");
            helper.assertValueEqual(computer.dataStore().used(), 800L, "rien de plus n'est pris");
            helper.succeed();
        });
    }

    /** La stabilisation marque l'ADN une seule fois (200 donnees) ; une fiole deja stabilisee ne demarre pas. */
    @GameTest(template = "empty", timeoutTicks = 700)
    public static void stabiliseOnce(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = network(helper, 1_000);
        SequencerBlockEntity machine = sequencer(helper, ON_CABLE, MachineTier.BASE, Operation.STABILISE, DnaVialItem.of(iron(60)), ItemStack.EMPTY);
        helper.runAtTickTime(480, () -> {
            helper.assertValueEqual(dnaIn(machine, SequencerBlockEntity.OUTPUT), new Dna(PikoFarm.id("iron"), 60, true, false), "stabilise");
            helper.assertValueEqual(computer.dataStore().used(), 800L, "200 donnees prises");
            machine.items().setStackInSlot(SequencerBlockEntity.INPUT, machine.items().getStackInSlot(SequencerBlockEntity.OUTPUT));
            machine.items().setStackInSlot(SequencerBlockEntity.OUTPUT, ItemStack.EMPTY);
        });
        helper.runAtTickTime(540, () -> {
            helper.assertValueEqual(machine.state(), SequencerBlockEntity.STATE_NO_EFFECT, "deja stabilise");
            helper.succeed();
        });
    }

    /** un ADN de fer stabilise synthetise a la stabilite 100 (600 ticks au lieu de 632) ; optimise, a 0,8 fois l'energie. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void stabilisedDnaSynthesisesFaster(GameTestHelper helper) {
        SynthesizerBlockEntity plain = SynthesizerGameTests.synthesizer(helper, new BlockPos(0, 1, 1), DnaVialItem.of(iron(60)), 8, true);
        SynthesizerBlockEntity stabilised = SynthesizerGameTests.synthesizer(helper, new BlockPos(2, 1, 1),
                DnaVialItem.of(new Dna(PikoFarm.id("iron"), 60, true, false)), 8, true);
        SynthesizerBlockEntity optimised = SynthesizerGameTests.synthesizer(helper, new BlockPos(1, 1, 0),
                DnaVialItem.of(new Dna(PikoFarm.id("iron"), 60, false, true)), 8, true);
        helper.runAtTickTime(30, () -> {
            helper.assertValueEqual(plain.guiValue(PikoGuiValueIds.MAX_PROGRESS), 632, "stabilite 95 : 632 ticks");
            helper.assertValueEqual(stabilised.guiValue(PikoGuiValueIds.MAX_PROGRESS), 600, "stabilise : stabilite 100, 600 ticks");
            int full = plain.guiValue(FarmGuiValues.ENERGY_PER_TICK);
            helper.assertValueEqual(optimised.guiValue(FarmGuiValues.ENERGY_PER_TICK), (int) Math.round(full * 0.8), "optimise : energie x 0,8");
            helper.succeed();
        });
    }

    /** La copie d'une fiole prend un flacon de verre et 50 donnees : l'original reste en entree, la copie sort. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void copyVialMakesTwo(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = network(helper, 1_000);
        SequencerBlockEntity machine = sequencer(helper, ON_CABLE, MachineTier.BASE, Operation.COPY, DnaVialItem.of(iron(62)),
                new ItemStack(Items.GLASS_BOTTLE, 3));
        helper.runAtTickTime(480, () -> {
            helper.assertValueEqual(dnaIn(machine, SequencerBlockEntity.INPUT), iron(62), "l'original reste");
            helper.assertValueEqual(dnaIn(machine, SequencerBlockEntity.OUTPUT), iron(62), "la copie sort");
            helper.assertValueEqual(machine.items().getStackInSlot(SequencerBlockEntity.MEDIUM).getCount(), 2, "un flacon pris");
            helper.assertValueEqual(computer.dataStore().used(), 950L, "50 donnees prises");
            helper.succeed();
        });
    }

    /** La copie d'un disque de recherche prend un disque vierge et 500 donnees ; la copie garde les noeuds. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void copyResearchDiskKeepsNodes(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = network(helper, 1_000);
        ItemStack original = ResearchGameTests.disk(ResearchTree.DNA_EXTRACTION, ResearchTree.BASIC_SYNTHESIS);
        SequencerBlockEntity machine = sequencer(helper, ON_CABLE, MachineTier.BASE, Operation.COPY, original.copy(),
                new ItemStack(FarmItems.RESEARCH_DISK.get()));
        helper.runAtTickTime(480, () -> {
            ItemStack copy = machine.items().getStackInSlot(SequencerBlockEntity.OUTPUT);
            helper.assertTrue(copy.is(FarmItems.RESEARCH_DISK.get()), "un disque sort : " + copy);
            helper.assertValueEqual(ResearchDiskItem.state(copy), ResearchDiskItem.state(original), "la copie garde les noeuds");
            helper.assertValueEqual(ResearchDiskItem.state(machine.items().getStackInSlot(SequencerBlockEntity.INPUT)),
                    ResearchDiskItem.state(original), "l'original reste");
            helper.assertTrue(machine.items().getStackInSlot(SequencerBlockEntity.MEDIUM).isEmpty(), "le disque vierge est pris");
            helper.assertValueEqual(computer.dataStore().used(), 500L, "500 donnees prises");
            helper.succeed();
        });
    }

    /** Un rate (hasard a 0) : la fiole reste telle quelle en entree, les 100 donnees sont prises, un dechet d'ADN sort. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void failedSequenceKeepsTheVial(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = network(helper, 150);
        SequencerBlockEntity machine = sequencer(helper, ON_CABLE, MachineTier.BASE, Operation.PURIFY, DnaVialItem.of(iron(85)), ItemStack.EMPTY);
        machine.useRandom(WasteGameTests.alwaysZero());
        helper.runAtTickTime(480, () -> {
            helper.assertValueEqual(dnaIn(machine, SequencerBlockEntity.INPUT), iron(85), "la fiole reste telle quelle");
            helper.assertTrue(machine.items().getStackInSlot(SequencerBlockEntity.OUTPUT).isEmpty(), "rien en sortie");
            helper.assertTrue(machine.items().getStackInSlot(SequencerBlockEntity.WASTE).is(FarmItems.DNA_WASTE.get()), "un dechet d'ADN");
            helper.assertValueEqual(computer.dataStore().used(), 50L, "les donnees sont prises");
            helper.assertValueEqual(machine.state(), SequencerBlockEntity.STATE_NO_DATA, "et il n'en reste pas assez pour recommencer");
            helper.succeed();
        });
    }

    /**
     * Review Focus 5 : sans assez de donnees, rien ne demarre ni n'est pris ; le reseau coupe au milieu du cycle, le cycle attend et, le
     * reseau revenu, finit sans reprendre les donnees deja prises au depart.
     */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void sequencerNeedsDataUpFront(GameTestHelper helper) {
        ResearchComputerBlockEntity computer = network(helper, 50);
        SequencerBlockEntity machine = sequencer(helper, ON_CABLE, MachineTier.BASE, Operation.PURIFY, DnaVialItem.of(iron(85)), ItemStack.EMPTY);
        helper.runAtTickTime(40, () -> {
            helper.assertValueEqual(machine.state(), SequencerBlockEntity.STATE_NO_DATA, "100 donnees manquent");
            helper.assertValueEqual(machine.guiValue(PikoGuiValueIds.PROGRESS), 0, "rien ne demarre");
            helper.assertValueEqual(computer.dataStore().used(), 50L, "rien n'est pris");
            computer.dataStore().insert(Unit.INSTANCE, 100, false);
        });
        helper.runAtTickTime(100, () -> {
            helper.assertValueEqual(machine.state(), SequencerBlockEntity.STATE_WORKING, "150 donnees : il demarre");
            helper.assertValueEqual(computer.dataStore().used(), 50L, "100 prises au depart");
        });
        helper.runAtTickTime(200, () -> helper.setBlock(FarmTestNetworks.CABLE, Blocks.AIR));
        helper.runAtTickTime(260, () -> {
            helper.assertValueEqual(machine.state(), SequencerBlockEntity.STATE_NETWORK, "reseau coupe");
            helper.assertTrue(machine.guiValue(PikoGuiValueIds.PROGRESS) > 0, "le cycle attend");
            helper.setBlock(FarmTestNetworks.CABLE, FarmTestNetworks.piko("data_cable"));
        });
        helper.runAtTickTime(800, () -> {
            helper.assertValueEqual(dnaIn(machine, SequencerBlockEntity.OUTPUT), iron(90), "le cycle a fini");
            helper.assertValueEqual(computer.dataStore().used(), 50L, "les donnees n'ont pas ete reprises");
            helper.succeed();
        });
    }

    /** Seul, le sequenceur ne fait rien : « Reseau necessaire ». */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void standaloneSequencerRefuses(GameTestHelper helper) {
        SequencerBlockEntity machine = sequencer(helper, ALONE, MachineTier.BASE, Operation.PURIFY, DnaVialItem.of(iron(85)), ItemStack.EMPTY);
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(machine.state(), SequencerBlockEntity.STATE_NETWORK, "reseau necessaire");
            helper.assertValueEqual(machine.guiValue(PikoGuiValueIds.PROGRESS), 0, "rien ne demarre");
            helper.succeed();
        });
    }
}

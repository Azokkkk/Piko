package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.chamber.FusionChamberBlockEntity;
import fr.pikofarm.machine.computer.ResearchComputerBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.research.ResearchTree;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les mutations dans la chambre : le cube de ChamberGameTests, son reseau a l'ouest qui connait la recherche moleculaire, et
 * un hasard choisi (qui reussit ou qui rate) pour que chaque test soit exact.
 */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MutationGameTests {
    static final ResourceLocation REINFORCED_IRON = PikoFarm.id("dna_mutation/reinforced_iron");
    static final ResourceLocation SYNTHETIC_DIAMOND = PikoFarm.id("dna_mutation/synthetic_diamond");
    /** La baie a modules va devant le controleur, sa seule face libre. */
    private static final BlockPos BAY = ChamberGameTests.CONTROLLER.north();

    private MutationGameTests() {}

    /** La chambre aux coeurs donnes, sur un reseau qui connait la recherche moleculaire, ses fioles modeles, 4 flacons, son energie pleine. */
    private static FusionChamberBlockEntity chamber(GameTestHelper helper, Block core, RandomSource random, ItemStack... vials) {
        FusionGameTests.network(helper, ResearchTree.MOLECULAR_RESEARCH);
        FusionChamberBlockEntity chamber = ChamberGameTests.build(helper, core);
        for (int i = 0; i < vials.length; i++) {
            chamber.items().setStackInSlot(FusionChamberBlockEntity.VIAL_0 + i, vials[i]);
        }
        chamber.items().setStackInSlot(FusionChamberBlockEntity.BOTTLE, new ItemStack(Items.GLASS_BOTTLE, 4));
        chamber.useRandom(random);
        helper.onEachTick(() -> chamber.getEnergy().setStored(chamber.getEnergy().getMaxEnergyStored()));
        return chamber;
    }

    private static int bottles(FusionChamberBlockEntity chamber) {
        return chamber.items().getStackInSlot(FusionChamberBlockEntity.BOTTLE).getCount();
    }

    private static Optional<Dna> output(FusionChamberBlockEntity chamber) {
        return DnaVialItem.dna(chamber.items().getStackInSlot(FusionChamberBlockEntity.OUTPUT));
    }

    private static ResearchComputerBlockEntity computer(GameTestHelper helper) {
        return (ResearchComputerBlockEntity) helper.getBlockEntity(FusionGameTests.NET_COMPUTER);
    }

    /** un ADN de fer parfait (95) dans une chambre de coeurs cosmiques (8 000 FE/t) donne l'ADN du fer renforce ; la fiole reste. */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void perfectIronMutatesIntoReinforcedIron(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = chamber(helper, FarmBlocks.COSMIC_MACHINE_CORE.get(), WasteGameTests.neverFails(),
                FusionGameTests.vial("iron", 95));
        helper.runAtTickTime(40, () -> helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_WORKING, "la mutation tourne"));
        helper.runAtTickTime(720, () -> {
            helper.assertValueEqual(output(chamber).map(Dna::resource).orElse(null), PikoFarm.id("reinforced_iron"), "l'ADN du fer renforce");
            helper.assertValueEqual(output(chamber).map(Dna::quality).orElse(-1), 95, "a la qualite de la fiole modele");
            helper.assertValueEqual(bottles(chamber), 3, "un flacon pris");
            helper.assertTrue(chamber.items().getStackInSlot(FusionChamberBlockEntity.WASTE).isEmpty(), "pas de dechet");
            helper.assertValueEqual(DnaVialItem.dna(chamber.items().getStackInSlot(FusionChamberBlockEntity.VIAL_0)).map(Dna::quality).orElse(-1),
                    95, "la fiole modele reste");
            helper.succeed();
        });
    }

    /** Review Focus 4 : des coeurs d'acier (4 000 FE/t) ne tiennent pas les 8 000 FE/t du fer renforce ; rien ne demarre, rien n'est pris. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void mutationNeedsPowerFromCores(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = chamber(helper, FarmBlocks.STEEL_MACHINE_CORE.get(), WasteGameTests.neverFails(),
                FusionGameTests.vial("iron", 95));
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_POWER, "puissance insuffisante");
            helper.assertValueEqual(chamber.fusionProgress(), 0, "le cycle n'avance pas");
            helper.assertValueEqual(bottles(chamber), 4, "rien n'est pris");
            helper.succeed();
        });
    }

    /** le diamant synthetique demande 2 modules de pression devant le controleur ; avec un seul, l'ecran le dit et rien ne demarre. */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void syntheticDiamondNeedsTwoPressureModules(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = chamber(helper, FarmBlocks.STEEL_MACHINE_CORE.get(), WasteGameTests.neverFails(),
                FusionGameTests.vial("coal", 80), FusionGameTests.vial("diamond", 70));
        chamber.items().setStackInSlot(FusionChamberBlockEntity.CATALYST, new ItemStack(FarmItems.CRYSTAL_CATALYST.get()));
        var bay = ModuleGameTests.bay(helper, BAY, Direction.NORTH, FarmItems.PRESSURE_MODULE.get());
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_MODULE, "un module de pression manque");
            helper.assertValueEqual(bottles(chamber), 4, "rien n'est pris");
            bay.items().insertItem(1, new ItemStack(FarmItems.PRESSURE_MODULE.get()), false);
        });
        helper.runAtTickTime(120, () -> helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_WORKING, "deux modules : elle tourne"));
        helper.runAtTickTime(800, () -> {
            helper.assertValueEqual(output(chamber).map(Dna::resource).orElse(null), PikoFarm.id("synthetic_diamond"), "l'ADN du diamant synthetique");
            helper.assertValueEqual(output(chamber).map(Dna::quality).orElse(-1), 70, "a la qualite de la plus basse");
            helper.assertValueEqual(chamber.items().getStackInSlot(FusionChamberBlockEntity.CATALYST).getDamageValue(), 1, "un usage du catalyseur");
            helper.succeed();
        });
    }

    /** un rate prend le flacon et sort une matiere instable dans la case des dechets ; les fioles restent ; plein, il ne repart pas. */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void failedMutationGivesUnstableMatter(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = chamber(helper, FarmBlocks.COSMIC_MACHINE_CORE.get(), WasteGameTests.alwaysZero(),
                FusionGameTests.vial("iron", 95));
        helper.runAtTickTime(720, () -> {
            helper.assertTrue(output(chamber).isEmpty(), "rien dans la sortie");
            ItemStack waste = chamber.items().getStackInSlot(FusionChamberBlockEntity.WASTE);
            helper.assertTrue(waste.is(FarmItems.UNSTABLE_MATTER.get()) && waste.getCount() == 1, "une matiere instable : " + waste);
            helper.assertValueEqual(bottles(chamber), 3, "le flacon est pris");
            helper.assertTrue(DnaVialItem.dna(chamber.items().getStackInSlot(FusionChamberBlockEntity.VIAL_0)).isPresent(), "la fiole modele reste");
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_WASTE_FULL, "la case des dechets pleine arrete la chambre");
            helper.assertTrue(computer(helper).diskState().mutations().isEmpty(), "un rate ne s'inscrit pas sur le disque");
            helper.succeed();
        });
    }

    /** une mutation reussie s'inscrit sur le disque du reseau. */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void mutationIsRecordedOnTheDisk(GameTestHelper helper) {
        chamber(helper, FarmBlocks.COSMIC_MACHINE_CORE.get(), WasteGameTests.neverFails(), FusionGameTests.vial("iron", 95));
        helper.runAtTickTime(720, () -> {
            helper.assertTrue(computer(helper).diskState().mutations().contains(REINFORCED_IRON),
                    "le disque connait la mutation : " + computer(helper).diskState().mutations());
            helper.succeed();
        });
    }

    /**
     * un joueur qui ouvre la chambre recoit les mutations du disque de son reseau ; une reussite est donnee aux joueurs a 16 blocs
     * du centre, pas aux autres. (Les faux joueurs ne sont pas dans le monde : on donne la recette a une liste choisie.)
     */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void nearbyPlayerLearnsTheMutation(GameTestHelper helper) {
        chamber(helper, FarmBlocks.COSMIC_MACHINE_CORE.get(), WasteGameTests.neverFails(), FusionGameTests.vial("iron", 95));
        helper.runAtTickTime(720, () -> {
            var reader = new FarmTestNetworks.MenuPlayer(helper.getLevel());
            helper.assertTrue(!reader.getRecipeBook().contains(REINFORCED_IRON), "un nouveau joueur ne la connait pas");
            helper.useBlock(ChamberGameTests.CONTROLLER, reader);
            helper.assertTrue(reader.getRecipeBook().contains(REINFORCED_IRON), "ouvrir la chambre l'apprend");
            RecipeHolder<?> recipe = helper.getLevel().getRecipeManager().byKey(REINFORCED_IRON).orElseThrow();
            BlockPos center = helper.absolutePos(ChamberGameTests.CENTER);
            var near = new FarmTestNetworks.MenuPlayer(helper.getLevel());
            near.moveTo(Vec3.atCenterOf(center.east(10)));
            var far = new FarmTestNetworks.MenuPlayer(helper.getLevel());
            far.moveTo(Vec3.atCenterOf(center.east(20)));
            helper.assertValueEqual(FusionChamberBlockEntity.teach(recipe, center, List.of(near, far)), 1, "un seul joueur l'apprend");
            helper.assertTrue(near.getRecipeBook().contains(REINFORCED_IRON), "a 10 blocs, il l'apprend");
            helper.assertTrue(!far.getRecipeBook().contains(REINFORCED_IRON), "a 20 blocs, non");
            helper.succeed();
        });
    }
    /** un ADN de charbon Q 80, deux modules de pression et des coeurs stellaires (16 000 FE/t) donnent l'ADN du nanocarbone. */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void coalMutatesIntoNanocarbon(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = chamber(helper, FarmBlocks.STELLAR_MACHINE_CORE.get(), WasteGameTests.neverFails(),
                FusionGameTests.vial("coal", 80));
        ModuleGameTests.bay(helper, BAY, Direction.NORTH, FarmItems.PRESSURE_MODULE.get(), FarmItems.PRESSURE_MODULE.get());
        helper.runAtTickTime(60, () -> helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_WORKING, "la mutation tourne"));
        helper.runAtTickTime(760, () -> {
            helper.assertValueEqual(output(chamber).map(Dna::resource).orElse(null), PikoFarm.id("nanocarbon"), "l'ADN du nanocarbone");
            helper.assertValueEqual(output(chamber).map(Dna::quality).orElse(-1), 80, "a la qualite de la fiole");
            helper.succeed();
        });
    }

    /** la « pression extreme » du nanocarbone : des coeurs cosmiques (8 000 FE/t) ne tiennent pas ses 16 000 FE/t. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void nanocarbonNeedsStellarPower(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = chamber(helper, FarmBlocks.COSMIC_MACHINE_CORE.get(), WasteGameTests.neverFails(),
                FusionGameTests.vial("coal", 80));
        ModuleGameTests.bay(helper, BAY, Direction.NORTH, FarmItems.PRESSURE_MODULE.get(), FarmItems.PRESSURE_MODULE.get());
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_POWER, "puissance insuffisante");
            helper.assertValueEqual(bottles(chamber), 4, "rien n'est pris");
            helper.succeed();
        });
    }

    /** cuivre et nanocarbone font le supraconducteur, au catalyseur cryogenique ; sans lui, l'ecran le dit et rien ne demarre. */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void superconductorNeedsCryogenicCatalyst(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = chamber(helper, FarmBlocks.COSMIC_MACHINE_CORE.get(), WasteGameTests.neverFails(),
                FusionGameTests.vial("copper", 70), FusionGameTests.vial("nanocarbon", 60));
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_NO_CATALYST, "le catalyseur cryogenique manque");
            chamber.items().setStackInSlot(FusionChamberBlockEntity.CATALYST, new ItemStack(FarmItems.CRYOGENIC_CATALYST.get()));
        });
        helper.runAtTickTime(100, () -> helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_WORKING, "avec lui, elle tourne"));
        helper.runAtTickTime(800, () -> {
            helper.assertValueEqual(output(chamber).map(Dna::resource).orElse(null), PikoFarm.id("superconductor"), "l'ADN du supraconducteur");
            helper.assertValueEqual(output(chamber).map(Dna::quality).orElse(-1), 60, "a la qualite de la plus basse");
            helper.succeed();
        });
    }

    /** astralite et supraconducteur, au catalyseur stellaire et a 16 000 FE/t, font l'alliage quantique. */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void quantumAlloyFromAstraliteAndSuperconductor(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = chamber(helper, FarmBlocks.STELLAR_MACHINE_CORE.get(), WasteGameTests.neverFails(),
                FusionGameTests.vial("astralite", 65), FusionGameTests.vial("superconductor", 60));
        chamber.items().setStackInSlot(FusionChamberBlockEntity.CATALYST, new ItemStack(FarmItems.STELLAR_CATALYST.get()));
        helper.runAtTickTime(60, () -> helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_WORKING, "la mutation tourne"));
        helper.runAtTickTime(760, () -> {
            helper.assertValueEqual(output(chamber).map(Dna::resource).orElse(null), PikoFarm.id("quantum_alloy"), "l'ADN de l'alliage quantique");
            helper.succeed();
        });
    }

    /** quartz, amethyste et diamant, au catalyseur cristallin, font le cristal synthetique. */
    @GameTest(template = "empty5", timeoutTicks = 900)
    public static void syntheticCrystalFromThreeGems(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = chamber(helper, FarmBlocks.COSMIC_MACHINE_CORE.get(), WasteGameTests.neverFails(),
                FusionGameTests.vial("quartz", 65), FusionGameTests.vial("amethyst", 65), FusionGameTests.vial("diamond", 65));
        chamber.items().setStackInSlot(FusionChamberBlockEntity.CATALYST, new ItemStack(FarmItems.CRYSTAL_CATALYST.get()));
        helper.runAtTickTime(60, () -> helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_WORKING, "la mutation tourne"));
        helper.runAtTickTime(760, () -> {
            helper.assertValueEqual(output(chamber).map(Dna::resource).orElse(null), PikoFarm.id("synthetic_crystal"), "l'ADN du cristal synthetique");
            helper.succeed();
        });
    }
}

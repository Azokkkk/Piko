package fr.pikofarm.test;

import static fr.pikofarm.research.ResearchTree.ADVANCED_MATTER;

import fr.piko.api.machine.PoweredBlockEntity;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.chamber.DnaFusionRecipe;
import fr.pikofarm.machine.chamber.FusionChamberBlockEntity;
import fr.pikofarm.machine.chamber.FusionChamberMenu;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmRecipes;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les fusions d'ADN dans la chambre : le cube de ChamberGameTests, son reseau a l'ouest, contre la coque. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FusionGameTests {
    /** Le reseau touche la coque a l'ouest : l'ordinateur central contre un coeur, le cable contre la vitre ouest, l'ordinateur de recherche dessus. */
    static final BlockPos NET_CONTROLLER = new BlockPos(0, 1, 2);
    static final BlockPos NET_CABLE = new BlockPos(0, 2, 2);
    static final BlockPos NET_COMPUTER = new BlockPos(0, 3, 2);
    static final ResourceLocation QUALITY_FUSION = PikoFarm.id("test/quality_fusion");
    static final ResourceLocation ABSENT_FUSION = PikoFarm.id("test/absent_fusion");

    private FusionGameTests() {}

    /** Le reseau de la chambre et un ordinateur dont le disque connait le rang II et les recherches donnees. */
    static void network(GameTestHelper helper, String... more) {
        helper.setBlock(NET_CONTROLLER, FarmTestNetworks.piko("storage_controller"));
        helper.setBlock(NET_CABLE, FarmTestNetworks.piko("data_cable"));
        PoweredBlockEntity controller = (PoweredBlockEntity) helper.getBlockEntity(NET_CONTROLLER);
        controller.getEnergy().setStored(controller.getEnergy().getMaxEnergyStored());
        ResearchGameTests.computer(helper, NET_COMPUTER, ResearchGameTests.disk(RankThreeGameTests.withRankTwo(more)), 0);
    }

    static ItemStack vial(String resource, int quality) {
        return DnaVialItem.of(new Dna(PikoFarm.id(resource), quality));
    }

    /** La chambre de coeurs de cuivre, ses fioles modeles, 4 flacons, son energie pleine a chaque tick. */
    static FusionChamberBlockEntity chamber(GameTestHelper helper, ItemStack... vials) {
        FusionChamberBlockEntity chamber = ChamberGameTests.build(helper, FarmBlocks.COPPER_MACHINE_CORE.get());
        for (int i = 0; i < vials.length; i++) {
            chamber.items().setStackInSlot(FusionChamberBlockEntity.VIAL_0 + i, vials[i]);
        }
        chamber.items().setStackInSlot(FusionChamberBlockEntity.BOTTLE, new ItemStack(Items.GLASS_BOTTLE, 4));
        helper.onEachTick(() -> chamber.getEnergy().setStored(chamber.getEnergy().getMaxEnergyStored()));
        return chamber;
    }

    private static int bottles(FusionChamberBlockEntity chamber) {
        return chamber.items().getStackInSlot(FusionChamberBlockEntity.BOTTLE).getCount();
    }

    private static Optional<Dna> output(FusionChamberBlockEntity chamber) {
        return DnaVialItem.dna(chamber.items().getStackInSlot(FusionChamberBlockEntity.OUTPUT));
    }

    /**
     * Les fusions d'essai, en memoire (l'addon n'a pas de pack de donnees de test) : or (qualite 90 au moins) et charbon donnent de
     * l'acier ; fer et or donnent une ressource absente du pack. Ajoutees une fois, jamais retirees : aucun autre test ne pose ces fioles.
     */
    static void testRecipes(GameTestHelper helper) {
        RecipeManager manager = helper.getLevel().getRecipeManager();
        if (manager.byKey(QUALITY_FUSION).isPresent()) {
            return;
        }
        List<RecipeHolder<?>> all = new ArrayList<>(manager.getRecipes());
        all.add(new RecipeHolder<>(QUALITY_FUSION, new DnaFusionRecipe(List.of(new DnaFusionRecipe.DnaInput(PikoFarm.id("gold"), 90),
                new DnaFusionRecipe.DnaInput(PikoFarm.id("coal"), 0)), PikoFarm.id("steel"), Optional.empty(), DnaFusionRecipe.ENERGY,
                DnaFusionRecipe.TICKS)));
        all.add(new RecipeHolder<>(ABSENT_FUSION, new DnaFusionRecipe(List.of(new DnaFusionRecipe.DnaInput(PikoFarm.id("iron"), 0),
                new DnaFusionRecipe.DnaInput(PikoFarm.id("gold"), 0)), PikoFarm.id("absent_resource"), Optional.empty(), DnaFusionRecipe.ENERGY,
                DnaFusionRecipe.TICKS)));
        manager.replaceRecipes(all);
    }

    /** fer Q 80 et charbon Q 70, sur un reseau qui a la matiere avancee, donnent une fiole d'acier Q 70 fusionne ; 1 flacon pris, les fioles gardees. */
    @GameTest(template = "empty5", timeoutTicks = 800)
    public static void ironAndCoalFuseIntoSteel(GameTestHelper helper) {
        network(helper, ADVANCED_MATTER);
        FusionChamberBlockEntity chamber = chamber(helper, vial("iron", 80), vial("coal", 70));
        helper.runAtTickTime(40, () -> helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_WORKING, "la fusion tourne"));
        helper.runAtTickTime(700, () -> {
            Dna steel = output(chamber).orElse(null);
            helper.assertTrue(steel != null && steel.resource().equals(PikoFarm.id("steel")) && steel.quality() == 70 && steel.fused(),
                    "une fiole d'acier Q 70 fusionne : " + steel);
            helper.assertValueEqual(bottles(chamber), 3, "un flacon pris");
            helper.assertValueEqual(DnaVialItem.dna(chamber.items().getStackInSlot(FusionChamberBlockEntity.VIAL_0)).map(Dna::quality).orElse(0), 80,
                    "la fiole de fer reste");
            helper.assertValueEqual(DnaVialItem.dna(chamber.items().getStackInSlot(FusionChamberBlockEntity.VIAL_1)).map(Dna::quality).orElse(0), 70,
                    "la fiole de charbon reste");
            helper.succeed();
        });
    }

    /** sans la matiere avancee sur le reseau, rien ne demarre et rien n'est pris. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void fusionNeedsAdvancedMatter(GameTestHelper helper) {
        network(helper);
        FusionChamberBlockEntity chamber = chamber(helper, vial("iron", 80), vial("coal", 70));
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_RESEARCH, "recherche necessaire");
            helper.assertValueEqual(bottles(chamber), 4, "rien n'est pris");
            helper.succeed();
        });
    }

    /** Review Focus 4 : une fiole sous la qualite minimale de la fusion ; rien ne demarre, l'ecran le dit ; a la bonne qualite, elle tourne. */
    @GameTest(template = "empty5", timeoutTicks = 140)
    public static void fusionNeedsQuality(GameTestHelper helper) {
        testRecipes(helper);
        network(helper, ADVANCED_MATTER);
        FusionChamberBlockEntity chamber = chamber(helper, vial("gold", 80), vial("coal", 80));
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_QUALITY, "qualite trop basse");
            helper.assertValueEqual(chamber.fusionProgress(), 0, "rien ne demarre");
            helper.assertValueEqual(bottles(chamber), 4, "rien n'est pris");
            chamber.items().setStackInSlot(FusionChamberBlockEntity.VIAL_0, vial("gold", 95));
        });
        helper.runAtTickTime(100, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_WORKING, "a 95, la fusion tourne");
            helper.succeed();
        });
    }

    /** le jeu de fioles doit etre exactement celui de la recette ; une fiole de trop ne donne aucune fusion. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void extraVialMatchesNothing(GameTestHelper helper) {
        network(helper, ADVANCED_MATTER);
        FusionChamberBlockEntity chamber = chamber(helper, vial("iron", 80), vial("coal", 70), vial("gold", 50));
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_NO_RECIPE, "aucune fusion");
            helper.assertValueEqual(bottles(chamber), 4, "rien n'est pris");
            helper.succeed();
        });
    }

    /** Review Focus 1 : un coeur casse pendant le cycle defait la chambre ; le cycle attend sans rien prendre, garde sa progression et repart. */
    @GameTest(template = "empty5", timeoutTicks = 1000)
    public static void brokenCorePausesTheFusion(GameTestHelper helper) {
        network(helper, ADVANCED_MATTER);
        FusionChamberBlockEntity chamber = chamber(helper, vial("iron", 80), vial("coal", 70));
        BlockPos core = new BlockPos(1, 1, 1);
        int[] kept = new int[1];
        helper.runAtTickTime(300, () -> {
            helper.assertTrue(chamber.fusionProgress() > 200, "le cycle avance : " + chamber.fusionProgress());
            helper.setBlock(core, Blocks.AIR);
        });
        helper.runAtTickTime(330, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_UNFORMED, "la chambre est defaite");
            kept[0] = chamber.fusionProgress();
            helper.assertTrue(kept[0] > 200, "la progression est gardee : " + kept[0]);
        });
        helper.runAtTickTime(380, () -> {
            helper.assertValueEqual(chamber.fusionProgress(), kept[0], "le cycle attend");
            helper.assertValueEqual(bottles(chamber), 4, "rien n'est pris");
            helper.assertTrue(output(chamber).isEmpty(), "rien ne sort");
            helper.setBlock(core, FarmBlocks.COPPER_MACHINE_CORE.get());
        });
        helper.runAtTickTime(900, () -> {
            helper.assertTrue(output(chamber).map(d -> d.resource().equals(PikoFarm.id("steel"))).orElse(false), "le cycle a repris et fini");
            helper.assertValueEqual(bottles(chamber), 3, "un seul flacon pris");
            helper.succeed();
        });
    }

    /** Review Focus 3 : une fusion vers une ressource absente du pack est inactive ; elle ne se fait jamais. */
    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void fusionWithoutProductIsInactive(GameTestHelper helper) {
        testRecipes(helper);
        RecipeManager manager = helper.getLevel().getRecipeManager();
        helper.assertFalse(((DnaFusionRecipe) manager.byKey(ABSENT_FUSION).orElseThrow().value()).active(), "la fusion d'essai est inactive");
        helper.assertTrue(manager.getAllRecipesFor(FarmRecipes.DNA_FUSION_TYPE.get()).stream()
                .filter(h -> h.id().equals(PikoFarm.id("dna_fusion/steel"))).allMatch(h -> h.value().active()), "la fusion de l'acier est active");
        network(helper, ADVANCED_MATTER);
        FusionChamberBlockEntity chamber = chamber(helper, vial("iron", 80), vial("gold", 80));
        helper.runAtTickTime(60, () -> {
            helper.assertValueEqual(chamber.state(), FusionChamberBlockEntity.STATE_NO_RECIPE, "aucune fusion active");
            helper.assertValueEqual(bottles(chamber), 4, "rien n'est pris");
            helper.succeed();
        });
    }

    /** par la coque, une tremie remplit les flacons et une autre vide la sortie ; l'energie s'y branche aussi. Defaite, la coque ne donne rien. */
    @GameTest(template = "empty5", timeoutTicks = 120)
    public static void chamberIsAutomatable(GameTestHelper helper) {
        FusionChamberBlockEntity chamber = ChamberGameTests.build(helper, FarmBlocks.COPPER_MACHINE_CORE.get());
        BlockPos above = new BlockPos(2, 4, 2), below = new BlockPos(2, 0, 2);
        helper.setBlock(above, Blocks.HOPPER);
        helper.setBlock(below, Blocks.HOPPER);
        ((HopperBlockEntity) helper.getBlockEntity(above)).setItem(0, new ItemStack(Items.GLASS_BOTTLE, 4));
        helper.runAtTickTime(5, () -> chamber.items().setStackInSlot(FusionChamberBlockEntity.OUTPUT, vial("steel", 70)));
        helper.runAtTickTime(80, () -> {
            helper.assertValueEqual(bottles(chamber), 4, "la tremie du dessus a verse les flacons");
            HopperBlockEntity hopper = (HopperBlockEntity) helper.getBlockEntity(below);
            helper.assertTrue(DnaVialItem.dna(hopper.getItem(0)).isPresent(), "la tremie du dessous a pris la fiole");
            var energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(new BlockPos(3, 3, 3)), null);
            helper.assertTrue(energy != null && energy.getMaxEnergyStored() == chamber.getEnergy().getMaxEnergyStored(), "l'energie par un coeur");
            helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR);
            chamber.validate();
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(new BlockPos(3, 3, 3)), null) == null,
                    "defaite, la coque ne donne rien");
            helper.succeed();
        });
    }

    /** Un clic droit sur un coeur ou une vitre d'une chambre formee ouvre l'ecran du controleur. */
    @GameTest(template = "empty5", timeoutTicks = 60)
    public static void shellOpensTheController(GameTestHelper helper) {
        ChamberGameTests.build(helper, FarmBlocks.COPPER_MACHINE_CORE.get());
        helper.runAtTickTime(25, () -> {
            var player = new FarmTestNetworks.MenuPlayer(helper.getLevel());
            helper.useBlock(new BlockPos(3, 3, 3), player);
            helper.assertTrue(player.containerMenu instanceof FusionChamberMenu, "l'ecran de la chambre s'ouvre : " + player.containerMenu);
            helper.succeed();
        });
    }
}

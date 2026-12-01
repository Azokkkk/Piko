package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.compat.jei.FarmJeiDisplays;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.SynthesisMath;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.machine.fabricator.PikoFabricatorBlockEntity;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.machine.chamber.ChamberRecipe;
import fr.pikofarm.registry.FarmRecipes;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les pages JEI se construisent sans JEI, depuis le catalogue : une analyse et une synthese par matiere copiable. */
@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public class JeiDisplayGameTests {
    @GameTest(template = "empty")
    public static void jeiPagesCoverEveryMaterial(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        List<FarmJeiDisplays.Analysis> analyses = FarmJeiDisplays.analyses(catalog);
        List<FarmJeiDisplays.Synthesis> syntheses = FarmJeiDisplays.syntheses(catalog);
        helper.assertTrue(!catalog.ids().isEmpty(), "le catalogue est charge");
        // le rang IV n'a pas de page au synthetiseur : seul le fabricateur Piko le synthetise
        long belowFour = catalog.ids().stream().filter(id -> catalog.definition(id).orElseThrow().rank() < 4).count();
        helper.assertValueEqual((long) syntheses.size(), belowFour, "une synthese par matiere des rangs I a III");
        FarmJeiDisplays.Analysis iron = analyses.stream().filter(a -> a.id().equals(PikoFarm.id("iron"))).findFirst().orElseThrow();
        helper.assertTrue(iron.inputs().stream().anyMatch(s -> s.is(Items.RAW_IRON)), "le fer brut s'analyse");
        helper.assertValueEqual(iron.inputs().getFirst().getCount(), 8, "8 objets au rang I");
        helper.assertValueEqual(DnaVialItem.dna(iron.vial()).orElseThrow().resource(), PikoFarm.id("iron"), "la fiole porte l'ADN du fer");
        FarmJeiDisplays.Synthesis ironMade = syntheses.stream().filter(s -> s.id().equals(PikoFarm.id("iron"))).findFirst().orElseThrow();
        helper.assertTrue(ironMade.product().is(Items.IRON_INGOT), "le fer donne un lingot");
        helper.assertTrue(ironMade.matter().is(FarmItems.RAW_MATTER.get()), "la matiere brute");
        helper.assertTrue(ironMade.catalyst().is(FarmItems.CARBON_CATALYST.get()), "le catalyseur de carbone");
        helper.assertValueEqual(ironMade.ticks(), SynthesisMath.ticks(95, 1.0), "la duree de base");
        helper.succeed();
    }

    /** le generateur et le recycleur sont les machines de leurs pages ; le sequenceur a sa page d'information. */
    @GameTest(template = "empty")
    public static void jeiShowsGeneratorAndRecycler(GameTestHelper helper) {
        var catalysts = FarmJeiDisplays.catalysts();
        helper.assertValueEqual(catalysts.get(PikoFarm.id("catalyst_generating")), fr.pikofarm.registry.FarmBlocks.CATALYST_GENERATOR.get(),
                "le generateur sur sa page");
        helper.assertValueEqual(catalysts.get(PikoFarm.id("recycling")), fr.pikofarm.registry.FarmBlocks.RECYCLER.get(),
                "le recycleur sur sa page");
        helper.assertTrue(fr.pikofarm.registry.FarmRecipes.CATALYST_GENERATING.get().page().isPresent()
                && fr.pikofarm.registry.FarmRecipes.RECYCLING.get().page().isPresent(), "les deux genres ont leur page chez Piko");
        var infos = FarmJeiDisplays.infos();
        for (var item : List.of(fr.pikofarm.registry.FarmBlocks.SEQUENCER.get().asItem(), FarmItems.DNA_WASTE.get(),
                FarmItems.MATTER_WASTE.get(), FarmItems.UNSTABLE_MATTER.get(), FarmItems.CRYSTAL_CATALYST.get())) {
            String key = infos.get(item);
            helper.assertTrue(key != null && net.minecraft.locale.Language.getInstance().has(key), "information JEI de " + item + " : " + key);
        }
        helper.succeed();
    }

    /** la page des fusions montre les fusions dont toutes les ressources sont au pack : l'electrum seulement avec l'argent. */
    @GameTest(template = "empty")
    public static void fusionDisplaysListActiveFusions(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        var manager = helper.getLevel().getRecipeManager();
        List<FarmJeiDisplays.Fusion> fusions = FarmJeiDisplays.fusions(manager, catalog);
        Set<ResourceLocation> ids = fusions.stream().map(FarmJeiDisplays.Fusion::id).collect(Collectors.toSet());
        Set<ResourceLocation> expected = manager.getAllRecipesFor(FarmRecipes.DNA_FUSION_TYPE.get()).stream()
                .filter(h -> complete(h.value(), catalog)).map(h -> h.id()).collect(Collectors.toSet());
        helper.assertValueEqual(ids, expected, "les fusions completes, et elles seules");
        helper.assertTrue(ids.contains(PikoFarm.id("dna_fusion/steel")), "l'acier (fer + charbon) est toujours la");
        boolean silver = catalog.definition(PikoFarm.id("silver")).isPresent() && catalog.definition(PikoFarm.id("electrum")).isPresent();
        helper.assertValueEqual(ids.contains(PikoFarm.id("dna_fusion/electrum")), silver, "l'electrum seulement avec l'argent");
        helper.assertTrue(fusions.size() <= 7, "au plus les 7 fusions de la spec : " + ids);
        FarmJeiDisplays.Fusion steel = fusions.stream().filter(f -> f.id().equals(PikoFarm.id("dna_fusion/steel"))).findFirst().orElseThrow();
        helper.assertValueEqual(steel.inputs().stream().map(v -> DnaVialItem.dna(v).map(Dna::resource).orElse(null)).collect(Collectors.toSet()),
                Set.of(PikoFarm.id("iron"), PikoFarm.id("coal")), "fer et charbon");
        helper.assertValueEqual(DnaVialItem.dna(steel.result()).map(Dna::resource).orElse(null), PikoFarm.id("steel"), "donne l'acier");
        helper.assertTrue(DnaVialItem.dna(steel.result()).map(Dna::fused).orElse(false), "un ADN fusionne");
        helper.assertTrue(steel.energy() > 0 && steel.ticks() > 0, "son energie et sa duree");
        helper.succeed();
    }

    private static boolean complete(ChamberRecipe recipe, ResourceCatalog catalog) {
        return catalog.definition(recipe.result()).isPresent()
                && recipe.inputs().stream().allMatch(input -> catalog.definition(input.resource()).isPresent());
    }

    /** une mutation que le joueur n'a pas reussie n'a ni entree, ni catalyseur, ni module, ni chance lisibles ; apprise, tout se lit. */
    @GameTest(template = "empty")
    public static void unknownMutationIsHidden(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        FarmJeiDisplays.Mutation diamond = FarmJeiDisplays.mutations(manager, ResourceCatalog.get()).stream()
                .filter(m -> m.id().equals(MutationGameTests.SYNTHETIC_DIAMOND)).findFirst().orElseThrow();
        helper.assertValueEqual(diamond.inputs().size(), 2, "charbon et diamant");
        helper.assertTrue(diamond.catalyst().is(FarmItems.CRYSTAL_CATALYST.get()), "le catalyseur cristallin");
        helper.assertTrue(diamond.modules().size() == 1 && diamond.modules().getFirst().is(FarmItems.PRESSURE_MODULE.get())
                && diamond.modules().getFirst().getCount() == 2, "deux modules de pression : " + diamond.modules());
        helper.assertValueEqual(diamond.chance(), 50, "50 %");
        var reader = new FarmTestNetworks.MenuPlayer(helper.getLevel());
        FarmJeiDisplays.Mutation hidden = FarmJeiDisplays.seenBy(diamond, reader.getRecipeBook());
        helper.assertTrue(!hidden.known() && hidden.inputs().isEmpty() && hidden.catalyst().isEmpty() && hidden.modules().isEmpty()
                && hidden.chance() < 0 && hidden.energy() == 0, "inconnue : rien de lisible");
        helper.assertValueEqual(DnaVialItem.dna(hidden.result()).map(Dna::resource).orElse(null), PikoFarm.id("synthetic_diamond"),
                "le resultat reste visible, pour donner envie");
        reader.awardRecipes(List.of(manager.byKey(MutationGameTests.SYNTHETIC_DIAMOND).orElseThrow()));
        helper.assertTrue(FarmJeiDisplays.seenBy(diamond, reader.getRecipeBook()) == diamond, "apprise : la page entiere");
        helper.succeed();
    }

    /**
     * la page du fabricateur montre la synthese de chaque matiere du rang IV (fiole, matiere, catalyseur quantique ; l'alliage
     * quantique au stellaire, l'amorce) et l'ADN de Pikoium (trois fioles et un flacon, 1 000 000 FE en 20 ticks) ; le synthetiseur n'en
     * montre aucune. Les machines et objets ont leur fiche, et les mutations du rang IV leur page.
     */
    @GameTest(template = "empty")
    public static void fabricatorPagesListRankFour(GameTestHelper helper) {
        ResourceCatalog catalog = ResourceCatalog.get();
        Set<ResourceLocation> rankFour = catalog.ids().stream().filter(id -> catalog.definition(id).orElseThrow().rank() == 4)
                .collect(Collectors.toSet());
        helper.assertValueEqual(rankFour, Set.of(PikoFarm.id("synthetic_crystal"), PikoFarm.id("nanocarbon"), PikoFarm.id("superconductor"),
                PikoFarm.id("quantum_alloy"), PikoFarm.id("pikoium")), "les cinq matieres du rang IV");
        List<FarmJeiDisplays.Fabrication> pages = FarmJeiDisplays.fabrications(catalog);
        helper.assertValueEqual(pages.stream().filter(p -> !p.pikoium()).map(FarmJeiDisplays.Fabrication::id).collect(Collectors.toSet()),
                rankFour, "une synthese par matiere du rang IV");
        FarmJeiDisplays.Fabrication nanocarbon = page(pages, "nanocarbon");
        helper.assertTrue(nanocarbon.result().is(FarmItems.NANOCARBON.get()), "le nanocarbone");
        helper.assertTrue(nanocarbon.consumed().is(FarmItems.RAW_MATTER.get()) && nanocarbon.consumed().getCount() == 6, "6 matieres");
        helper.assertTrue(nanocarbon.catalyst().is(FarmItems.QUANTUM_CATALYST.get()), "le catalyseur quantique");
        helper.assertValueEqual(nanocarbon.vials().stream().map(v -> DnaVialItem.dna(v).map(Dna::resource).orElse(null)).toList(),
                List.of(PikoFarm.id("nanocarbon")), "la fiole du nanocarbone");
        helper.assertValueEqual(nanocarbon.ticks(), PikoFabricatorBlockEntity.SYNTHESIS_TICKS, "400 ticks");
        helper.assertValueEqual(nanocarbon.energyPerTick(), PikoFabricatorBlockEntity.ENERGY_PER_TICK, "50 000 FE/t");
        helper.assertTrue(page(pages, "quantum_alloy").catalyst().is(FarmItems.STELLAR_CATALYST.get()), "l'alliage quantique au stellaire");
        helper.assertTrue(page(pages, "pikoium").result().is(FarmItems.PIKOIUM_INGOT.get()), "la fiole de Pikoium donne le lingot");
        FarmJeiDisplays.Fabrication pikoium = pages.stream().filter(FarmJeiDisplays.Fabrication::pikoium).findFirst().orElseThrow();
        helper.assertValueEqual(pikoium.vials().stream().map(v -> DnaVialItem.dna(v).map(Dna::resource).orElse(null)).collect(Collectors.toSet()),
                PikoFabricatorBlockEntity.PIKOIUM_PARTS, "alliage quantique, netherite, cristal synthetique");
        helper.assertTrue(pikoium.consumed().is(Items.GLASS_BOTTLE) && pikoium.catalyst().isEmpty(), "un flacon, sans catalyseur");
        helper.assertValueEqual(DnaVialItem.dna(pikoium.result()).map(Dna::resource).orElse(null), PikoFabricatorBlockEntity.PIKOIUM,
                "une fiole d'ADN de Pikoium");
        helper.assertValueEqual(pikoium.ticks() * pikoium.energyPerTick(), 1_000_000, "1 000 000 FE");
        helper.assertTrue(FarmJeiDisplays.syntheses(catalog).stream().noneMatch(s -> s.rank() >= 4), "le synthetiseur sans le rang IV");
        var infos = FarmJeiDisplays.infos();
        for (var item : List.of(FarmBlocks.PIKO_FABRICATOR.get().asItem(), FarmBlocks.UNIVERSAL_FACTORY.get().asItem(),
                FarmBlocks.UNIVERSAL_FACTORY_CASING.get().asItem(), FarmBlocks.REACTOR_STABILIZER.get().asItem(),
                FarmBlocks.COOLED_REACTOR_STABILIZER.get().asItem(), FarmItems.CRYOGENIC_CATALYST.get(), FarmItems.QUANTUM_CATALYST.get(),
                FarmItems.PIKOIUM_CELL.get(), FarmItems.PIKOIUM_INGOT.get(), FarmItems.SYNTHETIC_CRYSTAL.get(), FarmItems.NANOCARBON.get(),
                FarmItems.SUPERCONDUCTOR_INGOT.get(), FarmItems.QUANTUM_ALLOY_INGOT.get())) {
            String key = infos.get(item);
            helper.assertTrue(key != null && net.minecraft.locale.Language.getInstance().has(key), "information JEI de " + item + " : " + key);
        }
        Set<ResourceLocation> mutations = FarmJeiDisplays.mutations(helper.getLevel().getRecipeManager(), catalog).stream()
                .map(FarmJeiDisplays.Mutation::id).collect(Collectors.toSet());
        for (String name : List.of("nanocarbon", "synthetic_crystal", "superconductor", "quantum_alloy")) {
            helper.assertTrue(mutations.contains(PikoFarm.id("dna_mutation/" + name)), "la mutation du rang IV : " + name);
        }
        helper.succeed();
    }

    private static FarmJeiDisplays.Fabrication page(List<FarmJeiDisplays.Fabrication> pages, String resource) {
        return pages.stream().filter(p -> !p.pikoium() && p.id().equals(PikoFarm.id(resource))).findFirst().orElseThrow();
    }
}

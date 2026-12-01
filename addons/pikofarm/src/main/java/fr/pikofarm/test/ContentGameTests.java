package fr.pikofarm.test;

import fr.piko.api.PikoRegistries;
import fr.piko.api.advancement.PikoAdvancements;
import fr.piko.api.codex.CodexChapter;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaDiskContents;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmComponents;
import fr.pikofarm.registry.FarmItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.locale.Language;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public class ContentGameTests {
    private static boolean hasRecipe(MinecraftServer server, Item item) {
        for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
            if (recipe.value().getResultItem(server.registryAccess()).is(item)) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = "empty")
    public static void everyBlockHasARecipeAndLoot(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<String> faults = new ArrayList<>();
        for (Block block : FarmBlocks.all()) {
            ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
            if (!hasRecipe(server, block.asItem())) {
                faults.add("recette " + id);
            }
            LootTable table = server.reloadableRegistries().getLootTable(block.getLootTable());
            if (table == LootTable.EMPTY) {
                faults.add("butin " + id);
            }
        }
        List<Item> items = new ArrayList<>(List.of(FarmItems.DNA_DISK_64.get(), FarmItems.DNA_DISK_256.get(), FarmItems.DNA_DISK_1024.get(),
                FarmItems.DNA_DISK_4096.get(), FarmItems.RESEARCH_DISK.get(), FarmItems.CARBON_CATALYST.get(), FarmItems.RAW_MATTER.get()));
        // avec Mekanism, Piko broie le charbon en poudre de Mekanism : la poudre de carbone n'a plus de recette (CatalystGameTests)
        if (!ModList.get().isLoaded("mekanism")) {
            items.add(FarmItems.CARBON_DUST.get());
        }
        for (Item item : items) {
            if (!hasRecipe(server, item)) {
                faults.add("recette " + BuiltInRegistries.ITEM.getKey(item));
            }
        }
        helper.assertTrue(faults.isEmpty(), "manque : " + faults);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void diskUpgradeKeepsItsDna(GameTestHelper helper) {
        ItemStack disk = new ItemStack(FarmItems.DNA_DISK_64.get());
        DnaDiskContents contents = DnaDiskContents.EMPTY.with(new Dna(PikoFarm.id("iron"), 70));
        disk.set(FarmComponents.DNA_DISK.get(), contents);
        Item circuit = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("piko", "basic_circuit"));
        List<ItemStack> grid = new ArrayList<>(List.of(disk, new ItemStack(circuit), new ItemStack(circuit), new ItemStack(circuit),
                new ItemStack(circuit)));
        while (grid.size() < 9) {
            grid.add(ItemStack.EMPTY);
        }
        CraftingInput input = CraftingInput.of(3, 3, grid);
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "la recette du disque 256 existe");
        ItemStack result = recipe.get().value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(result.is(FarmItems.DNA_DISK_256.get()), "un disque 256 : " + result);
        helper.assertTrue(contents.equals(result.get(FarmComponents.DNA_DISK.get())), "les signatures suivent");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void codexChapterIsRegistered(GameTestHelper helper) {
        CodexChapter chapter = PikoRegistries.CODEX_CHAPTERS.get(PikoFarm.id("laboratory"));
        helper.assertTrue(chapter != null, "chapitre pikofarm:laboratory absent");
        helper.assertTrue(chapter.act() == 2 && chapter.order() == 75, "acte 2, ordre 75 : " + chapter);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void advancementIsAwardedByCode(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        for (ResourceLocation id : List.of(FarmAdvancements.FIRST_DNA, FarmAdvancements.DNA_SERVER, FarmAdvancements.FIRST_RESEARCH,
                FarmAdvancements.FIRST_SYNTHESIS, FarmAdvancements.NETWORK_SYNTHESIS)) {
            var holder = server.getAdvancements().get(id);
            helper.assertTrue(holder != null, "progres absent : " + id);
            helper.assertTrue(holder.value().parent().isPresent(), "sans parent : " + id);
        }
        // l'arbre de l'addon s'accroche a la racine de Piko par son premier progres
        helper.assertTrue(server.getAdvancements().get(FarmAdvancements.FIRST_DNA).value().parent().map(PikoAdvancements.ROOT::equals)
                .orElse(false), "first_dna sous piko:piko");
        ServerPlayer player = new TestPlayer(helper.getLevel());
        PikoAdvancements.award(player, FarmAdvancements.FIRST_DNA);
        helper.assertTrue(PikoAdvancements.has(player, FarmAdvancements.FIRST_DNA), "first_dna accorde");
        helper.succeed();
    }

    /** Un joueur du serveur jamais connecte : NeoForge n'accorde aucun progres a ses faux joueurs. */
    private static final class TestPlayer extends ServerPlayer {
        TestPlayer(net.minecraft.server.level.ServerLevel level) {
            super(level.getServer(), level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "pikofarm_progres"),
                    net.minecraft.server.level.ClientInformation.createDefault());
        }
    }

    /** I8 : JEI annonce pour un alliage analyse la duree et l'energie de sa vraie stabilite (celle du fichier moins 20). */
    @GameTest(template = "empty")
    public static void jeiShowsAlloysAtTheirRealStability(GameTestHelper helper) {
        var catalog = fr.pikofarm.resource.ResourceCatalog.get();
        int alloys = 0;
        for (var page : fr.pikofarm.compat.jei.FarmJeiDisplays.syntheses(catalog)) {
            var definition = catalog.definition(page.id()).orElseThrow();
            int stability = fr.pikofarm.logic.AnalysisMath.stability(definition.stability(), definition.alloy());
            int expected = fr.pikofarm.logic.SynthesisMath.ticks(stability, 1.0);
            helper.assertValueEqual(page.ticks(), expected, "duree JEI de " + page.id());
            if (definition.alloy()) {
                alloys++;
            }
        }
        helper.assertTrue(alloys > 0, "au moins un alliage (l'acier de Piko)");
        helper.succeed();
    }

    /** les trois machines et les trois modules ont leur recette d'etabli. */
    @GameTest(template = "empty")
    public static void lotTwoBlocksHaveRecipes(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<String> faults = new ArrayList<>();
        for (ItemLike item : List.<ItemLike>of(FarmBlocks.SEQUENCER.get(), FarmBlocks.CATALYST_GENERATOR.get(), FarmBlocks.RECYCLER.get(),
                FarmItems.PRESSURE_MODULE.get(), FarmItems.STABILITY_MODULE.get(), FarmItems.REDSTONE_MODULE.get())) {
            boolean crafted = server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                    .anyMatch(r -> r.value().getResultItem(server.registryAccess()).is(item.asItem()));
            if (!crafted) {
                faults.add(BuiltInRegistries.ITEM.getKey(item.asItem()).toString());
            }
        }
        helper.assertTrue(faults.isEmpty(), "sans recette d'etabli : " + faults);
        helper.succeed();
    }

    /** rang II, premier sequencage, premier catalyseur genere, premier recyclage ; chacun sous un progres. */
    @GameTest(template = "empty")
    public static void lotTwoAdvancementsExist(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<ResourceLocation> ids = List.of(FarmAdvancements.RANK_TWO, FarmAdvancements.FIRST_SEQUENCING,
                FarmAdvancements.FIRST_GENERATED_CATALYST, FarmAdvancements.FIRST_RECYCLING);
        for (ResourceLocation id : ids) {
            var holder = server.getAdvancements().get(id);
            helper.assertTrue(holder != null, "progres absent : " + id);
            helper.assertTrue(holder.value().parent().isPresent(), "sans parent : " + id);
            helper.assertTrue(Language.getInstance().has("advancements." + id.getNamespace() + "." + id.getPath() + ".title"),
                    "sans titre : " + id);
        }
        helper.assertValueEqual(server.getAdvancements().get(FarmAdvancements.RANK_TWO).value().parent().orElseThrow(),
                FarmAdvancements.FIRST_RESEARCH, "le rang II suit la premiere recherche");
        helper.assertValueEqual(server.getAdvancements().get(FarmAdvancements.FIRST_SEQUENCING).value().parent().orElseThrow(),
                FarmAdvancements.RANK_TWO, "le sequencage suit le rang II");
        helper.succeed();
    }

    /** trois chapitres du Codex apres le laboratoire, chacun avec son titre et son texte. */
    @GameTest(template = "empty")
    public static void codexHasLotTwoPages(GameTestHelper helper) {
        List<String> names = List.of("tiers_modules", "rank_two", "catalysts_recycling");
        for (int i = 0; i < names.size(); i++) {
            ResourceLocation id = PikoFarm.id(names.get(i));
            CodexChapter chapter = PikoRegistries.CODEX_CHAPTERS.get(id);
            helper.assertTrue(chapter != null, "chapitre absent : " + id);
            helper.assertTrue(chapter.act() == 2 && chapter.order() == 76 + i, "acte 2, ordre " + (76 + i) + " : " + chapter);
            helper.assertTrue(Language.getInstance().has(CodexChapter.titleKey(id)) && Language.getInstance().has(CodexChapter.textKey(id)),
                    "titre et texte : " + id);
        }
        // le chapitre du rang II parle de Productive Bees
        helper.assertTrue(Language.getInstance().getOrDefault(CodexChapter.textKey(PikoFarm.id("rank_two"))).contains("Productive Bees"),
                "Productive Bees au Codex");
        helper.succeed();
    }

    /** la chambre, ses quatre coeurs, la vitre et les deux modules ont leur recette d'etabli. */
    @GameTest(template = "empty")
    public static void lotThreeBlocksHaveRecipes(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<String> faults = new ArrayList<>();
        for (ItemLike item : List.<ItemLike>of(FarmBlocks.FUSION_CHAMBER.get(), FarmBlocks.COPPER_MACHINE_CORE.get(),
                FarmBlocks.STEEL_MACHINE_CORE.get(), FarmBlocks.COSMIC_MACHINE_CORE.get(), FarmBlocks.STELLAR_MACHINE_CORE.get(),
                FarmBlocks.CONTAINMENT_GLASS.get(), FarmItems.QUANTUM_MODULE.get(), FarmItems.YIELD_MODULE.get())) {
            boolean crafted = server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                    .anyMatch(r -> r.value().getResultItem(server.registryAccess()).is(item.asItem()));
            if (!crafted) {
                faults.add(BuiltInRegistries.ITEM.getKey(item.asItem()).toString());
            }
        }
        helper.assertTrue(faults.isEmpty(), "sans recette d'etabli : " + faults);
        helper.succeed();
    }

    /** chambre formee, premiere fusion, premiere mutation, rang III ; la chambre et le rang III suivent le rang II. */
    @GameTest(template = "empty")
    public static void lotThreeAdvancementsExist(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        for (ResourceLocation id : List.of(FarmAdvancements.CHAMBER_FORMED, FarmAdvancements.FIRST_FUSION, FarmAdvancements.FIRST_MUTATION,
                FarmAdvancements.RANK_THREE)) {
            var holder = server.getAdvancements().get(id);
            helper.assertTrue(holder != null, "progres absent : " + id);
            helper.assertTrue(Language.getInstance().has("advancements." + id.getNamespace() + "." + id.getPath() + ".title")
                    && Language.getInstance().has("advancements." + id.getNamespace() + "." + id.getPath() + ".description"),
                    "sans titre ou texte : " + id);
        }
        helper.assertValueEqual(parent(server, FarmAdvancements.RANK_THREE), FarmAdvancements.RANK_TWO, "le rang III suit le rang II");
        helper.assertValueEqual(parent(server, FarmAdvancements.CHAMBER_FORMED), FarmAdvancements.RANK_TWO, "la chambre suit le rang II");
        helper.assertValueEqual(parent(server, FarmAdvancements.FIRST_FUSION), FarmAdvancements.CHAMBER_FORMED, "la fusion suit la chambre");
        helper.assertValueEqual(parent(server, FarmAdvancements.FIRST_MUTATION), FarmAdvancements.FIRST_FUSION, "la mutation suit la fusion");
        helper.succeed();
    }

    private static ResourceLocation parent(MinecraftServer server, ResourceLocation id) {
        return server.getAdvancements().get(id).value().parent().orElse(null);
    }

    /** « Chambre de fusion », « Mutations », « Rang III » : acte 2, ordres 79 a 81, avec titre et texte ; le plan du cube est au Codex. */
    @GameTest(template = "empty")
    public static void codexHasLotThreeChapters(GameTestHelper helper) {
        List<String> names = List.of("fusion_chamber", "mutations", "rank_three");
        for (int i = 0; i < names.size(); i++) {
            ResourceLocation id = PikoFarm.id(names.get(i));
            CodexChapter chapter = PikoRegistries.CODEX_CHAPTERS.get(id);
            helper.assertTrue(chapter != null, "chapitre absent : " + id);
            helper.assertTrue(chapter.act() == 2 && chapter.order() == 79 + i, "acte 2, ordre " + (79 + i) + " : " + chapter);
            helper.assertTrue(Language.getInstance().has(CodexChapter.titleKey(id)) && Language.getInstance().has(CodexChapter.textKey(id)),
                    "titre et texte : " + id);
        }
        // le plan du cube, que le tuto 3D montre aussi : 20 coeurs, le controleur et 5 vitres au centre des faces
        String chamber = Language.getInstance().getOrDefault(CodexChapter.textKey(PikoFarm.id("fusion_chamber")));
        // le serveur de test lit l'anglais
        helper.assertTrue(chamber.contains("3×3×3") && chamber.contains("20") && (chamber.contains("5 vitres") || chamber.contains("5 containment")),
                "le plan du cube : " + chamber);
        helper.succeed();
    }

    /** le fabricateur, l'usine et son boitier, les deux stabilisateurs et la cellule ont leur recette d'etabli ; les deux catalyseurs, la leur au generateur. */
    @GameTest(template = "empty")
    public static void lotFourBlocksHaveRecipes(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        List<String> faults = new ArrayList<>();
        for (ItemLike item : List.<ItemLike>of(FarmBlocks.PIKO_FABRICATOR.get(), FarmBlocks.UNIVERSAL_FACTORY.get(),
                FarmBlocks.UNIVERSAL_FACTORY_CASING.get(), FarmBlocks.REACTOR_STABILIZER.get(), FarmBlocks.COOLED_REACTOR_STABILIZER.get(),
                FarmItems.PIKOIUM_CELL.get())) {
            boolean crafted = server.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                    .anyMatch(r -> r.value().getResultItem(server.registryAccess()).is(item.asItem()));
            if (!crafted) {
                faults.add(BuiltInRegistries.ITEM.getKey(item.asItem()).toString());
            }
        }
        for (Item catalyst : List.of(FarmItems.CRYOGENIC_CATALYST.get(), FarmItems.QUANTUM_CATALYST.get())) {
            if (!hasRecipe(server, catalyst)) {
                faults.add(BuiltInRegistries.ITEM.getKey(catalyst).toString());
            }
        }
        helper.assertTrue(faults.isEmpty(), "sans recette : " + faults);
        helper.succeed();
    }

    /** Technologie Piko (apres le rang III), premier Pikoium et usine formee (apres elle), cellule au reacteur (apres le premier Pikoium). */
    @GameTest(template = "empty")
    public static void lotFourAdvancementsExist(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        for (ResourceLocation id : List.of(FarmAdvancements.PIKO_TECHNOLOGY, FarmAdvancements.FIRST_PIKOIUM, FarmAdvancements.PIKOIUM_REACTOR,
                FarmAdvancements.FACTORY_FORMED)) {
            var holder = server.getAdvancements().get(id);
            helper.assertTrue(holder != null, "progres absent : " + id);
            helper.assertTrue(Language.getInstance().has("advancements." + id.getNamespace() + "." + id.getPath() + ".title")
                    && Language.getInstance().has("advancements." + id.getNamespace() + "." + id.getPath() + ".description"),
                    "sans titre ou texte : " + id);
        }
        helper.assertValueEqual(parent(server, FarmAdvancements.PIKO_TECHNOLOGY), FarmAdvancements.RANK_THREE, "la Technologie Piko suit le rang III");
        helper.assertValueEqual(parent(server, FarmAdvancements.FIRST_PIKOIUM), FarmAdvancements.PIKO_TECHNOLOGY, "le Pikoium suit la Technologie Piko");
        helper.assertValueEqual(parent(server, FarmAdvancements.PIKOIUM_REACTOR), FarmAdvancements.FIRST_PIKOIUM, "la cellule suit le Pikoium");
        helper.assertValueEqual(parent(server, FarmAdvancements.FACTORY_FORMED), FarmAdvancements.PIKO_TECHNOLOGY, "l'usine suit la Technologie Piko");
        helper.succeed();
    }

    /**
     * « Rang IV et fabricateur Piko », « Pikoium et reacteur », « Usine universelle » : acte 2, ordres 82 a 84, avec titre et texte ;
     * le rang IV dit l'amorce (le premier alliage quantique au catalyseur stellaire), le reacteur la puissance et les stabilisateurs,
     * l'usine son plan.
     */
    @GameTest(template = "empty")
    public static void codexHasLotFourChapters(GameTestHelper helper) {
        List<String> names = List.of("rank_four", "pikoium_reactor", "universal_factory");
        for (int i = 0; i < names.size(); i++) {
            ResourceLocation id = PikoFarm.id(names.get(i));
            CodexChapter chapter = PikoRegistries.CODEX_CHAPTERS.get(id);
            helper.assertTrue(chapter != null, "chapitre absent : " + id);
            helper.assertTrue(chapter.act() == 2 && chapter.order() == 82 + i, "acte 2, ordre " + (82 + i) + " : " + chapter);
            helper.assertTrue(Language.getInstance().has(CodexChapter.titleKey(id)) && Language.getInstance().has(CodexChapter.textKey(id)),
                    "titre et texte : " + id);
        }
        // le serveur de test lit l'anglais
        String rankFour = Language.getInstance().getOrDefault(CodexChapter.textKey(PikoFarm.id("rank_four")));
        helper.assertTrue(rankFour.contains("stellar catalyst") && rankFour.contains("Piko Technology"), "l'amorce du rang IV : " + rankFour);
        String reactor = Language.getInstance().getOrDefault(CodexChapter.textKey(PikoFarm.id("pikoium_reactor")));
        helper.assertTrue(reactor.contains("×4") && reactor.contains("stabilizer"), "la cellule et les stabilisateurs : " + reactor);
        String factory = Language.getInstance().getOrDefault(CodexChapter.textKey(PikoFarm.id("universal_factory")));
        helper.assertTrue(factory.contains("5×5×5") && factory.contains("44") && factory.contains("16"), "le plan de l'usine : " + factory);
        helper.succeed();
    }

    /**
     * Lot 5 : « Ce que copient les fermes » : acte 2, ordre 85, icone le spectrometre ; le texte dit les deux mods, le palier du
     * supremium et la quantite par cycle (jusqu'a 16).
     */
    @GameTest(template = "empty")
    public static void codexHasFarmMattersChapter(GameTestHelper helper) {
        ResourceLocation id = PikoFarm.id("farm_matters");
        CodexChapter chapter = PikoRegistries.CODEX_CHAPTERS.get(id);
        helper.assertTrue(chapter != null, "chapitre absent : " + id);
        helper.assertTrue(chapter.act() == 2 && chapter.order() == 85, "acte 2, ordre 85 : " + chapter);
        helper.assertTrue(Language.getInstance().has(CodexChapter.titleKey(id)), "titre : " + id);
        String text = Language.getInstance().getOrDefault(CodexChapter.textKey(id));
        helper.assertTrue(text.contains("Mystical Agriculture") && text.contains("Productive Bees") && text.contains("supremium")
                && text.contains("16"), "la regle, le tableau et la quantite : " + text);
        helper.succeed();
    }
}

package fr.piko.datagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Les recettes de Create dans les machines Piko, lues dans les ressources generees (un {@code runData} avant) : les quantites validees le
 * 20 novembre 2026, et la condition sur le mod repris (plus « sauf Mekanism » la ou il rend mieux, le 21 novembre). Les
 * GameTests verifient le reste avec Create charge.
 */
class CreateRecipesDataTest {
    /** Fichier sous data/piko/recipe, mod requis, ingredients ("#tag xN" ou "objet xN") et resultat. */
    private record Expected(String path, String modid, List<String> inputs, String result, int count) {}

    private static final List<Expected> VALIDATED = List.of(
            new Expected("alloying/brass_ingot", "create", List.of("#c:ingots/copper x1", "#c:ingots/zinc x1"), "create:brass_ingot", 2),
            new Expected("alloying/andesite_alloy", "create", List.of("minecraft:andesite x1", "#c:nuggets/iron x1"), "create:andesite_alloy", 1),
            new Expected("alloying/andesite_alloy_from_zinc", "create", List.of("minecraft:andesite x1", "#c:nuggets/zinc x1"),
                    "create:andesite_alloy", 1),
            new Expected("pressing/iron_sheet", "create", List.of("#c:ingots/iron x1"), "create:iron_sheet", 1),
            new Expected("pressing/golden_sheet", "create", List.of("#c:ingots/gold x1"), "create:golden_sheet", 1),
            new Expected("pressing/copper_sheet", "create", List.of("#c:ingots/copper x1"), "create:copper_sheet", 1),
            new Expected("pressing/brass_sheet", "create", List.of("#c:ingots/brass x1"), "create:brass_sheet", 1),
            new Expected("pressing/cardboard", "create", List.of("create:pulp x1"), "create:cardboard", 1),
            new Expected("pressing/paper_from_sugar_cane", "create", List.of("minecraft:sugar_cane x1"), "minecraft:paper", 1),
            new Expected("crushing/crushed_zinc_from_ore", "create", List.of("#c:ores/zinc x1"), "create:crushed_raw_zinc", 2),
            new Expected("crushing/crushed_zinc_from_raw", "create", List.of("#c:raw_materials/zinc x3"), "create:crushed_raw_zinc", 4),
            new Expected("crushing/crushed_zinc_from_asurine", "create", List.of("#create:stone_types/asurine x3"), "create:crushed_raw_zinc", 1),
            new Expected("crushing/crushed_iron_from_crimsite", "create", List.of("#create:stone_types/crimsite x5"), "create:crushed_raw_iron", 2),
            new Expected("crushing/crushed_gold_from_ochrum", "create", List.of("#create:stone_types/ochrum x5"), "create:crushed_raw_gold", 1),
            new Expected("crushing/crushed_copper_from_veridium", "create", List.of("#create:stone_types/veridium x5"),
                    "create:crushed_raw_copper", 4),
            new Expected("crushing/cinder_flour", "create", List.of("minecraft:netherrack x2"), "create:cinder_flour", 3),
            new Expected("crushing/powdered_obsidian", "create", List.of("minecraft:obsidian x1"), "create:powdered_obsidian", 4),
            new Expected("crushing/wheat_flour", "create", List.of("minecraft:wheat x2"), "create:wheat_flour", 3),
            new Expected("purifying/zinc_ingot_from_ore", "create", List.of("#c:ores/zinc x1"), "create:zinc_ingot", 3),
            new Expected("purifying/zinc_ingot_from_raw", "create", List.of("#c:raw_materials/zinc x2"), "create:zinc_ingot", 3),
            new Expected("purifying/polished_rose_quartz", "create", List.of("create:rose_quartz x1"), "create:polished_rose_quartz", 1),
            new Expected("circuit_assembly/precision_mechanism", "create",
                    List.of("#c:plates/gold x1", "create:cogwheel x5", "create:large_cogwheel x5"), "create:precision_mechanism", 1),
            new Expected("pressing/zinc_sheet", "createaddition", List.of("#c:ingots/zinc x1"), "createaddition:zinc_sheet", 1),
            new Expected("pressing/electrum_sheet", "createaddition", List.of("#c:ingots/electrum x1"), "createaddition:electrum_sheet", 1),
            new Expected("alloying/electrum_ingot", "createaddition", List.of("#c:ingots/gold x1", "#c:ingots/silver x1"),
                    "createaddition:electrum_ingot", 2),
            // Lot B, valide : les recettes de Create sur des objets vanilla, toutes au broyeur
            new Expected("crushing/coal_from_ore", "create", List.of("minecraft:coal_ore x4"), "minecraft:coal", 7),
            new Expected("crushing/coal_from_deepslate_ore", "create", List.of("minecraft:deepslate_coal_ore x4"), "minecraft:coal", 9),
            new Expected("crushing/diamond_from_ore", "create", List.of("minecraft:diamond_ore x4"), "minecraft:diamond", 7),
            new Expected("crushing/diamond_from_deepslate_ore", "create", List.of("minecraft:deepslate_diamond_ore x4"),
                    "minecraft:diamond", 9),
            new Expected("crushing/emerald_from_ore", "create", List.of("minecraft:emerald_ore x4"), "minecraft:emerald", 7),
            new Expected("crushing/emerald_from_deepslate_ore", "create", List.of("minecraft:deepslate_emerald_ore x4"),
                    "minecraft:emerald", 9),
            new Expected("crushing/lapis_lazuli_from_ore", "create", List.of("minecraft:lapis_ore x2"), "minecraft:lapis_lazuli", 21),
            new Expected("crushing/lapis_lazuli_from_deepslate_ore", "create", List.of("minecraft:deepslate_lapis_ore x2"),
                    "minecraft:lapis_lazuli", 25),
            new Expected("crushing/redstone_from_ore", "create", List.of("minecraft:redstone_ore x2"), "minecraft:redstone", 13),
            new Expected("crushing/redstone_from_deepslate_ore", "create", List.of("minecraft:deepslate_redstone_ore x2"),
                    "minecraft:redstone", 15),
            new Expected("crushing/quartz_from_ore", "create", List.of("minecraft:nether_quartz_ore x4"), "minecraft:quartz", 9),
            new Expected("crushing/gold_nugget_from_gilded_blackstone", "create", List.of("minecraft:gilded_blackstone x1"),
                    "minecraft:gold_nugget", 18),
            new Expected("crushing/blaze_powder", "create", List.of("minecraft:blaze_rod x4"), "minecraft:blaze_powder", 15),
            new Expected("crushing/glowstone_dust", "create", List.of("minecraft:glowstone x2"), "minecraft:glowstone_dust", 7),
            new Expected("crushing/amethyst_shard_from_block", "create", List.of("minecraft:amethyst_block x2"),
                    "minecraft:amethyst_shard", 7),
            new Expected("crushing/amethyst_shard_from_cluster", "create", List.of("minecraft:amethyst_cluster x2"),
                    "minecraft:amethyst_shard", 15),
            new Expected("crushing/string_from_wool", "create", List.of("#minecraft:wool x2"), "minecraft:string", 5),
            new Expected("crushing/bone_meal", "create", List.of("minecraft:bone x4"), "minecraft:bone_meal", 15),
            new Expected("crushing/magenta_dye_from_allium", "create", List.of("minecraft:allium x1"), "minecraft:magenta_dye", 2),
            new Expected("crushing/light_gray_dye_from_azure_bluet", "create", List.of("minecraft:azure_bluet x1"),
                    "minecraft:light_gray_dye", 2),
            new Expected("crushing/light_blue_dye_from_blue_orchid", "create", List.of("minecraft:blue_orchid x1"),
                    "minecraft:light_blue_dye", 2),
            new Expected("crushing/blue_dye_from_cornflower", "create", List.of("minecraft:cornflower x1"), "minecraft:blue_dye", 2),
            new Expected("crushing/yellow_dye_from_dandelion", "create", List.of("minecraft:dandelion x1"), "minecraft:yellow_dye", 2),
            new Expected("crushing/magenta_dye_from_lilac", "create", List.of("minecraft:lilac x4"), "minecraft:magenta_dye", 13),
            new Expected("crushing/white_dye_from_lily_of_the_valley", "create", List.of("minecraft:lily_of_the_valley x1"),
                    "minecraft:white_dye", 2),
            new Expected("crushing/orange_dye_from_orange_tulip", "create", List.of("minecraft:orange_tulip x1"),
                    "minecraft:orange_dye", 2),
            new Expected("crushing/light_gray_dye_from_oxeye_daisy", "create", List.of("minecraft:oxeye_daisy x1"),
                    "minecraft:light_gray_dye", 2),
            new Expected("crushing/pink_dye_from_peony", "create", List.of("minecraft:peony x4"), "minecraft:pink_dye", 13),
            new Expected("crushing/pink_dye_from_pink_petals", "create", List.of("minecraft:pink_petals x1"), "minecraft:pink_dye", 2),
            new Expected("crushing/pink_dye_from_pink_tulip", "create", List.of("minecraft:pink_tulip x1"), "minecraft:pink_dye", 2),
            new Expected("crushing/cyan_dye_from_pitcher_plant", "create", List.of("minecraft:pitcher_plant x1"), "minecraft:cyan_dye", 4),
            new Expected("crushing/red_dye_from_poppy", "create", List.of("minecraft:poppy x1"), "minecraft:red_dye", 2),
            new Expected("crushing/red_dye_from_red_tulip", "create", List.of("minecraft:red_tulip x1"), "minecraft:red_dye", 2),
            new Expected("crushing/red_dye_from_rose_bush", "create", List.of("minecraft:rose_bush x2"), "minecraft:red_dye", 7),
            new Expected("crushing/yellow_dye_from_sunflower", "create", List.of("minecraft:sunflower x4"), "minecraft:yellow_dye", 13),
            new Expected("crushing/orange_dye_from_torchflower", "create", List.of("minecraft:torchflower x1"), "minecraft:orange_dye", 2),
            new Expected("crushing/white_dye_from_white_tulip", "create", List.of("minecraft:white_tulip x1"), "minecraft:white_dye", 2),
            new Expected("crushing/black_dye_from_wither_rose", "create", List.of("minecraft:wither_rose x1"), "minecraft:black_dye", 2),
            new Expected("crushing/red_dye_from_beetroot", "create", List.of("minecraft:beetroot x1"), "minecraft:red_dye", 2),
            new Expected("crushing/green_dye_from_cactus", "create", List.of("minecraft:cactus x1"), "minecraft:green_dye", 2),
            new Expected("crushing/brown_dye_from_cocoa_beans", "create", List.of("minecraft:cocoa_beans x1"), "minecraft:brown_dye", 2),
            new Expected("crushing/lime_dye_from_sea_pickle", "create", List.of("minecraft:sea_pickle x1"), "minecraft:lime_dye", 2),
            new Expected("crushing/black_dye_from_ink_sac", "create", List.of("minecraft:ink_sac x1"), "minecraft:black_dye", 2),
            new Expected("crushing/white_dye_from_bone_meal", "create", List.of("minecraft:bone_meal x1"), "minecraft:white_dye", 2),
            new Expected("crushing/green_dye_from_fern", "create", List.of("minecraft:fern x1"), "minecraft:green_dye", 1),
            new Expected("crushing/green_dye_from_large_fern", "create", List.of("minecraft:large_fern x2"), "minecraft:green_dye", 5));

    /** Les recettes du lot B que Mekanism bat (minerai de pierre, redstone, poudres, grandes fleurs) : elles s'effacent avec lui. */
    private static final Set<String> REPLACED_BY_MEKANISM = Set.of("crushing/coal_from_ore", "crushing/diamond_from_ore",
            "crushing/emerald_from_ore", "crushing/lapis_lazuli_from_ore", "crushing/redstone_from_ore",
            "crushing/redstone_from_deepslate_ore", "crushing/blaze_powder", "crushing/glowstone_dust", "crushing/string_from_wool",
            "crushing/bone_meal", "crushing/magenta_dye_from_lilac", "crushing/pink_dye_from_peony", "crushing/yellow_dye_from_sunflower",
            "crushing/red_dye_from_rose_bush");

    /** Les conditions d'une recette : "mod" pour un mod requis, "!mod" pour un mod qui l'efface. */
    static List<String> conditions(JsonObject recipe) {
        JsonArray array = recipe.getAsJsonArray("neoforge:conditions");
        assertNotNull(array, "la recette a des conditions");
        List<String> conditions = new ArrayList<>();
        for (var element : array) {
            JsonObject condition = element.getAsJsonObject();
            boolean not = condition.get("type").getAsString().equals("neoforge:not");
            JsonObject loaded = not ? condition.getAsJsonObject("value") : condition;
            assertEquals("neoforge:mod_loaded", loaded.get("type").getAsString());
            conditions.add((not ? "!" : "") + loaded.get("modid").getAsString());
        }
        return conditions;
    }

    /** Les ingredients d'une recette, "#tag xN" ou "objet xN". */
    static List<String> inputs(JsonObject recipe) {
        List<String> inputs = new ArrayList<>();
        for (var element : recipe.getAsJsonArray("ingredients")) {
            JsonObject ingredient = element.getAsJsonObject();
            String id = ingredient.has("tag") ? "#" + ingredient.get("tag").getAsString() : ingredient.get("item").getAsString();
            inputs.add(id + " x" + ingredient.get("count").getAsInt());
        }
        return inputs;
    }

    static JsonObject json(String path) throws IOException {
        try (InputStream in = CreateRecipesDataTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path + " : lancer runData d'abord");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void createRecipesHaveTheValidatedYieldAndNeedTheirMod() throws IOException {
        for (Expected expected : VALIDATED) {
            JsonObject recipe = json("/data/piko/recipe/" + expected.path() + ".json");
            String name = expected.path();
            List<String> conditions = new ArrayList<>(List.of(expected.modid()));
            if (REPLACED_BY_MEKANISM.contains(name)) {
                conditions.add("!mekanism");
            }
            assertEquals(conditions, conditions(recipe), name + " : conditions");
            assertEquals("piko:" + name.substring(0, name.indexOf('/')), recipe.get("type").getAsString(), name + " : machine");
            assertEquals(expected.inputs(), inputs(recipe), name + " : ingredients");
            JsonObject result = recipe.getAsJsonObject("result");
            assertEquals(expected.result(), result.get("id").getAsString(), name + " : resultat");
            assertEquals(expected.count(), result.get("count").getAsInt(), name + " : quantite");
        }
    }
}

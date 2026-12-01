package fr.piko.datagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Les recettes de Mekanism dans les machines Piko, lues dans les ressources generees (un {@code runData} avant) : les quantites validees
 *, tirees du jar Mekanism 10.7.19.85, et les conditions. « mekanism create » :
 * avec les deux mods ; « mekanism !create » : Create fait autant ou mieux sur la meme entree, et garde la sienne.
 */
class MekanismRecipesDataTest {
    /** Une ligne par recette : chemin sous data/piko/recipe/<machine>/mekanism ; conditions ; ingredients ; resultat. */
    private static final String VALIDATED = """
            crushing/black_dye_from_ink_sac; mekanism !create; minecraft:ink_sac x1; minecraft:black_dye x2
            crushing/black_dye_from_wither_rose; mekanism !create; minecraft:wither_rose x1; minecraft:black_dye x2
            crushing/blaze_powder; mekanism; #c:rods/blaze x1; minecraft:blaze_powder x4
            crushing/blue_dye_from_cornflower; mekanism !create; minecraft:cornflower x1; minecraft:blue_dye x2
            crushing/bone_meal; mekanism; minecraft:bone x1; minecraft:bone_meal x6
            crushing/bone_meal_from_block; mekanism; minecraft:bone_block x1; minecraft:bone_meal x9
            crushing/bronze_dust; mekanism; #c:ingots/bronze x1; mekanism:dust_bronze x1
            crushing/brown_dye_from_cocoa_beans; mekanism !create; minecraft:cocoa_beans x1; minecraft:brown_dye x2
            crushing/charcoal_dust; mekanism; minecraft:charcoal x1; mekanism:dust_charcoal x1
            crushing/clay_ball; mekanism; minecraft:clay x1; minecraft:clay_ball x4
            crushing/coal_dust; mekanism; minecraft:coal x1; mekanism:dust_coal x1
            crushing/coal_from_ore; mekanism !create; #c:ores/coal x1; minecraft:coal x2
            crushing/coal_from_stone_ore; mekanism create; minecraft:coal_ore x1; minecraft:coal x2
            crushing/cyan_dye_from_pitcher_plant; mekanism !create; minecraft:pitcher_plant x1; minecraft:cyan_dye x4
            crushing/diamond_dust; mekanism; #c:gems/diamond x1; mekanism:dust_diamond x1
            crushing/diamond_from_ore; mekanism !create; #c:ores/diamond x1; minecraft:diamond x2
            crushing/diamond_from_stone_ore; mekanism create; minecraft:diamond_ore x1; minecraft:diamond x2
            crushing/emerald_dust; mekanism; #c:gems/emerald x1; mekanism:dust_emerald x1
            crushing/emerald_from_ore; mekanism !create; #c:ores/emerald x1; minecraft:emerald x2
            crushing/emerald_from_stone_ore; mekanism create; minecraft:emerald_ore x1; minecraft:emerald x2
            crushing/fluorite_dust; mekanism; #c:gems/fluorite x1; mekanism:dust_fluorite x1
            crushing/fluorite_from_ore; mekanism; #c:ores/fluorite x1; mekanism:fluorite_gem x6
            crushing/glowstone_dust; mekanism; minecraft:glowstone x1; minecraft:glowstone_dust x4
            crushing/glowstone_dust_from_refined_glowstone; mekanism; #c:ingots/refined_glowstone x1; minecraft:glowstone_dust x1
            crushing/green_dye_from_cactus; mekanism !create; minecraft:cactus x1; minecraft:green_dye x2
            crushing/gunpowder_from_flint; mekanism; minecraft:flint x1; minecraft:gunpowder x1
            crushing/gunpowder_from_sulfur; mekanism; #c:dusts/sulfur x1; minecraft:gunpowder x1
            crushing/honeycomb; mekanism; minecraft:honeycomb_block x1; minecraft:honeycomb x4
            crushing/lapis_lazuli_dust; mekanism; #c:gems/lapis x1; mekanism:dust_lapis_lazuli x1
            crushing/lapis_lazuli_from_ore; mekanism !create; #c:ores/lapis x1; minecraft:lapis_lazuli x12
            crushing/lapis_lazuli_from_stone_ore; mekanism create; minecraft:lapis_ore x1; minecraft:lapis_lazuli x12
            crushing/lead_dust_from_ingot; mekanism; #c:ingots/lead x1; mekanism:dust_lead x1
            crushing/lead_dust_from_ore; mekanism; #c:ores/lead x1; mekanism:dust_lead x2
            crushing/lead_dust_from_raw; mekanism; #c:raw_materials/lead x3; mekanism:dust_lead x4
            crushing/light_blue_dye_from_blue_orchid; mekanism !create; minecraft:blue_orchid x1; minecraft:light_blue_dye x2
            crushing/light_gray_dye_from_azure_bluet; mekanism !create; minecraft:azure_bluet x1; minecraft:light_gray_dye x2
            crushing/light_gray_dye_from_oxeye_daisy; mekanism !create; minecraft:oxeye_daisy x1; minecraft:light_gray_dye x2
            crushing/light_gray_dye_from_white_tulip; mekanism !create; minecraft:white_tulip x1; minecraft:light_gray_dye x2
            crushing/lime_dye_from_sea_pickle; mekanism !create; minecraft:sea_pickle x1; minecraft:lime_dye x2
            crushing/magenta_dye_from_allium; mekanism !create; minecraft:allium x1; minecraft:magenta_dye x2
            crushing/magenta_dye_from_lilac; mekanism; minecraft:lilac x1; minecraft:magenta_dye x4
            crushing/netherite_dust; mekanism; #c:ingots/netherite x1; mekanism:dust_netherite x1
            crushing/netherite_scrap_from_ancient_debris; mekanism; #c:ores/netherite_scrap x1; minecraft:netherite_scrap x2
            crushing/obsidian_dust; mekanism !create; #c:obsidians/normal x1; mekanism:dust_obsidian x4
            crushing/orange_dye_from_orange_tulip; mekanism !create; minecraft:orange_tulip x1; minecraft:orange_dye x2
            crushing/orange_dye_from_torchflower; mekanism !create; minecraft:torchflower x1; minecraft:orange_dye x2
            crushing/osmium_dust_from_ingot; mekanism; #c:ingots/osmium x1; mekanism:dust_osmium x1
            crushing/osmium_dust_from_ore; mekanism; #c:ores/osmium x1; mekanism:dust_osmium x2
            crushing/osmium_dust_from_raw; mekanism; #c:raw_materials/osmium x3; mekanism:dust_osmium x4
            crushing/pink_dye_from_peony; mekanism; minecraft:peony x1; minecraft:pink_dye x4
            crushing/pink_dye_from_pink_petals; mekanism !create; minecraft:pink_petals x1; minecraft:pink_dye x2
            crushing/pink_dye_from_pink_tulip; mekanism !create; minecraft:pink_tulip x1; minecraft:pink_dye x2
            crushing/pointed_dripstone; mekanism; minecraft:dripstone_block x1; minecraft:pointed_dripstone x4
            crushing/prismarine_shard; mekanism; minecraft:prismarine x1; minecraft:prismarine_shard x4
            crushing/prismarine_shard_from_bricks; mekanism; minecraft:prismarine_bricks x1; minecraft:prismarine_shard x9
            crushing/quartz_dust; mekanism; #c:gems/quartz x1; mekanism:dust_quartz x1
            crushing/quartz_from_chiseled_quartz_block; mekanism; minecraft:chiseled_quartz_block x1; minecraft:quartz x4
            crushing/quartz_from_ore; mekanism !create; #c:ores/quartz x1; minecraft:quartz x2
            crushing/quartz_from_quartz_block; mekanism; minecraft:quartz_block x1; minecraft:quartz x4
            crushing/quartz_from_quartz_bricks; mekanism; minecraft:quartz_bricks x1; minecraft:quartz x4
            crushing/quartz_from_quartz_pillar; mekanism; minecraft:quartz_pillar x1; minecraft:quartz x4
            crushing/red_dye_from_beetroot; mekanism !create; minecraft:beetroot x1; minecraft:red_dye x2
            crushing/red_dye_from_poppy; mekanism !create; minecraft:poppy x1; minecraft:red_dye x2
            crushing/red_dye_from_red_tulip; mekanism !create; minecraft:red_tulip x1; minecraft:red_dye x2
            crushing/red_dye_from_rose_bush; mekanism; minecraft:rose_bush x1; minecraft:red_dye x4
            crushing/red_sand_from_red_sandstone; mekanism; #c:sandstone/red_blocks x1; minecraft:red_sand x2
            crushing/redstone_from_ore; mekanism; #c:ores/redstone x1; minecraft:redstone x12
            crushing/refined_obsidian_dust; mekanism; #c:ingots/refined_obsidian x1; mekanism:dust_refined_obsidian x1
            crushing/salt; mekanism; mekanism:block_salt x1; mekanism:salt x4
            crushing/sand_from_sandstone; mekanism; #c:sandstone/uncolored_blocks x1; minecraft:sand x2
            crushing/soul_sand; mekanism; minecraft:soul_soil x1; minecraft:soul_sand x1
            crushing/steel_dust; mekanism; #c:ingots/steel x1; mekanism:dust_steel x1
            crushing/string_from_cobweb; mekanism; minecraft:cobweb x1; minecraft:string x9
            crushing/string_from_wool; mekanism; #minecraft:wool x1; minecraft:string x4
            crushing/tin_dust_from_ingot; mekanism; #c:ingots/tin x1; mekanism:dust_tin x1
            crushing/tin_dust_from_ore; mekanism; #c:ores/tin x1; mekanism:dust_tin x2
            crushing/tin_dust_from_raw; mekanism; #c:raw_materials/tin x3; mekanism:dust_tin x4
            crushing/uranium_dust_from_ingot; mekanism; #c:ingots/uranium x1; mekanism:dust_uranium x1
            crushing/uranium_dust_from_ore; mekanism; #c:ores/uranium x1; mekanism:dust_uranium x2
            crushing/uranium_dust_from_raw; mekanism; #c:raw_materials/uranium x3; mekanism:dust_uranium x4
            crushing/white_dye_from_bone_meal; mekanism !create; minecraft:bone_meal x1; minecraft:white_dye x2
            crushing/white_dye_from_lily_of_the_valley; mekanism !create; minecraft:lily_of_the_valley x1; minecraft:white_dye x2
            crushing/wind_charge; mekanism; #c:rods/breeze x1; minecraft:wind_charge x6
            crushing/yellow_dye_from_dandelion; mekanism !create; minecraft:dandelion x1; minecraft:yellow_dye x2
            crushing/yellow_dye_from_sunflower; mekanism; minecraft:sunflower x1; minecraft:yellow_dye x4
            purifying/lead_ingot_from_ore; mekanism; #c:ores/lead x1; mekanism:ingot_lead x3
            purifying/lead_ingot_from_raw; mekanism; #c:raw_materials/lead x2; mekanism:ingot_lead x3
            purifying/netherite_scrap_from_ancient_debris; mekanism; #c:ores/netherite_scrap x1; minecraft:netherite_scrap x3
            purifying/osmium_ingot_from_ore; mekanism; #c:ores/osmium x1; mekanism:ingot_osmium x3
            purifying/osmium_ingot_from_raw; mekanism; #c:raw_materials/osmium x2; mekanism:ingot_osmium x3
            purifying/tin_ingot_from_ore; mekanism; #c:ores/tin x1; mekanism:ingot_tin x3
            purifying/tin_ingot_from_raw; mekanism; #c:raw_materials/tin x2; mekanism:ingot_tin x3
            purifying/uranium_ingot_from_ore; mekanism; #c:ores/uranium x1; mekanism:ingot_uranium x3
            purifying/uranium_ingot_from_raw; mekanism; #c:raw_materials/uranium x2; mekanism:ingot_uranium x3
            pressing/charcoal_dust_from_sawdust; mekanism; #c:dusts/wood x8; mekanism:dust_charcoal x1
            pressing/charcoal_from_dust; mekanism; #c:dusts/charcoal x1; minecraft:charcoal x1
            pressing/coal_from_dust; mekanism; #c:dusts/coal x1; minecraft:coal x1
            pressing/diamond_from_dust; mekanism; #c:dusts/diamond x1; minecraft:diamond x1
            pressing/emerald_from_dust; mekanism; #c:dusts/emerald x1; minecraft:emerald x1
            pressing/fluorite_from_dust; mekanism; #c:dusts/fluorite x1; mekanism:fluorite_gem x1
            pressing/hdpe_sheet; mekanism; mekanism:hdpe_pellet x3; mekanism:hdpe_sheet x1
            pressing/lapis_lazuli_from_dust; mekanism; #c:dusts/lapis x1; minecraft:lapis_lazuli x1
            pressing/quartz_from_dust; mekanism; #c:dusts/quartz x1; minecraft:quartz x1
            alloying/atomic_alloy; mekanism; #mekanism:alloys/reinforced x1, #c:dusts/refined_obsidian x4; mekanism:alloy_atomic x1
            alloying/bronze_dust; mekanism; #c:dusts/copper x3, #c:dusts/tin x1; mekanism:dust_bronze x4
            alloying/bronze_ingot; mekanism; #c:ingots/copper x3, #c:dusts/tin x1; mekanism:ingot_bronze x4
            alloying/infused_alloy; mekanism; #c:ingots/copper x1, #c:dusts/redstone x1; mekanism:alloy_infused x1
            alloying/netherite_dust; mekanism; minecraft:netherite_scrap x4, #c:dusts/gold x4; mekanism:dust_netherite x1
            alloying/refined_glowstone_ingot; mekanism; #c:dusts/glowstone x1, #c:ingots/osmium x1; mekanism:ingot_refined_glowstone x1
            alloying/refined_obsidian_dust; mekanism; #c:dusts/obsidian x1, #c:dusts/diamond x1; mekanism:dust_refined_obsidian x1
            alloying/refined_obsidian_ingot; mekanism; #c:dusts/refined_obsidian x1, #c:ingots/osmium x1; mekanism:ingot_refined_obsidian x1
            alloying/reinforced_alloy; mekanism; #mekanism:alloys/infused x1, #c:dusts/diamond x2; mekanism:alloy_reinforced x1
            """;

    private static final List<String> MACHINES = List.of("crushing", "purifying", "pressing", "alloying");

    @Test
    void mekanismRecipesHaveTheValidatedYieldAndConditions() throws IOException {
        int lines = 0;
        for (String line : VALIDATED.strip().split("\n")) {
            String[] parts = line.strip().split("; ");
            String path = parts[0];
            String machine = path.substring(0, path.indexOf('/'));
            JsonObject recipe = CreateRecipesDataTest.json("/data/piko/recipe/" + machine + "/mekanism" + path.substring(machine.length())
                    + ".json");
            assertEquals(Arrays.asList(parts[1].split(" ")), CreateRecipesDataTest.conditions(recipe), path + " : conditions");
            assertEquals("piko:" + machine, recipe.get("type").getAsString(), path + " : machine");
            assertEquals(Arrays.asList(parts[2].split(", ")), CreateRecipesDataTest.inputs(recipe), path + " : ingredients");
            JsonObject result = recipe.getAsJsonObject("result");
            assertEquals(parts[3], result.get("id").getAsString() + " x" + result.get("count").getAsInt(), path + " : resultat");
            lines++;
        }
        assertEquals(112, lines, "112 recettes validees");
    }

    /** Aucun fichier de plus que la liste validee : 85 au broyeur, 9 au purificateur, 9 a la presse, 9 au fondoir. */
    @Test
    void noOtherMekanismRecipe() throws IOException, URISyntaxException {
        TreeSet<String> expected = new TreeSet<>();
        for (String line : VALIDATED.strip().split("\n")) {
            expected.add(line.strip().split("; ")[0]);
        }
        TreeSet<String> found = new TreeSet<>();
        for (String machine : MACHINES) {
            URL url = MekanismRecipesDataTest.class.getResource("/data/piko/recipe/" + machine + "/mekanism");
            assertNotNull(url, machine + " : lancer runData d'abord");
            try (Stream<Path> files = Files.list(Path.of(url.toURI()))) {
                files.forEach(file -> found.add(machine + "/" + file.getFileName().toString().replace(".json", "")));
            }
        }
        assertEquals(new ArrayList<>(expected), new ArrayList<>(found));
        assertEquals(85, found.stream().filter(name -> name.startsWith("crushing/")).count(), "broyeur");
    }
}

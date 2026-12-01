package fr.piko.datagen;

import fr.piko.datagen.PikoCreateRecipes.Input;
import fr.piko.datagen.PikoCreateRecipes.Recipe;
import fr.piko.recipe.PikoMachineRecipeKinds;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;

/**
 * Les recettes de Mekanism 10.7 faites par les machines Piko (liste validee), ecrites a la main en JSON
 * comme {@link PikoCreateRecipes} et gardees par {@code neoforge:mod_loaded} = {@code mekanism}. Elles sont rangees sous
 * {@code <machine>/mekanism/}.
 *
 * <p>Les machines se repondent ainsi : concasseur et chambre d'enrichissement (minerai x2) → broyeur ; chambre de purification (x3) →
 * purificateur ; enrichissement poudre → gemme → presse ; infuseur metallurgique et compresseur a osmium → fondoir (1 poudre, 1 redstone
 * ou 1 charbon valent les 10 mB d'infusion de Mekanism). Mekanism range broyage et enrichissement dans deux machines ; le broyeur Piko
 * n'en a qu'une : il broie, et la presse compacte, pour qu'une entree ne mene jamais a deux recettes contraires.
 *
 * <p>Avec Create aussi, chaque entree garde la meilleure des deux recettes, Create a egalite : celle de Mekanism
 * prend {@code unless("create")} quand Create fait autant ou mieux, et celle de Create {@code unless("mekanism")} dans l'autre cas
 * ({@link PikoCreateRecipes}).
 */
public class PikoMekanismRecipes implements DataProvider {
    private static final String MEKANISM = "mekanism";
    private static final String CREATE = "create";
    /** Les metaux de Mekanism, traites comme ceux de Piko (broyeur : minerai → 2, 3 bruts → 4 ; purificateur : minerai → 3, 2 bruts → 3). */
    private static final List<String> METALS = List.of("osmium", "tin", "lead", "uranium");

    public static final List<Recipe> ALL = build();

    private final PackOutput output;

    public PikoMekanismRecipes(PackOutput output) {
        this.output = output;
    }

    private static List<Recipe> build() {
        List<Recipe> all = new ArrayList<>();
        // Broyeur : les metaux de Mekanism (tags c:, donc aussi le plomb et l'uranium d'Immersive Engineering)
        for (String metal : METALS) {
            all.add(crushing(metal + "_dust_from_ore", "#c:ores/" + metal, 1, "mekanism:dust_" + metal, 2));
            all.add(crushing(metal + "_dust_from_raw", "#c:raw_materials/" + metal, 3, "mekanism:dust_" + metal, 4));
            all.add(crushing(metal + "_dust_from_ingot", "#c:ingots/" + metal, 1, "mekanism:dust_" + metal, 1));
        }
        // Broyeur : les lingots d'alliage (l'acier de Piko compris) et les gemmes en poudre
        all.add(crushing("bronze_dust", "#c:ingots/bronze", 1, "mekanism:dust_bronze", 1));
        all.add(crushing("steel_dust", "#c:ingots/steel", 1, "mekanism:dust_steel", 1));
        all.add(crushing("refined_obsidian_dust", "#c:ingots/refined_obsidian", 1, "mekanism:dust_refined_obsidian", 1));
        all.add(crushing("netherite_dust", "#c:ingots/netherite", 1, "mekanism:dust_netherite", 1));
        all.add(crushing("glowstone_dust_from_refined_glowstone", "#c:ingots/refined_glowstone", 1, "minecraft:glowstone_dust", 1));
        all.add(crushing("diamond_dust", "#c:gems/diamond", 1, "mekanism:dust_diamond", 1));
        all.add(crushing("emerald_dust", "#c:gems/emerald", 1, "mekanism:dust_emerald", 1));
        all.add(crushing("lapis_lazuli_dust", "#c:gems/lapis", 1, "mekanism:dust_lapis_lazuli", 1));
        all.add(crushing("quartz_dust", "#c:gems/quartz", 1, "mekanism:dust_quartz", 1));
        all.add(crushing("fluorite_dust", "#c:gems/fluorite", 1, "mekanism:dust_fluorite", 1));
        all.add(crushing("coal_dust", "minecraft:coal", 1, "mekanism:dust_coal", 1));
        all.add(crushing("charcoal_dust", "minecraft:charcoal", 1, "mekanism:dust_charcoal", 1));
        // Broyeur : les minerais de la chambre d'enrichissement. Avec Create, le minerai des abimes rend plus chez lui (4 → 9, lapis
        // 2 → 25) et le minerai de pierre chez Mekanism : la recette du tag s'efface, une recette sur le minerai de pierre la remplace.
        ores(all, "coal", "minecraft:coal", 2);
        ores(all, "diamond", "minecraft:diamond", 2);
        ores(all, "emerald", "minecraft:emerald", 2);
        ores(all, "lapis", "minecraft:lapis_lazuli", 12);
        all.add(crushing("redstone_from_ore", "#c:ores/redstone", 1, "minecraft:redstone", 12));
        all.add(crushing("quartz_from_ore", "#c:ores/quartz", 1, "minecraft:quartz", 2).unless(CREATE));
        all.add(crushing("fluorite_from_ore", "#c:ores/fluorite", 1, "mekanism:fluorite_gem", 6));
        all.add(crushing("netherite_scrap_from_ancient_debris", "#c:ores/netherite_scrap", 1, "minecraft:netherite_scrap", 2));
        // Create rend autant d'obsidienne en poudre (meme tag c:dusts/obsidian, que l'infuseur de Mekanism accepte) : il la garde
        all.add(crushing("obsidian_dust", "#c:obsidians/normal", 1, "mekanism:dust_obsidian", 4).unless(CREATE));
        // Broyeur : le reste du concasseur et de l'enrichissement qui broie (pas le biocarburant : il croiserait colorants et farine)
        all.add(crushing("blaze_powder", "#c:rods/blaze", 1, "minecraft:blaze_powder", 4));
        all.add(crushing("bone_meal", "minecraft:bone", 1, "minecraft:bone_meal", 6));
        all.add(crushing("bone_meal_from_block", "minecraft:bone_block", 1, "minecraft:bone_meal", 9));
        all.add(crushing("string_from_wool", "#minecraft:wool", 1, "minecraft:string", 4));
        all.add(crushing("string_from_cobweb", "minecraft:cobweb", 1, "minecraft:string", 9));
        all.add(crushing("glowstone_dust", "minecraft:glowstone", 1, "minecraft:glowstone_dust", 4));
        all.add(crushing("clay_ball", "minecraft:clay", 1, "minecraft:clay_ball", 4));
        all.add(crushing("honeycomb", "minecraft:honeycomb_block", 1, "minecraft:honeycomb", 4));
        all.add(crushing("pointed_dripstone", "minecraft:dripstone_block", 1, "minecraft:pointed_dripstone", 4));
        all.add(crushing("sand_from_sandstone", "#c:sandstone/uncolored_blocks", 1, "minecraft:sand", 2));
        all.add(crushing("red_sand_from_red_sandstone", "#c:sandstone/red_blocks", 1, "minecraft:red_sand", 2));
        all.add(crushing("gunpowder_from_flint", "minecraft:flint", 1, "minecraft:gunpowder", 1));
        all.add(crushing("gunpowder_from_sulfur", "#c:dusts/sulfur", 1, "minecraft:gunpowder", 1));
        all.add(crushing("wind_charge", "#c:rods/breeze", 1, "minecraft:wind_charge", 6));
        all.add(crushing("prismarine_shard", "minecraft:prismarine", 1, "minecraft:prismarine_shard", 4));
        all.add(crushing("prismarine_shard_from_bricks", "minecraft:prismarine_bricks", 1, "minecraft:prismarine_shard", 9));
        for (String block : List.of("quartz_block", "quartz_bricks", "chiseled_quartz_block", "quartz_pillar")) {
            all.add(crushing("quartz_from_" + block, "minecraft:" + block, 1, "minecraft:quartz", 4));
        }
        all.add(crushing("soul_sand", "minecraft:soul_soil", 1, "minecraft:soul_sand", 1));
        all.add(crushing("salt", "mekanism:block_salt", 1, "mekanism:salt", 4));
        // Broyeur : les colorants de la chambre d'enrichissement (pas le lapis, comme au lot B de Create). Les grandes fleurs rendent
        // plus chez Mekanism (4 contre 3,25 ou 3,5) ; les autres autant chez Create, qui les garde.
        dye(all, "black", "ink_sac", 2, true);
        dye(all, "black", "wither_rose", 2, true);
        dye(all, "blue", "cornflower", 2, true);
        dye(all, "brown", "cocoa_beans", 2, true);
        dye(all, "green", "cactus", 2, true);
        dye(all, "cyan", "pitcher_plant", 4, true);
        dye(all, "magenta", "lilac", 4, false);
        dye(all, "pink", "peony", 4, false);
        dye(all, "red", "rose_bush", 4, false);
        dye(all, "yellow", "sunflower", 4, false);
        dye(all, "light_blue", "blue_orchid", 2, true);
        dye(all, "light_gray", "oxeye_daisy", 2, true);
        dye(all, "light_gray", "azure_bluet", 2, true);
        // Create fait de la tulipe blanche du colorant blanc : avec lui, c'est le sien
        dye(all, "light_gray", "white_tulip", 2, true);
        dye(all, "lime", "sea_pickle", 2, true);
        dye(all, "orange", "orange_tulip", 2, true);
        dye(all, "orange", "torchflower", 2, true);
        dye(all, "magenta", "allium", 2, true);
        dye(all, "pink", "pink_tulip", 2, true);
        dye(all, "pink", "pink_petals", 2, true);
        dye(all, "red", "beetroot", 2, true);
        dye(all, "red", "poppy", 2, true);
        dye(all, "red", "red_tulip", 2, true);
        dye(all, "yellow", "dandelion", 2, true);
        dye(all, "white", "bone_meal", 2, true);
        dye(all, "white", "lily_of_the_valley", 2, true);

        // Purificateur : le x3 de Mekanism. Les metaux suivent les rapports de Piko ; les debris antiques donnent 3 fragments, comme
        // concasseur (3 fragments sales) puis enrichissement.
        for (String metal : METALS) {
            all.add(mek(PikoMachineRecipeKinds.PURIFYING, metal + "_ingot_from_ore", "mekanism:ingot_" + metal, 3, in("#c:ores/" + metal, 1)));
            all.add(mek(PikoMachineRecipeKinds.PURIFYING, metal + "_ingot_from_raw", "mekanism:ingot_" + metal, 3,
                    in("#c:raw_materials/" + metal, 2)));
        }
        all.add(mek(PikoMachineRecipeKinds.PURIFYING, "netherite_scrap_from_ancient_debris", "minecraft:netherite_scrap", 3,
                in("#c:ores/netherite_scrap", 1)));

        // Presse : la chambre d'enrichissement qui compacte (poudre → gemme, granules de PEHD, sciure)
        pressing(all, "coal_from_dust", "#c:dusts/coal", 1, "minecraft:coal", 1);
        pressing(all, "charcoal_from_dust", "#c:dusts/charcoal", 1, "minecraft:charcoal", 1);
        pressing(all, "diamond_from_dust", "#c:dusts/diamond", 1, "minecraft:diamond", 1);
        pressing(all, "emerald_from_dust", "#c:dusts/emerald", 1, "minecraft:emerald", 1);
        pressing(all, "lapis_lazuli_from_dust", "#c:dusts/lapis", 1, "minecraft:lapis_lazuli", 1);
        pressing(all, "quartz_from_dust", "#c:dusts/quartz", 1, "minecraft:quartz", 1);
        pressing(all, "fluorite_from_dust", "#c:dusts/fluorite", 1, "mekanism:fluorite_gem", 1);
        pressing(all, "hdpe_sheet", "mekanism:hdpe_pellet", 3, "mekanism:hdpe_sheet", 1);
        pressing(all, "charcoal_dust_from_sawdust", "#c:dusts/wood", 8, "mekanism:dust_charcoal", 1);

        // Fondoir : l'infuseur metallurgique (10 mB d'infusion = 1 poudre ou 1 redstone) et le compresseur a osmium (200 mB = 1 lingot).
        // Pas le fer enrichi ni l'acier : Piko fait deja l'acier pour un quart de charbon, et « fer + charbon » croiserait sa recette.
        all.add(alloying("infused_alloy", "mekanism:alloy_infused", 1, in("#c:ingots/copper", 1), in("#c:dusts/redstone", 1)));
        all.add(alloying("reinforced_alloy", "mekanism:alloy_reinforced", 1, in("#mekanism:alloys/infused", 1), in("#c:dusts/diamond", 2)));
        all.add(alloying("atomic_alloy", "mekanism:alloy_atomic", 1, in("#mekanism:alloys/reinforced", 1),
                in("#c:dusts/refined_obsidian", 4)));
        all.add(alloying("refined_obsidian_dust", "mekanism:dust_refined_obsidian", 1, in("#c:dusts/obsidian", 1), in("#c:dusts/diamond", 1)));
        all.add(alloying("bronze_ingot", "mekanism:ingot_bronze", 4, in("#c:ingots/copper", 3), in("#c:dusts/tin", 1)));
        all.add(alloying("bronze_dust", "mekanism:dust_bronze", 4, in("#c:dusts/copper", 3), in("#c:dusts/tin", 1)));
        all.add(alloying("refined_obsidian_ingot", "mekanism:ingot_refined_obsidian", 1, in("#c:dusts/refined_obsidian", 1),
                in("#c:ingots/osmium", 1)));
        all.add(alloying("refined_glowstone_ingot", "mekanism:ingot_refined_glowstone", 1, in("#c:dusts/glowstone", 1),
                in("#c:ingots/osmium", 1)));
        all.add(alloying("netherite_dust", "mekanism:dust_netherite", 1, in("minecraft:netherite_scrap", 4), in("#c:dusts/gold", 4)));
        return List.copyOf(all);
    }

    private static Input in(String id, int count) {
        return new Input(id, count);
    }

    private static Recipe mek(PikoMachineRecipeKinds kind, String name, String result, int count, Input... inputs) {
        return new Recipe(MEKANISM, kind, "mekanism/" + name, result, count, List.of(inputs));
    }

    /** Une recette du broyeur : {@code inputs} fois {@code input} donnent {@code count} fois {@code result}. */
    private static Recipe crushing(String name, String input, int inputs, String result, int count) {
        return mek(PikoMachineRecipeKinds.CRUSHING, name, result, count, in(input, inputs));
    }

    private static void pressing(List<Recipe> all, String name, String input, int inputs, String result, int count) {
        all.add(mek(PikoMachineRecipeKinds.PRESSING, name, result, count, in(input, inputs)));
    }

    private static Recipe alloying(String name, String result, int count, Input first, Input second) {
        return mek(PikoMachineRecipeKinds.ALLOYING, name, result, count, first, second);
    }

    /**
     * Un minerai de gemme ou de charbon : 1 minerai du tag → {@code count}. Avec Create, le minerai de pierre passe par sa propre
     * recette (Mekanism y rend plus) et ceux des abimes par celle de Create.
     */
    private static void ores(List<Recipe> all, String ore, String result, int count) {
        String name = result.substring(result.indexOf(':') + 1);
        all.add(crushing(name + "_from_ore", "#c:ores/" + ore, 1, result, count).unless(CREATE));
        all.add(crushing(name + "_from_stone_ore", "minecraft:" + ore + "_ore", 1, result, count).with(CREATE));
    }

    /** Un colorant de la chambre d'enrichissement ; {@code createKeeps} : Create en donne autant, et garde le sien. */
    private static void dye(List<Recipe> all, String color, String plant, int count, boolean createKeeps) {
        Recipe recipe = crushing(color + "_dye_from_" + plant, "minecraft:" + plant, 1, "minecraft:" + color + "_dye", count);
        all.add(createKeeps ? recipe.unless(CREATE) : recipe);
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        return PikoCreateRecipes.write(output, cache, ALL);
    }

    @Override
    public String getName() {
        return "Piko : recettes de Mekanism dans les machines Piko";
    }
}

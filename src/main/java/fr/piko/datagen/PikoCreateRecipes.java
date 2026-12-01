package fr.piko.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.piko.Piko;
import fr.piko.recipe.PikoMachineRecipeKinds;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

/**
 * Les recettes de Create faites par les machines Piko (laiton au fondoir, plaques a la presse, zinc au broyeur et au purificateur...),
 * ecrites a la main en JSON comme {@link PikoMysticalData} : la generation peut tourner sans Create, donc sans ses objets. Chaque recette
 * est gardee par {@code neoforge:mod_loaded} : elle n'existe que si le mod dont elle reprend la recette est charge, meme quand son
 * resultat est vanilla (minerais doubles, colorants du moulin...).
 *
 * <p>Les quantites reprennent la moyenne de Create arrondie vers le bas, sans hasard (une machine Piko n'a qu'un resultat), et les
 * rapports des metaux de Piko (minerai → 2 poudres, 3 bruts → 4, purificateur : minerai → 3 lingots, 2 bruts → 3). Quand la moyenne
 * n'est pas entiere, la recette prend 2 a 4 objets pour tomber juste (4 minerais de charbon → 7 charbons) ; les produits secondaires
 * de Create (pepites d'experience, pierre rendue, colorant d'une autre couleur) sont perdus.
 */
public class PikoCreateRecipes implements DataProvider {
    private static final String CREATE = "create";
    private static final String ADDITIONS = "createaddition";
    /** Mekanism donne mieux sur certaines entrees ({@link PikoMekanismRecipes}) : la recette de Create s'efface alors devant la sienne. */
    private static final String MEKANISM = "mekanism";

    /** Un ingredient : un tag ({@code #c:ingots/zinc}) ou un objet ({@code create:pulp}), et sa quantite. */
    public record Input(String id, int count) {}

    /**
     * Une recette de machine Piko reprise d'un mod : elle n'existe que si tous les mods de {@code mods} sont charges (le premier est
     * celui qu'elle reprend) et aucun de {@code unless} (un autre mod en donne une meilleure sur la meme entree).
     */
    public record Recipe(List<String> mods, List<String> unless, PikoMachineRecipeKinds kind, String name, String result, int count,
            List<Input> inputs) {
        public Recipe(String modid, PikoMachineRecipeKinds kind, String name, String result, int count, List<Input> inputs) {
            this(List.of(modid), List.of(), kind, name, result, count, inputs);
        }

        public ResourceLocation id() {
            return Piko.id(kind.id() + "/" + name);
        }

        /** Le mod dont la recette est reprise. */
        public String modid() {
            return mods.getFirst();
        }

        /** La recette existe-t-elle avec ces mods charges ? */
        public boolean active(Predicate<String> loaded) {
            return mods.stream().allMatch(loaded) && unless.stream().noneMatch(loaded);
        }

        /** La meme recette, qui demande aussi {@code modid}. */
        public Recipe with(String modid) {
            return new Recipe(append(mods, modid), unless, kind, name, result, count, inputs);
        }

        /** La meme recette, qui disparait quand {@code modid} est charge. */
        public Recipe unless(String modid) {
            return new Recipe(mods, append(unless, modid), kind, name, result, count, inputs);
        }

        private static List<String> append(List<String> list, String value) {
            List<String> copy = new ArrayList<>(list);
            copy.add(value);
            return List.copyOf(copy);
        }
    }

    public static final List<Recipe> ALL = List.of(
            // Fondoir : le laiton et l'alliage d'andesite du malaxeur de Create
            new Recipe(CREATE, PikoMachineRecipeKinds.ALLOYING, "brass_ingot", "create:brass_ingot", 2,
                    List.of(in("#c:ingots/copper"), in("#c:ingots/zinc"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.ALLOYING, "andesite_alloy", "create:andesite_alloy", 1,
                    List.of(in("minecraft:andesite"), in("#c:nuggets/iron"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.ALLOYING, "andesite_alloy_from_zinc", "create:andesite_alloy", 1,
                    List.of(in("minecraft:andesite"), in("#c:nuggets/zinc"))),
            // Presse : les plaques de la presse mecanique, le carton et le papier
            new Recipe(CREATE, PikoMachineRecipeKinds.PRESSING, "iron_sheet", "create:iron_sheet", 1, List.of(in("#c:ingots/iron"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.PRESSING, "golden_sheet", "create:golden_sheet", 1, List.of(in("#c:ingots/gold"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.PRESSING, "copper_sheet", "create:copper_sheet", 1, List.of(in("#c:ingots/copper"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.PRESSING, "brass_sheet", "create:brass_sheet", 1, List.of(in("#c:ingots/brass"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.PRESSING, "cardboard", "create:cardboard", 1, List.of(in("create:pulp"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.PRESSING, "paper_from_sugar_cane", "minecraft:paper", 1, List.of(in("minecraft:sugar_cane"))),
            // Broyeur : le zinc concasse (il cuit au four electrique), les pierres a minerai de Create (tags du recyclage de Create)
            new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, "crushed_zinc_from_ore", "create:crushed_raw_zinc", 2, List.of(in("#c:ores/zinc"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, "crushed_zinc_from_raw", "create:crushed_raw_zinc", 4,
                    List.of(in("#c:raw_materials/zinc", 3))),
            new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, "crushed_zinc_from_asurine", "create:crushed_raw_zinc", 1,
                    List.of(in("#create:stone_types/asurine", 3))),
            new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, "crushed_iron_from_crimsite", "create:crushed_raw_iron", 2,
                    List.of(in("#create:stone_types/crimsite", 5))),
            new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, "crushed_gold_from_ochrum", "create:crushed_raw_gold", 1,
                    List.of(in("#create:stone_types/ochrum", 5))),
            new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, "crushed_copper_from_veridium", "create:crushed_raw_copper", 4,
                    List.of(in("#create:stone_types/veridium", 5))),
            new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, "cinder_flour", "create:cinder_flour", 3, List.of(in("minecraft:netherrack", 2))),
            // Create rend l'obsidienne 3 fois sur 4 : 4 poudres par bloc en moyenne
            new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, "powdered_obsidian", "create:powdered_obsidian", 4, List.of(in("minecraft:obsidian"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, "wheat_flour", "create:wheat_flour", 3, List.of(in("minecraft:wheat", 2))),
            // Purificateur : le zinc comme les autres metaux, et le quartz rose poli (papier de verre de Create). Les concasses de Create
            // n'y entrent pas : broyeur puis purificateur donneraient plus de lingots que le purificateur seul.
            new Recipe(CREATE, PikoMachineRecipeKinds.PURIFYING, "zinc_ingot_from_ore", "create:zinc_ingot", 3, List.of(in("#c:ores/zinc"))),
            new Recipe(CREATE, PikoMachineRecipeKinds.PURIFYING, "zinc_ingot_from_raw", "create:zinc_ingot", 3, List.of(in("#c:raw_materials/zinc", 2))),
            new Recipe(CREATE, PikoMachineRecipeKinds.PURIFYING, "polished_rose_quartz", "create:polished_rose_quartz", 1,
                    List.of(in("create:rose_quartz"))),
            // Assembleur : le mecanisme de precision (Create : 5 tours a 80 % de reussite, environ 6 roues de chaque sorte)
            new Recipe(CREATE, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "precision_mechanism", "create:precision_mechanism", 1,
                    List.of(in("#c:plates/gold"), in("create:cogwheel", 5), in("create:large_cogwheel", 5))),
            // Create Crafts & Additions : plaques de zinc et d'electrum, electrum au fondoir (or + argent, comme son malaxeur)
            new Recipe(ADDITIONS, PikoMachineRecipeKinds.PRESSING, "zinc_sheet", "createaddition:zinc_sheet", 1, List.of(in("#c:ingots/zinc"))),
            new Recipe(ADDITIONS, PikoMachineRecipeKinds.PRESSING, "electrum_sheet", "createaddition:electrum_sheet", 1,
                    List.of(in("#c:ingots/electrum"))),
            new Recipe(ADDITIONS, PikoMachineRecipeKinds.ALLOYING, "electrum_ingot", "createaddition:electrum_ingot", 2,
                    List.of(in("#c:ingots/gold"), in("#c:ingots/silver"))),
            // Broyeur : les recettes de Create sur des objets vanilla. Les entrees sont les objets de Create, pas les tags : le
            // minerai des abimes rend plus que celui de pierre. Le minerai d'or du Nether n'y est pas : il est dans #c:ores/gold, que
            // le broyeur Piko change deja en 2 poudres d'or (autant que les 18 pepites de Create). Avec Mekanism, celles qui rendent
            // moins que la sienne s'effacent : minerais de pierre, redstone, blaze, glowstone, laine, os et grandes fleurs.
            crushing("coal_from_ore", "minecraft:coal_ore", 4, "minecraft:coal", 7).unless(MEKANISM),
            crushing("coal_from_deepslate_ore", "minecraft:deepslate_coal_ore", 4, "minecraft:coal", 9),
            crushing("diamond_from_ore", "minecraft:diamond_ore", 4, "minecraft:diamond", 7).unless(MEKANISM),
            crushing("diamond_from_deepslate_ore", "minecraft:deepslate_diamond_ore", 4, "minecraft:diamond", 9),
            crushing("emerald_from_ore", "minecraft:emerald_ore", 4, "minecraft:emerald", 7).unless(MEKANISM),
            crushing("emerald_from_deepslate_ore", "minecraft:deepslate_emerald_ore", 4, "minecraft:emerald", 9),
            crushing("lapis_lazuli_from_ore", "minecraft:lapis_ore", 2, "minecraft:lapis_lazuli", 21).unless(MEKANISM),
            crushing("lapis_lazuli_from_deepslate_ore", "minecraft:deepslate_lapis_ore", 2, "minecraft:lapis_lazuli", 25),
            crushing("redstone_from_ore", "minecraft:redstone_ore", 2, "minecraft:redstone", 13).unless(MEKANISM),
            crushing("redstone_from_deepslate_ore", "minecraft:deepslate_redstone_ore", 2, "minecraft:redstone", 15).unless(MEKANISM),
            crushing("quartz_from_ore", "minecraft:nether_quartz_ore", 4, "minecraft:quartz", 9),
            crushing("gold_nugget_from_gilded_blackstone", "minecraft:gilded_blackstone", 1, "minecraft:gold_nugget", 18),
            crushing("blaze_powder", "minecraft:blaze_rod", 4, "minecraft:blaze_powder", 15).unless(MEKANISM),
            crushing("glowstone_dust", "minecraft:glowstone", 2, "minecraft:glowstone_dust", 7).unless(MEKANISM),
            crushing("amethyst_shard_from_block", "minecraft:amethyst_block", 2, "minecraft:amethyst_shard", 7),
            crushing("amethyst_shard_from_cluster", "minecraft:amethyst_cluster", 2, "minecraft:amethyst_shard", 15),
            crushing("string_from_wool", "#minecraft:wool", 2, "minecraft:string", 5).unless(MEKANISM),
            // Moulin de Create : os, fleurs et plantes vers les colorants. Pas le charbon, le charbon de bois ni le lapis : une chaine
            // de tremies qui pousse tout dans le broyeur en ferait du colorant.
            crushing("bone_meal", "minecraft:bone", 4, "minecraft:bone_meal", 15).unless(MEKANISM),
            crushing("magenta_dye_from_allium", "minecraft:allium", 1, "minecraft:magenta_dye", 2),
            crushing("light_gray_dye_from_azure_bluet", "minecraft:azure_bluet", 1, "minecraft:light_gray_dye", 2),
            crushing("light_blue_dye_from_blue_orchid", "minecraft:blue_orchid", 1, "minecraft:light_blue_dye", 2),
            crushing("blue_dye_from_cornflower", "minecraft:cornflower", 1, "minecraft:blue_dye", 2),
            crushing("yellow_dye_from_dandelion", "minecraft:dandelion", 1, "minecraft:yellow_dye", 2),
            crushing("magenta_dye_from_lilac", "minecraft:lilac", 4, "minecraft:magenta_dye", 13).unless(MEKANISM),
            crushing("white_dye_from_lily_of_the_valley", "minecraft:lily_of_the_valley", 1, "minecraft:white_dye", 2),
            crushing("orange_dye_from_orange_tulip", "minecraft:orange_tulip", 1, "minecraft:orange_dye", 2),
            crushing("light_gray_dye_from_oxeye_daisy", "minecraft:oxeye_daisy", 1, "minecraft:light_gray_dye", 2),
            crushing("pink_dye_from_peony", "minecraft:peony", 4, "minecraft:pink_dye", 13).unless(MEKANISM),
            crushing("pink_dye_from_pink_petals", "minecraft:pink_petals", 1, "minecraft:pink_dye", 2),
            crushing("pink_dye_from_pink_tulip", "minecraft:pink_tulip", 1, "minecraft:pink_dye", 2),
            crushing("cyan_dye_from_pitcher_plant", "minecraft:pitcher_plant", 1, "minecraft:cyan_dye", 4),
            crushing("red_dye_from_poppy", "minecraft:poppy", 1, "minecraft:red_dye", 2),
            crushing("red_dye_from_red_tulip", "minecraft:red_tulip", 1, "minecraft:red_dye", 2),
            crushing("red_dye_from_rose_bush", "minecraft:rose_bush", 2, "minecraft:red_dye", 7).unless(MEKANISM),
            crushing("yellow_dye_from_sunflower", "minecraft:sunflower", 4, "minecraft:yellow_dye", 13).unless(MEKANISM),
            crushing("orange_dye_from_torchflower", "minecraft:torchflower", 1, "minecraft:orange_dye", 2),
            crushing("white_dye_from_white_tulip", "minecraft:white_tulip", 1, "minecraft:white_dye", 2),
            crushing("black_dye_from_wither_rose", "minecraft:wither_rose", 1, "minecraft:black_dye", 2),
            crushing("red_dye_from_beetroot", "minecraft:beetroot", 1, "minecraft:red_dye", 2),
            crushing("green_dye_from_cactus", "minecraft:cactus", 1, "minecraft:green_dye", 2),
            crushing("brown_dye_from_cocoa_beans", "minecraft:cocoa_beans", 1, "minecraft:brown_dye", 2),
            crushing("lime_dye_from_sea_pickle", "minecraft:sea_pickle", 1, "minecraft:lime_dye", 2),
            crushing("black_dye_from_ink_sac", "minecraft:ink_sac", 1, "minecraft:black_dye", 2),
            crushing("white_dye_from_bone_meal", "minecraft:bone_meal", 1, "minecraft:white_dye", 2),
            crushing("green_dye_from_fern", "minecraft:fern", 1, "minecraft:green_dye", 1),
            crushing("green_dye_from_large_fern", "minecraft:large_fern", 2, "minecraft:green_dye", 5));

    private final PackOutput output;

    public PikoCreateRecipes(PackOutput output) {
        this.output = output;
    }

    private static Input in(String id) {
        return new Input(id, 1);
    }

    private static Input in(String id, int count) {
        return new Input(id, count);
    }

    /** Une recette du broyeur de Create : {@code inputs} fois {@code input} donnent {@code count} fois {@code result}. */
    private static Recipe crushing(String name, String input, int inputs, String result, int count) {
        return new Recipe(CREATE, PikoMachineRecipeKinds.CRUSHING, name, result, count, List.of(in(input, inputs)));
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        return write(output, cache, ALL);
    }

    /** Ecrit chaque recette sous data/piko/recipe/<machine>/<nom>.json. */
    static CompletableFuture<?> write(PackOutput output, CachedOutput cache, List<Recipe> recipes) {
        Path root = output.getOutputFolder(PackOutput.Target.DATA_PACK).resolve(Piko.MOD_ID).resolve("recipe");
        List<CompletableFuture<?>> writes = new ArrayList<>();
        for (Recipe recipe : recipes) {
            writes.add(DataProvider.saveStable(cache, json(recipe), root.resolve(recipe.kind().id()).resolve(recipe.name() + ".json")));
        }
        return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
    }

    private static JsonObject modLoaded(String modid) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:mod_loaded");
        condition.addProperty("modid", modid);
        return condition;
    }

    /** Le format de {@link fr.piko.recipe.MachineRecipeSerializer}, garde par les mods requis et par l'absence de ceux qui l'effacent. */
    private static JsonObject json(Recipe recipe) {
        JsonArray conditions = new JsonArray();
        for (String modid : recipe.mods()) {
            conditions.add(modLoaded(modid));
        }
        for (String modid : recipe.unless()) {
            JsonObject not = new JsonObject();
            not.addProperty("type", "neoforge:not");
            not.add("value", modLoaded(modid));
            conditions.add(not);
        }
        JsonArray ingredients = new JsonArray();
        for (Input input : recipe.inputs()) {
            JsonObject ingredient = new JsonObject();
            boolean tag = input.id().startsWith("#");
            ingredient.addProperty(tag ? "tag" : "item", tag ? input.id().substring(1) : input.id());
            ingredient.addProperty("count", input.count());
            ingredients.add(ingredient);
        }
        JsonObject result = new JsonObject();
        result.addProperty("count", recipe.count());
        result.addProperty("id", recipe.result());
        JsonObject json = new JsonObject();
        json.add("neoforge:conditions", conditions);
        json.addProperty("type", "piko:" + recipe.kind().id());
        json.add("ingredients", ingredients);
        json.add("result", result);
        return json;
    }

    @Override
    public String getName() {
        return "Piko : recettes de Create dans les machines Piko";
    }
}

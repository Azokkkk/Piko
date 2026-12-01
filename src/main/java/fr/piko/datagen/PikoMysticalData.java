package fr.piko.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.piko.compat.mystical.MysticalCompat;
import fr.piko.compat.mystical.PikoCrops;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;

/**
 * Les fichiers des graines de Mystical Agriculture (compat/mystical), ecrits a la main en JSON : la generation tourne sans Mystical
 * Agriculture, donc sans ses objets, et les generateurs de recettes et de modeles de Minecraft n'acceptent que des objets enregistres.
 *
 * <ul>
 *   <li>donnees : les recettes essence → ressource et celle de la graine stellaire de fabrication, gardees par {@code neoforge:mod_loaded}
 *   (les conditions de Mystical Agriculture seraient inconnues sans lui) ;</li>
 *   <li>ressources : les etats et modeles des plantes, graines et essences, dans l'espace de noms de Mystical Agriculture, qui les enregistre
 *   (comme Mystical Agradditions pour son etoile du Nether) ; et les fleurs vierges du type stellaire, que son {@code ModelHandler} demande
 *   pour chaque type de culture.</li>
 * </ul>
 */
public class PikoMysticalData implements DataProvider {
    private static final String MA = MysticalCompat.MOD_ID;
    private final PackOutput output;
    private final boolean assets;

    public PikoMysticalData(PackOutput output, boolean assets) {
        this.output = output;
        this.assets = assets;
    }

    @Override
    public CompletableFuture<?> run(CachedOutput cache) {
        List<CompletableFuture<?>> writes = new ArrayList<>();
        if (assets) {
            Path root = output.getOutputFolder(PackOutput.Target.RESOURCE_PACK).resolve(MA);
            for (PikoCrops.Crop crop : PikoCrops.ALL) {
                writes.add(DataProvider.saveStable(cache, blockState(crop), root.resolve("blockstates/" + crop.blockPath() + ".json")));
                writes.add(DataProvider.saveStable(cache, flower(crop), root.resolve("models/block/" + crop.blockPath() + ".json")));
                writes.add(DataProvider.saveStable(cache, flatItem("piko:item/mystical/" + crop.name() + "_seeds"),
                        root.resolve("models/item/" + crop.seedsPath() + ".json")));
                writes.add(DataProvider.saveStable(cache, flatItem("piko:item/mystical/" + crop.name() + "_essence"),
                        root.resolve("models/item/" + crop.essencePath() + ".json")));
            }
            for (String blank : List.of("flower_ingot", "flower_rock", "flower_dust", "flower_face")) {
                writes.add(DataProvider.saveStable(cache, matureCrop(MA + ":block/" + blank),
                        root.resolve("models/block/" + blank + "_stellar.json")));
            }
        } else {
            Path root = output.getOutputFolder(PackOutput.Target.DATA_PACK).resolve("piko/recipe/mystical");
            for (PikoCrops.Crop crop : PikoCrops.ALL) {
                writes.add(DataProvider.saveStable(cache, essenceRecipe(crop), root.resolve(crop.name() + "_from_essence.json")));
            }
            writes.add(DataProvider.saveStable(cache, seedBaseRecipe(), root.resolve("stellar_seed_base.json")));
        }
        return CompletableFuture.allOf(writes.toArray(CompletableFuture[]::new));
    }

    /** Les 7 premiers ages sont les tiges de Mystical Agriculture ; le dernier, la fleur de la ressource. */
    private static JsonObject blockState(PikoCrops.Crop crop) {
        JsonObject variants = new JsonObject();
        for (int age = 0; age < 7; age++) {
            variants.add("age=" + age, model(MA + ":block/mystical_resource_crop_" + age));
        }
        variants.add("age=7", model(MA + ":block/" + crop.blockPath()));
        JsonObject json = new JsonObject();
        json.add("variants", variants);
        return json;
    }

    private static JsonObject flower(PikoCrops.Crop crop) {
        return matureCrop("piko:block/mystical/" + crop.name() + "_flower");
    }

    private static JsonObject matureCrop(String flower) {
        JsonObject textures = new JsonObject();
        textures.addProperty("flower", flower);
        JsonObject json = new JsonObject();
        json.addProperty("parent", MA + ":block/mystical_resource_crop_7");
        json.add("textures", textures);
        return json;
    }

    private static JsonObject flatItem(String texture) {
        JsonObject textures = new JsonObject();
        textures.addProperty("layer0", texture);
        JsonObject json = new JsonObject();
        json.addProperty("parent", "minecraft:item/generated");
        json.add("textures", textures);
        return json;
    }

    private static JsonObject model(String model) {
        JsonObject json = new JsonObject();
        json.addProperty("model", model);
        return json;
    }

    /** 8 essences en anneau (ou 9 pour la ressource la plus rare), comme les recettes d'essence de Mystical Agriculture. */
    private static JsonObject essenceRecipe(PikoCrops.Crop crop) {
        JsonObject key = new JsonObject();
        key.add("E", item(MA + ":" + crop.essencePath()));
        String middle = crop.essences() == 9 ? "EEE" : "E E";
        return shaped(key, List.of("EEE", middle, "EEE"), BuiltInRegistries.ITEM.getKey(crop.result().get()).toString(), crop.count());
    }

    /**
     * La graine stellaire de fabrication : la graine de prosperite de Mystical Agriculture, entre deux lingots d'astralium et deux noyaux
     * stellaires (meme forme que sa recette, 4 eclats de prosperite autour d'une graine de ble).
     */
    private static JsonObject seedBaseRecipe() {
        JsonObject key = new JsonObject();
        key.add("S", item("piko:stellar_core"));
        JsonObject astralium = new JsonObject();
        astralium.addProperty("tag", "c:ingots/astralium");
        key.add("A", astralium);
        key.add("X", item(MA + ":prosperity_seed_base"));
        return shaped(key, List.of(" S ", "AXA", " S "), "piko:stellar_seed_base", 1);
    }

    private static JsonObject shaped(JsonObject key, List<String> pattern, String result, int count) {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:mod_loaded");
        condition.addProperty("modid", MA);
        JsonArray conditions = new JsonArray();
        conditions.add(condition);
        JsonArray rows = new JsonArray();
        pattern.forEach(rows::add);
        JsonObject out = new JsonObject();
        out.addProperty("count", count);
        out.addProperty("id", result);
        JsonObject json = new JsonObject();
        json.add("neoforge:conditions", conditions);
        json.addProperty("type", "minecraft:crafting_shaped");
        json.addProperty("category", "misc");
        json.add("key", key);
        json.add("pattern", rows);
        json.add("result", out);
        return json;
    }

    private static JsonObject item(String id) {
        JsonObject json = new JsonObject();
        json.addProperty("item", id);
        return json;
    }

    @Override
    public String getName() {
        return assets ? "Piko : modeles des graines de Mystical Agriculture" : "Piko : recettes des graines de Mystical Agriculture";
    }
}

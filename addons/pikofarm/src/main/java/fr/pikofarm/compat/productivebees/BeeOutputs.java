package fr.pikofarm.compat.productivebees;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.resource.ResourceCatalog;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * Ce que font les abeilles de Productive Bees, sans compiler contre lui : les recettes de la centrifugeuse ({@code outputs}) et
 * de la ruche avancee ({@code results}) sont encodees par leur codec en JSON, et chaque sortie ({@code item}, un ingredient) se relit
 * par le codec des ingredients. Un ingredient personnalise (un rayon, qui porte son abeille) n'est jamais une matiere ; un objet a
 * composants non plus, ni un rayon. Une recette qui ne s'encode pas est sautee. Le rayon d'une centrifugeuse designe sa sortie la plus probable,
 * hors cire : c'est ce qu'il s'analyse (le pont des rayons, R42).
 */
public final class BeeOutputs {
    static final ResourceLocation CENTRIFUGE = ResourceLocation.fromNamespaceAndPath(CombBridge.MOD_ID, "centrifuge");
    static final ResourceLocation BEEHIVE = ResourceLocation.fromNamespaceAndPath(CombBridge.MOD_ID, "advanced_beehive");
    private static final TagKey<Item> WAXES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "waxes"));
    private static final String BEE_TYPE = CombBridge.MOD_ID + ":bee_type";

    /** Les objets que donnent les abeilles, et pour chaque abeille la sortie principale de son rayon. */
    public record Read(List<Item> items, Map<ResourceLocation, Item> combs) {
        public static final Read EMPTY = new Read(List.of(), Map.of());

        public Read {
            items = List.copyOf(items);
            combs = Map.copyOf(combs);
        }
    }

    private BeeOutputs() {}

    /** Lit les recettes du jeu ; a n'appeler que si Productive Bees est la. */
    public static Read read(RecipeManager recipes, HolderLookup.Provider registries) {
        DynamicOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        List<RecipeHolder<?>> holders = new ArrayList<>(recipes.getRecipes());
        holders.sort(Comparator.comparing(RecipeHolder::id));
        List<JsonObject> encoded = new ArrayList<>();
        int skipped = 0;
        for (RecipeHolder<?> holder : holders) {
            ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(holder.value().getType());
            if (!CENTRIFUGE.equals(type) && !BEEHIVE.equals(type)) {
                continue;
            }
            try {
                Optional<JsonElement> json = Recipe.CODEC.encodeStart(ops, holder.value()).result();
                if (json.isPresent() && json.get().isJsonObject()) {
                    encoded.add(json.get().getAsJsonObject());
                } else {
                    skipped++;
                }
            } catch (RuntimeException e) {
                skipped++;
            }
        }
        if (skipped > 0) {
            PikoFarm.LOGGER.warn("PikoFarm : {} recettes de Productive Bees illisibles, sautees", skipped);
        }
        return parse(encoded, ops);
    }

    /** Les sorties de recettes deja en JSON (la forme des fichiers de Productive Bees). */
    static Read parse(List<JsonObject> recipes, DynamicOps<JsonElement> ops) {
        Set<Item> items = new LinkedHashSet<>();
        Map<ResourceLocation, Item> combs = new LinkedHashMap<>();
        for (JsonObject recipe : recipes) {
            try {
                JsonArray outputs = array(recipe, "outputs");
                boolean centrifuge = outputs != null;
                if (outputs == null) {
                    outputs = array(recipe, "results");
                }
                if (outputs == null) {
                    continue;
                }
                Item main = null;
                float best = -1;
                for (JsonElement entry : outputs) {
                    if (!entry.isJsonObject() || !entry.getAsJsonObject().has("item")) {
                        continue;
                    }
                    JsonObject output = entry.getAsJsonObject();
                    Optional<Item> item = resolve(output.get("item"), ops);
                    if (item.isEmpty()) {
                        continue;
                    }
                    items.add(item.get());
                    float chance = output.has("chance") && output.get("chance").isJsonPrimitive() ? output.get("chance").getAsFloat() : 1f;
                    if (!wax(item.get()) && chance > best) {
                        best = chance;
                        main = item.get();
                    }
                }
                ResourceLocation bee = centrifuge ? bee(recipe.get("ingredient")) : null;
                if (bee != null && main != null) {
                    combs.putIfAbsent(bee, main);
                }
            } catch (RuntimeException e) {
                // une recette d'une forme inattendue ne casse pas les autres
            }
        }
        return new Read(new ArrayList<>(items), combs);
    }

    private static JsonArray array(JsonObject recipe, String key) {
        return recipe.has(key) && recipe.get(key).isJsonArray() ? recipe.getAsJsonArray(key) : null;
    }

    /**
     * L'objet d'une sortie : un ingredient d'objet ou d'etiquette (l'objet prefere), jamais un ingredient personnalise. Chez le client,
     * une etiquette de plusieurs objets arrive en tableau de ses objets (le reseau envoie la liste) : le meme objet prefere en sort.
     */
    private static Optional<Item> resolve(JsonElement json, DynamicOps<JsonElement> ops) {
        boolean plain = json.isJsonObject() && !json.getAsJsonObject().has("type");
        if (json.isJsonArray()) {
            plain = json.getAsJsonArray().size() > 0;
            for (JsonElement value : json.getAsJsonArray()) {
                plain &= value.isJsonObject() && !value.getAsJsonObject().has("type");
            }
        }
        if (!plain) {
            return Optional.empty();
        }
        Optional<Ingredient> ingredient = Ingredient.CODEC.parse(ops, json).result();
        if (ingredient.isEmpty()) {
            return Optional.empty();
        }
        List<Item> items = Arrays.stream(ingredient.get().getItems()).filter(stack -> stack.getComponentsPatch().isEmpty())
                .map(ItemStack::getItem).filter(item -> item != Items.AIR && item != Items.BARRIER).distinct().toList();
        Item item = ResourceCatalog.preferred(items);
        return item == null || comb(item) ? Optional.empty() : Optional.of(item);
    }

    /** Un rayon de Productive Bees (configurable ou non) : un intermediaire de la ferme, jamais une matiere ; il s'analyse par le pont. */
    static boolean comb(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return id.getNamespace().equals(CombBridge.MOD_ID) && id.getPath().contains("honeycomb");
    }

    /** L'abeille d'un ingredient de rayon : son composant {@code productivebees:bee_type}. */
    private static ResourceLocation bee(JsonElement ingredient) {
        if (ingredient == null || !ingredient.isJsonObject() || !ingredient.getAsJsonObject().has("components")) {
            return null;
        }
        JsonElement components = ingredient.getAsJsonObject().get("components");
        if (!components.isJsonObject() || !components.getAsJsonObject().has(BEE_TYPE)) {
            return null;
        }
        return ResourceLocation.tryParse(components.getAsJsonObject().get(BEE_TYPE).getAsString());
    }

    private static boolean wax(Item item) {
        return item.builtInRegistryHolder().is(WAXES) || BuiltInRegistries.ITEM.getKey(item).getPath().equals("wax");
    }
}

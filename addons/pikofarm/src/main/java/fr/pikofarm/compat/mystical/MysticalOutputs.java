package fr.pikofarm.compat.mystical;

import com.blakebr0.mysticalagriculture.api.MysticalAgricultureAPI;
import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.api.crop.CropTier;
import fr.pikofarm.resource.FarmOutput;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MilkBucketItem;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Ce que font les cultures de Mystical Agriculture : chaque recette d'atelier qui prend au moins une essence de culture activee
 * et aucune essence de palier (l'inferium et les suivants sont la monnaie de Mystical : ses outils, son charbon). Les autres ingredients
 * (le crane vierge d'un crane, la poudre du beton, la fiole du miel) restent a Mystical. Un objet qui s'use (outil, armure) ou un seau
 * (un liquide) n'est jamais une matiere. Le palier est le plus haut des essences ; le nombre par cycle, les objets de la recette divises
 * par ses essences. A n'appeler que si Mystical est charge : cette classe nomme son API.
 */
public final class MysticalOutputs {
    public static final String MOD_ID = "mysticalagriculture";

    private MysticalOutputs() {}

    /** L'essence de l'autel d'eveil : au-dessus du supremium, sans palier de culture a elle. */
    static final ResourceLocation AWAKENED_SUPREMIUM = ResourceLocation.fromNamespaceAndPath(MOD_ID, "awakened_supremium_essence");

    /** Les essences de palier (inferium, prudentium...) et leur palier ; le supremium eveille, un palier au-dessus du plus haut. */
    public static Map<Item, Integer> tierEssences() {
        Map<Item, Integer> out = new HashMap<>();
        int highest = 0;
        for (CropTier tier : MysticalAgricultureAPI.getCropRegistry().getTiers()) {
            Item essence = tier.getEssence();
            if (essence != null && essence != Items.AIR) {
                out.put(essence, tier.getValue());
                highest = Math.max(highest, tier.getValue());
            }
        }
        int awakened = highest + 1;
        BuiltInRegistries.ITEM.getOptional(AWAKENED_SUPREMIUM).ifPresent(item -> out.putIfAbsent(item, awakened));
        return out;
    }

    /** Les essences des cultures activees et le palier de leur culture. */
    static Map<Item, Integer> cropEssences() {
        Map<Item, Integer> out = new HashMap<>();
        for (Crop crop : MysticalAgricultureAPI.getCropRegistry().getCrops()) {
            if (!crop.isEnabled() || crop.getTier() == null) {
                continue;
            }
            Item essence = crop.getEssenceItem();
            if (essence != null && essence != Items.AIR) {
                out.merge(essence, crop.getTier().getValue(), Math::min);
            }
        }
        return out;
    }

    public static List<FarmOutput> read(RecipeManager recipes, HolderLookup.Provider registries) {
        Map<Item, Integer> crops = cropEssences();
        Map<Item, Integer> tiers = tierEssences();
        List<RecipeHolder<CraftingRecipe>> holders = new ArrayList<>(recipes.getAllRecipesFor(RecipeType.CRAFTING));
        holders.sort(Comparator.comparing(RecipeHolder::id));
        List<FarmOutput> out = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : holders) {
            try {
                FarmOutput output = output(holder.value(), registries, crops, tiers);
                if (output != null) {
                    out.add(output);
                }
            } catch (RuntimeException e) {
                // une recette d'un autre mod qui refuse d'etre lue ne compte pas
            }
        }
        return out;
    }

    private static FarmOutput output(CraftingRecipe recipe, HolderLookup.Provider registries, Map<Item, Integer> crops,
                                     Map<Item, Integer> tiers) {
        int essences = 0;
        int tier = 0;
        for (Ingredient ingredient : recipe.getIngredients()) {
            if (ingredient.isEmpty()) {
                continue;
            }
            for (ItemStack stack : ingredient.getItems()) {
                if (tiers.containsKey(stack.getItem())) {
                    return null;
                }
            }
            ItemStack[] stacks = ingredient.getItems();
            Integer cropTier = stacks.length == 1 ? crops.get(stacks[0].getItem()) : null;
            if (cropTier != null) {
                tier = Math.max(tier, cropTier);
                essences++;
            }
        }
        if (essences == 0) {
            return null;
        }
        ItemStack result = recipe.getResultItem(registries);
        if (result.isEmpty() || !result.getComponentsPatch().isEmpty() || result.isDamageableItem() || result.getItem() instanceof BucketItem
                || result.getItem() instanceof MilkBucketItem || crops.containsKey(result.getItem()) || tiers.containsKey(result.getItem())) {
            return null;
        }
        return new FarmOutput(result.getItem(), Math.max(1, Math.round((float) result.getCount() / essences)), Math.max(1, tier));
    }
}

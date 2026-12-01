package fr.piko.recipe;

import com.mojang.serialization.MapCodec;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * L'amelioration d'un terminal sans fil (terminal sans fil + etabli + circuit avance, sans forme) : une recette sans forme ordinaire, dont
 * le resultat garde les composants du terminal sans fil de la grille, soit sa liaison, son energie et son nom. Celle d'AE2
 * ({@code network/upgrade_wireless_crafting_terminal}) ne garde rien. Format JSON : celui de {@code minecraft:crafting_shapeless}, sous le
 * type {@code piko:wireless_upgrade}.
 */
public class WirelessUpgradeRecipe extends ShapelessRecipe {
    public WirelessUpgradeRecipe(String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients) {
        super(group, category, result, ingredients);
    }

    /**
     * La meme recette, sous ce type : ce que lisent les codecs, qui reprennent ceux de la recette sans forme vanilla, et ce que la generation
     * des donnees ecrit a partir du constructeur de recettes sans forme vanilla.
     */
    public static WirelessUpgradeRecipe of(ShapelessRecipe base) {
        return new WirelessUpgradeRecipe(base.getGroup(), base.category(), base.getResultItem(RegistryAccess.EMPTY), base.getIngredients());
    }

    /** Le resultat, avec les composants du terminal sans fil de la grille (liaison, energie, nom) ; sans lui, le resultat nu. */
    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = getResultItem(registries);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.is(PikoItems.WIRELESS_TERMINAL.get())) {
                return stack.transmuteCopy(result.getItem(), result.getCount());
            }
        }
        return super.assemble(input, registries);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PikoRecipeTypes.WIRELESS_UPGRADE.get();
    }

    public static final class Serializer implements RecipeSerializer<WirelessUpgradeRecipe> {
        private final MapCodec<WirelessUpgradeRecipe> codec =
                RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(WirelessUpgradeRecipe::of, recipe -> recipe);
        private final StreamCodec<RegistryFriendlyByteBuf, WirelessUpgradeRecipe> streamCodec =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(WirelessUpgradeRecipe::of, recipe -> recipe);

        @Override
        public MapCodec<WirelessUpgradeRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, WirelessUpgradeRecipe> streamCodec() {
            return streamCodec;
        }
    }
}

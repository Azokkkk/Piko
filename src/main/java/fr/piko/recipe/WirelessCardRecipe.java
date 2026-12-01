package fr.piko.recipe;

import com.mojang.serialization.MapCodec;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoRecipeTypes;
import fr.piko.storage.RangeCardItem;
import fr.piko.storage.WirelessReach;
import fr.piko.storage.WirelessTerminalItem;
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
import net.minecraft.world.level.Level;

/**
 * Pose une carte de portee dans un terminal sans fil (simple ou de fabrication) : terminal + carte, sans forme. Le resultat est le terminal
 * de la grille, avec tous ses composants (liaison, energie, nom, grille de fabrication), et la carte du resultat de la recette
 * ({@link PikoDataComponents#WIRELESS_RANGE_CARD}). Refusee si le terminal a deja cette carte ou mieux. La carte interdimensionnelle posee
 * sur un terminal qui avait la carte de portee illimitee la rend : elle reste dans la grille. Format JSON : celui de
 * {@code minecraft:crafting_shapeless}, sous le type {@code piko:wireless_card}.
 */
public class WirelessCardRecipe extends ShapelessRecipe {
    public WirelessCardRecipe(String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients) {
        super(group, category, result, ingredients);
    }

    public static WirelessCardRecipe of(ShapelessRecipe base) {
        return new WirelessCardRecipe(base.getGroup(), base.category(), base.getResultItem(RegistryAccess.EMPTY), base.getIngredients());
    }

    /** La carte que pose cette recette : celle de son resultat. */
    private int card() {
        return WirelessReach.card(getResultItem(RegistryAccess.EMPTY));
    }

    /** Le terminal sans fil de la grille, ou une pile vide. */
    private static ItemStack terminal(CraftingInput input) {
        for (int i = 0; i < input.size(); i++) {
            if (input.getItem(i).getItem() instanceof WirelessTerminalItem) {
                return input.getItem(i);
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return super.matches(input, level) && WirelessReach.card(terminal(input)) < card();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack terminal = terminal(input);
        if (terminal.isEmpty()) {
            return super.assemble(input, registries);
        }
        ItemStack result = terminal.copyWithCount(1);
        result.set(PikoDataComponents.WIRELESS_RANGE_CARD.get(), card());
        return result;
    }

    /** La carte de portee illimitee d'un terminal qui recoit la carte interdimensionnelle revient, a la place de celle-ci. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = super.getRemainingItems(input);
        if (WirelessReach.card(terminal(input)) != WirelessReach.CARD_DIMENSION) {
            return remaining;
        }
        for (int i = 0; i < input.size(); i++) {
            if (input.getItem(i).getItem() instanceof RangeCardItem) {
                remaining.set(i, new ItemStack(PikoItems.INFINITE_RANGE_CARD.get()));
                break;
            }
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PikoRecipeTypes.WIRELESS_CARD.get();
    }

    public static final class Serializer implements RecipeSerializer<WirelessCardRecipe> {
        private final MapCodec<WirelessCardRecipe> codec =
                RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(WirelessCardRecipe::of, recipe -> recipe);
        private final StreamCodec<RegistryFriendlyByteBuf, WirelessCardRecipe> streamCodec =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(WirelessCardRecipe::of, recipe -> recipe);

        @Override
        public MapCodec<WirelessCardRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, WirelessCardRecipe> streamCodec() {
            return streamCodec;
        }
    }
}

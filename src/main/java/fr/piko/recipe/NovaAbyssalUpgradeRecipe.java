package fr.piko.recipe;

import com.mojang.serialization.MapCodec;
import fr.piko.armor.NovaArmorItem;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/**
 * Une piece Nova montee a l'abyssium : la piece Nova et la piece stellaire d'abyssium de la meme case, sans forme. Le resultat
 * est la piece Nova de la grille, avec tous ses composants (energie, modules, nom, enchantements), plus le marqueur {@code piko:abyssal}.
 * La piece stellaire est consommee. Une piece Nova deja d'abyssium ne s'ameliore pas une seconde fois. Format JSON : celui de
 * {@code minecraft:crafting_shapeless}, sous le type {@code piko:nova_abyssal_upgrade}.
 */
public class NovaAbyssalUpgradeRecipe extends ShapelessRecipe {
    public NovaAbyssalUpgradeRecipe(String group, CraftingBookCategory category, ItemStack result, NonNullList<Ingredient> ingredients) {
        super(group, category, result, ingredients);
    }

    /** La meme recette, sous ce type : ce que lisent les codecs et ce qu'ecrit la generation des donnees (voir WirelessUpgradeRecipe). */
    public static NovaAbyssalUpgradeRecipe of(ShapelessRecipe base) {
        return new NovaAbyssalUpgradeRecipe(base.getGroup(), base.category(), base.getResultItem(RegistryAccess.EMPTY), base.getIngredients());
    }

    /** Comme la recette sans forme, sauf avec une piece Nova deja d'abyssium. */
    @Override
    public boolean matches(CraftingInput input, Level level) {
        for (int i = 0; i < input.size(); i++) {
            if (NovaArmorItem.isAbyssal(input.getItem(i))) {
                return false;
            }
        }
        return super.matches(input, level);
    }

    /** La piece Nova de la grille, avec tous ses composants, marquee d'abyssium. */
    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = getResultItem(registries);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.is(result.getItem())) {
                ItemStack upgraded = stack.transmuteCopy(result.getItem(), 1);
                upgraded.set(PikoDataComponents.ABYSSAL.get(), Unit.INSTANCE);
                return upgraded;
            }
        }
        return super.assemble(input, registries);
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return PikoRecipeTypes.NOVA_ABYSSAL_UPGRADE.get();
    }

    public static final class Serializer implements RecipeSerializer<NovaAbyssalUpgradeRecipe> {
        private final MapCodec<NovaAbyssalUpgradeRecipe> codec =
                RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(NovaAbyssalUpgradeRecipe::of, recipe -> recipe);
        private final StreamCodec<RegistryFriendlyByteBuf, NovaAbyssalUpgradeRecipe> streamCodec =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(NovaAbyssalUpgradeRecipe::of, recipe -> recipe);

        @Override
        public MapCodec<NovaAbyssalUpgradeRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, NovaAbyssalUpgradeRecipe> streamCodec() {
            return streamCodec;
        }
    }
}

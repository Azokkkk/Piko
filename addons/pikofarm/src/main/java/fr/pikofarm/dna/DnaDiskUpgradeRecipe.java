package fr.pikofarm.dna;

import com.mojang.serialization.MapCodec;
import fr.pikofarm.registry.FarmComponents;
import fr.pikofarm.registry.FarmRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** Une recette sans forme qui fait passer un disque ADN au disque suivant en gardant ses signatures : rien ne se perd. */
public final class DnaDiskUpgradeRecipe extends ShapelessRecipe {
    public DnaDiskUpgradeRecipe(ShapelessRecipe recipe) {
        super(recipe.getGroup(), recipe.category(), recipe.getResultItem(HolderLookup.Provider.create(java.util.stream.Stream.empty())),
                recipe.getIngredients());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.getItem() instanceof DnaDiskItem) {
                DnaDiskContents contents = stack.get(FarmComponents.DNA_DISK.get());
                if (contents != null) {
                    result.set(FarmComponents.DNA_DISK.get(), contents);
                }
            }
        }
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return FarmRecipes.DNA_DISK_UPGRADE.get();
    }

    /** La forme de fichier de la recette sans forme de Minecraft. */
    public static final class Serializer implements RecipeSerializer<DnaDiskUpgradeRecipe> {
        private static final MapCodec<DnaDiskUpgradeRecipe> CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(DnaDiskUpgradeRecipe::new, recipe -> recipe);
        private static final StreamCodec<RegistryFriendlyByteBuf, DnaDiskUpgradeRecipe> STREAM_CODEC =
                RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(DnaDiskUpgradeRecipe::new, recipe -> recipe);

        @Override
        public MapCodec<DnaDiskUpgradeRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, DnaDiskUpgradeRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}

package fr.piko.api.forge;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/** Une distillation ({@code piko:distilling}) : un objet et {@code water} mB d'eau donnent {@code result}. */
public record DistillingRecipe(Ingredient input, int water, FluidStack result) implements Recipe<SingleRecipeInput> {
    public static final MapCodec<DistillingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(DistillingRecipe::input),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("water").forGetter(DistillingRecipe::water),
            FluidStack.CODEC.fieldOf("result").forGetter(DistillingRecipe::result)
    ).apply(instance, DistillingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DistillingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, DistillingRecipe::input, ByteBufCodecs.VAR_INT, DistillingRecipe::water,
            FluidStack.STREAM_CODEC, DistillingRecipe::result, DistillingRecipe::new);

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return this.input.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ForgeRecipeTypes.DISTILLING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ForgeRecipeTypes.DISTILLING.get();
    }
}

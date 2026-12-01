package fr.piko.api.forge;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.piko.api.fluid.FluidTraits;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Un moulage de la table de moulage ({@code piko:casting}) : avec le moule {@code mold} (il reste dans la table), {@code fluid} donne
 * {@code result}. La quantite de {@code fluid} est le cout du moulage, {@link #MAX_COST} au plus. Le moule doit etre un moule de Piko
 * (a lingot ou a bloc).
 */
public record CastingRecipe(Ingredient mold, FluidStack fluid, ItemStack result) implements Recipe<SingleRecipeInput> {
    /** Le cout maximal d'un moulage : la contenance de la table (un bloc, 1 296 mB). */
    public static final int MAX_COST = 1296;

    public static final MapCodec<CastingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("mold").forGetter(CastingRecipe::mold),
            FluidStack.CODEC.validate(fluid -> fluid.getAmount() <= MAX_COST ? com.mojang.serialization.DataResult.success(fluid)
                    : com.mojang.serialization.DataResult.error(() -> "un moulage coute au plus " + MAX_COST + " mB : " + fluid.getAmount()))
                    .fieldOf("fluid").forGetter(CastingRecipe::fluid),
            ItemStack.CODEC.fieldOf("result").forGetter(CastingRecipe::result)
    ).apply(instance, CastingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CastingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, CastingRecipe::mold, FluidStack.STREAM_CODEC, CastingRecipe::fluid,
            ItemStack.STREAM_CODEC, CastingRecipe::result, CastingRecipe::new);

    /** Vrai si ce moule et ce liquide (lu comme sa source) font ce moulage. */
    public boolean matches(ItemStack mold, Fluid fluid) {
        return this.mold.test(mold) && FluidTraits.source(fluid).isSame(this.fluid.getFluid());
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return mold.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ForgeRecipeTypes.CASTING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ForgeRecipeTypes.CASTING.get();
    }
}

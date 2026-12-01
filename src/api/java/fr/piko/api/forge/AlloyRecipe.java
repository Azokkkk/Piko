package fr.piko.api.forge;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Un alliage de la forge ({@code piko:forge_alloying}). Les quantites sont des <b>parts</b> : 2 parts d'acier et 1 de stellarite
 * donnent 3 parts d'acier stellaire. L'alliage se forme a partir de {@code celsius} degres ; s'il demande du plasma ({@code plasma} &gt; 0),
 * il en consomme {@code plasma} mB par 144 mB produits, et ne se forme pas sans plasma dans la forge. De 1 a 9 liquides en entree.
 */
public record AlloyRecipe(List<FluidStack> inputs, FluidStack result, int celsius, int plasma) implements Recipe<SingleRecipeInput> {
    public static final MapCodec<AlloyRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            FluidStack.CODEC.listOf(1, 9).validate(AlloyRecipe::distinct).fieldOf("inputs").forGetter(AlloyRecipe::inputs),
            FluidStack.CODEC.fieldOf("result").forGetter(AlloyRecipe::result),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("celsius").forGetter(AlloyRecipe::celsius),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("plasma", 0).forGetter(AlloyRecipe::plasma)
    ).apply(instance, AlloyRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, AlloyRecipe> STREAM_CODEC = StreamCodec.composite(
            FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list(9)), AlloyRecipe::inputs, FluidStack.STREAM_CODEC, AlloyRecipe::result,
            ByteBufCodecs.VAR_INT, AlloyRecipe::celsius, ByteBufCodecs.VAR_INT, AlloyRecipe::plasma, AlloyRecipe::new);

    public AlloyRecipe {
        inputs = List.copyOf(inputs);
    }

    /** Chaque liquide une seule fois (le liquide qui coule compte comme sa source) : sinon la forge compterait deux fois la meme reserve. */
    private static com.mojang.serialization.DataResult<List<FluidStack>> distinct(List<FluidStack> inputs) {
        java.util.Set<net.minecraft.world.level.material.Fluid> seen = new java.util.HashSet<>();
        for (FluidStack input : inputs) {
            if (!seen.add(fr.piko.api.fluid.FluidTraits.source(input.getFluid()))) {
                return com.mojang.serialization.DataResult.error(() -> "liquide en double dans un alliage : "
                        + net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(input.getFluid()));
            }
        }
        return com.mojang.serialization.DataResult.success(inputs);
    }

    /** La forge parcourt elle-meme ses alliages : aucun objet ne les declenche. */
    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return false;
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
        return ForgeRecipeTypes.FORGE_ALLOYING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ForgeRecipeTypes.FORGE_ALLOYING.get();
    }
}

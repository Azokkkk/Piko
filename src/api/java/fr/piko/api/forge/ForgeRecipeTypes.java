package fr.piko.api.forge;

import com.mojang.serialization.MapCodec;
import fr.piko.api.PikoApi;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Les quatre types de recettes de datapack de la forge, du moulage et du distillateur, et leurs serialiseurs : {@code piko:melting},
 * {@code piko:forge_alloying}, {@code piko:casting} et {@code piko:distilling}. Piko les enregistre ; un addon n'ecrit que des JSON
 * (ou les produit par sa datagen, avec {@code RecipeOutput#accept}).
 */
public final class ForgeRecipeTypes {
    public static final DeferredHolder<RecipeType<?>, RecipeType<MeltingRecipe>> MELTING =
            DeferredHolder.create(Registries.RECIPE_TYPE, PikoApi.id("melting"));
    public static final DeferredHolder<RecipeType<?>, RecipeType<AlloyRecipe>> FORGE_ALLOYING =
            DeferredHolder.create(Registries.RECIPE_TYPE, PikoApi.id("forge_alloying"));
    public static final DeferredHolder<RecipeType<?>, RecipeType<CastingRecipe>> CASTING =
            DeferredHolder.create(Registries.RECIPE_TYPE, PikoApi.id("casting"));
    public static final DeferredHolder<RecipeType<?>, RecipeType<DistillingRecipe>> DISTILLING =
            DeferredHolder.create(Registries.RECIPE_TYPE, PikoApi.id("distilling"));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MeltingRecipe>> MELTING_SERIALIZER =
            DeferredHolder.create(Registries.RECIPE_SERIALIZER, PikoApi.id("melting"));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<AlloyRecipe>> FORGE_ALLOYING_SERIALIZER =
            DeferredHolder.create(Registries.RECIPE_SERIALIZER, PikoApi.id("forge_alloying"));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CastingRecipe>> CASTING_SERIALIZER =
            DeferredHolder.create(Registries.RECIPE_SERIALIZER, PikoApi.id("casting"));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<DistillingRecipe>> DISTILLING_SERIALIZER =
            DeferredHolder.create(Registries.RECIPE_SERIALIZER, PikoApi.id("distilling"));

    private ForgeRecipeTypes() {}

    /** Un serialiseur fait d'un codec JSON et d'un codec reseau (Piko en cree un par type). */
    public record Serializer<T extends Recipe<?>>(MapCodec<T> codec, StreamCodec<RegistryFriendlyByteBuf, T> streamCodec)
            implements RecipeSerializer<T> {}
}

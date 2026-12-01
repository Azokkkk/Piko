package fr.piko.api.machine;

import fr.piko.api.PikoRegistries;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Un genre de recette de machine ({@code piko:crushing}, {@code piko:alloying}...) : un type de recette et son serialiseur, ranges
 * dans le registre {@code piko:machine_recipe_kind}. Une machine d'addon declare son genre par {@link #register}.
 */
public final class MachineRecipeKind {
    private final Supplier<RecipeType<MachineRecipe>> type;
    private final Supplier<MachineRecipeSerializer> serializer;
    private final Optional<RecipePage> page;

    private MachineRecipeKind(Supplier<RecipeType<MachineRecipe>> type, Supplier<MachineRecipeSerializer> serializer, Optional<RecipePage> page) {
        this.type = type;
        this.serializer = serializer;
        this.page = page;
    }

    /** Le type de recette vanilla de ce genre, au meme identifiant. */
    public RecipeType<MachineRecipe> type() {
        return type.get();
    }

    /** Le serialiseur de ce genre, au meme identifiant. */
    public MachineRecipeSerializer serializer() {
        return serializer.get();
    }

    /** La description de la page JEI de ce genre, pour quand aucune machine de traitement ne le travaille ; vide pour ceux de Piko. */
    public Optional<RecipePage> page() {
        return page;
    }

    /**
     * Enregistre d'un coup le type de recette, le serialiseur et le genre sous {@code <espace>:<name>}. Les trois registres doivent
     * avoir le meme espace de noms. Le JSON d'une recette de ce genre s'ecrit
     * {@code {"type": "<espace>:<name>", "ingredients": [...], "result": {...}, "time": 200}}.
     */
    public static DeferredHolder<MachineRecipeKind, MachineRecipeKind> register(DeferredRegister<MachineRecipeKind> kinds,
            DeferredRegister<RecipeType<?>> types, DeferredRegister<RecipeSerializer<?>> serializers, String name) {
        return register(kinds, types, serializers, name, Optional.empty());
    }

    /** Comme {@link #register(DeferredRegister, DeferredRegister, DeferredRegister, String)}, avec la description de sa page JEI. */
    public static DeferredHolder<MachineRecipeKind, MachineRecipeKind> register(DeferredRegister<MachineRecipeKind> kinds,
            DeferredRegister<RecipeType<?>> types, DeferredRegister<RecipeSerializer<?>> serializers, String name, RecipePage page) {
        return register(kinds, types, serializers, name, Optional.of(page));
    }

    private static DeferredHolder<MachineRecipeKind, MachineRecipeKind> register(DeferredRegister<MachineRecipeKind> kinds,
            DeferredRegister<RecipeType<?>> types, DeferredRegister<RecipeSerializer<?>> serializers, String name, Optional<RecipePage> page) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(kinds.getNamespace(), name);
        if (!types.getNamespace().equals(id.getNamespace()) || !serializers.getNamespace().equals(id.getNamespace())) {
            throw new IllegalArgumentException("les trois registres doivent partager l'espace de noms " + id.getNamespace());
        }
        DeferredHolder<MachineRecipeKind, MachineRecipeKind> self = DeferredHolder.create(PikoRegistries.MACHINE_RECIPE_KIND_KEY, id);
        DeferredHolder<RecipeType<?>, RecipeType<MachineRecipe>> type = types.register(name, () -> RecipeType.simple(id));
        DeferredHolder<RecipeSerializer<?>, MachineRecipeSerializer> serializer = serializers.register(name,
                () -> new MachineRecipeSerializer(self));
        return kinds.register(name, () -> new MachineRecipeKind(type, serializer, page));
    }
}

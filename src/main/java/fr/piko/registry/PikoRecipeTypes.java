package fr.piko.registry;

import fr.piko.Piko;
import fr.piko.recipe.EngineeringRecipe;
import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.MachineRecipeKind;
import fr.piko.recipe.PikoMachineRecipeKinds;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registres des types de recettes ; les entrees sont creees par {@link PikoMachineRecipeKinds}. */
public final class PikoRecipeTypes {
    /** Les genres de recettes de machine de Piko, dans le registre de l'API piko:machine_recipe_kind. */
    public static final DeferredRegister<MachineRecipeKind> KINDS = DeferredRegister.create(PikoRegistries.MACHINE_RECIPE_KIND_KEY, Piko.MOD_ID);
    public static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Piko.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Piko.MOD_ID);

    /** Recettes de l'etabli d'ingenieur (grille 3x3 reservee a cet etabli). */
    public static final DeferredHolder<RecipeType<?>, RecipeType<EngineeringRecipe>> ENGINEERING =
            TYPES.register("engineering", () -> RecipeType.simple(Piko.id("engineering")));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<EngineeringRecipe>> ENGINEERING_SERIALIZER =
            SERIALIZERS.register("engineering", EngineeringRecipe.Serializer::new);
    /** L'amelioration d'un terminal sans fil : une recette sans forme qui garde la liaison, l'energie et le nom du terminal. */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<fr.piko.recipe.WirelessUpgradeRecipe>> WIRELESS_UPGRADE =
            SERIALIZERS.register("wireless_upgrade", fr.piko.recipe.WirelessUpgradeRecipe.Serializer::new);
    /** Une piece Nova montee a l'abyssium : une recette sans forme qui garde toute la piece Nova et la marque d'abyssium. */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<fr.piko.recipe.NovaAbyssalUpgradeRecipe>> NOVA_ABYSSAL_UPGRADE =
            SERIALIZERS.register("nova_abyssal_upgrade", fr.piko.recipe.NovaAbyssalUpgradeRecipe.Serializer::new);
    /** Une carte de portee posee dans un terminal sans fil : une recette sans forme qui garde tout le terminal et y met la carte. */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<fr.piko.recipe.WirelessCardRecipe>> WIRELESS_CARD =
            SERIALIZERS.register("wireless_card", fr.piko.recipe.WirelessCardRecipe.Serializer::new);

    // Recettes de datapack de la forge, du moulage et du distillateur : l'API les reference (fr.piko.api.forge.ForgeRecipeTypes)
    static {
        TYPES.register("melting", () -> RecipeType.simple(Piko.id("melting")));
        TYPES.register("forge_alloying", () -> RecipeType.simple(Piko.id("forge_alloying")));
        TYPES.register("casting", () -> RecipeType.simple(Piko.id("casting")));
        TYPES.register("distilling", () -> RecipeType.simple(Piko.id("distilling")));
        SERIALIZERS.register("melting", () -> new fr.piko.api.forge.ForgeRecipeTypes.Serializer<>(
                fr.piko.api.forge.MeltingRecipe.CODEC, fr.piko.api.forge.MeltingRecipe.STREAM_CODEC));
        SERIALIZERS.register("forge_alloying", () -> new fr.piko.api.forge.ForgeRecipeTypes.Serializer<>(
                fr.piko.api.forge.AlloyRecipe.CODEC, fr.piko.api.forge.AlloyRecipe.STREAM_CODEC));
        SERIALIZERS.register("casting", () -> new fr.piko.api.forge.ForgeRecipeTypes.Serializer<>(
                fr.piko.api.forge.CastingRecipe.CODEC, fr.piko.api.forge.CastingRecipe.STREAM_CODEC));
        SERIALIZERS.register("distilling", () -> new fr.piko.api.forge.ForgeRecipeTypes.Serializer<>(
                fr.piko.api.forge.DistillingRecipe.CODEC, fr.piko.api.forge.DistillingRecipe.STREAM_CODEC));
    }

    private PikoRecipeTypes() {}

    public static void register(IEventBus modBus) {
        PikoMachineRecipeKinds.values(); // force l'enregistrement de chaque genre
        KINDS.register(modBus);
        TYPES.register(modBus);
        SERIALIZERS.register(modBus);
    }
}

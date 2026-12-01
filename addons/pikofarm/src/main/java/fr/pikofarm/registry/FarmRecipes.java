package fr.pikofarm.registry;

import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.MachineRecipeKind;
import fr.piko.api.machine.RecipePage;
import fr.pikofarm.PikoFarm;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FarmRecipes {
    public static final int DISINTEGRATING_TICKS = 100;
    public static final DeferredRegister<MachineRecipeKind> KINDS = DeferredRegister.create(PikoRegistries.MACHINE_RECIPE_KIND_KEY, PikoFarm.MOD_ID);
    public static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, PikoFarm.MOD_ID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, PikoFarm.MOD_ID);

    /** pikofarm:disintegrating : la pierre commune devient matiere brute ; sa page JEI vient de Piko. */
    public static final DeferredHolder<MachineRecipeKind, MachineRecipeKind> DISINTEGRATING = MachineRecipeKind.register(KINDS, TYPES,
            SERIALIZERS, "disintegrating", new RecipePage(() -> FarmBlocks.DISINTEGRATOR.get(), DISINTEGRATING_TICKS));

    public static final int CATALYST_GENERATING_TICKS = 200;
    public static final int RECYCLING_TICKS = 100;

    /** pikofarm:catalyst_generating : les catalyseurs et leurs recharges, au generateur de catalyseurs. */
    public static final DeferredHolder<MachineRecipeKind, MachineRecipeKind> CATALYST_GENERATING = MachineRecipeKind.register(KINDS, TYPES,
            SERIALIZERS, "catalyst_generating", new RecipePage(() -> FarmBlocks.CATALYST_GENERATOR.get(), CATALYST_GENERATING_TICKS));

    /** pikofarm:recycling : les dechets de matiere et la matiere instable, au recycleur (le dechet d'ADN n'est pas une recette). */
    public static final DeferredHolder<MachineRecipeKind, MachineRecipeKind> RECYCLING = MachineRecipeKind.register(KINDS, TYPES,
            SERIALIZERS, "recycling", new RecipePage(() -> FarmBlocks.RECYCLER.get(), RECYCLING_TICKS));

    /** Un disque ADN et quatre circuits donnent le disque suivant, signatures comprises. */
    public static final DeferredHolder<RecipeSerializer<?>, fr.pikofarm.dna.DnaDiskUpgradeRecipe.Serializer> DNA_DISK_UPGRADE =
            SERIALIZERS.register("dna_disk_upgrade", fr.pikofarm.dna.DnaDiskUpgradeRecipe.Serializer::new);

    /** pikofarm:dna_fusion : deux ou trois ADN modeles donnent l'ADN fusionne d'une ressource, dans la chambre de fusion. */
    public static final DeferredHolder<RecipeType<?>, RecipeType<fr.pikofarm.machine.chamber.DnaFusionRecipe>> DNA_FUSION_TYPE =
            TYPES.register("dna_fusion", () -> RecipeType.simple(PikoFarm.id("dna_fusion")));
    public static final DeferredHolder<RecipeSerializer<?>, fr.pikofarm.machine.chamber.DnaFusionRecipe.Serializer> DNA_FUSION_SERIALIZER =
            SERIALIZERS.register("dna_fusion", fr.pikofarm.machine.chamber.DnaFusionRecipe.Serializer::new);

    /** pikofarm:dna_mutation : une a trois fioles modeles, une chance, des modules ; la chambre la cherche apres les fusions. */
    public static final DeferredHolder<RecipeType<?>, RecipeType<fr.pikofarm.machine.chamber.DnaMutationRecipe>> DNA_MUTATION_TYPE =
            TYPES.register("dna_mutation", () -> RecipeType.simple(PikoFarm.id("dna_mutation")));
    public static final DeferredHolder<RecipeSerializer<?>, fr.pikofarm.machine.chamber.DnaMutationRecipe.Serializer> DNA_MUTATION_SERIALIZER =
            SERIALIZERS.register("dna_mutation", fr.pikofarm.machine.chamber.DnaMutationRecipe.Serializer::new);

    private FarmRecipes() {}
}

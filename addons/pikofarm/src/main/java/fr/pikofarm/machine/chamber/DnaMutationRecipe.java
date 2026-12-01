package fr.pikofarm.machine.chamber;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.ChamberMath;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.registry.FarmRecipes;
import fr.pikofarm.research.ResearchTree;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * Une mutation d'ADN, {@code pikofarm:dna_mutation} : une a trois fioles modeles donnent l'ADN d'une variante, a la qualite de la
 * plus basse, avec une chance de reussir (0 a 1) que les modules de stabilite relevent. Elle peut demander des modules dans les baies de
 * la chambre ({@code {"pikofarm:pressure": 2}}) et un catalyseur ; elle ne marche que sur un reseau qui a la recherche moleculaire. Un
 * rate donne une matiere instable. Elle n'est active que si la definition de son resultat l'est.
 */
public record DnaMutationRecipe(List<DnaFusionRecipe.DnaInput> inputs, ResourceLocation result, double chance, int energy, int ticks,
                                Map<ModuleKind, Integer> modules, Optional<ResourceLocation> catalyst) implements ChamberRecipe {
    public static final Codec<List<DnaFusionRecipe.DnaInput>> INPUTS_CODEC = DnaFusionRecipe.DnaInput.CODEC.listOf().validate(list ->
            !list.isEmpty() && list.size() <= 3 ? DataResult.success(list)
                    : DataResult.error(() -> "une mutation prend 1 a 3 fioles, pas " + list.size()));
    /** Un module par l'identifiant de sa definition ({@code pikofarm:pressure}), comme le champ required_module. */
    public static final Codec<ModuleKind> MODULE_CODEC = ResourceLocation.CODEC.comapFlatMap(
            id -> ModuleKind.byId(id).map(DataResult::success).orElseGet(() -> DataResult.error(() -> "module inconnu : " + id)),
            kind -> PikoFarm.id(kind.getSerializedName()));

    public static final MapCodec<DnaMutationRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            INPUTS_CODEC.fieldOf("inputs").forGetter(DnaMutationRecipe::inputs),
            ResourceLocation.CODEC.fieldOf("result").forGetter(DnaMutationRecipe::result),
            Codec.doubleRange(0, 1).fieldOf("chance").forGetter(DnaMutationRecipe::chance),
            Codec.intRange(1, 1_000_000).fieldOf("energy").forGetter(DnaMutationRecipe::energy),
            Codec.intRange(1, 72_000).optionalFieldOf("ticks", DnaFusionRecipe.TICKS).forGetter(DnaMutationRecipe::ticks),
            Codec.unboundedMap(MODULE_CODEC, Codec.intRange(1, 8)).optionalFieldOf("modules", Map.of()).forGetter(DnaMutationRecipe::modules),
            ResourceLocation.CODEC.optionalFieldOf("catalyst").forGetter(DnaMutationRecipe::catalyst)).apply(i, DnaMutationRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DnaMutationRecipe> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

    public DnaMutationRecipe {
        inputs = List.copyOf(inputs);
        modules = Map.copyOf(modules);
    }

    /** Une mutation demande la recherche moleculaire sur le reseau. */
    @Override
    public String research() {
        return ResearchTree.MOLECULAR_RESEARCH;
    }

    /** L'ADN de la variante, a la qualite de la plus basse des fioles (une variante n'est pas un alliage : pas de drapeau fusionne). */
    @Override
    public Dna resultDna(List<Dna> dna) {
        return new Dna(result, ChamberMath.resultQuality(dna.stream().map(Dna::quality).toList()));
    }

    /** Une fiole du resultat, sans qualite : ce que montrent JEI et le livre. */
    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return DnaVialItem.of(new Dna(result, 0));
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return FarmRecipes.DNA_MUTATION_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return FarmRecipes.DNA_MUTATION_TYPE.get();
    }

    public static final class Serializer implements RecipeSerializer<DnaMutationRecipe> {
        @Override
        public MapCodec<DnaMutationRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, DnaMutationRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}

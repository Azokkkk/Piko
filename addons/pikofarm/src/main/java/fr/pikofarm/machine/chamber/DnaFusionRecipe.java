package fr.pikofarm.machine.chamber;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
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
 * Une fusion d'ADN, {@code pikofarm:dna_fusion} : deux ou trois ADN modeles (chacun a sa qualite minimale) donnent l'ADN fusionne
 * d'une ressource, a la qualite de la plus basse des fioles. Une fusion ne rate jamais ; elle demande la matiere avancee sur le reseau.
 * Elle n'est active que si la definition de son resultat l'est (produit present dans le pack) : inactive, elle ne se fait pas.
 */
public record DnaFusionRecipe(List<DnaInput> inputs, ResourceLocation result, Optional<ResourceLocation> catalyst, int energy, int ticks)
        implements ChamberRecipe {
    /** L'energie par tick et la duree d'une recette qui ne les dit pas (cahier des charges, 8.4). */
    public static final int ENERGY = 2_000;
    public static final int TICKS = 600;

    /** Une fiole modele attendue : sa ressource, et la qualite qu'elle doit au moins avoir. */
    public record DnaInput(ResourceLocation resource, int minQuality) {
        public static final Codec<DnaInput> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("resource").forGetter(DnaInput::resource),
                Codec.intRange(0, 100).optionalFieldOf("min_quality", 0).forGetter(DnaInput::minQuality)).apply(i, DnaInput::new));

        public boolean accepts(Dna dna) {
            return dna.resource().equals(resource) && dna.quality() >= minQuality;
        }
    }

    public static final Codec<List<DnaInput>> INPUTS_CODEC = DnaInput.CODEC.listOf().validate(list -> list.size() >= 2 && list.size() <= 3
            ? DataResult.success(list) : DataResult.error(() -> "une recette de la chambre prend 2 ou 3 fioles, pas " + list.size()));

    public static final MapCodec<DnaFusionRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            INPUTS_CODEC.fieldOf("inputs").forGetter(DnaFusionRecipe::inputs),
            ResourceLocation.CODEC.fieldOf("result").forGetter(DnaFusionRecipe::result),
            ResourceLocation.CODEC.optionalFieldOf("catalyst").forGetter(DnaFusionRecipe::catalyst),
            Codec.intRange(1, 1_000_000).optionalFieldOf("energy", ENERGY).forGetter(DnaFusionRecipe::energy),
            Codec.intRange(1, 72_000).optionalFieldOf("ticks", TICKS).forGetter(DnaFusionRecipe::ticks)).apply(i, DnaFusionRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DnaFusionRecipe> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

    public DnaFusionRecipe {
        inputs = List.copyOf(inputs);
    }

    /** Une fusion ne rate jamais. */
    @Override
    public double chance() {
        return 1;
    }

    @Override
    public Map<ModuleKind, Integer> modules() {
        return Map.of();
    }

    /** Une fusion demande la matiere avancee sur le reseau. */
    @Override
    public String research() {
        return ResearchTree.ADVANCED_MATTER;
    }

    /** L'ADN que donne la fusion de ces fioles : fusionne, a la qualite de la plus basse. */
    @Override
    public Dna resultDna(List<Dna> dna) {
        return new Dna(result, fr.pikofarm.logic.ChamberMath.resultQuality(dna.stream().map(Dna::quality).toList())).withFused();
    }

    /** Une fiole du resultat, sans qualite : ce que montrent JEI et le livre. */
    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return DnaVialItem.of(new Dna(result, 0).withFused());
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return FarmRecipes.DNA_FUSION_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return FarmRecipes.DNA_FUSION_TYPE.get();
    }

    public static final class Serializer implements RecipeSerializer<DnaFusionRecipe> {
        @Override
        public MapCodec<DnaFusionRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, DnaFusionRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}

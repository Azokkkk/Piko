package fr.pikofarm.resource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.pikofarm.PikoFarm;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Une matiere copiable (cahier des charges, 5.2), lue dans {@code data/<espace>/pikofarm/resource/<nom>.json} : ce qui s'analyse, la
 * forme produite, le rang, la stabilite, le cout en matiere brute et le catalyseur. L'identifiant de l'entree est celui de la matiere
 * ({@code pikofarm:iron}) : c'est lui que garde un ADN. Une variante (R56, le fer renforce) n'a pas d'entrees : elle ne s'analyse
 * jamais, son ADN vient d'une mutation ; {@code bonus_every} lui donne une ressource de plus tous les N cycles. {@code count} est le
 * nombre d'objets d'un cycle (16 buches pour 3 essences de Mystical donnent 5 buches par cycle).
 */
public record ResourceDefinition(List<Ingredient> inputs, Ingredient product, int rank, int stability, int matter,
                                 ResourceLocation catalyst, boolean alloy, Optional<ResourceLocation> requiredModule,
                                 Optional<Integer> analysisCount, Optional<Properties> properties, Optional<Integer> bonusEvery,
                                 int count) {
    /** Le catalyseur des rangs I et II. */
    public static final ResourceLocation CARBON = PikoFarm.id("carbon_catalyst");
    public static final int AUTO_STABILITY = 85;
    public static final int AUTO_MATTER = 2;

    /** Les proprietes « physiques » montrees au spectrometre, pour l'ambiance : elles ne changent pas la production. */
    public record Properties(float density, float hardness, float conductivity) {
        public static final Codec<Properties> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.FLOAT.fieldOf("density").forGetter(Properties::density),
                Codec.FLOAT.fieldOf("hardness").forGetter(Properties::hardness),
                Codec.FLOAT.fieldOf("conductivity").forGetter(Properties::conductivity)).apply(i, Properties::new));
    }

    public static final Codec<ResourceDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            Ingredient.CODEC.listOf().fieldOf("inputs").forGetter(ResourceDefinition::inputs),
            Ingredient.CODEC.fieldOf("product").forGetter(ResourceDefinition::product),
            Codec.intRange(1, 4).fieldOf("rank").forGetter(ResourceDefinition::rank),
            Codec.intRange(1, 100).fieldOf("stability").forGetter(ResourceDefinition::stability),
            Codec.intRange(1, 64).optionalFieldOf("matter", AUTO_MATTER).forGetter(ResourceDefinition::matter),
            ResourceLocation.CODEC.optionalFieldOf("catalyst", CARBON).forGetter(ResourceDefinition::catalyst),
            Codec.BOOL.optionalFieldOf("alloy", false).forGetter(ResourceDefinition::alloy),
            ResourceLocation.CODEC.optionalFieldOf("required_module").forGetter(ResourceDefinition::requiredModule),
            Codec.intRange(1, 64).optionalFieldOf("analysis_count").forGetter(ResourceDefinition::analysisCount),
            Properties.CODEC.optionalFieldOf("properties").forGetter(ResourceDefinition::properties),
            Codec.intRange(1, 64).optionalFieldOf("bonus_every").forGetter(ResourceDefinition::bonusEvery),
            Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(ResourceDefinition::count))
            .apply(i, ResourceDefinition::new));

    public ResourceDefinition {
        inputs = List.copyOf(inputs);
        if (rank < 1 || rank > 4 || stability < 1 || stability > 100 || matter < 1 || count < 1 || count > 64) {
            throw new IllegalArgumentException("definition invalide : rang " + rank + ", stabilite " + stability + ", matiere " + matter
                    + ", nombre " + count);
        }
    }

    /** Une definition d'un objet par cycle, comme aux lots 1 a 4. */
    public ResourceDefinition(List<Ingredient> inputs, Ingredient product, int rank, int stability, int matter, ResourceLocation catalyst,
                              boolean alloy, Optional<ResourceLocation> requiredModule, Optional<Integer> analysisCount,
                              Optional<Properties> properties, Optional<Integer> bonusEvery) {
        this(inputs, product, rank, stability, matter, catalyst, alloy, requiredModule, analysisCount, properties, bonusEvery, 1);
    }

    /** Une definition sans bonus de variante, comme au lot 2. */
    public ResourceDefinition(List<Ingredient> inputs, Ingredient product, int rank, int stability, int matter, ResourceLocation catalyst,
                              boolean alloy, Optional<ResourceLocation> requiredModule, Optional<Integer> analysisCount,
                              Optional<Properties> properties) {
        this(inputs, product, rank, stability, matter, catalyst, alloy, requiredModule, analysisCount, properties, Optional.empty());
    }

    /** La meme definition, qui donne {@code count} objets par cycle. */
    public ResourceDefinition withCount(int count) {
        return new ResourceDefinition(inputs, product, rank, stability, matter, catalyst, alloy, requiredModule, analysisCount, properties,
                bonusEvery, count);
    }

    /** Une variante : sans entrees, elle ne s'analyse jamais. */
    public boolean variant() {
        return inputs.isEmpty();
    }

    /** Une definition automatique (rang I, stabilite 85, 2 matieres, carbone). */
    public static ResourceDefinition auto(List<Ingredient> inputs, Ingredient product) {
        return new ResourceDefinition(inputs, product, 1, AUTO_STABILITY, AUTO_MATTER, CARBON, false, Optional.empty(), Optional.empty(),
                Optional.empty());
    }
}

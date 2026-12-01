package fr.piko.datagen;

import fr.piko.Piko;
import fr.piko.api.forge.AlloyRecipe;
import fr.piko.api.forge.CastingRecipe;
import fr.piko.api.forge.DistillingRecipe;
import fr.piko.api.forge.MeltingRecipe;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.ForgeRecipes;
import fr.piko.registry.PikoTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;

/**
 * Les recettes de datapack de la forge, du moulage et du distillateur de Piko (piko:melting, piko:forge_alloying, piko:casting,
 * piko:distilling), tirees des tables d'avant l'API : memes quantites, temperatures et plasma.
 */
public final class PikoForgeRecipeData {
    private PikoForgeRecipeData() {}

    /** Un objet fond en {@code amount} mB de {@code fluid}. */
    private record Melting(TagKey<Item> input, PikoFluid fluid, int amount) {}

    /** Ingredient d'alliage : un liquide et sa part. */
    private record Part(PikoFluid fluid, int ratio) {}

    /** Alliage : parts d'entree -> parts de sortie, a partir de {@code celsius}, avec du plasma si {@code plasmaPer} > 0 (mB de plasma pour 144 mB produits). */
    private record Alloy(List<Part> inputs, PikoFluid output, int outputRatio, int celsius, int plasmaPer) {}

    private static final List<Melting> MELTING = List.of(
            m(Tags.Items.NUGGETS_IRON, PikoFluid.MOLTEN_IRON, ForgeRecipes.NUGGET), m(Tags.Items.INGOTS_IRON, PikoFluid.MOLTEN_IRON, ForgeRecipes.INGOT),
            m(PikoTags.Items.DUSTS_IRON, PikoFluid.MOLTEN_IRON, ForgeRecipes.INGOT), m(Tags.Items.RAW_MATERIALS_IRON, PikoFluid.MOLTEN_IRON, ForgeRecipes.RAW),
            m(Tags.Items.ORES_IRON, PikoFluid.MOLTEN_IRON, ForgeRecipes.ORE), m(Tags.Items.STORAGE_BLOCKS_IRON, PikoFluid.MOLTEN_IRON, ForgeRecipes.BLOCK),
            m(Tags.Items.NUGGETS_GOLD, PikoFluid.MOLTEN_GOLD, ForgeRecipes.NUGGET), m(Tags.Items.INGOTS_GOLD, PikoFluid.MOLTEN_GOLD, ForgeRecipes.INGOT),
            m(PikoTags.Items.DUSTS_GOLD, PikoFluid.MOLTEN_GOLD, ForgeRecipes.INGOT), m(Tags.Items.RAW_MATERIALS_GOLD, PikoFluid.MOLTEN_GOLD, ForgeRecipes.RAW),
            m(Tags.Items.ORES_GOLD, PikoFluid.MOLTEN_GOLD, ForgeRecipes.ORE), m(Tags.Items.STORAGE_BLOCKS_GOLD, PikoFluid.MOLTEN_GOLD, ForgeRecipes.BLOCK),
            m(Tags.Items.INGOTS_COPPER, PikoFluid.MOLTEN_COPPER, ForgeRecipes.INGOT), m(PikoTags.Items.DUSTS_COPPER, PikoFluid.MOLTEN_COPPER, ForgeRecipes.INGOT),
            m(Tags.Items.RAW_MATERIALS_COPPER, PikoFluid.MOLTEN_COPPER, ForgeRecipes.RAW), m(Tags.Items.ORES_COPPER, PikoFluid.MOLTEN_COPPER, ForgeRecipes.ORE),
            m(Tags.Items.STORAGE_BLOCKS_COPPER, PikoFluid.MOLTEN_COPPER, ForgeRecipes.BLOCK),
            m(PikoTags.Items.INGOTS_STEEL, PikoFluid.MOLTEN_STEEL, ForgeRecipes.INGOT), m(PikoTags.Items.PLATES_STEEL, PikoFluid.MOLTEN_STEEL, ForgeRecipes.INGOT),
            m(PikoTags.Items.STORAGE_BLOCKS_STEEL, PikoFluid.MOLTEN_STEEL, ForgeRecipes.BLOCK),
            m(PikoTags.Items.INGOTS_STELLARITE, PikoFluid.MOLTEN_STELLARITE, ForgeRecipes.INGOT), m(PikoTags.Items.DUSTS_STELLARITE, PikoFluid.MOLTEN_STELLARITE, ForgeRecipes.INGOT),
            m(PikoTags.Items.RAW_MATERIALS_STELLARITE, PikoFluid.MOLTEN_STELLARITE, ForgeRecipes.RAW), m(PikoTags.Items.ORES_STELLARITE, PikoFluid.MOLTEN_STELLARITE, ForgeRecipes.ORE),
            m(PikoTags.Items.STORAGE_BLOCKS_STELLARITE, PikoFluid.MOLTEN_STELLARITE, ForgeRecipes.BLOCK),
            m(PikoTags.Items.GEMS_NEBULA, PikoFluid.LIQUID_NEBULA, ForgeRecipes.INGOT), m(PikoTags.Items.DUSTS_NEBULA, PikoFluid.LIQUID_NEBULA, ForgeRecipes.INGOT / 3),
            m(PikoTags.Items.ORES_NEBULA, PikoFluid.LIQUID_NEBULA, ForgeRecipes.ORE),
            m(PikoTags.Items.INGOTS_ORICHALCUM, PikoFluid.MOLTEN_ORICHALCUM, ForgeRecipes.INGOT), m(PikoTags.Items.DUSTS_ORICHALCUM, PikoFluid.MOLTEN_ORICHALCUM, ForgeRecipes.INGOT),
            m(PikoTags.Items.RAW_MATERIALS_ORICHALCUM, PikoFluid.MOLTEN_ORICHALCUM, ForgeRecipes.RAW), m(PikoTags.Items.ORES_ORICHALCUM, PikoFluid.MOLTEN_ORICHALCUM, ForgeRecipes.ORE),
            m(PikoTags.Items.STORAGE_BLOCKS_ORICHALCUM, PikoFluid.MOLTEN_ORICHALCUM, ForgeRecipes.BLOCK),
            m(PikoTags.Items.GEMS_ASTRALITE, PikoFluid.MOLTEN_ASTRALITE, ForgeRecipes.INGOT), m(PikoTags.Items.ORES_ASTRALITE, PikoFluid.MOLTEN_ASTRALITE, ForgeRecipes.ORE),
            m(PikoTags.Items.STORAGE_BLOCKS_ASTRALITE, PikoFluid.MOLTEN_ASTRALITE, ForgeRecipes.BLOCK),
            m(PikoTags.Items.INGOTS_STELLAR_STEEL, PikoFluid.MOLTEN_STELLAR_STEEL, ForgeRecipes.INGOT),
            m(PikoTags.Items.INGOTS_NEBULITE, PikoFluid.MOLTEN_NEBULITE, ForgeRecipes.INGOT),
            m(PikoTags.Items.INGOTS_ASTRALIUM, PikoFluid.MOLTEN_ASTRALIUM, ForgeRecipes.INGOT),
            // Paliers 6 et 7 : le celestium et l'aurorite fondent comme les autres metaux (l'aurorite n'a pas de bloc)
            m(PikoTags.Items.INGOTS_CELESTIUM, PikoFluid.MOLTEN_CELESTIUM, ForgeRecipes.INGOT), m(PikoTags.Items.RAW_MATERIALS_CELESTIUM, PikoFluid.MOLTEN_CELESTIUM, ForgeRecipes.RAW),
            m(PikoTags.Items.ORES_CELESTIUM, PikoFluid.MOLTEN_CELESTIUM, ForgeRecipes.ORE), m(PikoTags.Items.STORAGE_BLOCKS_CELESTIUM, PikoFluid.MOLTEN_CELESTIUM, ForgeRecipes.BLOCK),
            m(PikoTags.Items.INGOTS_AURORITE, PikoFluid.MOLTEN_AURORITE, ForgeRecipes.INGOT), m(PikoTags.Items.RAW_MATERIALS_AURORITE, PikoFluid.MOLTEN_AURORITE, ForgeRecipes.RAW),
            m(PikoTags.Items.ORES_AURORITE, PikoFluid.MOLTEN_AURORITE, ForgeRecipes.ORE),
            m(PikoTags.Items.INGOTS_ARDENT_CELESTIUM, PikoFluid.MOLTEN_ARDENT_CELESTIUM, ForgeRecipes.INGOT),
            m(PikoTags.Items.INGOTS_AURORIUM, PikoFluid.MOLTEN_AURORIUM, ForgeRecipes.INGOT),
            // Un objet de boss fond en 288 mB d'essence : avec la part de l'alliage (4 pour 1), cela fait 8 lingots
            m(PikoTags.Items.MELTS_TO_GUARDIAN_ESSENCE, PikoFluid.GUARDIAN_ESSENCE, ForgeRecipes.ESSENCE),
            m(PikoTags.Items.MELTS_TO_ARCHON_ESSENCE, PikoFluid.ARCHON_ESSENCE, ForgeRecipes.ESSENCE),
            // Palier 8 : l'abyssite fond comme l'aurorite (pas de bloc), et le coeur du neant en essence du Leviathan
            m(PikoTags.Items.INGOTS_ABYSSITE, PikoFluid.MOLTEN_ABYSSITE, ForgeRecipes.INGOT), m(PikoTags.Items.RAW_MATERIALS_ABYSSITE, PikoFluid.MOLTEN_ABYSSITE, ForgeRecipes.RAW),
            m(PikoTags.Items.ORES_ABYSSITE, PikoFluid.MOLTEN_ABYSSITE, ForgeRecipes.ORE),
            m(PikoTags.Items.INGOTS_ABYSSIUM, PikoFluid.MOLTEN_ABYSSIUM, ForgeRecipes.INGOT),
            m(PikoTags.Items.MELTS_TO_LEVIATHAN_ESSENCE, PikoFluid.LEVIATHAN_ESSENCE, ForgeRecipes.ESSENCE));

    private static final List<Alloy> ALLOYS = List.of(
            new Alloy(List.of(new Part(PikoFluid.MOLTEN_STEEL, 2), new Part(PikoFluid.MOLTEN_STELLARITE, 1)), PikoFluid.MOLTEN_STELLAR_STEEL, 3, 1500, 0),
            new Alloy(List.of(new Part(PikoFluid.MOLTEN_STELLARITE, 1), new Part(PikoFluid.LIQUID_NEBULA, 1)), PikoFluid.MOLTEN_NEBULITE, 2, 1800, 0),
            new Alloy(List.of(new Part(PikoFluid.MOLTEN_ORICHALCUM, 1), new Part(PikoFluid.MOLTEN_ASTRALITE, 1)), PikoFluid.MOLTEN_ASTRALIUM, 2, 2600, 12),
            // Sans l'essence d'un boss, rien ne se forme : 3 parts de metal et 1 d'essence donnent 4 parts d'alliage
            new Alloy(List.of(new Part(PikoFluid.MOLTEN_CELESTIUM, 3), new Part(PikoFluid.GUARDIAN_ESSENCE, 1)), PikoFluid.MOLTEN_ARDENT_CELESTIUM, 4, 2800, 12),
            new Alloy(List.of(new Part(PikoFluid.MOLTEN_AURORITE, 3), new Part(PikoFluid.ARCHON_ESSENCE, 1)), PikoFluid.MOLTEN_AURORIUM, 4, 3100, 16),
            // Le palier 8 demande l'oxygene en plus du plasma : 5 chauffages et du plasma donnent 3 200 degres, l'oxygene en ajoute 300
            new Alloy(List.of(new Part(PikoFluid.MOLTEN_ABYSSITE, 3), new Part(PikoFluid.LEVIATHAN_ESSENCE, 1)), PikoFluid.MOLTEN_ABYSSIUM, 4, 3400, 20));

    private static Melting m(TagKey<Item> tag, PikoFluid fluid, int amount) {
        return new Melting(tag, fluid, amount);
    }

    private record Distilling(Ingredient item, int water, PikoFluid output, int amount) {}

    /** Construite a la demande : les objets du mod n'existent pas encore au chargement de la classe. */
    private static List<Distilling> distilling() {
        return List.of(
                new Distilling(Ingredient.of(PikoItems.NEBULA_DUST.get()), 500, PikoFluid.ETHER, 500),
                new Distilling(Ingredient.of(Items.PACKED_ICE), 1_000, PikoFluid.COOLANT, 1_000),
                new Distilling(Ingredient.of(PikoItems.NEBULA_CRYSTAL.get()), 250, PikoFluid.NEBULA_GAS, 500),
                new Distilling(Ingredient.of(PikoItems.ASTRALITE_SHARD.get()), 1_000, PikoFluid.HEAVY_WATER, 1_000));
    }

    /** Toutes les recettes, par identifiant (dans l'ordre des tables). */
    public static Map<ResourceLocation, Recipe<?>> all() {
        Map<ResourceLocation, Recipe<?>> recipes = new LinkedHashMap<>();
        for (Melting melting : MELTING) {
            put(recipes, "melting/" + melting.input().location().getPath().replace('/', '_'),
                    new MeltingRecipe(Ingredient.of(melting.input()), PikoFluids.get(melting.fluid()).stack(melting.amount())));
        }
        for (Alloy alloy : ALLOYS) {
            List<net.neoforged.neoforge.fluids.FluidStack> inputs = new ArrayList<>();
            alloy.inputs().forEach(part -> inputs.add(PikoFluids.get(part.fluid()).stack(part.ratio())));
            put(recipes, "forge_alloying/" + alloy.output().id(), new AlloyRecipe(inputs, PikoFluids.get(alloy.output()).stack(alloy.outputRatio()),
                    alloy.celsius(), alloy.plasmaPer()));
        }
        for (PikoFluid fluid : PikoFluid.values()) {
            if (fluid.ingot() != null) {
                put(recipes, "casting/" + fluid.id() + "_ingot", new CastingRecipe(Ingredient.of(PikoItems.INGOT_MOLD.get()),
                        PikoFluids.get(fluid).stack(ForgeRecipes.INGOT), new ItemStack(fluid.ingot())));
            }
            if (fluid.block() != null) {
                put(recipes, "casting/" + fluid.id() + "_block", new CastingRecipe(Ingredient.of(PikoItems.BLOCK_MOLD.get()),
                        PikoFluids.get(fluid).stack(ForgeRecipes.BLOCK), new ItemStack(fluid.block())));
            }
        }
        for (Distilling distilling : distilling()) {
            put(recipes, "distilling/" + distilling.output().id(), new DistillingRecipe(distilling.item(), distilling.water(),
                    PikoFluids.get(distilling.output()).stack(distilling.amount())));
        }
        return recipes;
    }

    private static void put(Map<ResourceLocation, Recipe<?>> recipes, String path, Recipe<?> recipe) {
        if (recipes.put(Piko.id(path), recipe) != null) {
            throw new IllegalStateException("recette de forge en double : " + path);
        }
    }

    public static void save(RecipeOutput out) {
        all().forEach((id, recipe) -> out.accept(id, recipe, null));
    }
}

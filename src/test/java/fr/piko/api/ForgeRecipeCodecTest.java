package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import fr.piko.api.forge.AlloyRecipe;
import fr.piko.api.forge.CastingRecipe;
import fr.piko.api.forge.DistillingRecipe;
import fr.piko.api.forge.MeltingRecipe;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/** Le JSON des quatre types de recettes de la forge, du moulage et du distillateur : aller-retour, et ce qu'ils refusent. */
class ForgeRecipeCodecTest {
    private static <T> T roundTrip(Codec<T> codec, T value) {
        JsonElement json = codec.encodeStart(JsonOps.INSTANCE, value).getOrThrow();
        return codec.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    private static boolean refused(Codec<?> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).isError();
    }

    @Test
    void meltingRoundTrip() {
        MeltingRecipe recipe = new MeltingRecipe(Ingredient.of(Items.EMERALD), new FluidStack(Fluids.LAVA, 144));
        MeltingRecipe read = roundTrip(MeltingRecipe.CODEC.codec(), recipe);
        assertTrue(read.input().test(new ItemStack(Items.EMERALD)));
        assertTrue(FluidStack.matches(recipe.result(), read.result()));
    }

    @Test
    void alloyRoundTrip() {
        AlloyRecipe recipe = new AlloyRecipe(List.of(new FluidStack(Fluids.WATER, 2), new FluidStack(Fluids.LAVA, 1)),
                new FluidStack(Fluids.LAVA, 3), 1500, 12);
        AlloyRecipe read = roundTrip(AlloyRecipe.CODEC.codec(), recipe);
        assertEquals(2, read.inputs().size());
        assertTrue(FluidStack.matches(recipe.inputs().get(0), read.inputs().get(0)));
        assertTrue(FluidStack.matches(recipe.result(), read.result()));
        assertEquals(1500, read.celsius());
        assertEquals(12, read.plasma());
    }

    @Test
    void castingRoundTrip() {
        CastingRecipe recipe = new CastingRecipe(Ingredient.of(Items.BUCKET), new FluidStack(Fluids.LAVA, 500), new ItemStack(Items.OBSIDIAN, 2));
        CastingRecipe read = roundTrip(CastingRecipe.CODEC.codec(), recipe);
        assertTrue(read.matches(new ItemStack(Items.BUCKET), Fluids.LAVA));
        assertTrue(read.matches(new ItemStack(Items.BUCKET), Fluids.FLOWING_LAVA));
        assertTrue(!read.matches(new ItemStack(Items.BUCKET), Fluids.WATER));
        assertTrue(ItemStack.matches(recipe.result(), read.result()));
        assertEquals(500, read.fluid().getAmount());
    }

    @Test
    void distillingRoundTrip() {
        DistillingRecipe recipe = new DistillingRecipe(Ingredient.of(Items.EMERALD), 200, new FluidStack(Fluids.LAVA, 300));
        DistillingRecipe read = roundTrip(DistillingRecipe.CODEC.codec(), recipe);
        assertEquals(200, read.water());
        assertTrue(FluidStack.matches(recipe.result(), read.result()));
    }

    @Test
    void alloyRefusesZeroPart() {
        assertTrue(refused(AlloyRecipe.CODEC.codec(),
                "{\"inputs\":[{\"id\":\"minecraft:water\",\"amount\":0}],\"result\":{\"id\":\"minecraft:lava\",\"amount\":1},\"celsius\":100}"));
    }

    @Test
    void alloyRefusesTheSameFluidTwice() {
        // deux fois le meme liquide : la forge compterait deux fois la meme reserve et creerait du liquide
        assertTrue(refused(AlloyRecipe.CODEC.codec(),
                "{\"inputs\":[{\"id\":\"minecraft:water\",\"amount\":1},{\"id\":\"minecraft:water\",\"amount\":1}],\"result\":{\"id\":\"minecraft:lava\",\"amount\":2},\"celsius\":100}"));
        // le liquide qui coule est lu comme sa source
        assertTrue(refused(AlloyRecipe.CODEC.codec(),
                "{\"inputs\":[{\"id\":\"minecraft:water\",\"amount\":1},{\"id\":\"minecraft:flowing_water\",\"amount\":1}],\"result\":{\"id\":\"minecraft:lava\",\"amount\":2},\"celsius\":100}"));
        assertTrue(!refused(AlloyRecipe.CODEC.codec(),
                "{\"inputs\":[{\"id\":\"minecraft:water\",\"amount\":1},{\"id\":\"minecraft:lava\",\"amount\":1}],\"result\":{\"id\":\"minecraft:lava\",\"amount\":2},\"celsius\":100}"));
    }

    @Test
    void alloyRefusesTenInputs() {
        String part = "{\"id\":\"minecraft:water\",\"amount\":1}";
        String inputs = String.join(",", java.util.Collections.nCopies(10, part));
        assertTrue(refused(AlloyRecipe.CODEC.codec(),
                "{\"inputs\":[" + inputs + "],\"result\":{\"id\":\"minecraft:lava\",\"amount\":1},\"celsius\":100}"));
        assertTrue(refused(AlloyRecipe.CODEC.codec(), "{\"inputs\":[],\"result\":{\"id\":\"minecraft:lava\",\"amount\":1},\"celsius\":100}"));
    }

    @Test
    void meltingRefusesEmptyResult() {
        assertTrue(refused(MeltingRecipe.CODEC.codec(),
                "{\"input\":{\"item\":\"minecraft:emerald\"},\"result\":{\"id\":\"minecraft:empty\",\"amount\":144}}"));
        assertTrue(refused(MeltingRecipe.CODEC.codec(),
                "{\"input\":{\"item\":\"minecraft:emerald\"},\"result\":{\"id\":\"minecraft:lava\",\"amount\":0}}"));
    }

    @Test
    void distillingRefusesNegativeWater() {
        assertTrue(refused(DistillingRecipe.CODEC.codec(),
                "{\"input\":{\"item\":\"minecraft:emerald\"},\"water\":-1,\"result\":{\"id\":\"minecraft:lava\",\"amount\":1}}"));
    }

    @Test
    void castingRefusesOverMaxCost() {
        assertTrue(refused(CastingRecipe.CODEC.codec(),
                "{\"mold\":{\"item\":\"minecraft:bucket\"},\"fluid\":{\"id\":\"minecraft:lava\",\"amount\":1297},\"result\":{\"id\":\"minecraft:obsidian\"}}"));
        assertTrue(!refused(CastingRecipe.CODEC.codec(),
                "{\"mold\":{\"item\":\"minecraft:bucket\"},\"fluid\":{\"id\":\"minecraft:lava\",\"amount\":1296},\"result\":{\"id\":\"minecraft:obsidian\"}}"));
    }
}

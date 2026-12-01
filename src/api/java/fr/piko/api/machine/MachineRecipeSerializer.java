package fr.piko.api.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * Format JSON : {"type": "piko:crushing", "ingredients": [{"tag": "c:ores/iron", "count": 1}],
 * "result": {"id": "piko:iron_dust", "count": 2}, "time": 200}
 */
public class MachineRecipeSerializer implements RecipeSerializer<MachineRecipe> {
    private final MapCodec<MachineRecipe> codec;
    private final StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> streamCodec;

    public MachineRecipeSerializer(Holder<MachineRecipeKind> kind) {
        this.codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                SizedIngredient.FLAT_CODEC.listOf().fieldOf("ingredients").forGetter(MachineRecipe::ingredients),
                ItemStack.CODEC.fieldOf("result").forGetter(MachineRecipe::result),
                Codec.INT.optionalFieldOf("time", 0).forGetter(MachineRecipe::time)
        ).apply(instance, (ingredients, result, time) -> new MachineRecipe(kind, ingredients, result, time)));
        this.streamCodec = StreamCodec.composite(
                SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), MachineRecipe::ingredients,
                ItemStack.STREAM_CODEC, MachineRecipe::result,
                ByteBufCodecs.VAR_INT, MachineRecipe::time,
                (ingredients, result, time) -> new MachineRecipe(kind, ingredients, result, time));
    }

    @Override
    public MapCodec<MachineRecipe> codec() {
        return codec;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> streamCodec() {
        return streamCodec;
    }
}

package fr.piko.api.fluid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fr.piko.api.PikoApi;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * Les caracteristiques d'un liquide pour Piko, posees par la carte de donnees {@code piko:fluid_traits} sur n'importe quel liquide
 * NeoForge : sa couleur (jauges), sa temperature de fonte en degres Celsius, s'il est en fusion, s'il est un gaz (tuyaux et bonbonnes
 * a gaz), et ce que la table de moulage en coule avec le moule a lingot ({@code ingot}) et le moule a bloc ({@code block}).
 *
 * <p>La carte se pose sur la <b>source</b> du liquide : un liquide qui coule est lu comme sa source.
 */
public record FluidTraits(int color, int celsius, boolean molten, boolean gas, Optional<Item> ingot, Optional<Item> block) {
    /** Une couleur {@code "#RRGGBB"} (opaque) ou {@code "#AARRGGBB"}, ecrite en {@code "#AARRGGBB"}. */
    public static final Codec<Integer> COLOR_CODEC = Codec.STRING.comapFlatMap(FluidTraits::parseColor,
            color -> String.format("#%08X", color));

    /**
     * Ce que la table coule : un objet du registre, jamais l'air. Lu avec indulgence, un objet inconnu (mod absent) ou l'air est ignore
     * sans faire tomber l'entree, ni tout le fichier de carte : le liquide ne se moule simplement pas avec ce moule.
     */
    private static final Codec<Item> CAST_CODEC = BuiltInRegistries.ITEM.byNameCodec().validate(item -> item == Items.AIR
            ? DataResult.error(() -> "l'air ne se moule pas") : DataResult.success(item));

    public static final Codec<FluidTraits> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            COLOR_CODEC.fieldOf("color").forGetter(FluidTraits::color),
            Codec.INT.optionalFieldOf("celsius", 0).forGetter(FluidTraits::celsius),
            Codec.BOOL.optionalFieldOf("molten", false).forGetter(FluidTraits::molten),
            Codec.BOOL.optionalFieldOf("gas", false).forGetter(FluidTraits::gas),
            CAST_CODEC.lenientOptionalFieldOf("ingot").forGetter(FluidTraits::ingot),
            CAST_CODEC.lenientOptionalFieldOf("block").forGetter(FluidTraits::block)
    ).apply(instance, FluidTraits::new));

    /** La carte {@code piko:fluid_traits}, synchronisee avec les clients (sans etre exigee d'eux). */
    public static final DataMapType<Fluid, FluidTraits> FLUID_TRAITS = DataMapType.builder(PikoApi.id("fluid_traits"), Registries.FLUID, CODEC)
            .synced(CODEC, false).build();

    private static DataResult<Integer> parseColor(String text) {
        if (text.length() != 7 && text.length() != 9 || text.charAt(0) != '#') {
            return DataResult.error(() -> "couleur attendue en #RRGGBB ou #AARRGGBB : " + text);
        }
        try {
            long value = Long.parseLong(text.substring(1), 16);
            return DataResult.success((int) (text.length() == 7 ? value | 0xFF000000L : value));
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "couleur attendue en #RRGGBB ou #AARRGGBB : " + text);
        }
    }

    /** La source d'un liquide qui coule, ou le liquide lui-meme. */
    public static Fluid source(Fluid fluid) {
        return fluid instanceof FlowingFluid flowing ? flowing.getSource() : fluid;
    }

    /** Les caracteristiques que la carte donne au liquide (lu comme sa source), ou {@code null}. */
    @Nullable
    @SuppressWarnings("deprecation")
    public static FluidTraits of(Fluid fluid) {
        return source(fluid).builtInRegistryHolder().getData(FLUID_TRAITS);
    }
}

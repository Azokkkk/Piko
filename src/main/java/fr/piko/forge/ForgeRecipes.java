package fr.piko.forge;

import fr.piko.api.fluid.FluidTraits;
import fr.piko.api.forge.AlloyRecipe;
import fr.piko.api.forge.ForgeRecipeTypes;
import fr.piko.api.forge.MeltingRecipe;
import fr.piko.registry.PikoFluids;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;

/**
 * La forge : ses quantites de reference et la lecture des recettes de datapack (piko:melting,
 * piko:forge_alloying). Les recettes de Piko sont ecrites par la datagen (PikoForgeRecipeData).
 */
public final class ForgeRecipes {
    public static final int INGOT = 144;
    public static final int NUGGET = 16;
    public static final int ORE = 288;
    /** A 288, avec Fortune III (2,2 bruts par minerai en moyenne), la forge rendait plus que l'injecteur chimique. */
    public static final int RAW = 216;
    public static final int BLOCK = 1296;
    /** Un objet de boss : 288 mB d'essence, soit 8 lingots d'alliage (288 x 4 parts d'alliage pour 1 d'essence = 1 152 = 8 x 144). */
    public static final int ESSENCE = 288;

    private ForgeRecipes() {}

    /** Ordre stable des recettes de datapack : par identifiant (la premiere gagne, cote forge comme cote JEI). */
    public static final java.util.Comparator<RecipeHolder<?>> BY_ID = java.util.Comparator.comparing(holder -> holder.id().toString());

    /** La fonte de l'objet (recettes piko:melting), la premiere par identifiant. */
    public static Optional<RecipeHolder<MeltingRecipe>> melting(Level level, ItemStack stack) {
        return level.getRecipeManager().getRecipesFor(ForgeRecipeTypes.MELTING.get(), new SingleRecipeInput(stack), level).stream()
                .min(BY_ID);
    }

    /** Les alliages (recettes piko:forge_alloying), par identifiant. */
    public static List<RecipeHolder<AlloyRecipe>> alloys(Level level) {
        return level.getRecipeManager().getAllRecipesFor(ForgeRecipeTypes.FORGE_ALLOYING.get()).stream().sorted(BY_ID).toList();
    }

    /** La temperature de fonte d'un liquide : le celsius de ses caracteristiques (piko:fluid_traits), 0 sans caracteristiques. */
    public static int meltingCelsius(FluidStack fluid) {
        FluidTraits traits = PikoFluids.traits(fluid.getFluid());
        return traits == null ? 0 : traits.celsius();
    }
}

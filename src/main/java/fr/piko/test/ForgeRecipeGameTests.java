package fr.piko.test;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import fr.piko.Piko;
import fr.piko.api.forge.ForgeRecipeTypes;
import fr.piko.datagen.PikoForgeRecipeData;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.CastingTableBlockEntity;
import fr.piko.forge.ForgeControllerBlockEntity;
import fr.piko.machine.DistillerBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoFluids;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Les recettes de datapack de la forge, du moulage et du distillateur : celles de Piko, et celles d'un addon (contenu d'essai). */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ForgeRecipeGameTests {
    private static JsonElement json(GameTestHelper helper, Recipe<?> recipe) {
        return Recipe.CODEC.encodeStart(helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), recipe).getOrThrow();
    }

    /** Chaque recette des tables d'avant l'API est chargee du datapack de Piko, a l'identique. */
    @GameTest(template = "empty")
    public static void everyLegacyRecipeIsLoaded(GameTestHelper helper) {
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        Map<ResourceLocation, Recipe<?>> expected = PikoForgeRecipeData.all();
        for (Map.Entry<ResourceLocation, Recipe<?>> entry : expected.entrySet()) {
            RecipeHolder<?> loaded = recipes.byKey(entry.getKey()).orElse(null);
            helper.assertTrue(loaded != null, "recette chargee : " + entry.getKey());
            helper.assertTrue(json(helper, loaded.value()).equals(json(helper, entry.getValue())), "recette identique : " + entry.getKey());
        }
        long piko = recipes.getAllRecipesFor(ForgeRecipeTypes.MELTING.get()).stream()
                .filter(holder -> holder.id().getNamespace().equals(Piko.MOD_ID)).count();
        helper.assertTrue(piko == 55, "55 fontes de Piko : " + piko);
        helper.assertTrue(recipes.getAllRecipesFor(ForgeRecipeTypes.FORGE_ALLOYING.get()).stream()
                .filter(holder -> holder.id().getNamespace().equals(Piko.MOD_ID)).count() == 6, "6 alliages de Piko");
        helper.assertTrue(recipes.getAllRecipesFor(ForgeRecipeTypes.DISTILLING.get()).stream()
                .filter(holder -> holder.id().getNamespace().equals(Piko.MOD_ID)).count() == 4, "4 distillations de Piko");
        helper.succeed();
    }

    private static int amount(ForgeControllerBlockEntity forge, net.minecraft.world.level.material.Fluid fluid) {
        return forge.fluids().stream().filter(stack -> stack.getFluid().isSame(fluid)).mapToInt(FluidStack::getAmount).sum();
    }

    /** Sous la temperature de son liquide (1 000 degres pour le metal d'essai), l'objet d'addon ne fond pas. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void addonItemDoesNotMeltWhenTooCold(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = ExpansionGameTests.buildForge(helper, 1, 0, false);
        forge.setTemperature(900);
        forge.items().setStackInSlot(0, new ItemStack(Items.EMERALD));
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(amount(forge, PikoTestContent.TEST_METAL.get()) == 0, "rien ne fond a 900 degres");
            helper.assertTrue(forge.items().getStackInSlot(0).is(Items.EMERALD), "l'emeraude reste");
            helper.succeed();
        });
    }

    /** La fonte d'addon (piko_test:melting/emerald) : une emeraude donne 144 mB de metal d'essai. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void addonItemMelts(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = ExpansionGameTests.buildForge(helper, 1, 2, false);
        forge.setTemperature(1400);
        forge.items().setStackInSlot(0, new ItemStack(Items.EMERALD));
        helper.succeedWhen(() -> helper.assertTrue(amount(forge, PikoTestContent.TEST_METAL.get()) == 144,
                "144 mB de metal d'essai, obtenu " + amount(forge, PikoTestContent.TEST_METAL.get())));
    }

    /** L'alliage d'addon : 1 part de metal d'essai et 1 de cuivre en fusion donnent 2 parts de gaz d'essai. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void addonAlloyForms(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = ExpansionGameTests.buildForge(helper, 1, 2, false);
        forge.setTemperature(1400);
        forge.addFluid(new FluidStack(PikoTestContent.TEST_METAL.get(), 144));
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_COPPER).stack(144));
        helper.succeedWhen(() -> {
            helper.assertTrue(amount(forge, PikoTestContent.TEST_GAS.get()) == 288, "288 mB de gaz d'essai");
            helper.assertTrue(amount(forge, PikoTestContent.TEST_METAL.get()) == 0, "le metal d'essai est consomme");
        });
    }

    private static final BlockPos TABLE = new BlockPos(1, 1, 1);

    /** La recette d'addon piko_test:casting/test_metal_block : avec le moule a bloc, 500 mB de metal d'essai font un bloc d'emeraude. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void addonCastingRecipeUsesItsCost(GameTestHelper helper) {
        helper.setBlock(TABLE, PikoBlocks.CASTING_TABLE.get());
        CastingTableBlockEntity table = helper.getBlockEntity(TABLE);
        table.guiItems().setStackInSlot(CastingTableBlockEntity.MOLD, new ItemStack(PikoItems.BLOCK_MOLD.get()));
        int filled = table.tank().fill(new FluidStack(PikoTestContent.TEST_METAL.get(), 1_000), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(filled == 500, "la table prend le cout de la recette, 500 mB : " + filled);
        helper.succeedWhen(() -> {
            helper.assertTrue(table.output().is(Items.EMERALD_BLOCK), "un bloc d'emeraude coule");
            helper.assertTrue(table.tank().isEmpty(), "les 500 mB sont consommes");
        });
    }

    /** Un liquide sans moulage (ni recette, ni lingot ou bloc dans ses caracteristiques) n'entre pas dans la table. */
    @GameTest(template = "empty")
    public static void liquidWithoutCastIsRefused(GameTestHelper helper) {
        helper.setBlock(TABLE, PikoBlocks.CASTING_TABLE.get());
        CastingTableBlockEntity table = helper.getBlockEntity(TABLE);
        for (var mold : List.of(PikoItems.INGOT_MOLD.get(), PikoItems.BLOCK_MOLD.get())) {
            table.guiItems().setStackInSlot(CastingTableBlockEntity.MOLD, new ItemStack(mold));
            helper.assertTrue(table.tank().fill(new FluidStack(Fluids.WATER, 1_000), IFluidHandler.FluidAction.EXECUTE) == 0, "pas d'eau");
            helper.assertTrue(table.tank().fill(new FluidStack(PikoTestContent.TEST_GAS.get(), 1_000), IFluidHandler.FluidAction.EXECUTE) == 0,
                    "pas de gaz d'essai");
        }
        helper.succeed();
    }

    /** La recette d'addon piko_test:distilling/test_gas : une emeraude et 200 mB d'eau donnent 300 mB de gaz d'essai. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void addonDistillingRecipe(GameTestHelper helper) {
        helper.setBlock(TABLE, PikoBlocks.DISTILLER.get());
        DistillerBlockEntity distiller = helper.getBlockEntity(TABLE);
        distiller.getEnergy().setStored(20_000);
        distiller.fluids().fill(new FluidStack(Fluids.WATER, 600), IFluidHandler.FluidAction.EXECUTE);
        distiller.guiItems().setStackInSlot(DistillerBlockEntity.INPUT, new ItemStack(Items.EMERALD));
        helper.succeedWhen(() -> {
            helper.assertTrue(distiller.output().getFluid().getFluid().isSame(PikoTestContent.TEST_GAS.get())
                    && distiller.output().getFluidAmount() == 300, "300 mB de gaz d'essai");
            helper.assertTrue(distiller.water().getFluidAmount() == 400, "200 mB d'eau consommes");
        });
    }

    /** JEI montre les recettes chargees : une page par fonte dont l'entree a des objets (celle du pack d'essai comprise), et le moulage d'essai. */
    @GameTest(template = "empty")
    public static void jeiDisplaysFollowRecipes(GameTestHelper helper) {
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        long meltings = recipes.getAllRecipesFor(ForgeRecipeTypes.MELTING.get()).stream()
                .filter(holder -> holder.value().input().getItems().length > 0).count();
        var pages = fr.piko.compat.jei.ForgeDisplays.melting(recipes);
        // la fonte d'essai du lingot de fer perd contre celle de Piko (piko: passe avant piko_test:) : elle n'a pas de page
        helper.assertTrue(pages.size() == meltings - 1, "une page par fonte qui sert : " + pages.size() + " pour " + meltings);
        helper.assertTrue(pages.stream().anyMatch(page -> page.items().stream().anyMatch(items -> items.stream().anyMatch(item -> item.is(Items.EMERALD)))),
                "la fonte d'essai de l'emeraude est montree");
        helper.assertTrue(fr.piko.compat.jei.ForgeDisplays.casting(recipes).stream()
                .anyMatch(page -> page.outItems().stream().anyMatch(items -> items.stream().anyMatch(item -> item.is(Items.EMERALD_BLOCK)))),
                "le moulage d'essai du bloc d'emeraude est montre");
        helper.assertTrue(fr.piko.compat.jei.ForgeDisplays.alloys(recipes).size() == recipes.getAllRecipesFor(ForgeRecipeTypes.FORGE_ALLOYING.get()).size(),
                "une page par alliage");
        helper.assertTrue(fr.piko.compat.jei.ForgeDisplays.distilling(recipes).size() == recipes.getAllRecipesFor(ForgeRecipeTypes.DISTILLING.get()).size() - 1,
                "une page par distillation qui sert (la glace compactee d'essai perd contre celle de Piko)");
        helper.succeed();
    }

    /**
     * La premiere recette par identifiant gagne, dans la forge comme dans JEI : le lingot de fer fond en fer fondu (piko:melting/ingots_iron
     * passe avant piko_test:melting/iron_ingot), et JEI ne le montre que sur cette page.
     */
    @GameTest(template = "empty")
    public static void jeiShowsOnlyTheWinningRecipe(GameTestHelper helper) {
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        var winner = fr.piko.forge.ForgeRecipes.melting(helper.getLevel(), iron).orElseThrow().value().result();
        helper.assertTrue(winner.getFluid().isSame(PikoFluids.get(PikoFluid.MOLTEN_IRON).source().get()), "le fer fond en fer fondu : " + winner.getFluid());
        var pages = fr.piko.compat.jei.ForgeDisplays.melting(recipes).stream()
                .filter(page -> page.items().stream().anyMatch(items -> items.stream().anyMatch(item -> item.is(Items.IRON_INGOT)))).toList();
        helper.assertTrue(pages.size() == 1, "le lingot de fer sur une seule page : " + pages.size());
        helper.assertTrue(pages.get(0).outFluids().get(0).getFluid().isSame(winner.getFluid()), "la page de la recette gagnante");
        var ice = fr.piko.compat.jei.ForgeDisplays.distilling(recipes).stream()
                .filter(page -> page.items().stream().anyMatch(items -> items.stream().anyMatch(item -> item.is(Items.PACKED_ICE)))).toList();
        helper.assertTrue(ice.size() == 1, "la glace compactee sur une seule page : " + ice.size());
        helper.succeed();
    }
}

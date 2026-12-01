package fr.piko.test;

import static fr.piko.test.CreateRecipeGameTests.item;
import static fr.piko.test.CreateRecipeGameTests.process;

import fr.piko.Piko;
import fr.piko.compat.create.CreateCompat;
import fr.piko.compat.mekanism.MekanismCompat;
import fr.piko.datagen.PikoMekanismRecipes;
import fr.piko.registry.PikoBlocks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les recettes de Mekanism dans les machines Piko ({@link PikoMekanismRecipes}). Aucune classe de Mekanism n'est importee : sans lui,
 * les recettes doivent etre absentes et les tests de machine reussissent tout de suite. Avec {@code -Ppiko.mekanism=true}, Create est
 * charge aussi ; ajouter {@code -Ppiko.noCreate=true} essaie Mekanism seul.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class MekanismRecipeGameTests {
    /** Chaque recette existe avec Mekanism (et Create quand elle en depend), sauf quand Create la remplace ; sinon non. */
    @GameTest(template = "empty")
    public static void mekanismRecipesFollowTheirMods(GameTestHelper helper) {
        CreateRecipeGameTests.recipesFollowTheirMods(helper, PikoMekanismRecipes.ALL);
    }

    /** Aucune autre recette de la machine ne prend les memes entrees, recettes de Create et de Piko comprises. */
    @GameTest(template = "empty")
    public static void mekanismRecipesHaveNoRival(GameTestHelper helper) {
        CreateRecipeGameTests.recipesHaveNoRival(helper, PikoMekanismRecipes.ALL);
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void crusherDoublesOsmiumOre(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.CRUSHER.get(), "mekanism:dust_osmium", 2, new ItemStack(item("mekanism:osmium_ore")));
    }

    /** La redstone rend plus chez Mekanism que chez Create, sur les deux minerais : 12 par minerai. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void crusherEnrichesRedstoneOre(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.CRUSHER.get(), "minecraft:redstone", 12, new ItemStack(Items.DEEPSLATE_REDSTONE_ORE));
    }

    /** Le minerai de charbon de pierre : 2 charbons par minerai, avec ou sans Create (qui n'en donne que 1,75). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void crusherDoublesStoneCoalOre(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.CRUSHER.get(), "minecraft:coal", 2, new ItemStack(Items.COAL_ORE));
    }

    /** L'obsidienne donne 4 poudres : celles de Create s'il est la (meme tag), sinon celles de Mekanism. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void crusherPowdersObsidian(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        String powder = CreateCompat.isLoaded() ? "create:powdered_obsidian" : "mekanism:dust_obsidian";
        process(helper, PikoBlocks.CRUSHER.get(), powder, 4, new ItemStack(Items.OBSIDIAN));
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void purifierTriplesAncientDebris(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.PURIFIER.get(), "minecraft:netherite_scrap", 3, new ItemStack(Items.ANCIENT_DEBRIS));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void pressCompactsDiamondDust(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.ELECTRIC_PRESS.get(), "minecraft:diamond", 1, new ItemStack(item("mekanism:dust_diamond")));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void alloySmelterInfusesCopper(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.ALLOY_SMELTER.get(), "mekanism:alloy_infused", 1, new ItemStack(Items.REDSTONE),
                new ItemStack(Items.COPPER_INGOT));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void alloySmelterMakesBronze(GameTestHelper helper) {
        if (!MekanismCompat.isLoaded()) {
            helper.succeed();
            return;
        }
        process(helper, PikoBlocks.ALLOY_SMELTER.get(), "mekanism:ingot_bronze", 4, new ItemStack(Items.COPPER_INGOT, 3),
                new ItemStack(item("mekanism:dust_tin")));
    }
}

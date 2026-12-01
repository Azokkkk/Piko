package fr.piko.test;

import fr.piko.Piko;
import fr.piko.armor.StellarArmorStats;
import fr.piko.fluid.PikoFluid;
import fr.piko.forge.ForgeControllerBlockEntity;
import fr.piko.forge.ForgeRecipes;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoTags;
import fr.piko.stellaria.AbyssiteFeature;
import fr.piko.stellaria.Stellaria;
import fr.piko.stellaria.StellariaFeatures;
import fr.piko.tool.Infusion;
import fr.piko.tool.MiningLocks;
import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Paliers 6, 7 et 8 : matieres (celestium ardent, aurorite, aurorium, abyssite, abyssium), alliages de la forge qui les produisent, et outils et armure qui en sont faits. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StellarTierGameTests {
    /** Quantite d'alliage qu'un liquide d'essence vaut, en mB : sa quantite fois la sortie de l'alliage, divisee par sa part. */
    private static int worthInAlloy(GameTestHelper helper, PikoFluid output, PikoFluid part, int amount) {
        var alloy = alloyOf(helper, output);
        int ratio = alloy.inputs().stream().filter(input -> PikoFluids.of(input) == part).findFirst().orElseThrow().getAmount();
        return amount * alloy.result().getAmount() / ratio;
    }

    /** L'alliage de datapack qui produit {@code output}. */
    private static fr.piko.api.forge.AlloyRecipe alloyOf(GameTestHelper helper, PikoFluid output) {
        return ForgeRecipes.alloys(helper.getLevel()).stream().map(net.minecraft.world.item.crafting.RecipeHolder::value)
                .filter(candidate -> PikoFluids.of(candidate.result()) == output).findFirst().orElseThrow();
    }

    /** Vrai si l'objet fond (recette de datapack) en {@code amount} mB de {@code fluid}. */
    private static boolean meltsTo(GameTestHelper helper, Item item, PikoFluid fluid, int amount) {
        var melting = ForgeRecipes.melting(helper.getLevel(), new ItemStack(item));
        return melting.isPresent() && PikoFluids.of(melting.get().value().result()) == fluid && melting.get().value().result().getAmount() == amount;
    }

    /**
     * 5 chauffages et du plasma (3 200 degres) : 432 de celestium et 144 d'essence du gardien donnent 576 de celestium ardent.
     * Sans essence, rien ne se forme ; avec, tout le celestium passe.
     */
    @GameTest(template = "empty7", timeoutTicks = 300)
    public static void ardentCelestiumNeedsGuardianEssence(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = ExpansionGameTests.buildForge(helper, 1, 5, false);
        forge.setTemperature(3200);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_CELESTIUM).stack(432));
        forge.addFluid(PikoFluids.get(PikoFluid.STELLAR_PLASMA).stack(300));
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_ARDENT_CELESTIUM) == 0, "pas de celestium ardent sans essence");
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_CELESTIUM) == 432, "le celestium attend l'essence");
                })
                .thenExecute(() -> forge.addFluid(PikoFluids.get(PikoFluid.GUARDIAN_ESSENCE).stack(144)))
                .thenWaitUntil(() -> {
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_ARDENT_CELESTIUM) == 576,
                            "576 de celestium ardent, obtenu " + ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_ARDENT_CELESTIUM));
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_CELESTIUM) == 0
                            && ExpansionGameTests.amount(forge, PikoFluid.GUARDIAN_ESSENCE) == 0, "plus de celestium ni d'essence");
                })
                .thenSucceed();
    }

    /** Meme forge, a partir de 3 100 degres : 432 d'aurorite et 144 d'essence de l'Archonte donnent 576 d'aurorium. */
    @GameTest(template = "empty7", timeoutTicks = 300)
    public static void auroriumNeedsArchonEssence(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = ExpansionGameTests.buildForge(helper, 1, 5, false);
        forge.setTemperature(3100);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_AURORITE).stack(432));
        forge.addFluid(PikoFluids.get(PikoFluid.STELLAR_PLASMA).stack(300));
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_AURORIUM) == 0, "pas d'aurorium sans essence");
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_AURORITE) == 432, "l'aurorite attend l'essence");
                })
                .thenExecute(() -> forge.addFluid(PikoFluids.get(PikoFluid.ARCHON_ESSENCE).stack(144)))
                .thenWaitUntil(() -> {
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_AURORIUM) == 576,
                            "576 d'aurorium, obtenu " + ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_AURORIUM));
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_AURORITE) == 0
                            && ExpansionGameTests.amount(forge, PikoFluid.ARCHON_ESSENCE) == 0, "plus d'aurorite ni d'essence");
                })
                .thenSucceed();
    }

    /** Un objet de boss fond en 288 d'essence, et 288 d'essence font 4 fois plus d'alliage : 1 152 mB, soit 8 lingots. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void bossItemsMeltToEssence(GameTestHelper helper) {
        helper.assertTrue(meltsTo(helper, PikoItems.GUARDIAN_CORE.get(), PikoFluid.GUARDIAN_ESSENCE, 288),
                "le noyau du Gardien fond en 288 d'essence du gardien");
        helper.assertTrue(meltsTo(helper, PikoItems.ARCHON_HALO.get(), PikoFluid.ARCHON_ESSENCE, 288),
                "le halo de l'Archonte fond en 288 d'essence de l'Archonte");
        helper.assertTrue(worthInAlloy(helper, PikoFluid.MOLTEN_ARDENT_CELESTIUM, PikoFluid.GUARDIAN_ESSENCE, 288) == 8 * ForgeRecipes.INGOT,
                "le noyau vaut 8 lingots de celestium ardent");
        helper.assertTrue(worthInAlloy(helper, PikoFluid.MOLTEN_AURORIUM, PikoFluid.ARCHON_ESSENCE, 288) == 8 * ForgeRecipes.INGOT,
                "le halo vaut 8 lingots d'aurorium");
        helper.succeed();
    }

    /** Les matieres nouvelles fondent comme les autres : 144 le lingot, 216 le brut, 288 le minerai, 1 296 le bloc. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void stellarMetalsMeltAtTheirAmounts(GameTestHelper helper) {
        checkMelts(helper, PikoItems.CELESTIUM_INGOT.get(), PikoFluid.MOLTEN_CELESTIUM, 144);
        checkMelts(helper, PikoItems.RAW_CELESTIUM.get(), PikoFluid.MOLTEN_CELESTIUM, 216);
        checkMelts(helper, PikoItems.CELESTIUM_ORE.get(), PikoFluid.MOLTEN_CELESTIUM, 288);
        checkMelts(helper, PikoItems.CELESTIUM_BLOCK.get(), PikoFluid.MOLTEN_CELESTIUM, 1296);
        checkMelts(helper, PikoItems.AURORITE_INGOT.get(), PikoFluid.MOLTEN_AURORITE, 144);
        checkMelts(helper, PikoItems.RAW_AURORITE.get(), PikoFluid.MOLTEN_AURORITE, 216);
        checkMelts(helper, PikoItems.AURORITE_ORE.get(), PikoFluid.MOLTEN_AURORITE, 288);
        checkMelts(helper, PikoItems.ARDENT_CELESTIUM_INGOT.get(), PikoFluid.MOLTEN_ARDENT_CELESTIUM, 144);
        checkMelts(helper, PikoItems.AURORIUM_INGOT.get(), PikoFluid.MOLTEN_AURORIUM, 144);
        // Chaque lingot de la table de moulage est celui du liquide
        helper.assertTrue(PikoFluid.MOLTEN_CELESTIUM.ingot() == PikoItems.CELESTIUM_INGOT.get(), "lingot de celestium");
        helper.assertTrue(PikoFluid.MOLTEN_AURORITE.ingot() == PikoItems.AURORITE_INGOT.get(), "lingot d'aurorite");
        helper.assertTrue(PikoFluid.MOLTEN_ARDENT_CELESTIUM.ingot() == PikoItems.ARDENT_CELESTIUM_INGOT.get(), "lingot de celestium ardent");
        helper.assertTrue(PikoFluid.MOLTEN_AURORIUM.ingot() == PikoItems.AURORIUM_INGOT.get(), "lingot d'aurorium");
        helper.succeed();
    }

    private static void checkMelts(GameTestHelper helper, Item item, PikoFluid fluid, int amount) {
        helper.assertTrue(meltsTo(helper, item, fluid, amount), item + " fond en " + amount + " mB de " + fluid.id());
    }

    /** Le brut d'aurorite se cuit (four et haut fourneau) ; le minerai et les lingots portent les etiquettes communes. */
    @GameTest(template = "empty")
    public static void auroriteSmeltsAndIsTagged(GameTestHelper helper) {
        var level = helper.getLevel();
        var input = new SingleRecipeInput(new ItemStack(PikoItems.RAW_AURORITE.get()));
        var smelting = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
        helper.assertTrue(smelting.isPresent() && smelting.get().value().getResultItem(level.registryAccess()).is(PikoItems.AURORITE_INGOT.get()),
                "l'aurorite brute cuit en lingot au four");
        var blasting = level.getRecipeManager().getRecipeFor(RecipeType.BLASTING, input, level);
        helper.assertTrue(blasting.isPresent() && blasting.get().value().getResultItem(level.registryAccess()).is(PikoItems.AURORITE_INGOT.get()),
                "et au haut fourneau");
        helper.assertTrue(new ItemStack(PikoItems.AURORIUM_INGOT.get()).is(PikoTags.Items.INGOTS_AURORIUM), "c:ingots/aurorium");
        helper.assertTrue(new ItemStack(PikoItems.ARDENT_CELESTIUM_INGOT.get()).is(PikoTags.Items.INGOTS_ARDENT_CELESTIUM), "c:ingots/ardent_celestium");
        helper.assertTrue(new ItemStack(PikoItems.AURORITE_INGOT.get()).is(PikoTags.Items.INGOTS_AURORITE), "c:ingots/aurorite");
        helper.assertTrue(new ItemStack(PikoItems.RAW_AURORITE.get()).is(PikoTags.Items.RAW_MATERIALS_AURORITE), "c:raw_materials/aurorite");
        helper.assertTrue(new ItemStack(PikoItems.AURORITE_ORE.get()).is(PikoTags.Items.ORES_AURORITE), "c:ores/aurorite (objet)");
        helper.assertTrue(PikoBlocks.AURORITE_ORE.get().defaultBlockState().is(PikoTags.Blocks.ORES_AURORITE), "c:ores/aurorite (bloc)");
        helper.assertTrue(new ItemStack(PikoItems.GUARDIAN_CORE.get()).is(PikoTags.Items.MELTS_TO_GUARDIAN_ESSENCE), "le noyau fond en essence du gardien");
        helper.assertTrue(new ItemStack(PikoItems.ARCHON_HALO.get()).is(PikoTags.Items.MELTS_TO_ARCHON_ESSENCE), "le halo fond en essence de l'Archonte");
        helper.assertTrue(new ItemStack(PikoItems.ARCHON_HALO.get()).getRarity() == Rarity.EPIC
                && new ItemStack(PikoItems.ARCHON_HALO.get()).getMaxStackSize() == 16, "halo : epique, 16 par pile");
        helper.assertTrue(new ItemStack(PikoItems.ARDENT_CELESTIUM_INGOT.get()).has(DataComponents.FIRE_RESISTANT)
                && new ItemStack(PikoItems.AURORIUM_INGOT.get()).has(DataComponents.FIRE_RESISTANT)
                && new ItemStack(PikoItems.ARCHON_HALO.get()).has(DataComponents.FIRE_RESISTANT), "les alliages et le halo resistent au feu");
        helper.succeed();
    }

    // --- Palier 8 : abyssite, abyssium et coeur du neant ---

    /**
     * 5 chauffages, du plasma et de l'oxygene (3 500 degres, on part de 3 400) : 432 d'abyssite et 144 d'essence du Leviathan donnent 576 d'abyssium.
     * Sans essence, rien ne se forme ; avec, toute l'abyssite passe.
     */
    @GameTest(template = "empty7", timeoutTicks = 300)
    public static void abyssiumNeedsLeviathanEssence(GameTestHelper helper) {
        ForgeControllerBlockEntity forge = ExpansionGameTests.buildForge(helper, 1, 5, false);
        forge.setTemperature(3400);
        forge.addFluid(PikoFluids.get(PikoFluid.MOLTEN_ABYSSITE).stack(432));
        forge.addFluid(PikoFluids.get(PikoFluid.STELLAR_PLASMA).stack(300));
        forge.addFluid(PikoFluids.get(PikoFluid.OXYGEN).stack(400));
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> {
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_ABYSSIUM) == 0, "pas d'abyssium sans essence");
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_ABYSSITE) == 432, "l'abyssite attend l'essence");
                })
                .thenExecute(() -> forge.addFluid(PikoFluids.get(PikoFluid.LEVIATHAN_ESSENCE).stack(144)))
                .thenWaitUntil(() -> {
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_ABYSSIUM) == 576,
                            "576 d'abyssium, obtenu " + ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_ABYSSIUM));
                    helper.assertTrue(ExpansionGameTests.amount(forge, PikoFluid.MOLTEN_ABYSSITE) == 0
                            && ExpansionGameTests.amount(forge, PikoFluid.LEVIATHAN_ESSENCE) == 0, "plus d'abyssite ni d'essence");
                })
                .thenSucceed();
    }

    /** Le coeur du neant fond en 288 d'essence du Leviathan, et 288 d'essence font 4 fois plus d'alliage : 1 152 mB, soit 8 lingots d'abyssium. */
    @GameTest(template = "empty")
    public static void voidHeartMeltsToEssence(GameTestHelper helper) {
        helper.assertTrue(meltsTo(helper, PikoItems.VOID_HEART.get(), PikoFluid.LEVIATHAN_ESSENCE, 288),
                "le coeur du neant fond en 288 d'essence du Leviathan");
        helper.assertTrue(worthInAlloy(helper, PikoFluid.MOLTEN_ABYSSIUM, PikoFluid.LEVIATHAN_ESSENCE, 288) == 8 * ForgeRecipes.INGOT,
                "le coeur vaut 8 lingots d'abyssium");
        helper.assertTrue(new ItemStack(PikoItems.VOID_HEART.get()).is(PikoTags.Items.MELTS_TO_LEVIATHAN_ESSENCE), "le coeur fond en essence du Leviathan");
        helper.assertTrue(new ItemStack(PikoItems.VOID_HEART.get()).getRarity() == Rarity.EPIC
                && new ItemStack(PikoItems.VOID_HEART.get()).getMaxStackSize() == 16, "coeur : epique, 16 par pile");
        helper.assertTrue(new ItemStack(PikoItems.VOID_HEART.get()).has(DataComponents.FIRE_RESISTANT), "le coeur resiste au feu");
        helper.succeed();
    }

    /** L'abyssite brute se cuit (four et haut fourneau), fond comme les autres metaux, et ses objets portent les etiquettes communes. */
    @GameTest(template = "empty")
    public static void abyssiteSmeltsAndIsTagged(GameTestHelper helper) {
        var level = helper.getLevel();
        var input = new SingleRecipeInput(new ItemStack(PikoItems.RAW_ABYSSITE.get()));
        var smelting = level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, input, level);
        helper.assertTrue(smelting.isPresent() && smelting.get().value().getResultItem(level.registryAccess()).is(PikoItems.ABYSSITE_INGOT.get()),
                "l'abyssite brute cuit en lingot au four");
        var blasting = level.getRecipeManager().getRecipeFor(RecipeType.BLASTING, input, level);
        helper.assertTrue(blasting.isPresent() && blasting.get().value().getResultItem(level.registryAccess()).is(PikoItems.ABYSSITE_INGOT.get()),
                "et au haut fourneau");
        helper.assertTrue(new ItemStack(PikoItems.ABYSSIUM_INGOT.get()).is(PikoTags.Items.INGOTS_ABYSSIUM), "c:ingots/abyssium");
        helper.assertTrue(new ItemStack(PikoItems.ABYSSITE_INGOT.get()).is(PikoTags.Items.INGOTS_ABYSSITE), "c:ingots/abyssite");
        helper.assertTrue(new ItemStack(PikoItems.RAW_ABYSSITE.get()).is(PikoTags.Items.RAW_MATERIALS_ABYSSITE), "c:raw_materials/abyssite");
        helper.assertTrue(new ItemStack(PikoItems.ABYSSITE_ORE.get()).is(PikoTags.Items.ORES_ABYSSITE), "c:ores/abyssite (objet)");
        helper.assertTrue(PikoBlocks.ABYSSITE_ORE.get().defaultBlockState().is(PikoTags.Blocks.ORES_ABYSSITE), "c:ores/abyssite (bloc)");
        helper.assertTrue(new ItemStack(PikoItems.ABYSSIUM_INGOT.get()).has(DataComponents.FIRE_RESISTANT), "l'abyssium resiste au feu");
        // La fonte : 144 le lingot, 216 le brut, 288 le minerai (pas de bloc), et chaque lingot de la table de moulage est celui du liquide
        checkMelts(helper, PikoItems.ABYSSITE_INGOT.get(), PikoFluid.MOLTEN_ABYSSITE, 144);
        checkMelts(helper, PikoItems.RAW_ABYSSITE.get(), PikoFluid.MOLTEN_ABYSSITE, 216);
        checkMelts(helper, PikoItems.ABYSSITE_ORE.get(), PikoFluid.MOLTEN_ABYSSITE, 288);
        checkMelts(helper, PikoItems.ABYSSIUM_INGOT.get(), PikoFluid.MOLTEN_ABYSSIUM, 144);
        helper.assertTrue(PikoFluid.MOLTEN_ABYSSITE.ingot() == PikoItems.ABYSSITE_INGOT.get(), "lingot d'abyssite");
        helper.assertTrue(PikoFluid.MOLTEN_ABYSSIUM.ingot() == PikoItems.ABYSSIUM_INGOT.get(), "lingot d'abyssium");
        helper.assertTrue(PikoFluid.LEVIATHAN_ESSENCE.ingot() == null, "l'essence ne se moule pas");
        helper.assertTrue(PikoFluid.MOLTEN_ABYSSITE.celsius() == 2700 && PikoFluid.MOLTEN_ABYSSIUM.celsius() == 3400
                && PikoFluid.LEVIATHAN_ESSENCE.celsius() == 1600, "temperatures de fonte : 2 700, 3 400 et 1 600");
        // L'alliage : 3 d'abyssite + 1 d'essence donnent 4 d'abyssium, a 3 400 degres, avec 20 mB de plasma pour 144 produits
        var alloy = alloyOf(helper, PikoFluid.MOLTEN_ABYSSIUM);
        helper.assertTrue(alloy.result().getAmount() == 4 && alloy.celsius() == 3400 && alloy.plasma() == 20, "alliage : 4 parts, 3 400 degres, 20 de plasma");
        // Les liquides nouveaux viennent a la suite de l'essence de l'Archonte : MachineScreen lit les liquides par leur rang
        helper.assertTrue(PikoFluid.ARCHON_ESSENCE.ordinal() + 1 == PikoFluid.MOLTEN_ABYSSITE.ordinal()
                && PikoFluid.MOLTEN_ABYSSITE.ordinal() < PikoFluid.MOLTEN_ABYSSIUM.ordinal()
                && PikoFluid.MOLTEN_ABYSSIUM.ordinal() < PikoFluid.LEVIATHAN_ESSENCE.ordinal(), "les liquides s'ajoutent apres l'essence de l'Archonte");
        helper.succeed();
    }

    // --- Outils et armure des paliers 6, 7 et 8 ---

    /** Les valeurs des deux nouveaux paliers, la chaine de montee, et les anciens objets (rang 4 = astralium) qui restent lisibles. */
    @GameTest(template = "empty")
    public static void newTierValues(GameTestHelper helper) {
        ToolTier ardent = ToolTier.ARDENT_CELESTIUM;
        helper.assertTrue(ardent.durability() == 6500 && ardent.speed() == 16f && ardent.attackBonus() == 6f && ardent.infusionSlots() == 4,
                "celestium ardent : 6500 / 16 / 6 / 4 emplacements");
        ToolTier aurorium = ToolTier.AURORIUM;
        helper.assertTrue(aurorium.durability() == 8500 && aurorium.speed() == 18f && aurorium.attackBonus() == 7f && aurorium.infusionSlots() == 5,
                "aurorium : 8500 / 18 / 7 / 5 emplacements");
        helper.assertTrue(ToolTier.ASTRALIUM.next() == ardent && ardent.next() == aurorium && aurorium.next() == ToolTier.ABYSSIUM,
                "la chaine : astralium -> celestium ardent -> aurorium -> abyssium");
        helper.assertTrue(ardent.repairItem() == PikoItems.ARDENT_CELESTIUM_INGOT.get() && aurorium.repairItem() == PikoItems.AURORIUM_INGOT.get(),
                "chaque palier se repare avec son lingot");
        helper.assertTrue(ardent.metal() == PikoFluid.MOLTEN_ARDENT_CELESTIUM && aurorium.metal() == PikoFluid.MOLTEN_AURORIUM,
                "chaque palier se monte avec son metal fondu");
        helper.assertTrue(ToolTier.forIngot(new ItemStack(PikoItems.ARDENT_CELESTIUM_INGOT.get())) == ardent
                && ToolTier.forIngot(new ItemStack(PikoItems.AURORIUM_INGOT.get())) == aurorium, "l'autel reconnait les deux lingots");
        helper.assertTrue(ardent.translationKey().equals("tool.piko.tier.ardent_celestium") && aurorium.translationKey().equals("tool.piko.tier.aurorium"),
                "cles de langue des paliers");
        // Les rangs sont ranges tels quels dans les objets : les anciens mondes gardent leur palier
        helper.assertTrue(ToolTier.byOrdinal(0) == ToolTier.STELLARITE && ToolTier.byOrdinal(4) == ToolTier.ASTRALIUM
                && ToolTier.byOrdinal(5) == ardent && ToolTier.byOrdinal(6) == aurorium, "les rangs 0 a 4 n'ont pas bouge");
        // Les etiquettes de minage existent, vides ici : un outil du palier mine tout ce que l'astralium mine
        helper.assertTrue(ardent.incorrectBlocks().location().equals(Piko.id("incorrect_for_ardent_tool"))
                && aurorium.incorrectBlocks().location().equals(Piko.id("incorrect_for_aurorium_tool")), "etiquettes des blocs mal minables");
        for (var tag : java.util.List.of(PikoTags.Blocks.INCORRECT_FOR_ARDENT_TOOL, PikoTags.Blocks.INCORRECT_FOR_AURORIUM_TOOL,
                PikoTags.Blocks.NEEDS_ARDENT_TOOL, PikoTags.Blocks.NEEDS_AURORIUM_TOOL)) {
            helper.assertTrue(BuiltInRegistries.BLOCK.getTag(tag).isPresent(), "l'etiquette " + tag.location() + " est generee");
        }
        ItemStack pickaxe = ToolStats.create(PikoItems.PICKAXE.get(), ardent);
        helper.assertTrue(pickaxe.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()) && pickaxe.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()),
                "une pioche en celestium ardent recolte l'obsidienne et le diamant");
        helper.succeed();
    }

    /**
     * Le palier 8 (abyssium) : valeurs, fin de la chaine de montee, lingot et metal fondu, rang range tel quel dans les objets (7), couleur, et mine :
     * il reprend l'etiquette vide de l'aurorium, donc recolte tout ce que mine un outil Piko.
     */
    @GameTest(template = "empty")
    public static void tierEightValues(GameTestHelper helper) {
        ToolTier abyssium = ToolTier.ABYSSIUM;
        helper.assertTrue(abyssium.durability() == 11000 && abyssium.speed() == 20f && abyssium.attackBonus() == 8f && abyssium.infusionSlots() == 5,
                "abyssium : 11000 / 20 / 8 / 5 emplacements");
        helper.assertTrue(ToolTier.AURORIUM.next() == abyssium && abyssium.next() == null, "la chaine : aurorium -> abyssium -> rien");
        helper.assertTrue(abyssium.repairItem() == PikoItems.ABYSSIUM_INGOT.get(), "l'abyssium se repare avec son lingot");
        helper.assertTrue(abyssium.metal() == PikoFluid.MOLTEN_ABYSSIUM, "l'abyssium se monte avec son metal fondu");
        helper.assertTrue(ToolTier.forIngot(new ItemStack(PikoItems.ABYSSIUM_INGOT.get())) == abyssium, "l'autel reconnait le lingot d'abyssium");
        helper.assertTrue(abyssium.translationKey().equals("tool.piko.tier.abyssium"), "cle de langue : " + abyssium.translationKey());
        helper.assertTrue(abyssium.color() == 0xFF5B3FD8, "couleur de l'abime : " + Integer.toHexString(abyssium.color()));
        // Les rangs 0 a 6 n'ont pas bouge : l'abyssium prend le rang 7
        helper.assertTrue(abyssium.ordinal() == 7 && ToolTier.byOrdinal(7) == abyssium && ToolTier.byOrdinal(4) == ToolTier.ASTRALIUM
                && ToolTier.byOrdinal(5) == ToolTier.ARDENT_CELESTIUM && ToolTier.byOrdinal(6) == ToolTier.AURORIUM, "les rangs 0 a 6 n'ont pas bouge");
        helper.assertTrue(ToolTier.values().length == 8 && ToolTier.CLAW_TIERS == 5, "huit paliers, dont cinq pour les griffes");
        helper.assertTrue(abyssium.incorrectBlocks() == PikoTags.Blocks.INCORRECT_FOR_AURORIUM_TOOL, "meme etiquette de blocs mal minables que l'aurorium (vide)");
        ItemStack pickaxe = ToolStats.create(PikoItems.PICKAXE.get(), abyssium);
        helper.assertTrue(pickaxe.getMaxDamage() == 11000, "pioche : 11000 de durabilite : " + pickaxe.getMaxDamage());
        helper.assertTrue(pickaxe.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()) && pickaxe.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()),
                "une pioche en abyssium recolte l'obsidienne et le diamant");
        helper.succeed();
    }

    /** Armure sur un porte-armure (armure de base 0) : 4 pieces du palier donnent sa defense, sa robustesse, son recul et sa durabilite. */
    private static ArmorStand stand(GameTestHelper helper, ToolTier tier) {
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(2, 1, 2));
        stand.setItemSlot(EquipmentSlot.HEAD, StellarArmorStats.create(PikoItems.STELLAR_HELMET.get(), tier));
        stand.setItemSlot(EquipmentSlot.CHEST, StellarArmorStats.create(PikoItems.STELLAR_CHESTPLATE.get(), tier));
        stand.setItemSlot(EquipmentSlot.LEGS, StellarArmorStats.create(PikoItems.STELLAR_LEGGINGS.get(), tier));
        stand.setItemSlot(EquipmentSlot.FEET, StellarArmorStats.create(PikoItems.STELLAR_BOOTS.get(), tier));
        return stand;
    }

    private static void checkArmor(GameTestHelper helper, ArmorStand stand, int armor, double knockback, int chestDurability) {
        helper.assertTrue(stand.getArmorValue() == armor, armor + " d'armure : " + stand.getArmorValue());
        helper.assertTrue(stand.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 20, "20 de robustesse : " + stand.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        helper.assertTrue(Math.abs(stand.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - knockback) < 1e-6,
                knockback + " de recul : " + stand.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
        helper.assertTrue(stand.getItemBySlot(EquipmentSlot.CHEST).getMaxDamage() == chestDurability,
                "plastron : " + chestDurability + " de durabilite, pas " + stand.getItemBySlot(EquipmentSlot.CHEST).getMaxDamage());
    }

    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void ardentArmorValues(GameTestHelper helper) {
        ArmorStand ardent = stand(helper, ToolTier.ARDENT_CELESTIUM);
        helper.succeedWhen(() -> checkArmor(helper, ardent, 24, 0.6, 16 * 90));
    }

    @GameTest(template = "empty5", timeoutTicks = 100)
    public static void auroriumArmorValues(GameTestHelper helper) {
        ArmorStand aurorium = stand(helper, ToolTier.AURORIUM);
        helper.succeedWhen(() -> checkArmor(helper, aurorium, 26, 0.6, 16 * 110));
    }

    // Palier 8 : voir GearGameTests.abyssiumArmorTopsThePack (41 d'armure, au-dessus du plafond vanilla de 30 que leve AttributeFix).

    private static ItemStack toolIn(InfusionAltarBlockEntity altar) {
        return altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.TOOL);
    }

    /**
     * Une pioche en astralium impregnee monte d'un palier avec 3 lingots de celestium ardent, puis d'un autre avec 432 mB d'aurorium fondu :
     * l'impregnation est gardee, la durabilite et les emplacements suivent le palier.
     */
    @GameTest(template = "empty5", timeoutTicks = 600)
    public static void astraliumUpgradesToArdentKeepingInfusions(GameTestHelper helper) {
        helper.setBlock(new BlockPos(2, 1, 2), PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity altar = helper.getBlockEntity(new BlockPos(2, 1, 2));
        altar.getEnergy().setStored(20_000);
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM, Infusion.FORTUNE));
        altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST,
                new ItemStack(PikoItems.ARDENT_CELESTIUM_INGOT.get(), InfusionAltarBlockEntity.UPGRADE_INGOTS));
        helper.startSequence()
                .thenIdle(InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    ItemStack tool = toolIn(altar);
                    helper.assertTrue(ToolStats.tier(tool) == ToolTier.ARDENT_CELESTIUM, "la pioche passe en celestium ardent : " + ToolStats.tier(tool));
                    helper.assertTrue(tool.getMaxDamage() == 6500, "6500 de durabilite : " + tool.getMaxDamage());
                    helper.assertTrue(PikoToolItem.infusions(tool).has(Infusion.FORTUNE), "la Fortune est gardee");
                    helper.assertTrue(ToolStats.tier(tool).infusionSlots() == 4, "4 emplacements");
                    helper.assertTrue(altar.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).isEmpty(), "les 3 lingots sont consommes");
                })
                .thenExecute(() -> altar.tank().fill(PikoFluids.get(PikoFluid.MOLTEN_AURORIUM).stack(InfusionAltarBlockEntity.UPGRADE_COST),
                        IFluidHandler.FluidAction.EXECUTE))
                .thenIdle(InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    ItemStack tool = toolIn(altar);
                    helper.assertTrue(ToolStats.tier(tool) == ToolTier.AURORIUM, "puis en aurorium : " + ToolStats.tier(tool));
                    helper.assertTrue(tool.getMaxDamage() == 8500, "8500 de durabilite : " + tool.getMaxDamage());
                    helper.assertTrue(PikoToolItem.infusions(tool).has(Infusion.FORTUNE), "la Fortune est encore la");
                    helper.assertTrue(ToolStats.tier(tool).infusionSlots() == 5, "5 emplacements");
                    helper.assertTrue(altar.tank().isEmpty(), "432 mB consommes");
                })
                .thenSucceed();
    }

    /**
     * Une pioche en aurorium impregnee monte a l'abyssium avec 3 lingots, une seconde avec 432 mB du metal fondu (deux autels, cote a cote, travaillent
     * ensemble) : l'impregnation est gardee, la durabilite et les emplacements suivent le palier, et c'est le sommet.
     */
    @GameTest(template = "empty5", timeoutTicks = 400)
    public static void auroriumUpgradesToAbyssiumKeepingInfusions(GameTestHelper helper) {
        BlockPos ingotsAt = new BlockPos(1, 1, 2);
        BlockPos fluidAt = new BlockPos(3, 1, 2);
        helper.setBlock(ingotsAt, PikoBlocks.INFUSION_ALTAR.get());
        helper.setBlock(fluidAt, PikoBlocks.INFUSION_ALTAR.get());
        InfusionAltarBlockEntity byIngots = helper.getBlockEntity(ingotsAt);
        InfusionAltarBlockEntity byFluid = helper.getBlockEntity(fluidAt);
        for (InfusionAltarBlockEntity altar : java.util.List.of(byIngots, byFluid)) {
            altar.getEnergy().setStored(20_000);
            altar.guiItems().setStackInSlot(InfusionAltarBlockEntity.TOOL, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.AURORIUM, Infusion.FORTUNE));
        }
        byIngots.guiItems().setStackInSlot(InfusionAltarBlockEntity.CATALYST,
                new ItemStack(PikoItems.ABYSSIUM_INGOT.get(), InfusionAltarBlockEntity.UPGRADE_INGOTS));
        byFluid.tank().fill(PikoFluids.get(PikoFluid.MOLTEN_ABYSSIUM).stack(InfusionAltarBlockEntity.UPGRADE_COST), IFluidHandler.FluidAction.EXECUTE);
        helper.startSequence()
                .thenIdle(InfusionAltarBlockEntity.TICKS + 20)
                .thenExecute(() -> {
                    for (InfusionAltarBlockEntity altar : java.util.List.of(byIngots, byFluid)) {
                        ItemStack tool = toolIn(altar);
                        helper.assertTrue(ToolStats.tier(tool) == ToolTier.ABYSSIUM, "la pioche passe en abyssium : " + ToolStats.tier(tool));
                        helper.assertTrue(tool.getMaxDamage() == 11000, "11000 de durabilite : " + tool.getMaxDamage());
                        helper.assertTrue(PikoToolItem.infusions(tool).has(Infusion.FORTUNE), "la Fortune est gardee");
                        helper.assertTrue(ToolStats.tier(tool).infusionSlots() == 5, "5 emplacements");
                    }
                    helper.assertTrue(byIngots.guiItems().getStackInSlot(InfusionAltarBlockEntity.CATALYST).isEmpty(), "les 3 lingots sont consommes");
                    helper.assertTrue(byFluid.tank().isEmpty(), "432 mB consommes");
                })
                .thenSucceed();
    }

    /** Les griffes du PikoCat restent a 5 paliers (le niveau est range sur 3 bits) : pas de griffes en celestium ardent, en aurorium ni en abyssium. */
    @GameTest(template = "empty")
    public static void clawsStopAtAstralium(GameTestHelper helper) {
        helper.assertTrue(ToolTier.CLAW_TIERS == 5 && PikoItems.PIKOCAT_CLAWS.size() == 5, "5 griffes : " + PikoItems.PIKOCAT_CLAWS.size());
        helper.assertTrue(ToolTier.values()[ToolTier.CLAW_TIERS - 1] == ToolTier.ASTRALIUM, "la derniere est celle de l'astralium");
        for (ToolTier tier : new ToolTier[] {ToolTier.ARDENT_CELESTIUM, ToolTier.AURORIUM, ToolTier.ABYSSIUM}) {
            helper.assertTrue(helper.getLevel().getRecipeManager().byKey(Piko.id("pikocat_claws_" + tier.id())).isEmpty(),
                    "pas de recette de griffes en " + tier.id());
            helper.assertFalse(BuiltInRegistries.ITEM.containsKey(Piko.id("pikocat_claws_" + tier.id())), "pas d'objet de griffes en " + tier.id());
        }
        helper.succeed();
    }

    /**
     * La chaine de progres de la suite des boss : gardien -> feu du gardien (le lingot de celestium ardent) -> Archonte -> aurore forgee (le
     * lingot d'aurorium). Les deux jalons de metal se gagnent en possedant le lingot ; l'Archonte reste accordee par le code seul, a chaque
     * participant. Les icones disent ce que chaque progres recompense.
     */
    @GameTest(template = "empty")
    public static void bossAdvancementsChain(GameTestHelper helper) {
        assertAdvancement(helper, "ardent_celestium", "guardian", PikoItems.ARDENT_CELESTIUM_INGOT.get(), AdvancementType.GOAL, false);
        assertAdvancement(helper, "archon", "ardent_celestium", PikoItems.ARCHON_HALO.get(), AdvancementType.CHALLENGE, true);
        assertAdvancement(helper, "aurorium", "archon", PikoItems.AURORIUM_INGOT.get(), AdvancementType.GOAL, false);
        helper.succeed();
    }

    /**
     * La suite de la chaine, avec le Leviathan : aurorium -> Seigneur de l'abime (le Leviathan, accorde par le code a chaque participant)
     * -> le fond du neant (le lingot d'abyssium) ; legend -> Mythique, un outil ou une piece d'armure Piko du palier 8 (rang 7). Le
     * critere de Mythique ne laisse passer que ce palier, sur les six outils comme sur les quatre pieces d'armure.
     */
    @GameTest(template = "empty")
    public static void leviathanAdvancementsChain(GameTestHelper helper) {
        assertAdvancement(helper, "void_leviathan", "aurorium", PikoItems.VOID_HEART.get(), AdvancementType.CHALLENGE, true);
        assertAdvancement(helper, "abyssium", "void_leviathan", PikoItems.ABYSSIUM_INGOT.get(), AdvancementType.GOAL, false);
        assertAdvancement(helper, "mythic", "legend", PikoItems.PICKAXE.get(), AdvancementType.CHALLENGE, false);
        var mythic = helper.getLevel().getServer().getAdvancements().get(Piko.id("mythic")).value();
        helper.assertTrue(ToolTier.ABYSSIUM.ordinal() == 7, "l'abyssium est de rang 7 : " + ToolTier.ABYSSIUM.ordinal());
        var instance = (InventoryChangeTrigger.TriggerInstance) mythic.criteria().get("item_0").triggerInstance();
        helper.assertTrue(instance.items().size() == 1, "un seul predicat d'objet : " + instance.items());
        ItemPredicate predicate = instance.items().get(0);
        for (var tool : PikoItems.tools()) {
            helper.assertTrue(predicate.test(ToolStats.create(tool.get(), ToolTier.ABYSSIUM)), "Mythique : " + tool.getId() + " en abyssium");
            helper.assertFalse(predicate.test(ToolStats.create(tool.get(), ToolTier.AURORIUM)), "Mythique : pas " + tool.getId() + " en aurorium");
        }
        for (var piece : java.util.List.of(PikoItems.STELLAR_HELMET, PikoItems.STELLAR_CHESTPLATE, PikoItems.STELLAR_LEGGINGS, PikoItems.STELLAR_BOOTS)) {
            helper.assertTrue(predicate.test(StellarArmorStats.create(piece.get(), ToolTier.ABYSSIUM)), "Mythique : " + piece.getId() + " en abyssium");
            helper.assertFalse(predicate.test(StellarArmorStats.create(piece.get(), ToolTier.AURORIUM)), "Mythique : pas " + piece.getId() + " en aurorium");
        }
        helper.assertFalse(predicate.test(new ItemStack(Items.NETHERITE_PICKAXE)), "Mythique : pas une pioche de netherite");
        helper.succeed();
    }

    /**
     * Un progres de l'arbre Piko : charge, de ce parent, avec cette icone et ce cadre ; accorde par le code seul (critere « done » sans
     * declencheur) ou en possedant un objet (critere « item_0 »).
     */
    private static void assertAdvancement(GameTestHelper helper, String id, String parent, Item icon, AdvancementType type, boolean byCode) {
        AdvancementHolder holder = helper.getLevel().getServer().getAdvancements().get(Piko.id(id));
        helper.assertTrue(holder != null, "le progres piko:" + id + " est charge");
        helper.assertTrue(holder.value().parent().equals(Optional.of(Piko.id(parent))), id + " pend de " + parent + " : " + holder.value().parent());
        var display = holder.value().display().orElseThrow();
        helper.assertTrue(display.getIcon().is(icon), id + " : icone " + display.getIcon());
        helper.assertTrue(display.getType() == type, id + " : cadre " + display.getType());
        var criteria = holder.value().criteria();
        if (byCode) {
            helper.assertTrue(criteria.keySet().equals(java.util.Set.of("done")) && criteria.get("done").trigger() == CriteriaTriggers.IMPOSSIBLE,
                    id + " ne se gagne que par le code : " + criteria.keySet());
        } else {
            helper.assertTrue(criteria.keySet().equals(java.util.Set.of("item_0")) && criteria.get("item_0").trigger() == CriteriaTriggers.INVENTORY_CHANGED,
                    id + " se gagne en possedant l'objet : " + criteria.keySet());
        }
    }

    // --- Verrous de minage de l'aurorite (palier 6) et de l'abyssite (palier 7) ---

    /** Un outil "d'un autre mod" : il mine et recolte tout ce qui se mine a la pioche, sans jamais refuser de butin (aucune etiquette de palier). */
    private static ItemStack moddedPickaxe() {
        ItemStack stack = new ItemStack(Items.DIAMOND_PICKAXE);
        stack.set(DataComponents.TOOL, new Tool(java.util.List.of(Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_PICKAXE, 9f)), 1f, 1));
        return stack;
    }

    /**
     * Ce que le joueur recolte avec cet outil en main : le test complet de NeoForge (celui de la casse et du calcul de vitesse, qui passe par l'evenement).
     * {@code tagsAlone} : verifie aussi le test vanilla, qui ne regarde que l'outil et ses etiquettes, sans l'evenement.
     */
    private static void checkHarvest(GameTestHelper helper, ServerPlayer player, ItemStack tool, BlockState state, BlockPos pos, boolean expected,
            boolean tagsAlone, String label) {
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        helper.assertTrue(state.canHarvestBlock(helper.getLevel(), pos, player) == expected, label + " : canHarvestBlock doit etre " + expected);
        if (tagsAlone) {
            helper.assertTrue(player.hasCorrectToolForDrops(state) == expected, label + " : hasCorrectToolForDrops doit etre " + expected);
        }
    }

    /**
     * L'aurorite ne donne son butin qu'avec un outil Piko du palier 6 ou plus : ni la main, ni le netherite, ni l'astralium,
     * ni la pioche d'un autre mod qui recolte pourtant tout. Le reste des blocs n'est pas touche.
     */
    @GameTest(template = "empty")
    public static void auroriteNeedsArdentTool(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, PikoBlocks.AURORITE_ORE.get());
        BlockState aurorite = helper.getBlockState(pos);
        BlockPos absolute = helper.absolutePos(pos);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_verrou_aurorite", GameType.SURVIVAL);

        // Le palier demande : l'aurorite le palier 6, la pierre astrale rien
        BlockState stone = PikoBlocks.ASTRAL_STONE.get().defaultBlockState();
        helper.assertTrue(MiningLocks.requiredTier(aurorite) == ToolTier.ARDENT_CELESTIUM, "l'aurorite demande le celestium ardent : " + MiningLocks.requiredTier(aurorite));
        helper.assertTrue(MiningLocks.requiredTier(stone) == null, "la pierre astrale ne demande aucun palier : " + MiningLocks.requiredTier(stone));
        helper.assertTrue(MiningLocks.requiredTier(Blocks.OBSIDIAN.defaultBlockState()) == null, "l'obsidienne non plus");

        // Les etiquettes : minable a la pioche, refusee a tous les paliers inferieurs
        helper.assertTrue(aurorite.is(BlockTags.MINEABLE_WITH_PICKAXE), "l'aurorite se mine a la pioche");
        helper.assertTrue(aurorite.is(PikoTags.Blocks.NEEDS_ARDENT_TOOL) && !aurorite.is(PikoTags.Blocks.NEEDS_AURORIUM_TOOL), "needs_ardent_tool seulement");
        for (var incorrect : java.util.List.of(BlockTags.INCORRECT_FOR_WOODEN_TOOL, BlockTags.INCORRECT_FOR_STONE_TOOL, BlockTags.INCORRECT_FOR_IRON_TOOL,
                BlockTags.INCORRECT_FOR_GOLD_TOOL, BlockTags.INCORRECT_FOR_DIAMOND_TOOL, BlockTags.INCORRECT_FOR_NETHERITE_TOOL)) {
            helper.assertTrue(aurorite.is(incorrect), "l'aurorite est mal minable avec " + incorrect.location());
        }
        helper.assertFalse(aurorite.is(PikoTags.Blocks.INCORRECT_FOR_ARDENT_TOOL) || aurorite.is(PikoTags.Blocks.INCORRECT_FOR_AURORIUM_TOOL),
                "mais pas avec les paliers 6 et 7");

        // Les outils : seuls les paliers 6 et 7 de Piko recoltent (les etiquettes suffisent pour la main, le netherite et les outils Piko)
        checkHarvest(helper, player, ItemStack.EMPTY, aurorite, absolute, false, true, "main vide");
        checkHarvest(helper, player, new ItemStack(Items.NETHERITE_PICKAXE), aurorite, absolute, false, true, "pioche en netherite");
        checkHarvest(helper, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM), aurorite, absolute, false, true, "pioche Piko en astralium");
        checkHarvest(helper, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ARDENT_CELESTIUM), aurorite, absolute, true, true,
                "pioche Piko en celestium ardent");
        checkHarvest(helper, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.AURORIUM), aurorite, absolute, true, true, "pioche Piko en aurorium");
        checkHarvest(helper, player, ToolStats.create(PikoItems.HAMMER.get(), ToolTier.ARDENT_CELESTIUM), aurorite, absolute, true, true,
                "marteau Piko en celestium ardent");

        // allows : la meme regle sans joueur
        helper.assertFalse(MiningLocks.allows(ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM), aurorite), "allows : l'astralium ne suffit pas");
        helper.assertTrue(MiningLocks.allows(ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ARDENT_CELESTIUM), aurorite), "allows : le celestium ardent suffit");
        helper.assertTrue(MiningLocks.allows(ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.AURORIUM), aurorite), "allows : l'aurorium suffit");
        helper.assertFalse(MiningLocks.allows(new ItemStack(Items.NETHERITE_PICKAXE), aurorite) || MiningLocks.allows(ItemStack.EMPTY, aurorite),
                "allows : ni le netherite ni la main");
        helper.assertTrue(MiningLocks.allows(ItemStack.EMPTY, stone) && MiningLocks.allows(new ItemStack(Items.WOODEN_PICKAXE), Blocks.DIRT.defaultBlockState()),
                "allows : tout est permis sur un bloc sans palier");

        // La pioche d'un autre mod recolte tout pour l'outil lui-meme : c'est l'evenement qui la refuse
        ItemStack modded = moddedPickaxe();
        helper.assertTrue(modded.isCorrectToolForDrops(aurorite), "cette pioche recolterait l'aurorite sans le verrou");
        checkHarvest(helper, player, modded, aurorite, absolute, false, false, "pioche d'un autre mod");

        // Le verrou ne touche que les blocs qui demandent un palier : le reste suit les regles de vanilla et des autres mods
        checkHarvest(helper, player, modded, stone, absolute, true, true, "pioche d'un autre mod sur la pierre astrale");
        checkHarvest(helper, player, new ItemStack(Items.DIAMOND_PICKAXE), Blocks.OBSIDIAN.defaultBlockState(), absolute, true, true, "diamant sur l'obsidienne");
        checkHarvest(helper, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM), Blocks.OBSIDIAN.defaultBlockState(), absolute, true, true,
                "astralium sur l'obsidienne");
        checkHarvest(helper, player, ItemStack.EMPTY, Blocks.DIRT.defaultBlockState(), absolute, true, true, "main vide sur la terre");
        checkHarvest(helper, player, ItemStack.EMPTY, Blocks.DIAMOND_ORE.defaultBlockState(), absolute, false, true, "main vide sur le diamant (regle de vanilla)");
        helper.succeed();
    }

    /**
     * L'abyssite ne donne son butin qu'avec un outil Piko du palier 7 ou plus : ni la main, ni le netherite, ni l'astralium, ni le celestium ardent
     * (qui recolte pourtant l'aurorite), ni la pioche d'un autre mod qui recolte tout. Le verrou de l'aurorite ne bouge pas.
     */
    @GameTest(template = "empty")
    public static void abyssiteNeedsAuroriumTool(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, PikoBlocks.ABYSSITE_ORE.get());
        BlockState abyssite = helper.getBlockState(pos);
        BlockPos absolute = helper.absolutePos(pos);
        ServerPlayer player = AutocraftGameTests.fakePlayer(helper, "piko_verrou_abyssite", GameType.SURVIVAL);

        // Le palier demande : l'abyssite le palier 7, l'aurorite toujours le 6
        helper.assertTrue(MiningLocks.requiredTier(abyssite) == ToolTier.AURORIUM, "l'abyssite demande l'aurorium : " + MiningLocks.requiredTier(abyssite));
        helper.assertTrue(MiningLocks.requiredTier(PikoBlocks.AURORITE_ORE.get().defaultBlockState()) == ToolTier.ARDENT_CELESTIUM,
                "l'aurorite demande toujours le celestium ardent");

        // Les etiquettes : minable a la pioche, refusee a tous les paliers inferieurs, vanilla compris
        helper.assertTrue(abyssite.is(BlockTags.MINEABLE_WITH_PICKAXE), "l'abyssite se mine a la pioche");
        helper.assertTrue(abyssite.is(PikoTags.Blocks.NEEDS_AURORIUM_TOOL) && !abyssite.is(PikoTags.Blocks.NEEDS_ARDENT_TOOL), "needs_aurorium_tool seulement");
        for (var incorrect : java.util.List.of(BlockTags.INCORRECT_FOR_WOODEN_TOOL, BlockTags.INCORRECT_FOR_STONE_TOOL, BlockTags.INCORRECT_FOR_IRON_TOOL,
                BlockTags.INCORRECT_FOR_GOLD_TOOL, BlockTags.INCORRECT_FOR_DIAMOND_TOOL, BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
                PikoTags.Blocks.INCORRECT_FOR_ARDENT_TOOL)) {
            helper.assertTrue(abyssite.is(incorrect), "l'abyssite est mal minable avec " + incorrect.location());
        }
        helper.assertFalse(abyssite.is(PikoTags.Blocks.INCORRECT_FOR_AURORIUM_TOOL), "mais pas avec l'aurorium");

        // Les outils : seuls les paliers 7 et 8 de Piko recoltent
        checkHarvest(helper, player, ItemStack.EMPTY, abyssite, absolute, false, true, "main vide");
        checkHarvest(helper, player, new ItemStack(Items.NETHERITE_PICKAXE), abyssite, absolute, false, true, "pioche en netherite");
        checkHarvest(helper, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ASTRALIUM), abyssite, absolute, false, true, "pioche Piko en astralium");
        checkHarvest(helper, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ARDENT_CELESTIUM), abyssite, absolute, false, true,
                "pioche Piko en celestium ardent");
        checkHarvest(helper, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.AURORIUM), abyssite, absolute, true, true, "pioche Piko en aurorium");
        checkHarvest(helper, player, ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ABYSSIUM), abyssite, absolute, true, true, "pioche Piko en abyssium");
        checkHarvest(helper, player, ToolStats.create(PikoItems.HAMMER.get(), ToolTier.ABYSSIUM), abyssite, absolute, true, true,
                "marteau Piko en abyssium");

        // allows : la meme regle sans joueur
        helper.assertFalse(MiningLocks.allows(ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ARDENT_CELESTIUM), abyssite), "allows : le celestium ardent ne suffit pas");
        helper.assertTrue(MiningLocks.allows(ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.AURORIUM), abyssite), "allows : l'aurorium suffit");
        helper.assertTrue(MiningLocks.allows(ToolStats.create(PikoItems.PICKAXE.get(), ToolTier.ABYSSIUM), abyssite), "allows : l'abyssium suffit");

        // La pioche d'un autre mod recolte tout pour l'outil lui-meme : c'est l'evenement qui la refuse
        ItemStack modded = moddedPickaxe();
        helper.assertTrue(modded.isCorrectToolForDrops(abyssite), "cette pioche recolterait l'abyssite sans le verrou");
        checkHarvest(helper, player, modded, abyssite, absolute, false, false, "pioche d'un autre mod");
        helper.succeed();
    }

    /**
     * L'aurorite sort du sol de chaque etage d'iles dans les trois biomes de Stellaria. Les biomes viennent du datapack : le serveur
     * de test les a, meme sans la dimension. La liste des minerais doit etre la meme (et dans le meme ordre) dans les trois biomes,
     * sinon Minecraft refuse l'ordre des decorations au demarrage.
     */
    @GameTest(template = "empty")
    public static void auroriteGeneratesInEveryStellariaBiome(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var biomes = access.registryOrThrow(Registries.BIOME);
        var auroriteKey = Piko.id("stellaria/aurorite_ore");
        var celestiumKey = Piko.id("stellaria/celestium_ore");
        java.util.List<java.util.List<ResourceLocation>> perBiome = new java.util.ArrayList<>();
        for (ResourceKey<Biome> key : fr.piko.stellaria.StellariaBiomes.ALL) {
            Biome biome = biomes.get(key);
            helper.assertTrue(biome != null, key.location() + " : biome absent du registre");
            var ores = biome.getGenerationSettings().features().get(GenerationStep.Decoration.UNDERGROUND_ORES.ordinal()).stream()
                    .map(holder -> holder.unwrapKey().orElseThrow().location()).toList();
            helper.assertTrue(ores.contains(auroriteKey), key.location() + " : piko:stellaria/aurorite_ore absent des minerais : " + ores);
            helper.assertTrue(ores.indexOf(auroriteKey) == ores.indexOf(celestiumKey) + 1,
                    key.location() + " : l'aurorite suit le celestium dans la liste : " + ores);
            perBiome.add(ores);
        }
        helper.assertTrue(perBiome.stream().allMatch(perBiome.get(0)::equals),
                "meme liste de minerais, dans le meme ordre, dans les dix biomes : " + perBiome);

        // L'element place existe et son filon est de 4 blocs d'aurorite, dans la pierre astrale seulement
        var placed = access.registryOrThrow(Registries.PLACED_FEATURE).get(auroriteKey);
        helper.assertTrue(placed != null, "l'element place piko:stellaria/aurorite_ore existe");
        var config = placed.feature().value().config();
        helper.assertTrue(config instanceof OreConfiguration ore && ore.size == 4 && ore.targetStates.size() == 1
                        && ore.targetStates.get(0).state.is(PikoBlocks.AURORITE_ORE.get())
                        && ore.targetStates.get(0).target.test(PikoBlocks.ASTRAL_STONE.get().defaultBlockState(), helper.getLevel().getRandom())
                        && !ore.targetStates.get(0).target.test(Blocks.STONE.defaultBlockState(), helper.getLevel().getRandom()),
                "4 blocs d'aurorite dans la pierre astrale seulement : " + config);
        helper.succeed();
    }

    /**
     * L'abyssite pend sous les iles qui donnent sur le vide. cluster change 2 a 4 blocs de pierre astrale : le plafond, puis ses voisins
     * pris au hasard dans une boite de 3 x 2 x 3 au-dessus du premier bloc d'air. Sous la grappe, vignes et cristaux tiennent encore.
     * Une pierre astrale posee sur autre chose que du vide n'est pas un plafond : place() n'y met rien.
     * Tout se passe en l'air, a 10 blocs du sol et plus, et on rend l'air a la fin.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void abyssiteGrowsInVoidCeilings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AbyssiteFeature feature = StellariaFeatures.ABYSSITE.get();
        BlockState astral = PikoBlocks.ASTRAL_STONE.get().defaultBlockState();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        // Une dalle de pierre astrale de 5 x 3 x 5, de l'air dessous ; le plafond est le centre de son dessous
        BlockPos slabMin = origin.offset(-2, 10, -2), slabMax = origin.offset(2, 12, 2), ceiling = origin.above(10);
        // Un sol : une couche de pierre ordinaire de 16 x 16, la pierre astrale posee dessus (rien dessous ne donne sur le vide)
        BlockPos groundMin = origin.above(30), groundMax = origin.offset(15, 31, 15);
        try {
            // Seeds tirees d'une source : des seeds qui se suivent donnent presque le meme premier tirage
            RandomSource seeds = RandomSource.create(42);
            Set<Integer> sizes = new HashSet<>();
            for (int attempt = 0; attempt < 60; attempt++) {
                fill(level, slabMin, slabMax, astral);
                helper.assertTrue(feature.cluster(level, ceiling, RandomSource.create(seeds.nextLong())), "la grappe se forme sous la dalle");
                int abyssite = 0;
                for (BlockPos pos : BlockPos.betweenClosed(slabMin, slabMax)) {
                    if (!level.getBlockState(pos).is(PikoBlocks.ABYSSITE_ORE.get())) {
                        continue;
                    }
                    abyssite++;
                    helper.assertTrue(Math.abs(pos.getX() - ceiling.getX()) <= 1 && Math.abs(pos.getZ() - ceiling.getZ()) <= 1
                                    && (pos.getY() == ceiling.getY() || pos.getY() == ceiling.getY() + 1),
                            "l'abyssite reste dans la boite de 3 x 2 x 3 au-dessus du premier bloc d'air : " + pos.subtract(ceiling));
                }
                helper.assertTrue(abyssite >= 2 && abyssite <= 4, "2 a 4 blocs d'abyssite : " + abyssite);
                helper.assertTrue(level.getBlockState(ceiling).is(PikoBlocks.ABYSSITE_ORE.get()), "le plafond lui-meme devient de l'abyssite");
                sizes.add(abyssite);
            }
            helper.assertTrue(sizes.equals(Set.of(2, 3, 4)), "les trois tailles de grappe sortent : " + sizes);
            // Pas de pierre astrale, pas de grappe : le bloc reste tel quel
            level.setBlock(ceiling, Blocks.STONE.defaultBlockState(), 2);
            helper.assertTrue(!feature.cluster(level, ceiling, RandomSource.create(1)) && level.getBlockState(ceiling).is(Blocks.STONE),
                    "une pierre ordinaire ne devient pas de l'abyssite");

            // Les vignes et les cristaux pendent sous une grappe comme sous le reste de l'ile
            fill(level, slabMin, slabMax, astral);
            feature.cluster(level, ceiling, RandomSource.create(7));
            helper.assertTrue(level.getBlockState(ceiling).is(PikoBlocks.ABYSSITE_ORE.get()), "le plafond est de l'abyssite");
            boolean hung = StellariaFeatures.UNDERSIDE.get().hang(level, ceiling.below(), RandomSource.create(1));
            BlockState below = level.getBlockState(ceiling.below());
            helper.assertTrue(hung && (below.is(PikoBlocks.AURORA_VINES.get()) || below.is(PikoBlocks.SKY_CRYSTAL.get())),
                    "une vigne ou un cristal pend sous la grappe : " + below);

            // Un sol de pierre sous la pierre astrale : aucun plafond astral, aucune grappe (la dalle d'avant est rendue a l'air d'abord)
            fill(level, origin.offset(-2, 3, -2), origin.offset(2, 12, 2), Blocks.AIR.defaultBlockState());
            fill(level, groundMin, groundMax.below(), Blocks.STONE.defaultBlockState());
            fill(level, groundMin.above(), groundMax, astral);
            place(feature, level, origin, 5);
            for (BlockPos pos : BlockPos.betweenClosed(groundMin.above(), groundMax)) {
                helper.assertTrue(level.getBlockState(pos).is(PikoBlocks.ASTRAL_STONE.get()), pos.subtract(origin) + " : la pierre astrale d'un sol reste telle quelle");
            }
        } finally {
            fill(level, origin.offset(-2, 3, -2), origin.offset(2, 12, 2), Blocks.AIR.defaultBlockState());
            fill(level, groundMin, groundMax, Blocks.AIR.defaultBlockState());
        }
        helper.succeed();
    }

    /**
     * place() cherche les plafonds dans 16 colonnes du troncon et s'arrete a 4 grappes : sur une dalle de 16 x 16 (donc 256 plafonds
     * possibles), il y a de 8 a 16 blocs d'abyssite, et pas un de plus.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void abyssitePlacementStopsAtFourClusters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AbyssiteFeature feature = StellariaFeatures.ABYSSITE.get();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        BlockPos slabMin = origin.above(20), slabMax = origin.offset(15, 21, 15);
        try {
            fill(level, slabMin, slabMax, PikoBlocks.ASTRAL_STONE.get().defaultBlockState());
            helper.assertTrue(place(feature, level, origin, 3), "des plafonds de pierre astrale : des grappes se forment");
            int abyssite = 0, underside = 0;
            for (BlockPos pos : BlockPos.betweenClosed(slabMin, slabMax)) {
                if (level.getBlockState(pos).is(PikoBlocks.ABYSSITE_ORE.get())) {
                    abyssite++;
                    underside += pos.getY() == slabMin.getY() ? 1 : 0;
                }
            }
            helper.assertTrue(abyssite >= 8 && abyssite <= 16, "4 grappes de 2 a 4 blocs : " + abyssite);
            helper.assertTrue(underside >= 4, "chaque grappe part du dessous de la dalle : " + underside);
        } finally {
            fill(level, slabMin, slabMax, Blocks.AIR.defaultBlockState());
        }
        helper.succeed();
    }

    /** L'abyssite est dans les trois biomes de Stellaria, juste apres l'aurorite (l'ordre commun des trois est verifie plus haut). */
    @GameTest(template = "empty")
    public static void abyssiteGeneratesInEveryStellariaBiome(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var biomes = access.registryOrThrow(Registries.BIOME);
        var abyssiteKey = Piko.id("stellaria/abyssite_ore");
        var auroriteKey = Piko.id("stellaria/aurorite_ore");
        for (ResourceKey<Biome> key : fr.piko.stellaria.StellariaBiomes.ALL) {
            Biome biome = biomes.get(key);
            helper.assertTrue(biome != null, key.location() + " : biome absent du registre");
            var ores = biome.getGenerationSettings().features().get(GenerationStep.Decoration.UNDERGROUND_ORES.ordinal()).stream()
                    .map(holder -> holder.unwrapKey().orElseThrow().location()).toList();
            helper.assertTrue(ores.contains(abyssiteKey), key.location() + " : piko:stellaria/abyssite_ore absent des minerais : " + ores);
            helper.assertTrue(ores.indexOf(abyssiteKey) == ores.indexOf(auroriteKey) + 1,
                    key.location() + " : l'abyssite suit l'aurorite dans la liste : " + ores);
        }

        // L'element place est notre element de code, enregistre sous piko:abyssite, et ne filtre que par biome (il cherche seul ses plafonds)
        var placed = access.registryOrThrow(Registries.PLACED_FEATURE).get(abyssiteKey);
        helper.assertTrue(placed != null, "l'element place piko:stellaria/abyssite_ore existe");
        helper.assertTrue(placed.feature().value().feature() == StellariaFeatures.ABYSSITE.get(), "il place la grappe d'abyssite : " + placed.feature());
        helper.assertTrue(Piko.id("abyssite").equals(BuiltInRegistries.FEATURE.getKey(StellariaFeatures.ABYSSITE.get())), "enregistre sous piko:abyssite");
        helper.assertTrue(placed.placement().size() == 1 && placed.placement().get(0) instanceof BiomeFilter, "seulement le filtre de biome : " + placed.placement());
        helper.succeed();
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            level.setBlock(pos, state, 2);
        }
    }

    private static boolean place(AbyssiteFeature feature, ServerLevel level, BlockPos origin, long seed) {
        return feature.place(new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(), RandomSource.create(seed),
                origin, NoneFeatureConfiguration.INSTANCE));
    }
}

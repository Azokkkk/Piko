package fr.piko.datagen;

import net.minecraft.core.registries.BuiltInRegistries;
import fr.piko.Piko;
import fr.piko.armor.ModuleType;
import fr.piko.recipe.EngineeringRecipe;
import fr.piko.api.machine.MachineRecipe;
import fr.piko.recipe.PikoMachineRecipeKinds;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoTags;
import fr.piko.registry.StellariaWoods;
import fr.piko.tool.ToolTier;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * Recettes de depart. Les recettes des machines (broyeur, presse, assembleur...)
 * arrivent avec les machines ; celles-ci restent les chemins "manuels" de debut de partie.
 */
public class PikoRecipes extends RecipeProvider {
    public PikoRecipes(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput out) {
        // Fonte, alliages, moulage et distillation : recettes de datapack (fr.piko.api.forge)
        PikoForgeRecipeData.save(out);
        // Cuisson des minerais et poudres
        smeltAndBlast(out, PikoItems.RAW_STELLARITE, PikoItems.STELLARITE_INGOT, 0.7f, "stellarite_ingot_from_raw");
        smeltAndBlast(out, PikoItems.STELLARITE_DUST, PikoItems.STELLARITE_INGOT, 0.1f, "stellarite_ingot_from_dust");
        smeltAndBlast(out, PikoItems.IRON_DUST, Items.IRON_INGOT, 0.1f, "iron_ingot_from_dust");
        smeltAndBlast(out, PikoItems.GOLD_DUST, Items.GOLD_INGOT, 0.1f, "gold_ingot_from_dust");
        smeltAndBlast(out, PikoItems.COPPER_DUST, Items.COPPER_INGOT, 0.1f, "copper_ingot_from_dust");

        // Acier de debut de partie : haut fourneau (la Fonderie d'alliage sera plus rentable)
        SimpleCookingRecipeBuilder.blasting(Ingredient.of(Items.IRON_INGOT), RecipeCategory.MISC, PikoItems.STEEL_INGOT, 0.3f, 200)
                .unlockedBy(getHasName(Items.IRON_INGOT), has(Items.IRON_INGOT))
                .save(out, Piko.id("steel_ingot_from_blasting"));

        storage(out, PikoItems.STELLARITE_INGOT, PikoItems.STELLARITE_BLOCK, "stellarite");
        storage(out, PikoItems.STEEL_INGOT, PikoItems.STEEL_BLOCK, "steel");

        // Plaque d'acier a la main (2 lingots) ; la Presse electrique fera 1 lingot -> 1 plaque
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.STEEL_PLATE)
                .define('S', PikoItems.STEEL_INGOT)
                .pattern("S")
                .pattern("S")
                .unlockedBy(getHasName(PikoItems.STEEL_INGOT), has(PikoItems.STEEL_INGOT))
                .save(out, Piko.id("steel_plate_by_hand"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.COPPER_COIL, 2)
                .define('C', Items.COPPER_INGOT)
                .define('I', Items.IRON_INGOT)
                .pattern(" C ")
                .pattern("CIC")
                .pattern(" C ")
                .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT))
                .save(out, Piko.id("copper_coil"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.BASIC_CIRCUIT, 2)
                .define('R', Items.REDSTONE)
                .define('C', Items.COPPER_INGOT)
                .define('G', Items.GOLD_NUGGET)
                .define('I', Items.IRON_INGOT)
                .pattern("RCR")
                .pattern("GIG")
                .pattern("RCR")
                .unlockedBy(getHasName(Items.REDSTONE), has(Items.REDSTONE))
                .save(out, Piko.id("basic_circuit"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.ADVANCED_CIRCUIT)
                .define('R', Items.REDSTONE)
                .define('N', PikoItems.NEBULA_CRYSTAL)
                .define('B', PikoItems.BASIC_CIRCUIT)
                .define('S', PikoItems.STELLARITE_INGOT)
                .pattern("RNR")
                .pattern("BSB")
                .pattern("RNR")
                .unlockedBy(getHasName(PikoItems.NEBULA_CRYSTAL), has(PikoItems.NEBULA_CRYSTAL))
                .save(out, Piko.id("advanced_circuit"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.ELITE_CIRCUIT)
                .define('D', Items.DIAMOND)
                .define('A', PikoItems.ADVANCED_CIRCUIT)
                .define('P', PikoItems.STEEL_PLATE)
                .pattern("DAD")
                .pattern("APA")
                .pattern("DAD")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT))
                .save(out, Piko.id("elite_circuit"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.ENERGY_CELL)
                .define('S', PikoItems.STEEL_INGOT)
                .define('R', Items.REDSTONE)
                .define('K', PikoItems.COPPER_COIL)
                .pattern("SRS")
                .pattern("RKR")
                .pattern("SRS")
                .unlockedBy(getHasName(PikoItems.COPPER_COIL), has(PikoItems.COPPER_COIL))
                .save(out, Piko.id("energy_cell"));

        energyBlocks(out);
        machineRecipes(out);
        netherAndEnd(out);
        engineeringRecipes(out);
        toolRecipes(out);
        armorRecipes(out);
        storageRecipes(out);
        reactorRecipes(out);
        stellariaRecipes(out);
        pikocatRecipes(out);
    }

    /** PikoCat : croquettes et ameliorations, toutes sans forme a l'etabli. */
    private void pikocatRecipes(RecipeOutput out) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, PikoItems.STELLAR_KIBBLE, 4)
                .requires(Tags.Items.FOODS_RAW_FISH).requires(PikoItems.STELLARITE_DUST)
                .unlockedBy(getHasName(PikoItems.STELLARITE_DUST), has(PikoItems.STELLARITE_DUST)).save(out, Piko.id("stellar_kibble"));
        for (ToolTier tier : java.util.Arrays.copyOf(ToolTier.values(), ToolTier.CLAW_TIERS)) {
            Item metal = tier.repairItem();
            ShapelessRecipeBuilder.shapeless(RecipeCategory.COMBAT, PikoItems.pikocatClaws(tier.ordinal() + 1))
                    .requires(metal, 2).requires(Items.FLINT)
                    .unlockedBy(getHasName(metal), has(metal)).save(out, Piko.id("pikocat_claws_" + tier.id()));
        }
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.PIKOCAT_COLLAR)
                .requires(Tags.Items.LEATHERS).requires(Tags.Items.LEATHERS).requires(PikoItems.STELLARITE_INGOT).requires(PikoItems.NEBULA_CRYSTAL)
                .unlockedBy(getHasName(PikoItems.STELLARITE_INGOT), has(PikoItems.STELLARITE_INGOT)).save(out, Piko.id("pikocat_collar"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.PIKOCAT_BELL)
                .requires(Items.GOLD_INGOT).requires(PikoItems.NEBULA_DUST)
                .unlockedBy(getHasName(PikoItems.NEBULA_DUST), has(PikoItems.NEBULA_DUST)).save(out, Piko.id("pikocat_bell"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.PIKOCAT_GOGGLES)
                .requires(Tags.Items.GLASS_PANES).requires(Tags.Items.GLASS_PANES).requires(Tags.Items.LEATHERS).requires(PikoItems.STELLARITE_INGOT)
                .unlockedBy(getHasName(PikoItems.STELLARITE_INGOT), has(PikoItems.STELLARITE_INGOT)).save(out, Piko.id("pikocat_goggles"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.PIKOCAT_PADS)
                .requires(ItemTags.WOOL).requires(ItemTags.WOOL).requires(Tags.Items.FEATHERS).requires(Tags.Items.FEATHERS)
                .unlockedBy(getHasName(Items.FEATHER), has(Items.FEATHER)).save(out, Piko.id("pikocat_pads"));
    }

    private void energyBlocks(RecipeOutput out) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.MACHINE_FRAME)
                .define('P', PikoTags.Items.PLATES_STEEL).define('S', PikoTags.Items.INGOTS_STEEL).define('B', PikoItems.BASIC_CIRCUIT)
                .pattern("PSP").pattern("SBS").pattern("PSP")
                .unlockedBy(getHasName(PikoItems.STEEL_PLATE), has(PikoItems.STEEL_PLATE)).save(out, Piko.id("machine_frame"));

        // Premiere centrale : pas besoin de chassis
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.COMBUSTION_GENERATOR)
                .define('P', PikoTags.Items.PLATES_STEEL).define('C', PikoItems.COPPER_COIL).define('F', Items.FURNACE)
                .define('B', PikoItems.BASIC_CIRCUIT)
                .pattern("PPP").pattern("CFC").pattern("PBP")
                .unlockedBy(getHasName(PikoItems.STEEL_PLATE), has(PikoItems.STEEL_PLATE)).save(out, Piko.id("combustion_generator"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.SOLAR_PANEL)
                .define('G', Tags.Items.GLASS_BLOCKS).define('L', Tags.Items.GEMS_LAPIS).define('D', Items.DAYLIGHT_DETECTOR)
                .define('P', PikoTags.Items.PLATES_STEEL).define('B', PikoItems.BASIC_CIRCUIT)
                .pattern("GGG").pattern("LDL").pattern("PBP")
                .unlockedBy(getHasName(PikoItems.BASIC_CIRCUIT), has(PikoItems.BASIC_CIRCUIT)).save(out, Piko.id("solar_panel"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.ADVANCED_SOLAR_PANEL)
                .define('S', PikoItems.SOLAR_PANEL).define('A', PikoItems.ADVANCED_CIRCUIT).define('N', PikoTags.Items.GEMS_NEBULA)
                .define('E', PikoItems.ENERGY_CELL)
                .pattern("SAS").pattern("NEN").pattern("SAS")
                .unlockedBy(getHasName(PikoItems.SOLAR_PANEL), has(PikoItems.SOLAR_PANEL)).save(out, Piko.id("advanced_solar_panel"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.GEOTHERMAL_GENERATOR)
                .define('P', PikoTags.Items.PLATES_STEEL).define('U', Items.BUCKET).define('M', Items.MAGMA_BLOCK)
                .define('C', PikoItems.COMBUSTION_GENERATOR).define('B', PikoItems.BASIC_CIRCUIT)
                .pattern("PUP").pattern("MCM").pattern("PBP")
                .unlockedBy(getHasName(PikoItems.COMBUSTION_GENERATOR), has(PikoItems.COMBUSTION_GENERATOR)).save(out, Piko.id("geothermal_generator"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.COPPER_CABLE, 12)
                .define('C', Tags.Items.INGOTS_COPPER).define('R', Tags.Items.DUSTS_REDSTONE)
                .pattern("CCC").pattern("RRR").pattern("CCC")
                .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT)).save(out, Piko.id("copper_cable"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.STEEL_CABLE, 8)
                .define('C', PikoItems.COPPER_CABLE).define('P', PikoTags.Items.PLATES_STEEL)
                .pattern("CCC").pattern("CPC").pattern("CCC")
                .unlockedBy(getHasName(PikoItems.COPPER_CABLE), has(PikoItems.COPPER_CABLE)).save(out, Piko.id("steel_cable"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.COSMIC_CABLE, 8)
                .define('C', PikoItems.STEEL_CABLE).define('A', PikoItems.COSMIC_ALLOY)
                .pattern("CCC").pattern("CAC").pattern("CCC")
                .unlockedBy(getHasName(PikoItems.COSMIC_ALLOY), has(PikoItems.COSMIC_ALLOY)).save(out, Piko.id("cosmic_cable"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.STELLAR_CABLE, 8)
                .define('C', PikoItems.COSMIC_CABLE).define('A', PikoTags.Items.INGOTS_ASTRALIUM)
                .pattern("CCC").pattern("CAC").pattern("CCC")
                .unlockedBy(getHasName(PikoItems.ASTRALIUM_INGOT), has(PikoItems.ASTRALIUM_INGOT)).save(out, Piko.id("stellar_cable"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.BASIC_BATTERY)
                .define('P', PikoTags.Items.PLATES_STEEL).define('E', PikoItems.ENERGY_CELL).define('R', Tags.Items.STORAGE_BLOCKS_REDSTONE)
                .pattern("PEP").pattern("ERE").pattern("PEP")
                .unlockedBy(getHasName(PikoItems.ENERGY_CELL), has(PikoItems.ENERGY_CELL)).save(out, Piko.id("basic_battery"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.ADVANCED_BATTERY)
                .define('C', PikoItems.ADVANCED_CIRCUIT).define('B', PikoItems.BASIC_BATTERY).define('N', PikoTags.Items.GEMS_NEBULA)
                .pattern("CBC").pattern("BNB").pattern("CBC")
                .unlockedBy(getHasName(PikoItems.BASIC_BATTERY), has(PikoItems.BASIC_BATTERY)).save(out, Piko.id("advanced_battery"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.COSMIC_BATTERY)
                .define('C', PikoItems.ELITE_CIRCUIT).define('B', PikoItems.ADVANCED_BATTERY).define('A', PikoItems.COSMIC_ALLOY)
                .pattern("CBC").pattern("BAB").pattern("CBC")
                .unlockedBy(getHasName(PikoItems.ADVANCED_BATTERY), has(PikoItems.ADVANCED_BATTERY)).save(out, Piko.id("cosmic_battery"));

        machineBlock(out, PikoItems.CRUSHER, Items.GRINDSTONE, PikoItems.BASIC_CIRCUIT, "crusher");
        machineBlock(out, PikoItems.PURIFIER, PikoItems.NEBULA_CRYSTAL, PikoItems.ADVANCED_CIRCUIT, "purifier");
        machineBlock(out, PikoItems.ELECTRIC_FURNACE, Items.FURNACE, PikoItems.BASIC_CIRCUIT, "electric_furnace");
        machineBlock(out, PikoItems.ALLOY_SMELTER, Items.BLAST_FURNACE, PikoItems.BASIC_CIRCUIT, "alloy_smelter");
        machineBlock(out, PikoItems.ELECTRIC_PRESS, Items.PISTON, PikoItems.BASIC_CIRCUIT, "electric_press");
        machineBlock(out, PikoItems.CIRCUIT_ASSEMBLER, Items.CRAFTER, PikoItems.BASIC_CIRCUIT, "circuit_assembler");
        machineBlock(out, PikoItems.CHARGER, PikoItems.ENERGY_CELL, PikoItems.BASIC_CIRCUIT, "charger");

        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, PikoItems.WRENCH)
                .define('S', PikoTags.Items.INGOTS_STEEL).define('P', PikoTags.Items.PLATES_STEEL)
                .pattern("S S").pattern(" P ").pattern(" S ")
                .unlockedBy(getHasName(PikoItems.STEEL_INGOT), has(PikoItems.STEEL_INGOT)).save(out, Piko.id("wrench"));
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, PikoItems.BASIC_PORTABLE_BATTERY)
                .define('P', PikoTags.Items.PLATES_STEEL).define('E', PikoItems.ENERGY_CELL).define('C', PikoItems.BASIC_CIRCUIT)
                .define('L', Tags.Items.LEATHERS)
                .pattern("PLP").pattern("ECE").pattern("PEP")
                .unlockedBy(getHasName(PikoItems.ENERGY_CELL), has(PikoItems.ENERGY_CELL)).save(out, Piko.id("basic_portable_battery"));
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, PikoItems.ADVANCED_PORTABLE_BATTERY)
                .define('B', PikoItems.BASIC_PORTABLE_BATTERY).define('A', PikoItems.ADVANCED_CIRCUIT).define('S', PikoItems.STELLARITE_INGOT)
                .define('E', PikoItems.ENERGY_CELL)
                .pattern("SES").pattern("ABA").pattern("SES")
                .unlockedBy(getHasName(PikoItems.BASIC_PORTABLE_BATTERY), has(PikoItems.BASIC_PORTABLE_BATTERY)).save(out, Piko.id("advanced_portable_battery"));
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, PikoItems.COSMIC_PORTABLE_BATTERY)
                .define('B', PikoItems.ADVANCED_PORTABLE_BATTERY).define('C', PikoItems.COSMIC_CIRCUIT).define('X', PikoItems.COSMIC_ALLOY)
                .define('F', PikoItems.FUSION_CELL)
                .pattern("XFX").pattern("CBC").pattern("XFX")
                .unlockedBy(getHasName(PikoItems.ADVANCED_PORTABLE_BATTERY), has(PikoItems.ADVANCED_PORTABLE_BATTERY)).save(out, Piko.id("cosmic_portable_battery"));
        // Disques de liquides : un disque d'objets, des seaux et du verre
        for (var pair : List.of(java.util.Map.entry(PikoItems.FLUID_DISK_64, PikoItems.DISK_4K), java.util.Map.entry(PikoItems.FLUID_DISK_256, PikoItems.DISK_16K),
                java.util.Map.entry(PikoItems.FLUID_DISK_1024, PikoItems.DISK_64K))) {
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, pair.getKey())
                    .define('G', Tags.Items.GLASS_BLOCKS).define('B', Items.BUCKET).define('D', pair.getValue())
                    .pattern("GBG").pattern("BDB").pattern("GBG")
                    .unlockedBy(getHasName(pair.getValue()), has(pair.getValue())).save(out, Piko.id(pair.getKey().getId().getPath()));
        }
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.CODEX)
                .requires(Items.BOOK).requires(PikoItems.RAW_STELLARITE)
                .unlockedBy(getHasName(PikoItems.RAW_STELLARITE), has(PikoItems.RAW_STELLARITE)).save(out, Piko.id("codex"));
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, PikoItems.ANALYZER)
                .define('S', PikoTags.Items.INGOTS_STEEL).define('G', Tags.Items.GLASS_PANES).define('C', PikoItems.BASIC_CIRCUIT)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .pattern(" G ").pattern("SCS").pattern("SRS")
                .unlockedBy(getHasName(PikoItems.BASIC_CIRCUIT), has(PikoItems.BASIC_CIRCUIT)).save(out, Piko.id("analyzer"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.SPEED_UPGRADE)
                .define('S', Items.SUGAR).define('R', Tags.Items.DUSTS_REDSTONE).define('A', PikoItems.ADVANCED_CIRCUIT)
                .pattern(" S ").pattern("RAR").pattern(" S ")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("speed_upgrade"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.EFFICIENCY_UPGRADE)
                .define('L', Tags.Items.GEMS_LAPIS).define('R', Tags.Items.DUSTS_REDSTONE).define('A', PikoItems.ADVANCED_CIRCUIT)
                .pattern(" L ").pattern("RAR").pattern(" L ")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("efficiency_upgrade"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.EJECT_UPGRADE)
                .define('H', Items.HOPPER).define('P', Items.PISTON).define('A', PikoItems.ADVANCED_CIRCUIT)
                .pattern(" H ").pattern("PAP").pattern(" H ")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("eject_upgrade"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.CAPACITY_UPGRADE)
                .define('E', PikoItems.ENERGY_CELL).define('R', Tags.Items.DUSTS_REDSTONE).define('A', PikoItems.ADVANCED_CIRCUIT)
                .pattern(" E ").pattern("RAR").pattern(" E ")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("capacity_upgrade"));
    }

    private static void machineBlock(RecipeOutput out, ItemLike result, ItemLike special, ItemLike circuit, String name) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result)
                .define('X', special).define('C', PikoItems.COPPER_COIL).define('M', PikoItems.MACHINE_FRAME)
                .define('P', PikoTags.Items.PLATES_STEEL).define('B', circuit)
                .pattern(" X ").pattern("CMC").pattern("PBP")
                .unlockedBy(getHasName(PikoItems.MACHINE_FRAME), has(PikoItems.MACHINE_FRAME)).save(out, Piko.id(name));
    }

    /**
     * Une sortie qui passe a {@code out} la recette sans forme qu'elle recoit sous un type de Piko qui garde les composants de l'objet de
     * depart ({@code as} : {@link fr.piko.recipe.WirelessUpgradeRecipe#of}, {@link fr.piko.recipe.NovaAbyssalUpgradeRecipe#of}), avec son
     * avancement.
     */
    private static RecipeOutput upgrade(RecipeOutput out,
                                        java.util.function.Function<net.minecraft.world.item.crafting.ShapelessRecipe, net.minecraft.world.item.crafting.Recipe<?>> as) {
        return new RecipeOutput() {
            @Override
            public net.minecraft.advancements.Advancement.Builder advancement() {
                return out.advancement();
            }

            @Override
            public void accept(net.minecraft.resources.ResourceLocation id, net.minecraft.world.item.crafting.Recipe<?> recipe,
                               @javax.annotation.Nullable net.minecraft.advancements.AdvancementHolder advancement,
                               net.neoforged.neoforge.common.conditions.ICondition... conditions) {
                out.accept(id, as.apply((net.minecraft.world.item.crafting.ShapelessRecipe) recipe), advancement, conditions);
            }
        };
    }

    /**
     * Une sortie qui passe a {@code out} la recette sans forme qu'elle recoit, sous le type {@code piko:wireless_card}
     * ({@link fr.piko.recipe.WirelessCardRecipe}), avec son avancement.
     */
    private static RecipeOutput wirelessCard(RecipeOutput out) {
        return new RecipeOutput() {
            @Override
            public net.minecraft.advancements.Advancement.Builder advancement() {
                return out.advancement();
            }

            @Override
            public void accept(net.minecraft.resources.ResourceLocation id, net.minecraft.world.item.crafting.Recipe<?> recipe,
                               @javax.annotation.Nullable net.minecraft.advancements.AdvancementHolder advancement,
                               net.neoforged.neoforge.common.conditions.ICondition... conditions) {
                out.accept(id, fr.piko.recipe.WirelessCardRecipe.of((net.minecraft.world.item.crafting.ShapelessRecipe) recipe), advancement, conditions);
            }
        };
    }

    /**
     * La portee des terminaux sans fil : le point d'acces et son amplificateur, les deux cartes, et la pose de chaque carte dans chacun des
     * deux terminaux sans fil (le resultat porte la carte ; la recette garde le reste du terminal de la grille).
     */
    private static void wirelessRangeRecipes(RecipeOutput out) {
        engineering(out, "wireless_access_point", PikoItems.WIRELESS_ACCESS_POINT.get(), 1, List.of("NEN", "BDB", "PPP"),
                'N', PikoTags.Items.GEMS_NEBULA, 'E', PikoItems.ELITE_CIRCUIT.get(), 'B', PikoItems.COPPER_COIL.get(),
                'D', PikoItems.DATA_CABLE.get(), 'P', PikoTags.Items.PLATES_STEEL);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.RANGE_AMPLIFIER)
                .define('N', PikoTags.Items.GEMS_NEBULA).define('B', PikoItems.COPPER_COIL).define('E', PikoItems.ELITE_CIRCUIT)
                .pattern(" N ").pattern("BEB").pattern(" N ")
                .unlockedBy(getHasName(PikoItems.WIRELESS_ACCESS_POINT), has(PikoItems.WIRELESS_ACCESS_POINT)).save(out, Piko.id("range_amplifier"));
        engineering(out, "infinite_range_card", PikoItems.INFINITE_RANGE_CARD.get(), 1, List.of("NYN", "PCP", "NSN"),
                'N', PikoTags.Items.GEMS_NEBULA, 'Y', Items.ENDER_EYE, 'P', PikoTags.Items.PLATES_STEEL, 'C', PikoItems.COSMIC_CIRCUIT.get(),
                'S', PikoItems.STELLAR_CORE.get());
        ShapelessRecipeBuilder.shapeless(RecipeCategory.TOOLS, PikoItems.INTERDIMENSIONAL_RANGE_CARD)
                .requires(PikoItems.INFINITE_RANGE_CARD).requires(PikoItems.GUARDIAN_CORE).requires(PikoTags.Items.INGOTS_CELESTIUM)
                .requires(PikoTags.Items.INGOTS_CELESTIUM)
                .unlockedBy(getHasName(PikoItems.GUARDIAN_CORE), has(PikoItems.GUARDIAN_CORE)).save(out, Piko.id("interdimensional_range_card"));
        for (var terminal : List.of(PikoItems.WIRELESS_TERMINAL, PikoItems.WIRELESS_CRAFTING_TERMINAL)) {
            for (var card : List.of(PikoItems.INFINITE_RANGE_CARD, PikoItems.INTERDIMENSIONAL_RANGE_CARD)) {
                ItemStack result = new ItemStack(terminal.get());
                result.set(fr.piko.registry.PikoDataComponents.WIRELESS_RANGE_CARD.get(), card.get().card());
                ShapelessRecipeBuilder.shapeless(RecipeCategory.TOOLS, result).requires(terminal).requires(card)
                        .unlockedBy(getHasName(card), has(card))
                        .save(wirelessCard(out), Piko.id(terminal.getId().getPath() + "_" + card.getId().getPath()));
            }
        }
    }

    /** Recette reservee a l'etabli d'ingenieur ; {@code keys} : paires caractere, ingredient. */
    private static void engineering(RecipeOutput out, String name, ItemLike result, int count, List<String> pattern, Object... keys) {
        java.util.Map<Character, Ingredient> key = new java.util.LinkedHashMap<>();
        for (int i = 0; i < keys.length; i += 2) {
            Object value = keys[i + 1];
            key.put((Character) keys[i], value instanceof TagKey<?> tag ? Ingredient.of((TagKey<Item>) tag) : Ingredient.of((ItemLike) value));
        }
        out.accept(Piko.id("engineering/" + name),
                new EngineeringRecipe(ShapedRecipePattern.of(key, pattern), new ItemStack(result, count)), null);
    }

    private void engineeringRecipes(RecipeOutput out) {
        // Disques d'energie et acces d'energie (fiche 12) : cellules d'energie et batteries, jamais un autre disque (son energie se perdrait)
        engineering(out, "energy_disk_4m", PikoItems.ENERGY_DISK_4M.get(), 1, List.of("PEP", "BCB", "PEP"),
                'P', PikoTags.Items.PLATES_STEEL, 'E', PikoItems.ENERGY_CELL, 'B', PikoItems.ADVANCED_BATTERY, 'C', PikoItems.ADVANCED_CIRCUIT);
        engineering(out, "energy_disk_32m", PikoItems.ENERGY_DISK_32M.get(), 1, List.of("XFX", "KCK", "XFX"),
                'X', PikoItems.COSMIC_ALLOY, 'F', PikoItems.FUSION_CELL, 'K', PikoItems.COSMIC_BATTERY, 'C', PikoItems.COSMIC_CIRCUIT);
        engineering(out, "energy_disk_256m", PikoItems.ENERGY_DISK_256M.get(), 1, List.of("KAK", "ASA", "KAK"),
                'K', PikoItems.COSMIC_BATTERY, 'A', PikoItems.ASTRALIUM_INGOT, 'S', PikoItems.STELLAR_CORE);
        engineering(out, "energy_disk_2048m", PikoItems.ENERGY_DISK_2048M.get(), 1, List.of("CFC", "KSK", "CFC"),
                'C', PikoItems.CELESTIUM_INGOT, 'F', PikoItems.DEUTERIUM_FUSION_CELL, 'K', PikoItems.COSMIC_BATTERY, 'S', PikoItems.STELLAR_CORE);
        engineering(out, "energy_access", PikoItems.ENERGY_ACCESS.get(), 1, List.of("PEP", "RCR"),
                'P', PikoTags.Items.PLATES_STEEL, 'E', PikoItems.ENERGY_CELL, 'R', Tags.Items.STORAGE_BLOCKS_REDSTONE, 'C', PikoItems.DATA_CABLE);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.ENGINEERING_TABLE)
                .define('P', PikoTags.Items.PLATES_STEEL).define('B', PikoItems.BASIC_CIRCUIT).define('T', Items.CRAFTING_TABLE)
                .pattern("PBP").pattern("PTP")
                .unlockedBy(getHasName(PikoItems.STEEL_PLATE), has(PikoItems.STEEL_PLATE)).save(out, Piko.id("engineering_table"));
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, PikoItems.FORGE_BRICKS)
                .define('R', PikoItems.REFRACTORY_BRICK).pattern("RR").pattern("RR")
                .unlockedBy(getHasName(PikoItems.REFRACTORY_BRICK), has(PikoItems.REFRACTORY_BRICK)).save(out, Piko.id("forge_bricks"));
        engineering(out, "forge_controller", PikoItems.FORGE_CONTROLLER.get(), 1, List.of("BTB", "CMC", "BTB"),
                'B', PikoItems.FORGE_BRICKS.get(), 'T', PikoItems.THERMAL_CIRCUIT.get(), 'C', PikoItems.COPPER_COIL.get(),
                'M', PikoItems.MACHINE_FRAME.get());
        engineering(out, "forge_drain", PikoItems.FORGE_DRAIN.get(), 2, List.of("B B", "BKB", "B B"),
                'B', PikoItems.FORGE_BRICKS.get(), 'K', Items.BUCKET);
        engineering(out, "induction_heater", PikoItems.INDUCTION_HEATER.get(), 1, List.of("PCP", "CTC", "PBP"),
                'P', PikoTags.Items.PLATES_STEEL, 'C', PikoItems.COPPER_COIL.get(), 'T', PikoItems.THERMAL_CIRCUIT.get(),
                'B', PikoItems.FORGE_BRICKS.get());
        engineering(out, "infusion_altar", PikoItems.INFUSION_ALTAR.get(), 1, List.of("NCN", "TMT", "BBB"),
                'N', PikoTags.Items.GEMS_NEBULA, 'C', PikoItems.STELLAR_CORE.get(), 'T', PikoItems.THERMAL_CIRCUIT.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'B', PikoItems.FORGE_BRICKS.get());
        // kits de palier : le metal et le circuit du palier, autour d'un cadre de machine ; un kit fait monter d'un seul palier
        engineering(out, "advanced_tier_kit", PikoItems.ADVANCED_TIER_KIT.get(), 1, List.of("ICI", "PMP", "ICI"),
                'I', PikoItems.STELLAR_STEEL_INGOT.get(), 'C', PikoItems.ADVANCED_CIRCUIT.get(), 'P', PikoTags.Items.PLATES_STEEL,
                'M', PikoItems.MACHINE_FRAME.get());
        engineering(out, "elite_tier_kit", PikoItems.ELITE_TIER_KIT.get(), 1, List.of("ICI", "PMP", "ICI"),
                'I', PikoItems.NEBULITE_INGOT.get(), 'C', PikoItems.ELITE_CIRCUIT.get(), 'P', PikoTags.Items.PLATES_STEEL,
                'M', PikoItems.MACHINE_FRAME.get());
        engineering(out, "ultimate_tier_kit", PikoItems.ULTIMATE_TIER_KIT.get(), 1, List.of("ICI", "PMP", "ICI"),
                'I', PikoItems.ASTRALIUM_INGOT.get(), 'C', PikoItems.COSMIC_CIRCUIT.get(), 'P', PikoTags.Items.PLATES_STEEL,
                'M', PikoItems.MACHINE_FRAME.get());
        engineering(out, "casting_table", PikoItems.CASTING_TABLE.get(), 1, List.of("PPP", "BKB", "B B"),
                'P', PikoTags.Items.PLATES_STEEL, 'B', PikoItems.FORGE_BRICKS.get(), 'K', Items.CAULDRON);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.BLANK_PATTERN, 4)
                .pattern("DPD").pattern("PCP").pattern("DPD")
                .define('D', PikoTags.Items.DUSTS_NEBULA).define('P', PikoTags.Items.PLATES_STEEL).define('C', PikoItems.BASIC_CIRCUIT)
                .unlockedBy(getHasName(PikoItems.TERMINAL), has(PikoItems.TERMINAL)).save(out, Piko.id("blank_pattern"));
        engineering(out, "pattern_encoder", PikoItems.PATTERN_ENCODER.get(), 1, List.of("PBP", "TMT", "PAP"),
                'P', PikoTags.Items.PLATES_STEEL, 'B', PikoItems.BLANK_PATTERN.get(), 'T', Items.CRAFTING_TABLE,
                'M', PikoItems.MACHINE_FRAME.get(), 'A', PikoItems.ADVANCED_CIRCUIT.get());
        engineering(out, "pattern_provider", PikoItems.PATTERN_PROVIDER.get(), 1, List.of("PBP", "AMA", "PDP"),
                'P', PikoTags.Items.PLATES_STEEL, 'B', PikoItems.BLANK_PATTERN.get(), 'A', PikoItems.ADVANCED_CIRCUIT.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'D', PikoItems.DATA_CABLE.get());
        engineering(out, "pattern_access_terminal", PikoItems.PATTERN_ACCESS_TERMINAL.get(), 1, List.of("PBP", "ATA", "PDP"),
                'P', PikoTags.Items.PLATES_STEEL, 'B', PikoItems.BLANK_PATTERN.get(), 'A', PikoItems.ADVANCED_CIRCUIT.get(),
                'T', PikoItems.TERMINAL.get(), 'D', PikoItems.DATA_CABLE.get());
        // l'etabli d'ingenieur au centre du haut : le terminal de fabrication fait aussi ses recettes, c'est cet etabli relie au reseau
        engineering(out, "crafting_terminal", PikoItems.CRAFTING_TERMINAL.get(), 1, List.of("PCP", "ATA", "PDP"),
                'P', PikoTags.Items.PLATES_STEEL, 'C', PikoItems.ENGINEERING_TABLE.get(), 'A', PikoItems.ADVANCED_CIRCUIT.get(),
                'T', PikoItems.TERMINAL.get(), 'D', PikoItems.DATA_CABLE.get());
        engineering(out, "crafting_processor", PikoItems.CRAFTING_PROCESSOR.get(), 1, List.of("DED", "CMC", "DED"),
                'D', PikoItems.DATA_CABLE.get(), 'E', PikoItems.ELITE_CIRCUIT.get(), 'C', Items.CRAFTER,
                'M', PikoItems.MACHINE_FRAME.get());
        // la grappe de calcul : un coeur, des memoires (chacune a sa propre recette), des coprocesseurs, un ecran
        engineering(out, "crafting_core", PikoItems.CRAFTING_CORE.get(), 1, List.of("DED", "NMN", "DED"),
                'D', PikoItems.DATA_CABLE.get(), 'E', PikoItems.ELITE_CIRCUIT.get(), 'N', PikoTags.Items.GEMS_NEBULA,
                'M', PikoItems.MACHINE_FRAME.get());
        engineering(out, "crafting_storage_1k", PikoItems.CRAFTING_STORAGE_1K.get(), 1, List.of("SNS", "NEN", "SNS"),
                'S', PikoTags.Items.PLATES_STEEL, 'N', PikoTags.Items.GEMS_NEBULA, 'E', PikoItems.ELITE_CIRCUIT.get());
        engineering(out, "crafting_storage_4k", PikoItems.CRAFTING_STORAGE_4K.get(), 1, List.of("NEN", "SNS", "NEN"),
                'S', PikoTags.Items.PLATES_STEEL, 'N', PikoTags.Items.GEMS_NEBULA, 'E', PikoItems.ELITE_CIRCUIT.get());
        engineering(out, "crafting_storage_16k", PikoItems.CRAFTING_STORAGE_16K.get(), 1, List.of("NIN", "ESE", "NIN"),
                'S', PikoTags.Items.PLATES_STEEL, 'N', PikoTags.Items.GEMS_NEBULA, 'I', PikoItems.NEBULITE_INGOT.get(),
                'E', PikoItems.ELITE_CIRCUIT.get());
        engineering(out, "crafting_storage_64k", PikoItems.CRAFTING_STORAGE_64K.get(), 1, List.of("NIN", "ICI", "NIN"),
                'N', PikoTags.Items.GEMS_NEBULA, 'I', PikoItems.NEBULITE_INGOT.get(), 'C', PikoItems.COSMIC_CIRCUIT.get());
        engineering(out, "crafting_coprocessor", PikoItems.CRAFTING_COPROCESSOR.get(), 1, List.of("SCS", "DMD", "SCS"),
                'S', PikoTags.Items.PLATES_STEEL, 'C', PikoItems.COSMIC_CIRCUIT.get(), 'D', PikoItems.DATA_CABLE.get(),
                'M', PikoItems.MACHINE_FRAME.get());
        engineering(out, "crafting_monitor", PikoItems.CRAFTING_MONITOR.get(), 1, List.of("SGS", "AMA", "SDS"),
                'S', PikoTags.Items.PLATES_STEEL, 'G', Tags.Items.GLASS_PANES, 'A', PikoItems.ADVANCED_CIRCUIT.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'D', PikoItems.DATA_CABLE.get());
        // l'assembleur moleculaire : des plaques d'acier, une chambre de verre, un Fabricateur vanilla et un circuit d'elite
        engineering(out, "molecular_assembler", PikoItems.MOLECULAR_ASSEMBLER.get(), 1, List.of("SGS", "ECE", "SMS"),
                'S', PikoTags.Items.PLATES_STEEL, 'G', Tags.Items.GLASS_BLOCKS, 'E', PikoItems.ELITE_CIRCUIT.get(), 'C', Items.CRAFTER,
                'M', PikoItems.MACHINE_FRAME.get());
        // le mainteneur de stock : un comparateur (il compare le stock a la cible), deux circuits avances, un chassis et un cable de donnees
        engineering(out, "stock_keeper", PikoItems.STOCK_KEEPER.get(), 1, List.of("PRP", "AMA", "PDP"),
                'P', PikoTags.Items.PLATES_STEEL, 'R', Items.COMPARATOR, 'A', PikoItems.ADVANCED_CIRCUIT.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'D', PikoItems.DATA_CABLE.get());
        // la carte de fabrication de l'exportateur : un etabli (elle fait fabriquer), un motif vierge, deux circuits avances et une plaque d'acier
        engineering(out, "crafting_card", PikoItems.CRAFTING_CARD.get(), 1, List.of(" B ", "ATA", " P "),
                'B', PikoItems.BLANK_PATTERN.get(), 'A', PikoItems.ADVANCED_CIRCUIT.get(), 'T', Items.CRAFTING_TABLE,
                'P', PikoTags.Items.PLATES_STEEL);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.PIPE_FILTER)
                .pattern(" B ").pattern("BCB").pattern(" B ")
                .define('B', Items.IRON_BARS).define('C', PikoItems.BASIC_CIRCUIT)
                .unlockedBy(getHasName(PikoItems.COPPER_ITEM_PIPE), has(PikoItems.COPPER_ITEM_PIPE)).save(out, Piko.id("pipe_filter"));
        // Chimie stellaire
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.PUMP)
                .pattern("PBP").pattern("CMC").pattern("PFP")
                .define('P', PikoTags.Items.PLATES_STEEL).define('B', Items.BUCKET).define('C', PikoItems.BASIC_CIRCUIT)
                .define('M', PikoItems.MACHINE_FRAME).define('F', PikoItems.COPPER_FLUID_PIPE)
                .unlockedBy(getHasName(PikoItems.MACHINE_FRAME), has(PikoItems.MACHINE_FRAME)).save(out, Piko.id("pump"));
        engineering(out, "electrolyzer", PikoItems.ELECTROLYZER.get(), 1, List.of("GCG", "TMT", "PAP"),
                'G', PikoItems.COPPER_GAS_PIPE.get(), 'C', PikoItems.COPPER_COIL.get(), 'T', PikoItems.TANK.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'P', PikoTags.Items.PLATES_STEEL, 'A', PikoItems.ADVANCED_CIRCUIT.get());
        engineering(out, "hydrogen_generator", PikoItems.HYDROGEN_GENERATOR.get(), 1, List.of("PGP", "CMC", "PBP"),
                'P', PikoTags.Items.PLATES_STEEL, 'G', PikoItems.COPPER_GAS_PIPE.get(), 'C', PikoItems.COPPER_COIL.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'B', PikoItems.COMBUSTION_GENERATOR.get());
        engineering(out, "steam_turbine", PikoItems.STEAM_TURBINE.get(), 1, List.of("CGC", "BMB", "PEP"),
                'C', PikoItems.COPPER_COIL.get(), 'G', PikoItems.STEEL_GAS_PIPE.get(), 'B', PikoTags.Items.STORAGE_BLOCKS_STEEL,
                'M', PikoItems.MACHINE_FRAME.get(), 'P', PikoTags.Items.PLATES_STEEL, 'E', PikoItems.ELITE_CIRCUIT.get());
        engineering(out, "chemical_injector", PikoItems.CHEMICAL_INJECTOR.get(), 1, List.of("GAG", "PMP", "GCG"),
                'G', PikoItems.STEEL_GAS_PIPE.get(), 'A', PikoItems.ADVANCED_CIRCUIT.get(), 'P', PikoItems.PURIFIER.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'C', PikoItems.COPPER_COIL.get());
        engineering(out, "nebula_dissolver", PikoItems.NEBULA_DISSOLVER.get(), 1, List.of("NEN", "IMI", "NCN"),
                'N', PikoTags.Items.GEMS_NEBULA, 'E', PikoItems.ELITE_CIRCUIT.get(), 'I', PikoItems.CHEMICAL_INJECTOR.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'C', PikoItems.COSMIC_CIRCUIT.get());
        engineering(out, "thermal_port", PikoItems.THERMAL_PORT.get(), 1, List.of("RGR", "GBG", "RGR"),
                'R', PikoItems.REACTOR_CASING.get(), 'G', PikoItems.STEEL_GAS_PIPE.get(), 'B', Items.BUCKET);
        engineering(out, "wireless_terminal", PikoItems.WIRELESS_TERMINAL.get(), 1, List.of("NTN", "PEP", "PCP"),
                'N', PikoTags.Items.GEMS_NEBULA, 'T', PikoItems.TERMINAL.get(), 'E', PikoItems.ELITE_CIRCUIT.get(),
                'C', PikoItems.ENERGY_CELL.get(), 'P', PikoTags.Items.PLATES_STEEL);
        // le chargeur sans fil : le Chargeur, ses cellules d'energie et un circuit d'elite, relie au reseau par son cable de donnees
        engineering(out, "wireless_charger", PikoItems.WIRELESS_CHARGER.get(), 1, List.of("NEN", "CHC", "PDP"),
                'N', PikoTags.Items.GEMS_NEBULA, 'E', PikoItems.ELITE_CIRCUIT.get(), 'C', PikoItems.ENERGY_CELL.get(),
                'H', PikoItems.CHARGER.get(), 'P', PikoTags.Items.PLATES_STEEL, 'D', PikoItems.DATA_CABLE.get());
        // le terminal de fabrication sans fil : un terminal sans fil, un etabli et un circuit avance, a l'etabli vanilla comme dans AE2 ;
        // il garde la liaison, l'energie et le nom du terminal sans fil. Le constructeur vanilla ecrit la recette et son avancement (livre
        // de recettes, doLimitedCrafting), comme pour les autres recettes d'etabli ; la sortie la remet sous le type piko:wireless_upgrade
        ShapelessRecipeBuilder.shapeless(RecipeCategory.TOOLS, PikoItems.WIRELESS_CRAFTING_TERMINAL)
                .requires(PikoItems.WIRELESS_TERMINAL).requires(Items.CRAFTING_TABLE).requires(PikoItems.ADVANCED_CIRCUIT)
                .unlockedBy(getHasName(PikoItems.WIRELESS_TERMINAL), has(PikoItems.WIRELESS_TERMINAL))
                .save(upgrade(out, fr.piko.recipe.WirelessUpgradeRecipe::of), Piko.id("wireless_crafting_terminal"));
        wirelessRangeRecipes(out);
        engineering(out, "distiller", PikoItems.DISTILLER.get(), 1, List.of("GCG", "TMT", "PAP"),
                'G', net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS, 'C', PikoItems.COPPER_COIL.get(), 'T', PikoItems.TANK.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'P', PikoTags.Items.PLATES_STEEL, 'A', PikoItems.ADVANCED_CIRCUIT.get());
        engineering(out, "plasma_port", PikoItems.PLASMA_PORT.get(), 1, List.of("RFR", "FEF", "RFR"),
                'R', PikoItems.REACTOR_CASING.get(), 'F', PikoItems.STEEL_FLUID_PIPE.get(), 'E', PikoItems.ELITE_CIRCUIT.get());
        engineering(out, "transmuter", PikoItems.TRANSMUTER.get(), 1, List.of("NAN", "CMC", "NTN"),
                'N', PikoTags.Items.GEMS_NEBULA, 'A', PikoItems.ADVANCED_CIRCUIT.get(), 'C', PikoItems.COPPER_COIL.get(),
                'M', PikoItems.MACHINE_FRAME.get(), 'T', PikoItems.THERMAL_CIRCUIT.get());
    }

    /** Outils de stellarite a l'etabli ; la forge les fera monter de niveau. */
    private void toolRecipes(RecipeOutput out) {
        tool(out, PikoItems.PICKAXE.get(), "SSS", " T ", " T ");
        tool(out, PikoItems.AXE.get(), "SS", "ST", " T");
        tool(out, PikoItems.SHOVEL.get(), "S", "T", "T");
        tool(out, PikoItems.SWORD.get(), "S", "S", "T");
        tool(out, PikoItems.HAMMER.get(), "BSB", " T ", " T ");
        tool(out, PikoItems.EXCAVATOR.get(), " B ", "STS", " T ");
    }

    private static void tool(RecipeOutput out, ItemLike result, String... pattern) {
        var builder = ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, result)
                .define('S', PikoTags.Items.INGOTS_STELLARITE).define('T', Tags.Items.RODS_WOODEN);
        if (String.join("", pattern).contains("B")) {
            builder.define('B', PikoTags.Items.STORAGE_BLOCKS_STELLARITE);
        }
        for (String row : pattern) {
            builder.pattern(row);
        }
        builder.unlockedBy(getHasName(PikoItems.STELLARITE_INGOT), has(PikoItems.STELLARITE_INGOT)).save(out, Piko.id("tool/" + BuiltInRegistries.ITEM.getKey(result.asItem()).getPath()));
    }

    private void netherAndEnd(RecipeOutput out) {
        smeltAndBlast(out, PikoItems.RAW_ORICHALCUM.get(), PikoItems.ORICHALCUM_INGOT.get(), 1.0f, "orichalcum_ingot_from_raw");
        smeltAndBlast(out, PikoItems.ORICHALCUM_DUST.get(), PikoItems.ORICHALCUM_INGOT.get(), 0.5f, "orichalcum_ingot_from_dust");
        smeltAndBlast(out, PikoItems.ORICHALCUM_ORE.get(), PikoItems.ORICHALCUM_INGOT.get(), 1.0f, "orichalcum_ingot_from_ore");
        storage(out, PikoItems.ORICHALCUM_INGOT.get(), PikoItems.ORICHALCUM_BLOCK.get(), "orichalcum");
        storage(out, PikoItems.ASTRALITE_SHARD.get(), PikoItems.ASTRALITE_BLOCK.get(), "astralite");
    }

    private void machineRecipes(RecipeOutput out) {
        // Broyeur : minerai -> 2 poudres, 3 bruts -> 4 poudres, lingot -> 1 poudre
        crushing(out, "stellarite", PikoTags.Items.ORES_STELLARITE, PikoTags.Items.RAW_MATERIALS_STELLARITE, PikoTags.Items.INGOTS_STELLARITE, PikoItems.STELLARITE_DUST);
        crushing(out, "iron", Tags.Items.ORES_IRON, Tags.Items.RAW_MATERIALS_IRON, Tags.Items.INGOTS_IRON, PikoItems.IRON_DUST);
        crushing(out, "gold", Tags.Items.ORES_GOLD, Tags.Items.RAW_MATERIALS_GOLD, Tags.Items.INGOTS_GOLD, PikoItems.GOLD_DUST);
        crushing(out, "copper", Tags.Items.ORES_COPPER, Tags.Items.RAW_MATERIALS_COPPER, Tags.Items.INGOTS_COPPER, PikoItems.COPPER_DUST);
        machine(out, PikoMachineRecipeKinds.CRUSHING, "nebula_crystal_from_ore", new ItemStack(PikoItems.NEBULA_CRYSTAL.get(), 2),
                SizedIngredient.of(PikoTags.Items.ORES_NEBULA, 1));
        machine(out, PikoMachineRecipeKinds.CRUSHING, "gravel_from_cobblestone", new ItemStack(Items.GRAVEL), SizedIngredient.of(Items.COBBLESTONE, 1));
        machine(out, PikoMachineRecipeKinds.CRUSHING, "sand_from_gravel", new ItemStack(Items.SAND), SizedIngredient.of(Items.GRAVEL, 1));

        // Purificateur : minerai -> 3 lingots, 2 bruts -> 3 lingots
        purifying(out, "stellarite", PikoTags.Items.ORES_STELLARITE, PikoTags.Items.RAW_MATERIALS_STELLARITE, PikoItems.STELLARITE_INGOT);
        // Orichalque (Nether) : memes chaines que la stellarite
        crushing(out, "orichalcum", PikoTags.Items.ORES_ORICHALCUM, PikoTags.Items.RAW_MATERIALS_ORICHALCUM, PikoTags.Items.INGOTS_ORICHALCUM,
                PikoItems.ORICHALCUM_DUST);
        purifying(out, "orichalcum", PikoTags.Items.ORES_ORICHALCUM, PikoTags.Items.RAW_MATERIALS_ORICHALCUM, PikoItems.ORICHALCUM_INGOT);
        machine(out, PikoMachineRecipeKinds.PURIFYING, "nebula_dust", new ItemStack(PikoItems.NEBULA_DUST.get(), 3),
                SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 1));
        // Materiaux de la forge
        machine(out, PikoMachineRecipeKinds.CRUSHING, "refractory_dust", new ItemStack(PikoItems.REFRACTORY_DUST.get()),
                SizedIngredient.of(Items.NETHER_BRICK, 1));
        machine(out, PikoMachineRecipeKinds.ALLOYING, "refractory_brick", new ItemStack(PikoItems.REFRACTORY_BRICK.get(), 2),
                SizedIngredient.of(PikoItems.REFRACTORY_DUST.get(), 1), SizedIngredient.of(Items.CLAY_BALL, 1));
        machine(out, PikoMachineRecipeKinds.ALLOYING, "forge_glass", new ItemStack(PikoItems.FORGE_GLASS.get()),
                SizedIngredient.of(Tags.Items.GLASS_BLOCKS, 1), SizedIngredient.of(PikoItems.REFRACTORY_DUST.get(), 1));
        machine(out, PikoMachineRecipeKinds.PRESSING, "ingot_mold", new ItemStack(PikoItems.INGOT_MOLD.get()),
                SizedIngredient.of(PikoTags.Items.PLATES_STEEL, 1));
        machine(out, PikoMachineRecipeKinds.PRESSING, "block_mold", new ItemStack(PikoItems.BLOCK_MOLD.get()),
                SizedIngredient.of(PikoTags.Items.STORAGE_BLOCKS_STEEL, 1));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "thermal_circuit", new ItemStack(PikoItems.THERMAL_CIRCUIT.get()),
                SizedIngredient.of(PikoItems.ADVANCED_CIRCUIT.get(), 1), SizedIngredient.of(PikoItems.COPPER_COIL.get(), 2),
                SizedIngredient.of(Tags.Items.INGOTS_GOLD, 1));
        // Transmutateur : creer les minerais rares sans explorer
        machine(out, PikoMachineRecipeKinds.TRANSMUTING, "orichalcum_dust", new ItemStack(PikoItems.ORICHALCUM_DUST.get()),
                SizedIngredient.of(PikoTags.Items.DUSTS_STELLARITE, 4), SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 1));
        machine(out, PikoMachineRecipeKinds.TRANSMUTING, "astralite_shard", new ItemStack(PikoItems.ASTRALITE_SHARD.get()),
                SizedIngredient.of(PikoTags.Items.DUSTS_ORICHALCUM, 2), SizedIngredient.of(Tags.Items.ENDER_PEARLS, 1));
        machine(out, PikoMachineRecipeKinds.TRANSMUTING, "nebula_crystal", new ItemStack(PikoItems.NEBULA_CRYSTAL.get()),
                SizedIngredient.of(PikoTags.Items.DUSTS_STELLARITE, 8), SizedIngredient.of(Tags.Items.GEMS_DIAMOND, 1));
        purifying(out, "iron", Tags.Items.ORES_IRON, Tags.Items.RAW_MATERIALS_IRON, Items.IRON_INGOT);
        purifying(out, "gold", Tags.Items.ORES_GOLD, Tags.Items.RAW_MATERIALS_GOLD, Items.GOLD_INGOT);
        purifying(out, "copper", Tags.Items.ORES_COPPER, Tags.Items.RAW_MATERIALS_COPPER, Items.COPPER_INGOT);
        machine(out, PikoMachineRecipeKinds.PURIFYING, "nebula_crystal_from_ore", new ItemStack(PikoItems.NEBULA_CRYSTAL.get(), 3),
                SizedIngredient.of(PikoTags.Items.ORES_NEBULA, 1));

        // Presse
        machine(out, PikoMachineRecipeKinds.PRESSING, "steel_plate", new ItemStack(PikoItems.STEEL_PLATE.get()),
                SizedIngredient.of(PikoTags.Items.INGOTS_STEEL, 1));

        // Fonderie d'alliage : un quart de charbon par lingot d'acier, comme au haut fourneau (a 2 charbons, personne ne s'en servait)
        machine(out, PikoMachineRecipeKinds.ALLOYING, "steel_ingot", new ItemStack(PikoItems.STEEL_INGOT.get(), 4),
                SizedIngredient.of(Tags.Items.INGOTS_IRON, 4), SizedIngredient.of(ItemTags.COALS, 1));
        machine(out, PikoMachineRecipeKinds.ALLOYING, "steel_ingot_from_dust", new ItemStack(PikoItems.STEEL_INGOT.get(), 4),
                SizedIngredient.of(PikoTags.Items.DUSTS_IRON, 4), SizedIngredient.of(ItemTags.COALS, 1));

        // Assembleur de circuits (plus rentable que l'etabli)
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "basic_circuit", new ItemStack(PikoItems.BASIC_CIRCUIT.get(), 3),
                SizedIngredient.of(Tags.Items.DUSTS_REDSTONE, 2), SizedIngredient.of(Tags.Items.INGOTS_COPPER, 1),
                SizedIngredient.of(Tags.Items.NUGGETS_GOLD, 1));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "advanced_circuit", new ItemStack(PikoItems.ADVANCED_CIRCUIT.get()),
                SizedIngredient.of(PikoItems.BASIC_CIRCUIT, 2), SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 1),
                SizedIngredient.of(PikoTags.Items.INGOTS_STELLARITE, 1));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "elite_circuit", new ItemStack(PikoItems.ELITE_CIRCUIT.get()),
                SizedIngredient.of(PikoItems.ADVANCED_CIRCUIT, 2), SizedIngredient.of(PikoTags.Items.PLATES_STEEL, 2),
                SizedIngredient.of(Tags.Items.GEMS_DIAMOND, 1));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "energy_cell", new ItemStack(PikoItems.ENERGY_CELL.get()),
                SizedIngredient.of(PikoTags.Items.INGOTS_STEEL, 2), SizedIngredient.of(PikoItems.COPPER_COIL, 1),
                SizedIngredient.of(Tags.Items.DUSTS_REDSTONE, 2));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "copper_coil", new ItemStack(PikoItems.COPPER_COIL.get(), 3),
                SizedIngredient.of(Tags.Items.INGOTS_COPPER, 2), SizedIngredient.of(Tags.Items.INGOTS_IRON, 1));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "cosmic_alloy", new ItemStack(PikoItems.COSMIC_ALLOY.get(), 4),
                SizedIngredient.of(PikoTags.Items.INGOTS_STELLARITE, 4), SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 2),
                SizedIngredient.of(Tags.Items.NETHER_STARS, 1));
    }

    private void reactorRecipes(RecipeOutput out) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.REACTOR_CASING, 4)
                .define('P', PikoTags.Items.PLATES_STEEL).define('S', PikoTags.Items.INGOTS_STELLARITE).define('C', PikoItems.COSMIC_ALLOY)
                .pattern("PSP").pattern("SCS").pattern("PSP")
                .unlockedBy(getHasName(PikoItems.COSMIC_ALLOY), has(PikoItems.COSMIC_ALLOY)).save(out, Piko.id("reactor_casing"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.REACTOR_GLASS, 4)
                .define('C', PikoItems.REACTOR_CASING).define('G', Items.TINTED_GLASS)
                .pattern(" G ").pattern("GCG").pattern(" G ")
                .unlockedBy(getHasName(PikoItems.REACTOR_CASING), has(PikoItems.REACTOR_CASING)).save(out, Piko.id("reactor_glass"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.REACTOR_CONTROLLER)
                .define('C', PikoItems.REACTOR_CASING).define('A', PikoItems.COSMIC_CIRCUIT).define('E', PikoItems.ELITE_CIRCUIT)
                .define('M', PikoItems.MACHINE_FRAME)
                .pattern("CAC").pattern("EME").pattern("CAC")
                .unlockedBy(getHasName(PikoItems.REACTOR_CASING), has(PikoItems.REACTOR_CASING)).save(out, Piko.id("reactor_controller"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.REACTOR_PORT)
                .requires(PikoItems.REACTOR_CASING).requires(PikoItems.COSMIC_CABLE).requires(PikoItems.ENERGY_CELL)
                .unlockedBy(getHasName(PikoItems.REACTOR_CASING), has(PikoItems.REACTOR_CASING)).save(out, Piko.id("reactor_port"));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "fusion_cell", new ItemStack(PikoItems.FUSION_CELL.get(), 2),
                SizedIngredient.of(PikoTags.Items.DUSTS_STELLARITE, 4), SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 2),
                SizedIngredient.of(Tags.Items.DUSTS_GLOWSTONE, 4));
    }

    /** Portail stellaire (fin de jeu), teleporteurs, et ce qu'on fait avec les ressources de Stellaria. */
    private void stellariaRecipes(RecipeOutput out) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, PikoItems.STELLAR_PORTAL_FRAME, 4)
                .define('O', Tags.Items.OBSIDIANS).define('A', PikoTags.Items.GEMS_ASTRALITE).define('S', PikoTags.Items.INGOTS_STELLAR_STEEL)
                .pattern("OAO").pattern("ASA").pattern("OAO")
                .unlockedBy(getHasName(PikoItems.STELLAR_STEEL_INGOT), has(PikoItems.STELLAR_STEEL_INGOT)).save(out, Piko.id("stellar_portal_frame"));
        engineering(out, "stellar_portal_controller", PikoItems.STELLAR_PORTAL_CONTROLLER, 1, List.of("NCN", "ASA", "FEF"),
                'N', PikoTags.Items.INGOTS_NEBULITE, 'C', PikoItems.COSMIC_CIRCUIT, 'A', PikoTags.Items.INGOTS_ASTRALIUM,
                'S', PikoItems.STELLAR_CORE, 'F', PikoItems.STELLAR_PORTAL_FRAME, 'E', PikoItems.ENERGY_CELL);
        engineering(out, "teleporter", PikoItems.TELEPORTER, 1, List.of("SPS", "CMC", "SES"),
                'S', PikoTags.Items.INGOTS_STELLAR_STEEL, 'P', Items.ENDER_PEARL, 'C', PikoItems.ELITE_CIRCUIT,
                'M', PikoItems.MACHINE_FRAME, 'E', PikoItems.ENERGY_CELL);
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, PikoItems.TELEPORT_CARD)
                .define('P', PikoTags.Items.PLATES_STEEL).define('E', Items.ENDER_PEARL).define('C', PikoItems.ADVANCED_CIRCUIT)
                .pattern("PEP").pattern("PCP")
                .unlockedBy(getHasName(PikoItems.TELEPORTER), has(PikoItems.TELEPORTER)).save(out, Piko.id("teleport_card"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.TOOLS, PikoItems.NAVIGATION_CARD)
                .requires(PikoItems.TELEPORT_CARD).requires(PikoItems.GUARDIAN_CORE).requires(PikoTags.Items.INGOTS_CELESTIUM)
                .requires(PikoTags.Items.INGOTS_CELESTIUM)
                .unlockedBy(getHasName(PikoItems.GUARDIAN_CORE), has(PikoItems.GUARDIAN_CORE)).save(out, Piko.id("navigation_card"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.SUMMONING_CRYSTAL)
                .define('S', PikoItems.CELESTIAL_SHARD).define('C', PikoTags.Items.INGOTS_CELESTIUM).define('J', PikoItems.STAR_JELLY)
                .pattern("SCS").pattern("CJC").pattern("SCS")
                .unlockedBy(getHasName(PikoItems.CELESTIUM_INGOT), has(PikoItems.CELESTIUM_INGOT)).save(out, Piko.id("summoning_crystal"));
        // la priere qui eveille l'Archonte : un cristal d'appel et quatre lingots du palier 6
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.STAR_PRAYER)
                .requires(PikoItems.SUMMONING_CRYSTAL).requires(PikoItems.ARDENT_CELESTIUM_INGOT, 4)
                .unlockedBy(getHasName(PikoItems.ARDENT_CELESTIUM_INGOT), has(PikoItems.ARDENT_CELESTIUM_INGOT)).save(out, Piko.id("star_prayer"));
        // l'appat qui fait monter le Leviathan : quatre lingots du palier 7, le halo de l'Archonte et quatre abyssites brutes
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.VOID_LURE)
                .requires(PikoItems.AURORIUM_INGOT, 4).requires(PikoItems.ARCHON_HALO).requires(PikoItems.RAW_ABYSSITE, 4)
                .unlockedBy(getHasName(PikoItems.ARCHON_HALO), has(PikoItems.ARCHON_HALO)).save(out, Piko.id("void_lure"));
        // le voile du neant : quatre ecailles du Leviathan et quatre lingots d'abyssium
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.VOID_VEIL)
                .requires(PikoItems.VOID_SCALE, 4).requires(PikoItems.ABYSSIUM_INGOT, 4)
                .unlockedBy(getHasName(PikoItems.VOID_SCALE), has(PikoItems.VOID_SCALE)).save(out, Piko.id("void_veil"));
        // le sablier de cendre : quatre cendres de l'Etoile, deux lingots d'abyssium et un verre
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.ASH_HOURGLASS)
                .requires(PikoItems.WHITE_DWARF_ASH, 4).requires(PikoItems.ABYSSIUM_INGOT, 2).requires(Tags.Items.GLASS_BLOCKS)
                .unlockedBy(getHasName(PikoItems.WHITE_DWARF_ASH), has(PikoItems.WHITE_DWARF_ASH)).save(out, Piko.id("ash_hourglass"));
        // le remontoir des astres : deux cendres, quatre lingots d'abyssium et une horloge
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.STAR_WINDER)
                .requires(PikoItems.WHITE_DWARF_ASH, 2).requires(PikoItems.ABYSSIUM_INGOT, 4).requires(Items.CLOCK)
                .unlockedBy(getHasName(PikoItems.WHITE_DWARF_ASH), has(PikoItems.WHITE_DWARF_ASH)).save(out, Piko.id("star_winder"));
        // l'ancre d'eternite : quatre rouages du Chronarque, quatre lingots d'abyssium et une enclume
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.ETERNITY_ANCHOR)
                .requires(PikoItems.ETERNITY_COG, 4).requires(PikoItems.ABYSSIUM_INGOT, 4).requires(Items.ANVIL)
                .unlockedBy(getHasName(PikoItems.ETERNITY_COG), has(PikoItems.ETERNITY_COG)).save(out, Piko.id("eternity_anchor"));
        // l'etoile captive : deux rouages, quatre lingots d'abyssium et une etoile du Nether
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.CAPTIVE_STAR)
                .requires(PikoItems.ETERNITY_COG, 2).requires(PikoItems.ABYSSIUM_INGOT, 4).requires(Items.NETHER_STAR)
                .unlockedBy(getHasName(PikoItems.ETERNITY_COG), has(PikoItems.ETERNITY_COG)).save(out, Piko.id("captive_star"));
        // la cle des astres : quatre lingots d'abyssium et les trois preuves des boss (noyau du gardien, halo de l'Archonte, coeur du neant)
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.STAR_KEY)
                .requires(PikoItems.ABYSSIUM_INGOT, 4).requires(PikoItems.GUARDIAN_CORE).requires(PikoItems.ARCHON_HALO).requires(PikoItems.VOID_HEART)
                .unlockedBy(getHasName(PikoItems.VOID_HEART), has(PikoItems.VOID_HEART)).save(out, Piko.id("star_key"));
        smeltAndBlast(out, PikoItems.RAW_CELESTIUM, PikoItems.CELESTIUM_INGOT, 1.0f, "celestium_ingot");
        smeltAndBlast(out, PikoItems.RAW_AURORITE, PikoItems.AURORITE_INGOT, 1.0f, "aurorite_ingot");
        smeltAndBlast(out, PikoItems.RAW_ABYSSITE, PikoItems.ABYSSITE_INGOT, 1.0f, "abyssite_ingot");
        storage(out, PikoItems.CELESTIUM_INGOT, PikoItems.CELESTIUM_BLOCK, "celestium");
        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, PikoItems.STARWOOD_PLANKS, 4).requires(PikoItems.STARWOOD_LOG)
                .unlockedBy(getHasName(PikoItems.STARWOOD_LOG), has(PikoItems.STARWOOD_LOG)).save(out, Piko.id("starwood_planks"));
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, PikoItems.ASTRAL_BRICKS, 4).define('#', PikoItems.ASTRAL_STONE)
                .pattern("##").pattern("##")
                .unlockedBy(getHasName(PikoItems.ASTRAL_STONE), has(PikoItems.ASTRAL_STONE)).save(out, Piko.id("astral_bricks"));
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, PikoItems.SANCTUARY_BRICKS, 8).define('#', PikoItems.ASTRAL_BRICKS)
                .define('S', PikoItems.CELESTIAL_SHARD).pattern("###").pattern("#S#").pattern("###")
                .unlockedBy(getHasName(PikoItems.CELESTIAL_SHARD), has(PikoItems.CELESTIAL_SHARD)).save(out, Piko.id("sanctuary_bricks"));
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, PikoItems.STELLAR_LANTERN, 4).define('S', PikoItems.CELESTIAL_SHARD)
                .define('G', Tags.Items.GLASS_BLOCKS).define('C', PikoTags.Items.INGOTS_CELESTIUM).pattern("SGS").pattern("GCG").pattern("SGS")
                .unlockedBy(getHasName(PikoItems.CELESTIAL_SHARD), has(PikoItems.CELESTIAL_SHARD)).save(out, Piko.id("stellar_lantern"));
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, PikoItems.ASTROLABE).define('G', Tags.Items.INGOTS_GOLD)
                .define('S', PikoItems.CELESTIAL_SHARD).define('C', Items.COMPASS).define('I', PikoTags.Items.INGOTS_CELESTIUM)
                .pattern("GSG").pattern("ICI").pattern("GSG")
                .unlockedBy(getHasName(PikoItems.CELESTIUM_INGOT), has(PikoItems.CELESTIUM_INGOT)).save(out, Piko.id("astrolabe"));
        // Le celestium sert aussi aux batteries cosmiques portables (plus besoin d'astralium)
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, PikoItems.COSMIC_PORTABLE_BATTERY)
                .define('C', PikoTags.Items.INGOTS_CELESTIUM).define('B', PikoItems.ADVANCED_PORTABLE_BATTERY).define('S', PikoItems.CELESTIAL_SHARD)
                .pattern("SCS").pattern("CBC").pattern("SCS")
                .unlockedBy(getHasName(PikoItems.CELESTIUM_INGOT), has(PikoItems.CELESTIUM_INGOT))
                .save(out, Piko.id("cosmic_portable_battery_from_celestium"));
        stellariaFamilies(out);
    }

    /** Familles de construction (etabli et tailleur de pierre), plantes et decoration de Stellaria. */
    private void stellariaFamilies(RecipeOutput out) {
        building(out, PikoItems.ASTRAL_STONE, PikoItems.ASTRAL_STONE_STAIRS, PikoItems.ASTRAL_STONE_SLAB, PikoItems.ASTRAL_STONE_WALL, true);
        building(out, PikoItems.ASTRAL_BRICKS, PikoItems.ASTRAL_BRICK_STAIRS, PikoItems.ASTRAL_BRICK_SLAB, PikoItems.ASTRAL_BRICK_WALL, true);
        building(out, PikoItems.SANCTUARY_BRICKS, PikoItems.SANCTUARY_BRICK_STAIRS, PikoItems.SANCTUARY_BRICK_SLAB,
                PikoItems.SANCTUARY_BRICK_WALL, true);
        building(out, PikoItems.STARWOOD_PLANKS, PikoItems.STARWOOD_STAIRS, PikoItems.STARWOOD_SLAB, null, false);
        // Bois des nouveaux biomes : 4 planches par buche, escalier et dalle a l'etabli
        for (var wood : StellariaWoods.ALL) {
            ItemLike log = wood.log().get();
            ItemLike planks = wood.planks().get();
            ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, planks, 4).requires(log)
                    .unlockedBy(getHasName(log), has(log)).save(out, Piko.id(wood.planks().getId().getPath()));
            building(out, planks, wood.stairs().get(), wood.slab().get(), null, false);
        }
        // Aliments des creatures de Stellaria : au four, au fumoir (deux fois plus vite) et au feu de camp (trois fois plus lent)
        cookFood(out, fr.piko.registry.StellariaCreatures.NEBULA_MUTTON, fr.piko.registry.StellariaCreatures.COOKED_NEBULA_MUTTON);
        cookFood(out, fr.piko.registry.StellariaCreatures.COMET_STEAK, fr.piko.registry.StellariaCreatures.COOKED_COMET_STEAK);
        cookFood(out, fr.piko.registry.StellariaCreatures.ASTRAL_WING, fr.piko.registry.StellariaCreatures.COOKED_ASTRAL_WING);
        cookFood(out, fr.piko.registry.StellariaCreatures.CLOUDFISH, fr.piko.registry.StellariaCreatures.COOKED_CLOUDFISH);
        // Butin des monstres : lanterne du neant (comme la lanterne vanilla, autour d'un eclat d'ombre), glace d'etoile et sorbet stellaire
        var shadowShard = fr.piko.registry.StellariaMonsters.SHADOW_SHARD.get();
        var frostShard = fr.piko.registry.StellariaMonsters.FROST_SHARD.get();
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, fr.piko.registry.StellariaMonsters.VOID_LANTERN_ITEM.get())
                .pattern("NNN").pattern("NSN").pattern("NNN").define('N', Items.IRON_NUGGET).define('S', shadowShard)
                .unlockedBy(getHasName(shadowShard), has(shadowShard)).save(out, Piko.id("void_lantern"));
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, fr.piko.registry.StellariaBiomeBlocks.STAR_ICE_ITEM.get())
                .pattern("FF").pattern("FF").define('F', frostShard)
                .unlockedBy(getHasName(frostShard), has(frostShard)).save(out, Piko.id("star_ice_from_frost_shards"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, fr.piko.registry.StellariaMonsters.STELLAR_SORBET.get())
                .requires(frostShard).requires(fr.piko.registry.StellariaBiomeBlocks.SUNFRUIT.get()).requires(Items.BOWL)
                .unlockedBy(getHasName(frostShard), has(frostShard)).save(out, Piko.id("stellar_sorbet"));
        cutting(out, PikoItems.ASTRAL_STONE, PikoItems.ASTRAL_BRICKS, 1);
        // Pierre polie et briques fendues au four, briques ciselees et pilier a l'etabli ou au tailleur
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(PikoItems.ASTRAL_STONE), RecipeCategory.BUILDING_BLOCKS,
                PikoItems.POLISHED_ASTRAL_STONE, 0.1f, 200).unlockedBy(getHasName(PikoItems.ASTRAL_STONE), has(PikoItems.ASTRAL_STONE))
                .save(out, Piko.id("polished_astral_stone"));
        cutting(out, PikoItems.ASTRAL_STONE, PikoItems.POLISHED_ASTRAL_STONE, 1);
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(PikoItems.SANCTUARY_BRICKS), RecipeCategory.BUILDING_BLOCKS,
                PikoItems.CRACKED_SANCTUARY_BRICKS, 0.1f, 200).unlockedBy(getHasName(PikoItems.SANCTUARY_BRICKS), has(PikoItems.SANCTUARY_BRICKS))
                .save(out, Piko.id("cracked_sanctuary_bricks"));
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, PikoItems.CHISELED_SANCTUARY_BRICKS).define('#', PikoItems.SANCTUARY_BRICK_SLAB)
                .pattern("#").pattern("#").unlockedBy(getHasName(PikoItems.SANCTUARY_BRICKS), has(PikoItems.SANCTUARY_BRICKS))
                .save(out, Piko.id("chiseled_sanctuary_bricks"));
        cutting(out, PikoItems.SANCTUARY_BRICKS, PikoItems.CHISELED_SANCTUARY_BRICKS, 1);
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, PikoItems.SANCTUARY_PILLAR, 2).define('#', PikoItems.SANCTUARY_BRICKS)
                .pattern("#").pattern("#").unlockedBy(getHasName(PikoItems.SANCTUARY_BRICKS), has(PikoItems.SANCTUARY_BRICKS))
                .save(out, Piko.id("sanctuary_pillar"));
        cutting(out, PikoItems.SANCTUARY_BRICKS, PikoItems.SANCTUARY_PILLAR, 1);
        // Bois d'astre : barriere, portillon, porte et trappe
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, PikoItems.STARWOOD_FENCE, 3).define('W', PikoItems.STARWOOD_PLANKS)
                .define('#', Tags.Items.RODS_WOODEN).pattern("W#W").pattern("W#W")
                .unlockedBy(getHasName(PikoItems.STARWOOD_PLANKS), has(PikoItems.STARWOOD_PLANKS)).save(out, Piko.id("starwood_fence"));
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, PikoItems.STARWOOD_FENCE_GATE).define('W', PikoItems.STARWOOD_PLANKS)
                .define('#', Tags.Items.RODS_WOODEN).pattern("#W#").pattern("#W#")
                .unlockedBy(getHasName(PikoItems.STARWOOD_PLANKS), has(PikoItems.STARWOOD_PLANKS)).save(out, Piko.id("starwood_fence_gate"));
        doorBuilder(PikoItems.STARWOOD_DOOR, Ingredient.of(PikoItems.STARWOOD_PLANKS))
                .unlockedBy(getHasName(PikoItems.STARWOOD_PLANKS), has(PikoItems.STARWOOD_PLANKS)).save(out, Piko.id("starwood_door"));
        trapdoorBuilder(PikoItems.STARWOOD_TRAPDOOR, Ingredient.of(PikoItems.STARWOOD_PLANKS))
                .unlockedBy(getHasName(PikoItems.STARWOOD_PLANKS), has(PikoItems.STARWOOD_PLANKS)).save(out, Piko.id("starwood_trapdoor"));
        // Decoration : telescope, planetaire et statue de l'Astre
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, PikoItems.TELESCOPE).define('G', Tags.Items.INGOTS_GOLD)
                .define('S', Items.SPYGLASS).define('W', PikoItems.STARWOOD_PLANKS).pattern("GSG").pattern(" W ").pattern("W W")
                .unlockedBy(getHasName(PikoItems.STARWOOD_PLANKS), has(PikoItems.STARWOOD_PLANKS)).save(out, Piko.id("telescope"));
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, PikoItems.ORRERY).define('S', PikoItems.CELESTIAL_SHARD)
                .define('G', Tags.Items.INGOTS_GOLD).define('C', PikoTags.Items.INGOTS_CELESTIUM).define('W', PikoItems.STARWOOD_PLANKS)
                .pattern("SGS").pattern("GCG").pattern(" W ")
                .unlockedBy(getHasName(PikoItems.CELESTIUM_INGOT), has(PikoItems.CELESTIUM_INGOT)).save(out, Piko.id("orrery"));
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, PikoItems.STAR_STATUE).define('S', PikoItems.CELESTIAL_SHARD)
                .define('P', PikoItems.POLISHED_ASTRAL_STONE).pattern(" S ").pattern(" P ").pattern("PPP")
                .unlockedBy(getHasName(PikoItems.POLISHED_ASTRAL_STONE), has(PikoItems.POLISHED_ASTRAL_STONE)).save(out, Piko.id("star_statue"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.LIGHT_BLUE_DYE).requires(PikoItems.MOON_BLOOM)
                .unlockedBy(getHasName(PikoItems.MOON_BLOOM), has(PikoItems.MOON_BLOOM)).save(out, Piko.id("light_blue_dye_from_moon_bloom"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.ORANGE_DYE).requires(fr.piko.registry.StellariaBiomeBlocks.SUNPETAL_ITEM)
                .unlockedBy(getHasName(fr.piko.registry.StellariaBiomeBlocks.SUNPETAL_ITEM), has(fr.piko.registry.StellariaBiomeBlocks.SUNPETAL_ITEM))
                .save(out, Piko.id("orange_dye_from_sunpetal"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.CYAN_DYE).requires(fr.piko.registry.StellariaBiomeBlocks.SKY_ANEMONE_ITEM)
                .unlockedBy(getHasName(fr.piko.registry.StellariaBiomeBlocks.SKY_ANEMONE_ITEM), has(fr.piko.registry.StellariaBiomeBlocks.SKY_ANEMONE_ITEM))
                .save(out, Piko.id("cyan_dye_from_sky_anemone"));
    }

    /** Escalier (6 donnent 4), dalle (3 donnent 6), muret (6 donnent 6) et leurs versions au tailleur de pierre. */
    private static void building(RecipeOutput out, ItemLike base, ItemLike stairs, ItemLike slab, @javax.annotation.Nullable ItemLike wall,
                                 boolean stone) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, stairs, 4).define('#', base).pattern("#  ").pattern("## ").pattern("###")
                .unlockedBy(getHasName(base), has(base)).save(out, Piko.id(getItemName(stairs)));
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, slab, 6).define('#', base).pattern("###")
                .unlockedBy(getHasName(base), has(base)).save(out, Piko.id(getItemName(slab)));
        if (wall != null) {
            ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, wall, 6).define('#', base).pattern("###").pattern("###")
                    .unlockedBy(getHasName(base), has(base)).save(out, Piko.id(getItemName(wall)));
        }
        if (stone) {
            cutting(out, base, stairs, 1);
            cutting(out, base, slab, 2);
            if (wall != null) {
                cutting(out, base, wall, 1);
            }
        }
    }

    private static void cutting(RecipeOutput out, ItemLike base, ItemLike result, int count) {
        net.minecraft.data.recipes.SingleItemRecipeBuilder.stonecutting(Ingredient.of(base), RecipeCategory.BUILDING_BLOCKS, result, count)
                .unlockedBy(getHasName(base), has(base))
                .save(out, Piko.id(getItemName(result) + "_from_" + getItemName(base) + "_stonecutting"));
    }

    private void storageRecipes(RecipeOutput out) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.STORAGE_CONTROLLER)
                .define('P', PikoTags.Items.PLATES_STEEL).define('A', PikoItems.ADVANCED_CIRCUIT).define('D', Tags.Items.GEMS_DIAMOND)
                .define('M', PikoItems.MACHINE_FRAME).define('E', PikoItems.ENERGY_CELL)
                .pattern("PAP").pattern("DMD").pattern("PEP")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("storage_controller"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.DISK_DRIVE)
                .define('P', PikoTags.Items.PLATES_STEEL).define('A', PikoItems.ADVANCED_CIRCUIT).define('H', Tags.Items.CHESTS)
                .define('M', PikoItems.MACHINE_FRAME)
                .pattern("PAP").pattern("HMH").pattern("PAP")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("disk_drive"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.TERMINAL)
                .define('P', PikoTags.Items.PLATES_STEEL).define('G', Items.TINTED_GLASS).define('A', PikoItems.ADVANCED_CIRCUIT)
                .define('B', PikoItems.BASIC_CIRCUIT)
                .pattern("PGP").pattern("AGA").pattern("PBP")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("terminal"));
        // Tuyaux : cuivre + verre (+ seau pour les liquides), puis 8 tuyaux autour d'acier ou d'alliage cosmique
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.COPPER_ITEM_PIPE, 8)
                .define('C', Tags.Items.INGOTS_COPPER).define('G', Tags.Items.GLASS_BLOCKS).pattern("CGC")
                .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT)).save(out, Piko.id("copper_item_pipe"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.COPPER_FLUID_PIPE, 8)
                .define('C', Tags.Items.INGOTS_COPPER).define('G', Tags.Items.GLASS_BLOCKS).define('B', Items.BUCKET)
                .pattern("CGC").pattern(" B ")
                .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT)).save(out, Piko.id("copper_fluid_pipe"));
        pipeUpgrade(out, PikoItems.COPPER_ITEM_PIPE.get(), PikoItems.STEEL_INGOT.get(), PikoItems.STEEL_ITEM_PIPE.get(), "steel_item_pipe");
        pipeUpgrade(out, PikoItems.STEEL_ITEM_PIPE.get(), PikoItems.COSMIC_ALLOY.get(), PikoItems.COSMIC_ITEM_PIPE.get(), "cosmic_item_pipe");
        pipeUpgrade(out, PikoItems.COPPER_FLUID_PIPE.get(), PikoItems.STEEL_INGOT.get(), PikoItems.STEEL_FLUID_PIPE.get(), "steel_fluid_pipe");
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.COPPER_GAS_PIPE, 8)
                .pattern("CGC").pattern(" O ")
                .define('C', net.neoforged.neoforge.common.Tags.Items.INGOTS_COPPER).define('G', net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS)
                .define('O', Items.GLASS_BOTTLE)
                .unlockedBy(getHasName(Items.COPPER_INGOT), has(Items.COPPER_INGOT)).save(out, Piko.id("copper_gas_pipe"));
        pipeUpgrade(out, PikoItems.COPPER_GAS_PIPE.get(), PikoItems.STEEL_INGOT.get(), PikoItems.STEEL_GAS_PIPE.get(), "steel_gas_pipe");
        pipeUpgrade(out, PikoItems.STEEL_GAS_PIPE.get(), PikoItems.COSMIC_ALLOY.get(), PikoItems.COSMIC_GAS_PIPE.get(), "cosmic_gas_pipe");
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.GAS_TANK)
                .pattern("PGP").pattern("GOG").pattern("PGP")
                .define('P', PikoTags.Items.PLATES_STEEL).define('G', net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS)
                .define('O', Items.GLASS_BOTTLE)
                .unlockedBy(getHasName(PikoItems.STEEL_PLATE), has(PikoItems.STEEL_PLATE)).save(out, Piko.id("gas_tank"));
        pipeUpgrade(out, PikoItems.STEEL_FLUID_PIPE.get(), PikoItems.COSMIC_ALLOY.get(), PikoItems.COSMIC_FLUID_PIPE.get(), "cosmic_fluid_pipe");
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.TANK)
                .define('P', PikoTags.Items.PLATES_STEEL).define('G', Tags.Items.GLASS_BLOCKS).define('B', Items.BUCKET)
                .pattern("PGP").pattern("GBG").pattern("PGP")
                .unlockedBy(getHasName(PikoItems.STEEL_PLATE), has(PikoItems.STEEL_PLATE)).save(out, Piko.id("tank"));

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.DATA_CABLE, 12)
                .define('G', Tags.Items.GLASS_PANES).define('R', Tags.Items.DUSTS_REDSTONE).define('N', PikoTags.Items.GEMS_NEBULA)
                .pattern("GGG").pattern("RNR").pattern("GGG")
                .unlockedBy(getHasName(PikoItems.NEBULA_CRYSTAL), has(PikoItems.NEBULA_CRYSTAL)).save(out, Piko.id("data_cable"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.IMPORTER)
                .define('P', PikoTags.Items.PLATES_STEEL).define('H', Items.HOPPER).define('C', PikoItems.DATA_CABLE)
                .define('B', PikoItems.BASIC_CIRCUIT)
                .pattern("PHP").pattern("BCB")
                .unlockedBy(getHasName(PikoItems.DATA_CABLE), has(PikoItems.DATA_CABLE)).save(out, Piko.id("importer"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.EXPORTER)
                .define('P', PikoTags.Items.PLATES_STEEL).define('H', Items.HOPPER).define('C', PikoItems.DATA_CABLE)
                .define('B', PikoItems.BASIC_CIRCUIT)
                .pattern("BCB").pattern("PHP")
                .unlockedBy(getHasName(PikoItems.DATA_CABLE), has(PikoItems.DATA_CABLE)).save(out, Piko.id("exporter"));
        // l'interface d'inventaire : un importeur et un exportateur autour d'un coffre (fiche 8)
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.INVENTORY_INTERFACE)
                .define('I', PikoItems.IMPORTER).define('E', PikoItems.EXPORTER).define('C', Tags.Items.CHESTS_WOODEN)
                .define('A', PikoItems.ADVANCED_CIRCUIT)
                .pattern("ACA").pattern("I E")
                .unlockedBy(getHasName(PikoItems.IMPORTER), has(PikoItems.IMPORTER)).save(out, Piko.id("inventory_interface"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.DISK_1K)
                .define('G', Tags.Items.GLASS_BLOCKS).define('R', Tags.Items.DUSTS_REDSTONE).define('N', PikoTags.Items.GEMS_NEBULA)
                .define('P', PikoTags.Items.PLATES_STEEL).define('C', PikoItems.BASIC_CIRCUIT)
                .pattern("GRG").pattern("RNR").pattern("PCP")
                .unlockedBy(getHasName(PikoItems.NEBULA_CRYSTAL), has(PikoItems.NEBULA_CRYSTAL)).save(out, Piko.id("data_disk_1k"));
        // Les gros disques se fabriquent a partir de composants (jamais d'un disque, pour ne pas perdre son contenu)
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "data_disk_4k", new ItemStack(PikoItems.DISK_4K.get()),
                SizedIngredient.of(PikoItems.ADVANCED_CIRCUIT, 2), SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 4),
                SizedIngredient.of(PikoTags.Items.PLATES_STEEL, 2));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "data_disk_16k", new ItemStack(PikoItems.DISK_16K.get()),
                SizedIngredient.of(PikoItems.ELITE_CIRCUIT, 2), SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 8),
                SizedIngredient.of(PikoTags.Items.INGOTS_STELLARITE, 4));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "data_disk_64k", new ItemStack(PikoItems.DISK_64K.get()),
                SizedIngredient.of(PikoItems.COSMIC_CIRCUIT, 1), SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 16),
                SizedIngredient.of(PikoTags.Items.STORAGE_BLOCKS_STELLARITE, 1));
        // Disques d'experience (fiche 11) : lapis et emeraudes, comme l'enchantement et le commerce ; jamais un autre disque
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.EXPERIENCE_DISK_100K)
                .define('L', Tags.Items.GEMS_LAPIS).define('E', Tags.Items.GEMS_EMERALD).define('P', PikoTags.Items.PLATES_STEEL)
                .define('C', PikoItems.ADVANCED_CIRCUIT)
                .pattern("LEL").pattern("ECE").pattern("PLP")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("experience_disk_100k"));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "experience_disk_1m", new ItemStack(PikoItems.EXPERIENCE_DISK_1M.get()),
                SizedIngredient.of(PikoItems.ELITE_CIRCUIT, 1), SizedIngredient.of(Tags.Items.STORAGE_BLOCKS_LAPIS, 4),
                SizedIngredient.of(Tags.Items.STORAGE_BLOCKS_EMERALD, 2));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "experience_disk_10m", new ItemStack(PikoItems.EXPERIENCE_DISK_10M.get()),
                SizedIngredient.of(PikoItems.COSMIC_CIRCUIT, 1), SizedIngredient.of(Tags.Items.STORAGE_BLOCKS_EMERALD, 4),
                SizedIngredient.of(Items.ECHO_SHARD, 4));
        // Disques chimiques (fiche 13) : du verre, comme les cuves de Mekanism ; la recette n'existe qu'avec lui
        RecipeOutput withMekanism = out.withConditions(new net.neoforged.neoforge.common.conditions.ModLoadedCondition("mekanism"));
        machine(withMekanism, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "chemical_disk_64", new ItemStack(PikoItems.CHEMICAL_DISK_64.get()),
                SizedIngredient.of(PikoItems.ADVANCED_CIRCUIT, 2), SizedIngredient.of(Tags.Items.GLASS_BLOCKS, 4),
                SizedIngredient.of(Tags.Items.INGOTS_COPPER, 4));
        machine(withMekanism, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "chemical_disk_256", new ItemStack(PikoItems.CHEMICAL_DISK_256.get()),
                SizedIngredient.of(PikoItems.ELITE_CIRCUIT, 1), SizedIngredient.of(Tags.Items.GLASS_BLOCKS, 8),
                SizedIngredient.of(PikoTags.Items.PLATES_STEEL, 4));
        machine(withMekanism, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "chemical_disk_1024", new ItemStack(PikoItems.CHEMICAL_DISK_1024.get()),
                SizedIngredient.of(PikoItems.COSMIC_CIRCUIT, 1), SizedIngredient.of(Tags.Items.GLASS_BLOCKS, 16),
                SizedIngredient.of(PikoTags.Items.INGOTS_STELLARITE, 4));
        // le disque massif : du 64k en plus cher (astralium), sans consommer de disque (fiche 9) ; l'assembleur n'a que 3 entrees
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "bulk_disk", new ItemStack(PikoItems.BULK_DISK.get()),
                SizedIngredient.of(PikoItems.COSMIC_CIRCUIT, 2), SizedIngredient.of(PikoItems.ASTRALIUM_INGOT, 4),
                SizedIngredient.of(PikoTags.Items.STORAGE_BLOCKS_STELLARITE, 1));
    }

    private void armorRecipes(RecipeOutput out) {
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "stellar_core", new ItemStack(PikoItems.STELLAR_CORE.get()),
                SizedIngredient.of(PikoItems.ELITE_CIRCUIT, 1), SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 4),
                SizedIngredient.of(PikoItems.ENERGY_CELL, 2));
        machine(out, PikoMachineRecipeKinds.CIRCUIT_ASSEMBLY, "cosmic_circuit", new ItemStack(PikoItems.COSMIC_CIRCUIT.get()),
                SizedIngredient.of(PikoItems.ELITE_CIRCUIT, 2), SizedIngredient.of(PikoItems.COSMIC_ALLOY, 1),
                SizedIngredient.of(PikoTags.Items.GEMS_NEBULA, 2));

        // Armure stellaire : les formes vanilla, en stellarite ; l'autel la fait monter ensuite
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, PikoItems.STELLAR_HELMET).define('S', PikoTags.Items.INGOTS_STELLARITE)
                .pattern("SSS").pattern("S S")
                .unlockedBy(getHasName(PikoItems.STELLARITE_INGOT), has(PikoItems.STELLARITE_INGOT)).save(out, Piko.id("stellar_helmet"));
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, PikoItems.STELLAR_CHESTPLATE).define('S', PikoTags.Items.INGOTS_STELLARITE)
                .pattern("S S").pattern("SSS").pattern("SSS")
                .unlockedBy(getHasName(PikoItems.STELLARITE_INGOT), has(PikoItems.STELLARITE_INGOT)).save(out, Piko.id("stellar_chestplate"));
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, PikoItems.STELLAR_LEGGINGS).define('S', PikoTags.Items.INGOTS_STELLARITE)
                .pattern("SSS").pattern("S S").pattern("S S")
                .unlockedBy(getHasName(PikoItems.STELLARITE_INGOT), has(PikoItems.STELLARITE_INGOT)).save(out, Piko.id("stellar_leggings"));
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, PikoItems.STELLAR_BOOTS).define('S', PikoTags.Items.INGOTS_STELLARITE)
                .pattern("S S").pattern("S S")
                .unlockedBy(getHasName(PikoItems.STELLARITE_INGOT), has(PikoItems.STELLARITE_INGOT)).save(out, Piko.id("stellar_boots"));

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, PikoItems.NOVA_HELMET)
                .define('S', PikoTags.Items.INGOTS_STELLARITE).define('C', PikoItems.STELLAR_CORE)
                .define('P', PikoTags.Items.PLATES_STEEL).define('G', Items.TINTED_GLASS)
                .pattern("SCS").pattern("PGP")
                .unlockedBy(getHasName(PikoItems.STELLAR_CORE), has(PikoItems.STELLAR_CORE)).save(out, Piko.id("nova_helmet"));
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, PikoItems.NOVA_CHESTPLATE)
                .define('S', PikoTags.Items.INGOTS_STELLARITE).define('C', PikoItems.STELLAR_CORE)
                .define('P', PikoTags.Items.PLATES_STEEL).define('E', PikoItems.ELITE_CIRCUIT)
                .pattern("P P").pattern("SCS").pattern("PEP")
                .unlockedBy(getHasName(PikoItems.STELLAR_CORE), has(PikoItems.STELLAR_CORE)).save(out, Piko.id("nova_chestplate"));
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, PikoItems.NOVA_LEGGINGS)
                .define('S', PikoTags.Items.INGOTS_STELLARITE).define('C', PikoItems.STELLAR_CORE)
                .define('P', PikoTags.Items.PLATES_STEEL)
                .pattern("PCP").pattern("S S").pattern("P P")
                .unlockedBy(getHasName(PikoItems.STELLAR_CORE), has(PikoItems.STELLAR_CORE)).save(out, Piko.id("nova_leggings"));
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, PikoItems.NOVA_BOOTS)
                .define('S', PikoTags.Items.INGOTS_STELLARITE).define('C', PikoItems.STELLAR_CORE)
                .define('P', PikoTags.Items.PLATES_STEEL)
                .pattern("S S").pattern("PCP")
                .unlockedBy(getHasName(PikoItems.STELLAR_CORE), has(PikoItems.STELLAR_CORE)).save(out, Piko.id("nova_boots"));

        // Nova d'abyssium : la piece Nova et la piece stellaire d'abyssium (niveau 8, usee, enchantee ou impregnee) de la meme
        // case donnent la meme piece Nova, qui garde energie, modules, nom et enchantements, marquee d'abyssium
        List<List<Item>> abyssal = List.of(List.of(PikoItems.NOVA_HELMET.get(), PikoItems.STELLAR_HELMET.get()),
                List.of(PikoItems.NOVA_CHESTPLATE.get(), PikoItems.STELLAR_CHESTPLATE.get()),
                List.of(PikoItems.NOVA_LEGGINGS.get(), PikoItems.STELLAR_LEGGINGS.get()),
                List.of(PikoItems.NOVA_BOOTS.get(), PikoItems.STELLAR_BOOTS.get()));
        for (List<Item> pair : abyssal) {
            Item nova = pair.get(0);
            // le resultat porte le marqueur : JEI et le livre de recettes montrent la piece d'abyssium, son nom et sa ligne de garde
            ItemStack result = new ItemStack(nova);
            result.set(fr.piko.registry.PikoDataComponents.ABYSSAL.get(), net.minecraft.util.Unit.INSTANCE);
            ShapelessRecipeBuilder.shapeless(RecipeCategory.COMBAT, result).requires(nova)
                    .requires(net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(false, fr.piko.registry.PikoDataComponents.TOOL_TIER,
                            ToolTier.ABYSSIUM.key(), pair.get(1)))
                    .unlockedBy(getHasName(nova), has(nova))
                    .save(upgrade(out, fr.piko.recipe.NovaAbyssalUpgradeRecipe::of),
                            Piko.id(BuiltInRegistries.ITEM.getKey(nova).getPath() + "_abyssal"));
        }

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.MODIFICATION_STATION)
                .define('P', PikoTags.Items.PLATES_STEEL).define('S', Items.SMITHING_TABLE).define('C', PikoItems.ADVANCED_CIRCUIT)
                .define('M', PikoItems.MACHINE_FRAME).define('A', Items.ANVIL)
                .pattern("PSP").pattern("CMC").pattern("PAP")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("modification_station"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, PikoItems.BLANK_MODULE, 2)
                .define('P', PikoTags.Items.PLATES_STEEL).define('N', PikoTags.Items.GEMS_NEBULA).define('C', PikoItems.COPPER_COIL)
                .define('A', PikoItems.ADVANCED_CIRCUIT)
                .pattern("PNP").pattern("CAC").pattern("PNP")
                .unlockedBy(getHasName(PikoItems.ADVANCED_CIRCUIT), has(PikoItems.ADVANCED_CIRCUIT)).save(out, Piko.id("blank_module"));

        module(out, ModuleType.NIGHT_VISION, Items.GOLDEN_CARROT, Items.GLOWSTONE_DUST);
        module(out, ModuleType.WATER_BREATHING, Items.PUFFERFISH, Items.PRISMARINE_CRYSTALS);
        module(out, ModuleType.HUD, Items.TINTED_GLASS, PikoItems.ADVANCED_CIRCUIT);
        module(out, ModuleType.ORE_SCANNER, Items.ENDER_EYE, PikoItems.NEBULA_CRYSTAL, Items.COMPASS);
        module(out, ModuleType.FLIGHT, PikoItems.COSMIC_CIRCUIT, Items.PHANTOM_MEMBRANE, Items.FEATHER, PikoItems.ENERGY_CELL);
        module(out, ModuleType.ENERGY_SHIELD, Items.SHIELD, PikoItems.ELITE_CIRCUIT);
        module(out, ModuleType.MAGNET, Items.IRON_INGOT, Items.REDSTONE, Items.LAPIS_LAZULI);
        module(out, ModuleType.SPEED, Items.SUGAR, Items.SUGAR, Items.REDSTONE);
        module(out, ModuleType.HUNGERLESS_SPRINT, Items.GOLDEN_APPLE);
        module(out, ModuleType.JUMP_BOOST, Items.RABBIT_FOOT, Items.SLIME_BALL);
        module(out, ModuleType.FALL_PROTECTION, Items.FEATHER, Items.FEATHER, Items.SLIME_BLOCK);
        module(out, ModuleType.STEP_ASSIST, Items.PISTON, Items.SLIME_BALL);
        module(out, ModuleType.PROTECTION, PikoItems.STEEL_PLATE, PikoItems.STEEL_PLATE, Items.DIAMOND);
        module(out, ModuleType.SOLAR_CHARGE, PikoItems.SOLAR_PANEL, PikoItems.ADVANCED_CIRCUIT);
        module(out, ModuleType.THRUSTER, PikoItems.STEEL_GAS_PIPE, Items.FIREWORK_ROCKET, Items.BLAZE_POWDER, PikoItems.ELITE_CIRCUIT);
    }

    private static void module(RecipeOutput out, ModuleType type, ItemLike... extras) {
        ShapelessRecipeBuilder builder = ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, PikoItems.module(type)).requires(PikoItems.BLANK_MODULE);
        for (ItemLike extra : extras) {
            builder.requires(extra);
        }
        builder.unlockedBy(getHasName(PikoItems.BLANK_MODULE), has(PikoItems.BLANK_MODULE)).save(out, Piko.id("module/" + type.id()));
    }

    private static void crushing(RecipeOutput out, String name, TagKey<Item> ore, TagKey<Item> raw, TagKey<Item> ingot, ItemLike dust) {
        machine(out, PikoMachineRecipeKinds.CRUSHING, name + "_dust_from_ore", new ItemStack(dust, 2), SizedIngredient.of(ore, 1));
        machine(out, PikoMachineRecipeKinds.CRUSHING, name + "_dust_from_raw", new ItemStack(dust, 4), SizedIngredient.of(raw, 3));
        machine(out, PikoMachineRecipeKinds.CRUSHING, name + "_dust_from_ingot", new ItemStack(dust), SizedIngredient.of(ingot, 1));
    }

    private static void purifying(RecipeOutput out, String name, TagKey<Item> ore, TagKey<Item> raw, ItemLike ingot) {
        machine(out, PikoMachineRecipeKinds.PURIFYING, name + "_ingot_from_ore", new ItemStack(ingot, 3), SizedIngredient.of(ore, 1));
        machine(out, PikoMachineRecipeKinds.PURIFYING, name + "_ingot_from_raw", new ItemStack(ingot, 3), SizedIngredient.of(raw, 2));
    }

    private static void machine(RecipeOutput out, PikoMachineRecipeKinds kind, String name, ItemStack result, SizedIngredient... ingredients) {
        out.accept(Piko.id(kind.id() + "/" + name), new MachineRecipe(kind.holder(), List.of(ingredients), result, 0), null);
    }

    /** Four 200 ticks, fumoir 100, feu de camp 600 ; 0,35 d'experience. */
    private static void cookFood(RecipeOutput out, ItemLike raw, ItemLike cooked) {
        String name = BuiltInRegistries.ITEM.getKey(cooked.asItem()).getPath();
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(raw), RecipeCategory.FOOD, cooked, 0.35f, 200)
                .unlockedBy(getHasName(raw), has(raw)).save(out, Piko.id(name + "_from_smelting"));
        SimpleCookingRecipeBuilder.smoking(Ingredient.of(raw), RecipeCategory.FOOD, cooked, 0.35f, 100)
                .unlockedBy(getHasName(raw), has(raw)).save(out, Piko.id(name + "_from_smoking"));
        SimpleCookingRecipeBuilder.campfireCooking(Ingredient.of(raw), RecipeCategory.FOOD, cooked, 0.35f, 600)
                .unlockedBy(getHasName(raw), has(raw)).save(out, Piko.id(name + "_from_campfire_cooking"));
    }

    private static void smeltAndBlast(RecipeOutput out, ItemLike input, ItemLike result, float xp, String name) {
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(input), RecipeCategory.MISC, result, xp, 200)
                .unlockedBy(getHasName(input), has(input))
                .save(out, Piko.id(name + "_smelting"));
        SimpleCookingRecipeBuilder.blasting(Ingredient.of(input), RecipeCategory.MISC, result, xp, 100)
                .unlockedBy(getHasName(input), has(input))
                .save(out, Piko.id(name + "_blasting"));
    }

    private static void storage(RecipeOutput out, ItemLike ingot, ItemLike block, String name) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, block)
                .define('#', ingot)
                .pattern("###")
                .pattern("###")
                .pattern("###")
                .unlockedBy(getHasName(ingot), has(ingot))
                .save(out, Piko.id(name + "_block"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ingot, 9)
                .requires(block)
                .unlockedBy(getHasName(block), has(block))
                .save(out, Piko.id(name + "_ingot_from_block"));
    }

    /** 8 tuyaux autour d'un metal donnent 8 tuyaux du niveau suivant. */
    private static void pipeUpgrade(RecipeOutput out, ItemLike from, ItemLike metal, ItemLike result, String name) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result, 8)
                .define('T', from).define('M', metal)
                .pattern("TTT").pattern("TMT").pattern("TTT")
                .unlockedBy(getHasName(from), has(from)).save(out, Piko.id(name));
    }
}

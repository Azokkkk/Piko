package fr.pikofarm.datagen;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.DnaDiskUpgradeRecipe;
import fr.pikofarm.machine.chamber.DnaFusionRecipe;
import fr.pikofarm.machine.chamber.DnaMutationRecipe;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;

/**
 * Les recettes d'etabli de PikoFarm : fer, cuivre, redstone, verre et le circuit de base de Piko ; aucune recherche ne verrouille une
 * recette. La poudre et le catalyseur de carbone passent par le broyeur et la presse de Piko (fichiers ecrits a la main).
 */
public final class FarmRecipeProvider extends RecipeProvider {
    public FarmRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    /** Le circuit de base de Piko, lu par son identifiant : l'addon ne voit que l'API. */
    private static Item circuit() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("piko", "basic_circuit"));
    }

    @Override
    protected void buildRecipes(RecipeOutput out) {
        Item circuit = circuit();
        machine(FarmBlocks.SPECTROMETER.get(), circuit, "GSG", "ICI", "III").define('G', Tags.Items.GLASS_BLOCKS)
                .define('S', Items.SPYGLASS).define('I', Tags.Items.INGOTS_IRON).save(out);
        machine(FarmBlocks.SYNTHESIZER.get(), circuit, "GGG", "KCK", "KAK").define('G', Tags.Items.GLASS_BLOCKS)
                .define('K', Tags.Items.INGOTS_COPPER).define('A', Items.CAULDRON).save(out);
        machine(FarmBlocks.DISINTEGRATOR.get(), circuit, "IPI", "FCF", "III").define('I', Tags.Items.INGOTS_IRON)
                .define('P', Items.PISTON).define('F', Items.FLINT).save(out);
        machine(FarmBlocks.DNA_SERVER.get(), circuit, "ICI", "IHI", "III").define('I', Tags.Items.INGOTS_IRON)
                .define('H', Tags.Items.CHESTS_WOODEN).save(out);
        machine(FarmBlocks.RESEARCH_COMPUTER.get(), circuit, "GGG", "RCR", "IBI").define('G', Tags.Items.GLASS_BLOCKS)
                .define('R', Tags.Items.DUSTS_REDSTONE).define('I', Tags.Items.INGOTS_IRON).define('B', Items.BOOK).save(out);
        // le creuset et ses electrodes (paratonnerres de cuivre), la cuve et sa tremie
        machine(FarmBlocks.CATALYST_GENERATOR.get(), circuit, "RLR", "KCK", "IAI").define('R', Tags.Items.DUSTS_REDSTONE)
                .define('L', Items.LIGHTNING_ROD).define('K', Tags.Items.INGOTS_COPPER).define('I', Tags.Items.INGOTS_IRON)
                .define('A', Items.CAULDRON).save(out);
        // le sequenceur : une colonne de verre, un circuit et de la redstone, un socle de fer
        machine(FarmBlocks.SEQUENCER.get(), circuit, "GGG", "RCR", "IKI").define('G', Tags.Items.GLASS_BLOCKS)
                .define('R', Tags.Items.DUSTS_REDSTONE).define('I', Tags.Items.INGOTS_IRON).define('K', Tags.Items.INGOTS_COPPER).save(out);
        machine(FarmBlocks.RECYCLER.get(), circuit, "IHI", "GCG", "KAK").define('I', Tags.Items.INGOTS_IRON).define('H', Items.HOPPER)
                .define('G', Tags.Items.GLASS_BLOCKS).define('K', Tags.Items.INGOTS_COPPER).define('A', Items.CAULDRON).save(out);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FarmItems.DNA_DISK_64.get()).pattern("IGI").pattern("RCR").pattern("III")
                .define('I', Tags.Items.INGOTS_IRON).define('G', Tags.Items.GLASS_BLOCKS).define('R', Tags.Items.DUSTS_REDSTONE)
                .define('C', circuit).unlockedBy("has_circuit", has(circuit)).save(out);
        upgrade(out, FarmItems.DNA_DISK_64.get(), FarmItems.DNA_DISK_256.get(), circuit);
        upgrade(out, FarmItems.DNA_DISK_256.get(), FarmItems.DNA_DISK_1024.get(), circuit);
        upgrade(out, FarmItems.DNA_DISK_1024.get(), FarmItems.DNA_DISK_4096.get(), circuit);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FarmItems.RESEARCH_DISK.get()).pattern(" R ").pattern("ICI").pattern(" B ")
                .define('R', Tags.Items.DUSTS_REDSTONE).define('I', Tags.Items.INGOTS_IRON).define('C', circuit).define('B', Items.BOOK)
                .unlockedBy("has_circuit", has(circuit)).save(out);

        module(out, FarmItems.SPEED_MODULE.get(), Items.SUGAR);
        module(out, FarmItems.EFFICIENCY_MODULE.get(), Items.REDSTONE);
        module(out, FarmItems.CONDENSER_MODULE.get(), Items.LAPIS_LAZULI);
        module(out, FarmItems.PRECISION_MODULE.get(), Items.SPYGLASS);
        module(out, FarmItems.PRESSURE_MODULE.get(), Items.PISTON);
        module(out, FarmItems.STABILITY_MODULE.get(), Items.COMPASS);
        module(out, FarmItems.REDSTONE_MODULE.get(), Items.COMPARATOR);
        module(out, FarmItems.QUANTUM_MODULE.get(), Items.ENDER_EYE);
        module(out, FarmItems.YIELD_MODULE.get(), Items.HOPPER);
        chamber(out);
        fusions(out);
        mutations(out);
        reactor(out);
        // la baie : un boitier de fer vitre, deux rails de cuivre et un circuit
        machine(FarmBlocks.MODULE_BAY.get(), circuit, "IGI", "KCK", "III").define('I', Tags.Items.INGOTS_IRON)
                .define('G', Tags.Items.GLASS_BLOCKS).define('K', Tags.Items.INGOTS_COPPER).save(out);
    }

    private static ShapedRecipeBuilder machine(ItemLike result, Item circuit, String top, String middle, String bottom) {
        return ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result).pattern(top).pattern(middle).pattern(bottom).define('C', circuit)
                .unlockedBy("has_circuit", has(circuit));
    }

    /** Un objet de Piko, lu par son identifiant ; absent, la generation s'arrete plutot que d'ecrire une recette vide. */
    private static Item piko(String path) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("piko", path));
        if (item == Items.AIR) {
            throw new IllegalStateException("objet de Piko introuvable : piko:" + path);
        }
        return item;
    }

    /**
     * Les coeurs de machine, la vitre de confinement et le controleur de la chambre de fusion. Le coeur de cuivre
     * vient du chassis de Piko ; chaque coeur suivant prend 4 coeurs d'avant, 4 du metal et le circuit du kit de palier de Piko de meme
     * niveau (avance, elite, ultime : ChamberGameTests compare au kit en jeu).
     */
    private static void chamber(RecipeOutput out) {
        Item frame = piko("machine_frame");
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FarmBlocks.COPPER_MACHINE_CORE.get(), 4).pattern("KIK").pattern("IMI").pattern("KIK")
                .define('K', Tags.Items.INGOTS_COPPER).define('I', Tags.Items.INGOTS_IRON).define('M', frame)
                .unlockedBy("has_frame", has(frame)).save(out);
        Object[][] tiers = {{FarmBlocks.COPPER_MACHINE_CORE, FarmBlocks.STEEL_MACHINE_CORE, "stellar_steel_ingot", "advanced_circuit"},
                {FarmBlocks.STEEL_MACHINE_CORE, FarmBlocks.COSMIC_MACHINE_CORE, "nebulite_ingot", "elite_circuit"},
                {FarmBlocks.COSMIC_MACHINE_CORE, FarmBlocks.STELLAR_MACHINE_CORE, "astralium_ingot", "cosmic_circuit"}};
        for (Object[] tier : tiers) {
            ItemLike before = ((net.neoforged.neoforge.registries.DeferredBlock<?>) tier[0]).get();
            ItemLike after = ((net.neoforged.neoforge.registries.DeferredBlock<?>) tier[1]).get();
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, after, 4).pattern("KIK").pattern("ICI").pattern("KIK").define('K', before)
                    .define('I', piko((String) tier[2])).define('C', piko((String) tier[3])).unlockedBy("has_core", has(before)).save(out);
        }
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FarmBlocks.CONTAINMENT_GLASS.get(), 4).pattern("GIG").pattern("IDI").pattern("GIG")
                .define('G', Tags.Items.GLASS_BLOCKS).define('I', Tags.Items.INGOTS_IRON).define('D', Tags.Items.DYES_MAGENTA)
                .unlockedBy("has_glass", has(Tags.Items.GLASS_BLOCKS)).save(out);
        Item advanced = piko("advanced_circuit");
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FarmBlocks.FUSION_CHAMBER.get()).pattern("KAK").pattern("GMG").pattern("K K")
                .define('K', Tags.Items.INGOTS_COPPER).define('A', advanced).define('G', FarmBlocks.CONTAINMENT_GLASS.get()).define('M', frame)
                .unlockedBy("has_glass", has(FarmBlocks.CONTAINMENT_GLASS.get())).save(out);
        // le fabricateur Piko, sur le chassis de Piko, de 4 lingots d'acier stellaire, 2 vitres et un circuit cosmique
        Item stellarSteel = piko("stellar_steel_ingot");
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FarmBlocks.PIKO_FABRICATOR.get()).pattern("SCS").pattern("GMG").pattern("S S")
                .define('S', stellarSteel).define('C', piko("cosmic_circuit")).define('G', FarmBlocks.CONTAINMENT_GLASS.get()).define('M', frame)
                .unlockedBy("has_stellar_core", has(FarmBlocks.STELLAR_MACHINE_CORE.get())).save(out);
        // l'usine universelle, sur le chassis de Piko, de 4 lingots de Pikoium, 2 vitres et un circuit cosmique ; 8 boitiers d'un
        // lingot de Pikoium, 4 lingots d'acier stellaire et 4 vitres
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FarmBlocks.UNIVERSAL_FACTORY.get()).pattern("PCP").pattern("GMG").pattern("P P")
                .define('P', FarmItems.PIKOIUM_INGOT.get()).define('C', piko("cosmic_circuit")).define('G', FarmBlocks.CONTAINMENT_GLASS.get())
                .define('M', frame).unlockedBy("has_pikoium", has(FarmItems.PIKOIUM_INGOT.get())).save(out);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FarmBlocks.UNIVERSAL_FACTORY_CASING.get(), 8).pattern("SGS").pattern("GPG").pattern("SGS")
                .define('S', stellarSteel).define('G', FarmBlocks.CONTAINMENT_GLASS.get()).define('P', FarmItems.PIKOIUM_INGOT.get())
                .unlockedBy("has_pikoium", has(FarmItems.PIKOIUM_INGOT.get())).save(out);
    }

    /** la cellule de Pikoium, une cellule au deuterium de Piko entouree de 4 lingots de Pikoium. */
    private static void reactor(RecipeOutput out) {
        Item deuterium = piko("deuterium_fusion_cell");
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, FarmItems.PIKOIUM_CELL.get()).pattern(" P ").pattern("PDP").pattern(" P ")
                .define('P', FarmItems.PIKOIUM_INGOT.get()).define('D', deuterium)
                .unlockedBy("has_pikoium", has(FarmItems.PIKOIUM_INGOT.get())).save(out);
        // les stabilisateurs, un boitier de reacteur de Piko et un lingot de Pikoium ; le refroidi, un seau de plus pour son reservoir
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, FarmBlocks.REACTOR_STABILIZER.get()).requires(piko("reactor_casing"))
                .requires(FarmItems.PIKOIUM_INGOT.get()).unlockedBy("has_pikoium", has(FarmItems.PIKOIUM_INGOT.get())).save(out);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, FarmBlocks.COOLED_REACTOR_STABILIZER.get()).requires(FarmBlocks.REACTOR_STABILIZER.get())
                .requires(net.minecraft.world.item.Items.BUCKET).unlockedBy("has_stabilizer", has(FarmBlocks.REACTOR_STABILIZER.get())).save(out);
    }

    /** Un disque et quatre circuits donnent le disque suivant, qui garde les signatures (DnaDiskUpgradeRecipe). */
    private static void upgrade(RecipeOutput out, Item from, Item to, Item circuit) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, to).requires(from).requires(circuit, 4)
                .unlockedBy("has_disk", has(from)).save(new RecipeOutput() {
                    @Override
                    public net.minecraft.advancements.Advancement.Builder advancement() {
                        return out.advancement();
                    }

                    @Override
                    public void accept(ResourceLocation id, net.minecraft.world.item.crafting.Recipe<?> recipe,
                                       @javax.annotation.Nullable net.minecraft.advancements.AdvancementHolder advancement,
                                       net.neoforged.neoforge.common.conditions.ICondition... conditions) {
                        out.accept(id, new DnaDiskUpgradeRecipe((net.minecraft.world.item.crafting.ShapelessRecipe) recipe), advancement,
                                conditions);
                    }
                });
    }

    /** Un demi-bloc : trois lingots de cuivre sous l'ingredient de l'effet. */
    private static void module(RecipeOutput out, ItemLike result, ItemLike effect) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result).pattern(" X ").pattern("KKK").define('X', effect)
                .define('K', Tags.Items.INGOTS_COPPER).unlockedBy("has_copper", has(Tags.Items.INGOTS_COPPER)).save(out);
    }

    /** Les sept fusions du 9.1 : deux ADN modeles, sans catalyseur, l'energie et la duree par defaut. */
    private static void fusions(RecipeOutput out) {
        fusion(out, "steel", "iron", "coal");
        fusion(out, "brass", "copper", "zinc");
        fusion(out, "bronze", "copper", "tin");
        fusion(out, "electrum", "gold", "silver");
        fusion(out, "stellar_steel", "steel", "stellarite");
        fusion(out, "nebulite", "stellarite", "nebula");
        fusion(out, "astralium", "orichalcum", "astralite");
    }

    /** Les mutations : le fer renforce et le diamant synthetique, puis les quatre du rang IV. */
    private static void mutations(RecipeOutput out) {
        out.accept(PikoFarm.id("dna_mutation/reinforced_iron"), new DnaMutationRecipe(List.of(new DnaFusionRecipe.DnaInput(PikoFarm.id("iron"), 95)),
                PikoFarm.id("reinforced_iron"), 0.5, 8_000, DnaFusionRecipe.TICKS, Map.of(), Optional.empty()), null);
        out.accept(PikoFarm.id("dna_mutation/synthetic_diamond"), new DnaMutationRecipe(List.of(new DnaFusionRecipe.DnaInput(PikoFarm.id("coal"), 0),
                new DnaFusionRecipe.DnaInput(PikoFarm.id("diamond"), 0)), PikoFarm.id("synthetic_diamond"), 0.5, 4_000, DnaFusionRecipe.TICKS,
                Map.of(ModuleKind.PRESSURE, 2), Optional.of(BuiltInRegistries.ITEM.getKey(FarmItems.CRYSTAL_CATALYST.get()))), null);
        // rang IV : la « pression extreme » du nanocarbone = 2 modules de pression (le plafond) et 16 000 FE/t (coeurs stellaires)
        mutation(out, "nanocarbon", List.of(new DnaFusionRecipe.DnaInput(PikoFarm.id("coal"), 80)), 0.4, 16_000,
                Map.of(ModuleKind.PRESSURE, 2), null);
        mutation(out, "synthetic_crystal", List.of(new DnaFusionRecipe.DnaInput(PikoFarm.id("quartz"), 0),
                new DnaFusionRecipe.DnaInput(PikoFarm.id("amethyst"), 0), new DnaFusionRecipe.DnaInput(PikoFarm.id("diamond"), 0)), 0.5, 8_000,
                Map.of(), FarmItems.CRYSTAL_CATALYST.get());
        mutation(out, "superconductor", List.of(new DnaFusionRecipe.DnaInput(PikoFarm.id("copper"), 0),
                new DnaFusionRecipe.DnaInput(PikoFarm.id("nanocarbon"), 0)), 0.4, 8_000, Map.of(), FarmItems.CRYOGENIC_CATALYST.get());
        // le « plasma stellaire » de la fiche passe par le catalyseur stellaire, fait de plasma
        mutation(out, "quantum_alloy", List.of(new DnaFusionRecipe.DnaInput(PikoFarm.id("astralite"), 0),
                new DnaFusionRecipe.DnaInput(PikoFarm.id("superconductor"), 0)), 0.3, 16_000, Map.of(), FarmItems.STELLAR_CATALYST.get());
    }

    private static void mutation(RecipeOutput out, String result, List<DnaFusionRecipe.DnaInput> inputs, double chance, int energy,
                                 Map<ModuleKind, Integer> modules, @javax.annotation.Nullable net.minecraft.world.item.Item catalyst) {
        out.accept(PikoFarm.id("dna_mutation/" + result), new DnaMutationRecipe(inputs, PikoFarm.id(result), chance, energy,
                DnaFusionRecipe.TICKS, modules, Optional.ofNullable(catalyst).map(BuiltInRegistries.ITEM::getKey)), null);
    }

    private static void fusion(RecipeOutput out, String result, String first, String second) {
        out.accept(PikoFarm.id("dna_fusion/" + result), new DnaFusionRecipe(List.of(new DnaFusionRecipe.DnaInput(PikoFarm.id(first), 0),
                new DnaFusionRecipe.DnaInput(PikoFarm.id(second), 0)), PikoFarm.id(result), Optional.empty(), DnaFusionRecipe.ENERGY,
                DnaFusionRecipe.TICKS), null);
    }
}

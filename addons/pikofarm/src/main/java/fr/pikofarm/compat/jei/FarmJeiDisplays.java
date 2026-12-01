package fr.pikofarm.compat.jei;

import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.logic.AnalysisMath;
import fr.pikofarm.logic.SynthesisMath;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import fr.pikofarm.resource.ResourceCatalog;
import fr.pikofarm.resource.ResourceDefinition;
import fr.pikofarm.machine.chamber.ChamberRecipe;
import fr.pikofarm.machine.chamber.DnaFusionRecipe;
import fr.pikofarm.machine.fabricator.PikoFabricatorBlockEntity;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.registry.FarmRecipes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.stats.RecipeBook;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

/** Les pages JEI de PikoFarm, construites depuis le catalogue sans rien de JEI (elles se testent sans lui). */
public final class FarmJeiDisplays {
    private FarmJeiDisplays() {}

    /**
     * Une analyse : les formes de la matiere (chacune au nombre demande) donnent une fiole.
     *
     * @param inputs les formes analysables, a {@code count} exemplaires chacune
     */
    public record Analysis(ResourceLocation id, int rank, List<ItemStack> inputs, ItemStack vial) {}

    /** Une synthese de base (sans module, fiole de la meilleure qualite d'analyse) : fiole + matiere + catalyseur donnent le produit. */
    public record Synthesis(ResourceLocation id, int rank, ItemStack vial, ItemStack matter, ItemStack catalyst, ItemStack product, int ticks,
                            int energyPerTick) {}

    /** Une fusion de la chambre : les fioles modeles donnent une fiole fusionnee ; la chambre garde les modeles. */
    public record Fusion(ResourceLocation id, List<ItemStack> inputs, ItemStack catalyst, ItemStack result, int energy, int ticks) {}

    /**
     * Une mutation de la chambre. Inconnue du joueur ({@code known} faux), il n'en voit que le resultat : ni fioles, ni catalyseur,
     * ni modules, ni chance (R58, « ??? »).
     *
     * @param chance la reussite en pour cent, sans module de stabilite ; -1 cachee
     * @param minQuality la qualite minimale la plus haute des fioles modeles, 0 sans
     */
    public record Mutation(ResourceLocation id, boolean known, List<ItemStack> inputs, ItemStack catalyst, List<ItemStack> modules,
                           ItemStack result, int chance, int minQuality, int energy, int ticks) {
        Mutation hidden() {
            return new Mutation(id, false, List.of(), ItemStack.EMPTY, List.of(), result, -1, 0, 0, 0);
        }
    }

    /**
     * Une page du fabricateur Piko : la synthese d'une matiere du rang IV (une fiole, la matiere brute, le catalyseur) ou, si
     * {@code pikoium}, l'ADN de Pikoium (trois fioles et un flacon). Les fioles modeles restent dans le fabricateur.
     *
     * @param consumed la matiere brute (synthese) ou le flacon de verre (Pikoium)
     */
    public record Fabrication(ResourceLocation id, boolean pikoium, List<ItemStack> vials, ItemStack catalyst, ItemStack consumed,
                              ItemStack result, int ticks, int energyPerTick) {}

    /**
     * Les pages du fabricateur : la synthese de chaque matiere du rang IV qui a une forme produite, puis l'ADN de Pikoium si ses trois
     * ressources et le Pikoium sont au pack. Les fioles sont a la meilleure qualite d'analyse ; le Pikoium sort a la plus basse des trois.
     */
    public static List<Fabrication> fabrications(ResourceCatalog catalog) {
        List<Fabrication> pages = new ArrayList<>();
        for (ResourceLocation id : catalog.ids()) {
            ResourceDefinition definition = catalog.definition(id).orElseThrow();
            ItemStack product = catalog.product(id);
            if (definition.rank() != PikoFabricatorBlockEntity.RANK || product.isEmpty()) {
                continue;
            }
            pages.add(new Fabrication(id, false, List.of(DnaVialItem.of(new Dna(id, AnalysisMath.QUALITY_MAX))),
                    new ItemStack(BuiltInRegistries.ITEM.get(definition.catalyst())), new ItemStack(FarmItems.RAW_MATTER.get(), definition.matter()),
                    product, PikoFabricatorBlockEntity.SYNTHESIS_TICKS, PikoFabricatorBlockEntity.ENERGY_PER_TICK));
        }
        boolean parts = PikoFabricatorBlockEntity.PIKOIUM_PARTS.stream().allMatch(part -> catalog.definition(part).isPresent());
        if (parts && catalog.definition(PikoFabricatorBlockEntity.PIKOIUM).isPresent()) {
            List<ItemStack> vials = PikoFabricatorBlockEntity.PIKOIUM_PARTS.stream().sorted(Comparator.comparing(ResourceLocation::toString))
                    .map(part -> DnaVialItem.of(new Dna(part, AnalysisMath.QUALITY_MAX))).toList();
            pages.add(new Fabrication(PikoFarm.id("pikoium_dna"), true, vials, ItemStack.EMPTY, new ItemStack(Items.GLASS_BOTTLE),
                    DnaVialItem.of(new Dna(PikoFabricatorBlockEntity.PIKOIUM, AnalysisMath.QUALITY_MAX)), PikoFabricatorBlockEntity.PIKOIUM_TICKS,
                    PikoFabricatorBlockEntity.ENERGY_PER_TICK));
        }
        return pages;
    }

    /** Les analyses de chaque matiere qui s'analyse (le rang IV ne s'analyse pas). */
    public static List<Analysis> analyses(ResourceCatalog catalog) {
        List<Analysis> pages = new ArrayList<>();
        for (ResourceLocation id : catalog.ids()) {
            ResourceDefinition definition = catalog.definition(id).orElseThrow();
            int count = definition.analysisCount().orElse(AnalysisMath.count(definition.rank()));
            List<ItemStack> inputs = forms(definition.inputs(), count);
            if (count > 0 && !inputs.isEmpty()) {
                pages.add(new Analysis(id, definition.rank(), inputs, DnaVialItem.of(new Dna(id, AnalysisMath.QUALITY_MAX))));
            }
        }
        return pages;
    }

    /** La synthese de base de chaque matiere des rangs I a III qui a une forme produite. */
    public static List<Synthesis> syntheses(ResourceCatalog catalog) {
        List<Synthesis> pages = new ArrayList<>();
        for (ResourceLocation id : catalog.ids()) {
            ResourceDefinition definition = catalog.definition(id).orElseThrow();
            ItemStack product = catalog.product(id);
            // le rang IV n'est synthetise que par le fabricateur Piko : il a sa page
            if (product.isEmpty() || definition.rank() >= PikoFabricatorBlockEntity.RANK) {
                continue;
            }
            int quality = AnalysisMath.QUALITY_MAX;
            // la stabilite de la synthese : celle d'un alliage analyse perd 20 points, comme au synthetiseur
            int stability = AnalysisMath.stability(definition.stability(), definition.alloy());
            Item catalyst = BuiltInRegistries.ITEM.get(definition.catalyst());
            pages.add(new Synthesis(id, definition.rank(), DnaVialItem.of(new Dna(id, quality)),
                    new ItemStack(FarmItems.RAW_MATTER.get(), definition.matter()), new ItemStack(catalyst), product,
                    SynthesisMath.ticks(stability, 1.0), SynthesisMath.energyPerTick(stability, quality, 1.0)));
        }
        return pages;
    }

    /** Les objets distincts des ingredients, dans l'ordre, a {@code count} exemplaires. */
    private static List<ItemStack> forms(List<Ingredient> inputs, int count) {
        Map<Item, ItemStack> forms = new LinkedHashMap<>();
        for (Ingredient ingredient : inputs) {
            Arrays.stream(ingredient.getItems()).filter(stack -> !stack.is(Items.BARRIER))
                    .forEach(stack -> forms.putIfAbsent(stack.getItem(), stack.copyWithCount(Math.max(1, count))));
        }
        return List.copyOf(forms.values());
    }

    /**
     * Les machines sur les pages que Piko fait pour leurs sortes de recette : JEI ne les y met pas seul, ce ne sont pas des
     * machines de traitement de Piko. Cle : l'identifiant de la sorte, qui est celui de la page.
     */
    public static Map<ResourceLocation, ItemLike> catalysts() {
        Map<ResourceLocation, ItemLike> out = new LinkedHashMap<>();
        out.put(PikoFarm.id("catalyst_generating"), FarmBlocks.CATALYST_GENERATOR.get());
        out.put(PikoFarm.id("recycling"), FarmBlocks.RECYCLER.get());
        return out;
    }

    /** Les objets qui ont une page d'information dans JEI, et la cle de son texte. */
    public static Map<Item, String> infos() {
        Map<Item, String> out = new LinkedHashMap<>();
        for (ItemLike item : List.<ItemLike>of(FarmItems.RAW_MATTER.get(), FarmItems.CARBON_CATALYST.get(), FarmItems.CRYSTAL_CATALYST.get(),
                FarmItems.NETHER_CATALYST.get(), FarmItems.STELLAR_CATALYST.get(),
                FarmItems.MATTER_WASTE.get(), FarmItems.DNA_WASTE.get(), FarmItems.UNSTABLE_MATTER.get(), FarmBlocks.SEQUENCER.get(),
                FarmBlocks.FUSION_CHAMBER.get(), FarmBlocks.CONTAINMENT_GLASS.get(), FarmItems.QUANTUM_MODULE.get(), FarmItems.YIELD_MODULE.get())) {
            out.put(item.asItem(), "jei.pikofarm.info." + BuiltInRegistries.ITEM.getKey(item.asItem()).getPath());
        }
        // le fabricateur, l'usine et son boitier, les stabilisateurs, les catalyseurs, la cellule et le Pikoium
        for (ItemLike item : List.<ItemLike>of(FarmBlocks.PIKO_FABRICATOR.get(), FarmBlocks.UNIVERSAL_FACTORY.get(),
                FarmBlocks.UNIVERSAL_FACTORY_CASING.get(), FarmBlocks.REACTOR_STABILIZER.get(), FarmBlocks.COOLED_REACTOR_STABILIZER.get(),
                FarmItems.CRYOGENIC_CATALYST.get(), FarmItems.QUANTUM_CATALYST.get(), FarmItems.PIKOIUM_CELL.get(), FarmItems.PIKOIUM_INGOT.get())) {
            out.put(item.asItem(), "jei.pikofarm.info." + BuiltInRegistries.ITEM.getKey(item.asItem()).getPath());
        }
        // les quatre materiaux du rang IV venus d'une mutation partagent un texte
        for (ItemLike material : List.<ItemLike>of(FarmItems.SYNTHETIC_CRYSTAL.get(), FarmItems.NANOCARBON.get(), FarmItems.SUPERCONDUCTOR_INGOT.get(),
                FarmItems.QUANTUM_ALLOY_INGOT.get())) {
            out.put(material.asItem(), "jei.pikofarm.info.rank_four_material");
        }
        // les quatre coeurs partagent un texte
        for (ItemLike core : List.<ItemLike>of(FarmBlocks.COPPER_MACHINE_CORE.get(), FarmBlocks.STEEL_MACHINE_CORE.get(),
                FarmBlocks.COSMIC_MACHINE_CORE.get(), FarmBlocks.STELLAR_MACHINE_CORE.get())) {
            out.put(core.asItem(), "jei.pikofarm.info.machine_core");
        }
        return out;
    }

    /** Les fusions dont le resultat et chaque fiole modele sont au pack, par identifiant : l'electrum sans argent n'y est pas. */
    public static List<Fusion> fusions(RecipeManager manager, ResourceCatalog catalog) {
        List<Fusion> pages = new ArrayList<>();
        for (RecipeHolder<DnaFusionRecipe> holder : sorted(manager.getAllRecipesFor(FarmRecipes.DNA_FUSION_TYPE.get()))) {
            ChamberRecipe recipe = holder.value();
            if (complete(recipe, catalog)) {
                List<Dna> dna = templates(recipe);
                pages.add(new Fusion(holder.id(), vials(dna), catalyst(recipe), DnaVialItem.of(recipe.resultDna(dna)), recipe.energy(),
                        recipe.ticks()));
            }
        }
        return pages;
    }

    /** Les mutations completes au pack, par identifiant, telles qu'un joueur qui les connait les voit. */
    public static List<Mutation> mutations(RecipeManager manager, ResourceCatalog catalog) {
        List<Mutation> pages = new ArrayList<>();
        for (RecipeHolder<?> holder : sorted(manager.getAllRecipesFor(FarmRecipes.DNA_MUTATION_TYPE.get()))) {
            ChamberRecipe recipe = (ChamberRecipe) holder.value();
            if (complete(recipe, catalog)) {
                List<Dna> dna = templates(recipe);
                List<ItemStack> modules = new ArrayList<>();
                recipe.modules().entrySet().stream().sorted(Map.Entry.comparingByKey())
                        .forEach(e -> modules.add(new ItemStack(moduleItem(e.getKey()), e.getValue())));
                int minQuality = recipe.inputs().stream().mapToInt(DnaFusionRecipe.DnaInput::minQuality).max().orElse(0);
                pages.add(new Mutation(holder.id(), true, vials(dna), catalyst(recipe), List.copyOf(modules),
                        DnaVialItem.of(recipe.resultDna(dna)), (int) Math.round(recipe.chance() * 100), minQuality, recipe.energy(),
                        recipe.ticks()));
            }
        }
        return pages;
    }

    /** La page telle que la voit un joueur : entiere s'il a reussi la mutation (elle est dans son livre de recettes), sinon cachee. */
    public static Mutation seenBy(Mutation page, @javax.annotation.Nullable RecipeBook book) {
        return book != null && book.contains(page.id()) ? page : page.hidden();
    }

    /** Le module d'une sorte : pikofarm:{@code <sorte>_module}. */
    static Item moduleItem(ModuleKind kind) {
        return BuiltInRegistries.ITEM.get(PikoFarm.id(kind.getSerializedName() + "_module"));
    }

    private static <T extends RecipeHolder<?>> List<T> sorted(List<T> holders) {
        return holders.stream().sorted(Comparator.comparing(h -> h.id().toString())).toList();
    }

    private static boolean complete(ChamberRecipe recipe, ResourceCatalog catalog) {
        return catalog.definition(recipe.result()).isPresent()
                && recipe.inputs().stream().allMatch(input -> catalog.definition(input.resource()).isPresent());
    }

    /** Les fioles modeles montrees : a leur qualite minimale, et au moins a la meilleure qualite d'analyse. */
    private static List<Dna> templates(ChamberRecipe recipe) {
        return recipe.inputs().stream().map(input -> new Dna(input.resource(), Math.max(input.minQuality(), AnalysisMath.QUALITY_MAX))).toList();
    }

    private static List<ItemStack> vials(List<Dna> dna) {
        return dna.stream().map(DnaVialItem::of).toList();
    }

    private static ItemStack catalyst(ChamberRecipe recipe) {
        return recipe.catalyst().map(id -> new ItemStack(BuiltInRegistries.ITEM.get(id))).orElse(ItemStack.EMPTY);
    }
}

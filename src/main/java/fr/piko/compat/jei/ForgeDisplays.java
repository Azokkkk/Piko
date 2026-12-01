package fr.piko.compat.jei;

import fr.piko.api.PikoRegistries;
import fr.piko.api.infusion.InfusionCombo;
import fr.piko.api.infusion.InfusionType;
import fr.piko.tool.Infusions;
import net.minecraft.resources.ResourceLocation;
import fr.piko.Piko;
import fr.piko.PikoConfig;
import fr.piko.armor.StellarArmorItem;
import fr.piko.armor.StellarArmorStats;
import fr.piko.energy.EnergyHelper;
import fr.piko.fluid.PikoFluid;
import fr.piko.api.forge.AlloyRecipe;
import fr.piko.api.forge.CastingRecipe;
import fr.piko.api.forge.DistillingRecipe;
import fr.piko.api.forge.ForgeRecipeTypes;
import fr.piko.api.forge.MeltingRecipe;
import fr.piko.forge.ForgeRecipes;
import net.minecraft.world.item.crafting.RecipeManager;
import fr.piko.forge.InfusionAltarBlockEntity;
import fr.piko.machine.DistillerBlockEntity;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.generator.GeothermalGeneratorBlockEntity;
import fr.piko.reactor.PlasmaPortBlockEntity;
import fr.piko.reactor.ReactorControllerBlockEntity;
import fr.piko.reactor.ThermalPortBlockEntity;
import fr.piko.tool.ToolStats;
import fr.piko.tool.ToolTier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import mezz.jei.api.recipe.vanilla.IJeiAnvilRecipe;
import mezz.jei.api.recipe.vanilla.IVanillaRecipeFactory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.fluids.FluidStack;

/** Recettes de la forge, de l'autel, de la table de moulage, du distillateur et du reacteur, mises en forme pour JEI. */
public final class ForgeDisplays {
    private ForgeDisplays() {}

    private static FluidStack fluid(PikoFluid fluid, int amount) {
        return PikoFluids.get(fluid).stack(amount);
    }

    /** Les recettes de datapack d'un type, par identifiant (le meme ordre que la forge). */
    private static <I extends net.minecraft.world.item.crafting.RecipeInput, T extends net.minecraft.world.item.crafting.Recipe<I>> List<T> sorted(RecipeManager recipes,
            net.minecraft.world.item.crafting.RecipeType<T> type) {
        return recipes.getAllRecipesFor(type).stream().sorted(ForgeRecipes.BY_ID).map(net.minecraft.world.item.crafting.RecipeHolder::value).toList();
    }

    /** Les fontes (piko:melting), celles des addons comprises ; une fonte dont l'entree n'a aucun objet n'est pas montree. */
    public static List<FluidDisplay> melting(RecipeManager recipes) {
        List<FluidDisplay> list = new ArrayList<>();
        List<MeltingRecipe> all = sorted(recipes, ForgeRecipeTypes.MELTING.get());
        for (int i = 0; i < all.size(); i++) {
            MeltingRecipe melting = all.get(i);
            List<Ingredient> before = all.subList(0, i).stream().map(MeltingRecipe::input).toList();
            List<ItemStack> items = winning(melting.input(), before);
            if (!items.isEmpty()) {
                list.add(new FluidDisplay(List.of(items), List.of(), List.of(), List.of(melting.result().copy()),
                        Component.translatable("jei.piko.celsius", ForgeRecipes.meltingCelsius(melting.result()))));
            }
        }
        return list;
    }

    /**
     * Les objets de l'ingredient qu'aucune recette precedente (par identifiant) ne prend : la machine prend la premiere recette qui convient,
     * JEI ne montre l'objet que sur sa page.
     */
    private static List<ItemStack> winning(Ingredient input, List<Ingredient> before) {
        return Arrays.stream(input.getItems()).filter(stack -> before.stream().noneMatch(earlier -> earlier.test(stack))).toList();
    }

    /** Les alliages (piko:forge_alloying), montres pour 144 mB par part. */
    public static List<FluidDisplay> alloys(RecipeManager recipes) {
        List<FluidDisplay> list = new ArrayList<>();
        for (AlloyRecipe alloy : sorted(recipes, ForgeRecipeTypes.FORGE_ALLOYING.get())) {
            List<FluidStack> inputs = new ArrayList<>();
            alloy.inputs().forEach(part -> inputs.add(part.copyWithAmount(part.getAmount() * ForgeRecipes.INGOT)));
            int produced = alloy.result().getAmount() * ForgeRecipes.INGOT;
            if (alloy.plasma() > 0) {
                inputs.add(fluid(PikoFluid.STELLAR_PLASMA, alloy.plasma() * produced / ForgeRecipes.INGOT));
            }
            list.add(new FluidDisplay(List.of(), inputs, List.of(), List.of(alloy.result().copyWithAmount(produced)),
                    Component.translatable("jei.piko.alloy_temp", alloy.celsius())));
        }
        return list;
    }

    /** Les outils Piko, puis les pieces d'armure stellaire : tout ce qui monte de niveau a l'autel. */
    private static List<Item> gearItems() {
        List<Item> items = new ArrayList<>();
        PikoItems.tools().forEach(tool -> items.add(tool.get()));
        PikoItems.stellarArmor().forEach(piece -> items.add(piece.get()));
        return items;
    }

    /** Un outil ou une piece d'armure stellaire, au niveau donne, avec ces impregnations. */
    private static ItemStack gear(Item item, ToolTier tier, ResourceLocation... infusions) {
        Infusions all = new Infusions(List.of(infusions));
        return item instanceof StellarArmorItem ? StellarArmorStats.create(item, tier, all) : ToolStats.create(item, tier, all);
    }

    /**
     * Montee de niveau (par le metal fondu ou par 3 lingots), chaque impregnation qui va sur la piece et chaque combinaison possible, pour
     * chaque outil et chaque piece d'armure stellaire a chaque niveau.
     */
    public static List<FluidDisplay> altar() {
        List<FluidDisplay> list = new ArrayList<>();
        for (Item item : gearItems()) {
            ItemStack bare = new ItemStack(item);
            for (ToolTier tier : ToolTier.values()) {
                ToolTier next = tier.next();
                if (next != null) {
                    list.add(new FluidDisplay(List.of(FluidRecipeCategory.one(gear(item, tier))),
                            List.of(fluid(next.metal(), InfusionAltarBlockEntity.UPGRADE_COST)),
                            List.of(FluidRecipeCategory.one(gear(item, next))), List.of(), Component.translatable("jei.piko.upgrade")));
                    list.add(new FluidDisplay(List.of(FluidRecipeCategory.one(gear(item, tier)),
                            FluidRecipeCategory.one(new ItemStack(next.repairItem(), InfusionAltarBlockEntity.UPGRADE_INGOTS))), List.of(),
                            List.of(FluidRecipeCategory.one(gear(item, next))), List.of(), Component.translatable("jei.piko.upgrade_ingots")));
                }
                for (var entry : PikoRegistries.INFUSIONS.entrySet().stream()
                        .sorted(java.util.Comparator.comparingInt(e -> PikoRegistries.INFUSIONS.getId(e.getValue()))).toList()) {
                    ResourceLocation id = entry.getKey().location();
                    if (!entry.getValue().fits(bare)) {
                        continue;
                    }
                    list.add(infuse(gear(item, tier), entry.getValue(), gear(item, tier, id), Component.translatable(InfusionType.translationKey(id))));
                }
                if (tier.infusionSlots() >= 2) {
                    for (var entry : PikoRegistries.INFUSION_COMBOS.entrySet().stream()
                            .sorted(java.util.Comparator.comparingInt(e -> PikoRegistries.INFUSION_COMBOS.getId(e.getValue()))).toList()) {
                        InfusionCombo combo = entry.getValue();
                        InfusionType first = PikoRegistries.INFUSIONS.get(combo.first());
                        InfusionType second = PikoRegistries.INFUSIONS.get(combo.second());
                        // une moitie inconnue (addon absent) : pas de page
                        if (first == null || second == null || !first.fits(bare) || !second.fits(bare)) {
                            continue;
                        }
                        list.add(infuse(gear(item, tier, combo.first()), second, gear(item, tier, combo.first(), combo.second()),
                                Component.translatable("jei.piko.combo", Component.translatable(InfusionCombo.translationKey(entry.getKey().location())))));
                    }
                }
            }
        }
        return list;
    }

    private static FluidDisplay infuse(ItemStack tool, InfusionType infusion, ItemStack result, Component note) {
        List<List<ItemStack>> items = new ArrayList<>();
        items.add(FluidRecipeCategory.one(tool));
        List<FluidStack> fluids = new ArrayList<>();
        if (infusion.catalyst() != null) {
            items.add(FluidRecipeCategory.one(new ItemStack(infusion.catalyst().get())));
        } else {
            fluids.add(new FluidStack(infusion.fluid().get(), infusion.amount()));
        }
        return new FluidDisplay(items, fluids, List.of(FluidRecipeCategory.one(result)), List.of(), note);
    }

    /** Reparation a l'enclume (outils et armure stellaire) : chaque lingot rend un quart de la durabilite, comme les outils vanilla. */
    static List<IJeiAnvilRecipe> anvil(IVanillaRecipeFactory factory) {
        List<IJeiAnvilRecipe> list = new ArrayList<>();
        for (Item item : gearItems()) {
            for (ToolTier tier : ToolTier.values()) {
                ItemStack worn = gear(item, tier);
                int max = worn.getMaxDamage();
                worn.setDamageValue(max * 3 / 4);
                ItemStack repaired = worn.copy();
                repaired.setDamageValue(max * 3 / 4 - max / 4);
                list.add(factory.createAnvilRecipe(worn, List.of(new ItemStack(tier.repairItem())), List.of(repaired),
                        Piko.id("anvil/" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath() + "_" + tier.id())));
            }
        }
        return list;
    }

    /** Chauffe de la forge : l'hydrogene remplace un chauffage, le plasma et l'oxygene ajoutent des degres. */
    static List<FluidDisplay> forgeFuel() {
        return List.of(new FluidDisplay(List.of(), List.of(fluid(PikoFluid.HYDROGEN, 80)), List.of(), List.of(),
                        Component.translatable("jei.piko.forge_fuel.hydrogen")),
                new FluidDisplay(List.of(), List.of(fluid(PikoFluid.STELLAR_PLASMA, 20)), List.of(), List.of(),
                        Component.translatable("jei.piko.forge_fuel.boost", 800)),
                new FluidDisplay(List.of(), List.of(fluid(PikoFluid.OXYGEN, 40)), List.of(), List.of(),
                        Component.translatable("jei.piko.forge_fuel.boost", 300)));
    }

    /** Les combustibles du reacteur (registre piko:reactor_fuel), ceux des addons compris. */
    private static List<ItemStack> cells() {
        return fr.piko.api.PikoRegistries.REACTOR_FUELS.stream().map(fuel -> new ItemStack(fuel.item().get())).toList();
    }

    /** Reacteur Stellaire : ce que donne chaque combustible (registre piko:reactor_fuel) dans un cube de 3, 5, 7 et 9 de cote. */
    public static List<FluidDisplay> reactor() {
        List<FluidDisplay> list = new ArrayList<>();
        int base = config(PikoConfig.REACTOR_BASE_FE_PER_TICK);
        for (int side = 3; side <= 9; side += 2) {
            int chamber = side - 2;
            for (fr.piko.api.reactor.ReactorFuel fuel : fr.piko.api.PikoRegistries.REACTOR_FUELS) {
                ItemStack cell = new ItemStack(fuel.item().get());
                long rate = fr.piko.reactor.ReactorMath.production(base, chamber, fuel);
                int ticks = fr.piko.reactor.ReactorMath.cellTicks(chamber, fuel);
                list.add(new FluidDisplay(List.of(FluidRecipeCategory.one(cell)), List.of(), List.of(), List.of(),
                        Component.translatable("jei.piko.reactor_size", side, EnergyHelper.format(rate), ticks / 20)));
            }
        }
        return list;
    }

    static List<FluidDisplay> plasmaPort() {
        return List.of(new FluidDisplay(List.of(cells()), List.of(), List.of(),
                List.of(fluid(PikoFluid.STELLAR_PLASMA, PlasmaPortBlockEntity.PLASMA_PER_TICK * 20)),
                Component.translatable("jei.piko.plasma_port.note", PlasmaPortBlockEntity.ENERGY_PER_TICK)));
    }

    static List<FluidDisplay> thermalPort() {
        int steam = ThermalPortBlockEntity.STEAM_PER_TICK * 20;
        return List.of(new FluidDisplay(List.of(cells()), List.of(new FluidStack(Fluids.WATER, steam)), List.of(),
                List.of(fluid(PikoFluid.STEAM, steam)), Component.translatable("jei.piko.thermal_port.note")));
    }

    static List<FluidDisplay> geothermal() {
        return List.of(new FluidDisplay(List.of(), List.of(new FluidStack(Fluids.LAVA, GeothermalGeneratorBlockEntity.LAVA_PER_CYCLE)),
                List.of(), List.of(), Component.translatable("jei.piko.produces", config(PikoConfig.GEOTHERMAL_FE_PER_TICK),
                        GeothermalGeneratorBlockEntity.TICKS_PER_CYCLE / 20)));
    }

    /** Valeur de la config serveur, ou sa valeur par defaut si elle n'est pas (encore) chargee cote client. */
    static int config(ModConfigSpec.IntValue value) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    /** Les moulages (piko:casting), ceux des addons compris. */
    public static List<FluidDisplay> casting(RecipeManager recipes) {
        List<FluidDisplay> list = new ArrayList<>();
        List<CastingRecipe> all = sorted(recipes, ForgeRecipeTypes.CASTING.get());
        for (int i = 0; i < all.size(); i++) {
            CastingRecipe casting = all.get(i);
            List<CastingRecipe> before = all.subList(0, i);
            // un moule n'est montre que si aucun moulage precedent ne coule deja ce liquide avec lui
            List<ItemStack> molds = Arrays.stream(casting.mold().getItems())
                    .filter(mold -> before.stream().noneMatch(earlier -> earlier.matches(mold, casting.fluid().getFluid()))).toList();
            if (!molds.isEmpty()) {
                list.add(new FluidDisplay(List.of(molds), List.of(casting.fluid().copy()), List.of(FluidRecipeCategory.one(casting.result().copy())),
                        List.of(), Component.translatable("jei.piko.mold_kept")));
            }
        }
        return list;
    }

    /** Chimie stellaire : electrolyse, chambres chimiques, generateurs a gaz. */
    static List<FluidDisplay> electrolysis() {
        Component note = Component.translatable("jei.piko.machine_note", fr.piko.chem.ElectrolyzerBlockEntity.ENERGY_PER_TICK, "1,0");
        return List.of(new FluidDisplay(List.of(), List.of(new FluidStack(Fluids.WATER, 200)), List.of(),
                        List.of(fluid(PikoFluid.HYDROGEN, 200), fluid(PikoFluid.OXYGEN, 100)), note),
                new FluidDisplay(List.of(), List.of(fluid(PikoFluid.HEAVY_WATER, 200)), List.of(),
                        List.of(fluid(PikoFluid.DEUTERIUM, 200), fluid(PikoFluid.OXYGEN, 100)), note));
    }

    static List<FluidDisplay> chamber(fr.piko.chem.ChemicalChamberBlockEntity.Kind kind) {
        List<FluidDisplay> list = new ArrayList<>();
        for (var ore : fr.piko.chem.ChemicalChamberBlockEntity.ORES) {
            List<ItemStack> ores = Arrays.asList(Ingredient.of(ore.ores()).getItems());
            if (!ores.isEmpty()) {
                list.add(new FluidDisplay(List.of(ores), List.of(fluid(kind.gas(), fr.piko.chem.ChemicalChamberBlockEntity.GAS_PER_ORE)),
                        List.of(FluidRecipeCategory.one(new ItemStack(ore.dust().get(), kind.multiplier()))), List.of(),
                        Component.translatable("jei.piko.machine_note", kind.energy(),
                                String.format("%.1f", fr.piko.chem.ChemicalChamberBlockEntity.TICKS / 20.0))));
            }
        }
        if (kind == fr.piko.chem.ChemicalChamberBlockEntity.Kind.INJECTOR) {
            list.add(new FluidDisplay(List.of(List.of(new ItemStack(fr.piko.registry.PikoItems.FUSION_CELL.get()))),
                    List.of(fluid(PikoFluid.DEUTERIUM, fr.piko.chem.ChemicalChamberBlockEntity.DEUTERIUM_PER_CELL)),
                    List.of(FluidRecipeCategory.one(new ItemStack(fr.piko.registry.PikoItems.DEUTERIUM_FUSION_CELL.get()))), List.of(),
                    Component.translatable("jei.piko.machine_note", kind.energy(),
                            String.format("%.1f", fr.piko.chem.ChemicalChamberBlockEntity.TICKS / 20.0))));
        }
        return list;
    }

    static List<FluidDisplay> gasPower() {
        List<FluidDisplay> list = new ArrayList<>();
        for (var kind : fr.piko.chem.GasGeneratorBlockEntity.Kind.values()) {
            list.add(new FluidDisplay(List.of(), List.of(fluid(kind.fuel(), kind.perTick() * 20)), List.of(), List.of(),
                    Component.translatable("jei.piko.gas_power.rate", kind.output())));
        }
        return list;
    }

    /** Les distillations (piko:distilling), celles des addons comprises. */
    public static List<FluidDisplay> distilling(RecipeManager recipes) {
        List<FluidDisplay> list = new ArrayList<>();
        List<DistillingRecipe> all = sorted(recipes, ForgeRecipeTypes.DISTILLING.get());
        for (int i = 0; i < all.size(); i++) {
            DistillingRecipe recipe = all.get(i);
            List<ItemStack> items = winning(recipe.input(), all.subList(0, i).stream().map(DistillingRecipe::input).toList());
            if (items.isEmpty()) {
                continue;
            }
            list.add(new FluidDisplay(List.of(items), List.of(new FluidStack(Fluids.WATER, recipe.water())),
                    List.of(), List.of(recipe.result().copy()),
                    Component.translatable("jei.piko.machine_note", DistillerBlockEntity.ENERGY_PER_TICK,
                            String.format("%.1f", DistillerBlockEntity.TICKS / 20.0))));
        }
        return list;
    }
}

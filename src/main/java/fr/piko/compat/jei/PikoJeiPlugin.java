package fr.piko.compat.jei;

import fr.piko.Piko;
import fr.piko.client.screen.PatternEncoderScreen;
import fr.piko.crafting.EngineeringTableMenu;
import fr.piko.machine.ProcessingMachineBlock;
import fr.piko.api.machine.MachineRecipe;
import fr.piko.api.PikoRegistries;
import fr.piko.api.machine.MachineRecipeKind;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoMenus;
import fr.piko.storage.CraftingTerminalMenu;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import fr.piko.tool.ToolStats;
import net.minecraft.world.item.ItemStack;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Affiche les recettes des machines Piko dans JEI (charge uniquement si JEI est installe). */
@JeiPlugin
public class PikoJeiPlugin implements IModPlugin {
    /** Une categorie par entree du registre piko:machine_recipe_kind, a l'identifiant du genre (piko:crushing...). */
    private static Map<MachineRecipeKind, RecipeType<RecipeHolder<MachineRecipe>>> types;

    private static Map<MachineRecipeKind, RecipeType<RecipeHolder<MachineRecipe>>> types() {
        if (types == null) {
            Map<MachineRecipeKind, RecipeType<RecipeHolder<MachineRecipe>>> all = new LinkedHashMap<>();
            for (var entry : fr.piko.registry.RegistryOrder.entries(PikoRegistries.MACHINE_RECIPE_KINDS)) {
                all.put(entry.getValue(), RecipeType.createRecipeHolderType(entry.getKey().location()));
            }
            types = all;
        }
        return types;
    }

    private static IJeiRuntime runtime;

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        // l'image de l'orbe de priere de l'Archonte en vol : pas un objet a montrer
        jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                java.util.List.of(new ItemStack(PikoItems.PRAYER_ORB.get())));
        // les objets dont le monstre n'est pas encore la (la liste est vide pour l'instant)
        var awaiting = fr.piko.registry.StellariaMonsters.AWAITING_THEIR_MONSTER;
        if (!awaiting.isEmpty()) {
            jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                    awaiting.stream().map(item -> new ItemStack(item.get())).toList());
            var hidden = new java.util.HashSet<>(awaiting.stream().map(item -> (net.minecraft.world.item.Item) item.get()).toList());
            var level = net.minecraft.client.Minecraft.getInstance().level;
            if (level != null) {  // sans monde, on saute seulement le masquage des recettes
                var crafting = jeiRuntime.getRecipeManager().createRecipeLookup(RecipeTypes.CRAFTING).includeHidden().get()
                        .filter(holder -> holder.value().getIngredients().stream().anyMatch(ing -> java.util.Arrays.stream(ing.getItems()).anyMatch(stack -> hidden.contains(stack.getItem())))
                                || hidden.contains(holder.value().getResultItem(level.registryAccess()).getItem()))
                        .toList();
                jeiRuntime.getRecipeManager().hideRecipes(RecipeTypes.CRAFTING, crafting);
            }
        }
        // sans Mekanism, les disques chimiques ne font rien : JEI ne les montre pas
        if (!fr.piko.compat.mekanism.MekanismCompat.isLoaded()) {
            jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                    java.util.List.of(new ItemStack(PikoItems.CHEMICAL_DISK_64.get()), new ItemStack(PikoItems.CHEMICAL_DISK_256.get()),
                            new ItemStack(PikoItems.CHEMICAL_DISK_1024.get())));
        }
        // sans Mystical Agriculture, la graine stellaire de fabrication n'a ni recette ni usage
        if (!fr.piko.compat.mystical.MysticalCompat.isLoaded()) {
            jeiRuntime.getIngredientManager().removeIngredientsAtRuntime(mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                    java.util.List.of(new ItemStack(PikoItems.STELLAR_SEED_BASE.get())));
        }
    }

    /** le runtime de JEI, ou null tant qu'il n'est pas pret. */
    static IJeiRuntime runtime() {
        return runtime;
    }

    /** ouvre JEI sur une categorie de recettes a liquides. */
    public static void show(String id) {
        if (runtime != null) {
            runtime.getRecipesGui().showTypes(java.util.List.of(FluidRecipeCategory.type(id)));
        }
    }

    /** ouvre JEI sur les usages d'un objet (touche U). */
    public static void showUses(ItemStack stack) {
        if (runtime != null) {
            runtime.getRecipesGui().show(runtime.getJeiHelpers().getFocusFactory()
                    .createFocus(mezz.jei.api.recipe.RecipeIngredientRole.INPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, stack));
        }
    }

    /** ouvre JEI sur les recettes d'un objet (touche R), dans la categorie {@code type} si elle existe. */
    public static void showRecipes(ResourceLocation type, ItemStack stack) {
        if (runtime == null) {
            return;
        }
        var focus = runtime.getJeiHelpers().getFocusFactory()
                .createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, stack);
        runtime.getJeiHelpers().getRecipeType(type).ifPresentOrElse(recipeType -> showTyped(recipeType, focus),
                () -> runtime.getRecipesGui().show(focus));
    }

    private static <T> void showTyped(RecipeType<T> type, mezz.jei.api.recipe.IFocus<?> focus) {
        var manager = runtime.getRecipeManager();
        var recipes = manager.createRecipeLookup(type).limitFocus(java.util.List.of(focus)).get().toList();
        runtime.getRecipesGui().showRecipes(manager.getRecipeCategory(type), recipes, java.util.List.of(focus));
    }

    @Override
    public ResourceLocation getPluginUid() {
        return Piko.id("jei");
    }

    /** Les blocs de machine (de Piko ou d'addon) qui travaillent ce genre de recette, dans l'ordre du registre des blocs. */
    private static List<ProcessingMachineBlock> machinesFor(MachineRecipeKind kind) {
        List<ProcessingMachineBlock> machines = new ArrayList<>();
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (block instanceof ProcessingMachineBlock machine && machine.kind().recipeKind() == kind) {
                machines.add(machine);
            }
        }
        return machines;
    }

    /** Un outil Piko, ou une piece d'armure stellaire, par niveau dans la liste des ingredients. */
    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        ISubtypeInterpreter<ItemStack> byTier = new ISubtypeInterpreter<>() {
            @Override
            public Object getSubtypeData(ItemStack stack, UidContext context) {
                return ToolStats.tier(stack);
            }

            @Override
            public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
                return ToolStats.tier(stack).id();
            }
        };
        PikoItems.tools().forEach(tool -> registration.registerSubtypeInterpreter(tool.get(), byTier));
        PikoItems.stellarArmor().forEach(piece -> registration.registerSubtypeInterpreter(piece.get(), byTier));
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        types().forEach((kind, type) -> {
            // la premiere machine qui travaille le genre ; sans elle, la page que l'addon decrit, ou le nom du genre
            List<ProcessingMachineBlock> machines = machinesFor(kind);
            ProcessingMachineBlock machine = machines.isEmpty() ? null : machines.get(0);
            CategoryLook look = CategoryLook.of(type.getUid(), kind.page(), machine, machine == null ? 0 : machine.kind().baseTicks());
            registration.addRecipeCategories(new MachineRecipeCategory(type, look, gui));
        });
        registration.addRecipeCategories(new EngineeringRecipeCategory(gui));
        registration.addRecipeCategories(new FluidRecipeCategory("forge_melting", PikoItems.FORGE_CONTROLLER, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("forge_alloying", PikoItems.FORGE_CONTROLLER, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("infusing", PikoItems.INFUSION_ALTAR, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("casting", PikoItems.CASTING_TABLE, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("distilling", PikoItems.DISTILLER, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("electrolysis", PikoItems.ELECTROLYZER, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("injecting", PikoItems.CHEMICAL_INJECTOR, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("dissolving", PikoItems.NEBULA_DISSOLVER, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("gas_power", PikoItems.HYDROGEN_GENERATOR, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("forge_fuel", PikoItems.FORGE_CONTROLLER, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("reactor", PikoItems.REACTOR_CONTROLLER, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("plasma_port", PikoItems.PLASMA_PORT, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("thermal_port", PikoItems.THERMAL_PORT, gui));
        registration.addRecipeCategories(new FluidRecipeCategory("geothermal", PikoItems.GEOTHERMAL_GENERATOR, gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var recipes = level.getRecipeManager();
        types().forEach((kind, type) -> registration.addRecipes(type, recipes.getAllRecipesFor(kind.type())));
        registration.addRecipes(EngineeringRecipeCategory.TYPE, recipes.getAllRecipesFor(fr.piko.registry.PikoRecipeTypes.ENGINEERING.get()));
        registration.addRecipes(FluidRecipeCategory.type("forge_melting"), ForgeDisplays.melting(recipes));
        registration.addRecipes(FluidRecipeCategory.type("forge_alloying"), ForgeDisplays.alloys(recipes));
        registration.addRecipes(FluidRecipeCategory.type("infusing"), ForgeDisplays.altar());
        registration.addRecipes(FluidRecipeCategory.type("casting"), ForgeDisplays.casting(recipes));
        registration.addRecipes(FluidRecipeCategory.type("distilling"), ForgeDisplays.distilling(recipes));
        registration.addRecipes(FluidRecipeCategory.type("electrolysis"), ForgeDisplays.electrolysis());
        registration.addRecipes(FluidRecipeCategory.type("injecting"), ForgeDisplays.chamber(fr.piko.chem.ChemicalChamberBlockEntity.Kind.INJECTOR));
        registration.addRecipes(FluidRecipeCategory.type("dissolving"), ForgeDisplays.chamber(fr.piko.chem.ChemicalChamberBlockEntity.Kind.DISSOLVER));
        registration.addRecipes(FluidRecipeCategory.type("gas_power"), ForgeDisplays.gasPower());
        registration.addRecipes(FluidRecipeCategory.type("forge_fuel"), ForgeDisplays.forgeFuel());
        registration.addRecipes(FluidRecipeCategory.type("reactor"), ForgeDisplays.reactor());
        registration.addRecipes(FluidRecipeCategory.type("plasma_port"), ForgeDisplays.plasmaPort());
        registration.addRecipes(FluidRecipeCategory.type("thermal_port"), ForgeDisplays.thermalPort());
        registration.addRecipes(FluidRecipeCategory.type("geothermal"), ForgeDisplays.geothermal());
        registration.addRecipes(RecipeTypes.ANVIL, ForgeDisplays.anvil(registration.getVanillaRecipeFactory()));
        for (var item : java.util.List.of(PikoItems.STELLAR_PORTAL_CONTROLLER, PikoItems.STELLAR_PORTAL_FRAME, PikoItems.TELEPORTER,
                PikoItems.TELEPORT_CARD, PikoItems.NAVIGATION_CARD, PikoItems.SUMMONING_CRYSTAL, PikoItems.STELLAR_ALTAR,
                PikoItems.SANCTUARY_KEY, PikoItems.SANCTUARY_DOOR, PikoItems.ASTROLABE, PikoItems.STELLAR_SCEPTER, PikoItems.STAR_PRAYER, PikoItems.VOID_LURE,
                PikoItems.VOID_VEIL, PikoItems.STAR_KEY, PikoItems.NOVA_RELIC, PikoItems.AFTERSTRIKE_RELIC, PikoItems.HORIZON_RELIC, PikoItems.VOID_SCALE,
                PikoItems.WHITE_DWARF_ASH, PikoItems.ASH_HOURGLASS, PikoItems.STAR_WINDER,
                PikoItems.ETERNITY_COG, PikoItems.ETERNITY_ANCHOR, PikoItems.CAPTIVE_STAR)) {
            registration.addItemStackInfo(new net.minecraft.world.item.ItemStack(item.get()),
                    net.minecraft.network.chat.Component.translatable("jei.piko.info." + item.getId().getPath()));
        }
        // les deux aliments de biome : le fruit solaire et les lunebaies
        for (var item : java.util.List.of(fr.piko.registry.StellariaBiomeBlocks.SUNFRUIT, fr.piko.registry.StellariaBiomeBlocks.MOONBERRIES)) {
            registration.addItemStackInfo(new net.minecraft.world.item.ItemStack(item.get()),
                    net.minecraft.network.chat.Component.translatable("jei.piko.info." + item.getId().getPath()));
        }
        // le butin du rodeur du neant
        info(registration, fr.piko.registry.StellariaMonsters.SHADOW_SHARD);
        // le butin du spectre de givre (et son projectile) et celui du golem de scorie
        info(registration, fr.piko.registry.StellariaMonsters.FROST_SHARD);
        info(registration, fr.piko.registry.StellariaMonsters.STAR_EMBER);
        // la faune de Stellaria : le lait d'etoile, l'oeuf d'etoile et la tonte du mouton nebuleux (sur chacune des 5 laines qu'elle donne)
        for (var item : java.util.List.of(fr.piko.registry.StellariaCreatures.STAR_MILK_BUCKET, fr.piko.registry.StellariaCreatures.STAR_EGG)) {
            registration.addItemStackInfo(new net.minecraft.world.item.ItemStack(item.get()),
                    net.minecraft.network.chat.Component.translatable("jei.piko.info." + item.getId().getPath()));
        }
        for (var wool : fr.piko.stellaria.entity.NebulaSheep.WOOLS) {
            registration.addItemStackInfo(new net.minecraft.world.item.ItemStack(wool),
                    net.minecraft.network.chat.Component.translatable("jei.piko.info.nebula_wool"));
        }
        // Machines sans recette : ce qu'elles font, avec les valeurs de la config du serveur
        info(registration, PikoItems.PUMP, fr.piko.chem.PumpBlockEntity.RATE, fr.piko.chem.PumpBlockEntity.ENERGY_PER_TICK);
        info(registration, PikoItems.SOLAR_PANEL, ForgeDisplays.config(fr.piko.PikoConfig.SOLAR_FE_PER_TICK));
        info(registration, PikoItems.ADVANCED_SOLAR_PANEL, ForgeDisplays.config(fr.piko.PikoConfig.ADVANCED_SOLAR_FE_PER_TICK));
        info(registration, PikoItems.CHARGER, fr.piko.machine.ChargerBlockEntity.CHARGE_RATE);
        info(registration, PikoItems.WIRELESS_CHARGER, fr.piko.api.text.Grouping.grouped(fr.piko.storage.WirelessChargerBlockEntity.DEFAULT_FE_PER_TICK),
                fr.piko.storage.WirelessChargerBlockEntity.DEFAULT_LOSS_PERCENT);
        info(registration, PikoItems.MODIFICATION_STATION);
        // l'importeur, l'exportateur et la carte de vitesse (suggestion n° 13) : le debit sans carte et avec 8
        int batch = fr.piko.storage.ImporterBlockEntity.BATCH, fluid = fr.piko.storage.ImporterBlockEntity.FLUID_BATCH;
        int cards = fr.piko.storage.TransferSpeed.MAX_CARDS, interval = fr.piko.storage.ImporterBlockEntity.INTERVAL;
        String fluidBase = fr.piko.api.text.Grouping.grouped(fluid);
        String fluidMax = fr.piko.api.text.Grouping.grouped(fr.piko.storage.TransferSpeed.amount(fluid, cards));
        int batchMax = fr.piko.storage.TransferSpeed.amount(batch, cards);
        info(registration, PikoItems.IMPORTER, batch, fluidBase, interval, cards, batchMax, fluidMax, cards);
        info(registration, PikoItems.EXPORTER, batch, fluidBase, interval, cards, batchMax, fr.piko.storage.TransferSpeed.amount(1, cards), fluidMax, cards);
        info(registration, PikoItems.SPEED_UPGRADE, cards, batch, batchMax, fluidBase, fluidMax);
        info(registration, PikoItems.STELLAR_KIBBLE);
        info(registration, PikoItems.WIRELESS_CRAFTING_TERMINAL, fr.piko.storage.WirelessTerminalItem.RANGE,
                fr.piko.storage.WirelessTerminalItem.COST_PER_TICK);
        // la portee des terminaux sans fil (WirelessReach) : le point d'acces, son amplificateur et les deux cartes
        info(registration, PikoItems.WIRELESS_TERMINAL, fr.piko.storage.WirelessTerminalItem.RANGE, fr.piko.storage.WirelessTerminalItem.COST_PER_TICK);
        info(registration, PikoItems.WIRELESS_ACCESS_POINT, fr.piko.storage.WirelessAccessPointBlockEntity.BASE_RANGE,
                fr.piko.storage.WirelessAccessPointBlockEntity.ENERGY_PER_TICK, fr.piko.storage.WirelessAccessPointBlockEntity.AMPLIFIER_RANGE,
                fr.piko.storage.WirelessAccessPointBlockEntity.MAX_AMPLIFIERS);
        info(registration, PikoItems.RANGE_AMPLIFIER, fr.piko.storage.WirelessAccessPointBlockEntity.AMPLIFIER_RANGE,
                fr.piko.storage.WirelessAccessPointBlockEntity.MAX_AMPLIFIERS, fr.piko.storage.WirelessAccessPointBlockEntity.AMPLIFIER_ENERGY_PER_TICK);
        info(registration, PikoItems.INFINITE_RANGE_CARD, fr.piko.storage.WirelessReach.COST_CARD);
        info(registration, PikoItems.INTERDIMENSIONAL_RANGE_CARD, fr.piko.storage.WirelessReach.COST_OTHER_DIMENSION);
        info(registration, PikoItems.CRAFTING_CARD);
        // les trois kits de palier ont la meme aide
        for (var kit : java.util.List.of(PikoItems.ADVANCED_TIER_KIT, PikoItems.ELITE_TIER_KIT, PikoItems.ULTIMATE_TIER_KIT)) {
            registration.addItemStackInfo(new ItemStack(kit.get()), net.minecraft.network.chat.Component.translatable("jei.piko.info.tier_kit"));
        }
        // Graines de Mystical Agriculture (compat/mystical) : ou elles poussent et ce qu'elles donnent ; il montre lui-meme l'autel d'infusion
        if (fr.piko.compat.mystical.MysticalCompat.isLoaded()) {
            info(registration, PikoItems.STELLAR_SEED_BASE);
            for (var crop : fr.piko.compat.mystical.PikoCrops.ALL) {
                var seeds = fr.piko.compat.mystical.MysticalCompat.item(crop.seedsPath());
                if (seeds != net.minecraft.world.item.Items.AIR) {
                    registration.addItemStackInfo(new ItemStack(seeds), net.minecraft.network.chat.Component.translatable(
                            crop.stellar() ? "jei.piko.info.mystical_seeds.stellar" : "jei.piko.info.mystical_seeds", crop.tier(),
                            crop.essences(), crop.count(), crop.result().get().getDescription()));
                }
            }
        }
    }

    private static void info(IRecipeRegistration registration, net.neoforged.neoforge.registries.DeferredItem<?> item, Object... args) {
        registration.addItemStackInfo(new ItemStack(item.get()),
                net.minecraft.network.chat.Component.translatable("jei.piko.info." + item.getId().getPath(), args));
    }

    /** Glisser un objet ou un liquide de la liste de JEI sur une case de l'encodeur. */
    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(PatternEncoderScreen.class, new PatternEncoderGhostHandler());
        // le panneau des extensions d'addon de l'ecran du reacteur, a sa droite : JEI y laisse la place
        registration.addGuiContainerHandler(fr.piko.client.screen.MachineScreen.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<fr.piko.client.screen.MachineScreen>() {
                    @Override
                    public java.util.List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(fr.piko.client.screen.MachineScreen screen) {
                        return screen.reactorPanelArea();
                    }
                });
        // la barre de reglages et le panneau d'experience et d'energie du terminal, a sa gauche : JEI y laisse la place
        registration.addGuiContainerHandler(fr.piko.client.screen.TerminalScreen.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<fr.piko.client.screen.TerminalScreen>() {
                    @Override
                    public java.util.List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(fr.piko.client.screen.TerminalScreen screen) {
                        return screen.extraAreas();
                    }

                    // l'objet ou le liquide sous la souris dans la grille, dessinee sans vraies cases : R (recettes) et U (usages) y marchent
                    @Override
                    public java.util.Optional<? extends mezz.jei.api.runtime.IClickableIngredient<?>> getClickableIngredientUnderMouse(
                            mezz.jei.api.gui.builder.IClickableIngredientFactory factory, fr.piko.client.screen.TerminalScreen screen,
                            double mouseX, double mouseY) {
                        fr.piko.client.screen.TerminalScreen.Hovered hovered = screen.hovered(mouseX, mouseY);
                        if (hovered == null) {
                            return java.util.Optional.empty();
                        }
                        var builder = hovered.ingredient() instanceof net.neoforged.neoforge.fluids.FluidStack fluid
                                ? factory.createBuilder(mezz.jei.api.neoforge.NeoForgeTypes.FLUID_STACK, fluid)
                                : factory.createBuilder((ItemStack) hovered.ingredient());
                        return builder.buildWithArea(hovered.x(), hovered.y(), 16, 16);
                    }
                });
    }

    /**
     * Le « + » de JEI : sur l'encodeur pour toutes les categories de recettes ; sur le terminal de fabrication, qui regarde le reseau ; sur
     * l'etabli d'ingenieur, comme sur l'etabli vanilla (J6). Pas de « + » sur les machines de traitement (J8).
     */
    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addUniversalRecipeTransferHandler(new PatternEncoderTransferHandler(registration.getTransferHelper()));
        addCraftingTerminal(registration, CraftingTerminalMenu.class, PikoMenus.CRAFTING_TERMINAL.get());
        addCraftingTerminal(registration, fr.piko.storage.WirelessCraftingTerminalMenu.class, PikoMenus.WIRELESS_CRAFTING_TERMINAL.get());
        for (RecipeType<?> type : java.util.List.of(EngineeringRecipeCategory.TYPE, RecipeTypes.CRAFTING)) {
            registration.addRecipeTransferHandler(EngineeringTableMenu.class, PikoMenus.ENGINEERING_TABLE.get(), type,
                    EngineeringTableMenu.GRID_START, 9, EngineeringTableMenu.INVENTORY_START, 36);
        }
    }

    /**
     * Les deux « + » d'un terminal de fabrication : recettes d'etabli et d'ingenierie, les deux types que la grille fabrique. JEI cherche un
     * gestionnaire par la classe exacte du menu : chaque classe de terminal de fabrication passe ici.
     */
    private static <C extends CraftingTerminalMenu> void addCraftingTerminal(IRecipeTransferRegistration registration, Class<C> menuClass,
                                                                             MenuType<C> menuType) {
        var helper = registration.getTransferHelper();
        registration.addRecipeTransferHandler(new CraftingTerminalTransferHandler<>(menuClass, menuType, RecipeTypes.CRAFTING, helper),
                RecipeTypes.CRAFTING);
        registration.addRecipeTransferHandler(new CraftingTerminalTransferHandler<>(menuClass, menuType, EngineeringRecipeCategory.TYPE, helper),
                EngineeringRecipeCategory.TYPE);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        types().forEach((kind, type) -> machinesFor(kind).forEach(machine -> registration.addRecipeCatalysts(type, machine)));
        registration.addRecipeCatalysts(RecipeTypes.SMELTING, PikoItems.ELECTRIC_FURNACE);
        registration.addRecipeCatalysts(EngineeringRecipeCategory.TYPE, PikoItems.ENGINEERING_TABLE);
        registration.addRecipeCatalysts(RecipeTypes.CRAFTING, PikoItems.ENGINEERING_TABLE);
        registration.addRecipeCatalysts(RecipeTypes.FUELING, PikoItems.COMBUSTION_GENERATOR);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("forge_melting"), PikoItems.FORGE_CONTROLLER, PikoItems.INDUCTION_HEATER);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("forge_alloying"), PikoItems.FORGE_CONTROLLER);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("infusing"), PikoItems.INFUSION_ALTAR);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("casting"), PikoItems.CASTING_TABLE, PikoItems.FORGE_DRAIN);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("distilling"), PikoItems.DISTILLER);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("electrolysis"), PikoItems.ELECTROLYZER);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("injecting"), PikoItems.CHEMICAL_INJECTOR);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("dissolving"), PikoItems.NEBULA_DISSOLVER);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("gas_power"), PikoItems.HYDROGEN_GENERATOR, PikoItems.STEAM_TURBINE);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("forge_fuel"), PikoItems.FORGE_CONTROLLER, PikoItems.FORGE_DRAIN);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("reactor"), PikoItems.REACTOR_CONTROLLER);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("plasma_port"), PikoItems.PLASMA_PORT, PikoItems.REACTOR_CONTROLLER);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("thermal_port"), PikoItems.THERMAL_PORT, PikoItems.REACTOR_CONTROLLER);
        registration.addRecipeCatalysts(FluidRecipeCategory.type("geothermal"), PikoItems.GEOTHERMAL_GENERATOR);
        registration.addRecipeCatalysts(RecipeTypes.CRAFTING, PikoItems.PATTERN_ENCODER, PikoItems.CRAFTING_PROCESSOR, PikoItems.CRAFTING_TERMINAL,
                PikoItems.WIRELESS_CRAFTING_TERMINAL);
        registration.addRecipeCatalysts(EngineeringRecipeCategory.TYPE, PikoItems.PATTERN_ENCODER, PikoItems.CRAFTING_PROCESSOR,
                PikoItems.CRAFTING_TERMINAL, PikoItems.WIRELESS_CRAFTING_TERMINAL);
    }
}

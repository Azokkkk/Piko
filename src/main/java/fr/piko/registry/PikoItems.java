package fr.piko.registry;

import fr.piko.tool.PikoToolItem;
import fr.piko.tool.ToolKind;
import fr.piko.tool.ToolTier;
import fr.piko.Piko;
import fr.piko.armor.ModuleItem;
import fr.piko.armor.ModuleType;
import fr.piko.armor.NovaArmorItem;
import fr.piko.storage.StorageDiskItem;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Rarity;
import fr.piko.item.UpgradeItem;
import fr.piko.item.WrenchItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PikoItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Piko.MOD_ID);

    // Ressources
    public static final DeferredItem<Item> RAW_STELLARITE = ITEMS.registerSimpleItem("raw_stellarite");
    public static final DeferredItem<Item> STELLARITE_INGOT = ITEMS.registerSimpleItem("stellarite_ingot");
    public static final DeferredItem<Item> NEBULA_CRYSTAL = ITEMS.registerSimpleItem("nebula_crystal");
    public static final DeferredItem<Item> STEEL_INGOT = ITEMS.registerSimpleItem("steel_ingot");
    public static final DeferredItem<Item> STEEL_PLATE = ITEMS.registerSimpleItem("steel_plate");

    // Poudres
    public static final DeferredItem<Item> IRON_DUST = ITEMS.registerSimpleItem("iron_dust");
    public static final DeferredItem<Item> GOLD_DUST = ITEMS.registerSimpleItem("gold_dust");
    public static final DeferredItem<Item> COPPER_DUST = ITEMS.registerSimpleItem("copper_dust");
    public static final DeferredItem<Item> STELLARITE_DUST = ITEMS.registerSimpleItem("stellarite_dust");
    // Orichalque (Nether), astralite (End) et alliages coules a la forge
    public static final DeferredItem<Item> RAW_ORICHALCUM = ITEMS.registerSimpleItem("raw_orichalcum");
    public static final DeferredItem<Item> ORICHALCUM_INGOT = ITEMS.registerSimpleItem("orichalcum_ingot");
    public static final DeferredItem<Item> ORICHALCUM_DUST = ITEMS.registerSimpleItem("orichalcum_dust");
    public static final DeferredItem<Item> ASTRALITE_SHARD = ITEMS.registerSimpleItem("astralite_shard");
    public static final DeferredItem<Item> NEBULA_DUST = ITEMS.registerSimpleItem("nebula_dust");
    public static final DeferredItem<Item> STELLAR_STEEL_INGOT = ITEMS.registerSimpleItem("stellar_steel_ingot");
    public static final DeferredItem<Item> NEBULITE_INGOT = ITEMS.registerSimpleItem("nebulite_ingot");
    public static final DeferredItem<Item> ASTRALIUM_INGOT = ITEMS.registerSimpleItem("astralium_ingot", new Item.Properties().fireResistant());
    // Forge : materiaux, circuit, moules
    public static final DeferredItem<Item> REFRACTORY_DUST = ITEMS.registerSimpleItem("refractory_dust");
    public static final DeferredItem<Item> REFRACTORY_BRICK = ITEMS.registerSimpleItem("refractory_brick");
    public static final DeferredItem<Item> THERMAL_CIRCUIT = ITEMS.registerSimpleItem("thermal_circuit");
    // Outils Piko (le niveau est un composant : un seul objet par sorte d'outil)
    public static final DeferredItem<PikoToolItem> PICKAXE = ITEMS.register("pickaxe", () -> new PikoToolItem(ToolKind.PICKAXE));
    public static final DeferredItem<PikoToolItem> AXE = ITEMS.register("axe", () -> new PikoToolItem(ToolKind.AXE));
    public static final DeferredItem<PikoToolItem> SHOVEL = ITEMS.register("shovel", () -> new PikoToolItem(ToolKind.SHOVEL));
    public static final DeferredItem<PikoToolItem> SWORD = ITEMS.register("sword", () -> new PikoToolItem(ToolKind.SWORD));
    public static final DeferredItem<PikoToolItem> HAMMER = ITEMS.register("hammer", () -> new PikoToolItem(ToolKind.HAMMER));
    public static final DeferredItem<PikoToolItem> EXCAVATOR = ITEMS.register("excavator", () -> new PikoToolItem(ToolKind.EXCAVATOR));

    public static java.util.List<DeferredItem<PikoToolItem>> tools() {
        return java.util.List.of(PICKAXE, AXE, SHOVEL, SWORD, HAMMER, EXCAVATOR);
    }

    // Armure stellaire (le palier est un composant, comme les outils)
    public static final DeferredItem<fr.piko.armor.StellarArmorItem> STELLAR_HELMET = ITEMS.register("stellar_helmet",
            () -> new fr.piko.armor.StellarArmorItem(ArmorItem.Type.HELMET));
    public static final DeferredItem<fr.piko.armor.StellarArmorItem> STELLAR_CHESTPLATE = ITEMS.register("stellar_chestplate",
            () -> new fr.piko.armor.StellarArmorItem(ArmorItem.Type.CHESTPLATE));
    public static final DeferredItem<fr.piko.armor.StellarArmorItem> STELLAR_LEGGINGS = ITEMS.register("stellar_leggings",
            () -> new fr.piko.armor.StellarArmorItem(ArmorItem.Type.LEGGINGS));
    public static final DeferredItem<fr.piko.armor.StellarArmorItem> STELLAR_BOOTS = ITEMS.register("stellar_boots",
            () -> new fr.piko.armor.StellarArmorItem(ArmorItem.Type.BOOTS));

    public static java.util.List<DeferredItem<fr.piko.armor.StellarArmorItem>> stellarArmor() {
        return java.util.List.of(STELLAR_HELMET, STELLAR_CHESTPLATE, STELLAR_LEGGINGS, STELLAR_BOOTS);
    }

    public static final DeferredItem<fr.piko.storage.WirelessTerminalItem> WIRELESS_TERMINAL = ITEMS.register("wireless_terminal",
            () -> new fr.piko.storage.WirelessTerminalItem(new Item.Properties()));
    /** Le terminal de fabrication sans fil : un terminal sans fil ameliore, dont la grille 3 x 3 reste rangee dans l'objet. */
    public static final DeferredItem<fr.piko.storage.WirelessCraftingTerminalItem> WIRELESS_CRAFTING_TERMINAL = ITEMS.register(
            "wireless_crafting_terminal", () -> new fr.piko.storage.WirelessCraftingTerminalItem(new Item.Properties()));
    public static final DeferredItem<fr.piko.filter.PikoFilterItem> PIPE_FILTER = ITEMS.register("pipe_filter",
            () -> new fr.piko.filter.PikoFilterItem(new Item.Properties()));
    public static final DeferredItem<Item> BLANK_PATTERN = ITEMS.registerSimpleItem("blank_pattern");
    public static final DeferredItem<fr.piko.storage.CraftingPatternItem> CRAFTING_PATTERN = ITEMS.register("crafting_pattern",
            () -> new fr.piko.storage.CraftingPatternItem(new Item.Properties()));
    public static final DeferredItem<fr.piko.storage.ProcessingPatternItem> PROCESSING_PATTERN = ITEMS.register("processing_pattern",
            () -> new fr.piko.storage.ProcessingPatternItem(new Item.Properties()));
    public static final DeferredItem<Item> INGOT_MOLD = ITEMS.registerSimpleItem("ingot_mold", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BLOCK_MOLD = ITEMS.registerSimpleItem("block_mold", new Item.Properties().stacksTo(1));

    // Composants
    public static final DeferredItem<Item> BASIC_CIRCUIT = ITEMS.registerSimpleItem("basic_circuit");
    public static final DeferredItem<Item> ADVANCED_CIRCUIT = ITEMS.registerSimpleItem("advanced_circuit");
    public static final DeferredItem<Item> ELITE_CIRCUIT = ITEMS.registerSimpleItem("elite_circuit");
    public static final DeferredItem<Item> COPPER_COIL = ITEMS.registerSimpleItem("copper_coil");
    public static final DeferredItem<Item> ENERGY_CELL = ITEMS.registerSimpleItem("energy_cell");

    // Blocs
    public static final DeferredItem<BlockItem> STELLARITE_ORE = ITEMS.registerSimpleBlockItem(PikoBlocks.STELLARITE_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_STELLARITE_ORE = ITEMS.registerSimpleBlockItem(PikoBlocks.DEEPSLATE_STELLARITE_ORE);
    public static final DeferredItem<BlockItem> NEBULA_ORE = ITEMS.registerSimpleBlockItem(PikoBlocks.NEBULA_ORE);
    public static final DeferredItem<BlockItem> ORICHALCUM_ORE = ITEMS.registerSimpleBlockItem(PikoBlocks.ORICHALCUM_ORE);
    public static final DeferredItem<BlockItem> ASTRALITE_ORE = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRALITE_ORE);
    public static final DeferredItem<BlockItem> ORICHALCUM_BLOCK = ITEMS.registerSimpleBlockItem(PikoBlocks.ORICHALCUM_BLOCK);
    public static final DeferredItem<BlockItem> ASTRALITE_BLOCK = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRALITE_BLOCK);
    public static final DeferredItem<BlockItem> STELLARITE_BLOCK = ITEMS.registerSimpleBlockItem(PikoBlocks.STELLARITE_BLOCK);
    public static final DeferredItem<BlockItem> STEEL_BLOCK = ITEMS.registerSimpleBlockItem(PikoBlocks.STEEL_BLOCK);

    public static final DeferredItem<Item> MACHINE_FRAME = ITEMS.registerSimpleItem("machine_frame");
    public static final DeferredItem<Item> COSMIC_ALLOY = ITEMS.registerSimpleItem("cosmic_alloy", new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC));

    // Outils et ameliorations
    public static final DeferredItem<WrenchItem> WRENCH = ITEMS.register("wrench", () -> new WrenchItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<fr.piko.item.AnalyzerItem> ANALYZER = ITEMS.register("analyzer", () -> new fr.piko.item.AnalyzerItem(new Item.Properties()));
    public static final DeferredItem<fr.piko.codex.CodexItem> CODEX = ITEMS.register("codex",
            () -> new fr.piko.codex.CodexItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<fr.piko.item.PortableBatteryItem> BASIC_PORTABLE_BATTERY = ITEMS.register("basic_portable_battery",
            () -> new fr.piko.item.PortableBatteryItem(fr.piko.item.PortableBatteryItem.Tier.BASIC, new Item.Properties()));
    public static final DeferredItem<fr.piko.item.PortableBatteryItem> ADVANCED_PORTABLE_BATTERY = ITEMS.register("advanced_portable_battery",
            () -> new fr.piko.item.PortableBatteryItem(fr.piko.item.PortableBatteryItem.Tier.ADVANCED, new Item.Properties()));
    public static final DeferredItem<fr.piko.item.PortableBatteryItem> COSMIC_PORTABLE_BATTERY = ITEMS.register("cosmic_portable_battery",
            () -> new fr.piko.item.PortableBatteryItem(fr.piko.item.PortableBatteryItem.Tier.COSMIC, new Item.Properties()));
    public static final DeferredItem<UpgradeItem> SPEED_UPGRADE = ITEMS.register("speed_upgrade",
            () -> new UpgradeItem(fr.piko.machine.PikoUpgradeTypes.SPEED, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<UpgradeItem> EFFICIENCY_UPGRADE = ITEMS.register("efficiency_upgrade",
            () -> new UpgradeItem(fr.piko.machine.PikoUpgradeTypes.EFFICIENCY, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<UpgradeItem> EJECT_UPGRADE = ITEMS.register("eject_upgrade",
            () -> new UpgradeItem(fr.piko.machine.PikoUpgradeTypes.EJECT, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<UpgradeItem> CAPACITY_UPGRADE = ITEMS.register("capacity_upgrade",
            () -> new UpgradeItem(fr.piko.machine.PikoUpgradeTypes.CAPACITY, new Item.Properties().stacksTo(16)));
    // Kits de palier des machines a une entree : avance, elite, ultime
    public static final DeferredItem<fr.piko.item.MachineTierKitItem> ADVANCED_TIER_KIT = ITEMS.register("advanced_tier_kit",
            () -> new fr.piko.item.MachineTierKitItem(fr.piko.api.machine.MachineTier.ADVANCED, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<fr.piko.item.MachineTierKitItem> ELITE_TIER_KIT = ITEMS.register("elite_tier_kit",
            () -> new fr.piko.item.MachineTierKitItem(fr.piko.api.machine.MachineTier.ELITE, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<fr.piko.item.MachineTierKitItem> ULTIMATE_TIER_KIT = ITEMS.register("ultimate_tier_kit",
            () -> new fr.piko.item.MachineTierKitItem(fr.piko.api.machine.MachineTier.ULTIMATE, new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));

    // Energie
    public static final DeferredItem<BlockItem> COMBUSTION_GENERATOR = ITEMS.registerSimpleBlockItem(PikoBlocks.COMBUSTION_GENERATOR);
    public static final DeferredItem<BlockItem> SOLAR_PANEL = ITEMS.registerSimpleBlockItem(PikoBlocks.SOLAR_PANEL);
    public static final DeferredItem<BlockItem> ADVANCED_SOLAR_PANEL = ITEMS.registerSimpleBlockItem(PikoBlocks.ADVANCED_SOLAR_PANEL);
    public static final DeferredItem<BlockItem> GEOTHERMAL_GENERATOR = ITEMS.registerSimpleBlockItem(PikoBlocks.GEOTHERMAL_GENERATOR);
    public static final DeferredItem<BlockItem> COPPER_CABLE = ITEMS.registerSimpleBlockItem(PikoBlocks.COPPER_CABLE);
    public static final DeferredItem<BlockItem> STEEL_CABLE = ITEMS.registerSimpleBlockItem(PikoBlocks.STEEL_CABLE);
    public static final DeferredItem<BlockItem> COSMIC_CABLE = ITEMS.registerSimpleBlockItem(PikoBlocks.COSMIC_CABLE);
    public static final DeferredItem<BlockItem> STELLAR_CABLE = ITEMS.registerSimpleBlockItem(PikoBlocks.STELLAR_CABLE);
    // Non empilables : l'energie d'un objet batterie est stockee par pile
    public static final DeferredItem<BlockItem> BASIC_BATTERY = ITEMS.registerSimpleBlockItem(PikoBlocks.BASIC_BATTERY, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> ADVANCED_BATTERY = ITEMS.registerSimpleBlockItem(PikoBlocks.ADVANCED_BATTERY, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> COSMIC_BATTERY = ITEMS.registerSimpleBlockItem(PikoBlocks.COSMIC_BATTERY, new Item.Properties().stacksTo(1));

    // Machines
    public static final DeferredItem<BlockItem> CRUSHER = ITEMS.registerSimpleBlockItem(PikoBlocks.CRUSHER);
    public static final DeferredItem<BlockItem> PURIFIER = ITEMS.registerSimpleBlockItem(PikoBlocks.PURIFIER);
    public static final DeferredItem<BlockItem> ELECTRIC_FURNACE = ITEMS.registerSimpleBlockItem(PikoBlocks.ELECTRIC_FURNACE);
    public static final DeferredItem<BlockItem> ALLOY_SMELTER = ITEMS.registerSimpleBlockItem(PikoBlocks.ALLOY_SMELTER);
    public static final DeferredItem<BlockItem> ELECTRIC_PRESS = ITEMS.registerSimpleBlockItem(PikoBlocks.ELECTRIC_PRESS);
    public static final DeferredItem<BlockItem> CIRCUIT_ASSEMBLER = ITEMS.registerSimpleBlockItem(PikoBlocks.CIRCUIT_ASSEMBLER);
    public static final DeferredItem<BlockItem> TRANSMUTER = ITEMS.registerSimpleBlockItem(PikoBlocks.TRANSMUTER);
    public static final DeferredItem<BlockItem> ENGINEERING_TABLE = ITEMS.registerSimpleBlockItem(PikoBlocks.ENGINEERING_TABLE);
    public static final DeferredItem<BlockItem> FORGE_BRICKS = ITEMS.registerSimpleBlockItem(PikoBlocks.FORGE_BRICKS);
    public static final DeferredItem<BlockItem> FORGE_GLASS = ITEMS.registerSimpleBlockItem(PikoBlocks.FORGE_GLASS);
    public static final DeferredItem<BlockItem> FORGE_CONTROLLER = ITEMS.registerSimpleBlockItem(PikoBlocks.FORGE_CONTROLLER);
    public static final DeferredItem<BlockItem> FORGE_DRAIN = ITEMS.registerSimpleBlockItem(PikoBlocks.FORGE_DRAIN);
    public static final DeferredItem<BlockItem> INDUCTION_HEATER = ITEMS.registerSimpleBlockItem(PikoBlocks.INDUCTION_HEATER);
    public static final DeferredItem<BlockItem> INFUSION_ALTAR = ITEMS.registerSimpleBlockItem(PikoBlocks.INFUSION_ALTAR);
    public static final DeferredItem<BlockItem> CASTING_TABLE = ITEMS.registerSimpleBlockItem(PikoBlocks.CASTING_TABLE);
    public static final DeferredItem<BlockItem> CHARGER = ITEMS.registerSimpleBlockItem(PikoBlocks.CHARGER);

    // Armure Nova
    public static final DeferredItem<Item> STELLAR_CORE = ITEMS.registerSimpleItem("stellar_core", new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Item> COSMIC_CIRCUIT = ITEMS.registerSimpleItem("cosmic_circuit", new Item.Properties().rarity(Rarity.EPIC));
    // Graine de base des graines rares de Mystical Agriculture (l'astralium), au centre de l'autel d'infusion : compat/mystical. Toujours
    // enregistree, pour que les mondes et les inventaires ne dependent pas de Mystical Agriculture ; cachee et sans recette sans lui.
    public static final DeferredItem<Item> STELLAR_SEED_BASE = ITEMS.registerSimpleItem("stellar_seed_base", new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<NovaArmorItem> NOVA_HELMET = ITEMS.register("nova_helmet",
            () -> new NovaArmorItem(ArmorItem.Type.HELMET, new Item.Properties()));
    public static final DeferredItem<NovaArmorItem> NOVA_CHESTPLATE = ITEMS.register("nova_chestplate",
            () -> new NovaArmorItem(ArmorItem.Type.CHESTPLATE, new Item.Properties()));
    public static final DeferredItem<NovaArmorItem> NOVA_LEGGINGS = ITEMS.register("nova_leggings",
            () -> new NovaArmorItem(ArmorItem.Type.LEGGINGS, new Item.Properties()));
    public static final DeferredItem<NovaArmorItem> NOVA_BOOTS = ITEMS.register("nova_boots",
            () -> new NovaArmorItem(ArmorItem.Type.BOOTS, new Item.Properties()));
    public static final DeferredItem<BlockItem> MODIFICATION_STATION = ITEMS.registerSimpleBlockItem(PikoBlocks.MODIFICATION_STATION);
    public static final DeferredItem<ModuleItem> BLANK_MODULE = ITEMS.register("blank_module",
            () -> new ModuleItem(null, new Item.Properties()));
    // Stockage informatique
    public static final DeferredItem<BlockItem> STORAGE_CONTROLLER = ITEMS.registerSimpleBlockItem(PikoBlocks.STORAGE_CONTROLLER);
    public static final DeferredItem<BlockItem> DISK_DRIVE = ITEMS.registerSimpleBlockItem(PikoBlocks.DISK_DRIVE);
    public static final DeferredItem<BlockItem> TERMINAL = ITEMS.registerSimpleBlockItem(PikoBlocks.TERMINAL);
    public static final DeferredItem<BlockItem> CRAFTING_TERMINAL = ITEMS.registerSimpleBlockItem(PikoBlocks.CRAFTING_TERMINAL);
    public static final DeferredItem<BlockItem> CRAFTING_PROCESSOR = ITEMS.registerSimpleBlockItem(PikoBlocks.CRAFTING_PROCESSOR);
    public static final DeferredItem<BlockItem> PATTERN_ENCODER = ITEMS.registerSimpleBlockItem(PikoBlocks.PATTERN_ENCODER);
    public static final DeferredItem<BlockItem> PATTERN_PROVIDER = ITEMS.registerSimpleBlockItem(PikoBlocks.PATTERN_PROVIDER);
    public static final DeferredItem<BlockItem> PATTERN_ACCESS_TERMINAL = ITEMS.registerSimpleBlockItem(PikoBlocks.PATTERN_ACCESS_TERMINAL);
    public static final DeferredItem<BlockItem> CRAFTING_CORE = ITEMS.registerSimpleBlockItem(PikoBlocks.CRAFTING_CORE);
    public static final DeferredItem<BlockItem> CRAFTING_STORAGE_1K = ITEMS.registerSimpleBlockItem(PikoBlocks.CRAFTING_STORAGE_1K);
    public static final DeferredItem<BlockItem> CRAFTING_STORAGE_4K = ITEMS.registerSimpleBlockItem(PikoBlocks.CRAFTING_STORAGE_4K);
    public static final DeferredItem<BlockItem> CRAFTING_STORAGE_16K = ITEMS.registerSimpleBlockItem(PikoBlocks.CRAFTING_STORAGE_16K);
    public static final DeferredItem<BlockItem> CRAFTING_STORAGE_64K = ITEMS.registerSimpleBlockItem(PikoBlocks.CRAFTING_STORAGE_64K);
    public static final DeferredItem<BlockItem> CRAFTING_COPROCESSOR = ITEMS.registerSimpleBlockItem(PikoBlocks.CRAFTING_COPROCESSOR);
    public static final DeferredItem<BlockItem> CRAFTING_MONITOR = ITEMS.registerSimpleBlockItem(PikoBlocks.CRAFTING_MONITOR);
    public static final DeferredItem<BlockItem> MOLECULAR_ASSEMBLER = ITEMS.registerSimpleBlockItem(PikoBlocks.MOLECULAR_ASSEMBLER);
    public static final DeferredItem<BlockItem> STOCK_KEEPER = ITEMS.registerSimpleBlockItem(PikoBlocks.STOCK_KEEPER);
    public static final DeferredItem<fr.piko.item.CraftingCardItem> CRAFTING_CARD = ITEMS.register("crafting_card",
            () -> new fr.piko.item.CraftingCardItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<BlockItem> DATA_CABLE = ITEMS.registerSimpleBlockItem(PikoBlocks.DATA_CABLE);
    public static final DeferredItem<BlockItem> COPPER_ITEM_PIPE = ITEMS.registerSimpleBlockItem(PikoBlocks.COPPER_ITEM_PIPE);
    public static final DeferredItem<BlockItem> STEEL_ITEM_PIPE = ITEMS.registerSimpleBlockItem(PikoBlocks.STEEL_ITEM_PIPE);
    public static final DeferredItem<BlockItem> COSMIC_ITEM_PIPE = ITEMS.registerSimpleBlockItem(PikoBlocks.COSMIC_ITEM_PIPE);
    public static final DeferredItem<BlockItem> COPPER_FLUID_PIPE = ITEMS.registerSimpleBlockItem(PikoBlocks.COPPER_FLUID_PIPE);
    public static final DeferredItem<BlockItem> STEEL_FLUID_PIPE = ITEMS.registerSimpleBlockItem(PikoBlocks.STEEL_FLUID_PIPE);
    public static final DeferredItem<BlockItem> COSMIC_FLUID_PIPE = ITEMS.registerSimpleBlockItem(PikoBlocks.COSMIC_FLUID_PIPE);
    public static final DeferredItem<BlockItem> TANK = ITEMS.registerSimpleBlockItem(PikoBlocks.TANK, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> COPPER_GAS_PIPE = ITEMS.registerSimpleBlockItem(PikoBlocks.COPPER_GAS_PIPE);
    public static final DeferredItem<BlockItem> STEEL_GAS_PIPE = ITEMS.registerSimpleBlockItem(PikoBlocks.STEEL_GAS_PIPE);
    public static final DeferredItem<BlockItem> COSMIC_GAS_PIPE = ITEMS.registerSimpleBlockItem(PikoBlocks.COSMIC_GAS_PIPE);
    public static final DeferredItem<BlockItem> GAS_TANK = ITEMS.registerSimpleBlockItem(PikoBlocks.GAS_TANK, new Item.Properties().stacksTo(1));
    public static final DeferredItem<BlockItem> PUMP = ITEMS.registerSimpleBlockItem(PikoBlocks.PUMP);
    public static final DeferredItem<BlockItem> ELECTROLYZER = ITEMS.registerSimpleBlockItem(PikoBlocks.ELECTROLYZER);
    public static final DeferredItem<BlockItem> HYDROGEN_GENERATOR = ITEMS.registerSimpleBlockItem(PikoBlocks.HYDROGEN_GENERATOR);
    public static final DeferredItem<BlockItem> STEAM_TURBINE = ITEMS.registerSimpleBlockItem(PikoBlocks.STEAM_TURBINE);
    public static final DeferredItem<BlockItem> CHEMICAL_INJECTOR = ITEMS.registerSimpleBlockItem(PikoBlocks.CHEMICAL_INJECTOR);
    public static final DeferredItem<BlockItem> NEBULA_DISSOLVER = ITEMS.registerSimpleBlockItem(PikoBlocks.NEBULA_DISSOLVER);
    public static final DeferredItem<BlockItem> THERMAL_PORT = ITEMS.registerSimpleBlockItem(PikoBlocks.THERMAL_PORT);
    public static final DeferredItem<BlockItem> IMPORTER = ITEMS.registerSimpleBlockItem(PikoBlocks.IMPORTER);
    public static final DeferredItem<BlockItem> EXPORTER = ITEMS.registerSimpleBlockItem(PikoBlocks.EXPORTER);
    public static final DeferredItem<BlockItem> INVENTORY_INTERFACE = ITEMS.registerSimpleBlockItem(PikoBlocks.INVENTORY_INTERFACE);
    public static final DeferredItem<StorageDiskItem> DISK_1K = disk("data_disk_1k", 1_024);
    public static final DeferredItem<StorageDiskItem> DISK_4K = disk("data_disk_4k", 4_096);
    public static final DeferredItem<StorageDiskItem> DISK_16K = disk("data_disk_16k", 16_384);
    public static final DeferredItem<StorageDiskItem> DISK_64K = disk("data_disk_64k", 65_536);
    public static final DeferredItem<fr.piko.storage.FluidDiskItem> FLUID_DISK_64 = ITEMS.register("fluid_disk_64",
            () -> new fr.piko.storage.FluidDiskItem(64_000, new Item.Properties()));
    public static final DeferredItem<fr.piko.storage.FluidDiskItem> FLUID_DISK_256 = ITEMS.register("fluid_disk_256",
            () -> new fr.piko.storage.FluidDiskItem(256_000, new Item.Properties()));
    public static final DeferredItem<fr.piko.storage.FluidDiskItem> FLUID_DISK_1024 = ITEMS.register("fluid_disk_1024",
            () -> new fr.piko.storage.FluidDiskItem(1_024_000, new Item.Properties().rarity(Rarity.RARE)));
    /** Disque massif : un seul objet, sans limite de quantite. */
    public static final DeferredItem<fr.piko.storage.BulkDiskItem> BULK_DISK = ITEMS.register("bulk_disk",
            () -> new fr.piko.storage.BulkDiskItem(new Item.Properties().rarity(Rarity.EPIC)));

    /** Disques d'experience : des points d'XP, rendus et repris au terminal. */
    public static final DeferredItem<fr.piko.storage.ExperienceDiskItem> EXPERIENCE_DISK_100K = experienceDisk("experience_disk_100k", 100_000,
            Rarity.COMMON);
    public static final DeferredItem<fr.piko.storage.ExperienceDiskItem> EXPERIENCE_DISK_1M = experienceDisk("experience_disk_1m", 1_000_000,
            Rarity.UNCOMMON);
    public static final DeferredItem<fr.piko.storage.ExperienceDiskItem> EXPERIENCE_DISK_10M = experienceDisk("experience_disk_10m", 10_000_000,
            Rarity.RARE);
    /** Disques d'energie : des FE, que l'acces d'energie, l'ordinateur central et les coeurs de fabrication utilisent. */
    public static final DeferredItem<fr.piko.storage.EnergyDiskItem> ENERGY_DISK_4M = energyDisk("energy_disk_4m", 4_000_000L, Rarity.COMMON);
    public static final DeferredItem<fr.piko.storage.EnergyDiskItem> ENERGY_DISK_32M = energyDisk("energy_disk_32m", 32_000_000L, Rarity.UNCOMMON);
    public static final DeferredItem<fr.piko.storage.EnergyDiskItem> ENERGY_DISK_256M = energyDisk("energy_disk_256m", 256_000_000L, Rarity.RARE);
    public static final DeferredItem<fr.piko.storage.EnergyDiskItem> ENERGY_DISK_2048M = energyDisk("energy_disk_2048m", 2_048_000_000L,
            Rarity.EPIC);
    public static final DeferredItem<BlockItem> ENERGY_ACCESS = ITEMS.registerSimpleBlockItem(PikoBlocks.ENERGY_ACCESS);
    public static final DeferredItem<BlockItem> WIRELESS_CHARGER = ITEMS.registerSimpleBlockItem(PikoBlocks.WIRELESS_CHARGER);
    public static final DeferredItem<BlockItem> WIRELESS_ACCESS_POINT = ITEMS.registerSimpleBlockItem(PikoBlocks.WIRELESS_ACCESS_POINT);
    /** Amplificateur de portee : un point d'acces sans fil en prend jusqu'a 4, chacun pour 64 blocs de plus. */
    public static final DeferredItem<fr.piko.storage.RangeAmplifierItem> RANGE_AMPLIFIER = ITEMS.register("range_amplifier",
            () -> new fr.piko.storage.RangeAmplifierItem(new Item.Properties().stacksTo(16)));
    /** Cartes de portee, posees dans un terminal sans fil par une recette : toute la dimension, puis toutes les dimensions. */
    public static final DeferredItem<fr.piko.storage.RangeCardItem> INFINITE_RANGE_CARD = ITEMS.register("infinite_range_card",
            () -> new fr.piko.storage.RangeCardItem(fr.piko.storage.WirelessReach.CARD_DIMENSION,
                    new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredItem<fr.piko.storage.RangeCardItem> INTERDIMENSIONAL_RANGE_CARD = ITEMS.register("interdimensional_range_card",
            () -> new fr.piko.storage.RangeCardItem(fr.piko.storage.WirelessReach.CARD_ALL,
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    /** Disques chimiques : les produits de Mekanism. Enregistres meme sans lui (inactifs, caches de JEI et du menu creatif). */
    public static final DeferredItem<fr.piko.storage.ChemicalDiskItem> CHEMICAL_DISK_64 = ITEMS.register("chemical_disk_64",
            () -> new fr.piko.storage.ChemicalDiskItem(64_000, new Item.Properties()));
    public static final DeferredItem<fr.piko.storage.ChemicalDiskItem> CHEMICAL_DISK_256 = ITEMS.register("chemical_disk_256",
            () -> new fr.piko.storage.ChemicalDiskItem(256_000, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<fr.piko.storage.ChemicalDiskItem> CHEMICAL_DISK_1024 = ITEMS.register("chemical_disk_1024",
            () -> new fr.piko.storage.ChemicalDiskItem(1_024_000, new Item.Properties().rarity(Rarity.RARE)));

    private static DeferredItem<fr.piko.storage.ExperienceDiskItem> experienceDisk(String name, long capacity, Rarity rarity) {
        return ITEMS.register(name, () -> new fr.piko.storage.ExperienceDiskItem(capacity, new Item.Properties().rarity(rarity)));
    }

    private static DeferredItem<fr.piko.storage.EnergyDiskItem> energyDisk(String name, long capacity, Rarity rarity) {
        return ITEMS.register(name, () -> new fr.piko.storage.EnergyDiskItem(capacity, new Item.Properties().rarity(rarity)));
    }

    private static DeferredItem<StorageDiskItem> disk(String name, int capacity) {
        return ITEMS.register(name, () -> new StorageDiskItem(capacity, new Item.Properties()));
    }

    // Reacteur Stellaire
    public static final DeferredItem<BlockItem> REACTOR_CASING = ITEMS.registerSimpleBlockItem(PikoBlocks.REACTOR_CASING);
    public static final DeferredItem<BlockItem> REACTOR_GLASS = ITEMS.registerSimpleBlockItem(PikoBlocks.REACTOR_GLASS);
    public static final DeferredItem<BlockItem> REACTOR_CONTROLLER = ITEMS.registerSimpleBlockItem(PikoBlocks.REACTOR_CONTROLLER);
    public static final DeferredItem<BlockItem> REACTOR_PORT = ITEMS.registerSimpleBlockItem(PikoBlocks.REACTOR_PORT);
    public static final DeferredItem<BlockItem> PLASMA_PORT = ITEMS.registerSimpleBlockItem(PikoBlocks.PLASMA_PORT);
    public static final DeferredItem<BlockItem> DISTILLER = ITEMS.registerSimpleBlockItem(PikoBlocks.DISTILLER);
    public static final DeferredItem<Item> FUSION_CELL = ITEMS.registerSimpleItem("fusion_cell", new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<Item> DEUTERIUM_FUSION_CELL = ITEMS.registerSimpleItem("deuterium_fusion_cell",
            new Item.Properties().rarity(Rarity.EPIC));

    // Stellaria
    public static final DeferredItem<BlockItem> ASTRAL_STONE = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRAL_STONE);
    public static final DeferredItem<BlockItem> ASTRAL_BRICKS = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRAL_BRICKS);
    public static final DeferredItem<BlockItem> STELLAR_GRASS = ITEMS.registerSimpleBlockItem(PikoBlocks.STELLAR_GRASS);
    public static final DeferredItem<BlockItem> STARWOOD_LOG = ITEMS.registerSimpleBlockItem(PikoBlocks.STARWOOD_LOG);
    public static final DeferredItem<BlockItem> STARWOOD_PLANKS = ITEMS.registerSimpleBlockItem(PikoBlocks.STARWOOD_PLANKS);
    public static final DeferredItem<BlockItem> AURORA_LEAVES = ITEMS.registerSimpleBlockItem(PikoBlocks.AURORA_LEAVES);
    public static final DeferredItem<BlockItem> STARWOOD_SAPLING = ITEMS.registerSimpleBlockItem(PikoBlocks.STARWOOD_SAPLING);
    public static final DeferredItem<BlockItem> COMET_FLOWER = ITEMS.registerSimpleBlockItem(PikoBlocks.COMET_FLOWER);
    public static final DeferredItem<BlockItem> SKY_CRYSTAL = ITEMS.registerSimpleBlockItem(PikoBlocks.SKY_CRYSTAL);
    public static final DeferredItem<BlockItem> CELESTIUM_ORE = ITEMS.registerSimpleBlockItem(PikoBlocks.CELESTIUM_ORE);
    public static final DeferredItem<BlockItem> CELESTIUM_BLOCK = ITEMS.registerSimpleBlockItem(PikoBlocks.CELESTIUM_BLOCK);
    public static final DeferredItem<BlockItem> STELLAR_ALTAR = ITEMS.registerSimpleBlockItem(PikoBlocks.STELLAR_ALTAR,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> VOID_ALTAR = ITEMS.registerSimpleBlockItem(PikoBlocks.VOID_ALTAR,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> ABYSS_PEDESTAL = ITEMS.registerSimpleBlockItem(PikoBlocks.ABYSS_PEDESTAL,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> CROWN_PILLAR = ITEMS.registerSimpleBlockItem(PikoBlocks.CROWN_PILLAR,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> CROWN_SOCLE = ITEMS.registerSimpleBlockItem(PikoBlocks.CROWN_SOCLE,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> HOUR_MARK = ITEMS.registerSimpleBlockItem(PikoBlocks.HOUR_MARK,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> HOURGLASS_SOCKET = ITEMS.registerSimpleBlockItem(PikoBlocks.HOURGLASS_SOCKET,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> DIAL_SOCLE = ITEMS.registerSimpleBlockItem(PikoBlocks.DIAL_SOCLE,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> HORIZON_STONE = ITEMS.registerSimpleBlockItem(PikoBlocks.HORIZON_STONE,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> ANCHOR_PYLON = ITEMS.registerSimpleBlockItem(PikoBlocks.ANCHOR_PYLON,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> WELL_ALTAR = ITEMS.registerSimpleBlockItem(PikoBlocks.WELL_ALTAR,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> GUARDIAN_TROPHY = ITEMS.registerSimpleBlockItem(PikoBlocks.GUARDIAN_TROPHY,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> STELLAR_PORTAL_FRAME = ITEMS.registerSimpleBlockItem(PikoBlocks.STELLAR_PORTAL_FRAME);
    public static final DeferredItem<BlockItem> STELLAR_PORTAL_CONTROLLER = ITEMS.registerSimpleBlockItem(PikoBlocks.STELLAR_PORTAL_CONTROLLER,
            new Item.Properties().rarity(Rarity.RARE));
    public static final DeferredItem<BlockItem> TELEPORTER = ITEMS.registerSimpleBlockItem(PikoBlocks.TELEPORTER);
    public static final DeferredItem<Item> RAW_CELESTIUM = ITEMS.registerSimpleItem("raw_celestium");
    public static final DeferredItem<Item> CELESTIUM_INGOT = ITEMS.registerSimpleItem("celestium_ingot");
    public static final DeferredItem<Item> CELESTIAL_SHARD = ITEMS.registerSimpleItem("celestial_shard");
    public static final DeferredItem<Item> STAR_JELLY = ITEMS.registerSimpleItem("star_jelly", new Item.Properties().food(
            new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(0.6f).alwaysEdible()
                    .effect(() -> new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 400), 1)
                    .effect(() -> new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 600), 1)
                    .build()));
    public static final DeferredItem<Item> SUMMONING_CRYSTAL = ITEMS.registerSimpleItem("summoning_crystal",
            new Item.Properties().stacksTo(16).rarity(Rarity.RARE));
    public static final DeferredItem<Item> GUARDIAN_CORE = ITEMS.registerSimpleItem("guardian_core",
            new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    // Paliers 6 et 7 : alliages de la forge, aurorite (minerai de la surface des iles) et butin de l'Archonte
    public static final DeferredItem<Item> ARDENT_CELESTIUM_INGOT = ITEMS.registerSimpleItem("ardent_celestium_ingot",
            new Item.Properties().fireResistant());
    public static final DeferredItem<Item> AURORIUM_INGOT = ITEMS.registerSimpleItem("aurorium_ingot", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> RAW_AURORITE = ITEMS.registerSimpleItem("raw_aurorite");
    public static final DeferredItem<Item> AURORITE_INGOT = ITEMS.registerSimpleItem("aurorite_ingot");
    public static final DeferredItem<BlockItem> AURORITE_ORE = ITEMS.registerSimpleBlockItem(PikoBlocks.AURORITE_ORE);
    public static final DeferredItem<Item> ARCHON_HALO = ITEMS.registerSimpleItem("archon_halo",
            new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant());
    // Palier 8 : abyssite (minerai de l'Abime), abyssium (alliage de la forge) et butin du Leviathan
    public static final DeferredItem<Item> ABYSSIUM_INGOT = ITEMS.registerSimpleItem("abyssium_ingot", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> RAW_ABYSSITE = ITEMS.registerSimpleItem("raw_abyssite");
    public static final DeferredItem<Item> ABYSSITE_INGOT = ITEMS.registerSimpleItem("abyssite_ingot");
    public static final DeferredItem<BlockItem> ABYSSITE_ORE = ITEMS.registerSimpleBlockItem(PikoBlocks.ABYSSITE_ORE);
    public static final DeferredItem<Item> VOID_HEART = ITEMS.registerSimpleItem("void_heart",
            new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant());
    /** Seconde recompense du Leviathan : l'ecaille qui tisse le voile du neant. */
    public static final DeferredItem<Item> VOID_SCALE = ITEMS.registerSimpleItem("void_scale",
            new Item.Properties().rarity(Rarity.RARE).fireResistant());
    /** La parade contre l'Etoile mourante : marche depuis n'importe quelle case de l'inventaire. */
    public static final DeferredItem<fr.piko.stellaria.boss.VoidVeilItem> VOID_VEIL = ITEMS.register("void_veil",
            () -> new fr.piko.stellaria.boss.VoidVeilItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    /** Seconde recompense de l'Etoile mourante : la cendre qui fait le sablier et le remontoir. */
    public static final DeferredItem<Item> WHITE_DWARF_ASH = ITEMS.registerSimpleItem("white_dwarf_ash",
            new Item.Properties().rarity(Rarity.RARE).fireResistant());
    /** La parade contre le Chronarque : marche depuis n'importe quelle case de l'inventaire. */
    public static final DeferredItem<fr.piko.stellaria.boss.chronarch.AshHourglassItem> ASH_HOURGLASS = ITEMS.register("ash_hourglass",
            () -> new fr.piko.stellaria.boss.chronarch.AshHourglassItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    /** Recompense du Chronarque (2 par victoire) : fait l'ancre d'eternite et l'etoile captive. */
    public static final DeferredItem<Item> ETERNITY_COG = ITEMS.registerSimpleItem("eternity_cog",
            new Item.Properties().rarity(Rarity.RARE).fireResistant());
    /** La parade contre le Devoreur d'etoiles : marche depuis n'importe quelle case de l'inventaire. */
    public static final DeferredItem<fr.piko.stellaria.boss.devourer.EternityAnchorItem> ETERNITY_ANCHOR = ITEMS.register("eternity_anchor",
            () -> new fr.piko.stellaria.boss.devourer.EternityAnchorItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    /** L'etoile captive : utilisee sur l'autel du Puits, a Stellaria, elle appelle le Devoreur d'etoiles. */
    public static final DeferredItem<fr.piko.stellaria.boss.devourer.CaptiveStarItem> CAPTIVE_STAR = ITEMS.register("captive_star",
            () -> new fr.piko.stellaria.boss.devourer.CaptiveStarItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
    /** Remonte le Cadran des astres : utilise sur son socle, a Stellaria, il appelle le Chronarque. */
    public static final DeferredItem<fr.piko.stellaria.boss.chronarch.StarWinderItem> STAR_WINDER = ITEMS.register("star_winder",
            () -> new fr.piko.stellaria.boss.chronarch.StarWinderItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
    public static final DeferredItem<BlockItem> ARCHON_TROPHY = ITEMS.registerSimpleBlockItem(PikoBlocks.ARCHON_TROPHY,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> LEVIATHAN_TROPHY = ITEMS.registerSimpleBlockItem(PikoBlocks.LEVIATHAN_TROPHY,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> DYING_STAR_TROPHY = ITEMS.registerSimpleBlockItem(PikoBlocks.DYING_STAR_TROPHY,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> CHRONARCH_TROPHY = ITEMS.registerSimpleBlockItem(PikoBlocks.CHRONARCH_TROPHY,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<BlockItem> STAR_DEVOURER_TROPHY = ITEMS.registerSimpleBlockItem(PikoBlocks.STAR_DEVOURER_TROPHY,
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<fr.piko.stellaria.boss.archon.StarPrayerItem> STAR_PRAYER = ITEMS.register("star_prayer",
            () -> new fr.piko.stellaria.boss.archon.StarPrayerItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    /** Fait monter le Leviathan du vide, sur l'autel du neant d'un Abime. */
    public static final DeferredItem<fr.piko.stellaria.boss.leviathan.VoidLureItem> VOID_LURE = ITEMS.register("void_lure",
            () -> new fr.piko.stellaria.boss.leviathan.VoidLureItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    /** Fait naitre l'Etoile mourante, sur le socle de la Couronne celeste. */
    public static final DeferredItem<fr.piko.stellaria.boss.star.StarKeyItem> STAR_KEY = ITEMS.register("star_key",
            () -> new fr.piko.stellaria.boss.star.StarKeyItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));
    /** La relique de l'Etoile mourante : se pose a l'autel d'impregnation, sur une epee en abyssium. */
    public static final DeferredItem<fr.piko.tool.relic.RelicItem> NOVA_RELIC = ITEMS.register("nova_relic",
            () -> new fr.piko.tool.relic.RelicItem(fr.piko.tool.relic.Relic.NOVA, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredItem<fr.piko.tool.relic.RelicItem> AFTERSTRIKE_RELIC = ITEMS.register("afterstrike_relic",
            () -> new fr.piko.tool.relic.RelicItem(fr.piko.tool.relic.Relic.AFTERSTRIKE, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    /** La relique du Devoreur d'etoiles : vol de vie, et un puits au dixieme coup. */
    public static final DeferredItem<fr.piko.tool.relic.RelicItem> HORIZON_RELIC = ITEMS.register("horizon_relic",
            () -> new fr.piko.tool.relic.RelicItem(fr.piko.tool.relic.Relic.HORIZON, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    /** L'image de l'orbe de priere de l'Archonte en vol : seulement pour son rendu, ni dans l'onglet ni dans JEI. */
    public static final DeferredItem<Item> PRAYER_ORB = ITEMS.registerSimpleItem("prayer_orb");
    public static final DeferredItem<fr.piko.stellaria.TeleportCardItem> TELEPORT_CARD = ITEMS.register("teleport_card",
            () -> new fr.piko.stellaria.TeleportCardItem(false, new Item.Properties().stacksTo(1)));
    public static final DeferredItem<fr.piko.stellaria.TeleportCardItem> NAVIGATION_CARD = ITEMS.register("navigation_card",
            () -> new fr.piko.stellaria.TeleportCardItem(true, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> STAR_JELLYFISH_SPAWN_EGG = ITEMS.register(
            "star_jellyfish_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(PikoEntities.STAR_JELLYFISH,
                    0xFFB8F0, 0x7FE8FF, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> METEORITE_SPAWN_EGG = ITEMS.register(
            "meteorite_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(PikoEntities.METEORITE,
                    0x4B2A8A, 0xFF9F5A, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> STELLAR_GUARDIAN_SPAWN_EGG = ITEMS.register(
            "stellar_guardian_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(PikoEntities.STELLAR_GUARDIAN,
                    0x2A1D5C, 0xFF4FD8, new Item.Properties()));

    // Sanctuaires et rencontres
    public static final DeferredItem<BlockItem> SANCTUARY_BRICKS = ITEMS.registerSimpleBlockItem(PikoBlocks.SANCTUARY_BRICKS);
    public static final DeferredItem<BlockItem> ABYSS_BRICKS = ITEMS.registerSimpleBlockItem(PikoBlocks.ABYSS_BRICKS);
    public static final DeferredItem<BlockItem> SEALED_SANCTUARY_BRICKS = ITEMS.registerSimpleBlockItem(PikoBlocks.SEALED_SANCTUARY_BRICKS);
    public static final DeferredItem<BlockItem> SANCTUARY_DOOR = ITEMS.registerSimpleBlockItem(PikoBlocks.SANCTUARY_DOOR);
    public static final DeferredItem<BlockItem> STELLAR_LANTERN = ITEMS.registerSimpleBlockItem(PikoBlocks.STELLAR_LANTERN);
    public static final DeferredItem<Item> SANCTUARY_KEY = ITEMS.registerSimpleItem("sanctuary_key", new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    public static final DeferredItem<fr.piko.stellaria.AstrolabeItem> ASTROLABE = ITEMS.register("astrolabe",
            () -> new fr.piko.stellaria.AstrolabeItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<fr.piko.stellaria.StellarScepterItem> STELLAR_SCEPTER = ITEMS.register("stellar_scepter",
            () -> new fr.piko.stellaria.StellarScepterItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SENTINEL_SPAWN_EGG = ITEMS.register(
            "stellar_sentinel_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(PikoEntities.SENTINEL,
                    0x1B1450, 0x7FE8FF, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> SKY_WHALE_SPAWN_EGG = ITEMS.register(
            "sky_whale_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(PikoEntities.SKY_WHALE,
                    0x6A5AD8, 0xE8DCFF, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> MOON_RABBIT_SPAWN_EGG = ITEMS.register(
            "moon_rabbit_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(PikoEntities.MOON_RABBIT,
                    0xEDE8FF, 0xFF9AD8, new Item.Properties()));
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> STELLAR_MERCHANT_SPAWN_EGG = ITEMS.register(
            "stellar_merchant_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(PikoEntities.STELLAR_MERCHANT,
                    0x4B2A8A, 0xB8D8FF, new Item.Properties()));

    // Familles de construction, plantes et decoration de Stellaria
    public static final DeferredItem<BlockItem> POLISHED_ASTRAL_STONE = ITEMS.registerSimpleBlockItem(PikoBlocks.POLISHED_ASTRAL_STONE);
    public static final DeferredItem<BlockItem> ASTRAL_STONE_STAIRS = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRAL_STONE_STAIRS);
    public static final DeferredItem<BlockItem> ASTRAL_STONE_SLAB = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRAL_STONE_SLAB);
    public static final DeferredItem<BlockItem> ASTRAL_STONE_WALL = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRAL_STONE_WALL);
    public static final DeferredItem<BlockItem> ASTRAL_BRICK_STAIRS = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRAL_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> ASTRAL_BRICK_SLAB = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRAL_BRICK_SLAB);
    public static final DeferredItem<BlockItem> ASTRAL_BRICK_WALL = ITEMS.registerSimpleBlockItem(PikoBlocks.ASTRAL_BRICK_WALL);
    public static final DeferredItem<BlockItem> CHISELED_SANCTUARY_BRICKS = ITEMS.registerSimpleBlockItem(PikoBlocks.CHISELED_SANCTUARY_BRICKS);
    public static final DeferredItem<BlockItem> CRACKED_SANCTUARY_BRICKS = ITEMS.registerSimpleBlockItem(PikoBlocks.CRACKED_SANCTUARY_BRICKS);
    public static final DeferredItem<BlockItem> SANCTUARY_PILLAR = ITEMS.registerSimpleBlockItem(PikoBlocks.SANCTUARY_PILLAR);
    public static final DeferredItem<BlockItem> SANCTUARY_BRICK_STAIRS = ITEMS.registerSimpleBlockItem(PikoBlocks.SANCTUARY_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> SANCTUARY_BRICK_SLAB = ITEMS.registerSimpleBlockItem(PikoBlocks.SANCTUARY_BRICK_SLAB);
    public static final DeferredItem<BlockItem> SANCTUARY_BRICK_WALL = ITEMS.registerSimpleBlockItem(PikoBlocks.SANCTUARY_BRICK_WALL);
    public static final DeferredItem<BlockItem> STARWOOD_STAIRS = ITEMS.registerSimpleBlockItem(PikoBlocks.STARWOOD_STAIRS);
    public static final DeferredItem<BlockItem> STARWOOD_SLAB = ITEMS.registerSimpleBlockItem(PikoBlocks.STARWOOD_SLAB);
    public static final DeferredItem<BlockItem> STARWOOD_FENCE = ITEMS.registerSimpleBlockItem(PikoBlocks.STARWOOD_FENCE);
    public static final DeferredItem<BlockItem> STARWOOD_FENCE_GATE = ITEMS.registerSimpleBlockItem(PikoBlocks.STARWOOD_FENCE_GATE);
    public static final DeferredItem<net.minecraft.world.item.DoubleHighBlockItem> STARWOOD_DOOR = ITEMS.register("starwood_door",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(PikoBlocks.STARWOOD_DOOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> STARWOOD_TRAPDOOR = ITEMS.registerSimpleBlockItem(PikoBlocks.STARWOOD_TRAPDOOR);
    public static final DeferredItem<BlockItem> STAR_GRASS = ITEMS.registerSimpleBlockItem(PikoBlocks.STAR_GRASS);
    public static final DeferredItem<BlockItem> MOON_BLOOM = ITEMS.registerSimpleBlockItem(PikoBlocks.MOON_BLOOM);
    public static final DeferredItem<BlockItem> AURORA_VINES = ITEMS.registerSimpleBlockItem(PikoBlocks.AURORA_VINES);
    public static final DeferredItem<net.minecraft.world.item.DoubleHighBlockItem> STAR_STATUE = ITEMS.register("star_statue",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(PikoBlocks.STAR_STATUE.get(), new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<BlockItem> TELESCOPE = ITEMS.registerSimpleBlockItem(PikoBlocks.TELESCOPE);
    public static final DeferredItem<BlockItem> ORRERY = ITEMS.registerSimpleBlockItem(PikoBlocks.ORRERY,
            new Item.Properties().rarity(Rarity.UNCOMMON));

    // PikoCat : l'oeuf donne un chat sans maitre ; croquettes et ameliorations (griffes dans l'ordre de ToolTier, jusqu'a ToolTier.CLAW_TIERS)
    public static final DeferredItem<net.neoforged.neoforge.common.DeferredSpawnEggItem> PIKOCAT_SPAWN_EGG = ITEMS.register(
            "pikocat_spawn_egg", () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(PikoEntities.PIKOCAT,
                    0x3B2B8E, 0x3FF0FF, new Item.Properties()));
    public static final DeferredItem<fr.piko.pikocat.StellarKibbleItem> STELLAR_KIBBLE = ITEMS.register("stellar_kibble",
            () -> new fr.piko.pikocat.StellarKibbleItem(new Item.Properties()));
    public static final java.util.List<DeferredItem<fr.piko.pikocat.PikoCatUpgradeItem>> PIKOCAT_CLAWS = registerPikocatClaws();
    public static final DeferredItem<fr.piko.pikocat.PikoCatUpgradeItem> PIKOCAT_COLLAR = pikocatUpgrade("pikocat_collar",
            fr.piko.pikocat.PikoCatUpgrades.Slot.COLLAR);
    public static final DeferredItem<fr.piko.pikocat.PikoCatUpgradeItem> PIKOCAT_BELL = pikocatUpgrade("pikocat_bell",
            fr.piko.pikocat.PikoCatUpgrades.Slot.BELL);
    public static final DeferredItem<fr.piko.pikocat.PikoCatUpgradeItem> PIKOCAT_GOGGLES = pikocatUpgrade("pikocat_goggles",
            fr.piko.pikocat.PikoCatUpgrades.Slot.GOGGLES);
    public static final DeferredItem<fr.piko.pikocat.PikoCatUpgradeItem> PIKOCAT_PADS = pikocatUpgrade("pikocat_pads",
            fr.piko.pikocat.PikoCatUpgrades.Slot.PADS);

    private static java.util.List<DeferredItem<fr.piko.pikocat.PikoCatUpgradeItem>> registerPikocatClaws() {
        java.util.List<DeferredItem<fr.piko.pikocat.PikoCatUpgradeItem>> claws = new java.util.ArrayList<>();
        for (ToolTier tier : java.util.Arrays.copyOf(ToolTier.values(), ToolTier.CLAW_TIERS)) {
            int level = tier.ordinal() + 1;
            claws.add(ITEMS.register("pikocat_claws_" + tier.id(), () -> new fr.piko.pikocat.PikoCatUpgradeItem(
                    fr.piko.pikocat.PikoCatUpgrades.Slot.CLAWS, level, new Item.Properties())));
        }
        return java.util.List.copyOf(claws);
    }

    private static DeferredItem<fr.piko.pikocat.PikoCatUpgradeItem> pikocatUpgrade(String name, fr.piko.pikocat.PikoCatUpgrades.Slot slot) {
        return ITEMS.register(name, () -> new fr.piko.pikocat.PikoCatUpgradeItem(slot, 1, new Item.Properties()));
    }

    /** Les griffes d'un niveau (1 = stellarite ... 5 = astralium). */
    public static fr.piko.pikocat.PikoCatUpgradeItem pikocatClaws(int level) {
        return PIKOCAT_CLAWS.get(level - 1).get();
    }

    public static final Map<ModuleType, DeferredItem<ModuleItem>> MODULES = new EnumMap<>(ModuleType.class);

    static {
        for (ModuleType type : ModuleType.values()) {
            MODULES.put(type, ITEMS.register(type.id() + "_module", () -> new ModuleItem(type, new Item.Properties().stacksTo(16))));
        }
    }

    public static ModuleItem module(ModuleType type) {
        return MODULES.get(type).get();
    }

    private PikoItems() {}
}

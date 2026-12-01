package fr.piko.api;

import fr.piko.api.machine.module.MachineModule;
import fr.piko.api.codex.CodexChapter;
import fr.piko.api.machine.MachineFamily;
import fr.piko.api.machine.MachineRecipeKind;
import fr.piko.api.machine.MachineType;
import fr.piko.api.machine.UpgradeType;
import fr.piko.api.menu.GuiValueType;
import fr.piko.api.storage.NetworkRole;
import fr.piko.api.storage.ResourceKind;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.registries.RegistryBuilder;

/**
 * Les registres de Piko ouverts aux addons. Un addon y enregistre son contenu par un {@code DeferredRegister} sur la cle voulue ;
 * Piko cree les registres (NewRegistryEvent) et y range d'abord le sien.
 */
public final class PikoRegistries {
    /** Les chapitres du Codex en jeu : {@code piko:codex_chapter}. */
    public static final ResourceKey<Registry<CodexChapter>> CODEX_CHAPTER_KEY = ResourceKey.createRegistryKey(PikoApi.id("codex_chapter"));
    public static final Registry<CodexChapter> CODEX_CHAPTERS = new RegistryBuilder<>(CODEX_CHAPTER_KEY).sync(true).create();

    /** Les familles de machines et leurs couleurs : {@code piko:machine_family}. */
    public static final ResourceKey<Registry<MachineFamily>> MACHINE_FAMILY_KEY = ResourceKey.createRegistryKey(PikoApi.id("machine_family"));
    public static final Registry<MachineFamily> MACHINE_FAMILIES = new RegistryBuilder<>(MACHINE_FAMILY_KEY).sync(true).create();

    /** Les genres de recettes de machine (type de recette et serialiseur) : {@code piko:machine_recipe_kind}. */
    public static final ResourceKey<Registry<MachineRecipeKind>> MACHINE_RECIPE_KIND_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("machine_recipe_kind"));
    public static final Registry<MachineRecipeKind> MACHINE_RECIPE_KINDS = new RegistryBuilder<>(MACHINE_RECIPE_KIND_KEY).sync(true).create();

    /** Les types de machine de traitement (entrees, recette, energie, duree, paliers, famille) : {@code piko:machine_type}. */
    public static final ResourceKey<Registry<MachineType>> MACHINE_TYPE_KEY = ResourceKey.createRegistryKey(PikoApi.id("machine_type"));
    public static final Registry<MachineType> MACHINE_TYPES = new RegistryBuilder<>(MACHINE_TYPE_KEY).sync(true).create();

    /** Les types de cartes d'amelioration et leur plafond par case : {@code piko:upgrade_type}. */
    public static final ResourceKey<Registry<UpgradeType>> UPGRADE_TYPE_KEY = ResourceKey.createRegistryKey(PikoApi.id("upgrade_type"));
    public static final Registry<UpgradeType> UPGRADE_TYPES = new RegistryBuilder<>(UPGRADE_TYPE_KEY).sync(true).create();

    /** Les modules de machine a la Oritech et leurs rallonges : {@code piko:machine_module}. */
    public static final ResourceKey<Registry<MachineModule>> MACHINE_MODULE_KEY = ResourceKey.createRegistryKey(PikoApi.id("machine_module"));
    public static final Registry<MachineModule> MACHINE_MODULES = new RegistryBuilder<>(MACHINE_MODULE_KEY).sync(true).create();

    /** Les valeurs entieres synchronisees des ecrans de machine : {@code piko:gui_value}. */
    public static final ResourceKey<Registry<GuiValueType>> GUI_VALUE_KEY = ResourceKey.createRegistryKey(PikoApi.id("gui_value"));
    public static final Registry<GuiValueType> GUI_VALUES = new RegistryBuilder<>(GUI_VALUE_KEY).sync(true).create();

    /** Les roles des blocs du reseau de stockage : {@code piko:network_role}. */
    public static final ResourceKey<Registry<NetworkRole>> NETWORK_ROLE_KEY = ResourceKey.createRegistryKey(PikoApi.id("network_role"));
    public static final Registry<NetworkRole> NETWORK_ROLES = new RegistryBuilder<>(NETWORK_ROLE_KEY).sync(true).create();

    /** Les types de ressources d'addon du reseau de stockage : {@code piko:resource_kind}. */
    public static final ResourceKey<Registry<ResourceKind<?>>> RESOURCE_KIND_KEY = ResourceKey.createRegistryKey(PikoApi.id("resource_kind"));
    public static final Registry<ResourceKind<?>> RESOURCE_KINDS = new RegistryBuilder<>(RESOURCE_KIND_KEY).sync(true).create();

    /** Les adaptateurs de machine de l'autocraft : {@code piko:machine_adapter}. */
    public static final ResourceKey<Registry<fr.piko.api.autocraft.MachineAdapter>> MACHINE_ADAPTER_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("machine_adapter"));
    public static final Registry<fr.piko.api.autocraft.MachineAdapter> MACHINE_ADAPTERS =
            new RegistryBuilder<>(MACHINE_ADAPTER_KEY).sync(true).create();

    /** Les types de motifs d'addon de l'autocraft : {@code piko:pattern_type}. */
    public static final ResourceKey<Registry<fr.piko.api.autocraft.PatternType>> PATTERN_TYPE_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("pattern_type"));
    public static final Registry<fr.piko.api.autocraft.PatternType> PATTERN_TYPES = new RegistryBuilder<>(PATTERN_TYPE_KEY).sync(true).create();

    /** Les types de disques d'addon du lecteur de disques : {@code piko:disk_type}. */
    public static final ResourceKey<Registry<fr.piko.api.storage.DiskType<?>>> DISK_TYPE_KEY = ResourceKey.createRegistryKey(PikoApi.id("disk_type"));
    public static final Registry<fr.piko.api.storage.DiskType<?>> DISK_TYPES = new RegistryBuilder<>(DISK_TYPE_KEY).sync(true).create();

    /** Les combustibles du Reacteur Stellaire : {@code piko:reactor_fuel}. */
    public static final ResourceKey<Registry<fr.piko.api.reactor.ReactorFuel>> REACTOR_FUEL_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("reactor_fuel"));
    public static final Registry<fr.piko.api.reactor.ReactorFuel> REACTOR_FUELS = new RegistryBuilder<>(REACTOR_FUEL_KEY).sync(true).create();

    /** Les sources de chaleur de la Forge Stellaire : {@code piko:forge_heat_source}. */
    public static final ResourceKey<Registry<fr.piko.api.forge.ForgeHeatSource>> FORGE_HEAT_SOURCE_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("forge_heat_source"));
    public static final Registry<fr.piko.api.forge.ForgeHeatSource> FORGE_HEAT_SOURCES =
            new RegistryBuilder<>(FORGE_HEAT_SOURCE_KEY).sync(true).create();

    /** Les paliers de cable d'energie : {@code piko:cable_tier}. */
    public static final ResourceKey<Registry<fr.piko.api.energy.CableTier>> CABLE_TIER_KEY = ResourceKey.createRegistryKey(PikoApi.id("cable_tier"));
    public static final Registry<fr.piko.api.energy.CableTier> CABLE_TIERS = new RegistryBuilder<>(CABLE_TIER_KEY).sync(true).create();

    /** Les paliers de batterie : {@code piko:battery_tier}. */
    public static final ResourceKey<Registry<fr.piko.api.energy.BatteryTier>> BATTERY_TIER_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("battery_tier"));
    public static final Registry<fr.piko.api.energy.BatteryTier> BATTERY_TIERS = new RegistryBuilder<>(BATTERY_TIER_KEY).sync(true).create();

    /** Les paliers de panneau solaire : {@code piko:solar_tier}. */
    public static final ResourceKey<Registry<fr.piko.api.energy.SolarTier>> SOLAR_TIER_KEY = ResourceKey.createRegistryKey(PikoApi.id("solar_tier"));
    public static final Registry<fr.piko.api.energy.SolarTier> SOLAR_TIERS = new RegistryBuilder<>(SOLAR_TIER_KEY).sync(true).create();

    /** Les paliers de tuyau (objets, liquides et gaz) : {@code piko:pipe_tier}. */
    public static final ResourceKey<Registry<fr.piko.api.pipe.PipeTier>> PIPE_TIER_KEY = ResourceKey.createRegistryKey(PikoApi.id("pipe_tier"));
    public static final Registry<fr.piko.api.pipe.PipeTier> PIPE_TIERS = new RegistryBuilder<>(PIPE_TIER_KEY).sync(true).create();

    /** Les pieces de coque d'addon du Reacteur Stellaire : {@code piko:reactor_modifier}. */
    public static final ResourceKey<Registry<fr.piko.api.reactor.ReactorModifier>> REACTOR_MODIFIER_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("reactor_modifier"));
    public static final Registry<fr.piko.api.reactor.ReactorModifier> REACTOR_MODIFIERS =
            new RegistryBuilder<>(REACTOR_MODIFIER_KEY).sync(true).create();

    /** Les impregnations de l'autel : {@code piko:infusion}. */
    public static final ResourceKey<Registry<fr.piko.api.infusion.InfusionType>> INFUSION_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("infusion"));
    public static final Registry<fr.piko.api.infusion.InfusionType> INFUSIONS = new RegistryBuilder<>(INFUSION_KEY).sync(true).create();

    /** Les combinaisons de deux impregnations : {@code piko:infusion_combo}. */
    public static final ResourceKey<Registry<fr.piko.api.infusion.InfusionCombo>> INFUSION_COMBO_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("infusion_combo"));
    public static final Registry<fr.piko.api.infusion.InfusionCombo> INFUSION_COMBOS =
            new RegistryBuilder<>(INFUSION_COMBO_KEY).sync(true).create();

    /** Les modules de l'armure Nova : {@code piko:nova_module}. */
    public static final ResourceKey<Registry<fr.piko.api.nova.NovaModule>> NOVA_MODULE_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("nova_module"));
    public static final Registry<fr.piko.api.nova.NovaModule> NOVA_MODULES = new RegistryBuilder<>(NOVA_MODULE_KEY).sync(true).create();

    /** Les cibles de l'astrolabe : ce qu'il cherche, dans l'ordre ou le joueur les fait tourner. */
    public static final ResourceKey<Registry<fr.piko.api.stellaria.AstrolabeTarget>> ASTROLABE_TARGET_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("astrolabe_target"));
    public static final Registry<fr.piko.api.stellaria.AstrolabeTarget> ASTROLABE_TARGETS =
            new RegistryBuilder<>(ASTROLABE_TARGET_KEY).sync(true).create();

    /** Les ameliorations du PikoCat : un emplacement, ses objets par niveau, son effet. */
    public static final ResourceKey<Registry<fr.piko.api.pikocat.PikoCatUpgrade>> PIKOCAT_UPGRADE_KEY =
            ResourceKey.createRegistryKey(PikoApi.id("pikocat_upgrade"));
    public static final Registry<fr.piko.api.pikocat.PikoCatUpgrade> PIKOCAT_UPGRADES =
            new RegistryBuilder<>(PIKOCAT_UPGRADE_KEY).sync(true).create();

    private PikoRegistries() {}
}

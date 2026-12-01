package fr.piko;

import com.mojang.logging.LogUtils;
import fr.piko.compat.create.CreateCompat;
import fr.piko.registry.PikoArmorMaterials;
import fr.piko.registry.PikoAttachments;
import fr.piko.registry.PikoBlockEntities;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoParticles;
import fr.piko.registry.PikoCreativeTabs;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoEffects;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoFluids;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoMenus;
import fr.piko.registry.PikoRecipeTypes;
import fr.piko.registry.PikoSounds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.slf4j.Logger;

@Mod(Piko.MOD_ID)
public class Piko {
    public static final String MOD_ID = "piko";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Piko(IEventBus modBus, ModContainer container) {
        // le lait liquide de NeoForge : le seau de lait se range et se fabrique comme liquide du reseau (Create l'active deja)
        NeoForgeMod.enableMilkFluid();
        // les PV des boss de Stellaria depassent le plafond de 1 024 de Minecraft
        fr.piko.stellaria.boss.BossHealthCap.raise();
        // la machine de traitement simple des addons (fr.piko.api.machine.PikoMachines) : c'est le bloc de Piko
        fr.piko.api.machine.PikoMachines.install(fr.piko.machine.ProcessingMachineBlock::new);
        // les blocs du reseau de stockage, ceux des addons compris, disent leur pose et leur casse par fr.piko.api.storage.PikoNetworks
        fr.piko.api.storage.PikoNetworks.install(fr.piko.storage.StorageNetworkManager::nodeChanged);
        // les pieces de coque d'addon du reacteur disent leur pose et leur casse par fr.piko.api.reactor.PikoReactors
        fr.piko.api.reactor.PikoReactors.install(fr.piko.reactor.ReactorRegistry::changed);
        fr.piko.api.energy.PikoEnergyBlocks.install(new fr.piko.energy.PikoEnergyFactory());
        fr.piko.api.energy.EnergyCable.installNetworkHook(fr.piko.cable.CableNetworkManager::invalidate);
        // la lecture des impregnations d'un objet (fr.piko.api.infusion.PikoInfusions)
        fr.piko.api.infusion.PikoInfusions.install(new fr.piko.tool.InfusionHook());
        // registres de l'API publique (fr.piko.api.PikoRegistries) : Piko les cree, puis y range son propre contenu
        modBus.addListener((net.neoforged.neoforge.registries.NewRegistryEvent event) -> {
            event.register(fr.piko.api.PikoRegistries.CODEX_CHAPTERS);
            event.register(fr.piko.api.PikoRegistries.MACHINE_FAMILIES);
            event.register(fr.piko.api.PikoRegistries.MACHINE_RECIPE_KINDS);
            event.register(fr.piko.api.PikoRegistries.MACHINE_TYPES);
            event.register(fr.piko.api.PikoRegistries.UPGRADE_TYPES);
            event.register(fr.piko.api.PikoRegistries.GUI_VALUES);
            event.register(fr.piko.api.PikoRegistries.MACHINE_MODULES);
            event.register(fr.piko.api.PikoRegistries.NETWORK_ROLES);
            event.register(fr.piko.api.PikoRegistries.RESOURCE_KINDS);
            event.register(fr.piko.api.PikoRegistries.MACHINE_ADAPTERS);
            event.register(fr.piko.api.PikoRegistries.PATTERN_TYPES);
            event.register(fr.piko.api.PikoRegistries.DISK_TYPES);
            event.register(fr.piko.api.PikoRegistries.REACTOR_FUELS);
            event.register(fr.piko.api.PikoRegistries.REACTOR_MODIFIERS);
            event.register(fr.piko.api.PikoRegistries.FORGE_HEAT_SOURCES);
            event.register(fr.piko.api.PikoRegistries.CABLE_TIERS);
            event.register(fr.piko.api.PikoRegistries.BATTERY_TIERS);
            event.register(fr.piko.api.PikoRegistries.SOLAR_TIERS);
            event.register(fr.piko.api.PikoRegistries.PIPE_TIERS);
            event.register(fr.piko.api.PikoRegistries.INFUSIONS);
            event.register(fr.piko.api.PikoRegistries.INFUSION_COMBOS);
            event.register(fr.piko.api.PikoRegistries.NOVA_MODULES);
            event.register(fr.piko.api.PikoRegistries.ASTROLABE_TARGETS);
            event.register(fr.piko.api.PikoRegistries.PIKOCAT_UPGRADES);
        });
        // carte de donnees de l'API : les caracteristiques des liquides (fr.piko.api.fluid.FluidTraits)
        modBus.addListener((net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent event) ->
                event.register(fr.piko.api.fluid.FluidTraits.FLUID_TRAITS));
        fr.piko.codex.PikoCodexChapters.CHAPTERS.register(modBus);
        fr.piko.machine.PikoMachineFamilies.FAMILIES.register(modBus);
        fr.piko.machine.PikoMachineTypes.TYPES.register(modBus);
        fr.piko.machine.PikoUpgradeTypes.TYPES.register(modBus);
        fr.piko.menu.PikoGuiValues.register(modBus);
        fr.piko.storage.NetworkRoles.ROLES.register(modBus);
        fr.piko.storage.craft.MachineAdapters.ADAPTERS.register(modBus);
        fr.piko.reactor.ReactorFuels.FUELS.register(modBus);
        fr.piko.energy.PikoTiers.register(modBus);
        fr.piko.tool.PikoInfusionTypes.register(modBus);
        fr.piko.armor.PikoNovaModules.MODULES.register(modBus);
        fr.piko.stellaria.PikoAstrolabeTargets.TARGETS.register(modBus);
        fr.piko.pikocat.PikoCatUpgradeEntries.UPGRADES.register(modBus);
        fr.piko.forge.ForgeHeatSources.SOURCES.register(modBus);
        // le contenu d'essai des GameTests (espace piko_test) : seulement si la propriete piko.testContent est vraie
        fr.piko.test.PikoTestContent.register(modBus);
        PikoDataComponents.COMPONENTS.register(modBus);
        PikoAttachments.ATTACHMENTS.register(modBus);
        PikoSounds.SOUNDS.register(modBus);
        PikoParticles.PARTICLES.register(modBus);
        PikoEffects.EFFECTS.register(modBus);
        PikoArmorMaterials.MATERIALS.register(modBus);
        PikoFluids.register(modBus); // ajoute aussi les blocs liquides et les seaux
        fr.piko.registry.StellariaBiomeBlocks.init(); // les sols de Stellaria rejoignent PikoBlocks.BLOCKS et PikoItems.ITEMS
        fr.piko.registry.StellariaMonsters.init(); // le butin des monstres de Stellaria : eclats, braise d'astre, sorbet et lanterne du neant
        fr.piko.registry.StellariaCreatures.init(); // les creatures de Stellaria, leurs aliments, leurs oeufs et le lait d'etoile
        fr.piko.registry.StellariaWoods.init(modBus); // les bois de Stellaria aussi (et leur inflammabilite au demarrage)
        PikoBlocks.BLOCKS.register(modBus);
        PikoItems.ITEMS.register(modBus);
        PikoBlockEntities.BLOCK_ENTITIES.register(modBus);
        PikoEntities.ENTITIES.register(modBus);
        fr.piko.stellaria.StellariaFeatures.FEATURES.register(modBus);
        fr.piko.stellaria.StellariaFeatures.TREE_DECORATORS.register(modBus);
        fr.piko.stellaria.StellariaStructures.TYPES.register(modBus);
        fr.piko.stellaria.StellariaStructures.PIECES.register(modBus);
        PikoMenus.MENUS.register(modBus);
        PikoRecipeTypes.register(modBus);
        PikoCreativeTabs.TABS.register(modBus);
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                event.enqueueWork(fr.piko.registry.StellariaCreatures::registerDispenserBehaviors));
        modBus.addListener(PikoCreativeTabs::addMysticalCrops);

        container.registerConfig(ModConfig.Type.SERVER, PikoConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, PikoClientConfig.SPEC);

        CreateCompat.init(modBus);
        if (CreateCompat.isLoaded()) {
            LOGGER.info("Create detecte : compatibilite Piko activee");
        }
        if (fr.piko.compat.mystical.MysticalCompat.isLoaded()) {
            LOGGER.info("Mystical Agriculture detecte : graines des ressources de Piko");
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}

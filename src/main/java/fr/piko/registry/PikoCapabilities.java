package fr.piko.registry;

import fr.piko.Piko;
import fr.piko.armor.NovaEnergy;
import fr.piko.battery.BatteryBlock;
import fr.piko.api.machine.PoweredBlockEntity;
import fr.piko.cable.CableEnergyPort;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.registries.DeferredItem;

/** Expose l'energie, les inventaires et les fluides des blocs Piko aux autres blocs (et autres mods). */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class PikoCapabilities {
    private PikoCapabilities() {}

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        energy(event, PikoBlockEntities.COMBUSTION_GENERATOR.get());
        energy(event, PikoBlockEntities.SOLAR_PANEL.get());
        energy(event, PikoBlockEntities.GEOTHERMAL_GENERATOR.get());
        energy(event, PikoBlockEntities.BATTERY.get());
        energy(event, PikoBlockEntities.PROCESSING_MACHINE.get());
        energy(event, PikoBlockEntities.CHARGER.get());
        energy(event, PikoBlockEntities.STORAGE_CONTROLLER.get());
        energy(event, PikoBlockEntities.REACTOR_CONTROLLER.get());
        energy(event, PikoBlockEntities.STELLAR_PORTAL_CONTROLLER.get());
        energy(event, PikoBlockEntities.TELEPORTER.get());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.REACTOR_CONTROLLER.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PikoBlockEntities.REACTOR_PORT.get(), (be, side) -> be.energy());

        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.COMBUSTION_GENERATOR.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.GEOTHERMAL_GENERATOR.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.PROCESSING_MACHINE.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.CHARGER.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.GEOTHERMAL_GENERATOR.get(), (be, side) -> be.fluidHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.TANK.get(), (be, side) -> be.tank());
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new net.neoforged.neoforge.fluids.capability.templates
                .FluidHandlerItemStack(PikoDataComponents.FLUID, stack, fr.piko.pipe.TankBlockEntity.GAS_CAPACITY) {
            @Override
            public boolean isFluidValid(int tank, net.neoforged.neoforge.fluids.FluidStack fluid) {
                return PikoFluids.isGas(fluid);
            }
        }, PikoItems.GAS_TANK.get());
        // Forge : objets a fondre par le controleur, liquides par les drains, energie par les chauffages
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.FORGE_CONTROLLER.get(), (be, side) -> be.items());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.FORGE_DRAIN.get(), (be, side) -> be.fluids);
        energy(event, PikoBlockEntities.INDUCTION_HEATER.get());
        energy(event, PikoBlockEntities.INFUSION_ALTAR.get());
        energy(event, PikoBlockEntities.DISTILLER.get());
        energy(event, PikoBlockEntities.CRAFTING_PROCESSOR.get());
        energy(event, PikoBlockEntities.CRAFTING_CORE.get());
        // l'acces d'energie : ses faces rangent dans les disques d'energie, sa face de sortie en donne
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PikoBlockEntities.ENERGY_ACCESS.get(), (be, side) -> be.energy(side));
        // l'assembleur moleculaire : de l'energie seulement, ses objets passent par le fournisseur de motifs
        energy(event, PikoBlockEntities.MOLECULAR_ASSEMBLER.get());
        // Chimie stellaire
        energy(event, PikoBlockEntities.PUMP.get());
        energy(event, PikoBlockEntities.ELECTROLYZER.get());
        energy(event, PikoBlockEntities.HYDROGEN_GENERATOR.get());
        energy(event, PikoBlockEntities.STEAM_TURBINE.get());
        energy(event, PikoBlockEntities.CHEMICAL_INJECTOR.get());
        energy(event, PikoBlockEntities.NEBULA_DISSOLVER.get());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.PUMP.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.ELECTROLYZER.get(), (be, side) -> be.fluids(side));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.HYDROGEN_GENERATOR.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.STEAM_TURBINE.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.CHEMICAL_INJECTOR.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.NEBULA_DISSOLVER.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.CHEMICAL_INJECTOR.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.NEBULA_DISSOLVER.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.THERMAL_PORT.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.PLASMA_PORT.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.DISTILLER.get(), (be, side) -> be.fluids());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.DISTILLER.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.INFUSION_ALTAR.get(), (be, side) -> be.tank());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.INFUSION_ALTAR.get(), (be, side) -> be.automationItems());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.CASTING_TABLE.get(), (be, side) -> be.tank());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.CASTING_TABLE.get(), (be, side) -> be.automationItems());
        // Fournisseur de motifs : ce qu'une machine voisine lui pousse (ejection, tuyau, entonnoir) retourne au reseau, sur toutes les faces
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PikoBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.providerItems());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PikoBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.providerFluids());
        // Outil en Surcharge : stocke des FE (rechargeable au chargeur)
        for (var tool : PikoItems.tools()) {
            event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> fr.piko.tool.PikoToolItem.infusions(stack).has(fr.piko.tool.Infusion.OVERCHARGE)
                    ? new net.neoforged.neoforge.energy.ComponentEnergyStorage(stack, PikoDataComponents.ENERGY.get(),
                    fr.piko.tool.Infusion.OVERCHARGE_CAPACITY, 5_000, 5_000) : null, tool.get());
        }

        // le reseau de stockage (fr.piko.api.storage.NetworkStorage) : sur chaque bloc du reseau, ceux des addons compris, cote serveur
        for (net.minecraft.world.level.block.Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (block instanceof fr.piko.api.storage.NetworkBlock) {
                event.registerBlock(fr.piko.api.storage.NetworkStorage.BLOCK, (level, pos, state, be, context) -> level.isClientSide() ? null
                        : fr.piko.storage.StorageNetworkManager.find(level, pos), block);
            }
        }

        // tous les cables d'energie du registre des blocs, ceux de Piko comme ceux des addons
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> new CableEnergyPort(level, pos, side),
                net.minecraft.core.registries.BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof fr.piko.api.energy.EnergyCable)
                        .toArray(net.minecraft.world.level.block.Block[]::new));

        // Les batteries (de Piko et des addons) gardent leur energie en objet et peuvent etre rechargees dans le Chargeur.
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (item instanceof BlockItem blockItem && blockItem.getBlock() instanceof BatteryBlock battery) {
                event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> new ComponentEnergyStorage(stack, PikoDataComponents.ENERGY.get(),
                        battery.tier().capacity(), battery.tier().rate(), battery.tier().rate()), item);
            }
        }

        // Batteries portables : elles se rechargent au Chargeur et donnent leur energie a l'inventaire
        for (DeferredItem<fr.piko.item.PortableBatteryItem> portable : List.of(PikoItems.BASIC_PORTABLE_BATTERY,
                PikoItems.ADVANCED_PORTABLE_BATTERY, PikoItems.COSMIC_PORTABLE_BATTERY)) {
            var tier = portable.get().tier();
            event.registerItem(Capabilities.EnergyStorage.ITEM,
                    (stack, context) -> new ComponentEnergyStorage(stack, PikoDataComponents.ENERGY.get(), tier.capacity(), tier.rate(), tier.rate()),
                    portable.get());
        }

        // Sceptre stellaire : se recharge au Chargeur (et par une batterie portable)
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, context) -> new ComponentEnergyStorage(stack, PikoDataComponents.ENERGY.get(), fr.piko.stellaria.StellarScepterItem.CAPACITY,
                        10_000, 0), PikoItems.STELLAR_SCEPTER.get());

        // Terminaux sans fil (le simple et celui de fabrication) : rechargeables dans le Chargeur et par la batterie portable
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, context) -> new ComponentEnergyStorage(stack, PikoDataComponents.ENERGY.get(), fr.piko.storage.WirelessTerminalItem.CAPACITY,
                        fr.piko.storage.WirelessTerminalItem.RATE, 0), PikoItems.WIRELESS_TERMINAL.get(), PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        // Armure Nova : rechargeable dans le Chargeur
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, context) -> new ComponentEnergyStorage(stack, PikoDataComponents.ENERGY.get(), NovaEnergy.CAPACITY,
                        NovaEnergy.MAX_RECEIVE, NovaEnergy.MAX_RECEIVE),
                PikoItems.NOVA_HELMET.get(), PikoItems.NOVA_CHESTPLATE.get(), PikoItems.NOVA_LEGGINGS.get(), PikoItems.NOVA_BOOTS.get());
    }

    private static <T extends PoweredBlockEntity> void energy(RegisterCapabilitiesEvent event, BlockEntityType<T> type) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type, (be, side) -> be.getEnergyCapability(side));
    }
}

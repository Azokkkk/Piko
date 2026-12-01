package fr.pikofarm.registry;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import fr.pikofarm.machine.chamber.ChamberStructure;
import fr.pikofarm.machine.factory.FactoryStructure;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Objets et energie sur les six faces de chaque machine de PikoFarm ; la coque des multiblocs formes ; le liquide de refroidissement du
 * stabilisateur refroidi.
 */
@EventBusSubscriber(modid = PikoFarm.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class FarmCapabilities {
    private FarmCapabilities() {}

    @SubscribeEvent
    static void register(RegisterCapabilitiesEvent event) {
        for (var holder : FarmBlockEntities.BLOCK_ENTITIES.getEntries()) {
            machine(event, holder.get());
        }
        shell(event);
        // le reservoir du stabilisateur refroidi : seau, tuyau, pompe
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FarmBlockEntities.COOLED_REACTOR_STABILIZER.get(), (be, side) -> be.tank());
    }

    /**
     * La coque d'une chambre de fusion formee (coeurs et vitres) porte les objets et l'energie de son controleur, dont la seule face libre
     * est la facade : une tremie ou un cable se branche sur n'importe quel bloc du cube. Defaite, la coque ne porte rien.
     */
    private static void shell(RegisterCapabilitiesEvent event) {
        net.minecraft.world.level.block.Block[] blocks = {FarmBlocks.COPPER_MACHINE_CORE.get(), FarmBlocks.STEEL_MACHINE_CORE.get(),
                FarmBlocks.COSMIC_MACHINE_CORE.get(), FarmBlocks.STELLAR_MACHINE_CORE.get(), FarmBlocks.CONTAINMENT_GLASS.get()};
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) ->
                ChamberStructure.controllerOf(level, pos).map(chamber -> chamber.automationItems(side)).orElse(null), blocks);
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) ->
                ChamberStructure.controllerOf(level, pos).map(chamber -> chamber.getEnergyCapability(side)).orElse(null), blocks);
        // l'usine universelle formee prend son energie par toute sa coque : coeurs stellaires, vitres et boitiers ; ses fioles
        // filtres se posent a la main, la coque ne porte pas d'objets. Apres la chambre : un coeur d'une chambre la sert d'abord.
        net.minecraft.world.level.block.Block[] factory = {FarmBlocks.STELLAR_MACHINE_CORE.get(), FarmBlocks.CONTAINMENT_GLASS.get(),
                FarmBlocks.UNIVERSAL_FACTORY_CASING.get()};
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) ->
                FactoryStructure.controllerOf(level, pos).map(machine -> machine.getEnergyCapability(side)).orElse(null), factory);
    }

    @SuppressWarnings("unchecked")
    private static void machine(RegisterCapabilitiesEvent event, BlockEntityType<?> type) {
        // tous les blocs-entites de l'addon portent ces deux capacites ; un bloc-entite d'un autre genre rend null
        BlockEntityType<net.minecraft.world.level.block.entity.BlockEntity> any =
                (BlockEntityType<net.minecraft.world.level.block.entity.BlockEntity>) type;
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, any,
                (be, side) -> be instanceof FarmMachineBlockEntity machine ? machine.automationItems(side) : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, any,
                (be, side) -> be instanceof fr.piko.api.machine.PoweredBlockEntity powered ? powered.getEnergyCapability(side) : null);
    }
}

package fr.pikofarm.client.ponder;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.ponder.FarmPonderTexts;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import java.util.List;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ItemLike;

/**
 * Les tutos 3D de PikoFarm : la touche Ponder en survolant un bloc ou un objet de l'addon, et la categorie « PikoFarm » de
 * l'index. Ponder n'accepte qu'un plugin par mod : l'addon a le sien, a cote de celui de Piko.
 */
public class FarmPonderPlugin implements PonderPlugin {
    public static final ResourceLocation TAG = PikoFarm.id("pikofarm");

    @Override
    public String getModId() {
        return PikoFarm.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(ids(FarmBlocks.DISINTEGRATOR.get(), FarmBlocks.SPECTROMETER.get(), FarmBlocks.SYNTHESIZER.get(), FarmItems.RAW_MATTER.get(),
                        FarmItems.DNA_VIAL.get(), FarmItems.CARBON_CATALYST.get(), FarmItems.CARBON_DUST.get()))
                .addStoryBoard(PikoFarm.id("laboratoire"), FarmPonderScenes::laboratoire, TAG);
        helper.forComponents(ids(FarmBlocks.DNA_SERVER.get(), FarmBlocks.RESEARCH_COMPUTER.get(), FarmItems.RESEARCH_DISK.get(), FarmItems.DNA_DISK_64.get(),
                        FarmItems.DNA_DISK_256.get(), FarmItems.DNA_DISK_1024.get(), FarmItems.DNA_DISK_4096.get()))
                .addStoryBoard(PikoFarm.id("recherche"), FarmPonderScenes::recherche, TAG);
        helper.forComponents(ids(FarmBlocks.MODULE_BAY.get(), FarmItems.SPEED_MODULE.get(), FarmItems.EFFICIENCY_MODULE.get(),
                        FarmItems.CONDENSER_MODULE.get(), FarmItems.PRECISION_MODULE.get(), FarmItems.PRESSURE_MODULE.get(), FarmItems.STABILITY_MODULE.get(),
                        FarmItems.REDSTONE_MODULE.get(), FarmItems.QUANTUM_MODULE.get(), FarmItems.YIELD_MODULE.get()))
                .addStoryBoard(PikoFarm.id("modules"), FarmPonderScenes::modules, TAG);
        helper.forComponents(ids(FarmBlocks.SEQUENCER.get(), FarmBlocks.CATALYST_GENERATOR.get(), FarmBlocks.RECYCLER.get(), FarmItems.MATTER_WASTE.get(),
                        FarmItems.DNA_WASTE.get(), FarmItems.UNSTABLE_MATTER.get(), FarmItems.CRYSTAL_CATALYST.get(), FarmItems.NETHER_CATALYST.get(),
                        FarmItems.STELLAR_CATALYST.get()))
                .addStoryBoard(PikoFarm.id("industrie"), FarmPonderScenes::industrie, TAG);
        helper.forComponents(ids(FarmBlocks.FUSION_CHAMBER.get(), FarmBlocks.COPPER_MACHINE_CORE.get(), FarmBlocks.STEEL_MACHINE_CORE.get(),
                        FarmBlocks.COSMIC_MACHINE_CORE.get(), FarmBlocks.STELLAR_MACHINE_CORE.get(), FarmBlocks.CONTAINMENT_GLASS.get()))
                .addStoryBoard(PikoFarm.id("chambre_fusion"), FarmPonderScenes::chambreFusion, TAG);
        // le coeur stellaire et la vitre menent aussi au fabricateur et a l'usine, apres la chambre
        helper.forComponents(ids(FarmBlocks.PIKO_FABRICATOR.get(), FarmBlocks.STELLAR_MACHINE_CORE.get(), FarmItems.QUANTUM_CATALYST.get(),
                        FarmItems.CRYOGENIC_CATALYST.get(), FarmItems.SYNTHETIC_CRYSTAL.get(), FarmItems.NANOCARBON.get(), FarmItems.SUPERCONDUCTOR_INGOT.get(),
                        FarmItems.QUANTUM_ALLOY_INGOT.get(), FarmItems.PIKOIUM_INGOT.get()))
                .addStoryBoard(PikoFarm.id("fabricateur"), FarmPonderScenes::fabricateur, TAG);
        helper.forComponents(ids(FarmItems.PIKOIUM_CELL.get(), FarmBlocks.REACTOR_STABILIZER.get(), FarmBlocks.COOLED_REACTOR_STABILIZER.get(),
                        FarmItems.PIKOIUM_INGOT.get()))
                .addStoryBoard(PikoFarm.id("reacteur_pikoium"), FarmPonderScenes::reacteurPikoium, TAG);
        helper.forComponents(ids(FarmBlocks.UNIVERSAL_FACTORY.get(), FarmBlocks.UNIVERSAL_FACTORY_CASING.get(), FarmBlocks.STELLAR_MACHINE_CORE.get(),
                        FarmBlocks.CONTAINMENT_GLASS.get()))
                .addStoryBoard(PikoFarm.id("usine"), FarmPonderScenes::usine, TAG);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(TAG).addToIndex().item(FarmBlocks.SPECTROMETER.get(), true, false)
                .title(FarmPonderTexts.TAG.en()).description(FarmPonderTexts.TAG_DESCRIPTION.en()).register();
        var tag = helper.addToTag(TAG);
        for (ItemLike thing : List.<ItemLike>of(FarmBlocks.DISINTEGRATOR.get(), FarmBlocks.SPECTROMETER.get(), FarmBlocks.SYNTHESIZER.get(),
                FarmBlocks.DNA_SERVER.get(), FarmBlocks.RESEARCH_COMPUTER.get(), FarmBlocks.MODULE_BAY.get(), FarmBlocks.SEQUENCER.get(),
                FarmBlocks.CATALYST_GENERATOR.get(), FarmBlocks.RECYCLER.get(), FarmBlocks.FUSION_CHAMBER.get(), FarmBlocks.PIKO_FABRICATOR.get(),
                FarmItems.PIKOIUM_CELL.get(), FarmBlocks.REACTOR_STABILIZER.get(), FarmBlocks.UNIVERSAL_FACTORY.get())) {
            tag.add(BuiltInRegistries.ITEM.getKey(thing.asItem()));
        }
    }

    private static ResourceLocation[] ids(ItemLike... things) {
        ResourceLocation[] ids = new ResourceLocation[things.length];
        for (int i = 0; i < things.length; i++) {
            ids[i] = BuiltInRegistries.ITEM.getKey(things[i].asItem());
        }
        return ids;
    }
}

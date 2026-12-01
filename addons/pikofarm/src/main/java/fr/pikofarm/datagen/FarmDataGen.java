package fr.pikofarm.datagen;

import fr.pikofarm.PikoFarm;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;

@EventBusSubscriber(modid = PikoFarm.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class FarmDataGen {
    private FarmDataGen() {}

    @SubscribeEvent
    static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper files = event.getExistingFileHelper();
        CompletableFuture<HolderLookup.Provider> lookup = event.getLookupProvider();

        generator.addProvider(event.includeClient(), new FarmLang(output, "fr_fr"));
        generator.addProvider(event.includeClient(), new FarmLang(output, "en_us"));
        generator.addProvider(event.includeClient(), new FarmBlockStates(output, files));
        generator.addProvider(event.includeClient(), new FarmItemModels(output, files));
        generator.addProvider(event.includeServer(), new DatapackBuiltinEntriesProvider(output, lookup, FarmResources.BUILDER,
                Set.of(PikoFarm.MOD_ID)));
        FarmBlockTags blockTags = generator.addProvider(event.includeServer(), new FarmBlockTags(output, lookup, files));
        generator.addProvider(event.includeServer(), new FarmItemTags(output, lookup, blockTags.contentsGetter(), files));
        generator.addProvider(event.includeServer(), new FarmRecipeProvider(output, lookup));
        generator.addProvider(event.includeServer(), new net.minecraft.data.loot.LootTableProvider(output, Set.of(),
                java.util.List.of(new net.minecraft.data.loot.LootTableProvider.SubProviderEntry(FarmBlockLoot::new,
                        net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.BLOCK)), lookup));
        generator.addProvider(event.includeServer(), new net.neoforged.neoforge.common.data.AdvancementProvider(output, lookup, files,
                java.util.List.of(new FarmAdvancementGen())));
    }
}

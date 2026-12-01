package fr.piko.datagen;

import fr.piko.Piko;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.data.event.GatherDataEvent;

@EventBusSubscriber(modid = Piko.MOD_ID)
public final class PikoDataGen {
    private PikoDataGen() {}

    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        ExistingFileHelper files = event.getExistingFileHelper();
        CompletableFuture<HolderLookup.Provider> lookup = event.getLookupProvider();

        generator.addProvider(event.includeClient(), new PikoBlockStates(output, files));
        generator.addProvider(event.includeClient(), new PikoItemModels(output, files));
        generator.addProvider(event.includeClient(), new PikoLang(output, "fr_fr"));
        generator.addProvider(event.includeClient(), new PikoLang(output, "en_us"));
        generator.addProvider(event.includeClient(), new PikoMysticalData(output, true));

        DatapackBuiltinEntriesProvider datapack = generator.addProvider(event.includeServer(), new DatapackBuiltinEntriesProvider(
                output, lookup, PikoWorldGen.BUILDER, Set.of(Piko.MOD_ID)));
        generator.addProvider(event.includeServer(), new LootTableProvider(output, Set.of(),
                List.of(new LootTableProvider.SubProviderEntry(PikoBlockLoot::new, LootContextParamSets.BLOCK),
                        new LootTableProvider.SubProviderEntry(StellariaLoot.Entities::new, LootContextParamSets.ENTITY),
                        new LootTableProvider.SubProviderEntry(StellariaLoot.Chests::new, LootContextParamSets.CHEST)), lookup));
        generator.addProvider(event.includeServer(), new PikoRecipes(output, lookup));
        generator.addProvider(event.includeServer(), new PikoMysticalData(output, false));
        generator.addProvider(event.includeServer(), new PikoCreateRecipes(output));
        generator.addProvider(event.includeServer(), new PikoMekanismRecipes(output));
        generator.addProvider(event.includeServer(), new PikoFluidTraits(output, lookup));
        generator.addProvider(event.includeServer(), new StellariaFuels(output, lookup));
        generator.addProvider(event.includeServer(), new net.neoforged.neoforge.common.data.AdvancementProvider(
                output, datapack.getRegistryProvider(), files, List.of(new PikoAdvancements())));
        PikoBlockTags blockTags = generator.addProvider(event.includeServer(), new PikoBlockTags(output, lookup, files));
        generator.addProvider(event.includeServer(), new PikoItemTags(output, lookup, blockTags.contentsGetter(), files));
        generator.addProvider(event.includeServer(), new PikoEntityTypeTags(output, lookup, files));
        // le tag des executions nomme piko:execution, un type de degats du jeu de donnees : il lit le registre complete
        generator.addProvider(event.includeServer(), new PikoDamageTypeTags(output, datapack.getRegistryProvider(), files));
    }
}

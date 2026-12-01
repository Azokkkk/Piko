package fr.pikofarm.datagen;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Les etiquettes de blocs ; les machines s'y ajoutent a mesure qu'elles arrivent. */
public final class FarmBlockTags extends BlockTagsProvider {
    public FarmBlockTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup, ExistingFileHelper files) {
        super(output, lookup, PikoFarm.MOD_ID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(FarmTags.Blocks.MODULE_HOSTS).add(FarmBlocks.DISINTEGRATOR.get(), FarmBlocks.SPECTROMETER.get(),
                FarmBlocks.SYNTHESIZER.get(), FarmBlocks.CATALYST_GENERATOR.get(), FarmBlocks.RECYCLER.get(),
                FarmBlocks.SEQUENCER.get(), FarmBlocks.FUSION_CHAMBER.get(), FarmBlocks.PIKO_FABRICATOR.get());
        tag(FarmTags.Blocks.SPECTROMETERS).add(FarmBlocks.SPECTROMETER.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(FarmBlocks.all().toArray(Block[]::new));
    }
}

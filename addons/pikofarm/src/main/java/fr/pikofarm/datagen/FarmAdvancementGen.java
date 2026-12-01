package fr.pikofarm.datagen;

import fr.piko.api.advancement.PikoAdvancements;
import fr.pikofarm.registry.FarmAdvancements;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import java.util.function.Consumer;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.advancements.AdvancementSubProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Les progres de PikoFarm : une branche de l'arbre de Piko, accordee par le code. */
public final class FarmAdvancementGen implements AdvancementProvider.AdvancementGenerator {
    @Override
    public void generate(HolderLookup.Provider registries, Consumer<AdvancementHolder> saver, ExistingFileHelper files) {
        AdvancementHolder dna = save(saver, files, AdvancementSubProvider.createPlaceholder(PikoAdvancements.ROOT.toString()),
                FarmAdvancements.FIRST_DNA, FarmItems.DNA_VIAL.get(), AdvancementType.TASK);
        AdvancementHolder server = save(saver, files, dna, FarmAdvancements.DNA_SERVER, FarmBlocks.DNA_SERVER.get(), AdvancementType.TASK);
        AdvancementHolder research = save(saver, files, server, FarmAdvancements.FIRST_RESEARCH, FarmBlocks.RESEARCH_COMPUTER.get(),
                AdvancementType.TASK);
        AdvancementHolder synthesis = save(saver, files, research, FarmAdvancements.FIRST_SYNTHESIS, FarmBlocks.SYNTHESIZER.get(),
                AdvancementType.GOAL);
        save(saver, files, synthesis, FarmAdvancements.NETWORK_SYNTHESIS, FarmItems.DNA_DISK_256.get(), AdvancementType.GOAL);
        // le rang II s'ouvre par la recherche, le sequenceur en depend ; le generateur et le recycleur suivent la synthese
        AdvancementHolder rankTwo = save(saver, files, research, FarmAdvancements.RANK_TWO, FarmItems.CRYSTAL_CATALYST.get(),
                AdvancementType.GOAL);
        save(saver, files, rankTwo, FarmAdvancements.FIRST_SEQUENCING, FarmBlocks.SEQUENCER.get(), AdvancementType.TASK);
        AdvancementHolder generated = save(saver, files, synthesis, FarmAdvancements.FIRST_GENERATED_CATALYST,
                FarmBlocks.CATALYST_GENERATOR.get(), AdvancementType.TASK);
        save(saver, files, generated, FarmAdvancements.FIRST_RECYCLING, FarmBlocks.RECYCLER.get(), AdvancementType.TASK);
        // le rang III et la chambre suivent le rang II ; la mutation, plus rare, est un defi
        AdvancementHolder rankThree = save(saver, files, rankTwo, FarmAdvancements.RANK_THREE, FarmItems.QUANTUM_MODULE.get(),
                AdvancementType.GOAL);
        AdvancementHolder chamber = save(saver, files, rankTwo, FarmAdvancements.CHAMBER_FORMED, FarmBlocks.FUSION_CHAMBER.get(),
                AdvancementType.TASK);
        AdvancementHolder fusion = save(saver, files, chamber, FarmAdvancements.FIRST_FUSION, FarmBlocks.CONTAINMENT_GLASS.get(),
                AdvancementType.GOAL);
        save(saver, files, fusion, FarmAdvancements.FIRST_MUTATION, FarmItems.UNSTABLE_MATTER.get(), AdvancementType.CHALLENGE);
        // la Technologie Piko suit le rang III ; le Pikoium et l'usine la suivent ; la cellule au reacteur est un defi
        AdvancementHolder piko = save(saver, files, rankThree, FarmAdvancements.PIKO_TECHNOLOGY, FarmBlocks.PIKO_FABRICATOR.get(),
                AdvancementType.GOAL);
        AdvancementHolder pikoium = save(saver, files, piko, FarmAdvancements.FIRST_PIKOIUM, FarmItems.PIKOIUM_INGOT.get(), AdvancementType.GOAL);
        save(saver, files, pikoium, FarmAdvancements.PIKOIUM_REACTOR, FarmItems.PIKOIUM_CELL.get(), AdvancementType.CHALLENGE);
        save(saver, files, piko, FarmAdvancements.FACTORY_FORMED, FarmBlocks.UNIVERSAL_FACTORY.get(), AdvancementType.GOAL);
    }

    private static AdvancementHolder save(Consumer<AdvancementHolder> saver, ExistingFileHelper files, AdvancementHolder parent,
                                          ResourceLocation id, ItemLike icon, AdvancementType type) {
        String key = "advancements." + id.getNamespace() + "." + id.getPath();
        return Advancement.Builder.advancement()
                .parent(parent)
                .display(new ItemStack(icon), Component.translatable(key + ".title"), Component.translatable(key + ".description"), null,
                        type, true, true, false)
                .addCriterion(PikoAdvancements.CRITERION, PikoAdvancements.byCode())
                .save(saver, id, files);
    }
}

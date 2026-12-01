package fr.pikofarm.datagen;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmTags;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class FarmItemTags extends ItemTagsProvider {
    public FarmItemTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
                        CompletableFuture<TagLookup<Block>> blockTags, ExistingFileHelper files) {
        super(output, lookup, blockTags, PikoFarm.MOD_ID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // objets de boss et matieres de fin de jeu de Piko (etiquettes facultatives : Piko peut les renommer). Le celestium en sort
        // il a sa graine et son abeille, et PikoFarm copie ce que font les fermes. L'etoile du Nether en sort aussi :
        // elle se copie au rang III, pour automatiser sa chaine
        var notReplicable = tag(FarmTags.Items.NOT_REPLICABLE).add(Items.DRAGON_EGG);
        for (String m : new String[] {"abyssite", "abyssium", "aurorite", "aurorium", "ardent_celestium"}) {
            for (String kind : new String[] {"ingots", "ores", "raw_materials"}) {
                notReplicable.addOptionalTag(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", kind + "/" + m)));
            }
        }
        tag(FarmTags.Items.CATALYSTS).add(fr.pikofarm.registry.FarmItems.CARBON_CATALYST.get(), fr.pikofarm.registry.FarmItems.CRYSTAL_CATALYST.get(),
                fr.pikofarm.registry.FarmItems.NETHER_CATALYST.get(), fr.pikofarm.registry.FarmItems.STELLAR_CATALYST.get(),
                fr.pikofarm.registry.FarmItems.CRYOGENIC_CATALYST.get(), fr.pikofarm.registry.FarmItems.QUANTUM_CATALYST.get());
        // ce que le desintegrateur reduit en matiere brute
        tag(FarmTags.Items.RECYCLABLE).add(fr.pikofarm.registry.FarmItems.MATTER_WASTE.get(), fr.pikofarm.registry.FarmItems.UNSTABLE_MATTER.get(),
                fr.pikofarm.registry.FarmItems.DNA_WASTE.get());
        tag(FarmTags.Items.DISINTEGRABLE).add(Items.STONE, Items.COBBLESTONE, Items.DEEPSLATE, Items.COBBLED_DEEPSLATE, Items.ANDESITE,
                Items.DIORITE, Items.GRANITE, Items.TUFF, Items.DIRT, Items.GRAVEL, Items.NETHERRACK);
    }
}

package fr.piko.datagen;

import fr.piko.Piko;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoTags;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class PikoItemTags extends ItemTagsProvider {
    public PikoItemTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
                        CompletableFuture<TagLookup<Block>> blockTags, ExistingFileHelper files) {
        super(output, lookup, blockTags, Piko.MOD_ID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        copy(PikoTags.Blocks.ORES_STELLARITE, PikoTags.Items.ORES_STELLARITE);
        copy(PikoTags.Blocks.ORES_NEBULA, PikoTags.Items.ORES_NEBULA);
        copy(PikoTags.Blocks.ORES_ORICHALCUM, PikoTags.Items.ORES_ORICHALCUM);
        copy(PikoTags.Blocks.ORES_ASTRALITE, PikoTags.Items.ORES_ASTRALITE);
        copy(PikoTags.Blocks.STORAGE_BLOCKS_ORICHALCUM, PikoTags.Items.STORAGE_BLOCKS_ORICHALCUM);
        copy(PikoTags.Blocks.STORAGE_BLOCKS_ASTRALITE, PikoTags.Items.STORAGE_BLOCKS_ASTRALITE);
        copy(Tags.Blocks.ORES_IN_GROUND_NETHERRACK, Tags.Items.ORES_IN_GROUND_NETHERRACK);
        copy(Tags.Blocks.SANDS, Tags.Items.SANDS);
        // le four vanilla ne lit que cette etiquette pour la recette du verre (c:sands ne l'alimente pas)
        tag(ItemTags.SMELTS_TO_GLASS).add(fr.piko.registry.StellariaBiomeBlocks.STAR_SAND_ITEM.get());
        // les objets sans monstre : caches de JEI/EMI dans toutes les categories (la liste se vide avec les taches 3 et 4)
        var awaiting = tag(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS);
        fr.piko.registry.StellariaMonsters.AWAITING_THEIR_MONSTER.forEach(item -> awaiting.add(item.get()));
        // Aliments des creatures de Stellaria : viandes et poissons, crus et cuits
        tag(Tags.Items.EGGS).add(fr.piko.registry.StellariaCreatures.STAR_EGG.get());
        tag(Tags.Items.FOODS_RAW_MEAT).add(fr.piko.registry.StellariaCreatures.NEBULA_MUTTON.get(),
                fr.piko.registry.StellariaCreatures.COMET_STEAK.get(), fr.piko.registry.StellariaCreatures.ASTRAL_WING.get());
        tag(Tags.Items.FOODS_COOKED_MEAT).add(fr.piko.registry.StellariaCreatures.COOKED_NEBULA_MUTTON.get(),
                fr.piko.registry.StellariaCreatures.COOKED_COMET_STEAK.get(), fr.piko.registry.StellariaCreatures.COOKED_ASTRAL_WING.get());
        tag(Tags.Items.FOODS_RAW_FISH).add(fr.piko.registry.StellariaCreatures.CLOUDFISH.get());
        tag(Tags.Items.FOODS_COOKED_FISH).add(fr.piko.registry.StellariaCreatures.COOKED_CLOUDFISH.get());
        tag(ItemTags.MEAT).add(fr.piko.registry.StellariaCreatures.NEBULA_MUTTON.get(), fr.piko.registry.StellariaCreatures.COOKED_NEBULA_MUTTON.get(),
                fr.piko.registry.StellariaCreatures.COMET_STEAK.get(), fr.piko.registry.StellariaCreatures.COOKED_COMET_STEAK.get(),
                fr.piko.registry.StellariaCreatures.ASTRAL_WING.get(), fr.piko.registry.StellariaCreatures.COOKED_ASTRAL_WING.get());
        tag(ItemTags.FISHES).add(fr.piko.registry.StellariaCreatures.CLOUDFISH.get(), fr.piko.registry.StellariaCreatures.COOKED_CLOUDFISH.get());
        tag(PikoTags.Items.RAW_MATERIALS_ORICHALCUM).add(PikoItems.RAW_ORICHALCUM.get());
        tag(Tags.Items.RAW_MATERIALS).addTag(PikoTags.Items.RAW_MATERIALS_ORICHALCUM);
        tag(PikoTags.Items.INGOTS_ORICHALCUM).add(PikoItems.ORICHALCUM_INGOT.get());
        tag(PikoTags.Items.INGOTS_STELLAR_STEEL).add(PikoItems.STELLAR_STEEL_INGOT.get());
        tag(PikoTags.Items.INGOTS_NEBULITE).add(PikoItems.NEBULITE_INGOT.get());
        tag(PikoTags.Items.INGOTS_ASTRALIUM).add(PikoItems.ASTRALIUM_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(PikoTags.Items.INGOTS_ORICHALCUM).addTag(PikoTags.Items.INGOTS_STELLAR_STEEL)
                .addTag(PikoTags.Items.INGOTS_NEBULITE).addTag(PikoTags.Items.INGOTS_ASTRALIUM);
        tag(PikoTags.Items.DUSTS_ORICHALCUM).add(PikoItems.ORICHALCUM_DUST.get());
        tag(PikoTags.Items.DUSTS_NEBULA).add(PikoItems.NEBULA_DUST.get());
        tag(Tags.Items.DUSTS).addTag(PikoTags.Items.DUSTS_ORICHALCUM).addTag(PikoTags.Items.DUSTS_NEBULA);
        tag(PikoTags.Items.GEMS_ASTRALITE).add(PikoItems.ASTRALITE_SHARD.get());
        tag(Tags.Items.GEMS).addTag(PikoTags.Items.GEMS_ASTRALITE);
        copy(Tags.Blocks.ORES, Tags.Items.ORES);
        copy(PikoTags.Blocks.ORES_CELESTIUM, PikoTags.Items.ORES_CELESTIUM);
        copy(PikoTags.Blocks.STORAGE_BLOCKS_CELESTIUM, PikoTags.Items.STORAGE_BLOCKS_CELESTIUM);
        copy(PikoTags.Blocks.ORES_AURORITE, PikoTags.Items.ORES_AURORITE);
        copy(PikoTags.Blocks.ORES_ABYSSITE, PikoTags.Items.ORES_ABYSSITE);
        copy(net.minecraft.tags.BlockTags.LOGS, net.minecraft.tags.ItemTags.LOGS);
        copy(net.minecraft.tags.BlockTags.LOGS_THAT_BURN, net.minecraft.tags.ItemTags.LOGS_THAT_BURN); // les buches des bois de Stellaria font du charbon de bois
        copy(net.minecraft.tags.BlockTags.PLANKS, net.minecraft.tags.ItemTags.PLANKS);
        copy(net.minecraft.tags.BlockTags.LEAVES, net.minecraft.tags.ItemTags.LEAVES);
        copy(net.minecraft.tags.BlockTags.SAPLINGS, net.minecraft.tags.ItemTags.SAPLINGS);
        copy(net.minecraft.tags.BlockTags.SMALL_FLOWERS, net.minecraft.tags.ItemTags.SMALL_FLOWERS);
        copy(net.minecraft.tags.BlockTags.STAIRS, net.minecraft.tags.ItemTags.STAIRS);
        copy(net.minecraft.tags.BlockTags.SLABS, net.minecraft.tags.ItemTags.SLABS);
        copy(net.minecraft.tags.BlockTags.WALLS, net.minecraft.tags.ItemTags.WALLS);
        copy(net.minecraft.tags.BlockTags.WOODEN_STAIRS, net.minecraft.tags.ItemTags.WOODEN_STAIRS);
        copy(net.minecraft.tags.BlockTags.WOODEN_SLABS, net.minecraft.tags.ItemTags.WOODEN_SLABS);
        copy(net.minecraft.tags.BlockTags.WOODEN_FENCES, net.minecraft.tags.ItemTags.WOODEN_FENCES);
        copy(net.minecraft.tags.BlockTags.FENCE_GATES, net.minecraft.tags.ItemTags.FENCE_GATES);
        copy(net.minecraft.tags.BlockTags.WOODEN_DOORS, net.minecraft.tags.ItemTags.WOODEN_DOORS);
        copy(net.minecraft.tags.BlockTags.WOODEN_TRAPDOORS, net.minecraft.tags.ItemTags.WOODEN_TRAPDOORS);
        tag(PikoTags.Items.RAW_MATERIALS_CELESTIUM).add(PikoItems.RAW_CELESTIUM.get());
        tag(Tags.Items.RAW_MATERIALS).addTag(PikoTags.Items.RAW_MATERIALS_CELESTIUM);
        tag(PikoTags.Items.INGOTS_CELESTIUM).add(PikoItems.CELESTIUM_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(PikoTags.Items.INGOTS_CELESTIUM);
        tag(PikoTags.Items.GEMS_CELESTIAL_SHARD).add(PikoItems.CELESTIAL_SHARD.get());
        tag(Tags.Items.GEMS).addTag(PikoTags.Items.GEMS_CELESTIAL_SHARD);
        tag(net.minecraft.tags.ItemTags.BEACON_PAYMENT_ITEMS).add(PikoItems.CELESTIUM_INGOT.get());
        // Paliers 6 et 7 : aurorite, alliages, et ce qui fond en essence a la forge
        tag(PikoTags.Items.RAW_MATERIALS_AURORITE).add(PikoItems.RAW_AURORITE.get());
        tag(Tags.Items.RAW_MATERIALS).addTag(PikoTags.Items.RAW_MATERIALS_AURORITE);
        tag(PikoTags.Items.INGOTS_AURORITE).add(PikoItems.AURORITE_INGOT.get());
        tag(PikoTags.Items.INGOTS_ARDENT_CELESTIUM).add(PikoItems.ARDENT_CELESTIUM_INGOT.get());
        tag(PikoTags.Items.INGOTS_AURORIUM).add(PikoItems.AURORIUM_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(PikoTags.Items.INGOTS_AURORITE).addTag(PikoTags.Items.INGOTS_ARDENT_CELESTIUM)
                .addTag(PikoTags.Items.INGOTS_AURORIUM);
        tag(PikoTags.Items.MELTS_TO_GUARDIAN_ESSENCE).add(PikoItems.GUARDIAN_CORE.get());
        tag(PikoTags.Items.MELTS_TO_ARCHON_ESSENCE).add(PikoItems.ARCHON_HALO.get());
        // Palier 8 : abyssite, abyssium, et le coeur du neant qui fond en essence du Leviathan
        tag(PikoTags.Items.RAW_MATERIALS_ABYSSITE).add(PikoItems.RAW_ABYSSITE.get());
        tag(Tags.Items.RAW_MATERIALS).addTag(PikoTags.Items.RAW_MATERIALS_ABYSSITE);
        tag(PikoTags.Items.INGOTS_ABYSSITE).add(PikoItems.ABYSSITE_INGOT.get());
        tag(PikoTags.Items.INGOTS_ABYSSIUM).add(PikoItems.ABYSSIUM_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(PikoTags.Items.INGOTS_ABYSSITE).addTag(PikoTags.Items.INGOTS_ABYSSIUM);
        tag(PikoTags.Items.MELTS_TO_LEVIATHAN_ESSENCE).add(PikoItems.VOID_HEART.get());
        copy(Tags.Blocks.ORES_IN_GROUND_STONE, Tags.Items.ORES_IN_GROUND_STONE);
        copy(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE, Tags.Items.ORES_IN_GROUND_DEEPSLATE);
        copy(PikoTags.Blocks.STORAGE_BLOCKS_STELLARITE, PikoTags.Items.STORAGE_BLOCKS_STELLARITE);
        copy(PikoTags.Blocks.STORAGE_BLOCKS_STEEL, PikoTags.Items.STORAGE_BLOCKS_STEEL);
        copy(Tags.Blocks.STORAGE_BLOCKS, Tags.Items.STORAGE_BLOCKS);

        tag(PikoTags.Items.RAW_MATERIALS_STELLARITE).add(PikoItems.RAW_STELLARITE.get());
        tag(Tags.Items.RAW_MATERIALS).addTag(PikoTags.Items.RAW_MATERIALS_STELLARITE);

        tag(PikoTags.Items.INGOTS_STELLARITE).add(PikoItems.STELLARITE_INGOT.get());
        tag(PikoTags.Items.INGOTS_STEEL).add(PikoItems.STEEL_INGOT.get());
        tag(Tags.Items.INGOTS).addTag(PikoTags.Items.INGOTS_STELLARITE).addTag(PikoTags.Items.INGOTS_STEEL);

        tag(PikoTags.Items.GEMS_NEBULA).add(PikoItems.NEBULA_CRYSTAL.get());
        tag(Tags.Items.GEMS).addTag(PikoTags.Items.GEMS_NEBULA);

        tag(PikoTags.Items.PLATES_STEEL).add(PikoItems.STEEL_PLATE.get());
        tag(PikoTags.Items.PLATES).addTag(PikoTags.Items.PLATES_STEEL);

        tag(PikoTags.Items.DUSTS_IRON).add(PikoItems.IRON_DUST.get());
        tag(PikoTags.Items.DUSTS_GOLD).add(PikoItems.GOLD_DUST.get());
        tag(PikoTags.Items.DUSTS_COPPER).add(PikoItems.COPPER_DUST.get());
        tag(PikoTags.Items.DUSTS_STELLARITE).add(PikoItems.STELLARITE_DUST.get());
        tag(PikoTags.Items.WRENCHES).add(PikoItems.WRENCH.get());

        // L'armure Nova accepte les enchantements d'armure habituels
        tag(ItemTags.HEAD_ARMOR_ENCHANTABLE).add(PikoItems.NOVA_HELMET.get());
        tag(ItemTags.CHEST_ARMOR_ENCHANTABLE).add(PikoItems.NOVA_CHESTPLATE.get());
        tag(ItemTags.LEG_ARMOR_ENCHANTABLE).add(PikoItems.NOVA_LEGGINGS.get());
        tag(ItemTags.FOOT_ARMOR_ENCHANTABLE).add(PikoItems.NOVA_BOOTS.get());
        tag(ItemTags.HEAD_ARMOR).add(PikoItems.NOVA_HELMET.get());
        tag(ItemTags.CHEST_ARMOR).add(PikoItems.NOVA_CHESTPLATE.get());
        tag(ItemTags.LEG_ARMOR).add(PikoItems.NOVA_LEGGINGS.get());
        tag(ItemTags.FOOT_ARMOR).add(PikoItems.NOVA_BOOTS.get());
        // L'armure stellaire aussi, et elle prend les garnitures de la table de forgeron
        tag(ItemTags.HEAD_ARMOR_ENCHANTABLE).add(PikoItems.STELLAR_HELMET.get());
        tag(ItemTags.CHEST_ARMOR_ENCHANTABLE).add(PikoItems.STELLAR_CHESTPLATE.get());
        tag(ItemTags.LEG_ARMOR_ENCHANTABLE).add(PikoItems.STELLAR_LEGGINGS.get());
        tag(ItemTags.FOOT_ARMOR_ENCHANTABLE).add(PikoItems.STELLAR_BOOTS.get());
        tag(ItemTags.HEAD_ARMOR).add(PikoItems.STELLAR_HELMET.get());
        tag(ItemTags.CHEST_ARMOR).add(PikoItems.STELLAR_CHESTPLATE.get());
        tag(ItemTags.LEG_ARMOR).add(PikoItems.STELLAR_LEGGINGS.get());
        tag(ItemTags.FOOT_ARMOR).add(PikoItems.STELLAR_BOOTS.get());
        tag(ItemTags.TRIMMABLE_ARMOR).add(PikoItems.STELLAR_HELMET.get(), PikoItems.STELLAR_CHESTPLATE.get(), PikoItems.STELLAR_LEGGINGS.get(),
                PikoItems.STELLAR_BOOTS.get());
        tag(Tags.Items.TOOLS).addTag(PikoTags.Items.WRENCHES);
        tag(ItemTags.PICKAXES).add(PikoItems.PICKAXE.get(), PikoItems.HAMMER.get());
        tag(ItemTags.AXES).add(PikoItems.AXE.get());
        tag(ItemTags.SHOVELS).add(PikoItems.SHOVEL.get(), PikoItems.EXCAVATOR.get());
        tag(ItemTags.SWORDS).add(PikoItems.SWORD.get());
        tag(Tags.Items.MINING_TOOL_TOOLS).add(PikoItems.PICKAXE.get(), PikoItems.HAMMER.get());
        tag(Tags.Items.MELEE_WEAPON_TOOLS).add(PikoItems.SWORD.get());
        // Les deux terminaux sans fil se portent dans la case « charme » de Curios (tag sans effet si Curios est absent)
        tag(fr.piko.compat.curios.CuriosSlots.CHARM).add(PikoItems.WIRELESS_TERMINAL.get(), PikoItems.WIRELESS_CRAFTING_TERMINAL.get());
        // Reconnue comme cle par Create (tag sans effet si Create est absent)
        tag(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "wrenches"))).add(PikoItems.WRENCH.get());

        tag(Tags.Items.DUSTS).addTag(PikoTags.Items.DUSTS_IRON).addTag(PikoTags.Items.DUSTS_GOLD)
                .addTag(PikoTags.Items.DUSTS_COPPER).addTag(PikoTags.Items.DUSTS_STELLARITE);
    }
}

package fr.piko.datagen;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoTags;
import fr.piko.registry.StellariaBiomeBlocks;
import fr.piko.registry.StellariaWoods;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class PikoBlockTags extends BlockTagsProvider {
    public PikoBlockTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup, ExistingFileHelper files) {
        super(output, lookup, Piko.MOD_ID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(PikoTags.Blocks.ORES_STELLARITE).add(PikoBlocks.STELLARITE_ORE.get(), PikoBlocks.DEEPSLATE_STELLARITE_ORE.get());
        tag(PikoTags.Blocks.ORES_NEBULA).add(PikoBlocks.NEBULA_ORE.get());
        tag(PikoTags.Blocks.ORES_ORICHALCUM).add(PikoBlocks.ORICHALCUM_ORE.get());
        tag(PikoTags.Blocks.ORES_ASTRALITE).add(PikoBlocks.ASTRALITE_ORE.get());
        tag(Tags.Blocks.ORES).addTag(PikoTags.Blocks.ORES_ORICHALCUM).addTag(PikoTags.Blocks.ORES_ASTRALITE);
        tag(Tags.Blocks.ORES_IN_GROUND_NETHERRACK).add(PikoBlocks.ORICHALCUM_ORE.get());
        tag(PikoTags.Blocks.STORAGE_BLOCKS_ORICHALCUM).add(PikoBlocks.ORICHALCUM_BLOCK.get());
        tag(PikoTags.Blocks.STORAGE_BLOCKS_ASTRALITE).add(PikoBlocks.ASTRALITE_BLOCK.get());
        tag(Tags.Blocks.STORAGE_BLOCKS).addTag(PikoTags.Blocks.STORAGE_BLOCKS_ORICHALCUM).addTag(PikoTags.Blocks.STORAGE_BLOCKS_ASTRALITE);
        tag(BlockTags.NEEDS_DIAMOND_TOOL).add(PikoBlocks.ORICHALCUM_ORE.get(), PikoBlocks.ASTRALITE_ORE.get(), PikoBlocks.ASTRALITE_BLOCK.get());
        tag(Tags.Blocks.ORES).addTag(PikoTags.Blocks.ORES_STELLARITE).addTag(PikoTags.Blocks.ORES_NEBULA);
        tag(Tags.Blocks.ORES_IN_GROUND_STONE).add(PikoBlocks.STELLARITE_ORE.get());
        tag(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE).add(PikoBlocks.DEEPSLATE_STELLARITE_ORE.get(), PikoBlocks.NEBULA_ORE.get());

        tag(PikoTags.Blocks.STORAGE_BLOCKS_STELLARITE).add(PikoBlocks.STELLARITE_BLOCK.get());
        tag(PikoTags.Blocks.STORAGE_BLOCKS_STEEL).add(PikoBlocks.STEEL_BLOCK.get());
        tag(Tags.Blocks.STORAGE_BLOCKS).addTag(PikoTags.Blocks.STORAGE_BLOCKS_STELLARITE).addTag(PikoTags.Blocks.STORAGE_BLOCKS_STEEL);

        // Stellaria : bois a la hache, feuilles a la houe, plantes a la main
        java.util.Set<net.minecraft.world.level.block.Block> notPickaxe = java.util.Set.of(PikoBlocks.STARWOOD_LOG.get(),
                PikoBlocks.STARWOOD_PLANKS.get(), PikoBlocks.AURORA_LEAVES.get(), PikoBlocks.STARWOOD_SAPLING.get(),
                PikoBlocks.COMET_FLOWER.get(), PikoBlocks.STELLAR_PORTAL.get(), PikoBlocks.STARWOOD_STAIRS.get(), PikoBlocks.STARWOOD_SLAB.get(),
                PikoBlocks.STARWOOD_FENCE.get(), PikoBlocks.STARWOOD_FENCE_GATE.get(), PikoBlocks.STARWOOD_DOOR.get(),
                PikoBlocks.STARWOOD_TRAPDOOR.get(), PikoBlocks.STAR_GRASS.get(), PikoBlocks.MOON_BLOOM.get(), PikoBlocks.AURORA_VINES.get());
        java.util.Set<net.minecraft.world.level.block.Block> shovelOnly = new java.util.HashSet<>(notPickaxe);
        fr.piko.registry.StellariaBiomeBlocks.SHOVEL_BLOCKS.forEach(block -> shovelOnly.add(block.get()));
        // les bois (hache, houe pour les feuilles) et les lunebaies (a la main) ne se minent pas a la pioche
        StellariaWoods.ALL.forEach(wood -> wood.blocks().forEach(block -> shovelOnly.add(block.get())));
        shovelOnly.add(StellariaBiomeBlocks.MOONBERRY_VINES.get());
        shovelOnly.add(StellariaBiomeBlocks.MOONBERRY_VINES_PLANT.get());
        shovelOnly.add(StellariaBiomeBlocks.NEBULA_VINES.get());
        shovelOnly.add(StellariaBiomeBlocks.NEBULA_FERN.get());
        shovelOnly.add(StellariaBiomeBlocks.SILVERLEAF.get());
        shovelOnly.add(StellariaBiomeBlocks.SUNPETAL.get());
        shovelOnly.add(StellariaBiomeBlocks.SHADE_SHROOM.get());
        shovelOnly.add(StellariaBiomeBlocks.FROST_FERN.get());
        shovelOnly.add(StellariaBiomeBlocks.CINDER_TWIG.get());
        shovelOnly.add(StellariaBiomeBlocks.SKY_ANEMONE.get());
        PikoBlocks.BLOCKS.getEntries().stream().map(block -> block.get())
                .filter(block -> !(block instanceof net.minecraft.world.level.block.LiquidBlock) && !shovelOnly.contains(block))
                .forEach(block -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block));
        tag(BlockTags.MINEABLE_WITH_AXE).add(PikoBlocks.STARWOOD_LOG.get(), PikoBlocks.STARWOOD_PLANKS.get(), PikoBlocks.STARWOOD_STAIRS.get(),
                PikoBlocks.STARWOOD_SLAB.get(), PikoBlocks.STARWOOD_FENCE.get(), PikoBlocks.STARWOOD_FENCE_GATE.get(),
                PikoBlocks.STARWOOD_DOOR.get(), PikoBlocks.STARWOOD_TRAPDOOR.get());
        // Familles de construction : escaliers, dalles et murets se raccordent comme ceux de Minecraft
        tag(BlockTags.STAIRS).add(PikoBlocks.ASTRAL_STONE_STAIRS.get(), PikoBlocks.ASTRAL_BRICK_STAIRS.get(), PikoBlocks.SANCTUARY_BRICK_STAIRS.get());
        tag(BlockTags.SLABS).add(PikoBlocks.ASTRAL_STONE_SLAB.get(), PikoBlocks.ASTRAL_BRICK_SLAB.get(), PikoBlocks.SANCTUARY_BRICK_SLAB.get());
        tag(BlockTags.WALLS).add(PikoBlocks.ASTRAL_STONE_WALL.get(), PikoBlocks.ASTRAL_BRICK_WALL.get(), PikoBlocks.SANCTUARY_BRICK_WALL.get());
        tag(BlockTags.WOODEN_STAIRS).add(PikoBlocks.STARWOOD_STAIRS.get());
        tag(BlockTags.WOODEN_SLABS).add(PikoBlocks.STARWOOD_SLAB.get());
        tag(BlockTags.WOODEN_FENCES).add(PikoBlocks.STARWOOD_FENCE.get());
        tag(BlockTags.FENCE_GATES).add(PikoBlocks.STARWOOD_FENCE_GATE.get());
        tag(BlockTags.WOODEN_DOORS).add(PikoBlocks.STARWOOD_DOOR.get());
        tag(BlockTags.WOODEN_TRAPDOORS).add(PikoBlocks.STARWOOD_TRAPDOOR.get());
        tag(BlockTags.SMALL_FLOWERS).add(PikoBlocks.MOON_BLOOM.get(), StellariaBiomeBlocks.SUNPETAL.get());
        tag(BlockTags.CLIMBABLE).add(PikoBlocks.AURORA_VINES.get());
        tag(BlockTags.REPLACEABLE).add(PikoBlocks.STAR_GRASS.get());
        tag(BlockTags.REPLACEABLE_BY_TREES).add(PikoBlocks.STAR_GRASS.get(), PikoBlocks.AURORA_VINES.get());
        tag(BlockTags.MINEABLE_WITH_HOE).add(PikoBlocks.AURORA_LEAVES.get());
        tag(BlockTags.LOGS).add(PikoBlocks.STARWOOD_LOG.get());
        tag(BlockTags.PLANKS).add(PikoBlocks.STARWOOD_PLANKS.get());
        tag(BlockTags.LEAVES).add(PikoBlocks.AURORA_LEAVES.get());
        tag(BlockTags.SAPLINGS).add(PikoBlocks.STARWOOD_SAPLING.get());
        tag(BlockTags.SMALL_FLOWERS).add(PikoBlocks.COMET_FLOWER.get());
        // L'herbe stellaire porte les plantes (pousses, fleurs) comme la terre
        tag(BlockTags.DIRT).add(PikoBlocks.STELLAR_GRASS.get());
        // Sols des nouveaux biomes : les herbes portent les plantes ; sol et neige se creusent a la pelle ; le sable est un sable (c:sands), son objet fond en verre (PikoItemTags)
        for (var grass : fr.piko.registry.StellariaBiomeBlocks.STONE_GRASSES) {
            tag(BlockTags.DIRT).add(grass.get());
            tag(BlockTags.RABBITS_SPAWNABLE_ON).add(grass.get());
        }
        tag(BlockTags.DIRT).add(fr.piko.registry.StellariaBiomeBlocks.VOID_GRASS.get(), fr.piko.registry.StellariaBiomeBlocks.VOID_SOIL.get());
        for (var block : fr.piko.registry.StellariaBiomeBlocks.SHOVEL_BLOCKS) {
            tag(BlockTags.MINEABLE_WITH_SHOVEL).add(block.get());
        }
        tag(Tags.Blocks.SANDS).add(fr.piko.registry.StellariaBiomeBlocks.STAR_SAND.get());
        // Bois des nouveaux biomes : les etiquettes de Minecraft (recettes vanilla, combustible, charbon de bois, outils)
        for (var wood : StellariaWoods.ALL) {
            tag(BlockTags.LOGS).add(wood.log().get());
            tag(BlockTags.LOGS_THAT_BURN).add(wood.log().get());
            tag(BlockTags.PLANKS).add(wood.planks().get());
            tag(BlockTags.WOODEN_STAIRS).add(wood.stairs().get());
            tag(BlockTags.WOODEN_SLABS).add(wood.slab().get());
            tag(BlockTags.MINEABLE_WITH_AXE).add(wood.log().get(), wood.planks().get(), wood.stairs().get(), wood.slab().get());
            if (wood.leaves() != null) {
                tag(BlockTags.LEAVES).add(wood.leaves().get());
                tag(BlockTags.MINEABLE_WITH_HOE).add(wood.leaves().get());
                tag(BlockTags.SAPLINGS).add(wood.sapling().get());
            }
        }
        // Lunebaies : on y grimpe comme aux lianes des cavernes ; un arbre qui pousse les remplace
        tag(BlockTags.CLIMBABLE).add(StellariaBiomeBlocks.MOONBERRY_VINES.get(), StellariaBiomeBlocks.MOONBERRY_VINES_PLANT.get());
        tag(BlockTags.REPLACEABLE_BY_TREES).add(StellariaBiomeBlocks.MOONBERRY_VINES.get(), StellariaBiomeBlocks.MOONBERRY_VINES_PLANT.get());
        // Bois de nebuleuse : on grimpe aux lianes, un arbre qui pousse remplace lianes et fougere
        tag(BlockTags.CLIMBABLE).add(StellariaBiomeBlocks.NEBULA_VINES.get());
        tag(BlockTags.REPLACEABLE).add(StellariaBiomeBlocks.NEBULA_FERN.get(), StellariaBiomeBlocks.SILVERLEAF.get());
        tag(BlockTags.REPLACEABLE_BY_TREES).add(StellariaBiomeBlocks.NEBULA_VINES.get(), StellariaBiomeBlocks.NEBULA_FERN.get(),
                StellariaBiomeBlocks.SILVERLEAF.get());
        // Biomes sombres : la pousse de pin givre se plante aussi sur la neige d'etoile ; fougere et brindille sont remplacables
        tag(PikoTags.Blocks.FROSTPINE_SOIL).add(StellariaBiomeBlocks.STAR_SNOW.get());
        tag(BlockTags.REPLACEABLE).add(StellariaBiomeBlocks.FROST_FERN.get(), StellariaBiomeBlocks.CINDER_TWIG.get(), StellariaBiomeBlocks.SKY_ANEMONE.get());
        tag(BlockTags.REPLACEABLE_BY_TREES).add(StellariaBiomeBlocks.FROST_FERN.get(), StellariaBiomeBlocks.CINDER_TWIG.get(),
                StellariaBiomeBlocks.SKY_ANEMONE.get());
        tag(BlockTags.CRYSTAL_SOUND_BLOCKS).add(PikoBlocks.SKY_CRYSTAL.get());
        tag(BlockTags.RABBITS_SPAWNABLE_ON).add(PikoBlocks.STELLAR_GRASS.get());
        // Les quatre herbes de Stellaria portent aussi les moutons nebuleux (les autres animaux de pres)
        tag(BlockTags.ANIMALS_SPAWNABLE_ON).add(PikoBlocks.STELLAR_GRASS.get(), StellariaBiomeBlocks.MOONLIT_GRASS.get(),
                StellariaBiomeBlocks.NEBULA_GRASS.get(), StellariaBiomeBlocks.SUNLIT_GRASS.get());
        // Les monstres des biomes sombres : le sol naturel de Stellaria (jamais la plateforme d'arrivee, qui est de briques)
        tag(PikoTags.Blocks.STELLARIA_MONSTER_GROUND).add(StellariaBiomeBlocks.VOID_GRASS.get(), StellariaBiomeBlocks.VOID_SOIL.get(),
                StellariaBiomeBlocks.STAR_SNOW.get(), StellariaBiomeBlocks.STAR_ICE.get(), StellariaBiomeBlocks.STAR_ASH.get(),
                StellariaBiomeBlocks.SCORIA.get());
        tag(PikoTags.Blocks.STELLARIA_ARRIVAL_PLATFORM).add(PikoBlocks.ASTRAL_BRICKS.get(), PikoBlocks.POLISHED_ASTRAL_STONE.get());
        tag(BlockTags.DRAGON_IMMUNE).add(PikoBlocks.SEALED_SANCTUARY_BRICKS.get(), PikoBlocks.SANCTUARY_DOOR.get());
        tag(BlockTags.WITHER_IMMUNE).add(PikoBlocks.SEALED_SANCTUARY_BRICKS.get(), PikoBlocks.SANCTUARY_DOOR.get());
        tag(BlockTags.DRAGON_IMMUNE).add(PikoBlocks.STELLAR_PORTAL.get(), PikoBlocks.STELLAR_ALTAR.get(), PikoBlocks.VOID_ALTAR.get(),
                PikoBlocks.ABYSS_PEDESTAL.get(), PikoBlocks.CROWN_PILLAR.get(), PikoBlocks.CROWN_SOCLE.get(),
                PikoBlocks.HOUR_MARK.get(), PikoBlocks.HOURGLASS_SOCKET.get(), PikoBlocks.DIAL_SOCLE.get(),
                PikoBlocks.ANCHOR_PYLON.get(), PikoBlocks.WELL_ALTAR.get());
        tag(BlockTags.WITHER_IMMUNE).add(PikoBlocks.STELLAR_PORTAL.get(), PikoBlocks.STELLAR_ALTAR.get(), PikoBlocks.VOID_ALTAR.get(),
                PikoBlocks.ABYSS_PEDESTAL.get(), PikoBlocks.CROWN_PILLAR.get(), PikoBlocks.CROWN_SOCLE.get(),
                PikoBlocks.HOUR_MARK.get(), PikoBlocks.HOURGLASS_SOCKET.get(), PikoBlocks.DIAL_SOCLE.get(),
                PikoBlocks.ANCHOR_PYLON.get(), PikoBlocks.WELL_ALTAR.get());
        tag(PikoTags.Blocks.BOSS_COVER).add(PikoBlocks.CROWN_PILLAR.get(), PikoBlocks.ANCHOR_PYLON.get());
        tag(BlockTags.BEACON_BASE_BLOCKS).add(PikoBlocks.CELESTIUM_BLOCK.get());
        tag(PikoTags.Blocks.ORES_CELESTIUM).add(PikoBlocks.CELESTIUM_ORE.get());
        tag(PikoTags.Blocks.STORAGE_BLOCKS_CELESTIUM).add(PikoBlocks.CELESTIUM_BLOCK.get());
        tag(Tags.Blocks.ORES).addTag(PikoTags.Blocks.ORES_CELESTIUM);
        tag(PikoTags.Blocks.ORES_AURORITE).add(PikoBlocks.AURORITE_ORE.get());
        tag(Tags.Blocks.ORES).addTag(PikoTags.Blocks.ORES_AURORITE);
        tag(PikoTags.Blocks.ORES_ABYSSITE).add(PikoBlocks.ABYSSITE_ORE.get());
        tag(Tags.Blocks.ORES).addTag(PikoTags.Blocks.ORES_ABYSSITE);
        tag(Tags.Blocks.STORAGE_BLOCKS).addTag(PikoTags.Blocks.STORAGE_BLOCKS_CELESTIUM);
        tag(BlockTags.NEEDS_DIAMOND_TOOL).add(PikoBlocks.CELESTIUM_ORE.get(), PikoBlocks.CELESTIUM_BLOCK.get(),
                PikoBlocks.STELLAR_PORTAL_FRAME.get());
        // Paliers 6 et 7 : l'aurorite demande le palier 6, l'abyssite le palier 7 (elles sont deja minables a la pioche avec tous les blocs Piko, plus haut).
        // Les outils des paliers inferieurs, vanilla compris, ne recoltent ni ce qui demande le palier 6 ni ce qui demande le 7 ;
        // l'outil du palier 6 ne recolte pas ce qui demande le 7 ; celui du palier 7 recolte tout (comme minecraft:incorrect_for_netherite_tool)
        tag(PikoTags.Blocks.NEEDS_ARDENT_TOOL).add(PikoBlocks.AURORITE_ORE.get());
        tag(PikoTags.Blocks.NEEDS_AURORIUM_TOOL).add(PikoBlocks.ABYSSITE_ORE.get());
        tag(PikoTags.Blocks.INCORRECT_FOR_ARDENT_TOOL).addTag(PikoTags.Blocks.NEEDS_AURORIUM_TOOL);
        tag(PikoTags.Blocks.INCORRECT_FOR_AURORIUM_TOOL);
        for (var incorrect : java.util.List.of(BlockTags.INCORRECT_FOR_WOODEN_TOOL, BlockTags.INCORRECT_FOR_STONE_TOOL, BlockTags.INCORRECT_FOR_IRON_TOOL,
                BlockTags.INCORRECT_FOR_GOLD_TOOL, BlockTags.INCORRECT_FOR_DIAMOND_TOOL, BlockTags.INCORRECT_FOR_NETHERITE_TOOL)) {
            tag(incorrect).addTag(PikoTags.Blocks.NEEDS_ARDENT_TOOL).addTag(PikoTags.Blocks.NEEDS_AURORIUM_TOOL);
        }
        tag(BlockTags.NEEDS_IRON_TOOL).add(
                PikoBlocks.STELLARITE_ORE.get(), PikoBlocks.DEEPSLATE_STELLARITE_ORE.get(), PikoBlocks.NEBULA_ORE.get(),
                PikoBlocks.STELLARITE_BLOCK.get(), PikoBlocks.STEEL_BLOCK.get());
    }
}

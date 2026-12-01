package fr.piko.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Tags communs "c:" partages avec les autres mods (Create, Mekanism...). */
public final class PikoTags {
    public static final class Blocks {
        public static final TagKey<Block> ORES_STELLARITE = common("ores/stellarite");
        public static final TagKey<Block> ORES_NEBULA = common("ores/nebula");
        public static final TagKey<Block> STORAGE_BLOCKS_STELLARITE = common("storage_blocks/stellarite");
        public static final TagKey<Block> STORAGE_BLOCKS_STEEL = common("storage_blocks/steel");
        public static final TagKey<Block> ORES_ORICHALCUM = common("ores/orichalcum");
        public static final TagKey<Block> ORES_ASTRALITE = common("ores/astralite");
        public static final TagKey<Block> STORAGE_BLOCKS_ORICHALCUM = common("storage_blocks/orichalcum");
        public static final TagKey<Block> STORAGE_BLOCKS_ASTRALITE = common("storage_blocks/astralite");
        public static final TagKey<Block> ORES_CELESTIUM = common("ores/celestium");
        public static final TagKey<Block> STORAGE_BLOCKS_CELESTIUM = common("storage_blocks/celestium");
        public static final TagKey<Block> ORES_AURORITE = common("ores/aurorite");
        public static final TagKey<Block> ORES_ABYSSITE = common("ores/abyssite");
        /** Blocs qu'un outil du palier ne recolte pas (comme minecraft:incorrect_for_*_tool) : le minage des paliers 6 et 7 en depend. */
        public static final TagKey<Block> INCORRECT_FOR_ARDENT_TOOL = piko("incorrect_for_ardent_tool");
        public static final TagKey<Block> INCORRECT_FOR_AURORIUM_TOOL = piko("incorrect_for_aurorium_tool");
        /** Blocs qui demandent un outil d'un palier au moins egal (comme minecraft:needs_*_tool). */
        public static final TagKey<Block> NEEDS_ARDENT_TOOL = piko("needs_ardent_tool");
        public static final TagKey<Block> NEEDS_AURORIUM_TOOL = piko("needs_aurorium_tool");

        /** Blocs qui abritent d'un boss (les piliers de la Couronne celeste) : un mur ordinaire ne couvre pas. */
        public static final TagKey<Block> BOSS_COVER = piko("boss_cover");
        /** Sols ou la pousse de pin givre se plante en plus de la terre : la neige d'etoile. */
        public static final TagKey<Block> FROSTPINE_SOIL = piko("frostpine_soil");
        /** Sols naturels ou les monstres de Stellaria apparaissent : herbe et terre du neant, neige et glace d'etoile, cendre d'etoile, scorie. */
        public static final TagKey<Block> STELLARIA_MONSTER_GROUND = piko("stellaria_monster_ground");
        /** Les briques de la plateforme d'arrivee : ni monstre ni meteorite n'y apparait. */
        public static final TagKey<Block> STELLARIA_ARRIVAL_PLATFORM = piko("stellaria_arrival_platform");

        private static TagKey<Block> common(String path) {
            return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", path));
        }

        private static TagKey<Block> piko(String path) {
            return TagKey.create(Registries.BLOCK, fr.piko.Piko.id(path));
        }
    }

    public static final class Items {
        public static final TagKey<Item> ORES_STELLARITE = common("ores/stellarite");
        public static final TagKey<Item> ORES_NEBULA = common("ores/nebula");
        public static final TagKey<Item> STORAGE_BLOCKS_STELLARITE = common("storage_blocks/stellarite");
        public static final TagKey<Item> STORAGE_BLOCKS_STEEL = common("storage_blocks/steel");
        public static final TagKey<Item> RAW_MATERIALS_STELLARITE = common("raw_materials/stellarite");
        public static final TagKey<Item> INGOTS_STELLARITE = common("ingots/stellarite");
        public static final TagKey<Item> INGOTS_STEEL = common("ingots/steel");
        public static final TagKey<Item> GEMS_NEBULA = common("gems/nebula");
        public static final TagKey<Item> PLATES = common("plates");
        public static final TagKey<Item> PLATES_STEEL = common("plates/steel");
        public static final TagKey<Item> DUSTS_IRON = common("dusts/iron");
        public static final TagKey<Item> DUSTS_GOLD = common("dusts/gold");
        public static final TagKey<Item> DUSTS_COPPER = common("dusts/copper");
        public static final TagKey<Item> DUSTS_STELLARITE = common("dusts/stellarite");
        public static final TagKey<Item> WRENCHES = common("tools/wrench");
        public static final TagKey<Item> ORES_ORICHALCUM = common("ores/orichalcum");
        public static final TagKey<Item> ORES_ASTRALITE = common("ores/astralite");
        public static final TagKey<Item> STORAGE_BLOCKS_ORICHALCUM = common("storage_blocks/orichalcum");
        public static final TagKey<Item> STORAGE_BLOCKS_ASTRALITE = common("storage_blocks/astralite");
        public static final TagKey<Item> RAW_MATERIALS_ORICHALCUM = common("raw_materials/orichalcum");
        public static final TagKey<Item> INGOTS_ORICHALCUM = common("ingots/orichalcum");
        public static final TagKey<Item> DUSTS_ORICHALCUM = common("dusts/orichalcum");
        public static final TagKey<Item> GEMS_ASTRALITE = common("gems/astralite");
        public static final TagKey<Item> DUSTS_NEBULA = common("dusts/nebula");
        public static final TagKey<Item> INGOTS_STELLAR_STEEL = common("ingots/stellar_steel");
        public static final TagKey<Item> INGOTS_NEBULITE = common("ingots/nebulite");
        public static final TagKey<Item> INGOTS_ASTRALIUM = common("ingots/astralium");
        public static final TagKey<Item> ORES_CELESTIUM = common("ores/celestium");
        public static final TagKey<Item> STORAGE_BLOCKS_CELESTIUM = common("storage_blocks/celestium");
        public static final TagKey<Item> RAW_MATERIALS_CELESTIUM = common("raw_materials/celestium");
        public static final TagKey<Item> INGOTS_CELESTIUM = common("ingots/celestium");
        /** L'eclat celeste, la matiere de sa graine de Mystical Agriculture (autel d'infusion). */
        public static final TagKey<Item> GEMS_CELESTIAL_SHARD = common("gems/celestial_shard");
        public static final TagKey<Item> ORES_AURORITE = common("ores/aurorite");
        public static final TagKey<Item> RAW_MATERIALS_AURORITE = common("raw_materials/aurorite");
        public static final TagKey<Item> INGOTS_AURORITE = common("ingots/aurorite");
        public static final TagKey<Item> INGOTS_ARDENT_CELESTIUM = common("ingots/ardent_celestium");
        public static final TagKey<Item> INGOTS_AURORIUM = common("ingots/aurorium");
        public static final TagKey<Item> ORES_ABYSSITE = common("ores/abyssite");
        public static final TagKey<Item> RAW_MATERIALS_ABYSSITE = common("raw_materials/abyssite");
        public static final TagKey<Item> INGOTS_ABYSSITE = common("ingots/abyssite");
        public static final TagKey<Item> INGOTS_ABYSSIUM = common("ingots/abyssium");
        /** Ce qui fond en essence du gardien / de l'Archonte / du Leviathan a la forge (288 mB l'objet de boss). */
        public static final TagKey<Item> MELTS_TO_GUARDIAN_ESSENCE = piko("melts_to/guardian_essence");
        public static final TagKey<Item> MELTS_TO_ARCHON_ESSENCE = piko("melts_to/archon_essence");
        public static final TagKey<Item> MELTS_TO_LEVIATHAN_ESSENCE = piko("melts_to/leviathan_essence");

        private static TagKey<Item> common(String path) {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
        }

        private static TagKey<Item> piko(String path) {
            return TagKey.create(Registries.ITEM, fr.piko.Piko.id(path));
        }
    }

    private PikoTags() {}
}

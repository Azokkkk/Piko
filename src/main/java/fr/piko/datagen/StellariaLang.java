package fr.piko.datagen;

import fr.piko.registry.PikoItems;
import fr.piko.registry.StellariaWoods;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;

/** Textes de Stellaria, du portail stellaire et des teleporteurs (francais, anglais). */
final class StellariaLang {
    interface Keys {
        void key(String key, String fr, String en);
    }

    interface Items {
        void item(Supplier<? extends Item> item, String fr, String en);
    }

    private StellariaLang() {}

    /**
     * Les noms des blocs d'un bois, sur le modele de Minecraft : « Bûche de chêne », « Escalier en chêne ». {@code of} et {@code in}
     * portent l'article (« de saule lunaire », « en saule lunaire ») ; feuilles et pousse seulement si le bois en a.
     */
    private static void wood(Items i, StellariaWoods.WoodSet wood, String of, String in, String en) {
        i.item(() -> wood.log().get().asItem(), "Bûche " + of, en + " Log");
        i.item(() -> wood.planks().get().asItem(), "Planches " + of, en + " Planks");
        if (wood.leaves() != null) {
            i.item(() -> wood.leaves().get().asItem(), "Feuilles " + of, en + " Leaves");
            i.item(() -> wood.sapling().get().asItem(), "Pousse " + of, en + " Sapling");
        }
        i.item(() -> wood.stairs().get().asItem(), "Escalier " + in, en + " Stairs");
        i.item(() -> wood.slab().get().asItem(), "Dalle " + in, en + " Slab");
    }

    static void add(Keys k, Items i) {
        i.item(PikoItems.ASTRAL_STONE, "Pierre astrale", "Astral Stone");
        i.item(PikoItems.ASTRAL_BRICKS, "Briques astrales", "Astral Bricks");
        i.item(PikoItems.STELLAR_GRASS, "Herbe stellaire", "Stellar Grass");
        i.item(fr.piko.registry.StellariaBiomeBlocks.MOONLIT_GRASS_ITEM, "Herbe lunaire", "Moonlit Grass");
        i.item(fr.piko.registry.StellariaBiomeBlocks.NEBULA_GRASS_ITEM, "Herbe de nébuleuse", "Nebula Grass");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SUNLIT_GRASS_ITEM, "Herbe solaire", "Sunlit Grass");
        i.item(fr.piko.registry.StellariaBiomeBlocks.VOID_GRASS_ITEM, "Herbe du néant", "Void Grass");
        i.item(fr.piko.registry.StellariaBiomeBlocks.VOID_SOIL_ITEM, "Terre du néant", "Void Soil");
        i.item(fr.piko.registry.StellariaBiomeBlocks.STAR_SAND_ITEM, "Sable d'étoile", "Star Sand");
        i.item(fr.piko.registry.StellariaBiomeBlocks.STAR_SNOW_ITEM, "Neige d'étoile", "Star Snow");
        i.item(fr.piko.registry.StellariaBiomeBlocks.STAR_ICE_ITEM, "Glace d'étoile", "Star Ice");
        i.item(fr.piko.registry.StellariaBiomeBlocks.STAR_ASH_ITEM, "Cendre d'étoile", "Star Ash");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SCORIA_ITEM, "Scorie", "Scoria");
        i.item(fr.piko.registry.StellariaBiomeBlocks.EMBER_ASH_ITEM, "Cendre ardente", "Ember Ash");
        i.item(fr.piko.registry.StellariaMonsters.SHADOW_SHARD, "Éclat d'ombre", "Shadow Shard");
        i.item(fr.piko.registry.StellariaMonsters.FROST_SHARD, "Éclat de givre", "Frost Shard");
        i.item(fr.piko.registry.StellariaMonsters.STAR_EMBER, "Braise d'astre", "Star Ember");
        i.item(fr.piko.registry.StellariaMonsters.STELLAR_SORBET, "Sorbet stellaire", "Stellar Sorbet");
        i.item(fr.piko.registry.StellariaMonsters.VOID_LANTERN_ITEM, "Lanterne du néant", "Void Lantern");
        wood(i, StellariaWoods.MOONWILLOW, "de saule lunaire", "en saule lunaire", "Moonwillow");
        wood(i, StellariaWoods.NEBULWOOD, "de nébulier", "en nébulier", "Nebulwood");
        wood(i, StellariaWoods.SUNWOOD, "d'arbre solaire", "en arbre solaire", "Sunwood");
        wood(i, StellariaWoods.SHADEWOOD, "de bois d'ombre", "en bois d'ombre", "Shadewood");
        wood(i, StellariaWoods.FROSTPINE, "de pin givré", "en pin givré", "Frostpine");
        wood(i, StellariaWoods.CHARWOOD, "de bois calciné", "en bois calciné", "Charwood");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SHADE_SHROOM_ITEM, "Champignon d'ombre", "Shade Shroom");
        i.item(fr.piko.registry.StellariaBiomeBlocks.FROST_FERN_ITEM, "Fougère de givre", "Frost Fern");
        i.item(fr.piko.registry.StellariaBiomeBlocks.CINDER_TWIG_ITEM, "Brindille calcinée", "Cinder Twig");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SKY_CORAL_PINK_ITEM, "Corail céleste rose", "Pink Sky Coral");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SKY_CORAL_TEAL_ITEM, "Corail céleste sarcelle", "Teal Sky Coral");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SKY_CORAL_LILAC_ITEM, "Corail céleste lilas", "Lilac Sky Coral");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SKY_ANEMONE_ITEM, "Anémone céleste", "Sky Anemone");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SUNFRUIT, "Fruit solaire", "Sun Fruit");
        i.item(fr.piko.registry.StellariaCreatures.NEBULA_MUTTON, "Gigot nébuleux cru", "Raw Nebula Mutton");
        i.item(fr.piko.registry.StellariaCreatures.COOKED_NEBULA_MUTTON, "Gigot nébuleux cuit", "Cooked Nebula Mutton");
        i.item(fr.piko.registry.StellariaCreatures.COMET_STEAK, "Steak de comète cru", "Raw Comet Steak");
        i.item(fr.piko.registry.StellariaCreatures.COOKED_COMET_STEAK, "Steak de comète cuit", "Cooked Comet Steak");
        i.item(fr.piko.registry.StellariaCreatures.ASTRAL_WING, "Aile astrale crue", "Raw Astral Wing");
        i.item(fr.piko.registry.StellariaCreatures.COOKED_ASTRAL_WING, "Aile astrale cuite", "Cooked Astral Wing");
        i.item(fr.piko.registry.StellariaCreatures.CLOUDFISH, "Poisson des nues cru", "Raw Cloudfish");
        i.item(fr.piko.registry.StellariaCreatures.COOKED_CLOUDFISH, "Poisson des nues cuit", "Cooked Cloudfish");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SUNPETAL_ITEM, "Pétale-soleil", "Sun Petal");
        i.item(fr.piko.registry.StellariaBiomeBlocks.NEBULA_VINES_ITEM, "Lianes nébuleuses", "Nebula Vines");
        i.item(fr.piko.registry.StellariaBiomeBlocks.NEBULA_FERN_ITEM, "Fougère nébuleuse", "Nebula Fern");
        i.item(fr.piko.registry.StellariaBiomeBlocks.SILVERLEAF_ITEM, "Herbe argentée", "Silverleaf Grass");
        i.item(fr.piko.registry.StellariaBiomeBlocks.MOONBERRIES, "Lunebaies", "Moonberries");
        k.key("block.piko.moonberry_vines", "Lianes à lunebaies", "Moonberry Vines");
        k.key("block.piko.moonberry_vines_plant", "Plante de lianes à lunebaies", "Moonberry Vines Plant");
        i.item(PikoItems.STARWOOD_LOG, "Bûche d'astre", "Starwood Log");
        i.item(PikoItems.STARWOOD_PLANKS, "Planches d'astre", "Starwood Planks");
        i.item(PikoItems.AURORA_LEAVES, "Feuilles d'aurore", "Aurora Leaves");
        i.item(PikoItems.STARWOOD_SAPLING, "Pousse d'astre", "Starwood Sapling");
        i.item(PikoItems.COMET_FLOWER, "Fleur de comète", "Comet Flower");
        i.item(PikoItems.SKY_CRYSTAL, "Cristal céleste", "Sky Crystal");
        i.item(PikoItems.CELESTIUM_ORE, "Minerai de célestium", "Celestium Ore");
        i.item(PikoItems.CELESTIUM_BLOCK, "Bloc de célestium", "Block of Celestium");
        i.item(PikoItems.AURORITE_ORE, "Minerai d'aurorite", "Aurorite Ore");
        i.item(PikoItems.ABYSSITE_ORE, "Minerai d'abyssite", "Abyssite Ore");
        i.item(PikoItems.STELLAR_ALTAR, "Autel stellaire", "Stellar Altar");
        i.item(PikoItems.VOID_ALTAR, "Autel du néant", "Void Altar");
        i.item(PikoItems.ABYSS_PEDESTAL, "Socle de l'abîme", "Abyss Pedestal");
        i.item(PikoItems.CROWN_PILLAR, "Pilier de la Couronne", "Crown Pillar");
        i.item(PikoItems.CROWN_SOCLE, "Socle de la Couronne", "Crown Socle");
        i.item(PikoItems.HOUR_MARK, "Marque d'heure", "Hour Mark");
        i.item(PikoItems.HOURGLASS_SOCKET, "Socle de sablier", "Hourglass Socket");
        i.item(PikoItems.DIAL_SOCLE, "Socle du cadran", "Dial Socle");
        i.item(PikoItems.HORIZON_STONE, "Pierre d'horizon", "Horizon Stone");
        i.item(PikoItems.ANCHOR_PYLON, "Pylône d'ancrage", "Anchor Pylon");
        i.item(PikoItems.WELL_ALTAR, "Autel du puits", "Well Altar");
        i.item(PikoItems.GUARDIAN_TROPHY, "Trophée du Gardien", "Guardian Trophy");
        i.item(PikoItems.STELLAR_PORTAL_FRAME, "Cadre de portail stellaire", "Stellar Portal Frame");
        i.item(PikoItems.STELLAR_PORTAL_CONTROLLER, "Contrôleur de portail stellaire", "Stellar Portal Controller");
        i.item(PikoItems.TELEPORTER, "Téléporteur", "Teleporter");
        k.key("block.piko.stellar_portal", "Portail stellaire", "Stellar Portal");
        i.item(PikoItems.RAW_CELESTIUM, "Célestium brut", "Raw Celestium");
        i.item(PikoItems.CELESTIUM_INGOT, "Lingot de célestium", "Celestium Ingot");
        i.item(PikoItems.CELESTIAL_SHARD, "Éclat céleste", "Celestial Shard");
        i.item(PikoItems.STAR_JELLY, "Gelée stellaire", "Star Jelly");
        i.item(PikoItems.SUMMONING_CRYSTAL, "Cristal d'appel", "Summoning Crystal");
        i.item(PikoItems.GUARDIAN_CORE, "Noyau du Gardien", "Guardian Core");
        i.item(PikoItems.ARDENT_CELESTIUM_INGOT, "Lingot de célestium ardent", "Ardent Celestium Ingot");
        i.item(PikoItems.AURORIUM_INGOT, "Lingot d'aurorium", "Aurorium Ingot");
        i.item(PikoItems.RAW_AURORITE, "Aurorite brute", "Raw Aurorite");
        i.item(PikoItems.AURORITE_INGOT, "Lingot d'aurorite", "Aurorite Ingot");
        i.item(PikoItems.ARCHON_HALO, "Halo de l'Archonte", "Archon's Halo");
        i.item(PikoItems.ABYSSIUM_INGOT, "Lingot d'abyssium", "Abyssium Ingot");
        i.item(PikoItems.RAW_ABYSSITE, "Abyssite brute", "Raw Abyssite");
        i.item(PikoItems.ABYSSITE_INGOT, "Lingot d'abyssite", "Abyssite Ingot");
        i.item(PikoItems.VOID_HEART, "Cœur du néant", "Void Heart");
        i.item(PikoItems.ARCHON_TROPHY, "Trophée de l'Archonte", "Archon Trophy");
        i.item(PikoItems.LEVIATHAN_TROPHY, "Trophée du Léviathan", "Leviathan Trophy");
        i.item(PikoItems.STAR_PRAYER, "Prière des astres", "Starlit Prayer");
        i.item(PikoItems.DYING_STAR_TROPHY, "Trophée de l'Étoile", "Dying Star Trophy");
        i.item(PikoItems.CHRONARCH_TROPHY, "Trophée du Chronarque", "Chronarch Trophy");
        i.item(PikoItems.STAR_DEVOURER_TROPHY, "Trophée du Dévoreur", "Star Devourer Trophy");
        i.item(PikoItems.STAR_KEY, "Clé des astres", "Star Key");
        i.item(PikoItems.PRAYER_ORB, "Orbe de prière", "Prayer Orb");
        i.item(PikoItems.VOID_LURE, "Appât du néant", "Void Lure");
        i.item(PikoItems.NOVA_RELIC, "Relique Nova", "Nova Relic");
        i.item(PikoItems.AFTERSTRIKE_RELIC, "Relique Contretemps", "Afterstrike Relic");
        i.item(PikoItems.HORIZON_RELIC, "Relique Horizon", "Horizon Relic");
        i.item(PikoItems.VOID_SCALE, "Écaille du néant", "Void Scale");
        i.item(PikoItems.VOID_VEIL, "Voile du néant", "Void Veil");
        k.key("tooltip.piko.void_veil", "Contre l'Étoile mourante : la chaleur monte deux fois moins vite. Marche depuis l'inventaire.",
                "Against the Dying Star: heat rises half as fast. Works from the inventory.");
        k.key("jei.piko.info.void_veil", "Contre l'Étoile mourante, la chaleur monte deux fois moins vite. Le voile marche depuis n'importe quelle case de l'inventaire. Les écailles du néant viennent du Léviathan du néant : il en laisse 2 à chaque joueur qui l'a combattu. Il faut 4 écailles et 4 lingots d'abyssium.",
                "Against the Dying Star, heat rises half as fast. The veil works from any inventory slot. Void scales come from the Void Leviathan: it leaves 2 to every player who fought it. It takes 4 scales and 4 abyssium ingots.");
        i.item(PikoItems.WHITE_DWARF_ASH, "Cendre de naine blanche", "White Dwarf Ash");
        i.item(PikoItems.ASH_HOURGLASS, "Sablier de cendre", "Ash Hourglass");
        i.item(PikoItems.STAR_WINDER, "Remontoir des astres", "Star Winder");
        k.key("tooltip.piko.ash_hourglass", "Contre le Chronarque : la stase ne dure qu'une seconde. Marche depuis l'inventaire.",
                "Against the Chronarch: stasis lasts only one second. Works from the inventory.");
        k.key("jei.piko.info.white_dwarf_ash", "L'Étoile mourante en laisse 2 à chaque joueur qui l'a combattue. 4 cendres, 2 lingots d'abyssium et 1 verre font un sablier de cendre ; 2 cendres, 4 lingots d'abyssium et 1 horloge font un remontoir des astres.",
                "The Dying Star leaves 2 to every player who fought it. 4 ashes, 2 abyssium ingots and 1 glass make an Ash Hourglass; 2 ashes, 4 abyssium ingots and 1 clock make a Star Winder.");
        k.key("jei.piko.info.ash_hourglass", "Contre le Chronarque, la stase ne dure qu'une seconde au lieu de quatre. Le sablier marche depuis n'importe quelle case de l'inventaire. Il faut 4 cendres de naine blanche, 2 lingots d'abyssium et 1 verre.",
                "Against the Chronarch, stasis lasts only one second instead of four. The hourglass works from any inventory slot. It takes 4 white dwarf ashes, 2 abyssium ingots and 1 glass.");
        k.key("jei.piko.info.star_winder", "Sur le socle du Cadran des astres, qui flotte sous la Couronne céleste et que l'astrolabe trouve. Il faut 2 cendres de naine blanche, 4 lingots d'abyssium et 1 horloge.",
                "On the socle of the Star Dial, which floats below the Celestial Crown and which the Astrolabe finds. It takes 2 white dwarf ashes, 4 abyssium ingots and 1 clock.");
        i.item(PikoItems.ETERNITY_COG, "Rouage d'éternité", "Eternity Cog");
        i.item(PikoItems.ETERNITY_ANCHOR, "Ancre d'éternité", "Eternity Anchor");
        i.item(PikoItems.CAPTIVE_STAR, "Étoile captive", "Captive Star");
        k.key("tooltip.piko.eternity_anchor", "Contre le Dévoreur d'étoiles : l'attraction est deux fois moins forte (la singularité t'amène du bord à l'horizon en environ 3,5\u00a0s au lieu de 2, en marchant contre ; le pylône allumé reste le seul refuge sûr). Marche depuis l'inventaire.",
                "Against the Star Devourer: the pull is half as strong (the singularity drags you from the edge to the horizon in about 3.5\u00a0s instead of 2, walking against it; the lit pylon remains the only safe refuge). Works from the inventory.");
        k.key("jei.piko.info.eternity_cog", "Le Chronarque en laisse 2 à chaque joueur qui l'a combattu. Les rouages servent à fabriquer l'ancre d'éternité (4 rouages) et l'étoile captive (2 rouages).",
                "The Chronarch leaves 2 to every player who fought it. Cogs make the Eternity Anchor (4 cogs) and the Captive Star (2 cogs).");
        k.key("jei.piko.info.eternity_anchor", "Contre le Dévoreur d'étoiles, l'attraction est deux fois moins forte, en l'air, en dernière phase et pendant la singularité aussi : la singularité t'amène alors du bord à l'horizon en environ 3,5\u00a0s au lieu de 2, en marchant contre. Le pylône allumé reste le seul refuge sûr. L'ancre marche depuis n'importe quelle case de l'inventaire. Il faut 4 rouages d'éternité, 4 lingots d'abyssium et 1 enclume.",
                "Against the Star Devourer, the pull is half as strong, in the air, in the last phase and during the singularity too: the singularity then drags you from the edge to the horizon in about 3.5\u00a0s instead of 2, walking against it. The lit pylon remains the only safe refuge. The anchor works from any inventory slot. It takes 4 eternity cogs, 4 abyssium ingots and 1 anvil.");
        k.key("jei.piko.info.captive_star", "Elle se pose sur l'autel du Puits, au fond de Stellaria, sous les îles : l'astrolabe le trouve. Il faut 2 rouages d'éternité, 4 lingots d'abyssium et 1 étoile du Nether.",
                "It is set on the altar of the Well, deep in Stellaria below the islands, which the Astrolabe finds. It takes 2 eternity cogs, 4 abyssium ingots and 1 nether star.");
        k.key("tooltip.piko.relic_item", "Se pose à l'autel d'imprégnation, sur une épée en abyssium.", "Set at the Infusion Altar, on an abyssium sword.");
        k.key("tooltip.piko.relic", "Relique : %s", "Relic: %s");
        k.key("tooltip.piko.relic.unknown", "Relique inconnue (%s)", "Unknown relic (%s)");
        k.key("relic.piko.afterstrike", "Contretemps", "Afterstrike");
        k.key("relic.piko.afterstrike.desc", "Chaque coup garde 30\u00a0% de ses dégâts, qui éclatent 2\u00a0secondes plus tard.",
                "Each hit stores 30% of its damage, which bursts 2\u00a0seconds later.");
        k.key("relic.piko.horizon", "Horizon", "Horizon");
        k.key("relic.piko.horizon.desc", "Chaque coup rend 10\u00a0% de ses dégâts, 4\u00a0PV au plus. Le dixième coup ouvre un puits qui attire les monstres proches.",
                "Each hit heals 10% of its damage, 4\u00a0HP at most. Every tenth hit opens a well that pulls nearby monsters in.");
        k.key("relic.piko.nova", "Nova", "Nova");
        k.key("relic.piko.nova.desc", "Un coup chargé fait éclater du feu stellaire autour de la cible.", "A charged hit bursts starfire around the target.");
        // Liquides des paliers 6 et 7 : type, bloc et seau (les essences ne servent qu'aux alliages de la forge)
        fluid(k, "molten_celestium", "Célestium en fusion", "Molten Celestium", "Seau de célestium en fusion", "Molten Celestium Bucket");
        fluid(k, "molten_aurorite", "Aurorite en fusion", "Molten Aurorite", "Seau d'aurorite en fusion", "Molten Aurorite Bucket");
        fluid(k, "molten_ardent_celestium", "Célestium ardent en fusion", "Molten Ardent Celestium", "Seau de célestium ardent en fusion",
                "Molten Ardent Celestium Bucket");
        fluid(k, "molten_aurorium", "Aurorium en fusion", "Molten Aurorium", "Seau d'aurorium en fusion", "Molten Aurorium Bucket");
        fluid(k, "guardian_essence", "Essence du gardien", "Guardian Essence", "Seau d'essence du gardien", "Guardian Essence Bucket");
        fluid(k, "archon_essence", "Essence de l'Archonte", "Archon Essence", "Seau d'essence de l'Archonte", "Archon Essence Bucket");
        // Palier 8 : l'abyssite et l'abyssium fondus, et l'essence du Leviathan (elle aussi ne sert qu'a l'alliage)
        fluid(k, "molten_abyssite", "Abyssite en fusion", "Molten Abyssite", "Seau d'abyssite en fusion", "Molten Abyssite Bucket");
        fluid(k, "molten_abyssium", "Abyssium en fusion", "Molten Abyssium", "Seau d'abyssium en fusion", "Molten Abyssium Bucket");
        fluid(k, "leviathan_essence", "Essence du Léviathan", "Leviathan Essence", "Seau d'essence du Léviathan", "Leviathan Essence Bucket");
        i.item(PikoItems.TELEPORT_CARD, "Carte de téléportation", "Teleport Card");
        i.item(PikoItems.NAVIGATION_CARD, "Carte de navigation stellaire", "Stellar Navigation Card");
        i.item(PikoItems.STAR_JELLYFISH_SPAWN_EGG, "Œuf d'apparition de méduse stellaire", "Star Jellyfish Spawn Egg");
        i.item(PikoItems.METEORITE_SPAWN_EGG, "Œuf d'apparition de météorite vagabonde", "Wandering Meteorite Spawn Egg");
        i.item(PikoItems.STELLAR_GUARDIAN_SPAWN_EGG, "Œuf d'apparition de Gardien stellaire", "Stellar Guardian Spawn Egg");

        i.item(PikoItems.SANCTUARY_BRICKS, "Briques du sanctuaire", "Sanctuary Bricks");
        i.item(PikoItems.ABYSS_BRICKS, "Briques de l'abîme", "Abyss Bricks");
        i.item(PikoItems.SEALED_SANCTUARY_BRICKS, "Briques scellées du sanctuaire", "Sealed Sanctuary Bricks");
        i.item(PikoItems.SANCTUARY_DOOR, "Porte du sanctuaire", "Sanctuary Door");
        i.item(PikoItems.STELLAR_LANTERN, "Lanterne stellaire", "Stellar Lantern");
        i.item(PikoItems.SANCTUARY_KEY, "Clé du sanctuaire", "Sanctuary Key");
        i.item(PikoItems.ASTROLABE, "Astrolabe", "Astrolabe");
        i.item(PikoItems.STELLAR_SCEPTER, "Sceptre stellaire", "Stellar Scepter");
        i.item(PikoItems.SENTINEL_SPAWN_EGG, "Œuf d'apparition de sentinelle stellaire", "Stellar Sentinel Spawn Egg");
        i.item(PikoItems.SKY_WHALE_SPAWN_EGG, "Œuf d'apparition de baleine céleste", "Sky Whale Spawn Egg");
        i.item(PikoItems.MOON_RABBIT_SPAWN_EGG, "Œuf d'apparition de lapin lunaire", "Moon Rabbit Spawn Egg");
        i.item(fr.piko.registry.StellariaCreatures.NEBULA_SHEEP_SPAWN_EGG, "Œuf d'apparition de mouton nébuleux", "Nebula Sheep Spawn Egg");
        i.item(fr.piko.registry.StellariaCreatures.COMET_COW_SPAWN_EGG, "Œuf d'apparition de vache-comète", "Comet Cow Spawn Egg");
        i.item(fr.piko.registry.StellariaCreatures.ASTRAL_CHICKEN_SPAWN_EGG, "Œuf d'apparition de poule astrale", "Astral Chicken Spawn Egg");
        i.item(fr.piko.registry.StellariaCreatures.CLOUDFISH_SPAWN_EGG, "Œuf d'apparition de poisson des nues", "Cloudfish Spawn Egg");
        i.item(fr.piko.registry.StellariaMonsters.VOID_PROWLER_SPAWN_EGG, "Œuf d'apparition de rôdeur du néant", "Void Prowler Spawn Egg");
        i.item(fr.piko.registry.StellariaMonsters.FROST_SPECTRE_SPAWN_EGG, "Œuf d'apparition de spectre de givre", "Frost Spectre Spawn Egg");
        i.item(fr.piko.registry.StellariaMonsters.SCORIA_GOLEM_SPAWN_EGG, "Œuf d'apparition de golem de scorie", "Scoria Golem Spawn Egg");
        i.item(fr.piko.registry.StellariaCreatures.STAR_EGG, "Œuf d'étoile", "Star Egg");
        i.item(fr.piko.registry.StellariaCreatures.STAR_MILK_BUCKET, "Seau de lait d'étoile", "Star Milk Bucket");
        i.item(PikoItems.STELLAR_MERCHANT_SPAWN_EGG, "Œuf d'apparition de marchand stellaire", "Stellar Merchant Spawn Egg");
        // Sous-titres des sons de Stellaria
        k.key("subtitles.piko.whale_song", "Une baleine céleste chante", "Sky whale sings");
        k.key("subtitles.piko.jellyfish_chime", "Une méduse stellaire tinte", "Star jellyfish chimes");
        k.key("subtitles.piko.sentinel_hum", "Une sentinelle bourdonne", "Sentinel hums");
        k.key("subtitles.piko.sentinel_shoot", "Une sentinelle tire", "Sentinel shoots");
        k.key("subtitles.piko.sentinel_hurt", "Une sentinelle est touchée", "Sentinel hurts");
        k.key("subtitles.piko.sentinel_death", "Une sentinelle s'éteint", "Sentinel shuts down");
        k.key("subtitles.piko.guardian_awaken", "Le Gardien stellaire s'éveille", "Stellar Guardian awakens");
        k.key("subtitles.piko.guardian_shoot", "Le Gardien lance des éclats d'étoile", "Stellar Guardian shoots");
        k.key("subtitles.piko.guardian_hurt", "Le Gardien est touché", "Stellar Guardian hurts");
        k.key("subtitles.piko.guardian_death", "Le Gardien s'effondre", "Stellar Guardian falls");
        k.key("subtitles.piko.star_bolt_hit", "Un éclat d'étoile éclate", "Star bolt bursts");
        k.key("subtitles.piko.portal_ambient", "Le portail stellaire bruisse", "Stellar portal whooshes");
        k.key("subtitles.piko.portal_travel", "Voyage par le portail stellaire", "Stellar portal travel");
        k.key("subtitles.piko.portal_open", "Le portail stellaire s'ouvre", "Stellar portal opens");
        k.key("subtitles.piko.teleport", "Téléportation", "Teleport");
        k.key("subtitles.piko.sanctuary_unlock", "La chambre forte s'ouvre", "Vault unlocks");
        k.key("subtitles.piko.stars_rescue", "Les étoiles vous rattrapent", "The stars catch you");
        k.key("subtitles.piko.stellaria_twinkle", "Les étoiles scintillent", "Stars twinkle");
        k.key("subtitles.piko.archon_awaken", "L'Archonte s'éveille", "The Archon awakens");
        k.key("subtitles.piko.archon_ambient", "L'Archonte murmure une prière", "The Archon murmurs a prayer");
        k.key("subtitles.piko.archon_lance", "L'Archonte lance des lances de lumière", "The Archon casts lances of light");
        k.key("subtitles.piko.archon_orb", "L'Archonte lance une orbe de prière", "The Archon throws a prayer orb");
        k.key("subtitles.piko.archon_shield", "L'Archonte prie dans sa bulle", "The Archon prays in her bubble");
        k.key("subtitles.piko.archon_teleport", "L'Archonte se téléporte", "The Archon teleports");
        k.key("subtitles.piko.archon_hurt", "L'Archonte est touchée", "The Archon is hurt");
        k.key("subtitles.piko.archon_death", "L'Archonte redevient statue", "The Archon turns back to stone");
        k.key("subtitles.piko.leviathan_roar", "Le Léviathan rugit", "The Leviathan roars");
        k.key("subtitles.piko.leviathan_ambient", "Le Léviathan gronde", "The Leviathan rumbles");
        k.key("subtitles.piko.leviathan_dive", "Le Léviathan plonge", "The Leviathan dives");
        k.key("subtitles.piko.leviathan_bite", "Le Léviathan mord", "The Leviathan bites");
        k.key("subtitles.piko.leviathan_breath", "Le Léviathan souffle des ombres", "The Leviathan exhales shadows");
        k.key("subtitles.piko.leviathan_whirlpool", "Le Léviathan déchaîne un tourbillon", "The Leviathan unleashes a whirlpool");
        k.key("subtitles.piko.leviathan_crystal", "Un cristal du Léviathan bourdonne", "A Leviathan crystal hums");
        k.key("subtitles.piko.leviathan_hurt", "Le Léviathan est touché", "The Leviathan is hurt");
        k.key("subtitles.piko.leviathan_death", "Le Léviathan se défait en étoiles noires", "The Leviathan breaks apart into black stars");
        k.key("subtitles.piko.star_eruption", "L'Étoile entre en éruption", "The Star erupts");
        k.key("subtitles.piko.star_plasma", "Une boule de plasma s'écrase", "A plasma ball slams down");
        k.key("subtitles.piko.star_dwarfs", "L'Étoile se scinde en naines", "The Star splits into dwarfs");
        k.key("subtitles.piko.star_gravity", "L'Étoile attire tout à elle", "The Star pulls everything in");
        k.key("subtitles.piko.star_charge", "L'Étoile charge son souffle", "The Star charges its blast");
        k.key("subtitles.piko.star_blast", "L'Étoile libère un souffle blanc", "The Star unleashes a white blast");
        k.key("subtitles.piko.star_ignite", "Une flamme s'embrase", "A flame ignites");
        k.key("subtitles.piko.star_death", "L'Étoile s'effondre", "The Star collapses");
        k.key("subtitles.piko.chronarch_tick", "L'horloge tictaque", "The clock ticks");
        k.key("subtitles.piko.chronarch_bell", "Une cloche de tour sonne", "A tower bell tolls");
        k.key("subtitles.piko.chronarch_stasis", "Le temps se fige", "Time freezes");
        k.key("subtitles.piko.chronarch_echo", "Un écho fantôme se rejoue", "A ghostly echo replays");
        k.key("subtitles.piko.chronarch_rewind", "Le Chronarque rembobine", "The Chronarch rewinds");
        k.key("subtitles.piko.chronarch_derail", "Le mécanisme se dérègle", "The mechanism jams");
        k.key("subtitles.piko.chronarch_midnight", "Minuit sonne", "Midnight strikes");
        k.key("subtitles.piko.chronarch_death", "Le Chronarque s'immobilise", "The Chronarch grinds to a halt");
        k.key("subtitles.piko.star_devourer_suction", "Le Dévoreur aspire tout", "The Devourer pulls everything in");
        k.key("subtitles.piko.star_devourer_beam", "Un rayon sombre déchire l'air", "A dark beam tears the air");
        k.key("subtitles.piko.star_devourer_memory", "Un souvenir rugit", "A memory roars");
        k.key("subtitles.piko.star_devourer_eater", "Un mangeur claque des mâchoires", "An eater snaps its jaws");
        k.key("subtitles.piko.star_devourer_singularity", "Une singularité s'effondre", "A singularity collapses");
        k.key("subtitles.piko.star_devourer_erode", "La pierre s'effrite dans le vide", "Stone crumbles into the void");
        k.key("subtitles.piko.star_devourer_exhaust", "Le Dévoreur s'épuise", "The Devourer exhausts itself");
        k.key("subtitles.piko.star_devourer_death", "Le Dévoreur s'effondre en lumière", "The Devourer collapses into light");
        // Familles de construction, plantes et decoration
        i.item(PikoItems.POLISHED_ASTRAL_STONE, "Pierre astrale polie", "Polished Astral Stone");
        i.item(PikoItems.ASTRAL_STONE_STAIRS, "Escalier en pierre astrale", "Astral Stone Stairs");
        i.item(PikoItems.ASTRAL_STONE_SLAB, "Dalle en pierre astrale", "Astral Stone Slab");
        i.item(PikoItems.ASTRAL_STONE_WALL, "Muret en pierre astrale", "Astral Stone Wall");
        i.item(PikoItems.ASTRAL_BRICK_STAIRS, "Escalier en briques astrales", "Astral Brick Stairs");
        i.item(PikoItems.ASTRAL_BRICK_SLAB, "Dalle en briques astrales", "Astral Brick Slab");
        i.item(PikoItems.ASTRAL_BRICK_WALL, "Muret en briques astrales", "Astral Brick Wall");
        i.item(PikoItems.CHISELED_SANCTUARY_BRICKS, "Briques du sanctuaire ciselées", "Chiseled Sanctuary Bricks");
        i.item(PikoItems.CRACKED_SANCTUARY_BRICKS, "Briques du sanctuaire fissurées", "Cracked Sanctuary Bricks");
        i.item(PikoItems.SANCTUARY_PILLAR, "Pilier du sanctuaire", "Sanctuary Pillar");
        i.item(PikoItems.SANCTUARY_BRICK_STAIRS, "Escalier en briques du sanctuaire", "Sanctuary Brick Stairs");
        i.item(PikoItems.SANCTUARY_BRICK_SLAB, "Dalle en briques du sanctuaire", "Sanctuary Brick Slab");
        i.item(PikoItems.SANCTUARY_BRICK_WALL, "Muret en briques du sanctuaire", "Sanctuary Brick Wall");
        i.item(PikoItems.STARWOOD_STAIRS, "Escalier en bois d'astre", "Starwood Stairs");
        i.item(PikoItems.STARWOOD_SLAB, "Dalle en bois d'astre", "Starwood Slab");
        i.item(PikoItems.STARWOOD_FENCE, "Barrière en bois d'astre", "Starwood Fence");
        i.item(PikoItems.STARWOOD_FENCE_GATE, "Portillon en bois d'astre", "Starwood Fence Gate");
        i.item(PikoItems.STARWOOD_DOOR, "Porte en bois d'astre", "Starwood Door");
        i.item(PikoItems.STARWOOD_TRAPDOOR, "Trappe en bois d'astre", "Starwood Trapdoor");
        i.item(PikoItems.STAR_GRASS, "Herbe d'étoiles", "Star Grass");
        i.item(PikoItems.MOON_BLOOM, "Fleur de lune", "Moon Bloom");
        i.item(PikoItems.AURORA_VINES, "Vignes d'aurore", "Aurora Vines");
        i.item(PikoItems.STAR_STATUE, "Statue de la prêtresse des astres", "Star Priestess Statue");
        i.item(PikoItems.TELESCOPE, "Télescope", "Telescope");
        i.item(PikoItems.ORRERY, "Planétaire", "Orrery");
        k.key("entity.piko.stellar_sentinel", "Sentinelle stellaire", "Stellar Sentinel");
        k.key("entity.piko.sky_whale", "Baleine céleste", "Sky Whale");
        k.key("entity.piko.moon_rabbit", "Lapin lunaire", "Moon Rabbit");
        k.key("entity.piko.stellar_merchant", "Marchand stellaire", "Stellar Merchant");
        k.key("entity.piko.nebula_sheep", "Mouton nébuleux", "Nebula Sheep");
        k.key("entity.piko.comet_cow", "Vache-comète", "Comet Cow");
        k.key("entity.piko.astral_chicken", "Poule astrale", "Astral Chicken");
        k.key("entity.piko.cloudfish", "Poisson des nues", "Cloudfish");
        k.key("entity.piko.star_egg", "Œuf d'étoile", "Star Egg");
        k.key("entity.piko.void_prowler", "Rôdeur du néant", "Void Prowler");
        k.key("entity.piko.frost_spectre", "Spectre de givre", "Frost Spectre");
        k.key("entity.piko.scoria_golem", "Golem de scorie", "Scoria Golem");
        k.key("entity.piko.frost_shard", "Éclat de givre", "Frost Shard");
        k.key("item.piko.sanctuary_key.desc", "Ouvre la chambre forte d'un sanctuaire stellaire", "Opens the vault of a Stellar Sanctuary");
        k.key("item.piko.astrolabe.desc", "Clic droit dans Stellaria : direction et distance de la cible la plus proche",
                "Right-click in Stellaria: direction and distance of the nearest target");
        k.key("astrolabe.piko.target.sanctuary", "le sanctuaire", "the sanctuary");
        k.key("astrolabe.piko.target.abyss", "l'Abîme", "the Abyss");
        k.key("astrolabe.piko.target.celestial_crown", "la Couronne céleste", "the Celestial Crown");
        k.key("astrolabe.piko.target.star_dial", "le Cadran", "the Star Dial");
        k.key("astrolabe.piko.target.gravity_well", "le Puits", "the Gravity Well");
        k.key("command.piko.boss.not_stellaria", "Les arènes ne se posent que dans Stellaria.", "Arenas can only be placed in Stellaria.");
        k.key("command.piko.boss.placed", "Arène posée.", "Arena placed.");
        k.key("tooltip.piko.astrolabe.target", "Cible : %s", "Target: %s");
        k.key("tooltip.piko.astrolabe.cycle", "Accroupi + clic droit : changer de cible", "Sneak + use: change target");
        k.key("item.piko.stellar_scepter.desc", "Lance des tirs d'étoile (2 000 FE) · se recharge au chargeur",
                "Fires star bolts (2,000 FE) · recharge it in a Charger");
        k.key("block.piko.sanctuary_door.desc", "Scellée : il faut la clé du sanctuaire", "Sealed: needs the Sanctuary Key");
        k.key("message.piko.sanctuary.locked", "La porte est scellée : il faut la clé du sanctuaire", "The door is sealed: you need the Sanctuary Key");
        k.key("message.piko.astrolabe.found", "Cap sur %s : %s blocs vers le %s", "Heading for %s: %s blocks to the %s");
        k.key("message.piko.astrolabe.none", "Rien à portée de l'astrolabe : %s", "Nothing within the Astrolabe's reach: %s");
        k.key("message.piko.astrolabe.target", "Cible : %s", "Target: %s");
        k.key("message.piko.astrolabe.wrong_dimension", "L'astrolabe ne lit que le ciel de Stellaria", "The Astrolabe only reads Stellaria's sky");
        k.key("message.piko.astrolabe.wrong_dimension_any", "Le ciel d'ici ne montre pas %s", "This sky doesn't show %s");
        k.key("message.piko.astrolabe.unknown", "Cible inconnue (%s) : accroupi + clic droit pour en changer", "Unknown target (%s): sneak + use to change it");
        k.key("tooltip.piko.astrolabe.unknown", "cible inconnue (%s)", "unknown target (%s)");
        for (String[] d : new String[][] {{"north", "nord", "north"}, {"north_east", "nord-est", "north-east"}, {"east", "est", "east"},
                {"south_east", "sud-est", "south-east"}, {"south", "sud", "south"}, {"south_west", "sud-ouest", "south-west"},
                {"west", "ouest", "west"}, {"north_west", "nord-ouest", "north-west"}}) {
            k.key("direction.piko." + d[0], d[1], d[2]);
        }
        k.key("jei.piko.info.sanctuary_key", "Dans un coffre de la salle de la clé d'un sanctuaire stellaire, gardée par deux générateurs de sentinelles.",
                "In a chest of a Stellar Sanctuary's key room, guarded by two sentinel spawners.");
        k.key("jei.piko.info.sanctuary_door", "Ferme la chambre forte d'un sanctuaire. Indestructible, comme les murs scellés : seule la clé l'ouvre.",
                "Seals a sanctuary vault. Unbreakable, like the sealed walls: only the key opens it.");
        k.key("jei.piko.info.sunfruit", "Le fruit des feuilles de l'arbre solaire, dans les Vergers solaires : clic droit sur une feuille qui en porte un, et le fruit se récolte sans casser l'arbre. Seul un fruit cueilli repousse, au bout d'un moment. Il se mange : faim 5, Régénération I pendant 5 s.",
                "The fruit of sunwood leaves, in the Sunfruit Orchards: right-click a leaf that bears one and the fruit is picked without breaking the tree. Only a picked fruit grows back, after a while. It is food: hunger 5, Regeneration I for 5 s.");
        k.key("jei.piko.info.moonberries", "Les baies lumineuses du saule lunaire, dans les Jardins lunaires : elles pendent sous les feuilles en lianes qui luisent. On les mange vite et elles donnent 10 s de vision nocturne ; posées sous un bloc, elles repoussent en liane.",
                "The glowing berries of the moonwillow, in the Lunar Gardens: they hang under the leaves in glowing vines. Eaten fast, they give 10 s of night vision; placed under a block, they grow into a vine.");
        k.key("jei.piko.info.star_milk_bucket", "Clic droit avec un seau sur une vache-comète adulte, dans les Bois de la nébuleuse ou le Bosquet d'aurore. Le boire efface les effets comme le lait, puis donne Chute lente pendant 30\u00a0s ; le seau revient.",
                "A bucket right-clicked on an adult comet cow, in the Nebula Woods or the Aurora Grove. Drinking it clears effects like milk, then gives Slow Falling for 30\u00a0s; the bucket comes back.");
        k.key("jei.piko.info.star_egg", "Pondu par la poule astrale, jamais d'œuf ordinaire. Lancé à la main ou par un distributeur, il éclôt en poussin astral comme l'œuf ordinaire : 1 chance sur 8, dont 1 sur 32 en donne quatre.",
                "Laid by the astral chicken, never an ordinary egg. Thrown by hand or by dispenser, it hatches an astral chick like the ordinary egg: 1 chance in 8, of which 1 in 32 gives four.");
        k.key("jei.piko.info.nebula_wool", "Aussi donnée par la tonte d'un mouton nébuleux, à la main ou au distributeur : 1 à 3 laines tirées au hasard parmi rose, magenta, violette, bleu clair et cyan, jamais blanche. Aucune teinture n'y change rien.",
                "Also dropped by shearing a nebula sheep, by hand or by dispenser: 1 to 3 wool drawn at random among pink, magenta, purple, light blue and cyan, never white. No dye changes it.");
        k.key("jei.piko.info.shadow_shard", "Laissé par le rôdeur du néant, dans le Taillis du vide : 0 à 2 éclats. Un éclat entouré de 8 pépites de fer fait une lanterne du néant, posée ou suspendue.",
                "Dropped by the void prowler in the Void Thicket: 0 to 2 shards. One shard ringed by 8 iron nuggets makes a void lantern, standing or hanging.");
        k.key("jei.piko.info.frost_shard", "Laissé par le spectre de givre, dans les Friches de givre d'étoile : 1 à 2 éclats, plus 1 par niveau de Butin. 4 éclats font un bloc de glace d'étoile ; un éclat, un fruit solaire et un bol font un sorbet stellaire. Le spectre le lance aussi : 3 dégâts et Lenteur II pendant 3\u00a0s.",
                "Dropped by the frost spectre in the Starfrost Wastes: 1 to 2 shards, plus 1 per level of Looting. 4 shards make a block of star ice; a shard, a sun fruit and a bowl make a stellar sorbet. The spectre throws it too: 3 damage and Slowness II for 3\u00a0s.");
        k.key("jei.piko.info.star_ember", "Laissée par le golem de scorie, dans la Lande cendrée : 1 à 3 braises, plus 1 par niveau de Butin. Un combustible : elle brûle 3\u00a0200\u00a0ticks au four, le double du charbon.",
                "Dropped by the scoria golem in the Ashen Heath: 1 to 3 embers, plus 1 per level of Looting. A fuel: it burns for 3,200\u00a0ticks in a furnace, twice as long as coal.");
        k.key("jei.piko.info.astrolabe", "Dans Stellaria, clic droit : la direction et la distance de la cible la plus proche. Les sanctuaires flottent haut, entre Y 150 et 190. Accroupi, clic droit : la cible passe du sanctuaire à l'Abîme.",
                "In Stellaria, right-click: the direction and distance of the nearest target. Sanctuaries float high, between Y 150 and 190. Sneak + right-click: the target switches between the sanctuary and the Abyss.");
        k.key("jei.piko.info.stellar_scepter", "Trésor des chambres fortes. Chaque clic lance un tir d'étoile (8 dégâts) pour 2 000 FE ; 200 000 FE de réserve, se recharge au chargeur.",
                "Vault treasure. Each click fires a star bolt (8 damage) for 2,000 FE; 200,000 FE buffer, recharges in a Charger.");
        k.key("codex.piko.sanctuary.title", "Sanctuaires et rencontres", "Sanctuaries and encounters");
        k.key("codex.piko.sanctuary.text", "Les sanctuaires stellaires flottent haut dans le ciel (Y 150 à 190). L'astrolabe donne la direction du plus proche.\nNeuf salles reliées au hasard : salles de garde et leurs sentinelles, jardin, bibliothèque, salle de la clé. La chambre forte est scellée : murs indestructibles, porte qui ne s'ouvre qu'avec la clé. Dedans : le sceptre stellaire, du célestium, des cristaux d'appel, et deux statues de la prêtresse : une prière des astres sur l'une d'elles éveille l'Archonte (voir Stellaria).\nAilleurs : des baleines célestes nagent dans le ciel, des lapins lunaires bondissent dans les prairies, un marchand stellaire tient sa halte sur une île, et des épaves de vaisseaux cachent des pièces techniques.",
                "Stellar Sanctuaries float high in the sky (Y 150 to 190). The Astrolabe points to the nearest one.\nNine randomly linked rooms: guard rooms and their sentinels, garden, library, key room. The vault is sealed: unbreakable walls, a door that only the key opens. Inside: the Stellar Scepter, celestium, summoning crystals, and two priestess statues: a Starlit Prayer on one of them awakens the Archon (see Stellaria).\nElsewhere: sky whales swim through the sky, moon rabbits hop in the meadows, a Stellar Merchant keeps an outpost on an island, and starship wrecks hide tech parts.");

        k.key("entity.piko.star_jellyfish", "Méduse stellaire", "Star Jellyfish");
        k.key("entity.piko.meteorite", "Météorite vagabonde", "Wandering Meteorite");
        k.key("entity.piko.stellar_guardian", "Gardien stellaire", "Stellar Guardian");
        k.key("entity.piko.archon", "L'Archonte", "The Archon");
        k.key("entity.piko.void_leviathan", "Le Léviathan du néant", "The Void Leviathan");
        k.key("entity.piko.dying_star", "L'Étoile mourante", "The Dying Star");
        k.key("entity.piko.white_dwarf", "Naine blanche", "White Dwarf");
        k.key("entity.piko.chronarch", "Le Chronarque", "The Chronarch");
        k.key("entity.piko.star_devourer", "Le Dévoreur d'étoiles", "The Star Devourer");
        k.key("entity.piko.void_eater", "Mangeur du vide", "Void Eater");
        k.key("entity.piko.dial_hand", "Aiguille", "Dial Hand");
        k.key("entity.piko.hourglass", "Sablier", "Hourglass");
        k.key("entity.piko.echo", "Écho", "Echo");
        k.key("effect.piko.stasis", "Stase", "Stasis");
        // la barre du Chronarque : son nom et le temps avant minuit (mm:ss), puis minuit
        k.key("bossbar.piko.chronarch", "%1$s — %2$s", "%1$s — %2$s");
        k.key("bossbar.piko.chronarch.midnight", "%1$s — minuit", "%1$s — midnight");
        k.key("entity.piko.abyss_crystal", "Cristal de l'abîme", "Abyss Crystal");
        k.key("entity.piko.star_bolt", "Tir d'étoile", "Star Bolt");
        k.key("entity.piko.prayer_orb", "Orbe de prière", "Prayer Orb");
        k.key("biome.piko.stellar_meadows", "Prairie stellaire", "Stellar Meadows");
        k.key("biome.piko.crystal_fields", "Champs de cristal", "Crystal Fields");
        k.key("biome.piko.aurora_grove", "Bosquet d'aurore", "Aurora Grove");
        k.key("biome.piko.lunar_gardens", "Jardins lunaires", "Lunar Gardens");
        k.key("biome.piko.nebula_woods", "Bois de la nébuleuse", "Nebula Woods");
        k.key("biome.piko.sunfruit_orchards", "Vergers solaires", "Sunfruit Orchards");
        k.key("biome.piko.sky_reefs", "Récifs du ciel", "Sky Reefs");
        k.key("biome.piko.void_thicket", "Taillis du vide", "Void Thicket");
        k.key("biome.piko.starfrost_wastes", "Friches de givre d'étoile", "Starfrost Wastes");
        k.key("biome.piko.ashen_heath", "Lande cendrée", "Ashen Heath");

        // Infobulles
        k.key("item.piko.teleport_card.desc", "Clique un téléporteur puis un second pour les relier", "Click one teleporter, then a second one to link them");
        k.key("item.piko.navigation_card.desc", "Relie aussi deux dimensions (500 000 FE par voyage)", "Also links two dimensions (500,000 FE per trip)");
        k.key("item.piko.teleport_card.saved", "Enregistré : %s %s %s (%s)", "Saved: %s %s %s (%s)");
        k.key("block.piko.stellar_portal_controller.desc", "Au milieu du bas d'un anneau de 5 × 5 cadres · 1 MFE pour ouvrir",
                "Bottom middle of a 5 × 5 frame ring · 1 MFE to open");
        k.key("block.piko.stellar_portal_frame.desc", "15 blocs + le contrôleur forment l'anneau du portail",
                "15 blocks + the controller make the portal ring");
        k.key("block.piko.teleporter.desc", "Reste debout dessus 1,5 s · 20 kFE + 100 FE par bloc",
                "Stand on it for 1.5 s · 20 kFE + 100 FE per block");
        k.key("block.piko.stellar_altar.desc", "Au cœur des observatoires de Stellaria : pose-y un cristal d'appel",
                "At the heart of Stellaria's observatories: use a Summoning Crystal on it");
        k.key("item.piko.summoning_crystal.desc", "Sur l'autel d'un observatoire : appelle le Gardien stellaire",
                "On an observatory altar: summons the Stellar Guardian");
        k.key("item.piko.guardian_core.desc", "Sert à fabriquer la carte de navigation stellaire", "Used to craft the Stellar Navigation Card");
        k.key("item.piko.star_jelly.desc", "Chute lente et vision nocturne", "Slow falling and night vision");
        k.key("item.piko.celestium_ingot.desc", "Métal de Stellaria : cristal d'appel, carte de navigation, balise, Coupe-Monde à l'autel",
                "Stellaria's metal: summoning crystal, navigation card, beacon, World Cleaver at the altar");

        // Messages
        k.key("message.piko.portal.no_energy", "Le portail manque d'énergie : %s par passage", "The portal lacks energy: %s per crossing");
        k.key("message.piko.teleporter.unlinked", "Ce téléporteur n'est relié à rien : utilise une carte de téléportation",
                "This teleporter isn't linked: use a Teleport Card");
        k.key("message.piko.teleporter.lost", "Le téléporteur d'arrivée a disparu", "The destination teleporter is gone");
        k.key("message.piko.teleporter.no_energy", "Pas assez d'énergie : il faut %s", "Not enough energy: %s needed");
        k.key("message.piko.card.saved", "Téléporteur enregistré (%s %s %s) : clique maintenant sur le second",
                "Teleporter saved (%s %s %s): now click the second one");
        k.key("message.piko.card.same", "C'est le même téléporteur", "That's the same teleporter");
        k.key("message.piko.card.needs_navigation", "Pour relier deux dimensions, il faut une carte de navigation stellaire",
                "Linking two dimensions needs a Stellar Navigation Card");
        k.key("message.piko.card.lost", "Le premier téléporteur a disparu : recommence", "The first teleporter is gone: start again");
        k.key("message.piko.card.linked", "Téléporteurs reliés ! Un voyage coûte %s", "Teleporters linked! A trip costs %s");
        k.key("message.piko.altar.wrong_dimension", "L'autel ne répond que sous le ciel de Stellaria", "The altar only answers under Stellaria's sky");
        k.key("message.piko.altar.busy", "Le Gardien stellaire est déjà là", "The Stellar Guardian is already here");
        k.key("message.piko.stellaria.rescued", "Les étoiles t'ont rattrapé !", "The stars caught you!");
        k.key("message.piko.boss.arena_guarded", "Pas pendant le combat.", "Not during the fight.");
        k.key("message.piko.boss.not_stellaria", "La prière ne monte qu'au ciel de Stellaria", "The prayer only rises in Stellaria's sky");
        k.key("message.piko.boss.not_arena", "Seule une statue de la chambre forte d'un sanctuaire l'entend",
                "Only a statue in a sanctuary vault can hear it");
        k.key("message.piko.boss.already", "L'Archonte est déjà éveillée", "The Archon is already awake");
        k.key("message.piko.boss.leviathan.not_stellaria", "L'appât ne trouble que le néant de Stellaria", "The lure only stirs Stellaria's void");
        k.key("message.piko.boss.leviathan.not_arena", "Seul l'autel du néant d'un Abîme l'accepte", "Only the Void Altar of an Abyss accepts it");
        k.key("message.piko.boss.leviathan.already", "Le Léviathan rôde déjà", "The Leviathan is already prowling");
        k.key("message.piko.boss.leviathan.loading", "Le néant s'agite encore... réessaie dans un instant.", "The void is still stirring... try again in a moment.");
        k.key("message.piko.boss.dying_star.not_stellaria", "La clé ne répond qu'au ciel de Stellaria", "The key only answers under Stellaria's sky");
        k.key("message.piko.boss.dying_star.not_arena", "Seul le socle d'une Couronne céleste l'accepte", "Only the socle of a Celestial Crown accepts it");
        k.key("message.piko.boss.dying_star.already", "L'Étoile mourante brûle déjà", "The Dying Star is already burning");
        k.key("message.piko.boss.dying_star.loading", "Le ciel s'agite encore... réessaie dans un instant.", "The sky is still stirring... try again in a moment.");
        k.key("message.piko.boss.chronarch.not_stellaria", "Le remontoir ne répond qu'au ciel de Stellaria", "The winder only answers under Stellaria's sky");
        k.key("message.piko.boss.chronarch.not_arena", "Seul le socle d'un Cadran des astres l'accepte", "Only the socle of a Star Dial accepts it");
        k.key("message.piko.boss.chronarch.already", "Le Chronarque compte déjà les heures", "The Chronarch is already counting the hours");
        k.key("message.piko.boss.chronarch.loading", "Les rouages s'engrènent encore... réessaie dans un instant.", "The gears are still meshing... try again in a moment.");
        k.key("message.piko.boss.star_devourer.not_stellaria", "L'étoile captive ne s'éveille qu'à Stellaria", "The captive star only stirs in Stellaria");
        k.key("message.piko.boss.star_devourer.not_arena", "Seul l'autel d'un Puits l'accepte", "Only the altar of a Gravity Well accepts it");
        k.key("message.piko.boss.star_devourer.already", "Le Dévoreur d'étoiles a déjà faim", "The Star Devourer is already hungry");
        k.key("message.piko.boss.star_devourer.loading", "Le vide s'ouvre encore... réessaie dans un instant.", "The void is still opening... try again in a moment.");
        // le type de degats piko:execution (les tests) : son message si jamais il tuait un joueur
        k.key("death.attack.piko.execution", "%1$s a été exécuté", "%1$s was executed");
        k.key("death.attack.piko.execution.player", "%1$s a été exécuté par %2$s", "%1$s was executed by %2$s");
        // les degats d'astre de l'Etoile mourante
        k.key("death.attack.piko.afterstrike", "%1$s a été rattrapé par le contretemps de %2$s", "%1$s was caught by %2$s's afterstrike");
        k.key("death.attack.piko.afterstrike.item", "%1$s a été rattrapé par le contretemps de %2$s avec %3$s", "%1$s was caught by %2$s's afterstrike using %3$s");
        k.key("death.attack.piko.astral", "%1$s a été consumé par les astres", "%1$s was consumed by the stars");
        k.key("death.attack.piko.astral.player", "%1$s a été consumé par les astres de %2$s", "%1$s was consumed by %2$s's stars");

        // Ecrans (arguments : %1$s energie, %2$s %3$s %4$s position, %5$s nombre)
        k.key("gui.piko.status.1", "Cadre incomplet : %5$s blocs manquants (anneau de 5 × 5)", "Incomplete frame: %5$s blocks missing (5 × 5 ring)");
        k.key("gui.piko.status.2", "Il faut %1$s pour ouvrir le portail", "%1$s needed to open the portal");
        k.key("gui.piko.status.3", "Portail ouvert · %1$s par passage", "Portal open · %1$s per crossing");
        k.key("gui.piko.status.4", "Éteint par un signal de redstone", "Turned off by a redstone signal");
        k.key("gui.piko.status.5", "Portail ouvert · retour gratuit", "Portal open · free return");
        k.key("gui.piko.status.6", "L'ouverture de 3 × 3 doit être vide", "The 3 × 3 opening must be empty");
        k.key("gui.piko.status.10", "Non relié : clique-le avec une carte de téléportation", "Not linked: click it with a Teleport Card");
        k.key("gui.piko.status.11", "Relié à %2$s %3$s %4$s · %1$s par voyage", "Linked to %2$s %3$s %4$s · %1$s per trip");
        k.key("gui.piko.status.12", "Relié à une autre dimension · %1$s par voyage", "Linked to another dimension · %1$s per trip");
        k.key("gui.piko.status.13", "Pas assez d'énergie · %1$s par voyage", "Not enough energy · %1$s per trip");

        // JEI
        k.key("jei.piko.info.stellar_portal_controller", "Construis un anneau vertical de 5 × 5 : 15 cadres de portail stellaire et ce contrôleur au milieu de la rangée du bas, ouverture de 3 × 3 vide. Il s'ouvre avec 1 000 000 FE, consomme 200 FE/t et 25 000 FE par passage. Un signal de redstone l'éteint.",
                "Build a vertical 5 × 5 ring: 15 Stellar Portal Frames and this controller in the middle of the bottom row, 3 × 3 opening left empty. It opens with 1,000,000 FE, uses 200 FE/t and 25,000 FE per crossing. A redstone signal turns it off.");
        k.key("jei.piko.info.stellar_portal_frame", "Le cadre du portail stellaire : il en faut 15 autour du contrôleur.", "The Stellar Portal's frame: 15 of them around the controller.");
        k.key("jei.piko.info.teleporter", "Relie deux téléporteurs avec une carte de téléportation, puis reste debout dessus 1,5 seconde. Coût : 20 000 FE + 100 FE par bloc ; 500 000 FE entre deux dimensions (carte de navigation). Réserve : 4 000 000 FE.",
                "Link two teleporters with a Teleport Card, then stand on one for 1.5 seconds. Cost: 20,000 FE + 100 FE per block; 500,000 FE between two dimensions (navigation card). Buffer: 4,000,000 FE.");
        k.key("jei.piko.info.teleport_card", "Clique un téléporteur (il est enregistré), puis un second : les deux sont reliés dans les deux sens. Accroupi : enregistre de nouveau.",
                "Click a teleporter (it gets saved), then a second one: both are linked both ways. Sneaking: saves again.");
        k.key("jei.piko.info.navigation_card", "Comme la carte de téléportation, mais elle relie aussi deux dimensions : l'Overworld et Stellaria par exemple.",
                "Like the Teleport Card, but it also links two dimensions: the Overworld and Stellaria for example.");
        k.key("jei.piko.info.summoning_crystal", "Utilise-le sur l'autel stellaire d'un observatoire, dans Stellaria, pour appeler le Gardien stellaire (500 points de vie).",
                "Use it on the Stellar Altar of an observatory, in Stellaria, to summon the Stellar Guardian (500 health).");
        k.key("jei.piko.info.star_prayer", "Utilise-la sur l'une des deux statues de la prêtresse, dans la chambre forte d'un sanctuaire de Stellaria : l'Archonte (800 points de vie) s'éveille et la prière est consommée. Chaque joueur de plus lui donne 50 % de points de vie en plus. La chambre forte s'ouvre d'abord avec la clé du sanctuaire.",
                "Use it on one of the two priestess statues inside a sanctuary vault in Stellaria: the Archon (800 health) awakens and the prayer is used up. Each extra player gives her 50% more health. The vault first opens with the sanctuary key.");
        k.key("jei.piko.info.nova_relic", "Une relique ne s'utilise pas : elle se pose à l'autel d'imprégnation, sur une épée en abyssium (épée dans la case d'outil, relique dans la case de catalyseur). Un coup chargé à fond (90 % de la force d'attaque) fait éclater du feu stellaire à 3 blocs de la cible : les autres monstres hostiles prennent 40 % des dégâts du coup et brûlent 3 s (recharge de 1,5 s). Elle ne casse aucun bloc. Une épée ne porte qu'une relique à la fois ; en poser une autre rend l'ancienne. L'Étoile mourante la laisse à la première victoire, puis une fois sur cinq.",
                "A relic isn't used directly: it is set at the Infusion Altar, on an abyssium sword (sword in the tool slot, relic in the catalyst slot). A fully charged hit (90% attack strength) bursts starfire 3 blocks around the target: the other hostile monsters take 40% of the hit's damage and burn for 3 s (1.5 s cooldown). It breaks no block. A sword carries one relic at a time; setting another gives the old one back. The Dying Star drops it on the first victory, then one time in five.");
        k.key("jei.piko.info.afterstrike_relic", "Le Chronarque la laisse à sa chute. Une relique se pose à l'autel d'imprégnation, sur une épée en abyssium (épée dans la case d'outil, relique dans la case de catalyseur). Chaque coup au corps à corps garde 30\u00a0% de ses dégâts finaux ; 2\u00a0secondes après le premier coup, la somme éclate d'un seul coup sur la cible, sans armure ni recul. Une marque par cible, jamais sur un joueur. Sur un boss, l'éclat compte pour toi et suit ses plafonds. Une épée ne porte qu'une relique à la fois ; en poser une autre rend l'ancienne.",
                "The Chronarch drops it when it falls. A relic is set at the Infusion Altar, on an abyssium sword (sword in the tool slot, relic in the catalyst slot). Each melee hit stores 30% of its final damage; 2\u00a0seconds after the first hit, the sum bursts in one blow on the target, ignoring armor and knockback. One mark per target, never on a player. On a boss, the burst counts for you and follows its caps. A sword carries one relic at a time; setting another gives the old one back.");
        k.key("jei.piko.info.horizon_relic", "Le Dévoreur d'étoiles la laisse à sa chute. Une relique se pose à l'autel d'imprégnation, sur une épée en abyssium (épée dans la case d'outil, relique dans la case de catalyseur). Chaque coup au corps à corps sur une cible vivante, jamais un joueur, rend 10\u00a0% de ses dégâts finaux, 4\u00a0PV au plus. Chaque dixième coup ouvre un puits sur la cible : les monstres hostiles à 6\u00a0blocs ou moins sont attirés vers elle 1\u00a0seconde et ralentis (Lenteur II) 3\u00a0secondes. Ni les boss ni les joueurs ; le compte repart à zéro après 10\u00a0secondes sans frapper. Une épée ne porte qu'une relique à la fois ; en poser une autre rend l'ancienne.",
                "The Star Devourer drops it when it falls. A relic is set at the Infusion Altar, on an abyssium sword (sword in the tool slot, relic in the catalyst slot). Every melee hit on a living target, never a player, heals 10% of its final damage, 4\u00a0HP at most. Every tenth hit opens a well on the target: hostile monsters within 6\u00a0blocks are pulled toward it for 1\u00a0second and slowed (Slowness II) for 3\u00a0seconds. Never bosses or players; the count starts over after 10\u00a0seconds without a hit. A sword carries one relic at a time; setting another gives the old one back.");
        k.key("jei.piko.info.void_scale", "Le Léviathan du néant en laisse 2 à chaque joueur qui l'a combattu. 4 écailles et 4 lingots d'abyssium font un voile du néant, qui divise par deux la montée de chaleur contre l'Étoile mourante.",
                "The Void Leviathan leaves 2 to every player who fought it. 4 scales and 4 abyssium ingots make a Void Veil, which halves heat rises against the Dying Star.");
        k.key("jei.piko.info.star_key", "Sur le socle de la Couronne céleste, que l'astrolabe trouve tout en haut du ciel.",
                "On the socle of the Celestial Crown, which the Astrolabe finds high up in the sky.");
        k.key("jei.piko.info.void_lure", "Utilise-le sur l'autel du néant, au centre d'un Abîme de Stellaria : le Léviathan du néant (1 200 points de vie) monte du vide et l'appât est consommé. L'astrolabe trouve l'Abîme : accroupi, clic droit pour le viser. Chaque joueur de plus lui donne 50 % de points de vie en plus. C'est refusé hors de Stellaria, ailleurs que sur l'autel d'un Abîme, et tant qu'un Léviathan rôde à 48 blocs.",
                "Use it on the Void Altar at the center of an Abyss in Stellaria: the Void Leviathan (1,200 health) rises from the void and the lure is used up. The Astrolabe finds the Abyss: sneak + right-click to aim it. Each extra player gives it 50% more health. It is refused outside Stellaria, anywhere but an Abyss's altar, and while a Leviathan prowls within 48 blocks.");
        k.key("jei.piko.info.stellar_altar", "Se trouve au centre des observatoires de Stellaria : des esplanades en ruine, entourées de piliers coiffés de cristaux.",
                "Found at the center of Stellaria's observatories: ruined round plazas ringed with crystal-topped pillars.");

        // Codex
        k.key("codex.piko.teleporters.title", "Téléporteurs", "Teleporters");
        k.key("codex.piko.teleporters.text", "Un téléporteur garde jusqu'à 4 000 000 FE. Pour en relier deux : clique le premier avec une carte de téléportation, puis le second.\nReste debout 1,5 seconde sur l'un pour arriver sur l'autre. Coût : 20 000 FE plus 100 FE par bloc de distance. À l'arrivée, descends du téléporteur avant de repartir.\nLa carte de navigation stellaire (noyau du Gardien) relie aussi deux dimensions : 500 000 FE par voyage.",
                "A teleporter holds up to 4,000,000 FE. To link two: click the first with a Teleport Card, then the second.\nStand 1.5 seconds on one to arrive on the other. Cost: 20,000 FE plus 100 FE per block of distance. On arrival, step off before leaving again.\nThe Stellar Navigation Card (Guardian core) also links two dimensions: 500,000 FE per trip.");
        k.key("codex.piko.stellaria.title", "Stellaria", "Stellaria");
        k.key("codex.piko.stellaria.text", "Le portail stellaire : un anneau vertical de 5\u00a0×\u00a05 (15 cadres + le contrôleur au milieu du bas). Il s'ouvre avec 1 000 000\u00a0FE, puis 200\u00a0FE/t et 25 000\u00a0FE par passage. Le retour est gratuit.\nStellaria : des îles flottantes sous un ciel d'étoiles. La gravité y est faible et le vide ne tue pas : les étoiles te ramènent à ton point d'arrivée.\nMine le célestium dans la pierre astrale, récolte la gelée des méduses, méfie-toi des météorites. Dans les observatoires, un cristal d'appel posé sur l'autel fait venir le Gardien stellaire.\nL'aurorite, le minerai de l'aurore, se cache en petits filons de 4\u00a0blocs sous la surface des îles, dans la pierre astrale. Seul un outil Piko de célestium ardent ou plus la récolte ; l'aurorite brute cuit en lingot et fond à la forge.\nL'Archonte garde la chambre forte des sanctuaires, où deux statues de la prêtresse se font face. Une prière des astres (un cristal d'appel et 4 lingots de célestium ardent) utilisée sur l'une d'elles l'éveille : 800 points de vie, et 50\u00a0% de plus par joueur de plus. Sors des cercles d'or de ses lances de lumière et renvoie ses orbes d'un coup d'arme : chacune lui coûte 4\u00a0% de sa vie. Sous la moitié de sa vie, elle prie dans une bulle où rien ne l'atteint, tant que ses quatre sentinelles, nées des cristaux des coins, vivent ; la bulle éclatée, elle se téléporte et lance deux lances à la fois. Chaque participant reçoit son halo (l'aurorium en dépend), son trophée et de l'expérience, et la statue revient à sa mort.\nL'abyssite se prend au plafond des îles qui donnent sur le vide, en grappes de 2 à 4\u00a0blocs de pierre astrale : seul un outil Piko du niveau 7 ou plus la récolte. L'Abîme est l'arène du Léviathan : au plus un par zone d'environ 1 000\u00a0blocs, là où le vide est assez large. Une plateforme ronde de 17\u00a0blocs avec l'autel du néant au centre, quatre plateformes de 9\u00a0blocs aux points cardinaux reliées par des ponts, un rocher renversé au-dessus, du vide partout ailleurs. L'astrolabe le trouve : accroupi + clic droit change sa cible, du sanctuaire à l'Abîme.\nUn appât du néant (4 lingots d'aurorium, un halo de l'Archonte et 4 abyssites brutes) utilisé sur l'autel fait monter le Léviathan du néant : 1 200 points de vie, 50\u00a0% de plus par joueur de plus, un serpent de 17\u00a0blocs qui tourne autour de l'autel. Chaque attaque se prépare au moins une seconde avant de toucher, et aucune ne casse de bloc. Plongée : il rugit, ses yeux s'allument et une ligne de particules marque son trajet ; 1,5\u00a0s plus tard il la suit (14 dégâts et un fort recul) : écarte-toi de la ligne. Souffle : un cône de nuages d'ombre qui restent 8\u00a0s (Obscurité et 2 dégâts par seconde). Passe : un rugissement aigu et des particules sombres annoncent qu'il fonce sur un joueur éloigné ; il ne mord (12 dégâts) que pendant cette passe, une fois l'annonce passée. Sous la moitié de sa vie, quatre cristaux de l'abîme naissent sur les socles et le soignent chacun de 0,5\u00a0% de sa vie par seconde, par un rayon visible : ils n'ont que 20 points de vie et ne craignent que les vrais joueurs. Dans cette phase, toutes les 20\u00a0s, un tourbillon s'annonce 1,5\u00a0s puis tire les joueurs vers le bord de leur plateforme pendant 4\u00a0s ; qui tombe est ramené sur la plateforme avec 4 dégâts. Chaque participant reçoit son cœur du néant (il fond en essence du Léviathan : l'abyssium en dépend), son trophée, 400 points d'expérience et le progrès « Seigneur de l'abîme ».\nBâtir et décorer : escaliers, dalles et murets de pierre astrale, de briques astrales et du sanctuaire ; pilier, briques ciselées et fissurées ; porte, trappe et barrière en bois d'astre ; statue de la prêtresse, télescope et planétaire. Les vignes d'aurore pendent sous les îles : on y grimpe.\nLe ciel vit : aurores, étoiles filantes, astéroïdes entre les îles, et une bande-son à écouter.\nLa Couronne céleste flotte tout en haut du ciel : un anneau de 16\u00a0blocs de rayon, quatre piliers incassables aux points cardinaux et, au sud, le socle de la couronne. L'astrolabe la trouve. Une clé des astres (4 lingots d'abyssium, un noyau du gardien, un halo de l'Archonte et un cœur du néant) utilisée sur le socle allume l'Étoile mourante : 3 000 points de vie, 50\u00a0% de plus par joueur de plus, armure 16, une sphère qui dérive de 3 à 6\u00a0blocs au-dessus de l'anneau.\nChaque joueur a une jauge de chaleur, de 0 à 100, au-dessus de ses cœurs. Elle monte quand l'Étoile te voit : 3 par seconde, 6 à 8\u00a0blocs d'elle ou moins. À l'ombre d'un pilier, elle descend de 8 par seconde. À 100, tu t'embrases : 35\u00a0% de tes points de vie max, 5\u00a0s de feu, puis la jauge retombe à 50. Le voile du néant (4 écailles du néant, que le Léviathan laisse, et 4 lingots d'abyssium) divise toute montée par deux, depuis n'importe quelle case de l'inventaire.\nPremière phase : des anneaux d'éruption qu'on saute (10 dégâts, +15 de chaleur) et des taches solaires, des ombres au sol où le plasma tombe 1,5\u00a0s plus tard (12 dégâts, +10). Sous 60\u00a0% de sa vie, toutes les 40\u00a0s, elle lance de 1 à 3 naines blanches (40 points de vie) qui tournent 20\u00a0s autour de l'anneau : abattue, une naine retire 40 de chaleur aux joueurs à 8\u00a0blocs ; laissée en vie, elle retombe dans l'Étoile, la soigne de 5\u00a0% et déclenche une éruption. Toutes les 15\u00a0s, la gravité t'attire 3\u00a0s vers elle, et ses anneaux accélèrent juste avant.\nSous 25\u00a0% : la supernova, toutes les 40\u00a0s. L'Étoile revient au centre et se charge 8\u00a0s (la chaleur monte deux fois plus vite), puis tout joueur qu'elle voit perd 90\u00a0% de ses points de vie max. Cache-toi derrière un pilier : chaque pilier qui t'a abrité prend une fêlure, et à deux fêlures il est fondu et ne protège plus. Après l'éclat, elle s'épuise 10\u00a0s. Chaque participant reçoit son trophée, 1 000 points d'expérience et la relique Nova (sûre à la première victoire, puis une fois sur cinq).\nLe Cadran des astres flotte vers Y 190, sous la Couronne : un disque de 20\u00a0blocs de rayon cerclé d'or, douze marques d'heure sur le bord, trois socles de sablier et, au nord, le socle du cadran. L'astrolabe le trouve. L'Étoile laisse 2 cendres de naine blanche à chaque participant : 2 cendres, 4 lingots d'abyssium et 1 horloge font le remontoir des astres, qui, utilisé sur le socle, fait descendre le Chronarque, l'automate gardien du temps : 4\u00a0500 points de vie, 50\u00a0% de plus par joueur de plus, armure 18 ; sa barre compte le temps avant minuit. Sa grande aiguille balaie le disque (10 dégâts et un fort recul) : saute-la. De près, il lève son balancier une seconde, puis frappe (12 dégâts). Toutes les 15\u00a0secondes, la sonnerie allume 3, 5 puis 7 secteurs, qui frappent 1,5\u00a0seconde plus tard (25\u00a0% de tes points de vie max) : au moins 5 secteurs restent sûrs. La stase vise chacun son tour : un cercle d'horloge tictaque au-dessus de ta tête, puis tu es figé 4\u00a0secondes et ton secteur s'allume, puis frappe (40\u00a0% de tes points de vie max ; l'aiguille qui passe sur toi, 30\u00a0%). Le sablier de cendre (4 cendres, 2 lingots d'abyssium et 1 verre) réduit la stase à une seconde, depuis n'importe quelle case de l'inventaire : il te reste 1,5\u00a0seconde pour sortir du secteur. À 50\u00a0% puis à 20\u00a0% de sa vie, il rembobine 10\u00a0secondes au centre, invulnérable, et des sabliers se posent sur les socles (un par joueur, 3 au plus) : brise-les tous (3 coups chacun) : le premier brisé ouvre une fenêtre de 2\u00a0secondes pour briser les autres ; réussi, il se dérègle 8\u00a0secondes ; sinon, il regagne ce qu'il a perdu dans les 20\u00a0dernières secondes (15\u00a0% de sa vie au plus). Après le premier rembobinage, toutes les 20\u00a0secondes, des échos pâles rejouent tes 5\u00a0dernières secondes de trajet (6 dégâts et Lenteur II) ; après le second, une petite aiguille de 12\u00a0blocs tourne aussi. À minuit, après 15\u00a0minutes de combat, les douze heures frappent tout le Cadran toutes les 3\u00a0secondes (25\u00a0%). Chaque participant reçoit son trophée, 1\u00a0500 points d'expérience, le progrès « Maître des heures » et la relique Contretemps (sûre à la première victoire, puis une fois sur cinq) : posée à l'autel sur l'épée en abyssium, chaque coup garde 30\u00a0% de ses dégâts, qui éclatent 2\u00a0secondes plus tard.\nLe Puits est l'arène du Dévoreur d'étoiles, tout au fond de Stellaria, sous les îles, vers Y\u00a024 : une plateforme ronde de pierre d'horizon de 18\u00a0blocs de rayon au-dessus du vide, l'horizon au centre (un disque noir de 3\u00a0blocs de rayon), quatre pylônes d'ancrage incassables à 6,5\u00a0blocs du centre et, au sud sur le bord, l'autel du puits. Il est rare, un au plus par zone d'environ 2\u00a0000\u00a0blocs de côté : l'astrolabe le trouve. Le Chronarque laisse 2 rouages d'éternité à chaque participant : 2 rouages, 4 lingots d'abyssium et 1 étoile du Nether font l'étoile captive, qui, posée sur l'autel, fait monter du vide le Dévoreur d'étoiles : 6\u00a0000 points de vie, 50\u00a0% de plus par joueur de plus, armure 20, une gueule d'ombre cerclée d'un disque qui tourne, qui flotte au-dessus de l'horizon et ne bouge pas. Il attire sans cesse chaque participant vers le centre : on marche contre, et on n'en sent que le quart en l'air. L'ancre d'éternité (4 rouages, 4 lingots d'abyssium et 1 enclume) divise l'attraction par deux, depuis n'importe quelle case de l'inventaire. Sur l'horizon ou au-dessus, tu perds 40\u00a0% de tes points de vie max par seconde. Toutes les 40\u00a0s, l'anneau du bord craque 3\u00a0s, puis il est rongé : le rayon sûr passe de 18 à 8\u00a0blocs en moins de 7\u00a0minutes, et au-delà, avec ou sans bloc sous les pieds, tu perds 10\u00a0% par seconde ; tout redevient intact à sa mort et à son repos. Il enchaîne ses attaques presque sans répit : une seconde après la fin de l'une, la suivante part, chacune à son tour. Toutes les 6\u00a0s (4\u00a0s en dernière phase), la dévoration relie un joueur à la gueule, chacun son tour, par une ligne sombre pendant 1\u00a0s, puis un rayon part : seul un pylône l'arrête. Touché, tu perds 35\u00a0% et l'objet en main a ses imprégnations éteintes 10\u00a0s (grisées dans l'infobulle, Coupe-Monde compris ; la relique reste) : change d'arme pendant la ligne. Le contact fait 14 dégâts, toutes les 0,5\u00a0s. Sous 66\u00a0% de sa vie, toutes les 5\u00a0s, il recrache un souvenir des boss d'avant, chacun son tour : les lances de l'Archonte (deux vagues de cercles d'or sous chaque joueur, qui frappent 1,5\u00a0s plus tard : 25\u00a0%), la plongée du Léviathan (une ligne de particules en travers du Puits, puis 1,5\u00a0s plus tard un serpent fantôme qui la suit : 40\u00a0% et un recul), la supernova de l'Étoile mourante (il blanchit 5\u00a0s, puis 90\u00a0% à qui il voit : cache-toi derrière un pylône) et l'aiguille du Chronarque (une aiguille fantôme fait un tour en 4,5\u00a0s : saute-la, 25\u00a0%). Sous 33\u00a0%, les souvenirs continuent, toutes les 7\u00a0s, et l'attraction monte de 40\u00a0%. Toutes les 15\u00a0s, des mangeurs du vide (un par joueur, de 1 à 4, 30 points de vie) volent vers toi et s'accrochent : tant qu'un mangeur te tient, ton attraction double encore ; un ou deux coups le tuent. Toutes les 25\u00a0s, la singularité : le ciel s'assombrit et un des quatre pylônes s'allume ; 4\u00a0s plus tard, l'attraction devient écrasante pendant 4\u00a0s, sauf à 2,5\u00a0blocs ou moins du pylône allumé : cours-y. Après chaque singularité, il est épuisé 3\u00a0s et subit le double des dégâts : c'est la vraie fenêtre pour le frapper. Chaque participant reçoit son trophée, 2\u00a0500 points d'expérience, le défi « Au-delà des étoiles » et la relique Horizon (sûre à la première victoire, puis une fois sur cinq) : posée à l'autel sur l'épée en abyssium, chaque coup rend 10\u00a0% de ses dégâts (4\u00a0PV au plus), et le dixième ouvre un puits qui attire les monstres proches.\n\nLes dix biomes (le même classement que le progrès « Explorateur des étoiles », qui demande de tous les visiter) :\nPrairie stellaire : Le premier biome de Stellaria, là où arrive le portail. Sol : l'herbe stellaire, rose, sur la pierre astrale. Arbres : le bois d'astre, aux feuilles d'aurore. Plantes : les fleurs de comète, l'herbe d'étoiles et les fleurs de lune. Les lapins lunaires y bondissent et les méduses y flottent.\nChamps de cristal : De la pierre astrale presque nue. Sol : la pierre astrale. Pas d'arbre : des cristaux célestes sortent du sol (des éclats célestes quand on les casse) et des cristaux isolés sont semés partout. Les météorites vagabondes y rebondissent.\nBosquet d'aurore : Le biome des grands arbres d'astre. Sol : l'herbe stellaire. Arbre : le bois d'astre, aux feuilles d'aurore qui luisent. Plantes : fleurs de comète, herbe d'étoiles et fleurs de lune, et des vignes d'aurore qui pendent sous les îles : on y grimpe.\nJardins lunaires : Gris argenté et paisible. Sol : l'herbe lunaire. Arbre : le saule lunaire, au tronc pâle et aux branches qui retombent, feuillage lilas pâle. Plantes : les lunebaies, une liane qui pend des feuilles du saule et porte des baies lumineuses (elles se mangent vite et donnent 10\u00a0s de vision nocturne), des fleurs de lune en nombre et l'herbe argentée, basse et arrondie.\nBois de la nébuleuse : Violet et haut. Sol : l'herbe de nébuleuse. Arbre : le nébulier, un très grand arbre au tronc de 2\u00a0×\u00a02 et à la couronne rose et violette. Plantes : des lianes nébuleuses lumineuses sous la couronne, et la fougère nébuleuse.\nVergers solaires : Doré et rond. Sol : l'herbe solaire. Arbre : l'arbre solaire, petit, au feuillage doré ; certaines feuilles portent des fruits solaires, qu'on récolte sans casser l'arbre. Un fruit solaire se mange : faim 5, Régénération I pendant 5\u00a0s. Plante : la pétale-soleil, une fleur.\nRécifs du ciel : Des coraux au milieu du ciel. Sol : le sable d'étoile, qui ne tombe pas : les îles tiennent. Pas d'arbre : des coraux géants ramifiés, en blocs de corail céleste rose, sarcelle et lilas, qui ne meurent jamais hors de l'eau. Plante : l'anémone céleste, qui luit.\nTaillis du vide : Sombre, brume violette épaisse et proche. Sol : l'herbe du néant sur la terre du néant. Arbre : le bois d'ombre, au tronc noir veiné de cyan lumineux, au feuillage violet très sombre et à la silhouette tordue. Plante : le champignon d'ombre, qui luit faiblement en cyan.\nFriches de givre d'étoile : Pâle et froid. Sol : la neige d'étoile et la glace d'étoile, qui glisse, ne fond jamais et luit légèrement. Arbre : le pin givré, en sapin aux aiguilles givrées piquées d'étoiles. Relief : des pics de glace d'étoile. Plante : la fougère de givre.\nLande cendrée : Gris et orangé. Sol : la cendre d'étoile, qui ne tombe pas. Relief : des cratères de météorite, bordés de scorie et tapissés de cendre ardente ; la cendre ardente luit et brûle qui marche dessus, comme le bloc de magma. Arbre : le bois calciné, des arbres morts sans feuilles, qui ne se replantent pas. Plante : la brindille calcinée.\nLes animaux : le mouton nébuleux paît dans la Prairie stellaire et les Jardins lunaires, en groupes de 2 à 4. Il se tond à la main ou au distributeur : 1 à 3 laines tirées au hasard parmi rose, magenta, violette, bleu clair et cyan, jamais blanche, et aucune teinture n'y change rien. Il broute sans changer l'herbe en terre, se reproduit avec des lunebaies, et donne 1 ou 2 gigots nébuleux (cuits s'il brûle), plus 1 laine s'il n'est pas tondu.\nLa vache-comète vit dans les Bois de la nébuleuse et le Bosquet d'aurore, en groupes de 2 à 4. Un seau sur un adulte donne du lait d'étoile : le boire efface les effets comme le lait, puis donne Chute lente pendant 30\u00a0s, et le seau revient. Elle se reproduit avec de la fougère nébuleuse, et donne 0 à 2 cuirs et 1 à 3 steaks de comète.\nLa poule astrale picore dans les Vergers solaires et la Prairie stellaire, en groupes de 2 à 4. Elle pond des œufs d'étoile, jamais d'œufs ordinaires. Lancé ou tiré par un distributeur, un œuf d'étoile éclôt en poussin astral avec les chances de l'œuf ordinaire : 1 sur 8, dont 1 sur 32 en donne quatre. Elle se reproduit avec des pétales-soleil, et donne 0 à 2 plumes et 1 aile astrale.\nLe poisson des nues nage dans l'air des Récifs du ciel, en bancs de 3 à 6, à moins de 6\u00a0blocs au-dessus d'une île. Il ne tombe jamais, suit son meneur, fuit quand on le frappe et disparaît loin des joueurs. Il donne 1 poisson des nues (cuit s'il brûle) et, 1 fois sur 20, de la poudre d'os ; il ne se reproduit pas.\nLa cuisine des étoiles : le gigot nébuleux (faim 2, cuit 7), le steak de comète (3, cuit 9), l'aile astrale (2, cuite 7) et le poisson des nues (2, cuit 6) se cuisent au four, au fumoir ou au feu de camp. Le poisson des nues cuit donne en plus Chute lente pendant 10\u00a0s.\nLe rôdeur du néant vit dans le Taillis du vide, jamais ailleurs, et ni monstre ni météorite n'apparaît sur les plateformes d'arrivée. Au-delà de 8\u00a0blocs on n'en voit que les yeux ; de près, il se révèle, puis il bondit sur sa proie. Il laisse 0 à 2 éclats d'ombre : un éclat d'ombre entouré de 8 pépites de fer fait une lanterne du néant, posée ou suspendue.\nLe spectre de givre vit dans les Friches de givre d'étoile, jamais ailleurs, seul ou par deux. Il vole sans jamais tomber, de 2 à 6 blocs au-dessus du sol, et reste au-dessus des îles : sans île sous lui, il revient. Toutes les 2 s, il lance sur une cible à 16 blocs ou moins un éclat de givre qui lui fait 3 dégâts et la ralentit (Lenteur II pendant 3 s) ; il ne casse aucun bloc et n'atteint pas un autre spectre. Il laisse 1 à 2 éclats de givre (chaque niveau de Butin en ajoute un) : 4 éclats font un bloc de glace d'étoile.\nLe golem de scorie vit dans la Lande cendrée, jamais ailleurs, et seul. Lent et lourd (50 points de vie, aucun recul), il frappe pour 9 dégâts et projette en l'air. Le feu, la lave et la cendre ardente ne lui font rien. Il laisse 1 à 3 braises d'astre (chaque niveau de Butin en ajoute une) et, une fois sur 5, un bloc de scorie. La braise d'astre est un combustible : elle brûle 3 200 ticks, le double du charbon. Pour affronter le feu, le sorbet stellaire (un éclat de givre, un fruit solaire et un bol) donne Résistance au feu pendant 60 s.\nChacun des sept nouveaux biomes a son propre morceau, qui alterne avec une musique de Minecraft ; les trois biomes d'origine (prairie, champs de cristal et bosquet d'aurore) gardent celle de Stellaria.",
                "The Stellar Portal: a vertical 5\u00a0×\u00a05 ring (15 frames + the controller in the bottom middle). It opens with 1,000,000\u00a0FE, then 200\u00a0FE/t and 25,000\u00a0FE per crossing. The way back is free.\nStellaria: floating islands under a starry sky. Gravity is low and the void doesn't kill: the stars bring you back to your arrival point.\nMine celestium in astral stone, gather jelly from the jellyfish, beware of meteorites. In observatories, a Summoning Crystal on the altar calls the Stellar Guardian.\nAurorite, the dawn ore, hides in small veins of 4\u00a0blocks just under the surface of the islands, in astral stone. Only a Piko tool of Ardent Celestium or higher harvests it; raw aurorite smelts into an ingot and melts in the forge.\nThe Archon guards the vault of the sanctuaries, where two priestess statues face each other. A Starlit Prayer (a Summoning Crystal and 4 Ardent Celestium ingots) used on one of them awakens her: 800 health, and 50% more per extra player. Step out of the golden circles of her lances of light and hit her orbs back with a weapon: each one costs her 4% of her health. Below half health she prays inside a bubble nothing can pierce, as long as her four sentinels, born from the corner crystals, live; once the bubble bursts she teleports and casts two lances at once. Every participant gets her halo (aurorium depends on it), her trophy and experience, and the statue returns when she dies.\nAbyssite is taken from the ceilings of the islands that overlook the void, in veins of 2 to 4 astral stone blocks: only a Piko tool of tier 7 or higher harvests it. The Abyss is the Leviathan's arena: at most one per area of about 1,000\u00a0blocks, where the void is wide enough. A round 17-block platform with the Void Altar at its center, four 9-block platforms at the cardinal points joined by bridges, an upside-down rock above, void everywhere else. The Astrolabe finds it: sneak + right-click switches its target from the sanctuary to the Abyss.\nA Void Lure (4 aurorium ingots, an Archon's halo and 4 raw abyssite) used on the altar raises the Void Leviathan: 1,200 health, 50% more per extra player, a 17-block serpent that circles the altar. Every attack is prepared at least a second before it lands, and none breaks a block. Dive: it roars, its eyes light up and a line of particles marks its path; 1.5\u00a0s later it follows the line (14 damage and a strong knockback): step off the line. Breath: a cone of shadow clouds that stay 8\u00a0s (Darkness and 2 damage per second). Pass: a high-pitched roar and dark particles announce that it dashes at a distant player; it only bites (12 damage) during that pass, once the warning is over. Below half health, four abyss crystals rise on the pedestals and heal it 0.5% of its health per second each, through a visible beam: they have only 20 health and only fear real players. In this phase, every 20\u00a0s, a whirlpool is announced for 1.5\u00a0s, then pulls players toward the edge of their platform for 4\u00a0s; whoever falls is brought back to the platform with 4 damage. Every participant gets their Void Heart (it melts into Leviathan essence: abyssium depends on it), their trophy, 400 experience points and the \"Lord of the Abyss\" advancement.\nBuild and decorate: stairs, slabs and walls of astral stone, astral bricks and sanctuary bricks; pillar, chiseled and cracked bricks; starwood door, trapdoor and fence; star priestess statue, telescope and orrery. Aurora vines hang under the islands: climb them.\nThe sky is alive: auroras, shooting stars, asteroids between the islands, and a soundtrack to listen to.\nThe Celestial Crown floats at the very top of the sky: a ring of 16\u00a0blocks radius, four unbreakable pillars at the cardinal points and, to the south, the crown socle. The Astrolabe finds it. A Star Key (4 abyssium ingots, a Guardian Core, an Archon's Halo and a Void Heart) used on the socle lights the Dying Star: 3,000 health, 50% more per extra player, armor 16, a sphere that drifts 3 to 6\u00a0blocks above the ring.\nEvery player has a heat gauge, from 0 to 100, above their hearts. It rises while the Star sees you: 3 per second, 6 within 8\u00a0blocks of it. In the shade of a pillar it drops by 8 per second. At 100 you ignite: 35% of your max health, 5\u00a0s of fire, then the gauge falls back to 50. The Void Veil (4 Void Scales, which the Leviathan leaves, and 4 abyssium ingots) halves every rise, from any inventory slot.\nFirst phase: eruption rings you jump over (10 damage, +15 heat) and sunspots, shadows on the ground where plasma lands 1.5\u00a0s later (12 damage, +10). Below 60% health, every 40\u00a0s, it throws 1 to 3 White Dwarfs (40 health) that circle the ring for 20\u00a0s: a slain dwarf removes 40 heat from players within 8\u00a0blocks; left alive, it falls back into the Star, heals it 5% and triggers an eruption. Every 15\u00a0s, gravity pulls you toward it for 3\u00a0s, and its rings speed up just before.\nBelow 25%: the supernova, every 40\u00a0s. The Star returns to the center and charges for 8\u00a0s (heat rises twice as fast), then every player it sees loses 90% of their max health. Hide behind a pillar: each pillar that sheltered you takes a crack, and at two cracks it is molten and no longer protects. After the blast it is exhausted for 10\u00a0s. Every participant gets their trophy, 1,000 experience points and the Nova Relic (guaranteed on the first victory, then one time in five).\nThe Star Dial floats around Y 190, below the Crown: a disc of 20\u00a0blocks radius rimmed with gold, twelve hour marks on the edge, three hourglass sockets and, to the north, the dial socle. The Astrolabe finds it. The Star leaves 2 White Dwarf Ashes to every participant: 2 ashes, 4 abyssium ingots and 1 clock make the Star Winder, which, used on the socle, brings down the Chronarch, the clockwork guardian of time: 4,500 health, 50% more per extra player, armor 18; its bar counts down to midnight. Its long hand sweeps the disc (10 damage and a strong knockback): jump over it. Up close, it raises its pendulum for one second, then strikes (12 damage). Every 15\u00a0seconds, the chime lights 3, 5 then 7 sectors, which strike 1.5\u00a0seconds later (25% of your max health): at least 5 sectors always stay safe. Stasis targets each player in turn: a clock ring ticks above your head, then you are frozen for 4\u00a0seconds and your sector lights up, then strikes (40% of your max health; the hand passing over you, 30%). The Ash Hourglass (4 ashes, 2 abyssium ingots and 1 glass) cuts stasis to one second, from any inventory slot: you then have 1.5\u00a0seconds to leave the sector. At 50% then 20% health, it rewinds for 10\u00a0seconds at the center, invulnerable, and hourglasses appear on the sockets (one per player, 3 at most): break them all (3 hits each): the first one broken opens a 2-second window to break the others; if you make it, it jams for 8\u00a0seconds; otherwise it regains what it lost in the last 20\u00a0seconds (15% of its health at most). After the first rewind, every 20\u00a0seconds, pale echoes replay your last 5\u00a0seconds of movement (6 damage and Slowness II); after the second, a short 12-block hand turns as well. At midnight, after 15\u00a0minutes of fighting, the twelve hours strike the whole Dial every 3\u00a0seconds (25%). Every participant gets their trophy, 1,500 experience points, the \"Master of Hours\" advancement and the Afterstrike Relic (guaranteed on the first victory, then one time in five): set at the altar on the abyssium sword, each hit stores 30% of its damage, which bursts 2\u00a0seconds later.\nThe Gravity Well is the Star Devourer's arena, deep down in Stellaria below the islands, around Y\u00a024: a round platform of horizon stone, 18\u00a0blocks in radius, above the void, the horizon at its center (a black disc of 3\u00a0blocks radius), four unbreakable anchor pylons 6.5\u00a0blocks from the center and, to the south on the edge, the Well Altar. It is rare, at most one per area of about 2,000\u00a0blocks across: the Astrolabe finds it. The Chronarch leaves 2 Eternity Cogs to every participant: 2 cogs, 4 abyssium ingots and 1 nether star make the Captive Star, which, set on the altar, raises the Star Devourer from the void: 6,000 health, 50% more per extra player, armor 20, a maw of shadow ringed by a spinning disc, which floats above the horizon and never moves. It keeps pulling every participant toward the center: you can walk against it, and you only feel a quarter of it in the air. The Eternity Anchor (4 cogs, 4 abyssium ingots and 1 anvil) halves the pull, from any inventory slot. On the horizon or above it, you lose 40% of your max health per second. Every 40\u00a0s, the edge ring cracks for 3\u00a0s, then it is eroded: the safe radius shrinks from 18 to 8\u00a0blocks in under 7\u00a0minutes, and beyond it, with or without a block underfoot, you lose 10% per second; everything turns back intact when it dies or rests. It chains its attacks with almost no respite: one second after one ends, the next one starts, each in turn. Every 6\u00a0s (4\u00a0s in the last phase), the devouring ties a player to the maw, each in turn, with a dark line for 1\u00a0s, then a beam fires: only a pylon stops it. If it hits, you lose 35% and the item in your hand has its infusions switched off for 10\u00a0s (greyed out in the tooltip, World Cleaver included; the relic stays): switch weapons during the line. Contact deals 14 damage, every 0.5\u00a0s. Below 66% of its health, every 5\u00a0s, it spits out a memory of the earlier bosses, in turn: the Archon's lances (two waves of golden circles under each player, which strike 1.5\u00a0s later: 25%), the Leviathan's dive (a line of particles across the Well, then 1.5\u00a0s later a ghost serpent follows it: 40% and knockback), the Dying Star's supernova (it whitens for 5\u00a0s, then 90% to whoever it sees: hide behind a pylon) and the Chronarch's hand (a ghost hand turns once in 4.5\u00a0s: jump over it, 25%). Below 33%, the memories keep coming, every 7\u00a0s, and the pull grows by 40%. Every 15\u00a0s, void eaters (one per player, 1 to 4, 30 health) fly at you and latch on: while an eater holds you, your pull doubles again; one or two hits kill it. Every 25\u00a0s, the singularity: the sky darkens and one of the four pylons lights up; 4\u00a0s later the pull becomes crushing for 4\u00a0s, except within 2.5\u00a0blocks of the lit pylon: run there. After each singularity it is exhausted for 3\u00a0s and takes double damage: that is the real window to strike it. Every participant gets their trophy, 2,500 experience points, the \"Beyond the Stars\" challenge and the Horizon Relic (guaranteed on the first victory, then one time in five): set at the altar on the abyssium sword, each hit heals 10% of its damage (4\u00a0HP at most), and the tenth opens a well that pulls nearby monsters in.\n\nThe ten biomes (the same list as the \"Star Explorer\" advancement, which asks you to visit all of them):\nStellar Meadows: The first biome of Stellaria, where the portal arrives. Ground: stellar grass, pink, over astral stone. Trees: starwood, with aurora leaves. Plants: comet flowers, star grass and moon blooms. Moon rabbits hop here and jellyfish float by.\nCrystal Fields: Almost bare astral stone. Ground: astral stone. No trees: sky crystals stand out of the ground (they drop celestial shards when broken) and single crystals are scattered everywhere. Wandering meteorites bounce around here.\nAurora Grove: The biome of the tall starwood trees. Ground: stellar grass. Tree: starwood, with glowing aurora leaves. Plants: comet flowers, star grass and moon blooms, and aurora vines hanging under the islands: you can climb them.\nLunar Gardens: Silvery and peaceful. Ground: moonlit grass. Tree: the moonwillow, with a pale trunk, drooping branches and pale lilac leaves. Plants: moonberries, a vine that hangs from the willow's leaves and bears glowing berries (eaten fast, they give 10\u00a0s of night vision), plenty of moon blooms and silverleaf grass, low and rounded.\nNebula Woods: Purple and tall. Ground: nebula grass. Tree: the nebulwood, a very tall tree with a 2\u00a0×\u00a02 trunk and a pink and purple crown. Plants: glowing nebula vines under the crown, and the nebula fern.\nSunfruit Orchards: Golden and round. Ground: sunlit grass. Tree: the sunwood, small, with golden leaves; some leaves carry sun fruits, which you pick without breaking the tree. A sun fruit is food: hunger 5, Regeneration I for 5\u00a0s. Plant: the sun petal, a flower.\nSky Reefs: Corals in the middle of the sky. Ground: star sand, which does not fall, so the islands hold. No trees: giant branching corals, made of pink, teal and lilac sky coral blocks that never die out of water. Plant: the sky anemone, which glows.\nVoid Thicket: Dark, with a thick violet fog close by. Ground: void grass over void soil. Tree: the shadewood, with a black trunk veined with glowing cyan, very dark violet leaves and a twisted silhouette. Plant: the shade shroom, which glows faintly cyan.\nStarfrost Wastes: Pale and cold. Ground: star snow and star ice, which is slippery, never melts and glows faintly. Tree: the frostpine, a fir with frosted needles studded with stars. Landform: star ice spikes. Plant: the frost fern.\nAshen Heath: Grey and orange. Ground: star ash, which does not fall. Landform: meteorite craters, ringed with scoria and lined with ember ash; the ember glows and burns whoever walks on it, like a magma block. Tree: charwood, dead trees without leaves, which cannot be replanted. Plant: the cinder twig.\nAnimals: the nebula sheep grazes in the Stellar Meadows and the Lunar Gardens, in groups of 2 to 4. It is sheared by hand or by dispenser: 1 to 3 wool drawn at random among pink, magenta, purple, light blue and cyan, never white, and no dye changes it. It grazes without turning grass into dirt, breeds with moonberries, and drops 1 or 2 nebula mutton (cooked if it burns), plus 1 wool if it was not sheared.\nThe comet cow lives in the Nebula Woods and the Aurora Grove, in groups of 2 to 4. A bucket on an adult gives star milk: drinking it clears effects like milk, then gives Slow Falling for 30\u00a0s, and the bucket comes back. It breeds with nebula fern, and drops 0 to 2 leather and 1 to 3 comet steaks.\nThe astral chicken pecks in the Sunfruit Orchards and the Stellar Meadows, in groups of 2 to 4. It lays star eggs, never ordinary eggs. Thrown or fired from a dispenser, a star egg hatches an astral chick with the odds of the ordinary egg: 1 in 8, of which 1 in 32 gives four. It breeds with sun petal, and drops 0 to 2 feathers and 1 astral wing.\nThe cloudfish swims in the air of the Sky Reefs, in schools of 3 to 6, within 6\u00a0blocks above an island. It never falls, follows its leader, flees when hit and vanishes far from players. It drops 1 cloudfish (cooked if it burns) and, 1 time in 20, bone meal; it does not breed.\nStar cooking: nebula mutton (hunger 2, cooked 7), comet steak (3, cooked 9), astral wing (2, cooked 7) and cloudfish (2, cooked 6) cook in a furnace, a smoker or a campfire. Cooked cloudfish also gives Slow Falling for 10\u00a0s.\nThe void prowler lives in the Void Thicket, nowhere else, and neither monsters nor meteorites spawn on the arrival platforms. Beyond 8\u00a0blocks you only see its eyes; up close it shows itself, then pounces on its prey. It drops 0 to 2 shadow shards: a shard ringed by 8 iron nuggets makes a void lantern, standing or hanging.\nThe frost spectre lives in the Starfrost Wastes, nowhere else, alone or in pairs. It flies and never falls, 2 to 6 blocks above the ground, and stays above the islands: with no island under it, it comes back. Every 2 s it throws a frost shard at a target within 16 blocks: 3 damage and Slowness II for 3 s; it breaks no block and does not hit another spectre. It drops 1 to 2 frost shards (each level of Looting adds one): 4 shards make a block of star ice.\nThe scoria golem lives in the Ashen Heath, nowhere else, and alone. Slow and heavy (50 health, no knockback), it hits for 9 damage and throws its target into the air. Fire, lava and ember ash do nothing to it. It drops 1 to 3 star embers (each level of Looting adds one) and, 1 time in 5, a block of scoria. The star ember is a fuel: it burns for 3,200 ticks, twice as long as coal. To face the fire, the stellar sorbet (a frost shard, a sun fruit and a bowl) gives Fire Resistance for 60 s.\nEach of the seven new biomes has its own track, alternating with a Minecraft one; the three original biomes (meadows, crystal fields and aurora grove) keep Stellaria's.");
    }

    /** Un liquide Piko : son type, son bloc liquide et son seau. */
    private static void fluid(Keys k, String id, String fr, String en, String frBucket, String enBucket) {
        k.key("fluid_type.piko." + id, fr, en);
        k.key("block.piko." + id, fr, en);
        k.key("item.piko." + id + "_bucket", frBucket, enBucket);
    }
}

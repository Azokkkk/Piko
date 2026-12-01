package fr.piko.datagen;

import fr.piko.tool.ToolTier;

import fr.piko.Piko;
import fr.piko.armor.ModuleType;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.ChangeDimensionTrigger;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.KilledTrigger;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * Arbre de progres « Piko » : il guide le joueur du premier minerai au Reacteur Stellaire.
 * Chaque progres se debloque en obtenant un objet ; sa description dit ce qu'il faut faire.
 * Les textes sont aussi lus par PikoLang (francais et anglais).
 */
public final class PikoAdvancements implements AdvancementProvider.AdvancementGenerator {
    public record Node(String id, String parent, Supplier<? extends ItemLike> icon, AdvancementType type,
                       String titleFr, String descFr, String titleEn, String descEn, Supplier<ItemPredicate[]> unlock) {}

    private static Supplier<ItemPredicate[]> items(Supplier<? extends ItemLike>... items) {
        return () -> {
            ItemPredicate[] out = new ItemPredicate[items.length];
            for (int i = 0; i < items.length; i++) {
                out[i] = ItemPredicate.Builder.item().of(items[i].get()).build();
            }
            return out;
        };
    }

    /** Un outil Piko (n'importe quelle sorte) au niveau donne (0 = stellarite ... 4 = astralium). */
    private static Supplier<ItemPredicate[]> toolTier(int tier) {
        return () -> new ItemPredicate[] {ItemPredicate.Builder.item()
                .of(PikoItems.tools().stream().map(t -> (ItemLike) t.get()).toArray(ItemLike[]::new))
                .hasComponents(DataComponentPredicate.builder().expect(PikoDataComponents.TOOL_TIER.get(), ToolTier.values()[tier].key()).build()).build()};
    }

    /** Un outil Piko ou une piece d'armure stellaire au palier donne : les deux gardent leur rang dans le meme composant. */
    private static Supplier<ItemPredicate[]> pieceTier(int tier) {
        return () -> new ItemPredicate[] {ItemPredicate.Builder.item()
                .of(java.util.stream.Stream.concat(PikoItems.tools().stream(),
                        java.util.stream.Stream.of(PikoItems.STELLAR_HELMET, PikoItems.STELLAR_CHESTPLATE, PikoItems.STELLAR_LEGGINGS, PikoItems.STELLAR_BOOTS))
                        .map(t -> (ItemLike) t.get()).toArray(ItemLike[]::new))
                .hasComponents(DataComponentPredicate.builder().expect(PikoDataComponents.TOOL_TIER.get(), ToolTier.values()[tier].key()).build()).build()};
    }

    /** Une epee Piko qui porte une relique, Nova, Contretemps ou Horizon (le composant piko:relic) : posee a l'autel d'impregnation, ou deja sur une epee trouvee. */
    private static Supplier<ItemPredicate[]> relicSwords() {
        return () -> new ItemPredicate[] {swordWith(fr.piko.tool.relic.Relic.NOVA), swordWith(fr.piko.tool.relic.Relic.AFTERSTRIKE),
                swordWith(fr.piko.tool.relic.Relic.HORIZON)};
    }

    private static ItemPredicate swordWith(fr.piko.tool.relic.Relic relic) {
        return ItemPredicate.Builder.item().of(PikoItems.SWORD.get())
                .hasComponents(DataComponentPredicate.builder().expect(PikoDataComponents.RELIC.get(), relic.key()).build()).build();
    }

    public static final List<Node> NODES = List.of(
            new Node("piko", null, PikoItems.STELLARITE_INGOT, AdvancementType.TASK,
                    "Piko", "Mine ta première stellarite (Overworld, de Y −48 à 32)",
                    "Piko", "Mine your first stellarite (Overworld, Y −48 to 32)",
                    items(PikoItems.RAW_STELLARITE, PikoItems.STELLARITE_ORE)),
            new Node("generator", "piko", PikoItems.COMBUSTION_GENERATOR, AdvancementType.TASK,
                    "Première étincelle", "Fabrique un générateur à combustion : 40 FE/t",
                    "First Spark", "Craft a Combustion Generator: 40 FE/t", items(PikoItems.COMBUSTION_GENERATOR)),
            new Node("cables", "generator", PikoItems.COPPER_CABLE, AdvancementType.TASK,
                    "Le courant passe", "Relie tes machines avec des câbles d'énergie",
                    "Power Flows", "Link your machines with energy cables", items(PikoItems.COPPER_CABLE)),
            new Node("machines", "cables", PikoItems.CRUSHER, AdvancementType.TASK,
                    "Usine en marche", "Fabrique un broyeur : un minerai donne 2 poudres",
                    "Factory Online", "Craft a Crusher: one ore gives 2 dusts", items(PikoItems.CRUSHER)),
            new Node("pipes", "machines", PikoItems.COPPER_ITEM_PIPE, AdvancementType.TASK,
                    "Tout circule", "Fabrique un tuyau d'objets ou de liquide",
                    "Everything Flows", "Craft an item or fluid pipe", items(PikoItems.COPPER_ITEM_PIPE, PikoItems.COPPER_FLUID_PIPE)),
            new Node("analyzer", "cables", PikoItems.ANALYZER, AdvancementType.TASK,
                    "Mesurer pour comprendre", "Fabrique un analyseur et clique sur une machine",
                    "Measure to Understand", "Craft an Analyzer and click a machine", items(PikoItems.ANALYZER)),
            new Node("filter", "pipes", PikoItems.PIPE_FILTER, AdvancementType.TASK,
                    "Tri sélectif", "Fabrique un filtre et pose-le sur un côté de tuyau",
                    "Sorted Out", "Craft a filter and put it on a pipe side", items(PikoItems.PIPE_FILTER)),
            new Node("storage", "machines", PikoItems.TERMINAL, AdvancementType.TASK,
                    "Mémoire infinie", "Monte un réseau de stockage : ordinateur central, lecteur et terminal",
                    "Infinite Memory", "Build a storage network: controller, drive and terminal",
                    items(PikoItems.STORAGE_CONTROLLER, PikoItems.TERMINAL)),
            new Node("wireless", "storage", PikoItems.WIRELESS_TERMINAL, AdvancementType.TASK,
                    "Le réseau dans la poche", "Fabrique un terminal sans fil",
                    "Network in Your Pocket", "Craft a Wireless Terminal", items(PikoItems.WIRELESS_TERMINAL)),
            new Node("fluid_storage", "storage", PikoItems.FLUID_DISK_64, AdvancementType.TASK,
                    "Tout se range", "Fabrique un disque de liquides pour ranger liquides et gaz",
                    "Everything Fits", "Craft a Fluid Disk to store fluids and gases",
                    items(PikoItems.FLUID_DISK_64, PikoItems.FLUID_DISK_256, PikoItems.FLUID_DISK_1024)),
            new Node("inventory_interface", "storage", PikoItems.INVENTORY_INTERFACE, AdvancementType.TASK,
                    "Le coffre branché", "Fabrique une interface d'inventaire : un coffre voisin rejoint le réseau",
                    "Plugged-In Chest", "Craft an Inventory Interface: a nearby chest joins the network", items(PikoItems.INVENTORY_INTERFACE)),
            new Node("bulk_disk", "storage", PikoItems.BULK_DISK, AdvancementType.GOAL,
                    "Sans fond", "Fabrique un disque massif : un seul objet, sans limite",
                    "Bottomless", "Craft a Bulk Disk: a single item, no limit", items(PikoItems.BULK_DISK)),
            new Node("experience_disk", "storage", PikoItems.EXPERIENCE_DISK_100K, AdvancementType.TASK,
                    "Rien ne se perd", "Fabrique un disque d'expérience : l'XP des fours vidés par le réseau s'y range",
                    "Nothing Is Lost", "Craft an Experience Disk: the XP of furnaces the network empties goes there",
                    items(PikoItems.EXPERIENCE_DISK_100K, PikoItems.EXPERIENCE_DISK_1M, PikoItems.EXPERIENCE_DISK_10M)),
            new Node("energy_disk", "storage", PikoItems.ENERGY_DISK_4M, AdvancementType.TASK,
                    "Le réseau sous tension", "Fabrique un disque d'énergie : l'ordinateur central s'y sert sans câble",
                    "Network Under Power", "Craft an Energy Disk: the storage computer draws from it without a cable",
                    items(PikoItems.ENERGY_DISK_4M, PikoItems.ENERGY_DISK_32M, PikoItems.ENERGY_DISK_256M, PikoItems.ENERGY_DISK_2048M)),
            new Node("autocraft", "storage", PikoItems.CRAFTING_PROCESSOR, AdvancementType.GOAL,
                    "L'usine qui pense", "Fabrique un processeur de fabrication et donne-lui des motifs",
                    "The Thinking Factory", "Craft a Crafting Processor and give it patterns", items(PikoItems.CRAFTING_PROCESSOR)),
            // Branche de l'autocraft : motif, premier lancement (accorde par le code), puis fournisseur, assembleur, grappe, mainteneur et sans fil
            new Node("autocraft_pattern", "autocraft", PikoItems.CRAFTING_PATTERN, AdvancementType.TASK,
                    "Recette gravée", "Grave un motif à l'encodeur de motifs",
                    "Set in Stone", "Engrave a pattern at the Pattern Encoder",
                    items(PikoItems.CRAFTING_PATTERN, PikoItems.PROCESSING_PATTERN)),
            new Node("autocraft_launch", "autocraft_pattern", PikoItems.TERMINAL, AdvancementType.TASK,
                    "Au travail\u00a0!", "Lance une fabrication depuis un terminal",
                    "Get to Work!", "Launch a craft from a terminal", none()),
            new Node("autocraft_provider", "autocraft_launch", PikoItems.PATTERN_PROVIDER, AdvancementType.TASK,
                    "Sous-traitance", "Fabrique un fournisseur de motifs pour faire travailler une machine",
                    "Outsourcing", "Craft a Pattern Provider to put a machine to work", items(PikoItems.PATTERN_PROVIDER)),
            new Node("autocraft_assembler", "autocraft_provider", PikoItems.MOLECULAR_ASSEMBLER, AdvancementType.TASK,
                    "Petites mains", "Fabrique un assembleur moléculaire",
                    "Tiny Hands", "Craft a Molecular Assembler", items(PikoItems.MOLECULAR_ASSEMBLER)),
            new Node("autocraft_cluster", "autocraft_launch", PikoItems.CRAFTING_CORE, AdvancementType.GOAL,
                    "Le cerveau de l'usine", "Colle une mémoire à un cœur de fabrication : la grappe s'allume",
                    "The Factory Brain", "Attach a storage block to a Crafting Core: the cluster lights up", none()),
            new Node("autocraft_keeper", "autocraft_launch", PikoItems.STOCK_KEEPER, AdvancementType.GOAL,
                    "Jamais à court", "Fabrique un mainteneur de stock",
                    "Never Run Out", "Craft a Stock Keeper", items(PikoItems.STOCK_KEEPER)),
            new Node("autocraft_wireless", "autocraft_launch", PikoItems.WIRELESS_CRAFTING_TERMINAL, AdvancementType.TASK,
                    "Établi de poche", "Améliore un terminal sans fil en terminal de fabrication",
                    "Pocket Workbench", "Upgrade a Wireless Terminal into a Wireless Crafting Terminal",
                    items(PikoItems.WIRELESS_CRAFTING_TERMINAL)),
            new Node("nova", "machines", PikoItems.NOVA_CHESTPLATE, AdvancementType.GOAL,
                    "Armure Nova", "Fabrique une pièce d'armure Nova",
                    "Nova Armor", "Craft a piece of Nova armor",
                    items(PikoItems.NOVA_HELMET, PikoItems.NOVA_CHESTPLATE, PikoItems.NOVA_LEGGINGS, PikoItems.NOVA_BOOTS)),
            new Node("reactor", "machines", PikoItems.REACTOR_CONTROLLER, AdvancementType.GOAL,
                    "Fusion stellaire", "Fabrique le contrôleur du Réacteur Stellaire : de 100 000 à 4 900 000 FE/t selon sa taille",
                    "Stellar Fusion", "Craft the Stellar Reactor controller: 100,000 to 4,900,000 FE/t depending on its size",
                    items(PikoItems.REACTOR_CONTROLLER)),
            new Node("plasma", "reactor", PikoItems.PLASMA_PORT, AdvancementType.TASK,
                    "Plasma apprivoisé", "Fabrique un port à plasma pour nourrir la forge",
                    "Tamed Plasma", "Craft a plasma port to feed the forge", items(PikoItems.PLASMA_PORT)),
            new Node("electrolysis", "pipes", PikoItems.ELECTROLYZER, AdvancementType.TASK,
                    "Eau en morceaux", "Fabrique un électrolyseur : l'eau devient hydrogène et oxygène",
                    "Water in Pieces", "Craft an Electrolyzer: water becomes hydrogen and oxygen", items(PikoItems.ELECTROLYZER)),
            new Node("dissolver", "electrolysis", PikoItems.NEBULA_DISSOLVER, AdvancementType.GOAL,
                    "Cinq pour un", "Fabrique un dissolveur nébulaire : un minerai donne 5 poudres",
                    "Five for One", "Craft a Nebula Dissolver: one ore gives 5 dusts", items(PikoItems.NEBULA_DISSOLVER)),
            new Node("turbine", "reactor", PikoItems.STEAM_TURBINE, AdvancementType.TASK,
                    "Pleine vapeur", "Fabrique une turbine à vapeur pour le port thermique du réacteur",
                    "Full Steam", "Craft a Steam Turbine for the reactor's Thermal Port", items(PikoItems.STEAM_TURBINE)),
            new Node("deuterium", "turbine", PikoItems.DEUTERIUM_FUSION_CELL, AdvancementType.CHALLENGE,
                    "Eau lourde, cœur léger", "Injecte du deutérium dans une cellule de fusion",
                    "Heavy Water, Light Heart", "Inject deuterium into a fusion cell", items(PikoItems.DEUTERIUM_FUSION_CELL)),
            new Node("thruster", "nova", () -> PikoItems.module(ModuleType.THRUSTER), AdvancementType.TASK,
                    "Postcombustion", "Fabrique un module propulseur : le vol va deux fois plus vite",
                    "Afterburner", "Craft a Thruster module: flight goes twice as fast", items(() -> PikoItems.module(ModuleType.THRUSTER))),
            new Node("steel", "piko", PikoItems.STEEL_INGOT, AdvancementType.TASK,
                    "Acier trempé", "Obtiens de l'acier (le Codex dit comment, JEI aussi)",
                    "Tempered Steel", "Get steel (the Codex tells you how, so does JEI)", items(PikoItems.STEEL_INGOT)),
            new Node("engineer", "steel", PikoItems.ENGINEERING_TABLE, AdvancementType.TASK,
                    "Ingénieur", "Fabrique un établi d'ingénieur : il garde ses objets",
                    "Engineer", "Craft an Engineering Table: it keeps its items", items(PikoItems.ENGINEERING_TABLE)),
            new Node("forge", "engineer", PikoItems.FORGE_CONTROLLER, AdvancementType.TASK,
                    "Le cœur de la forge", "Fabrique le contrôleur de la Forge Stellaire",
                    "Heart of the Forge", "Craft the Stellar Forge controller", items(PikoItems.FORGE_CONTROLLER)),
            new Node("alloy", "forge", PikoItems.STELLAR_STEEL_INGOT, AdvancementType.GOAL,
                    "Alliage stellaire", "Coule ton premier lingot d'alliage à la table de moulage",
                    "Stellar Alloy", "Cast your first alloy ingot on a Casting Table",
                    items(PikoItems.STELLAR_STEEL_INGOT, PikoItems.NEBULITE_INGOT, PikoItems.ASTRALIUM_INGOT)),
            new Node("altar", "alloy", PikoItems.INFUSION_ALTAR, AdvancementType.TASK,
                    "Imprégnation", "Fabrique l'autel d'imprégnation",
                    "Infusion", "Craft the Infusion Altar", items(PikoItems.INFUSION_ALTAR)),
            new Node("epic", "altar", PikoItems.PICKAXE, AdvancementType.GOAL,
                    "Toujours plus épique", "Fais monter un outil Piko au niveau 3 (nébulite)",
                    "Ever More Epic", "Upgrade a Piko tool to tier 3 (nebulite)", toolTier(2)),
            new Node("stellar_armor", "epic", PikoItems.STELLAR_CHESTPLATE, AdvancementType.TASK,
                    "Armure stellaire", "Fabrique une pièce d'armure stellaire : elle monte de niveau à l'autel, comme les outils",
                    "Stellar Armor", "Craft a piece of stellar armor: it levels up at the altar, like the tools",
                    items(PikoItems.STELLAR_HELMET, PikoItems.STELLAR_CHESTPLATE, PikoItems.STELLAR_LEGGINGS, PikoItems.STELLAR_BOOTS)),
            new Node("orichalcum", "piko", PikoItems.RAW_ORICHALCUM, AdvancementType.TASK,
                    "Venu du Nether", "Mine de l'orichalque dans la netherrack",
                    "From the Nether", "Mine orichalcum in netherrack", items(PikoItems.RAW_ORICHALCUM)),
            new Node("astralite", "orichalcum", PikoItems.ASTRALITE_SHARD, AdvancementType.TASK,
                    "Éclats de l'End", "Mine de l'astralite dans la pierre de l'End",
                    "Shards of the End", "Mine astralite in end stone", items(PikoItems.ASTRALITE_SHARD)),
            new Node("legend", "epic", PikoItems.HAMMER, AdvancementType.CHALLENGE,
                    "Légende", "Possède un outil Piko en astralium",
                    "Legend", "Own an astralium Piko tool", toolTier(4)),
            // Le palier 8 (rang 7) : un outil ou une piece d'armure, de ceux que l'abyssium fait monter a l'autel
            new Node("mythic", "legend", PikoItems.PICKAXE, AdvancementType.CHALLENGE,
                    "Mythique", "Posséder un outil ou une pièce d'armure de Piko en abyssium",
                    "Mythic", "Own an abyssium Piko tool or armor piece", pieceTier(7)),
            // Stellaria et teleporteurs
            new Node("stellar_portal", "reactor", PikoItems.STELLAR_PORTAL_CONTROLLER, AdvancementType.TASK,
                    "Vers les étoiles", "Fabrique le contrôleur du portail stellaire",
                    "To the Stars", "Craft the Stellar Portal Controller", items(PikoItems.STELLAR_PORTAL_CONTROLLER)),
            new Node("stellaria", "stellar_portal", PikoItems.STELLAR_GRASS, AdvancementType.GOAL,
                    "Stellaria", "Traverse le portail stellaire allumé (1 000 000 FE)",
                    "Stellaria", "Step through a lit Stellar Portal (1,000,000 FE)", none()),
            new Node("celestium", "stellaria", PikoItems.RAW_CELESTIUM, AdvancementType.TASK,
                    "Métal céleste", "Mine du célestium dans la pierre astrale des îles",
                    "Celestial Metal", "Mine celestium in the astral stone of the islands", items(PikoItems.RAW_CELESTIUM)),
            // Les dix biomes de Stellaria visites : un critere par biome, tous requis (cas a part dans generate)
            new Node("star_explorer", "stellaria", fr.piko.registry.StellariaBiomeBlocks.MOONBERRIES, AdvancementType.CHALLENGE,
                    "Explorateur des étoiles", "Visite les dix biomes de Stellaria",
                    "Star Explorer", "Visit all ten biomes of Stellaria", none()),
            new Node("guardian", "celestium", PikoItems.GUARDIAN_TROPHY, AdvancementType.CHALLENGE,
                    "Gardien des étoiles", "Appelle puis vaincs le Gardien stellaire à l'autel d'un observatoire",
                    "Keeper of the Stars", "Summon and defeat the Stellar Guardian at an observatory altar", none()),
            // Les deux jalons de metal des boss : le lingot du palier 6 (noyau du gardien) puis celui du palier 7 (halo de l'Archonte)
            new Node("ardent_celestium", "guardian", PikoItems.ARDENT_CELESTIUM_INGOT, AdvancementType.GOAL,
                    "Le feu du gardien", "Forge un lingot de célestium ardent : du célestium et l'essence d'un noyau du gardien, à 2 800 °C (il faut du plasma)",
                    "The Guardian's Fire", "Forge an Ardent Celestium ingot: celestium and the essence of a Guardian core, at 2,800 °C (plasma needed)",
                    items(PikoItems.ARDENT_CELESTIUM_INGOT)),
            new Node("archon", "ardent_celestium", PikoItems.ARCHON_HALO, AdvancementType.CHALLENGE,
                    "Prière exaucée", "Réveille et vaincs l'Archonte dans la chambre forte d'un sanctuaire",
                    "Prayer Answered", "Awaken and defeat the Archon in a sanctuary vault", none()),
            new Node("aurorium", "archon", PikoItems.AURORIUM_INGOT, AdvancementType.GOAL,
                    "L'aurore forgée", "Forge un lingot d'aurorium : de l'aurorite et l'essence du halo de l'Archonte, à 3 100 °C (il faut du plasma)",
                    "Forged Dawn", "Forge an Aurorium ingot: aurorite and the essence of the Archon's halo, at 3,100 °C (plasma needed)",
                    items(PikoItems.AURORIUM_INGOT)),
            // Le Leviathan : accorde a chaque participant par le code ; puis le lingot du palier 8 (coeur du neant fondu et abyssite)
            new Node("void_leviathan", "aurorium", PikoItems.VOID_HEART, AdvancementType.CHALLENGE,
                    "Seigneur de l'abîme", "Vaincre le Léviathan du néant",
                    "Lord of the Abyss", "Defeat the Void Leviathan", none()),
            new Node("abyssium", "void_leviathan", PikoItems.ABYSSIUM_INGOT, AdvancementType.GOAL,
                    "Le fond du néant", "Forger un lingot d'abyssium",
                    "The Bottom of the Void", "Forge an abyssium ingot",
                    items(PikoItems.ABYSSIUM_INGOT)),
            // L'Etoile mourante : accordee a chaque participant par le code ; puis la relique Nova posee sur une epee en abyssium
            new Node("dying_star", "abyssium", PikoItems.DYING_STAR_TROPHY, AdvancementType.GOAL,
                    "La dernière lumière", "Vaincre l'Étoile mourante",
                    "The Last Light", "Defeat the Dying Star", none()),
            new Node("relic", "dying_star", PikoItems.NOVA_RELIC, AdvancementType.GOAL,
                    "Arme de légende", "Poser une relique sur une épée en abyssium",
                    "Legendary Weapon", "Set a relic on an abyssium sword", relicSwords()),
            // Le Chronarque : accorde a chaque participant par le code, apres l'Etoile mourante
            new Node("chronarch", "dying_star", PikoItems.CHRONARCH_TROPHY, AdvancementType.GOAL,
                    "Maître des heures", "Vaincre le Chronarque",
                    "Master of Hours", "Defeat the Chronarch", none()),
            // Le Devoreur d'etoiles, le defi final : accorde a chaque participant par le code, apres le Chronarque
            new Node("star_devourer", "chronarch", PikoItems.STAR_DEVOURER_TROPHY, AdvancementType.CHALLENGE,
                    "Au-delà des étoiles", "Vaincre le Dévoreur d'étoiles",
                    "Beyond the Stars", "Defeat the Star Devourer", none()),
            new Node("teleporter", "stellar_portal", PikoItems.TELEPORTER, AdvancementType.TASK,
                    "Téléportation", "Relie deux téléporteurs avec une carte et voyage",
                    "Beam Me Up", "Link two teleporters with a card and travel", none()),
            new Node("merchant", "stellaria", PikoItems.STAR_JELLY, AdvancementType.TASK,
                    "Commerce interstellaire", "Fais un échange avec le marchand stellaire, dans sa halte",
                    "Interstellar Trade", "Trade with the Stellar Merchant at an outpost", none()),
            new Node("sanctuary", "stellaria", PikoItems.SANCTUARY_BRICKS, AdvancementType.TASK,
                    "Le sanctuaire", "Entre dans un sanctuaire stellaire (l'astrolabe montre le chemin)",
                    "The Sanctuary", "Enter a Stellar Sanctuary (the Astrolabe shows the way)", none()),
            new Node("vault", "sanctuary", PikoItems.SANCTUARY_KEY, AdvancementType.GOAL,
                    "La chambre forte", "Ouvre la chambre forte d'un sanctuaire avec sa clé",
                    "The Vault", "Open a sanctuary vault with its key", none()),
            new Node("scepter", "vault", PikoItems.STELLAR_SCEPTER, AdvancementType.CHALLENGE,
                    "Le sceptre des étoiles", "Trouve un sceptre stellaire dans une chambre forte",
                    "Scepter of Stars", "Find a Stellar Scepter in a vault", items(PikoItems.STELLAR_SCEPTER)),
            // PikoCat (debloques par le code)
            new Node("pikocat", "piko", PikoItems.STELLAR_KIBBLE, AdvancementType.TASK,
                    "Mon PikoCat", "Donne une croquette stellaire à ton chat apprivoisé",
                    "My PikoCat", "Give Stellar Kibble to your tamed cat", none()),
            new Node("pikocat_shoulder", "pikocat", PikoItems.PIKOCAT_GOGGLES, AdvancementType.GOAL,
                    "Compagnon d'épaule", "Accroupi, clic droit main vide sur ton PikoCat : il monte sur ton épaule",
                    "Shoulder Buddy", "Sneak and right-click your PikoCat with an empty hand to carry it on your shoulder", none()),
            new Node("pikocat_astralium", "pikocat", PikoItems.PIKOCAT_CLAWS.get(4), AdvancementType.GOAL,
                    "Griffes d'astralium", "Pose des griffes d'astralium sur ton PikoCat",
                    "Astralium Claws", "Put Astralium Claws on your PikoCat", none()));

    /** Progres qui ne viennent pas d'un objet : changer de dimension, vaincre le boss, ou debloques par le code. */
    private static final Map<String, java.util.function.Function<HolderLookup.Provider, Criterion<?>>> SPECIAL = Map.ofEntries(
            Map.entry("stellaria", r -> ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(fr.piko.stellaria.Stellaria.LEVEL)),
            Map.entry("guardian", r -> KilledTrigger.TriggerInstance.playerKilledEntity(
                    EntityPredicate.Builder.entity().of(fr.piko.registry.PikoEntities.STELLAR_GUARDIAN.get()))),
            // StellariaBoss.die, a chaque participant present : un KilledTrigger n'irait qu'a qui porte le dernier coup
            Map.entry("archon", r -> impossible()),
            // meme chemin pour le Leviathan : StellariaBoss.die l'accorde a chaque participant
            Map.entry("void_leviathan", r -> impossible()),
            // et pour l'Etoile mourante
            Map.entry("dying_star", r -> impossible()),
            // et pour le Chronarque
            Map.entry("chronarch", r -> impossible()),
            // et pour le Devoreur d'etoiles
            Map.entry("star_devourer", r -> impossible()),
            Map.entry("teleporter", r -> impossible()),
            Map.entry("vault", r -> impossible()),
            Map.entry("autocraft_launch", r -> impossible()),
            // accorde par le code au tick qui suit la pose d'une piece de grappe (CraftingClusters.awardFormed, planifie dans setPlacedBy) : un
            // placed_block lirait l'etat pose avant onPlace, que NeoForge ne rappelle qu'apres le declencheur, donc toujours formed = false
            Map.entry("autocraft_cluster", r -> impossible()),
            Map.entry("merchant", r -> net.minecraft.advancements.critereon.TradeTrigger.TriggerInstance.tradedWithVillager(
                    EntityPredicate.Builder.entity().of(fr.piko.registry.PikoEntities.STELLAR_MERCHANT.get()))),
            Map.entry("sanctuary", r -> net.minecraft.advancements.critereon.PlayerTrigger.TriggerInstance.located(
                    net.minecraft.advancements.critereon.LocationPredicate.Builder.inStructure(
                            r.lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(fr.piko.stellaria.StellariaStructures.SANCTUARY)))),
            // PikoCatService.celebrate, PikoCatShoulder.mount et PikoCat.install (griffes de niveau 5)
            Map.entry("pikocat", r -> impossible()),
            Map.entry("pikocat_shoulder", r -> impossible()),
            Map.entry("pikocat_astralium", r -> impossible()));

    /** Le progres des dix biomes : il a un critere par biome, donc sa propre branche dans {@link #generate}. */
    private static final String STAR_EXPLORER = "star_explorer";

    private static Criterion<?> impossible() {
        return fr.piko.api.advancement.PikoAdvancements.byCode();
    }

    private static Supplier<ItemPredicate[]> none() {
        return () -> new ItemPredicate[0];
    }

    @Override
    public void generate(HolderLookup.Provider registries, Consumer<AdvancementHolder> saver, ExistingFileHelper files) {
        Map<String, AdvancementHolder> made = new HashMap<>();
        for (Node node : NODES) {
            Advancement.Builder builder = Advancement.Builder.advancement();
            if (node.parent() != null) {
                builder.parent(made.get(node.parent()));
            }
            builder.display(new ItemStack(node.icon().get()),
                    Component.translatable("advancements.piko." + node.id() + ".title"),
                    Component.translatable("advancements.piko." + node.id() + ".description"),
                    node.parent() == null ? ResourceLocation.fromNamespaceAndPath(Piko.MOD_ID, "textures/block/forge_bricks.png") : null,
                    node.type(), true, node.type() != AdvancementType.TASK, false);
            if (node.id().equals(STAR_EXPLORER)) {
                // le seul progres a plusieurs criteres : un par biome de Stellaria, tous requis
                var biomes = registries.lookupOrThrow(net.minecraft.core.registries.Registries.BIOME);
                for (var biome : fr.piko.stellaria.StellariaBiomes.ALL) {
                    builder.addCriterion(biome.location().toString(), net.minecraft.advancements.critereon.PlayerTrigger.TriggerInstance.located(
                            net.minecraft.advancements.critereon.LocationPredicate.Builder.inBiome(biomes.getOrThrow(biome))));
                }
                builder.requirements(AdvancementRequirements.Strategy.AND);
                builder.rewards(net.minecraft.advancements.AdvancementRewards.Builder.experience(100));
                made.put(node.id(), builder.save(saver, Piko.id(node.id()), files));
                continue;
            }
            if (SPECIAL.containsKey(node.id())) {
                builder.addCriterion(fr.piko.stellaria.StellariaAdvancements.CRITERION, SPECIAL.get(node.id()).apply(registries));
            }
            ItemPredicate[] unlock = node.unlock().get();
            for (int i = 0; i < unlock.length; i++) {
                builder.addCriterion("item_" + i, InventoryChangeTrigger.TriggerInstance.hasItems(unlock[i]));
            }
            builder.requirements(AdvancementRequirements.Strategy.OR);
            made.put(node.id(), builder.save(saver, Piko.id(node.id()), files));
        }
    }
}

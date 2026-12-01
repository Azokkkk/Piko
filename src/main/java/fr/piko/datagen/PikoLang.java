package fr.piko.datagen;

import fr.piko.compat.mystical.PikoCrops;
import fr.piko.Piko;
import fr.piko.armor.ModuleType;
import fr.piko.ponder.PonderTexts;
import fr.piko.registry.PikoItems;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import fr.piko.api.datagen.PikoLanguageProvider;

/** Un seul fournisseur pour les deux langues : chaque entree porte son texte FR et EN. */
public class PikoLang extends PikoLanguageProvider {
    public PikoLang(PackOutput output, String locale) {
        super(output, Piko.MOD_ID, locale);
    }

    @Override
    protected void addTranslations() {
        key("itemGroup.piko.main", "Piko", "Piko");

        item(PikoItems.STELLARITE_ORE, "Minerai de Stellarite", "Stellarite Ore");
        item(PikoItems.DEEPSLATE_STELLARITE_ORE, "Minerai de Stellarite des abîmes", "Deepslate Stellarite Ore");
        item(PikoItems.NEBULA_ORE, "Minerai de Nébuleuse", "Nebula Ore");
        item(PikoItems.STELLARITE_BLOCK, "Bloc de Stellarite", "Block of Stellarite");
        item(PikoItems.STEEL_BLOCK, "Bloc d'acier", "Block of Steel");

        item(PikoItems.RAW_STELLARITE, "Stellarite brute", "Raw Stellarite");
        item(PikoItems.STELLARITE_INGOT, "Lingot de Stellarite", "Stellarite Ingot");
        item(PikoItems.NEBULA_CRYSTAL, "Cristal de Nébuleuse", "Nebula Crystal");
        item(PikoItems.STEEL_INGOT, "Lingot d'acier", "Steel Ingot");
        item(PikoItems.STEEL_PLATE, "Plaque d'acier", "Steel Plate");
        item(PikoItems.IRON_DUST, "Poudre de fer", "Iron Dust");
        item(PikoItems.GOLD_DUST, "Poudre d'or", "Gold Dust");
        item(PikoItems.COPPER_DUST, "Poudre de cuivre", "Copper Dust");
        item(PikoItems.STELLARITE_DUST, "Poudre de Stellarite", "Stellarite Dust");
        item(PikoItems.ORICHALCUM_ORE, "Minerai d'orichalque", "Orichalcum Ore");
        item(PikoItems.ASTRALITE_ORE, "Minerai d'astralite", "Astralite Ore");
        item(PikoItems.ORICHALCUM_BLOCK, "Bloc d'orichalque", "Block of Orichalcum");
        item(PikoItems.ASTRALITE_BLOCK, "Bloc d'astralite", "Block of Astralite");
        item(PikoItems.RAW_ORICHALCUM, "Orichalque brut", "Raw Orichalcum");
        item(PikoItems.ORICHALCUM_INGOT, "Lingot d'orichalque", "Orichalcum Ingot");
        item(PikoItems.ORICHALCUM_DUST, "Poudre d'orichalque", "Orichalcum Dust");
        item(PikoItems.ASTRALITE_SHARD, "Éclat d'astralite", "Astralite Shard");
        item(PikoItems.NEBULA_DUST, "Poudre de nébuleuse", "Nebula Dust");
        item(PikoItems.STELLAR_STEEL_INGOT, "Lingot d'acier stellaire", "Stellar Steel Ingot");
        item(PikoItems.NEBULITE_INGOT, "Lingot de nébulite", "Nebulite Ingot");
        item(PikoItems.ASTRALIUM_INGOT, "Lingot d'astralium", "Astralium Ingot");
        item(PikoItems.REFRACTORY_DUST, "Poudre réfractaire", "Refractory Dust");
        item(PikoItems.REFRACTORY_BRICK, "Brique réfractaire", "Refractory Brick");
        item(PikoItems.THERMAL_CIRCUIT, "Circuit thermique", "Thermal Circuit");
        item(PikoItems.INGOT_MOLD, "Moule à lingot", "Ingot Mold");
        item(PikoItems.BLOCK_MOLD, "Moule à bloc", "Block Mold");
        item(PikoItems.BASIC_CIRCUIT, "Circuit basique", "Basic Circuit");
        item(PikoItems.ADVANCED_CIRCUIT, "Circuit avancé", "Advanced Circuit");
        item(PikoItems.ELITE_CIRCUIT, "Circuit élite", "Elite Circuit");
        item(PikoItems.COPPER_COIL, "Bobine de cuivre", "Copper Coil");
        item(PikoItems.ENERGY_CELL, "Cellule d'énergie", "Energy Cell");
        item(PikoItems.MACHINE_FRAME, "Châssis de machine", "Machine Frame");
        item(PikoItems.COSMIC_ALLOY, "Alliage Cosmique", "Cosmic Alloy");
        item(PikoItems.WRENCH, "Clé à molette Piko", "Piko Wrench");
        item(PikoItems.ANALYZER, "Analyseur", "Analyzer");
        item(PikoItems.FLUID_DISK_64, "Disque de liquides 64 B", "64 B Fluid Disk");
        item(PikoItems.FLUID_DISK_256, "Disque de liquides 256 B", "256 B Fluid Disk");
        item(PikoItems.FLUID_DISK_1024, "Disque de liquides 1024 B", "1024 B Fluid Disk");
        key("tooltip.piko.fluid_disk", "%s / %s mB, %s liquides", "%s / %s mB, %s fluids");
        key("tooltip.piko.fluid_disk_more", " · et %s autres", " · and %s more");
        // la grille unique du terminal : filtre de sortes, tri, taille (reglages du joueur)
        key("gui.piko.terminal.types", "Afficher : %s", "Show: %s");
        key("gui.piko.terminal.types.all", "tout", "everything");
        key("gui.piko.terminal.types.items", "objets", "items");
        key("gui.piko.terminal.types.fluids", "liquides", "fluids");
        key("gui.piko.terminal.types.chemicals", "chimie", "chemicals");
        key("gui.piko.terminal.types.resources", "%s (ressource d'addon)", "%s (addon resource)");
        key("gui.piko.terminal.sort", "Trier par : %s", "Sort by: %s");
        key("gui.piko.terminal.sort.amount", "quantité", "amount");
        key("gui.piko.terminal.sort.name", "nom", "name");
        key("gui.piko.terminal.sort.mod", "mod", "mod");
        key("gui.piko.terminal.direction", "Ordre : %s", "Order: %s");
        key("gui.piko.terminal.direction.descending", "décroissant", "descending");
        key("gui.piko.terminal.direction.ascending", "croissant", "ascending");
        key("gui.piko.terminal.setting.hint", "Clic gauche : suivant · clic droit : précédent", "Left-click: next · right-click: previous");
        key("gui.piko.terminal.rows", "Lignes : %s", "Rows: %s");
        key("gui.piko.terminal.rows.fill", "Lignes : %s (plein écran)", "Rows: %s (full screen)");
        key("gui.piko.terminal.rows.no_room", "L'écran n'a pas la place de plus de lignes", "The screen has no room for more rows");
        key("gui.piko.terminal.columns", "Colonnes : %s", "Columns: %s");
        key("gui.piko.terminal.columns.fill", "Colonnes : %s (toute la largeur)", "Columns: %s (full width)");
        key("gui.piko.terminal.columns.no_room", "L'écran n'a pas la place de plus de colonnes (JEI garde la sienne)",
                "The screen has no room for more columns (JEI keeps its own)");
        key("gui.piko.terminal.size.hint", "Clic gauche : plus · clic droit : moins · molette : régler",
                "Left-click: more · right-click: fewer · wheel: adjust");
        key("gui.piko.terminal.storage.items", "Objets : %s / %s", "Items: %s / %s");
        key("gui.piko.terminal.storage.fluids", "Liquides : %s / %s B", "Fluids: %s / %s B");
        key("gui.piko.terminal.storage.chemicals", "Chimie : %s / %s B", "Chemicals: %s / %s B");
        key("gui.piko.terminal.fluid_store", "Clic droit : verser %s dans le réseau", "Right-click: pour %s into the network");
        key("gui.piko.terminal.chemical_store", "Clic droit : vider la cuve dans le réseau", "Right-click: empty the tank into the network");
        key("gui.piko.terminal.chemical_hint", "Clic avec une cuve chimique : la remplir, ou la vider si elle est pleine",
                "Click with a chemical tank: fill it, or empty it if it is full");
        key("gui.piko.chemical_storage", "Chimie : %s / %s B", "Chemicals: %s / %s B");
        key("gui.piko.terminal.fluid_stock", "%s mB", "%s mB");
        key("gui.piko.terminal.fluid_hint", "Clic avec un seau ou une bonbonne vide pour la remplir", "Click with an empty bucket or canister to fill it");
        key("gui.piko.terminal.fluid_craft", "Clic ou Ctrl + clic : plan", "Click or Ctrl + click: plan");
        key("gui.piko.fluid_storage", "%s / %s B", "%s / %s B");
        item(PikoItems.CODEX, "Codex de Piko", "Piko Codex");
        key("item.piko.codex.desc", "Le guide en jeu : chapitres, actes et tutos 3D", "The in-game guide: chapters, acts and 3D tutorials");
        key("gui.piko.codex.ponder", "Voir le tuto 3D", "Open 3D tutorial");
        key("gui.piko.codex.close", "Fermer", "Close");
        key("gui.piko.codex.act1", "I · Les débuts", "I · First steps");
        key("gui.piko.codex.act2", "II · L'usine", "II · The factory");
        key("gui.piko.codex.act3", "III · La forge des étoiles", "III · Star forge");
        key("gui.piko.codex.act4", "IV · Fin de jeu", "IV · Endgame");
        key("gui.piko.codex.act5", "Annexe", "Appendix");
        key("codex.piko.start.title", "Démarrer", "Getting started");
        key("codex.piko.start.text", "Piko ajoute une progression technique complète, du premier minerai au réacteur à fusion. Ce Codex la suit acte par acte.\nLa stellarite se trouve dans l'Overworld, de Y −48 à 32 (pioche en fer). La nébuleuse vit dans les profondeurs, l'orichalque dans la netherrack du Nether, l'astralite dans la pierre de l'End.\n%2$s\nMaintiens « %1$s » en survolant un bloc Piko pour voir son tuto 3D. L'onglet de progrès Piko (L) dit quoi faire ensuite.", "Piko adds a full tech progression, from the first ore to a fusion reactor. This Codex follows it act by act.\nStellarite is found in the Overworld, from Y −48 to 32 (iron pickaxe). Nebula lives in the depths, orichalcum in Nether netherrack, astralite in End stone.\n%2$s\nHold \"%1$s\" while hovering a Piko block to see its 3D tutorial. The Piko advancement tab (L) tells you what to do next.");
        key("codex.piko.steel.blasting", "Le premier acier se fait au haut fourneau : un lingot de fer donne un lingot d'acier. La fonderie d'alliage prend le relais ensuite.",
                "Your first steel comes from the blast furnace: one iron ingot gives one steel ingot. The Alloy Smelter takes over afterwards.");
        key("codex.piko.steel.elsewhere", "Ce monde a retiré l'acier du haut fourneau. Cherche le lingot d'acier dans JEI (R) : le mixeur chauffé de Create ou les machines d'autres mods en font. La fonderie d'alliage prend le relais ensuite.",
                "This world removed blast furnace steel. Look up the steel ingot in JEI (R): Create's heated mixer or other mods' machines make it. The Alloy Smelter takes over afterwards.");
        key("codex.piko.energy.title", "Énergie", "Energy");
        key("codex.piko.energy.text", "Tout tourne au FE. Le générateur à combustion donne 40 FE/t avec tout ce qui brûle au four, sauf la lave ; le panneau solaire 8 FE/t le jour, l'avancé 40 FE/t, qu'ils donnent par leurs côtés et par-dessous (le dessus reste au soleil) ; le géothermique 80 FE/t avec de la lave.\nLes câbles (cuivre 1 000, acier 8 000, cosmique 64 000, stellaire 5 000 000 FE/t) se relient seuls et répartissent l'énergie sans perte.\nLes batteries (4 M, 32 M, 256 M FE ; 8 000, 64 000, 512 000 FE/t) : dans leur écran, chaque face se règle en entrée, sortie, entrée et sortie ou désactivée (clic gauche, clic droit), et son cadre en prend la couleur. Démontées, elles gardent leur charge et leurs réglages. Deux batteries reliées s'équilibrent, sans se renvoyer l'énergie.\nLe réseau de stockage porte aussi de l'énergie (ses disques d'énergie, puis l'ordinateur central) : il nourrit sans câble l'assembleur, le processeur et le cœur, et chaque bloc du réseau alimente la machine collée à lui (8 000 FE/t).", "Everything runs on FE. The Combustion Generator makes 40 FE/t from anything that burns except lava; the Solar Panel 8 FE/t by day, the advanced one 40 FE/t, given out through their sides and bottom (the top stays in the sun); the Geothermal Generator 80 FE/t from lava.\nCables (copper 1,000, steel 8,000, cosmic 64,000, stellar 5,000,000 FE/t) connect on their own and share energy without loss.\nBatteries (4M, 32M, 256M FE; 8,000, 64,000, 512,000 FE/t): in their screen, each face is set to input, output, input and output or disabled (left click, right click), and its frame takes that colour. Broken, they keep their charge and settings. Two linked batteries balance out, without bouncing energy back and forth.\nThe storage network carries energy too (its energy disks, then the central computer): it powers the assembler, the processor and the core without a cable, and every network block powers the machine touching it (8,000 FE/t).");
        key("codex.piko.pipes.title", "Tuyaux", "Pipes");
        key("codex.piko.pipes.text", "Les tuyaux d'objets livrent chaque objet à la machine ou au coffre le plus proche qui l'accepte. Un clic droit à la clé sur un côté le passe en extraction, puis le coupe.\nLe filtre Piko (18 cases : objets, liquides ou étiquettes ; liste blanche ou noire) se pose sur un côté de tuyau pour trier les embranchements, ou dans un importeur ou un exportateur. Clic droit main vide sur une case : l'étiquette suivante de son objet (#c:ores...).\nUn réseau de liquide ne porte qu'un liquide ; les gaz ont leurs propres tuyaux, aux coins verts. Le réservoir garde 32 000 mB, même cassé.", "Item pipes deliver each item to the nearest machine or chest that accepts it. Right-click a side with the wrench to extract, again to disconnect.\nThe Piko Filter (18 slots: items, fluids or tags; whitelist or blacklist) goes on a pipe side to sort branches, or in an Importer or Exporter. Right-click a slot with an empty hand: the next tag of its item (#c:ores...).\nA fluid network carries one fluid; gases have their own pipes, with green corners. The Tank keeps 32,000 mB, even when broken.");
        key("codex.piko.machines.title", "Machines", "Machines");
        key("codex.piko.machines.text", "Broyeur : 1 minerai donne 2 poudres. Purificateur : 3 lingots. Fonderie d'alliage, presse, assembleur de circuits, transmutateur et distillateur complètent l'usine.\nQuatre améliorations : vitesse (×1,5 avec une, jusqu'à ×10 avec 8 ; la machine consomme plus par tick, pas plus par opération), efficacité (−15\u00a0% d'énergie), éjection (la machine pousse ses produits dans les coffres, tuyaux et machines voisins) et capacité (réserve et entrée d'énergie ×2 par amélioration, 4 au maximum). Le chargeur (vitesse : débit de charge ; capacité), le distillateur (vitesse, efficacité, capacité) et l'autel d'imprégnation (vitesse, efficacité) en prennent aussi.\nUn transmutateur à 8 améliorations de vitesse demande 2\u00a0000\u00a0FE/t, deux fois ce qu'il reçoit : des améliorations de capacité et d'efficacité le gardent à pleine vitesse.\nPaliers : un kit de palier (établi d'ingénieur) fait monter une machine de traitement d'un palier, sans la casser. Avancé, élite puis ultime : 3, 5 puis 7 traitements à la fois, chacun avec ses entrées et sa sortie, et une réserve d'énergie à proportion (140\u00a0000\u00a0FE à l'ultime). La fonderie et le transmutateur ont deux entrées par colonne ; l'assembleur de circuits garde ses cases et fait 3, 5 ou 7 lots par opération. La case Trier (machines à une entrée) répartit les entrées entre les traitements ; démontée, la machine garde son palier.\nL'établi d'ingénieur garde ses objets et fait les recettes d'ingénieur.", "Crusher: one ore gives 2 dusts. Purifier: 3 ingots. Alloy Smelter, Press, Circuit Assembler, Transmuter and Distiller complete the factory.\nFour upgrades: speed (×1.5 with one, up to ×10 with 8; the machine uses more energy per tick, not per operation), efficiency (−15% energy), eject (the machine pushes its products into nearby chests, pipes and machines) and capacity (energy buffer and input ×2 per upgrade, up to 4). The Charger (speed: charging rate; capacity), the Distiller (speed, efficiency, capacity) and the Infusion Altar (speed, efficiency) take them too.\nA Transmuter with 8 speed upgrades needs 2,000\u00a0FE/t, twice what it receives: capacity and efficiency upgrades keep it at full speed.\nTiers: a tier kit (Engineering Table) raises a processing machine one tier without breaking it. Advanced, Elite then Ultimate: 3, 5 then 7 operations at once, each with its own inputs and output, and a matching energy buffer (140,000\u00a0FE at Ultimate). The Alloy Smelter and Transmuter have two inputs per column; the Circuit Assembler keeps its slots and makes 3, 5 or 7 batches per operation. The Sort box (single-input machines) spreads the inputs across the processes; dismantled, the machine keeps its tier.\nThe Engineering Table keeps its items and makes engineering recipes.");
        key("codex.piko.storage.title", "Stockage", "Storage");
        key("codex.piko.storage.text", "L'ordinateur central (20 FE/t) anime le réseau ; les lecteurs prennent 8 disques chacun et les câbles de données relient le tout.\nDisques d'objets de 1k à 64k, et disques de liquides de 64 à 1 024 seaux : l'importeur aspire aussi les réservoirs, l'exportateur remplit celui qu'il touche avec le liquide de son filtre (un seau ou une bonbonne pleine). Un filtre Piko dans l'importeur choisit ce qu'il aspire (vide, il laisse tout passer) ; dans l'exportateur, il envoie tout ce qu'il nomme, à tour de rôle (une liste noire n'exporte rien). Jusqu'à 8 Améliorations de vitesse dans l'importeur ou l'exportateur multiplient ce qu'un passage déplace, comme dans les machines : de 16 à 160 objets, de 1\u00a0000 à 10\u00a0000\u00a0mB, sans énergie.\nLe terminal (et le terminal sans fil, à 64 blocs de l'ordinateur central ou d'un point d'accès sans fil) montre dans une seule grille les objets, les liquides et la chimie. Le bouton près de la recherche filtre les sortes ; la barre à gauche trie (quantité, nom, mod ; croissant ou décroissant) et règle les lignes et les colonnes, jusqu'au plein écran, sans couvrir JEI. Ces réglages sont ceux du joueur, pour tous ses terminaux. Échap quitte la recherche sans fermer le terminal ; avec JEI, R et U montrent les recettes et les usages de ce qui est sous la souris. Un clic droit avec un seau plein le vide dans le réseau. Posé sur l'ordinateur central (ou sur une autre machine), le terminal s'y emboîte.\nL'interface d'inventaire fait d'un coffre, d'un tiroir ou d'un réservoir voisin une partie du réseau, avec son filtre, son accès (lecture, écriture) et sa priorité. Les lecteurs ont aussi une priorité : le réseau range d'abord dans la plus haute et prend d'abord dans la plus basse.\nLe disque massif ne garde qu'un objet, sans limite : choisissez-le d'un clic droit dans le vide.\nLe disque d'expérience garde l'XP : l'importeur la prend dans les fours, le panneau du terminal la donne et la reprend. Le disque d'énergie nourrit l'ordinateur central et les cœurs sans câble ; l'accès d'énergie range ce qu'il reçoit et donne par sa face avant. Avec Mekanism, le disque chimique garde ses produits (pas les radioactifs), dans la grille du terminal.\nLe chargeur sans fil, sur le réseau, recharge à distance ce que portent ses joueurs (armure Nova, terminal sans fil, outils en Surcharge, objets à énergie des autres mods) avec l'énergie du réseau, 10\u00a0000\u00a0FE/t partagés : le réseau paie 11\u00a0000\u00a0FE pour 10\u00a0000\u00a0FE donnés. Celui qui le pose y est lié ; les autres s'y lient d'un clic droit accroupi, main vide (un seul chargeur à la fois). Il charge partout tant que sa base reste chargée.\nPoint d'accès sans fil : sur le réseau, il porte les terminaux sans fil à 64\u00a0blocs autour de lui (25\u00a0FE/t) ; chaque amplificateur de portée ajoute 64\u00a0blocs, 4 au plus (clic droit pour l'y mettre, accroupi main vide pour le reprendre). La portée se compte depuis la source la plus proche ; le voile du terminal dit laquelle. La carte de portée illimitée (toute la dimension, 20\u00a0FE/t) puis la carte interdimensionnelle (toutes les dimensions, 50\u00a0FE/t) se posent à l'établi avec le terminal, qui garde tout. La base doit rester chargée. Le terminal sans fil s'ouvre aussi sans le tenir, par la touche « Ouvrir le terminal sans fil » (sans touche par défaut : à choisir dans les options) : il est cherché dans les cases d'accessoire (« charme » de Curios, dont Piko ajoute une deuxième), puis dans la main, la seconde main, la barre et le reste de l'inventaire. En survie, avec un terminal sans fil sur soi, le clic molette sur un bloc dont l'objet n'est pas dans l'inventaire en prend une pile dans le réseau ; s'il n'y en a pas mais qu'un motif le fait, le terminal s'ouvre sur l'écran de quantité. La fabrication automatique a son propre chapitre.", "The Storage Controller (20 FE/t) runs the network; drives take 8 disks each and data cables link everything.\nItem disks from 1k to 64k, and fluid disks from 64 to 1,024 buckets: the Importer also drains tanks, the Exporter fills the one it touches with the fluid in its filter (a full bucket or canister). A Piko Filter in the Importer chooses what it takes (empty, it lets everything through); in the Exporter, it sends everything it names, in turn (a blacklist exports nothing). Up to 8 Speed Upgrades in the Importer or Exporter multiply what each pass moves, as in machines: from 16 to 160 items, from 1,000 to 10,000\u00a0mB, with no energy.\nThe Terminal (and the Wireless Terminal, 64 blocks from the storage controller or a wireless access point) shows items, fluids and chemicals in a single grid. The button next to the search filters the kinds; the bar on the left sorts (amount, name, mod; ascending or descending) and sets the rows and columns, up to full screen, without covering JEI. These settings belong to the player, for all their terminals. Escape leaves the search without closing the terminal; with JEI, R and U show the recipes and uses of what is under the mouse. Right-clicking with a full bucket empties it into the network. Placed on the Storage Controller (or another machine), the terminal docks into it.\nThe Inventory Interface makes a nearby chest, drawer or tank part of the network, with its own filter, access (read, write) and priority. Drives have a priority too: the network stores in the highest first and takes from the lowest first.\nThe Bulk Disk keeps a single item with no limit: right-click in the air to choose it.\nThe Experience Disk keeps XP: the Importer takes it from furnaces, the terminal panel gives it and takes it back. The Energy Disk powers the controller and the cores without cables; the Energy Access stores what it receives and gives through its front. With Mekanism, the Chemical Disk keeps its chemicals (not radioactive ones), in the terminal's grid.\nThe Wireless Charger, on the network, remotely recharges what its players carry (Nova armor, Wireless Terminal, Overcharge tools, other mods' energy items) with the network's energy, 10,000\u00a0FE/t shared: the network pays 11,000\u00a0FE for 10,000\u00a0FE given. Whoever places it is linked; others link with a sneak + right-click, empty hand (one charger at a time). It charges anywhere as long as its base stays loaded.\nWireless Access Point: on the network, it carries wireless terminals 64\u00a0blocks around it (25\u00a0FE/t); each Range Amplifier adds 64\u00a0blocks, 4 at most (right-click to put one in, sneak with an empty hand to take it back). Range counts from the nearest source; the terminal's veil says which one. The Infinite Range Card (the whole dimension, 20\u00a0FE/t), then the Interdimensional Range Card (every dimension, 50\u00a0FE/t) are added at a crafting table with the terminal, which keeps everything. The base must stay loaded. The wireless terminal also opens without holding it, with the \"Open wireless terminal\" key (unbound by default: set it in the options): it is looked for in the accessory slots (Curios \"charm\", of which Piko adds a second one), then the main hand, the offhand, the hotbar and the rest of the inventory. In survival, with a wireless terminal on you, middle-clicking a block whose item is not in the inventory takes a stack of it from the network; if there is none but a pattern makes it, the terminal opens on the amount screen. Autocrafting has its own chapter.");
        key("codex.piko.autocraft.title", "Fabrication automatique", "Autocrafting");
        key("codex.piko.autocraft.text",
                // 1 encodeur, 2 processeur, 3 fournisseur, 4 assembleur
                "Encodeur de motifs : grave une recette sur un motif vierge. Onglet Établi pour une recette d'établi ; onglet Traitement pour une machine (9 entrées, 3 sorties, liquides compris : clic droit avec un seau). Le « + » de JEI remplit l'encodeur. Sur l'onglet Établi, la case Liquides (cochée d'office) fait prendre le liquide du réseau à la place des seaux pleins, 1\u00a0000\u00a0mB par seau : un gâteau au lait des disques, sans aucun seau. Collé à un câble, l'encodeur marque d'un coin violet ce que le réseau sait déjà fabriquer, et le « + » de JEI prend alors cette alternative.\n"
                        + "Processeur de fabrication : 9 motifs d'établi, le plus simple pour commencer. Le réseau remplit sa batterie sans câble (20\u00a0FE par fabrication). Dans le terminal, Ctrl + clic sur un objet marqué en violet ouvre le plan, puis lance la fabrication (Entrée lance dès que c'est possible). La quantité se tape aussi en calcul (64*5) ; les boutons +16, +32 et +64 l'augmentent, et retirent avec Maj. S'il manque quelque chose, rien n'est consommé.\n"
                        + "Fournisseur de motifs : colle-le à une machine, sur n'importe quelle face, avec des motifs de traitement. Il sert toutes les machines qui le touchent, chacune son tour ; la clé ou son écran le fixent sur une seule face. Il envoie les entrées d'un coup, tout ou rien, et rapporte les sorties au réseau. Une machine de Mekanism est servie par toutes ses faces, selon ses réglages : rien à configurer. Un motif de traitement porte aussi ses produits chimiques (clic droit avec une cuve chimique pleine, ou le «\u00a0+\u00a0» de JEI), pris aux disques chimiques et rendus au réseau. Chaque amélioration de capacité lui ouvre une page de 9\u00a0motifs (36 au plus).\n"
                        + "Assembleur moléculaire : colle-le à un fournisseur qui porte des motifs d'établi, sur n'importe quelle face. Il fabrique seul, 20\u00a0FE de base par fabrication (les améliorations de vitesse le rendent plus rapide et plus gourmand : 1 tick et 200\u00a0FE avec 8). C'est un bloc du réseau, comme un câble : un fournisseur ou une grappe collés à lui sont reliés. Le réseau l'alimente sans câble, par ses disques d'énergie ou son ordinateur central.\n"
                        // 5 terminal de fabrication, 6 « + » de JEI, 7 terminal sans fil (grille et rangement : P37)
                        + "Terminal de fabrication : un terminal avec un établi. Clic sur le résultat : une fabrication au curseur ; Maj + clic : une pile ; Espace + clic : remplit l'inventaire. Chaque case vidée reprend un objet au réseau, et les restes ne se perdent jamais. Un seau plein garde sa case : il s'y remplit du liquide du réseau. Un cristal d'infusion, que la recette rend, reste aussi dans sa case. En haut, une ligne montre les tâches en cours, les vôtres ou toutes celles du réseau (son bouton) ; un clic ouvre la tâche.\n"
                        + "Le « + » de JEI sur la grille : il garde les cases déjà bonnes, puis prend dans la grille, le réseau et l'inventaire. Case rouge : introuvable ; case bleue : fabricable. Ctrl + « + » ouvre un plan par objet fabricable, à la file. Maj + « + » pose le plus de jeux entiers possible, 64 au plus, quand toutes les cases de la recette peuvent être remplies ; sinon, un seul jeu.\n"
                        + "Terminal de fabrication sans fil : le terminal de fabrication dans la poche. Il s'obtient avec un terminal sans fil, un établi et un circuit avancé, et garde sa liaison, son énergie et son nom. Sa grille reste dans l'objet, qui est verrouillé dans sa case tant qu'il est ouvert. Hors de portée ou déchargé, il s'ouvre quand même : seul l'inventaire sert. La grille refuse les boîtes de Shulker, les conteneurs chargés (un tiroir plein, par exemple ; vide, il entre) et tout autre terminal de fabrication sans fil ; l'objet ne se range dans une boîte de Shulker ou un sac que grille vide.\n"
                        // 8 mainteneur : un passage toutes les 5 secondes (StockKeeperBlockEntity.PERIOD), aucun effet immediat d'un reglage ;
                        // 9 carte de fabrication (ExporterBlockEntity.RETRY_TICKS, FLUID_CRAFT_BATCH) ; 10 terminal d'acces
                        + "Mainteneur de stock : six lignes ; pose un objet ou un liquide, choisis la quantité visée et le lot. Toutes les 5\u00a0secondes, si le stock est trop bas, il lance une fabrication : le plus petit du manque et du lot. Il lui faut un motif et une unité libre.\n"
                        + "Carte de fabrication (établi d'ingénieur) : posée dans un exportateur, elle fait fabriquer ce qu'il exporte quand le réseau n'en a plus, une pile à la fois (16\u00a0000\u00a0mB pour un liquide), par une unité libre. Une fabrication à la fois ; un refus se retente 5\u00a0secondes plus tard.\n"
                        + "Terminal d'accès aux motifs : les motifs de tous les porteurs du réseau, groupés par machine. Cherche, filtre (Visibles, Pas pleins, Tous), cache un porteur dans son écran, et range un motif d'un Maj + clic quand un seul groupe est affiché.",
                "Pattern Encoder: engrave a recipe on a blank pattern. Crafting tab for a crafting table recipe; Processing tab for a machine (9 inputs, 3 outputs, fluids included: right-click with a bucket). JEI's \"+\" fills the encoder. On the Crafting tab, the Fluids box (checked by default) takes network fluid instead of full buckets, 1,000\u00a0mB per bucket: a cake from the milk in your disks, without a single bucket. Placed against a cable, the encoder marks with a purple corner what the network can already craft, and JEI's \"+\" then picks that alternative.\n"
                        + "Crafting Processor: 9 crafting patterns, the easiest start. The network fills its battery without a cable (20\u00a0FE per craft). In the terminal, Ctrl + click a violet-marked item opens the plan, then launches the craft (Enter launches as soon as it can). The amount can also be typed as a calculation (64*5); the +16, +32 and +64 buttons add to it, and subtract with Shift. If something is missing, nothing is used.\n"
                        + "Pattern Provider: put it against a machine, on any side, with processing patterns. It serves every machine touching it, each in turn; the wrench or its screen locks it to a single side. It sends the inputs at once, all or nothing, and brings the outputs back to the network. A Mekanism machine is served through all its sides, as its side configuration allows: nothing to configure. A processing pattern also carries its chemicals (right-click with a filled chemical tank, or JEI's \u201c+\u201d), taken from Chemical Disks and returned to the network. Each Capacity Upgrade opens a page of 9\u00a0more patterns (36 at most).\n"
                        + "Molecular Assembler: put it against a provider holding crafting patterns, on any side. It crafts by itself, a base 20\u00a0FE per craft (speed upgrades make it faster and hungrier: 1 tick and 200\u00a0FE with 8). It is a network block, like a cable: a provider or a cluster touching it is linked. The network powers it without a cable, from its energy disks or its central computer.\n"
                        + "Crafting Terminal: a terminal with a crafting grid. Click the result: one craft onto the cursor; Shift + click: one stack; Space + click: fills the inventory. Each emptied slot takes one item back from the network, and leftovers are never lost. A full bucket keeps its slot: it is refilled from network fluid. An infusion crystal, which the recipe gives back, stays in its slot too. At the top, a row shows the running jobs, yours or the whole network's (its button); a click opens the job.\n"
                        + "JEI's \"+\" on the grid: it keeps slots that are already right, then takes from the grid, the network and your inventory. Red slot: not found; blue slot: craftable. Ctrl + \"+\" opens one plan per craftable item, in a queue. Shift + \"+\" sets as many whole sets as possible, up to 64, when every slot of the recipe can be filled; otherwise, a single set.\n"
                        + "Wireless Crafting Terminal: the crafting terminal in your pocket. It is made from a wireless terminal, a crafting table and an advanced circuit, and keeps its link, energy and name. Its grid stays in the item, which is locked in its slot while open. Out of range or empty, it still opens: only your inventory is used. The grid refuses Shulker boxes, filled containers (a full drawer, for example; an empty one goes in) and any other wireless crafting terminal; the item goes into a Shulker box or a bag only with an empty grid.\n"
                        + "Stock Keeper: six lines; set an item or a fluid, pick the target and the batch. Every 5\u00a0seconds, if stock is too low, it launches a craft: the smaller of the shortfall and the batch. It needs a pattern and a free unit.\n"
                        + "Crafting Card (Engineering Table): placed in an Exporter, it has what the exporter sends crafted when the network runs out, one stack at a time (16,000\u00a0mB for a fluid), by a free unit. One craft at a time; a refusal is retried 5\u00a0seconds later.\n"
                        + "Pattern Access Terminal: the patterns of every holder on the network, grouped by machine. Search, filter (Visible, Not full, All), hide a holder from its own screen, and Shift + click a pattern to store it when only one group is shown.");
        key("codex.piko.gadgets.title", "Objets utiles", "Handy items");
        key("codex.piko.gadgets.text", "Analyseur : clic droit sur un bloc pour lire son énergie, ses liquides et gaz, ses objets, la progression d'une machine ou l'état d'un réseau.\nBatterie portable (250 k, 2 M ou 16 M FE) : accroupi + clic droit pour l'allumer. Dans l'inventaire, elle recharge l'armure Nova, les outils en Surcharge et le terminal sans fil. Elle se recharge au Chargeur.\nClé à molette, filtres, terminal sans fil et motifs complètent la trousse.", "Analyzer: right-click a block to read its energy, fluids and gases, items, machine progress or network state.\nPortable Battery (250k, 2M or 16M FE): sneak + right-click to turn it on. In your inventory it charges Nova armor, Overcharge tools and the Wireless Terminal. Recharge it in the Charger.\nWrench, filters, wireless terminal and patterns complete the kit.");
        key("codex.piko.forge.title", "Forge Stellaire", "Stellar Forge");
        key("codex.piko.forge.text", "Sol 3×3 de briques réfractaires avec au moins un chauffage à induction, murs de briques, verre et drains sur 1 à 4 étages, un contrôleur dans un mur.\nChaleur : 600 °C + 400 °C par chauffage. Le plasma ajoute 800 °C, l'oxygène 300 °C, l'hydrogène compte comme un chauffage de plus.\nUn minerai entier fond en 2 lingots, un minerai brut en 1,5. Les métaux fondent en couches et s'allient tout seuls : acier stellaire, nébulite, astralium, puis les trois alliages des boss de Stellaria. Le célestium ardent : 3 de célestium pour 1 d'essence du gardien (un noyau du gardien fondu donne 288 mB d'essence), à 2 800 °C. L'aurorium : 3 d'aurorite pour 1 d'essence de l'Archonte (son halo), à 3 100 °C. L'abyssium : 3 d'abyssite pour 1 d'essence du Léviathan (un cœur du néant fondu donne 288 mB d'essence), à 3 400 °C. Chacun donne 4 parts et demande du plasma ; un objet de boss fait 8 lingots d'alliage. L'abyssium demande en plus de l'oxygène : même avec du plasma, la forge ne monte qu'à 3 200 °C, et l'oxygène en ajoute 300. La table de moulage les coule en lingots ; les drains sortent la couche de métal la plus basse vers tout ce qu'ils touchent hors de la forge (les gaz et le plasma restent ; la clé fixe un drain sur une seule face). Un clic droit main vide règle un drain sur la redstone : il coule toujours, seulement avec un signal (comme le robinet de Tinkers), ou un signal l'arrête ; fermé, aucun tuyau n'en tire rien. Maj + clic sur une couche la purge.", "A 3×3 floor of refractory bricks with at least one induction heater, walls of bricks, glass and drains over 1 to 4 layers, one controller in a wall.\nHeat: 600 °C + 400 °C per heater. Plasma adds 800 °C, oxygen 300 °C, hydrogen counts as one more heater.\nAn ore block melts into 2 ingots, a raw ore into 1.5. Metals melt into layers and alloy on their own: stellar steel, nebulite, astralium, then the three Stellaria boss alloys. Ardent Celestium: 3 parts celestium for 1 part Guardian essence (a melted Guardian core gives 288 mB of essence), at 2,800 °C. Aurorium: 3 parts aurorite for 1 part Archon essence (her halo), at 3,100 °C. Abyssium: 3 parts abyssite for 1 part Leviathan essence (a melted Void Heart gives 288 mB of essence), at 3,400 °C. Each makes 4 parts and needs plasma; one boss item makes 8 alloy ingots. Abyssium also needs oxygen: even with plasma the forge only reaches 3,200 °C, and oxygen adds 300. The Casting Table casts them into ingots; drains output the lowest metal layer into whatever they touch outside the forge (gases and plasma stay; the wrench locks a drain to a single side). A right-click with an empty hand sets a drain's redstone mode: it always pours, pours only with a signal (like the Tinkers faucet), or a signal stops it; when closed, no pipe can draw from it. Shift + click on a layer purges it.");
        key("codex.piko.tools.title", "Outils Piko", "Piko tools");
        key("codex.piko.tools.text", "Pioche, hache, pelle, épée, marteau (3×3) et excavatrice (3×3) se fabriquent en stellarite.\nÀ l'autel, ils montent de niveau : acier stellaire, nébulite, orichalque, astralium, puis célestium ardent, aurorium et abyssium (niveaux 6 à 8), pour 432 mB du métal suivant ou 3 lingots. Ils gardent leurs imprégnations et deviennent plus épiques à chaque niveau.\nLes trois derniers métaux sortent de la forge et demandent chacun l'objet d'un boss de Stellaria (le noyau du gardien, le halo de l'Archonte, le cœur du néant du Léviathan). L'aurorite ne se récolte qu'avec un outil Piko du niveau 6 ou plus, l'abyssite du niveau 7 ou plus. L'armure stellaire monte aussi jusqu'au niveau 8.", "Pickaxe, axe, shovel, sword, hammer (3×3) and excavator (3×3) are made of stellarite.\nAt the altar they level up: stellar steel, nebulite, orichalcum, astralium, then ardent celestium, aurorium and abyssium (tiers 6 to 8), for 432 mB of the next metal or 3 ingots. They keep their infusions and look more epic at every tier.\nThe last three metals come out of the forge and each needs a Stellaria boss item (the Guardian core, the Archon's halo, the Leviathan's Void Heart). Aurorite can only be harvested with a Piko tool of tier 6 or higher, abyssite with tier 7 or higher. The stellar armor also levels up to tier 8.");
        key("codex.piko.altar.title", "Autel d'imprégnation", "Infusion Altar");
        key("codex.piko.altar.text", "50\u00a0FE/t, 2\u00a0000\u00a0mB de liquide, 10\u00a0secondes par opération. Chaque niveau d'outil ouvre des emplacements : 1, 2, 3, 3, 4, 4, 5 puis 5. Les niveaux 6 à 8 se paient en célestium ardent, en aurorium puis en abyssium, comme les autres : 432\u00a0mB ou 3 lingots.\nCélérité, Fortune nébulaire, Toucher délicat, Autofonte, Trempe, Écho, Surcharge, Portée et Aimant ; certaines se combinent : Forge d'étoiles (Autofonte + Fortune : une fois et demie plus de lingots par minerai), Hypervitesse, Incassable, Bras long...\nL'Autofonte donne aussi l'expérience de la cuisson, comme un four.\nPar sorte d'outil, chacune avec son catalyseur : Coupe-Monde (épée, lingot de célestium : +25\u00a0% de dégâts, en plus de Tranchant), Moisson (épée, patte de lapin : Butin II), Abatteur (hache, pomme dorée : tout l'arbre, 64\u00a0bûches au plus, s'il a des feuilles naturelles), Filon (pioche, éclat céleste : les minerais pareils reliés, 32 au plus) et Éboulement (pelle, TNT : la colonne de sable ou de gravier au-dessus, 32\u00a0blocs au plus). Une usure par bloc ; accroupi, un seul bloc. Le marteau et l'excavatrice ne les prennent pas.\nPour l'armure stellaire : Bulle (casque), Braise (plastron), Élan (jambières) et Plume (bottes) ; Trempe et Écho vont partout (ensemble : Incassable).\nReliques : un emplacement à part, sur l'épée en abyssium seulement, en plus des cinq imprégnations et une seule à la fois. L'épée va dans la case d'outil, la relique dans la case de catalyseur. Si l'épée en portait déjà une, l'ancienne revient dans la case de catalyseur : rien ne se perd, et l'autel n'en refait pas d'autre avant que tu changes l'épée ou la relique. La relique Nova (de l'Étoile mourante) : un coup chargé à fond fait éclater du feu stellaire à 3\u00a0blocs de la cible, qui brûle les autres monstres hostiles (40\u00a0% des dégâts du coup, 3\u00a0s). La relique Contretemps (du Chronarque) : chaque coup garde 30\u00a0% de ses dégâts, qui éclatent d'un coup 2\u00a0secondes plus tard. La relique Horizon (du Dévoreur d'étoiles) : chaque coup rend 10\u00a0% de ses dégâts, 4\u00a0PV au plus ; le dixième coup ouvre un puits qui attire les monstres hostiles à 6\u00a0blocs ou moins de la cible.", "50\u00a0FE/t, 2,000\u00a0mB of fluid, 10\u00a0seconds per operation. Each tool tier opens slots: 1, 2, 3, 3, 4, 4, 5 then 5. Tiers 6 to 8 are paid in ardent celestium, aurorium then abyssium, like the others: 432\u00a0mB or 3 ingots.\nCelerity, Nebula Fortune, Gentle Touch, Autosmelt, Temper, Echo, Overcharge, Reach and Magnet; some combine: Star Forge (Autosmelt + Fortune: one and a half times the ingots per ore), Hyperspeed, Unbreakable, Long Arm...\nAutosmelt also gives the smelting experience, like a furnace.\nPer tool kind, each with its own catalyst: World Cleaver (sword, celestium ingot: +25% damage, on top of Sharpness), Reaping (sword, rabbit's foot: Looting II), Feller (axe, golden apple: the whole tree, at most 64\u00a0logs, if it has natural leaves), Vein (pickaxe, celestial shard: the same connected ores, at most 32) and Landslide (shovel, TNT: the column of sand or gravel above, at most 32\u00a0blocks). One durability point per block; sneaking, a single block. The hammer and the excavator don't take them.\nFor the stellar armor: Bubble (helmet), Ember (chestplate), Stride (leggings) and Feather (boots); Temper and Echo go anywhere (together: Unbreakable).\nRelics: a separate slot, on the abyssium sword only, on top of the five infusions and one at a time. The sword goes in the tool slot, the relic in the catalyst slot. If the sword already carried one, the old one comes back in the catalyst slot: nothing is lost, and the altar won't swap again until you change the sword or the relic. The Nova Relic (from the Dying Star): a fully charged hit bursts starfire 3\u00a0blocks around the target, burning the other hostile monsters (40% of the hit's damage, 3\u00a0s). The Afterstrike Relic (from the Chronarch): each hit stores 30% of its damage, which bursts in one blow 2\u00a0seconds later. The Horizon Relic (from the Star Devourer): each hit heals 10% of its damage, 4\u00a0HP at most; the tenth hit opens a well that pulls hostile monsters within 6\u00a0blocks of the target.");
        key("codex.piko.armor.title", "Armures", "Armor");
        key("codex.piko.armor.text", "Armure Nova : chaque pièce stocke 1 MFE et se recharge au Chargeur, au soleil avec le module solaire, ou avec une batterie portable.\nLes modules s'installent à la Station de Modification : vision nocturne, HUD, scanner, vol, propulseur, bouclier, aimant, vitesse, super saut, anti-chute...\nLa touche « %1$s » active ou coupe chaque module, « %2$s » affiche le HUD, « %3$s » scanne les minerais.\nL'armure stellaire, sans énergie, se fabrique en stellarite et monte de niveau à l'autel comme les outils : plus de protection et de robustesse à chaque niveau, et elle ne brûle plus dans la lave dès l'orichalque.\nAu niveau 8 (abyssium), elle dépasse toutes les autres armures, et ses quatre pièces ensemble forment la garde de l'abîme : 92\u00a0%% des coups, tous les dégâts du décor (feu, lave, chute...) et 60\u00a0%% de la magie sont absorbés avant l'armure, au prix d'autant de durabilité. Elle s'éteint quand une pièce arrive à son dernier point.\nUne pièce Nova monte aussi à l'abyssium, à l'établi, avec la pièce stellaire d'abyssium de sa case : elle garde son énergie et ses modules, prend les valeurs de l'abyssium et compte pour la garde, qu'elle paie en énergie (2\u00a0000\u00a0FE par point). Sous 2\u00a0000\u00a0FE, elle éteint la garde.", "Nova armor: each piece stores 1 MFE and recharges in the Charger, in sunlight with the solar module, or from a portable battery.\nModules are installed at the Modification Station: night vision, HUD, scanner, flight, thruster, shield, magnet, speed, jump boost, fall protection...\nThe \"%1$s\" key toggles each module, \"%2$s\" shows the HUD, \"%3$s\" scans for ores.\nThe stellar armor, with no energy, is made of stellarite and levels up at the altar like the tools: more protection and toughness at every tier, and it stops burning in lava from orichalcum on.\nAt tier 8 (abyssium) it beats every other armor, and its four pieces together form the Abyssal Guard: 92%% of hits, all environmental damage (fire, lava, falls...) and 60%% of magic are absorbed before the armor, for as much durability. It switches off when a piece reaches its last point.\nA Nova piece can be raised to abyssium too, at the crafting table, with the abyssium stellar piece of its slot: it keeps its energy and modules, gets abyssium's values and counts for the guard, which it pays in energy (2,000 FE per point). Under 2,000 FE, it switches the guard off.");
        key("codex.piko.chemistry.title", "Chimie stellaire", "Stellar chemistry");
        key("codex.piko.chemistry.text", "La pompe tire l'eau d'une source sans la vider ; l'électrolyseur la sépare en hydrogène (côtés) et oxygène (dessus). Le générateur à hydrogène en tire 75 FE/t.\nL'injecteur chimique donne 4 poudres par minerai avec de l'oxygène, le dissolveur nébulaire 5 avec du gaz nébulaire.\nEau lourde (distillateur : eau + éclat d'astralite) : l'électrolyseur en fait du deutérium. L'injecteur l'injecte dans une cellule de fusion (500 mB) : cellule au deutérium.", "The Pump draws water from a source without draining it; the Electrolyzer splits it into hydrogen (sides) and oxygen (top). The Hydrogen Generator makes 75 FE/t from it.\nThe Chemical Injector gives 4 dusts per ore with oxygen, the Nebula Dissolver 5 with nebula gas.\nHeavy water (Distiller: water + astralite shard): the Electrolyzer turns it into deuterium. The Injector injects it into a fusion cell (500 mB): deuterium cell.");
        key("codex.piko.crafting_cpu.title", "Cœur de fabrication", "Crafting Core");
        key("codex.piko.crafting_cpu.text",
                "Le cœur mène les grosses commandes. Colle-lui des mémoires (1k à 64k) et des coprocesseurs : les blocs qui se touchent forment une grappe, avec un seul cœur et 512\u00a0blocs au plus.\n"
                        + "Les mémoires donnent la place des tâches ; chaque coprocesseur ajoute une opération par passage, même vers une seule machine tant qu'elle a de la place. Le réseau remplit sa batterie sans câble. Il prend 10\u00a0FE/t pendant une tâche, plus 2\u00a0FE/t par coprocesseur et 20\u00a0FE par opération.\n"
                        + "Une grappe éteinte a un problème, souvent deux cœurs. Un câble de données la relie au réseau. L'écran de fabrication montre la tâche en cours.",
                "The core runs the big orders. Attach storage blocks (1k to 64k) and co-processors: touching blocks form a cluster, with one core and at most 512\u00a0blocks.\n"
                        + "Storage blocks hold the jobs; each co-processor adds one operation per cycle, even into a single machine while it has room. The network fills its battery without a cable. It uses 10\u00a0FE/t while working, plus 2\u00a0FE/t per co-processor and 20\u00a0FE per operation.\n"
                        + "A dark cluster has a problem, often two cores. A data cable links it to the network. The Crafting Monitor shows the running job.");
        key("codex.piko.reactor.title", "Réacteur Stellaire", "Stellar Reactor");
        key("codex.piko.reactor.text", "Cube creux de 3×3×3 à 9×9×9 : coque de carcasses et de vitres, intérieur vide, contrôleur n'importe où sur une face. Une cellule de fusion donne 100 000 FE/t dans un 3×3×3, ×9 dans un 5×5×5, ×25 dans un 7×7×7 et ×49 dans un 9×9×9.\nLa cellule au deutérium brûle deux fois plus longtemps et donne 50 % de plus, en énergie comme en vapeur. L'écran du contrôleur montre la taille, la puissance ou le bloc qui manque. Une cellule ne s'use que de ce qu'on prend : réserve pleine, le réacteur se met en veille et la garde.\nPorts d'énergie (des câbles stellaires, 5 MFE/t, pour les gros réacteurs), port à plasma (5 mB/t pour la forge) et port thermique (vapeur pour une turbine : 40 mB/t × la chambre²).", "Hollow cube from 3×3×3 to 9×9×9: shell of casings and glass, empty inside, controller anywhere on a face. A fusion cell gives 100,000 FE/t in a 3×3×3, ×9 in a 5×5×5, ×25 in a 7×7×7 and ×49 in a 9×9×9.\nThe deuterium cell burns twice as long and gives 50% more, both energy and steam. The controller screen shows the size, the power or the missing block. A cell only wears by what is taken: with a full reserve, the reactor idles and keeps it.\nEnergy ports (stellar cables, 5 MFE/t, for the big reactors), plasma port (5 mB/t for the forge) and thermal port (steam for a turbine: 40 mB/t × chamber²).");
        key("codex.piko.compat.title", "Mods compatibles", "Compatible mods");
        key("codex.piko.compat.text", "Avec Create : la dynamo cinétique change la rotation en énergie, le moteur électrique l'inverse. Recettes en plus à la presse, au mixeur, aux roues de broyage et en assemblage séquentiel. Dans l'autre sens, les machines Piko font les recettes de Create : laiton (1\u00a0cuivre et 1\u00a0zinc pour 2) et alliage d'andésite à la fonderie, plaques de fer, d'or, de cuivre et de laiton à la presse, zinc et pierres à minerai au broyeur, zinc et quartz rose poli au purificateur, mécanisme de précision à l'assembleur ; avec Crafts & Additions, plaques de zinc et d'électrum, et électrum à la fonderie. Le broyeur reprend aussi les recettes de Create sur les objets vanilla : minerais de charbon, de diamant, d'émeraude, de lapis, de redstone et de quartz (4\u00a0minerais de charbon pour 7\u00a0charbons, davantage pour ceux des abîmes), blackstone dorée, blaze, glowstone, améthyste, laine et os, et fleurs et plantes en colorants comme au moulin.\nAvec Mekanism : les machines Piko font aussi ses recettes. Le broyeur fait son concasseur et sa chambre d'enrichissement : osmium, étain, plomb et uranium (minerai → 2\u00a0poudres, 3\u00a0bruts → 4, lingot → 1), lingots d'alliage et gemmes en poudre, minerais de charbon, de diamant, d'émeraude et de quartz (1 → 2), de lapis et de redstone (1 → 12), de fluorite (1 → 6), débris antiques (1 → 2\u00a0fragments), blaze, os, laine, glowstone, prismarine, grès et colorants. Le purificateur fait son ×3 (minerai → 3\u00a0lingots, 2\u00a0bruts → 3, débris antiques → 3\u00a0fragments), la presse remet les poudres en gemmes, et la fonderie fait les alliages infusé, renforcé et atomique, le bronze, l'obsidienne raffinée et les lingots raffinés : 1\u00a0poudre ou 1\u00a0redstone vaut 10\u00a0mB d'infusion. Avec Create aussi, chaque entrée garde la recette qui rend le plus : celle de Mekanism pour les minerais de pierre et la redstone, celle de Create pour les minerais des abîmes et le quartz.\nAvec JEI : R sur un objet montre sa recette, U ses usages. Chaque machine, la forge, l'autel et la chimie ont leur catégorie.\n%s", "With Create: the Kinetic Dynamo turns rotation into energy, the Electric Motor does the reverse. Extra recipes on the press, mixer, crushing wheels and sequenced assembly. The other way round, Piko machines make Create's recipes: brass (1\u00a0copper and 1\u00a0zinc for 2) and andesite alloy in the Alloy Smelter, iron, gold, copper and brass sheets in the Press, zinc and ore stones in the Crusher, zinc and polished rose quartz in the Purifier, the precision mechanism in the Assembler; with Crafts & Additions, zinc and electrum sheets, and electrum in the Alloy Smelter. The Crusher also takes Create's recipes on vanilla items: coal, diamond, emerald, lapis, redstone and quartz ores (4\u00a0coal ores for 7\u00a0coal, more for deepslate ones), gilded blackstone, blaze rods, glowstone, amethyst, wool and bones, and flowers and plants into dyes as in the millstone.\nWith Mekanism: Piko machines also make its recipes. The Crusher does its crusher and enrichment chamber: osmium, tin, lead and uranium (ore → 2\u00a0dusts, 3\u00a0raw → 4, ingot → 1), alloy ingots and gems into dust, coal, diamond, emerald and quartz ores (1 → 2), lapis and redstone ores (1 → 12), fluorite ore (1 → 6), ancient debris (1 → 2\u00a0scraps), blaze rods, bones, wool, glowstone, prismarine, sandstone and dyes. The Purifier does its ×3 (ore → 3\u00a0ingots, 2\u00a0raw → 3, ancient debris → 3\u00a0scraps), the Press turns dusts back into gems, and the Alloy Smelter makes infused, reinforced and atomic alloys, bronze, refined obsidian and the refined ingots: 1\u00a0dust or 1\u00a0redstone counts as 10\u00a0mB of infusion. With Create too, each input keeps the recipe that yields most: Mekanism's for stone ores and redstone, Create's for deepslate ores and quartz.\nWith JEI: R on an item shows its recipe, U its uses. Every machine, the forge, the altar and chemistry have their own category.\n%s");
        key("codex.piko.mystical.loaded", "Avec Mystical Agriculture : neuf graines pour les ressources de Piko, faites à l'autel d'infusion comme les autres (4\u00a0ressources et 4\u00a0essences du palier autour de la graine de prospérité). Palier\u00a03 : stellarite. Palier\u00a04 : nébuleuse, orichalque, astralite, acier stellaire. Palier\u00a05 : nébulite, astralium, et pour Stellaria célestium et éclat céleste. La graine d'astralium demande au centre la graine stellaire de fabrication (graine de prospérité, 2\u00a0lingots d'astralium, 2\u00a0noyaux stellaires). À l'établi, 8\u00a0essences donnent 4\u00a0lingots de stellarite, 2\u00a0cristaux de Nébuleuse, 3\u00a0lingots d'orichalque, 2\u00a0éclats d'astralite, 2\u00a0lingots d'acier stellaire, 2\u00a0de nébulite, 2\u00a0de célestium ou 2\u00a0éclats célestes ; 9\u00a0essences d'astralium donnent 1\u00a0lingot. Pas de graine pour le célestium ardent : il demande un noyau du Gardien.",
                "With Mystical Agriculture: nine seeds for Piko's resources, made at the Infusion Altar like the others (4\u00a0resources and 4\u00a0essences of the tier around the Prosperity Seed Base). Tier\u00a03: stellarite. Tier\u00a04: nebula, orichalcum, astralite, stellar steel. Tier\u00a05: nebulite, astralium, and for Stellaria celestium and celestial shard. Astralium Seeds need the Stellar Seed Base in the middle (Prosperity Seed Base, 2\u00a0astralium ingots, 2\u00a0stellar cores). At a crafting table, 8\u00a0essences give 4\u00a0stellarite ingots, 2\u00a0nebula crystals, 3\u00a0orichalcum ingots, 2\u00a0astralite shards, 2\u00a0stellar steel ingots, 2\u00a0nebulite ingots, 2\u00a0celestium ingots or 2\u00a0celestial shards; 9\u00a0astralium essences give 1\u00a0ingot. No seed for Ardent Celestium: it needs a Guardian Core.");
        key("codex.piko.mystical.absent", "Avec Mystical Agriculture, Piko ajoute des graines pour ses ressources : stellarite, nébuleuse, orichalque, astralite, acier stellaire, nébulite, astralium, célestium et éclat céleste.",
                "With Mystical Agriculture, Piko adds seeds for its resources: stellarite, nebula, orichalcum, astralite, stellar steel, nebulite, astralium, celestium and celestial shard.");
        item(PikoItems.BASIC_PORTABLE_BATTERY, "Batterie portable", "Portable Battery");
        item(PikoItems.ADVANCED_PORTABLE_BATTERY, "Batterie portable avancée", "Advanced Portable Battery");
        item(PikoItems.COSMIC_PORTABLE_BATTERY, "Batterie portable cosmique", "Cosmic Portable Battery");
        key("tooltip.piko.portable_battery.on", "Allumée : recharge l'armure et les objets de l'inventaire", "On: charges your armor and inventory items");
        key("tooltip.piko.portable_battery.off", "Éteinte (accroupi + clic droit pour l'allumer)", "Off (sneak + right-click to turn on)");
        key("message.piko.portable_battery.on", "Batterie portable allumée", "Portable battery on");
        key("message.piko.portable_battery.off", "Batterie portable éteinte", "Portable battery off");
        key("item.piko.analyzer.desc", "Clic droit sur un bloc : énergie, liquides, objets, réseau", "Right-click a block: energy, fluids, items, network");
        key("message.piko.analyzer.cables", "Réseau de câbles : %s câbles, débit %s FE/t", "Cable network: %s cables, %s FE/t throughput");
        key("message.piko.analyzer.pipes", "Réseau de tuyaux : %s tuyaux", "Pipe network: %s pipes");
        key("message.piko.analyzer.empty", "Vide", "Empty");
        key("message.piko.analyzer.fluid", "Contenu : %s, %s / %s mB", "Contents: %s, %s / %s mB");
        key("message.piko.analyzer.energy", "Énergie : %s / %s FE", "Energy: %s / %s FE");
        key("message.piko.analyzer.progress", "Progression : %s %%", "Progress: %s%%");
        key("message.piko.analyzer.generation", "Production : %s FE/t", "Output: %s FE/t");
        key("message.piko.analyzer.working", "En marche", "Working");
        key("message.piko.analyzer.idle", "À l'arrêt", "Idle");
        key("message.piko.analyzer.tank", "Réservoir %s : %s, %s / %s mB", "Tank %s: %s, %s / %s mB");
        key("message.piko.analyzer.tank_empty", "Réservoir %s : vide (%s mB)", "Tank %s: empty (%s mB)");
        key("message.piko.analyzer.items", "Objets : %s dans %s emplacements sur %s", "Items: %s in %s of %s slots");
        key("message.piko.analyzer.reactor_formed", "Structure complète", "Structure complete");
        key("message.piko.analyzer.reactor_incomplete", "Structure incomplète", "Structure incomplete");
        key("message.piko.analyzer.reactor_burn", "Cellule : encore %s s, %s FE/t", "Cell: %s s left, %s FE/t");
        key("message.piko.analyzer.forge", "%s °C (vise %s °C), %s / %s mB :", "%s °C (target %s °C), %s / %s mB:");
        key("message.piko.analyzer.storage", "Stockage : %s / %s objets, %s types", "Storage: %s / %s items, %s types");
        key("message.piko.analyzer.storage_offline", "Hors ligne : %s / %s objets, %s types", "Offline: %s / %s items, %s types");
        key("message.piko.analyzer.nothing", "Rien à mesurer", "Nothing to measure");
        item(PikoItems.SPEED_UPGRADE, "Amélioration de vitesse", "Speed Upgrade");
        item(PikoItems.EFFICIENCY_UPGRADE, "Amélioration d'efficacité", "Efficiency Upgrade");
        item(PikoItems.EJECT_UPGRADE, "Amélioration d'éjection", "Eject Upgrade");
        item(PikoItems.CAPACITY_UPGRADE, "Amélioration de capacité", "Capacity Upgrade");
        key("item.piko.eject_upgrade.desc", "La machine pousse ses produits dans les coffres, tuyaux et machines voisins", "The machine pushes its products into nearby chests, pipes and machines");
        key("item.piko.capacity_upgrade.desc", "Réserve d'énergie ×2 par amélioration (4 max) ; fournisseur de motifs\u00a0: +9 motifs (3 max)",
                "Energy buffer ×2 per upgrade (max 4); pattern provider: +9 patterns (max 3)");
        key("item.piko.speed_upgrade.desc", "×1,5 avec une, jusqu'à ×10 avec 8 ; consomme plus par tick", "×1.5 with one, up to ×10 with 8; uses more energy per tick");
        key("item.piko.speed_upgrade.transfer", "Importeur, exportateur : ×10 par passage avec 8 (160 objets, 10\u00a0000\u00a0mB), sans énergie",
                "Importer, Exporter: ×10 per pass with 8 (160 items, 10,000\u00a0mB), no energy");
        key("item.piko.efficiency_upgrade.desc", "-15 % d'énergie par amélioration (8 max)", "-15% energy per upgrade (max 8)");
        item(PikoItems.ADVANCED_TIER_KIT, "Kit de palier avancé", "Advanced Tier Kit");
        item(PikoItems.ELITE_TIER_KIT, "Kit de palier élite", "Elite Tier Kit");
        item(PikoItems.ULTIMATE_TIER_KIT, "Kit de palier ultime", "Ultimate Tier Kit");
        key("item.piko.tier_kit.desc", "Palier %s → %s : %s traitements à la fois", "%s → %s tier: %s operations at once");
        key("item.piko.tier_kit.machines", "Pour : %s", "For: %s");
        key("tier.piko.machine.base", "Base", "Basic");
        key("tier.piko.machine.advanced", "Avancé", "Advanced");
        key("tier.piko.machine.elite", "Élite", "Elite");
        key("tier.piko.machine.ultimate", "Ultime", "Ultimate");
        key("message.piko.tier_kit.done", "Palier %s : %s traitements à la fois", "%s tier: %s operations at once");
        key("message.piko.tier_kit.already", "Cette machine est déjà au palier %s (ce kit donne le palier %s)", "This machine is already %s tier (this kit gives %s tier)");
        key("message.piko.tier_kit.order", "Un palier à la fois : cette machine est au palier %s, ce kit donne le palier %s", "One tier at a time: this machine is %s tier, this kit gives %s tier");
        key("message.piko.tier_kit.no_tiers", "Pas de paliers pour cette machine. Les kits vont sur : %s", "This machine has no tiers. Tier kits fit: %s");
        key("tooltip.piko.machine_tier", "Palier : %s (%s traitements)", "Tier: %s (%s operations)");
        key("tooltip.piko.machine_tier.lots", "Palier : %s (%s lots)", "Tier: %s (%s batches)");
        key("gui.piko.machine.tier_title", "%s (%s)", "%s (%s)");
        key("gui.piko.machine.sort", "Trier", "Sort");
        key("gui.piko.machine.sort.tooltip", "Répartit les entrées entre les traitements pour qu'ils travaillent tous. Décochée, chaque case garde ce que vous y mettez.", "Spreads the inputs across the processes so they all work. Unticked, each slot keeps what you put in it.");

        item(PikoItems.COMBUSTION_GENERATOR, "Générateur à combustion", "Combustion Generator");
        item(PikoItems.SOLAR_PANEL, "Panneau solaire", "Solar Panel");
        item(PikoItems.ADVANCED_SOLAR_PANEL, "Panneau solaire avancé", "Advanced Solar Panel");
        item(PikoItems.GEOTHERMAL_GENERATOR, "Générateur géothermique", "Geothermal Generator");
        item(PikoItems.COPPER_CABLE, "Câble en cuivre", "Copper Cable");
        item(PikoItems.STEEL_CABLE, "Câble en acier", "Steel Cable");
        item(PikoItems.COSMIC_CABLE, "Câble cosmique", "Cosmic Cable");
        item(PikoItems.STELLAR_CABLE, "Câble stellaire", "Stellar Cable");
        item(PikoItems.BASIC_BATTERY, "Batterie basique", "Basic Battery");
        item(PikoItems.ADVANCED_BATTERY, "Batterie avancée", "Advanced Battery");
        item(PikoItems.COSMIC_BATTERY, "Batterie cosmique", "Cosmic Battery");
        item(PikoItems.CRUSHER, "Broyeur", "Crusher");
        item(PikoItems.PURIFIER, "Purificateur", "Purifier");
        item(PikoItems.ELECTRIC_FURNACE, "Four électrique", "Electric Furnace");
        item(PikoItems.ALLOY_SMELTER, "Fonderie d'alliage", "Alloy Smelter");
        item(PikoItems.ELECTRIC_PRESS, "Presse électrique", "Electric Press");
        item(PikoItems.CIRCUIT_ASSEMBLER, "Assembleur de circuits", "Circuit Assembler");
        item(PikoItems.TRANSMUTER, "Transmutateur", "Transmuter");
        item(PikoItems.ENGINEERING_TABLE, "Établi d'ingénieur", "Engineering Table");
        item(PikoItems.FORGE_BRICKS, "Briques réfractaires", "Refractory Bricks");
        item(PikoItems.FORGE_GLASS, "Verre de forge", "Forge Glass");
        item(PikoItems.FORGE_CONTROLLER, "Contrôleur de forge", "Forge Controller");
        item(PikoItems.FORGE_DRAIN, "Drain de forge", "Forge Drain");
        item(PikoItems.INDUCTION_HEATER, "Chauffage à induction", "Induction Heater");
        item(PikoItems.INFUSION_ALTAR, "Autel d'imprégnation", "Infusion Altar");
        item(PikoItems.CASTING_TABLE, "Table de moulage", "Casting Table");
        key("tooltip.piko.tool.slots", "Imprégnations : %s/%s", "Infusions: %s/%s");
        key("tooltip.piko.infusion.unknown", "Imprégnation inconnue (%s)", "Unknown infusion (%s)");
        key("tooltip.piko.devoured", "Dévorées par le Dévoreur : éteintes pendant 10 s", "Devoured by the Star Devourer: off for 10 s");
        key("tooltip.piko.unknown_module", "Module inconnu (%s)", "Unknown module (%s)");
        item(PikoItems.WIRELESS_TERMINAL, "Terminal sans fil", "Wireless Terminal");
        item(PikoItems.WIRELESS_CRAFTING_TERMINAL, "Terminal de fabrication sans fil", "Wireless Crafting Terminal");
        item(PikoItems.WIRELESS_ACCESS_POINT, "Point d'accès sans fil", "Wireless Access Point");
        item(PikoItems.RANGE_AMPLIFIER, "Amplificateur de portée", "Range Amplifier");
        item(PikoItems.INFINITE_RANGE_CARD, "Carte de portée illimitée", "Infinite Range Card");
        item(PikoItems.INTERDIMENSIONAL_RANGE_CARD, "Carte de portée interdimensionnelle", "Interdimensional Range Card");
        item(PikoItems.PIPE_FILTER, "Filtre Piko", "Piko Filter");
        item(PikoItems.BLANK_PATTERN, "Motif vierge", "Blank Pattern");
        item(PikoItems.CRAFTING_PATTERN, "Motif de fabrication", "Crafting Pattern");
        item(PikoItems.PROCESSING_PATTERN, "Motif de traitement", "Processing Pattern");
        item(PikoItems.CRAFTING_PROCESSOR, "Processeur de fabrication", "Crafting Processor");
        item(PikoItems.PATTERN_ENCODER, "Encodeur de motifs", "Pattern Encoder");
        item(PikoItems.PATTERN_PROVIDER, "Fournisseur de motifs", "Pattern Provider");
        item(PikoItems.PATTERN_ACCESS_TERMINAL, "Terminal d'accès aux motifs", "Pattern Access Terminal");
        item(PikoItems.CRAFTING_CORE, "Cœur de fabrication", "Crafting Core");
        item(PikoItems.CRAFTING_STORAGE_1K, "Mémoire de fabrication 1k", "1k Crafting Storage");
        item(PikoItems.CRAFTING_STORAGE_4K, "Mémoire de fabrication 4k", "4k Crafting Storage");
        item(PikoItems.CRAFTING_STORAGE_16K, "Mémoire de fabrication 16k", "16k Crafting Storage");
        item(PikoItems.CRAFTING_STORAGE_64K, "Mémoire de fabrication 64k", "64k Crafting Storage");
        item(PikoItems.CRAFTING_COPROCESSOR, "Coprocesseur de fabrication", "Crafting Co-Processor");
        item(PikoItems.CRAFTING_MONITOR, "Écran de fabrication", "Crafting Monitor");
        item(PikoItems.MOLECULAR_ASSEMBLER, "Assembleur moléculaire", "Molecular Assembler");
        item(PikoItems.STOCK_KEEPER, "Mainteneur de stock", "Stock Keeper");
        item(PikoItems.CRAFTING_CARD, "Carte de fabrication", "Crafting Card");
        key("item.piko.crafting_card.desc", "Dans un exportateur : fait fabriquer ce qu'il exporte quand le réseau n'en a plus, une pile à la fois",
                "In an Exporter: crafts what it exports when the network runs out, one stack at a time");
        key("tooltip.piko.pattern.result", "Donne %s × %s", "Makes %s × %s");
        key("tooltip.piko.pattern.inputs", "Entrées :", "Inputs:");
        key("tooltip.piko.pattern.outputs", "Sorties :", "Outputs:");
        key("tooltip.piko.pattern.substitutes", "Substitution : oui", "Substitutes: yes");
        key("tooltip.piko.pattern.fluids", "Seaux : liquide du réseau d'abord", "Buckets: network fluid first");
        key("gui.piko.encoder.encode", "Encoder", "Encode");
        key("message.piko.encoder.refused", "%s ne peut pas être gravé dans un motif\u00a0: il contient déjà des objets ou trop de données",
                "%s cannot be engraved in a pattern: it already holds items or too much data");
        key("message.piko.encoder.radioactive", "%s ne peut pas être gravé dans un motif\u00a0: il est radioactif",
                "%s cannot be engraved in a pattern: it is radioactive");
        key("message.piko.encoder.too_many_inputs", "Recette trop grande pour un motif\u00a0: %s entrées différentes, %s au plus. Rien n'a été rempli.",
                "Recipe too large for a pattern: %s different inputs, %s at most. Nothing was filled.");
        key("gui.piko.encoder.tab.crafting", "Établi", "Crafting");
        key("gui.piko.encoder.tab.processing", "Traitement", "Processing");
        key("gui.piko.encoder.substitutes", "Substituer", "Substitute");
        key("gui.piko.encoder.substitutes.tooltip", "Le motif accepte, à la place des objets de la grille, d'autres objets que la recette admet à cette case.",
                "The pattern accepts, in place of the grid's items, other items the recipe allows in that slot.");
        key("gui.piko.encoder.fluids", "Liquides", "Fluids");
        key("gui.piko.encoder.fluids.tooltip", "Les seaux pleins de la grille se prennent comme liquide du réseau (1\u00a0000\u00a0mB par seau), puis comme seaux pleins du stock s'il n'y a pas assez de liquide. Aucun seau n'est créé.",
                "Full buckets in the grid are taken as network fluid (1,000\u00a0mB per bucket), then as full buckets from storage if there is not enough fluid. No bucket is ever created.");
        key("gui.piko.encoder.cycle", "Tourner les sorties", "Cycle outputs");
        key("gui.piko.encoder.cycle.tooltip", "Change la sortie principale du motif : les sorties tournent d'un cran.",
                "Change the pattern's primary output: the outputs shift by one.");
        key("gui.piko.encoder.clear", "Vider", "Clear");
        key("gui.piko.encoder.clear.tooltip", "Vide l'onglet en cours. L'autre onglet, les motifs et les vierges ne sont pas touchés.",
                "Empties the current tab. The other tab, the patterns and the blanks are left alone.");
        key("gui.piko.encoder.output.primary", "Sortie principale : c'est elle qu'on peut demander au terminal",
                "Primary output: this is what can be requested from the terminal");
        key("gui.piko.encoder.output.secondary", "Sortie secondaire", "Secondary output");
        key("gui.piko.encoder.cell.set", "Clic gauche : l'objet en main. Clic droit : le liquide d'un seau (1\u00a0000\u00a0mB), ou 1 objet.",
                "Left click: the item in hand. Right click: a bucket's fluid (1,000\u00a0mB), or 1 item.");
        key("gui.piko.encoder.cell.wheel", "Molette\u00a0: ±1 objet ou ±100\u00a0mB. Maj\u00a0: ±16 objets ou ±1\u00a0000\u00a0mB.",
                "Wheel: ±1 item or ±100\u00a0mB. Shift: ±16 items or ±1,000\u00a0mB.");
        key("gui.piko.encoder.cell.empty", "Main vide : vide la case.", "Empty hand: clears the slot.");
        key("gui.piko.encoder.cell.middle", "Clic milieu : saisir la quantité.", "Middle-click: set the amount.");
        key("gui.piko.encoder.amount.title", "Quantité exacte", "Exact amount");
        key("gui.piko.encoder.amount.max", "Maximum : %s", "Maximum: %s");
        key("gui.piko.encoder.amount.zero", "0 vide la case.", "0 clears the slot.");
        key("gui.piko.encoder.amount.unit", "mB", "mB");
        key("gui.piko.encoder.amount.confirm", "Valider", "Confirm");
        key("gui.piko.encoder.amount.cancel", "Annuler", "Cancel");
        // l'encodeur colle a un bloc du reseau lit ce que ce reseau sait deja fabriquer
        key("gui.piko.encoder.craftable", "Fabricable par le réseau", "Craftable by the network");
        key("gui.piko.encoder.not_craftable", "Aucun motif dans le réseau", "No pattern in the network");
        key("gui.piko.encoder.already_pattern", "Le réseau a déjà un motif pour cet objet", "The network already has a pattern for this");
        key("gui.piko.encoder.automated", "Automatisés\u00a0: %s / %s", "Automated: %s / %s");
        key("gui.piko.encoder.linked", "Relié au réseau", "Linked to the network");
        key("gui.piko.encoder.offline", "Hors réseau", "No network");
        key("gui.piko.holder.priority", "Priorité : %s", "Priority: %s");
        key("gui.piko.holder.priority.down", "Baisser la priorité de 1 (Maj : de 10). Les motifs de priorité haute sont essayés en premier.",
                "Lower the priority by 1 (Shift: by 10). Patterns with a higher priority are tried first.");
        key("gui.piko.holder.priority.up", "Monter la priorité de 1 (Maj : de 10). Les motifs de priorité haute sont essayés en premier.",
                "Raise the priority by 1 (Shift: by 10). Patterns with a higher priority are tried first.");
        key("gui.piko.holder.blocking.on", "Mode bloquant : oui", "Blocking mode: yes");
        key("gui.piko.holder.blocking.off", "Mode bloquant : non", "Blocking mode: no");
        key("gui.piko.holder.blocking.tooltip", "Le fournisseur n'envoie rien à une machine qui contient encore une entrée de ses motifs\u00a0: il passe à la suivante.",
                "The provider sends nothing to a machine that still holds an input of its patterns: it moves on to the next one.");
        key("gui.piko.holder.access.on", "Terminal d'accès\u00a0: visible", "Access terminal: shown");
        key("gui.piko.holder.access.off", "Terminal d'accès\u00a0: caché", "Access terminal: hidden");
        key("gui.piko.holder.access.tooltip", "Montrer ce porteur dans le terminal d'accès aux motifs (filtre Visibles).",
                "Show this holder in the pattern access terminal (Visible filter).");
        key("gui.piko.access.title", "Motifs", "Patterns");
        key("gui.piko.access.filter.visible", "Visibles", "Visible");
        key("gui.piko.access.filter.visible.tooltip", "Les porteurs que le terminal d'accès montre par défaut.", "The holders the access terminal shows by default.");
        key("gui.piko.access.filter.not_full", "Pas pleins", "Not full");
        key("gui.piko.access.filter.not_full.tooltip", "Les porteurs visibles qui ont une case libre, et ceux que la liste montrait déjà.",
                "The visible holders with a free slot, and those the list was already showing.");
        key("gui.piko.access.filter.all", "Tous", "All");
        key("gui.piko.access.filter.all.tooltip", "Tous les porteurs du réseau, même ceux qu'on a cachés.", "Every holder of the network, even the hidden ones.");
        key("gui.piko.access.count", "%s (%s)", "%s (%s)");
        key("gui.piko.access.empty", "Aucun porteur à afficher", "No holder to show");
        key("gui.piko.access.truncated", "Liste incomplète", "Incomplete list");
        key("gui.piko.access.unreadable", "Motif illisible", "Unreadable pattern");
        key("gui.piko.access.quick_move", "Maj + clic dans l'inventaire\u00a0: range le motif dans le premier porteur libre, si un seul groupe est affiché",
                "Shift + click in the inventory: puts the pattern in the first free holder, if only one group is shown");
        key("gui.piko.provider.ignored.one", "1 motif de fabrication ignoré", "1 crafting pattern ignored");
        key("gui.piko.provider.ignored", "%s motifs de fabrication ignorés", "%s crafting patterns ignored");
        key("gui.piko.provider.ignored.tooltip", "Ces motifs se lancent sur un établi\u00a0: il faut un assembleur moléculaire collé au fournisseur.",
                "These patterns are crafted on a crafting grid: the provider needs a molecular assembler next to it.");
        key("gui.piko.provider.push.all", "Pousse\u00a0: partout", "Pushes: everywhere");
        key("gui.piko.provider.push.side", "Pousse\u00a0: %s", "Pushes: %s");
        key("gui.piko.provider.push.tooltip", "Où partent les motifs. Partout\u00a0: vers toutes les machines collées au fournisseur, chacune son tour. "
                        + "Une face\u00a0: seulement vers le bloc de cette face. La clé le règle aussi\u00a0: un coup sur une face vise le bloc d'en face.",
                "Where patterns go. Everywhere: to every machine touching the provider, each in turn. One side: only to the block on that side. "
                        + "The wrench sets it too: a hit on a side aims at the block opposite.");
        key("gui.piko.provider.capacity_slot", "Améliorations de capacité\u00a0: chacune ouvre une page de 9 motifs (3 au plus, 36 motifs).",
                "Capacity upgrades: each one opens a page of 9 patterns (3 at most, 36 patterns).");
        key("gui.piko.provider.page.closed", "Page fermée\u00a0: il lui manque une amélioration de capacité. Ses motifs ne servent plus\u00a0: "
                        + "reprenez-les ou remettez l'amélioration.",
                "Closed page: it lacks a capacity upgrade. Its patterns are no longer used: take them back or put the upgrade back.");
        key("message.piko.push", "Pousse vers\u00a0: %s", "Pushes to: %s");
        key("message.piko.drain.redstone", "Redstone\u00a0: %s (%s)", "Redstone: %s (%s)");
        key("message.piko.drain.redstone.always", "ignorée, il coule toujours", "ignored, it always pours");
        key("message.piko.drain.redstone.with_signal", "il coule avec un signal", "it pours with a signal");
        key("message.piko.drain.redstone.without_signal", "un signal l'arrête", "a signal stops it");
        key("message.piko.drain.open", "ouvert", "open");
        key("message.piko.drain.closed", "fermé", "closed");
        key("message.piko.push.only", "Pousse vers\u00a0: %s seulement", "Pushes to: %s only");
        key("message.piko.push.all", "toutes les faces", "all sides");
        for (PikoAdvancements.Node node : PikoAdvancements.NODES) {
            key("advancements.piko." + node.id() + ".title", node.titleFr(), node.titleEn());
            key("advancements.piko." + node.id() + ".description", node.descFr(), node.descEn());
        }
        key("gui.piko.terminal.craft", "Ctrl + clic : plan · Ctrl + Maj + clic : ×16", "Ctrl + click: plan · Ctrl + Shift + click: ×16");
        key("gui.piko.terminal.jobs", "Tâches", "Jobs");
        key("gui.piko.crafting_terminal.short", "Établi", "Crafting");
        key("gui.piko.crafting_terminal.to_network", "Tout vers le réseau", "All to network");
        key("gui.piko.crafting_terminal.to_inventory", "Tout vers l'inventaire", "All to inventory");
        key("gui.piko.crafting_terminal.result", "Clic : une fabrication · Maj + clic : une pile · Espace + clic : remplir l'inventaire",
                "Click: craft once · Shift + click: one stack · Space + click: fill inventory");
        key("gui.piko.terminal.jobs.active", "%s tâches en cours", "%s active jobs");
        key("gui.piko.terminal.jobs.active.one", "1 tâche en cours", "1 active job");
        key("gui.piko.terminal.job_strip", "Ligne des tâches : %s", "Job row: %s");
        key("gui.piko.terminal.job_strip.mine", "Mes tâches", "My jobs");
        key("gui.piko.terminal.job_strip.network", "Tâches du réseau", "Network jobs");
        key("gui.piko.terminal.job_strip.empty", "Aucune tâche", "No jobs");
        key("gui.piko.terminal.job_strip.remaining", "Reste : %s", "Left: %s");
        key("gui.piko.terminal.job_strip.waiting", "En attente (détail dans les tâches)", "Waiting (details in the jobs screen)");
        key("gui.piko.terminal.job_strip.awaiting", "Attend le retour des machines", "Waiting for the machines to return items");
        key("gui.piko.terminal.job_strip.launched_by", "Lancée par %s", "Started by %s");
        key("gui.piko.terminal.job_strip.automation", "Automatisme", "Automation");
        key("gui.piko.terminal.job_strip.hint", "Clic : voir la tâche", "Click: show the job");
        key("gui.piko.terminal.job_strip.more", "%s autres tâches", "%s more jobs");
        key("gui.piko.terminal.job_strip.more.one", "1 autre tâche", "1 more job");
        key("gui.piko.terminal.job_strip.more.hint", "Clic : voir toutes les tâches", "Click: show all jobs");
        key("gui.piko.craft.mb", "%s mB", "%s mB");
        key("gui.piko.craft.started", "Fabrication lancée : %s × %s", "Crafting started: %s × %s");
        key("gui.piko.craft.offline", "Réseau hors ligne (ordinateur central sans énergie ?)", "Network offline (computer unpowered?)");
        key("gui.piko.craft.no_pattern", "Aucun motif ne fabrique cet objet", "No pattern makes this item");
        key("gui.piko.craft.no_pattern.fluid", "Aucun motif ne fabrique ce liquide", "No pattern makes this fluid");
        key("gui.piko.craft.no_pattern.chemical", "Aucun motif ne fabrique ce produit chimique", "No pattern makes this chemical");
        key("gui.piko.craft.missing", "Il manque : %s", "Missing: %s");
        key("gui.piko.craft.too_complex", "Plan trop complexe", "Plan too complex");
        key("gui.piko.craft.no_cpu", "Aucune unité de calcul libre avec %s de mémoire : %s", "No free crafting unit with %s memory: %s");
        key("gui.piko.craft.cpu.refusal.out_of_service", "%s\u00a0hors service", "%s\u00a0out of service");
        key("gui.piko.craft.cpu.refusal.busy.one", "%s\u00a0occupée", "%s\u00a0busy");
        key("gui.piko.craft.cpu.refusal.busy.many", "%s\u00a0occupées", "%s\u00a0busy");
        key("gui.piko.craft.cpu.refusal.no_energy", "%s\u00a0sans énergie", "%s\u00a0without energy");
        key("gui.piko.craft.cpu.refusal.too_small.one", "%s\u00a0trop petite", "%s\u00a0too small");
        key("gui.piko.craft.cpu.refusal.too_small.many", "%s\u00a0trop petites", "%s\u00a0too small");
        key("gui.piko.craft.cpu.refusal.reserved_automation.one", "%s\u00a0réservée aux automatismes", "%s\u00a0reserved for automation");
        key("gui.piko.craft.cpu.refusal.reserved_automation.many", "%s\u00a0réservées aux automatismes", "%s\u00a0reserved for automation");
        key("gui.piko.craft.cpu.refusal.reserved_players.one", "%s\u00a0réservée aux joueurs", "%s\u00a0reserved for players");
        key("gui.piko.craft.cpu.refusal.reserved_players.many", "%s\u00a0réservées aux joueurs", "%s\u00a0reserved for players");
        key("gui.piko.craft.cpu.refusal.none", "aucune unité de calcul sur le réseau", "no crafting unit on the network");
        key("gui.piko.craft.stock_changed", "Le stock a changé, recalcule", "Stock changed, recalculate");
        key("gui.piko.craft.too_fast", "Trop rapide, attends un instant", "Too fast, wait a moment");
        key("gui.piko.craft.cpu.processor", "Processeur (%s, %s, %s)", "Processor (%s, %s, %s)");
        key("gui.piko.craft.cpu.core_at", "Cœur (%s, %s, %s)", "Core (%s, %s, %s)");
        key("gui.piko.craft.cpu.core", "Cœur n°%s", "Core #%s");
        key("message.piko.craft.done", "Fabrication terminée : %s × %s", "Crafting finished: %s × %s");
        key("message.piko.craft.cancelled", "Fabrication annulée : %s × %s (par %s)", "Crafting cancelled: %s × %s (by %s)");
        key("gui.piko.craft.reason.offline", "réseau hors ligne", "network offline");
        key("gui.piko.craft.reason.no_executor", "aucun processeur ni fournisseur ne porte le motif de %s", "no processor or provider holds the pattern for %s");
        key("gui.piko.craft.reason.no_machine", "aucune machine collée au fournisseur de %s", "no machine next to the provider for %s");
        key("gui.piko.craft.reason.no_assembler", "aucun assembleur moléculaire collé au fournisseur de %s", "no molecular assembler next to the provider for %s");
        key("gui.piko.craft.reason.refused", "la machine refuse les entrées de %s (occupée ou incompatible)", "the machine refuses the inputs for %s (busy or incompatible)");
        key("gui.piko.craft.reason.no_energy", "processeur ou assembleur sans énergie", "processor or assembler out of energy");
        key("gui.piko.craft.reason.awaiting", "%s × %s", "%s × %s");
        key("gui.piko.craft.reason.stuck", "ingrédients absents", "ingredients missing");
        key("gui.piko.craft.reason.multiple_cores", "plusieurs cœurs dans la grappe", "several cores in the cluster");
        key("gui.piko.craft.reason.cluster_too_big", "grappe trop grande (512 blocs au plus)", "cluster too big (512 blocks at most)");
        key("gui.piko.craft.reason.core_no_energy", "cœur sans énergie", "core out of energy");
        key("gui.piko.craft.plan.title", "Plan de fabrication", "Crafting plan");
        key("gui.piko.craft.plan.compute", "Calculer", "Calculate");
        key("gui.piko.craft.plan.launch", "Lancer", "Start");
        key("gui.piko.craft.plan.from_stock", "pris du stock %s", "from stock %s");
        key("gui.piko.craft.plan.to_craft", "à fabriquer %s", "to craft %s");
        key("gui.piko.craft.plan.missing", "manque %s", "missing %s");
        key("gui.piko.craft.plan.operations", "Opérations : %s", "Operations: %s");
        key("gui.piko.craft.plan.energy", "Énergie : %s FE", "Energy: %s FE");
        key("gui.piko.craft.plan.memory", "Mémoire : %s / %s", "Memory: %s / %s");
        key("gui.piko.craft.plan.cpu", "Unité : %s", "Unit: %s");
        key("gui.piko.craft.plan.cpu.tooltip", "Unité de calcul qui portera la tâche : un cœur ou un processeur. Clic : passer à la suivante. Renomme-la à l'enclume pour la reconnaître.",
                "Crafting unit that will run the job: a core or a processor. Click to pick the next one. Rename it in an anvil to tell it apart.");
        key("gui.piko.craft.plan.no_unit", "Aucune unité libre : %s", "No free unit: %s");
        key("gui.piko.craft.plan.unit_info.one", "%s · %s coprocesseur", "%s · %s co-processor");
        key("gui.piko.craft.plan.unit_info.many", "%s · %s coprocesseurs", "%s · %s co-processors");
        key("gui.piko.craft.plan.cpu_auto", "Automatique", "Automatic");
        key("gui.piko.craft.plan.too_complex", "Plan trop complexe", "Plan too complex");
        // le champ de quantite accepte un calcul (AmountExpression) : la ligne sous le nom en dit l'issue
        key("gui.piko.craft.plan.result", "= %s", "= %s");
        key("gui.piko.craft.plan.invalid", "Calcul invalide", "Invalid calculation");
        key("gui.piko.craft.plan.too_small", "Au moins 1", "At least 1");
        key("gui.piko.craft.plan.capped", "Ramené à %s", "Capped at %s");
        key("gui.piko.craft.plan.amount.tooltip", "Un nombre ou un calcul : + − × ÷ et parenthèses (64*5, 64x5). Un résultat non entier est arrondi au-dessus. Maj : les boutons retirent.",
                "A number or a calculation: + − × ÷ and brackets (64*5, 64x5). A fractional result is rounded up. Shift: the buttons subtract.");
        key("gui.piko.craft.plan.amount.tooltip.fluid", "Un nombre ou un calcul, en mB : + − × ÷ et parenthèses (16*1000). Un résultat non entier est arrondi au-dessus.",
                "A number or a calculation, in mB: + − × ÷ and brackets (16*1000). A fractional result is rounded up.");
        key("gui.piko.craft.jobs.title", "Tâches de fabrication", "Crafting jobs");
        key("gui.piko.craft.jobs.idle", "Libre", "Idle");
        key("gui.piko.craft.jobs.running", "En cours", "Running");
        key("gui.piko.craft.jobs.waiting", "En attente : %s", "Waiting: %s");
        key("gui.piko.craft.jobs.awaiting", "En attente de %s", "Waiting for %s");
        key("gui.piko.craft.jobs.restitution", "Restitution", "Returning items");
        key("gui.piko.craft.jobs.progress", "%s / %s opérations", "%s / %s operations");
        key("gui.piko.craft.jobs.elapsed", "%s s", "%s s");
        key("gui.piko.craft.jobs.memory", "En mémoire", "In memory");
        key("gui.piko.craft.jobs.awaited", "Attendus", "Awaited");
        key("gui.piko.craft.jobs.upcoming", "À venir", "Upcoming");
        key("gui.piko.craft.jobs.cancel", "Annuler", "Cancel");
        key("gui.piko.craft.jobs.capacity", "%s / %s", "%s / %s");
        key("gui.piko.craft.jobs.coprocessors", "%s copro.", "%s co-proc.");
        key("gui.piko.craft.jobs.out_of_service", "Hors service : %s", "Out of service: %s");
        key("gui.piko.exporter.card_slot", "Carte de fabrication : quand le réseau n'a plus l'objet du filtre, l'exportateur le fait fabriquer (avec un filtre Piko : ses objets nommés, à tour de rôle)",
                "Crafting Card: when the network runs out of the filtered item, the Exporter has it crafted (with a Piko Filter: its named items, in turn)");
        key("gui.piko.exporter.card.ready", "Carte prête", "Card ready");
        key("gui.piko.exporter.card.running", "Fabrication de %s en cours", "Crafting %s");
        key("gui.piko.exporter.card.missing", "Ingrédients manquants", "Missing ingredients");
        key("gui.piko.exporter.card.no_cpu", "Aucune unité libre", "No free unit");
        key("gui.piko.exporter.card.no_pattern", "Pas de motif pour ce filtre", "No pattern for this filter");
        key("gui.piko.exporter.card.offline", "Réseau hors ligne", "Network offline");
        key("gui.piko.exporter.card.too_complex", "Plan trop complexe", "Plan too complex");
        key("gui.piko.exporter.card.tooltip", "Quand le réseau n'en a plus et que la cible en prend, la carte fait fabriquer une pile (16\u00a0000\u00a0mB pour un liquide), "
                        + "ou une seule fabrication s'il manque des ingrédients. Une fabrication à la fois ; après un refus, nouvel essai 5\u00a0secondes plus tard.",
                "When the network runs out and the target has room, the card crafts one stack (16,000\u00a0mB for a fluid), or a single craft if "
                        + "ingredients are short. One craft at a time; after a refusal, it retries 5\u00a0seconds later.");
        key("gui.piko.keeper.error", "Le lancement a échoué, la ligne réessaiera", "Launch failed, the line will retry");
        key("gui.piko.keeper.retry", "Nouvel essai dans %s\u00a0s", "Retrying in %s s");
        key("gui.piko.keeper.target", "Visé", "Target");
        key("gui.piko.keeper.batch", "Lot", "Batch");
        key("gui.piko.keeper.state", "État", "State");
        key("gui.piko.keeper.state.satisfied", "Stock suffisant", "Stock reached");
        key("gui.piko.keeper.state.running", "En cours (%s)", "Crafting (%s)");
        key("gui.piko.keeper.state.missing", "Manque\u00a0: %s", "Missing: %s");
        key("gui.piko.keeper.state.no_cpu", "Aucune unité libre", "No free unit");
        key("gui.piko.keeper.state.no_pattern", "Pas de motif", "No pattern");
        key("gui.piko.keeper.state.offline", "Réseau hors ligne", "Network offline");
        key("gui.piko.keeper.state.too_complex", "Plan trop complexe", "Plan too complex");
        key("gui.piko.keeper.slot", "Clic\u00a0: objet · clic droit avec un conteneur plein\u00a0: liquide · main vide\u00a0: vider",
                "Click: item · right-click with a full container: fluid · empty hand: clear");
        key("gui.piko.keeper.amount", "Molette\u00a0: ±1 (Maj ±16)\u00a0; liquides ±100\u00a0mB (Maj ±1\u00a0000\u00a0mB)",
                "Wheel: ±1 (Shift ±16); fluids ±100\u00a0mB (Shift ±1,000\u00a0mB)");
        key("gui.piko.core.cluster.one", "Grappe formée : %s bloc", "Cluster formed: %s block");
        key("gui.piko.core.cluster.many", "Grappe formée : %s blocs", "Cluster formed: %s blocks");
        key("gui.piko.core.memory", "Mémoire : %s", "Memory: %s");
        key("gui.piko.core.coprocessors.one", "Coprocesseurs : %s (%s opération / 5 ticks)", "Co-processors: %s (%s operation / 5 ticks)");
        key("gui.piko.core.coprocessors.many", "Coprocesseurs : %s (%s opérations / 5 ticks)", "Co-processors: %s (%s operations / 5 ticks)");
        key("gui.piko.core.mode.any", "Choix : tout", "Selection: any");
        key("gui.piko.core.mode.players", "Choix : joueurs seulement", "Selection: players only");
        key("gui.piko.core.mode.automation", "Choix : automatismes seulement", "Selection: automation only");
        key("gui.piko.core.mode.tooltip", "Quelles demandes ce cœur accepte quand l'unité est choisie automatiquement. Un choix à la main passe outre.",
                "Which requests this core accepts when the unit is picked automatically. A manual pick ignores it.");
        key("gui.piko.assembler.progress", "%s %%", "%s%%");
        key("gui.piko.assembler.buffer", "Sortie en attente\u00a0: le fournisseur la reprendra, ou prends-la à la main.",
                "Pending output: the provider will take it back, or take it by hand.");
        key("gui.piko.filter.whitelist", "Liste blanche", "Whitelist");
        key("gui.piko.filter.blacklist", "Liste noire", "Blacklist");
        key("gui.piko.filter.help", "Clique avec un objet pour l'ajouter", "Click with an item to add it");
        key("gui.piko.filter.exact", "Composants exacts", "Exact components");
        key("gui.piko.filter.item_only", "Objet seul", "Item only");
        key("gui.piko.filter.mode.tooltip", "Liste blanche : seul ce que le filtre nomme passe. Liste noire : tout sauf cela. Un exportateur n'exporte rien avec une liste noire.",
                "Whitelist: only what the filter names passes. Blacklist: everything but that. An Exporter exports nothing with a blacklist.");
        key("gui.piko.filter.exact.tooltip", "Objet seul : une épée enchantée passe comme une épée neuve. Composants exacts : enchantements, nom et contenu doivent être les mêmes.",
                "Item only: an enchanted sword passes like a new one. Exact components: enchantments, name and contents must match.");
        key("gui.piko.filter.tag_hint", "Clic droit main vide : étiquette suivante", "Right-click with an empty hand: next tag");
        key("gui.piko.filter.tag_unknown", "Étiquette inconnue", "Unknown tag");
        key("tooltip.piko.filter.summary", "%s : %s objet(s), %s liquide(s), %s étiquette(s)", "%s: %s item(s), %s fluid(s), %s tag(s)");
        key("tooltip.piko.filter.exact", "Composants exacts", "Exact components");
        key("tooltip.piko.filter.item_tag", "Étiquette %s", "Tag %s");
        key("tooltip.piko.filter.fluid_tag", "Étiquette de liquide %s", "Fluid tag %s");
        key("tooltip.piko.filter.fluid", "Liquide : %s", "Fluid: %s");
        key("tooltip.piko.filter.exporter_blacklist", "Un exportateur n'exporte rien avec une liste noire", "An Exporter exports nothing with a blacklist");
        key("tooltip.piko.filter.empty_importer", "Vide : dans un importeur, laisse tout passer", "Empty: in an Importer, lets everything through");
        key("gui.piko.importer.filter_slot", "Filtre Piko : l'importeur n'aspire que ce qu'il laisse passer (objets, liquides, chimie). Sans filtre, ou avec un filtre vide, il aspire tout.",
                "Piko Filter: the Importer only takes what it lets through (items, fluids, chemicals). Without a filter, or with an empty one, it takes everything.");
        key("gui.piko.importer.no_filter", "Sans filtre : aspire tout", "No filter: takes everything");
        key("gui.piko.transfer.speed_slot", "Amélioration de vitesse : plus d'objets par passage, jusqu'à ×10 avec 8",
                "Speed Upgrade: more items per pass, up to ×10 with 8");
        key("gui.piko.importer.empty_filter", "Filtre vide : aspire tout", "Empty filter: takes everything");
        key("gui.piko.importer.filtered", "%s : %s case(s)", "%s: %s slot(s)");
        key("gui.piko.exporter.filter_slot", "Un objet : l'exportateur envoie cet objet exact (un seau plein : son liquide). Un filtre Piko : tout ce qu'il nomme, à tour de rôle.",
                "An item: the Exporter sends that exact item (a full bucket: its fluid). A Piko Filter: everything it names, in turn.");
        key("gui.piko.exporter.blacklist", "Liste noire : rien n'est exporté", "Blacklist: nothing is exported");
        key("message.piko.filter.placed", "Filtre posé : côté %s", "Filter placed: %s side");
        key("message.piko.filter.removed", "Filtre retiré", "Filter removed");
        key("message.piko.wireless.linked", "Relié à l'ordinateur central (%s, %s, %s)", "Linked to the storage controller (%s, %s, %s)");
        key("message.piko.wireless.unlinked", "Accroupi + clic droit sur un ordinateur central pour relier le terminal",
                "Sneak + right-click a storage controller to link the terminal");
        // le terminal sans fil simple qui refuse de s'ouvrir dit d'ou se compte la portee (WirelessReach.message)
        key("message.piko.wireless.too_far.controller", "Hors de portée : ordinateur central à %s\u00a0blocs (portée %s)",
                "Out of range: storage controller %s\u00a0blocks away (range %s)");
        key("message.piko.wireless.too_far.access_point", "Hors de portée : point d'accès le plus proche à %s\u00a0blocs (portée %s)",
                "Out of range: nearest access point %s\u00a0blocks away (range %s)");
        key("message.piko.wireless.other_dimension", "Ordinateur central dans une autre dimension : il faut la carte de portée interdimensionnelle",
                "Storage controller in another dimension: the interdimensional range card is needed");
        key("message.piko.wireless.unloaded", "Base non chargée : l'ordinateur central doit rester chargé",
                "Base not loaded: the storage controller must stay loaded");
        key("message.piko.wireless.empty", "Terminal déchargé : recharge-le au chargeur", "Terminal empty: recharge it in a charger");
        key("message.piko.wireless.none", "Aucun terminal sans fil sur toi", "No wireless terminal on you");
        // clic molette avec le terminal sans fil (WirelessPick)
        key("message.piko.wireless.pick.full", "Inventaire plein : rien n'est sorti du réseau", "Inventory full: nothing left the network");
        key("tooltip.piko.wireless.link", "Relié à %s, %s, %s", "Linked to %s, %s, %s");
        key("tooltip.piko.wireless.unlinked", "Non relié : accroupi + clic droit sur un ordinateur central",
                "Not linked: sneak + right-click a storage controller");
        key("tooltip.piko.wireless.range", "Portée : %s\u00a0blocs autour de l'ordinateur central ou d'un de ses points d'accès",
                "Range: %s\u00a0blocks around the storage controller or one of its access points");
        key("tooltip.piko.wireless.card.1", "Carte de portée illimitée : toute la dimension de l'ordinateur central",
                "Infinite Range Card: the storage controller's whole dimension");
        key("tooltip.piko.wireless.card.2", "Carte de portée interdimensionnelle : toutes les dimensions",
                "Interdimensional Range Card: every dimension");
        // Point d'acces sans fil, amplificateur et cartes de portee (WirelessReach)
        key("tooltip.piko.access_point", "Portée des terminaux sans fil de son réseau : %s\u00a0blocs (plus avec des amplificateurs). %s\u00a0FE/t pris au réseau",
                "Range for its network's wireless terminals: %s\u00a0blocks (more with amplifiers). %s\u00a0FE/t from the network");
        key("tooltip.piko.range_amplifier", "+%s\u00a0blocs de portée pour un point d'accès sans fil (%s au plus, +%s\u00a0FE/t chacun) : clic droit dessus",
                "+%s\u00a0blocks of range for a wireless access point (%s at most, +%s\u00a0FE/t each): right-click it");
        key("tooltip.piko.range_card.1", "Le terminal atteint son réseau dans toute la dimension de l'ordinateur central, hors de portée de ses points d'accès (%s\u00a0FE/t)",
                "The terminal reaches its network in the storage controller's whole dimension, beyond its access points (%s\u00a0FE/t)");
        key("tooltip.piko.range_card.2", "Le terminal atteint son réseau depuis toutes les dimensions (%s\u00a0FE/t depuis une autre)",
                "The terminal reaches its network from every dimension (%s\u00a0FE/t from another one)");
        key("tooltip.piko.range_card.install", "À l'établi, avec un terminal sans fil : il la garde", "At a crafting table, with a wireless terminal: it keeps it");
        key("message.piko.access_point.amplified", "Portée : %s\u00a0blocs (%s/%s amplificateurs)", "Range: %s\u00a0blocks (%s/%s amplifiers)");
        key("message.piko.access_point.full", "%s amplificateurs au plus", "%s amplifiers at most");
        key("message.piko.access_point.no_amplifier", "Aucun amplificateur à reprendre", "No amplifier to take back");
        key("message.piko.access_point.status", "Point d'accès sans fil : portée %s\u00a0blocs, %s/%s amplificateurs",
                "Wireless access point: range %s\u00a0blocks, %s/%s amplifiers");
        key("message.piko.access_point.active", "En service : %s\u00a0FE/t pris au réseau", "Active: %s\u00a0FE/t from the network");
        key("message.piko.access_point.inactive", "Hors service : réseau hors ligne ou sans énergie (%s\u00a0FE/t)",
                "Inactive: network offline or out of energy (%s\u00a0FE/t)");
        // Chargeur sans fil
        key("message.piko.wireless_charger.linked", "Lié à ce chargeur sans fil : il recharge ce que tu portes",
                "Linked to this wireless charger: it recharges what you carry");
        key("message.piko.wireless_charger.unlinked", "Délié de ce chargeur sans fil", "Unlinked from this wireless charger");
        key("message.piko.wireless_charger.removed", "%s joueur(s) retiré(s) du chargeur", "%s player(s) removed from the charger");
        key("message.piko.wireless_charger.owner", "Chargeur sans fil de %s", "Wireless charger of %s");
        key("message.piko.wireless_charger.players", "Joueurs liés (%s) : %s", "Linked players (%s): %s");
        key("message.piko.wireless_charger.network", "Réseau : %s disponibles · %s FE/t, perte de %s %%",
                "Network: %s available · %s FE/t, %s%% loss");
        key("message.piko.wireless_charger.given", "Dernier passage : %s donnés", "Last pass: %s given");
        key("message.piko.wireless_charger.offline", "Réseau hors ligne : il faut un ordinateur central sous tension",
                "Network offline: it needs a powered storage controller");
        key("message.piko.wireless_charger.stopped", "Arrêté par un signal de redstone", "Stopped by a redstone signal");
        key("jei.piko.transfer.not_transferable", "Recette non transférable", "Recipe cannot be transferred");
        key("jei.piko.transfer.too_many_inputs", "Trop d'entrées (%s au plus)", "Too many inputs (%s at most)");
        key("jei.piko.transfer.too_many_outputs", "Trop de sorties (%s au plus)", "Too many outputs (%s at most)");
        key("jei.piko.transfer.no_output", "Aucune sortie", "No output");
        key("jei.piko.transfer.refused_stack", "Un objet de cette recette contient déjà des objets ou trop de données\u00a0: un motif ne peut pas le garder",
                "An item in this recipe already holds items or too much data: a pattern cannot keep it");
        key("jei.piko.transfer.unsupported_ingredient",
                "Cette recette a une ressource qu'un motif ne sait pas porter\u00a0: ni un objet, ni un liquide, ni un produit chimique",
                "This recipe has something a pattern cannot carry: neither an item, a fluid nor a chemical");
        key("jei.piko.transfer.radioactive", "Cette recette a un produit chimique radioactif\u00a0: un motif ne le garde pas",
                "This recipe has a radioactive chemical: a pattern cannot keep it");
        key("jei.piko.transfer.craftable", "Déjà automatisées par le réseau\u00a0: %s cases sur %s", "Already automated by the network: %s of %s slots");
        key("jei.piko.transfer.to_automate", "À automatiser\u00a0: %s cases", "Still to automate: %s slots");
        key("jei.piko.crafting_terminal.missing", "Ingrédients introuvables dans le réseau et l'inventaire", "Ingredients not found in the network or inventory");
        key("jei.piko.crafting_terminal.too_big", "Recette trop grande pour la grille", "Recipe too large for the grid");
        key("jei.piko.crafting_terminal.held_grid", "La grille du terminal de fabrication sans fil n'accepte ni boîte de Shulker, ni conteneur chargé, ni autre terminal de fabrication sans fil",
                "The wireless crafting terminal's grid accepts no shulker boxes, no filled containers and no other wireless crafting terminals");
        key("jei.piko.crafting_terminal.craftable", "Ctrl + clic : planifier les objets fabricables", "Ctrl + click: plan the craftable items");
        key("jei.piko.crafting_terminal.will_plan", "Les objets fabricables seront planifiés", "Craftable items will be planned");
        key("jei.piko.crafting_terminal.skipped", "Les objets manquants seront ignorés", "Missing items will be skipped");
        key("jei.piko.crafting_terminal.one_set", "Maj : un seul jeu tant qu'une case reste vide", "Shift: a single set while a slot stays empty");
        // des lignes de JEI que son fr_fr.json n'a pas (le « + » les montrait en anglais) : en francais seulement, l'anglais reste celui de JEI
        frenchOnly("jei.tooltip.bookmarks.tooltips.transfer.usage", "[%s pour en fabriquer un]");
        frenchOnly("jei.tooltip.bookmarks.tooltips.transfer.max.usage", "[%s pour en fabriquer plusieurs]");
        frenchOnly("jei.key.mouse.left", "CLIC");
        key("jei.piko.forge_melting", "Fonte (Forge Stellaire)", "Melting (Stellar Forge)");
        key("jei.piko.forge_alloying", "Alliages (Forge Stellaire)", "Alloying (Stellar Forge)");
        key("jei.piko.infusing", "Autel d'imprégnation", "Infusion Altar");
        key("jei.piko.casting", "Moulage", "Casting");
        key("jei.piko.distilling", "Distillation", "Distilling");
        key("jei.piko.celsius", "Fond à %s °C", "Melts at %s °C");
        key("jei.piko.alloy_temp", "Automatique dès %s °C", "Automatic from %s °C");
        key("jei.piko.upgrade", "Montée de niveau", "Tier up");
        key("jei.piko.upgrade_ingots", "Montée par 3 lingots", "Tier up with 3 ingots");
        key("jei.piko.reactor_size", "%1$s×%1$s×%1$s : %2$s/t, %3$s s", "%1$s×%1$s×%1$s: %2$s/t, %3$s s");
        key("jei.piko.mold_kept", "Le moule est conservé", "The mold is kept");
        key("jei.piko.machine_note", "%s FE/t · %s s", "%s FE/t · %s s");
        key("jei.piko.electrolysis", "Électrolyse", "Electrolysis");
        key("jei.piko.injecting", "Injection chimique (×4)", "Chemical Injection (×4)");
        key("jei.piko.dissolving", "Dissolution nébulaire (×5)", "Nebula Dissolving (×5)");
        key("jei.piko.gas_power", "Énergie des gaz", "Gas power");
        key("jei.piko.gas_power.rate", "Produit %s FE/t", "Makes %s FE/t");
        key("jei.piko.combo", "Combinaison : %s", "Combo: %s");
        key("jei.piko.forge_fuel", "Chauffe de la forge", "Forge heating");
        key("jei.piko.forge_fuel.hydrogen", "Par s : vaut un chauffage", "Per s: counts as a heater");
        key("jei.piko.forge_fuel.boost", "Par s : +%s °C en chauffe", "Per s: +%s °C while heating");
        key("jei.piko.reactor", "Réacteur Stellaire", "Stellar Reactor");
        key("jei.piko.produces", "%s FE/t pendant %s s", "%s FE/t for %s s");
        key("jei.piko.plasma_port", "Port à plasma", "Plasma Port");
        key("jei.piko.plasma_port.note", "Par s · coûte %s FE/t", "Per s · costs %s FE/t");
        key("jei.piko.thermal_port", "Port thermique", "Thermal Port");
        key("jei.piko.thermal_port.note", "Par s, pour un 3×3×3", "Per s, for a 3×3×3");
        key("jei.piko.geothermal", "Générateur géothermique", "Geothermal Generator");
        key("jei.piko.info.importer", "Aspire vers le réseau le coffre, le réservoir ou la machine contre lequel il est posé : %s objets ou %s\u00a0mB toutes les %s ticks. Jusqu'à %s Améliorations de vitesse dans sa case de droite multiplient ce qu'un passage aspire, comme dans les machines : %s objets ou %s\u00a0mB avec %s, sans énergie.",
                "Pulls the chest, tank or machine it is placed against into the network: %s items or %s\u00a0mB every %s ticks. Up to %s Speed Upgrades in its right-hand slot multiply what each pass takes, as in machines: %s items or %s\u00a0mB with %s, with no energy.");
        key("jei.piko.info.exporter", "Envoie depuis le réseau l'objet ou le liquide de son filtre vers le bloc qu'il touche : %s objets ou %s\u00a0mB toutes les %s ticks. Jusqu'à %s Améliorations de vitesse dans la case en haut à droite multiplient ce qu'un passage envoie : %s objets (%s pour un objet qui ne s'empile pas) ou %s\u00a0mB avec %s, sans énergie. La carte de fabrication va dans la case du dessous.",
                "Sends the item or fluid in its filter from the network into the block it touches: %s items or %s\u00a0mB every %s ticks. Up to %s Speed Upgrades in the top right slot multiply what each pass sends: %s items (%s for an item that does not stack) or %s\u00a0mB with %s, with no energy. The Crafting Card goes in the slot below.");
        key("jei.piko.info.speed_upgrade", "Dans une machine, l'assembleur moléculaire, le chargeur, le distillateur ou l'autel : ×1,5 avec une, jusqu'à ×10 avec %s, et la machine consomme plus par tick. Dans l'importeur et l'exportateur : un passage déplace de %s à %s objets, ou de %s à %s\u00a0mB, sans énergie.",
                "In a machine, the Molecular Assembler, the Charger, the Distiller or the Altar: ×1.5 with one, up to ×10 with %s, and the machine uses more energy per tick. In the Importer and the Exporter: each pass moves %s to %s items, or %s to %s\u00a0mB, with no energy.");
        key("jei.piko.info.pump", "Pose-la sur une source d'eau : elle en tire %s mB/t sans la vider et les pousse dans le bloc du dessus (tuyau, électrolyseur, port thermique…). Consomme %s FE/t.",
                "Place it on a water source: it draws %s mB/t without draining it and pushes the water into the block above (pipe, electrolyzer, thermal port…). Uses %s FE/t.");
        key("jei.piko.info.solar_panel", "Produit %s FE/t le jour, à ciel ouvert (moitié moins sous la pluie). L'énergie sort sur les côtés et par-dessous.",
                "Makes %s FE/t by day under open sky (half as much in rain). Energy goes out the sides and bottom.");
        key("jei.piko.info.advanced_solar_panel", "Produit %s FE/t le jour, à ciel ouvert (moitié moins sous la pluie). L'énergie sort sur les côtés et par-dessous.",
                "Makes %s FE/t by day under open sky (half as much in rain). Energy goes out the sides and bottom.");
        key("jei.piko.info.wireless_charger", "Recharge à distance ce que portent ses joueurs, avec n'importe quel objet à énergie (FE) : l'armure, la main, la seconde main, les Curios, puis l'inventaire. Branché au réseau de stockage par un câble de données, il paie avec l'énergie du réseau (disques d'énergie, puis ordinateurs centraux) : %s\u00a0FE/t partagés entre ses joueurs, et %s\u00a0%% de perte en plus. Celui qui le pose y est lié ; les autres se lient d'un clic droit accroupi, main vide. Il charge partout, toutes dimensions, tant que sa base reste chargée. Un signal de redstone l'arrête.",
                "Remotely recharges what its players carry, any energy (FE) item: armor, main hand, offhand, Curios, then the inventory. Linked to the storage network by a data cable, it pays with the network's energy (energy disks, then central computers): %s\u00a0FE/t shared between its players, plus a %s%% loss. Whoever places it is linked; others link with a sneak + right-click, empty hand. It charges anywhere, in every dimension, as long as its base stays loaded. A redstone signal stops it.");
        key("jei.piko.info.charger", "Recharge les objets à énergie (armure Nova, batteries, sceptre stellaire…) à %s FE/t. Un objet plein passe dans l'emplacement de sortie.",
                "Charges energy items (Nova armor, batteries, stellar scepter…) at %s FE/t. A full item moves to the output slot.");
        key("jei.piko.info.modification_station", "Pose une pièce d'armure Nova et un module, puis « Installer ». Chaque module va sur une pièce précise (casque, plastron…) ; certains montent jusqu'au niveau 3 si tu en installes plusieurs. Les modules se retirent ici aussi et te sont rendus.",
                "Put in a Nova armor piece and a module, then \"Install\". Each module goes on a given piece (helmet, chestplate…); some go up to level 3 if you install several. Modules can be removed here too, and you get them back.");
        key("jei.piko.info.wireless_crafting_terminal", "Le terminal de fabrication, dans la poche : accroupi + clic droit sur un ordinateur central pour le relier, puis clic droit dans le vide. %s\u00a0blocs de portée autour de l'ordinateur central ou d'un point d'accès sans fil, %s\u00a0FE/t tant qu'il est ouvert. Sa grille 3\u00a0×\u00a03 reste rangée dans l'objet. Hors de portée ou déchargé, il s'ouvre quand même, et seul l'inventaire sert. Il se fabrique avec un terminal sans fil, dont il garde la liaison et l'énergie. La touche « Ouvrir le terminal sans fil » (à choisir dans les options) l'ouvre sans le tenir : porté en accessoire (case « charme » de Curios), ou n'importe où dans l'inventaire. En survie, le clic molette sur un bloc absent de l'inventaire en prend une pile dans le réseau, ou ouvre son plan s'il se fabrique.",
                "The crafting terminal, in your pocket: sneak + right-click a storage controller to link it, then right-click the air. %s\u00a0blocks of range around the storage controller or a wireless access point, %s\u00a0FE/t while open. Its 3\u00a0×\u00a03 grid stays stored in the item. Out of range or empty, it still opens, and only your inventory is used. It is made from a wireless terminal and keeps its link and energy. The \"Open wireless terminal\" key (set it in the options) opens it without holding it: worn as an accessory (Curios \"charm\" slot), or anywhere in the inventory. In survival, middle-clicking a block that is not in the inventory takes a stack of it from the network, or opens its plan if it can be crafted.");
        key("jei.piko.info.wireless_terminal", "Le réseau de stockage à distance : accroupi + clic droit sur un ordinateur central pour le relier, puis clic droit dans le vide. %s\u00a0blocs de portée autour de l'ordinateur central ou d'un point d'accès sans fil du même réseau, %s\u00a0FE/t tant qu'il est ouvert. Une carte de portée, posée à l'établi avec le terminal, l'étend à toute la dimension, ou à toutes les dimensions. La touche « Ouvrir le terminal sans fil » (à choisir dans les options) l'ouvre sans le tenir : porté en accessoire (case « charme » de Curios), ou n'importe où dans l'inventaire. En survie, le clic molette sur un bloc absent de l'inventaire en prend une pile dans le réseau, ou ouvre son plan s'il se fabrique.",
                "The storage network from afar: sneak + right-click a storage controller to link it, then right-click the air. %s\u00a0blocks of range around the storage controller or a wireless access point on the same network, %s\u00a0FE/t while open. A range card, added at a crafting table with the terminal, extends it to the whole dimension, or to every dimension. The \"Open wireless terminal\" key (set it in the options) opens it without holding it: worn as an accessory (Curios \"charm\" slot), or anywhere in the inventory. In survival, middle-clicking a block that is not in the inventory takes a stack of it from the network, or opens its plan if it can be crafted.");
        key("jei.piko.info.wireless_access_point", "Un bloc du réseau de stockage, relié par un câble de données. Les terminaux sans fil reliés à ce réseau l'atteignent à %s\u00a0blocs autour de lui, comme autour de l'ordinateur central : la portée se compte depuis la source la plus proche. Il prend %s\u00a0FE/t au réseau (disques d'énergie, puis ordinateurs centraux) ; sans énergie, il ne compte plus. Clic droit avec un amplificateur de portée : +%s\u00a0blocs, %s au plus ; accroupi + clic droit, main vide, pour en reprendre un. Sa base doit rester chargée.",
                "A storage network block, linked by a data cable. Wireless terminals linked to this network reach it %s\u00a0blocks around it, as around the storage controller: range counts from the nearest source. It takes %s\u00a0FE/t from the network (energy disks, then storage controllers); without energy, it no longer counts. Right-click with a range amplifier: +%s\u00a0blocks, %s at most; sneak + right-click, empty hand, to take one back. Its base must stay loaded.");
        key("jei.piko.info.range_amplifier", "Clic droit sur un point d'accès sans fil pour l'y mettre : +%s\u00a0blocs de portée, %s au plus par point d'accès, +%s\u00a0FE/t chacun. Accroupi + clic droit, main vide, sur le point d'accès pour le reprendre ; il tombe si le bloc est cassé.",
                "Right-click a wireless access point to put it in: +%s\u00a0blocks of range, %s at most per access point, +%s\u00a0FE/t each. Sneak + right-click the access point, empty hand, to take it back; it drops if the block is broken.");
        key("jei.piko.info.infinite_range_card", "À l'établi, avec un terminal sans fil (simple ou de fabrication) : le terminal la garde, avec sa liaison, son énergie, son nom et sa grille. Hors de portée de l'ordinateur central et de ses points d'accès, il atteint quand même son réseau, dans toute la dimension de l'ordinateur central, pour %s\u00a0FE/t. La base doit rester chargée. Une carte posée ne se retire pas.",
                "At a crafting table, with a wireless terminal (plain or crafting): the terminal keeps it, with its link, energy, name and grid. Beyond the storage controller and its access points, it still reaches its network, in the storage controller's whole dimension, for %s\u00a0FE/t. The base must stay loaded. A card cannot be removed.");
        key("jei.piko.info.interdimensional_range_card", "La carte de portée illimitée, plus forte : le terminal atteint son réseau depuis toutes les dimensions, Stellaria comprise (%s\u00a0FE/t depuis une autre dimension que celle de l'ordinateur central). Posée sur un terminal qui avait la carte de portée illimitée, elle la rend. La base doit rester chargée.",
                "The infinite range card, stronger: the terminal reaches its network from every dimension, Stellaria included (%s\u00a0FE/t from a dimension other than the storage controller's). Added to a terminal that had the infinite range card, it gives that card back. The base must stay loaded.");
        key("jei.piko.info.crafting_card", "Se pose dans la seconde case d'un exportateur. Quand le réseau n'a plus l'objet (ou le liquide) de son filtre et que "
                        + "la cible en prend, elle en fait fabriquer une pile (16\u00a0000\u00a0mB pour un liquide) par une unité de calcul libre, ou une seule fabrication s'il "
                        + "manque des ingrédients. Une fabrication à la fois ; l'exportateur envoie le produit dès qu'il arrive au réseau. Après un refus, nouvel essai "
                        + "5\u00a0secondes plus tard. Avec un filtre Piko, elle fait fabriquer ses objets et liquides nommés, à tour de rôle, pas ses étiquettes.",
                "Goes in an Exporter's second slot. When the network runs out of the item (or fluid) in its filter and the target has room, it has one stack "
                        + "crafted (16,000\u00a0mB for a fluid) by a free crafting unit, or a single craft if ingredients are short. One craft at a time; the Exporter "
                        + "sends the product as soon as it reaches the network. After a refusal, it retries 5\u00a0seconds later. With a Piko Filter, it crafts its named items and fluids, in turn, not its tags.");
        key("jei.piko.info.tier_kit", "Clic droit sur une machine de traitement (broyeur, purificateur, four électrique, fonderie d'alliage, presse électrique, assembleur de circuits, transmutateur) : la machine monte d'un palier sans être cassée, et garde ses objets, son énergie et ses améliorations. Un palier à la fois : avancé (3 traitements), élite (5), ultime (7). L'assembleur de circuits fait autant de lots par opération. Démontée, la machine garde son palier.",
                "Right-click a processing machine (Crusher, Purifier, Electric Furnace, Alloy Smelter, Electric Press, Circuit Assembler, Transmuter): the machine goes up one tier without being broken, and keeps its items, energy and upgrades. One tier at a time: Advanced (3 operations), Elite (5), Ultimate (7). The Circuit Assembler makes that many batches per operation. Dismantled, the machine keeps its tier.");
        key("infusion.piko.celerity", "Célérité", "Celerity");
        key("infusion.piko.fortune", "Fortune nébulaire", "Nebula Fortune");
        key("infusion.piko.silk_touch", "Toucher délicat", "Gentle Touch");
        key("infusion.piko.autosmelt", "Autofonte", "Autosmelt");
        key("infusion.piko.temper", "Trempe", "Temper");
        key("infusion.piko.echo", "Écho", "Echo");
        key("infusion.piko.overcharge", "Surcharge", "Overcharge");
        key("infusion.piko.reach", "Portée", "Reach");
        key("infusion.piko.magnet", "Aimant", "Magnet");
        key("infusion.piko.bubble", "Bulle", "Bubble");
        key("infusion.piko.ember", "Braise", "Ember");
        key("infusion.piko.stride", "Élan", "Stride");
        key("infusion.piko.feather", "Plume", "Feather");
        key("infusion.piko.world_cleaver", "Coupe-Monde", "World Cleaver");
        key("infusion.piko.reaping", "Moisson", "Reaping");
        key("infusion.piko.feller", "Abatteur", "Feller");
        key("infusion.piko.vein", "Filon", "Vein");
        key("infusion.piko.landslide", "Éboulement", "Landslide");
        key("combo.piko.star_forge", "Forge d'étoiles", "Star Forge");
        key("combo.piko.hyperspeed", "Hypervitesse", "Hyperspeed");
        key("combo.piko.unbreakable", "Incassable", "Unbreakable");
        key("combo.piko.long_arm", "Bras long", "Long Arm");
        key("combo.piko.star_treasure", "Trésor stellaire", "Star Treasure");
        key("gui.piko.forge.amount", "%s mB", "%s mB");
        key("gui.piko.forge.bottom", "Couche du bas : les drains la sortent", "Bottom layer: drains pour it out");
        key("gui.piko.forge.click", "Clic : la mettre en bas", "Click: move it to the bottom");
        key("gui.piko.forge.purge", "Maj + clic : la purger (elle est perdue)", "Shift + click: purge it (it is lost)");
        key("gui.piko.forge.temperature", "%s °C (vise %s °C)", "%s °C (target %s °C)");
        key("gui.piko.forge.incomplete", "Forge incomplète", "Incomplete forge");
        key("gui.piko.forge.status", "%2$s / %3$s mB", "%2$s / %3$s mB");
        key("fluid_type.piko.molten_iron", "Fer en fusion", "Molten Iron");
        key("block.piko.molten_iron", "Fer en fusion", "Molten Iron");
        key("item.piko.molten_iron_bucket", "Seau de fer en fusion", "Molten Iron Bucket");
        key("fluid_type.piko.molten_gold", "Or en fusion", "Molten Gold");
        key("block.piko.molten_gold", "Or en fusion", "Molten Gold");
        key("item.piko.molten_gold_bucket", "Seau d'or en fusion", "Molten Gold Bucket");
        key("fluid_type.piko.molten_copper", "Cuivre en fusion", "Molten Copper");
        key("block.piko.molten_copper", "Cuivre en fusion", "Molten Copper");
        key("item.piko.molten_copper_bucket", "Seau de cuivre en fusion", "Molten Copper Bucket");
        key("fluid_type.piko.molten_steel", "Acier en fusion", "Molten Steel");
        key("block.piko.molten_steel", "Acier en fusion", "Molten Steel");
        key("item.piko.molten_steel_bucket", "Seau d'acier en fusion", "Molten Steel Bucket");
        key("fluid_type.piko.molten_stellarite", "Stellarite en fusion", "Molten Stellarite");
        key("block.piko.molten_stellarite", "Stellarite en fusion", "Molten Stellarite");
        key("item.piko.molten_stellarite_bucket", "Seau de stellarite en fusion", "Molten Stellarite Bucket");
        key("fluid_type.piko.liquid_nebula", "Nébuleuse liquide", "Liquid Nebula");
        key("block.piko.liquid_nebula", "Nébuleuse liquide", "Liquid Nebula");
        key("item.piko.liquid_nebula_bucket", "Seau de nébuleuse liquide", "Liquid Nebula Bucket");
        key("fluid_type.piko.molten_orichalcum", "Orichalque en fusion", "Molten Orichalcum");
        key("block.piko.molten_orichalcum", "Orichalque en fusion", "Molten Orichalcum");
        key("item.piko.molten_orichalcum_bucket", "Seau d'orichalque en fusion", "Molten Orichalcum Bucket");
        key("fluid_type.piko.molten_astralite", "Astralite en fusion", "Molten Astralite");
        key("block.piko.molten_astralite", "Astralite en fusion", "Molten Astralite");
        key("item.piko.molten_astralite_bucket", "Seau d'astralite en fusion", "Molten Astralite Bucket");
        key("fluid_type.piko.molten_stellar_steel", "Acier stellaire en fusion", "Molten Stellar Steel");
        key("block.piko.molten_stellar_steel", "Acier stellaire en fusion", "Molten Stellar Steel");
        key("item.piko.molten_stellar_steel_bucket", "Seau d'acier stellaire en fusion", "Molten Stellar Steel Bucket");
        key("fluid_type.piko.molten_nebulite", "Nébulite en fusion", "Molten Nebulite");
        key("block.piko.molten_nebulite", "Nébulite en fusion", "Molten Nebulite");
        key("item.piko.molten_nebulite_bucket", "Seau de nébulite en fusion", "Molten Nebulite Bucket");
        key("fluid_type.piko.molten_astralium", "Astralium en fusion", "Molten Astralium");
        key("block.piko.molten_astralium", "Astralium en fusion", "Molten Astralium");
        key("item.piko.molten_astralium_bucket", "Seau d'astralium en fusion", "Molten Astralium Bucket");
        key("fluid_type.piko.stellar_plasma", "Plasma stellaire", "Stellar Plasma");
        key("block.piko.stellar_plasma", "Plasma stellaire", "Stellar Plasma");
        key("item.piko.stellar_plasma_bucket", "Seau de plasma stellaire", "Stellar Plasma Bucket");
        key("fluid_type.piko.ether", "Éther", "Ether");
        key("block.piko.ether", "Éther", "Ether");
        key("item.piko.ether_bucket", "Seau d'éther", "Ether Bucket");
        key("fluid_type.piko.heavy_water", "Eau lourde", "Heavy Water");
        key("block.piko.heavy_water", "Eau lourde", "Heavy Water");
        key("item.piko.heavy_water_bucket", "Seau d'eau lourde", "Heavy Water Bucket");
        key("fluid_type.piko.deuterium", "Deutérium", "Deuterium");
        key("fluid_type.piko.coolant", "Réfrigérant", "Coolant");
        key("block.piko.coolant", "Réfrigérant", "Coolant");
        key("item.piko.coolant_bucket", "Seau de réfrigérant", "Coolant Bucket");
        key("item.piko.pickaxe", "Pioche %s", "%s Pickaxe");
        key("item.piko.stellar_helmet", "Casque %s", "%s Helmet");
        key("item.piko.stellar_chestplate", "Plastron %s", "%s Chestplate");
        key("item.piko.stellar_leggings", "Jambières %s", "%s Leggings");
        key("item.piko.stellar_boots", "Bottes %s", "%s Boots");
        key("item.piko.axe", "Hache %s", "%s Axe");
        key("item.piko.shovel", "Pelle %s", "%s Shovel");
        key("item.piko.sword", "Épée %s", "%s Sword");
        key("item.piko.hammer", "Marteau %s", "%s Hammer");
        key("item.piko.excavator", "Excavatrice %s", "%s Excavator");
        key("tool.piko.tier.stellarite", "en stellarite", "Stellarite");
        key("tool.piko.tier.stellar_steel", "en acier stellaire", "Stellar Steel");
        key("tool.piko.tier.nebulite", "en nébulite", "Nebulite");
        key("tool.piko.tier.orichalcum", "en orichalque", "Orichalcum");
        key("tool.piko.tier.astralium", "en astralium", "Astralium");
        key("tool.piko.tier.ardent_celestium", "en célestium ardent", "Ardent Celestium");
        key("tool.piko.tier.aurorium", "en aurorium", "Aurorium");
        key("tool.piko.tier.abyssium", "en abyssium", "Abyssium");
        key("tooltip.piko.tool.tier", "Niveau %s/%s", "Tier %s/%s");
        key("tooltip.piko.armor.abyssal_guard", "Garde de l'abîme (les 4 pièces) : %s\u00a0%% des coups, tout le décor, %s\u00a0%% de la magie ; l'armure s'use d'autant",
                "Abyssal Guard (all 4 pieces): %s%% of hits, all environmental damage, %s%% of magic; the armor wears accordingly");
        key("tooltip.piko.armor.abyssal_guard.energy", "Garde de l'abîme (les 4 pièces) : %s\u00a0%% des coups, tout le décor, %s\u00a0%% de la magie ; payée en énergie",
                "Abyssal Guard (all 4 pieces): %s%% of hits, all environmental damage, %s%% of magic; paid in energy");
        key("tooltip.piko.tool.area", "Mine en 3×3 (accroupi : un seul bloc)", "Mines 3×3 (sneak: single block)");
        key("jei.piko.engineering", "Établi d'ingénieur", "Engineering Table");
        item(PikoItems.CHARGER, "Chargeur", "Charger");

        // Armure Nova
        item(PikoItems.STELLAR_CORE, "Noyau Stellaire", "Stellar Core");
        item(PikoItems.COSMIC_CIRCUIT, "Circuit cosmique", "Cosmic Circuit");
        item(PikoItems.NOVA_HELMET, "Casque Nova", "Nova Helmet");
        item(PikoItems.NOVA_CHESTPLATE, "Plastron Nova", "Nova Chestplate");
        item(PikoItems.NOVA_LEGGINGS, "Jambières Nova", "Nova Leggings");
        item(PikoItems.NOVA_BOOTS, "Bottes Nova", "Nova Boots");
        key("item.piko.nova_helmet.abyssal", "Casque Nova d'abyssium", "Abyssium Nova Helmet");
        key("item.piko.nova_chestplate.abyssal", "Plastron Nova d'abyssium", "Abyssium Nova Chestplate");
        key("item.piko.nova_leggings.abyssal", "Jambières Nova d'abyssium", "Abyssium Nova Leggings");
        key("item.piko.nova_boots.abyssal", "Bottes Nova d'abyssium", "Abyssium Nova Boots");
        item(PikoItems.MODIFICATION_STATION, "Station de Modification", "Modification Station");
        item(PikoItems.BLANK_MODULE, "Module vierge", "Blank Module");
        module(ModuleType.NIGHT_VISION, "Vision nocturne", "Night Vision", "Voir clair dans le noir", "See in the dark");
        module(ModuleType.WATER_BREATHING, "Respiration aquatique", "Water Breathing", "Respirer sous l'eau", "Breathe underwater");
        module(ModuleType.HUD, "Affichage tête haute", "Heads-up Display", "Affiche l'énergie et les modules actifs", "Shows energy and active modules");
        module(ModuleType.ORE_SCANNER, "Scanner de minerais", "Ore Scanner", "Touche N : repère les minerais autour de toi", "Press N to reveal nearby ores");
        module(ModuleType.FLIGHT, "Vol", "Flight", "Double saut pour voler (40 FE/t en vol)", "Double-jump to fly (40 FE/t while flying)");
        module(ModuleType.THRUSTER, "Propulseur", "Thruster", "Avec le Vol : vitesse ×2 en brûlant l'hydrogène d'une bonbonne portée (1 mB/t)",
                "With Flight: double speed, burning hydrogen from a carried canister (1 mB/t)");
        module(ModuleType.ENERGY_SHIELD, "Bouclier énergétique", "Energy Shield", "Absorbe 1/6 des dégâts par niveau (la moitié au niveau 3), 2 000 FE par point",
                "Absorbs 1/6 of damage per level (half at level 3), 2,000 FE per point");
        module(ModuleType.MAGNET, "Aimant", "Magnet", "Attire les objets et l'expérience", "Pulls items and experience");
        module(ModuleType.SPEED, "Vitesse", "Speed", "+25 % de vitesse par niveau", "+25% speed per level");
        module(ModuleType.HUNGERLESS_SPRINT, "Sprint sans faim", "Hungerless Sprint", "Courir ne donne plus faim", "Sprinting no longer makes you hungry");
        module(ModuleType.JUMP_BOOST, "Super saut", "Jump Boost", "Saute plus haut à chaque niveau", "Jump higher with each level");
        module(ModuleType.FALL_PROTECTION, "Anti-chute", "Fall Protection", "Annule les dégâts de chute", "Negates fall damage");
        module(ModuleType.STEP_ASSIST, "Montée automatique", "Step Assist", "Monte les blocs sans sauter", "Walk up blocks without jumping");
        module(ModuleType.PROTECTION, "Protection renforcée", "Reinforced Protection", "+1 robustesse par niveau", "+1 toughness per level");
        module(ModuleType.SOLAR_CHARGE, "Recharge solaire", "Solar Charge", "Recharge la pièce au soleil", "Recharges the piece in sunlight");
        key("tooltip.piko.blank_module", "Base de fabrication des modules", "Crafting base for modules");
        key("tooltip.piko.modules", "Modules :", "Modules:");
        key("tooltip.piko.no_modules", "Aucun module (Station de Modification)", "No modules (Modification Station)");
        key("tooltip.piko.module_level", "%s %s", "%s %s");
        key("tooltip.piko.installs_on", "S'installe sur : %s", "Installs on: %s");
        key("tooltip.piko.max_level", "Niveau max : %s", "Max level: %s");
        key("tooltip.piko.any_piece", "n'importe quelle pièce", "any piece");
        key("tooltip.piko.piece.head", "Casque", "Helmet");
        key("tooltip.piko.piece.chest", "Plastron", "Chestplate");
        key("tooltip.piko.piece.legs", "Jambières", "Leggings");
        key("tooltip.piko.piece.feet", "Bottes", "Boots");
        key("gui.piko.station.install", "OK", "OK");
        key("gui.piko.station.empty", "Pose une pièce d'armure Nova puis un module.", "Place a Nova armor piece, then a module.");
        key("gui.piko.station.need_armor", "Il faut une pièce d'armure Nova", "Needs a Nova armor piece");
        key("gui.piko.station.need_module", "Pose un module", "Place a module");
        key("gui.piko.station.wrong_piece", "Ce module ne va pas sur cette pièce", "This module does not fit this piece");
        key("gui.piko.station.max_level", "Niveau maximum atteint", "Maximum level reached");
        key("gui.piko.modules.title", "Armure Nova — Modules", "Nova Armor — Modules");
        key("gui.piko.modules.not_worn", "Pièce non portée : équipe-la pour voir ses modules.", "Not worn: equip it to see its modules.");
        key("gui.piko.modules.hint", "Clique sur un module pour l'activer ou le couper", "Click a module to turn it on or off");
        key("gui.piko.modules.drag", "↻ Glisser pour tourner", "↻ Drag to rotate");
        key("gui.piko.modules.none", "Aucun module : installe-les à la Station de Modification.", "No modules yet: install them at the Modification Station.");
        key("gui.piko.modules.cost", "%s FE/t", "%s FE/t");
        key("gui.piko.modules.passive", "Passif", "Passive");
        key("key.categories.piko", "Piko", "Piko");
        key("key.piko.modules", "Modules de l'armure Nova", "Nova armor modules");
        key("key.piko.hud", "Afficher/masquer le HUD Nova", "Toggle Nova HUD");
        key("key.piko.scan", "Scanner de minerais", "Ore scanner");
        key("key.piko.wireless_terminal", "Ouvrir le terminal sans fil", "Open wireless terminal");
        key("message.piko.hud_on", "HUD Nova affiché", "Nova HUD shown");
        key("message.piko.hud_off", "HUD Nova masqué", "Nova HUD hidden");
        key("message.piko.scanner_missing", "Il faut un casque Nova avec le scanner actif", "Requires a Nova helmet with an active scanner");
        key("message.piko.not_enough_energy", "Énergie insuffisante", "Not enough energy");
        key("message.piko.abyssal_guard.worn_out", "La garde de l'abîme est éteinte : répare ou recharge ton armure", "The Abyssal Guard is off: repair or recharge your armor");
        key("message.piko.scan_none", "Aucun minerai à proximité", "No ores nearby");
        key("message.piko.scan_result", "%s minerais :", "%s ores:");
        key("subtitles.piko.nova_equip", "L'armure Nova s'active", "Nova armor powers up");
        key("subtitles.piko.module_install", "Module installé", "Module installed");
        key("subtitles.piko.module_toggle", "Module basculé", "Module toggled");
        key("subtitles.piko.ore_scan", "Scan de minerais", "Ore scan");
        key("subtitles.piko.machine_hum", "Une machine Piko travaille", "Piko machine working");
        key("subtitles.piko.generator_burn", "Le générateur crépite", "Generator burning");
        key("subtitles.piko.reactor_hum", "Le réacteur gronde", "Reactor humming");
        key("subtitles.piko.shield_hit", "Le bouclier absorbe un coup", "Shield absorbs a hit");

        // Stockage
        item(PikoItems.STORAGE_CONTROLLER, "Ordinateur central", "Storage Computer");
        item(PikoItems.DISK_DRIVE, "Lecteur de disques", "Disk Drive");
        item(PikoItems.TERMINAL, "Terminal", "Terminal");
        item(PikoItems.CRAFTING_TERMINAL, "Terminal de fabrication", "Crafting Terminal");
        item(PikoItems.DATA_CABLE, "Câble de données", "Data Cable");
        item(PikoItems.COPPER_ITEM_PIPE, "Tuyau d'objets en cuivre", "Copper Item Pipe");
        item(PikoItems.STEEL_ITEM_PIPE, "Tuyau d'objets en acier", "Steel Item Pipe");
        item(PikoItems.COSMIC_ITEM_PIPE, "Tuyau d'objets cosmique", "Cosmic Item Pipe");
        item(PikoItems.COPPER_FLUID_PIPE, "Tuyau de liquide en cuivre", "Copper Fluid Pipe");
        item(PikoItems.STEEL_FLUID_PIPE, "Tuyau de liquide en acier", "Steel Fluid Pipe");
        item(PikoItems.COSMIC_FLUID_PIPE, "Tuyau de liquide cosmique", "Cosmic Fluid Pipe");
        item(PikoItems.TANK, "Réservoir", "Tank");
        item(PikoItems.GAS_TANK, "Bonbonne", "Gas Canister");
        item(PikoItems.PUMP, "Pompe", "Pump");
        item(PikoItems.ELECTROLYZER, "Électrolyseur", "Electrolyzer");
        item(PikoItems.HYDROGEN_GENERATOR, "Générateur à hydrogène", "Hydrogen Generator");
        item(PikoItems.STEAM_TURBINE, "Turbine à vapeur", "Steam Turbine");
        item(PikoItems.CHEMICAL_INJECTOR, "Injecteur chimique", "Chemical Injector");
        item(PikoItems.NEBULA_DISSOLVER, "Dissolveur nébulaire", "Nebula Dissolver");
        item(PikoItems.THERMAL_PORT, "Port thermique du réacteur", "Reactor Thermal Port");
        item(PikoItems.COPPER_GAS_PIPE, "Tuyau à gaz en cuivre", "Copper Gas Pipe");
        item(PikoItems.STEEL_GAS_PIPE, "Tuyau à gaz en acier", "Steel Gas Pipe");
        item(PikoItems.COSMIC_GAS_PIPE, "Tuyau à gaz cosmique", "Cosmic Gas Pipe");
        key("fluid_type.piko.hydrogen", "Hydrogène", "Hydrogen");
        key("fluid_type.piko.oxygen", "Oxygène", "Oxygen");
        key("fluid_type.piko.steam", "Vapeur", "Steam");
        key("fluid_type.piko.nebula_gas", "Gaz nébulaire", "Nebula Gas");
        key("message.piko.pipe.mode", "Côté %s : %s", "%s side: %s");
        key("message.piko.pipe.mode.normal", "normal (livre)", "normal (delivers)");
        key("message.piko.pipe.mode.extract", "extraction (aspire)", "extract (pulls)");
        key("message.piko.pipe.mode.disabled", "coupé", "disabled");
        key("message.piko.side.north", "nord", "North");
        key("message.piko.side.south", "sud", "South");
        key("message.piko.side.east", "est", "East");
        key("message.piko.side.west", "ouest", "West");
        key("message.piko.side.up", "haut", "Top");
        key("message.piko.side.down", "bas", "Bottom");
        key("tooltip.piko.tank", "%s : %s / %s mB", "%s: %s / %s mB");
        key("tooltip.piko.tank.empty", "Vide (32 000 mB)", "Empty (32,000 mB)");
        key("tooltip.piko.pipe", "Clé : régler un côté (normal, extraction, coupé)", "Wrench: set a side (normal, extract, disabled)");
        item(PikoItems.IMPORTER, "Importeur", "Importer");
        item(PikoItems.EXPORTER, "Exportateur", "Exporter");
        item(PikoItems.INVENTORY_INTERFACE, "Interface d'inventaire", "Inventory Interface");
        key("gui.piko.interface.status.offline", "Réseau hors ligne", "Network offline");
        key("gui.piko.interface.status.offline.hint", "L'ordinateur central est éteint, sans énergie ou absent du réseau.",
                "The storage computer is off, unpowered or missing from the network.");
        key("gui.piko.interface.status.no_target", "Rien à relier", "Nothing to link");
        key("gui.piko.interface.status.no_target.hint", "Posez-la face contre un coffre, un tiroir ou un réservoir.",
                "Place it face against a chest, drawer or tank.");
        key("gui.piko.interface.status.same_network", "Refusée : bloc du réseau", "Refused: part of the network");
        key("gui.piko.interface.status.same_network.hint", "Ce bloc fait déjà partie du réseau : le relier ferait lire au réseau ses propres objets.",
                "This block is already part of the network: linking it would make the network read its own items.");
        key("gui.piko.interface.status.linked", "Reliée : %s", "Linked: %s");
        key("gui.piko.interface.priority.tooltip",
                "Priorité (Maj : de 10). Le réseau range d'abord dans la priorité la plus haute, et prend d'abord dans la plus basse.",
                "Priority (Shift: by 10). The network stores in the highest priority first, and takes from the lowest first.");
        key("gui.piko.interface.filter.tooltip",
                "Liste blanche : seuls ces objets passent. Liste noire : tout sauf eux. Un seau plein filtre son liquide.",
                "Whitelist: only these items pass. Blacklist: everything but them. A full bucket filters its fluid.");
        key("gui.piko.interface.partition", "Partitionner", "Partition");
        key("gui.piko.interface.partition.tooltip", "Le filtre devient la liste blanche de ce que l'inventaire contient.",
                "The filter becomes a whitelist of what the inventory holds.");
        key("gui.piko.interface.access.read_write", "Accès : lecture et écriture", "Access: read and write");
        key("gui.piko.interface.access.read_only", "Accès : lecture seule", "Access: read only");
        key("gui.piko.interface.access.write_only", "Accès : écriture seule", "Access: write only");
        key("gui.piko.interface.access.tooltip",
                "Lecture seule : le réseau prend mais ne range pas. Écriture seule : il range, mais ne montre ni ne prend rien.",
                "Read only: the network takes but never stores. Write only: it stores, but shows and takes nothing.");
        key("gui.piko.drive.priority.tooltip",
                "Priorité du lecteur (Maj : de 10). Le réseau range d'abord dans la priorité la plus haute, et prend d'abord dans la plus basse.",
                "Drive priority (Shift: by 10). The network stores in the highest priority first, and takes from the lowest first.");
        item(PikoItems.DISK_1K, "Disque de données 1k", "1k Data Disk");
        item(PikoItems.DISK_4K, "Disque de données 4k", "4k Data Disk");
        item(PikoItems.DISK_16K, "Disque de données 16k", "16k Data Disk");
        item(PikoItems.DISK_64K, "Disque de données 64k", "64k Data Disk");
        key("tooltip.piko.disk_items", "%s / %s objets", "%s / %s items");
        key("tooltip.piko.disk_types", "%s types", "%s types");
        item(PikoItems.BULK_DISK, "Disque massif", "Bulk Disk");
        item(PikoItems.EXPERIENCE_DISK_100K, "Disque d'expérience 100k", "100k Experience Disk");
        item(PikoItems.EXPERIENCE_DISK_1M, "Disque d'expérience 1M", "1M Experience Disk");
        item(PikoItems.EXPERIENCE_DISK_10M, "Disque d'expérience 10M", "10M Experience Disk");
        key("tooltip.piko.experience_disk", "%s / %s points", "%s / %s points");
        key("tooltip.piko.experience_disk.level", "Niveau %s", "Level %s");
        item(PikoItems.ENERGY_DISK_4M, "Disque d'énergie 4 MFE", "4 MFE Energy Disk");
        item(PikoItems.ENERGY_DISK_32M, "Disque d'énergie 32 MFE", "32 MFE Energy Disk");
        item(PikoItems.ENERGY_DISK_256M, "Disque d'énergie 256 MFE", "256 MFE Energy Disk");
        item(PikoItems.ENERGY_DISK_2048M, "Disque d'énergie 2 048 MFE", "2,048 MFE Energy Disk");
        key("tooltip.piko.energy_disk", "%s / %s FE", "%s / %s FE");
        item(PikoItems.ENERGY_ACCESS, "Accès d'énergie", "Energy Access");
        item(PikoItems.WIRELESS_CHARGER, "Chargeur sans fil", "Wireless Charger");
        item(PikoItems.CHEMICAL_DISK_64, "Disque chimique 64 B", "64 B Chemical Disk");
        item(PikoItems.CHEMICAL_DISK_256, "Disque chimique 256 B", "256 B Chemical Disk");
        item(PikoItems.CHEMICAL_DISK_1024, "Disque chimique 1 024 B", "1,024 B Chemical Disk");
        key("tooltip.piko.chemical_disk", "%s / %s mB, %s produits", "%s / %s mB, %s chemicals");
        key("tooltip.piko.chemical_disk.needs_mekanism", "Demande Mekanism", "Requires Mekanism");

        // Graines de Mystical Agriculture (compat/mystical) : il enregistre plantes, graines et essences sous son espace de noms
        mysticalCrop("stellarite", "Stellarite", "de Stellarite", "Stellarite");
        mysticalCrop("nebula", "Nébuleuse", "de Nébuleuse", "Nebula");
        mysticalCrop("orichalcum", "Orichalque", "d'orichalque", "Orichalcum");
        mysticalCrop("astralite", "Astralite", "d'astralite", "Astralite");
        mysticalCrop("stellar_steel", "Acier stellaire", "d'acier stellaire", "Stellar Steel");
        mysticalCrop("nebulite", "Nébulite", "de nébulite", "Nebulite");
        mysticalCrop("astralium", "Astralium", "d'astralium", "Astralium");
        mysticalCrop("celestium", "Célestium", "de célestium", "Celestium");
        mysticalCrop("celestial_shard", "Éclat céleste", "d'éclat céleste", "Celestial Shard");
        item(PikoItems.STELLAR_SEED_BASE, "Graine stellaire de fabrication", "Stellar Seed Base");
        key("item.piko.stellar_seed_base.desc", "Au centre de l'autel d'infusion, à la place de la graine de prospérité : graines d'astralium",
                "In the middle of the Infusion Altar, instead of the Prosperity Seed Base: Astralium Seeds");
        key("tooltip.piko.needs_mystical", "Demande Mystical Agriculture", "Requires Mystical Agriculture");
        key("tooltip.piko.mystical.essence", "%s\u00a0essences à l'établi → %s\u00a0×\u00a0%s", "%s\u00a0essences at a crafting table → %s\u00a0×\u00a0%s");
        key("jei.piko.info.stellar_seed_base", "Graine de base des graines d'astralium : au centre de l'autel d'infusion de Mystical Agriculture, à la place de la graine de prospérité, avec 4\u00a0lingots d'astralium et 4\u00a0essences de supremium autour. Elle se fait à l'établi : la graine de prospérité entre 2\u00a0lingots d'astralium et 2\u00a0noyaux stellaires.",
                "Seed base of Astralium Seeds: in the middle of Mystical Agriculture's Infusion Altar, instead of the Prosperity Seed Base, with 4\u00a0astralium ingots and 4\u00a0supremium essences around it. Crafted at a crafting table: the Prosperity Seed Base between 2\u00a0astralium ingots and 2\u00a0stellar cores.");
        key("jei.piko.info.mystical_seeds", "Graine de Piko, palier\u00a0%s\u00a0de Mystical Agriculture. Elle pousse sur la terre labourée, mieux sur la terre d'essence de son palier, et donne 1\u00a0essence (parfois 2) avec sa graine. %s\u00a0essences à l'établi donnent %s\u00a0×\u00a0%s.",
                "Piko seed, Mystical Agriculture tier\u00a0%s. It grows on farmland, better on its tier's essence farmland, and gives 1\u00a0essence (sometimes 2) with its seed. %s\u00a0essences at a crafting table give %s\u00a0×\u00a0%s.");
        key("jei.piko.info.mystical_seeds.stellar", "Graine de Piko, palier\u00a0%s\u00a0de Mystical Agriculture. Elle se fait à l'autel d'infusion autour de la graine stellaire de fabrication. Elle pousse sur la terre labourée, mieux sur la terre d'essence de son palier, et donne 1\u00a0essence (parfois 2) avec sa graine. %s\u00a0essences à l'établi donnent %s\u00a0×\u00a0%s.",
                "Piko seed, Mystical Agriculture tier\u00a0%s. It is made at the Infusion Altar around the Stellar Seed Base. It grows on farmland, better on its tier's essence farmland, and gives 1\u00a0essence (sometimes 2) with its seed. %s\u00a0essences at a crafting table give %s\u00a0×\u00a0%s.");
        key("tooltip.piko.mystical.stellar_seeds", "Graine de base : graine stellaire de fabrication", "Seed base: Stellar Seed Base");
        key("tooltip.piko.bulk_disk.content", "%s × %s", "%s × %s");
        key("tooltip.piko.bulk_disk.none", "Aucun objet choisi : il n'accepte rien", "No item chosen: it accepts nothing");
        key("tooltip.piko.bulk_disk.changed", "Nouvel objet : %s. Videz-le d'abord", "New item: %s. Empty it first");
        key("tooltip.piko.bulk_disk.chosen", "Un seul objet, sans limite : %s", "One item, no limit: %s");
        key("tooltip.piko.bulk_disk.help", "Clic droit dans le vide pour choisir son objet", "Right-click in the air to choose its item");
        key("gui.piko.bulk_disk.help", "Cliquez la case avec un objet : le disque ne gardera que lui, sans limite.",
                "Click the slot with an item: the disk will keep only that one, with no limit.");
        key("gui.piko.bulk_disk.none", "Aucun objet choisi", "No item chosen");
        key("gui.piko.bulk_disk.chosen", "Objet : %s", "Item: %s");
        key("gui.piko.storage", "Stockage : %s / %s", "Storage: %s / %s");
        key("gui.piko.resource_storage", "%s : %s / %s", "%s: %s / %s");
        key("gui.piko.storage.short", "%s / %s", "%s / %s");
        key("gui.piko.storage.too_big", "Réseau trop grand : %s blocs au plus", "Network too large: %s blocks max");
        // deux reseaux joints par un cable ou un assembleur : l'ecran de chaque ordinateur central le dit
        key("gui.piko.storage.several_controllers", "Plusieurs ordinateurs centraux : n'en garde qu'un", "Several storage computers: keep only one");
        key("gui.piko.terminal.search", "Rechercher...", "Search...");
        // panneau d'experience et d'energie, a gauche du terminal
        key("gui.piko.terminal.xp", "Expérience", "Experience");
        key("gui.piko.terminal.xp.level", "Niveau %s", "Level %s");
        key("gui.piko.terminal.xp.points", "%s points", "%s points");
        key("gui.piko.terminal.xp.exact", "%s / %s points", "%s / %s points");
        key("gui.piko.terminal.xp.take_level", "+1 niveau", "+1 level");
        key("gui.piko.terminal.xp.take_level.tooltip", "Prend dans les disques ce qu'il vous manque pour le niveau suivant",
                "Takes from the disks what you need for the next level");
        key("gui.piko.terminal.xp.take_ten", "+10 niveaux", "+10 levels");
        key("gui.piko.terminal.xp.take_ten.tooltip", "Prend dans les disques de quoi monter de dix niveaux",
                "Takes from the disks enough for ten more levels");
        key("gui.piko.terminal.xp.take_all", "Tout prendre", "Take all");
        key("gui.piko.terminal.xp.take_all.tooltip", "Prend toute l'expérience des disques", "Takes all the experience in the disks");
        key("gui.piko.terminal.xp.deposit", "Tout déposer", "Deposit all");
        key("gui.piko.terminal.xp.deposit.tooltip", "Dépose tous vos niveaux dans les disques ; ce qui ne tient pas vous reste",
                "Stores all your levels in the disks; what does not fit stays with you");
        key("gui.piko.terminal.energy", "Énergie", "Energy");
        key("gui.piko.terminal.energy.exact", "%s / %s FE", "%s / %s FE");
        key("gui.piko.terminal.stock", "En stock : %s", "In stock: %s");
        key("gui.piko.terminal.offline", "Réseau hors ligne (ordinateur central sans énergie ?)", "Network offline (computer unpowered?)");
        // le voile d'un terminal sans fil ouvert sans son reseau (le terminal de fabrication sans fil s'ouvre quand meme)
        key("gui.piko.terminal.wireless.too_far", "Hors de portée", "Out of range");
        key("gui.piko.terminal.wireless.unlinked", "Terminal non relié", "Terminal not linked");
        key("gui.piko.terminal.wireless.empty", "Terminal déchargé", "Terminal empty");
        key("gui.piko.terminal.wireless.other_dimension", "Autre dimension", "Other dimension");
        key("gui.piko.terminal.wireless.unloaded", "Base non chargée", "Base not loaded");
        // sous le voile : d'ou se compte la portee (WirelessReach.detail)
        key("gui.piko.terminal.wireless.from_controller", "Ordinateur central à %s blocs (portée %s)", "Storage controller %s blocks away (range %s)");
        key("gui.piko.terminal.wireless.from_access_point", "Point d'accès le plus proche à %s blocs (portée %s)",
                "Nearest access point %s blocks away (range %s)");
        key("gui.piko.terminal.wireless.other_dimension.detail", "Il faut la carte de portée interdimensionnelle", "The interdimensional range card is needed");
        key("gui.piko.terminal.wireless.unloaded.detail", "L'ordinateur central doit rester chargé", "The storage controller must stay loaded");

        // Reacteur Stellaire
        item(PikoItems.REACTOR_CASING, "Carcasse du réacteur", "Reactor Casing");
        item(PikoItems.REACTOR_GLASS, "Vitre du réacteur", "Reactor Glass");
        item(PikoItems.REACTOR_CONTROLLER, "Contrôleur du Réacteur Stellaire", "Stellar Reactor Controller");
        item(PikoItems.REACTOR_PORT, "Port d'énergie du réacteur", "Reactor Energy Port");
        item(PikoItems.PLASMA_PORT, "Port à plasma du réacteur", "Reactor Plasma Port");
        item(PikoItems.DISTILLER, "Distillateur", "Distiller");
        item(PikoItems.FUSION_CELL, "Cellule de fusion", "Fusion Cell");
        item(PikoItems.DEUTERIUM_FUSION_CELL, "Cellule de fusion au deutérium", "Deuterium Fusion Cell");
        key("item.piko.deuterium_fusion_cell.desc", "Réacteur : deux fois plus longue, +50 % d'énergie et de vapeur", "Reactor: lasts twice as long, +50% energy and steam");
        key("gui.piko.reactor.formed", "Prêt", "Ready");
        key("gui.piko.reactor.incomplete", "Incomplet", "Incomplete");
        key("gui.piko.reactor.size", "%s×%s×%s", "%s×%s×%s");
        key("gui.piko.reactor.production", "Puissance", "Power");
        key("gui.piko.reactor.cell", "Cellule", "Per cell");
        key("gui.piko.reactor.at", "en %s %s %s", "at %s %s %s");
        key("gui.piko.reactor.problem.1", "Bloc manquant", "Missing block");
        key("gui.piko.reactor.problem.2", "Chambre encombrée", "Chamber not empty");
        key("gui.piko.reactor.problem.3", "Pas un cube", "Not a cube");
        key("gui.piko.reactor.problem.4", "Trop grand : 9 de côté au plus", "Too big: 9 wide at most");
        key("gui.piko.reactor.problem.5", "Pas d'air derrière le contrôleur", "No air behind the controller");
        key("gui.piko.reactor.problem.6", "Un autre contrôleur dirige", "Another controller leads");
        key("gui.piko.reactor.problem.7", "Zone non chargée", "Area not loaded");

        // Compat Create (cles en dur : ces blocs n'existent que si Create est installe)
        key("block.piko.kinetic_dynamo", "Dynamo cinétique", "Kinetic Dynamo");
        key("block.piko.electric_motor", "Moteur électrique", "Electric Motor");
        key("item.piko.incomplete_advanced_circuit", "Circuit avancé incomplet", "Incomplete Advanced Circuit");
        // Tutos Ponder : titres et bulles dans l'ordre des scenes (PonderTexts). Ponder lit ses textes par I18n.get, qui les passe a
        // String.format : le % des textes s'ecrit donc %% dans le fichier de langue
        PonderTexts.STORIES.forEach((scene, story) -> {
            key("piko.ponder." + scene + ".header", story.header().fr().replace("%", "%%"), story.header().en().replace("%", "%%"));
            for (int i = 0; i < story.lines().size(); i++) {
                key("piko.ponder." + scene + ".text_" + (i + 1), story.lines().get(i).fr().replace("%", "%%"),
                        story.lines().get(i).en().replace("%", "%%"));
            }
        });
        key("piko.ponder.tag.piko", PonderTexts.TAG.fr(), PonderTexts.TAG.en());
        key("piko.ponder.tag.piko.description", PonderTexts.TAG_DESCRIPTION.fr(), PonderTexts.TAG_DESCRIPTION.en());
        key("piko.ponder.kinetic_dynamo.header", "Produire des FE avec la Dynamo cinétique", "Generating FE with the Kinetic Dynamo");
        key("piko.ponder.kinetic_dynamo.text_1", "La Dynamo cinétique transforme la force de rotation en FE",
                "The Kinetic Dynamo turns rotational force into FE");
        key("piko.ponder.kinetic_dynamo.text_2", "L'énergie est envoyée dans les blocs voisins : batteries, câbles ou machines",
                "Energy is pushed into neighbouring blocks: batteries, cables or machines");
        key("piko.ponder.kinetic_dynamo.text_3", "Plus ça tourne vite, plus elle produit, mais plus elle demande de stress",
                "Faster rotation means more energy, but also more stress");
        key("piko.ponder.electric_motor.header", "Alimenter ses machines Create avec le Moteur électrique",
                "Powering contraptions with the Electric Motor");
        key("piko.ponder.electric_motor.text_1", "Le Moteur électrique consomme des FE pour créer une force de rotation",
                "The Electric Motor consumes FE to create rotational force");
        key("piko.ponder.electric_motor.text_2", "Il tourne à 128 tr/min tant qu'il reçoit de l'énergie",
                "It spins at 128 RPM as long as it receives energy");
        key("piko.ponder.electric_motor.text_3", "Sans énergie, il s'arrête", "Without energy, it stops");

        key("gui.piko.energy", "Énergie : %s / %s", "Energy: %s / %s");
        // faces d'une batterie (FaceMode, RelativeSide)
        key("tooltip.piko.battery.rate", "Débit : %s FE/t, en entrée comme en sortie", "Rate: %s FE/t, in and out");
        key("tooltip.piko.battery.faces", "Faces réglées : le réglage revient à la pose", "Configured faces: the settings come back when placed");
        key("gui.piko.face.input", "Entrée", "Input");
        key("gui.piko.face.output", "Sortie", "Output");
        key("gui.piko.face.both", "Entrée et sortie", "Input and output");
        key("gui.piko.face.off", "Désactivée", "Disabled");
        key("gui.piko.face.input.short", "E", "I");
        key("gui.piko.face.output.short", "S", "O");
        key("gui.piko.face.both.short", "ES", "IO");
        key("gui.piko.face.off.short", "–", "–");
        key("gui.piko.face.side.front", "Face avant", "Front face");
        key("gui.piko.face.side.back", "Face arrière", "Back face");
        key("gui.piko.face.side.left", "Face gauche", "Left face");
        key("gui.piko.face.side.right", "Face droite", "Right face");
        key("gui.piko.face.side.top", "Dessus", "Top");
        key("gui.piko.face.side.bottom", "Dessous", "Bottom");
        key("gui.piko.face.tooltip", "%s : %s", "%s: %s");
        key("gui.piko.face.hint", "Clic gauche : mode suivant ; clic droit : précédent", "Left click: next mode; right click: previous");
        key("gui.piko.stored_energy", "Énergie stockée : %s", "Stored energy: %s");
        key("gui.piko.lava", "Lave : %s / %s mB", "Lava: %s / %s mB");
        key("gui.piko.fluid", "%s : %s / %s mB", "%s: %s / %s mB");
        key("gui.piko.generation", "+%s FE/t", "+%s FE/t");
        key("gui.piko.seconds", "%s s", "%s s");
        key("gui.piko.speed_slot", "Amélioration de vitesse", "Speed upgrade");
        key("gui.piko.efficiency_slot", "Amélioration d'efficacité", "Efficiency upgrade");
        key("gui.piko.eject_slot", "Amélioration d'éjection", "Ejection upgrade");
        key("gui.piko.capacity_slot", "Amélioration de capacité", "Capacity upgrade");
        StellariaLang.add(this::key, this::item);
        PikoCatLang.add(this::key, this::item);
    }

    private void module(ModuleType type, String fr, String en, String descFr, String descEn) {
        key(type.translationKey(), fr, en);
        key(type.translationKey() + ".desc", descFr, descEn);
        add(PikoItems.module(type), french() ? "Module : " + fr : en + " Module");
    }

    /** Une graine de Mystical Agriculture pour une ressource de Piko : la culture, sa plante, sa graine et son essence. */
    private void mysticalCrop(String name, String frName, String frOf, String en) {
        PikoCrops.Crop crop = PikoCrops.byName(name);
        key("crop.piko." + name, frName, en);
        key("block.mysticalagriculture." + crop.blockPath(), "Plant " + frOf, en + " Crop");
        key("item.mysticalagriculture." + crop.seedsPath(), "Graines " + frOf, en + " Seeds");
        key("item.mysticalagriculture." + crop.essencePath(), "Essence " + frOf, en + " Essence");
    }
}

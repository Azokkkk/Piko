package fr.pikofarm.datagen;

import fr.piko.api.datagen.PikoLanguageProvider;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.ponder.FarmPonderTexts;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import net.minecraft.data.PackOutput;

/** Tous les textes de PikoFarm, en francais et en anglais. */
public final class FarmLang extends PikoLanguageProvider {
    public FarmLang(PackOutput output, String locale) {
        super(output, PikoFarm.MOD_ID, locale);
    }

    @Override
    protected void addTranslations() {
        key("itemGroup.pikofarm.main", "PikoFarm", "PikoFarm");
        dna();
        machines();
        research();
        spectrometer();
        synthesizer();
        jei();
        content();
    }

    private void content() {
        codexChapter(PikoFarm.id("laboratory"), "Le laboratoire", "The laboratory",
                "PikoFarm reproduit les matières : on lit leur ADN, puis on les fabrique à partir de matière brute. Seul, le laboratoire"
                        + " s'en tient au rang I ; le rang II s'ouvre par la recherche (chapitre « Rang II et séquenceur »)."
                        + "\nLe désintégrateur broie 8 pierres communes (pierre, deepslate, terre, gravier, netherrack…) en 1 matière brute."
                        + "\nLe spectromètre analyse des échantillons d'une matière (minerai, minerai brut, poudre, lingot) et en tire une"
                        + " fiole d'ADN. Sa qualité, de 0 à 100 %, fixe l'énergie de la synthèse ; une fiole parfaite donne parfois un"
                        + " objet de plus. Le module de précision l'améliore."
                        + "\nLe Serveur ADN range les fioles sur ses disques ADN. Sa barre de recherche trouve une signature par son nom,"
                        + " son identifiant ou « @mod » ; un clic sur une signature la rend en fiole."
                        + "\nL'ordinateur de recherche, avec son disque de recherche, débloque l'extraction d'ADN (le serveur partage ses"
                        + " disques au réseau), la synthèse de base (le synthétiseur lit l'ADN du réseau et y verse ce qu'il fait) et la"
                        + " recherche énergétique (modules à pleine force). Les machines lui versent leurs données de recherche."
                        + "\nLe synthétiseur copie une fiole posée, ou l'ADN choisi dans le réseau : matière brute et catalyseur de"
                        + " carbone (deux charbons pressés, 16 usages) donnent l'objet de la matière."
                        + "\nLa baie à modules se colle à une machine (une par machine) ; on y range jusqu'à 4 modules par son écran : vitesse,"
                        + " efficacité, condensateur, précision. Elle montre chaque module sur sa façade.",
                "PikoFarm reproduces materials: you read their DNA, then make them from raw matter. On its own the laboratory stays at"
                        + " rank I; rank II opens through research (chapter \"Rank II and the sequencer\")."
                        + "\nThe disintegrator grinds 8 common stones (stone, deepslate, dirt, gravel, netherrack…) into 1 raw matter."
                        + "\nThe spectrometer analyses samples of a material (ore, raw ore, dust, ingot) and turns them into a DNA vial. Its"
                        + " quality, from 0 to 100 %, sets the synthesis energy; a perfect vial sometimes gives one more item. The precision"
                        + " module improves it."
                        + "\nThe DNA Server stores vials on its DNA disks. Its search bar finds a signature by name, identifier or"
                        + " \"@mod\"; clicking a signature gives it back as a vial."
                        + "\nThe research computer, with its research disk, unlocks DNA extraction (the server shares its disks with the"
                        + " network), basic synthesis (the synthesizer reads DNA from the network and pushes what it makes into it) and"
                        + " energy research (modules at full strength). Machines send it their research data."
                        + "\nThe synthesizer copies an inserted vial, or the DNA picked from the network: raw matter and a carbon catalyst"
                        + " (two pressed coals, 16 uses) give the material's item."
                        + "\nThe module bay sticks to a machine (one per machine); its screen holds up to 4 modules: speed, efficiency,"
                        + " condenser, precision. Each module shows on its front.");
        key("advancements.pikofarm.first_dna.title", "Code source", "Source code");
        key("advancements.pikofarm.first_dna.description", "Analyse une matière au spectromètre et obtiens une fiole d'ADN",
                "Analyse a material in the spectrometer and get a DNA vial");
        key("advancements.pikofarm.dna_server.title", "Banque génétique", "Gene bank");
        key("advancements.pikofarm.dna_server.description", "Range une fiole d'ADN dans un Serveur ADN", "Store a DNA vial in a DNA Server");
        key("advancements.pikofarm.first_research.title", "Eurêka", "Eureka");
        key("advancements.pikofarm.first_research.description", "Termine une recherche à l'ordinateur de recherche",
                "Finish a research at the research computer");
        key("advancements.pikofarm.first_synthesis.title", "Copie conforme", "Perfect copy");
        key("advancements.pikofarm.first_synthesis.description", "Synthétise une matière au synthétiseur", "Synthesize a material");
        lotTwoChapters();
        key("advancements.pikofarm.rank_two.title", "Matière noble", "Noble matter");
        key("advancements.pikofarm.rank_two.description", "Termine la recherche Synthèse de la matière : le rang II s'ouvre",
                "Finish the Matter Synthesis research: rank II opens");
        key("advancements.pikofarm.first_sequencing.title", "Correcteur d'épreuves", "Proofreader");
        key("advancements.pikofarm.first_sequencing.description", "Améliore ou copie une fiole d'ADN au séquenceur",
                "Improve or copy a DNA vial in the sequencer");
        key("advancements.pikofarm.first_generated_catalyst.title", "Fait maison", "Home made");
        key("advancements.pikofarm.first_generated_catalyst.description", "Fabrique ou recharge un catalyseur au générateur de catalyseurs",
                "Make or refill a catalyst in the catalyst generator");
        key("advancements.pikofarm.first_recycling.title", "Rien ne se perd", "Nothing is lost");
        key("advancements.pikofarm.first_recycling.description", "Recycle un déchet au recycleur", "Recycle a waste in the recycler");
        key("advancements.pikofarm.network_synthesis.title", "Chaîne de copie", "Copy line");
        key("advancements.pikofarm.network_synthesis.description", "Laisse un synthétiseur relié verser sa production dans le réseau",
                "Let a linked synthesizer push its output into the network");
        lotThreeChapters();
        key("advancements.pikofarm.rank_three.title", "Saut quantique", "Quantum leap");
        key("advancements.pikofarm.rank_three.description", "Termine la Recherche quantique : le rang III s'ouvre",
                "Finish the Quantum Research: rank III opens");
        key("advancements.pikofarm.chamber_formed.title", "Sous cloche", "Under glass");
        key("advancements.pikofarm.chamber_formed.description", "Forme une chambre de fusion complète", "Form a complete fusion chamber");
        key("advancements.pikofarm.first_fusion.title", "Alliage génétique", "Genetic alloy");
        key("advancements.pikofarm.first_fusion.description", "Fusionne deux ADN dans la chambre de fusion", "Fuse two DNA in the fusion chamber");
        key("advancements.pikofarm.first_mutation.title", "Évolution forcée", "Forced evolution");
        key("advancements.pikofarm.first_mutation.description", "Réussis une mutation d'ADN", "Succeed at a DNA mutation");
        lotFourChapters();
        key("advancements.pikofarm.piko_technology.title", "Au-delà du quantique", "Beyond quantum");
        key("advancements.pikofarm.piko_technology.description", "Termine la recherche Technologie Piko : le rang IV s'ouvre",
                "Finish the Piko Technology research: rank IV opens");
        key("advancements.pikofarm.first_pikoium.title", "L'élément Piko", "The Piko element");
        key("advancements.pikofarm.first_pikoium.description", "Fabrique du Pikoium au fabricateur Piko", "Make Pikoium in the Piko fabricator");
        key("advancements.pikofarm.pikoium_reactor.title", "Quatre fois plus", "Four times over");
        key("advancements.pikofarm.pikoium_reactor.description", "Fais brûler une cellule de Pikoium dans le Réacteur Stellaire",
                "Burn a Pikoium cell in the Stellar Reactor");
        key("advancements.pikofarm.factory_formed.title", "Abondance", "Abundance");
        key("advancements.pikofarm.factory_formed.description", "Forme une usine universelle de matière", "Form a universal matter factory");
        farmMattersChapter();
        ponder();
    }

    /**
     * Les tutos 3D : titres et bulles dans l'ordre des scenes (FarmPonderTexts), et le tag de l'index Ponder. Ponder lit ses textes
     * par I18n.get, qui les passe a String.format : le % des textes s'ecrit donc %% dans le fichier de langue.
     */
    private void ponder() {
        FarmPonderTexts.STORIES.forEach((scene, story) -> {
            ponderKey("pikofarm.ponder." + scene + ".header", story.header());
            for (int i = 0; i < story.lines().size(); i++) {
                ponderKey("pikofarm.ponder." + scene + ".text_" + (i + 1), story.lines().get(i));
            }
        });
        ponderKey("pikofarm.ponder.tag.pikofarm", FarmPonderTexts.TAG);
        ponderKey("pikofarm.ponder.tag.pikofarm.description", FarmPonderTexts.TAG_DESCRIPTION);
    }

    private void ponderKey(String key, FarmPonderTexts.Line text) {
        key(key, text.fr().replace("%", "%%"), text.en().replace("%", "%%"));
    }

    /** Le chapitre « ce que copient les fermes », la regle, le tableau des rangs, la quantite par cycle et ce qui reste dehors. */
    private void farmMattersChapter() {
        codexChapter(PikoFarm.id("farm_matters"), "Ce que copient les fermes", "What the farms copy",
                "Tout ce que font Mystical Agriculture et Productive Bees sur le serveur se copie : PikoFarm lit leurs recettes au"
                        + " démarrage. Une graine ou une abeille ajoutée au serveur compte aussitôt."
                        + "\nMystical : chaque recette qui prend une essence de culture (sans inferium ni les essences suivantes). Le rang"
                        + " suit le palier de la graine :"
                        + "\n• palier 1 (inferium) : rang I, stabilité 95, 1 matière ;"
                        + "\n• palier 2 (prudentium) : rang I, stabilité 90, 2 matières ;"
                        + "\n• palier 3 (tertium) : rang II, stabilité 80, 4 matières ;"
                        + "\n• palier 4 (imperium) : rang II, stabilité 70, 4 matières ;"
                        + "\n• palier 5 (supremium) : rang III, stabilité 50, 8 matières, au catalyseur du Nether."
                        + "\nProductive Bees : ce que donnent la centrifugeuse et la ruche avancée. Ce que seules les abeilles font est du"
                        + " rang II, stabilité 75, 4 matières, 1 objet par cycle."
                        + "\nUne recette de Mystical qui donne plusieurs objets en donne autant par cycle, divisés par ses essences"
                        + " (16 bûches pour 3 essences : 5 par cycle), jusqu'à 16 ; un bloc que le désintégrateur défait en donne 4 au"
                        + " plus."
                        + "\nPour l'analyser, mets l'objet lui-même dans le spectromètre. Un rayon s'analyse comme ce que sa centrifugeuse"
                        + " donne le plus, hors cire."
                        + "\nNe se copient jamais : les essences, les graines, les rayons, les seaux, les outils et les armures, les objets"
                        + " des boss (sauf l'étoile du Nether). Les minerais et les alliages gardent leurs valeurs ; le célestium se"
                        + " copie au rang III, comme le crâne de wither squelette et l'étoile du Nether (24 matières, la matière de"
                        + " ses trois crânes).",
                "Everything Mystical Agriculture and Productive Bees make on the server can be copied: PikoFarm reads their recipes"
                        + " at startup. A seed or a bee added to the server counts at once."
                        + "\nMystical: every recipe that takes a crop essence (without inferium or the essences after it). The rank follows"
                        + " the seed's tier:"
                        + "\n• tier 1 (inferium): rank I, stability 95, 1 matter;"
                        + "\n• tier 2 (prudentium): rank I, stability 90, 2 matter;"
                        + "\n• tier 3 (tertium): rank II, stability 80, 4 matter;"
                        + "\n• tier 4 (imperium): rank II, stability 70, 4 matter;"
                        + "\n• tier 5 (supremium): rank III, stability 50, 8 matter, with the Nether catalyst."
                        + "\nProductive Bees: what the centrifuge and the advanced beehive give. What only bees make is rank II, stability"
                        + " 75, 4 matter, 1 item per cycle."
                        + "\nA Mystical recipe that gives several items gives that many per cycle, divided by its essences (16 logs for"
                        + " 3 essences: 5 per cycle), up to 16; a block the disintegrator breaks down gives 4 at most."
                        + "\nTo analyse it, put the item itself in the spectrometer. A honeycomb analyses as what its centrifuge gives"
                        + " most, apart from wax."
                        + "\nNever copied: essences, seeds, honeycombs, buckets, tools and armour, boss items (except the nether star). Ores and"
                        + " alloys keep their values; celestium is copied at rank III, like the wither skeleton skull and the nether"
                        + " star (24 matter, the matter of its three skulls).");
    }

    /** Les trois chapitres du Codex ; celui de l'usine donne le plan du cube de 5×5×5. */
    private void lotFourChapters() {
        codexChapter(PikoFarm.id("rank_four"), "Rang IV et fabricateur Piko", "Rank IV and the Piko fabricator",
                "La recherche Technologie Piko (après les trois recherches du laboratoire avancé, 20 000 données, une étoile du Nether"
                        + " et 16 yeux de l'Ender) ouvre le rang IV : cristal synthétique, nanocarbone, supraconducteur, alliage quantique"
                        + " et Pikoium. Ces matériaux ne s'analysent pas : leur ADN vient de mutations à la chambre de fusion (pistes :"
                        + " du charbon parfait sous une pression extrême ; trois gemmes ensemble ; du cuivre et du nanocarbone au grand"
                        + " froid ; l'astralite et le supraconducteur sous le feu des étoiles)."
                        + "\nSeul le fabricateur Piko les synthétise. Il se bâtit comme la chambre de fusion, en cube de 3×3×3, mais ses"
                        + " 20 cœurs doivent tous être stellaires. Posez une fiole de rang IV, sa matière brute et un catalyseur quantique :"
                        + " 20 s à 50 000 FE/t par produit. L'amorce : le catalyseur quantique se fait avec un lingot d'alliage quantique,"
                        + " aussi le premier alliage quantique se synthétise-t-il au catalyseur stellaire."
                        + "\nTrois fioles (alliage quantique, netherite, cristal synthétique) et un flacon de verre donnent l'ADN de Pikoium,"
                        + " à la qualité de la plus basse : 1 000 000 FE en une seconde. Le fabricateur garde toujours ses fioles modèles."
                        + " Il prend 400 000 FE de réserve par toute sa coque : un câble stellaire est conseillé."
                        + "\nDeux catalyseurs au générateur : cryogénique (4 matières, un seau de liquide de refroidissement de Piko, 2 glaces"
                        + " compactées) et quantique (4 matières, un lingot d'alliage quantique, un œil de l'Ender).",
                "The Piko Technology research (after the three advanced lab researches, 20,000 data, a nether star and 16 eyes of ender)"
                        + " opens rank IV: synthetic crystal, nanocarbon, superconductor, quantum alloy and Pikoium. These materials cannot"
                        + " be analysed: their DNA comes from mutations in the fusion chamber (leads: perfect coal under extreme pressure;"
                        + " three gems together; copper and nanocarbon in deep cold; astralite and superconductor under starfire)."
                        + "\nOnly the Piko fabricator synthesizes them. It is built like the fusion chamber, as a 3×3×3 cube, but its 20 cores"
                        + " must all be stellar. Insert a rank IV vial, its raw matter and a quantum catalyst: 20 s at 50,000 FE/t per product."
                        + " The bootstrap: the quantum catalyst is made with a quantum alloy ingot, so the first quantum alloy is synthesized"
                        + " with the stellar catalyst."
                        + "\nThree vials (quantum alloy, netherite, synthetic crystal) and a glass bottle give Pikoium DNA, at the lowest"
                        + " quality: 1,000,000 FE in one second. The fabricator always keeps its template vials. It takes a 400,000 FE"
                        + " reserve through its whole shell: a stellar cable is advised."
                        + "\nTwo catalysts from the generator: cryogenic (4 raw matter, a bucket of Piko's coolant, 2 packed ice) and quantum"
                        + " (4 raw matter, a quantum alloy ingot, an eye of ender).");
        codexChapter(PikoFarm.id("pikoium_reactor"), "Pikoium et réacteur", "Pikoium and the reactor",
                "Une cellule de fusion au deutérium entourée de 4 lingots de Pikoium donne une cellule de Pikoium. Dans le Réacteur"
                        + " Stellaire de Piko, elle produit ×4, pour la même vapeur et la même durée qu'une cellule de fusion."
                        + "\nMais elle rend le réacteur instable. Sa stabilité (de 0 à 100) va d'un point par seconde vers une cible,"
                        + " seulement pendant qu'une cellule de Pikoium brûle : plus le réacteur est grand et sa puissance haute, plus elle"
                        + " baisse (un 3×3×3 à 100 % sans stabilisateur vise 85, un 7×7×7 vise 25, un 9×9×9 vise 0 : il lui faut"
                        + " 4 stabilisateurs ou 2 refroidis pour rester au-dessus de 10). Le panneau d'instabilité de l'écran du réacteur"
                        + " montre la jauge et règle la puissance de 25 en"
                        + " 25 % ; la production suit la puissance."
                        + "\nSous 30, les joueurs à 32 blocs sont avertis. Sous 10, arrêt d'urgence : la cellule est perdue, le réacteur"
                        + " s'arrête 5 minutes et la stabilité repart de 50. Rien n'explose, rien n'est cassé."
                        + "\nLes stabilisateurs se posent dans la coque : le stabilisateur de réacteur (un boîtier de réacteur et un lingot de"
                        + " Pikoium) ajoute 4 à la cible ; le stabilisateur refroidi (le même et un seau) ajoute 8 tant que son réservoir de"
                        + " 4 000 mB a du liquide de refroidissement de Piko, qu'il boit à 10 mB par seconde pendant que la cellule brûle.",
                "A deuterium fusion cell surrounded by 4 Pikoium ingots makes a Pikoium cell. In Piko's Stellar Reactor it produces ×4,"
                        + " for the same steam and the same duration as a fusion cell."
                        + "\nBut it makes the reactor unstable. Its stability (0 to 100) moves one point per second towards a target, only"
                        + " while a Pikoium cell burns: the bigger the reactor and the higher its power, the lower it goes (a 3×3×3 at 100%"
                        + " without stabilizer aims at 85, a 7×7×7 at 25, a 9×9×9 at 0: it needs 4 stabilizers or 2 cooled ones to stay"
                        + " above 10). The instability panel on the reactor's screen shows the gauge and sets the power in steps of 25%;"
                        + " production follows the power."
                        + "\nBelow 30, players within 32 blocks are warned. Below 10, emergency stop: the cell is lost, the reactor stops for"
                        + " 5 minutes and stability starts again from 50. Nothing explodes, nothing breaks."
                        + "\nStabilizers go in the hull: the reactor stabilizer (a reactor casing and a Pikoium ingot) adds 4 to the target;"
                        + " the cooled stabilizer (the same and a bucket) adds 8 while its 4,000 mB tank holds Piko's coolant, which it drinks"
                        + " at 10 mB per second while the cell burns.");
        codexChapter(PikoFarm.id("universal_factory"), "Usine universelle", "Universal factory",
                "L'usine universelle de matière est un cube de 5×5×5 :"
                        + "\n• 44 cœurs stellaires aux 8 coins et aux arêtes ;"
                        + "\n• le contrôleur au centre d'une face, tourné vers l'extérieur ;"
                        + "\n• des boîtiers d'usine ou des vitres de confinement sur le reste des faces (54 places) ;"
                        + "\n• de l'air dedans (3×3×3)."
                        + "\nElle se relie au réseau de Piko par sa coque et demande la Technologie Piko. Ses 16 consignes tiennent chacune"
                        + " une fiole filtre, qui dit la ressource, et une quantité à garder dans le réseau, de 0 à 1 000 000 (clic ±1, Maj"
                        + " ±64, Ctrl ±1 000 ; 0 éteint). Tant que le réseau en a moins, la consigne produit 12 objets par minute en"
                        + " prenant dans le réseau la matière brute et un usage du catalyseur, puis y verse le produit. Il lui faut"
                        + " 100 000 FE/t, plus 5 000 par consigne qui produit, en réserve de 2 000 000 FE, par toute la coque."
                        + "\nLe témoin de chaque ligne : vert, elle produit ; gris, la quantité est atteinte ; rouge, il manque la matière,"
                        + " le catalyseur, l'énergie ou la place. Rien n'est pris tant qu'il manque quelque chose. Le rang IV est permis ;"
                        + " la fiole filtre n'est jamais consommée.",
                "The universal matter factory is a 5×5×5 cube:"
                        + "\n• 44 stellar cores on the 8 corners and the edges;"
                        + "\n• the controller in the middle of one face, facing out;"
                        + "\n• factory casings or containment glass on the rest of the faces (54 places);"
                        + "\n• air inside (3×3×3)."
                        + "\nIt joins the Piko network through its shell and needs Piko Technology. Its 16 orders each hold a filter vial, which"
                        + " names the resource, and an amount to keep in the network, from 0 to 1,000,000 (click ±1, Shift ±64, Ctrl ±1,000;"
                        + " 0 turns it off). While the network has less, the order makes 12 items a minute, taking raw matter and a catalyst"
                        + " use from the network, then pushes the product into it. It needs 100,000 FE/t, plus 5,000 per producing order, in"
                        + " a 2,000,000 FE reserve, through the whole shell."
                        + "\nEach row's lamp: green, it is producing; grey, the amount is reached; red, matter, catalyst, energy or room is"
                        + " missing. Nothing is taken while something is missing. Rank IV is allowed; the filter vial is never consumed.");
    }

    /** Les trois chapitres du Codex ; celui de la chambre donne le plan du cube (le tuto 3D le montre aussi). */
    private void lotThreeChapters() {
        codexChapter(PikoFarm.id("fusion_chamber"), "Chambre de fusion", "Fusion chamber",
                "La chambre de fusion est un cube de 3×3×3 :"
                        + "\n• 20 cœurs de machine aux 8 coins et aux 12 arêtes ;"
                        + "\n• le contrôleur au centre d'une face, tourné vers l'extérieur ;"
                        + "\n• 5 vitres de confinement au centre des autres faces ;"
                        + "\n• de l'air au centre, où tournent les hélices d'ADN."
                        + "\nTant qu'une pièce manque, l'écran du contrôleur dit laquelle et où. Le cœur le plus faible fixe la puissance :"
                        + " cuivre 2 000 FE/t, acier 4 000, cosmique 8 000, stellaire 16 000. Toute la coque se branche : un clic droit"
                        + " ouvre le contrôleur, les câbles d'énergie et du réseau Piko s'y collent, une trémie au-dessus verse les flacons"
                        + " de verre et une trémie dessous prend les fioles produites."
                        + "\nLa recherche Matière avancée (après la Synthèse de la matière, 3 000 données, 4 obsidiennes) ouvre les fusions."
                        + " Posez deux fioles modèles et des flacons de verre : la chambre garde les modèles et remplit un flacon par cycle"
                        + " de l'ADN fusionné, à la qualité de la plus basse. Fer + charbon : acier ; cuivre + zinc : laiton ; cuivre +"
                        + " étain : bronze ; or + argent : électrum ; acier + stellarite : acier stellaire ; stellarite + nébuleuse :"
                        + " nébulite ; orichalque + astralite : astralium. Une fusion dont une matière manque à votre pack ne s'affiche pas.",
                "The fusion chamber is a 3×3×3 cube:"
                        + "\n• 20 machine cores on the 8 corners and 12 edges;"
                        + "\n• the controller in the middle of one face, facing out;"
                        + "\n• 5 containment glass blocks in the middle of the other faces;"
                        + "\n• air in the centre, where the DNA helices spin."
                        + "\nWhile a part is missing, the controller's screen says which one and where. The weakest core sets the power:"
                        + " copper 2,000 FE/t, steel 4,000, cosmic 8,000, stellar 16,000. The whole shell connects: right-clicking it opens"
                        + " the controller, energy and Piko network cables attach to it, a hopper on top feeds glass bottles and a hopper"
                        + " below takes the vials made."
                        + "\nThe Advanced Matter research (after Matter Synthesis, 3,000 data, 4 obsidian) opens fusions. Insert two template"
                        + " vials and glass bottles: the chamber keeps the templates and fills one bottle per cycle with the fused DNA, at"
                        + " the lowest quality. Iron + coal: steel; copper + zinc: brass; copper + tin: bronze; gold + silver: electrum;"
                        + " steel + stellarite: stellar steel; stellarite + nebula: nebulite; orichalcum + astralite: astralium. A fusion"
                        + " whose material is missing from your pack is not shown.");
        codexChapter(PikoFarm.id("mutations"), "Mutations", "Mutations",
                "La Recherche moléculaire (après la Synthèse de la matière, 5 000 données, 4 yeux d'araignée fermentés et 4 poudres"
                        + " de glowstone) ouvre les mutations, dans la même chambre. Une mutation transforme l'ADN des fioles modèles,"
                        + " sous conditions : une qualité, une puissance de cœurs, des modules dans une baie posée devant le contrôleur,"
                        + " un catalyseur. Elle réussit selon sa chance ; chaque module de stabilité de la baie réduit le risque (×0,6)."
                        + "\nUn raté prend le flacon et sort une matière instable dans la case des déchets : la chambre attend qu'on la"
                        + " vide. Les fioles modèles restent toujours."
                        + "\nLes mutations se découvrent en essayant : JEI les montre en « ??? ». La première réussite s'inscrit sur le disque"
                        + " de recherche du réseau et s'apprend aux joueurs à 16 blocs ; ouvrir la chambre apprend celles du disque."
                        + "\nPistes : un ADN de fer parfait sous une très forte puissance ; du carbone et une gemme sous pression…",
                "The Molecular Research (after Matter Synthesis, 5,000 data, 4 fermented spider eyes and 4 glowstone dust) opens"
                        + " mutations, in the same chamber. A mutation transforms the template vials' DNA, under conditions: a quality,"
                        + " a core power, modules in a bay placed in front of the controller, a catalyst. It succeeds by its chance;"
                        + " each stability module in the bay lowers the risk (×0.6)."
                        + "\nA failure takes the bottle and puts unstable matter in the waste slot: the chamber waits until it is emptied."
                        + " The template vials always stay."
                        + "\nMutations are discovered by trying: JEI shows them as « ??? ». The first success is written on the network's"
                        + " research disk and taught to players within 16 blocks; opening the chamber teaches the disk's ones."
                        + "\nLeads: a perfect iron DNA under very high power; carbon and a gem under pressure…");
        codexChapter(PikoFarm.id("rank_three"), "Rang III", "Rank III",
                "La Recherche quantique (après la Synthèse de la matière, 5 000 données, 8 perles de l'Ender et 4 poudres de blaze)"
                        + " ouvre le rang III au spectromètre et au synthétiseur reliés au réseau : perle de l'Ender, débris antiques,"
                        + " netherite, astralite, éclat céleste, astralium. Une analyse de rang III ne prend qu'un objet, mais le"
                        + " spectromètre demande un module quantique dans sa baie. Les matières du Nether veulent le catalyseur du Nether,"
                        + " celles de Stellaria le catalyseur stellaire."
                        + "\nLe module de rendement, au synthétiseur seulement, donne +1 ressource tous les 8 cycles pour deux fois"
                        + " l'énergie. Le fer renforcé, venu d'une mutation, donne +1 fer tous les 2 cycles.",
                "The Quantum Research (after Matter Synthesis, 5,000 data, 8 ender pearls and 4 blaze powder) opens rank III to the"
                        + " networked spectrometer and synthesizer: ender pearl, ancient debris, netherite, astralite, celestial shard,"
                        + " astralium. A rank III analysis takes a single item, but the spectrometer needs a quantum module in its bay."
                        + " Nether materials want the nether catalyst, Stellaria's the stellar catalyst."
                        + "\nThe yield module, synthesizer only, gives +1 resource every 8 cycles for twice the energy. Reinforced iron,"
                        + " from a mutation, gives +1 iron every 2 cycles.");
    }

    /** Les trois chapitres du Codex. */
    private void lotTwoChapters() {
        codexChapter(PikoFarm.id("tiers_modules"), "Paliers et modules", "Tiers and modules",
                "Les kits de palier de Piko (avancé, élite, ultime) se posent sur les machines de PikoFarm comme sur celles de Piko ; une"
                        + " bande de couleur le montre. Le désintégrateur et le synthétiseur font alors 3, 5 ou 7 traitements à la fois. Le"
                        + " générateur de catalyseurs et le recycleur vont 3, 5 ou 7 fois plus vite. Le spectromètre monte la plage de"
                        + " qualité de ses fioles : 40-65 %, 50-75 %, 60-85 %, 70-90 %. Le séquenceur purifie plus haut : 90 %, 95 %, 100 %,"
                        + " et +20 par passe au palier ultime."
                        + "\nTrois modules s'ajoutent dans la baie à modules :"
                        + "\nPression (2 au plus) : le synthétiseur en a besoin pour le diamant et l'émeraude ; un seul suffit."
                        + "\nStabilité (2 au plus) : -40 % de déchets au synthétiseur et de ratés au séquenceur, par module."
                        + "\nRedstone (1 au plus) : la machine marche avec un signal, s'arrête avec un signal, ou fait un cycle par"
                        + " impulsion. Clic droit en l'air avec le module pour changer de mode ; l'écran dit « Arrêtée par la redstone »."
                        + " Le signal se lit sur la machine et sur sa baie.",
                "Piko's tier kits (advanced, elite, ultimate) fit PikoFarm machines like Piko's own; a coloured band shows it. The"
                        + " disintegrator and the synthesizer then run 3, 5 or 7 processes at once. The catalyst generator and the recycler"
                        + " run 3, 5 or 7 times faster. The spectrometer raises the quality range of its vials: 40-65%, 50-75%, 60-85%,"
                        + " 70-90%. The sequencer purifies higher: 90%, 95%, 100%, and +20 per pass at the ultimate tier."
                        + "\nThree modules join the module bay:"
                        + "\nPressure (2 at most): the synthesizer needs it for diamond and emerald; one is enough."
                        + "\nStability (2 at most): -40% waste in the synthesizer and failures in the sequencer, per module."
                        + "\nRedstone (1 at most): the machine runs with a signal, stops with a signal, or does one cycle per pulse."
                        + " Right-click in the air with the module to change its mode; the screen says \"Stopped by redstone\". The signal"
                        + " is read on the machine and on its bay.");
        codexChapter(PikoFarm.id("rank_two"), "Rang II et séquenceur", "Rank II and the sequencer",
                "La recherche Synthèse de la matière (après la synthèse de base et la recherche énergétique, 1 500 données, 8 quartz et"
                        + " 8 éclats d'améthyste) ouvre le rang II au spectromètre et au synthétiseur reliés au réseau : quartz, diamant,"
                        + " émeraude, obsidienne… Une analyse de rang II prend 4 objets. Les gemmes demandent le catalyseur cristallin, le"
                        + " diamant et l'émeraude un module de pression. Seuls, hors réseau, ils restent au rang I."
                        + "\nLe séquenceur d'ADN améliore une fiole, en données de recherche payées au réseau au départ du cycle :"
                        + "\nPurification (100 données) : +10 de qualité, jusqu'au plafond du palier."
                        + "\nOptimisation (200 données) : la synthèse de cet ADN coûte 0,8 fois l'énergie. Une fois par ADN."
                        + "\nStabilisation (200 données) : +10 de stabilité à la synthèse, donc plus vite et moins de déchets. Une fois."
                        + "\nCopie : une fiole et un flacon de verre (50 données), ou un disque de recherche et un disque vierge (500 données)."
                        + "\nUn séquençage peut rater (10 %, moins avec la stabilité) : la fiole reste, les données sont perdues, un déchet"
                        + " d'ADN sort. La copie ne rate jamais. Le disque ADN garde la meilleure copie d'une matière."
                        + "\nAvec Productive Bees, les rayons configurables s'analysent comme la ressource de leur abeille, avec +10 de"
                        + " qualité : 8 rayons de fer donnent une fiole de fer.",
                "The Matter Synthesis research (after basic synthesis and energy research, 1,500 data, 8 quartz and 8 amethyst shards)"
                        + " opens rank II to the networked spectrometer and synthesizer: quartz, diamond, emerald, obsidian… A rank II analysis"
                        + " takes 4 items. Gems need the crystal catalyst, diamond and emerald a pressure module. On their own, off the"
                        + " network, they stay at rank I."
                        + "\nThe DNA sequencer improves a vial, with research data paid to the network when the cycle starts:"
                        + "\nPurify (100 data): +10 quality, up to the tier's cap."
                        + "\nOptimise (200 data): synthesising this DNA costs 0.8 times the energy. Once per DNA."
                        + "\nStabilise (200 data): +10 stability in synthesis, so faster and with less waste. Once."
                        + "\nCopy: a vial and a glass bottle (50 data), or a research disk and a blank one (500 data)."
                        + "\nA sequencing can fail (10%, less with stability): the vial stays, the data is lost, DNA waste comes out. Copying"
                        + " never fails. The DNA disk keeps the best copy of each material."
                        + "\nWith Productive Bees, configurable combs are analysed as their bee's resource, with +10 quality: 8 iron combs"
                        + " give an iron vial.");
        codexChapter(PikoFarm.id("catalysts_recycling"), "Catalyseurs et recyclage", "Catalysts and recycling",
                "Le générateur de catalyseurs fait le catalyseur de carbone (2 matières brutes, 1 poudre de carbone) et le catalyseur"
                        + " cristallin (4 matières, 2 quartz, 2 éclats d'améthyste). Il recharge aussi un catalyseur usé : 1 matière et 1"
                        + " poudre de carbone pour le carbone, 1 matière et 1 quartz pour le cristallin. Un catalyseur neuf n'y entre pas."
                        + "\nUne synthèse peut rater et rendre un déchet : le risque vaut (1 - qualité) × (1 - stabilité) × 2, 50 % au plus,"
                        + " et baisse de 40 % par module de stabilité. Une matière très instable (stabilité sous 40) rate en matière"
                        + " instable, qui ne s'empile pas."
                        + "\nLe recycleur refait de la matière brute avec 2 déchets de matière, un déchet de matière avec la matière"
                        + " instable, et 25 données de recherche avec un déchet d'ADN (relié à un réseau seulement).",
                "The catalyst generator makes the carbon catalyst (2 raw matter, 1 carbon dust) and the crystal catalyst (4 raw matter, 2"
                        + " quartz, 2 amethyst shards). It also refills a used catalyst: 1 raw matter and 1 carbon dust for carbon, 1 raw"
                        + " matter and 1 quartz for crystal. A fresh catalyst does not go in."
                        + "\nA synthesis can fail and give waste: the risk is (1 - quality) × (1 - stability) × 2, 50% at most, and drops"
                        + " by 40% per stability module. A very unstable material (stability under 40) fails into unstable matter, which"
                        + " does not stack."
                        + "\nThe recycler turns 2 matter waste back into raw matter, unstable matter into matter waste, and DNA waste into 25"
                        + " research data (on a network only).");
    }

    private void research() {
        block(FarmBlocks.DNA_SERVER, "Serveur ADN", "DNA Server");
        key("gui.pikofarm.dna_server.import", "Import", "Import");
        key("gui.pikofarm.dna_server.locked", "Non partagé : recherche d'extraction d'ADN ou énergie manquante",
                "Not shared: DNA extraction research or power missing");
        key("gui.pikofarm.dna_server.empty", "Aucune signature : posez un disque ADN", "No signatures: insert a DNA disk");
        // court : la ligne d'etat garde a droite le nombre de signatures ; l'infobulle dit le reste
        key("gui.pikofarm.dna_server.not_shared", "Non partagé", "Not shared");
        // la liste a icones et sa recherche (nom, identifiant, « @mod »)
        key("gui.pikofarm.dna_server.shared", "Partagé", "Shared");
        key("gui.pikofarm.dna_server.shared.tooltip", "Partagé avec le réseau : les synthétiseurs y lisent ces signatures",
                "Shared with the network: synthesizers read these signatures from it");
        key("gui.pikofarm.dna_server.search", "Rechercher...", "Search...");
        key("gui.pikofarm.dna_server.no_match", "Aucune signature ne correspond", "No signature matches");
        key("gui.pikofarm.dna_server.quality", "%s %%", "%s%%");
        key("gui.pikofarm.dna_server.count", "%s signatures", "%s signatures");
        key("gui.pikofarm.dna_server.count.one", "1 signature", "1 signature");
        key("gui.pikofarm.dna_server.count.filtered", "%s sur %s", "%s of %s");
        key("gui.pikofarm.research.launch", "Lancer", "Start");
        key("gui.pikofarm.research.data", "Données : %s", "Data: %s");
        key("gui.pikofarm.research.cost", "Coût : %s données", "Cost: %s data");
        key("gui.pikofarm.research.consumes", "Consomme : %s × %s", "Consumes: %s × %s");
        key("gui.pikofarm.research.deposit", "Dépôt rendu : %s × %s", "Returned deposit: %s × %s");
        key("gui.pikofarm.research.state.done", "Acquise", "Known");
        key("gui.pikofarm.research.state.running", "En cours", "Running");
        key("gui.pikofarm.research.state.available", "Disponible", "Available");
        key("gui.pikofarm.research.state.locked", "Verrouillée", "Locked");
        block(FarmBlocks.RESEARCH_COMPUTER, "Ordinateur de recherche", "Research Computer");
        item(FarmItems.RESEARCH_DISK, "Disque de recherche", "Research Disk");
        key("item.pikofarm.research_disk.nodes", "Recherches faites : %s", "Research done: %s");
        key("item.pikofarm.research_disk.discovered", "Matières découvertes : %s", "Materials discovered: %s");
        key("research.pikofarm.analysis", "Analyse", "Analysis");
        key("research.pikofarm.analysis.text", "Le spectromètre lit la matière. Toujours acquise.", "The spectrometer reads matter. Always known.");
        key("research.pikofarm.dna_extraction", "Extraction d'ADN", "DNA Extraction");
        key("research.pikofarm.dna_extraction.text", "Le Serveur ADN partage ses disques et le spectromètre range ses fioles dans le réseau.",
                "The DNA Server shares its disks and the spectrometer stores its vials in the network.");
        key("research.pikofarm.basic_synthesis", "Synthèse de base", "Basic Synthesis");
        key("research.pikofarm.basic_synthesis.text", "Le synthétiseur lit l'ADN du réseau et y verse ce qu'il produit.",
                "The synthesizer reads DNA from the network and pushes what it makes into it.");
        key("research.pikofarm.energy_research", "Recherche énergétique", "Energy Research");
        key("research.pikofarm.energy_research.text", "Les modules d'efficacité et de condensateur agissent pleinement.",
                "Efficiency and condenser modules work at full strength.");
        key("research.pikofarm.matter_synthesis", "Synthèse de la matière", "Matter Synthesis");
        key("research.pikofarm.matter_synthesis.text", "Le spectromètre et le synthétiseur du réseau passent au rang II : quartz, diamant, émeraude… "
                + "Les gemmes demandent le catalyseur cristallin, le diamant et l'émeraude un module de pression.",
                "The network's spectrometer and synthesizer move up to rank II: quartz, diamond, emerald… "
                + "Gems need the crystal catalyst, diamond and emerald a pressure module.");
        // le laboratoire avance
        key("research.pikofarm.advanced_matter", "Matière avancée", "Advanced Matter");
        key("research.pikofarm.advanced_matter.text", "La chambre de fusion du réseau fusionne des ADN en ADN d'alliage. Consomme 4 obsidiennes.",
                "The network's fusion chamber fuses DNA into alloy DNA. Consumes 4 obsidian.");
        key("research.pikofarm.quantum_research", "Recherche quantique", "Quantum Research");
        key("research.pikofarm.quantum_research.text", "Les machines du réseau passent au rang III : perle de l'Ender, netherite, astralite… "
                + "Le spectromètre y demande un module quantique. Consomme 8 perles de l'Ender et 4 poudres de blaze.",
                "The network's machines move up to rank III: ender pearl, netherite, astralite… The spectrometer needs a quantum module "
                + "for it. Consumes 8 ender pearls and 4 blaze powder.");
        key("research.pikofarm.molecular_research", "Recherche moléculaire", "Molecular Research");
        key("research.pikofarm.molecular_research.text", "La chambre de fusion du réseau tente des mutations d'ADN. Consomme 4 yeux d'araignée "
                + "fermentés et 4 poudres de glowstone.",
                "The network's fusion chamber attempts DNA mutations. Consumes 4 fermented spider eyes and 4 glowstone dust.");
        key("research.pikofarm.piko_technology", "Technologie Piko", "Piko Technology");
        key("research.pikofarm.piko_technology.text", "Le réseau passe au rang IV : le fabricateur Piko en tire les matériaux synthétiques et le "
                + "Pikoium, l'usine universelle garde les stocks du réseau. Demande les trois recherches du laboratoire avancé. Consomme une "
                + "étoile du Nether et 16 yeux de l'Ender.",
                "The network moves up to rank IV: the Piko fabricator makes synthetic materials and Pikoium from it, the universal factory "
                + "keeps the network's stocks. Needs the three advanced lab researches. Consumes a nether star and 16 eyes of ender.");
        key("research.pikofarm.refused.unknown", "Recherche inconnue", "Unknown research");
        key("research.pikofarm.refused.no_disk", "Posez un disque de recherche", "Insert a research disk");
        key("research.pikofarm.refused.busy", "Une recherche est déjà en cours", "A research is already running");
        key("research.pikofarm.refused.done", "Déjà acquise", "Already known");
        key("research.pikofarm.refused.elsewhere", "Un autre ordinateur du réseau mène déjà cette recherche",
                "Another computer on the network is already running this research");
        key("research.pikofarm.refused.parent", "Il faut d'abord : %s", "First requires: %s");
        key("research.pikofarm.refused.data", "Il faut %s données de recherche dans le réseau", "Requires %s research data in the network");
        key("research.pikofarm.refused.items", "Déposez les objets demandés", "Deposit the required items");
        key("research.pikofarm.refused.error", "La recherche n'a pas pu démarrer", "The research could not start");
    }

    private void spectrometer() {
        block(FarmBlocks.SPECTROMETER, "Spectromètre de matière", "Matter Spectrometer");
        key("gui.pikofarm.analysis.idle", "En attente d'échantillons", "Waiting for samples");
        key("gui.pikofarm.analysis.working", "Analyse en cours", "Analysing");
        // le refus tient dans le cadre de l'ecran ; son detail s'affiche quand on survole le cadre
        key("gui.pikofarm.analysis.rank", "Rang trop élevé", "Rank too high");
        key("gui.pikofarm.analysis.rank.detail", "Seul, le spectromètre n'analyse que le rang I. Le rang II (quartz, diamant, émeraude…) demande la recherche "
                + "Synthèse de la matière, sur son réseau ; le rang III (perle de l'Ender, netherite…), la Recherche quantique.",
                "On its own, the spectrometer only analyses rank I. Rank II (quartz, diamond, emerald…) needs the Matter Synthesis research "
                + "on its network; rank III (ender pearl, netherite…), Quantum Research.");
        key("gui.pikofarm.analysis.quantum", "Module quantique nécessaire", "Quantum module needed");
        key("gui.pikofarm.analysis.quantum.detail", "Le rang III ne s'analyse qu'avec un module quantique dans la baie reliée au spectromètre.",
                "Rank III is only analysed with a quantum module in the bay linked to the spectrometer.");
        key("gui.pikofarm.analysis.not_replicable", "Ne se copie pas", "Cannot be copied");
        key("gui.pikofarm.analysis.not_replicable.detail", "Cette matière n'est pas au catalogue de PikoFarm : elle ne se copie pas.",
                "This material is not in PikoFarm's catalogue: it cannot be replicated.");
        key("gui.pikofarm.analysis.output_full", "Sortie pleine", "Output full");
        key("gui.pikofarm.analysis.output_full.detail", "Retirez la fiole de la sortie (ou branchez un entonnoir) pour lancer l'analyse suivante.",
                "Take the vial out of the output (or attach a hopper) to start the next analysis.");
        key("gui.pikofarm.analysis.detected", "Matière détectée", "Matter detected");
        key("gui.pikofarm.analysis.compatible", "ADN compatible", "Compatible DNA");
    }

    private void synthesizer() {
        block(FarmBlocks.SYNTHESIZER, "Synthétiseur de matière", "Matter Synthesizer");
        item(FarmItems.CARBON_DUST, "Poudre de carbone", "Carbon Dust");
        item(FarmItems.CARBON_CATALYST, "Catalyseur de carbone", "Carbon Catalyst");
        item(FarmItems.CRYSTAL_CATALYST, "Catalyseur cristallin", "Crystal Catalyst");
        item(FarmItems.NETHER_CATALYST, "Catalyseur du Nether", "Nether Catalyst");
        item(FarmItems.STELLAR_CATALYST, "Catalyseur stellaire", "Stellar Catalyst");
        item(FarmItems.MATTER_WASTE, "Déchet de matière", "Matter Waste");
        item(FarmItems.DNA_WASTE, "Déchet d'ADN", "DNA Waste");
        item(FarmItems.UNSTABLE_MATTER, "Matière instable", "Unstable Matter");
        key("gui.pikofarm.synthesis.idle", "En attente", "Idle");
        key("gui.pikofarm.synthesis.working", "Synthèse en cours", "Synthesizing");
        key("gui.pikofarm.synthesis.no_dna", "Posez une fiole ou choisissez un ADN du réseau", "Insert a vial or pick a DNA from the network");
        key("gui.pikofarm.synthesis.unknown", "Cette matière n'existe pas dans ce monde", "This material does not exist in this world");
        key("gui.pikofarm.synthesis.rank", "Rang trop élevé : le rang II demande la Synthèse de la matière, le rang III la Recherche quantique, sur le réseau",
                "Rank too high: rank II needs Matter Synthesis, rank III Quantum Research, on the network");
        key("gui.pikofarm.synthesis.module", "Module de pression nécessaire", "Pressure module needed");
        key("gui.pikofarm.synthesis.fabricator", "Rang IV : seul le fabricateur Piko le synthétise", "Rank IV: only the Piko fabricator synthesizes it");
        key("gui.pikofarm.synthesis.waste", "Déchets : %s %%", "Waste: %s%%");
        key("gui.pikofarm.synthesis.no_matter", "Il manque de la matière brute", "Raw matter missing");
        key("gui.pikofarm.synthesis.no_catalyst", "Il manque le catalyseur : %s", "Catalyst missing: %s");
        key("gui.pikofarm.synthesis.output_full", "Sortie pleine", "Output full");
        key("gui.pikofarm.synthesis.previous", "ADN précédent", "Previous DNA");
        key("gui.pikofarm.synthesis.next", "ADN suivant", "Next DNA");
        key("gui.pikofarm.synthesis.none", "Aucun ADN", "No DNA");
        // la bande du nom de la cible : d'ou vient l'ADN, et pourquoi les fleches dorment quand une fiole est posee
        key("gui.pikofarm.synthesis.source.vial", "Depuis la fiole posée", "From the vial in the slot");
        key("gui.pikofarm.synthesis.source.network", "ADN choisi dans le réseau", "DNA picked from the network");
        key("gui.pikofarm.synthesis.vial_first", "La fiole posée passe avant le réseau : retirez-la pour choisir",
                "The vial in the slot comes first: take it out to choose");
        key("gui.pikofarm.synthesis.matter", "Matière brute : %s / %s", "Raw matter: %s / %s");
        key("gui.pikofarm.synthesis.working_quality", "Synthèse en cours (qualité %s %%)", "Synthesizing (quality %s%%)");
        key("gui.pikofarm.tab.machine", "Machine", "Machine");
        key("gui.pikofarm.tab.modules", "Modules", "Modules");
        key("gui.pikofarm.modules.count", "Modules reliés : %s", "Linked modules: %s");
    }

    private void jei() {
        key("jei.pikofarm.analysis", "Analyse de matière", "Matter analysis");
        key("jei.pikofarm.synthesis", "Synthèse de matière", "Matter synthesis");
        key("jei.pikofarm.rank", "Rang %s", "Rank %s");
        key("jei.pikofarm.analysis.quality", "Qualité %s à %s %%", "Quality %s to %s %%");
        key("jei.pikofarm.synthesis.cost", "%s s · %s FE/t", "%s s · %s FE/t");
        key("jei.pikofarm.fusion", "Fusion d'ADN", "DNA fusion");
        key("jei.pikofarm.mutation", "Mutation d'ADN", "DNA mutation");
        key("jei.pikofarm.chamber.research", "Demande : %s", "Needs: %s");
        key("jei.pikofarm.mutation.chance", "%s %% de réussite", "%s%% success");
        key("jei.pikofarm.mutation.quality", "%s · qualité %s", "%s · quality %s");
        key("jei.pikofarm.mutation.unknown", "Mutation inconnue", "Unknown mutation");
        key("jei.pikofarm.mutation.hint", "Réussis-la pour la lire", "Succeed once to read it");
        key("jei.pikofarm.fabrication", "Fabricateur Piko", "Piko fabricator");
        key("jei.pikofarm.info.piko_fabricator", "Le contrôleur du fabricateur Piko. Il se bâtit comme la chambre de fusion (cube de 3×3×3,"
                        + " contrôleur au centre d'une face, 5 vitres aux autres, de l'air au centre), mais ses 20 cœurs doivent être"
                        + " stellaires. Lui seul synthétise le rang IV, et il fait l'ADN de Pikoium. Demande la Technologie Piko.",
                "The Piko fabricator's controller. It is built like the fusion chamber (3×3×3 cube, controller in the middle of one face,"
                        + " 5 glass blocks on the others, air in the centre), but its 20 cores must be stellar. Only it synthesizes rank IV,"
                        + " and it makes Pikoium DNA. Needs Piko Technology.");
        key("jei.pikofarm.info.universal_factory", "Le contrôleur de l'usine universelle de matière, au centre d'une face d'un cube de"
                        + " 5×5×5 : 44 cœurs stellaires aux coins et aux arêtes, boîtiers d'usine ou vitres sur les faces, de l'air dedans."
                        + " Ses 16 consignes gardent chacune une quantité d'une ressource dans le réseau de Piko : 12 objets par minute et"
                        + " par consigne, 100 000 FE/t et 5 000 de plus par consigne qui produit. Le Codex donne le plan.",
                "The universal matter factory's controller, in the middle of one face of a 5×5×5 cube: 44 stellar cores on the corners and"
                        + " edges, factory casings or glass on the faces, air inside. Its 16 orders each keep an amount of a resource in the"
                        + " Piko network: 12 items a minute per order, 100,000 FE/t plus 5,000 per producing order. The Codex has the plan.");
        key("jei.pikofarm.info.universal_factory_casing", "Le boîtier de l'usine universelle : il couvre les faces du cube de 5×5×5,"
                        + " à côté des vitres de confinement. Comme toute la coque, il prend l'énergie et se relie au réseau.",
                "The universal factory's casing: it covers the faces of the 5×5×5 cube, next to containment glass. Like the whole shell,"
                        + " it takes energy and joins the network.");
        key("jei.pikofarm.info.reactor_stabilizer", "Un bloc de la coque du Réacteur Stellaire de Piko : avec une cellule de Pikoium,"
                        + " il ajoute 4 à la stabilité visée.",
                "A block of Piko's Stellar Reactor hull: with a Pikoium cell, it adds 4 to the target stability.");
        key("jei.pikofarm.info.cooled_reactor_stabilizer", "Un stabilisateur à réservoir de 4 000 mB, qui ne prend que le liquide de"
                        + " refroidissement de Piko : il ajoute 8 à la stabilité visée tant qu'il en a, et en boit 10 mB par seconde"
                        + " pendant qu'une cellule de Pikoium brûle. Vide, il ne compte plus.",
                "A stabilizer with a 4,000 mB tank that only takes Piko's coolant: it adds 8 to the target stability while it has some,"
                        + " and drinks 10 mB per second while a Pikoium cell burns. Empty, it no longer counts.");
        key("jei.pikofarm.info.cryogenic_catalyst", "Le catalyseur du supraconducteur. Le générateur de catalyseurs le tire de 4 matières,"
                        + " un seau de liquide de refroidissement de Piko (consommé) et 2 glaces compactées. Il s'use d'un point par"
                        + " usage (16 en tout). Usé, le générateur le recharge avec 1 matière brute et 1 glace compactée.",
                "The superconductor's catalyst. The catalyst generator makes it from 4 raw matter, a bucket of Piko's coolant (consumed)"
                        + " and 2 packed ice. It loses one point per use (16 in all). Once used, the generator refills it with 1 raw matter"
                        + " and 1 packed ice.");
        key("jei.pikofarm.info.quantum_catalyst", "Le catalyseur du rang IV au fabricateur Piko. Le générateur de catalyseurs le tire de"
                        + " 4 matières, un lingot d'alliage quantique et un œil de l'Ender. Il s'use d'un point par synthèse (16 en tout)."
                        + " Usé, le générateur le recharge avec 1 matière brute et 1 œil de l'Ender.",
                "The rank IV catalyst for the Piko fabricator. The catalyst generator makes it from 4 raw matter, a quantum alloy ingot"
                        + " and an eye of ender. It loses one point per synthesis (16 in all). Once used, the generator refills it with 1 raw"
                        + " matter and 1 eye of ender.");
        key("jei.pikofarm.info.pikoium_cell", "Le combustible du Réacteur Stellaire de Piko : production ×4, mais le réacteur devient"
                        + " instable. Le panneau d'instabilité de son écran règle la puissance ; les stabilisateurs de la coque le"
                        + " tiennent. Sous 10 de stabilité, la cellule est perdue et le réacteur s'arrête 5 minutes, sans dégât.",
                "Fuel for Piko's Stellar Reactor: ×4 production, but the reactor becomes unstable. The instability panel on its screen"
                        + " sets the power; hull stabilizers hold it. Below 10 stability, the cell is lost and the reactor stops for 5"
                        + " minutes, without damage.");
        key("jei.pikofarm.info.pikoium_ingot", "Le Pikoium : son ADN sort du fabricateur Piko (fioles d'alliage quantique, de netherite et"
                        + " de cristal synthétique, plus un flacon), puis le fabricateur en synthétise les lingots. Il fait la cellule de"
                        + " Pikoium, les stabilisateurs du réacteur et l'usine universelle.",
                "Pikoium: its DNA comes out of the Piko fabricator (quantum alloy, netherite and synthetic crystal vials, plus a bottle),"
                        + " then the fabricator synthesizes its ingots. It makes the Pikoium cell, the reactor stabilizers and the universal"
                        + " factory.");
        key("jei.pikofarm.info.rank_four_material", "Un matériau du rang IV : il ne s'analyse pas. Son ADN vient d'une mutation à la"
                        + " chambre de fusion, et seul le fabricateur Piko le synthétise, au catalyseur quantique (le premier alliage"
                        + " quantique : au catalyseur stellaire).",
                "A rank IV material: it cannot be analysed. Its DNA comes from a mutation in the fusion chamber, and only the Piko"
                        + " fabricator synthesizes it, with the quantum catalyst (the first quantum alloy: with the stellar catalyst).");
        key("jei.pikofarm.info.fusion_chamber", "Le contrôleur de la chambre de fusion. Posez-le au centre d'une face d'un cube de 3×3×3 :"
                        + " 20 cœurs de machine aux coins et aux arêtes, 5 vitres de confinement aux autres faces, de l'air au centre."
                        + " Il fusionne et fait muter l'ADN. Le Codex donne le plan.",
                "The fusion chamber's controller. Place it in the middle of one face of a 3×3×3 cube: 20 machine cores on the corners"
                        + " and edges, 5 containment glass blocks on the other faces, air in the centre. It fuses and mutates DNA. The"
                        + " Codex has the plan.");
        key("jei.pikofarm.info.containment_glass", "La vitre de la chambre de fusion et du fabricateur Piko : une au centre de chaque face"
                        + " libre du cube. On y voit tourner les hélices d'ADN. L'usine universelle en prend aussi sur ses faces.",
                "The glass of the fusion chamber and the Piko fabricator: one in the middle of each free face of the cube. You can watch"
                        + " the DNA helices spin through it. The universal factory takes some on its faces too.");
        key("jei.pikofarm.info.machine_core", "Les cœurs font la coque de la chambre de fusion, aux coins et aux arêtes. Le plus faible fixe"
                        + " la puissance : cuivre 2 000 FE/t, acier 4 000, cosmique 8 000, stellaire 16 000. Le fabricateur Piko (20) et"
                        + " l'usine universelle (44) ne prennent que des cœurs stellaires.",
                "Cores make the fusion chamber's shell, on the corners and edges. The weakest sets the power: copper 2,000 FE/t,"
                        + " steel 4,000, cosmic 8,000, stellar 16,000. The Piko fabricator (20) and the universal factory (44) only take"
                        + " stellar cores.");
        key("jei.pikofarm.info.quantum_module", "Dans la baie d'un spectromètre, il permet d'analyser les matières du rang III.",
                "In a spectrometer's bay, it lets rank III materials be analysed.");
        key("jei.pikofarm.info.yield_module", "Dans la baie d'un synthétiseur : +1 ressource tous les 8 cycles, pour deux fois l'énergie.",
                "In a synthesizer's bay: +1 resource every 8 cycles, for twice the energy.");
        key("jei.pikofarm.info.raw_matter", "La matière brute sort du désintégrateur, qui réduit la pierre commune 8 blocs à la fois. "
                + "Le synthétiseur la consomme pour copier une matière.",
                "Raw matter comes out of the disintegrator, which grinds common stone 8 blocks at a time. The synthesizer uses it to copy a material.");
        key("jei.pikofarm.info.carbon_catalyst", "Le catalyseur des matières des rangs I et II : la presse de Piko le tire de 2 charbons ou charbons de bois, "
                + "le générateur de catalyseurs de 2 matières brutes et 1 poudre de carbone. Il s'use d'un point par synthèse (16 en tout). "
                + "Usé, le générateur le recharge avec 1 matière brute et 1 poudre de carbone.",
                "The catalyst for rank I and II materials: Piko's press makes it from 2 coal or charcoal, the catalyst generator from 2 raw "
                + "matter and 1 carbon dust. It loses one point per synthesis (16 in all). Once used, the generator refills it with 1 raw "
                + "matter and 1 carbon dust.");
        key("jei.pikofarm.info.matter_waste", "Une synthèse ratée rend ce déchet au lieu de la ressource. Le risque baisse avec la qualité de l'ADN, "
                + "la stabilité de la matière et les modules de stabilité ; le recycleur en refait de la matière brute.",
                "A failed synthesis gives this waste instead of the resource. The risk drops with DNA quality, the material's stability "
                + "and stability modules; the recycler turns it back into raw matter.");
        key("jei.pikofarm.info.dna_waste", "Un séquençage raté rend ce déchet. Relié à un réseau, le recycleur en tire des données de recherche.",
                "A failed sequencing gives this waste. On a network, the recycler turns it into research data.");
        key("jei.pikofarm.info.unstable_matter", "Le raté d'une matière très instable (stabilité sous 40). Elle ne s'empile pas ; "
                + "le recycleur la ramène en déchet de matière.",
                "What a very unstable material (stability under 40) fails into. It does not stack; the recycler turns it back into matter waste.");
        key("jei.pikofarm.info.nether_catalyst", "Le catalyseur des matières du Nether : orichalque au rang II, perle de l'Ender, débris "
                + "antiques et netherite au rang III. Le générateur de catalyseurs le tire de 4 matières, 2 quartz et 1 crème de magma. Il "
                + "s'use d'un point par synthèse (16 en tout). Usé, le générateur le recharge avec 1 matière brute et 1 crème de magma.",
                "The catalyst for Nether materials: orichalcum at rank II, ender pearl, ancient debris and netherite at rank III. The "
                + "catalyst generator makes it from 4 raw matter, 2 quartz and 1 magma cream. It loses one point per synthesis (16 in all). "
                + "Once used, the generator refills it with 1 raw matter and 1 magma cream.");
        key("jei.pikofarm.info.stellar_catalyst", "Le catalyseur des ressources de Stellaria au rang III : astralite, éclat céleste, "
                + "astralium. Le générateur de catalyseurs le tire de 4 matières, 2 éclats d'astralite et 1 seau de plasma stellaire ; le "
                + "seau vide reste dans sa case. Il s'use d'un point par synthèse (16 en tout). Usé, le générateur le recharge avec 1 "
                + "matière brute et 1 éclat d'astralite.",
                "The catalyst for Stellaria resources at rank III: astralite, celestial shard, astralium. The catalyst generator makes it "
                + "from 4 raw matter, 2 astralite shards and 1 stellar plasma bucket; the empty bucket stays in its slot. It loses one "
                + "point per synthesis (16 in all). Once used, the generator refills it with 1 raw matter and 1 astralite shard.");
        key("jei.pikofarm.info.crystal_catalyst", "Le catalyseur des gemmes de rang II (quartz, diamant, émeraude). Le générateur de catalyseurs le tire "
                + "de 4 matières, 2 quartz et 2 éclats d'améthyste. Il s'use d'un point par synthèse (16 en tout). Usé, le générateur le "
                + "recharge avec 1 matière brute et 1 quartz.",
                "The catalyst for rank II gems (quartz, diamond, emerald). The catalyst generator makes it from 4 raw matter, 2 quartz "
                + "and 2 amethyst shards. It loses one point per synthesis (16 in all). Once used, the generator refills it with 1 raw "
                + "matter and 1 quartz.");
        key("jei.pikofarm.info.sequencer", "Le séquenceur améliore une fiole d'ADN : purification (+10 de qualité jusqu'au plafond du palier), "
                + "optimisation (énergie de synthèse ×0,8), stabilisation (+10 de stabilité) ; il copie aussi une fiole sur un flacon de verre ou "
                + "un disque de recherche sur un disque vierge. Il paie en données de recherche du réseau et demande la recherche Synthèse de "
                + "la matière. Un séquençage raté garde la fiole et rend un déchet d'ADN.",
                "The sequencer improves a DNA vial: purify (+10 quality up to the tier's cap), optimise (synthesis energy ×0.8), stabilise "
                + "(+10 stability); it also copies a vial onto a glass bottle or a research disk onto a blank one. It pays with research data "
                + "from the network and needs the Matter Synthesis research. A failed sequencing keeps the vial and gives DNA waste.");
    }

    private void machines() {
        block(FarmBlocks.DISINTEGRATOR, "Désintégrateur", "Disintegrator");
        item(FarmItems.RAW_MATTER, "Matière brute", "Raw Matter");
        key("recipe_kind.pikofarm.disintegrating", "Désintégration", "Disintegrating");
        // le generateur de catalyseurs et le recycleur
        block(FarmBlocks.CATALYST_GENERATOR, "Générateur de catalyseurs", "Catalyst Generator");
        block(FarmBlocks.RECYCLER, "Recycleur", "Recycler");
        key("recipe_kind.pikofarm.catalyst_generating", "Génération de catalyseurs", "Catalyst Generating");
        key("recipe_kind.pikofarm.recycling", "Recyclage", "Recycling");
        key("gui.pikofarm.recycling.network", "Réseau nécessaire", "Network needed");
        key("gui.pikofarm.recycling.network.detail", "Le déchet d'ADN devient 25 données de recherche, versées au réseau : reliez le recycleur "
                + "à un réseau de Piko qui a un ordinateur de recherche.", "DNA waste becomes 25 research data, sent to the network: connect the "
                + "recycler to a Piko network with a research computer.");
        key("gui.pikofarm.recycling.data_full", "Le réseau ne prend plus de données", "The network takes no more data");
        key("gui.pikofarm.recycling.data_full.detail", "Les données attendent dans le recycleur (100 au plus). Ajoutez un ordinateur de recherche "
                + "au réseau, ou dépensez ses données.", "The data waits in the recycler (100 at most). Add a research computer to the network, or "
                + "spend its data.");
        sequencer();
        modules();
        chamber();
    }

    /** Les coeurs de machine, la vitre de confinement, la chambre de fusion et les defauts de sa forme. */
    private void chamber() {
        block(FarmBlocks.COPPER_MACHINE_CORE, "Cœur de machine en cuivre", "Copper Machine Core");
        block(FarmBlocks.STEEL_MACHINE_CORE, "Cœur de machine d'acier", "Steel Machine Core");
        block(FarmBlocks.COSMIC_MACHINE_CORE, "Cœur de machine cosmique", "Cosmic Machine Core");
        block(FarmBlocks.STELLAR_MACHINE_CORE, "Cœur de machine stellaire", "Stellar Machine Core");
        block(FarmBlocks.CONTAINMENT_GLASS, "Vitre de confinement", "Containment Glass");
        block(FarmBlocks.FUSION_CHAMBER, "Chambre de fusion", "Fusion Chamber");
        key("gui.pikofarm.chamber.defect.core", "Cœur manquant en (%s, %s, %s)", "Missing core at (%s, %s, %s)");
        key("gui.pikofarm.chamber.defect.face", "Vitre manquante en (%s, %s, %s)", "Missing glass at (%s, %s, %s)");
        key("gui.pikofarm.chamber.defect.center", "Le centre doit rester vide : (%s, %s, %s)", "The center must stay empty: (%s, %s, %s)");
        key("gui.pikofarm.chamber.defect.controllers", "Deux contrôleurs : un de trop en (%s, %s, %s)", "Two controllers: one too many at (%s, %s, %s)");
        key("gui.pikofarm.chamber.defect.misplaced", "Contrôleur mal placé en (%s, %s, %s) : il va au centre d'une face",
                "Misplaced controller at (%s, %s, %s): it goes in the middle of a face");
        key("gui.pikofarm.chamber.defect.core_tier", "Cœur trop faible en (%s, %s, %s) : il faut des cœurs stellaires",
                "Core too weak at (%s, %s, %s): stellar cores needed");
        key("gui.pikofarm.chamber.defect.unloaded", "Zone non chargée en (%s, %s, %s)", "Unloaded area at (%s, %s, %s)");
        // ce que dit l'ecran de la chambre
        key("gui.pikofarm.chamber.idle", "Posez au moins deux fioles d'ADN modèles", "Insert at least two template DNA vials");
        key("gui.pikofarm.chamber.working", "Fusion en cours", "Fusing");
        key("gui.pikofarm.chamber.unformed", "Chambre incomplète", "Chamber incomplete");
        key("gui.pikofarm.chamber.no_recipe", "Aucune fusion ne correspond à ces fioles", "No fusion matches these vials");
        key("gui.pikofarm.chamber.quality", "Qualité trop basse pour cette fusion", "Quality too low for this fusion");
        key("gui.pikofarm.chamber.research", "La fusion demande la recherche Matière avancée sur le réseau",
                "Fusion needs the Advanced Matter research on the network");
        key("gui.pikofarm.chamber.power", "Puissance insuffisante : cœurs trop faibles", "Not enough power: cores too weak");
        key("gui.pikofarm.chamber.no_bottle", "Il manque un flacon de verre", "Glass bottle missing");
        key("gui.pikofarm.chamber.no_catalyst", "Il manque le catalyseur : %s", "Catalyst missing: %s");
        key("gui.pikofarm.chamber.output_full", "Sortie pleine", "Output full");
        key("gui.pikofarm.chamber.energy", "%s / %s FE/t", "%s / %s FE/t");
        // les mutations
        key("gui.pikofarm.chamber.module", "%s : %s/%s", "%s: %s/%s");
        key("gui.pikofarm.chamber.waste_full", "Case des déchets pleine", "Waste slot full");
        key("gui.pikofarm.chamber.research_mutation", "La mutation demande la Recherche moléculaire sur le réseau",
                "Mutation needs the Molecular Research on the network");
        key("gui.pikofarm.chamber.chance", "Mutation : %s %% de réussite", "Mutation: %s%% success");
        fabricator();
        factory();
    }

    /** L'usine universelle de matiere : sa forme, ses consignes. */
    private void factory() {
        block(FarmBlocks.UNIVERSAL_FACTORY, "Usine universelle de matière", "Universal Matter Factory");
        block(FarmBlocks.UNIVERSAL_FACTORY_CASING, "Boîtier d'usine universelle", "Universal Factory Casing");
        key("gui.pikofarm.factory.defect.face", "Boîtier d'usine ou vitre manquant en (%s, %s, %s)",
                "Missing factory casing or glass at (%s, %s, %s)");
        key("gui.pikofarm.factory.defect.inside", "Le dedans doit rester vide : (%s, %s, %s)", "The inside must stay empty: (%s, %s, %s)");
        key("gui.pikofarm.factory.idle", "Au repos", "Idle");
        key("gui.pikofarm.factory.working", "Au travail", "Working");
        key("gui.pikofarm.factory.unformed", "Usine incomplète", "Factory incomplete");
        key("gui.pikofarm.factory.no_network", "Pas de réseau", "No network");
        key("gui.pikofarm.factory.research", "Technologie Piko requise", "Piko Technology needed");
        key("gui.pikofarm.factory.no_energy", "Énergie insuffisante", "Not enough energy");
        key("gui.pikofarm.factory.order.off", "Consigne éteinte : posez une fiole et une quantité", "Order off: set a vial and an amount");
        key("gui.pikofarm.factory.order.producing", "Production en cours", "Producing");
        key("gui.pikofarm.factory.order.reached", "Consigne atteinte", "Target reached");
        key("gui.pikofarm.factory.order.no_matter", "Il manque de la matière brute dans le réseau", "Raw matter missing from the network");
        key("gui.pikofarm.factory.order.no_catalyst", "Il manque le catalyseur dans le réseau", "Catalyst missing from the network");
        key("gui.pikofarm.factory.order.no_energy", "Énergie insuffisante", "Not enough energy");
        key("gui.pikofarm.factory.order.network_full", "Le réseau est plein", "The network is full");
        key("gui.pikofarm.factory.order.unknown", "Ressource inconnue", "Unknown resource");
        key("gui.pikofarm.factory.order.waiting", "En attente du réseau ou de la recherche", "Waiting for the network or the research");
        key("gui.pikofarm.factory.order.count", "Dans le réseau : %s", "In the network: %s");
        key("gui.pikofarm.factory.order.target", "Consigne : %s", "Target: %s");
        key("gui.pikofarm.factory.order.help", "Clic : ±1 · Maj : ±64 · Ctrl : ±1 000", "Click: ±1 · Shift: ±64 · Ctrl: ±1,000");
    }

    /** Le fabricateur Piko : le rang IV et l'ADN de Pikoium. */
    private void fabricator() {
        block(FarmBlocks.PIKO_FABRICATOR, "Fabricateur Piko", "Piko Fabricator");
        key("gui.pikofarm.fabricator.idle", "Posez une fiole de rang IV, ou les trois fioles du Pikoium",
                "Insert a rank IV vial, or the three Pikoium vials");
        key("gui.pikofarm.fabricator.working", "Synthèse de rang IV en cours", "Rank IV synthesis running");
        key("gui.pikofarm.fabricator.working_pikoium", "Fabrication de l'ADN de Pikoium", "Making Pikoium DNA");
        key("gui.pikofarm.fabricator.unformed", "Fabricateur incomplet", "Fabricator incomplete");
        key("gui.pikofarm.fabricator.no_recipe", "Il faut une seule fiole de rang IV, ou alliage quantique + netherite + cristal synthétique",
                "Needs a single rank IV vial, or quantum alloy + netherite + synthetic crystal");
        key("gui.pikofarm.fabricator.research", "Le fabricateur demande la Technologie Piko sur le réseau",
                "The fabricator needs Piko Technology on the network");
        key("gui.pikofarm.fabricator.no_matter", "Il manque de la matière brute : %s demandées", "Raw matter missing: %s needed");
        key("gui.pikofarm.fabricator.no_catalyst", "Il manque le catalyseur : %s", "Catalyst missing: %s");
        key("gui.pikofarm.fabricator.no_bottle", "Il manque un flacon de verre", "Glass bottle missing");
        key("gui.pikofarm.fabricator.output_full", "Sortie pleine", "Output full");
        key("gui.pikofarm.fabricator.energy", "%s FE/t", "%s FE/t");
    }

    /** Le sequenceur d'ADN et les drapeaux qu'il met sur l'ADN. */
    private void sequencer() {
        block(FarmBlocks.SEQUENCER, "Séquenceur d'ADN", "DNA Sequencer");
        key("item.pikofarm.dna_vial.stabilised", "Stabilisé : +10 de stabilité à la synthèse", "Stabilised: +10 stability when synthesised");
        key("item.pikofarm.dna_vial.optimised", "Optimisé : énergie de synthèse ×0,8", "Optimised: synthesis energy ×0.8");
        key("resource.pikofarm.dna.stabilised", " · stabilisé", " · stabilised");
        key("resource.pikofarm.dna.optimised", " · optimisé", " · optimised");
        // l'ADN d'alliage sorti de la chambre de fusion ; les variantes ont leur propre nom
        key("item.pikofarm.dna_vial.fused", "Fusionné : stabilité pleine, sans la perte de l'alliage analysé",
                "Fused: full stability, without the analysed alloy loss");
        key("resource.pikofarm.dna.fused", " · fusionné", " · fused");
        key("resource.pikofarm.reinforced_iron", "Fer renforcé", "Reinforced Iron");
        key("resource.pikofarm.synthetic_diamond", "Diamant synthétique", "Synthetic Diamond");
        // le rang IV
        key("resource.pikofarm.synthetic_crystal", "Cristal synthétique", "Synthetic Crystal");
        key("resource.pikofarm.nanocarbon", "Nanocarbone", "Nanocarbon");
        key("resource.pikofarm.superconductor", "Supraconducteur", "Superconductor");
        key("resource.pikofarm.quantum_alloy", "Alliage quantique", "Quantum Alloy");
        key("resource.pikofarm.pikoium", "Pikoium", "Pikoium");
        item(FarmItems.SYNTHETIC_CRYSTAL, "Cristal synthétique", "Synthetic Crystal");
        item(FarmItems.NANOCARBON, "Nanocarbone", "Nanocarbon");
        item(FarmItems.SUPERCONDUCTOR_INGOT, "Lingot de supraconducteur", "Superconductor Ingot");
        item(FarmItems.QUANTUM_ALLOY_INGOT, "Lingot d'alliage quantique", "Quantum Alloy Ingot");
        item(FarmItems.PIKOIUM_INGOT, "Lingot de Pikoium", "Pikoium Ingot");
        item(FarmItems.QUANTUM_CATALYST, "Catalyseur quantique", "Quantum Catalyst");
        item(FarmItems.CRYOGENIC_CATALYST, "Catalyseur cryogénique", "Cryogenic Catalyst");
        // la cellule de Pikoium et l'instabilite du reacteur
        item(FarmItems.PIKOIUM_CELL, "Cellule de Pikoium", "Pikoium Cell");
        block(FarmBlocks.REACTOR_STABILIZER, "Stabilisateur de réacteur", "Reactor Stabilizer");
        block(FarmBlocks.COOLED_REACTOR_STABILIZER, "Stabilisateur de réacteur refroidi", "Cooled Reactor Stabilizer");
        key("gui.pikofarm.reactor.instability", "Instabilité", "Instability");
        key("gui.pikofarm.reactor.stability", "Stabilité : %s %%", "Stability: %s%%");
        key("gui.pikofarm.reactor.stability_unknown", "Stabilité : en attente", "Stability: waiting");
        key("gui.pikofarm.reactor.power", "Puissance", "Power");
        key("gui.pikofarm.reactor.power.down", "Baisser la puissance de 25 %%", "Lower power by 25%%");
        key("gui.pikofarm.reactor.power.up", "Monter la puissance de 25 %%", "Raise power by 25%%");
        key("gui.pikofarm.reactor.stability.tip.warning", "Sous 30 %% : un avertissement aux joueurs proches", "Below 30%%: a warning to nearby players");
        key("gui.pikofarm.reactor.stability.tip.emergency", "Sous 10 %% : arrêt d'urgence, la cellule est perdue", "Below 10%%: emergency stop, the cell is lost");
        key("gui.pikofarm.reactor.stability.tip.stabilizers", "Les stabilisateurs de la coque la font remonter", "Hull stabilizers raise it");
        key("message.pikofarm.stabilizer.coolant", "Liquide de refroidissement : %s / %s mB", "Coolant: %s / %s mB");
        key("message.pikofarm.reactor.warning", "Réacteur au Pikoium instable : stabilité %s %%", "Pikoium reactor unstable: stability %s%%");
        key("message.pikofarm.reactor.emergency", "Arrêt d'urgence du réacteur : la cellule de Pikoium est perdue, reprise dans 5 minutes",
                "Reactor emergency stop: the Pikoium cell is lost, restarting in 5 minutes");
        key("gui.pikofarm.tier.sequencer", "Palier %s : purification jusqu'à %s %%, +%s par passe", "%s tier: purifies up to %s%%, +%s per pass");
        key("gui.pikofarm.sequencer.price", "%s / %s données", "%s / %s data");
        key("gui.pikofarm.sequencer.price.detail", "L'opération coûte %s données ; le réseau en stocke %s.",
                "The operation costs %s data; the network stores %s.");
        key("gui.pikofarm.sequencer.operation.purify", "Purification", "Purify");
        key("gui.pikofarm.sequencer.operation.purify.detail", "+10 de qualité (+20 au palier ultime), jusqu'au plafond du palier : 90 %, "
                + "95 % au palier avancé, 100 % aux paliers élite et ultime. 100 données.", "+10 quality (+20 at the ultimate tier), up to the "
                + "tier's cap: 90%, 95% at the advanced tier, 100% at the elite and ultimate tiers. 100 data.");
        key("gui.pikofarm.sequencer.operation.optimise", "Optimisation", "Optimise");
        key("gui.pikofarm.sequencer.operation.optimise.detail", "L'ADN synthétise ensuite à 0,8 fois l'énergie. Une seule fois par ADN. "
                + "200 données.", "The DNA then synthesises at 0.8 times the energy. Once per DNA. 200 data.");
        key("gui.pikofarm.sequencer.operation.stabilise", "Stabilisation", "Stabilise");
        key("gui.pikofarm.sequencer.operation.stabilise.detail", "L'ADN synthétise ensuite avec 10 de stabilité de plus : plus vite, et moins "
                + "de déchets. Une seule fois par ADN. 200 données.", "The DNA then synthesises with 10 more stability: faster, with less waste. "
                + "Once per DNA. 200 data.");
        key("gui.pikofarm.sequencer.operation.copy", "Copie", "Copy");
        key("gui.pikofarm.sequencer.operation.copy.detail", "Une fiole et un flacon de verre donnent deux fioles (50 données) ; un disque de "
                + "recherche et un disque vierge, deux disques (500 données). L'original reste en entrée. La copie ne rate jamais.",
                "A vial and a glass bottle make two vials (50 data); a research disk and a blank disk, two disks (500 data). The original "
                + "stays in the input. Copying never fails.");
        key("gui.pikofarm.sequencer.network", "Réseau nécessaire", "Network needed");
        key("gui.pikofarm.sequencer.network.detail", "Le séquenceur prend ses données de recherche au réseau : reliez-le à un réseau de Piko "
                + "qui a un ordinateur de recherche.", "The sequencer takes its research data from the network: connect it to a Piko network "
                + "with a research computer.");
        key("gui.pikofarm.sequencer.research", "Recherche nécessaire", "Research needed");
        key("gui.pikofarm.sequencer.research.detail", "Il faut la recherche Synthèse de la matière sur un disque d'un ordinateur du réseau.",
                "A research computer on the network needs Matter Synthesis on its disk.");
        key("gui.pikofarm.sequencer.no_data", "Données insuffisantes", "Not enough data");
        key("gui.pikofarm.sequencer.no_data.detail", "L'opération prend toutes ses données au réseau au départ du cycle. Gagnez-en par "
                + "l'ordinateur de recherche ou en recyclant des déchets d'ADN.", "The operation takes all its data from the network when the "
                + "cycle starts. Earn more with the research computer or by recycling DNA waste.");
        key("gui.pikofarm.sequencer.no_effect", "Sans effet", "No effect");
        key("gui.pikofarm.sequencer.no_effect.detail", "Cette fiole est déjà au plafond du palier, ou déjà optimisée, ou déjà stabilisée. "
                + "Changez d'opération ou de fiole.", "This vial is already at the tier's cap, or already optimised, or already stabilised. "
                + "Change the operation or the vial.");
        key("gui.pikofarm.sequencer.no_medium", "Rien pour la copie", "Nothing to copy onto");
        key("gui.pikofarm.sequencer.no_medium.detail", "La copie d'une fiole demande un flacon de verre ; celle d'un disque de recherche, un "
                + "disque de recherche vierge. Posez-le dans la case sous l'original.", "Copying a vial needs a glass bottle; copying a "
                + "research disk, a blank research disk. Put it in the slot under the original.");
        key("gui.pikofarm.sequencer.output_full", "Sortie pleine", "Output full");
        key("gui.pikofarm.sequencer.output_full.detail", "Videz la sortie (une fiole ou un disque à la fois) et la case des déchets d'ADN.",
                "Empty the output (one vial or disk at a time) and the DNA waste slot.");
    }

    private void modules() {
        block(FarmBlocks.MODULE_BAY, "Baie à modules", "Module Bay");
        item(FarmItems.SPEED_MODULE, "Module de vitesse", "Speed Module");
        item(FarmItems.EFFICIENCY_MODULE, "Module d'efficacité", "Efficiency Module");
        item(FarmItems.CONDENSER_MODULE, "Module condensateur", "Condenser Module");
        item(FarmItems.PRECISION_MODULE, "Module de précision", "Precision Module");
        key("item.pikofarm.module.speed.effect", "Cycle ×1,5 plus rapide par module ; énergie ×1,6",
                "Cycle 1.5× faster per module; energy ×1.6");
        key("item.pikofarm.module.efficiency.effect", "Énergie ×0,85 par module (×0,925 sans la recherche énergétique)",
                "Energy ×0.85 per module (×0.925 without energy research)");
        key("item.pikofarm.module.condenser.effect", "Réserve d'énergie ×4 (×2,5 sans la recherche énergétique)",
                "Energy buffer ×4 (×2.5 without energy research)");
        key("item.pikofarm.module.precision.effect", "Spectromètre seulement : +5 de qualité d'ADN",
                "Spectrometer only: +5 DNA quality");
        key("item.pikofarm.module.hint", "Se range dans une baie à modules (%s au plus)", "Goes into a module bay (at most %s)");
        key("gui.pikofarm.module_bay.alone", "Seule", "Alone");
        key("gui.pikofarm.module_bay.alone_hint", "Collez-la à une machine de PikoFarm qui prend des modules : désintégrateur, spectromètre, "
                + "synthétiseur, séquenceur, générateur de catalyseurs ou recycleur (une baie par machine).", "Place it against a PikoFarm "
                + "machine that takes modules: disintegrator, spectrometer, synthesizer, sequencer, catalyst generator or recycler (one bay per "
                + "machine).");
        key("gui.pikofarm.module_bay.count", "%s/%s", "%s/%s");
        // le palier dans l'infobulle du titre de l'ecran et sur l'objet de la machine cassee
        key("gui.pikofarm.tier.batch", "Palier %s : %s traitements à la fois", "%s tier: %s operations at once");
        key("gui.pikofarm.tier.series", "Palier %s : cycle %s fois plus court", "%s tier: cycle %s times shorter");
        key("gui.pikofarm.tier.quality", "Palier %s : ADN de qualité %s à %s %%", "%s tier: DNA quality %s to %s%%");
        key("tooltip.pikofarm.tier", "Palier %s", "%s tier");
        key("gui.pikofarm.module_bay.precision_idle", "La précision ne sert qu'au spectromètre.", "Precision only works on the spectrometer.");
        key("gui.pikofarm.module_bay.speed", "Vitesse", "Speed");
        key("gui.pikofarm.module_bay.efficiency", "Efficacité", "Efficiency");
        key("gui.pikofarm.module_bay.condenser", "Condensateur", "Condenser");
        key("gui.pikofarm.module_bay.precision", "Précision", "Precision");
        // les modules
        item(FarmItems.PRESSURE_MODULE, "Module de pression", "Pressure Module");
        item(FarmItems.STABILITY_MODULE, "Module de stabilité", "Stability Module");
        item(FarmItems.REDSTONE_MODULE, "Module redstone", "Redstone Module");
        key("item.pikofarm.module.pressure.effect", "Synthétiseur : permet le diamant et l'émeraude (un module suffit). Chambre de fusion : demandé par certaines mutations",
                "Synthesizer: allows diamond and emerald (one module is enough). Fusion chamber: required by some mutations");
        key("item.pikofarm.module.stability.effect", "Synthétiseur, séquenceur et chambre de fusion : −40 % de déchets et de ratés par module",
                "Synthesizer, sequencer and fusion chamber: −40% waste and failures per module");
        key("item.pikofarm.module.redstone.effect", "Commande la machine par la redstone", "Controls the machine with redstone");
        key("item.pikofarm.module.redstone.mode", "Mode : %s", "Mode: %s");
        key("item.pikofarm.module.redstone.cycle", "Clic droit en l'air pour changer de mode", "Right-click in the air to change mode");
        key("item.pikofarm.module.redstone.set", "Module redstone : %s", "Redstone module: %s");
        key("item.pikofarm.module.redstone.run", "marche avec un signal", "runs with a signal");
        key("item.pikofarm.module.redstone.stop", "s'arrête avec un signal", "stops with a signal");
        key("item.pikofarm.module.redstone.pulse", "un cycle par impulsion", "one cycle per pulse");
        key("gui.pikofarm.module_bay.pressure", "Pression", "Pressure");
        key("gui.pikofarm.module_bay.stability", "Stabilité", "Stability");
        key("gui.pikofarm.module_bay.redstone", "Redstone", "Redstone");
        key("gui.pikofarm.module_bay.empty", "Aucun module", "No module");
        key("gui.pikofarm.module_bay.pressure_idle", "La pression ne sert qu'au synthétiseur et à la chambre de fusion.",
                "Pressure only works on the synthesizer and the fusion chamber.");
        key("gui.pikofarm.module_bay.stability_idle", "La stabilité ne sert qu'au synthétiseur, au séquenceur et à la chambre de fusion.",
                "Stability only works on the synthesizer, the sequencer and the fusion chamber.");
        key("gui.pikofarm.machine.halted", "Arrêtée par la redstone", "Stopped by redstone");
        // les modules
        item(FarmItems.QUANTUM_MODULE, "Module quantique", "Quantum Module");
        item(FarmItems.YIELD_MODULE, "Module de rendement", "Yield Module");
        key("item.pikofarm.module.quantum.effect", "Spectromètre seulement : analyse les ressources du rang III",
                "Spectrometer only: analyses rank III resources");
        key("item.pikofarm.module.yield.effect", "Synthétiseur seulement : +1 ressource tous les 8 cycles ; énergie ×2",
                "Synthesizer only: +1 resource every 8 cycles; energy ×2");
        key("gui.pikofarm.module_bay.quantum", "Quantique", "Quantum");
        key("gui.pikofarm.module_bay.yield", "Rendement", "Yield");
        key("gui.pikofarm.module_bay.quantum_idle", "Le module quantique ne sert qu'au spectromètre.", "The quantum module only works on the spectrometer.");
        key("gui.pikofarm.module_bay.yield_idle", "Le rendement ne sert qu'au synthétiseur.", "Yield only works on the synthesizer.");
    }

    private void dna() {
        item(FarmItems.DNA_VIAL, "Fiole d'ADN", "DNA Vial");
        key("item.pikofarm.dna_vial.info", "%s · qualité %s %% (%s)", "%s · quality %s %% (%s)");
        key("item.pikofarm.dna_vial.unknown", "Matière inconnue dans ce monde", "Material unknown in this world");
        item(FarmItems.DNA_DISK_64, "Disque ADN (64)", "DNA Disk (64)");
        item(FarmItems.DNA_DISK_256, "Disque ADN (256)", "DNA Disk (256)");
        item(FarmItems.DNA_DISK_1024, "Disque ADN (1 024)", "DNA Disk (1,024)");
        item(FarmItems.DNA_DISK_4096, "Disque ADN (4 096)", "DNA Disk (4,096)");
        key("item.pikofarm.dna_disk.used", "Signatures : %s / %s", "Signatures: %s / %s");
        key("item.pikofarm.dna_disk.more", "… et %s de plus", "… and %s more");
        key("quality.pikofarm.basic", "basique", "basic");
        key("quality.pikofarm.advanced", "avancée", "advanced");
        key("quality.pikofarm.perfect", "parfaite", "perfect");
        key("resource.pikofarm.dna", "ADN de %s (%s %%)", "%s DNA (%s %%)");
        key("resource.pikofarm.research_data", "Données de recherche", "Research data");
        key("resource_kind.pikofarm.dna", "ADN", "DNA");
        key("resource_kind.pikofarm.research_data", "Données de recherche", "Research data");
    }
}

package fr.pikofarm.ponder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Textes des tutos Ponder de PikoFarm, en francais et en anglais, dans l'ordre ou les scenes affichent leurs bulles. Repris du
 * Codex, avec les memes chiffres. Partage par les scenes (texte anglais par defaut) et par la generation des fichiers de langue.
 */
public final class FarmPonderTexts {
    public record Line(String fr, String en) {}

    public record Story(Line header, List<Line> lines) {}

    public static final Line TAG = new Line("PikoFarm", "PikoFarm");
    public static final Line TAG_DESCRIPTION = new Line("Analyser une matière, garder son ADN, puis la copier avec de la matière brute",
            "Analyse a material, keep its DNA, then copy it from raw matter");

    public static final Map<String, Story> STORIES = new LinkedHashMap<>();

    static {
        story("laboratoire", "Le laboratoire", "The laboratory",
                "Le désintégrateur broie 8 pierres communes (pierre, deepslate, terre, gravier, netherrack…) en 1 matière brute",
                "The Disintegrator grinds 8 common stones (stone, deepslate, dirt, gravel, netherrack…) into 1 raw matter",
                "Le spectromètre analyse des échantillons d'une matière (8 au rang I : minerai, minerai brut, poudre ou lingot) et en tire une fiole d'ADN",
                "The Matter Spectrometer analyses samples of a material (8 at rank I: ore, raw ore, dust or ingot) and draws a DNA vial from them",
                "La qualité de la fiole, de 0 à 100 %, fixe l'énergie de la synthèse ; une fiole parfaite donne parfois un objet de plus",
                "The vial's quality, from 0 to 100%, sets the synthesis energy; a perfect vial sometimes gives one extra item",
                "Le synthétiseur copie la fiole posée : matière brute et catalyseur de carbone donnent l'objet de la matière",
                "The Matter Synthesizer copies the vial you insert: raw matter and a carbon catalyst give the material's item",
                "La fiole n'est jamais consommée. Le catalyseur de carbone, fait de deux charbons pressés, sert 16 fois",
                "The vial is never used up. The carbon catalyst, made from two pressed coal, lasts 16 uses",
                "Les trois machines se branchent aux câbles d'énergie de Piko, comme ses propres machines",
                "All three machines plug into Piko's energy cables, like Piko's own machines");
        story("recherche", "La recherche", "Research",
                "Le Serveur ADN range les fioles sur les disques ADN de ses quatre baies ; un clic sur une signature la rend en fiole",
                "The DNA Server stores vials on the DNA disks in its four bays; clicking a signature gives the vial back",
                "Relié au réseau de Piko par un câble de données, il partage ses disques une fois l'extraction d'ADN recherchée",
                "Linked to Piko's network by a data cable, it shares its disks once DNA Extraction is researched",
                "L'ordinateur de recherche se branche au même réseau ; son disque de recherche garde ce que le réseau a découvert",
                "The Research Computer joins the same network; its research disk keeps what the network has discovered",
                "Les machines du laboratoire lui versent des données de recherche ; chaque recherche se paie en données et en objets",
                "The lab machines feed it research data; each research is paid in data and items",
                "L'arbre : extraction d'ADN, synthèse de base et recherche énergétique, puis les rangs II et III, et enfin la Technologie Piko",
                "The tree: DNA Extraction, Basic Synthesis and Energy Research, then ranks II and III, and finally Piko Technology",
                "La synthèse de base laisse le synthétiseur lire l'ADN du réseau et y verser ce qu'il fait",
                "Basic Synthesis lets the Synthesizer read DNA from the network and send what it makes back into it");
        story("modules", "Modules et paliers", "Modules and tiers",
                "La baie à modules se colle à une machine, dessus ou sur un flanc ; une seule baie par machine",
                "The Module Bay attaches to a machine, on top or on one side; one bay per machine",
                "Reliée, elle s'allume et fusionne avec la machine",
                "Once linked, it lights up and merges with the machine",
                "Son écran prend les modules : vitesse, efficacité, condensateur et précision (au plus 3, 3, 1 et 1)",
                "Its screen takes modules: speed, efficiency, condenser and precision (at most 3, 3, 1 and 1)",
                "Puis pression, stabilité et redstone ; le module quantique va au spectromètre, celui de rendement au synthétiseur",
                "Then pressure, stability and redstone; the quantum module goes on the Spectrometer, the yield module on the Synthesizer",
                "Chaque module se voit sur la façade de la baie",
                "Each module shows on the bay's front",
                "Les kits de palier de Piko se posent aussi : une bande de couleur les montre, et le synthétiseur fait 3, 5 ou 7 synthèses à la fois",
                "Piko's tier kits fit too: a colour band shows them, and the Synthesizer runs 3, 5 or 7 syntheses at once");
        story("industrie", "L'industrie", "Industry",
                "Le séquenceur d'ADN améliore une fiole contre des données du réseau : purification (+10 de qualité), optimisation, stabilisation",
                "The DNA Sequencer improves a vial for network research data: purification (+10 quality), optimisation, stabilisation",
                "Il copie aussi une fiole ou un disque de recherche. Un séquençage peut rater : la fiole reste, un déchet d'ADN sort",
                "It also copies a vial or a research disk. Sequencing can fail: the vial stays and DNA waste comes out",
                "Le générateur de catalyseurs fait les catalyseurs et recharge un catalyseur usé",
                "The Catalyst Generator makes catalysts and recharges a worn one",
                "Une synthèse peut rater en déchet de matière ; chaque module de stabilité baisse ce risque de 40 %",
                "A synthesis can fail into matter waste; each stability module lowers that risk by 40%",
                "Le recycleur refait 1 matière brute avec 2 déchets de matière, et 25 données de recherche avec un déchet d'ADN",
                "The Recycler turns 2 matter waste into 1 raw matter, and DNA waste into 25 research data",
                "La recherche Synthèse de la matière ouvre le rang II au réseau : quartz, diamant, émeraude, obsidienne…",
                "Matter Synthesis research opens rank II on the network: quartz, diamond, emerald, obsidian…");
        story("chambre_fusion", "La chambre de fusion", "The Fusion Chamber",
                "La chambre de fusion est un cube de 3×3×3 : 20 cœurs de machine aux 8 coins et aux 12 arêtes",
                "The Fusion Chamber is a 3×3×3 cube: 20 machine cores on the 8 corners and 12 edges",
                "Le contrôleur au centre d'une face, tourné vers l'extérieur ; des vitres de confinement au centre des 5 autres faces, de l'air au milieu",
                "The controller in the middle of one face, facing out; containment glass in the middle of the other 5 faces, air in the centre",
                "Le cœur le plus faible fixe la puissance : cuivre 2 000 FE/t, acier 4 000, cosmique 8 000, stellaire 16 000",
                "The weakest core sets the power: copper 2,000 FE/t, steel 4,000, cosmic 8,000, stellar 16,000",
                "Toute la coque se branche (énergie, réseau de Piko, trémies) et un clic droit sur une pièce ouvre le contrôleur",
                "The whole shell connects (energy, Piko's network, hoppers) and right-clicking any part opens the controller",
                "Fusion : deux fioles modèles et un flacon de verre donnent l'ADN d'un alliage (fer + charbon : acier), à la qualité de la plus basse",
                "Fusion: two template vials and a glass bottle give an alloy's DNA (iron + coal: steel), at the lower quality",
                "Mutation : avec des modules dans une baie devant le contrôleur, l'ADN peut changer, selon sa chance ; les mutations se découvrent en essayant",
                "Mutation: with modules in a bay in front of the controller, DNA can change, by chance; mutations are found by trying");
        story("fabricateur", "Le fabricateur Piko", "The Piko Fabricator",
                "Le fabricateur Piko se bâtit comme la chambre de fusion, mais ses 20 cœurs doivent tous être stellaires",
                "The Piko Fabricator is built like the Fusion Chamber, but all 20 cores must be stellar",
                "La recherche Technologie Piko l'ouvre, avec le rang IV : cristal synthétique, nanocarbone, supraconducteur, alliage quantique, Pikoium",
                "Piko Technology research opens it, with rank IV: synthetic crystal, nanocarbon, superconductor, quantum alloy, Pikoium",
                "Lui seul les synthétise : une fiole de rang IV, sa matière brute et un catalyseur quantique, 20 s à 50 000 FE/t par produit",
                "Only it can synthesize them: a rank IV vial, its raw matter and a quantum catalyst, 20 s at 50,000 FE/t per product",
                "Trois fioles (alliage quantique, netherite, cristal synthétique) et un flacon de verre donnent l'ADN de Pikoium : 1 000 000 FE en une seconde",
                "Three vials (quantum alloy, netherite, synthetic crystal) and a glass bottle give Pikoium DNA: 1,000,000 FE in one second",
                "Il garde toujours ses fioles modèles et prend 400 000 FE de réserve par toute sa coque : un câble stellaire est conseillé",
                "It always keeps its template vials and takes a 400,000 FE reserve through its whole shell: a stellar cable is advised");
        story("reacteur_pikoium", "Le Pikoium au réacteur", "Pikoium in the reactor",
                "Une cellule de fusion au deutérium entourée de 4 lingots de Pikoium donne une cellule de Pikoium",
                "A deuterium fusion cell surrounded by 4 Pikoium ingots makes a Pikoium cell",
                "Dans le Réacteur Stellaire de Piko, elle produit ×4, mais rend le réacteur instable",
                "In Piko's Stellar Reactor it produces ×4, but makes the reactor unstable",
                "Pendant qu'elle brûle, la stabilité va d'un point par seconde vers une cible : plus le réacteur est grand et puissant, plus elle baisse",
                "While it burns, stability moves one point per second towards a target: the bigger and more powerful the reactor, the lower it goes",
                "Le panneau d'instabilité de l'écran du réacteur montre la jauge et règle la puissance, de 25 à 100 %",
                "The instability panel on the reactor's screen shows the gauge and sets the power, from 25 to 100%",
                "Sous 30, un avertissement ; sous 10, arrêt d'urgence : la cellule est perdue et le réacteur s'arrête 5 minutes, sans dégât",
                "Below 30, a warning; below 10, emergency stop: the cell is lost and the reactor stops for 5 minutes, with no damage",
                "Le stabilisateur de réacteur, posé dans la coque, ajoute 4 à la cible",
                "The Reactor Stabilizer, placed in the hull, adds 4 to the target",
                "Le stabilisateur refroidi ajoute 8 tant qu'il a du liquide de refroidissement de Piko, bu à 10 mB par seconde",
                "The Cooled Reactor Stabilizer adds 8 while it holds Piko's coolant, drunk at 10 mB per second");
        story("usine", "L'usine universelle", "The Universal Factory",
                "L'usine universelle de matière est un cube de 5×5×5 : 44 cœurs stellaires aux coins et aux arêtes",
                "The Universal Matter Factory is a 5×5×5 cube: 44 stellar cores on the corners and edges",
                "Des boîtiers d'usine ou des vitres sur les faces, le contrôleur au centre d'une face, de l'air dedans",
                "Factory casings or glass on the faces, the controller in the middle of one face, air inside",
                "Elle se relie au réseau de Piko par sa coque et demande la Technologie Piko",
                "It links to Piko's network through its shell and needs Piko Technology",
                "Ses 16 consignes tiennent chacune une fiole filtre et une quantité à garder dans le réseau",
                "Its 16 orders each hold a filter vial and an amount to keep in the network",
                "Tant que le réseau en a moins, la consigne produit 12 objets par minute avec la matière brute et le catalyseur du réseau",
                "While the network has less, the order makes 12 items per minute from the network's raw matter and catalyst",
                "Il lui faut 100 000 FE/t, plus 5 000 par consigne qui produit ; le témoin de chaque ligne dit ce qui manque",
                "It needs 100,000 FE/t, plus 5,000 per producing order; each line's light tells what is missing");
    }

    private FarmPonderTexts() {}

    /** Le texte anglais de la bulle {@code n} (a partir de 1) de la scene. */
    public static String en(String scene, int n) {
        return STORIES.get(scene).lines().get(n - 1).en();
    }

    private static void story(String id, String headerFr, String headerEn, String... frEn) {
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < frEn.length; i += 2) {
            lines.add(new Line(frEn[i], frEn[i + 1]));
        }
        STORIES.put(id, new Story(new Line(headerFr, headerEn), List.copyOf(lines)));
    }
}

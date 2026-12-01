package fr.pikofarm.research;

import fr.pikofarm.registry.FarmItems;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * Les noeuds de recherche : ceux (R15, analyse → extraction d'ADN → synthese de base et recherche energetique), puis la
 * synthese de la matiere, qui ouvre le rang II aux machines du reseau, et le laboratoire avance, en
 * colonne 4 : la matiere avancee (les fusions), la recherche quantique (le rang III) et la recherche moleculaire (les mutations) ;
 * enfin la Technologie Piko, en colonne 5 : le rang IV, le fabricateur Piko et l'usine universelle.
 */
public final class ResearchTree {
    public static final String ANALYSIS = "analysis";
    public static final String DNA_EXTRACTION = "dna_extraction";
    public static final String BASIC_SYNTHESIS = "basic_synthesis";
    public static final String ENERGY_RESEARCH = "energy_research";
    public static final String MATTER_SYNTHESIS = "matter_synthesis";
    public static final String ADVANCED_MATTER = "advanced_matter";
    public static final String QUANTUM_RESEARCH = "quantum_research";
    public static final String MOLECULAR_RESEARCH = "molecular_research";
    public static final String PIKO_TECHNOLOGY = "piko_technology";

    private static List<ResearchNode> nodes;

    private ResearchTree() {}

    /** Les noeuds, dans l'ordre de l'ecran ; le numero d'un noeud est son bouton. Construits au premier usage (les objets d'abord). */
    public static List<ResearchNode> nodes() {
        if (nodes == null) {
            nodes = List.of(
                    new ResearchNode(ANALYSIS, 0, List.of(), false, List.of(), 0, 1),
                    new ResearchNode(DNA_EXTRACTION, 200, List.of(), false, List.of(ANALYSIS), 1, 1),
                    new ResearchNode(BASIC_SYNTHESIS, 600, List.of(new SizedIngredient(Ingredient.of(FarmItems.DNA_VIAL.get()), 1)), false,
                            List.of(DNA_EXTRACTION), 2, 0),
                    new ResearchNode(ENERGY_RESEARCH, 600, List.of(new SizedIngredient(Ingredient.of(Items.REDSTONE), 16)), true,
                            List.of(DNA_EXTRACTION), 2, 2),
                    new ResearchNode(MATTER_SYNTHESIS, 1_500, List.of(new SizedIngredient(Ingredient.of(Items.QUARTZ), 8),
                            new SizedIngredient(Ingredient.of(Items.AMETHYST_SHARD), 8)), true, List.of(BASIC_SYNTHESIS, ENERGY_RESEARCH), 3, 1),
                    // a la suite, pour garder les numeros des boutons
                    new ResearchNode(ADVANCED_MATTER, 3_000, List.of(new SizedIngredient(Ingredient.of(Items.OBSIDIAN), 4)), true,
                            List.of(MATTER_SYNTHESIS), 4, 0),
                    new ResearchNode(QUANTUM_RESEARCH, 5_000, List.of(new SizedIngredient(Ingredient.of(Items.ENDER_PEARL), 8),
                            new SizedIngredient(Ingredient.of(Items.BLAZE_POWDER), 4)), true, List.of(MATTER_SYNTHESIS), 4, 1),
                    new ResearchNode(MOLECULAR_RESEARCH, 5_000, List.of(new SizedIngredient(Ingredient.of(Items.FERMENTED_SPIDER_EYE), 4),
                            new SizedIngredient(Ingredient.of(Items.GLOWSTONE_DUST), 4)), true, List.of(MATTER_SYNTHESIS), 4, 2),
                    // la Technologie Piko, en colonne 5, enfant des trois noeuds du laboratoire avance
                    new ResearchNode(PIKO_TECHNOLOGY, 20_000, List.of(new SizedIngredient(Ingredient.of(Items.NETHER_STAR), 1),
                            new SizedIngredient(Ingredient.of(Items.ENDER_EYE), 16)), true,
                            List.of(ADVANCED_MATTER, QUANTUM_RESEARCH, MOLECULAR_RESEARCH), 5, 1));
        }
        return nodes;
    }

    public static Optional<ResearchNode> node(String id) {
        return nodes().stream().filter(n -> n.id().equals(id)).findFirst();
    }

    public static int index(String id) {
        List<ResearchNode> all = nodes();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }
}

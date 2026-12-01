package fr.pikofarm.research;

import java.util.List;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * Un noeud de l'arbre de recherche : ses donnees, les objets a deposer (consommes, ou gardes puis rendus), ses parents et sa place
 * dans l'arbre de l'ecran.
 */
public record ResearchNode(String id, int dataCost, List<SizedIngredient> items, boolean consumesItems, List<String> parents, int x,
                           int y) {
    public static final int TICKS = 600;
    public static final int ENERGY = 50;

    public ResearchNode {
        items = List.copyOf(items);
        parents = List.copyOf(parents);
    }

    public String titleKey() {
        return "research.pikofarm." + id;
    }

    public String textKey() {
        return "research.pikofarm." + id + ".text";
    }
}

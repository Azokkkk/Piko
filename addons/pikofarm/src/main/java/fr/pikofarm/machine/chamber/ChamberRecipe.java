package fr.pikofarm.machine.chamber;

import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.resource.ResourceCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;

/**
 * Ce que dit une recette de la chambre de fusion : les fioles modeles (jamais consommees), la ressource produite, le
 * catalyseur, l'energie par tick et la duree ; une mutation y ajoute sa chance, ses modules et une autre recherche. La chambre cherche
 * les fusions, puis les mutations. Une recette n'est active que si la definition de son resultat l'est (produit present dans le pack).
 */
public interface ChamberRecipe extends Recipe<ChamberInput> {
    List<DnaFusionRecipe.DnaInput> inputs();

    ResourceLocation result();

    Optional<ResourceLocation> catalyst();

    int energy();

    int ticks();

    /** La chance de reussir, de 0 a 1 : 1 pour une fusion, qui ne rate jamais. */
    double chance();

    /** Les modules qu'il faut dans les baies de la chambre, par type ; aucun pour une fusion. */
    Map<ModuleKind, Integer> modules();

    /** Le noeud de recherche que le reseau de la chambre doit connaitre. */
    String research();

    /** L'ADN que donnent ces fioles, a la qualite de la plus basse. */
    Dna resultDna(List<Dna> dna);

    /** Les fioles posees sont exactement celles de la recette, dans n'importe quel ordre, chacune a sa qualite minimale. */
    default boolean matches(List<Dna> dna) {
        return pairs(inputs(), dna, DnaFusionRecipe.DnaInput::accepts);
    }

    /** Les memes ressources que la recette, sans regarder la qualite : pour dire « qualite trop basse » plutot que « aucune recette ». */
    default boolean sameResources(List<Dna> dna) {
        return pairs(inputs(), dna, (input, d) -> input.resource().equals(d.resource()));
    }

    /** La definition du resultat est active : son produit existe dans le pack. */
    default boolean active() {
        return ResourceCatalog.get().definition(result()).isPresent();
    }

    @Override
    default boolean matches(ChamberInput input, Level level) {
        return active() && matches(input.dna());
    }

    @Override
    default ItemStack assemble(ChamberInput input, HolderLookup.Provider registries) {
        return DnaVialItem.of(resultDna(input.dna()));
    }

    @Override
    default boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    /** Chaque entree trouve sa fiole, chaque fiole son entree (au plus 3 : on essaie les ordres). */
    static <T> boolean pairs(List<T> wanted, List<Dna> given, BiPredicate<T, Dna> fits) {
        if (wanted.size() != given.size()) {
            return false;
        }
        return assign(wanted, new ArrayList<>(given), 0, fits);
    }

    private static <T> boolean assign(List<T> wanted, List<Dna> left, int at, BiPredicate<T, Dna> fits) {
        if (at == wanted.size()) {
            return true;
        }
        for (int i = 0; i < left.size(); i++) {
            Dna dna = left.get(i);
            if (fits.test(wanted.get(at), dna)) {
                left.remove(i);
                if (assign(wanted, left, at + 1, fits)) {
                    return true;
                }
                left.add(i, dna);
            }
        }
        return false;
    }
}

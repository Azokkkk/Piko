package fr.pikofarm.machine.chamber;

import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaVialItem;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** Ce que voit une recette de la chambre de fusion : les trois cases des fioles modeles, vides comprises. */
public record ChamberInput(List<ItemStack> vials) implements RecipeInput {
    public ChamberInput {
        vials = List.copyOf(vials);
    }

    @Override
    public ItemStack getItem(int index) {
        return index >= 0 && index < vials.size() ? vials.get(index) : ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return vials.size();
    }

    /** Les ADN des fioles posees, dans l'ordre des cases ; une case vide ou un objet sans ADN ne compte pas. */
    public List<Dna> dna() {
        return vials.stream().map(DnaVialItem::dna).flatMap(Optional::stream).toList();
    }
}

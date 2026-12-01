package fr.piko.storage;

import java.util.List;
import net.neoforged.neoforge.fluids.FluidStack;

/** Un stockage de liquides du reseau : un disque de liquides ou le reservoir que touche une interface d'inventaire. */
public interface FluidStore {
    /** Meme regle que {@link ItemStore#priority()}. */
    int priority();

    /** Meme regle que {@link ItemStore#preference} : {@link ItemStore#PREFERRED}, {@link ItemStore#ANY} ou {@link ItemStore#REFUSED}. */
    int preference(FluidStack stack);

    /** Range ce liquide ; renvoie les mB acceptes. */
    int insert(FluidStack stack, boolean simulate);

    /** Retire jusqu'a {@code amount} mB du liquide {@code template} ; renvoie les mB retires. */
    int extract(FluidStack template, int amount, boolean simulate);

    /** Ajoute ses liquides a {@code into} (ils seront regroupes par {@link NetworkStores}). */
    void addFluids(List<FluidStack> into);

    default long used() {
        return 0;
    }

    default long capacity() {
        return 0;
    }
}

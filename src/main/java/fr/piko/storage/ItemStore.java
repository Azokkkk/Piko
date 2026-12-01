package fr.piko.storage;

import fr.piko.api.storage.StackKey;
import java.util.Map;
import net.minecraft.world.item.ItemStack;

/**
 * Un stockage d'objets du reseau : un disque, un disque massif ou une interface d'inventaire. {@link NetworkStores} les range par
 * priorite, comme le {@code NetworkStorage} d'AE2.
 */
public interface ItemStore {
    /** Ne prend pas cet objet (filtre, lecture seule, disque massif d'un autre objet). */
    int REFUSED = -1;
    /** Le prend s'il a la place. */
    int ANY = 0;
    /** L'a deja, ou son filtre le nomme : passe avant les autres a priorite egale. */
    int PREFERRED = 1;
    /** Le disque massif de cet objet : passe avant tout le reste a priorite egale. */
    int DEDICATED = 2;

    /** De -99 a 99 : le reseau range d'abord dans la plus haute et prend d'abord dans la plus basse. */
    int priority();

    /** Le rang de ce stockage pour cet objet, a priorite egale : {@link #DEDICATED}, {@link #PREFERRED}, {@link #ANY} ou {@link #REFUSED}. */
    int preference(ItemStack stack);

    /** Range jusqu'a {@code amount} objets comme {@code stack} ; renvoie le nombre accepte. */
    int insert(ItemStack stack, int amount, boolean simulate);

    /** Retire jusqu'a {@code amount} objets identiques a {@code template} ; renvoie le nombre retire. */
    int extract(ItemStack template, int amount, boolean simulate);

    /** Ajoute son contenu, par type, a {@code into}. */
    void addCounts(Map<StackKey, Long> into);

    /** Ce qu'il compte dans la jauge du terminal : seuls les disques ordinaires y entrent (un disque massif n'a pas de limite). */
    default long used() {
        return 0;
    }

    default long capacity() {
        return 0;
    }
}

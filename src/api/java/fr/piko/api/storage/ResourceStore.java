package fr.piko.api.storage;

import java.util.Map;

/**
 * Un stockage de ressources d'addon d'un seul type, tenu par un bloc du reseau ({@link ResourceStorageHost}) : un disque ADN dans un Serveur
 * ADN. Le reseau le remplit par priorite decroissante. Le stockage decide de ce qu'il accepte (un disque ADN qui ne garde qu'une entree par
 * ressource) et sauvegarde lui-meme son contenu.
 *
 * @param <T> la valeur du type {@link #kind()}
 */
public interface ResourceStore<T> {
    ResourceKind<T> kind();

    /** Fait entrer jusqu'a {@code amount} de {@code value} ; rend ce qui est entre. Rien ne change si {@code simulate}. */
    long insert(T value, long amount, boolean simulate);

    /** Fait sortir jusqu'a {@code amount} de {@code value} ; rend ce qui est sorti. Rien ne change si {@code simulate}. */
    long extract(T value, long amount, boolean simulate);

    /** Le contenu, valeur par valeur ; une copie ou une vue que le reseau ne modifie pas. */
    Map<T, Long> contents();

    long used();

    long capacity();

    /** Les stockages de plus haute priorite sont remplis et vides les premiers ; 0 par defaut. */
    default int priority() {
        return 0;
    }
}

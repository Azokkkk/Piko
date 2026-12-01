package fr.piko.api.storage;

import java.util.function.Supplier;

/**
 * Un type de disque d'addon, entree du registre {@code piko:disk_type} : ce qu'un disque ({@link PikoDiskItem}) range dans le lecteur de
 * disques de Piko. Il range des ressources d'un type d'addon ({@link ResourceKind}) ; Piko garde le contenu dans les donnees du monde,
 * comme pour ses propres disques, ecrit avec le codec du type de ressource. Les disques de Piko n'y sont pas.
 *
 * @param <T> la valeur d'une ressource rangee
 */
public class DiskType<T> {
    private final Supplier<? extends ResourceKind<T>> kind;

    /** {@code kind} : le type de ressource rangee, souvent un {@code DeferredHolder} (lu a l'usage, apres l'enregistrement). */
    public DiskType(Supplier<? extends ResourceKind<T>> kind) {
        this.kind = kind;
    }

    public final ResourceKind<T> kind() {
        return kind.get();
    }

    /** Le disque accepte-t-il cette valeur ? Toutes par defaut. Appele a chaque insertion, cote serveur. */
    public boolean accepts(T value) {
        return true;
    }
}

package fr.piko.api.storage;

import net.minecraft.world.item.ItemStack;

/**
 * Pose sur l'{@code Item} d'un disque d'addon : le lecteur de disques de Piko l'accepte, et le reseau range dessus des ressources de son
 * {@link DiskType}, jusqu'a sa capacite. Le disque se voit dans le terminal, dans l'onglet de son type de ressource. Piko lui ajoute la
 * ligne d'usage dans son info-bulle et garde son contenu, comme pour ses propres disques (un identifiant dans l'objet, le contenu dans
 * les donnees du monde).
 */
public interface PikoDiskItem {
    /** Son type, enregistre dans {@code piko:disk_type} : un disque d'un type absent du registre n'est pas servi. */
    DiskType<?> diskType();

    /** Ce que ce disque peut tenir, en unites de son type de ressource ; 0 ou moins : rien. */
    long capacity(ItemStack stack);
}

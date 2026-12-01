package fr.piko.api.storage;

import java.util.Set;
import net.minecraft.resources.ResourceKey;

/**
 * Pose sur le bloc-entite d'un {@link NetworkBlock} : les roles qu'il tient dans le reseau de stockage. Lu a chaque calcul du graphe,
 * c'est-a-dire apres la pose ou la casse d'un bloc du reseau. Rendez toujours le meme ensemble : un role qui changerait ne compterait
 * qu'au prochain changement du reseau. Les roles de Piko ({@link PikoNetworkRoles}) ne comptent que sur les blocs-entites de Piko : un
 * addon enregistre les siens.
 */
public interface NetworkMember {
    /** Les roles de ce bloc ; un ensemble vide fait un simple membre, comme un cable. */
    Set<ResourceKey<NetworkRole>> networkRoles();
}

package fr.piko.api.storage;

import java.util.List;

/**
 * Pose sur le bloc-entite d'un bloc du reseau qui tient le role {@link PikoNetworkRoles#RESOURCE_STORAGE} : ses stockages de ressources
 * d'addon, lus a chaque usage du reseau (pas gardes). Un Serveur ADN rend un stockage par disque.
 */
public interface ResourceStorageHost {
    List<ResourceStore<?>> resourceStores();
}

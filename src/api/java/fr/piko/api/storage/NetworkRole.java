package fr.piko.api.storage;

/**
 * Un role d'un bloc du reseau de stockage : stockage, calcul, motifs, acces, ou le role qu'un addon ajoute (le Serveur ADN de
 * PikoFarmAddon). Une entree du registre {@code piko:network_role} n'est qu'une identite : le role est porte par le bloc-entite
 * ({@link NetworkMember}), et un addon retrouve ses blocs sur le reseau par {@link NetworkStorage#members}.
 * <p>
 * Le graphe ignore un role qu'aucun mod n'a enregistre : enregistrez-le par un {@code DeferredRegister} sur
 * {@link fr.piko.api.PikoRegistries#NETWORK_ROLE_KEY}.
 */
public final class NetworkRole {
    public NetworkRole() {}
}

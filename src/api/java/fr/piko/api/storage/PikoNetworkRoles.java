package fr.piko.api.storage;

import fr.piko.api.PikoApi;
import fr.piko.api.PikoRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * Les roles que Piko donne a ses blocs du reseau. Piko lit les blocs-entites de ces roles comme les siens : sur un bloc-entite d'addon,
 * le graphe les ignore. Un addon enregistre ses propres roles. Seul {@link #RESOURCE_STORAGE} est fait pour les blocs d'addon : il exige
 * un {@link ResourceStorageHost}.
 */
public final class PikoNetworkRoles {
    /** L'ordinateur central. */
    public static final ResourceKey<NetworkRole> CONTROLLER = key(PikoApi.id("controller"));
    /** Le lecteur de disques. */
    public static final ResourceKey<NetworkRole> DRIVE = key(PikoApi.id("drive"));
    /** Les unites de calcul de l'autocraft : processeurs et coeurs, dans l'ordre d'un parcours depuis l'ordinateur central. */
    public static final ResourceKey<NetworkRole> CRAFTING_CPU = key(PikoApi.id("crafting_cpu"));
    /** Les blocs qui portent des motifs : processeurs et fournisseurs. */
    public static final ResourceKey<NetworkRole> PATTERN_HOLDER = key(PikoApi.id("pattern_holder"));
    /** Les interfaces d'inventaire. */
    public static final ResourceKey<NetworkRole> INVENTORY_INTERFACE = key(PikoApi.id("inventory_interface"));
    /** Les points d'acces sans fil. */
    public static final ResourceKey<NetworkRole> ACCESS_POINT = key(PikoApi.id("access_point"));

    /** Les stockages de ressources d'addon ({@link ResourceStorageHost}) : le Serveur ADN de PikoFarmAddon. */
    public static final ResourceKey<NetworkRole> RESOURCE_STORAGE = key(PikoApi.id("resource_storage"));

    private PikoNetworkRoles() {}

    /** La cle d'un role dans {@code piko:network_role}. */
    public static ResourceKey<NetworkRole> key(ResourceLocation id) {
        return ResourceKey.create(PikoRegistries.NETWORK_ROLE_KEY, id);
    }
}

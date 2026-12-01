package fr.piko.api.storage;

/**
 * Marque les blocs qui font partie d'un reseau de stockage de Piko, relies par des cables de donnees. Un bloc d'addon qui l'implemente
 * rejoint le reseau ; son bloc-entite peut y tenir des roles ({@link NetworkMember}). Il doit appeler {@link PikoNetworks#onPlace} et
 * {@link PikoNetworks#onRemove} depuis ses {@code onPlace}/{@code onRemove}, sans quoi le reseau ne le voit qu'au prochain changement.
 */
public interface NetworkBlock {}

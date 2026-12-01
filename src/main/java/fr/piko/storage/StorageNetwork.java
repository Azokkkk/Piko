package fr.piko.storage;

import fr.piko.api.storage.NetworkStorage;
import fr.piko.storage.craft.CpuNames;
import fr.piko.storage.craft.CraftKey;
import fr.piko.storage.craft.CraftingCpu;
import fr.piko.storage.craft.PatternHolder;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Acces a un reseau de stockage Piko, avec l'autocraft : ce que {@link NetworkStorage} ouvre aux addons, plus les taches, les unites de
 * calcul et les motifs. Le terminal, l'importeur, l'exportateur et l'autocraft passent par cette interface.
 */
public interface StorageNetwork extends NetworkStorage {
    /** Range la pile dans les disques sans la proposer aux taches (restitution, fin de tache). */
    default ItemStack insertToStorage(ItemStack stack, boolean simulate) {
        return insert(stack, simulate);
    }

    /** Range le liquide dans les disques sans le proposer aux taches ; renvoie les mB acceptes. */
    default int insertFluidToStorage(net.neoforged.neoforge.fluids.FluidStack stack, boolean simulate) {
        return insertFluid(stack, simulate);
    }

    /**
     * Fait entrer jusqu'a {@code amount} mB du produit chimique de Mekanism {@code chemical} : les taches qui l'attendent se servent d'abord,
     * comme pour un objet, puis les disques chimiques ; renvoie ce qui est entre. Sans Mekanism, ou pour un produit radioactif, rien n'entre.
     */
    @Override
    default long insertChemical(net.minecraft.resources.ResourceLocation chemical, long amount, boolean simulate) {
        return insertChemicalToStorage(chemical, amount, simulate);
    }

    /** Range jusqu'a {@code amount} mB de {@code chemical} dans les disques chimiques seulement, sans le proposer aux taches. */
    default long insertChemicalToStorage(net.minecraft.resources.ResourceLocation chemical, long amount, boolean simulate) {
        return 0;
    }

    /** Les unites de calcul chargees du reseau. */
    default List<CraftingCpu> cpus() {
        return List.of();
    }

    /**
     * Les noms que les ecrans donnent a {@link #cpus()}, dans le meme ordre ({@link CpuNames}). Un reseau qui compte des unites que
     * {@link #cpus()} ne donne pas (leur chunk ne tourne pas) les numerote quand meme : le « Coeur numero k » d'un coeur ne change pas
     * quand le chunk d'un autre s'arrete.
     */
    default List<Component> cpuNames() {
        return CpuNames.names(cpus());
    }

    /** Les blocs du reseau qui portent des motifs et les executent. */
    default List<PatternHolder> patternHolders() {
        return List.of();
    }

    /**
     * Ce que les taches du reseau attendent encore des executants : la somme de leurs attendus, par cle (objets en nombre, liquides en
     * mB), sans entree a 0. Vide par defaut. Les fournisseurs de motifs ne tirent que ce qui figure ici.
     */
    default Map<CraftKey, Long> awaited() {
        return Map.of();
    }

    /** Ce que les processeurs de fabrication du reseau savent faire (resultats de leurs motifs). */
    default List<ItemStack> craftables() {
        return List.of();
    }

    /**
     * Les liquides que les motifs du reseau fabriquent (leur sortie principale), un par liquide, a 1 000 mB : ce que le terminal
     * propose dans son onglet liquides, a 0 quand le stock n'en a pas. Vide par defaut.
     */
    default List<net.neoforged.neoforge.fluids.FluidStack> craftableFluids() {
        return List.of();
    }

    /** Ce que les motifs du reseau fabriquent : les objets ({@link #craftables()}) et les liquides ({@link #craftableFluids()}). */
    record Craftables(List<ItemStack> items, List<net.neoforged.neoforge.fluids.FluidStack> fluids) {
        static final Craftables NONE = new Craftables(List.of(), List.of());
    }

    /**
     * Les deux listes en une fois : un reseau qui parcourt ses porteurs de motifs pour les lire (c'est ce que fait {@link DriveStorageNetwork})
     * ne les parcourt qu'une fois, ce que le paquet de contenu du terminal exige a chaque envoi.
     */
    default Craftables craftableKeys() {
        return new Craftables(craftables(), craftableFluids());
    }
}

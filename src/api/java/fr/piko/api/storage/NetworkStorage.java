package fr.piko.api.storage;

import fr.piko.api.PikoApi;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Le reseau de stockage de Piko tel qu'un addon le voit : objets, liquides, produits chimiques, energie et experience de ses disques, et
 * les blocs qui y tiennent un role. On l'obtient par la capacite {@link #BLOCK} d'un bloc du reseau :
 * <pre>{@code
 * NetworkStorage network = level.getCapability(NetworkStorage.BLOCK, pos);
 * if (network != null && network.isActive()) {
 *     ItemStack rest = network.insert(output, false);
 * }
 * }</pre>
 * <p>
 * <b>Serveur seulement</b> : cote client la capacite rend {@code null}, les disques ne vivant que sur le serveur. L'objet rendu est une
 * photo du reseau a cet instant : ne le gardez pas d'un tick a l'autre, redemandez la capacite (elle est peu couteuse, le graphe est en
 * cache). Elle rend {@code null} pour un bloc qui n'est pas du reseau, ou dont le reseau n'a pas d'ordinateur central ; un reseau sans
 * energie est rendu, avec {@link #isActive()} faux.
 */
public interface NetworkStorage {
    /** La capacite de bloc {@code piko:storage_network}, posee par Piko sur chaque {@link NetworkBlock}, ceux des addons compris. */
    BlockCapability<NetworkStorage, Void> BLOCK = BlockCapability.createVoid(PikoApi.id("storage_network"), NetworkStorage.class);

    /** Le reseau fonctionne-t-il (ordinateur central alimente) ? */
    boolean isActive();

    /**
     * Insere la pile ; renvoie ce qui n'a pas pu entrer. Les taches de fabrication qui attendent cet objet se servent
     * d'abord, comme AE2 : le reste seulement va aux disques.
     */
    ItemStack insert(ItemStack stack, boolean simulate);

    /** Retire jusqu'a {@code amount} objets identiques a {@code template}. */
    ItemStack extract(ItemStack template, int amount, boolean simulate);

    /** Tout le contenu, regroupe par type, du plus abondant au plus rare. */
    List<StoredItem> list();

    /** Tout le contenu, regroupe par type, sans ordre : le plus rapide a calculer (synchro du terminal). */
    default Map<StackKey, Long> counts() {
        Map<StackKey, Long> out = new LinkedHashMap<>();
        for (StoredItem item : list()) {
            out.merge(new StackKey(item.template()), item.count(), Long::sum);
        }
        return out;
    }

    long used();

    long capacity();

    /** Range des liquides ou des gaz dans les disques de liquides ; renvoie les mB acceptes. */
    default int insertFluid(FluidStack stack, boolean simulate) {
        return 0;
    }

    /** Retire jusqu'a {@code amount} mB du liquide {@code template}. */
    default FluidStack extractFluid(FluidStack template, int amount, boolean simulate) {
        return FluidStack.EMPTY;
    }

    /** Liquides et gaz ranges, regroupes, du plus abondant au plus rare. */
    default List<FluidStack> fluids() {
        return List.of();
    }

    default int fluidAmount(FluidStack template) {
        return fluids().stream().filter(f -> FluidStack.isSameFluidSameComponents(f, template))
                .mapToInt(FluidStack::getAmount).sum();
    }

    default long fluidUsed() {
        return 0;
    }

    default long fluidCapacity() {
        return 0;
    }

    /** Les points d'experience des disques d'experience. */
    default long experience() {
        return 0;
    }

    default long experienceCapacity() {
        return 0;
    }

    /** Range jusqu'a {@code points} points d'experience ; renvoie ce qui est entre. */
    default long insertExperience(long points, boolean simulate) {
        return 0;
    }

    /** Prend jusqu'a {@code points} points d'experience ; renvoie ce qui est sorti. */
    default long extractExperience(long points, boolean simulate) {
        return 0;
    }

    /**
     * L'energie (FE) des disques d'energie. Elle se lit et se deplace meme quand le reseau est eteint : c'est elle qui rallume l'ordinateur
     * central.
     */
    default long energy() {
        return 0;
    }

    default long energyCapacity() {
        return 0;
    }

    /** Range jusqu'a {@code amount} FE ; renvoie ce qui est entre. */
    default long insertEnergy(long amount, boolean simulate) {
        return 0;
    }

    /** Prend jusqu'a {@code amount} FE ; renvoie ce qui est sorti. */
    default long extractEnergy(long amount, boolean simulate) {
        return 0;
    }

    /**
     * Fait entrer jusqu'a {@code amount} mB du produit chimique de Mekanism {@code chemical} : les taches qui l'attendent se servent d'abord,
     * comme pour un objet, puis les disques chimiques ; renvoie ce qui est entre. Sans Mekanism, ou pour un produit radioactif, rien n'entre.
     */
    default long insertChemical(ResourceLocation chemical, long amount, boolean simulate) {
        return 0;
    }

    /** Prend jusqu'a {@code amount} mB du produit chimique {@code chemical} ; renvoie ce qui est sorti. */
    default long extractChemical(ResourceLocation chemical, long amount, boolean simulate) {
        return 0;
    }

    /** Les produits chimiques des disques chimiques, en mB. */
    default Map<ResourceLocation, Long> chemicals() {
        return Map.of();
    }

    default long chemicalUsed() {
        return 0;
    }

    default long chemicalCapacity() {
        return 0;
    }

    /**
     * Fait entrer jusqu'a {@code amount} de la ressource d'addon {@code value} dans les stockages de son type ({@link ResourceStore}, par
     * priorite decroissante) ; rend ce qui est entre. Rien n'entre hors ligne.
     */
    default <T> long insertResource(ResourceKind<T> kind, T value, long amount, boolean simulate) {
        return 0;
    }

    /** Fait sortir jusqu'a {@code amount} de la ressource d'addon {@code value} ; rend ce qui est sorti. Rien ne sort hors ligne. */
    default <T> long extractResource(ResourceKind<T> kind, T value, long amount, boolean simulate) {
        return 0;
    }

    /** Les ressources d'addon de ce type, valeur par valeur (sommes plafonnees a {@link Long#MAX_VALUE}) ; vide hors ligne. */
    default <T> Map<T, Long> resources(ResourceKind<T> kind) {
        return Map.of();
    }

    /** La quantite de cette ressource d'addon ; 0 hors ligne. Le synthetiseur de PikoFarmAddon y lit l'ADN qu'il copie. */
    default <T> long resourceAmount(ResourceKind<T> kind, T value) {
        return resources(kind).getOrDefault(value, 0L);
    }

    /** Ce que les stockages de ce type tiennent, comme {@link #used()} pour les objets. */
    default long resourceUsed(ResourceKind<?> kind) {
        return 0;
    }

    /** La capacite des stockages de ce type. */
    default long resourceCapacity(ResourceKind<?> kind) {
        return 0;
    }

    /** Les blocs du reseau qui tiennent ce role ({@link NetworkMember}), dans l'ordre du reseau ; vide pour un role absent. */
    default List<BlockPos> members(ResourceKey<NetworkRole> role) {
        return List.of();
    }
}

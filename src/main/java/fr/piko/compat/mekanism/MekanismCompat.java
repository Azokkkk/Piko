package fr.piko.compat.mekanism;

import fr.piko.storage.StorageNetwork;
import fr.piko.api.autocraft.ChemicalPort;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Point d'entree de la compatibilite Mekanism (le disque chimique). Seul ce paquet importe des classes de Mekanism, et seulement derriere
 * {@link #isLoaded()} : sans Mekanism, chaque appel ne fait rien, et aucune de ses classes ne se charge. Les produits chimiques circulent dans
 * Piko par leur identifiant.
 */
public final class MekanismCompat {
    public static final String MOD_ID = "mekanism";

    private MekanismCompat() {}

    public static boolean isLoaded() {
        ModList mods = ModList.get();
        return mods != null && mods.isLoaded(MOD_ID);
    }

    /** Un produit que les disques chimiques acceptent : connu de Mekanism, et pas radioactif. */
    public static boolean accepts(ResourceLocation chemical) {
        return isLoaded() && MekanismChemicals.accepts(chemical);
    }

    /** L'importeur : les produits chimiques du bloc en {@code target} (cuve, machine) vont aux disques chimiques. */
    public static void importChemicals(Level level, BlockPos target, Direction side, StorageNetwork network) {
        importChemicals(level, target, side, network, chemical -> true);
    }

    /** Comme {@link #importChemicals(Level, BlockPos, Direction, StorageNetwork)}, en sautant les produits que {@code allowed} refuse (le filtre). */
    public static void importChemicals(Level level, BlockPos target, Direction side, StorageNetwork network,
                                       java.util.function.Predicate<ResourceLocation> allowed) {
        importChemicals(level, target, side, network, allowed, fr.piko.storage.ImporterBlockEntity.FLUID_BATCH);
    }

    /** Comme ci-dessus, au plus {@code budget} mB par passage (les cartes de vitesse de l'importeur). */
    public static void importChemicals(Level level, BlockPos target, Direction side, StorageNetwork network,
                                       java.util.function.Predicate<ResourceLocation> allowed, long budget) {
        if (isLoaded()) {
            MekanismChemicals.importFrom(level, target, side, network, allowed, budget);
        }
    }

    /**
     * L'exportateur : si son filtre est une cuve chimique remplie, il envoie ce produit dans le bloc en {@code target} et renvoie vrai ; sinon
     * il renvoie faux et le filtre se lit comme un objet.
     */
    public static boolean exportChemical(Level level, BlockPos target, Direction side, ItemStack filter, StorageNetwork network) {
        return exportChemicalAmount(level, target, side, filter, network) >= 0;
    }

    /** Comme {@link #exportChemical}, au plus {@code budget} mB par passage (les cartes de vitesse de l'exportateur). */
    public static boolean exportChemical(Level level, BlockPos target, Direction side, ItemStack filter, StorageNetwork network, long budget) {
        return exportChemicalAmount(level, target, side, filter, network, budget) >= 0;
    }

    /** Comme {@link #exportChemical}, avec les mB envoyes : {@code 0} si rien n'est passe, {@code -1} si {@code filter} n'est pas une cuve remplie. */
    public static long exportChemicalAmount(Level level, BlockPos target, Direction side, ItemStack filter, StorageNetwork network) {
        return exportChemicalAmount(level, target, side, filter, network, fr.piko.storage.ImporterBlockEntity.FLUID_BATCH);
    }

    /** Comme ci-dessus, au plus {@code budget} mB. */
    public static long exportChemicalAmount(Level level, BlockPos target, Direction side, ItemStack filter, StorageNetwork network, long budget) {
        return isLoaded() ? MekanismChemicals.exportTo(level, target, side, filter, network, budget) : -1;
    }

    /** Le terminal : remplit la cuve chimique tenue avec {@code chemical}, ou la vide dans les disques. Renvoie vrai si elle a change. */
    public static boolean terminalChemical(ItemStack carried, StorageNetwork network, boolean fill, ResourceLocation chemical) {
        return isLoaded() && MekanismChemicals.terminal(carried, network, fill, chemical);
    }

    /** L'objet tenu contient-il un produit chimique (cote client aussi) ? */
    public static boolean holdsChemical(ItemStack stack) {
        return isLoaded() && MekanismChemicals.holdsChemical(stack);
    }

    /** Un contenant de produits chimiques, plein ou vide (une cuve chimique) ; jamais sans Mekanism. */
    public static boolean chemicalContainer(ItemStack stack) {
        return isLoaded() && MekanismChemicals.isContainer(stack);
    }

    /**
     * Le fournisseur de motifs : les objets de la machine de Mekanism en {@code pos} par toutes ses faces (voir {@link MekanismMachines}), en
     * commencant par celle qu'il touche ({@code touched}). {@code null} si ce n'est pas une machine de Mekanism, ou sans Mekanism.
     */
    @Nullable
    public static IItemHandler machineItems(Level level, BlockPos pos, Direction touched) {
        return isLoaded() ? MekanismMachines.items(level, pos, touched) : null;
    }

    /** Comme {@link #machineItems}, pour les liquides de la machine. */
    @Nullable
    public static IFluidHandler machineFluids(Level level, BlockPos pos, Direction touched) {
        return isLoaded() ? MekanismMachines.fluids(level, pos, touched) : null;
    }

    /** Comme {@link #machineItems}, pour les produits chimiques de la machine ; aussi pour un autre bloc qui offre la poignee chimique. */
    @Nullable
    public static ChemicalPort machineChemicals(Level level, BlockPos pos, Direction touched) {
        return isLoaded() ? MekanismMachines.chemicals(level, pos, touched) : null;
    }

    /** Le premier produit chimique que contient l'objet (une cuve chimique), ou {@code null} ; jamais sans Mekanism. */
    @Nullable
    public static ResourceLocation chemicalIn(ItemStack stack) {
        return isLoaded() ? MekanismChemicals.chemicalIn(stack) : null;
    }

    /** Un ingredient de JEI ou d'un autre afficheur de recettes qui est un produit chimique de Mekanism : son identifiant, sinon {@code null}. */
    @Nullable
    public static ResourceLocation chemicalOf(Object ingredient) {
        return isLoaded() ? MekanismChemicals.chemicalOf(ingredient) : null;
    }

    /** La quantite, en mB, d'un ingredient produit chimique ({@link #chemicalOf}) ; 0 sinon. */
    public static long chemicalAmount(Object ingredient) {
        return isLoaded() ? MekanismChemicals.chemicalAmount(ingredient) : 0;
    }

    /** Une cuve chimique de base remplie du produit, pour l'icone d'un motif ; vide sans Mekanism ou pour un produit inconnu. */
    public static ItemStack tankIcon(ResourceLocation chemical) {
        return isLoaded() ? MekanismChemicals.tankIcon(chemical) : ItemStack.EMPTY;
    }

    /** Le nom d'un produit chimique, ou son identifiant sans Mekanism. */
    public static Component name(ResourceLocation chemical) {
        return isLoaded() ? MekanismChemicals.name(chemical) : Component.literal(chemical.toString());
    }
}

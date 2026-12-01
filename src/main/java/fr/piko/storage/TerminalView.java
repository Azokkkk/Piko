package fr.piko.storage;

import fr.piko.api.storage.StoredItem;

import fr.piko.network.TerminalContentsPayload;
import fr.piko.api.storage.StackKey;
import fr.piko.storage.craft.CraftKey;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Ce que le client d'un terminal sait du reseau : le contenu envoye par le serveur, puis ses differences d'objets. Il vit dans le menu
 * (pas dans l'ecran) : les paquets arrivent meme quand un autre ecran, JEI par exemple, couvre le terminal. Aucune dependance au client.
 */
public final class TerminalView {
    /**
     * Une case de l'onglet liquides. {@code fluid} dit quel liquide c'est (la pile en stock, ou le modele de 1 000 mB d'un liquide que
     * le reseau fabrique sans en avoir) : sa quantite n'est pas celle du stock. {@code amount} est la quantite reelle en stock, en mB :
     * 0 pour un liquide fabricable absent du stock. Une pile de liquide a 0 mB serait vide pour NeoForge (son liquide devient
     * {@code Fluids.EMPTY}, sa copie aussi : plus ni liquide ni nom), d'ou ce couple.
     */
    public record FluidEntry(FluidStack fluid, long amount) {}

    /** Le reseau tel que le serveur l'a envoye, morceau par morceau ; l'ordre d'arrivee departage les egalites de quantite. */
    private final Map<StackKey, Long> stock = new LinkedHashMap<>();
    private final Map<StackKey, Long> readOnlyStock = Collections.unmodifiableMap(stock);
    private boolean online;
    private long used;
    private long capacity;
    private long fluidUsed;
    private long fluidCapacity;
    private int activeJobs;
    private List<fr.piko.network.TerminalJobsPayload.Entry> jobs = List.of();
    private List<ItemStack> craftables = List.of();
    private Set<StackKey> craftableKeys = Set.of();
    private List<FluidStack> fluids = List.of();
    private List<FluidStack> craftableFluids = List.of();
    private Set<CraftKey> craftableFluidKeys = Set.of();
    private List<FluidEntry> fluidEntries = List.of();
    private int revision;
    private long experience;
    private long experienceCapacity;
    private long energy;
    private long energyCapacity;
    private List<fr.piko.network.TerminalResourcesPayload.Chemical> chemicals = List.of();
    private List<fr.piko.network.TerminalAddonResourcesPayload.KindContents> addonResources = List.of();
    private long chemicalUsed;
    private long chemicalCapacity;

    /** Le contenu du reseau, hors objets : etat, jauges, fabricables, liquides, taches en cours. */
    public void update(TerminalContentsPayload payload) {
        online = payload.online();
        used = payload.used();
        capacity = payload.capacity();
        fluidUsed = payload.fluidUsed();
        fluidCapacity = payload.fluidCapacity();
        activeJobs = payload.activeJobs();
        craftables = List.copyOf(payload.craftables());
        Set<StackKey> keys = new HashSet<>();
        for (ItemStack craftable : craftables) {
            keys.add(new StackKey(craftable));
        }
        craftableKeys = keys;
        fluids = copies(payload.fluids());
        craftableFluids = copies(payload.craftableFluids());
        Set<CraftKey> fluidKeys = new HashSet<>();
        for (FluidStack fluid : craftableFluids) {
            fluidKeys.add(CraftKey.of(fluid));
        }
        craftableFluidKeys = fluidKeys;
        fluidEntries = entriesOf(fluids, craftableFluids);
        revision++;
    }

    /** Un morceau des objets du reseau (une quantite 0 retire l'objet). */
    /** L'experience et l'energie des disques du reseau (panneau du terminal). */
    public void updateResources(fr.piko.network.TerminalResourcesPayload payload) {
        experience = payload.experience();
        experienceCapacity = payload.experienceCapacity();
        energy = payload.energy();
        energyCapacity = payload.energyCapacity();
        chemicals = payload.chemicals();
        chemicalUsed = payload.chemicalUsed();
        chemicalCapacity = payload.chemicalCapacity();
        revision++; // l'onglet Chimie se recalcule
    }

    /** Les ressources d'addon du reseau, un bloc par type ({@code piko:resource_kind}). */
    public void updateAddonResources(fr.piko.network.TerminalAddonResourcesPayload payload) {
        addonResources = payload.kinds();
        revision++;
    }

    public List<fr.piko.network.TerminalAddonResourcesPayload.KindContents> addonResources() {
        return addonResources;
    }

    /** Ce que les stockages de ce type tiennent ; 0 pour un type que le reseau n'a pas. */
    public long resourceUsed(fr.piko.api.storage.ResourceKind<?> kind) {
        for (var contents : addonResources) {
            if (contents.kind() == kind) {
                return contents.used();
            }
        }
        return 0;
    }

    public long resourceCapacity(fr.piko.api.storage.ResourceKind<?> kind) {
        for (var contents : addonResources) {
            if (contents.kind() == kind) {
                return contents.capacity();
            }
        }
        return 0;
    }

    /** Les produits chimiques des disques chimiques, du plus abondant au plus rare. */
    public List<fr.piko.network.TerminalResourcesPayload.Chemical> chemicals() {
        return chemicals;
    }

    public long chemicalUsed() {
        return chemicalUsed;
    }

    public long chemicalCapacity() {
        return chemicalCapacity;
    }

    public long experience() {
        return experience;
    }

    public long experienceCapacity() {
        return experienceCapacity;
    }

    public long energy() {
        return energy;
    }

    public long energyCapacity() {
        return energyCapacity;
    }

    public void updateItems(List<StoredItem> changes) {
        TerminalItemSync.apply(stock, changes);
        revision++;
    }

    private static List<FluidEntry> entriesOf(List<FluidStack> inStock, List<FluidStack> craftable) {
        List<FluidEntry> entries = new ArrayList<>(inStock.size());
        for (FluidStack stocked : inStock) {
            entries.add(new FluidEntry(stocked, stocked.getAmount()));
        }
        for (FluidStack fluid : craftable) {
            if (inStock.stream().noneMatch(stocked -> FluidStack.isSameFluidSameComponents(stocked, fluid))) {
                entries.add(new FluidEntry(fluid, 0)); // deja une copie : voir copies()
            }
        }
        return List.copyOf(entries);
    }

    private static List<FluidStack> copies(List<FluidStack> source) {
        List<FluidStack> out = new ArrayList<>(source.size());
        for (FluidStack fluid : source) {
            out.add(fluid.copy());
        }
        return List.copyOf(out);
    }

    public boolean online() {
        return online;
    }

    public long used() {
        return used;
    }

    public long capacity() {
        return capacity;
    }

    public long fluidUsed() {
        return fluidUsed;
    }

    public long fluidCapacity() {
        return fluidCapacity;
    }

    /** Les unites de calcul du reseau qui portent une tache (une restitution comprise). */
    public int activeJobs() {
        return activeJobs;
    }

    /**
     * Les taches en cours du reseau, du plus ancien lancement au plus recent, pour la ligne du terminal de fabrication (vide pour les autres
     * terminaux : le serveur ne la leur envoie pas). Elle ne change pas {@link #revision} : la grille n'a pas a se recalculer.
     */
    public List<fr.piko.network.TerminalJobsPayload.Entry> jobs() {
        return jobs;
    }

    public void updateJobs(List<fr.piko.network.TerminalJobsPayload.Entry> jobs) {
        this.jobs = List.copyOf(jobs);
    }

    /** Combien d'exemplaires de cet objet le terminal connait dans le reseau. */
    public long count(ItemStack template) {
        return stock.getOrDefault(new StackKey(template), 0L);
    }

    /** Les objets du reseau dans leur ordre d'arrivee ; sans entree a 0. */
    public Map<StackKey, Long> stock() {
        return readOnlyStock;
    }

    /** Les objets que les motifs du reseau fabriquent. */
    public List<ItemStack> craftables() {
        return craftables;
    }

    public boolean craftable(ItemStack stack) {
        return craftableKeys.contains(new StackKey(stack));
    }

    /** Les liquides en stock (jamais a 0). */
    public List<FluidStack> fluids() {
        return fluids;
    }

    public boolean craftable(FluidStack fluid) {
        return !fluid.isEmpty() && craftableFluidKeys.contains(CraftKey.of(fluid));
    }

    /** Les liquides en stock, puis les liquides fabricables absents du stock (leur {@link FluidEntry#amount} est 0). */
    public List<FluidEntry> fluidEntries() {
        return fluidEntries;
    }

    /** Augmente a chaque {@link #update} et {@link #updateItems} : l'ecran reconstruit ses listes quand elle change. */
    public int revision() {
        return revision;
    }
}

package fr.piko.api.autocraft;

import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import javax.annotation.Nullable;

/**
 * Les cases d'une machine que l'autocraft utilise, rendues par un {@link MachineAdapter} : le fournisseur de motifs y pousse les entrees
 * et en tire les sorties. Une poignee absente ({@code null}) d'objets ou de liquides est prise sur les capacites du bloc, par la face
 * touchee, comme pour une machine sans adaptateur ; les produits chimiques ne viennent que d'un adaptateur.
 */
public record MachineAccess(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, @Nullable ChemicalPort chemicals) {
    /** Aucune poignee : l'adaptateur ne sert pas ce bloc, le suivant est essaye. */
    public boolean isEmpty() {
        return items == null && fluids == null && chemicals == null;
    }
}

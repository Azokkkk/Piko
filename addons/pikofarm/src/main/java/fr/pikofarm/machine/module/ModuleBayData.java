package fr.pikofarm.machine.module;

import net.neoforged.neoforge.client.model.data.ModelProperty;

/** Les donnees de modele de la baie : le module de chaque case, que le modele client ajoute en cartouches au maillage. */
public final class ModuleBayData {
    /** Un tableau de {@link ModuleBayBlock#SLOT_COUNT} modules, {@link ModuleKind#NONE} pour une case vide ; jamais modifie apres coup. */
    public static final ModelProperty<ModuleKind[]> KINDS = new ModelProperty<>();

    private ModuleBayData() {}
}

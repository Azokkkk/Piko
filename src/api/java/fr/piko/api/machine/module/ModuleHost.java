package fr.piko.api.machine.module;

import fr.piko.api.machine.MachineFamily;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;

/**
 * Le bloc-entite d'une machine qui accepte des modules. Son bloc doit etre un {@code fr.piko.api.machine.PikoEntityBlock} : il recalcule
 * la liaison quand un voisin change et au chargement, sans jamais faire de tick pour cela. Les liaisons ne sont pas sauvegardees.
 */
public interface ModuleHost {
    /** La qualite de la machine, de 1 a 4 : son palier ({@code MachineTier.quality()}) ou celle de ses coeurs pour un multibloc. */
    int moduleQuality();

    /** Les modules relies, tels que le dernier recalcul les a laisses ({@link ModuleLinks.Links#NONE} avant le premier). */
    ModuleLinks.Links modules();

    /** Le recalcul a change les modules relies : les garder, et appliquer leur effet. */
    void setModules(ModuleLinks.Links links);

    /** La famille de la machine, dont l'accent allume ses modules relies ({@link ModuleTint}) ; vide par defaut (le cyan de Piko). */
    default Optional<ResourceKey<MachineFamily>> moduleFamily() {
        return Optional.empty();
    }
}

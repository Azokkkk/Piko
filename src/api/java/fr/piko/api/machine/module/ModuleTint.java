package fr.piko.api.machine.module;

import fr.piko.api.machine.MachineFamily;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;

/**
 * La couleur d'un module (teinte 0 de son modele) : eteint et gris s'il est seul, allume de l'accent de la famille de sa machine s'il est
 * relie. Un module relie dont la machine n'a pas de famille, ou que la recherche ne retrouve pas, prend le cyan de Piko.
 */
public final class ModuleTint {
    /** Le gris d'un module seul. */
    public static final int UNLINKED = 0x5A5F66;
    /** Le cyan de Piko, pour un module relie dont la famille est inconnue. */
    public static final int FALLBACK = 0x3EC9D5;

    private ModuleTint() {}

    /**
     * @param linked l'etat {@link MachineModuleBlock#LINKED} du module
     * @param hosts  les machines qui l'atteignent ({@link ModuleLinks#hostsReaching}) : un module relie n'en a qu'une
     * @param family la famille de la machine a cette position, si elle en declare une
     */
    public static int color(boolean linked, Set<BlockPos> hosts, Function<BlockPos, Optional<MachineFamily>> family) {
        if (!linked) {
            return UNLINKED;
        }
        if (hosts.size() != 1) {
            return FALLBACK;
        }
        return family.apply(hosts.iterator().next()).map(MachineFamily::accent).orElse(FALLBACK);
    }
}

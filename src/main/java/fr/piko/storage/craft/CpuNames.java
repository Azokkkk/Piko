package fr.piko.storage.craft;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;

/**
 * Les noms que les ecrans donnent aux unites de calcul d'un reseau : le nom donne a l'enclume, sinon, pour un processeur, son nom a
 * position, sinon « Coeur numero k ». Le rang k est celui du coeur parmi tous les coeurs du reseau (dans l'ordre de leur liste, a partir de
 * 1), nomme ou non, montre ou non : donner un nom a un coeur, ou le chunk d'un autre qui s'arrete de tourner, ne change pas le numero des
 * autres.
 */
public final class CpuNames {
    private CpuNames() {}

    /** Un nom par unite de {@code cpus}, dans le meme ordre : toutes les unites sont montrees, le rang est celui de la liste. */
    public static List<Component> names(List<? extends CraftingCpu> cpus) {
        return names(cpus, cpus);
    }

    /**
     * Un nom par unite de {@code shown}, dans le meme ordre ; le rang d'un coeur est celui qu'il a dans {@code all}, qui peut compter des
     * unites que l'ecran ne montre pas (celles dont le chunk ne tourne plus). Une unite de {@code shown} absente de {@code all} n'a pas
     * de rang : elle garde son nom a position.
     */
    public static List<Component> names(List<? extends CraftingCpu> shown, List<? extends CraftingCpu> all) {
        Map<CraftingCpu, Integer> ranks = new IdentityHashMap<>();
        int cores = 0;
        for (CraftingCpu cpu : all) {
            if (cpu.isCore()) {
                ranks.put(cpu, ++cores);
            }
        }
        List<Component> names = new ArrayList<>(shown.size());
        for (CraftingCpu cpu : shown) {
            Component named = cpu.customName();
            Integer rank = ranks.get(cpu);
            if (named != null) {
                names.add(named);
            } else if (rank != null) {
                names.add(Component.translatable("gui.piko.craft.cpu.core", rank));
            } else {
                names.add(cpu.cpuName());
            }
        }
        return names;
    }
}

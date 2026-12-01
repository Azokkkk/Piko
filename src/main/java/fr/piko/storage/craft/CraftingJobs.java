package fr.piko.storage.craft;

import fr.piko.Piko;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Registre des unites de calcul chargees, par monde. Le reseau de stockage ne garde aucun etat : c'est ici qu'il trouve
 * les taches qui attendent ce qui entre dans ses disques. Reserve au fil principal du serveur, comme tout bloc.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class CraftingJobs {
    private static final Map<Level, LinkedHashSet<CraftingCpu>> CPUS = new WeakHashMap<>();

    private CraftingJobs() {}

    /** Inscrit l'unite (sans effet si elle l'est deja). */
    public static void register(Level level, CraftingCpu cpu) {
        CPUS.computeIfAbsent(level, l -> new LinkedHashSet<>()).add(cpu);
    }

    /** Retire l'unite. Une entree vide est supprimee : les unites retiennent leur monde et empecheraient sa cle faible de partir. */
    public static void unregister(Level level, CraftingCpu cpu) {
        LinkedHashSet<CraftingCpu> cpus = CPUS.get(level);
        if (cpus != null && cpus.remove(cpu) && cpus.isEmpty()) {
            CPUS.remove(level);
        }
    }

    /** Oublie toutes les unites de ce monde. */
    public static void clear(Level level) {
        CPUS.remove(level);
    }

    /**
     * Un monde qui se ferme n'est pas sur de decharger ses blocs un a un : le registre retiendrait le monde (ses unites le
     * referencent) et il ne partirait jamais de la memoire.
     */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            clear(level);
        }
    }

    /**
     * Une unite de ce monde a-t-elle une tache ? Un coup d'oeil sans graphe ni reseau : les fournisseurs de motifs s'arretent la tant
     * que rien ne se fabrique dans le monde.
     */
    public static boolean hasBusyUnit(Level level) {
        LinkedHashSet<CraftingCpu> cpus = CPUS.get(level);
        if (cpus != null) {
            for (CraftingCpu cpu : cpus) {
                if (!cpu.isIdle()) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * L'unite inscrite dont la tache porte cet identifiant, ou {@code null} : aucune unite chargee ne l'a (la tache est finie, ou son unite
     * n'est pas chargee). Une tache en restitution est trouvee aussi, c'est a l'appelant de lire son etat. Un parcours des unites du monde,
     * a n'appeler qu'une fois par ligne et par passage.
     */
    @Nullable
    public static CraftingCpu find(Level level, UUID jobId) {
        LinkedHashSet<CraftingCpu> cpus = CPUS.get(level);
        if (cpus != null) {
            for (CraftingCpu cpu : cpus) {
                CraftingJob job = cpu.job();
                if (job != null && job.id().equals(jobId)) {
                    return cpu;
                }
            }
        }
        return null;
    }

    /**
     * Les unites qui ont une tache et dont la position est dans {@code members} (le graphe d'un reseau), dans l'ordre
     * d'inscription. La liste est une copie : on peut y proposer des objets pendant que le registre change.
     */
    public static List<CraftingCpu> in(Level level, Set<BlockPos> members) {
        LinkedHashSet<CraftingCpu> cpus = CPUS.get(level);
        List<CraftingCpu> out = new ArrayList<>();
        if (cpus != null) {
            for (CraftingCpu cpu : cpus) {
                if (cpu.job() != null && members.contains(cpu.cpuPos())) {
                    out.add(cpu);
                }
            }
        }
        return out;
    }
}

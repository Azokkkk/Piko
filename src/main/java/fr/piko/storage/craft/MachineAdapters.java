package fr.piko.storage.craft;

import com.mojang.logging.LogUtils;
import fr.piko.Piko;
import fr.piko.api.PikoRegistries;
import fr.piko.api.autocraft.MachineAccess;
import fr.piko.api.autocraft.MachineAdapter;
import fr.piko.compat.mekanism.MekanismAdapter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/**
 * Les adaptateurs de machine du registre {@code piko:machine_adapter} : les cases qu'un fournisseur de motifs utilise pour un bloc.
 * Piko y range l'adaptateur de Mekanism ; sans adaptateur qui reponde, ce sont les capacites du bloc sur la face touchee.
 */
public final class MachineAdapters {
    public static final DeferredRegister<MachineAdapter> ADAPTERS = DeferredRegister.create(PikoRegistries.MACHINE_ADAPTER_KEY, Piko.MOD_ID);

    static {
        ADAPTERS.register("mekanism", MekanismAdapter::new);
    }

    private static final Logger LOGGER = LogUtils.getLogger();
    // les classes d'adaptateurs qui ont deja leve une exception : un avertissement chacune (hashCode d'une classe ne leve pas)
    private static final Set<Class<?>> WARNED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));
    // les adaptateurs enregistres, tries une fois : le registre est fige apres le chargement
    @Nullable
    private static volatile List<MachineAdapter> registered;

    private MachineAdapters() {}

    /** Les adaptateurs par priorite decroissante, puis par identifiant. */
    public static List<MachineAdapter> ordered(Map<ResourceLocation, MachineAdapter> all) {
        List<Map.Entry<ResourceLocation, MachineAdapter>> entries = new ArrayList<>(all.entrySet());
        entries.sort(Comparator.<Map.Entry<ResourceLocation, MachineAdapter>>comparingInt(entry -> -priority(entry.getValue()))
                .thenComparing(entry -> entry.getKey().toString())); // par espace de noms puis chemin (compareTo de ResourceLocation compare le chemin d'abord)
        List<MachineAdapter> out = new ArrayList<>(entries.size());
        for (Map.Entry<ResourceLocation, MachineAdapter> entry : entries) {
            out.add(entry.getValue());
        }
        return out;
    }

    // une priorite qui leve une exception vaut 0 : l'adaptateur reste essaye, apres les autres
    private static int priority(MachineAdapter adapter) {
        try {
            return adapter.priority();
        } catch (RuntimeException | LinkageError error) {
            warn(adapter, error);
            return 0;
        }
    }

    /** Le premier acces non vide que rendent ces adaptateurs, dans leur ordre ; {@code null} si aucun ne sert ce bloc. */
    @Nullable
    public static MachineAccess access(Level level, BlockPos pos, Direction touched, List<MachineAdapter> adapters) {
        for (MachineAdapter adapter : adapters) {
            try {
                MachineAccess access = adapter.access(level, pos, touched);
                if (access != null && !access.isEmpty()) {
                    return access;
                }
            } catch (RuntimeException | LinkageError error) {
                warn(adapter, error);
            }
        }
        return null;
    }

    /**
     * Les cases du bloc en {@code pos} pour l'autocraft : celles du premier adaptateur enregistre qui le sert, completees par les capacites
     * d'objets et de liquides du bloc sur la face touchee. Les produits chimiques ne viennent que d'un adaptateur.
     */
    public static MachineAccess resolve(Level level, BlockPos pos, Direction touched) {
        MachineAccess found = access(level, pos, touched, registered());
        IItemHandler items = found != null ? found.items() : null;
        if (items == null) {
            items = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, touched);
        }
        IFluidHandler fluids = found != null ? found.fluids() : null;
        if (fluids == null) {
            fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, touched);
        }
        return new MachineAccess(items, fluids, found != null ? found.chemicals() : null);
    }

    private static List<MachineAdapter> registered() {
        List<MachineAdapter> out = registered;
        if (out == null) {
            Map<ResourceLocation, MachineAdapter> all = new java.util.HashMap<>();
            for (var entry : PikoRegistries.MACHINE_ADAPTERS.entrySet()) {
                all.put(entry.getKey().location(), entry.getValue());
            }
            out = List.copyOf(ordered(all));
            registered = out;
        }
        return out;
    }

    private static void warn(MachineAdapter adapter, Throwable error) {
        if (WARNED.add(adapter.getClass())) {
            LOGGER.warn("Adaptateur de machine {} ignore : {}", adapter, error.toString());
        }
    }
}

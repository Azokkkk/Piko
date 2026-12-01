package fr.piko.storage;

import fr.piko.storage.TerminalSort.Types;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * Le bouton de sortes du terminal : Tout, Objets, Liquides, Chimie (avec Mekanism), puis un onglet par type de ressource d'addon
 * ({@code piko:resource_kind}) que le reseau stocke, dans l'ordre des identifiants. La decision seule, sans ecran (le test JUnit la tient).
 */
public final class TerminalTabs {
    /** Un onglet : une sorte de Piko, ou {@link Types#RESOURCES} avec l'identifiant du type d'addon. */
    public record Tab(Types types, @Nullable ResourceLocation kind) {
        public static final Tab ALL = new Tab(Types.ALL, null);
    }

    private TerminalTabs() {}

    /**
     * L'onglet que le reglage du joueur designe. Un type d'addon que le reseau ne stocke pas (ou plus), ou la chimie sans Mekanism,
     * reviennent a Tout.
     */
    public static Tab resolve(Types stored, String storedKind, boolean chemicals, List<ResourceLocation> kinds) {
        if (stored == Types.RESOURCES) {
            ResourceLocation id = ResourceLocation.tryParse(storedKind);
            return id != null && kinds.contains(id) ? new Tab(Types.RESOURCES, id) : Tab.ALL;
        }
        if (stored == Types.CHEMICALS && !chemicals) {
            return Tab.ALL;
        }
        return new Tab(stored, null);
    }

    /** L'onglet suivant (ou precedent) ; apres le dernier type d'addon, on revient a Tout. */
    public static Tab next(Tab current, boolean backwards, boolean chemicals, List<ResourceLocation> kinds) {
        List<Tab> tabs = tabs(chemicals, kinds);
        int at = Math.max(0, tabs.indexOf(current));
        int step = backwards ? tabs.size() - 1 : 1;
        return tabs.get((at + step) % tabs.size());
    }

    private static List<Tab> tabs(boolean chemicals, List<ResourceLocation> kinds) {
        List<Tab> tabs = new ArrayList<>();
        for (Types types : Types.values()) {
            if (types != Types.RESOURCES && (types != Types.CHEMICALS || chemicals)) {
                tabs.add(new Tab(types, null));
            }
        }
        kinds.stream().distinct().sorted().forEach(id -> tabs.add(new Tab(Types.RESOURCES, id)));
        return tabs;
    }
}

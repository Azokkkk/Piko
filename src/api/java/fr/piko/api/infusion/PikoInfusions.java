package fr.piko.api.infusion;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Lire les impregnations d'un objet de Piko. Les identifiants inconnus (addon retire) sont compris : ils restent sur l'objet et
 * occupent leur case. Piko installe la lecture a sa construction ; avant, chaque methode leve {@link IllegalStateException}.
 */
public final class PikoInfusions {
    /** Ce que Piko installe. */
    public interface Hook {
        List<ResourceLocation> on(ItemStack stack);

        boolean fits(InfusionType type, ItemStack stack);
    }

    private static volatile Hook hook;

    private PikoInfusions() {}

    /** Reserve a Piko, une seule fois. */
    public static synchronized void install(Hook installed) {
        if (hook != null) {
            throw new IllegalStateException("La lecture des impregnations de Piko est deja installee");
        }
        if (installed == null) {
            throw new IllegalArgumentException("hook");
        }
        hook = installed;
    }

    public static boolean isInstalled() {
        return hook != null;
    }

    /** Les identifiants des impregnations de l'objet, dans l'ordre ou elles ont ete appliquees ; vide pour un objet sans. */
    public static List<ResourceLocation> on(ItemStack stack) {
        return hook().on(stack);
    }

    public static boolean has(ItemStack stack, ResourceLocation infusion) {
        return on(stack).contains(infusion);
    }

    /** La combinaison de cet identifiant est-elle active sur l'objet ? Faux pour une combinaison inconnue, ou dont une moitie l'est. */
    public static boolean comboActive(ItemStack stack, ResourceLocation combo) {
        InfusionCombo entry = fr.piko.api.PikoRegistries.INFUSION_COMBOS.get(combo);
        return entry != null && entry.active(on(stack)) && fr.piko.api.PikoRegistries.INFUSIONS.containsKey(entry.first())
                && fr.piko.api.PikoRegistries.INFUSIONS.containsKey(entry.second());
    }

    /** L'impregnation va-t-elle sur cet objet ? */
    public static boolean fits(InfusionType type, ItemStack stack) {
        return hook().fits(type, stack);
    }

    private static Hook hook() {
        Hook installed = hook;
        if (installed == null) {
            throw new IllegalStateException("Piko n'a pas encore installe la lecture des impregnations");
        }
        return installed;
    }
}

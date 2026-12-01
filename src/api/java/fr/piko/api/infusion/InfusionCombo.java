package fr.piko.api.infusion;

import java.util.Collection;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/**
 * Une combinaison ({@code piko:infusion_combo}) : deux impregnations precises sur un meme objet debloquent un effet en plus. Les deux
 * sont designees par leur identifiant, ce qui permet d'en marier une de Piko et une d'addon. Son nom est la cle
 * {@link #translationKey(ResourceLocation)}.
 */
public record InfusionCombo(ResourceLocation first, ResourceLocation second, InfusionEffect effect) {
    public InfusionCombo {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        Objects.requireNonNull(effect, "effect");
        if (first.equals(second)) {
            throw new IllegalArgumentException("une combinaison marie deux impregnations differentes : " + first);
        }
    }

    /** Les deux impregnations sont-elles dans ces identifiants ? */
    public boolean active(Collection<ResourceLocation> ids) {
        return ids.contains(first) && ids.contains(second);
    }

    /** La cle de texte du nom : {@code combo.<espace>.<chemin>}. */
    public static String translationKey(ResourceLocation id) {
        return "combo." + id.getNamespace() + "." + id.getPath();
    }
}

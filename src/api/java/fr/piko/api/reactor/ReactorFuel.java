package fr.piko.api.reactor;

import fr.piko.api.PikoRegistries;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

/**
 * Un combustible du Reacteur Stellaire ({@code piko:reactor_fuel}) : l'objet que la case du controleur accepte, et ses multiplicateurs
 * par rapport a la cellule de fusion de Piko (x1). {@code energy} multiplie la production (FE/t), {@code steam} la vapeur donnee aux
 * ports thermiques, {@code duration} la duree d'une cellule. Les trois sont strictement positifs. La cellule au deuterium de Piko vaut
 * {@code (1.5, 1.5, 2)}.
 */
public record ReactorFuel(Supplier<? extends ItemLike> item, double energy, double steam, double duration) {
    public ReactorFuel {
        Objects.requireNonNull(item, "item");
        if (!(energy > 0) || !(steam > 0) || !(duration > 0) || Double.isInfinite(energy) || Double.isInfinite(steam) || Double.isInfinite(duration)) {
            throw new IllegalArgumentException("multiplicateurs de combustible strictement positifs et finis : " + energy + ", " + steam + ", " + duration);
        }
    }

    /** Le combustible de l'objet : le premier du registre (par identifiant numerique) dont l'objet est celui de la pile. */
    public static Optional<Holder<ReactorFuel>> of(ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        return PikoRegistries.REACTOR_FUELS.holders().filter(holder -> stack.is(holder.value().item().get().asItem()))
                .<Holder<ReactorFuel>>map(holder -> holder).findFirst();
    }
}

package fr.piko.api.reactor;

import fr.piko.api.PikoRegistries;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Une piece de coque d'addon du Reacteur Stellaire ({@code piko:reactor_modifier}) : son bloc peut remplacer n'importe quelle carcasse de
 * la coque, et le reacteur forme compte ses pieces ({@code modifierCount}, {@code modifierPositions} de {@link ReactorView}). La piece ne
 * porte aucun effet : l'addon l'applique lui-meme a chaque tick, par {@link ReactorTickEvent}. Son bloc doit prevenir le reacteur a sa
 * pose et a sa casse, par {@link PikoReactors#hullChanged}.
 */
public record ReactorModifier(Supplier<? extends Block> block) {
    public ReactorModifier {
        Objects.requireNonNull(block, "block");
    }

    /** La piece de ce bloc : la premiere du registre (par identifiant numerique) dont le bloc est celui de l'etat. */
    public static Optional<Holder<ReactorModifier>> of(BlockState state) {
        return PikoRegistries.REACTOR_MODIFIERS.holders().filter(holder -> state.is(holder.value().block().get()))
                .<Holder<ReactorModifier>>map(holder -> holder).findFirst();
    }
}

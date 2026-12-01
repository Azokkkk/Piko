package fr.piko.api.forge;

import fr.piko.api.PikoRegistries;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Une source de chaleur de la Forge Stellaire, dans le registre {@code piko:forge_heat_source}. Chaque tick, la forge compte ses chauffages
 * puis vise {@code min(2400, 600 + 400 x chauffages)} degres, plus les bonus des liquides qui attisent. Sans aucun chauffage, elle refroidit.
 * <ul>
 *   <li>{@link Block} : un bloc du sol de la forge (sous l'interieur). Le sol accepte tout bloc qui a une source de bloc.</li>
 *   <li>{@link Fluid} : un liquide (ou un gaz) dans la forge, brule {@code perTick} mB par tick s'il en reste assez.</li>
 * </ul>
 * La forge lit les sources en deux passes, chacune dans l'ordre des identifiants : d'abord les blocs du sol puis les liquides qui chauffent
 * seuls ({@code heaters > 0}) ; ensuite, s'il y a au moins un chauffage, les liquides qui attisent ({@code heaters == 0}).
 */
public sealed interface ForgeHeatSource permits ForgeHeatSource.Block, ForgeHeatSource.Fluid {
    /** Ce que vaut un bloc chauffant ce tick. */
    @FunctionalInterface
    interface BlockHeater {
        /**
         * Le nombre de chauffages que vaut le bloc a {@code pos} ce tick, 0 s'il est eteint. Appele une fois par tick de la forge : c'est ici
         * que le bloc paie son energie et montre s'il est allume.
         */
        int heaters(ServerLevel level, BlockPos pos);
    }

    /** Un bloc chauffant du sol de la forge. */
    record Block(Supplier<? extends net.minecraft.world.level.block.Block> block, BlockHeater heater) implements ForgeHeatSource {
        public Block {
            Objects.requireNonNull(block, "block");
            Objects.requireNonNull(heater, "heater");
        }
    }

    /**
     * Un liquide qui chauffe la forge en brulant {@code perTick} mB par tick.
     *
     * @param heaters  les chauffages qu'il vaut ; 0 : il n'attise qu'une forge deja chauffee par ailleurs
     * @param celsius  les degres qu'il ajoute a la cible
     */
    record Fluid(Supplier<? extends net.minecraft.world.level.material.Fluid> fluid, int perTick, int heaters, int celsius)
            implements ForgeHeatSource {
        public Fluid {
            Objects.requireNonNull(fluid, "fluid");
            if (perTick <= 0) {
                throw new IllegalArgumentException("une source liquide brule au moins 1 mB par tick : " + perTick);
            }
            if (heaters < 0 || celsius < 0) {
                throw new IllegalArgumentException("chauffages et degres positifs : " + heaters + ", " + celsius);
            }
            if (heaters == 0 && celsius == 0) {
                throw new IllegalArgumentException("une source liquide vaut des chauffages ou des degres");
            }
        }
    }

    /** La source de bloc de cet etat, s'il en a une ; la premiere par identifiant si deux sources visent le meme bloc. */
    static Optional<Holder<ForgeHeatSource>> ofBlock(BlockState state) {
        return inIdOrder().stream()
                .filter(holder -> holder.value() instanceof Block block && state.is(block.block().get()))
                .findFirst();
    }

    /** Toutes les sources, dans l'ordre de leur identifiant. */
    static List<Holder<ForgeHeatSource>> inIdOrder() {
        return PikoRegistries.FORGE_HEAT_SOURCES.holders()
                .sorted(Comparator.comparing(holder -> holder.key().location()))
                .<Holder<ForgeHeatSource>>map(holder -> holder)
                .toList();
    }
}

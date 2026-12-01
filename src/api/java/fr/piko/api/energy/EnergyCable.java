package fr.piko.api.energy;

import java.util.function.Consumer;
import net.minecraft.world.level.Level;

/**
 * Un bloc qui implemente cette interface est un cable d'energie de Piko : il se relie aux cables voisins, compte dans le debit du reseau (le
 * cable le plus lent en fixe le debit) et Piko lui donne la capacite d'energie qui alimente le reseau.
 *
 * <p>Le bloc doit avoir les proprietes {@code net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION} (les liaisons, comme celles de
 * vanilla) et {@code BlockStateProperties.POWERED} (allume quand du courant passe, que le reseau regle). Il appelle
 * {@link #networkChanged} a sa pose et a sa casse, pour que les reseaux se reconstruisent. Le plus simple reste la fabrique
 * {@link PikoEnergyBlocks#cable}, dont le bloc fait tout cela.
 */
public interface EnergyCable {
    /** Le palier de ce cable : son debit, en FE par tick. */
    CableTier cableTier();

    /** Previent Piko qu'un cable a ete pose ou casse dans ce monde : les reseaux d'energie s'y reconstruiront. */
    static void networkChanged(Level level) {
        EnergyCableHook.hook.accept(level);
    }

    /** Reserve a Piko : ce que {@link #networkChanged} appelle. */
    static void installNetworkHook(Consumer<Level> hook) {
        EnergyCableHook.install(hook);
    }
}

package fr.piko.api.energy;

import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.world.level.Level;

/** Le crochet que Piko installe derriere {@link EnergyCable#networkChanged}. Rien a faire avant son installation. */
final class EnergyCableHook {
    static volatile Consumer<Level> hook = level -> {};
    private static boolean installed;

    private EnergyCableHook() {}

    static synchronized void install(Consumer<Level> installed) {
        if (EnergyCableHook.installed) {
            throw new IllegalStateException("Le crochet des cables d'energie de Piko est deja installe");
        }
        hook = Objects.requireNonNull(installed, "hook");
        EnergyCableHook.installed = true;
    }
}

package fr.piko.addon;

import com.mojang.logging.LogUtils;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.slf4j.Logger;

/**
 * Les appels de Piko vers le code d'un addon (rappels des registres de l'API) : une exception, ou une classe absente d'une dependance
 * facultative ({@link LinkageError}), est attrapee pour ne pas faire tomber le tick du serveur ni le rendu. Piko l'ecrit une fois
 * au journal par classe de rappel et par point d'appel, avec sa pile, rend le repli et continue. Le rappel est rappele la fois
 * suivante. Les autres {@link Error} (assertion, memoire, pile) ne sont pas attrapees.
 */
public final class AddonCalls {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger WARNINGS = new AtomicInteger();

    private AddonCalls() {}

    /** Lance le rappel ; une erreur d'addon est journalisee puis ignoree. */
    public static void run(Object callback, String what, Runnable call) {
        try {
            call.run();
        } catch (RuntimeException | LinkageError error) {
            warn(callback, what, error);
        }
    }

    /** La valeur du rappel, ou {@code fallback} si le rappel leve une erreur d'addon. */
    public static <T> T get(Object callback, String what, Supplier<T> call, T fallback) {
        try {
            return call.get();
        } catch (RuntimeException | LinkageError error) {
            warn(callback, what, error);
            return fallback;
        }
    }

    /** Le nombre d'avertissements ecrits depuis le demarrage (pour les tests). */
    public static int warnings() {
        return WARNINGS.get();
    }

    private static void warn(Object callback, String what, Throwable error) {
        String owner = callback == null ? "null" : callback instanceof Class<?> type ? type.getName() : callback.getClass().getName();
        if (WARNED.add(owner + "#" + what)) {
            WARNINGS.incrementAndGet();
            LOGGER.warn("Rappel d'addon {} ({}) ignore", owner, what, error);
        }
    }
}

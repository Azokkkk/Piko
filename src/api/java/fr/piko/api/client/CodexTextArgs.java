package fr.piko.api.client;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;

/**
 * Les arguments du texte d'un chapitre du Codex ({@code %s} de sa cle de langue), calcules a l'ouverture : une touche telle que le
 * joueur l'a reglee, une variante selon les mods charges... Cote client seulement.
 */
public final class CodexTextArgs {
    private static final Object[] NONE = new Object[0];
    private static final Map<ResourceLocation, Supplier<Object[]>> ARGS = new ConcurrentHashMap<>();

    /** Donne les arguments du chapitre {@code id} ; un second enregistrement remplace le premier. */
    public static void register(ResourceLocation id, Supplier<Object[]> args) {
        ARGS.put(id, args);
    }

    /** Les arguments du chapitre {@code id}, ou un tableau vide s'il n'en a pas. */
    public static Object[] get(ResourceLocation id) {
        Supplier<Object[]> args = ARGS.get(id);
        return args == null ? NONE : args.get();
    }

    private CodexTextArgs() {}
}

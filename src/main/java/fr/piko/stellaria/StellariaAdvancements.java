package fr.piko.stellaria;

import fr.piko.Piko;
import fr.piko.api.advancement.PikoAdvancements;
import net.minecraft.server.level.ServerPlayer;

/** Progres de Piko debloques par le code (critere « done » sans declencheur, voir PikoAdvancements.SPECIAL), par leur chemin dans l'espace piko. */
public final class StellariaAdvancements {
    public static final String CRITERION = PikoAdvancements.CRITERION;

    private StellariaAdvancements() {}

    /** Vrai si le joueur a deja ce progres : de quoi sauter un calcul qui ne servirait qu'a l'accorder. */
    public static boolean has(ServerPlayer player, String id) {
        return PikoAdvancements.has(player, Piko.id(id));
    }

    public static void award(ServerPlayer player, String id) {
        PikoAdvancements.award(player, Piko.id(id));
    }
}

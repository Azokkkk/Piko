package fr.piko.api.advancement;

import fr.piko.api.PikoApi;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Les progres accordes par le code, comme ceux de Piko (la victoire sur un boss, le coffre stellaire...), dans tout espace de noms.
 * Un tel progres a un critere {@value #CRITERION} sans declencheur ({@link #byCode()}) ; {@link #award} le remplit.
 */
public final class PikoAdvancements {
    /** Le nom du critere rempli par {@link #award}. */
    public static final String CRITERION = "done";
    /** La racine de l'arbre des progres de Piko : le parent d'un progres d'addon qui veut y apparaitre. */
    public static final ResourceLocation ROOT = PikoApi.id("piko");

    private PikoAdvancements() {}

    /** Le critere a mettre sous le nom {@value #CRITERION} d'un progres accorde par le code (datagen). */
    public static Criterion<ImpossibleTrigger.TriggerInstance> byCode() {
        return CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance());
    }

    /** Le joueur a-t-il ce progres ? Faux pour un progres inconnu du serveur. */
    public static boolean has(ServerPlayer player, ResourceLocation id) {
        AdvancementHolder holder = player.server.getAdvancements().get(id);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** Accorde ce progres au joueur (son critere {@value #CRITERION}). Un progres inconnu, ou sans ce critere, est ignore sans bruit. */
    public static void award(ServerPlayer player, ResourceLocation id) {
        AdvancementHolder holder = player.server.getAdvancements().get(id);
        if (holder != null) {
            player.getAdvancements().award(holder, CRITERION);
        }
    }
}

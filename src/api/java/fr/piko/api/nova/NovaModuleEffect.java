package fr.piko.api.nova;

import net.minecraft.world.entity.player.Player;

/**
 * La condition de cout et l'effet d'un module de l'armure Nova. Les deux methodes ont un comportement par defaut : on ne reecrit que
 * ce dont on a besoin.
 */
public interface NovaModuleEffect {
    /** Sans condition ni effet. Les effets des modules de Piko restent dans son code ; certains ont seulement une condition de cout. */
    NovaModuleEffect NONE = new NovaModuleEffect() {};

    /**
     * Le module tire-t-il de l'energie en ce moment ? Vrai par defaut. Le Vol de Piko ne tire qu'en vol, la Vitesse qu'en sprint.
     * Un module a 0 FE/t tourne tant que la piece a de l'energie, quelle que soit la reponse.
     */
    default boolean drawing(Player player) {
        return true;
    }

    /**
     * Appele cote serveur a chaque tour de l'armure (toutes les 5 ticks), pour chaque module d'addon du registre, avec le niveau total
     * qui tourne sur l'armure portee : 0 s'il n'est pas installe, desactive ou sans energie. C'est avec 0 qu'on retire ses modificateurs.
     */
    default void tick(Player player, int level) {}
}

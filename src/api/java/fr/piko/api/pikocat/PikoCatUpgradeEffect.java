package fr.piko.api.pikocat;

import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;

/**
 * L'effet d'une amelioration du PikoCat. Les deux methodes ne font rien par defaut : on ne reecrit que ce dont on a besoin. Elles sont
 * appelees cote serveur seulement, une fois par seconde, pour chaque amelioration d'addon du registre, meme absente du chat.
 */
public interface PikoCatUpgradeEffect {
    /** Sans effet (celles de Piko : leurs effets sont dans son code). */
    PikoCatUpgradeEffect NONE = new PikoCatUpgradeEffect() {};

    /**
     * Le chat est dans le monde : {@code level} est le niveau pose sur lui, 0 s'il n'a pas cette amelioration. C'est avec 0 qu'on retire
     * ce qu'on lui avait mis (un modificateur d'attribut, un effet).
     */
    default void tick(TamableAnimal cat, int level) {}

    /**
     * Pour chaque joueur : {@code level} est le niveau pose sur le chat assis sur son epaule, 0 s'il n'y a pas de chat, s'il dort
     * (K.O.) ou s'il n'a pas cette amelioration. Sur l'epaule, le chat n'est plus une entite : c'est le maitre qu'on modifie.
     */
    default void shoulderTick(Player owner, int level) {}
}

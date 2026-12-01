package fr.piko.stellaria.boss;

import fr.piko.Piko;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;

/**
 * Minecraft borne les PV max a 1 024 ({@code RangedAttribute} de {@code generic.max_health}, et {@code getMaxHealth()} est
 * final). Les PV des boss suivent le groupe : jusqu'a 3 600 pour l'Archonte a huit joueurs, 9 000 plus tard pour le dernier
 * boss (2 000 x 4,5). On releve donc la borne, par l'access transformer de {@code RangedAttribute.maxValue}.
 * <p>
 * Appele a la construction du mod, code commun : le serveur et le client bornent tous deux les attributs (le client borne les
 * valeurs recues avec le meme {@code RangedAttribute}). On ne fait que relever : AttributeFix ou Apothic Attributes ont pu
 * mettre une borne plus haute, on la garde.
 */
public final class BossHealthCap {
    public static final double MIN_CAP = 1_000_000;

    private BossHealthCap() {}

    public static void raise() {
        if (Attributes.MAX_HEALTH.value() instanceof RangedAttribute maxHealth) {
            maxHealth.maxValue = Math.max(maxHealth.maxValue, MIN_CAP);
        } else {
            // un autre mod a remplace l'attribut : on ne sait pas relever sa borne, les boss de groupe peuvent etre plafonnes
            Piko.LOGGER.warn("PV max : {} n'est pas un RangedAttribute, la borne des PV max n'est pas relevee (boss plafonnes ?)",
                    Attributes.MAX_HEALTH.value().getClass().getName());
        }
    }
}

package fr.piko.stellaria.boss.chronarch;

import fr.piko.Piko;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.EffectCure;

/**
 * La stase du Chronarque ({@code piko:stasis}) : le joueur fige ne marche plus et ne saute plus (vitesse et saut multiplies par 0). Rien ne
 * la soigne, ni le lait ni le totem : elle dure ce que le Chronarque a decide (80 ticks, 20 avec le sablier de cendre), ou jusqu'a ce qu'il
 * la retire. Les modificateurs d'attribut et l'effet passent aux clients tout seuls.
 */
public class StasisEffect extends MobEffect {
    /** Bleu pale, comme le givre. */
    public static final int COLOR = 0x8FD8FF;
    /** L'identifiant de ses deux modificateurs. */
    public static final ResourceLocation MODIFIER = Piko.id("stasis");

    public StasisEffect() {
        super(MobEffectCategory.HARMFUL, COLOR);
        addAttributeModifier(Attributes.MOVEMENT_SPEED, MODIFIER, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        addAttributeModifier(Attributes.JUMP_STRENGTH, MODIFIER, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    /** Aucun remede : ni le lait ni le totem (que NeoForge ajoute par defaut) ne retirent la stase. */
    @Override
    public void fillEffectCures(Set<EffectCure> cures, MobEffectInstance effectInstance) {}
}

package fr.piko.stellaria.boss;

import fr.piko.registry.PikoDamageTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Les degats d'astre : une part des PV max de la cible, qui passe l'armure, les enchantements, la resistance et le bouclier, et
 * l'invulnerabilite de 10 ticks qui suit un coup : frappee juste apres une eruption, la cible prend toute sa part et pas seulement l'ecart
 * avec le coup precedent (type {@link PikoDamageTypes#ASTRAL}). Un joueur en creatif ou en spectateur n'est pas touche, comme pour tout
 * degat, ni un joueur qui vient d'arriver.
 */
public final class AstralDamage {
    private AstralDamage() {}

    /** Frappe {@code target} de {@code share} de ses PV max, au nom de {@code boss} ; vrai si les degats ont porte. */
    public static boolean strike(Entity boss, LivingEntity target, float share) {
        var type = boss.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(PikoDamageTypes.ASTRAL);
        return target.hurt(new DamageSource(type, boss), share * target.getMaxHealth());
    }
}

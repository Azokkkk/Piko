package fr.piko.registry;

import fr.piko.Piko;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;

/** Types de degats de Piko (registre de donnees, ecrit par la generation des donnees) et leurs tags. */
public final class PikoDamageTypes {
    /**
     * Une execution : la mort d'un coup, hors des degats (les PV mis a zero puis {@code die()}). Piko ne s'en sert pas en jeu :
     * elle represente dans les tests les executions des autres mods.
     */
    public static final ResourceKey<DamageType> EXECUTION = ResourceKey.create(Registries.DAMAGE_TYPE, Piko.id("execution"));
    /**
     * Les executions, auxquelles les boss de Stellaria survivent (leur combat dure au moins 10 secondes, quel que soit
     * l'equipement) : {@link #EXECUTION}, et celle de l'affixe Executing d'Apotheosis si le mod est la.
     */
    public static final TagKey<DamageType> IS_EXECUTION = TagKey.create(Registries.DAMAGE_TYPE, Piko.id("is_execution"));
    /** L'execution d'Apotheosis : entree facultative du tag, le mod se charge aussi sans Apotheosis. */
    public static final ResourceLocation APOTHEOSIS_EXECUTE = ResourceLocation.fromNamespaceAndPath("apotheosis", "execute");

    /** Ce que la garde de l'abime absorbe en entier : les degats du decor, la meme liste que la MekaSuit (feu, lave, chute, wither...). */
    public static final TagKey<DamageType> ABYSSAL_GUARD_FULL = TagKey.create(Registries.DAMAGE_TYPE, Piko.id("abyssal_guard_full"));
    /** La magie, que la garde de l'abime absorbe en partie (la MekaSuit : la moitie, avec son module de purification). */
    public static final TagKey<DamageType> ABYSSAL_GUARD_MAGIC = TagKey.create(Registries.DAMAGE_TYPE, Piko.id("abyssal_guard_magic"));
    /** L'etiquette de la MekaSuit : entree facultative de {@link #ABYSSAL_GUARD_FULL}, Piko se charge aussi sans Mekanism. */
    public static final ResourceLocation MEKASUIT_ALWAYS_SUPPORTED = ResourceLocation.fromNamespaceAndPath("mekanism", "mekasuit_always_supported");

    /**
     * Les degats d'astre (l'Etoile mourante) : une part des PV max de la cible, qui passe l'armure, les enchantements, la resistance
     * et le bouclier. Jamais mis a l'echelle par la difficulte : la part annoncee est la part perdue.
     */
    public static final ResourceKey<DamageType> ASTRAL = ResourceKey.create(Registries.DAMAGE_TYPE, Piko.id("astral"));

    /**
     * L'eclat de la relique Contretemps : la part gardee des coups, rendue deux secondes plus tard, credite au joueur. Passe l'armure et
     * le delai d'invulnerabilite, sans recul.
     */
    public static final ResourceKey<DamageType> AFTERSTRIKE = ResourceKey.create(Registries.DAMAGE_TYPE, Piko.id("afterstrike"));

    private PikoDamageTypes() {}

    public static void bootstrap(BootstrapContext<DamageType> context) {
        context.register(EXECUTION, new DamageType("piko.execution", 0));
        context.register(ASTRAL, new DamageType("piko.astral", DamageScaling.NEVER, 0f));
        context.register(AFTERSTRIKE, new DamageType("piko.afterstrike", DamageScaling.NEVER, 0f));
    }
}

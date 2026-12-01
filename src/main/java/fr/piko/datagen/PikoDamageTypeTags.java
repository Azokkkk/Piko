package fr.piko.datagen;

import fr.piko.Piko;
import fr.piko.registry.PikoDamageTypes;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.DamageTypeTagsProvider;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/** Tags des types de degats de Piko. */
public class PikoDamageTypeTags extends DamageTypeTagsProvider {
    public PikoDamageTypeTags(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup, ExistingFileHelper files) {
        super(output, lookup, Piko.MOD_ID, files);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // l'affixe Executing d'Apotheosis tue d'un coup sous 10 a 25 % des PV, sans passer par hurt : les boss y survivent
        tag(PikoDamageTypes.IS_EXECUTION).add(PikoDamageTypes.EXECUTION).addOptional(PikoDamageTypes.APOTHEOSIS_EXECUTE);
        // garde de l'abime : la liste de mekanism:mekasuit_always_supported (Mekanism 10.7.19), plus cette etiquette si Mekanism est la
        tag(PikoDamageTypes.ABYSSAL_GUARD_FULL).add(DamageTypes.FALLING_ANVIL, DamageTypes.CACTUS, DamageTypes.CRAMMING, DamageTypes.DRAGON_BREATH,
                        DamageTypes.DRY_OUT, DamageTypes.FALL, DamageTypes.FALLING_BLOCK, DamageTypes.FLY_INTO_WALL, DamageTypes.GENERIC,
                        DamageTypes.HOT_FLOOR, DamageTypes.IN_FIRE, DamageTypes.IN_WALL, DamageTypes.LAVA, DamageTypes.LIGHTNING_BOLT,
                        DamageTypes.ON_FIRE, DamageTypes.SWEET_BERRY_BUSH, DamageTypes.WITHER, DamageTypes.FREEZE, DamageTypes.FALLING_STALACTITE,
                        DamageTypes.STALAGMITE, DamageTypes.SONIC_BOOM)
                .addOptionalTag(PikoDamageTypes.MEKASUIT_ALWAYS_SUPPORTED);
        // les degats d'astre passent tout ce qui protege : armure, enchantements, resistance, autres effets et bouclier ; et
        // l'invulnerabilite de 10 ticks qui suit un coup (l'embrasement part dans le tick d'une eruption, l'eclat peut suivre un coup), mais
        // pas celle des joueurs en creatif ni celle d'arrivee (pas bypasses_invulnerability)
        tag(DamageTypeTags.BYPASSES_ARMOR).add(PikoDamageTypes.ASTRAL);
        tag(DamageTypeTags.BYPASSES_ENCHANTMENTS).add(PikoDamageTypes.ASTRAL);
        tag(DamageTypeTags.BYPASSES_RESISTANCE).add(PikoDamageTypes.ASTRAL);
        tag(DamageTypeTags.BYPASSES_EFFECTS).add(PikoDamageTypes.ASTRAL);
        tag(DamageTypeTags.BYPASSES_SHIELD).add(PikoDamageTypes.ASTRAL);
        tag(DamageTypeTags.BYPASSES_COOLDOWN).add(PikoDamageTypes.ASTRAL);
        // l'eclat de Contretemps : les degats gardes ont deja passe l'armure ; il ne la compte pas deux fois, ignore le delai et ne repousse pas
        tag(DamageTypeTags.BYPASSES_ARMOR).add(PikoDamageTypes.AFTERSTRIKE);
        tag(DamageTypeTags.BYPASSES_COOLDOWN).add(PikoDamageTypes.AFTERSTRIKE);
        tag(DamageTypeTags.NO_KNOCKBACK).add(PikoDamageTypes.AFTERSTRIKE);
        tag(PikoDamageTypes.ABYSSAL_GUARD_MAGIC).add(DamageTypes.MAGIC, DamageTypes.INDIRECT_MAGIC);
    }
}

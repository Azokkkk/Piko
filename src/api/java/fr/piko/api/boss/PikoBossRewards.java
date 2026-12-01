package fr.piko.api.boss;

import fr.piko.api.PikoApi;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Les tables de butin des recompenses des boss de Stellaria. A la victoire, chaque participant tire sa propre part de la table de son
 * boss (contexte {@code minecraft:entity} : le boss, sa position, le joueur comme attaquant et dernier joueur a l'avoir frappe), en
 * plus de l'XP et du progres du boss. Un addon complete une table par un modificateur de butin global (NeoForge), ou la remplace par
 * un datapack.
 */
public final class PikoBossRewards {
    /** L'Archonte : son halo et son trophee. */
    public static final ResourceKey<LootTable> ARCHON = table("archon");
    /** Le Leviathan du neant : le coeur du neant et son trophee. */
    public static final ResourceKey<LootTable> VOID_LEVIATHAN = table("void_leviathan");
    /** L'Etoile mourante : son trophee. La relique Nova s'y ajoute par le code (la premiere victoire, puis une fois sur cinq), pas par la table. */
    public static final ResourceKey<LootTable> DYING_STAR = table("dying_star");
    /** Le Chronarque : son trophee. La relique Contretemps s'y ajoute par le code (la premiere victoire, puis une fois sur cinq), pas par la table. */
    public static final ResourceKey<LootTable> CHRONARCH = table("chronarch");
    /** Le Devoreur d'etoiles : son trophee. La relique Horizon s'y ajoute par le code (la premiere victoire, puis une fois sur cinq), pas par la table. */
    public static final ResourceKey<LootTable> STAR_DEVOURER = table("star_devourer");

    private PikoBossRewards() {}

    private static ResourceKey<LootTable> table(String boss) {
        return ResourceKey.create(Registries.LOOT_TABLE, PikoApi.id("boss_rewards/" + boss));
    }
}

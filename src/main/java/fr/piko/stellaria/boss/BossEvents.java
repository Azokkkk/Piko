package fr.piko.stellaria.boss;

import fr.piko.Piko;
import fr.piko.stellaria.entity.StellarSentinel;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Evenements communs des boss de Stellaria. */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class BossEvents {
    private BossEvents() {}

    /**
     * Plafonds de degats, sur le degat final (apres l'armure). En dernier (LOWEST), apres les mods qui augmentent les degats
     * (Apotheosis, Better Combat...) : sinon ils passeraient par-dessus le plafond.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof StellariaBoss boss) {
            // epuise, le boss subit le double (puis ses plafonds, doubles eux aussi, s'appliquent)
            event.setNewDamage(boss.capDamage(event.getSource(), event.getNewDamage() * boss.damageMultiplier()));
        }
    }

    /**
     * Ni butin ni objet d'un autre mod pour une sentinelle liee : elle ne laisse rien ({@code shouldDropLoot} ne coupe que sa table de
     * butin, et NeoForge envoie cet evenement dans tous les cas). Mystical Agriculture ajoute son essence d'inferium ici. En
     * dernier (LOWEST), apres les mods qui ajoutent des objets. Les boss (Archonte, Leviathan) gardent ce que les autres mods ajoutent
     * (Mystical, Apotheosis...) : leur table de butin est vide et Piko les recompense par {@link BossRewards} (decision du 23 novembre 2026).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        if (dropsNothing(event.getEntity())) {
            event.getDrops().clear();
        }
    }

    /** Vrai pour une sentinelle liee seulement : rien ne tombe a sa mort, pas meme ce qu'ajoute un autre mod. */
    static boolean dropsNothing(LivingEntity entity) {
        return entity instanceof StellarSentinel sentinel && sentinel.boundTo() != null;
    }
}

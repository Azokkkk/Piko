package fr.piko.armor;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Ce qu'une absorption avant l'armure (la Garde de l'abime, le bouclier energetique) epargne vraiment au joueur. Minecraft regarde apres
 * {@link LivingIncomingDamageEvent} le bouclier pare (un coup pare ne touche pas) et l'invulnerabilite qui suit un coup : pendant les
 * 10 premiers ticks, un coup ne passe que pour ce qu'il depasse le plus gros coup recu ({@code lastHurt}). Payer au-dela, c'est payer
 * des degats que le joueur n'aurait jamais pris.
 * <p>
 * Minecraft retient dans {@code lastHurt} le coup tel qu'il sort de l'evenement, donc reduit : apres un coup de 10 dont la garde laisse
 * 0,8, un second coup de 10 passerait pour 9,2 et se paierait une seconde fois. Sans la garde, il aurait ete rejete. On retient donc le
 * coup brut de chaque coup reduit qui touche, et on le remet dans {@code lastHurt} au coup suivant ({@link #restore}) : le plancher est
 * celui d'un joueur sans garde ni bouclier.
 */
public final class DamageWindow {
    /** Un coup reduit qui touche : son evenement, le coup brut et ce que Minecraft en retient dans {@code lastHurt}. */
    private record Landed(DamageContainer container, float raw, float kept) {}

    private static final Map<Player, Landed> LANDED = new WeakHashMap<>();

    private DamageWindow() {}

    /** Vrai pendant l'invulnerabilite qui suit un coup, pour un coup qui la respecte. */
    private static boolean cooldown(Player player, DamageSource source) {
        return player.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN);
    }

    /**
     * En tete de chaque gestionnaire : si le dernier coup qui a touche avait ete reduit, et que Minecraft en garde encore le montant
     * reduit pendant l'invulnerabilite, remet dans {@code lastHurt} le coup brut. Rien pour le coup en cours (meme evenement).
     */
    public static void restore(LivingIncomingDamageEvent event, Player player) {
        Landed landed = LANDED.get(player);
        if (landed == null || landed.container() == event.getContainer()) {
            return;
        }
        LANDED.remove(player);
        if (player.invulnerableTime > 10 && player.lastHurt == landed.kept() && landed.raw() > landed.kept()) {
            player.lastHurt = landed.raw();
        }
    }

    /**
     * La part de ce coup que Minecraft laisserait passer sans absorption : rien pour un coup pare au bouclier ; pendant
     * l'invulnerabilite, seulement ce qui depasse {@code lastHurt}. C'est tout ce qu'une absorption peut epargner, donc faire payer.
     */
    public static float above(Player player, DamageSource source, float amount) {
        if (player.isDamageSourceBlocked(source)) {
            return 0;
        }
        return Math.max(0, amount - (cooldown(player, source) ? player.lastHurt : 0));
    }

    /**
     * Retient que ce coup, brut {@code raw}, touche reduit a {@code passed}. Le bouclier, apres la garde sur le meme coup, garde le
     * coup brut qu'elle a vu.
     */
    public static void landed(LivingIncomingDamageEvent event, Player player, float raw, float passed) {
        Landed previous = LANDED.get(player);
        float first = previous != null && previous.container() == event.getContainer() ? previous.raw() : raw;
        LANDED.put(player, new Landed(event.getContainer(), first, passed));
    }

    /**
     * Annule un coup absorbe en entier, en posant ce qu'il aurait pose en touchant : l'invulnerabilite d'un coup recu (hors de la
     * fenetre) et {@code lastHurt}. Ainsi la lave (un coup par tick) ne se paie qu'une fois toutes les 10 ticks.
     */
    public static void cancel(LivingIncomingDamageEvent event, Player player, float amount) {
        if (!cooldown(player, event.getSource())) {
            player.invulnerableTime = event.getContainer().getPostAttackInvulnerabilityTicks();
        }
        player.lastHurt = amount;
        LANDED.remove(player);
        event.setCanceled(true);
    }
}

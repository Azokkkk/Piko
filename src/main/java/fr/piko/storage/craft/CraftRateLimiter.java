package fr.piko.storage.craft;

import fr.piko.Piko;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Cadence des demandes de fabrication, par joueur. Un client modifie peut envoyer des centaines de demandes par tick, et chacune
 * coute un parcours du reseau puis jusqu'a 20 000 noeuds de planificateur. Deux budgets separes de {@link #COOLDOWN_TICKS}
 * ticks : les demandes de plan et les lancements, pour que « Calculer » puis « Lancer » ne se refusent jamais l'un l'autre. Un
 * troisieme, de {@link #FILL_COOLDOWN_TICKS} tick, borne les remplissages du « + » de JEI vers le terminal de fabrication : chacun lit
 * tout le reseau ({@code counts()}, qui fusionne les disques sans cache). Ils sont lies au joueur et non au menu : rouvrir le terminal
 * sans fil ne les remet pas a zero. Reserve au fil principal du serveur.
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class CraftRateLimiter {
    /** Ticks entre deux demandes acceptees d'un meme joueur, pour chacun des deux budgets. */
    public static final int COOLDOWN_TICKS = 10;
    /** Ticks entre deux remplissages acceptes d'un meme joueur : un par tick au plus. */
    public static final int FILL_COOLDOWN_TICKS = 1;
    /** Ticks entre deux clics molette acceptes d'un meme joueur avec le terminal sans fil ({@code WirelessPick}) : chacun lit le reseau. */
    public static final int PICK_COOLDOWN_TICKS = 4;
    // heure de la derniere demande acceptee, par joueur
    private static final Map<UUID, Long> PLANS = new HashMap<>();
    private static final Map<UUID, Long> LAUNCHES = new HashMap<>();
    private static final Map<UUID, Long> FILLS = new HashMap<>();
    private static final Map<UUID, Long> PICKS = new HashMap<>();

    private CraftRateLimiter() {}

    /** Une demande de plan : vrai si elle est acceptee (la premiere l'est toujours), faux si elle doit etre ignoree. */
    public static boolean tryPlan(UUID player, long now) {
        return accept(PLANS, player, now, COOLDOWN_TICKS);
    }

    /** Un lancement de fabrication (bouton Lancer ou Ctrl + Maj + clic) : meme regle, budget a part. */
    public static boolean tryLaunch(UUID player, long now) {
        return accept(LAUNCHES, player, now, COOLDOWN_TICKS);
    }

    /** Un remplissage de la grille du terminal de fabrication par le « + » de JEI : un par tick et par joueur, budget a part. */
    public static boolean tryFill(UUID player, long now) {
        return accept(FILLS, player, now, FILL_COOLDOWN_TICKS);
    }

    /**
     * Un clic molette avec le terminal sans fil (prise dans le stock ou ouverture du plan) : un par {@link #PICK_COOLDOWN_TICKS} ticks et
     * par joueur, budget a part. Chacun lit le stock, et les motifs du reseau quand l'objet manque.
     */
    public static boolean tryPick(UUID player, long now) {
        return accept(PICKS, player, now, PICK_COOLDOWN_TICKS);
    }

    /**
     * L'heure n'est retenue que pour une demande acceptee : un refus ne repousse pas l'attente. Une heure qui recule (un autre
     * monde en solo, repris au meme joueur) ne bloque personne.
     */
    private static boolean accept(Map<UUID, Long> last, UUID player, long now, int cooldown) {
        Long before = last.get(player);
        if (before != null && now >= before && now - before < cooldown) {
            return false;
        }
        last.put(player, now);
        return true;
    }

    /** Efface les budgets d'un joueur. */
    public static void forget(UUID player) {
        PLANS.remove(player);
        LAUNCHES.remove(player);
        FILLS.remove(player);
        PICKS.remove(player);
    }

    /** Un joueur qui part ne laisse rien derriere lui : les tables ne grossissent pas avec les connexions. */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        forget(event.getEntity().getUUID());
    }
}

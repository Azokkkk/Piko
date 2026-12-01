package fr.piko.stellaria.boss.star;

import fr.piko.network.StarHeatPayload;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.boss.AstralDamage;
import fr.piko.stellaria.boss.BossCover;
import fr.piko.stellaria.boss.ParryItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * La chaleur des joueurs vises par l'Etoile : elle monte en ligne de vue (plus vite de pres), le voile du neant divise la montee par
 * deux, elle descend derriere un pilier de la Couronne (une muraille de pierre ne fait pas d'ombre), et a {@link #MAX} le joueur
 * s'embrase. Les valeurs sont par 20 ticks ; on les applique par pas de 10 ticks (la moitie). Les joueurs creatifs et spectateurs n'en
 * prennent jamais. Elle est sauvee avec l'Etoile ; un joueur deconnecte garde la sienne jusqu'au repos ou a la mort de l'Etoile.
 */
public final class StarHeat {
    /** Montee par 20 ticks en ligne de vue, et de pres (a {@link #CLOSE_RANGE} blocs ou moins). */
    public static final float EXPOSED = 3f;
    public static final float CLOSE = 6f;
    public static final int CLOSE_RANGE = 8;
    /** Descente par 20 ticks derriere un pilier. */
    public static final float SHADE = 8f;
    public static final float MAX = 100f;
    /** L'embrasement : une part des PV max (degats d'astre), puis du feu, puis la chaleur retombe. */
    public static final float IGNITE_SHARE = 0.35f;
    public static final int IGNITE_FIRE = 100;
    public static final float AFTER_IGNITE = 50f;
    /** La montee en ligne de vue double pendant la charge de la supernova. */
    public static final float CHARGING = 2f;
    /** Le voile du neant multiplie toute montee. */
    public static final float VEIL = 0.5f;

    private final DyingStar star;
    private final Map<UUID, Float> heat = new HashMap<>();
    /** Ce que chaque joueur a recu en dernier (pas sauve : apres un chargement ou un retour de deconnexion, le prochain pas renvoie tout). */
    private final Map<UUID, Float> sent = new HashMap<>();

    StarHeat(DyingStar star) {
        this.star = star;
    }

    public float heat(UUID player) {
        return heat.getOrDefault(player, 0f);
    }

    /** Ajoute de la chaleur : le voile en retire la moitie, elle plafonne a {@link #MAX} ou le joueur s'embrase. */
    public void add(ServerPlayer player, float amount) {
        if (exempt(player) || amount <= 0) {
            return;
        }
        float rise = ParryItems.has(player, PikoItems.VOID_VEIL.get()) ? amount * VEIL : amount;
        float value = Math.min(MAX, heat(player.getUUID()) + rise);
        heat.put(player.getUUID(), value);
        if (value >= MAX) {
            ignite(player);
        }
        notify(player);
    }

    /** Retire de la chaleur, jusqu'a zero. */
    public void cool(ServerPlayer player, float amount) {
        if (!heat.containsKey(player.getUUID())) {
            return;
        }
        heat.put(player.getUUID(), Math.max(0f, heat(player.getUUID()) - amount));
        notify(player);
    }

    /**
     * Un pas de {@code ticks} ticks (10 en jeu) pour les joueurs vises : montee en ligne de vue, descente a l'ombre. Un joueur connecte qui
     * n'est plus vise (mort, creatif, spectateur, hors de l'arene, dans une autre dimension) perd sa chaleur et sa jauge se cache ; un
     * joueur deconnecte la garde (sa jauge sera renvoyee a son retour), pour qu'une deconnexion ne remette pas la chaleur a zero.
     */
    public void tick(ServerLevel level, DyingStar star, List<ServerPlayer> targets, int ticks) {
        // pendant la charge de la supernova, la montee en ligne de vue double (pas l'ombre, pas les coups)
        float scale = ticks / 20f;
        float rise = star.charging() ? CHARGING : 1f;
        List<UUID> kept = targets.stream().filter(player -> !exempt(player) && player.isAlive()).map(ServerPlayer::getUUID).toList();
        for (UUID id : List.copyOf(heat.keySet())) {
            if (kept.contains(id)) {
                continue;
            }
            if (!online(level, id)) {
                sent.remove(id);
                continue;
            }
            heat.remove(id);
            if (sent.remove(id) != null) {
                hide(level, id);
            }
        }
        Vec3 from = star.getBoundingBox().getCenter();
        for (ServerPlayer player : targets) {
            if (!kept.contains(player.getUUID())) {
                continue;
            }
            Vec3 eye = player.getEyePosition();
            if (BossCover.sightBlocked(level, from, eye)) {
                cool(player, SHADE * scale);
            } else {
                add(player, (from.distanceToSqr(eye) <= (double) CLOSE_RANGE * CLOSE_RANGE ? CLOSE : EXPOSED) * scale * rise);
            }
        }
    }

    /** Cache la jauge du joueur, ou qu'il soit sur le serveur : un changement de dimension ou un portail ne doit pas la laisser affichee. */
    private static void hide(ServerLevel level, UUID id) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
        if (player != null) {
            PacketDistributor.sendToPlayer(player, new StarHeatPayload(0f, false));
        }
    }

    /** Le joueur est sur le serveur : dans la liste des joueurs, ou dans ce niveau (les joueurs des tests n'entrent que dans le niveau). */
    private static boolean online(ServerLevel level, UUID id) {
        return level.getServer().getPlayerList().getPlayer(id) != null || level.getPlayerByUUID(id) != null;
    }

    private static boolean exempt(ServerPlayer player) {
        return player.isCreative() || player.isSpectator();
    }

    /**
     * Degats d'astre (ils passent l'invulnerabilite qui suit un coup : l'embrasement part souvent dans le tick d'une eruption ou d'une
     * brulure), puis le feu, puis la chaleur retombe a {@link #AFTER_IGNITE}. Le joueur touche est en danger, comme pour toute attaque.
     */
    private void ignite(ServerPlayer player) {
        if (AstralDamage.strike(star, player, IGNITE_SHARE)) {
            star.markEndangered(player);
        }
        player.setRemainingFireTicks(IGNITE_FIRE);
        heat.put(player.getUUID(), AFTER_IGNITE);
    }

    /** Envoie la jauge au joueur quand elle a bouge d'au moins 1. */
    private void notify(ServerPlayer player) {
        float value = heat(player.getUUID());
        Float last = sent.get(player.getUUID());
        if (last == null || Math.abs(value - last) >= 1f) {
            sent.put(player.getUUID(), value);
            PacketDistributor.sendToPlayer(player, new StarHeatPayload(value, true));
        }
    }

    /** Efface toute la chaleur, sans rien envoyer. */
    public void reset() {
        heat.clear();
        sent.clear();
    }

    /** Repos, mort ou retrait de l'Etoile : les jauges se cachent, puis tout est efface. */
    void release(ServerLevel level) {
        for (UUID id : sent.keySet()) {
            hide(level, id);
        }
        reset();
    }

    public void save(CompoundTag tag) {
        CompoundTag saved = new CompoundTag();
        heat.forEach((id, value) -> saved.putFloat(id.toString(), value));
        tag.put("heat", saved);
    }

    public void load(CompoundTag tag) {
        reset();
        CompoundTag saved = tag.getCompound("heat");
        for (String key : saved.getAllKeys()) {
            try {
                heat.put(UUID.fromString(key), Math.clamp(saved.getFloat(key), 0f, MAX));
            } catch (IllegalArgumentException ignored) {
                // une cle qui n'est pas un identifiant : ignoree
            }
        }
    }
}

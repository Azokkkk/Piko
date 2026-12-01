package fr.piko.stellaria.boss;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * L'arene d'un boss de Stellaria : son point d'attache, le repos quand personne n'est la, le retour du boss s'il sort de son
 * arene et celui des participants tombes. Un objet par boss ; {@link StellariaBoss} lui delegue.
 */
final class BossArena {
    private final StellariaBoss boss;
    @Nullable
    private BlockPos home;
    /** Les PV max seront recalcules au prochain coup credite (apres un repos). */
    private boolean recountPending;
    private boolean resting;
    /** Dernier temps de jeu ou un joueur etait a 48 blocs (ou l'entree du boss dans le niveau). */
    private long lastSeen;
    /** Les joueurs en danger et le temps de jeu ou ils ne le sont plus (pas sauve : il ne dure que 200 ticks). */
    private final Map<UUID, Long> endangered = new HashMap<>();

    BossArena(StellariaBoss boss) {
        this.boss = boss;
    }

    /** Point d'attache : le boss y revient. Par defaut, la ou il est entre dans le niveau. */
    BlockPos home() {
        return home != null ? home : boss.blockPosition();
    }

    void setHome(BlockPos pos) {
        home = pos.immutable();
    }

    /** Le boss entre dans le niveau (cote serveur) : son point d'attache est la ou il entre, s'il n'en a pas. */
    void enter(long gameTime) {
        if (home == null) {
            home = boss.blockPosition();
        }
        lastSeen = gameTime;
    }

    boolean isResting() {
        return resting;
    }

    /** Un coup credite met fin au repos. */
    void wake() {
        resting = false;
    }

    /** Les PV max seront recalcules au prochain coup credite. */
    void recountOnNextHit() {
        recountPending = true;
    }

    /** Vrai une seule fois apres {@link #recountOnNextHit} : le groupe doit etre recompte maintenant. */
    boolean consumeRecount() {
        boolean pending = recountPending;
        recountPending = false;
        return pending;
    }

    /** Appele toutes les 20 ticks : sans joueur a 48 blocs depuis 600 ticks, le boss se met au repos. */
    void restIfAlone(long gameTime) {
        if (boss.countPlayersNearby() > 0) {
            lastSeen = gameTime;
        } else if (!resting && gameTime - lastSeen >= StellariaBoss.REST_DELAY) {
            boss.startRest();
        }
    }

    /**
     * Repos : retour au point d'attache, premiere phase, participants oublies ; le groupe sera recompte au prochain coup
     * credite. Le boss reste la et regagne 2 % de PV par seconde jusqu'a ce coup.
     */
    void startRest() {
        resting = true;
        boss.damage.clearParticipants();
        boss.setTarget(null);
        boss.resetPhase();
        boss.returnHome();
        boss.recountOnNextHit();
    }

    /** Ramene le boss a son point d'attache, sans elan. */
    void returnHome() {
        Vec3 pos = Vec3.atBottomCenterOf(home());
        boss.teleportTo(pos.x, pos.y, pos.z);
        boss.setDeltaMovement(Vec3.ZERO);
        boss.getNavigation().stop();
    }

    /** Coince dans un bloc, sous le monde ou trop loin de son point d'attache : le boss y revient. */
    void keepInArena() {
        double reach = boss.arenaRadius() + StellariaBoss.ESCAPE_MARGIN;
        if (boss.isInWall() || boss.getY() < boss.level().getMinBuildHeight()
                || boss.position().distanceToSqr(Vec3.atBottomCenterOf(home())) > reach * reach) {
            boss.returnHome();
        }
    }

    /** Ce joueur est en danger pendant {@link StellariaBoss#ENDANGERED_TICKS} ticks : le retour d'arene le ramene, sans en faire un participant. */
    void markEndangered(ServerPlayer player, long gameTime) {
        endangered.put(player.getUUID(), gameTime + StellariaBoss.ENDANGERED_TICKS);
    }

    /**
     * Appele toutes les 10 ticks : un participant, ou un joueur en danger ({@link #markEndangered}), tombe a plus de 16 blocs sous le
     * sol de l'arene, dans la colonne de l'arene (son rayon plus la marge du point d'attache, a l'horizontale), revient au point de
     * retour, avec 4 degats, Chute lente 3 s et Cecite 1 s. Qui descend ailleurs (un etage plus bas, une salle voisine, l'ile sous le
     * sanctuaire) n'est pas ramene. Les joueurs en creatif ou spectateur volent : on les laisse.
     */
    void checkParticipants(ServerLevel server) {
        long now = server.getGameTime();
        endangered.values().removeIf(end -> now >= end);
        for (UUID id : boss.participants()) {
            returnIfFallen(server, id);
        }
        // un participant deja ramene est remonte : il ne l'est pas deux fois
        for (UUID id : endangered.keySet()) {
            returnIfFallen(server, id);
        }
    }

    private void returnIfFallen(ServerLevel server, UUID id) {
        Vec3 center = Vec3.atBottomCenterOf(home());
        double reach = boss.arenaRadius() + StellariaBoss.ESCAPE_MARGIN;
        if (server.getPlayerByUUID(id) instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                && !player.isCreative() && player.getY() < boss.arenaFloorY() - StellariaBoss.FALL_DEPTH
                && Mth.lengthSquared(player.getX() - center.x, player.getZ() - center.z) <= reach * reach) {
            Vec3 target = Vec3.atBottomCenterOf(boss.returnPoint());
            player.teleportTo(server, target.x, target.y, target.z, player.getYRot(), player.getXRot());
            player.setDeltaMovement(Vec3.ZERO);
            player.resetFallDistance();
            // apres le retour : s'il en meurt, il tombe dans l'arene et pas au-dessus du vide. Les degats du vide passent
            // l'armure, les effets et l'invulnerabilite d'arrivee : toujours 4
            player.hurt(server.damageSources().fellOutOfWorld(), StellariaBoss.RETURN_DAMAGE);
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, StellariaBoss.RETURN_SLOW_FALLING));
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, StellariaBoss.RETURN_BLINDNESS));
        }
    }

    /**
     * Appele toutes les 20 ticks : un objet qui tombe a plus de 16 blocs sous le sol de l'arene, dans la meme colonne que les joueurs
     * ramenes ({@link #returnIfFallen} : le rayon plus la marge du point d'attache, a l'horizontale) et pas plus de
     * {@link StellariaBoss#ITEM_SEARCH_DEPTH} blocs plus bas, revient au point de retour, sans elan. Un objet pose (une ile plus basse, une
     * base, une tremie) ne bouge jamais ; ce qui tombe hors de la colonne non plus.
     */
    void returnFallenItems(ServerLevel server) {
        Vec3 center = Vec3.atBottomCenterOf(home());
        double reach = boss.arenaRadius() + StellariaBoss.ESCAPE_MARGIN;
        double limit = boss.arenaFloorY() - StellariaBoss.FALL_DEPTH;
        AABB box = new AABB(center.x - reach, limit - StellariaBoss.ITEM_SEARCH_DEPTH, center.z - reach, center.x + reach, limit,
                center.z + reach);
        Vec3 target = Vec3.atBottomCenterOf(boss.returnPoint());
        for (ItemEntity item : server.getEntitiesOfClass(ItemEntity.class, box)) {
            if (item.getY() < limit && !item.onGround() && Mth.lengthSquared(item.getX() - center.x, item.getZ() - center.z) <= reach * reach) {
                item.teleportTo(target.x, target.y, target.z);
                item.setDeltaMovement(Vec3.ZERO);
            }
        }
    }

    void save(CompoundTag tag) {
        if (home != null) {
            tag.putLong("home", home.asLong());
        }
        tag.putBoolean("recount", recountPending);
        tag.putBoolean("resting", resting);
    }

    void load(CompoundTag tag) {
        if (tag.contains("home")) {
            home = BlockPos.of(tag.getLong("home"));
        }
        recountPending = tag.getBoolean("recount");
        resting = tag.getBoolean("resting");
    }
}

package fr.piko.pikocat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

/**
 * Le rappel du PikoCat : a la demande (le sachet secoue, qui ramene aussi un chat assis) ou automatique (toutes les 2 s,
 * le chat qui suit doit etre charge pres de son maitre). Un chat dans un chunk decharge est attendu sous ticket, 10 s au plus.
 */
public final class PikoCatRecall {
    public static final TicketType<UUID> TICKET = TicketType.create("piko_pikocat", UUID::compareTo, 200);
    public static final int CHECK_INTERVAL = 40, TRAVEL_RADIUS = 16, NEAR_RADIUS = 48, TIMEOUT = 200, FAR_TELEPORT = 32, CALL_COOLDOWN = 200;
    private static final int TICKET_RADIUS = 2;

    /** Un rappel qui attend les entites d'un chunk ; le maitre est garde pour un joueur factice (absent de la liste des joueurs). */
    private record Pending(ServerPlayer owner, ResourceKey<Level> dimension, ChunkPos chunk, UUID catId, int deadline, boolean call) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final Map<UUID, ServerPlayer> SOON = new HashMap<>();
    // Maitres dont le chat est introuvable : le rappel automatique les laisse tranquilles jusqu'au prochain appel
    private static final Set<UUID> MISSING = new HashSet<>();

    private PikoCatRecall() {}

    /** Le geste du sachet : le chat vient, d'ou qu'il soit, meme assis. */
    public static void request(ServerPlayer owner) {
        MISSING.remove(owner.getUUID());
        recall(owner, true);
    }

    /** Le rappel automatique : un chat en poche ressort, un chat qui suit mais introuvable a moins de 48 blocs revient. */
    public static void check(ServerPlayer owner) {
        if (owner.isAlive() && !owner.isSpectator()) {
            recall(owner, false);
        }
    }

    /** Un rappel automatique au tick suivant (apres une teleportation, le joueur n'est pas encore arrive). */
    public static void checkSoon(ServerPlayer owner) {
        SOON.put(owner.getUUID(), owner);
    }

    public static boolean pending(UUID owner) {
        return PENDING.containsKey(owner);
    }

    /** Le chat est reapparu dans le monde : il n'est plus introuvable. */
    static void found(UUID owner) {
        MISSING.remove(owner);
    }

    /** Oublie tout rappel en cours pour ce maitre (connexion, deconnexion). */
    static void forget(UUID owner) {
        Pending pending = PENDING.remove(owner);
        if (pending != null) {
            dropTicket(pending.owner().server, pending);
        }
        SOON.remove(owner);
        MISSING.remove(owner);
    }

    /** Arret du serveur : rien ne doit survivre d'une partie a l'autre. */
    public static void clear() {
        PENDING.clear();
        SOON.clear();
        MISSING.clear();
    }

    private static void recall(ServerPlayer owner, boolean call) {
        UUID id = owner.getUUID();
        if (PENDING.containsKey(id)) {
            return;
        }
        PikoCatRecord record = PikoCatRegistry.get(owner.server).get(id).orElse(null);
        if (record == null) {
            if (call) {
                say(owner, "none");
            }
            return;
        }
        switch (record.state()) {
            case POCKET -> {
                PikoCat cat = PikoCatService.release(owner);
                if (call) {
                    if (cat == null) {
                        say(owner, "no_room");
                    } else {
                        standUp(cat);
                    }
                }
            }
            case SHOULDER -> {
                if (call) {
                    say(owner, "on_shoulder");
                }
            }
            case WORLD -> fromWorld(owner, record, call);
        }
    }

    private static void fromWorld(ServerPlayer owner, PikoCatRecord record, boolean call) {
        UUID id = owner.getUUID();
        if (!call && (record.sitting() || MISSING.contains(id))) {
            return;
        }
        ServerLevel level = owner.server.getLevel(record.dimension());
        if (level == null) {
            // Dimension absente (datapack retire) : la fiche est gardee, le maitre prevenu
            MISSING.add(id);
            if (call) {
                say(owner, "missing");
            }
            return;
        }
        if (level.getEntity(record.catId()) instanceof PikoCat cat) {
            if (call || cat.level() != owner.level() || cat.distanceTo(owner) >= NEAR_RADIUS) {
                arrive(cat, owner, call);
            }
            return;
        }
        ChunkPos chunk = new ChunkPos(record.pos());
        level.getChunkSource().addRegionTicket(TICKET, chunk, TICKET_RADIUS, id);
        PENDING.put(id, new Pending(owner, record.dimension(), chunk, record.catId(), owner.server.getTickCount() + TIMEOUT, call));
        if (call) {
            say(owner, "coming");
        }
    }

    /** Le chat accourt aux pieds du maitre ; appele, il se releve d'abord. */
    private static void arrive(PikoCat cat, ServerPlayer owner, boolean call) {
        if (call) {
            standUp(cat);
        }
        PikoCatService.bring(cat, owner);
    }

    private static void standUp(PikoCat cat) {
        cat.setOrderedToSit(false);
        cat.setInSittingPose(false);
    }

    /** Chaque tick serveur : les rappels demandes pour le tick suivant, puis ceux qui attendent un chunk. */
    public static void tick(MinecraftServer server) {
        if (!SOON.isEmpty()) {
            List<Map.Entry<UUID, ServerPlayer>> soon = new ArrayList<>(SOON.entrySet());
            SOON.clear();
            for (Map.Entry<UUID, ServerPlayer> entry : soon) {
                ServerPlayer owner = online(server, entry.getKey(), entry.getValue());
                if (owner != null) {
                    check(owner);
                }
            }
        }
        Iterator<Map.Entry<UUID, Pending>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Pending> entry = it.next();
            Pending pending = entry.getValue();
            ServerPlayer owner = online(server, entry.getKey(), pending.owner());
            ServerLevel level = server.getLevel(pending.dimension());
            if (owner == null || level == null) {
                it.remove();
                dropTicket(server, pending);
            } else if (level.getEntity(pending.catId()) instanceof PikoCat cat) {
                it.remove();
                dropTicket(server, pending);
                arrive(cat, owner, pending.call());
            } else if (entitiesLoaded(level, pending.chunk())) {
                // Chunk charge, chat absent (chunk efface, entite retiree par un autre mod) : on garde la fiche
                it.remove();
                dropTicket(server, pending);
                MISSING.add(entry.getKey());
                say(owner, "missing");
            } else if (server.getTickCount() >= pending.deadline()) {
                it.remove();
                dropTicket(server, pending);
                MISSING.add(entry.getKey());
                if (pending.call()) {
                    say(owner, "missing");
                }
            }
        }
    }

    /**
     * Les entites de toute la zone du ticket sont chargees (le chat a pu s'eloigner de sa derniere position connue avant que
     * son chunk ne se decharge).
     */
    private static boolean entitiesLoaded(ServerLevel level, ChunkPos center) {
        for (int dx = -TICKET_RADIUS; dx <= TICKET_RADIUS; dx++) {
            for (int dz = -TICKET_RADIUS; dz <= TICKET_RADIUS; dz++) {
                if (!level.areEntitiesLoaded(ChunkPos.asLong(center.x + dx, center.z + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void dropTicket(MinecraftServer server, Pending pending) {
        ServerLevel level = server.getLevel(pending.dimension());
        if (level != null) {
            level.getChunkSource().removeRegionTicket(TICKET, pending.chunk(), TICKET_RADIUS, pending.owner().getUUID());
        }
    }

    /** Le maitre en ligne : celui de la liste des joueurs, sinon celui qu'on connait s'il n'est ni parti ni retire (joueur factice). */
    @Nullable
    private static ServerPlayer online(MinecraftServer server, UUID id, ServerPlayer known) {
        ServerPlayer listed = server.getPlayerList().getPlayer(id);
        if (listed != null) {
            return listed;
        }
        return known.isRemoved() || known.hasDisconnected() ? null : known;
    }

    private static void say(ServerPlayer owner, String key) {
        owner.displayClientMessage(Component.translatable("message.piko.pikocat." + key), true);
    }
}

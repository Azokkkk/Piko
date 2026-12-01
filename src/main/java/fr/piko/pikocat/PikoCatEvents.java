package fr.piko.pikocat;

import fr.piko.Piko;
import fr.piko.network.PikoCatShoulderPayload;
import fr.piko.registry.PikoItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Cat;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Evenements du jeu pour le PikoCat : la croquette donnee a un chat vanilla, tout ce qui le garde aupres de son maitre, et l'epaule. */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class PikoCatEvents {
    // Le double accroupissement de chaque joueur en ligne (il fait descendre le chat de l'epaule)
    private static final Map<UUID, DoubleSneak> SNEAKS = new HashMap<>();

    private PikoCatEvents() {}

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Cat cat) || !event.getItemStack().is(PikoItems.STELLAR_KIBBLE.get())) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            if (player.isFakePlayer()) {
                return; // une machine ne transforme pas un chat, meme au nom de son maitre
            }
            InteractionResult result = PikoCatService.transform(cat, player, event.getItemStack());
            if (result.consumesAction()) {
                event.setCancellationResult(result);
                event.setCanceled(true);
            }
        } else if (event.getLevel().isClientSide && cat.isTame() && event.getEntity().getUUID().equals(cat.getOwnerUUID())) {
            // Client : le serveur decide ; on evite seulement que le chat vanilla s'assoie en attendant sa reponse
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------------------------------- jamais separes

    /** Le chat qui suit part en poche avant le changement de dimension (en dernier : si un autre mod l'annule, rien ne bouge). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTravel(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            PikoCatService.pocketFollower(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PikoCatRecall.check(player);
            PikoCatShoulderPayload.send(player);
        }
    }

    /** Teleportation lointaine (commande, perle, chorus) : en poche, et dehors des l'arrivee. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTeleport(EntityTeleportEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)
                && event.getPrev().distanceTo(event.getTarget()) > PikoCatRecall.FAR_TELEPORT) {
            PikoCatService.pocketFollower(player);
            PikoCatRecall.checkSoon(player);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PikoCatService.onLogin(player);
            PikoCatShoulderPayload.send(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PikoCatService.onLogout(player);
            SNEAKS.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PikoCatRecall.check(player);
            PikoCatShoulderPayload.send(player);
        }
    }

    /**
     * Chaque tick du joueur : le double accroupissement (descente de l'epaule) et les effets du chat qui y est ; toutes les 2 s,
     * decale par joueur pour ne pas tous les verifier au meme tick, le rappel automatique.
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        long now = player.serverLevel().getGameTime();
        if (SNEAKS.computeIfAbsent(player.getUUID(), id -> new DoubleSneak()).update(player.isShiftKeyDown(), now)) {
            PikoCatShoulder.dismount(player);
        }
        PikoCatShoulder.tick(player, now);
        if ((player.tickCount + player.getId()) % PikoCatRecall.CHECK_INTERVAL == 0) {
            PikoCatRecall.check(player);
        }
    }

    /** Les coussinets du chat sur l'epaule amortissent la chute. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            event.setDamageMultiplier(event.getDamageMultiplier() * PikoCatShoulder.fallMultiplier(player));
        }
    }

    /** Un joueur en voit un autre : il apprend s'il porte un PikoCat. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer tracker) {
            PikoCatShoulderPayload.sendTo(tracker, target);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        PikoCatRecall.tick(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PikoCatRecall.clear();
    }

    /** Jamais deux exemplaires : un double (fiche en poche ou sur l'epaule) n'entre pas dans le monde. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof PikoCat cat && !PikoCatService.shouldJoin(cat)) {
            event.setCanceled(true);
        }
    }
}

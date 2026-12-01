package fr.piko.pikocat;

import com.mojang.logging.LogUtils;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.StellariaAdvancements;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Ce qui fait naitre un PikoCat (croquette donnee a son chat, ou a un PikoCat sans maitre) et ce qui le tient au registre :
 * la poche (chat hors du monde, en NBT dans sa fiche), la sortie aux pieds du maitre, le suivi de sa position et les doublons.
 */
public final class PikoCatService {
    private static final Logger LOGGER = LogUtils.getLogger();

    private PikoCatService() {}

    /**
     * Une croquette donnee a son propre chat apprivoise le change en PikoCat : meme nom, meme maitre, meme position
     * assise. Refuse (PASS, rien de pris) pour un chat sauvage, celui d'un autre, ou si le joueur a deja un PikoCat.
     */
    public static InteractionResult transform(Cat cat, ServerPlayer player, ItemStack kibble) {
        if (!kibble.is(PikoItems.STELLAR_KIBBLE.get()) || !cat.isTame()) {
            return InteractionResult.PASS;
        }
        if (!player.getUUID().equals(cat.getOwnerUUID())) {
            player.displayClientMessage(Component.translatable("message.piko.pikocat.not_yours"), true);
            return InteractionResult.PASS;
        }
        if (refuseSecond(player)) {
            return InteractionResult.PASS;
        }
        ServerLevel level = player.serverLevel();
        PikoCat piko = PikoEntities.PIKOCAT.get().create(level);
        if (piko == null) {
            return InteractionResult.PASS;
        }
        piko.moveTo(cat.getX(), cat.getY(), cat.getZ(), cat.getYRot(), cat.getXRot());
        piko.setYHeadRot(cat.getYHeadRot());
        piko.tame(player);
        if (cat.hasCustomName()) {
            piko.setCustomName(cat.getCustomName());
            piko.setCustomNameVisible(cat.isCustomNameVisible());
        }
        piko.setOrderedToSit(cat.isOrderedToSit());
        piko.setInSittingPose(cat.isOrderedToSit());
        if (cat.isLeashed()) {
            cat.dropLeash(true, true);
        }
        level.addFreshEntity(piko);
        cat.discard();
        register(piko, player.getUUID());
        kibble.consume(1, player);
        celebrate(piko, player);
        return InteractionResult.CONSUME;
    }

    /** Un PikoCat sans maitre (oeuf d'apparition) devient celui du joueur, s'il n'en a pas deja un. */
    public static boolean adopt(PikoCat cat, ServerPlayer player, ItemStack kibble) {
        if (cat.isTame() || !kibble.is(PikoItems.STELLAR_KIBBLE.get()) || refuseSecond(player)) {
            return false;
        }
        cat.tame(player);
        register(cat, player.getUUID());
        kibble.consume(1, player);
        cat.level().broadcastEntityEvent(cat, PikoCat.EVENT_JOY);
        celebrate(cat, player);
        return true;
    }

    /** Inscrit (ou reinscrit) le chat au registre, dans le monde, a sa position. */
    public static void register(PikoCat cat, UUID owner) {
        if (cat.getServer() != null) {
            PikoCatRegistry.get(cat.getServer()).put(owner, snapshot(cat, PikoCatState.WORLD, null));
        }
    }

    /** La fiche du chat tel qu'il est : nom, position, assis, metier et ses donnees. */
    private static PikoCatRecord snapshot(PikoCat cat, PikoCatState state, @Nullable CompoundTag stored) {
        String name = cat.hasCustomName() ? cat.getCustomName().getString() : "";
        return new PikoCatRecord(cat.getUUID(), name, state, cat.level().dimension(), cat.blockPosition(), cat.isOrderedToSit(), stored,
                cat.job().id(), cat.job().save());
    }

    // ------------------------------------------------------------------------------------------- poche

    /**
     * Le chat quitte le monde (poche ou epaule) : tout son NBT va dans la fiche, puis il est retire. Faux sans maitre, ou si
     * la fiche de son maitre designe un autre chat.
     */
    public static boolean store(PikoCat cat, PikoCatState state) {
        UUID owner = cat.getOwnerUUID();
        MinecraftServer server = cat.getServer();
        if (owner == null || server == null || cat.isRemoved()) {
            return false;
        }
        PikoCatRegistry registry = PikoCatRegistry.get(server);
        Optional<PikoCatRecord> record = registry.get(owner);
        if (record.isPresent() && !record.get().catId().equals(cat.getUUID())) {
            return false;
        }
        cat.stopRiding();
        cat.ejectPassengers();
        if (cat.isLeashed()) {
            cat.dropLeash(true, true); // la laisse tombe la ou il etait : aucun objet perdu
        }
        CompoundTag nbt = new CompoundTag();
        if (!cat.save(nbt)) {
            return false;
        }
        registry.put(owner, snapshot(cat, state, nbt));
        cat.discard();
        registry.flush(server);
        return true;
    }

    /**
     * Fait sortir le chat de la poche (ou de l'epaule) aux pieds du maitre : null s'il n'y a pas la place (la fiche ne
     * change pas, on reessaiera). Un exemplaire deja charge est un reste perime : la fiche fait foi, il est retire.
     */
    @Nullable
    public static PikoCat release(ServerPlayer owner) {
        PikoCatRegistry registry = PikoCatRegistry.get(owner.server);
        PikoCatRecord record = registry.get(owner.getUUID()).orElse(null);
        if (record == null || record.state() == PikoCatState.WORLD || record.stored() == null) {
            return null;
        }
        ServerLevel level = owner.serverLevel();
        Vec3 spot = freeSpot(level, owner.blockPosition());
        if (spot == null) {
            return null;
        }
        Entity created = EntityType.create(record.stored(), level).orElse(null);
        if (!(created instanceof PikoCat cat)) {
            LOGGER.warn("PikoCat de {} illisible dans sa fiche : il reste en poche", owner.getGameProfile().getName());
            return null;
        }
        for (ServerLevel any : owner.server.getAllLevels()) {
            if (any.getEntity(record.catId()) instanceof PikoCat stale) {
                stale.discard();
            }
        }
        cat.moveTo(spot.x, spot.y, spot.z, owner.getYRot(), 0);
        cat.setDeltaMovement(Vec3.ZERO);
        cat.resetFallDistance();
        // La fiche passe dans le monde avant l'ajout, sinon le chat se prendrait pour un double
        registry.putReleased(owner.getUUID(), record.inWorld(level.dimension(), BlockPos.containing(spot), cat.isOrderedToSit()), record);
        if (!level.addFreshEntity(cat)) {
            registry.put(owner.getUUID(), record);
            return null;
        }
        return cat;
    }

    /**
     * La premiere place sure : aux pieds, puis dans l'anneau de rayon 1, puis 2 ; a la meme hauteur, un bloc plus haut ou plus
     * bas. DismountHelper donne la hauteur exacte du sol (tapis, dalle, neige) et refuse la lave, le feu ou le vide.
     */
    @Nullable
    private static Vec3 freeSpot(ServerLevel level, BlockPos feet) {
        for (int radius = 0; radius <= 2; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    for (int dy : new int[] {0, 1, -1}) {
                        Vec3 spot = DismountHelper.findSafeDismountLocation(PikoEntities.PIKOCAT.get(), level, feet.offset(dx, dy, dz), true);
                        if (spot != null) {
                            return spot;
                        }
                    }
                }
            }
        }
        return null;
    }

    /** Fait venir le chat aux pieds du maitre, d'ou qu'il soit (meme d'une autre dimension) : par la poche. */
    public static void bring(PikoCat cat, ServerPlayer owner) {
        if (store(cat, PikoCatState.POCKET)) {
            release(owner);
        }
    }

    // ------------------------------------------------------------------------------------------- suivi

    /** Met a jour la fiche d'un chat dans le monde (dimension, position, assis, nom, metier), si c'est bien lui qu'elle designe. */
    public static void track(PikoCat cat) {
        UUID owner = cat.getOwnerUUID();
        MinecraftServer server = cat.getServer();
        if (owner == null || server == null || cat.isRemoved()) {
            return;
        }
        PikoCatRegistry registry = PikoCatRegistry.get(server);
        registry.get(owner).filter(record -> record.catId().equals(cat.getUUID()) && record.state() == PikoCatState.WORLD).ifPresent(record -> {
            PikoCatRecord now = snapshot(cat, PikoCatState.WORLD, null);
            if (!now.equals(record)) {
                registry.put(owner, now);
            }
        });
    }

    /** Deconnexion : le chat qui le suit, a moins de 16 blocs, part dans sa poche. */
    public static void onLogout(ServerPlayer owner) {
        pocketFollower(owner);
        PikoCatRecall.forget(owner.getUUID());
    }

    /** Avant un voyage (deconnexion, changement de dimension, teleportation lointaine) : le chat qui suit, a moins de 16 blocs, part en poche. */
    public static void pocketFollower(ServerPlayer owner) {
        PikoCatRegistry.get(owner.server).get(owner.getUUID()).filter(record -> record.state() == PikoCatState.WORLD).ifPresent(record -> {
            if (owner.serverLevel().getEntity(record.catId()) instanceof PikoCat cat && !cat.isOrderedToSit()
                    && cat.distanceTo(owner) < PikoCatRecall.TRAVEL_RADIUS) {
                store(cat, PikoCatState.POCKET);
            }
        });
    }

    /** Connexion : le chat en poche ressort (s'il n'y a pas la place, le rappel automatique reessaiera). */
    public static void onLogin(ServerPlayer owner) {
        PikoCatRecall.forget(owner.getUUID());
        PikoCatRecord record = PikoCatRegistry.get(owner.server).get(owner.getUUID()).orElse(null);
        if (record == null) {
            return;
        }
        if (record.state() == PikoCatState.POCKET) {
            release(owner);
        } else if (record.state() == PikoCatState.WORLD && owner.server.getLevel(record.dimension()) == null) {
            owner.displayClientMessage(Component.translatable("message.piko.pikocat.missing"), false);
        }
    }

    /**
     * Un PikoCat entre dans le monde : faux pour un double (sa fiche le dit en poche ou sur l'epaule) ; celui que la fiche
     * ne designe pas redevient sans maitre, assis ; un chat sans fiche est inscrit.
     */
    public static boolean shouldJoin(PikoCat cat) {
        UUID owner = cat.getOwnerUUID();
        MinecraftServer server = cat.getServer();
        if (owner == null || server == null) {
            return true;
        }
        PikoCatRecord record = PikoCatRegistry.get(server).get(owner).orElse(null);
        if (record == null) {
            register(cat, owner);
            return true;
        }
        if (!record.catId().equals(cat.getUUID())) {
            cat.setOwnerUUID(null);
            cat.setTame(false, true);
            cat.setOrderedToSit(true);
            cat.setInSittingPose(true);
            return true;
        }
        if (record.state() != PikoCatState.WORLD) {
            LOGGER.warn("Double du PikoCat {} refuse (sa fiche le dit {})", cat.getUUID(), record.state());
            return false;
        }
        // Le voila (il a pu changer de dimension seul, par un portail) : sa fiche le suit
        PikoCatRegistry.get(server).put(owner, snapshot(cat, PikoCatState.WORLD, null));
        PikoCatRecall.found(owner);
        return true;
    }

    /** Tombe dans le vide : il revient pres de son maitre s'il est en ligne, sinon il l'attend dans sa poche. */
    public static void rescueFromVoid(PikoCat cat) {
        UUID owner = cat.getOwnerUUID();
        rescueFromVoid(cat, owner == null || cat.getServer() == null ? null : cat.getServer().getPlayerList().getPlayer(owner));
    }

    /** Le meme, avec le maitre en ligne deja trouve (null : hors ligne). Sans maitre, c'est la mort normale. */
    public static void rescueFromVoid(PikoCat cat, @Nullable ServerPlayer owner) {
        if (cat.getOwnerUUID() == null) {
            cat.kill();
        } else if (owner != null) {
            bring(cat, owner);
        } else if (!store(cat, PikoCatState.POCKET)) {
            cat.kill();
        }
    }

    // ------------------------------------------------------------------------------------------- utilitaires

    /** Rend un objet au joueur ; s'il n'a plus de place, l'objet tombe a ses pieds (jamais perdu). */
    public static void giveBack(Player player, ItemStack stack) {
        if (!stack.isEmpty()) {
            player.getInventory().placeItemBackInInventory(stack);
        }
    }

    /** Le nom affiche d'une fiche : celui donne au chat, ou « PikoCat ». */
    public static Component displayName(PikoCatRecord record) {
        return record.name().isEmpty() ? Component.translatable("entity.piko.pikocat") : Component.literal(record.name());
    }

    /** Un seul PikoCat par joueur : vrai (et le joueur est prevenu) s'il en a deja un. */
    private static boolean refuseSecond(ServerPlayer player) {
        Optional<PikoCatRecord> existing = PikoCatRegistry.get(player.server).get(player.getUUID());
        existing.ifPresent(record -> player.displayClientMessage(Component.translatable("message.piko.pikocat.already", displayName(record)), true));
        return existing.isPresent();
    }

    private static void celebrate(PikoCat cat, ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        level.playSound(null, cat.getX(), cat.getY(), cat.getZ(), SoundEvents.CAT_PURREOW, SoundSource.NEUTRAL, 1f, 1.25f);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, cat.getX(), cat.getY() + 0.4, cat.getZ(), 12, 0.35, 0.3, 0.35, 0);
        level.sendParticles(ParticleTypes.END_ROD, cat.getX(), cat.getY() + 0.4, cat.getZ(), 16, 0.25, 0.25, 0.25, 0.05);
        StellariaAdvancements.award(player, "pikocat");
    }
}

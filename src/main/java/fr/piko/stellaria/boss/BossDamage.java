package fr.piko.stellaria.boss;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import fr.piko.registry.PikoDamageTypes;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Les degats d'un boss de Stellaria : a qui on les credite, le delai par joueur, les plafonds par coup et par seconde, et les
 * participants. Un objet par boss ; {@link StellariaBoss} lui delegue.
 */
final class BossDamage {
    /** Fenetre glissante du plafond par seconde, en ticks. */
    private static final int CAP_WINDOW = 20;
    /** Cle de delai des degats d'effet sans source (feu, poison, wither) : aucun joueur ne l'a. */
    private static final UUID ENVIRONMENT = new UUID(0L, 0L);

    private final Set<UUID> participants = new LinkedHashSet<>();
    /** Dernier coup accepte, en temps de jeu, par cle de delai (joueur credite ou environnement). */
    private final Map<UUID, Long> lastHits = new HashMap<>();
    /** Degats finaux de la fenetre du plafond par seconde. */
    private final ArrayDeque<Spent> window = new ArrayDeque<>();

    /**
     * Le vrai joueur a qui revient un degat : l'attaquant s'il est joueur (coup direct ou projectile), le maitre d'un animal
     * apprivoise sinon. Rien pour un faux joueur, un joueur (ou un maitre) a plus de 48 blocs, un monstre sans maitre, un
     * projectile sans tireur ou un degat sans source.
     */
    @Nullable
    static UUID creditedPlayer(ServerLevel level, DamageSource source, Vec3 bossPos) {
        Entity entity = source.getEntity();
        Player player = null;
        if (entity instanceof ServerPlayer direct) {
            player = direct;
        } else if (entity instanceof OwnableEntity pet && pet.getOwnerUUID() != null) {
            player = level.getPlayerByUUID(pet.getOwnerUUID());
        }
        if (player == null || player.isFakePlayer()
                || player.position().distanceToSqr(bossPos) > (double) StellariaBoss.ARENA_RANGE * StellariaBoss.ARENA_RANGE) {
            return null;
        }
        return player.getUUID();
    }

    /** L'eclat de la relique Contretemps : credite au joueur, sans le delai de 10 ticks (qui n'est ni lu ni ecrit). Les plafonds restent. */
    static boolean ignoresDelay(DamageSource source) {
        return source.is(PikoDamageTypes.AFTERSTRIKE);
    }

    /** Un degat d'effet sans source ni projectile (feu, poison, wither) : il compte, sans participant. */
    private static boolean countsWithoutCredit(DamageSource source) {
        return source.getEntity() == null && source.getDirectEntity() == null
                && (source.is(DamageTypes.ON_FIRE) || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.WITHER));
    }

    /** Les vrais joueurs qui ont blesse le boss pendant ce combat, eux-memes ou par leur animal. */
    Set<UUID> participants() {
        return Collections.unmodifiableSet(participants);
    }

    void clearParticipants() {
        participants.clear();
    }

    /**
     * Regle de credit et delai par joueur : rend {@code null} pour un coup refuse (personne a qui le crediter, ou delai encore
     * pris), sinon la cle de delai prise, le joueur credite et si ce coup en fait un nouveau participant. {@code /kill} ne passe
     * pas par ici.
     */
    @Nullable
    Admission admit(ServerLevel level, DamageSource source, Vec3 bossPos, long now) {
        UUID credited = creditedPlayer(level, source, bossPos);
        UUID key = credited != null ? credited : countsWithoutCredit(source) ? ENVIRONMENT : null;
        if (key == null) {
            return null;
        }
        if (ignoresDelay(source)) {
            // l'eclat n'a pas de delai : lastHits reste intact, et reject() n'y touche pas non plus
            if (credited == null) {
                return null;
            }
            return new Admission(key, credited, participants.add(credited), false);
        }
        lastHits.values().removeIf(tick -> now - tick >= StellariaBoss.PLAYER_COOLDOWN);
        if (lastHits.containsKey(key)) {
            return null;
        }
        // le delai est pris avant super.hurt : un coup imbrique du meme joueur (un mod qui ajoute des degats depuis un
        // evenement de degats) le trouve deja pris ; il est rendu si le coup ne passe pas
        lastHits.put(key, now);
        // participant avant super.hurt : le coup fatal y appelle die(), et le premier coup d'un joueur peut etre celui-la
        boolean added = credited != null && participants.add(credited);
        return new Admission(key, credited, added, true);
    }

    /** Le coup admis n'est pas passe (super.hurt l'a refuse) : le delai est rendu, et le participant retire s'il etait nouveau. */
    void reject(Admission admission) {
        if (admission.tookDelay()) {
            lastHits.remove(admission.key());
        }
        if (admission.newParticipant()) {
            participants.remove(admission.credited());
        }
    }

    /**
     * Plafonne un degat final (apres l'armure) : au plus 5 % des PV max par coup et 10 % sur les 20 derniers ticks. {@code
     * maxHealth} est deja multiplie par le facteur des plafonds du boss. {@code /kill} et le vide ne sont ni plafonnes ni comptes.
     */
    float cap(DamageSource source, float amount, float maxHealth, long now) {
        if (amount <= 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        while (!window.isEmpty() && now - window.peekFirst().tick() >= CAP_WINDOW) {
            window.pollFirst();
        }
        float spent = 0;
        for (Spent hit : window) {
            spent += hit.amount();
        }
        float allowed = Math.max(0,
                Math.min(amount, Math.min(maxHealth * StellariaBoss.HIT_CAP, maxHealth * StellariaBoss.SECOND_CAP - spent)));
        if (allowed > 0) {
            window.addLast(new Spent(now, allowed));
        }
        return allowed;
    }

    void save(CompoundTag tag) {
        ListTag ids = new ListTag();
        for (UUID id : participants) {
            ids.add(NbtUtils.createUUID(id));
        }
        tag.put("participants", ids);
    }

    void load(CompoundTag tag) {
        participants.clear();
        for (Tag id : tag.getList("participants", Tag.TAG_INT_ARRAY)) {
            participants.add(NbtUtils.loadUUID(id));
        }
    }

    /** Un coup admis : sa cle de delai, le joueur credite (rien pour un degat d'effet) et si c'est un nouveau participant. */
    record Admission(UUID key, @Nullable UUID credited, boolean newParticipant, boolean tookDelay) {}

    private record Spent(long tick, float amount) {}
}

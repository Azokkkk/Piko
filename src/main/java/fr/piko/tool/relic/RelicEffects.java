package fr.piko.tool.relic;

import fr.piko.Piko;
import fr.piko.stellaria.boss.StellariaBoss;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import fr.piko.registry.PikoDamageTypes;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Les effets des reliques. Nova : un coup a pleine charge de l'epee qui la porte fait eclater le feu d'une etoile autour de la cible ; les
 * monstres hostiles a moins de {@link #NOVA_RADIUS} blocs en prennent une part des degats et brulent. Jamais un joueur, un animal, un
 * villageois ni un boss ; jamais un faux joueur (une machine).
 */
@EventBusSubscriber(modid = Piko.MOD_ID)
public final class RelicEffects {
    private RelicEffects() {}

    public static final double NOVA_RADIUS = 3.0;
    /** Part des degats faits a la cible que prend chaque monstre touche. */
    public static final float NOVA_SHARE = 0.4f;
    public static final int NOVA_FIRE_TICKS = 60;
    /** Ticks entre deux eclats d'un meme joueur. */
    public static final int NOVA_COOLDOWN = 30;
    /** Force d'attaque minimale d'un coup charge. */
    public static final float CHARGED = 0.9f;

    /** Le coup que le joueur vient de porter : la cible, le tick et s'il etait charge (la force est remise a zero par le coup). */
    private record Swing(int target, long tick, boolean charged) {}

    private static final Map<UUID, Swing> SWINGS = new HashMap<>();
    private static final Map<UUID, Long> LAST_BURST = new HashMap<>();

    /** Avant le coup : la force d'attaque est encore intacte. */
    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        if (Relics.of(player.getMainHandItem()).orElse(null) != Relic.NOVA) {
            SWINGS.remove(player.getUUID());
            return;
        }
        SWINGS.put(player.getUUID(), new Swing(event.getTarget().getId(), player.level().getGameTime(),
                player.getAttackStrengthScale(0.5f) >= CHARGED));
    }

    /** Apres le coup : la cible a pris ses degats, l'eclat en rend une part aux monstres voisins. */
    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        LivingEntity target = event.getEntity();
        if (!source.is(DamageTypes.PLAYER_ATTACK) || !(source.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        Relic held = Relics.of(player.getMainHandItem()).orElse(null);
        if (held == Relic.HORIZON) {
            if (!(target instanceof Player)) {
                horizonHit(player, target, event.getNewDamage(), level.getGameTime());
            }
            return;
        }
        if (held == Relic.AFTERSTRIKE) {
            if (!(target instanceof Player) && target.isAlive() && event.getNewDamage() > 0) {
                storeAfterstrike(player, target, event.getNewDamage() * AFTERSTRIKE_SHARE);
            }
            return;
        }
        Swing swing = SWINGS.remove(player.getUUID());
        long now = level.getGameTime();
        if (swing == null || !swing.charged() || swing.target() != target.getId() || swing.tick() != now) {
            return;
        }
        Long last = LAST_BURST.get(player.getUUID());
        if (last != null && now - last < NOVA_COOLDOWN || Relics.of(player.getMainHandItem()).orElse(null) != Relic.NOVA) {
            return;
        }
        float share = event.getNewDamage() * NOVA_SHARE;
        if (burst(level, player, target, share)) {
            LAST_BURST.put(player.getUUID(), now);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SWINGS.remove(event.getEntity().getUUID());
        LAST_BURST.remove(event.getEntity().getUUID());
        MARKS.remove(event.getEntity().getUUID());
        COUNTS.remove(event.getEntity().getUUID());
    }

    // ---- Contretemps ----

    /** Part des degats finaux de chaque coup que garde la marque. */
    public static final float AFTERSTRIKE_SHARE = 0.3f;
    /** Ticks entre l'ouverture d'une marque et son eclat. */
    public static final int AFTERSTRIKE_DELAY = 40;
    /** Ticks entre deux pas des particules du cadran. */
    private static final int DIAL_STEP = 5;
    private static final int DIAL_POINTS = 12;

    /** Une marque : le niveau de la cible, le tick d'ouverture et la somme gardee. */
    private record Mark(ResourceKey<Level> level, long opened, float stored) {}

    /** Les marques par joueur, puis par cible. */
    private static final Map<UUID, Map<UUID, Mark>> MARKS = new HashMap<>();

    /** La somme gardee sur la cible par ce joueur ; 0 sans marque (pour les tests). */
    public static float afterstrikeMark(ServerPlayer player, LivingEntity target) {
        Map<UUID, Mark> marks = MARKS.get(player.getUUID());
        Mark mark = marks == null ? null : marks.get(target.getUUID());
        return mark == null ? 0f : mark.stored();
    }

    /** Le chemin du coup : ouvre la marque de ce joueur sur cette cible, ou la remplit si elle est ouverte. */
    public static void storeAfterstrike(ServerPlayer player, LivingEntity target, float amount) {
        if (amount <= 0 || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        Map<UUID, Mark> marks = MARKS.computeIfAbsent(player.getUUID(), id -> new HashMap<>());
        Mark open = marks.get(target.getUUID());
        marks.put(target.getUUID(), open == null ? new Mark(level.dimension(), level.getGameTime(), amount)
                : new Mark(open.level(), open.opened(), open.stored() + amount));
    }

    /** Chaque tick : les marques de Contretemps (leurs eclats et leurs particules), puis les puits d'Horizon. */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        tickMarks(event.getServer());
        tickWells(event.getServer());
    }

    private static void tickMarks(MinecraftServer server) {
        if (MARKS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Map<UUID, Mark>>> owners = MARKS.entrySet().iterator();
        while (owners.hasNext()) {
            Map.Entry<UUID, Map<UUID, Mark>> holder = owners.next();
            Iterator<Map.Entry<UUID, Mark>> marks = holder.getValue().entrySet().iterator();
            while (marks.hasNext()) {
                Map.Entry<UUID, Mark> entry = marks.next();
                Mark mark = entry.getValue();
                ServerLevel level = server.getLevel(mark.level());
                Entity target = level == null ? null : level.getEntity(entry.getKey());
                // le joueur doit etre encore dans le niveau de la cible (un joueur de test entre par addNewPlayer n'est pas dans la liste du serveur)
                Player owner = level == null ? null : level.getPlayerByUUID(holder.getKey());
                if (level == null || owner == null || !(target instanceof LivingEntity living) || !living.isAlive()) {
                    marks.remove();
                    continue;
                }
                long age = level.getGameTime() - mark.opened();
                if (age >= AFTERSTRIKE_DELAY) {
                    marks.remove();
                    living.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                            .getHolderOrThrow(PikoDamageTypes.AFTERSTRIKE), owner), mark.stored());
                    level.sendParticles(ParticleTypes.END_ROD, living.getX(), living.getY(0.5), living.getZ(), 16, 0.4, 0.5, 0.4, 0.08);
                } else if (age % DIAL_STEP == 0) {
                    dial(level, living, age);
                }
            }
            if (holder.getValue().isEmpty()) {
                owners.remove();
            }
        }
    }

    /** Le cadran autour de la cible : 12 points en anneau, et une etincelle qui fait le tour avec le temps restant. */
    private static void dial(ServerLevel level, LivingEntity target, long age) {
        double radius = target.getBbWidth() * 0.5 + 0.6;
        double y = target.getY(0.5);
        for (int i = 0; i < DIAL_POINTS; i++) {
            double angle = Math.PI * 2 * i / DIAL_POINTS;
            level.sendParticles(ParticleTypes.END_ROD, target.getX() + Math.sin(angle) * radius, y, target.getZ() - Math.cos(angle) * radius,
                    1, 0, 0, 0, 0);
        }
        double hand = Math.PI * 2 * age / AFTERSTRIKE_DELAY;
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX() + Math.sin(hand) * radius, y, target.getZ() - Math.cos(hand) * radius,
                1, 0, 0, 0, 0);
    }

    // ---- Horizon ----

    /** Part des degats finaux de chaque coup que le joueur regagne en PV. */
    public static final float HORIZON_HEAL_SHARE = 0.10f;
    /** PV regagnes au plus par coup. */
    public static final float HORIZON_HEAL_CAP = 4f;
    /** Le puits s'ouvre au dixieme coup. */
    public static final int HORIZON_HITS = 10;
    /** Ticks sans frapper apres lesquels le compte repart de zero. */
    public static final int HORIZON_RESET = 200;
    /** Rayon du puits autour de la cible, en blocs. */
    public static final double HORIZON_RADIUS = 6.0;
    /** Duree de l'attraction, en ticks. */
    public static final int HORIZON_PULL_TICKS = 20;
    /** Vitesse horizontale de l'attraction, par tick. */
    public static final double HORIZON_PULL = 0.25;
    /** Duree de la Lenteur donnee aux monstres attires, en ticks. */
    public static final int HORIZON_SLOW_TICKS = 60;
    /** Amplificateur de cette Lenteur (1 : Lenteur II). */
    public static final int HORIZON_SLOW_LEVEL = 1;
    /** Ticks entre deux gerbes de particules, et nombre de points de la spirale. */
    private static final int HORIZON_SPIRAL_STEP = 2;
    private static final int HORIZON_SPIRAL_POINTS = 16;
    /** Sous cette distance de la cible, un monstre attire n'est plus pousse (il ne depasse pas le centre). */
    private static final double HORIZON_STOP = 1.0;

    /** Le compte des coups d'un joueur : leur nombre et le tick du dernier. */
    private record Count(int hits, long last) {}

    /** Un puits : le niveau, le joueur qui l'a ouvert, la cible (son centre), le tick de fin et les monstres attires (pris a l'ouverture). */
    private record Well(ResourceKey<Level> level, UUID owner, UUID target, long until, Set<UUID> pulled) {}

    private static final Map<UUID, Count> COUNTS = new HashMap<>();
    private static final List<Well> WELLS = new ArrayList<>();

    /** Le compte en cours de ce joueur ; 0 s'il n'a pas frappe depuis {@link #HORIZON_RESET} ticks (pour les tests). */
    public static int horizonCount(ServerPlayer player) {
        Count count = COUNTS.get(player.getUUID());
        if (count == null) {
            return 0;
        }
        if (player.level().getGameTime() > count.last() + HORIZON_RESET) {
            COUNTS.remove(player.getUUID());
            return 0;
        }
        return count.hits();
    }

    /** Un coup d'Horizon : le soin, puis le compte ; le dixieme coup ouvre le puits et remet le compte a zero. */
    private static void horizonHit(ServerPlayer player, LivingEntity target, float damage, long now) {
        float heal = Math.min(HORIZON_HEAL_CAP, damage * HORIZON_HEAL_SHARE);
        if (heal > 0) {
            player.heal(heal);
        }
        Count count = COUNTS.get(player.getUUID());
        int hits = count == null || now > count.last() + HORIZON_RESET ? 1 : count.hits() + 1;
        if (hits >= HORIZON_HITS) {
            COUNTS.remove(player.getUUID());
            openWell(player, target);
        } else {
            COUNTS.put(player.getUUID(), new Count(hits, now));
        }
    }

    /** Ce que le puits n'attire pas : un joueur, un boss, et tout ce qui n'est pas un monstre hostile (animal, villageois, golem). */
    public static boolean wellImmune(Entity entity) {
        return entity instanceof Player || entity instanceof StellariaBoss || entity.getType().is(Tags.EntityTypes.BOSSES) || !(entity instanceof Enemy);
    }

    /** Ouvre un puits sur la cible : les monstres a {@link #HORIZON_RADIUS} blocs ou moins sont pris a cet instant, ralentis, et attires pendant 20 ticks. */
    public static void openWell(ServerPlayer player, LivingEntity target) {
        if (!(target.level() instanceof ServerLevel level)) {
            return;
        }
        Set<UUID> pulled = new HashSet<>();
        double radiusSqr = HORIZON_RADIUS * HORIZON_RADIUS;
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(HORIZON_RADIUS))) {
            if (near != target && near.isAlive() && !wellImmune(near) && near.distanceToSqr(target) <= radiusSqr) {
                pulled.add(near.getUUID());
                near.addEffect(slowness());
            }
        }
        if (!wellImmune(target)) {
            target.addEffect(slowness());
        }
        WELLS.removeIf(well -> well.owner().equals(player.getUUID()) && well.target().equals(target.getUUID()));
        WELLS.add(new Well(level.dimension(), player.getUUID(), target.getUUID(), level.getGameTime() + HORIZON_PULL_TICKS, pulled));
        // un anneau d'encre a l'ouverture ; le son est celui du jeu de base (les sons du Devoreur arrivent avec la tache des sons)
        for (int i = 0; i < 24; i++) {
            double angle = Math.PI * 2 * i / 24;
            level.sendParticles(ParticleTypes.SQUID_INK, target.getX() + Math.sin(angle) * 1.2, target.getY(0.5), target.getZ() - Math.cos(angle) * 1.2,
                    1, 0, 0, 0, 0.02);
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.6f, 1.6f);
    }

    private static MobEffectInstance slowness() {
        return new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HORIZON_SLOW_TICKS, HORIZON_SLOW_LEVEL);
    }

    /** Les puits : chaque tick, les attires sont pousses vers le centre. Un centre absent ou mort, ou un joueur parti, ferme le puits. */
    private static void tickWells(MinecraftServer server) {
        Iterator<Well> wells = WELLS.iterator();
        while (wells.hasNext()) {
            Well well = wells.next();
            ServerLevel level = server.getLevel(well.level());
            Entity centre = level == null ? null : level.getEntity(well.target());
            // le joueur doit etre encore dans le niveau (un joueur de test entre par addNewPlayer n'est pas dans la liste du serveur)
            Player owner = level == null ? null : level.getPlayerByUUID(well.owner());
            if (level == null || owner == null || !(centre instanceof LivingEntity middle) || !middle.isAlive() || level.getGameTime() >= well.until()) {
                wells.remove();
                continue;
            }
            for (UUID id : well.pulled()) {
                if (level.getEntity(id) instanceof LivingEntity monster && monster.isAlive()) {
                    pull(monster, middle);
                }
            }
            long age = level.getGameTime() - (well.until() - HORIZON_PULL_TICKS);
            if (age % HORIZON_SPIRAL_STEP == 0) {
                spiral(level, middle, age);
            }
        }
    }

    /** Une vitesse horizontale de {@link #HORIZON_PULL} vers la position actuelle du centre ; la vitesse verticale ne change pas. */
    private static void pull(LivingEntity monster, LivingEntity centre) {
        double dx = centre.getX() - monster.getX(), dz = centre.getZ() - monster.getZ();
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < HORIZON_STOP) {
            return;
        }
        monster.setDeltaMovement(dx / length * HORIZON_PULL, monster.getDeltaMovement().y, dz / length * HORIZON_PULL);
        monster.hurtMarked = true;
    }

    /** 16 points en spirale qui convergent vers le centre, et que le temps fait tourner. */
    private static void spiral(ServerLevel level, LivingEntity centre, long age) {
        for (int i = 0; i < HORIZON_SPIRAL_POINTS; i++) {
            double t = (double) i / HORIZON_SPIRAL_POINTS;
            double radius = HORIZON_RADIUS * (1 - t) + 0.3;
            double angle = Math.PI * 3 * t + age * 0.35;
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, centre.getX() + Math.sin(angle) * radius, centre.getY(0.2 + 0.4 * t),
                    centre.getZ() - Math.cos(angle) * radius, 1, 0, 0, 0, 0);
        }
    }

    /** Eclate autour de la cible ; vrai si au moins un monstre est touche. L'indirect_magic ne declenche aucun nouvel eclat et passe l'armure. */
    private static boolean burst(ServerLevel level, ServerPlayer player, LivingEntity target, float amount) {
        DamageSource burst = level.damageSources().indirectMagic(player, player);
        boolean hit = false;
        double radiusSqr = NOVA_RADIUS * NOVA_RADIUS;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(NOVA_RADIUS))) {
            if (victim == target || !victim.isAlive() || !isMonster(victim) || victim.distanceToSqr(target) > radiusSqr) {
                continue;
            }
            victim.hurt(burst, amount);
            victim.igniteForSeconds(NOVA_FIRE_TICKS / 20f);
            level.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(0.5), victim.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
            hit = true;
        }
        if (hit) {
            level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY(0.5), target.getZ(), 24, 1.2, 0.6, 1.2, 0.05);
        }
        return hit;
    }

    /** Un monstre hostile ; pas un boss (ses aides, eux, sont touches). */
    private static boolean isMonster(Entity entity) {
        return entity instanceof Enemy && !(entity instanceof StellariaBoss);
    }
}

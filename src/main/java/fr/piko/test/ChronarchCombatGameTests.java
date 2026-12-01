package fr.piko.test;

import static fr.piko.test.BossTestKit.fighterAt;
import static fr.piko.test.BossTestKit.forceChunks;
import static fr.piko.test.BossTestKit.orCleanUp;
import static fr.piko.test.BossTestKit.sturdy;
import static fr.piko.test.ChronarchTestKit.build;
import static fr.piko.test.ChronarchTestKit.clear;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEffects;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.HourMarkBlock;
import fr.piko.stellaria.boss.chronarch.Chronarch;
import fr.piko.stellaria.boss.chronarch.ChronarchMoves;
import fr.piko.stellaria.boss.chronarch.DialHand;
import fr.piko.stellaria.boss.chronarch.DialHands;
import fr.piko.stellaria.boss.chronarch.DialSummon;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Les attaques du Chronarque : les aiguilles qui balaient le Cadran (on les saute, un trou ne protege pas), leur vitesse selon la phase,
 * les aiguilles affichees (jamais sauvees, elles disparaissent sans leur Chronarque), le balancier au corps a corps, l'eveil sans
 * attaque, la sonnerie des heures et la stase. Le niveau de test n'est pas Stellaria : on pose le Cadran par sa fonction de pose, tres haut
 * au-dessus du test, et chaque test qui le pose a son propre {@code batch}. Les angles se comptent comme {@link DialLayout#angleOf} : 0 au
 * nord, l'est a pi / 2.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class ChronarchCombatGameTests {
    /** L'est vu du centre : un quart de tour apres le nord. */
    private static final float EAST = Mth.HALF_PI;
    /**
     * 5 blocs au-dessus du niveau ou l'on se tient, en l'air : sur le Cadran (la sonnerie, la stase et minuit y frappent), mais l'aiguille
     * passe sous lui et le balancier ne l'atteint pas.
     */
    private static final double AIR = 5;
    /** Un delai que rien n'atteint pendant un test : ni sonnerie ni stase d'elles-memes. */
    private static final int QUIET = 100_000;

    /**
     * Le combat d'un test : le Cadran, les chunks forces autour, le Chronarque et les joueurs entres dans le niveau. Tout se retire par
     * {@link #cleanUp}, meme a moitie pose : chaque etape de mise en place nettoie elle-meme si elle echoue.
     */
    private static final class Fight {
        final GameTestHelper helper;
        final ServerLevel level;
        final BlockPos center;
        final List<TestPlayer> joined = new ArrayList<>();
        @Nullable
        Chronarch chronarch;

        Fight(GameTestHelper helper) {
            this.helper = helper;
            this.level = helper.getLevel();
            this.center = ChronarchTestKit.center(helper);
        }

        /** Fait {@code step} ; s'il echoue, tout est retire avant que l'erreur ne remonte. */
        void guard(Runnable step) {
            orCleanUp(this::cleanUp, step);
        }

        /** Pose le Cadran, force les chunks autour et fait descendre le Chronarque sur son socle. */
        Chronarch open() {
            guard(() -> {
                build(level, center);
                forceChunks(level, center, 2, true);
                chronarch = DialSummon.summon(level, DialLayout.socle(center));
                helper.assertTrue(chronarch.isAlive(), "le Chronarque est descendu");
            });
            return chronarch;
        }

        /** Un vrai joueur entre dans le niveau en {@code at}, en survie, sorti de son invulnerabilite d'arrivee, au sol ou en l'air. */
        TestPlayer fighter(String name, Vec3 at, boolean onGround) {
            TestPlayer[] made = new TestPlayer[1];
            guard(() -> {
                made[0] = fighterAt(helper, name, at);
                joined.add(made[0]);
                made[0].setOnGround(onGround);
            });
            return made[0];
        }

        /** Le niveau ou l'on se tient : un bloc au-dessus du disque. */
        int standY() {
            return center.getY() + 1;
        }

        /** Le point a l'angle {@code angle} et a {@code radius} blocs du milieu du bloc central, {@code rise} blocs au-dessus du niveau ou l'on se tient. */
        Vec3 spot(float angle, double radius, double rise) {
            return DialLayout.at(center, angle, radius).add(0, rise, 0);
        }

        /** Retire les joueurs, le Chronarque et ses aiguilles, le Cadran, et libere les chunks. Plusieurs appels ne font rien de plus. */
        void cleanUp() {
            joined.forEach(TestPlayer::leave);
            if (chronarch != null) {
                chronarch.discard();
            }
            level.getEntitiesOfClass(DialHand.class, new AABB(center).inflate(DialLayout.RADIUS + 4)).forEach(Entity::discard);
            clear(level, center);
            forceChunks(level, center, 2, false);
        }
    }

    /** Un joueur de test hors du niveau (on lui passe les aiguilles a la main), en survie, sorti de son invulnerabilite, au sol ou en l'air. */
    private static TestPlayer standing(GameTestHelper helper, String name, Vec3 at, boolean onGround) {
        TestPlayer player = new TestPlayer(helper.getLevel(), name);
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(at);
        player.settle();
        player.setOnGround(onGround);
        return player;
    }

    /** L'ecart entre deux angles, en radians, de 0 a pi. */
    private static float gap(float a, float b) {
        float d = Mth.positiveModulo(a - b, Mth.TWO_PI);
        return Math.min(d, Mth.TWO_PI - d);
    }

    /** L'angle de l'heure {@code hour} : 30 degres par heure depuis le nord. */
    private static float hour(int hour) {
        return hour * Mth.PI / 6;
    }

    /** Vrai si {@code a} et {@code b} sont egaux a un centieme pres (les PV perdus en part des PV max). */
    private static boolean near(float a, float b) {
        return Math.abs(a - b) < 0.01f;
    }

    /** Le Chronarque eveille, sans sonnerie ni stase qui viennent d'elles-memes : le test les lance. */
    private static void quiet(Chronarch chronarch) {
        chronarch.setClock(Chronarch.AWAKEN_TICKS);
        chronarch.moves().setChimeTimer(QUIET);
        chronarch.moves().setStasisTimer(QUIET);
    }

    /** La marque de l'heure {@code hour} est allumee. */
    private static boolean lit(Fight fight, int hour) {
        BlockState mark = fight.level.getBlockState(DialLayout.hourMark(fight.center, hour));
        return mark.is(PikoBlocks.HOUR_MARK.get()) && mark.getValue(HourMarkBlock.LIT);
    }

    /** Les heures dont la marque est allumee. */
    private static List<Integer> litHours(Fight fight) {
        List<Integer> hours = new ArrayList<>();
        for (int hour = 0; hour < 12; hour++) {
            if (lit(fight, hour)) {
                hours.add(hour);
            }
        }
        return hours;
    }

    /** Le joueur est fige : il a la stase, sa vitesse et son saut valent 0. */
    private static boolean frozen(ServerPlayer player) {
        return player.hasEffect(PikoEffects.STASIS) && player.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0
                && player.getAttributeValue(Attributes.JUMP_STRENGTH) == 0;
    }

    // ------------------------------------------------------------------------------------------------ le calcul

    /**
     * Le balayage modulo 2 pi (le passage par le nord compris), la portee en hauteur (un trou de 4 blocs, un saut de 0,6, 24 blocs au plus
     * au-dessus), l'angle d'une aiguille d'apres le temps, et les valeurs des aiguilles et du balancier.
     */
    @GameTest(template = "empty", batch = "chronarch_hand_math")
    public static void handSweptMath(GameTestHelper helper) {
        helper.assertTrue(DialHands.swept(0.1f, 0.2f, 0.15f, 0f), "0,15 est entre 0,1 et 0,2");
        helper.assertFalse(DialHands.swept(0.1f, 0.2f, 0.3f, 0f), "0,3 n'est pas entre 0,1 et 0,2");
        helper.assertTrue(DialHands.swept(6.2f, 6.35f, 0.02f, 0f), "le passage par le nord : 0,02 est entre 6,2 et 6,35, modulo 2 pi");
        helper.assertTrue(DialHands.swept(0.1f, 0.2f, 0.25f, 0.06f) && DialHands.swept(0.1f, 0.2f, 0.05f, 0.06f),
                "la demi-largeur elargit le passage des deux cotes");
        helper.assertFalse(DialHands.swept(0.1f, 0.2f, 0.27f, 0.06f), "0,27 reste hors de 0,04 a 0,26");

        int stand = 191;
        helper.assertTrue(DialHands.reachable(191, stand, true), "debout sur le disque : touche");
        helper.assertTrue(DialHands.reachable(191.5, stand, false), "0,5 bloc en l'air : pas assez pour la sauter");
        helper.assertFalse(DialHands.reachable(192, stand, false), "1 bloc en l'air : sautee");
        helper.assertTrue(DialHands.reachable(192, stand, true), "debout sur un bloc pose : touche");
        helper.assertTrue(DialHands.reachable(187, stand, true) && DialHands.reachable(188, stand, true), "dans un trou de 4 blocs ou moins : touche");
        helper.assertFalse(DialHands.reachable(186.9, stand, true), "plus bas que 4 blocs : hors d'atteinte");
        helper.assertTrue(DialHands.reachable(215, stand, true), "24 blocs au-dessus, debout : touche");
        helper.assertFalse(DialHands.reachable(215.5, stand, true), "plus de 24 blocs au-dessus : hors d'atteinte");

        helper.assertTrue(gap(DialHands.angleAt(1f, 100, 400, 300), 1f + Mth.PI) < 1e-4f, "un demi-tour en 200 ticks sur 400");
        helper.assertTrue(gap(DialHands.angleAt(6f, 0, 400, 100), 6f + Mth.HALF_PI) < 1e-4f, "un quart de tour, passe le nord");
        float wrapped = DialHands.angleAt(6f, 0, 400, 100);
        helper.assertTrue(wrapped >= 0 && wrapped < Mth.TWO_PI, "l'angle reste de 0 a 2 pi : " + wrapped);

        helper.assertTrue(DialHands.Kind.LONG.length() == 20f && DialHands.Kind.SHORT.length() == 12f, "la grande fait 20 blocs, la petite 12");
        helper.assertTrue(DialHands.LONG_PERIODS.equals(List.of(400, 280, 200)) && DialHands.SHORT_PERIOD == 140,
                "un tour en 400, 280 puis 200 ticks ; la petite en 140");
        helper.assertTrue(DialHands.HAND_DAMAGE == 10f && DialHands.HAND_KNOCKBACK == 1.5 && DialHands.HAND_COOLDOWN == 20,
                "10 degats, un recul de 1,5, 20 ticks entre deux coups");
        helper.assertTrue(DialHands.HOLE_DEPTH == 4 && DialHands.JUMP_CLEARANCE == 0.6 && DialHands.FROZEN_SHARE == 0.30f
                && DialHands.TICK_EVERY == 20, "trou de 4, saut de 0,6, 30 % au fige, tic-tac toutes les 20 ticks");
        helper.assertTrue(ChronarchMoves.PENDULUM_RANGE == 3.5 && ChronarchMoves.PENDULUM_WARNING == 20 && ChronarchMoves.PENDULUM_DAMAGE == 12f
                && ChronarchMoves.PENDULUM_COOLDOWN == 40, "balancier : 3,5 blocs, 20 ticks d'annonce, 12 degats, 40 ticks de repos");
        helper.succeed();
    }

    /**
     * Les tirages de la sonnerie : 3, 5 puis 7 secteurs selon la phase, sans repetition ; en derniere phase, 50 tirages donnent chacun 7
     * secteurs differents, donc 5 secteurs surs. Et les valeurs de la sonnerie et de la stase, et la zone du Cadran ou elles frappent.
     */
    @GameTest(template = "empty", batch = "chronarch_moves_math")
    public static void chimeLeavesFiveSafeSectors(GameTestHelper helper) {
        helper.assertTrue(ChronarchMoves.chimeSectors(Chronarch.Phase.FIRST) == 3 && ChronarchMoves.chimeSectors(Chronarch.Phase.SECOND) == 5
                && ChronarchMoves.chimeSectors(Chronarch.Phase.LAST) == 7, "3, 5 puis 7 secteurs selon la phase");
        RandomSource random = RandomSource.create(20261127L);
        for (int draw = 0; draw < 50; draw++) {
            Set<Integer> hours = ChronarchMoves.drawChime(Chronarch.Phase.LAST, random);
            helper.assertTrue(hours.size() == 7 && hours.stream().allMatch(hour -> hour >= 0 && hour < 12),
                    "tirage " + draw + " : 7 heures differentes, de 0 a 11, pas " + hours);
            helper.assertTrue(12 - hours.size() == 5, "tirage " + draw + " : 5 secteurs surs");
        }
        for (Chronarch.Phase phase : Chronarch.Phase.values()) {
            Set<Integer> hours = ChronarchMoves.drawChime(phase, random);
            helper.assertTrue(hours.size() == ChronarchMoves.chimeSectors(phase), phase + " : " + ChronarchMoves.chimeSectors(phase) + " heures, pas " + hours);
        }
        helper.assertTrue(ChronarchMoves.CHIME_EVERY == 300 && ChronarchMoves.CHIME_WARNING == 30 && ChronarchMoves.CHIME_SHARE == 0.25f,
                "sonnerie : toutes les 300 ticks, 30 ticks d'annonce, 25 %");
        helper.assertTrue(ChronarchMoves.STASIS_EVERY == 500 && ChronarchMoves.STASIS_EVERY_FAST == 400 && ChronarchMoves.STASIS_WARNING == 30
                && ChronarchMoves.STASIS_TICKS == 80 && ChronarchMoves.STASIS_TICKS_SHORT == 20, "stase : 500 puis 400 ticks, 30 d'annonce, 80 ou 20 figes");
        helper.assertTrue(ChronarchMoves.HOUR_LIGHT == 20 && ChronarchMoves.HOUR_STRIKE == 50 && ChronarchMoves.FROZEN_SHARE == 0.40f
                && ChronarchMoves.SECTOR_SHARE == 0.25f, "l'heure du fige s'allume 20 ticks apres le gel, frappe a 50 : 40 % au fige, 25 % aux autres");
        BlockPos center = new BlockPos(0, 190, 0);
        helper.assertTrue(ChronarchMoves.onDial(center, new Vec3(21.5, 191, 0.5)), "a 21 blocs du milieu du bloc central : sur le Cadran");
        helper.assertTrue(ChronarchMoves.onDial(center, new Vec3(21.9, 191, 0.5)), "a 21,4 blocs : encore sur le Cadran (le bord d'or et la demi-largeur du joueur)");
        helper.assertFalse(ChronarchMoves.onDial(center, new Vec3(22.2, 191, 0.5)), "a 21,7 blocs : hors du Cadran");
        helper.assertTrue(ChronarchMoves.onDial(center, new Vec3(0.5, 182, 0.5)) && ChronarchMoves.onDial(center, new Vec3(0.5, 214, 0.5)),
                "de 8 blocs sous le disque a 24 au-dessus : sur le Cadran");
        helper.assertFalse(ChronarchMoves.onDial(center, new Vec3(0.5, 181.9, 0.5)) || ChronarchMoves.onDial(center, new Vec3(0.5, 214.1, 0.5)),
                "plus bas ou plus haut : hors du Cadran");
        helper.succeed();
    }

    /**
     * La stase ne se soigne pas : ni le lait ni le totem ne la retirent. C'est un effet nefaste, bleu pale, qui met la vitesse et le saut a
     * 0, et les rend une fois retire.
     */
    @GameTest(template = "empty", batch = "chronarch_moves_math")
    public static void stasisCannotBeCured(GameTestHelper helper) {
        MobEffect stasis = PikoEffects.STASIS.value();
        helper.assertTrue(stasis.getCategory() == MobEffectCategory.HARMFUL && stasis.getColor() == 0x8FD8FF, "nefaste, couleur 8FD8FF");
        helper.assertTrue("effect.piko.stasis".equals(stasis.getDescriptionId()), "son nom : " + stasis.getDescriptionId());
        TestPlayer player = standing(helper, "stase_lait", Vec3.atBottomCenterOf(helper.absolutePos(BlockPos.ZERO).above()), true);
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double jump = player.getAttributeValue(Attributes.JUMP_STRENGTH);
        helper.assertTrue(speed > 0 && jump > 0, "avant : il marche et saute");
        player.addEffect(new MobEffectInstance(PikoEffects.STASIS, ChronarchMoves.STASIS_TICKS));
        helper.assertTrue(frozen(player), "fige : vitesse " + player.getAttributeValue(Attributes.MOVEMENT_SPEED) + ", saut "
                + player.getAttributeValue(Attributes.JUMP_STRENGTH));
        helper.assertTrue(player.getEffect(PikoEffects.STASIS).getCures().isEmpty(), "aucun remede : " + player.getEffect(PikoEffects.STASIS).getCures());
        helper.assertFalse(player.removeEffectsCuredBy(EffectCures.MILK), "le lait ne retire rien");
        helper.assertFalse(player.removeEffectsCuredBy(EffectCures.PROTECTED_BY_TOTEM), "le totem ne retire rien");
        helper.assertTrue(frozen(player), "toujours fige apres le lait et le totem");
        player.removeEffect(PikoEffects.STASIS);
        helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) == speed && player.getAttributeValue(Attributes.JUMP_STRENGTH) == jump,
                "la stase retiree, il remarche et ressaute");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ les aiguilles

    /**
     * Un joueur au sol a 10 blocs a l'est, devant la grande aiguille : quand elle passe, il perd 10 PV et il est repousse dans le sens de
     * l'aiguille (vers le sud, a l'est) d'au moins 1 bloc par tick. Il est en danger : tombe sous l'arene, il est ramene, sans l'avoir frappe.
     */
    @GameTest(template = "empty", batch = "chronarch_hand_hit", timeoutTicks = 100)
    public static void handHitsGroundedPlayer(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("aiguille_sol", fight.spot(EAST, 10, 0), true);
        Chronarch chronarch = fight.open();
        fight.guard(() -> {
            chronarch.setClock(Chronarch.AWAKEN_TICKS);
            chronarch.hands().setAngle(DialHands.Kind.LONG, EAST - 0.2f, fight.level.getGameTime());
        });
        int[] ticks = {0};
        helper.onEachTick(() -> fight.guard(() -> {
            ticks[0]++;
            if (player.getHealth() < 20) {
                float health = player.getHealth();
                Vec3 push = player.getDeltaMovement();
                float hand = chronarch.hands().angle(DialHands.Kind.LONG, fight.level.getGameTime());
                helper.assertTrue(health == 10, "l'aiguille enleve 10 PV : il en reste " + health);
                helper.assertTrue(gap(hand, EAST) < 0.1f, "il est touche quand l'aiguille passe sur lui, elle est a " + hand);
                helper.assertTrue(Math.sqrt(push.x * push.x + push.z * push.z) >= 1 && push.z >= 1,
                        "repousse d'au moins 1 bloc par tick dans le sens de l'aiguille (le sud, a l'est) : " + push);
                player.moveTo(player.getX(), chronarch.arenaFloorY() - 20, player.getZ());
                chronarch.checkParticipants();
                helper.assertTrue(player.blockPosition().equals(chronarch.returnPoint()),
                        "touche par l'aiguille, il est en danger : ramene au point de retour " + chronarch.returnPoint() + ", pas en " + player.blockPosition());
                fight.cleanUp();
                helper.succeed();
            } else if (ticks[0] > 40) {
                throw new GameTestAssertException("l'aiguille n'a pas touche le joueur au sol en 40 ticks ; elle est a "
                        + chronarch.hands().angle(DialHands.Kind.LONG, fight.level.getGameTime()));
            }
        }));
    }

    /** Le meme joueur, 1 bloc au-dessus du disque et en l'air, saute l'aiguille : elle passe sous lui sans le toucher. */
    @GameTest(template = "empty", batch = "chronarch_hand_jump", timeoutTicks = 80)
    public static void handMissesJumpingPlayer(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("aiguille_saut", fight.spot(EAST, 10, 1.0), false);
        Chronarch chronarch = fight.open();
        float start = EAST - 0.2f;
        fight.guard(() -> {
            chronarch.setClock(Chronarch.AWAKEN_TICKS);
            chronarch.hands().setAngle(DialHands.Kind.LONG, start, fight.level.getGameTime());
        });
        helper.runAfterDelay(25, () -> fight.guard(() -> {
            float hand = chronarch.hands().angle(DialHands.Kind.LONG, fight.level.getGameTime());
            helper.assertTrue(DialHands.swept(start, hand, EAST, 0) && gap(hand, EAST) > 0.1f, "l'aiguille est passee sous lui : elle est a " + hand);
            helper.assertTrue(player.getHealth() == 20, "en l'air, 1 bloc au-dessus du disque : pas touche, " + player.getHealth() + " PV");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /**
     * Les limites, en derniere phase (les deux aiguilles), le Chronarque sans IA et les aiguilles passees a la main : au premier socle de
     * sablier (a 60 degres), la grande touche dans un trou 3 blocs plus bas mais pas 5, et debout sur le socle (1 bloc plus haut, au sol) ;
     * pas a 23 blocs du centre (dans le vide), ni 30 blocs au-dessus. De l'autre cote, la petite touche a 11 blocs mais pas a 13.
     */
    @GameTest(template = "empty", batch = "chronarch_hand_limits", timeoutTicks = 80)
    public static void handLimits(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        float theta = Mth.PI / 3;
        float opposite = theta + Mth.PI;
        BlockPos socket = DialLayout.sockets(fight.center).get(0);
        // hors du niveau : rien a retirer s'ils echouent, ils sont faits avant le Cadran
        TestPlayer hole3 = standing(helper, "trou_3", fight.spot(theta, 8, -3), true);
        TestPlayer hole5 = standing(helper, "trou_5", fight.spot(theta, 9, -5), true);
        TestPlayer onSocket = standing(helper, "socle", Vec3.atBottomCenterOf(socket.above()), true);
        TestPlayer far = standing(helper, "loin_23", fight.spot(theta, 23, 0), true);
        TestPlayer high = standing(helper, "haut_30", fight.spot(theta, 10, 30), true);
        TestPlayer short11 = standing(helper, "petite_11", fight.spot(opposite, 11, 0), true);
        TestPlayer short13 = standing(helper, "petite_13", fight.spot(opposite, 13, 0), true);
        List<ServerPlayer> all = List.of(hole3, hole5, onSocket, far, high, short11, short13);
        Chronarch chronarch = fight.open();
        fight.guard(() -> {
            chronarch.setNoAi(true);
            chronarch.setClock(Chronarch.AWAKEN_TICKS);
            chronarch.setPhase(Chronarch.Phase.LAST);
            long now = fight.level.getGameTime();
            chronarch.hands().setAngle(DialHands.Kind.LONG, theta - 0.3f, now);
            chronarch.hands().setAngle(DialHands.Kind.SHORT, opposite - 0.3f, now);
            helper.assertTrue(onSocket.getY() == fight.standY() + 1, "debout sur le socle, 1 bloc plus haut que le disque : " + onSocket.getY());
            helper.assertTrue(gap(DialLayout.angleOf(fight.center, onSocket.position()), theta) < 0.01f, "le socle est a 60 degres");
        });
        helper.onEachTick(() -> fight.guard(() -> chronarch.hands().tick(fight.level, all)));
        helper.runAfterDelay(30, () -> fight.guard(() -> {
            long now = fight.level.getGameTime();
            helper.assertTrue(DialHands.swept(theta - 0.3f, chronarch.hands().angle(DialHands.Kind.LONG, now), theta, 0.05f),
                    "la grande aiguille est passee sur eux");
            helper.assertTrue(DialHands.swept(opposite - 0.3f, chronarch.hands().angle(DialHands.Kind.SHORT, now), opposite, 0.05f),
                    "la petite aiguille est passee de l'autre cote");
            helper.assertTrue(hole3.getHealth() == 10, "dans un trou 3 blocs sous le disque : touche, " + hole3.getHealth() + " PV");
            helper.assertTrue(hole5.getHealth() == 20, "dans un trou 5 blocs sous le disque : pas touche, " + hole5.getHealth() + " PV");
            helper.assertTrue(onSocket.getHealth() == 10, "debout sur le socle de sablier : touche, " + onSocket.getHealth() + " PV");
            helper.assertTrue(far.getHealth() == 20, "a 23 blocs du centre, dans le vide : pas touche, " + far.getHealth() + " PV");
            helper.assertTrue(high.getHealth() == 20, "30 blocs au-dessus : pas touche, " + high.getHealth() + " PV");
            helper.assertTrue(short11.getHealth() == 10, "la petite aiguille touche a 11 blocs : " + short11.getHealth() + " PV");
            helper.assertTrue(short13.getHealth() == 20, "la petite aiguille ne va pas a 13 blocs : " + short13.getHealth() + " PV");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /** Le point du dessus du disque a {@code dx} blocs a l'est et {@code dz} blocs au sud du milieu du bloc central. */
    private static Vec3 offset(Fight fight, double dx, double dz) {
        return fight.spot(0, 0, 0).add(dx, 0, dz);
    }

    /**
     * La grande aiguille balaye le bord d'or : un joueur debout sur un bloc du bord, a 20,6 blocs sur un axe, au coin exterieur d'un bloc
     * en diagonale (14,7 / 14,7) et au coin exterieur du bloc le plus loin du centre (20,75 / 4,75, a 21,3), est touche en un tour ; un joueur
     * dans le vide, a 23 blocs, ne l'est pas. Le Chronarque est sans IA, les aiguilles passees a la main (derniere phase : un tour en 200 ticks).
     */
    @GameTest(template = "empty", batch = "chronarch_hand_rim", timeoutTicks = 260)
    public static void longHandSweepsRim(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer axis = standing(helper, "bord_axe", offset(fight, 20.6, 0), true);
        TestPlayer diagonal = standing(helper, "bord_diagonale", offset(fight, 14.7, -14.7), true);
        TestPlayer corner = standing(helper, "bord_coin", offset(fight, 20.75, -4.75), true);
        TestPlayer void23 = standing(helper, "vide_23", offset(fight, 23, 0), true);
        List<ServerPlayer> all = List.of(sturdy(axis), sturdy(diagonal), sturdy(corner), sturdy(void23));
        float[] full = {axis.getHealth(), diagonal.getHealth(), corner.getHealth(), void23.getHealth()};
        Chronarch chronarch = fight.open();
        fight.guard(() -> {
            chronarch.setNoAi(true);
            chronarch.setClock(Chronarch.AWAKEN_TICKS);
            chronarch.setPhase(Chronarch.Phase.LAST);
        });
        helper.onEachTick(() -> fight.guard(() -> chronarch.hands().tick(fight.level, all)));
        helper.runAfterDelay(215, () -> fight.guard(() -> {
            helper.assertTrue(axis.getHealth() < full[0], "debout sur le bord, a 20,6 blocs sur l'axe : touche, " + axis.getHealth() + " PV");
            helper.assertTrue(diagonal.getHealth() < full[1], "au coin exterieur d'un bloc du bord en diagonale : touche, " + diagonal.getHealth() + " PV");
            helper.assertTrue(corner.getHealth() < full[2], "au coin exterieur du bloc le plus loin, a 21,3 blocs : touche, " + corner.getHealth() + " PV");
            helper.assertTrue(void23.getHealth() == full[3], "dans le vide, a 23 blocs : pas touche, " + void23.getHealth() + " PV");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /**
     * Le bord est sur le Cadran : un joueur debout sur un bloc du bord en diagonale, ou au coin exterieur du bloc le plus loin, est
     * {@code onDial}, et la sonnerie de son secteur le frappe ; un point dans le vide, a 22 blocs, ou 30 blocs au-dessus ne l'est pas.
     */
    @GameTest(template = "empty", batch = "chronarch_rim_dial", timeoutTicks = 80)
    public static void rimCornerIsOnDial(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer diagonal = fight.fighter("cadran_diagonale", offset(fight, 14.7, -14.7), true);
        TestPlayer corner = fight.fighter("cadran_coin", offset(fight, 20.75, -4.75), true);
        Chronarch chronarch = fight.open();
        long[] start = {0};
        fight.guard(() -> {
            helper.assertTrue(ChronarchMoves.onDial(fight.center, diagonal.position()), "le bord en diagonale est sur le Cadran");
            helper.assertTrue(ChronarchMoves.onDial(fight.center, corner.position()), "le coin exterieur du bloc le plus loin est sur le Cadran");
            helper.assertFalse(ChronarchMoves.onDial(fight.center, offset(fight, 22, 0)), "a 22 blocs, dans le vide : hors du Cadran");
            helper.assertFalse(ChronarchMoves.onDial(fight.center, offset(fight, 0, 0).add(0, 30, 0)), "30 blocs au-dessus : hors du Cadran");
            quiet(chronarch);
            start[0] = fight.level.getGameTime();
            chronarch.moves().chime(Set.of(DialLayout.sector(fight.center, diagonal.position()), DialLayout.sector(fight.center, corner.position())));
        });
        helper.runAfterDelay(ChronarchMoves.CHIME_WARNING + 1, () -> fight.guard(() -> {
            helper.assertTrue(fight.level.getGameTime() - start[0] > ChronarchMoves.CHIME_WARNING, "l'heure a frappe");
            helper.assertTrue(near(diagonal.getHealth(), 15), "le bord en diagonale : 25 % perdus, il reste " + diagonal.getHealth() + " PV");
            helper.assertTrue(near(corner.getHealth(), 15), "le coin exterieur : 25 % perdus, il reste " + corner.getHealth() + " PV");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /**
     * Un joueur immobile a 10 blocs n'est touche qu'une fois en 400 ticks de premiere phase (un tour) : l'aiguille met plusieurs ticks a
     * passer sur lui. Le Chronarque est sans IA (il ne vient pas au balancier), les aiguilles passees a la main.
     */
    @GameTest(template = "empty", batch = "chronarch_hand_turn", timeoutTicks = 460)
    public static void handHitsOncePerTurn(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Chronarch chronarch = fight.open();
        TestPlayer player = sturdy(fight.fighter("aiguille_tour", fight.spot(EAST, 10, 0), true));
        long[] start = {0};
        fight.guard(() -> {
            chronarch.setNoAi(true);
            chronarch.setClock(Chronarch.AWAKEN_TICKS);
            start[0] = fight.level.getGameTime();
            chronarch.hands().setAngle(DialHands.Kind.LONG, EAST - 1f, start[0]);
            helper.assertTrue(chronarch.phase() == Chronarch.Phase.FIRST && chronarch.hands().period(DialHands.Kind.LONG) == 400,
                    "premiere phase, un tour en 400 ticks");
        });
        int[] hits = {0};
        float[] last = {1000};
        helper.onEachTick(() -> fight.guard(() -> {
            chronarch.hands().tick(fight.level, List.of(player));
            if (player.getHealth() < last[0]) {
                hits[0]++;
            }
            last[0] = player.getHealth();
        }));
        helper.runAfterDelay(400, () -> fight.guard(() -> {
            helper.assertTrue(hits[0] == 1 && player.getHealth() == 990, "touche une seule fois en un tour : " + hits[0] + " coups, " + player.getHealth() + " PV");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /**
     * Pres de l'axe, l'aiguille met plus de 20 ticks a passer sur un joueur immobile (a 1,2 bloc du centre, sa demi-largeur est de 0,25
     * radian : une trentaine de ticks en premiere phase) : elle ne le touche pourtant qu'une fois par passage. Le Chronarque est sans IA, les
     * aiguilles passees a la main ; le joueur est entre dans le niveau, son invulnerabilite apres un coup s'ecoule donc.
     */
    @GameTest(template = "empty", batch = "chronarch_hand_axis", timeoutTicks = 100)
    public static void handHitsOncePerPassNearAxis(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Chronarch chronarch = fight.open();
        TestPlayer player = sturdy(fight.fighter("aiguille_axe", fight.spot(EAST, 1.2, 0), true));
        float start = EAST - 0.5f;
        fight.guard(() -> {
            chronarch.setNoAi(true);
            chronarch.setClock(Chronarch.AWAKEN_TICKS);
            chronarch.hands().setAngle(DialHands.Kind.LONG, start, fight.level.getGameTime());
            helper.assertTrue(chronarch.phase() == Chronarch.Phase.FIRST, "premiere phase, un tour en 400 ticks");
        });
        int[] hits = {0};
        float[] last = {1000};
        helper.onEachTick(() -> fight.guard(() -> {
            chronarch.hands().tick(fight.level, List.of(player));
            if (player.getHealth() < last[0]) {
                hits[0]++;
            }
            last[0] = player.getHealth();
        }));
        helper.runAfterDelay(60, () -> fight.guard(() -> {
            float hand = chronarch.hands().angle(DialHands.Kind.LONG, fight.level.getGameTime());
            helper.assertTrue(DialHands.swept(start, hand, EAST, 0) && gap(hand, EAST) > 0.3f, "l'aiguille a fini de passer sur lui : elle est a " + hand);
            helper.assertTrue(hits[0] == 1 && player.getHealth() == 990,
                    "a 1,2 bloc de l'axe, touche une seule fois en un passage : " + hits[0] + " coups, " + player.getHealth() + " PV");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /**
     * La vitesse suit la phase, sans saut d'angle : un tour en 400 ticks, puis 280 apres {@code setPhase(SECOND)}, puis 200 en derniere
     * phase, ou la petite aiguille (un tour en 140 ticks) apparait. Les aiguilles affichees recoivent leur longueur, leur periode et leur
     * angle. Les angles et la petite sont sauves ; revenue en premiere phase, la petite disparait.
     */
    @GameTest(template = "empty", batch = "chronarch_hand_speed", timeoutTicks = 40)
    public static void handSpeedFollowsPhase(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Chronarch chronarch = fight.open();
        DialHands hands = chronarch.hands();
        fight.guard(() -> {
            long now = fight.level.getGameTime();
            float a = hands.angle(DialHands.Kind.LONG, now);
            helper.assertTrue(hands.period(DialHands.Kind.LONG) == 400 && !hands.shortShown(), "premiere phase : 400 ticks, pas de petite aiguille");
            helper.assertTrue(gap(hands.angle(DialHands.Kind.LONG, now + 400), a) < 1e-3f, "un tour en 400 ticks");
            helper.assertTrue(gap(hands.angle(DialHands.Kind.LONG, now + 100), a + Mth.HALF_PI) < 1e-3f, "un quart de tour en 100 ticks");
            chronarch.setPhase(Chronarch.Phase.SECOND);
            helper.assertTrue(gap(hands.angle(DialHands.Kind.LONG, now), a) < 1e-4f, "le changement de phase ne fait pas sauter l'aiguille");
            helper.assertTrue(hands.period(DialHands.Kind.LONG) == 280, "seconde phase : un tour en 280 ticks, pas " + hands.period(DialHands.Kind.LONG));
            helper.assertTrue(gap(hands.angle(DialHands.Kind.LONG, now + 280), a) < 1e-3f, "un tour dure 280 ticks");
            helper.assertTrue(gap(hands.angle(DialHands.Kind.LONG, now + 70), a + Mth.HALF_PI) < 1e-3f, "un quart de tour en 70 ticks");
            helper.assertFalse(hands.shortShown(), "toujours pas de petite aiguille en seconde phase");
        });
        DialHand[] shortHand = new DialHand[1];
        helper.runAfterDelay(2, () -> fight.guard(() -> {
            long now = fight.level.getGameTime();
            DialHand longHand = hands.entity(DialHands.Kind.LONG);
            helper.assertTrue(longHand != null && !longHand.isRemoved(), "la grande aiguille est affichee");
            helper.assertTrue(longHand.length() == 20f && longHand.period() == 280, "elle recoit sa longueur et sa periode : " + longHand.length() + ", " + longHand.period());
            helper.assertTrue(gap(longHand.angleAt(now), hands.angle(DialHands.Kind.LONG, now)) < 1e-3f, "et le meme angle que le Chronarque");
            helper.assertTrue(hands.entity(DialHands.Kind.SHORT) == null, "pas de petite aiguille affichee en seconde phase");
            float a = hands.angle(DialHands.Kind.LONG, now);
            chronarch.setPhase(Chronarch.Phase.LAST);
            helper.assertTrue(gap(hands.angle(DialHands.Kind.LONG, now), a) < 1e-4f, "pas de saut en derniere phase non plus");
            helper.assertTrue(hands.period(DialHands.Kind.LONG) == 200, "derniere phase : un tour en 200 ticks, pas " + hands.period(DialHands.Kind.LONG));
            helper.assertTrue(gap(hands.angle(DialHands.Kind.LONG, now + 200), a) < 1e-3f, "un tour dure 200 ticks");
            helper.assertTrue(gap(hands.angle(DialHands.Kind.LONG, now + 50), a + Mth.HALF_PI) < 1e-3f, "un quart de tour en 50 ticks");
            helper.assertTrue(longHand.period() == 200, "l'aiguille affichee recoit la nouvelle periode : " + longHand.period());
            helper.assertTrue(hands.shortShown(), "la petite aiguille apparait en derniere phase");
            float b = hands.angle(DialHands.Kind.SHORT, now);
            helper.assertTrue(hands.period(DialHands.Kind.SHORT) == 140 && gap(hands.angle(DialHands.Kind.SHORT, now + 140), b) < 1e-3f,
                    "la petite fait un tour en 140 ticks");
            helper.assertTrue(gap(hands.angle(DialHands.Kind.SHORT, now + 35), b + Mth.HALF_PI) < 1e-3f, "un quart de tour en 35 ticks");
        }));
        helper.runAfterDelay(4, () -> fight.guard(() -> {
            long now = fight.level.getGameTime();
            shortHand[0] = hands.entity(DialHands.Kind.SHORT);
            helper.assertTrue(shortHand[0] != null && !shortHand[0].isRemoved(), "la petite aiguille est affichee");
            helper.assertTrue(shortHand[0].length() == 12f && shortHand[0].period() == 140, "12 blocs, un tour en 140 ticks : " + shortHand[0].length() + ", " + shortHand[0].period());
            helper.assertTrue(gap(shortHand[0].angleAt(now), hands.angle(DialHands.Kind.SHORT, now)) < 1e-3f, "et le meme angle que le Chronarque");

            CompoundTag saved = chronarch.saveWithoutId(new CompoundTag());
            CompoundTag handsTag = saved.getCompound("hands");
            helper.assertTrue(handsTag.getBoolean("short_shown"), "la petite aiguille est sauvee : " + handsTag);
            Chronarch copy = PikoEntities.CHRONARCH.get().create(fight.level);
            copy.load(saved);
            DialHands loaded = copy.hands();
            helper.assertTrue(copy.phase() == Chronarch.Phase.LAST && loaded.shortShown() && loaded.period(DialHands.Kind.LONG) == 200,
                    "relu : derniere phase, la petite aiguille, la grande en 200 ticks");
            helper.assertTrue(gap(loaded.angle(DialHands.Kind.LONG, now), hands.angle(DialHands.Kind.LONG, now)) < 1e-3f
                    && gap(loaded.angle(DialHands.Kind.SHORT, now), hands.angle(DialHands.Kind.SHORT, now)) < 1e-3f, "les deux angles sont relus");

            chronarch.setPhase(Chronarch.Phase.FIRST);
            helper.assertFalse(hands.shortShown(), "revenu en premiere phase : plus de petite aiguille");
            helper.assertTrue(hands.period(DialHands.Kind.LONG) == 400, "et la grande refait un tour en 400 ticks");
        }));
        helper.runAfterDelay(6, () -> fight.guard(() -> {
            helper.assertTrue(shortHand[0].isRemoved() && hands.entity(DialHands.Kind.SHORT) == null, "la petite aiguille affichee a disparu");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /**
     * Une aiguille affichee que son Chronarque ne compte plus ({@code release}) disparait au tick suivant, et il en refait une ; celle-ci
     * disparait aussi quand le Chronarque est retire. Elles ne sont jamais sauvees.
     */
    @GameTest(template = "empty", batch = "chronarch_hand_stale", timeoutTicks = 40)
    public static void staleHelpersVanish(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        Chronarch chronarch = fight.open();
        DialHand[] first = new DialHand[1];
        DialHand[] second = new DialHand[1];
        helper.runAfterDelay(2, () -> fight.guard(() -> {
            first[0] = chronarch.hands().entity(DialHands.Kind.LONG);
            helper.assertTrue(first[0] != null && fight.level.getEntity(first[0].getUUID()) == first[0], "la grande aiguille est dans le niveau");
            helper.assertTrue(chronarch.owns(first[0].getUUID()), "elle est a lui");
            helper.assertFalse(first[0].shouldBeSaved(), "elle n'est jamais sauvee");
            chronarch.release(first[0]);
        }));
        helper.runAfterDelay(3, () -> fight.guard(() -> helper.assertTrue(first[0].isRemoved(), "rendue, elle a disparu au tick suivant")));
        helper.runAfterDelay(6, () -> fight.guard(() -> {
            second[0] = chronarch.hands().entity(DialHands.Kind.LONG);
            helper.assertTrue(second[0] != null && second[0] != first[0] && !second[0].isRemoved() && chronarch.owns(second[0].getUUID()),
                    "il en a refait une, a lui");
            chronarch.discard();
        }));
        helper.runAfterDelay(7, () -> fight.guard(() -> {
            helper.assertTrue(second[0].isRemoved(), "son Chronarque retire, l'aiguille a disparu au tick suivant");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    // ------------------------------------------------------------------------------------------------ le balancier et l'eveil

    /**
     * Un joueur a 2 blocs du Chronarque : le balancier s'annonce (le geste), sans degat ; 19 ticks plus tard toujours rien ; 20 ticks apres
     * l'annonce, 12 degats. Un joueur a 5 blocs n'a rien. La grande aiguille est de l'autre cote.
     */
    @GameTest(template = "empty", batch = "chronarch_pendulum", timeoutTicks = 100)
    public static void pendulumWarnsThenStrikes(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer near = fight.fighter("balancier_2", fight.spot(EAST, 2, 0), true);
        TestPlayer far = fight.fighter("balancier_5", fight.spot(EAST, 5, 0), true);
        Chronarch chronarch = fight.open();
        long[] warned = {-1};
        float[] atWarning = {-1};
        fight.guard(() -> {
            chronarch.setClock(Chronarch.AWAKEN_TICKS);
            chronarch.hands().setAngle(DialHands.Kind.LONG, EAST + Mth.PI, fight.level.getGameTime());
            chronarch.onGesture(event -> {
                if (event == Chronarch.EVENT_PENDULUM && warned[0] < 0) {
                    warned[0] = fight.level.getGameTime();
                    atWarning[0] = near.getHealth();
                }
            });
        });
        int[] ticks = {0};
        helper.onEachTick(() -> fight.guard(() -> {
            ticks[0]++;
            if (warned[0] < 0) {
                if (ticks[0] > 20) {
                    throw new GameTestAssertException("le balancier ne s'est pas annonce en 20 ticks, le joueur a 2 blocs");
                }
                return;
            }
            long since = fight.level.getGameTime() - warned[0];
            if (since == ChronarchMoves.PENDULUM_WARNING - 1) {
                helper.assertTrue(atWarning[0] == 20, "au debut de l'annonce, rien : " + atWarning[0] + " PV");
                helper.assertTrue(near.getHealth() == 20 && far.getHealth() == 20, "pendant l'annonce, rien : " + near.getHealth() + " et " + far.getHealth() + " PV");
            } else if (since == ChronarchMoves.PENDULUM_WARNING) {
                helper.assertTrue(near.getHealth() == 8, "20 ticks apres l'annonce, le joueur a 2 blocs prend 12 : " + near.getHealth() + " PV");
                helper.assertTrue(far.getHealth() == 20, "le joueur a 5 blocs n'a rien : " + far.getHealth() + " PV");
                fight.cleanUp();
                helper.succeed();
            }
        }));
    }

    /**
     * Pendant les 40 premiers ticks (l'eveil), un joueur colle au Chronarque, sur lequel la grande aiguille passe, ne prend aucun degat :
     * ni l'aiguille ni le balancier.
     */
    @GameTest(template = "empty", batch = "chronarch_awakening", timeoutTicks = 80)
    public static void noAttackWhileAwakening(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("eveil", fight.spot(EAST, 2, 0), true);
        Chronarch chronarch = fight.open();
        List<Byte> heard = new ArrayList<>();
        float start = EAST - 0.3f;
        fight.guard(() -> {
            chronarch.onGesture(heard::add);
            chronarch.hands().setAngle(DialHands.Kind.LONG, start, fight.level.getGameTime());
            helper.assertTrue(chronarch.awakening() && chronarch.clock() == 0, "il s'eveille, l'horloge a zero");
        });
        helper.onEachTick(() -> fight.guard(() -> {
            helper.assertTrue(player.getHealth() == 20, "pendant l'eveil (horloge a " + chronarch.clock() + "), rien ne le touche : " + player.getHealth() + " PV");
            if (chronarch.clock() >= Chronarch.AWAKEN_TICKS) {
                float hand = chronarch.hands().angle(DialHands.Kind.LONG, fight.level.getGameTime());
                helper.assertTrue(DialHands.swept(start, hand, EAST, 0) && gap(hand, EAST) > 0.15f, "l'aiguille est passee sur lui pendant l'eveil : elle est a " + hand);
                helper.assertFalse(heard.contains(Chronarch.EVENT_PENDULUM), "le balancier ne s'est pas annonce : " + heard);
                fight.cleanUp();
                helper.succeed();
            }
        }));
    }

    // ------------------------------------------------------------------------------------------------ la sonnerie

    /**
     * {@code chime({3})} : la marque de 3 heures s'allume pendant l'annonce (et elle seule), le geste de la sonnerie part ; 30 ticks plus
     * tard l'heure frappe. Un joueur dans le secteur 3 perd 25 % de ses PV max, un joueur dans le secteur 6 rien ; la marque s'eteint.
     */
    @GameTest(template = "empty", batch = "chronarch_chime_strike", timeoutTicks = 80)
    public static void chimeStrikesLitSectorsOnly(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer three = fight.fighter("sonnerie_3", fight.spot(hour(3), 10, AIR), false);
        TestPlayer six = fight.fighter("sonnerie_6", fight.spot(hour(6), 10, AIR), false);
        Chronarch chronarch = fight.open();
        List<Byte> heard = new ArrayList<>();
        long[] start = {0};
        fight.guard(() -> {
            quiet(chronarch);
            helper.assertTrue(DialLayout.sector(fight.center, three.position()) == 3 && DialLayout.sector(fight.center, six.position()) == 6,
                    "les joueurs sont dans les secteurs 3 et 6");
            chronarch.onGesture(heard::add);
            start[0] = fight.level.getGameTime();
            chronarch.moves().chime(Set.of(3));
            helper.assertTrue(chronarch.moves().chimePending() && heard.contains(Chronarch.EVENT_CHIME), "la sonnerie s'annonce : " + heard);
            helper.assertTrue(litHours(fight).equals(List.of(3)), "pendant l'annonce, la marque de 3 heures est allumee, elle seule : " + litHours(fight));
        });
        helper.onEachTick(() -> fight.guard(() -> {
            long since = fight.level.getGameTime() - start[0];
            if (since == ChronarchMoves.CHIME_WARNING - 1) {
                helper.assertTrue(litHours(fight).equals(List.of(3)), "a la fin de l'annonce, toujours allumee : " + litHours(fight));
                helper.assertTrue(three.getHealth() == 20 && six.getHealth() == 20, "pendant l'annonce, rien : " + three.getHealth() + " et " + six.getHealth() + " PV");
            } else if (since == ChronarchMoves.CHIME_WARNING + 1) {
                helper.assertTrue(near(three.getHealth(), 15), "le secteur 3 sonne : 25 % des PV max perdus, il reste " + three.getHealth() + " PV");
                helper.assertTrue(six.getHealth() == 20, "le secteur 6 n'a pas sonne : " + six.getHealth() + " PV");
                helper.assertTrue(litHours(fight).isEmpty() && !chronarch.moves().chimePending(), "apres la frappe, les marques sont eteintes : " + litHours(fight));
                fight.cleanUp();
                helper.succeed();
            }
        }));
    }

    /**
     * La sonnerie ne frappe que sur le Cadran : un joueur du secteur 3 a 23 blocs du centre, ou 30 blocs au-dessus du disque, n'est pas
     * touche ; un joueur du secteur 3 sur le Cadran l'est.
     */
    @GameTest(template = "empty", batch = "chronarch_chime_off", timeoutTicks = 80)
    public static void chimeSparesPlayersOffDial(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer far = fight.fighter("sonnerie_loin", fight.spot(hour(3), 23, 0), false);
        TestPlayer high = fight.fighter("sonnerie_haut", fight.spot(hour(3), 10, 30), false);
        TestPlayer onDial = fight.fighter("sonnerie_cadran", fight.spot(hour(3), 15, AIR), false);
        Chronarch chronarch = fight.open();
        long[] start = {0};
        fight.guard(() -> {
            quiet(chronarch);
            for (TestPlayer player : List.of(far, high, onDial)) {
                helper.assertTrue(DialLayout.sector(fight.center, player.position()) == 3, player.getScoreboardName() + " est dans le secteur 3");
            }
            start[0] = fight.level.getGameTime();
            chronarch.moves().chime(Set.of(3));
        });
        helper.runAfterDelay(ChronarchMoves.CHIME_WARNING + 1, () -> fight.guard(() -> {
            helper.assertTrue(fight.level.getGameTime() - start[0] > ChronarchMoves.CHIME_WARNING, "l'heure a frappe");
            helper.assertTrue(near(onDial.getHealth(), 15), "sur le Cadran : 25 % perdus, il reste " + onDial.getHealth() + " PV");
            helper.assertTrue(far.getHealth() == 20, "a 23 blocs du centre : pas touche, " + far.getHealth() + " PV");
            helper.assertTrue(high.getHealth() == 20, "30 blocs au-dessus : pas touche, " + high.getHealth() + " PV");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    // ------------------------------------------------------------------------------------------------ la stase

    /**
     * {@code stasis(joueur)} : pendant les 30 ticks d'annonce il n'est pas fige ; puis il a la stase pour 80 ticks, sa vitesse et son saut
     * valent 0. 20 ticks apres le gel, la marque de son secteur s'allume ; 50 ticks apres, l'heure frappe : 40 % de ses PV max au fige,
     * 25 % a un autre joueur du meme secteur, rien a un joueur d'un autre secteur.
     */
    @GameTest(template = "empty", batch = "chronarch_stasis", timeoutTicks = 140)
    public static void stasisFreezesThenStrikes(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer target = fight.fighter("stase_fige", fight.spot(hour(3), 10, AIR), false);
        TestPlayer neighbour = fight.fighter("stase_voisin", fight.spot(hour(3) + 0.1f, 16, AIR), false);
        TestPlayer other = fight.fighter("stase_autre", fight.spot(hour(6), 10, AIR), false);
        Chronarch chronarch = fight.open();
        ChronarchMoves moves = chronarch.moves();
        List<Byte> heard = new ArrayList<>();
        long[] start = {0};
        fight.guard(() -> {
            quiet(chronarch);
            helper.assertTrue(DialLayout.sector(fight.center, neighbour.position()) == 3, "le voisin est dans le secteur 3");
            chronarch.onGesture(heard::add);
            start[0] = fight.level.getGameTime();
            moves.stasis(target);
            helper.assertTrue(moves.stasisPending() && target.getUUID().equals(moves.stasisTarget()) && heard.contains(Chronarch.EVENT_STASIS),
                    "la stase s'annonce sur lui");
        });
        int freeze = ChronarchMoves.STASIS_WARNING;
        helper.onEachTick(() -> fight.guard(() -> {
            long since = fight.level.getGameTime() - start[0];
            if (since < freeze) {
                helper.assertFalse(target.hasEffect(PikoEffects.STASIS), "pendant l'annonce (" + since + " ticks), il n'est pas fige");
            } else if (since == freeze) {
                MobEffectInstance stasis = target.getEffect(PikoEffects.STASIS);
                helper.assertTrue(stasis != null && stasis.getDuration() == ChronarchMoves.STASIS_TICKS, "fige pour 80 ticks : " + stasis);
                helper.assertTrue(frozen(target), "sa vitesse et son saut valent 0");
                helper.assertTrue(litHours(fight).isEmpty(), "au gel, aucune marque allumee : " + litHours(fight));
            } else if (since == freeze + ChronarchMoves.HOUR_LIGHT - 1) {
                helper.assertTrue(litHours(fight).isEmpty(), "19 ticks apres le gel, rien d'allume : " + litHours(fight));
            } else if (since == freeze + ChronarchMoves.HOUR_LIGHT) {
                helper.assertTrue(litHours(fight).equals(List.of(3)), "20 ticks apres le gel, la marque de son secteur s'allume : " + litHours(fight));
            } else if (since == freeze + ChronarchMoves.HOUR_STRIKE - 1) {
                helper.assertTrue(target.getHealth() == 20 && neighbour.getHealth() == 20 && other.getHealth() == 20, "avant la frappe, rien");
            } else if (since == freeze + ChronarchMoves.HOUR_STRIKE) {
                helper.assertTrue(near(target.getHealth(), 12), "50 ticks apres le gel, le fige perd 40 % : il reste " + target.getHealth() + " PV");
                helper.assertTrue(target.getDeltaMovement().lengthSqr() < 1e-6, "le fige frappe ne bouge pas : " + target.getDeltaMovement());
                helper.assertTrue(near(neighbour.getHealth(), 15), "le voisin du meme secteur perd 25 % : il reste " + neighbour.getHealth() + " PV");
                helper.assertTrue(other.getHealth() == 20, "le joueur d'un autre secteur n'a rien : " + other.getHealth() + " PV");
                helper.assertTrue(!moves.stasisPending() && litHours(fight).isEmpty(), "l'heure a frappe, sa marque s'eteint : " + litHours(fight));
                fight.cleanUp();
                helper.succeed();
            }
        }));
    }

    /**
     * Avec le sablier de cendre en case 20, la stase ne dure que 20 ticks : la marque de son secteur s'allume, mais le joueur, teleporte
     * dans un autre secteur 25 ticks apres le gel, n'est pas frappe.
     */
    @GameTest(template = "empty", batch = "chronarch_stasis_hourglass", timeoutTicks = 140)
    public static void ashHourglassLetsPlayerEscape(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = fight.fighter("stase_sablier", fight.spot(hour(3), 10, AIR), false);
        Chronarch chronarch = fight.open();
        long[] start = {0};
        fight.guard(() -> {
            quiet(chronarch);
            player.getInventory().setItem(20, new ItemStack(PikoItems.ASH_HOURGLASS.get()));
            start[0] = fight.level.getGameTime();
            chronarch.moves().stasis(player);
        });
        int freeze = ChronarchMoves.STASIS_WARNING;
        helper.onEachTick(() -> fight.guard(() -> {
            long since = fight.level.getGameTime() - start[0];
            if (since == freeze) {
                MobEffectInstance stasis = player.getEffect(PikoEffects.STASIS);
                helper.assertTrue(stasis != null && stasis.getDuration() == ChronarchMoves.STASIS_TICKS_SHORT, "avec le sablier, fige 20 ticks : " + stasis);
            } else if (since == freeze + ChronarchMoves.HOUR_LIGHT) {
                helper.assertTrue(litHours(fight).equals(List.of(3)), "la marque de son secteur s'allume : " + litHours(fight));
            } else if (since == freeze + 25) {
                Vec3 away = fight.spot(hour(6), 10, AIR);
                player.teleportTo(away.x, away.y, away.z);
                helper.assertTrue(DialLayout.sector(fight.center, player.position()) == 6, "il a fui dans le secteur 6");
            } else if (since == freeze + ChronarchMoves.HOUR_STRIKE + 1) {
                helper.assertTrue(!chronarch.moves().stasisPending(), "l'heure a frappe");
                helper.assertTrue(player.getHealth() == 20, "parti a temps, pas frappe : " + player.getHealth() + " PV");
                fight.cleanUp();
                helper.succeed();
            }
        }));
    }

    /**
     * Un joueur fige que la grande aiguille balaie perd 30 % de ses PV max (6 sur 20), et pas 10 PV, sans recul ; un joueur libre sur la
     * meme trajectoire perd 10 PV. Le Chronarque est sans IA, les aiguilles passees a la main.
     */
    @GameTest(template = "empty", batch = "chronarch_hand_frozen", timeoutTicks = 80)
    public static void handHitsFrozenHarder(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        // hors du niveau : rien a retirer s'ils echouent, ils sont faits avant le Cadran
        TestPlayer still = standing(helper, "aiguille_fige", fight.spot(EAST, 10, 0), true);
        TestPlayer free = standing(helper, "aiguille_libre", fight.spot(EAST, 15, 0), true);
        still.addEffect(new MobEffectInstance(PikoEffects.STASIS, 200));
        Chronarch chronarch = fight.open();
        float start = EAST - 0.3f;
        fight.guard(() -> {
            chronarch.setNoAi(true);
            chronarch.setClock(Chronarch.AWAKEN_TICKS);
            chronarch.hands().setAngle(DialHands.Kind.LONG, start, fight.level.getGameTime());
        });
        helper.onEachTick(() -> fight.guard(() -> chronarch.hands().tick(fight.level, List.of(still, free))));
        helper.runAfterDelay(30, () -> fight.guard(() -> {
            float hand = chronarch.hands().angle(DialHands.Kind.LONG, fight.level.getGameTime());
            helper.assertTrue(DialHands.swept(start, hand, EAST, 0) && gap(hand, EAST) > 0.1f, "l'aiguille est passee sur eux : elle est a " + hand);
            helper.assertTrue(near(still.getHealth(), 14), "fige : 30 % de ses PV max, pas 10 PV ; il reste " + still.getHealth() + " PV");
            helper.assertTrue(still.getDeltaMovement().lengthSqr() < 1e-6, "fige : pas de recul, " + still.getDeltaMovement());
            helper.assertTrue(free.getHealth() == 10, "libre : 10 PV perdus, il reste " + free.getHealth() + " PV");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /**
     * Avec deux joueurs, la stase les vise chacun son tour, dans l'ordre de leurs UUID : A, puis B, puis A. Chaque stase part de son minuteur
     * (remis a 1 tick quand la precedente a frappe).
     */
    @GameTest(template = "empty", batch = "chronarch_stasis_turn", timeoutTicks = 400)
    public static void stasisTargetsInTurn(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer one = sturdy(fight.fighter("tour_un", fight.spot(hour(3), 10, AIR), false));
        TestPlayer two = sturdy(fight.fighter("tour_deux", fight.spot(hour(9), 10, AIR), false));
        Chronarch chronarch = fight.open();
        ChronarchMoves moves = chronarch.moves();
        UUID a = one.getUUID().compareTo(two.getUUID()) < 0 ? one.getUUID() : two.getUUID();
        UUID b = a.equals(one.getUUID()) ? two.getUUID() : one.getUUID();
        List<UUID> turns = new ArrayList<>();
        fight.guard(() -> {
            quiet(chronarch);
            chronarch.onGesture(event -> {
                if (event == Chronarch.EVENT_STASIS) {
                    turns.add(moves.stasisTarget());
                }
            });
        });
        helper.onEachTick(() -> fight.guard(() -> {
            if (moves.stasisPending()) {
                return;
            }
            if (turns.size() < 3) {
                moves.setStasisTimer(1);
                return;
            }
            helper.assertTrue(turns.equals(List.of(a, b, a)), "A, puis B, puis A : " + turns + " (A " + a + ", B " + b + ")");
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /**
     * L'attente mutuelle : une sonnerie due pendant une stase attend que l'heure du fige ait frappe, puis part ; une stase due pendant cette
     * sonnerie attend sa frappe, puis part.
     */
    @GameTest(template = "empty", batch = "chronarch_chime_wait", timeoutTicks = 200)
    public static void chimeWaitsForStasisHour(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer player = sturdy(fight.fighter("attente", fight.spot(hour(3), 10, AIR), false));
        Chronarch chronarch = fight.open();
        ChronarchMoves moves = chronarch.moves();
        List<Long> chimes = new ArrayList<>();
        List<Long> stases = new ArrayList<>();
        long[] struck = {-1};
        fight.guard(() -> {
            quiet(chronarch);
            chronarch.onGesture(event -> {
                if (event == Chronarch.EVENT_CHIME) {
                    chimes.add(fight.level.getGameTime());
                } else if (event == Chronarch.EVENT_STASIS) {
                    stases.add(fight.level.getGameTime());
                }
            });
            moves.stasis(player);
            moves.setChimeTimer(1);
        });
        helper.onEachTick(() -> fight.guard(() -> {
            long now = fight.level.getGameTime();
            if (struck[0] < 0) {
                if (moves.stasisPending()) {
                    helper.assertTrue(chimes.isEmpty() && !moves.chimePending(), "la sonnerie due attend la frappe de l'heure du fige");
                    return;
                }
                struck[0] = now;
                helper.assertTrue(near(player.getHealth(), 600), "l'heure du fige a frappe : il reste " + player.getHealth() + " PV sur 1 000");
                return;
            }
            if (stases.size() < 2) {
                if (chimes.isEmpty()) {
                    helper.assertTrue(now <= struck[0] + 1, "la sonnerie part des la frappe de la stase (" + struck[0] + "), pas encore a " + now);
                    return;
                }
                long chime = chimes.get(0);
                helper.assertTrue(chime >= struck[0] && chime <= struck[0] + 1, "la sonnerie part a la frappe de la stase : " + chime + " pour " + struck[0]);
                if (moves.chimePending()) {
                    helper.assertFalse(moves.stasisPending(), "la stase due attend la frappe de la sonnerie");
                    moves.setStasisTimer(1);
                    return;
                }
                helper.assertTrue(now <= chime + ChronarchMoves.CHIME_WARNING + 1, "la stase part des la frappe de la sonnerie, pas encore a " + now);
                return;
            }
            long chime = chimes.get(0);
            long stasis = stases.get(1);
            helper.assertTrue(stasis >= chime + ChronarchMoves.CHIME_WARNING && stasis <= chime + ChronarchMoves.CHIME_WARNING + 1,
                    "la stase part a la frappe de la sonnerie : " + stasis + " pour une sonnerie a " + chime);
            fight.cleanUp();
            helper.succeed();
        }));
    }

    /**
     * La stase finit avec le combat ou sa cible. Le joueur fige se deconnecte : l'heure ne frappe personne (son voisin garde ses PV), sans
     * erreur. Le joueur fige meurt : l'effet est parti, l'heure ne frappe pas. Au repos, la stase est retiree et les marques s'eteignent.
     */
    @GameTest(template = "empty", batch = "chronarch_stasis_end", timeoutTicks = 320)
    public static void stasisEndsOnRestLogoutAndDeath(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer leaver = fight.fighter("stase_depart", fight.spot(hour(3), 10, AIR), false);
        TestPlayer witness3 = fight.fighter("stase_temoin_3", fight.spot(hour(3) + 0.1f, 16, AIR), false);
        TestPlayer doomed = fight.fighter("stase_mort", fight.spot(hour(6), 10, AIR), false);
        TestPlayer witness6 = fight.fighter("stase_temoin_6", fight.spot(hour(6) + 0.1f, 16, AIR), false);
        TestPlayer rester = fight.fighter("stase_repos", fight.spot(hour(9), 10, AIR), false);
        Chronarch chronarch = fight.open();
        ChronarchMoves moves = chronarch.moves();
        long[] start = {0};
        int[] part = {0};
        int lightAt = ChronarchMoves.STASIS_WARNING + ChronarchMoves.HOUR_LIGHT;
        int after = ChronarchMoves.STASIS_WARNING + ChronarchMoves.HOUR_STRIKE + 5;
        fight.guard(() -> {
            quiet(chronarch);
            start[0] = fight.level.getGameTime();
            moves.stasis(leaver);
        });
        helper.onEachTick(() -> fight.guard(() -> {
            long now = fight.level.getGameTime();
            long since = now - start[0];
            if (part[0] == 0) {
                if (since == lightAt) {
                    helper.assertTrue(frozen(leaver) && lit(fight, 3), "fige, son heure allumee");
                    leaver.leave();
                    NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(leaver));
                } else if (since == lightAt + 2) {
                    helper.assertTrue(!moves.stasisPending() && litHours(fight).isEmpty(), "parti, sa stase est finie et son heure eteinte : " + litHours(fight));
                } else if (since == after) {
                    helper.assertTrue(witness3.getHealth() == 20, "l'heure du parti ne frappe personne : son voisin a " + witness3.getHealth() + " PV");
                    part[0] = 1;
                    start[0] = now;
                    moves.stasis(doomed);
                }
            } else if (part[0] == 1) {
                if (since == lightAt) {
                    helper.assertTrue(frozen(doomed) && lit(fight, 6), "fige, son heure allumee");
                    doomed.kill();
                    helper.assertTrue(doomed.isDeadOrDying(), "il est mort");
                } else if (since == lightAt + 2) {
                    helper.assertFalse(doomed.hasEffect(PikoEffects.STASIS), "mort, la stase est partie");
                    helper.assertTrue(!moves.stasisPending() && litHours(fight).isEmpty(), "sa stase est finie et son heure eteinte : " + litHours(fight));
                } else if (since == after) {
                    helper.assertTrue(witness6.getHealth() == 20, "l'heure du mort ne frappe pas : son voisin a " + witness6.getHealth() + " PV");
                    part[0] = 2;
                    start[0] = now;
                    moves.stasis(rester);
                }
            } else if (since == lightAt) {
                helper.assertTrue(frozen(rester) && lit(fight, 9), "fige, son heure allumee");
                chronarch.startRest();
                helper.assertTrue(chronarch.isResting(), "au repos");
                helper.assertFalse(rester.hasEffect(PikoEffects.STASIS), "au repos, la stase est retiree");
                helper.assertTrue(!moves.stasisPending() && litHours(fight).isEmpty(), "au repos, plus de stase et les marques s'eteignent : " + litHours(fight));
                fight.cleanUp();
                helper.succeed();
            }
        }));
    }

    /**
     * Un joueur en creatif et un spectateur dans le secteur 3 qui sonne, sur la trajectoire de la grande aiguille, a minuit, ne perdent
     * rien, et la stase ne les vise jamais : elle vise le seul joueur en survie. Tout passe par le vrai tick du Chronarque.
     */
    @GameTest(template = "empty", batch = "chronarch_spares", timeoutTicks = 200)
    public static void chronarchSparesCreativeAndSpectators(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer creative = fight.fighter("createur", fight.spot(EAST, 10, 0), true);
        TestPlayer spectator = fight.fighter("spectateur", fight.spot(EAST, 12, 0), true);
        TestPlayer survivor = sturdy(fight.fighter("survivant", fight.spot(hour(9), 10, AIR), false));
        Chronarch chronarch = fight.open();
        ChronarchMoves moves = chronarch.moves();
        List<UUID> turns = new ArrayList<>();
        long[] start = {0};
        float handStart = EAST - 0.3f;
        fight.guard(() -> {
            creative.setGameMode(GameType.CREATIVE);
            spectator.setGameMode(GameType.SPECTATOR);
            quiet(chronarch);
            chronarch.setClock(Chronarch.MIDNIGHT);
            start[0] = fight.level.getGameTime();
            chronarch.hands().setAngle(DialHands.Kind.LONG, handStart, start[0]);
            chronarch.onGesture(event -> {
                if (event == Chronarch.EVENT_STASIS) {
                    turns.add(moves.stasisTarget());
                }
            });
            moves.chime(Set.of(3));
            moves.setStasisTimer(1);
        });
        int end = ChronarchMoves.CHIME_WARNING + ChronarchMoves.STASIS_WARNING + ChronarchMoves.HOUR_STRIKE + 2;
        helper.onEachTick(() -> fight.guard(() -> {
            for (TestPlayer spared : List.of(creative, spectator)) {
                helper.assertTrue(spared.getHealth() == 20, spared.getScoreboardName() + " ne perd rien : " + spared.getHealth() + " PV");
                helper.assertFalse(spared.hasEffect(PikoEffects.STASIS) || turns.contains(spared.getUUID()), spared.getScoreboardName() + " n'est jamais vise");
            }
            long since = fight.level.getGameTime() - start[0];
            if (since == end) {
                float hand = chronarch.hands().angle(DialHands.Kind.LONG, fight.level.getGameTime());
                helper.assertTrue(DialHands.swept(handStart, hand, EAST, 0) && gap(hand, EAST) > 0.1f, "l'aiguille est passee sur eux : elle est a " + hand);
                helper.assertTrue(chronarch.pastMidnight(), "minuit a sonne");
                helper.assertTrue(turns.equals(List.of(survivor.getUUID())), "la stase a vise le joueur en survie, lui seul : " + turns);
                helper.assertTrue(survivor.getHealth() < 1000, "minuit et la stase l'ont frappe : " + survivor.getHealth() + " PV");
                fight.cleanUp();
                helper.succeed();
            }
        }));
    }

    /**
     * En pleine stase et sonnerie, on sauve puis on recharge le Chronarque : la phase, l'horloge, l'angle des aiguilles, l'epuisement et les
     * minuteurs de la sonnerie et de la stase reviennent. Ses attaques repartent a neuf : rien en cours, toutes les marques s'eteignent, et
     * aucune frappe en cours ne tombe.
     */
    @GameTest(template = "empty", batch = "chronarch_reload", timeoutTicks = 200)
    public static void chronarchSurvivesSaveAndLoad(GameTestHelper helper) {
        Fight fight = new Fight(helper);
        TestPlayer still = fight.fighter("recharge_fige", fight.spot(hour(3), 10, AIR), false);
        TestPlayer rung = fight.fighter("recharge_sonne", fight.spot(hour(6), 10, AIR), false);
        Chronarch chronarch = fight.open();
        ChronarchMoves moves = chronarch.moves();
        Chronarch[] copy = new Chronarch[1];
        long[] start = {0};
        int chimeAt = ChronarchMoves.STASIS_WARNING + ChronarchMoves.HOUR_LIGHT + 2;
        int saveAt = chimeAt + 8;
        fight.guard(() -> {
            quiet(chronarch);
            chronarch.setClock(1234);
            chronarch.setPhase(Chronarch.Phase.SECOND);
            moves.setChimeTimer(777);
            moves.setStasisTimer(333);
            start[0] = fight.level.getGameTime();
            moves.stasis(still);
        });
        helper.onEachTick(() -> fight.guard(() -> {
            long now = fight.level.getGameTime();
            long since = now - start[0];
            if (since == chimeAt) {
                moves.chime(Set.of(6));
            } else if (since == saveAt) {
                helper.assertTrue(frozen(still) && moves.stasisPending() && moves.chimePending(), "en pleine stase et sonnerie");
                helper.assertTrue(litHours(fight).equals(List.of(3, 6)), "l'heure du fige et la sonnerie sont allumees : " + litHours(fight));
                // epuise juste avant de sauver (epuise plus tot, la stase et la sonnerie attendraient) : l'epuisement doit revenir, et il
                // finit assez vite pour que le relu puisse frapper s'il avait garde quelque chose en cours
                chronarch.exhaust(3);
                CompoundTag saved = chronarch.saveWithoutId(new CompoundTag());
                CompoundTag savedMoves = saved.getCompound("moves");
                helper.assertTrue(savedMoves.contains("chime_timer") && savedMoves.contains("stasis_timer") && savedMoves.contains("pendulum_cooldown")
                        && savedMoves.hasUUID("stasis_turn") && savedMoves.getUUID("stasis_turn").equals(still.getUUID()), "la cle moves : " + savedMoves);
                Chronarch loaded = PikoEntities.CHRONARCH.get().create(fight.level);
                loaded.load(saved);
                helper.assertTrue(loaded.phase() == Chronarch.Phase.SECOND, "la phase revient : " + loaded.phase());
                helper.assertTrue(loaded.clock() == chronarch.clock(), "l'horloge revient : " + loaded.clock() + " pour " + chronarch.clock());
                helper.assertTrue(gap(loaded.hands().angle(DialHands.Kind.LONG, now), chronarch.hands().angle(DialHands.Kind.LONG, now)) < 1e-3f,
                        "l'angle de la grande aiguille revient");
                long exhausted = saved.getLong("exhausted");
                helper.assertTrue(exhausted > now && loaded.isExhausted() && loaded.saveWithoutId(new CompoundTag()).getLong("exhausted") == exhausted,
                        "l'epuisement revient : " + exhausted);
                helper.assertTrue(loaded.moves().chimeTimer() == moves.chimeTimer() && loaded.moves().stasisTimer() == moves.stasisTimer(),
                        "les minuteurs reviennent : " + loaded.moves().chimeTimer() + " et " + loaded.moves().stasisTimer() + " pour "
                                + moves.chimeTimer() + " et " + moves.stasisTimer());
                helper.assertTrue(!loaded.moves().chimePending() && !loaded.moves().stasisPending() && !loaded.moves().pendulumPending(),
                        "relu, rien n'est en cours");
                chronarch.discard();
                copy[0] = loaded;
                fight.chronarch = loaded;
                helper.assertTrue(fight.level.addFreshEntity(loaded), "le Chronarque relu revient dans le niveau");
            } else if (since == saveAt + 2) {
                helper.assertTrue(litHours(fight).isEmpty(), "relu, toutes les marques sont eteintes : " + litHours(fight));
            } else if (since == ChronarchMoves.STASIS_WARNING + ChronarchMoves.HOUR_STRIKE + ChronarchMoves.CHIME_WARNING + 5) {
                helper.assertTrue(still.getHealth() == 20 && rung.getHealth() == 20, "aucune frappe en cours ne tombe : " + still.getHealth() + " et "
                        + rung.getHealth() + " PV");
                helper.assertTrue(!copy[0].moves().stasisPending() && !copy[0].moves().chimePending() && litHours(fight).isEmpty(), "toujours rien en cours");
                fight.cleanUp();
                helper.succeed();
            }
        }));
    }
}

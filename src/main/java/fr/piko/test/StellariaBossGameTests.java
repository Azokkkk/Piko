package fr.piko.test;

import static fr.piko.test.BossTestKit.assertHealth;
import static fr.piko.test.BossTestKit.hit;
import static fr.piko.test.BossTestKit.joined;
import static fr.piko.test.BossTestKit.loadChunksAround;
import static fr.piko.test.BossTestKit.near;
import static fr.piko.test.BossTestKit.sources;

import fr.piko.Piko;
import fr.piko.pikocat.PikoCat;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDamageTypes;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.DecorBlock;
import fr.piko.stellaria.SanctuaryLayout;
import fr.piko.stellaria.SanctuaryRoom;
import fr.piko.stellaria.StellariaAdvancements;
import fr.piko.stellaria.TallDecorBlock;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.stellaria.boss.archon.Archon;
import fr.piko.stellaria.boss.archon.ArchonSummon;
import fr.piko.stellaria.boss.archon.PrayerOrb;
import fr.piko.stellaria.boss.archon.StarPrayerItem;
import fr.piko.stellaria.entity.StellarSentinel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Socle des boss de Stellaria : PV selon le groupe, degats comptes par joueur, plafonds, arene, repos et victoire. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StellariaBossGameTests {
    private static final BlockPos BOSS = new BlockPos(3, 2, 3);

    private static Archon archon(GameTestHelper helper) {
        return helper.spawn(PikoEntities.ARCHON.get(), BOSS);
    }

    /** PV max = base x (1 + 0,5 x (joueurs - 1)), au plus 8 joueurs comptes ; personne compte comme un joueur seul. */
    @GameTest(template = "empty")
    public static void healthScalesWithPlayers(GameTestHelper helper) {
        helper.assertTrue(StellariaBoss.healthFactor(1) == 1, "seul : x1, pas " + StellariaBoss.healthFactor(1));
        helper.assertTrue(StellariaBoss.healthFactor(2) == 1.5, "a deux : x1,5, pas " + StellariaBoss.healthFactor(2));
        helper.assertTrue(StellariaBoss.healthFactor(4) == 2.5, "a quatre : x2,5, pas " + StellariaBoss.healthFactor(4));
        helper.assertTrue(StellariaBoss.healthFactor(9) == 4.5, "a neuf : compte pour huit, x4,5, pas " + StellariaBoss.healthFactor(9));
        helper.assertTrue(StellariaBoss.healthFactor(0) == 1, "personne : compte pour un, x1, pas " + StellariaBoss.healthFactor(0));
        helper.succeed();
    }

    /** Invoquee pour quatre : 800 x 2,5 = 2 000 PV, et elle est au plein. */
    @GameTest(template = "empty7")
    public static void summonedForFourHasTwoThousandHp(GameTestHelper helper) {
        Archon archon = archon(helper);
        archon.onSummoned(4);
        helper.assertTrue(archon.getMaxHealth() == 2000 && archon.getHealth() == 2000,
                "2 000 PV sur 2 000, pas " + archon.getHealth() + " sur " + archon.getMaxHealth());
        helper.succeed();
    }

    /** Le plafond de 1 024 PV de Minecraft est releve (access transformer) : l'Archonte invoquee pour huit a ses 3 600 PV. */
    @GameTest(template = "empty7")
    public static void maxHealthCapAllowsBossHp(GameTestHelper helper) {
        double cap = ((RangedAttribute) Attributes.MAX_HEALTH.value()).getMaxValue();
        helper.assertTrue(cap >= 1_000_000, "plafond des PV max d'au moins 1 000 000, pas " + cap);
        Archon archon = archon(helper);
        archon.onSummoned(8);
        helper.assertTrue(archon.getMaxHealth() == 3600 && archon.getHealth() == 3600,
                "3 600 PV sur 3 600, pas " + archon.getHealth() + " sur " + archon.getMaxHealth());
        helper.succeed();
    }

    /** Aucun coup n'enleve plus de 5 % des PV max, quel que soit l'equipement. */
    @GameTest(template = "empty7")
    public static void hitIsCappedAtFivePercent(GameTestHelper helper) {
        Archon archon = archon(helper);
        helper.assertTrue(archon.hurt(hit(helper, near(helper, archon, "boss_cinq", 3)), 10_000), "le coup est accepte");
        assertHealth(helper, archon, 760);
        helper.succeed();
    }

    /** Trois joueurs frappent au meme tick : le boss ne perd pas plus de 10 % de ses PV max par seconde. */
    @GameTest(template = "empty7")
    public static void secondIsCappedAtTenPercent(GameTestHelper helper) {
        Archon archon = archon(helper);
        saturateSecond(helper, archon, "boss_dix");
        helper.succeed();
    }

    /** Trois joueurs frappent au meme tick de toute leur force : le plafond par seconde est atteint, 720 PV. Rend le premier. */
    private static TestPlayer saturateSecond(GameTestHelper helper, Archon archon, String name) {
        TestPlayer a = near(helper, archon, name + "_a", 3);
        archon.hurt(hit(helper, a), 10_000);
        archon.hurt(hit(helper, near(helper, archon, name + "_b", -3)), 10_000);
        archon.hurt(hit(helper, near(helper, archon, name + "_c", 2)), 10_000);
        assertHealth(helper, archon, 720);
        return a;
    }

    /** La fenetre de 20 ticks passe : le coup suivant porte de nouveau (sinon le boss deviendrait immortel). */
    @GameTest(template = "empty7")
    public static void secondWindowExpires(GameTestHelper helper) {
        Archon archon = archon(helper);
        TestPlayer a = saturateSecond(helper, archon, "boss_fenetre");
        helper.runAfterDelay(21, () -> {
            helper.assertTrue(archon.hurt(hit(helper, a), 10_000), "21 ticks apres, le coup est accepte");
            assertHealth(helper, archon, 680);
            helper.succeed();
        });
    }

    /** Deux joueurs frappent au meme tick : chacun a son propre delai, les deux coups portent autant. */
    @GameTest(template = "empty7")
    public static void groupHitsAddUp(GameTestHelper helper) {
        Archon archon = archon(helper);
        TestPlayer a = near(helper, archon, "boss_groupe_a", 3);
        TestPlayer b = near(helper, archon, "boss_groupe_b", -3);
        float start = archon.getHealth();
        helper.assertTrue(archon.hurt(hit(helper, a), 6), "le coup de A est accepte");
        float afterA = archon.getHealth();
        helper.assertTrue(archon.hurt(hit(helper, b), 6), "le coup de B, au meme tick, est accepte");
        float lossA = start - afterA;
        float lossB = afterA - archon.getHealth();
        helper.assertTrue(lossA > 0 && lossB > 0, "les deux coups portent : A " + lossA + ", B " + lossB);
        helper.assertTrue(Math.abs(lossA - lossB) < 0.001f, "autant l'un que l'autre : A " + lossA + ", B " + lossB);
        helper.succeed();
    }

    /** Un meme joueur ne frappe qu'une fois toutes les 10 ticks. */
    @GameTest(template = "empty7")
    public static void samePlayerWaitsTenTicks(GameTestHelper helper) {
        Archon archon = archon(helper);
        TestPlayer a = near(helper, archon, "boss_delai", 3);
        helper.assertTrue(archon.hurt(hit(helper, a), 6), "le premier coup est accepte");
        helper.assertFalse(archon.hurt(hit(helper, a), 6), "le deuxieme coup, au meme tick, est refuse");
        helper.runAfterDelay(9, () -> helper.assertFalse(archon.hurt(hit(helper, a), 6), "9 ticks apres, toujours refuse"));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(archon.hurt(hit(helper, a), 6), "10 ticks apres, accepte");
            helper.succeed();
        });
    }

    /** Le coup d'un animal apprivoise (loup, PikoCat) compte pour son maitre, qui devient participant et partage son delai. */
    @GameTest(template = "empty7")
    public static void petCountsForItsOwner(GameTestHelper helper) {
        Archon archon = archon(helper);
        TestPlayer a = joined(helper, archon, "boss_loup", 3);
        TestPlayer b = joined(helper, archon, "boss_chat", -3);
        try {
            Wolf wolf = helper.spawn(EntityType.WOLF, new BlockPos(1, 2, 1));
            wolf.tame(a);
            helper.assertTrue(archon.hurt(sources(helper).mobAttack(wolf), 6), "le coup du loup est accepte");
            helper.assertTrue(archon.participants().contains(a.getUUID()), "son maitre participe");
            helper.assertFalse(archon.hurt(hit(helper, a), 6), "le maitre, au meme tick, partage le delai de son loup");

            PikoCat cat = PikoCatTravelGameTests.cat(helper, b, new BlockPos(5, 2, 1));
            helper.assertTrue(archon.hurt(sources(helper).mobAttack(cat), 6), "le coup du PikoCat est accepte");
            helper.assertTrue(archon.participants().contains(b.getUUID()), "le maitre du PikoCat participe");
            helper.assertTrue(archon.participants().size() == 2, "deux participants, pas " + archon.participants().size());
        } finally {
            a.leave();
            b.leave();
        }
        helper.succeed();
    }

    /** Une machine, son animal, un joueur a 60 blocs et une fleche sans tireur ne font aucun degat. */
    @GameTest(template = "empty7")
    public static void machinesAndFarPlayersDoNothing(GameTestHelper helper) {
        Archon archon = archon(helper);
        ServerPlayer machine = AutocraftGameTests.fakePlayer(helper, "boss_machine", GameType.SURVIVAL);
        machine.moveTo(archon.getX() + 3, archon.getY(), archon.getZ());
        helper.assertFalse(archon.hurt(hit(helper, machine), 10), "une machine ne blesse pas le boss");
        Wolf wolf = helper.spawn(EntityType.WOLF, new BlockPos(1, 2, 1));
        wolf.tame(machine);
        helper.assertFalse(archon.hurt(sources(helper).mobAttack(wolf), 10), "le loup d'une machine ne blesse pas le boss");

        helper.assertFalse(archon.hurt(hit(helper, near(helper, archon, "boss_loin", 60)), 10), "un joueur a 60 blocs ne blesse pas le boss");

        Arrow arrow = new Arrow(EntityType.ARROW, helper.getLevel());
        arrow.setPos(archon.getX() + 2, archon.getY() + 1, archon.getZ());
        helper.assertFalse(archon.hurt(sources(helper).arrow(arrow, null), 10), "une fleche sans tireur ne blesse pas le boss");

        assertHealth(helper, archon, 800);
        helper.assertTrue(archon.participants().isEmpty(), "aucun participant");
        helper.succeed();
    }

    /** Un degat d'effet sans source (poison, magie) compte, mais ne fait de personne un participant. */
    @GameTest(template = "empty7")
    public static void magicCountsWithoutParticipant(GameTestHelper helper) {
        Archon archon = archon(helper);
        helper.assertTrue(archon.hurt(sources(helper).magic(), 10), "la magie est acceptee");
        helper.assertTrue(archon.getHealth() < 800, "elle blesse, PV " + archon.getHealth());
        helper.assertTrue(archon.participants().isEmpty(), "aucun participant");
        helper.succeed();
    }

    /** /kill passe toujours, sans plafond. */
    @GameTest(template = "empty7")
    public static void killStillWorks(GameTestHelper helper) {
        Archon archon = archon(helper);
        archon.kill();
        helper.assertFalse(archon.isAlive(), "/kill abat le boss, PV " + archon.getHealth());
        helper.succeed();
    }

    /**
     * Une execution (comme l'affixe Executing d'Apotheosis : PV mis a zero puis {@code die()}, sans passer par les degats ni les
     * plafonds) ne la tue pas : elle garde ses PV d'avant, et son participant A n'a rien. Une execution apres sa vraie mort ne la
     * ramene pas.
     */
    @GameTest(template = "empty7")
    public static void executionDoesNotKillBoss(GameTestHelper helper) {
        Archon archon = archon(helper);
        TestPlayer a = joined(helper, archon, "boss_execution", 3);
        try {
            DamageSource execution = new DamageSource(helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(PikoDamageTypes.EXECUTION), a);
            helper.assertTrue(execution.is(PikoDamageTypes.IS_EXECUTION), "piko:execution est dans le tag piko:is_execution");
            helper.assertTrue(archon.hurt(hit(helper, a), 6), "A frappe et participe");
            float before = archon.getHealth();
            archon.setHealth(0);
            archon.die(execution);
            helper.assertTrue(archon.isAlive() && !archon.isDeadOrDying(), "executee, elle vit, PV " + archon.getHealth());
            assertHealth(helper, archon, before);
            helper.assertTrue(a.getInventory().countItem(PikoItems.ARCHON_HALO.get()) == 0 && a.totalExperience == 0, "A n'a ni halo ni XP");
            helper.assertFalse(StellariaAdvancements.has(a, "archon"), "A n'a pas le progres");

            archon.kill();
            helper.assertTrue(archon.isDeadOrDying(), "/kill l'abat apres l'execution refusee");
            archon.setHealth(0);
            archon.die(execution);
            helper.assertTrue(archon.isDeadOrDying() && archon.getHealth() == 0, "une execution apres sa mort ne la ramene pas, PV " + archon.getHealth());
        } finally {
            a.leave();
        }
        helper.succeed();
    }

    /** Ni chute, ni noyade, ni etouffement, ni ecrasement, ni vide. */
    @GameTest(template = "empty7")
    public static void immuneToFallDrownWallCrammingAndVoid(GameTestHelper helper) {
        Archon archon = archon(helper);
        DamageSources sources = sources(helper);
        for (DamageSource source : List.of(sources.fall(), sources.drown(), sources.inWall(), sources.cramming(), sources.fellOutOfWorld())) {
            helper.assertFalse(archon.hurt(source, 10), "aucun degat de " + source.getMsgId());
        }
        assertHealth(helper, archon, 800);
        helper.succeed();
    }

    /** Personne a 48 blocs pendant 600 ticks : le boss rentre chez lui, oublie ses participants et regagne 2 % de PV par seconde. */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void restHealsAndResets(GameTestHelper helper) {
        Archon archon = archon(helper);
        Vec3 home = Vec3.atBottomCenterOf(archon.home());
        helper.assertTrue(archon.hurt(hit(helper, near(helper, archon, "boss_repos", 3)), 6), "le coup est accepte");
        helper.assertFalse(archon.participants().isEmpty(), "un participant avant le repos");
        archon.setHealth(400);
        archon.moveTo(home.x + 2, home.y, home.z);
        long now = helper.getLevel().getGameTime();
        archon.restIfAlone(now + 599);
        helper.assertFalse(archon.isResting(), "599 ticks sans personne : pas encore de repos");
        archon.restIfAlone(now + 601);
        helper.assertTrue(archon.isResting(), "601 ticks sans personne : repos");
        helper.assertTrue(archon.participants().isEmpty(), "participants oublies, pas " + archon.participants().size());
        helper.assertTrue(archon.position().distanceTo(home) < 0.01, "de retour au point d'attache, a " + archon.position().distanceTo(home));
        helper.runAfterDelay(40, () -> {
            float expected = 400 + 2 * 0.02f * 800 - 1;
            helper.assertTrue(archon.getHealth() >= expected, "2 % par seconde : au moins " + expected + " PV, pas " + archon.getHealth());
            helper.assertTrue(archon.isResting(), "toujours au repos sans coup");
            helper.succeed();
        });
    }

    /** Invoque pour huit puis laisse : au premier coup apres le repos, il recompte le joueur seul et n'a plus que 800 PV max. */
    @GameTest(template = "empty7")
    public static void recountAfterRest(GameTestHelper helper) {
        Archon archon = archon(helper);
        archon.onSummoned(8);
        archon.startRest();
        TestPlayer a = joined(helper, archon, "boss_recompte", 3);
        try {
            helper.assertTrue(archon.hurt(hit(helper, a), 6), "le coup est accepte");
            helper.assertTrue(archon.getMaxHealth() == 800, "un joueur seul : 800 PV max, pas " + archon.getMaxHealth());
            helper.assertFalse(archon.isResting(), "le coup met fin au repos");
        } finally {
            a.leave();
        }
        helper.succeed();
    }

    /** Un poison qui tique pendant le repos ne recompte pas le groupe : sinon, sans personne autour, huit joueurs tomberaient a un. */
    @GameTest(template = "empty7")
    public static void uncreditedHitDoesNotRecount(GameTestHelper helper) {
        Archon archon = archon(helper);
        archon.onSummoned(8);
        archon.startRest();
        helper.assertTrue(archon.hurt(sources(helper).magic(), 10), "la magie est acceptee");
        helper.assertTrue(archon.getMaxHealth() == 3600, "toujours 3 600 PV max, pas " + archon.getMaxHealth());
        helper.assertTrue(archon.isResting(), "la magie ne met pas fin au repos");
        helper.succeed();
    }

    /**
     * Un participant tombe a plus de 16 blocs sous le sol de l'arene (ici 17, 20 sous le point de retour) y revient : 4 degats,
     * Chute lente 3 s, Cecite 1 s.
     */
    @GameTest(template = "empty7")
    public static void fallingParticipantReturns(GameTestHelper helper) {
        Archon archon = archon(helper);
        // le point de retour de l'Archonte est son point d'attache
        BlockPos point = archon.home();
        TestPlayer a = joined(helper, archon, "boss_chute_a", 3);
        TestPlayer b = joined(helper, archon, "boss_chute_b", -3);
        try {
            helper.assertTrue(archon.hurt(hit(helper, a), 6) && archon.hurt(hit(helper, b), 6), "A et B participent");
            a.moveTo(a.getX(), point.getY() - 20, a.getZ());
            b.moveTo(b.getX(), point.getY() - 15, b.getZ());
            archon.checkParticipants();
            helper.assertTrue(a.blockPosition().equals(point), "A revient au point de retour " + point + ", pas " + a.blockPosition());
            helper.assertTrue(a.getHealth() == 16, "A prend 4 degats : 16 PV, pas " + a.getHealth());
            helper.assertTrue(a.hasEffect(MobEffects.SLOW_FALLING) && a.getEffect(MobEffects.SLOW_FALLING).getDuration() == 60,
                    "A a Chute lente pour 60 ticks");
            helper.assertTrue(a.hasEffect(MobEffects.BLINDNESS) && a.getEffect(MobEffects.BLINDNESS).getDuration() == 20,
                    "A a Cecite pour 20 ticks");
            helper.assertTrue(b.getY() == point.getY() - 15 && b.getHealth() == 20, "B, 15 blocs sous le point de retour, reste ou il est");
        } finally {
            a.leave();
            b.leave();
        }
        helper.succeed();
    }

    /**
     * Le retour d'arene se compte depuis le sol de l'arene (pour l'Archonte, 3 blocs sous son point de retour), dans la colonne de
     * l'arene (son rayon et la marge : 14 blocs a l'horizontale). A, 16 blocs sous le sol, reste ; B, 17 blocs dessous, revient ;
     * C, 20 blocs sous le sol mais a 20 blocs a l'horizontale (descendu ailleurs dans le sanctuaire), reste.
     */
    @GameTest(template = "empty7")
    public static void arenaReturnCountsFromTheFloor(GameTestHelper helper) {
        Archon archon = archon(helper);
        BlockPos point = archon.home();
        int floor = point.getY() - 3;
        TestPlayer a = joined(helper, archon, "boss_sol_a", 3);
        TestPlayer b = joined(helper, archon, "boss_sol_b", -3);
        TestPlayer c = joined(helper, archon, "boss_sol_c", 2);
        try {
            helper.assertTrue(archon.hurt(hit(helper, a), 6) && archon.hurt(hit(helper, b), 6) && archon.hurt(hit(helper, c), 6),
                    "A, B et C participent");
            a.moveTo(a.getX(), floor - 16, a.getZ());
            b.moveTo(b.getX(), floor - 17, b.getZ());
            c.moveTo(point.getX() + 0.5 + 20, floor - 20, point.getZ() + 0.5);
            archon.checkParticipants();
            helper.assertTrue(a.getY() == floor - 16 && a.getHealth() == 20,
                    "A, 16 blocs sous le sol, reste ou il est : " + (floor - a.getY()) + " blocs sous le sol, " + a.getHealth() + " PV");
            helper.assertTrue(b.blockPosition().equals(point), "B, 17 blocs sous le sol, revient au point de retour " + point + ", pas " + b.blockPosition());
            helper.assertTrue(c.getY() == floor - 20 && c.getHealth() == 20,
                    "C, a 20 blocs a l'horizontale, reste ou il est : " + (floor - c.getY()) + " blocs sous le sol, " + c.getHealth() + " PV");
        } finally {
            a.leave();
            b.leave();
            c.leave();
        }
        helper.succeed();
    }

    /**
     * A a frappe, B non : a la mort, A recoit le halo, l'XP et le progres ; B rien ; aucun objet de Piko ne tombe au sol. Ce qu'un autre
     * mod ajoute au butin du boss (l'essence de Mystical Agriculture, par exemple) peut tomber : les boss le gardent (decision du
     * 23 novembre 2026).
     */
    @GameTest(template = "empty7")
    public static void rewardsGoToParticipantsOnly(GameTestHelper helper) {
        Archon archon = archon(helper);
        TestPlayer a = joined(helper, archon, "boss_victoire_a", 3);
        TestPlayer b = joined(helper, archon, "boss_victoire_b", -3);
        try {
            helper.assertTrue(archon.hurt(hit(helper, a), 6), "A frappe");
            archon.die(hit(helper, a));
            helper.assertTrue(a.getInventory().countItem(PikoItems.ARCHON_HALO.get()) == 1,
                    "A a un halo, pas " + a.getInventory().countItem(PikoItems.ARCHON_HALO.get()));
            helper.assertTrue(a.totalExperience == 300, "A a 300 XP, pas " + a.totalExperience);
            helper.assertTrue(StellariaAdvancements.has(a, "archon"), "A a le progres piko:archon");
            helper.assertTrue(b.getInventory().countItem(PikoItems.ARCHON_HALO.get()) == 0 && b.totalExperience == 0, "B n'a rien");
            helper.assertFalse(StellariaAdvancements.has(b, "archon"), "B n'a pas le progres");
            List<ItemEntity> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(archon.home()).inflate(3),
                    item -> Piko.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).getNamespace()));
            helper.assertTrue(dropped.isEmpty(), "aucun objet de Piko au sol, pas " + dropped.stream().map(ItemEntity::getItem).toList());
        } finally {
            a.leave();
            b.leave();
        }
        helper.succeed();
    }

    /** La recompense de l'Archonte : un halo et un trophee, un de chaque, et rien d'autre. */
    @GameTest(template = "empty")
    public static void archonGivesHaloAndTrophy(GameTestHelper helper) {
        Archon archon = helper.spawn(PikoEntities.ARCHON.get(), new BlockPos(1, 2, 1));
        TestPlayer a = joined(helper, archon, "boss_trophee", 2);
        try {
            helper.assertTrue(archon.hurt(hit(helper, a), 6), "A frappe");
            archon.die(hit(helper, a));
            int halos = a.getInventory().countItem(PikoItems.ARCHON_HALO.get());
            int trophies = a.getInventory().countItem(PikoItems.ARCHON_TROPHY.get());
            helper.assertTrue(halos == 1 && trophies == 1, "un halo et un trophee, pas " + halos + " et " + trophies);
            // la pomme doree vient du modificateur de butin du pack de test : elle arrive au participant comme le reste
            helper.assertTrue(a.getInventory().countItem(net.minecraft.world.item.Items.GOLDEN_APPLE) == 1, "la pomme doree du modificateur de test");
            long stacks = a.getInventory().items.stream().filter(stack -> !stack.isEmpty() && !stack.is(net.minecraft.world.item.Items.GOLDEN_APPLE)).count();
            helper.assertTrue(stacks == 2, "rien d'autre que le halo et le trophee : " + stacks + " piles");
        } finally {
            a.leave();
        }
        helper.succeed();
    }

    /** Inventaire plein : le halo tombe juste au-dessus du point de retour, a A seul, et n'expire jamais. */
    @GameTest(template = "empty7")
    public static void fullInventoryRewardFallsAtReturnPoint(GameTestHelper helper) {
        Archon archon = archon(helper);
        BlockPos point = archon.home();
        TestPlayer a = joined(helper, archon, "boss_plein", 3);
        try {
            helper.assertTrue(archon.hurt(hit(helper, a), 6), "A frappe");
            for (int i = 0; i < a.getInventory().items.size(); i++) {
                a.getInventory().items.set(i, new ItemStack(Items.DIRT, 64));
            }
            archon.die(hit(helper, a));
            helper.assertTrue(a.getInventory().countItem(PikoItems.ARCHON_HALO.get()) == 0, "pas de place pour le halo");
            assertHaloKeptFor(helper, point, a);
            helper.assertTrue(a.totalExperience == 300, "l'XP arrive quand meme, pas " + a.totalExperience);
        } finally {
            a.leave();
        }
        helper.succeed();
    }

    /** Un seul halo a moins de 2 blocs au-dessus du point de retour, que seul ce joueur peut ramasser, et qui n'expire jamais. */
    private static void assertHaloKeptFor(GameTestHelper helper, BlockPos point, ServerPlayer player) {
        List<ItemEntity> halos = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(point.getX(), point.getY(), point.getZ(), point.getX() + 1, point.getY() + 2, point.getZ() + 1),
                item -> item.getItem().is(PikoItems.ARCHON_HALO.get()));
        helper.assertTrue(halos.size() == 1 && halos.get(0).getItem().getCount() == 1,
                "un halo a moins de 2 blocs au-dessus du point de retour, pas " + halos.size());
        helper.assertTrue(player.getUUID().equals(halos.get(0).getTarget()), "reserve a " + player.getName().getString()
                + ", pas a " + halos.get(0).getTarget());
        helper.assertTrue(halos.get(0).getAge() == -32768, "sans fin de vie (age -32768), pas " + halos.get(0).getAge());
    }

    /** Le coup fatal d'un joueur qui n'avait jamais frappe compte : il devient participant avant la mort du boss. */
    @GameTest(template = "empty7")
    public static void killingBlowRewardsFirstTimeParticipant(GameTestHelper helper) {
        Archon archon = archon(helper);
        TestPlayer a = joined(helper, archon, "boss_coup_fatal", 3);
        try {
            archon.setHealth(10);
            helper.assertTrue(archon.hurt(hit(helper, a), 100), "le premier et dernier coup de A est accepte");
            helper.assertTrue(archon.isDeadOrDying(), "le boss meurt, PV " + archon.getHealth());
            helper.assertTrue(a.getInventory().countItem(PikoItems.ARCHON_HALO.get()) == 1,
                    "A a un halo, pas " + a.getInventory().countItem(PikoItems.ARCHON_HALO.get()));
            helper.assertTrue(a.totalExperience == 300, "A a 300 XP, pas " + a.totalExperience);
            helper.assertTrue(StellariaAdvancements.has(a, "archon"), "A a le progres piko:archon");
        } finally {
            a.leave();
        }
        helper.succeed();
    }

    /**
     * Un participant mort a 48 blocs : sa part tombe au point de retour (a lui seul, sans fin de vie), son XP aussi, en orbes ;
     * il a le progres. Ajoutes a son inventaire, objets et XP seraient perdus a sa reapparition.
     */
    @GameTest(template = "empty7")
    public static void deadParticipantShareFallsAtReturnPoint(GameTestHelper helper) {
        Archon archon = archon(helper);
        BlockPos point = archon.home();
        TestPlayer a = joined(helper, archon, "boss_mort", 3);
        try {
            helper.assertTrue(archon.hurt(hit(helper, a), 6), "A frappe");
            a.kill();
            helper.assertFalse(a.isAlive(), "A est mort");
            archon.die(sources(helper).magic());
            assertHaloKeptFor(helper, point, a);
            helper.assertTrue(a.getInventory().countItem(PikoItems.ARCHON_HALO.get()) == 0 && a.totalExperience == 0,
                    "rien dans l'inventaire ni l'XP du mort");
            List<ExperienceOrb> orbs = helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(point).inflate(1));
            helper.assertFalse(orbs.isEmpty(), "l'XP de A tombe en orbes au point de retour");
            helper.assertTrue(StellariaAdvancements.has(a, "archon"), "A a le progres piko:archon");
        } finally {
            a.leave();
        }
        helper.succeed();
    }

    /** Le point d'attache, les participants et le repos survivent a la sauvegarde. */
    @GameTest(template = "empty7")
    public static void bossSurvivesSaveAndLoad(GameTestHelper helper) {
        Archon archon = archon(helper);
        BlockPos home = archon.home().offset(1, 0, 2);
        archon.setHome(home);
        TestPlayer a = near(helper, archon, "boss_sauve", 3);
        helper.assertTrue(archon.hurt(hit(helper, a), 6), "A frappe");
        Archon fighting = reload(helper, archon);
        helper.assertTrue(fighting.home().equals(home), "point d'attache " + home + ", pas " + fighting.home());
        helper.assertTrue(fighting.participants().equals(archon.participants()) && fighting.participants().contains(a.getUUID()),
                "les participants reviennent : " + fighting.participants());
        helper.assertFalse(fighting.isResting(), "pas au repos");

        archon.startRest();
        Archon rested = reload(helper, archon);
        helper.assertTrue(rested.isResting() && rested.participants().isEmpty(), "au repos, sans participant, apres la sauvegarde");
        helper.assertTrue(rested.home().equals(home), "point d'attache garde au repos");
        helper.succeed();
    }

    /** Sauve le boss puis le relit dans une Archonte neuve, hors du niveau. */
    private static Archon reload(GameTestHelper helper, Archon archon) {
        Archon copy = PikoEntities.ARCHON.get().create(helper.getLevel());
        helper.assertTrue(copy != null, "une Archonte neuve");
        copy.load(archon.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        return copy;
    }

    /**
     * Les mondes existants ont des Archontes sauvees par la tranche 1, avant la decoupe du socle en BossArena et BossDamage : le
     * format ne change pas. Deux sauvegardes ecrites a la main avec les cles et les types de la tranche 1 (le commit 1f1f2ea :
     * {@code home} un long, {@code recount} et {@code resting} des octets, {@code participants} et {@code sentinels} des listes de
     * tableaux de 4 entiers, {@code statue} un long, {@code statue_facing} un octet, {@code phase} un texte) : une Archonte en combat,
     * priant dans sa bulle, et une Archonte au repos. Chacune les relit, et les sauve de nouveau a l'identique.
     */
    @GameTest(template = "empty7")
    public static void archonLoadsTrancheOneSave(GameTestHelper helper) {
        BlockPos home = new BlockPos(1234, 70, -567);
        BlockPos statue = new BlockPos(1240, 71, -570);

        CompoundTag fighting = new CompoundTag();
        fighting.putLong("home", home.asLong());
        fighting.putBoolean("recount", false);
        fighting.putBoolean("resting", false);
        fighting.put("participants", uuids(new int[] {1, 2, 0, 3}, new int[] {-5, 6, -7, 8}));
        fighting.putLong("statue", statue.asLong());
        fighting.putByte("statue_facing", (byte) Direction.EAST.get2DDataValue());
        fighting.putString("phase", "shielded");
        fighting.put("sentinels", uuids(new int[] {10, 11, 12, 13}, new int[] {14, 15, 16, 17}, new int[] {18, 19, 20, 21}, new int[] {22, 23, 24, 25}));

        CompoundTag rested = new CompoundTag();
        rested.putLong("home", home.asLong());
        rested.putBoolean("recount", true);
        rested.putBoolean("resting", true);
        rested.put("participants", new ListTag());
        rested.putString("phase", "calm");
        rested.put("sentinels", new ListTag());

        Archon fightingArchon = loadSave(helper, fighting);
        helper.assertTrue(fightingArchon.home().equals(home), "point d'attache " + home + ", pas " + fightingArchon.home());
        helper.assertTrue(fightingArchon.participants().equals(Set.of(UUIDUtil.uuidFromIntArray(new int[] {1, 2, 0, 3}), UUIDUtil.uuidFromIntArray(new int[] {-5, 6, -7, 8}))),
                "ses deux participants : " + fightingArchon.participants());
        helper.assertFalse(fightingArchon.isResting(), "en combat, pas au repos");
        helper.assertTrue(fightingArchon.phase() == Archon.Phase.SHIELDED && fightingArchon.isShielded(), "dans sa bulle, pas " + fightingArchon.phase());
        helper.assertTrue(fightingArchon.statue() != null && fightingArchon.statue().lower().equals(statue) && fightingArchon.statue().facing() == Direction.EAST,
                "sa statue : " + fightingArchon.statue());
        assertSavesBack(helper, fightingArchon, fighting, "en combat");

        Archon restedArchon = loadSave(helper, rested);
        helper.assertTrue(restedArchon.home().equals(home), "au repos, point d'attache " + home + ", pas " + restedArchon.home());
        helper.assertTrue(restedArchon.isResting() && restedArchon.participants().isEmpty(), "au repos, sans participant");
        helper.assertTrue(restedArchon.phase() == Archon.Phase.CALM && restedArchon.statue() == null, "calme, sans statue : " + restedArchon.phase() + ", " + restedArchon.statue());
        assertSavesBack(helper, restedArchon, rested, "au repos");
        helper.succeed();
    }

    /** Une liste de UUID dans le format de {@code NbtUtils.createUUID} : un tableau de quatre entiers par UUID. */
    private static ListTag uuids(int[]... ids) {
        ListTag list = new ListTag();
        for (int[] id : ids) {
            list.add(new IntArrayTag(id));
        }
        return list;
    }

    /** Relit {@code tag} dans une Archonte neuve, hors du niveau. */
    private static Archon loadSave(GameTestHelper helper, CompoundTag tag) {
        Archon copy = PikoEntities.ARCHON.get().create(helper.getLevel());
        helper.assertTrue(copy != null, "une Archonte neuve");
        copy.load(tag.copy());
        return copy;
    }

    /** L'Archonte relue sauve, pour chaque cle de la sauvegarde d'origine, la meme valeur du meme type. */
    private static void assertSavesBack(GameTestHelper helper, Archon archon, CompoundTag original, String when) {
        CompoundTag back = archon.saveWithoutId(new CompoundTag());
        for (String key : original.getAllKeys()) {
            Tag expected = original.get(key);
            helper.assertTrue(expected.equals(back.get(key)), when + " : la cle " + key + " est sauvee " + back.get(key) + ", pas " + expected);
        }
    }

    /** Ni bateau ni laisse. */
    @GameTest(template = "empty7")
    public static void noVehicleNoLeash(GameTestHelper helper) {
        Archon archon = archon(helper);
        Boat boat = helper.spawn(EntityType.BOAT, new BlockPos(1, 2, 1));
        helper.assertFalse(archon.startRiding(boat), "pas de bateau");
        helper.assertFalse(archon.startRiding(boat, true), "pas de bateau, meme force");
        helper.assertFalse(archon.isPassenger(), "il n'est passager de rien");
        helper.assertFalse(archon.canBeLeashed(), "pas de laisse");
        helper.succeed();
    }

    /**
     * Trop loin, sous le monde ou dans un mur : le boss revient a son point d'attache. On l'eloigne en hauteur, dans la meme
     * colonne de chunks : 20 blocs en x pourraient tomber dans un chunk que le test ne garde pas actif, ou le boss ne bougerait
     * plus.
     */
    @GameTest(template = "empty7", timeoutTicks = 100)
    public static void wallOrVoidSendsHome(GameTestHelper helper) {
        Archon archon = archon(helper);
        BlockPos homePos = archon.home();
        Vec3 home = Vec3.atBottomCenterOf(homePos);
        archon.teleportTo(home.x, home.y + 20, home.z);
        helper.runAfterDelay(20, () -> {
            assertAtHome(helper, archon, home, "20 blocs plus haut");
            archon.teleportTo(home.x, helper.getLevel().getMinBuildHeight() - 5, home.z);
        });
        helper.runAfterDelay(40, () -> {
            assertAtHome(helper, archon, home, "sous le monde");
            helper.getLevel().setBlockAndUpdate(homePos.offset(2, 2, 0), Blocks.STONE.defaultBlockState());
            archon.teleportTo(home.x + 2, home.y, home.z);
            helper.assertTrue(archon.isInWall(), "la tete dans la pierre");
        });
        helper.runAfterDelay(60, () -> {
            assertAtHome(helper, archon, home, "dans un mur");
            helper.succeed();
        });
    }

    private static void assertAtHome(GameTestHelper helper, Archon archon, Vec3 home, String from) {
        helper.assertTrue(archon.position().distanceTo(home) < 2, from + " : de retour, a " + archon.position().distanceTo(home) + " blocs");
    }

    // ------------------------------------------------------------------------------------------------ la priere des astres

    /** Une statue de la pretresse tournee vers l'est, bas en {@code lower} (coordonnees du test), sur {@code floor}. Rend la position du bas. */
    private static BlockPos statueOn(GameTestHelper helper, BlockPos lower, Block floor) {
        BlockState state = PikoBlocks.STAR_STATUE.get().defaultBlockState().setValue(DecorBlock.FACING, Direction.EAST);
        helper.setBlock(lower.below(), floor);
        helper.setBlock(lower, state);
        helper.setBlock(lower.above(), state.setValue(TallDecorBlock.HALF, DoubleBlockHalf.UPPER));
        return helper.absolutePos(lower);
    }

    /** Un clic droit de {@code player}, la priere en main, sur le bloc {@code pos}. */
    private static InteractionResult usePrayer(ServerPlayer player, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.STAR_PRAYER.get()));
        UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return player.getMainHandItem().getItem().useOn(context);
    }

    /** Compte les chambres fortes construites : chacune a sa place, a plus de 1 000 blocs de la precedente. */
    private static final java.util.concurrent.atomic.AtomicInteger VAULTS = new java.util.concurrent.atomic.AtomicInteger();

    /** Les voisins (a 2 chunks) qu'un chunk doit avoir complets pour animer ses entites : ceux que la chambre forte charge. */
    private static final int VAULT_LOADED_RADIUS = 2;

    /**
     * Une chambre forte de sanctuaire (les deux statues a origine + (2, 1, 6) vers l'est et (10, 1, 6) vers l'ouest), tres haut et
     * loin du test. Les tests d'une serie tournent en meme temps, a huit blocs les uns des autres : leurs chambres (13 blocs) se
     * chevaucheraient, et une Archonte voit celle d'un autre test a moins de 48 blocs. Chaque chambre a donc sa place, a 1 024 blocs
     * de la precedente (la grille des tests tient en moins de 1 000). Elle tient dans un seul chunk (13 blocs et une marge d'un bloc
     * de chaque cote dans 16), que le test garde charge : le lanceur le libere a la fin de la serie. Ce chunk et ses voisins sont
     * charges et generes ici, sur le fil du serveur : le ticket de forcage les garde ensuite charges.
     */
    private static BlockPos vault(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(BlockPos.ZERO);
        int chunkX = (spot.getX() >> 4) + 64 * VAULTS.incrementAndGet(), chunkZ = spot.getZ() >> 4;
        level.setChunkForced(chunkX, chunkZ, true);
        // un chunk n'est anime pour les entites que quand tous ses voisins a 2 chunks sont complets : on les charge ici, sur le
        // fil du serveur, dans le tick du test (le delai des tests compte les ticks, pas le temps), au lieu de laisser les fils
        // de generation les finir pendant que les ticks du serveur de test, qui n'attend pas entre deux, filent
        loadChunksAround(level, new ChunkPos(chunkX, chunkZ).getWorldPosition(), VAULT_LOADED_RADIUS);
        BlockPos origin = new BlockPos((chunkX << 4) + 1, spot.getY() + 230, (chunkZ << 4) + 1);
        new SanctuaryRoom(new SanctuaryLayout.Cell(0, 0, SanctuaryLayout.Room.VAULT, SanctuaryLayout.NORTH, 0), origin, 0, 0)
                .postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7),
                        BoundingBox.infinite(), new ChunkPos(origin), origin);
        return origin;
    }

    /**
     * Delai des tests de la chambre forte. La chambre et ses voisins sont charges dans le tick du test ({@link #vault}) : son
     * chunk est anime des le tick suivant, et ce delai n'a plus a couvrir la generation. Le serveur de test enchaine les ticks
     * sans attendre : un delai compte en ticks ne laissait aux fils de generation que deux ou trois secondes (trois tests y ont
     * echoue a 400 ticks, le chunk jamais anime).
     */
    private static final int VAULT_TICKS = 400;

    /**
     * Construit la chambre forte puis attend que son chunk soit anime avant de rendre la main : tant qu'il ne l'est pas, une
     * entite qu'on y ajoute n'est pas encore vue du niveau (ni cherchee par {@code getEntitiesOfClass}, ni animee). Ses voisins
     * sont deja charges : il reste au ticket de forcage a se propager, ce que l'attente, sondee a chaque tick, couvre.
     */
    private static void inVault(GameTestHelper helper, java.util.function.Consumer<BlockPos> body) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = vault(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(level.isPositionEntityTicking(origin), "le chunk de la chambre forte n'est pas encore anime"))
                .thenExecute(() -> body.accept(origin));
    }

    /** La statue de l'est (celle des tests), qu'on eveille. */
    private static ArchonSummon.Statue eastStatue(GameTestHelper helper, BlockPos origin) {
        var statue = ArchonSummon.findStatue(helper.getLevel(), origin.offset(2, 1, 6));
        helper.assertTrue(statue.isPresent(), "la statue de l'est est dans la chambre forte");
        helper.assertTrue(statue.get().facing() == Direction.EAST, "elle regarde vers l'est, pas vers " + statue.get().facing());
        return statue.get();
    }

    private static void assertStatueStands(GameTestHelper helper, ArchonSummon.Statue statue) {
        BlockState lower = helper.getLevel().getBlockState(statue.lower());
        BlockState upper = helper.getLevel().getBlockState(statue.lower().above());
        helper.assertTrue(lower.is(PikoBlocks.STAR_STATUE.get()) && lower.getValue(TallDecorBlock.HALF) == DoubleBlockHalf.LOWER
                && lower.getValue(DecorBlock.FACING) == statue.facing(), "le bas de la statue est revenu, tourne comme avant : " + lower);
        helper.assertTrue(upper.is(PikoBlocks.STAR_STATUE.get()) && upper.getValue(TallDecorBlock.HALF) == DoubleBlockHalf.UPPER
                && upper.getValue(DecorBlock.FACING) == statue.facing(), "le haut de la statue est revenu, tourne comme avant : " + upper);
    }

    private static void assertStatueGone(GameTestHelper helper, ArchonSummon.Statue statue, String when) {
        helper.assertTrue(helper.getLevel().getBlockState(statue.lower()).isAir() && helper.getLevel().getBlockState(statue.lower().above()).isAir(),
                when + " : deux blocs d'air a la place de la statue");
    }

    /** Hors de Stellaria, la priere reste dans la main : le niveau de test n'est pas Stellaria. */
    @GameTest(template = "empty")
    public static void prayerRefusedOutsideStellaria(GameTestHelper helper) {
        BlockPos statue = statueOn(helper, new BlockPos(1, 1, 1), PikoBlocks.SEALED_SANCTUARY_BRICKS.get());
        TestPlayer player = new TestPlayer(helper.getLevel(), "boss_priere_ciel");
        helper.assertTrue(ArchonSummon.check(helper.getLevel(), player, statue) == ArchonSummon.Refusal.NOT_STELLARIA,
                "hors de Stellaria : refus NOT_STELLARIA, pas " + ArchonSummon.check(helper.getLevel(), player, statue));
        helper.assertTrue(usePrayer(player, statue) == InteractionResult.FAIL, "le clic est refuse");
        helper.assertTrue(player.getMainHandItem().is(PikoItems.STAR_PRAYER.get()) && player.getMainHandItem().getCount() == 1, "la priere reste");
        helper.assertTrue(helper.getLevel().getBlockState(statue).is(PikoBlocks.STAR_STATUE.get()), "la statue reste");
        helper.assertTrue(helper.getLevel().getEntitiesOfClass(Archon.class, helper.getBounds()).isEmpty(), "aucune Archonte dans la case du test");
        helper.succeed();
    }

    /** Seule une statue sur des briques scellees compte, quelle que soit la moitie cliquee. */
    @GameTest(template = "empty")
    public static void statueMustStandOnSealedBricks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos lower = new BlockPos(1, 1, 1);
        BlockPos statue = statueOn(helper, lower, PikoBlocks.ASTRAL_BRICKS.get());
        helper.assertTrue(ArchonSummon.findStatue(level, statue).isEmpty(), "sur des briques astrales : ce n'est pas la chambre forte");
        helper.assertTrue(ArchonSummon.findStatue(level, statue.above()).isEmpty(), "sur des briques astrales, moitie haute : non plus");

        helper.setBlock(lower.below(), PikoBlocks.SEALED_SANCTUARY_BRICKS.get());
        var fromLower = ArchonSummon.findStatue(level, statue);
        var fromUpper = ArchonSummon.findStatue(level, statue.above());
        helper.assertTrue(fromLower.isPresent() && fromLower.get().lower().equals(statue) && fromLower.get().facing() == Direction.EAST,
                "sur des briques scellees : la statue, en cliquant le bas : " + fromLower);
        helper.assertTrue(fromUpper.equals(fromLower), "en cliquant le haut : la meme statue : " + fromUpper);
        helper.assertTrue(ArchonSummon.findStatue(level, statue.below()).isEmpty(), "les briques elles-memes ne sont pas une statue");
        helper.succeed();
    }

    /** Une machine (faux joueur) ne reveille rien, meme si la statue est bonne : refus MACHINE, la priere reste. */
    @GameTest(template = "empty")
    public static void prayerRefusedForMachines(GameTestHelper helper) {
        BlockPos statue = statueOn(helper, new BlockPos(1, 1, 1), PikoBlocks.SEALED_SANCTUARY_BRICKS.get());
        ServerPlayer machine = AutocraftGameTests.fakePlayer(helper, "boss_priere_machine", GameType.SURVIVAL);
        helper.assertTrue(ArchonSummon.check(helper.getLevel(), machine, statue) == ArchonSummon.Refusal.MACHINE,
                "une machine : refus MACHINE, pas " + ArchonSummon.check(helper.getLevel(), machine, statue));
        helper.assertTrue(usePrayer(machine, statue) == InteractionResult.FAIL, "le clic est refuse");
        helper.assertTrue(machine.getMainHandItem().getCount() == 1, "la priere reste");
        helper.assertTrue(helper.getLevel().getBlockState(statue).is(PikoBlocks.STAR_STATUE.get()), "la statue reste");
        helper.succeed();
    }

    /** L'eveil : la statue devient deux blocs d'air et l'Archonte, vivante, au plein de ses PV, prend la place, chez elle au centre de la salle. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void awakeningReplacesStatue(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            ArchonSummon.Statue statue = eastStatue(helper, origin);
            helper.assertTrue(ArchonSummon.checkArena(level, statue.lower()) == null, "une statue sans Archonte alentour : rien ne s'y oppose");

            Archon archon = ArchonSummon.awaken(level, statue);
            assertStatueGone(helper, statue, "apres l'eveil");
            helper.assertTrue(archon.isAlive() && level.getEntity(archon.getUUID()) == archon, "l'Archonte vit dans le niveau");
            BlockPos home = statue.lower().relative(Direction.EAST, 4).above(2);
            helper.assertTrue(archon.home().equals(home), "chez elle 4 blocs devant la statue et 2 plus haut : " + home + ", pas " + archon.home());
            helper.assertTrue(archon.getMaxHealth() == 800 && archon.getHealth() == 800, "800 PV sur 800, pas " + archon.getHealth() + " sur " + archon.getMaxHealth());
            helper.assertTrue(archon.position().distanceTo(Vec3.atBottomCenterOf(statue.lower())) < 0.01, "au centre de la statue, pas en " + archon.position());
            helper.assertTrue(statue.equals(archon.statue()), "elle se souvient de sa statue : " + archon.statue());
            archon.discard();
            helper.succeed();
        });
    }

    /**
     * Le centre de la chambre forte est une estrade pleine (bloc en (6, 1, 6), lanterne pleine en (6, 2, 6)) : l'Archonte s'eveille
     * au-dessus, dans l'air. Chez elle, ni elle ni un participant ramene n'entrent dans un bloc ; le participant arrive sur la lanterne.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void awakenedArchonIsInOpenAir(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = ArchonSummon.awaken(level, eastStatue(helper, origin));
            BlockPos home = archon.home();
            helper.assertTrue(home.equals(origin.offset(6, 3, 6)), "chez elle au centre de la salle, 2 blocs au-dessus de la statue : " + origin.offset(6, 3, 6) + ", pas " + home);
            helper.assertTrue(level.getBlockState(home.below()).is(PikoBlocks.STELLAR_LANTERN.get()), "la lanterne de l'autel est sous son point d'attache");
            helper.assertTrue(level.getBlockState(home).isAir() && level.getBlockState(home.above()).isAir(), "son point d'attache et le bloc au-dessus sont de l'air");

            archon.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
            helper.assertTrue(level.noCollision(archon), "chez elle, l'Archonte n'entre dans aucun bloc : " + archon.getBoundingBox());

            TestPlayer a = TestPlayer.joined(level, "boss_air_a");
            try {
                a.setGameMode(GameType.SURVIVAL);
                a.moveTo(Vec3.atBottomCenterOf(origin.offset(3, 1, 3)));
                helper.assertTrue(archon.hurt(level.damageSources().playerAttack(a), 6), "A frappe et participe");
                a.moveTo(Vec3.atBottomCenterOf(origin.offset(3, -20, 3)));
                archon.checkParticipants();
                helper.assertTrue(a.blockPosition().equals(home), "A revient a son point de retour " + home + ", pas en " + a.blockPosition());
                helper.assertTrue(level.noCollision(a), "le participant ramene n'entre dans aucun bloc : " + a.getBoundingBox());
                helper.assertTrue(a.isAlive(), "et il n'en meurt pas");
            } finally {
                a.leave();
            }
            archon.discard();
            helper.succeed();
        });
    }

    /** Invoquee devant deux joueurs, l'Archonte a les PV de deux : 800 x 1,5. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void awakeningCountsPlayersNearby(GameTestHelper helper) {
        inVault(helper, origin -> {
            ArchonSummon.Statue statue = eastStatue(helper, origin);
            TestPlayer a = TestPlayer.joined(helper.getLevel(), "boss_eveil_a");
            TestPlayer b = TestPlayer.joined(helper.getLevel(), "boss_eveil_b");
            try {
                a.moveTo(Vec3.atBottomCenterOf(origin.offset(6, 1, 4)));
                b.moveTo(Vec3.atBottomCenterOf(origin.offset(6, 1, 8)));
                Archon archon = ArchonSummon.awaken(helper.getLevel(), statue);
                helper.assertTrue(archon.getMaxHealth() == 1200 && archon.getHealth() == 1200,
                        "deux joueurs : 1 200 PV sur 1 200, pas " + archon.getHealth() + " sur " + archon.getMaxHealth());
                archon.discard();
            } finally {
                a.leave();
                b.leave();
            }
            helper.succeed();
        });
    }

    /** Morte, l'Archonte laisse la statue : les deux moities reviennent, tournees comme avant, apres l'animation de mort. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void statueReturnsOnDeath(GameTestHelper helper) {
        inVault(helper, origin -> {
            ArchonSummon.Statue statue = eastStatue(helper, origin);
            Archon archon = ArchonSummon.awaken(helper.getLevel(), statue);
            archon.kill();
            assertStatueGone(helper, statue, "pendant la mort");
            helper.succeedWhen(() -> assertStatueStands(helper, statue));
        });
    }

    /** Le dechargement d'un chunk n'est pas une mort : la statue ne revient pas (elle reviendrait en double au rechargement). */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void statueStaysGoneOnUnload(GameTestHelper helper) {
        inVault(helper, origin -> {
            ArchonSummon.Statue statue = eastStatue(helper, origin);
            Archon archon = ArchonSummon.awaken(helper.getLevel(), statue);
            archon.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
            assertStatueGone(helper, statue, "au dechargement");
            helper.runAfterDelay(5, () -> {
                assertStatueGone(helper, statue, "5 ticks apres le dechargement");
                helper.succeed();
            });
        });
    }

    /** Un bloc pose a la place de la statue pendant le combat reste : la statue ne revient que sur deux blocs d'air. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void statueDoesNotReplaceBlocks(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            ArchonSummon.Statue statue = eastStatue(helper, origin);
            Archon archon = ArchonSummon.awaken(level, statue);
            level.setBlock(statue.lower().above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            archon.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            helper.assertTrue(level.getBlockState(statue.lower()).isAir(), "le bas reste vide : la statue n'est pas posee a moitie");
            helper.assertTrue(level.getBlockState(statue.lower().above()).is(Blocks.STONE), "le bloc pose reste en place");
            helper.succeed();
        });
    }

    /** Une seule Archonte a la fois : tant qu'elle vit a 48 blocs, l'autre statue de la salle n'entend rien. Elle repart, la priere remonte. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void secondStatueRefusedWhileArchonAlive(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            BlockPos west = origin.offset(10, 1, 6);
            ArchonSummon.Statue east = eastStatue(helper, origin);
            helper.assertTrue(ArchonSummon.findStatue(level, west).isPresent(), "la statue de l'ouest est dans la chambre forte");
            Archon archon = ArchonSummon.awaken(level, east);
            helper.assertTrue(ArchonSummon.checkArena(level, west) == ArchonSummon.Refusal.ALREADY,
                    "l'Archonte est eveillee : refus ALREADY, pas " + ArchonSummon.checkArena(level, west));
            archon.discard();
            helper.assertTrue(ArchonSummon.checkArena(level, west) == null, "elle a disparu : la priere est de nouveau entendue, pas " + ArchonSummon.checkArena(level, west));
            helper.succeed();
        });
    }

    /** Une statue de la pretresse posee a la main en {@code lower} (coordonnees absolues), tournee vers {@code facing}, sur ce qui est dessous. */
    private static BlockPos placeStatue(ServerLevel level, BlockPos lower, Direction facing) {
        BlockState state = PikoBlocks.STAR_STATUE.get().defaultBlockState().setValue(DecorBlock.FACING, facing);
        level.setBlock(lower, state, Block.UPDATE_ALL);
        level.setBlock(lower.above(), state.setValue(TallDecorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        return lower;
    }

    /** Un clic droit de {@code player}, avec ce qu'il a en main, sur le bloc {@code pos}, comme dans Stellaria (le niveau de test ne l'est pas). */
    private static InteractionResult prayInStellaria(ServerPlayer player, BlockPos pos) {
        UseOnContext context = new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        return StarPrayerItem.pray(context, true);
    }

    /**
     * La statue en {@code lower} repose sur des briques scellees, mais ne regarde pas le centre d'une chambre forte : refus
     * NOT_ARENA, et le clic droit, comme dans Stellaria, laisse la priere, la statue, et n'eveille aucune Archonte.
     */
    private static void assertPrayerRefused(GameTestHelper helper, BlockPos lower, String name, String where) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(ArchonSummon.findStatue(level, lower).isPresent(), where + " : une statue entiere, sur des briques scellees");
        ArchonSummon.Refusal refusal = ArchonSummon.checkArena(level, lower);
        TestPlayer player = new TestPlayer(level, name);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.STAR_PRAYER.get()));
        InteractionResult result = prayInStellaria(player, lower);
        boolean statueStays = level.getBlockState(lower).is(PikoBlocks.STAR_STATUE.get());
        List<Archon> awake = level.getEntitiesOfClass(Archon.class, new AABB(lower).inflate(16), Archon::isAlive);
        // un echec ne laisse pas d'Archonte eveillee aux tests suivants
        awake.forEach(Archon::discard);
        helper.assertTrue(refusal == ArchonSummon.Refusal.NOT_ARENA, where + " : refus NOT_ARENA, pas " + refusal);
        helper.assertTrue(result == InteractionResult.FAIL, where + " : le clic est refuse, pas " + result);
        helper.assertTrue(player.getMainHandItem().is(PikoItems.STAR_PRAYER.get()) && player.getMainHandItem().getCount() == 1,
                where + " : la priere reste, pas " + player.getMainHandItem());
        helper.assertTrue(statueStays, where + " : la statue reste");
        helper.assertTrue(awake.isEmpty(), where + " : aucune Archonte, pas " + awake.size());
    }

    /** Les deux statues d'une vraie chambre forte, celle de l'est comme celle de l'ouest, par l'une ou l'autre moitie : la priere est entendue. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void bothVaultStatuesAreHeard(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            var west = ArchonSummon.findStatue(level, origin.offset(10, 1, 6));
            helper.assertTrue(west.isPresent() && west.get().facing() == Direction.WEST, "la statue de l'ouest regarde vers l'ouest : " + west);
            for (BlockPos clicked : List.of(origin.offset(2, 1, 6), origin.offset(2, 2, 6), origin.offset(10, 1, 6), origin.offset(10, 2, 6))) {
                helper.assertTrue(ArchonSummon.checkArena(level, clicked) == null,
                        "la statue en " + clicked.subtract(origin) + " est entendue, pas " + ArchonSummon.checkArena(level, clicked));
            }
            helper.succeed();
        });
    }

    /**
     * Une statue fabriquee, posee sur le toit de la chambre forte (des briques scellees, a ciel ouvert), au-dessus de celle de
     * l'est et tournee comme elle : son centre tomberait en plein air au-dessus du toit. Elle n'entend rien.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void statueOnVaultRoofIsRefused(GameTestHelper helper) {
        inVault(helper, origin -> {
            BlockPos lower = placeStatue(helper.getLevel(), origin.offset(2, 9, 6), Direction.EAST);
            helper.assertTrue(helper.getLevel().getBlockState(lower.below()).is(PikoBlocks.SEALED_SANCTUARY_BRICKS.get()), "le toit est en briques scellees");
            assertPrayerRefused(helper, lower, "boss_priere_toit", "sur le toit");
            helper.succeed();
        });
    }

    /**
     * Une statue fabriquee, posee sur le sol scelle de la chambre forte, mais un bloc plus pres de l'estrade que celle de l'est :
     * son centre ne serait pas celui de la chambre (l'Archonte, ses sentinelles et le retour des joueurs seraient decales). Elle
     * n'entend rien ; de meme une statue tournee vers le mur.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void statueOffCentreIsRefused(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            assertPrayerRefused(helper, placeStatue(level, origin.offset(3, 1, 6), Direction.EAST), "boss_priere_decalee", "un bloc trop pres");
            assertPrayerRefused(helper, placeStatue(level, origin.offset(3, 1, 9), Direction.WEST), "boss_priere_mur", "tournee vers le mur");
            helper.succeed();
        });
    }

    /**
     * Le clic droit qui marche, de bout en bout (comme dans Stellaria) : de deux prieres, une seule est consommee ; la statue de
     * l'est disparait et l'Archonte s'eveille a sa place, chez elle au centre de la chambre forte.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void prayerAwakensArchonAndIsConsumed(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            ArchonSummon.Statue statue = eastStatue(helper, origin);
            TestPlayer player = new TestPlayer(level, "boss_priere_exaucee");
            player.moveTo(Vec3.atBottomCenterOf(origin.offset(6, 1, 2)));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PikoItems.STAR_PRAYER.get(), 2));
            InteractionResult result = prayInStellaria(player, statue.lower().above());
            List<Archon> awake = level.getEntitiesOfClass(Archon.class, vaultBox(origin), Archon::isAlive);
            try {
                helper.assertTrue(result == InteractionResult.CONSUME, "le clic eveille l'Archonte : CONSUME, pas " + result);
                helper.assertTrue(player.getMainHandItem().is(PikoItems.STAR_PRAYER.get()) && player.getMainHandItem().getCount() == 1,
                        "une priere consommee sur deux : " + player.getMainHandItem());
                helper.assertTrue(awake.size() == 1, "une Archonte dans la chambre forte, pas " + awake.size());
                helper.assertTrue(awake.get(0).home().equals(origin.offset(6, 3, 6)) && statue.equals(awake.get(0).statue()),
                        "chez elle au centre de la chambre, avec sa statue : " + awake.get(0).home() + ", " + awake.get(0).statue());
                assertStatueGone(helper, statue, "apres le clic");
            } finally {
                awake.forEach(Archon::discard);
            }
            helper.succeed();
        });
    }

    /** Ce qui n'est pas une statue de la chambre forte est refuse NOT_ARENA (la dimension n'entre pas dans ce controle). */
    @GameTest(template = "empty")
    public static void plainBlockIsNotAnArena(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Blocks.STONE);
        helper.assertTrue(ArchonSummon.checkArena(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))) == ArchonSummon.Refusal.NOT_ARENA,
                "de la pierre : NOT_ARENA");
        helper.succeed();
    }

    /**
     * La statue de l'Archonte est dans sa sauvegarde : rechargee comme avec son chunk, elle la remet a sa mort. Une Archonte sans
     * statue (ancienne sauvegarde, ou invoquee a la main) se recharge sans.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void statueSurvivesSaveAndLoad(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            helper.assertTrue(reload(helper, PikoEntities.ARCHON.get().create(level)).statue() == null, "sans statue avant, sans statue apres");

            ArchonSummon.Statue statue = eastStatue(helper, origin);
            Archon archon = ArchonSummon.awaken(level, statue);
            Archon copy = reload(helper, archon);
            helper.assertTrue(statue.equals(copy.statue()), "la statue revient de la sauvegarde : " + copy.statue());
            helper.assertTrue(copy.home().equals(archon.home()), "son point d'attache aussi");

            // le chunk se decharge (rien ne revient), puis se recharge avec l'Archonte relue de sa sauvegarde
            archon.remove(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
            assertStatueGone(helper, statue, "apres le dechargement");
            helper.assertTrue(level.addFreshEntity(copy), "l'Archonte relue rejoint le niveau");
            copy.kill();
            helper.succeedWhen(() -> assertStatueStands(helper, statue));
        });
    }

    /** La recette sans forme : 1 cristal d'appel et 4 lingots de celestium ardent donnent 1 priere des astres. */
    @GameTest(template = "empty")
    public static void starPrayerRecipe(GameTestHelper helper) {
        ItemStack crystal = new ItemStack(PikoItems.SUMMONING_CRYSTAL.get());
        ItemStack ingot = new ItemStack(PikoItems.ARDENT_CELESTIUM_INGOT.get());
        var level = helper.getLevel();
        CraftingInput full = CraftingInput.of(3, 3, List.of(ingot, ItemStack.EMPTY, ingot, ItemStack.EMPTY, crystal, ItemStack.EMPTY, ingot, ItemStack.EMPTY, ingot));
        var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, full, level);
        helper.assertTrue(recipe.isPresent() && recipe.get().id().equals(Piko.id("star_prayer")), "la recette piko:star_prayer : " + recipe.map(r -> r.id()));
        ItemStack result = recipe.get().value().assemble(full, level.registryAccess());
        helper.assertTrue(result.is(PikoItems.STAR_PRAYER.get()) && result.getCount() == 1, "une priere des astres : " + result);

        CraftingInput short3 = CraftingInput.of(3, 3, List.of(ingot, ItemStack.EMPTY, ingot, ItemStack.EMPTY, crystal, ItemStack.EMPTY, ingot, ItemStack.EMPTY, ItemStack.EMPTY));
        helper.assertTrue(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, short3, level).filter(r -> r.id().equals(Piko.id("star_prayer"))).isEmpty(),
                "trois lingots ne suffisent pas");
        helper.succeed();
    }

    // ------------------------------------------------------------------------------------------------ attaques et phases

    /** L'Archonte eveillee de la statue de l'est, ramenee chez elle, au-dessus de l'autel. */
    private static Archon awakenAtHome(GameTestHelper helper, BlockPos origin) {
        Archon archon = ArchonSummon.awaken(helper.getLevel(), eastStatue(helper, origin));
        Vec3 home = Vec3.atBottomCenterOf(archon.home());
        archon.teleportTo(home.x, home.y, home.z);
        return archon;
    }

    /** Ses sentinelles liees encore vivantes, dans la chambre forte et autour. */
    private static List<StellarSentinel> boundSentinels(GameTestHelper helper, Archon archon) {
        return helper.getLevel().getEntitiesOfClass(StellarSentinel.class, new AABB(archon.home()).inflate(16),
                sentinel -> sentinel.isAlive() && archon.getUUID().equals(sentinel.boundTo()));
    }

    private static void assertShielded(GameTestHelper helper, Archon archon) {
        helper.assertTrue(archon.phase() == Archon.Phase.SHIELDED && archon.isShielded(), "en priere dans sa bulle, pas " + archon.phase());
        helper.assertTrue(boundSentinels(helper, archon).size() == 4, "quatre sentinelles liees, pas " + boundSentinels(helper, archon).size());
    }

    private static void assertCalmWithoutSentinels(GameTestHelper helper, Archon archon, String when) {
        helper.assertTrue(archon.phase() == Archon.Phase.CALM && !archon.isShielded(), when + " : calme, sans bulle, pas " + archon.phase());
        helper.assertTrue(boundSentinels(helper, archon).isEmpty(), when + " : plus de sentinelle liee, pas " + boundSentinels(helper, archon).size());
    }

    /** Fait passer l'Archonte sous la moitie de ses PV, attend sa bulle et ses quatre sentinelles, puis lance {@code body}. */
    private static void whenShielded(GameTestHelper helper, Archon archon, Runnable body) {
        archon.setHealth(390);
        helper.startSequence().thenWaitUntil(() -> assertShielded(helper, archon)).thenExecute(body);
    }

    /** {@code body}, et s'il echoue, les joueurs entres quittent le niveau avant l'echec : ils ne doivent pas rester aux tests suivants. */
    private static Runnable leavingOnFailure(Runnable body, TestPlayer... players) {
        return () -> {
            try {
                body.run();
            } catch (RuntimeException | Error failure) {
                for (TestPlayer player : players) {
                    player.leave();
                }
                throw failure;
            }
        };
    }

    /** La chambre forte, du sol au plafond. */
    private static AABB vaultBox(BlockPos origin) {
        return new AABB(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + 13, origin.getY() + 9, origin.getZ() + 13);
    }

    /**
     * Sous la moitie de ses PV, elle prie dans sa bulle : quatre sentinelles liees, une au-dessus de chaque cristal des coins (a
     * +-4 de chez elle en x et en z), dans aucun bloc, avec 30 PV x le facteur du groupe (deux participants : 45).
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void shieldRisesBelowHalf(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = awakenAtHome(helper, origin);
            helper.assertTrue(archon.hurt(hit(helper, near(helper, archon, "boss_bulle_a", 3)), 6)
                    && archon.hurt(hit(helper, near(helper, archon, "boss_bulle_b", -3)), 6), "A et B participent");
            helper.assertTrue(archon.phase() == Archon.Phase.CALM && !archon.isShielded(), "calme au-dessus de la moitie, pas " + archon.phase());
            whenShielded(helper, archon, () -> {
                Vec3 home = Vec3.atBottomCenterOf(archon.home());
                Set<String> corners = new HashSet<>();
                for (StellarSentinel sentinel : boundSentinels(helper, archon)) {
                    helper.assertTrue(sentinel.getMaxHealth() == 45 && sentinel.getHealth() == 45,
                            "deux participants : 30 x 1,5 = 45 PV, pas " + sentinel.getHealth() + " sur " + sentinel.getMaxHealth());
                    Vec3 offset = sentinel.position().subtract(home);
                    helper.assertTrue(Math.abs(Math.abs(offset.x) - 4) <= 0.5 && Math.abs(Math.abs(offset.z) - 4) <= 0.5,
                            "au-dessus d'un cristal des coins, a (+-4, +-4) de chez elle, pas a " + offset);
                    helper.assertTrue(level.noCollision(sentinel), "ni dans un pilier ni dans un cristal : " + sentinel.getBoundingBox());
                    corners.add(Math.signum(offset.x) + " " + Math.signum(offset.z));
                }
                helper.assertTrue(corners.size() == 4, "une par coin : " + corners);
                archon.discard();
                helper.succeed();
            });
        });
    }

    /** Dans sa bulle, elle ne prend aucun coup ; /kill passe toujours, et ses sentinelles disparaissent a sa mort. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void shieldBlocksDamage(GameTestHelper helper) {
        inVault(helper, origin -> {
            Archon archon = awakenAtHome(helper, origin);
            whenShielded(helper, archon, () -> {
                TestPlayer a = near(helper, archon, "boss_bulle_coup", 3);
                helper.assertFalse(archon.hurt(hit(helper, a), 10), "le coup de A est refuse");
                assertHealth(helper, archon, 390);
                helper.assertFalse(archon.participants().contains(a.getUUID()), "A ne participe pas");
                archon.kill();
                helper.assertFalse(archon.isAlive(), "/kill passe la bulle");
                helper.assertTrue(boundSentinels(helper, archon).isEmpty(), "a sa mort, ses sentinelles disparaissent, pas " + boundSentinels(helper, archon).size());
                helper.succeed();
            });
        });
    }

    /** Trois sentinelles mortes, la bulle tient ; la quatrieme morte, elle eclate : l'Archonte est liberee et reprend les coups. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void shieldFallsWhenSentinelsDie(GameTestHelper helper) {
        inVault(helper, origin -> {
            Archon archon = awakenAtHome(helper, origin);
            whenShielded(helper, archon, () -> {
                List<StellarSentinel> sentinels = boundSentinels(helper, archon);
                sentinels.subList(0, 3).forEach(StellarSentinel::kill);
                helper.startSequence()
                        .thenIdle(25)
                        .thenExecute(() -> {
                            helper.assertTrue(archon.phase() == Archon.Phase.SHIELDED && archon.isShielded(), "une sentinelle vit : la bulle tient, pas " + archon.phase());
                            sentinels.get(3).kill();
                        })
                        .thenWaitUntil(() -> helper.assertTrue(archon.phase() == Archon.Phase.UNBOUND, "liberee, pas " + archon.phase()))
                        .thenExecute(() -> {
                            helper.assertFalse(archon.isShielded(), "plus de bulle");
                            helper.assertTrue(archon.hurt(hit(helper, near(helper, archon, "boss_bulle_eclat", 3)), 6), "le coup porte de nouveau");
                            archon.discard();
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * Trois sentinelles mortes, la quatrieme attiree loin du centre (20 blocs plus haut, dans la meme colonne de chunks : hors
     * du cube de 12 blocs autour de chez elle) : elle vit, la bulle tient. Morte, la bulle eclate.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void shieldHoldsWhileFarSentinelLives(GameTestHelper helper) {
        inVault(helper, origin -> {
            Archon archon = awakenAtHome(helper, origin);
            whenShielded(helper, archon, () -> {
                List<StellarSentinel> sentinels = boundSentinels(helper, archon);
                sentinels.subList(0, 3).forEach(StellarSentinel::kill);
                StellarSentinel far = sentinels.get(3);
                // sans IA : elle ne revient pas d'elle-meme vers la chambre pendant le test
                far.setNoAi(true);
                Vec3 home = Vec3.atBottomCenterOf(archon.home());
                far.teleportTo(home.x, home.y + 20, home.z);
                far.setDeltaMovement(Vec3.ZERO);
                helper.startSequence()
                        .thenIdle(45)
                        .thenExecute(() -> {
                            helper.assertTrue(far.isAlive() && far.getY() > home.y + 15, "la sentinelle vit, toujours loin : " + far.position().subtract(home));
                            helper.assertTrue(archon.phase() == Archon.Phase.SHIELDED && archon.isShielded(), "elle vit loin : la bulle tient, pas " + archon.phase());
                            far.kill();
                        })
                        .thenWaitUntil(() -> helper.assertTrue(archon.phase() == Archon.Phase.UNBOUND, "liberee, pas " + archon.phase()))
                        .thenExecute(archon::discard)
                        .thenSucceed();
            });
        });
    }

    /**
     * Sauvee puis relue en priere (le chunk se decharge, ou le serveur redemarre) : elle reste dans sa bulle, meme quand ses
     * sentinelles arrivent bien apres elle (les entites d'un chunk se chargent a part, et une chambre forte peut tenir sur deux
     * chunks). Les sentinelles relues lui sont toujours liees ; tuees, la bulle eclate.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void shieldSurvivesSaveAndLoad(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = awakenAtHome(helper, origin);
            whenShielded(helper, archon, () -> {
                List<StellarSentinel> sentinels = boundSentinels(helper, archon);
                List<CompoundTag> saved = sentinels.stream().map(sentinel -> sentinel.saveWithoutId(new CompoundTag())).toList();
                CompoundTag archonSave = archon.saveWithoutId(new CompoundTag());
                sentinels.forEach(sentinel -> sentinel.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK));
                archon.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                Archon copy = PikoEntities.ARCHON.get().create(level);
                helper.assertTrue(copy != null, "une Archonte neuve");
                copy.load(archonSave);
                helper.assertTrue(copy.phase() == Archon.Phase.SHIELDED && copy.isShielded(), "relue en priere, pas " + copy.phase());
                helper.assertTrue(level.addFreshEntity(copy), "l'Archonte relue revient la premiere");
                helper.startSequence()
                        .thenIdle(45)
                        .thenExecute(() -> {
                            helper.assertTrue(copy.phase() == Archon.Phase.SHIELDED && copy.isShielded(),
                                    "ses sentinelles ne sont pas encore revenues : la bulle tient, pas " + copy.phase());
                            for (CompoundTag tag : saved) {
                                StellarSentinel sentinel = PikoEntities.SENTINEL.get().create(level);
                                helper.assertTrue(sentinel != null, "une sentinelle neuve");
                                sentinel.load(tag);
                                helper.assertTrue(copy.getUUID().equals(sentinel.boundTo()), "la sentinelle relue lui est liee : " + sentinel.boundTo());
                                helper.assertTrue(level.addFreshEntity(sentinel), "la sentinelle relue revient");
                            }
                        })
                        .thenIdle(25)
                        .thenExecute(() -> {
                            helper.assertTrue(copy.phase() == Archon.Phase.SHIELDED, "ses sentinelles revenues, la bulle tient, pas " + copy.phase());
                            List<StellarSentinel> back = boundSentinels(helper, copy);
                            helper.assertTrue(back.size() == 4, "ses quatre sentinelles, pas " + back.size());
                            back.forEach(StellarSentinel::kill);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(copy.phase() == Archon.Phase.UNBOUND, "liberee, pas " + copy.phase()))
                        .thenExecute(copy::discard)
                        .thenSucceed();
            });
        });
    }

    /**
     * Une Archonte sauvee en priere sans la liste de ses sentinelles (une sauvegarde d'avant ce suivi) reprend ses sentinelles
     * liees vivantes autour d'elle : la bulle tient tant qu'elles vivent, et eclate a leur mort.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void oldShieldedSaveAdoptsSentinels(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = awakenAtHome(helper, origin);
            whenShielded(helper, archon, () -> {
                CompoundTag old = archon.saveWithoutId(new CompoundTag());
                old.remove("sentinels");
                archon.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                Archon copy = PikoEntities.ARCHON.get().create(level);
                helper.assertTrue(copy != null, "une Archonte neuve");
                copy.load(old);
                helper.assertTrue(level.addFreshEntity(copy), "l'Archonte relue revient");
                helper.startSequence()
                        .thenIdle(45)
                        .thenExecute(() -> {
                            helper.assertTrue(copy.phase() == Archon.Phase.SHIELDED && copy.isShielded(), "ses sentinelles vivent : la bulle tient, pas " + copy.phase());
                            boundSentinels(helper, copy).forEach(StellarSentinel::kill);
                        })
                        .thenWaitUntil(() -> helper.assertTrue(copy.phase() == Archon.Phase.UNBOUND, "liberee, pas " + copy.phase()))
                        .thenExecute(copy::discard)
                        .thenSucceed();
            });
        });
    }

    /** Au repos, elle retire ses sentinelles et repart calme ; elle ne reprend pas sa priere tant qu'elle se repose. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void restRemovesSentinels(GameTestHelper helper) {
        inVault(helper, origin -> {
            Archon archon = awakenAtHome(helper, origin);
            whenShielded(helper, archon, () -> {
                archon.startRest();
                assertCalmWithoutSentinels(helper, archon, "au repos");
                helper.startSequence()
                        .thenIdle(25)
                        .thenExecute(() -> {
                            assertCalmWithoutSentinels(helper, archon, "25 ticks de repos sous la moitie de ses PV");
                            archon.discard();
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * Une lance tombe LANCE_DELAY ticks apres son cercle : 10 degats a A, au centre ; rien a B, a 3 blocs. Deux vrais joueurs
     * entres (la lance les cherche dans le niveau), invulnerables les 60 premiers ticks comme tout joueur qui arrive.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void lanceHitsInsideCircleOnly(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = awakenAtHome(helper, origin);
            // sans IA : elle ne lance rien d'elle-meme pendant le test, seulement la lance qu'on lui fait lancer
            archon.setNoAi(true);
            TestPlayer a = TestPlayer.joined(level, "boss_lance_a");
            TestPlayer b = TestPlayer.joined(level, "boss_lance_b");
            a.setGameMode(GameType.SURVIVAL);
            b.setGameMode(GameType.SURVIVAL);
            a.moveTo(Vec3.atBottomCenterOf(origin.offset(6, 1, 2)));
            b.moveTo(Vec3.atBottomCenterOf(origin.offset(9, 1, 2)));
            helper.startSequence()
                    .thenIdle(61)
                    .thenExecute(leavingOnFailure(() -> {
                        helper.assertTrue(a.getHealth() == 20 && b.getHealth() == 20, "A et B a 20 PV avant la lance");
                        archon.castLances(List.of(a.position()));
                    }, a, b))
                    .thenIdle(Archon.LANCE_DELAY - 5)
                    .thenExecute(leavingOnFailure(() -> helper.assertTrue(a.getHealth() == 20, "la lance n'est pas encore tombee, A " + a.getHealth()), a, b))
                    .thenIdle(7)
                    .thenExecute(leavingOnFailure(() -> {
                        helper.assertTrue(a.getHealth() == 10, "A, au centre du cercle : 10 PV, pas " + a.getHealth());
                        helper.assertTrue(b.getHealth() == 20, "B, a 3 blocs : 20 PV, pas " + b.getHealth());
                    }, a, b))
                    .thenExecute(() -> {
                        a.leave();
                        b.leave();
                        archon.discard();
                    })
                    .thenSucceed();
        });
    }

    /** Une orbe dont A est le proprietaire (renvoyee par A), lancee vers elle a 1,5 bloc : 4 % de 800, elle passe a 768 PV ; A participe. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void deflectedOrbHurtsArchon(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = awakenAtHome(helper, origin);
            TestPlayer a = near(helper, archon, "boss_orbe", 3);
            Vec3 center = archon.getBoundingBox().getCenter();
            PrayerOrb orb = new PrayerOrb(level, a, null);
            orb.moveTo(center.x + 1.5, center.y - orb.getBbHeight() / 2, center.z);
            orb.setDeltaMovement(-0.5, 0, 0);
            helper.assertTrue(level.addFreshEntity(orb), "l'orbe entre dans le niveau");
            helper.startSequence()
                    .thenWaitUntil(() -> assertHealth(helper, archon, 768))
                    .thenExecute(() -> {
                        helper.assertTrue(archon.participants().contains(a.getUUID()), "credites a A, qui participe");
                        archon.discard();
                    })
                    .thenSucceed();
        });
    }

    /**
     * Le renvoi de bout en bout : l'Archonte lance une orbe sur A ; A la frappe en la regardant (renvoi vanilla, tag
     * {@code minecraft:redirectable_projectile}) : l'orbe est a A et lui revient, 800 -> 768.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void playerBatsOrbBack(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = awakenAtHome(helper, origin);
            TestPlayer a = near(helper, archon, "boss_renvoi", 4);
            archon.launchOrb(a);
            helper.startSequence()
                    // l'orbe ne part qu'au sommet du lancer : on l'attend
                    .thenWaitUntil(() -> helper.assertTrue(orbsNear(archon).size() == 1, "l'orbe est partie, pas " + orbsNear(archon).size()))
                    .thenExecute(() -> {
                        List<PrayerOrb> orbs = orbsNear(archon);
                        helper.assertTrue(orbs.get(0).getOwner() == archon, "une orbe de l'Archonte, pas de " + orbs.get(0).getOwner());
                        PrayerOrb orb = orbs.get(0);
                        a.lookAt(EntityAnchorArgument.Anchor.EYES, archon.getBoundingBox().getCenter());
                        a.attack(orb);
                        helper.assertTrue(orb.getOwner() == a, "renvoyee d'un coup, l'orbe est a A, pas a " + orb.getOwner());
                    })
                    .thenWaitUntil(() -> assertHealth(helper, archon, 768))
                    .thenExecute(() -> {
                        helper.assertTrue(archon.participants().contains(a.getUUID()), "credites a A, qui participe");
                        archon.discard();
                    })
                    .thenSucceed();
        });
    }

    /** Les orbes de priere autour de l'Archonte (3 blocs). */
    private static List<PrayerOrb> orbsNear(Archon archon) {
        return archon.level().getEntitiesOfClass(PrayerOrb.class, archon.getBoundingBox().inflate(3));
    }

    /**
     * L'orbe ne part pas au geste mais au sommet du lancer : ORB_RELEASE_DELAY ticks apres, pas avant. Elle part alors des mains de
     * l'Archonte (un bloc devant elle) et est a elle.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void orbLeavesAtThrowPeak(GameTestHelper helper) {
        inVault(helper, origin -> {
            Archon archon = awakenAtHome(helper, origin);
            archon.setNoAi(true);
            TestPlayer a = near(helper, archon, "boss_orbe_delai", 4);
            archon.launchOrb(a);
            helper.assertTrue(orbsNear(archon).isEmpty(), "pas d'orbe au geste, pas " + orbsNear(archon).size());
            helper.startSequence()
                    .thenIdle(Archon.ORB_RELEASE_DELAY - 2)
                    .thenExecute(() -> helper.assertTrue(orbsNear(archon).isEmpty(),
                            "pas d'orbe a " + (Archon.ORB_RELEASE_DELAY - 2) + " ticks, pas " + orbsNear(archon).size()))
                    .thenIdle(3)
                    .thenExecute(() -> {
                        List<PrayerOrb> orbs = orbsNear(archon);
                        helper.assertTrue(orbs.size() == 1, "une orbe apres " + (Archon.ORB_RELEASE_DELAY + 1) + " ticks, pas " + orbs.size());
                        helper.assertTrue(orbs.get(0).getOwner() == archon, "a l'Archonte, pas a " + orbs.get(0).getOwner());
                        helper.assertTrue(orbs.get(0).distanceTo(archon) < 3, "partie de ses mains, a " + orbs.get(0).distanceTo(archon) + " blocs");
                        orbs.get(0).discard();
                        archon.discard();
                    })
                    .thenSucceed();
        });
    }

    /**
     * Le lancer annonce se perd si, d'ici son depart, elle se met au repos, prie dans sa bulle, meurt ou si sa cible disparait :
     * aucune orbe ne part de ses mains vides.
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void pendingOrbIsLostWhenInterrupted(GameTestHelper helper) {
        inVault(helper, origin -> {
            Archon resting = awakenAtHome(helper, origin);
            resting.setNoAi(true);
            TestPlayer a = near(helper, resting, "boss_orbe_perdue", 4);
            resting.launchOrb(a);
            resting.startRest();
            helper.startSequence()
                    .thenIdle(Archon.ORB_RELEASE_DELAY + 2)
                    .thenExecute(() -> {
                        helper.assertTrue(orbsNear(resting).isEmpty(), "au repos : pas d'orbe, pas " + orbsNear(resting).size());
                        // une orbe annoncee puis une cible tombee : rien ne part non plus
                        resting.launchOrb(a);
                        a.setHealth(0);
                    })
                    .thenIdle(Archon.ORB_RELEASE_DELAY + 2)
                    .thenExecute(() -> {
                        helper.assertTrue(orbsNear(resting).isEmpty(), "cible morte : pas d'orbe, pas " + orbsNear(resting).size());
                        a.setHealth(20);
                        // morte avant le depart : rien ne part d'elle, et rien ne plante
                        resting.launchOrb(a);
                        resting.kill();
                    })
                    .thenIdle(Archon.ORB_RELEASE_DELAY + 2)
                    .thenExecute(() -> {
                        helper.assertTrue(orbsNear(resting).isEmpty(), "morte : pas d'orbe, pas " + orbsNear(resting).size());
                        resting.discard();
                    })
                    .thenSucceed();
        });
    }

    /** Elle entre en priere avant le depart de l'orbe : le lancer est perdu, elle ne lance rien de sa bulle. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void pendingOrbIsLostWhenShieldRises(GameTestHelper helper) {
        inVault(helper, origin -> {
            Archon archon = awakenAtHome(helper, origin);
            archon.setNoAi(true);
            TestPlayer a = near(helper, archon, "boss_orbe_bulle", 4);
            archon.launchOrb(a);
            archon.setHealth(390);
            helper.startSequence()
                    .thenWaitUntil(() -> assertShielded(helper, archon))
                    .thenIdle(Archon.ORB_RELEASE_DELAY + 2)
                    .thenExecute(() -> {
                        helper.assertTrue(orbsNear(archon).isEmpty(), "en priere : pas d'orbe, pas " + orbsNear(archon).size());
                        archon.discard();
                    })
                    .thenSucceed();
        });
    }

    /** Les sons de l'Archonte sont tous declares, et sa musique de combat est celle du registre. */
    @GameTest(template = "empty")
    public static void archonSoundsAreRegistered(GameTestHelper helper) {
        for (var sound : List.of(PikoSounds.ARCHON_AWAKEN, PikoSounds.ARCHON_AMBIENT, PikoSounds.ARCHON_LANCE, PikoSounds.ARCHON_ORB,
                PikoSounds.ARCHON_SHIELD, PikoSounds.ARCHON_TELEPORT, PikoSounds.ARCHON_HURT, PikoSounds.ARCHON_DEATH, PikoSounds.MUSIC_ARCHON)) {
            helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(sound.getId()), "son enregistre : " + sound.getId());
        }
        Archon archon = PikoEntities.ARCHON.get().create(helper.getLevel());
        helper.assertTrue(archon != null && archon.music() == PikoSounds.MUSIC_ARCHON, "sa musique de combat est celle de l'Archonte");
        helper.succeed();
    }

    /**
     * Le loup de A la frappe : il devient son agresseur, mais ses lances et ses orbes ne touchent que des joueurs. Elle vise son
     * maitre : sa premiere salve tombe sous A, pas sous le loup (a 8 blocs, sans IA : il ne bouge plus).
     */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS + Archon.LANCE_EVERY)
    public static void petHitAimsAtOwner(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = awakenAtHome(helper, origin);
            TestPlayer a = TestPlayer.joined(level, "boss_maitre");
            a.setGameMode(GameType.SURVIVAL);
            a.moveTo(Vec3.atBottomCenterOf(origin.offset(6, 1, 2)));
            Wolf wolf = EntityType.WOLF.create(level);
            helper.assertTrue(wolf != null, "un loup");
            wolf.moveTo(Vec3.atBottomCenterOf(origin.offset(6, 1, 10)));
            wolf.setNoAi(true);
            level.addFreshEntity(wolf);
            wolf.tame(a);
            helper.startSequence()
                    // quelques ticks de vie d'abord : un coup a son tick 0 ne reveillerait pas HurtByTargetGoal
                    .thenIdle(5)
                    .thenExecute(leavingOnFailure(() -> helper.assertTrue(archon.hurt(sources(helper).mobAttack(wolf), 6),
                            "le coup du loup est accepte"), a))
                    .thenWaitUntil(() -> helper.assertFalse(archon.pendingLances().isEmpty(), "une salve annoncee"))
                    .thenExecute(leavingOnFailure(() -> {
                        helper.assertTrue(archon.getTarget() == a, "elle vise le maitre, pas " + archon.getTarget());
                        for (Vec3 center : archon.pendingLances()) {
                            helper.assertTrue(Math.hypot(center.x - a.getX(), center.z - a.getZ()) < Archon.LANCE_RADIUS,
                                    "la salve tombe sous A (" + a.position() + "), pas en " + center + " (loup en " + wolf.position() + ")");
                        }
                    }, a))
                    .thenExecute(() -> {
                        a.leave();
                        wolf.discard();
                        archon.discard();
                    })
                    .thenSucceed();
        });
    }

    /** 20 teleportations : toujours a +-4 de chez elle en x et en z, posee sur le sol de la chambre (sol + 1), dans aucun bloc ; et elle bouge. */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void teleportStaysInVault(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = awakenAtHome(helper, origin);
            archon.setNoAi(true);
            Vec3 home = Vec3.atBottomCenterOf(archon.home());
            Set<BlockPos> spots = new HashSet<>();
            for (int i = 0; i < 20; i++) {
                archon.teleportInArena();
                helper.assertTrue(Math.abs(archon.getX() - home.x) <= 4 && Math.abs(archon.getZ() - home.z) <= 4,
                        "a +-4 de chez elle en x et en z, pas a " + archon.position().subtract(home));
                helper.assertTrue(archon.getY() > origin.getY() && archon.getY() + archon.getBbHeight() <= origin.getY() + 8,
                        "entre le sol et le plafond de la chambre forte, pas a y " + (archon.getY() - origin.getY()));
                helper.assertTrue(level.noCollision(archon), "dans aucun bloc : " + archon.getBoundingBox());
                BlockPos below = archon.blockPosition().below();
                helper.assertFalse(level.getBlockState(below).getCollisionShape(level, below).isEmpty(),
                        "posee sur le sol, pas au-dessus de " + level.getBlockState(below));
                spots.add(archon.blockPosition());
            }
            helper.assertTrue(spots.size() > 1, "elle change de place, pas toujours en " + spots);
            archon.discard();
            helper.succeed();
        });
    }

    /** Une sentinelle liee, tuee par A, ne laisse ni objet ni XP ; une sentinelle libre, tuee de meme, laisse les siens (temoin). */
    @GameTest(template = "empty", timeoutTicks = VAULT_TICKS)
    public static void boundSentinelDropsNothing(GameTestHelper helper) {
        inVault(helper, origin -> {
            ServerLevel level = helper.getLevel();
            Archon archon = awakenAtHome(helper, origin);
            AABB vault = vaultBox(origin);
            whenShielded(helper, archon, () -> {
                TestPlayer a = near(helper, archon, "boss_sentinelle", 3);
                StellarSentinel bound = boundSentinels(helper, archon).get(0);
                bound.hurt(hit(helper, a), 1000);
                helper.assertTrue(bound.isDeadOrDying(), "la sentinelle liee meurt");
                helper.startSequence()
                        .thenIdle(25)
                        .thenExecute(() -> {
                            List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, vault);
                            helper.assertTrue(items.isEmpty(), "aucun objet au sol : " + items.stream().map(ItemEntity::getItem).toList());
                            helper.assertTrue(level.getEntitiesOfClass(ExperienceOrb.class, vault).isEmpty(), "aucune orbe d'XP");
                            StellarSentinel free = PikoEntities.SENTINEL.get().create(level);
                            helper.assertTrue(free != null, "une sentinelle libre");
                            free.moveTo(Vec3.atBottomCenterOf(origin.offset(6, 1, 10)));
                            helper.assertTrue(level.addFreshEntity(free), "la sentinelle libre entre dans le niveau");
                            free.hurt(hit(helper, a), 1000);
                            helper.assertFalse(level.getEntitiesOfClass(ItemEntity.class, vault).isEmpty(), "la sentinelle libre laisse son butin");
                            helper.assertFalse(level.getEntitiesOfClass(ExperienceOrb.class, vault).isEmpty(), "et son XP");
                            archon.discard();
                        })
                        .thenSucceed();
            });
        });
    }

    /**
     * Un objet ajoute au butin par un autre mod (comme l'essence d'inferium de Mystical Agriculture) disparait pour une sentinelle liee
     * seulement : une sentinelle libre et un boss (l'Archonte et le Leviathan gardent le butin des
     * autres mods) le gardent. Le test envoie lui-meme l'evenement : il prouve le correctif sans Mystical.
     * Il cherche le diamant sans compter les objets : avec Mystical charge, son ecouteur peut ajouter une essence pendant l'envoi.
     */
    @GameTest(template = "empty")
    public static void foreignDropsAreClearedForBoundSentinelOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StellarSentinel bound = helper.spawn(PikoEntities.SENTINEL.get(), new BlockPos(1, 2, 1));
        bound.bindTo(UUID.randomUUID());
        StellarSentinel free = helper.spawn(PikoEntities.SENTINEL.get(), new BlockPos(1, 2, 3));
        Archon archon = helper.spawn(PikoEntities.ARCHON.get(), new BlockPos(3, 2, 3));
        List<LivingEntity> entities = List.of(bound, free, archon);
        try {
            for (LivingEntity entity : entities) {
                List<ItemEntity> drops = new ArrayList<>(List.of(new ItemEntity(level, entity.getX(), entity.getY(), entity.getZ(),
                        new ItemStack(Items.DIAMOND))));
                NeoForge.EVENT_BUS.post(new LivingDropsEvent(entity, level.damageSources().generic(), drops, true));
                boolean kept = drops.stream().anyMatch(item -> item.getItem().is(Items.DIAMOND));
                String who = entity == bound ? "la sentinelle liee" : entity == free ? "la sentinelle libre" : "l'Archonte";
                helper.assertTrue(kept == (entity != bound), who + (kept ? " garde" : " perd") + " l'objet etranger");
            }
        } finally {
            entities.forEach(Entity::discard);
        }
        helper.succeed();
    }
}

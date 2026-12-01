package fr.piko.test;

import static fr.piko.test.StarTestKit.star;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.boss.star.DyingStar;
import fr.piko.stellaria.boss.star.StarHeat;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * La chaleur de l'Etoile mourante : montee en ligne de vue (plus vite de pres), voile, ombre d'un pilier (pas d'une muraille de pierre),
 * embrasement, joueurs exemptes, remises a zero et sauvegarde. Les pas se font a la main ({@code heat().tick}), sans attendre les ticks.
 * Chaque test fait naitre une Etoile et a son propre {@code batch}.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class StarHeatGameTests {
    /** Un pas de 20 ticks, en deux demi-pas de 10 comme en jeu. */
    private static void step20(GameTestHelper helper, DyingStar star, TestPlayer... players) {
        List<net.minecraft.server.level.ServerPlayer> targets = List.of(players);
        star.heat().tick(helper.getLevel(), star, targets, 10);
        star.heat().tick(helper.getLevel(), star, targets, 10);
    }

    private static void near(GameTestHelper helper, float actual, float expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01f, what + " : " + expected + " attendu, pas " + actual);
    }

    /** Une muraille de {@code block} a 6 blocs de l'Etoile, entre elle et un joueur a 12 ; renvoie les cases posees. */
    private static List<BlockPos> wall(GameTestHelper helper, DyingStar star, Block block) {
        BlockPos base = BlockPos.containing(star.getX() + 6, star.getY() - 1, star.getZ());
        List<BlockPos> placed = new java.util.ArrayList<>();
        for (int y = 0; y <= 5; y++) {
            for (int z = -3; z <= 3; z++) {
                BlockPos pos = base.offset(0, y, z);
                helper.getLevel().setBlock(pos, block.defaultBlockState(), 2);
                placed.add(pos);
            }
        }
        return placed;
    }

    private static void unwall(GameTestHelper helper, List<BlockPos> placed) {
        placed.forEach(pos -> helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
    }

    /** En ligne de vue, a 12 blocs, sans abri : 3 de chaleur en 20 ticks. */
    @GameTest(template = "empty7", batch = "star_heat_sight")
    public static void heatRisesInSight(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Chaud", 12);
        BossTestKit.orCleanUp(() -> { player.leave(); star.discard(); }, () -> {
            player.settle();
            step20(helper, star, player);
            near(helper, star.heat().heat(player.getUUID()), StarHeat.EXPOSED, "montee a 12 blocs");
        });
        player.leave();
        star.discard();
        helper.succeed();
    }

    /** A 6 blocs (dans la portee de 8), la montee double : 6 en 20 ticks. */
    @GameTest(template = "empty7", batch = "star_heat_close")
    public static void heatRisesFasterClose(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Proche", 6);
        BossTestKit.orCleanUp(() -> { player.leave(); star.discard(); }, () -> {
            player.settle();
            step20(helper, star, player);
            near(helper, star.heat().heat(player.getUUID()), StarHeat.CLOSE, "montee a 6 blocs");
        });
        player.leave();
        star.discard();
        helper.succeed();
    }

    /** Le voile du neant, dans la case 20, divise la montee par deux : 1,5 en 20 ticks. */
    @GameTest(template = "empty7", batch = "star_heat_veil")
    public static void veilHalvesHeat(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Voile", 12);
        BossTestKit.orCleanUp(() -> { player.leave(); star.discard(); }, () -> {
            player.settle();
            player.getInventory().setItem(20, new ItemStack(PikoItems.VOID_VEIL.get()));
            step20(helper, star, player);
            near(helper, star.heat().heat(player.getUUID()), StarHeat.EXPOSED * StarHeat.VEIL, "montee avec le voile");
            star.heat().add(player, 10);
            near(helper, star.heat().heat(player.getUUID()), 1.5f + 10 * StarHeat.VEIL, "le voile joue aussi sur add");
        });
        player.leave();
        star.discard();
        helper.succeed();
    }

    /** Derriere un pilier de la Couronne, la chaleur passe de 40 a 32 en 20 ticks. */
    @GameTest(template = "empty7", batch = "star_heat_shade")
    public static void heatFallsInShade(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Ombre", 12);
        List<BlockPos> wall = wall(helper, star, PikoBlocks.CROWN_PILLAR.get());
        BossTestKit.orCleanUp(() -> { unwall(helper, wall); player.leave(); star.discard(); }, () -> {
            player.settle();
            star.heat().add(player, 40);
            near(helper, star.heat().heat(player.getUUID()), 40f, "chaleur de depart");
            step20(helper, star, player);
            near(helper, star.heat().heat(player.getUUID()), 40f - StarHeat.SHADE, "descente a l'ombre");
        });
        unwall(helper, wall);
        player.leave();
        star.discard();
        helper.succeed();
    }

    /** Une muraille de pierre ne fait pas d'ombre : la chaleur monte quand meme. */
    @GameTest(template = "empty7", batch = "star_heat_stone")
    public static void stoneWallGivesNoShade(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Pierre", 12);
        List<BlockPos> wall = wall(helper, star, Blocks.STONE);
        BossTestKit.orCleanUp(() -> { unwall(helper, wall); player.leave(); star.discard(); }, () -> {
            player.settle();
            star.heat().add(player, 40);
            step20(helper, star, player);
            near(helper, star.heat().heat(player.getUUID()), 40f + StarHeat.EXPOSED, "montee derriere la pierre");
        });
        unwall(helper, wall);
        player.leave();
        star.discard();
        helper.succeed();
    }

    /** A 100 : 35 % des PV max (meme avec Resistance au feu), le joueur brule, la chaleur retombe a 50. */
    @GameTest(template = "empty7", batch = "star_heat_ignite")
    public static void igniteAtHundred(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Brasier", 12);
        BossTestKit.orCleanUp(() -> { player.leave(); star.discard(); }, () -> {
            player.settle();
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 600));
            float before = player.getHealth();
            star.heat().add(player, 100);
            float lost = before - player.getHealth();
            helper.assertTrue(Math.abs(lost - 0.35f * player.getMaxHealth()) < 0.01f, "35 % des PV max perdus, pas " + lost);
            helper.assertTrue(player.getRemainingFireTicks() > 0, "il brule");
            near(helper, star.heat().heat(player.getUUID()), StarHeat.AFTER_IGNITE, "chaleur apres l'embrasement");
        });
        player.leave();
        star.discard();
        helper.succeed();
    }

    /** Un joueur creatif et un spectateur ne prennent jamais de chaleur, ni en ligne de vue ni par add. */
    @GameTest(template = "empty7", batch = "star_heat_exempt")
    public static void heatSparesCreativeAndSpectators(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer creative = BossTestKit.joined(helper, star, "Creatif", 12);
        TestPlayer spectator = BossTestKit.joined(helper, star, "Spectre", 10);
        TestPlayer survivor = BossTestKit.joined(helper, star, "Temoin", 12);
        BossTestKit.orCleanUp(() -> { creative.leave(); spectator.leave(); survivor.leave(); star.discard(); }, () -> {
            creative.setGameMode(GameType.CREATIVE);
            spectator.setGameMode(GameType.SPECTATOR);
            survivor.settle();
            step20(helper, star, creative, spectator, survivor);
            // le temoin, en survie sous la meme exposition, prend de la chaleur : le test ne passe pas sur une chaleur qui ne bouge jamais
            near(helper, star.heat().heat(survivor.getUUID()), StarHeat.EXPOSED, "temoin en survie");
            star.heat().add(creative, 50);
            star.heat().add(spectator, 50);
            near(helper, star.heat().heat(creative.getUUID()), 0f, "creatif");
            near(helper, star.heat().heat(spectator.getUUID()), 0f, "spectateur");
        });
        creative.leave();
        spectator.leave();
        survivor.leave();
        star.discard();
        helper.succeed();
    }

    /** Au repos la chaleur retombe a 0 ; celle d'un joueur mort aussi. */
    @GameTest(template = "empty7", batch = "star_heat_reset")
    public static void heatResets(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Repos", 12);
        TestPlayer doomed = BossTestKit.joined(helper, star, "Mort", 12);
        BossTestKit.orCleanUp(() -> { player.leave(); doomed.leave(); star.discard(); }, () -> {
            player.settle();
            doomed.settle();
            star.heat().add(player, 40);
            near(helper, star.heat().heat(player.getUUID()), 40f, "avant le repos");
            star.startRest();
            near(helper, star.heat().heat(player.getUUID()), 0f, "apres le repos");
            star.heat().add(doomed, 40);
            near(helper, star.heat().heat(doomed.getUUID()), 40f, "avant la mort");
            doomed.kill();
            helper.assertFalse(doomed.isAlive(), "le joueur est mort");
            star.heat().tick(helper.getLevel(), star, List.of(doomed), 10);
            near(helper, star.heat().heat(doomed.getUUID()), 0f, "joueur mort");
        });
        player.leave();
        doomed.leave();
        star.discard();
        helper.succeed();
    }

    /** La chaleur est sauvee dans le NBT de l'Etoile (cle {@code heat}) et revient au chargement. */
    @GameTest(template = "empty7", batch = "star_heat_save")
    public static void heatSurvivesSaveAndLoad(GameTestHelper helper) {
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Sauve", 12);
        BossTestKit.orCleanUp(() -> { player.leave(); star.discard(); }, () -> {
            player.settle();
            star.heat().add(player, 40);
            CompoundTag saved = star.saveWithoutId(new CompoundTag());
            helper.assertTrue(saved.contains("heat"), "la cle heat est sauvee");
            star.heat().reset();
            near(helper, star.heat().heat(player.getUUID()), 0f, "apres l'effacement");
            star.readAdditionalSaveData(saved);
            near(helper, star.heat().heat(player.getUUID()), 40f, "apres le chargement");
        });
        player.leave();
        star.discard();
        helper.succeed();
    }

    /**
     * Une Etoile rechargee (sauvee, retiree, puis remise dans le niveau : ses ticks repartent de zero, sa liste de cibles est vide) garde
     * la chaleur de ses joueurs. Un joueur a 12 blocs, a 80, y est encore 25 ticks apres (plus la montee en ligne de vue, 1,5 par pas de
     * 10 ticks) ; un joueur qui s'est deconnecte entre-temps garde la sienne. L'Etoile rechargee est clouee la ou elle est nee (sa derive
     * l'emmenerait hors des chunks animes du test).
     */
    @GameTest(template = "empty7", batch = "star_heat_reload", timeoutTicks = 60)
    public static void heatSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DyingStar star = star(helper);
        TestPlayer player = BossTestKit.joined(helper, star, "Recharge", 12);
        TestPlayer gone = BossTestKit.joined(helper, star, "Deconnecte", -12);
        DyingStar[] loaded = new DyingStar[1];
        Vec3 spot = star.position();
        helper.onEachTick(() -> {
            if (loaded[0] != null) {
                loaded[0].setPos(spot);
            }
        });
        Runnable cleanUp = () -> {
            player.leave();
            gone.leave();
            star.discard();
            if (loaded[0] != null) {
                loaded[0].discard();
            }
        };
        BossTestKit.orCleanUp(cleanUp, () -> {
            player.settle();
            gone.settle();
            star.heat().add(player, 80);
            star.heat().add(gone, 80);
            CompoundTag saved = star.saveWithoutId(new CompoundTag());
            star.discard();
            loaded[0] = PikoEntities.DYING_STAR.get().create(level);
            loaded[0].load(saved);
            helper.assertTrue(level.addFreshEntity(loaded[0]), "l'Etoile rechargee entre dans le niveau");
            near(helper, loaded[0].heat().heat(player.getUUID()), 80f, "chaleur relue");
            gone.leave();
        });
        helper.runAfterDelay(25, () -> BossTestKit.orCleanUp(cleanUp, () -> {
            helper.assertTrue(loaded[0].tickCount >= 20, "l'Etoile rechargee a fait ses pas de chaleur (10 et 20 ticks) : " + loaded[0].tickCount + " ticks");
            float heat = loaded[0].heat().heat(player.getUUID());
            helper.assertTrue(heat >= 80f - 0.01f && heat <= 80f + 2 * StarHeat.EXPOSED + 0.01f,
                    "25 ticks apres le rechargement, la chaleur est restee a 80 (plus la ligne de vue), pas " + heat);
            near(helper, loaded[0].heat().heat(gone.getUUID()), 80f, "le joueur deconnecte garde sa chaleur");
            cleanUp.run();
            helper.succeed();
        }));
    }
}

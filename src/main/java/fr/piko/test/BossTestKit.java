package fr.piko.test;

import fr.piko.stellaria.boss.StellariaBoss;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/** Aides communes aux tests des boss de Stellaria : joueurs de test autour d'un boss, coups, PV, chunks charges et forces, nettoyage. */
final class BossTestKit {
    private BossTestKit() {}

    /**
     * Un joueur de test hors du niveau, a {@code distance} blocs du boss le long de x. Son coup direct lui est credite sans
     * qu'on le cherche dans le niveau ; les autres tests ne le voient pas (ciblage, disparition, comptage des joueurs).
     */
    static TestPlayer near(GameTestHelper helper, StellariaBoss boss, String name, double distance) {
        TestPlayer player = new TestPlayer(helper.getLevel(), name);
        player.moveTo(boss.getX() + distance, boss.getY(), boss.getZ());
        return player;
    }

    /**
     * Un vrai joueur entre dans le niveau, a {@code distance} blocs du boss le long de x : seulement quand le code le cherche
     * dans le niveau (maitre d'un animal, participants, joueurs presents). A retirer par {@code leave()}.
     */
    static TestPlayer joined(GameTestHelper helper, StellariaBoss boss, String name, double distance) {
        TestPlayer player = TestPlayer.joined(helper.getLevel(), name);
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(boss.getX() + distance, boss.getY(), boss.getZ());
        return player;
    }

    static DamageSources sources(GameTestHelper helper) {
        return helper.getLevel().damageSources();
    }

    static DamageSource hit(GameTestHelper helper, ServerPlayer player) {
        return sources(helper).playerAttack(player);
    }

    static void assertHealth(GameTestHelper helper, StellariaBoss boss, float expected) {
        helper.assertTrue(Math.abs(boss.getHealth() - expected) < 0.01f, "PV attendus " + expected + ", pas " + boss.getHealth());
    }

    /**
     * Charge et genere, sur le fil du serveur, le chunk de {@code center} et ses voisins jusqu'a {@code chunkRadius} chunks de
     * distance (un carre de {@code 2 x chunkRadius + 1} chunks de cote). Un chunk n'est anime pour les entites que quand tous ses
     * voisins a 2 chunks sont complets : avec un rayon de 2, le chunk du centre l'est des le tick suivant.
     */
    static void loadChunksAround(ServerLevel level, BlockPos center, int chunkRadius) {
        int chunkX = center.getX() >> 4, chunkZ = center.getZ() >> 4;
        for (int x = chunkX - chunkRadius; x <= chunkX + chunkRadius; x++) {
            for (int z = chunkZ - chunkRadius; z <= chunkZ + chunkRadius; z++) {
                level.getChunk(x, z, ChunkStatus.FULL, true);
            }
        }
    }

    /** Un vrai joueur entre dans le niveau en {@code at}, en survie, sorti de son invulnerabilite d'arrivee : il encaisse tout de suite. */
    static TestPlayer fighterAt(GameTestHelper helper, String name, Vec3 at) {
        TestPlayer player = TestPlayer.joined(helper.getLevel(), name);
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(at);
        player.settle();
        return player;
    }

    /**
     * Un joueur de test hors du niveau (la morsure et la passe le prennent en parametre, il n'est donc pas dans la liste des joueurs
     * vises), en survie, sorti de son invulnerabilite d'arrivee, avec 1 000 PV : il encaisse plusieurs morsures sans mourir.
     */
    static TestPlayer sturdyAt(GameTestHelper helper, String name, Vec3 at) {
        TestPlayer player = new TestPlayer(helper.getLevel(), name);
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(at);
        player.settle();
        return sturdy(player);
    }

    /** 1 000 PV : un joueur qui encaisse plusieurs morsures sans mourir. */
    static TestPlayer sturdy(TestPlayer player) {
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        return player;
    }

    /**
     * Les chunks a {@code reach} chunks ou moins de {@code spot}, forces ou liberes (les neuf chunks autour pour 1) : un chunk que le
     * niveau n'anime pas fige un Leviathan qui y entre. Forces, ils sont aussi generes sur {@code reach + 2}, pour que ceux du bord
     * soient animes.
     */
    static void forceChunks(ServerLevel level, BlockPos spot, int reach, boolean forced) {
        int chunkX = spot.getX() >> 4, chunkZ = spot.getZ() >> 4;
        for (int x = chunkX - reach; x <= chunkX + reach; x++) {
            for (int z = chunkZ - reach; z <= chunkZ + reach; z++) {
                level.setChunkForced(x, z, forced);
            }
        }
        if (forced) {
            loadChunksAround(level, spot, reach + 2);
        }
    }

    /**
     * Au tick {@code timeout - 1}, le dernier avant que le test expire ({@code timeout} est son {@code timeoutTicks}), fait {@code cleanUp} :
     * un test qui attend jusqu'a son delai, sans qu'aucune assertion leve, ne laisse aux suivants ni ecouteur, ni boss vivant, ni arene
     * posee. Rien ne se passe si le test a fini avant ; le nettoyage doit supporter d'etre fait deux fois.
     */
    static void cleanUpAtTimeout(GameTestHelper helper, int timeout, Runnable cleanUp) {
        helper.runAtTickTime(timeout - 1, cleanUp);
    }

    /** Fait {@code task} ; si elle echoue, fait d'abord {@code cleanup} : un test qui echoue ne laisse ni Leviathan, ni joueur, ni chunk force aux suivants. */
    static void orCleanUp(Runnable cleanup, Runnable task) {
        try {
            task.run();
        } catch (RuntimeException | Error e) {
            cleanup.run();
            throw e;
        }
    }
}

package fr.piko.test;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoDataComponents;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoItems;
import fr.piko.stellaria.SanctuaryDoorBlock;
import fr.piko.stellaria.SanctuaryLayout;
import fr.piko.stellaria.SanctuaryLayout.Cell;
import fr.piko.stellaria.SanctuaryLayout.Room;
import fr.piko.stellaria.SanctuaryRoom;
import fr.piko.stellaria.StellarScepterItem;
import fr.piko.stellaria.StellariaFeatures;
import fr.piko.stellaria.StellariaStructures;
import fr.piko.stellaria.entity.MoonRabbit;
import fr.piko.stellaria.entity.StarBolt;
import fr.piko.stellaria.entity.StellarMerchant;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Sanctuaires stellaires (plan, salles, chambre forte), sceptre, epave, halte du marchand et nouvelles creatures. */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class SanctuaryGameTests {

    /** Sur 64 tirages : 9 salles, une entree, une chambre forte en cul-de-sac, une salle de la cle, tout est accessible. */
    @GameTest(template = "empty")
    public static void sanctuaryLayoutIsSound(GameTestHelper helper) {
        for (long seed = 0; seed < 64; seed++) {
            List<Cell> cells = SanctuaryLayout.generate(RandomSource.create(seed));
            helper.assertTrue(cells.size() == 9, "9 salles");
            helper.assertTrue(cells.stream().filter(c -> c.room() == Room.ENTRANCE).count() == 1, "une entree");
            helper.assertTrue(cells.stream().filter(c -> c.room() == Room.KEY).count() == 1, "une salle de la cle");
            Cell vault = cells.stream().filter(c -> c.room() == Room.VAULT).findFirst().orElseThrow();
            helper.assertTrue(Integer.bitCount(vault.doors()) == 1, "la chambre forte n'a qu'une porte (graine " + seed + ")");
            // Parcours depuis l'entree par les portes
            Set<Long> seen = new HashSet<>();
            ArrayDeque<Cell> queue = new ArrayDeque<>();
            Cell entrance = cells.stream().filter(c -> c.room() == Room.ENTRANCE).findFirst().orElseThrow();
            queue.add(entrance);
            while (!queue.isEmpty()) {
                Cell cell = queue.poll();
                if (!seen.add((long) cell.gx() * 10 + cell.gz())) {
                    continue;
                }
                for (int[] step : new int[][] {{0, -1, SanctuaryLayout.NORTH}, {1, 0, SanctuaryLayout.EAST}, {0, 1, SanctuaryLayout.SOUTH},
                        {-1, 0, SanctuaryLayout.WEST}}) {
                    if (cell.door(step[2])) {
                        cells.stream().filter(c -> c.gx() == cell.gx() + step[0] && c.gz() == cell.gz() + step[1]).findFirst().ifPresent(queue::add);
                    }
                }
            }
            helper.assertTrue(seen.size() == 9, "toutes les salles sont accessibles (graine " + seed + ")");
        }
        helper.succeed();
    }

    /**
     * Un sanctuaire complet, construit tres haut au-dessus du test : generateurs de sentinelles, coffre de la cle,
     * chambre forte scellee (2 coffres, 12 blocs de porte), puis la porte s'ouvre d'un coup avec la cle.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sanctuaryBuildsAndVaultOpens(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO).offset(-18, 230, -18);
        RandomSource random = RandomSource.create(7);
        List<Cell> cells = SanctuaryLayout.generate(random);
        Cell vaultCell = cells.stream().filter(c -> c.room() == Room.VAULT).findFirst().orElseThrow();
        for (Cell cell : cells) {
            new SanctuaryRoom(cell, origin, vaultCell.gx(), vaultCell.gz()).postProcess(level, level.structureManager(),
                    level.getChunkSource().getGenerator(), random, BoundingBox.infinite(), new ChunkPos(origin), origin);
        }
        BoundingBox all = new BoundingBox(origin.getX(), origin.getY() - SanctuaryRoom.BASE_DEPTH, origin.getZ(),
                origin.getX() + 36, origin.getY() + 12, origin.getZ() + 42);
        int spawners = 0, doors = 0, keyChests = 0, vaultChests = 0;
        BlockPos door = null;
        for (BlockPos pos : BlockPos.betweenClosed(all.minX(), all.minY(), all.minZ(), all.maxX(), all.maxY(), all.maxZ())) {
            var state = level.getBlockState(pos);
            if (state.is(Blocks.SPAWNER)) {
                spawners++;
            } else if (state.is(PikoBlocks.SANCTUARY_DOOR.get())) {
                doors++;
                door = pos.immutable();
            } else if (state.is(Blocks.CHEST) && level.getBlockEntity(pos) instanceof ChestBlockEntity chest && chest.getLootTable() != null) {
                if (chest.getLootTable().equals(SanctuaryRoom.KEY_LOOT)) {
                    keyChests++;
                } else if (chest.getLootTable().equals(SanctuaryRoom.VAULT_LOOT)) {
                    vaultChests++;
                }
            }
        }
        helper.assertTrue(spawners >= 3, "generateurs de sentinelles : " + spawners);
        helper.assertTrue(keyChests == 1, "un coffre de la cle : " + keyChests);
        helper.assertTrue(vaultChests == 2, "deux coffres dans la chambre forte : " + vaultChests);
        helper.assertTrue(doors == 12, "porte scellee de 3 x 4 : " + doors);
        int vaultX = origin.getX() + vaultCell.gx() * SanctuaryRoom.SPACING;
        int vaultZ = origin.getZ() + vaultCell.gz() * SanctuaryRoom.SPACING;
        helper.assertTrue(level.getBlockState(new BlockPos(vaultX, origin.getY(), vaultZ + 6)).is(PikoBlocks.SEALED_SANCTUARY_BRICKS.get()),
                "sol de la chambre forte scelle");
        helper.assertTrue(SanctuaryDoorBlock.open(level, door) == 12, "toute la porte s'ouvre");
        level.getEntitiesOfClass(MoonRabbit.class, AABB.of(all).inflate(4)).forEach(MoonRabbit::discard);
        for (BlockPos pos : BlockPos.betweenClosed(all.minX(), all.minY(), all.minZ(), all.maxX(), all.maxY(), all.maxZ())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        helper.succeed();
    }

    /** Le sceptre tire une etoile et preleve 2 000 FE ; vide, il refuse. */
    @GameTest(template = "empty")
    public static void scepterFiresWithEnergy(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        ItemStack scepter = new ItemStack(PikoItems.STELLAR_SCEPTER.get());
        scepter.set(PikoDataComponents.ENERGY.get(), 10_000);
        player.setItemInHand(InteractionHand.MAIN_HAND, scepter);
        helper.assertTrue(scepter.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "le sceptre tire");
        helper.assertTrue(StellarScepterItem.energy(scepter) == 10_000 - StellarScepterItem.SHOT_COST, "2 000 FE preleves");
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(StarBolt.class, new AABB(player.blockPosition()).inflate(4)).isEmpty(),
                "une etoile est partie");
        player.getCooldowns().removeCooldown(scepter.getItem());
        scepter.set(PikoDataComponents.ENERGY.get(), 0);
        helper.assertFalse(scepter.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "vide : refuse");
        helper.getLevel().getEntitiesOfClass(StarBolt.class, new AABB(player.blockPosition()).inflate(8)).forEach(StarBolt::discard);
        helper.succeed();
    }

    /** Les lapins lunaires donnent des lapins lunaires et aiment les fleurs de comete. */
    @GameTest(template = "empty5")
    public static void moonRabbitsBreedMoonRabbits(GameTestHelper helper) {
        MoonRabbit a = helper.spawn(PikoEntities.MOON_RABBIT.get(), new BlockPos(1, 1, 1));
        MoonRabbit b = helper.spawn(PikoEntities.MOON_RABBIT.get(), new BlockPos(3, 1, 3));
        helper.assertTrue(a.isFood(new ItemStack(PikoItems.COMET_FLOWER.get())), "fleur de comete = nourriture");
        helper.assertTrue(a.getBreedOffspring(helper.getLevel(), b) instanceof MoonRabbit, "le petit est un lapin lunaire");
        helper.succeed();
    }

    /** Le marchand stellaire vend un cristal d'appel contre du celestium. */
    @GameTest(template = "empty5")
    public static void merchantSellsStellariaGoods(GameTestHelper helper) {
        StellarMerchant merchant = helper.spawn(PikoEntities.STELLAR_MERCHANT.get(), new BlockPos(2, 1, 2));
        var offers = merchant.getOffers();
        helper.assertTrue(offers.size() >= 6, "au moins 6 offres : " + offers.size());
        helper.assertTrue(offers.stream().anyMatch(o -> o.getResult().is(PikoItems.SUMMONING_CRYSTAL.get())
                && o.getItemCostA().itemStack().is(PikoItems.CELESTIUM_INGOT.get())), "cristal d'appel contre celestium");
        helper.succeed();
    }

    /**
     * L'epave pose son coffre de pieces, la halte son marchand, sur un plateau de pierre astrale. Le ciel est vide avant (un marchand ou
     * des blocs restes d'un ancien passage ne comptent pas) et apres, meme si une assertion echoue. Les chunks du ciel sont forces pendant
     * le test, et l'on attend qu'ils soient actifs avant de poser : un chunk charge sans ticket peut etre en train de se decharger, et la
     * recherche d'entites ne voit pas ce qui y apparait. Le marchand est ensuite cherche a chaque tick jusqu'a la fin du delai.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wreckAndOutpostPlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(BlockPos.ZERO).above(200);
        BlockPos wreck = center.offset(-10, 0, 0), outpost = center.offset(10, 0, 0);
        List<ChunkPos> chunks = skyChunks(center);
        Runnable cleanUp = () -> {
            clearWreckSky(level, center, outpost);
            chunks.forEach(chunk -> level.getChunkSource().removeRegionTicket(SKY_TICKET, chunk, 2, chunk));
        };
        chunks.forEach(chunk -> level.getChunkSource().addRegionTicket(SKY_TICKET, chunk, 2, chunk));
        helper.runAfterDelay(2, () -> {
            try {
                clearWreckSky(level, center, outpost);
                for (BlockPos pos : BlockPos.betweenClosed(center.offset(-20, -2, -10), center.offset(20, -1, 10))) {
                    level.setBlock(pos, PikoBlocks.ASTRAL_STONE.get().defaultBlockState(), 2);
                }
                var random = RandomSource.create(3);
                var generator = level.getChunkSource().getGenerator();
                helper.assertTrue(StellariaFeatures.WRECK.get().place(new FeaturePlaceContext<>(java.util.Optional.empty(), level, generator,
                        random, wreck, NoneFeatureConfiguration.INSTANCE)), "l'epave se pose");
                helper.assertTrue(StellariaFeatures.OUTPOST.get().place(new FeaturePlaceContext<>(java.util.Optional.empty(), level, generator,
                        random, outpost, NoneFeatureConfiguration.INSTANCE)), "la halte se pose");
                boolean chest = false;
                for (BlockPos pos : BlockPos.betweenClosed(wreck.offset(-9, -3, -9), wreck.offset(9, 5, 9))) {
                    if (level.getBlockEntity(pos) instanceof ChestBlockEntity box && fr.piko.stellaria.WreckFeature.LOOT.equals(box.getLootTable())) {
                        chest = true;
                    }
                }
                helper.assertTrue(chest, "coffre de l'epave");
            } catch (RuntimeException | Error e) {
                cleanUp.run();
                throw e;
            }
            helper.succeedWhen(() -> {
                var merchants = level.getEntitiesOfClass(StellarMerchant.class, new AABB(outpost).inflate(4));
                if (helper.getTick() >= 99) {
                    cleanUp.run();
                }
                helper.assertTrue(merchants.size() == 1, "le marchand tient sa halte : " + merchants.size());
                cleanUp.run();
            });
        });
    }

    /** Les chunks du ciel de {@link #wreckAndOutpostPlace}, plateau et bord compris. */
    /**
     * Ticket propre au ciel de {@link #wreckAndOutpostPlace} : le forcage des troncons ne se compte pas, le lever apres coup liberait aussi
     * les troncons que le serveur de tests force pour les tests voisins (leurs entites ne bougent plus, un test peut attendre sans fin).
     */
    private static final TicketType<ChunkPos> SKY_TICKET = TicketType.create("piko_wreck_sky", Comparator.comparingLong(ChunkPos::toLong));

    private static List<ChunkPos> skyChunks(BlockPos center) {
        List<ChunkPos> chunks = new java.util.ArrayList<>();
        for (int cx = (center.getX() - 21) >> 4; cx <= (center.getX() + 21) >> 4; cx++) {
            for (int cz = (center.getZ() - 11) >> 4; cz <= (center.getZ() + 11) >> 4; cz++) {
                chunks.add(new ChunkPos(cx, cz));
            }
        }
        return chunks;
    }

    /** Retire marchands et lapins de la halte, puis remet en air le ciel de {@link #wreckAndOutpostPlace}. */
    private static void clearWreckSky(ServerLevel level, BlockPos center, BlockPos outpost) {
        level.getEntitiesOfClass(StellarMerchant.class, new AABB(outpost).inflate(6)).forEach(StellarMerchant::discard);
        level.getEntitiesOfClass(MoonRabbit.class, new AABB(outpost).inflate(6)).forEach(MoonRabbit::discard);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-21, -3, -11), center.offset(21, 8, 11))) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    /** Sentinelle et baleine volent ; le sanctuaire et son placement sont bien enregistres. */
    @GameTest(template = "empty7")
    public static void newCreaturesAndStructureExist(GameTestHelper helper) {
        var sentinel = helper.spawn(PikoEntities.SENTINEL.get(), new BlockPos(2, 3, 2));
        var whale = helper.spawn(PikoEntities.SKY_WHALE.get(), new BlockPos(4, 3, 4));
        helper.assertTrue(sentinel.isNoGravity() && whale.isNoGravity(), "elles volent");
        helper.assertTrue(sentinel.getMaxHealth() == 30, "sentinelle : 30 PV");
        var registries = helper.getLevel().registryAccess();
        helper.assertTrue(registries.registryOrThrow(Registries.STRUCTURE).containsKey(StellariaStructures.SANCTUARY), "structure");
        helper.assertTrue(registries.registryOrThrow(Registries.STRUCTURE_SET).containsKey(StellariaStructures.SANCTUARY_SET), "placement");
        sentinel.discard();
        whale.discard();
        helper.succeed();
    }

    /** Hors de Stellaria, l'astrolabe ne trouve rien et le dit. */
    @GameTest(template = "empty")
    public static void astrolabeOnlyWorksInStellaria(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack astrolabe = new ItemStack(PikoItems.ASTROLABE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, astrolabe);
        helper.assertFalse(astrolabe.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction(), "refuse hors de Stellaria");
        helper.succeed();
    }
}

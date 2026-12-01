package fr.piko.test;

import static fr.piko.test.BossTestKit.loadChunksAround;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.stellaria.HorizonStoneBlock;
import fr.piko.stellaria.AnchorPylonBlock;
import fr.piko.stellaria.StellariaBiomes;
import fr.piko.stellaria.StellariaStructures;
import fr.piko.stellaria.WellLayout;
import fr.piko.stellaria.WellPiece;
import fr.piko.stellaria.WellStructure;
import fr.piko.stellaria.boss.PikoBossCommand;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le Puits, l'arene du Devoreur d'etoiles : une plateforme de pierre d'horizon de 18 blocs de rayon (l'horizon au milieu, rayon 3),
 * quatre pylones d'ancrage en moulinet, l'autel au sud. Le niveau de test n'a pas Stellaria : on pose le Puits par sa fonction de pose,
 * tres haut au-dessus du test. Chaque test qui le pose a son propre {@code batch} et le retire avant de finir, meme en cas d'echec.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class WellGameTests {
    /** Les chunks a charger autour du centre : le Puits tient dans 19 blocs de chaque cote, soit 2 chunks et une marge. */
    private static final int LOADED_RADIUS = 3;

    private static BlockPos center(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).offset(0, 180, 0);
    }

    /** Tout ce que le Puits peut poser : retire apres le test, pour que les autres ne voient pas ses blocs. */
    private static void clear(ServerLevel level, BlockPos center) {
        BoundingBox box = WellPiece.box(center);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 4, box.minY() - 4, box.minZ() - 4, box.maxX() + 4, box.maxY() + 4, box.maxZ() + 4)) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** Une colonne de bruit d'air, avec un bloc de pierre aux hauteurs {@code stoneAt}. */
    private static NoiseColumn column(int... stoneAt) {
        BlockState[] states = new BlockState[320];
        java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
        for (int y : stoneAt) {
            states[y] = Blocks.STONE.defaultBlockState();
        }
        return new NoiseColumn(0, states);
    }

    private static int erode(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(PikoBlocks.HORIZON_STONE.get()) ? state.getValue(HorizonStoneBlock.ERODE) : -1;
    }

    /**
     * Le Puits pose : de la pierre d'horizon intacte aux anneaux 4 a 18, rongee de l'anneau 0 a 3, de l'air au-dela de l'anneau 18, les
     * quatre pylones eteints, l'autel et le ciel libre au-dessus du centre.
     */
    @GameTest(template = "empty7", batch = "well_layout", timeoutTicks = 100)
    public static void wellLayoutHasPlatformPylonsAndAltar(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            WellLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));

            helper.assertTrue(WellLayout.RADIUS == 18 && WellLayout.HORIZON_RADIUS == 3 && WellLayout.PYLON_HEIGHT == 4
                    && WellLayout.ALTAR_DISTANCE == 17 && WellLayout.MIN_SAFE == 8, "les mesures du Puits");
            helper.assertTrue(WellPiece.REACH == 19 && WellPiece.BELOW == 3 && WellPiece.ABOVE == 5, "la boite du Puits");
            // l'anneau 4 et l'anneau 18 : intacts (le point de l'anneau 4 est (4, 0))
            for (int[] spot : new int[][] {{4, 0}, {10, 0}, {0, -18}, {12, 13}}) {
                BlockPos pos = center.offset(spot[0], 0, spot[1]);
                helper.assertTrue(erode(level, pos) == HorizonStoneBlock.INTACT, "pierre d'horizon intacte en " + spot[0] + ", " + spot[1] + " : " + level.getBlockState(pos));
            }
            for (int[] spot : new int[][] {{0, 0}, {3, 0}, {2, 2}}) {
                BlockPos pos = center.offset(spot[0], 0, spot[1]);
                helper.assertTrue(erode(level, pos) == HorizonStoneBlock.ERODED, "pierre d'horizon rongee en " + spot[0] + ", " + spot[1] + " : " + level.getBlockState(pos));
            }
            helper.assertTrue(level.getBlockState(center.offset(19, 0, 0)).isAir() && level.getBlockState(center.offset(14, 0, 13)).isAir(),
                    "de l'air a l'anneau 19");
            // l'epaisseur : 23 jusqu'a l'anneau 17, des briques astrales dessous
            helper.assertTrue(erode(level, center.offset(17, -1, 0)) == HorizonStoneBlock.INTACT && level.getBlockState(center.offset(18, -1, 0)).isAir(),
                    "l'anneau 17 a Y - 1, pas le 18");
            helper.assertTrue(level.getBlockState(center.offset(13, -2, 0)).is(PikoBlocks.ASTRAL_BRICKS.get()) && level.getBlockState(center.offset(14, -2, 0)).isAir(),
                    "des briques astrales a Y - 2 jusqu'a l'anneau 13");
            helper.assertTrue(level.getBlockState(center.offset(7, -3, 0)).is(PikoBlocks.ASTRAL_BRICKS.get()) && level.getBlockState(center.offset(8, -3, 0)).isAir(),
                    "une lentille de briques a Y - 3 jusqu'a l'anneau 7");
            helper.assertTrue(level.getBlockState(center.below(4)).isAir(), "rien plus bas que la lentille");

            List<BlockPos> pylons = WellLayout.pylons(center);
            helper.assertTrue(pylons.equals(List.of(center.offset(0, 1, -7), center.offset(6, 1, 0), center.offset(-1, 1, 6), center.offset(-7, 1, -1))),
                    "les quatre pylones, N, E, S, O : " + pylons);
            for (BlockPos corner : pylons) {
                List<BlockPos> blocks = WellLayout.pylonBlocks(corner);
                helper.assertTrue(blocks.size() == 16 && blocks.stream().distinct().count() == 16, "un pylone a 16 blocs");
                for (BlockPos block : blocks) {
                    BlockState state = level.getBlockState(block);
                    helper.assertTrue(state.is(PikoBlocks.ANCHOR_PYLON.get()) && !state.getValue(AnchorPylonBlock.LIT), "un bloc de pylone eteint en " + block + " : " + state);
                    helper.assertTrue(block.getY() >= center.getY() + 1 && block.getY() <= center.getY() + 4, "de Y + 1 a Y + 4");
                }
                helper.assertTrue(level.getBlockState(corner.above(4)).isAir(), "rien au-dessus du pylone");
            }
            BlockPos altar = WellLayout.altar(center);
            helper.assertTrue(altar.equals(center.offset(0, 1, 17)), "l'autel est en (0, +1, +17) : " + altar);
            helper.assertTrue(level.getBlockState(altar).is(PikoBlocks.WELL_ALTAR.get()), "l'autel est pose");
            helper.assertTrue(level.getBlockState(altar).getDestroySpeed(level, altar) == -1f, "l'autel est incassable");
            helper.assertTrue(level.getBlockState(pylons.get(0)).getDestroySpeed(level, pylons.get(0)) == -1f, "un pylone est incassable");
            helper.assertTrue(WellLayout.centerFromAltar(altar).equals(center), "on retrouve le centre depuis l'autel");
            for (int dy = 1; dy <= 5; dy++) {
                helper.assertTrue(level.getBlockState(center.above(dy)).isAir(), "l'air au-dessus du centre, a Y + " + dy);
            }
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /** Les pylones tournent comme un moulinet : a 6,52 du milieu du bloc central, a moins de 8 par le coin le plus loin, un quart de tour les enchaine. */
    @GameTest(template = "empty")
    public static void pylonsArePinwheel(GameTestHelper helper) {
        BlockPos center = new BlockPos(100, 24, -40);
        List<BlockPos> pylons = WellLayout.pylons(center);
        double cx = center.getX() + 0.5, cz = center.getZ() + 0.5;
        for (int i = 0; i < 4; i++) {
            BlockPos corner = pylons.get(i);
            double mx = corner.getX() + 1, mz = corner.getZ() + 1;
            double distance = Math.hypot(mx - cx, mz - cz);
            helper.assertTrue(Math.abs(distance - 6.52) < 0.01, "le pylone " + i + " est a " + distance);
            double farthest = 0;
            for (BlockPos block : WellLayout.pylonBlocks(corner)) {
                for (int ox = 0; ox <= 1; ox++) {
                    for (int oz = 0; oz <= 1; oz++) {
                        farthest = Math.max(farthest, Math.hypot(block.getX() + ox - cx, block.getZ() + oz - cz));
                    }
                }
            }
            helper.assertTrue(farthest < 8, "le coin le plus loin du pylone " + i + " est a " + farthest);
            // un quart de tour dans le sens des aiguilles d'une montre autour du milieu du bloc central : (x, z) devient (-z, x)
            BlockPos next = pylons.get((i + 1) % 4);
            double rx = -(mz - cz) + cx, rz = (mx - cx) + cz;
            helper.assertTrue(Math.abs(rx - (next.getX() + 1)) < 1e-9 && Math.abs(rz - (next.getZ() + 1)) < 1e-9, "un quart de tour envoie le pylone " + i + " sur le suivant");
            helper.assertTrue(WellLayout.distanceToPylon(corner, new Vec3(corner.getX() + 1, corner.getY(), corner.getZ() + 1)) == 0, "0 dans l'emprise");
        }
        helper.assertTrue(Math.abs(WellLayout.distanceToPylon(pylons.get(1), new Vec3(center.getX() + 0.5, 25, center.getZ() + 0.5)) - 5.5) < 1e-9,
                "du milieu du bloc central, l'emprise du pylone est a l'est, a 6 - 0,5 = 5,5 blocs");
        helper.assertTrue(Math.abs(WellLayout.flat(center, new Vec3(center.getX() + 3.5, 30, center.getZ() + 4.5)) - 5) < 1e-9, "flat : 3 et 4 donnent 5");
        helper.assertTrue(WellLayout.ring(3, 4) == 5 && WellLayout.ring(0, 0) == 0 && WellLayout.ring(12, 13) == 18 && WellLayout.ring(14, 13) == 19
                && WellLayout.ring(-3, 7) == 8, "ring est la distance arrondie");
        helper.succeed();
    }

    /** Le point de retour reste sur le disque jusqu'a la fin : anneau 8 au plus, loin de l'horizon, hors des pylones, sur de la pierre intacte. */
    @GameTest(template = "empty7", batch = "well_return", timeoutTicks = 100)
    public static void returnPointStaysSafe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            WellLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));
            BlockPos back = WellLayout.returnPoint(center);
            helper.assertTrue(back.equals(center.offset(3, 1, 7)), "le retour est en (+3, +1, +7) : " + back);
            helper.assertTrue(WellLayout.ring(back.getX() - center.getX(), back.getZ() - center.getZ()) <= WellLayout.MIN_SAFE, "anneau 8 au plus : sur dans tous les cas");
            helper.assertTrue(WellLayout.flat(center, Vec3.atBottomCenterOf(back)) > 6, "loin de l'horizon");
            for (BlockPos corner : WellLayout.pylons(center)) {
                helper.assertTrue(WellLayout.distanceToPylon(corner, Vec3.atBottomCenterOf(back)) > 0, "hors de l'emprise d'un pylone");
            }
            helper.assertTrue(erode(level, back.below()) == HorizonStoneBlock.INTACT, "sur de la pierre d'horizon intacte");
            helper.assertTrue(level.getBlockState(back).isAir() && level.getBlockState(back.above()).isAir(), "et de la place pour se tenir");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /** Les anneaux rongent de l'exterieur vers l'interieur, craquent avant, et se remettent ; un bloc casse reste de l'air ; rien ne charge un troncon. */
    @GameTest(template = "empty7", batch = "well_rings", timeoutTicks = 100)
    public static void ringsErodeAndRestore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            WellLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));
            WellLayout.setRings(level, center, 16, 16);
            helper.assertTrue(erode(level, center.offset(17, 0, 0)) == HorizonStoneBlock.ERODED && erode(level, center.offset(0, 0, -18)) == HorizonStoneBlock.ERODED,
                    "les anneaux 17 et 18 sont rongees");
            helper.assertTrue(erode(level, center.offset(0, -1, 17)) == HorizonStoneBlock.ERODED, "aussi dessous");
            helper.assertTrue(erode(level, center.offset(16, 0, 0)) == HorizonStoneBlock.CRACKING && erode(level, center.offset(-16, -1, 0)) == HorizonStoneBlock.CRACKING,
                    "l'anneau 16 craque");
            helper.assertTrue(erode(level, center.offset(10, 0, 0)) == HorizonStoneBlock.INTACT && erode(level, center.offset(15, 0, 0)) == HorizonStoneBlock.INTACT,
                    "l'anneau 10 et l'anneau 15 sont intacts");
            helper.assertTrue(erode(level, center) == HorizonStoneBlock.ERODED && erode(level, center.offset(3, 0, 0)) == HorizonStoneBlock.ERODED, "l'horizon reste ronge");
            BlockState cracking = level.getBlockState(center.offset(16, 0, 0));
            helper.assertTrue(cracking.getLightEmission() == 1 && level.getBlockState(center.offset(10, 0, 0)).getLightEmission() == 3
                    && level.getBlockState(center.offset(17, 0, 0)).getLightEmission() == 0, "lumiere 3, 1 et 0");

            BlockPos broken = center.offset(9, 0, 0);
            level.setBlock(broken, Blocks.AIR.defaultBlockState(), 2);
            WellLayout.setRings(level, center, 18, 0);
            helper.assertTrue(erode(level, center.offset(17, 0, 0)) == HorizonStoneBlock.INTACT && erode(level, center.offset(0, 0, -18)) == HorizonStoneBlock.INTACT
                    && erode(level, center.offset(16, 0, 0)) == HorizonStoneBlock.INTACT, "tout revient intact");
            helper.assertTrue(erode(level, center.offset(0, 0, 0)) == HorizonStoneBlock.ERODED && erode(level, center.offset(2, 0, 2)) == HorizonStoneBlock.ERODED
                    && erode(level, center.offset(4, 0, 0)) == HorizonStoneBlock.INTACT, "sauf l'horizon (rayon 3)");
            helper.assertTrue(level.getBlockState(broken).isAir(), "un bloc casse reste de l'air");
            WellLayout.setRings(level, center, 8, 0);
            helper.assertTrue(erode(level, center.offset(9, 0, 0)) == -1 && erode(level, center.offset(8, 0, 0)) == HorizonStoneBlock.INTACT
                    && erode(level, center.offset(0, 0, 9)) == HorizonStoneBlock.ERODED, "au rayon sur 8, l'anneau 9 est ronge, l'anneau 8 intact ; le bloc casse reste de l'air");
            // la pierre posee n'est pas de la pierre d'horizon : on n'y touche pas
            helper.assertTrue(level.getBlockState(center.offset(13, -2, 0)).is(PikoBlocks.ASTRAL_BRICKS.get()), "les briques ne changent pas");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /** Un centre dans des troncons non charges ne leve rien et ne charge rien. */
    @GameTest(template = "empty7", batch = "well_rings_unloaded", timeoutTicks = 100)
    public static void ringsIgnoreUnloadedChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos far = center(helper).offset(160_000, 0, 160_000);
        helper.assertFalse(level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "le troncon n'est pas charge au depart");
        WellLayout.setRings(level, far, 12, 12);
        WellLayout.lightPylon(level, far, 1, true);
        WellLayout.unlightPylons(level, far);
        helper.assertFalse(level.hasChunk(far.getX() >> 4, far.getZ() >> 4), "et il ne l'est pas non plus apres");
        helper.assertFalse(level.hasChunk((far.getX() >> 4) + 1, (far.getZ() >> 4) + 1), "ni son voisin");
        helper.succeed();
    }

    /** Allumer un pylone n'allume que lui ; tout eteindre les eteint tous. */
    @GameTest(template = "empty7", batch = "well_pylons", timeoutTicks = 100)
    public static void pylonLightsAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            WellLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));
            WellLayout.lightPylon(level, center, 2, true);
            List<BlockPos> pylons = WellLayout.pylons(center);
            for (int i = 0; i < 4; i++) {
                for (BlockPos block : WellLayout.pylonBlocks(pylons.get(i))) {
                    BlockState state = level.getBlockState(block);
                    helper.assertTrue(state.getValue(AnchorPylonBlock.LIT) == (i == 2), "le pylone " + i + " en " + block + " : " + state);
                    helper.assertTrue(state.getLightEmission() == (i == 2 ? 12 : 4), "lumiere 12 allume, 4 eteint");
                }
            }
            WellLayout.lightPylon(level, center, 0, true);
            WellLayout.unlightPylons(level, center);
            for (BlockPos corner : pylons) {
                for (BlockPos block : WellLayout.pylonBlocks(corner)) {
                    helper.assertFalse(level.getBlockState(block).getValue(AnchorPylonBlock.LIT), "tous eteints : " + block);
                }
            }
            helper.assertTrue(level.getBlockState(WellLayout.altar(center)).is(PikoBlocks.WELL_ALTAR.get()), "l'autel reste l'autel");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /** Le Puits ne se pose que si le ciel est libre de Y 5 a Y 70 au centre et en 8 points a 19 blocs : un bloc plein dans cette plage le ferme. */
    @GameTest(template = "empty")
    public static void wellNeedsEmptyColumns(GameTestHelper helper) {
        BlockPos middle = new BlockPos(40, WellStructure.FLOOR_Y, -88);
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> column()).equals(Optional.of(middle)), "tout est libre : le centre est le milieu de la case");
        helper.assertTrue(WellStructure.OPEN_FROM_Y == 5 && WellStructure.OPEN_TO_Y == 70 && WellStructure.FLOOR_Y == 24, "les hauteurs du Puits");
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> x == 40 && z == -88 ? column(30) : column()).isEmpty(), "le centre bouche");
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> x == 59 && z == -88 ? column(30) : column()).isEmpty(),
                "une colonne pleine a 19 blocs a l'est ferme le Puits");
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> x == 40 && z == -107 ? column(5) : column()).isEmpty(), "une colonne pleine a 19 blocs au nord, a Y 5");
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> x == 21 && z == -88 ? column(70) : column()).isEmpty(), "a l'ouest, a Y 70");
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> x == 40 && z == -69 ? column(50) : column()).isEmpty(), "au sud");
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> x == 53 && z == -75 ? column(40) : column()).isEmpty(), "une colonne pleine en diagonale (13, 13)");
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> x == 27 && z == -101 ? column(40) : column()).isEmpty(), "l'autre diagonale (-13, -13)");
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> x == 59 && z == -88 ? column(4, 71) : column()).isPresent(),
                "un bloc juste sous et un juste au-dessus ne le ferment pas");
        helper.assertTrue(WellStructure.pickCenter(40, -88, (x, z) -> x == 66 && z == -88 ? column(30) : column()).isPresent(), "une colonne a 26 blocs ne compte pas");
        helper.succeed();
    }

    /** Le placement lu dans le registre : un ensemble espace de 128 et 48, son sel, et a 10 troncons au moins de tout Abime. */
    @GameTest(template = "empty")
    public static void wellPlacementFromRegistry(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var structure = registries.registryOrThrow(Registries.STRUCTURE).get(StellariaStructures.GRAVITY_WELL);
        helper.assertTrue(structure instanceof WellStructure && structure.type() == StellariaStructures.GRAVITY_WELL_TYPE.get(), "la structure piko:gravity_well : " + structure);
        // les dix biomes de Stellaria, comme les autres arenes (StellariaBiomes.holderSet)
        helper.assertTrue(structure.biomes().size() == StellariaBiomes.ALL.size(), "les dix biomes de Stellaria : " + structure.biomes().size());
        for (var biome : StellariaBiomes.ALL) {
            helper.assertTrue(structure.biomes().stream().anyMatch(holder -> holder.is(biome)), "le Puits accepte " + biome.location());
        }
        helper.assertTrue(structure.step() == net.minecraft.world.level.levelgen.GenerationStep.Decoration.SURFACE_STRUCTURES, "a l'etape de l'Abime");
        var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(StellariaStructures.GRAVITY_WELL_SET);
        helper.assertTrue(set != null && set.structures().size() == 1 && set.structures().get(0).structure().is(StellariaStructures.GRAVITY_WELL),
                "l'ensemble piko:gravity_well ne porte que le Puits");
        helper.assertTrue(set.placement() instanceof RandomSpreadStructurePlacement, "un placement aleatoire espace");
        RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) set.placement();
        helper.assertTrue(spread.spacing() == 128 && spread.separation() == 48 && spread.spreadType() == RandomSpreadType.LINEAR,
                "128 chunks d'espacement, 48 de separation, ecart lineaire");
        JsonObject json = StructurePlacement.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, registries), spread).getOrThrow().getAsJsonObject();
        helper.assertTrue(json.get("salt").getAsInt() == 20261128, "son propre sel : " + json.get("salt"));
        JsonObject zone = json.getAsJsonObject("exclusion_zone");
        helper.assertTrue(zone != null && zone.get("other_set").getAsString().equals("piko:abyss") && zone.get("chunk_count").getAsInt() == 10,
                "exclusion : 10 troncons autour de piko:abyss : " + zone);
        helper.succeed();
    }

    /** La commande pose l'autel sous les pieds (et le Puits autour), dans Stellaria seulement. */
    @GameTest(template = "empty7", batch = "well_command", timeoutTicks = 100)
    public static void commandPlacesWellUnderFeet(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos feet = center(helper).offset(0, 2, 17);
        BlockPos center = WellLayout.centerFromAltar(feet.below());
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            helper.assertFalse(PikoBossCommand.placeWell(level, feet, false), "hors de Stellaria, la commande refuse");
            helper.assertTrue(level.getBlockState(feet.below()).isAir() && level.getBlockState(center.east(10)).isAir(), "et ne pose rien");
            helper.assertTrue(PikoBossCommand.placeWell(level, feet, true), "dans Stellaria, la commande pose le Puits");
            helper.assertTrue(level.getBlockState(feet.below()).is(PikoBlocks.WELL_ALTAR.get()), "l'autel est sous les pieds");
            for (BlockPos corner : WellLayout.pylons(center)) {
                helper.assertTrue(level.getBlockState(corner).is(PikoBlocks.ANCHOR_PYLON.get()), "un pylone autour en " + corner);
            }
            helper.assertTrue(erode(level, center.east(10)) == HorizonStoneBlock.INTACT, "la plateforme est autour");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }
}

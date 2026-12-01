package fr.piko.test;

import static fr.piko.test.BossTestKit.loadChunksAround;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.stellaria.AbyssLayout;
import fr.piko.stellaria.AbyssPiece;
import fr.piko.stellaria.AbyssStructure;
import fr.piko.stellaria.StellariaStructures;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * L'Abime, l'arene du Leviathan : plateformes suspendues dans le vide de Stellaria. Le niveau de test n'a pas Stellaria : on pose
 * l'Abime par sa fonction de pose, tres haut au-dessus du test, et on lit ses blocs. L'Abime complet fait 53 blocs de large :
 * chaque test qui le pose a son propre {@code batch} (les tests d'un lot tournent ensemble, deux Abimes se chevaucheraient) et
 * le retire avant de finir.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class AbyssGameTests {
    /** Les chunks a charger autour de l'autel : l'Abime tient dans 27 blocs de chaque cote, soit 2 chunks et une marge. */
    private static final int LOADED_RADIUS = 3;

    private static BlockPos altar(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).offset(0, 180, 0);
    }

    /** Tout ce que l'Abime peut poser : retire apres le test, pour que les autres ne voient pas ses blocs. */
    private static void clear(ServerLevel level, BlockPos altar) {
        BoundingBox box = AbyssPiece.box(altar);
        for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 4, box.minY() - 4, box.minZ() - 4, box.maxX() + 4, box.maxY() + 4, box.maxZ() + 4)) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static BlockState at(ServerLevel level, BlockPos altar, int dx, int dy, int dz) {
        return level.getBlockState(altar.offset(dx, dy, dz));
    }

    /**
     * L'Abime complet : l'autel du neant sur la plateforme centrale en pierre polie, un socle au centre de chacune des quatre
     * plateformes, des ponts de 2 blocs de large entre elles, le vide partout ailleurs, et au-dessus le rocher renverse d'ou
     * pendent des chaines de 4 a 10 blocs. L'autel et les socles sont incassables, les briques de l'abime non.
     */
    @GameTest(template = "empty", batch = "abyss_layout", timeoutTicks = 100)
    public static void abyssLayoutPlacesAltarAndPedestals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = altar(helper);
        loadChunksAround(level, altar, LOADED_RADIUS);
        try {
            AbyssLayout.place(level, altar, BoundingBox.infinite(), RandomSource.create(7));

            helper.assertTrue(level.getBlockState(altar).is(PikoBlocks.VOID_ALTAR.get()), "l'autel du neant est a sa place");
            helper.assertTrue(level.getBlockState(altar.below()).is(PikoBlocks.POLISHED_ASTRAL_STONE.get()),
                    "la plateforme centrale est en pierre polie sous l'autel : " + level.getBlockState(altar.below()));
            helper.assertTrue(level.getBlockState(altar.east(AbyssLayout.PLATFORM_RADIUS).below()).is(PikoBlocks.ABYSS_BRICKS.get()),
                    "un anneau de briques de l'abime borde la plateforme");
            List<BlockPos> pedestals = AbyssLayout.pedestals(altar);
            helper.assertTrue(pedestals.equals(List.of(altar.north(22), altar.east(22), altar.south(22), altar.west(22))),
                    "les socles sont au nord, a l'est, au sud et a l'ouest : " + pedestals);
            for (BlockPos pedestal : pedestals) {
                helper.assertTrue(level.getBlockState(pedestal).is(PikoBlocks.ABYSS_PEDESTAL.get()), "un socle en " + pedestal);
                helper.assertTrue(level.getBlockState(pedestal.below()).isSolid(), "il repose sur sa plateforme");
            }
            List<BlockPos> centers = AbyssLayout.platformCenters(altar);
            helper.assertTrue(centers.size() == 5 && centers.get(0).equals(altar.below()), "cinq plateformes, la centrale d'abord : " + centers);
            for (int i = 1; i < 5; i++) {
                helper.assertTrue(centers.get(i).equals(pedestals.get(i - 1).below()), "la plateforme " + i + " porte le socle " + i);
            }
            helper.assertTrue(AbyssLayout.returnPoint(altar).equals(altar.south(3)), "le retour d'arene est trois blocs au sud de l'autel");

            // Du vide sous les plateformes, et entre les ponts
            helper.assertTrue(at(level, altar, 0, -6, 0).isAir(), "du vide sous la plateforme centrale");
            helper.assertTrue(at(level, altar, 12, -1, 12).isAir(), "du vide entre deux ponts");
            helper.assertTrue(at(level, altar, 22, -6, 0).isAir(), "du vide sous une plateforme laterale");
            // Un pont de 2 blocs de large, au niveau du sol, qui couvre l'axe et le bloc d'a cote
            for (int[] spot : new int[][] {{15, 0}, {15, 1}, {-15, 0}, {-15, 1}, {0, 15}, {1, 15}, {0, -15}, {1, -15}}) {
                helper.assertTrue(at(level, altar, spot[0], -1, spot[1]).isSolid(), "un bloc de pont en " + spot[0] + ", " + spot[1]);
                helper.assertTrue(at(level, altar, spot[0], -2, spot[1]).isAir(), "un pont mince en " + spot[0] + ", " + spot[1]);
            }
            helper.assertTrue(at(level, altar, 15, -1, 2).isAir() && at(level, altar, 15, -1, -1).isAir(), "le pont de l'est fait 2 blocs de large");
            helper.assertTrue(at(level, altar, 2, -1, 15).isAir() && at(level, altar, -1, -1, 15).isAir(), "le pont du sud fait 2 blocs de large");
            // Les ponts relient les plateformes : de l'une a l'autre, rien ne manque au niveau du sol
            for (int d = AbyssLayout.PLATFORM_RADIUS; d <= AbyssLayout.SIDE_DISTANCE - AbyssLayout.SIDE_RADIUS; d++) {
                helper.assertTrue(at(level, altar, d, -1, 0).isSolid() && at(level, altar, -d, -1, 1).isSolid()
                        && at(level, altar, 1, -1, d).isSolid() && at(level, altar, 0, -1, -d).isSolid(), "le pont est entier a " + d + " blocs");
            }

            // L'autel et les socles sont incassables, les briques de l'abime se cassent
            helper.assertTrue(level.getBlockState(altar).getDestroySpeed(level, altar) == -1f, "l'autel est incassable");
            for (BlockPos pedestal : pedestals) {
                helper.assertTrue(level.getBlockState(pedestal).getDestroySpeed(level, pedestal) == -1f, "un socle est incassable");
            }
            BlockPos ring = altar.east(AbyssLayout.PLATFORM_RADIUS).below();
            helper.assertTrue(level.getBlockState(ring).getDestroySpeed(level, ring) > 0f, "les briques de l'abime se cassent");

            // Le rocher renverse : plat dessous, a 25 blocs au-dessus de l'autel ; les chaines pendent de 4 a 10 blocs
            helper.assertTrue(level.getBlockState(altar.above(AbyssLayout.ROCK_HEIGHT)).isSolid(), "le rocher renverse flotte au-dessus de l'autel");
            helper.assertTrue(level.getBlockState(altar.above(AbyssLayout.ROCK_HEIGHT + 1)).is(PikoBlocks.ASTRAL_STONE.get()), "il est en pierre astrale");
            int chains = 0;
            for (int dx = -AbyssLayout.SIDE_DISTANCE; dx <= AbyssLayout.SIDE_DISTANCE; dx++) {
                for (int dz = -AbyssLayout.SIDE_DISTANCE; dz <= AbyssLayout.SIDE_DISTANCE; dz++) {
                    BlockPos top = altar.offset(dx, AbyssLayout.ROCK_HEIGHT - 1, dz);
                    if (!level.getBlockState(top).is(Blocks.CHAIN)) {
                        continue;
                    }
                    chains++;
                    int length = 0;
                    while (level.getBlockState(top.below(length)).is(Blocks.CHAIN)) {
                        length++;
                    }
                    helper.assertTrue(length >= AbyssLayout.CHAIN_MIN && length <= AbyssLayout.CHAIN_MAX,
                            "une chaine de " + AbyssLayout.CHAIN_MIN + " a " + AbyssLayout.CHAIN_MAX + " blocs, pas " + length);
                    helper.assertTrue(level.getBlockState(top.above()).isSolid(), "elle pend du rocher");
                }
            }
            helper.assertTrue(chains >= 8, "des chaines pendent du rocher : " + chains);
        } finally {
            clear(level, altar);
        }
        helper.succeed();
    }

    /**
     * Posee troncon par troncon comme le fait la generation, par la piece : les memes blocs cles, et rien hors de la boite de
     * la piece (+-27 blocs, de 2 blocs sous l'autel a 33 au-dessus). La piece survit aussi a l'enregistrement.
     */
    @GameTest(template = "empty", batch = "abyss_piece", timeoutTicks = 100)
    public static void abyssPieceBuildsChunkByChunkInsideItsBox(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos altar = altar(helper);
        loadChunksAround(level, altar, LOADED_RADIUS);
        try {
            StructurePieceSerializationContext context = StructurePieceSerializationContext.fromLevel(level);
            AbyssPiece fresh = new AbyssPiece(altar);
            AbyssPiece piece = new AbyssPiece(context, fresh.createTag(context));
            BoundingBox box = piece.getBoundingBox();
            helper.assertTrue(box.equals(AbyssPiece.box(altar)) && box.equals(fresh.getBoundingBox()), "la boite survit a l'enregistrement : " + box);
            helper.assertTrue(box.minX() == altar.getX() - 27 && box.maxX() == altar.getX() + 27 && box.minZ() == altar.getZ() - 27
                    && box.maxZ() == altar.getZ() + 27, "27 blocs de chaque cote : " + box);
            helper.assertTrue(box.minY() == altar.getY() - 2 && box.maxY() == altar.getY() + 33, "de 2 blocs sous l'autel a 33 au-dessus : " + box);
            ChunkPos from = new ChunkPos(box.minX() >> 4, box.minZ() >> 4), to = new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4);
            RandomSource random = RandomSource.create(7);
            int chunks = 0;
            for (int x = from.x; x <= to.x; x++) {
                for (int z = from.z; z <= to.z; z++) {
                    ChunkPos chunk = new ChunkPos(x, z);
                    BoundingBox chunkBox = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
                            chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), random, chunkBox, chunk, altar);
                    chunks++;
                }
            }
            helper.assertTrue(chunks > 9, "l'Abime couvre plus de 9 chunks : " + chunks);

            helper.assertTrue(level.getBlockState(altar).is(PikoBlocks.VOID_ALTAR.get()), "l'autel est pose, d'un chunk a l'autre");
            for (BlockPos pedestal : AbyssLayout.pedestals(altar)) {
                helper.assertTrue(level.getBlockState(pedestal).is(PikoBlocks.ABYSS_PEDESTAL.get()), "un socle en " + pedestal);
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                helper.assertTrue(level.getBlockState(altar.relative(side, 15).below()).isSolid(), "un pont vers " + side);
                helper.assertTrue(level.getBlockState(altar.relative(side, AbyssLayout.SIDE_DISTANCE + 4).below()).isSolid(), "la plateforme vers " + side + " va jusqu'au bord");
            }
            helper.assertTrue(level.getBlockState(altar.above(AbyssLayout.ROCK_HEIGHT)).isSolid(), "le rocher renverse est pose");
            // Rien hors de la boite : on balaie la boite agrandie de 4 blocs, tout bloc qui n'est pas de l'air est dans la boite
            int outside = 0;
            for (BlockPos pos : BlockPos.betweenClosed(box.minX() - 4, box.minY() - 4, box.minZ() - 4, box.maxX() + 4, box.maxY() + 4, box.maxZ() + 4)) {
                if (!box.isInside(pos) && !level.getBlockState(pos).isAir()) {
                    outside++;
                }
            }
            helper.assertTrue(outside == 0, "aucun bloc hors de la boite de la piece : " + outside);
        } finally {
            clear(level, altar);
        }
        helper.succeed();
    }

    /** L'Abime ne se pose que si la colonne du centre est vide de Y 20 a Y 90 : un bloc plein dans cette plage la ferme. */
    @GameTest(template = "empty")
    public static void abyssNeedsEmptyColumn(GameTestHelper helper) {
        helper.assertTrue(AbyssLayout.openColumn(column(), 20, 90), "une colonne toute d'air est ouverte");
        helper.assertTrue(!AbyssLayout.openColumn(column(40), 20, 90), "un bloc de pierre astrale a Y 40 la ferme");
        helper.assertTrue(AbyssLayout.openColumn(column(95), 20, 90), "un bloc a Y 95 est au-dessus de la plage");
        helper.assertTrue(!AbyssLayout.openColumn(column(20), 20, 90) && !AbyssLayout.openColumn(column(90), 20, 90),
                "les deux bornes comptent");
        helper.assertTrue(AbyssLayout.openColumn(column(19, 91), 20, 90), "un bloc juste sous et un juste au-dessus ne la ferment pas");
        helper.succeed();
    }

    /** Le milieu de la case que les tests du choix de l'autel cherchent, et son autel (Y 56) : n'importe quel point ferait l'affaire. */
    private static final int MID_X = 40, MID_Z = -88;
    private static final BlockPos MIDDLE = new BlockPos(MID_X, 56, MID_Z);

    private static Optional<BlockPos> pick(java.util.function.BiPredicate<Integer, Integer> open) {
        return AbyssStructure.pickAltar(MID_X, MID_Z, (x, z) -> open.test(x, z) ? column() : column(40));
    }

    private static Optional<BlockPos> altarAt(int dx, int dz) {
        return Optional.of(new BlockPos(MID_X + dx, 56, MID_Z + dz));
    }

    /**
     * Le choix de l'autel : le milieu de la case d'abord ; si sa colonne est bouchee, la plus proche des colonnes d'une grille de 16
     * blocs dans les 48 blocs autour (la plus a l'ouest, puis la plus au nord, a egalite) dont la colonne est vide de Y 20 a Y 90.
     */
    @GameTest(template = "empty")
    public static void abyssPicksTheOpenColumnNearestTheMiddle(GameTestHelper helper) {
        helper.assertTrue(pick((x, z) -> true).equals(Optional.of(MIDDLE)), "tout est ouvert : le milieu");
        helper.assertTrue(pick((x, z) -> x == MID_X && z == MID_Z).equals(Optional.of(MIDDLE)), "seul le milieu est ouvert : le milieu");
        // le milieu est bouche a Y 40 : la colonne voisine, a 16 blocs a l'est, qui est la seule ouverte
        helper.assertTrue(pick((x, z) -> x == MID_X + 16 && z == MID_Z).equals(altarAt(16, 0)), "le milieu est bouche : la colonne a 16 blocs a l'est");
        // le bord de la grille compte (+-48), pas au-dela
        helper.assertTrue(pick((x, z) -> x == MID_X + 48 && z == MID_Z - 48).equals(altarAt(48, -48)), "le coin de la grille (48, -48)");
        helper.assertTrue(pick((x, z) -> x == MID_X + 64 && z == MID_Z).isEmpty(), "a 64 blocs, c'est trop loin");
        helper.assertTrue(pick((x, z) -> x == MID_X + 20 && z == MID_Z).isEmpty(), "hors de la grille de 16 blocs : on ne la voit pas");
        // la plus proche gagne, de la grille entiere
        helper.assertTrue(pick((x, z) -> (x == MID_X + 16 && z == MID_Z) || (x == MID_X && z == MID_Z + 32)).equals(altarAt(16, 0)),
                "a 16 blocs avant 32");
        helper.assertTrue(pick((x, z) -> (x == MID_X + 32 && z == MID_Z) || (x == MID_X + 16 && z == MID_Z + 16)).equals(altarAt(16, 16)),
                "a 22 blocs avant 32");
        // a egalite, toujours le meme : la plus a l'ouest (x le plus petit), puis la plus au nord
        helper.assertTrue(pick((x, z) -> Math.abs(x - MID_X) + Math.abs(z - MID_Z) == 16).equals(altarAt(-16, 0)), "a egalite, la plus a l'ouest");
        helper.assertTrue(pick((x, z) -> x == MID_X && Math.abs(z - MID_Z) == 16).equals(altarAt(0, -16)), "puis la plus au nord");
        helper.assertTrue(pick((x, z) -> false).isEmpty(), "toutes bouchees : pas d'Abime dans cette case");
        helper.succeed();
    }

    /**
     * Sous chaque plateforme laterale (a 22 blocs de l'autel), la colonne doit etre vide de Y 47 a Y 63, autour du sol a Y 55 : sinon
     * l'Abime serait pris dans une ile. Ce qui est plus haut ou plus bas ne gene pas. Seule la colonne du centre compte, de Y 20 a Y 90.
     */
    @GameTest(template = "empty")
    public static void abyssNeedsOpenFloorUnderItsSidePlatforms(GameTestHelper helper) {
        // un bloc de pierre a la hauteur donnee sous le sud de chaque autel possible : (x, z) avec z - milieu = 16 k + 22, soit 6 modulo 16
        for (int y : new int[] {47, 55, 63}) {
            helper.assertTrue(AbyssStructure.pickAltar(MID_X, MID_Z, (x, z) -> Math.floorMod(z - MID_Z, 16) == 6 ? column(y) : column()).isEmpty(),
                    "une pierre a Y " + y + " sous une plateforme : aucun autel possible");
        }
        for (int y : new int[] {30, 46, 64, 95}) {
            helper.assertTrue(AbyssStructure.pickAltar(MID_X, MID_Z, (x, z) -> Math.floorMod(z - MID_Z, 16) == 6 ? column(y) : column())
                    .equals(Optional.of(MIDDLE)), "une pierre a Y " + y + " sous une plateforme est hors de la bande 47 a 63 : le milieu");
        }
        // chacune des quatre plateformes compte : bouchee seule, elle fait passer l'Abime a une autre colonne
        for (BlockPos side : AbyssLayout.pedestals(MIDDLE)) {
            Optional<BlockPos> picked = AbyssStructure.pickAltar(MID_X, MID_Z,
                    (x, z) -> x == side.getX() && z == side.getZ() ? column(55) : column());
            helper.assertTrue(picked.isPresent() && !picked.get().equals(MIDDLE), "la plateforme de " + side + " bouchee : un autre autel, pas " + picked);
        }
        helper.succeed();
    }

    /** Une colonne de bruit de 0 a 256, d'air, avec de la pierre astrale aux hauteurs donnees. */
    private static NoiseColumn column(int... stoneAt) {
        BlockState[] states = new BlockState[256];
        java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
        for (int y : stoneAt) {
            states[y] = PikoBlocks.ASTRAL_STONE.get().defaultBlockState();
        }
        return new NoiseColumn(0, states);
    }

    /**
     * La structure piko:abyss et son ensemble sont enregistres : memes biomes que le sanctuaire, en surface, sans changer le
     * terrain ni les apparitions, et un placement aleatoire espace de 64 chunks (24 de separation) avec son propre sel.
     */
    @GameTest(template = "empty")
    public static void abyssIsRegistered(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        Structure abyss = registries.registryOrThrow(Registries.STRUCTURE).get(StellariaStructures.ABYSS);
        Structure sanctuary = registries.registryOrThrow(Registries.STRUCTURE).get(StellariaStructures.SANCTUARY);
        helper.assertTrue(abyss instanceof AbyssStructure && abyss.type() == StellariaStructures.ABYSS_TYPE.get(), "la structure piko:abyss : " + abyss);
        helper.assertTrue(abyss.step() == GenerationStep.Decoration.SURFACE_STRUCTURES, "elle se pose avec les structures de surface");
        helper.assertTrue(abyss.terrainAdaptation() == TerrainAdjustment.NONE, "elle ne change pas le terrain");
        helper.assertTrue(abyss.spawnOverrides().isEmpty(), "aucune surcharge d'apparition");
        Set<ResourceKey<Biome>> biomes = abyss.biomes().stream().map(holder -> holder.unwrapKey().orElseThrow()).collect(Collectors.toSet());
        Set<ResourceKey<Biome>> sanctuaryBiomes = sanctuary.biomes().stream().map(holder -> holder.unwrapKey().orElseThrow()).collect(Collectors.toSet());
        helper.assertTrue(biomes.size() == 10 && biomes.equals(sanctuaryBiomes), "les dix biomes du sanctuaire : " + biomes);

        var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(StellariaStructures.ABYSS_SET);
        helper.assertTrue(set != null && set.structures().size() == 1 && set.structures().get(0).structure().is(StellariaStructures.ABYSS),
                "l'ensemble piko:abyss ne porte que l'Abime");
        helper.assertTrue(set.placement() instanceof RandomSpreadStructurePlacement, "un placement aleatoire espace");
        RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) set.placement();
        helper.assertTrue(spread.spacing() == 64 && spread.separation() == 24 && spread.spreadType() == RandomSpreadType.LINEAR,
                "64 chunks d'espacement, 24 de separation, ecart lineaire");
        // Le sel n'a pas d'accesseur public : on le lit dans le JSON du placement
        JsonObject json = StructurePlacement.CODEC.encodeStart(JsonOps.INSTANCE, spread).getOrThrow().getAsJsonObject();
        helper.assertTrue(json.get("salt").getAsInt() == 20261120, "son propre sel : " + json.get("salt"));
        helper.succeed();
    }
}

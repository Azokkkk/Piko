package fr.piko.test;

import static fr.piko.test.BossTestKit.loadChunksAround;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.DialPiece;
import fr.piko.stellaria.DialStructure;
import fr.piko.stellaria.HourMarkBlock;
import fr.piko.stellaria.boss.PikoBossCommand;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Le Cadran, l'arene du Chronarque : un disque de pierre de 20 blocs de rayon cerclee d'or, douze marques d'heure sur le bord, trois
 * socles de sablier, un socle d'invocation. Le niveau de test n'a pas Stellaria : on pose le Cadran par sa fonction de pose, tres haut
 * au-dessus du test. Chaque test qui le pose a son propre {@code batch} et le retire avant de finir.
 */
@GameTestHolder(Piko.MOD_ID)
@PrefixGameTestTemplate(false)
public class DialGameTests {
    /** Les chunks a charger autour du centre : le Cadran tient dans 21 blocs de chaque cote, soit 2 chunks et une marge. */
    private static final int LOADED_RADIUS = 3;

    private static BlockPos center(GameTestHelper helper) {
        return helper.absolutePos(BlockPos.ZERO).offset(0, 180, 0);
    }

    /** Tout ce que le Cadran peut poser : retire apres le test, pour que les autres ne voient pas ses blocs. */
    private static void clear(ServerLevel level, BlockPos center) {
        BoundingBox box = DialPiece.box(center);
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

    /**
     * Le Cadran pose : les 12 marques (eteintes) aux heures, les 3 socles de sablier, le socle du cadran, de l'or au bord (entre deux
     * marques : l'axe est porte la marque de 3 h), de la pierre a 10 blocs, de l'air a 22 blocs et sous le disque.
     */
    @GameTest(template = "empty", batch = "dial_layout", timeoutTicks = 100)
    public static void dialLayoutHasMarksSocketsAndSocle(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            DialLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));

            helper.assertTrue(DialLayout.RADIUS == 20 && DialLayout.SOCKET_DISTANCE == 14 && DialLayout.SOCLE_DISTANCE == 19 && DialLayout.RETURN_OFFSET == 3,
                    "les mesures du Cadran");
            helper.assertTrue(DialLayout.hourMark(center, 0).equals(center.north(20)) && DialLayout.hourMark(center, 3).equals(center.east(20))
                    && DialLayout.hourMark(center, 6).equals(center.south(20)) && DialLayout.hourMark(center, 9).equals(center.west(20)),
                    "0 h au nord, 3 h a l'est, 6 h au sud, 9 h a l'ouest");
            for (int hour = 0; hour < 12; hour++) {
                BlockPos mark = DialLayout.hourMark(center, hour);
                BlockState state = level.getBlockState(mark);
                helper.assertTrue(state.is(PikoBlocks.HOUR_MARK.get()) && !state.getValue(HourMarkBlock.LIT), "la marque de " + hour + " h, eteinte, en " + mark + " : " + state);
                helper.assertTrue(mark.getY() == center.getY() && level.getBlockState(mark.below()).is(PikoBlocks.ASTRAL_BRICKS.get()), "la marque est au niveau du disque");
            }

            List<BlockPos> sockets = DialLayout.sockets(center);
            helper.assertTrue(sockets.equals(List.of(center.offset(12, 1, -7), center.offset(0, 1, 14), center.offset(-12, 1, -7))), "les trois socles de sablier : " + sockets);
            for (BlockPos socket : sockets) {
                helper.assertTrue(level.getBlockState(socket).is(PikoBlocks.HOURGLASS_SOCKET.get()), "un socle de sablier en " + socket);
                helper.assertTrue(level.getBlockState(socket).getDestroySpeed(level, socket) == -1f, "un socle de sablier est incassable");
            }
            BlockPos socle = DialLayout.socle(center);
            helper.assertTrue(socle.equals(center.offset(0, 1, -19)), "le socle est en (0, +1, -19) : " + socle);
            helper.assertTrue(level.getBlockState(socle).is(PikoBlocks.DIAL_SOCLE.get()), "le socle du cadran est pose");
            helper.assertTrue(level.getBlockState(socle).getDestroySpeed(level, socle) == -1f, "le socle du cadran est incassable");
            helper.assertTrue(DialLayout.returnPoint(center).equals(socle.east(3)), "le retour est trois blocs a l'est du socle");
            helper.assertTrue(DialLayout.centerFromSocle(socle).equals(center), "on retrouve le centre depuis le socle");

            helper.assertTrue(level.getBlockState(center.offset(5, 0, -19)).is(Blocks.GOLD_BLOCK), "de l'or au bord, entre deux marques");
            helper.assertTrue(level.getBlockState(center.offset(-5, 0, 19)).is(Blocks.GOLD_BLOCK), "de l'or au bord, de l'autre cote");
            helper.assertTrue(level.getBlockState(center.east(10)).is(PikoBlocks.POLISHED_ASTRAL_STONE.get()), "de la pierre polie a 10 blocs");
            helper.assertTrue(level.getBlockState(center.east(10).below()).is(PikoBlocks.ASTRAL_BRICKS.get()), "des briques astrales dessous");
            helper.assertTrue(level.getBlockState(center.east(22)).isAir() && level.getBlockState(center.east(21)).isAir(), "de l'air hors du disque");
            helper.assertTrue(level.getBlockState(center.below(3)).isAir() && level.getBlockState(center.east(10).below(3)).isAir(), "le disque est mince : du vide dessous");
            helper.assertTrue(level.getBlockState(center).is(PikoBlocks.CELESTIUM_BLOCK.get()), "un bloc de celestium au centre");
            helper.assertTrue(level.getBlockState(center.above()).isAir(), "l'axe est libre au-dessus");
            helper.assertTrue(level.getBlockState(center.east(3)).is(PikoBlocks.CELESTIUM_BLOCK.get()), "l'anneau de celestium a 3 blocs");
            // le rayon de 15 degres : a 10 blocs, (2,59 ; -9,66) arrondi en (3, -10)
            helper.assertTrue(level.getBlockState(center.offset(3, 0, -10)).is(PikoBlocks.CELESTIUM_BLOCK.get()), "un rayon de celestium a 15 degres");
            helper.assertTrue(level.getBlockState(center.offset(3, 0, -19)).is(PikoBlocks.POLISHED_ASTRAL_STONE.get())
                    || level.getBlockState(center.offset(3, 0, -19)).is(Blocks.GOLD_BLOCK), "le rayon s'arrete avant le bord");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /** Les secteurs sont les heures : 0 au nord, 3 a l'est, 6 au sud, 9 a l'ouest ; le changement d'heure se fait a 15 degres. */
    @GameTest(template = "empty")
    public static void dialSectorsFollowTheHours(GameTestHelper helper) {
        BlockPos center = new BlockPos(100, 190, -40);
        helper.assertTrue(DialLayout.sector(center, DialLayout.at(center, 0f, 10)) == 0, "le nord est 0");
        helper.assertTrue(DialLayout.sector(center, DialLayout.at(center, (float) (Math.PI / 2), 10)) == 3, "l'est est 3");
        helper.assertTrue(DialLayout.sector(center, DialLayout.at(center, (float) Math.PI, 10)) == 6, "le sud est 6");
        helper.assertTrue(DialLayout.sector(center, DialLayout.at(center, (float) (3 * Math.PI / 2), 10)) == 9, "l'ouest est 9");
        helper.assertTrue(DialLayout.sector(center, DialLayout.at(center, (float) Math.toRadians(30), 10)) == 1, "30 degres : 1");
        helper.assertTrue(DialLayout.sector(center, DialLayout.at(center, (float) Math.toRadians(14), 10)) == 0, "14 degres : encore 0");
        helper.assertTrue(DialLayout.sector(center, DialLayout.at(center, (float) Math.toRadians(16), 10)) == 1, "16 degres : 1");
        helper.assertTrue(DialLayout.sector(center, DialLayout.at(center, (float) Math.toRadians(350), 10)) == 0, "350 degres : on boucle sur 0");
        helper.assertTrue(DialLayout.sector(center, DialLayout.at(center, (float) Math.toRadians(344), 10)) == 11, "344 degres : 11");
        float east = DialLayout.angleOf(center, new Vec3(center.getX() + 5.5, center.getY() + 1, center.getZ() + 0.5));
        helper.assertTrue(Math.abs(east - Math.PI / 2) < 1e-4, "angleOf donne des radians, 0 au nord, dans le sens des aiguilles : " + east);
        float west = DialLayout.angleOf(center, new Vec3(center.getX() - 4.5, center.getY() + 1, center.getZ() + 0.5));
        helper.assertTrue(west > 0 && Math.abs(west - 3 * Math.PI / 2) < 1e-4, "l'ouest est a 3 pi / 2 : " + west);
        Vec3 spot = DialLayout.at(center, (float) Math.PI, 8);
        helper.assertTrue(Math.abs(spot.x - (center.getX() + 0.5)) < 1e-4 && Math.abs(spot.y - (center.getY() + 1)) < 1e-6 && Math.abs(spot.z - (center.getZ() + 8.5)) < 1e-4,
                "at(pi, 8) est au sud, un bloc plus haut : " + spot);
        helper.succeed();
    }

    /** Le pole des angles est le milieu du bloc central : le milieu de chaque marque est a son heure (a 1 degre pres), et chaque socle de sablier a son angle. */
    @GameTest(template = "empty")
    public static void dialAnglesAreMeasuredFromBlockMiddle(GameTestHelper helper) {
        BlockPos center = new BlockPos(100, 190, -40);
        for (int hour = 0; hour < 12; hour++) {
            BlockPos mark = DialLayout.hourMark(center, hour);
            Vec3 middle = new Vec3(mark.getX() + 0.5, mark.getY() + 1, mark.getZ() + 0.5);
            double expected = Math.toRadians(hour * 30);
            double diff = Math.abs(Math.atan2(Math.sin(DialLayout.angleOf(center, middle) - expected), Math.cos(DialLayout.angleOf(center, middle) - expected)));
            helper.assertTrue(Math.toDegrees(diff) < 1.0, "la marque de " + hour + " h est a " + Math.toDegrees(DialLayout.angleOf(center, middle)) + " degres");
            helper.assertTrue(DialLayout.sector(center, middle) == hour, "le secteur de la marque de " + hour + " h : " + DialLayout.sector(center, middle));
        }
        List<BlockPos> sockets = DialLayout.sockets(center);
        for (int i = 0; i < 3; i++) {
            BlockPos socket = sockets.get(i);
            Vec3 middle = new Vec3(socket.getX() + 0.5, socket.getY(), socket.getZ() + 0.5);
            double expected = Math.toRadians(60 + 120 * i);
            double got = DialLayout.angleOf(center, middle);
            helper.assertTrue(Math.toDegrees(Math.abs(Math.atan2(Math.sin(got - expected), Math.cos(got - expected)))) < 1.0,
                    "le socle " + i + " est a " + Math.toDegrees(got) + " degres");
            helper.assertTrue(DialLayout.sector(center, middle) == 2 + 4 * i, "le secteur du socle " + i);
        }
        Vec3 pole = DialLayout.at(center, 0f, 0);
        helper.assertTrue(Math.abs(pole.x - (center.getX() + 0.5)) < 1e-6 && Math.abs(pole.z - (center.getZ() + 0.5)) < 1e-6, "at(_, 0) est le milieu du bloc central : " + pole);
        helper.succeed();
    }

    /** Le Cadran ne se pose que si le ciel est libre de Y 170 a Y 215 au centre et en 8 points a 21 blocs : un bloc plein dans cette plage le ferme. */
    @GameTest(template = "empty")
    public static void dialNeedsEmptyColumns(GameTestHelper helper) {
        BlockPos middle = new BlockPos(40, DialStructure.DISK_Y, -88);
        helper.assertTrue(DialStructure.pickCenter(40, -88, (x, z) -> column()).equals(Optional.of(middle)), "tout est libre : le centre est le milieu de la case");
        helper.assertTrue(DialStructure.OPEN_FROM_Y == 170 && DialStructure.OPEN_TO_Y == 215 && DialStructure.DISK_Y == 190, "les hauteurs du Cadran");
        helper.assertTrue(DialStructure.pickCenter(40, -88, (x, z) -> x == 40 && z == -88 ? column(200) : column()).isEmpty(), "le centre bouche");
        helper.assertTrue(DialStructure.pickCenter(40, -88, (x, z) -> x == 61 && z == -88 ? column(200) : column()).isEmpty(),
                "une colonne pleine a 21 blocs a l'est ferme le Cadran");
        helper.assertTrue(DialStructure.pickCenter(40, -88, (x, z) -> x == 40 && z == -109 ? column(170) : column()).isEmpty(), "une colonne pleine a 21 blocs au nord, a Y 170");
        helper.assertTrue(DialStructure.pickCenter(40, -88, (x, z) -> x == 55 && z == -73 ? column(215) : column()).isEmpty(), "une colonne pleine en diagonale (15, 15), a Y 215");
        helper.assertTrue(DialStructure.pickCenter(40, -88, (x, z) -> x == 25 && z == -103 ? column(200) : column()).isEmpty(), "l'autre diagonale (-15, -15)");
        helper.assertTrue(DialStructure.pickCenter(40, -88, (x, z) -> x == 61 && z == -88 ? column(169, 216) : column()).isPresent(),
                "un bloc juste sous et un juste au-dessus ne le ferment pas");
        helper.assertTrue(DialStructure.pickCenter(40, -88, (x, z) -> x == 66 && z == -88 ? column(200) : column()).isPresent(), "une colonne a 26 blocs ne compte pas");
        helper.succeed();
    }

    /** Allumer des heures n'allume que celles-la ; tout eteindre les eteint toutes. */
    @GameTest(template = "empty", batch = "dial_marks", timeoutTicks = 100)
    public static void hourMarksLightAndClear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = center(helper);
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            DialLayout.place(level, center, BoundingBox.infinite(), RandomSource.create(7));
            DialLayout.light(level, center, List.of(2, 5), true);
            for (int hour = 0; hour < 12; hour++) {
                BlockState state = level.getBlockState(DialLayout.hourMark(center, hour));
                helper.assertTrue(state.getValue(HourMarkBlock.LIT) == (hour == 2 || hour == 5), "la marque de " + hour + " h : " + state);
            }
            BlockState lit = level.getBlockState(DialLayout.hourMark(center, 2));
            BlockState dark = level.getBlockState(DialLayout.hourMark(center, 3));
            helper.assertTrue(lit.getLightEmission() == 12 && dark.getLightEmission() == 4, "allumee, 12 ; eteinte, 4");
            DialLayout.light(level, center, List.of(2), false);
            helper.assertFalse(level.getBlockState(DialLayout.hourMark(center, 2)).getValue(HourMarkBlock.LIT), "light(false) eteint");
            helper.assertTrue(level.getBlockState(DialLayout.hourMark(center, 5)).getValue(HourMarkBlock.LIT), "et laisse les autres");
            DialLayout.light(level, center, List.of(0, 7, 11), true);
            DialLayout.unlightAll(level, center);
            for (int hour = 0; hour < 12; hour++) {
                helper.assertFalse(level.getBlockState(DialLayout.hourMark(center, hour)).getValue(HourMarkBlock.LIT), "toutes eteintes : " + hour);
            }
            helper.assertTrue(level.getBlockState(DialLayout.hourMark(center, 4)).is(PikoBlocks.HOUR_MARK.get()), "les marques restent des marques");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }

    /** La commande pose le socle sous les pieds (et le Cadran autour), dans Stellaria seulement. */
    @GameTest(template = "empty", batch = "dial_command", timeoutTicks = 100)
    public static void commandPlacesDialUnderFeet(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos feet = center(helper).offset(0, 1, -19);
        BlockPos center = DialLayout.centerFromSocle(feet.below());
        loadChunksAround(level, center, LOADED_RADIUS);
        try {
            helper.assertFalse(PikoBossCommand.placeDial(level, feet, false), "hors de Stellaria, la commande refuse");
            helper.assertTrue(level.getBlockState(feet.below()).isAir() && level.getBlockState(center.east(10)).isAir(), "et ne pose rien");
            helper.assertTrue(PikoBossCommand.placeDial(level, feet, true), "dans Stellaria, la commande pose le Cadran");
            helper.assertTrue(level.getBlockState(feet.below()).is(PikoBlocks.DIAL_SOCLE.get()), "le socle est sous les pieds");
            helper.assertTrue(level.getBlockState(center.east(10)).isSolid() && level.getBlockState(DialLayout.hourMark(center, 3)).is(PikoBlocks.HOUR_MARK.get()),
                    "le disque et les marques sont autour");
        } finally {
            clear(level, center);
        }
        helper.succeed();
    }
}

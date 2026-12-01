package fr.piko.stellaria.boss.archon;

import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.DecorBlock;
import fr.piko.stellaria.SanctuaryRoom;
import fr.piko.stellaria.Stellaria;
import fr.piko.stellaria.TallDecorBlock;
import fr.piko.stellaria.boss.StellariaBoss;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * L'eveil de l'Archonte : la priere des astres, utilisee sur l'une des deux statues de la pretresse de la chambre forte d'un
 * sanctuaire (sur ses briques scellees, face au centre de la chambre), la fait sortir de la pierre. Les regles sont ici, sans le
 * joueur ni l'objet.
 */
public final class ArchonSummon {
    /** Une Archonte vivante a cette distance de la statue (le rayon d'arene des boss) interdit un nouvel eveil. */
    public static final int ALREADY_RANGE = StellariaBoss.ARENA_RANGE;
    /** Son point d'attache : le centre de la chambre forte, 4 blocs devant la statue, dans le sens ou elle regarde. */
    public static final int HOME_DISTANCE = 4;
    /** Et 2 blocs plus haut : au-dessus de la lanterne de l'autel, le centre de la chambre forte est une estrade pleine. */
    public static final int HOME_HEIGHT = 2;
    /** Le sol scelle de la chambre forte, sous les statues, est 3 blocs sous son centre. */
    public static final int FLOOR_DEPTH = HOME_HEIGHT + 1;
    /** Son plafond scelle, 8 blocs au-dessus du sol : 5 au-dessus du centre. */
    public static final int CEILING_HEIGHT = SanctuaryRoom.HEIGHT - FLOOR_DEPTH;
    /** Ses murs scelles (a 6 blocs du centre) se mesurent 2 blocs au-dessus du centre : au-dessus de la porte, haute de 4. */
    public static final int WALL_HEIGHT = 2;

    /** Une statue de deux blocs : sa moitie basse et le cote vers lequel elle regarde. */
    public record Statue(BlockPos lower, Direction facing) {
        public Statue {
            lower = lower.immutable();
        }

        /** Le centre de la chambre forte qu'elle regarde, le point d'attache de l'Archonte : 4 blocs devant elle, 2 plus haut. */
        public BlockPos home() {
            return lower.relative(facing, HOME_DISTANCE).above(HOME_HEIGHT);
        }
    }

    /** Pourquoi la priere ne marche pas. {@link #MACHINE} se tait : une machine n'a personne a qui le dire. */
    public enum Refusal {
        NOT_STELLARIA, NOT_ARENA, ALREADY, MACHINE;

        /** La cle du message, {@code message.piko.boss.<refus>}. */
        public String key() {
            return "message.piko.boss." + name().toLowerCase(Locale.ROOT);
        }
    }

    private ArchonSummon() {}

    /**
     * La statue de la pretresse a laquelle appartient le bloc cliche (l'une ou l'autre moitie), a condition qu'elle soit entiere
     * et qu'elle repose sur des briques scellees de sanctuaire. Une statue fabriquee peut y etre posee (sur le toit de la chambre
     * forte, ou ailleurs sur son sol) : {@link #facesVault} dit si elle regarde bien le centre de la chambre.
     */
    public static Optional<Statue> findStatue(Level level, BlockPos clicked) {
        BlockState state = level.getBlockState(clicked);
        if (!state.is(PikoBlocks.STAR_STATUE.get())) {
            return Optional.empty();
        }
        BlockPos lower = state.getValue(TallDecorBlock.HALF) == DoubleBlockHalf.LOWER ? clicked : clicked.below();
        BlockState bottom = level.getBlockState(lower);
        BlockState top = level.getBlockState(lower.above());
        if (!isHalf(bottom, DoubleBlockHalf.LOWER) || !isHalf(top, DoubleBlockHalf.UPPER)
                || !level.getBlockState(lower.below()).is(PikoBlocks.SEALED_SANCTUARY_BRICKS.get())) {
            return Optional.empty();
        }
        return Optional.of(new Statue(lower, bottom.getValue(DecorBlock.FACING)));
    }

    private static boolean isHalf(BlockState state, DoubleBlockHalf half) {
        return state.is(PikoBlocks.STAR_STATUE.get()) && state.getValue(TallDecorBlock.HALF) == half;
    }

    /** Une machine d'abord, puis la dimension, puis la statue et l'Archonte : le premier refus, ou {@code null} si la priere marche. */
    @Nullable
    public static Refusal check(ServerLevel level, Player player, BlockPos clicked) {
        return check(level, player, clicked, Stellaria.is(level));
    }

    /** Comme {@link #check(ServerLevel, Player, BlockPos)}, {@code inStellaria} disant si le niveau est Stellaria (pour les tests). */
    @Nullable
    public static Refusal check(ServerLevel level, Player player, BlockPos clicked, boolean inStellaria) {
        if (player.isFakePlayer()) {
            return Refusal.MACHINE;
        }
        if (!inStellaria) {
            return Refusal.NOT_STELLARIA;
        }
        return checkArena(level, clicked);
    }

    /**
     * La statue et l'Archonte, sans la dimension : une statue valide qui regarde le centre d'une chambre forte, et aucune Archonte
     * vivante a 48 blocs d'elle.
     */
    @Nullable
    public static Refusal checkArena(ServerLevel level, BlockPos clicked) {
        Optional<Statue> statue = findStatue(level, clicked);
        if (statue.isEmpty() || !facesVault(level, statue.get())) {
            return Refusal.NOT_ARENA;
        }
        AABB range = new AABB(statue.get().lower()).inflate(ALREADY_RANGE);
        return level.getEntitiesOfClass(Archon.class, range, Archon::isAlive).isEmpty() ? null : Refusal.ALREADY;
    }

    /**
     * Le centre que regarde la statue est-il celui d'une chambre forte de sanctuaire ? Un sol scelle 3 blocs dessous, un plafond
     * scelle 5 blocs dessus, un mur scelle a 6 blocs de chaque cote (2 blocs au-dessus du centre, au-dessus de la porte), et la
     * place libre pour l'Archonte. Seul le centre d'une chambre forte a tout cela autour de lui ; ses deux statues le regardent.
     * Une statue posee ailleurs sur des briques scellees (sur le toit, ou ailleurs sur le sol de la chambre) regarde un point en
     * plein air, decale, ou dans un mur : l'Archonte en sortirait, ses recompenses et le retour des joueurs aussi.
     */
    public static boolean facesVault(Level level, Statue statue) {
        BlockPos home = statue.home();
        if (!sealed(level, home.below(FLOOR_DEPTH)) || !sealed(level, home.above(CEILING_HEIGHT))) {
            return false;
        }
        BlockPos walls = home.above(WALL_HEIGHT);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!sealed(level, walls.relative(side, Archon.ARENA_RADIUS))) {
                return false;
            }
        }
        return level.noCollision(PikoEntities.ARCHON.get().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(home)));
    }

    private static boolean sealed(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(PikoBlocks.SEALED_SANCTUARY_BRICKS.get());
    }

    /**
     * Retire les deux moities de la statue (sans rien laisser tomber) et fait sortir l'Archonte de la pierre, au centre de la
     * moitie basse, chez elle au centre de la chambre forte. Ses PV suivent les joueurs a 48 blocs. Elle garde sa statue, qu'elle
     * remet en partant. Le niveau peut refuser de l'accueillir (un autre mod) : la statue revient alors et l'Archonte rendue est retiree.
     */
    public static Archon awaken(ServerLevel level, Statue statue) {
        // creee avant de toucher aux blocs : une creation qui echoue ne doit pas faire perdre la statue
        Archon archon = Objects.requireNonNull(PikoEntities.ARCHON.get().create(level), "Archonte");
        BlockPos lower = statue.lower();
        // la moitie haute part sans prevenir sa voisine : sinon la moitie basse, privee de sa partenaire, se casse d'elle-meme
        // (la mise a jour de forme oublie UPDATE_SUPPRESS_DROPS) et laisse tomber une statue
        level.setBlock(lower.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.setBlock(lower, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        archon.moveTo(lower.getX() + 0.5, lower.getY(), lower.getZ() + 0.5, statue.facing().toYRot(), 0);
        // au-dessus de la lanterne de l'autel : le centre de la chambre forte est une estrade pleine
        archon.setHome(statue.home());
        archon.setStatue(statue);
        if (!level.addFreshEntity(archon)) {
            archon.discard();
            return archon;
        }
        archon.onSummoned(archon.countPlayersNearby());
        // les clients qui la voient jouent son eveil : la pierre se fissure, le halo s'allume
        level.broadcastEntityEvent(archon, Archon.EVENT_AWAKEN);
        archon.playSound(PikoSounds.ARCHON_AWAKEN.get(), 1.5f, 1f);
        return archon;
    }
}

package fr.piko.stellaria.boss.chronarch;

import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.DialLayout;
import fr.piko.stellaria.Stellaria;
import fr.piko.stellaria.boss.StellariaBoss;
import fr.piko.stellaria.boss.SummonChunks;
import java.util.Locale;
import java.util.Objects;
import java.util.function.LongPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * L'appel du Chronarque : le remontoir des astres, utilise sur le socle du Cadran des astres, le fait descendre au centre du disque. Les
 * regles sont ici, sans le joueur ni l'objet.
 */
public final class DialSummon {
    /** Un Chronarque vivant a cette distance du socle (le rayon d'arene des boss) interdit un nouvel appel. */
    public static final int ALREADY_RANGE = StellariaBoss.ARENA_RANGE;

    /**
     * Pourquoi le remontoir ne marche pas. {@link #MACHINE} se tait : une machine n'a personne a qui le dire. {@link #LOADING} : les entites
     * des chunks autour du socle ne sont pas toutes chargees (un Chronarque deja la ne se verrait pas) ; le remontoir reste, le joueur
     * reessaie dans un instant.
     */
    public enum Refusal {
        MACHINE, NOT_STELLARIA, NOT_ARENA, ALREADY, LOADING;

        /** La cle du message, {@code message.piko.boss.chronarch.<refus>}. */
        public String key() {
            return "message.piko.boss.chronarch." + name().toLowerCase(Locale.ROOT);
        }
    }

    private DialSummon() {}

    /**
     * Le bloc clique est-il le socle d'un Cadran ? Le socle lui-meme, un bloc solide dessous (le disque) et un socle de sablier a chacun des
     * trois emplacements de {@link DialLayout#sockets} : seul un Cadran a tout cela autour de son socle.
     */
    public static boolean checkArena(Level level, BlockPos socle) {
        if (!level.getBlockState(socle).is(PikoBlocks.DIAL_SOCLE.get()) || !level.getBlockState(socle.below()).isSolid()) {
            return false;
        }
        for (BlockPos socket : DialLayout.sockets(DialLayout.centerFromSocle(socle))) {
            if (!level.getBlockState(socket).is(PikoBlocks.HOURGLASS_SOCKET.get())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Une machine d'abord, puis la dimension, puis le socle, le Chronarque deja la, et enfin le chargement des entites : le premier refus,
     * ou {@code null} si le remontoir marche.
     */
    @Nullable
    public static Refusal check(ServerLevel level, Player player, BlockPos clicked) {
        return check(level, player, clicked, Stellaria.is(level));
    }

    /** Comme {@link #check(ServerLevel, Player, BlockPos)}, {@code inStellaria} disant si le niveau est Stellaria (pour les tests). */
    @Nullable
    public static Refusal check(ServerLevel level, Player player, BlockPos clicked, boolean inStellaria) {
        return check(level, player, clicked, inStellaria, level::areEntitiesLoaded);
    }

    /**
     * Comme {@link #check(ServerLevel, Player, BlockPos, boolean)}, {@code entitiesLoaded} disant si les entites d'un chunk (sa position en
     * long, {@link ChunkPos#asLong}) sont chargees : le niveau ne charge les entites d'un chunk qu'apres le chunk, et
     * {@code getEntitiesOfClass} ne voit pas ce qui n'est pas charge (pour les tests).
     */
    @Nullable
    public static Refusal check(ServerLevel level, Player player, BlockPos clicked, boolean inStellaria, LongPredicate entitiesLoaded) {
        if (player.isFakePlayer()) {
            return Refusal.MACHINE;
        }
        if (!inStellaria) {
            return Refusal.NOT_STELLARIA;
        }
        if (!checkArena(level, clicked)) {
            return Refusal.NOT_ARENA;
        }
        AABB range = new AABB(clicked).inflate(ALREADY_RANGE);
        if (!level.getEntitiesOfClass(Chronarch.class, range, Chronarch::isAlive).isEmpty()) {
            return Refusal.ALREADY;
        }
        // un Chronarque vu est une certitude (ALREADY plus haut) ; sans lui, rien ne dit qu'il n'y en a pas un qui n'est pas encore charge
        return SummonChunks.entitiesLoadedAround(clicked, ALREADY_RANGE, entitiesLoaded) ? null : Refusal.LOADING;
    }

    /**
     * Fait descendre le Chronarque au centre du Cadran (celui du socle clique), au niveau ou l'on se tient : chez lui. Ses PV suivent les
     * joueurs a 48 blocs ; les marques repartent eteintes, il annonce son eveil aux clients et une cloche sonne sur tout le Cadran. Le niveau
     * peut refuser de l'accueillir (un autre mod) : le Chronarque rendu est alors retire.
     */
    public static Chronarch summon(ServerLevel level, BlockPos socle) {
        Chronarch chronarch = Objects.requireNonNull(PikoEntities.CHRONARCH.get().create(level), "Chronarque");
        BlockPos center = DialLayout.centerFromSocle(socle);
        BlockPos home = center.above();
        Vec3 from = Vec3.atBottomCenterOf(home);
        // il regarde le socle, au nord, d'ou vient qui l'appelle
        chronarch.moveTo(from.x, from.y, from.z, 180, 0);
        chronarch.setYBodyRot(180);
        chronarch.setYHeadRot(180);
        // avant d'entrer dans le niveau : sans point d'attache, il prendrait celui de son entree (le meme ici, mais le plan ne le suppose pas)
        chronarch.setHome(home);
        if (!level.addFreshEntity(chronarch)) {
            chronarch.discard();
            return chronarch;
        }
        chronarch.onSummoned(chronarch.countPlayersNearby());
        DialLayout.unlightAll(level, center);
        chronarch.gesture(Chronarch.EVENT_AWAKEN);
        chronarch.playSound(PikoSounds.CHRONARCH_BELL.get(), Chronarch.LOUD, 0.8f);
        return chronarch;
    }
}

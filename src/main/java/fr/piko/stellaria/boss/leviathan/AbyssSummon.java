package fr.piko.stellaria.boss.leviathan;

import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.AbyssLayout;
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
 * L'appel du Leviathan : l'appat du neant, utilise sur l'autel du neant d'un Abime, le fait monter du vide sous la plateforme.
 * Les regles sont ici, sans le joueur ni l'objet.
 */
public final class AbyssSummon {
    /** Un Leviathan vivant a cette distance de l'autel (le rayon d'arene des boss) interdit un nouvel appel. */
    public static final int ALREADY_RANGE = StellariaBoss.ARENA_RANGE;
    /** Il surgit 20 blocs sous l'autel : sous la plateforme, dans le vide. */
    public static final int RISE_DEPTH = 20;
    /** Son rugissement s'entend de toute l'arene (le volume ne fait qu'en etendre la portee). */
    private static final float ROAR_VOLUME = 4;

    /**
     * Pourquoi l'appat ne marche pas. {@link #MACHINE} se tait : une machine n'a personne a qui le dire. {@link #LOADING} : les
     * entites des chunks autour de l'autel ne sont pas toutes chargees (un Leviathan deja la ne se verrait pas) ; l'appat reste, le
     * joueur reessaie dans un instant.
     */
    public enum Refusal {
        MACHINE, NOT_STELLARIA, NOT_ARENA, ALREADY, LOADING;

        /** La cle du message, {@code message.piko.boss.leviathan.<refus>}. */
        public String key() {
            return "message.piko.boss.leviathan." + name().toLowerCase(Locale.ROOT);
        }
    }

    private AbyssSummon() {}

    /**
     * Le bloc cliche est-il l'autel du neant d'un Abime ? L'autel lui-meme, un bloc solide dessous (le sol de la plateforme) et
     * un socle a chacune des quatre places de {@link AbyssLayout#pedestals} : seul un Abime a tout cela autour de son autel.
     */
    public static boolean checkArena(Level level, BlockPos altar) {
        if (!level.getBlockState(altar).is(PikoBlocks.VOID_ALTAR.get()) || !level.getBlockState(altar.below()).isSolid()) {
            return false;
        }
        for (BlockPos pedestal : AbyssLayout.pedestals(altar)) {
            if (!level.getBlockState(pedestal).is(PikoBlocks.ABYSS_PEDESTAL.get())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Une machine d'abord, puis la dimension, puis l'autel, le Leviathan deja la, et enfin le chargement des entites : le premier
     * refus, ou {@code null} si l'appat marche.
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
     * Comme {@link #check(ServerLevel, Player, BlockPos, boolean)}, {@code entitiesLoaded} disant si les entites d'un chunk (sa
     * position en long, {@link ChunkPos#asLong}) sont chargees : le niveau ne charge les entites d'un chunk qu'apres le chunk, sur un
     * autre fil, et {@code getEntitiesOfClass} ne voit pas ce qui n'est pas charge (pour les tests).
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
        if (!level.getEntitiesOfClass(VoidLeviathan.class, range, VoidLeviathan::isAlive).isEmpty()) {
            return Refusal.ALREADY;
        }
        // un Leviathan vu est une certitude (ALREADY plus haut) ; sans lui, rien ne dit qu'il n'y en a pas un qui n'est pas encore charge
        return SummonChunks.entitiesLoadedAround(clicked, ALREADY_RANGE, entitiesLoaded) ? null : Refusal.LOADING;
    }

    /**
     * Fait surgir le Leviathan 20 blocs sous l'autel, dans son axe, la tete vers le haut : chez lui 8 blocs au-dessus de l'autel, il
     * monte vers sa ronde. Ses PV suivent les joueurs a 48 blocs, et son rugissement s'entend de toute l'arene. Le niveau peut
     * refuser de l'accueillir (un autre mod) : le Leviathan rendu est alors retire.
     */
    public static VoidLeviathan summon(ServerLevel level, BlockPos altar) {
        VoidLeviathan leviathan = Objects.requireNonNull(PikoEntities.VOID_LEVIATHAN.get().create(level), "Leviathan");
        Vec3 from = Vec3.atBottomCenterOf(altar.below(RISE_DEPTH));
        leviathan.moveTo(from.x, from.y, from.z, 0, -LeviathanMoves.MAX_PITCH);
        // avant d'entrer dans le niveau : sans point d'attache, il prendrait celui de son entree, 20 blocs plus bas
        leviathan.setHome(altar.above(VoidLeviathan.HOME_HEIGHT));
        if (!level.addFreshEntity(leviathan)) {
            leviathan.discard();
            return leviathan;
        }
        leviathan.onSummoned(leviathan.countPlayersNearby());
        leviathan.playSound(PikoSounds.LEVIATHAN_ROAR.get(), ROAR_VOLUME, 1f);
        return leviathan;
    }
}

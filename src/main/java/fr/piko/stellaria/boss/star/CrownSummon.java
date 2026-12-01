package fr.piko.stellaria.boss.star;

import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.CrownLayout;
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
 * L'appel de l'Etoile mourante : la cle des astres, utilisee sur le socle de la Couronne celeste, la fait naitre au-dessus du centre.
 * Les regles sont ici, sans le joueur ni l'objet.
 */
public final class CrownSummon {
    /** Une Etoile vivante a cette distance du socle (le rayon d'arene des boss) interdit un nouvel appel. */
    public static final int ALREADY_RANGE = StellariaBoss.ARENA_RANGE;
    /** Son eclat s'entend de toute l'arene (le volume ne fait qu'en etendre la portee). */
    private static final float IGNITE_VOLUME = 4;

    /**
     * Pourquoi la cle ne marche pas. {@link #MACHINE} se tait : une machine n'a personne a qui le dire. {@link #LOADING} : les entites
     * des chunks autour du socle ne sont pas toutes chargees (une Etoile deja la ne se verrait pas) ; la cle reste, le joueur reessaie
     * dans un instant.
     */
    public enum Refusal {
        MACHINE, NOT_STELLARIA, NOT_ARENA, ALREADY, LOADING;

        /** La cle du message, {@code message.piko.boss.dying_star.<refus>}. */
        public String key() {
            return "message.piko.boss.dying_star." + name().toLowerCase(Locale.ROOT);
        }
    }

    private CrownSummon() {}

    /**
     * Le bloc clique est-il le socle d'une Couronne ? Le socle lui-meme, un bloc solide dessous (l'anneau) et un pilier au pied de
     * chacun des quatre emplacements de {@link CrownLayout#pillars} : seule une Couronne a tout cela autour de son socle.
     */
    public static boolean checkArena(Level level, BlockPos socle) {
        if (!level.getBlockState(socle).is(PikoBlocks.CROWN_SOCLE.get()) || !level.getBlockState(socle.below()).isSolid()) {
            return false;
        }
        for (BlockPos foot : CrownLayout.pillars(CrownLayout.centerFromSocle(socle))) {
            if (!level.getBlockState(foot).is(PikoBlocks.CROWN_PILLAR.get())) {
                return false;
            }
        }
        return true;
    }

    /**
     * Une machine d'abord, puis la dimension, puis le socle, l'Etoile deja la, et enfin le chargement des entites : le premier refus,
     * ou {@code null} si la cle marche.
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
     * position en long, {@link ChunkPos#asLong}) sont chargees : le niveau ne charge les entites d'un chunk qu'apres le chunk, et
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
        if (!level.getEntitiesOfClass(DyingStar.class, range, DyingStar::isAlive).isEmpty()) {
            return Refusal.ALREADY;
        }
        // une Etoile vue est une certitude (ALREADY plus haut) ; sans elle, rien ne dit qu'il n'y en a pas une qui n'est pas encore chargee
        return SummonChunks.entitiesLoadedAround(clicked, ALREADY_RANGE, entitiesLoaded) ? null : Refusal.LOADING;
    }

    /**
     * Fait naitre l'Etoile 4 blocs au-dessus du centre de la Couronne (celui du socle cliquee), chez elle. Ses PV suivent les joueurs a
     * 48 blocs, et son eclat s'entend de toute l'arene. Le niveau peut refuser de l'accueillir (un autre mod) : l'Etoile rendue est
     * alors retiree.
     */
    public static DyingStar summon(ServerLevel level, BlockPos socle) {
        DyingStar star = Objects.requireNonNull(PikoEntities.DYING_STAR.get().create(level), "Etoile");
        BlockPos home = CrownLayout.centerFromSocle(socle).above(DyingStar.HOME_HEIGHT);
        Vec3 from = Vec3.atBottomCenterOf(home);
        star.moveTo(from.x, from.y, from.z, 0, 0);
        // avant d'entrer dans le niveau : sans point d'attache, elle prendrait celui de son entree (le meme ici, mais le plan ne le suppose pas)
        star.setHome(home);
        if (!level.addFreshEntity(star)) {
            star.discard();
            return star;
        }
        star.onSummoned(star.countPlayersNearby());
        star.playSound(PikoSounds.STAR_IGNITE.get(), IGNITE_VOLUME, 1f);
        return star;
    }
}

package fr.piko.stellaria.boss.devourer;

import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.Stellaria;
import fr.piko.stellaria.WellLayout;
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
 * L'appel du Devoreur d'etoiles : l'etoile captive, posee sur l'autel du Puits, le fait sortir du vide au centre, au-dessus de l'horizon. Les
 * regles sont ici, sans le joueur ni l'objet.
 */
public final class WellSummon {
    /** Un Devoreur vivant a cette distance de l'autel (le rayon d'arene des boss) interdit un nouvel appel. */
    public static final int ALREADY_RANGE = StellariaBoss.ARENA_RANGE;

    /**
     * Pourquoi l'etoile captive ne marche pas. {@link #MACHINE} se tait : une machine n'a personne a qui le dire. {@link #LOADING} : les
     * entites des chunks autour de l'autel ne sont pas toutes chargees (un Devoreur deja la ne se verrait pas) ; l'etoile reste, le joueur
     * reessaie dans un instant.
     */
    public enum Refusal {
        MACHINE, NOT_STELLARIA, NOT_ARENA, ALREADY, LOADING;

        /** La cle du message, {@code message.piko.boss.star_devourer.<refus>}. */
        public String key() {
            return "message.piko.boss.star_devourer." + name().toLowerCase(Locale.ROOT);
        }
    }

    private WellSummon() {}

    /**
     * Le bloc clique est-il l'autel d'un Puits ? L'autel lui-meme, un bloc solide dessous (la plateforme) et les quatre pylones d'ancrage
     * complets de {@link WellLayout#pylons} : seul un Puits a tout cela autour de son autel.
     */
    public static boolean checkArena(Level level, BlockPos altar) {
        if (!level.getBlockState(altar).is(PikoBlocks.WELL_ALTAR.get()) || !level.getBlockState(altar.below()).isSolid()) {
            return false;
        }
        for (BlockPos corner : WellLayout.pylons(WellLayout.centerFromAltar(altar))) {
            for (BlockPos block : WellLayout.pylonBlocks(corner)) {
                if (!level.getBlockState(block).is(PikoBlocks.ANCHOR_PYLON.get())) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Une machine d'abord, puis la dimension, puis l'autel, le Devoreur deja la, et enfin le chargement des entites : le premier refus, ou
     * {@code null} si l'etoile marche.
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
        if (!level.getEntitiesOfClass(StarDevourer.class, range, StarDevourer::isAlive).isEmpty()) {
            return Refusal.ALREADY;
        }
        // un Devoreur vu est une certitude (ALREADY plus haut) ; sans lui, rien ne dit qu'il n'y en a pas un qui n'est pas encore charge
        return SummonChunks.entitiesLoadedAround(clicked, ALREADY_RANGE, entitiesLoaded) ? null : Refusal.LOADING;
    }

    /**
     * Fait sortir le Devoreur au centre du Puits (celui de l'autel clique), {@link StarDevourer#HOVER} blocs au-dessus du niveau ou l'on se
     * tient : chez lui. Ses PV suivent les joueurs a 48 blocs ; les pylones repartent eteints, et il annonce son eveil aux clients (la montee
     * du vide est dans l'animation). Le niveau peut refuser de l'accueillir (un autre mod) : le Devoreur rendu est alors retire.
     */
    public static StarDevourer summon(ServerLevel level, BlockPos altar) {
        StarDevourer devourer = Objects.requireNonNull(PikoEntities.STAR_DEVOURER.get().create(level), "Devoreur d'etoiles");
        BlockPos center = WellLayout.centerFromAltar(altar);
        BlockPos home = center.above(StarDevourer.HOVER + 1);
        Vec3 at = Vec3.atBottomCenterOf(home);
        // il regarde l'autel, au sud, d'ou vient qui l'appelle
        devourer.moveTo(at.x, at.y, at.z, 0, 0);
        devourer.setYBodyRot(0);
        devourer.setYHeadRot(0);
        // avant d'entrer dans le niveau : sans point d'attache, il prendrait celui de son entree (le meme ici, mais le plan ne le suppose pas)
        devourer.setHome(home);
        if (!level.addFreshEntity(devourer)) {
            devourer.discard();
            return devourer;
        }
        devourer.onSummoned(devourer.countPlayersNearby());
        WellLayout.unlightPylons(level, center);
        devourer.gesture(StarDevourer.EVENT_EMERGE);
        return devourer;
    }
}

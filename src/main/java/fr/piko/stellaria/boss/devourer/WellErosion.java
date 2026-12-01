package fr.piko.stellaria.boss.devourer;

import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.WellLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * L'horizon et le bord ronge du Puits, un par Devoreur, tout entiers lus sur son horloge de combat ({@link StarDevourer#clock}, sauvee).
 * <p>
 * Le bord : toutes les {@link #EVERY} ticks de combat, le rayon sur perd un anneau, de {@link #START_SAFE} a {@link #MIN_SAFE}
 * ({@link #safeAt}), et l'anneau qui va etre ronge craque {@link #WARNING} ticks avant ({@link #crackingAt}). Ce ne sont que des etats de
 * la pierre d'horizon ({@link WellLayout#setRings}, ou le niveau est charge) : rien ne se casse. Ils sont reecrits quand le rayon sur ou
 * l'anneau qui craque changent, et au premier tick de combat apres un chargement ou un repos : rien d'eux n'est sauve, l'horloge suffit. Le
 * repos et la mort remettent tout intact, sauf l'horizon ({@link #restore}).
 * <p>
 * Les frappes, sur la liste des cibles (jamais une recherche dans le niveau) : une cible dont la colonne ({@link #ringAt}) est dans
 * l'horizon, au-dessus du disque, prend {@link #HORIZON_SHARE} de ses PV max ; sinon, une cible dont la colonne est au-dela du rayon sur
 * prend {@link #EDGE_SHARE} : au sol, en l'air ou loin du Puits, on ne fuit pas le bord en volant. La zone se lit sur l'anneau de la
 * colonne, pas sur la distance exacte au centre : ce qu'on voit ronge est ce qui frappe, meme aux diagonales. L'une ou l'autre, une fois par
 * {@link #STRIKE_EVERY} ticks et par joueur, la premiere des l'entree dans la zone. Rien pendant l'eveil ; l'epuisement ne les arrete pas.
 */
public final class WellErosion {
    /** Le rayon sur perd un anneau toutes les 800 ticks de combat ; l'anneau craque 60 ticks avant. */
    public static final int EVERY = 800;
    public static final int WARNING = 60;
    /** Du rayon du Puits a son dernier rayon sur, ou se trouve le point de retour. */
    public static final int START_SAFE = WellLayout.RADIUS;
    public static final int MIN_SAFE = WellLayout.MIN_SAFE;
    /** L'horizon 40 % d'astre, le bord 10 % d'astre, au plus une frappe par 20 ticks et par joueur. */
    public static final float HORIZON_SHARE = 0.40f;
    public static final float EDGE_SHARE = 0.10f;
    public static final int STRIKE_EVERY = 20;
    /** Le craquement s'entend sur tout le Puits (le volume n'en etend que la portee). */
    private static final float ERODE_VOLUME = 2f;

    /** L'heure de jeu ou chaque joueur peut de nouveau etre frappe. Pas sauve. */
    private final Map<UUID, Long> nextStrike = new HashMap<>();
    /** Les anneaux ecrits ({@code written}), et l'etat ecrit : rien d'ecrit depuis l'entree dans le niveau ou depuis le repos. Pas sauve. */
    private boolean written;
    private int writtenSafe;
    private int writtenCracking;

    WellErosion() {}

    /** L'anneau de la colonne de {@code pos} : celui du bloc sous ses pieds, qu'il y ait un bloc ou non. */
    public static int ringAt(BlockPos center, Vec3 pos) {
        return WellLayout.ring(Mth.floor(pos.x) - center.getX(), Mth.floor(pos.z) - center.getZ());
    }

    /** Le rayon sur apres {@code clock} ticks de combat : 18, un anneau de moins toutes les 1 200 ticks, 8 au moins. */
    public static int safeAt(int clock) {
        return Math.max(MIN_SAFE, START_SAFE - clock / EVERY);
    }

    /** L'anneau qui craque apres {@code clock} ticks de combat : le rayon sur, dans les 60 derniers ticks avant qu'il soit ronge ; sinon 0. */
    public static int crackingAt(int clock) {
        int safe = safeAt(clock);
        return clock % EVERY >= EVERY - WARNING && safe > MIN_SAFE ? safe : 0;
    }

    /** Dans l'horizon : une colonne d'anneau 3 ou moins, au-dessus du disque (pas dessous, ou l'on serait tombe). */
    public static boolean inHorizon(BlockPos center, Vec3 pos) {
        return ringAt(center, pos) <= WellLayout.HORIZON_RADIUS && pos.y > center.getY();
    }

    /** Au-dela du bord : une colonne d'anneau plus grand que le rayon sur {@code safe}, a toute hauteur. */
    public static boolean beyond(BlockPos center, Vec3 pos, int safe) {
        return ringAt(center, pos) > safe;
    }

    /**
     * Un tick de combat, eveil compris. Les anneaux montrent l'horloge de la fin de ce tick ({@code clock() + 1}, le tick en cours compte) :
     * vu du dehors, entre deux ticks, ils suivent toujours {@link StarDevourer#clock()}, et un anneau frappe des le tick ou il est ronge.
     * Le craquement s'entend quand un anneau se met a craquer. Puis, apres l'eveil, les frappes.
     */
    void tick(ServerLevel level, StarDevourer devourer, List<ServerPlayer> targets) {
        BlockPos center = devourer.center();
        int ticks = devourer.clock() + 1;
        int safe = safeAt(ticks);
        int cracking = crackingAt(ticks);
        if (!written || safe != writtenSafe || cracking != writtenCracking) {
            if (written && cracking != 0 && cracking != writtenCracking) {
                level.playSound(null, center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5, PikoSounds.STAR_DEVOURER_ERODE.get(),
                        SoundSource.HOSTILE, ERODE_VOLUME, 1f);
            }
            WellLayout.setRings(level, center, safe, cracking);
            written = true;
            writtenSafe = safe;
            writtenCracking = cracking;
        }
        if (!devourer.awakening()) {
            strike(level, devourer, targets, center, safe);
        }
    }

    /**
     * Chaque cible qui se bat encore (la liste a jusqu'a 20 ticks), si son delai est passe : l'horizon d'abord, sinon le bord. Le delai part
     * de chaque essai, qu'il porte ou non (un joueur qui vient d'arriver est encore invulnerable) : au plus une frappe par 20 ticks.
     */
    private void strike(ServerLevel level, StarDevourer devourer, List<ServerPlayer> targets, BlockPos center, int safe) {
        long now = level.getGameTime();
        nextStrike.values().removeIf(next -> next <= now);
        for (ServerPlayer player : targets) {
            if (!devourer.fights(player) || nextStrike.containsKey(player.getUUID())) {
                continue;
            }
            Vec3 pos = player.position();
            if (inHorizon(center, pos)) {
                devourer.strike(player, StarDevourer.Strike.HORIZON, HORIZON_SHARE);
            } else if (beyond(center, pos, safe)) {
                devourer.strike(player, StarDevourer.Strike.EDGE, EDGE_SHARE);
            } else {
                continue;
            }
            nextStrike.put(player.getUUID(), now + STRIKE_EVERY);
        }
    }

    /**
     * Au repos et a la mort : tout redevient intact, sauf l'horizon (la ou le niveau est charge), et les delais des joueurs sont oublies.
     * Le prochain tick de combat reecrit les anneaux : une pierre d'un troncon decharge pendant ce retour reprend l'etat de l'horloge.
     */
    void restore(Level level, BlockPos center) {
        WellLayout.setRings(level, center, START_SAFE, 0);
        nextStrike.clear();
        written = false;
    }
}

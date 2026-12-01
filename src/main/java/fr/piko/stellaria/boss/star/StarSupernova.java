package fr.piko.stellaria.boss.star;

import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.CrownLayout;
import fr.piko.stellaria.boss.AstralDamage;
import fr.piko.stellaria.boss.BossCover;
import fr.piko.stellaria.boss.StellariaBoss;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * La supernova, derniere phase de l'Etoile (sous 25 % des PV) : toutes les {@link #EVERY} ticks (comptes depuis le debut de la charge
 * precedente) elle revient au centre et charge pendant {@link #CHARGE} ticks, avec un compte a rebours sonore ; puis l'eclat touche de
 * {@link #SHARE} des PV max, en degats d'astre qui passent l'armure, chaque joueur qu'elle voit. Les piliers de la Couronne sont l'abri :
 * chaque pilier qui a cache quelqu'un se fele d'un cran par eclat, et fondu ({@link #MAX_CRACKS}) il n'abrite plus. Apres l'eclat l'Etoile
 * est epuisee {@link #EXHAUST} ticks. Les piliers reviennent au repos et a la mort ({@link #stop}).
 * <p>
 * Appelee a chaque tick par {@link StarMoves}. Sauvee dans la cle {@code supernova} du NBT de l'Etoile ; absente (ancien monde), tout est a zero.
 */
public final class StarSupernova {
    public static final int EVERY = 800;
    public static final int CHARGE = 160;
    public static final float SHARE = 0.9f;
    public static final int EXHAUST = 200;
    public static final int MAX_CRACKS = 2;
    private static final int PILLARS = 4;

    private final DyingStar star;
    private final StarMoves moves;
    /** Ticks de charge restants (0 : elle ne charge pas), copie sur l'Etoile pour les clients. */
    private int charge;
    /** Ticks avant la prochaine charge ; negatif tant que la premiere n'est pas lancee. */
    private int untilNext = -1;
    /** Les fissures de chaque pilier (0 nord, 1 est, 2 sud, 3 ouest). */
    private final int[] cracks = new int[PILLARS];

    StarSupernova(DyingStar star, StarMoves moves) {
        this.star = star;
        this.moves = moves;
    }

    /** Vrai pendant les {@link #CHARGE} ticks de charge. */
    public boolean charging() {
        return charge > 0;
    }

    /** Les ticks de charge restants. */
    public int remaining() {
        return charge;
    }

    /** Les fissures du pilier {@code pillar} (de 0 a 3), de 0 a {@link #MAX_CRACKS}. */
    public int cracks(int pillar) {
        return cracks[pillar];
    }

    /** Lance une charge, tout de suite : le prochain depart est dans {@link #EVERY} ticks. */
    public void startCharge() {
        setCharge(CHARGE);
        untilNext = EVERY;
        star.gesture(DyingStar.EVENT_CHARGE);
    }

    private void setCharge(int ticks) {
        charge = ticks;
        star.setCharge(ticks);
    }

    /**
     * Un tick de la derniere phase. La premiere charge part avec la phase, puis chaque {@link #EVERY} ticks ; aucune ne part sans cible
     * (une charge deja lancee va a son terme).
     */
    public void tick(ServerLevel level) {
        if (charge > 0) {
            untilNext--;
            setCharge(charge - 1);
            if (charge == 0) {
                blast(level, star.targets());
            } else {
                charging(level);
            }
        } else if (untilNext > 0) {
            untilNext--;
        } else if (!star.targets().isEmpty()) {
            startCharge();
        }
    }

    /** Le compte a rebours : un son toutes les 20 ticks, et des etincelles qui convergent vers l'Etoile. */
    private void charging(ServerLevel level) {
        if (charge % 20 == 0) {
            level.playSound(null, star.getX(), star.getY(), star.getZ(), PikoSounds.STAR_CHARGE.get(), SoundSource.HOSTILE, 4f, 1f);
        }
        if (charge % 4 == 0) {
            double radius = 1.5 + 5.0 * charge / CHARGE;
            for (int i = 0; i < 8; i++) {
                double angle = Math.PI * 2 * i / 8 + charge * 0.15;
                level.sendParticles(ParticleTypes.END_ROD, star.getX() + Math.cos(angle) * radius, star.getY(0.5), star.getZ() + Math.sin(angle) * radius,
                        1, 0.05, 0.05, 0.05, 0.01);
            }
        }
    }

    /**
     * L'eclat : chaque cible a 48 blocs ou moins que l'Etoile voit (aucun pilier qui couvre entre elle et ses yeux) perd {@link #SHARE} de
     * ses PV max, en degats d'astre ; une cible a l'abri est epargnee et son pilier est marque. Ensuite chaque pilier marque prend une
     * fissure (une seule, quel que soit le nombre d'abrites), puis l'Etoile s'epuise.
     */
    public void blast(ServerLevel level, List<ServerPlayer> targets) {
        BlockPos center = star.center();
        Vec3 from = star.getBoundingBox().getCenter();
        boolean[] sheltered = new boolean[PILLARS];
        for (ServerPlayer player : targets) {
            if (!moves.stillTargeted(player) || player.distanceToSqr(star) > (double) StellariaBoss.ARENA_RANGE * StellariaBoss.ARENA_RANGE) {
                continue;
            }
            Optional<BlockPos> cover = BossCover.coverOnSight(level, from, player.getEyePosition());
            if (cover.isEmpty()) {
                // touche (et repousse) : le retour d'arene le ramene s'il tombe, meme s'il n'a jamais frappe l'Etoile
                if (AstralDamage.strike(star, player, SHARE)) {
                    star.markEndangered(player);
                }
            } else {
                int pillar = CrownLayout.pillarAt(center, cover.get());
                if (pillar >= 0) {
                    sheltered[pillar] = true;
                }
            }
        }
        for (int pillar = 0; pillar < PILLARS; pillar++) {
            if (sheltered[pillar] && cracks[pillar] < MAX_CRACKS) {
                cracks[pillar]++;
                CrownLayout.setCracks(level, center, pillar, cracks[pillar]);
            }
        }
        star.exhaust(EXHAUST);
        star.gesture(DyingStar.EVENT_BLAST);
        level.playSound(null, star.getX(), star.getY(), star.getZ(), PikoSounds.STAR_BLAST.get(), SoundSource.HOSTILE, 6f, 1f);
        level.sendParticles(ParticleTypes.FLASH, star.getX(), star.getY(0.5), star.getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, star.getX(), star.getY(0.5), star.getZ(), 60, 2.5, 2.5, 2.5, 0.4);
    }

    /** Repos, mort, ou fin de la phase : plus de charge, rythme a zero, et les piliers reviennent intacts. */
    void stop() {
        setCharge(0);
        untilNext = -1;
        java.util.Arrays.fill(cracks, 0);
        CrownLayout.restorePillars(star.level(), star.center());
    }

    /** Fin de la phase sans repos (l'Etoile a ete soignee) : la charge s'arrete, les fissures restent. */
    void pause() {
        setCharge(0);
        untilNext = -1;
    }

    public void save(CompoundTag tag) {
        CompoundTag saved = new CompoundTag();
        saved.putInt("charge", charge);
        saved.putInt("next", untilNext);
        saved.putIntArray("cracks", cracks);
        tag.put("supernova", saved);
    }

    /** Une cle absente (ancien monde) : tout est a zero. */
    public void load(CompoundTag tag) {
        CompoundTag saved = tag.getCompound("supernova");
        setCharge(Math.clamp(saved.getInt("charge"), 0, CHARGE));
        untilNext = saved.contains("next") ? saved.getInt("next") : -1;
        int[] stored = saved.getIntArray("cracks");
        for (int pillar = 0; pillar < PILLARS; pillar++) {
            cracks[pillar] = pillar < stored.length ? Math.clamp(stored[pillar], 0, MAX_CRACKS) : 0;
        }
    }
}

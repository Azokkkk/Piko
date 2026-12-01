package fr.piko.stellaria.boss.devourer;

import fr.piko.registry.PikoSounds;
import fr.piko.stellaria.WellLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.IntConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * La derniere phase du Devoreur d'etoiles, un objet par Devoreur, appele a chaque tick de combat apres l'eveil : les mangeurs du vide et la
 * singularite.
 * <p>
 * Les mangeurs ({@link VoidEater}) : toutes les {@link #EATER_EVERY} ticks, une vague complete les mangeurs vivants a
 * {@link #eaterCount} (le nombre de joueurs qui se battent, compte sur des cibles rafraichies). Chacun recoit une proie, a tour de role dans
 * l'ordre des UUID. Ce sont des aides : jamais sauvees, retirees au repos, a la mort et au chargement.
 * <p>
 * La singularite : toutes les {@link #SINGULARITY_EVERY} ticks, un des quatre pylones, tire au hasard (jamais le precedent), s'allume et le
 * ciel s'assombrit (la barre de boss) : {@link #SINGULARITY_WARNING} ticks d'annonce. Puis {@link #SINGULARITY_TICKS} ticks d'ecrasement :
 * l'attraction de chacun devient {@link DevourerPull#SINGULARITY}, sauf a {@link DevourerPull#REFUGE} blocs ou moins de l'emprise du pylone
 * allume (une mesure sur la geometrie : un pylone casse garde son refuge). A la fin, les pylones s'eteignent, le ciel revient, et le Devoreur
 * est epuise {@link #SINGULARITY_EXHAUST} ticks.
 * <p>
 * L'attente : une vague ou une singularite due ({@link #waveDue}, {@link #singularityDue}) est lancee par l'enchainement du Devoreur, quand
 * aucune attaque n'est en cours ({@link StarDevourer#attackBusy} : devoration, souvenir ou singularite), apres son repit
 * ({@link StarDevourer#CHAIN_GAP}) et, pour la singularite, a son tour ; son minuteur reste a 0. Une vague est instantanee : elle n'occupe
 * pas la garde. Epuise, rien ne commence et les minuteurs attendent : la vague due pendant une singularite attend aussi la fin
 * de l'epuisement qui la suit ; une singularite en cours va a son terme. Rien n'est sauve : un Devoreur relu repart des minuteurs pleins,
 * sans mangeur, ses pylones eteints au premier tick.
 */
public final class DevourerLastPhase {
    /** Une vague toutes les 300 ticks. */
    public static final int EATER_EVERY = 300;
    /** Une singularite toutes les 500 ticks : 80 ticks d'annonce, 80 d'ecrasement, puis 60 d'epuisement. */
    public static final int SINGULARITY_EVERY = 500;
    public static final int SINGULARITY_WARNING = 80;
    public static final int SINGULARITY_TICKS = 80;
    public static final int SINGULARITY_EXHAUST = 60;
    /** Au plus 4 mangeurs, au moins 1. */
    public static final int MAX_EATERS = 4;
    /** Les sons de la singularite et de l'epuisement, au volume 4 : ils s'entendent sur tout le Puits. */
    private static final float VOLUME = 4f;

    /** Pour les tests : prevenu de chaque vague, avec le nombre de mangeurs ajoutes. Nul en jeu. */
    @Nullable
    public static IntConsumer onWave;

    private final StarDevourer devourer;
    /** Les mangeurs lances, morts ou relaches compris jusqu'au prochain tri. Pas sauves. */
    private final List<VoidEater> eaters = new ArrayList<>();
    /** Ticks de derniere phase avant la prochaine vague et la prochaine singularite ; a 0, elles sont dues (et attendent). Pas sauves. */
    private int waveTimer = EATER_EVERY;
    private int singularityTimer = SINGULARITY_EVERY;
    /** Le pylone allume (0 nord, 1 est, 2 sud, 3 ouest), -1 sans singularite ; les ticks passes depuis son annonce. */
    private int litPylon = -1;
    private int age;
    /** Le pylone de la singularite precedente, que la suivante ne reprend pas ; -1 : aucune. */
    private int lastPylon = -1;
    /** L'UUID de la derniere proie : le mangeur suivant prend celle qui vient apres elle. */
    @Nullable
    private UUID lastPrey;
    /** Relu : un pylone peut etre reste allume (sauve dans le monde en pleine singularite) ; le premier tick les eteint. */
    private boolean stalePylons;

    DevourerLastPhase(StarDevourer devourer) {
        this.devourer = devourer;
    }

    /** Le nombre de mangeurs d'une vague pour {@code targets} joueurs qui se battent : de 1 a {@link #MAX_EATERS}. */
    public static int eaterCount(int targets) {
        return Math.clamp(targets, 1, MAX_EATERS);
    }

    /** Une singularite est en cours (de l'annonce a la fin de l'ecrasement). */
    public boolean busy() {
        return litPylon >= 0;
    }

    /** La singularite ecrase : apres son annonce, jusqu'a sa fin. */
    public boolean crushing() {
        return busy() && age >= SINGULARITY_WARNING;
    }

    /** Le pylone allume (0 nord, 1 est, 2 sud, 3 ouest), ou -1. */
    public int litPylon() {
        return litPylon;
    }

    /** Un mangeur vivant de ce Devoreur est accroche a ce joueur. */
    public boolean latched(UUID player) {
        for (VoidEater eater : eaters) {
            if (eater.isAlive() && eater.latched() && player.equals(eater.prey()) && devourer.owns(eater.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** L'ecrasement touche ce point : la singularite ecrase, et il est a plus de {@link DevourerPull#REFUGE} blocs de l'emprise allumee. */
    boolean crushes(Vec3 pos) {
        return crushing() && WellLayout.distanceToPylon(WellLayout.pylons(devourer.center()).get(litPylon), pos) > DevourerPull.REFUGE;
    }

    /** Un mangeur entre dans le niveau ({@link VoidEater#spawn}) : il compte parmi ceux de la vague. */
    void track(VoidEater eater) {
        eaters.add(eater);
    }

    /**
     * Une vague tout de suite : les cibles rafraichies, les mangeurs vivants completes a {@link #eaterCount} ; le minuteur repart. Publique :
     * les tests l'appellent ; elle n'attend ni le minuteur, ni la phase, ni les autres attaques, ni la fin de l'epuisement.
     */
    public void spawnEaters() {
        if (!(devourer.level() instanceof ServerLevel level)) {
            return;
        }
        devourer.refreshTargets(level);
        prune();
        int fighting = (int) devourer.targets().stream().filter(devourer::fights).count();
        int added = 0;
        if (fighting > 0) {
            int wanted = eaterCount(fighting);
            while (eaters.size() < wanted) {
                ServerPlayer prey = devourer.nextInTurn(lastPrey);
                VoidEater eater = prey == null ? null : VoidEater.spawn(level, devourer, prey);
                if (eater == null) {
                    break;
                }
                lastPrey = prey.getUUID();
                added++;
            }
        }
        waveTimer = EATER_EVERY;
        devourer.launched(StarDevourer.Attack.WAVE);
        IntConsumer listener = onWave;
        if (listener != null) {
            listener.accept(added);
        }
    }

    /**
     * Une singularite tout de suite (sauf si une est deja en cours) : un pylone tire au hasard parmi les quatre, jamais le precedent, s'allume ;
     * le ciel s'assombrit ; le geste et le son ; le minuteur repart. Publique : les tests l'appellent ; elle n'attend ni le
     * minuteur, ni la phase, ni les autres attaques, ni la fin de l'epuisement.
     */
    public void startSingularity() {
        if (busy() || !(devourer.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos center = devourer.center();
        int count = WellLayout.pylons(center).size();
        int pick = devourer.getRandom().nextInt(lastPylon < 0 ? count : count - 1);
        if (lastPylon >= 0 && pick >= lastPylon) {
            pick++;
        }
        litPylon = pick;
        lastPylon = pick;
        age = 0;
        singularityTimer = SINGULARITY_EVERY;
        devourer.launched(StarDevourer.Attack.SINGULARITY);
        WellLayout.lightPylon(level, center, pick, true);
        devourer.darkenSky(true);
        devourer.gesture(StarDevourer.EVENT_SINGULARITY);
        play(level, PikoSounds.STAR_DEVOURER_SINGULARITY.get());
    }

    /**
     * Un tick de combat, apres l'eveil : la singularite en cours avance (l'annonce, l'ecrasement, puis la fin et l'epuisement). Puis, en
     * derniere phase et s'il n'est pas epuise, les minuteurs descendent ; a 0, la vague et la singularite sont dues : l'enchainement du
     * Devoreur les lance (la vague, instantanee, ne retient pas la singularite).
     */
    public void tick(ServerLevel level, List<ServerPlayer> targets) {
        if (stalePylons && !busy()) {
            WellLayout.unlightPylons(level, devourer.center());
            stalePylons = false;
        }
        prune();
        if (busy()) {
            age++;
            if (age >= SINGULARITY_WARNING + SINGULARITY_TICKS) {
                end(level);
            }
        }
        if (devourer.phase() != StarDevourer.Phase.LAST || devourer.isExhausted()) {
            return;
        }
        if (waveTimer > 0) {
            waveTimer--;
        }
        if (singularityTimer > 0) {
            singularityTimer--;
        }
    }

    /** Une vague est due : en derniere phase, son minuteur a 0, et un joueur se bat. */
    boolean waveDue(List<ServerPlayer> targets) {
        return devourer.phase() == StarDevourer.Phase.LAST && waveTimer == 0 && targets.stream().anyMatch(devourer::fights);
    }

    /** Une singularite est due : en derniere phase, son minuteur a 0, aucune en cours, et un joueur se bat. */
    boolean singularityDue(List<ServerPlayer> targets) {
        return devourer.phase() == StarDevourer.Phase.LAST && singularityTimer == 0 && !busy() && targets.stream().anyMatch(devourer::fights);
    }

    /**
     * Repos et mort : les mangeurs retires, la singularite en cours arretee sans epuiser, les pylones eteints, le ciel rendu, les minuteurs
     * pleins.
     */
    public void clear(ServerLevel level) {
        forget();
        WellLayout.unlightPylons(level, devourer.center());
        stalePylons = false;
    }

    /**
     * Le chargement : comme {@link #clear}, sans toucher aux blocs pendant la lecture de l'entite ; ses pylones s'eteignent a son premier tick
     * de combat.
     */
    void forget() {
        for (VoidEater eater : eaters) {
            devourer.release(eater);
            eater.discard();
        }
        eaters.clear();
        litPylon = -1;
        age = 0;
        lastPrey = null;
        waveTimer = EATER_EVERY;
        singularityTimer = SINGULARITY_EVERY;
        devourer.darkenSky(false);
        stalePylons = true;
    }

    /** La fin de l'ecrasement : les pylones eteints, le ciel rendu, l'epuisement, son geste et son son. */
    private void end(ServerLevel level) {
        litPylon = -1;
        age = 0;
        WellLayout.unlightPylons(level, devourer.center());
        devourer.darkenSky(false);
        devourer.exhaust(SINGULARITY_EXHAUST);
        devourer.gesture(StarDevourer.EVENT_EXHAUST);
        play(level, PikoSounds.STAR_DEVOURER_EXHAUST.get());
    }

    /** Oublie les mangeurs morts, retires ou que le Devoreur ne compte plus. */
    private void prune() {
        eaters.removeIf(eater -> !eater.isAlive() || !devourer.owns(eater.getUUID()));
    }

    private void play(ServerLevel level, SoundEvent sound) {
        level.playSound(null, devourer.getX(), devourer.getY(0.5), devourer.getZ(), sound, SoundSource.HOSTILE, VOLUME, 1f);
    }
}

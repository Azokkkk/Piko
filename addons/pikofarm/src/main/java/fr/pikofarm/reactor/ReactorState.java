package fr.pikofarm.reactor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * L'etat de l'addon sur la BE du controleur d'un Reacteur Stellaire, attachment {@code pikofarm:reactor_state} : la puissance
 * choisie (25, 50, 75 ou 100 %), la stabilite (0 a 100), le tick du dernier avertissement (-1 : jamais) et celui jusqu'auquel
 * l'arret d'urgence dure. Une valeur hors bornes (sauvegarde abimee) revient dans les bornes.
 */
public record ReactorState(int power, double stability, long warnedAt, long stoppedUntil) {
    public static final ReactorState DEFAULT = new ReactorState(100, 100, -1, 0);
    public static final Codec<ReactorState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("power", 100).forGetter(ReactorState::power),
            Codec.DOUBLE.optionalFieldOf("stability", 100.0).forGetter(ReactorState::stability),
            Codec.LONG.optionalFieldOf("warned_at", -1L).forGetter(ReactorState::warnedAt),
            Codec.LONG.optionalFieldOf("stopped_until", 0L).forGetter(ReactorState::stoppedUntil)
    ).apply(i, ReactorState::new));

    public ReactorState {
        // la puissance va par pas de 25, entre 25 et 100
        power = Math.max(25, Math.min(100, Math.round(power / 25f) * 25));
        stability = Double.isFinite(stability) ? Math.max(0, Math.min(100, stability)) : 100;
    }

    public ReactorState withPower(int power) {
        return new ReactorState(power, stability, warnedAt, stoppedUntil);
    }

    public ReactorState withStability(double stability) {
        return new ReactorState(power, stability, warnedAt, stoppedUntil);
    }

    public ReactorState withWarnedAt(long warnedAt) {
        return new ReactorState(power, stability, warnedAt, stoppedUntil);
    }

    public ReactorState withStoppedUntil(long stoppedUntil) {
        return new ReactorState(power, stability, warnedAt, stoppedUntil);
    }
}

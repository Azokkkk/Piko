package fr.piko.api.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.Event;

/**
 * Un bloc du reseau de stockage ({@link NetworkBlock}) vient d'etre pose ({@link Joined}) ou retire ({@link Left}). Poste sur
 * {@code NeoForge.EVENT_BUS}, cote serveur seulement, une fois par bloc : un bloc qui change seulement d'etat (un cable qui se relie a un
 * voisin) n'en envoie pas, ni une pose qu'un autre mod annule. Le cache du reseau est deja efface : un ecouteur qui lit le reseau voit le nouveau, et pour {@link Joined} le
 * bloc-entite du bloc pose existe deja (ses roles comptent).
 */
public abstract class NetworkNodeEvent extends Event {
    private final Level level;
    private final BlockPos pos;
    private final BlockState state;

    protected NetworkNodeEvent(Level level, BlockPos pos, BlockState state) {
        this.level = level;
        this.pos = pos.immutable();
        this.state = state;
    }

    public Level level() {
        return level;
    }

    public BlockPos pos() {
        return pos;
    }

    /** L'etat du bloc pose, ou celui du bloc retire. */
    public BlockState state() {
        return state;
    }

    /** Un bloc du reseau vient d'etre pose. */
    public static final class Joined extends NetworkNodeEvent {
        public Joined(Level level, BlockPos pos, BlockState state) {
            super(level, pos, state);
        }
    }

    /** Un bloc du reseau vient d'etre retire. */
    public static final class Left extends NetworkNodeEvent {
        public Left(Level level, BlockPos pos, BlockState state) {
            super(level, pos, state);
        }
    }
}

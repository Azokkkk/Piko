package fr.piko.reactor;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/**
 * Resultat d'une mesure du reacteur : forme ou non, son cote, sa boite (coque comprise), le premier defaut trouve
 * (son genre et sa position), les ports de la coque a relier au controleur et les pieces d'addon de la coque (piko:reactor_modifier).
 */
public record ReactorScan(Result result, int side, BlockPos min, BlockPos max, @Nullable BlockPos problem, List<BlockPos> ports,
                          java.util.Map<net.minecraft.resources.ResourceKey<fr.piko.api.reactor.ReactorModifier>, List<BlockPos>> modifiers) {
    /** L'ordre compte : l'ecran lit le numero (GuiValue.REACTOR_PROBLEM, cles gui.piko.reactor.problem.N). */
    public enum Result { FORMED, MISSING_BLOCK, CHAMBER_NOT_EMPTY, NOT_CUBE, TOO_BIG, NO_CHAMBER, OTHER_CONTROLLER, UNLOADED }

    /** Pas encore mesure (un controleur qui vient d'etre pose). */
    public static final ReactorScan NONE = failure(Result.NO_CHAMBER, null);

    public static ReactorScan failure(Result result, @Nullable BlockPos problem) {
        return new ReactorScan(result, 0, BlockPos.ZERO, BlockPos.ZERO, problem, List.of(), java.util.Map.of());
    }

    public boolean formed() {
        return result == Result.FORMED;
    }

    /** La position est dans le cube du reacteur forme, coque comprise. */
    public boolean contains(BlockPos pos) {
        return formed() && pos.getX() >= min.getX() && pos.getX() <= max.getX() && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }
}

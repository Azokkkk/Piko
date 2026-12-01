package fr.piko.cable;

import fr.piko.api.energy.EnergyCable;
import fr.piko.storage.DataCableBlock;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Les prises d'un bloc qui ne remplit pas sa case : sur chaque face ou un cable de Piko (de donnees ou d'energie) tend son bras vers lui, le
 * bloc montre une prise qui va de son corps au bord de la case, la ou le bras du cable s'arrete. Sans elle, le cable flotterait a quelques
 * pixels du bloc. Les six booleens sont ceux des bras des cables ({@link PipeBlock#PROPERTY_BY_DIRECTION}), mis a jour par la mise a jour de
 * forme des voisins : le cable qui pose, casse ou tourne son bras previent le bloc.
 * <p>
 * Un monde d'avant n'a pas ces prises (elles valent faux) : rien ne recalcule la forme d'un bloc au chargement. Le bloc de transfert les
 * revoit de lui-meme (le tick de son entite) ; un bloc sans entite (le terminal) est revu par le cable de donnees allume qui tend son bras
 * vers lui, a chacun de ses passages ({@link Host}).
 */
public final class CableSockets {
    private CableSockets() {}

    /** Un bloc a prises qu'un cable de donnees allume fait revoir a chacun de ses passages (voir {@code DataCableBlock#tick}). */
    public interface Host {
        /** Recalcule les prises du bloc en {@code pos} d'apres ses voisins et les montre si elles ont change. */
        void refreshSockets(Level level, BlockPos pos);
    }

    /** Une prise par face. */
    public static final Map<Direction, BooleanProperty> SOCKETS = PipeBlock.PROPERTY_BY_DIRECTION;

    /** Vrai si {@code neighbor}, le voisin du cote {@code side}, est un cable de Piko dont le bras vient vers ce bloc. */
    public static boolean plugged(BlockState neighbor, Direction side) {
        Block block = neighbor.getBlock();
        if (!(block instanceof DataCableBlock) && !(block instanceof EnergyCable)) {
            return false;
        }
        BooleanProperty arm = SOCKETS.get(side.getOpposite());
        return neighbor.hasProperty(arm) && neighbor.getValue(arm);
    }

    /**
     * L'etat avec ses six prises recalculees d'apres les voisins, sauf la face {@code blocked} (celle collee a la cible, qui n'en a jamais ;
     * {@code null} : aucune). Une case voisine non chargee garde sa prise telle quelle : la lire chargerait son chunk.
     */
    public static BlockState refresh(BlockState state, Level level, BlockPos pos, Direction blocked) {
        BlockState plugged = state;
        for (Direction side : Direction.values()) {
            BlockPos neighbor = pos.relative(side);
            if (side == blocked) {
                plugged = plugged.setValue(SOCKETS.get(side), false);
            } else if (level.isLoaded(neighbor)) {
                plugged = plugged.setValue(SOCKETS.get(side), plugged(level.getBlockState(neighbor), side));
            }
        }
        return plugged;
    }
}

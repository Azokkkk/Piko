package fr.piko.block;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Un bloc que la cle regle au lieu de le tourner (clic droit sans s'accroupir) : le fournisseur de motifs, le drain de forge. */
public interface WrenchTarget {
    /** Un coup de cle sur la face {@code clicked}, cote serveur. */
    void wrench(Level level, BlockPos pos, Direction clicked, @Nullable Player player);
}

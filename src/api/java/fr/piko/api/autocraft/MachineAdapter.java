package fr.piko.api.autocraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;

/**
 * Une entree du registre {@code piko:machine_adapter} : pour un bloc donne, les cases que l'autocraft utilise. Sans adaptateur, le
 * fournisseur de motifs prend les capacites du bloc sur la face qui le touche ; un adaptateur sert une machine qui ouvre d'autres cases
 * a l'autocraft qu'aux tuyaux (celles de Mekanism, servies par toutes leurs faces selon leurs reglages, passent par l'adaptateur
 * {@code piko:mekanism}).
 * <p>
 * Les adaptateurs sont essayes par {@link #priority()} decroissante, puis par identifiant ; le premier qui rend un acces non vide gagne.
 * Ils sont appeles a chaque envoi, cote serveur : sans etat, rapides. Un adaptateur qui leve une exception est ignore (un avertissement
 * au journal).
 */
@FunctionalInterface
public interface MachineAdapter {
    /**
     * Les cases du bloc en {@code pos}, ou {@code null} (ou un acces vide) si cet adaptateur ne le sert pas.
     *
     * @param touched la face du bloc collee au fournisseur
     */
    @Nullable
    MachineAccess access(Level level, BlockPos pos, Direction touched);

    /** Plus grande, essaye plus tot. 0 par defaut. */
    default int priority() {
        return 0;
    }
}

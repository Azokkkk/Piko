package fr.piko.compat.mekanism;

import fr.piko.api.autocraft.MachineAccess;
import fr.piko.api.autocraft.MachineAdapter;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * L'adaptateur {@code piko:mekanism} : une machine de Mekanism est servie par toutes ses faces selon ses reglages (voir
 * {@link MekanismCompat#machineItems}), et ses produits chimiques passent par l'autocraft. Sans Mekanism, il ne sert rien.
 */
public final class MekanismAdapter implements MachineAdapter {
    @Override
    @Nullable
    public MachineAccess access(Level level, BlockPos pos, Direction touched) {
        MachineAccess access = new MachineAccess(MekanismCompat.machineItems(level, pos, touched), MekanismCompat.machineFluids(level, pos, touched),
                MekanismCompat.machineChemicals(level, pos, touched));
        return access.isEmpty() ? null : access;
    }
}

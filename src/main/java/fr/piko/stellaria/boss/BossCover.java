package fr.piko.stellaria.boss;

import fr.piko.registry.PikoTags;
import fr.piko.stellaria.CrownPillarBlock;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Les abris contre un boss : seuls les blocs de {@code piko:boss_cover} (les piliers de la Couronne celeste) couvrent, un mur ordinaire
 * ne cache de rien. Un pilier fondu ({@code CRACKS == 2}) ne couvre plus. La ligne de vue se lit d'un pas de 0,25 bloc, les autres blocs ignores.
 */
public final class BossCover {
    private static final double STEP = 0.25;

    private BossCover() {}

    /** Vrai si ce bloc abrite : dans {@code piko:boss_cover}, et pas fondu. */
    public static boolean covers(BlockState state) {
        if (!state.is(PikoTags.Blocks.BOSS_COVER)) {
            return false;
        }
        return !state.hasProperty(CrownPillarBlock.CRACKS) || state.getValue(CrownPillarBlock.CRACKS) < CrownPillarBlock.MOLTEN;
    }

    /** Vrai si un bloc qui couvre est sur le segment de {@code from} a {@code to}. */
    public static boolean sightBlocked(Level level, Vec3 from, Vec3 to) {
        return coverOnSight(level, from, to).isPresent();
    }

    /** Le premier bloc qui couvre sur le segment de {@code from} a {@code to}, en partant de {@code from}. */
    public static Optional<BlockPos> coverOnSight(Level level, Vec3 from, Vec3 to) {
        Vec3 line = to.subtract(from);
        double length = line.length();
        int steps = (int) Math.ceil(length / STEP);
        BlockPos last = null;
        for (int i = 0; i <= steps; i++) {
            Vec3 point = steps == 0 ? from : from.add(line.scale((double) i / steps));
            BlockPos pos = BlockPos.containing(point);
            if (pos.equals(last)) {
                continue;
            }
            last = pos;
            if (level.hasChunkAt(pos) && covers(level.getBlockState(pos))) {
                return Optional.of(pos);
            }
        }
        return Optional.empty();
    }
}

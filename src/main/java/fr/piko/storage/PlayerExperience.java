package fr.piko.storage;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** L'experience d'un joueur en points entiers, lue et ecrite sans la derive des flottants de Minecraft ({@link ExperienceMath}). */
public final class PlayerExperience {
    private PlayerExperience() {}

    public static long points(Player player) {
        return ExperienceMath.points(player.experienceLevel, player.experienceProgress);
    }

    /** Donne au joueur exactement {@code points} points : le niveau, la progression dans le suivant, et le total qui compte a sa mort. */
    public static void set(ServerPlayer player, long points) {
        long clamped = Math.max(0, Math.min(Integer.MAX_VALUE, points));
        int level = ExperienceMath.levelFor(clamped);
        player.setExperienceLevels(level);
        player.setExperiencePoints((int) (clamped - ExperienceMath.pointsForLevel(level)));
        player.totalExperience = (int) clamped;
    }
}

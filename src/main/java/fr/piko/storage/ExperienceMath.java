package fr.piko.storage;

/**
 * Niveaux et points d'experience, comme les compte Minecraft ({@code Player#getXpNeededForNextLevel}), en entiers : le disque d'experience
 * garde des points, le joueur des niveaux et une progression. Les conversions d'EnderIO ({@code ExperienceUtil}, Unlicense) en sont la source.
 */
public final class ExperienceMath {
    /** Les liquides d'experience ({@code c:experience}) : 20 mB par point, la norme de NeoForge. */
    public static final int MB_PER_POINT = 20;
    // le niveau dont le total depasse Integer.MAX_VALUE points (ce que garde un joueur) : la recherche s'arrete la
    private static final int MAX_LEVEL = 21_863;

    private ExperienceMath() {}

    /** Les points qu'il faut pour passer du niveau {@code level} au suivant. */
    public static int neededForNext(int level) {
        if (level >= 30) {
            return 112 + (level - 30) * 9;
        }
        return level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
    }

    /** Les points qu'il faut, depuis zero, pour atteindre le niveau {@code level}. */
    public static long pointsForLevel(int level) {
        long l = Math.max(0, level);
        if (l <= 16) {
            return l * l + 6 * l;
        }
        if (l <= 31) {
            return (5 * l * l - 81 * l + 720) / 2;
        }
        return (9 * l * l - 325 * l + 4440) / 2;
    }

    /** Le niveau atteint avec {@code points} points. */
    public static int levelFor(long points) {
        int low = 0;
        int high = MAX_LEVEL;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (pointsForLevel(middle) <= points) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    /** Les points d'un joueur : son niveau, et sa progression dans le suivant. */
    public static long points(int level, float progress) {
        return pointsForLevel(level) + Math.round(progress * neededForNext(level));
    }
}

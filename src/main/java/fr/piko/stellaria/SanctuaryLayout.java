package fr.piko.stellaria;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import net.minecraft.util.RandomSource;

/**
 * Plan d'un sanctuaire : 3 x 3 salles reliees par un arbre couvrant tire au hasard (chaque sanctuaire est different,
 * toutes les salles sont accessibles). L'entree est au milieu du cote sud ; la chambre forte est le cul-de-sac le plus
 * loin de l'entree, la salle de la cle un autre cul-de-sac.
 */
public final class SanctuaryLayout {
    public static final int SIZE = 3;
    public static final int NORTH = 1, EAST = 2, SOUTH = 4, WEST = 8;
    private static final int[][] STEPS = {{0, -1, NORTH, SOUTH}, {1, 0, EAST, WEST}, {0, 1, SOUTH, NORTH}, {-1, 0, WEST, EAST}};

    public enum Room { ENTRANCE, GUARD, GARDEN, LIBRARY, KEY, VAULT }

    /** Une salle : position dans la grille, role, portes (masque NESW) et portes scellees (vers la chambre forte). */
    public record Cell(int gx, int gz, Room room, int doors, int locked) {
        public boolean door(int side) {
            return (doors & side) != 0;
        }

        public boolean sealed(int side) {
            return (locked & side) != 0;
        }
    }

    private SanctuaryLayout() {}

    public static int entranceX() {
        return SIZE / 2;
    }

    public static int entranceZ() {
        return SIZE - 1;
    }

    public static List<Cell> generate(RandomSource random) {
        int[][] doors = new int[SIZE][SIZE];
        boolean[][] seen = new boolean[SIZE][SIZE];
        int[][] depth = new int[SIZE][SIZE];
        // Parcours en profondeur au hasard depuis l'entree
        Deque<int[]> stack = new ArrayDeque<>();
        stack.push(new int[] {entranceX(), entranceZ()});
        seen[entranceX()][entranceZ()] = true;
        while (!stack.isEmpty()) {
            int[] at = stack.peek();
            List<int[]> options = new ArrayList<>();
            for (int[] step : STEPS) {
                int nx = at[0] + step[0], nz = at[1] + step[1];
                if (nx >= 0 && nz >= 0 && nx < SIZE && nz < SIZE && !seen[nx][nz]) {
                    options.add(step);
                }
            }
            if (options.isEmpty()) {
                stack.pop();
                continue;
            }
            int[] step = options.get(random.nextInt(options.size()));
            int nx = at[0] + step[0], nz = at[1] + step[1];
            doors[at[0]][at[1]] |= step[2];
            doors[nx][nz] |= step[3];
            seen[nx][nz] = true;
            depth[nx][nz] = depth[at[0]][at[1]] + 1;
            stack.push(new int[] {nx, nz});
        }
        // Culs-de-sac (une seule porte), du plus loin au plus proche de l'entree
        List<int[]> leaves = new ArrayList<>();
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                if (!(x == entranceX() && z == entranceZ()) && Integer.bitCount(doors[x][z]) == 1) {
                    leaves.add(new int[] {x, z});
                }
            }
        }
        leaves.sort((a, b) -> depth[b[0]][b[1]] - depth[a[0]][a[1]]);
        int[] vault = leaves.get(0);
        int[] key = leaves.size() > 1 ? leaves.get(1) : farthestOther(depth, vault);
        List<Room> fillers = new ArrayList<>(List.of(Room.GUARD, Room.GUARD, Room.GARDEN, Room.LIBRARY, Room.GUARD, Room.GARDEN));
        Collections.shuffle(fillers, new java.util.Random(random.nextLong()));
        List<Cell> cells = new ArrayList<>();
        int filler = 0;
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                Room room;
                if (x == entranceX() && z == entranceZ()) {
                    room = Room.ENTRANCE;
                } else if (x == vault[0] && z == vault[1]) {
                    room = Room.VAULT;
                } else if (x == key[0] && z == key[1]) {
                    room = Room.KEY;
                } else {
                    room = fillers.get(filler++ % fillers.size());
                }
                int locked = 0;
                for (int[] step : STEPS) {
                    int nx = x + step[0], nz = z + step[1];
                    boolean vaultSide = (nx == vault[0] && nz == vault[1]) || room == Room.VAULT;
                    if (nx >= 0 && nz >= 0 && nx < SIZE && nz < SIZE && vaultSide) {
                        locked |= step[2];
                    }
                }
                int exits = doors[x][z] | (room == Room.ENTRANCE ? SOUTH : 0);
                cells.add(new Cell(x, z, room, exits, locked));
            }
        }
        return cells;
    }

    private static int[] farthestOther(int[][] depth, int[] vault) {
        int[] best = null;
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                boolean taken = (x == entranceX() && z == entranceZ()) || (x == vault[0] && z == vault[1]);
                if (!taken && (best == null || depth[x][z] > depth[best[0]][best[1]])) {
                    best = new int[] {x, z};
                }
            }
        }
        return best;
    }
}

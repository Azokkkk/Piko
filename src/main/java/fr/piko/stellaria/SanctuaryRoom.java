package fr.piko.stellaria;

import fr.piko.Piko;
import fr.piko.registry.PikoBlocks;
import fr.piko.registry.PikoEntities;
import fr.piko.stellaria.SanctuaryLayout.Cell;
import fr.piko.stellaria.SanctuaryLayout.Room;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Une salle de sanctuaire (13 x 9 x 13, murs partages avec ses voisines) et sa part du rocher qui porte la forteresse.
 * Coordonnees locales : x et z de 0 a 12, y = 0 au sol ; l'entree a en plus un balcon de 5 blocs au sud.
 */
public class SanctuaryRoom extends StructurePiece {
    public static final int SPACING = 12;
    public static final int HEIGHT = 8;
    public static final int BASE_DEPTH = 16;
    public static final ResourceKey<LootTable> LOOT = loot("chests/sanctuary");
    public static final ResourceKey<LootTable> KEY_LOOT = loot("chests/sanctuary_key");
    public static final ResourceKey<LootTable> VAULT_LOOT = loot("chests/sanctuary_vault");
    private static final int BALCONY = 5;

    private final Room room;
    private final int doors;
    private final int locked;
    private final int roomX, floorY, roomZ;
    private final int centerX, centerZ;
    /** Case de la chambre forte dans la grille : ses quatre angles sont scelles quelle que soit la salle qui les pose. */
    private final int vaultX, vaultZ;

    public SanctuaryRoom(Cell cell, BlockPos origin, int vaultX, int vaultZ) {
        super(StellariaStructures.SANCTUARY_ROOM.get(), 0, box(cell, origin));
        this.room = cell.room();
        this.doors = cell.doors();
        this.locked = cell.locked();
        this.roomX = origin.getX() + cell.gx() * SPACING;
        this.floorY = origin.getY();
        this.roomZ = origin.getZ() + cell.gz() * SPACING;
        int half = SanctuaryLayout.SIZE * SPACING / 2;
        this.centerX = origin.getX() + half;
        this.centerZ = origin.getZ() + half;
        this.vaultX = vaultX;
        this.vaultZ = vaultZ;
    }

    public SanctuaryRoom(StructurePieceSerializationContext context, CompoundTag tag) {
        super(StellariaStructures.SANCTUARY_ROOM.get(), tag);
        this.room = Room.values()[tag.getInt("room")];
        this.doors = tag.getInt("doors");
        this.locked = tag.getInt("locked");
        this.roomX = tag.getInt("rx");
        this.floorY = tag.getInt("fy");
        this.roomZ = tag.getInt("rz");
        this.centerX = tag.getInt("cx");
        this.centerZ = tag.getInt("cz");
        this.vaultX = tag.getInt("vx");
        this.vaultZ = tag.getInt("vz");
    }

    private static BoundingBox box(Cell cell, BlockPos origin) {
        int x = origin.getX() + cell.gx() * SPACING, z = origin.getZ() + cell.gz() * SPACING;
        int extra = cell.room() == Room.ENTRANCE ? BALCONY : 0;
        // Une marge d'un bloc pour les tours d'angle, et de la hauteur pour la fleche centrale
        return new BoundingBox(x - 1, origin.getY() - BASE_DEPTH, z - 1, x + SPACING + 1, origin.getY() + HEIGHT + 14, z + SPACING + 1 + extra);
    }

    private static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, Piko.id(path));
    }

    public Room room() {
        return room;
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("room", room.ordinal());
        tag.putInt("doors", doors);
        tag.putInt("locked", locked);
        tag.putInt("rx", roomX);
        tag.putInt("fy", floorY);
        tag.putInt("rz", roomZ);
        tag.putInt("cx", centerX);
        tag.putInt("cz", centerZ);
        tag.putInt("vx", vaultX);
        tag.putInt("vz", vaultZ);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        Builder b = new Builder(level, chunkBox, random);
        rock(b);
        shell(b);
        towers(b);
        switch (room) {
            case ENTRANCE -> entrance(b);
            case GUARD -> guard(b);
            case GARDEN -> garden(b, level, chunkBox);
            case LIBRARY -> library(b);
            case KEY -> keyRoom(b);
            case VAULT -> vault(b);
        }
    }

    // ------------------------------------------------------------------------------------------------ gros oeuvre

    /** Le rocher sous la forteresse : un cone renverse commun a toutes les salles (calcule depuis le centre). */
    private void rock(Builder b) {
        double radius = SanctuaryLayout.SIZE * SPACING / 2.0 + 3;
        for (int x = 0; x <= SPACING; x++) {
            for (int z = 0; z <= SPACING; z++) {
                int wx = roomX + x, wz = roomZ + z;
                double d = Math.sqrt((wx - centerX) * (wx - centerX) + (wz - centerZ) * (wz - centerZ));
                double bump = Mth.sin(wx * 0.4f) * 0.8 + Mth.cos(wz * 0.35f) * 0.8;
                int depth = (int) Math.min(BASE_DEPTH, Math.max(1, (radius - d) * 0.75 + bump));
                for (int y = 1; y <= depth; y++) {
                    BlockState stone = y == 1 ? PikoBlocks.ASTRAL_BRICKS.get().defaultBlockState()
                            : (y > depth - 2 && (wx + wz) % 5 == 0) ? PikoBlocks.CELESTIUM_ORE.get().defaultBlockState()
                            : PikoBlocks.ASTRAL_STONE.get().defaultBlockState();
                    b.set(wx, floorY - y, wz, stone);
                }
                // Des grappes de vignes d'aurore pendent sous le rocher
                int hash = hash(wx, 0, wz);
                if (hash % 7 == 0) {
                    int length = 2 + (hash / 7) % 5;
                    for (int k = 1; k <= length; k++) {
                        b.set(wx, floorY - depth - k, wz, PikoBlocks.AURORA_VINES.get().defaultBlockState()
                                .setValue(AuroraVinesBlock.TIP, k == length));
                    }
                }
            }
        }
    }

    private BlockState wall(int side) {
        boolean sealed = room == Room.VAULT || (locked & side) != 0;
        return (sealed ? PikoBlocks.SEALED_SANCTUARY_BRICKS : PikoBlocks.SANCTUARY_BRICKS).get().defaultBlockState();
    }

    /** Sol, murs (fenetres sur l'exterieur), plafond, creneaux et lanternes ; ouvertures de 3 x 4 vers les voisines. */
    private void shell(Builder b) {
        BlockState bricks = PikoBlocks.SANCTUARY_BRICKS.get().defaultBlockState();
        BlockState sealed = PikoBlocks.SEALED_SANCTUARY_BRICKS.get().defaultBlockState();
        BlockState floorA = room == Room.VAULT ? sealed : PikoBlocks.ASTRAL_BRICKS.get().defaultBlockState();
        BlockState floorB = room == Room.VAULT ? sealed : bricks;
        BlockState glass = Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
        BlockState lantern = PikoBlocks.STELLAR_LANTERN.get().defaultBlockState();
        for (int x = 0; x <= SPACING; x++) {
            for (int z = 0; z <= SPACING; z++) {
                boolean edge = x == 0 || z == 0 || x == SPACING || z == SPACING;
                b.local(this, x, 0, z, edge ? floorB : ((x + z) % 2 == 0 ? floorA : floorB));
                b.local(this, x, HEIGHT, z, room == Room.VAULT ? sealed : bricks);
                for (int y = 1; y < HEIGHT; y++) {
                    if (!edge) {
                        b.local(this, x, y, z, Blocks.AIR.defaultBlockState());
                        continue;
                    }
                    int side = z == 0 ? SanctuaryLayout.NORTH : z == SPACING ? SanctuaryLayout.SOUTH
                            : x == 0 ? SanctuaryLayout.WEST : SanctuaryLayout.EAST;
                    boolean corner = (x == 0 || x == SPACING) && (z == 0 || z == SPACING);
                    int along = side == SanctuaryLayout.NORTH || side == SanctuaryLayout.SOUTH ? x : z;
                    BlockState state = corner ? (vaultCorner(x, z) ? sealed : bricks) : wall(side);
                    boolean sealedSide = room == Room.VAULT || (locked & side) != 0;
                    if (!corner && (doors & side) != 0 && along >= 5 && along <= 7 && y <= 4) {
                        state = sealedSide ? PikoBlocks.SANCTUARY_DOOR.get().defaultBlockState() : Blocks.AIR.defaultBlockState();
                    } else if (!corner && !sealedSide && (doors & side) != 0 && (along == 4 || along == 8) && y <= 4) {
                        state = PikoBlocks.SANCTUARY_PILLAR.get().defaultBlockState(); // montants de la porte
                    } else if (!corner && !sealedSide && (doors & side) != 0 && along >= 4 && along <= 8 && y == 5) {
                        state = PikoBlocks.CHISELED_SANCTUARY_BRICKS.get().defaultBlockState(); // linteau
                    } else if (!corner && exterior(x, z) && room != Room.VAULT && y >= 3 && y <= 5 && (along == 3 || along == 9)) {
                        state = glass;
                    } else if (state.is(PikoBlocks.SANCTUARY_BRICKS.get()) && hash(roomX + x, floorY + y, roomZ + z) % 9 == 0) {
                        state = PikoBlocks.CRACKED_SANCTUARY_BRICKS.get().defaultBlockState();
                    }
                    b.local(this, x, y, z, state);
                }
                // Creneaux sur le pourtour exterieur
                if (edge && exterior(x, z) && (x + z) % 2 == 0) {
                    b.local(this, x, HEIGHT + 1, z, bricks);
                }
            }
        }
        interior(b, lantern);
    }

    /**
     * Decor interieur commun : piliers dans les angles, corniche de marches renversees sous le plafond, lanternes
     * encastrees dans le plafond (pas dans la chambre forte, dont le plafond doit rester inviolable), lustre au centre
     * et rose ciselee dans le dallage.
     */
    private void interior(Builder b, BlockState lantern) {
        for (int[] c : new int[][] {{1, 1}, {SPACING - 1, 1}, {1, SPACING - 1}, {SPACING - 1, SPACING - 1}}) {
            for (int y = 1; y < HEIGHT; y++) {
                b.local(this, c[0], y, c[1], y == HEIGHT - 1 ? PikoBlocks.CHISELED_SANCTUARY_BRICKS.get().defaultBlockState()
                        : PikoBlocks.SANCTUARY_PILLAR.get().defaultBlockState());
            }
            if (room != Room.VAULT) {
                b.local(this, c[0] == 1 ? 2 : SPACING - 2, HEIGHT, c[1] == 1 ? 2 : SPACING - 2, lantern);
            }
        }
        BlockState stairs = PikoBlocks.SANCTUARY_BRICK_STAIRS.get().defaultBlockState().setValue(StairBlock.HALF, Half.TOP);
        for (int i = 2; i <= SPACING - 2; i++) {
            b.local(this, i, HEIGHT - 1, 1, stairs.setValue(StairBlock.FACING, Direction.NORTH));
            b.local(this, i, HEIGHT - 1, SPACING - 1, stairs.setValue(StairBlock.FACING, Direction.SOUTH));
            b.local(this, 1, HEIGHT - 1, i, stairs.setValue(StairBlock.FACING, Direction.WEST));
            b.local(this, SPACING - 1, HEIGHT - 1, i, stairs.setValue(StairBlock.FACING, Direction.EAST));
        }
        b.local(this, 6, HEIGHT - 1, 6, Blocks.CHAIN.defaultBlockState());
        b.local(this, 6, HEIGHT - 2, 6, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        if (room != Room.GARDEN && room != Room.VAULT) {
            for (int d = -2; d <= 2; d++) {
                b.local(this, 6 + d, 0, 6, PikoBlocks.CHISELED_SANCTUARY_BRICKS.get().defaultBlockState());
                b.local(this, 6, 0, 6 + d, PikoBlocks.CHISELED_SANCTUARY_BRICKS.get().defaultBlockState());
            }
            for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                b.local(this, 6 + c[0], 0, 6 + c[1], PikoBlocks.POLISHED_ASTRAL_STONE.get().defaultBlockState());
            }
        }
    }

    private boolean vaultCorner(int x, int z) {
        int cornerX = gridX() + (x == 0 ? 0 : 1), cornerZ = gridZ() + (z == 0 ? 0 : 1);
        return (cornerX == vaultX || cornerX == vaultX + 1) && (cornerZ == vaultZ || cornerZ == vaultZ + 1);
    }

    private int gridX() {
        return (roomX - (centerX - SanctuaryLayout.SIZE * SPACING / 2)) / SPACING;
    }

    private int gridZ() {
        return (roomZ - (centerZ - SanctuaryLayout.SIZE * SPACING / 2)) / SPACING;
    }

    /**
     * Silhouette de la forteresse : une tour de 3 x 3 coiffee d'un cristal a chaque angle exterieur, et une fleche
     * effilee surmontee d'une lanterne au-dessus de la salle centrale.
     */
    private void towers(Builder b) {
        BlockState bricks = PikoBlocks.SANCTUARY_BRICKS.get().defaultBlockState();
        int last = SanctuaryLayout.SIZE - 1;
        for (int[] c : new int[][] {{0, 0}, {SPACING, 0}, {0, SPACING}, {SPACING, SPACING}}) {
            boolean outerX = (c[0] == 0 && gridX() == 0) || (c[0] == SPACING && gridX() == last);
            boolean outerZ = (c[1] == 0 && gridZ() == 0) || (c[1] == SPACING && gridZ() == last);
            if (!outerX || !outerZ) {
                continue;
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    boolean edge = dx != 0 && dz != 0;
                    for (int y = -1; y <= HEIGHT + 5; y++) {
                        BlockState state = y == HEIGHT + 5 ? PikoBlocks.CHISELED_SANCTUARY_BRICKS.get().defaultBlockState()
                                : edge ? PikoBlocks.SANCTUARY_PILLAR.get().defaultBlockState() : bricks;
                        b.local(this, c[0] + dx, y, c[1] + dz, state);
                    }
                    if ((dx + dz) % 2 != 0 || (dx != 0 && dz != 0)) {
                        b.local(this, c[0] + dx, HEIGHT + 6, c[1] + dz, bricks);
                    }
                }
            }
            b.local(this, c[0], HEIGHT + 6, c[1], PikoBlocks.STELLAR_LANTERN.get().defaultBlockState());
            crystal(b, c[0], HEIGHT + 7, c[1]);
        }
        if (gridX() == SanctuaryLayout.SIZE / 2 && gridZ() == SanctuaryLayout.SIZE / 2) {
            for (int k = 0; k < 10; k++) {
                int half = 3 - k / 3;
                for (int dx = -half; dx <= half; dx++) {
                    for (int dz = -half; dz <= half; dz++) {
                        b.local(this, 6 + dx, HEIGHT + 1 + k, 6 + dz, bricks);
                    }
                }
            }
            b.local(this, 6, HEIGHT + 11, 6, PikoBlocks.STELLAR_LANTERN.get().defaultBlockState());
            crystal(b, 6, HEIGHT + 12, 6);
        }
    }

    /** Ce cote de la salle donne-t-il sur le vide (bord de la forteresse) ? */
    private boolean exterior(int x, int z) {
        int gx = gridX(), gz = gridZ();
        return (z == 0 && gz == 0) || (z == SPACING && gz == SanctuaryLayout.SIZE - 1) || (x == 0 && gx == 0)
                || (x == SPACING && gx == SanctuaryLayout.SIZE - 1);
    }

    // ------------------------------------------------------------------------------------------------ salles

    private void entrance(Builder b) {
        BlockState carpet = Blocks.PURPLE_CARPET.defaultBlockState();
        for (int z = 1; z < SPACING; z++) {
            for (int x = 5; x <= 7; x++) {
                b.local(this, x, 1, z, carpet);
            }
        }
        // Quatre statues de la pretresse des astres veillent sur l'allee
        statue(b, 2, 4, Direction.EAST);
        statue(b, 2, 8, Direction.EAST);
        statue(b, SPACING - 2, 4, Direction.WEST);
        statue(b, SPACING - 2, 8, Direction.WEST);
        // Balcon d'arrivee au sud, avec sa rambarde de murets et deux lanternes
        for (int z = SPACING + 1; z <= SPACING + BALCONY; z++) {
            for (int x = 3; x <= 9; x++) {
                b.local(this, x, 0, z, (x + z) % 2 == 0 ? PikoBlocks.SANCTUARY_BRICKS.get().defaultBlockState()
                        : PikoBlocks.POLISHED_ASTRAL_STONE.get().defaultBlockState());
                b.local(this, x, -1, z, PikoBlocks.ASTRAL_STONE.get().defaultBlockState());
                for (int y = 1; y <= 4; y++) {
                    b.local(this, x, y, z, Blocks.AIR.defaultBlockState());
                }
                if (rail(x, z)) {
                    b.local(this, x, 1, z, railState(x, z));
                }
            }
        }
        b.local(this, 3, 2, SPACING + BALCONY, PikoBlocks.STELLAR_LANTERN.get().defaultBlockState());
        b.local(this, 9, 2, SPACING + BALCONY, PikoBlocks.STELLAR_LANTERN.get().defaultBlockState());
        crystal(b, 2, 1, 2);
        crystal(b, 10, 1, 2);
    }

    private void guard(Builder b) {
        pillars(b);
        b.local(this, 6, 1, 6, PikoBlocks.SANCTUARY_BRICKS.get().defaultBlockState());
        spawner(b, 6, 2, 6);
        if (b.random.nextInt(2) == 0) {
            chest(b, 2, 1, 10, Direction.NORTH, LOOT);
        }
    }

    private void garden(Builder b, WorldGenLevel level, BoundingBox chunkBox) {
        BlockState grass = PikoBlocks.STELLAR_GRASS.get().defaultBlockState();
        for (int x = 1; x < SPACING; x++) {
            for (int z = 1; z < SPACING; z++) {
                b.local(this, x, 0, z, grass);
                int r = b.random.nextInt(12);
                if (r == 0) {
                    b.local(this, x, 1, z, PikoBlocks.COMET_FLOWER.get().defaultBlockState());
                } else if (r == 1) {
                    b.local(this, x, 1, z, PikoBlocks.MOON_BLOOM.get().defaultBlockState());
                } else if (r <= 4) {
                    b.local(this, x, 1, z, PikoBlocks.STAR_GRASS.get().defaultBlockState());
                } else if (r == 5 && (x < 4 || x > 8)) {
                    crystal(b, x, 1, z);
                }
                // Vignes d'aurore accrochees au plafond, ici et la
                int hash = hash(roomX + x, floorY, roomZ + z);
                if (hash % 11 == 0 && x > 1 && x < SPACING - 1 && z > 1 && z < SPACING - 1 && !(x >= 5 && x <= 7 && z >= 5 && z <= 7)) {
                    int length = 1 + (hash / 11) % 3;
                    for (int k = 1; k <= length; k++) {
                        b.local(this, x, HEIGHT - k, z, PikoBlocks.AURORA_VINES.get().defaultBlockState()
                                .setValue(AuroraVinesBlock.TIP, k == length));
                    }
                }
            }
        }
        // Bassin au centre
        for (int x = 5; x <= 7; x++) {
            for (int z = 5; z <= 7; z++) {
                b.local(this, x, 0, z, Blocks.WATER.defaultBlockState());
                b.local(this, x, 1, z, Blocks.AIR.defaultBlockState());
                b.local(this, x, -1, z, PikoBlocks.ASTRAL_BRICKS.get().defaultBlockState());
            }
        }
        statue(b, 6, 9, Direction.NORTH);
        // Deux lapins lunaires vivent ici
        for (int i = 0; i < 2; i++) {
            BlockPos pos = new BlockPos(roomX + 3 + i * 6, floorY + 1, roomZ + 3);
            if (chunkBox.isInside(pos)) {
                var rabbit = PikoEntities.MOON_RABBIT.get().create(level.getLevel());
                if (rabbit != null) {
                    rabbit.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, b.random.nextFloat() * 360, 0);
                    rabbit.setPersistenceRequired();
                    rabbit.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
                    level.addFreshEntityWithPassengers(rabbit);
                }
            }
        }
    }

    private void library(Builder b) {
        for (int x = 1; x < SPACING; x++) {
            for (int y = 1; y <= 4; y++) {
                if (x < 5 || x > 7) {
                    b.local(this, x, y, 1, Blocks.BOOKSHELF.defaultBlockState());
                    b.local(this, x, y, SPACING - 1, Blocks.BOOKSHELF.defaultBlockState());
                }
            }
        }
        for (int z = 2; z < SPACING - 1; z++) {
            for (int y = 1; y <= 4; y++) {
                if (z < 5 || z > 7) {
                    b.local(this, 1, y, z, Blocks.BOOKSHELF.defaultBlockState());
                    b.local(this, SPACING - 1, y, z, Blocks.BOOKSHELF.defaultBlockState());
                }
            }
        }
        b.local(this, 6, 1, 6, Blocks.ENCHANTING_TABLE.defaultBlockState());
        b.local(this, 8, 1, 4, PikoBlocks.ORRERY.get().defaultBlockState().setValue(DecorBlock.FACING, Direction.SOUTH));
        b.local(this, 4, 1, 4, PikoBlocks.TELESCOPE.get().defaultBlockState().setValue(DecorBlock.FACING, Direction.SOUTH));
        b.local(this, 4, 1, 8, Blocks.LECTERN.defaultBlockState());
        chest(b, 8, 1, 8, Direction.WEST, LOOT);
    }

    private void keyRoom(Builder b) {
        pillars(b);
        spawner(b, 2, 1, 2);
        spawner(b, SPACING - 2, 1, 2);
        b.local(this, 6, 1, 6, PikoBlocks.SANCTUARY_BRICKS.get().defaultBlockState());
        chest(b, 6, 2, 6, Direction.SOUTH, KEY_LOOT);
        crystal(b, 5, 1, 6);
        crystal(b, 7, 1, 6);
    }

    private void vault(Builder b) {
        BlockState celestium = PikoBlocks.CELESTIUM_BLOCK.get().defaultBlockState();
        for (int x = 4; x <= 8; x++) {
            for (int z = 4; z <= 8; z++) {
                b.local(this, x, 1, z, (x == 4 || x == 8 || z == 4 || z == 8) ? celestium : PikoBlocks.SANCTUARY_BRICKS.get().defaultBlockState());
            }
        }
        b.local(this, 6, 2, 6, PikoBlocks.STELLAR_LANTERN.get().defaultBlockState());
        chest(b, 5, 2, 6, Direction.WEST, VAULT_LOOT);
        chest(b, 7, 2, 6, Direction.EAST, VAULT_LOOT);
        for (int[] c : new int[][] {{2, 2}, {10, 2}, {2, 10}, {10, 10}}) {
            b.local(this, c[0], 1, c[1], celestium);
            crystal(b, c[0], 2, c[1]);
        }
        statue(b, 2, 6, Direction.EAST);
        statue(b, SPACING - 2, 6, Direction.WEST);
    }

    // ------------------------------------------------------------------------------------------------ details

    private void pillars(Builder b) {
        for (int[] c : new int[][] {{3, 3}, {9, 3}, {3, 9}, {9, 9}}) {
            for (int y = 1; y < HEIGHT; y++) {
                BlockState state = y == 1 ? PikoBlocks.POLISHED_ASTRAL_STONE.get().defaultBlockState()
                        : y == HEIGHT - 1 ? PikoBlocks.CHISELED_SANCTUARY_BRICKS.get().defaultBlockState()
                        : PikoBlocks.SANCTUARY_PILLAR.get().defaultBlockState();
                b.local(this, c[0], y, c[1], state);
            }
        }
    }

    /** Statue de la pretresse des astres (deux blocs de haut), tournee vers la direction donnee. */
    private void statue(Builder b, int x, int z, Direction facing) {
        BlockState lower = PikoBlocks.STAR_STATUE.get().defaultBlockState().setValue(DecorBlock.FACING, facing);
        b.local(this, x, 1, z, lower);
        b.local(this, x, 2, z, lower.setValue(TallDecorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** La rambarde du balcon : les deux cotes et le bord sud, ouvert au milieu. */
    private static boolean rail(int x, int z) {
        if (z <= SPACING || z > SPACING + BALCONY || x < 3 || x > 9) {
            return false;
        }
        return x == 3 || x == 9 || (z == SPACING + BALCONY && (x < 5 || x > 7));
    }

    /** Muret de rambarde raccorde a ses voisins (calcule d'apres le plan : la piece peut deborder sur deux troncons). */
    private static BlockState railState(int x, int z) {
        boolean north = rail(x, z - 1) || z - 1 == SPACING, south = rail(x, z + 1), west = rail(x - 1, z), east = rail(x + 1, z);
        int links = (north ? 1 : 0) + (south ? 1 : 0) + (west ? 1 : 0) + (east ? 1 : 0);
        boolean straight = links == 2 && ((north && south) || (west && east));
        return PikoBlocks.SANCTUARY_BRICK_WALL.get().defaultBlockState()
                .setValue(WallBlock.NORTH_WALL, north ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.SOUTH_WALL, south ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.WEST_WALL, west ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.EAST_WALL, east ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.UP, !straight);
    }

    /** Hasard fixe par position : la meme decision quel que soit le troncon qui pose le bloc. */
    private static int hash(int x, int y, int z) {
        return (int) Math.floorMod(Mth.getSeed(x, y, z) >>> 16, 1_000_003L);
    }

    private void crystal(Builder b, int x, int y, int z) {
        b.local(this, x, y, z, PikoBlocks.SKY_CRYSTAL.get().defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
    }

    private void spawner(Builder b, int x, int y, int z) {
        BlockPos pos = new BlockPos(roomX + x, floorY + y, roomZ + z);
        if (b.chunkBox.isInside(pos)) {
            b.level.setBlock(pos, Blocks.SPAWNER.defaultBlockState(), 2);
            if (b.level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner) {
                spawner.setEntityId(PikoEntities.SENTINEL.get(), b.random);
            }
        }
    }

    private void chest(Builder b, int x, int y, int z, Direction facing, ResourceKey<LootTable> loot) {
        BlockPos pos = new BlockPos(roomX + x, floorY + y, roomZ + z);
        if (b.chunkBox.isInside(pos)) {
            b.level.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
            RandomizableContainer.setBlockEntityLootTable(b.level, b.random, pos, loot);
        }
    }

    /** Pose de blocs limitee au troncon en cours de generation. */
    private record Builder(WorldGenLevel level, BoundingBox chunkBox, RandomSource random) {
        void set(int x, int y, int z, BlockState state) {
            BlockPos pos = new BlockPos(x, y, z);
            if (chunkBox.isInside(pos)) {
                level.setBlock(pos, state, 2);
            }
        }

        void local(SanctuaryRoom room, int x, int y, int z, BlockState state) {
            set(room.roomX + x, room.floorY + y, room.roomZ + z, state);
        }
    }
}

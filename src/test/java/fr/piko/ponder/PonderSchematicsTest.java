package fr.piko.ponder;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import fr.piko.api.storage.NetworkBlock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import org.junit.jupiter.api.Test;

/**
 * Les schemas des tutos Ponder (generes par script) disent vrai : chaque bloc existe, chaque propriete existe
 * sur ce bloc et sa valeur est legale. Sinon Ponder montre un bloc vide, ou plante a l'ouverture de la scene.
 */
class PonderSchematicsTest {
    static final Path DIR = schematicsDir();

    /** Schemas dont la scene n'est inscrite que si Create est charge (PikoPonderPlugin, ModList.get().isLoaded("create")). */
    static final Set<String> CREATE_ONLY = Set.of("kinetic_dynamo", "electric_motor");

    @Test
    void autocraftScenesExist() {
        for (String name : List.of("fournisseur", "grappe", "assembleur", "mainteneur")) {
            assertTrue(Files.isRegularFile(DIR.resolve(name + ".nbt")), name);
        }
    }

    @Test
    void everySchematicStateExists() throws IOException {
        // Create n'est pas sur le classpath des tests : ses blocs, et ceux de Piko qui en dependent, n'existent alors pas
        boolean create = BuiltInRegistries.BLOCK.containsKey(ResourceLocation.fromNamespaceAndPath("create", "shaft"));
        List<String> failures = new ArrayList<>();
        int checked = 0;
        for (Path file : schematics()) {
            if (!create && CREATE_ONLY.contains(name(file))) {
                continue;
            }
            checked++;
            for (Tag entry : palette(file)) {
                checkState(file, (CompoundTag) entry, failures);
            }
        }
        assertTrue(checked > 0, "aucun schema lu dans " + DIR);
        if (!failures.isEmpty()) {
            fail(String.join("\n", failures));
        }
    }

    @Test
    void createOnlySchematicsAreListed() throws IOException {
        for (Path file : schematics()) {
            for (Tag entry : palette(file)) {
                String block = ((CompoundTag) entry).getString("Name");
                if (block.startsWith("create:")) {
                    assertTrue(CREATE_ONLY.contains(name(file)),
                            file + " : le bloc " + block + " n'existe qu'avec Create, le schema doit etre dans CREATE_ONLY");
                }
            }
        }
    }

    /** Les cables d'energie : ils relient une batterie a ce qu'elle alimente, de proche en proche. */
    static final Set<String> ENERGY_CABLES = Set.of("piko:copper_cable", "piko:steel_cable", "piko:cosmic_cable");
    static final Set<String> BATTERIES = Set.of("piko:basic_battery", "piko:advanced_battery", "piko:cosmic_battery");

    /**
     * Un tuto qui montre un bloc a energie allume montre aussi d'ou elle vient. L'ordinateur central (20 FE/t) a la sienne : une batterie dont
     * la face de sortie le touche, ou un cable d'energie qui le touche et mene a elle. Le processeur et le coeur l'ont comme lui, ou par le
     * reseau ({@code NetworkEnergy}) : des blocs du reseau qui les menent a un ordinateur alimente. Le coeur ne compte que s'il est forme (le
     * second coeur de {@code grappe}, qui eteint la grappe, reste sombre).
     */
    @Test
    void ownEnergyBlocksHaveAFedEnergySource() throws IOException {
        List<String> failures = new ArrayList<>();
        int checked = 0;
        for (Path file : schematics()) {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
            Map<BlockPos, CompoundTag> blocks = new HashMap<>();
            for (Tag entry : root.getList("blocks", Tag.TAG_COMPOUND)) {
                CompoundTag block = (CompoundTag) entry;
                ListTag pos = block.getList("pos", Tag.TAG_INT);
                blocks.put(new BlockPos(pos.getInt(0), pos.getInt(1), pos.getInt(2)), palette.getCompound(block.getInt("state")));
            }
            for (Map.Entry<BlockPos, CompoundTag> entry : blocks.entrySet()) {
                String name = entry.getValue().getString("Name");
                CompoundTag properties = entry.getValue().getCompound("Properties");
                boolean controller = name.equals("piko:storage_controller");
                boolean unit = name.equals("piko:crafting_processor")
                        || (name.equals("piko:crafting_core") && properties.getString("formed").equals("true"));
                if (!controller && !unit) {
                    continue;
                }
                checked++;
                if (!fed(blocks, entry.getKey()) && !(unit && fedByTheNetwork(blocks, entry.getKey()))) {
                    failures.add(file.getFileName() + " : " + name + " en " + entry.getKey().toShortString()
                            + " n'a ni batterie, ni cable d'energie, ni reseau alimente qui l'alimente");
                }
            }
        }
        assertTrue(checked >= 7, "ordinateurs, processeur et coeur des tutos du stockage et de l'autocraft : " + checked);
        if (!failures.isEmpty()) {
            fail(String.join("\n", failures));
        }
    }

    /** Une batterie sort vers {@code target}, directement ou par les cables d'energie qui le touchent. */
    private static boolean fed(Map<BlockPos, CompoundTag> blocks, BlockPos target) {
        Set<BlockPos> reached = new HashSet<>(Set.of(target));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(target));
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                CompoundTag state = blocks.get(next);
                if (state == null) {
                    continue;
                }
                String name = state.getString("Name");
                Direction facing = Direction.byName(state.getCompound("Properties").getString("facing"));
                if (BATTERIES.contains(name) && facing != null && next.relative(facing).equals(pos)) {
                    return true;
                }
                if (ENERGY_CABLES.contains(name) && reached.add(next)) {
                    open.add(next);
                }
            }
        }
        return false;
    }

    /** Des blocs du reseau de stockage menent de {@code unit} a un ordinateur central alimente par une batterie ou un cable d'energie. */
    private static boolean fedByTheNetwork(Map<BlockPos, CompoundTag> blocks, BlockPos unit) {
        Set<BlockPos> reached = new HashSet<>(Set.of(unit));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(unit));
        while (!open.isEmpty()) {
            BlockPos pos = open.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                CompoundTag state = blocks.get(next);
                if (state == null || reached.contains(next)) {
                    continue;
                }
                ResourceLocation id = ResourceLocation.tryParse(state.getString("Name"));
                if (id == null || !(BuiltInRegistries.BLOCK.get(id) instanceof NetworkBlock)) {
                    continue;
                }
                if (state.getString("Name").equals("piko:storage_controller") && fed(blocks, next)) {
                    return true;
                }
                reached.add(next);
                open.add(next);
            }
        }
        return false;
    }

    /** Un etat de la palette : le bloc, puis chacune de ses proprietes. Les ecarts s'ajoutent a {@code failures}, avec le fichier. */
    private static void checkState(Path file, CompoundTag state, List<String> failures) {
        String name = state.getString("Name");
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) {
            failures.add(file + " : le bloc " + name + " n'existe pas");
            return;
        }
        Block block = BuiltInRegistries.BLOCK.get(id);
        CompoundTag properties = state.getCompound("Properties");
        for (String key : properties.getAllKeys()) {
            Property<?> property = block.getStateDefinition().getProperty(key);
            if (property == null) {
                failures.add(file + " : le bloc " + name + " n'a pas de propriete " + key);
            } else if (property.getValue(properties.getString(key)).isEmpty()) {
                failures.add(file + " : le bloc " + name + ", propriete " + key + " : la valeur " + properties.getString(key) + " n'existe pas");
            }
        }
    }

    /**
     * Les schemas se lisent sur disque. Le dossier de travail des tests n'est pas la racine du projet (c'est build/minecraft-junit) :
     * on remonte jusqu'au dossier qui contient src/main/resources.
     */
    private static Path schematicsDir() {
        Path relative = Path.of("src/main/resources/assets/piko/ponder");
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            if (Files.isDirectory(dir.resolve(relative))) {
                return dir.resolve(relative);
            }
        }
        throw new IllegalStateException(relative + " introuvable depuis " + Path.of("").toAbsolutePath());
    }

    private static List<Path> schematics() throws IOException {
        try (Stream<Path> files = Files.list(DIR)) {
            return files.filter(path -> path.getFileName().toString().endsWith(".nbt")).sorted().toList();
        }
    }

    private static String name(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.length() - ".nbt".length());
    }

    private static List<Tag> palette(Path file) throws IOException {
        return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getList("palette", Tag.TAG_COMPOUND);
    }
}

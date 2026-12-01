package fr.pikofarm.ponder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import org.junit.jupiter.api.Test;

/**
 * Les tutos 3D de PikoFarm : huit scenes, chacune avec son schema (generes par script) et ses textes dans
 * les deux langues ; chaque bloc des schemas existe et chaque propriete a une valeur legale, sinon Ponder montre un trou ou plante.
 */
class FarmPonderSchematicsTest {
    static final Set<String> SCENES = Set.of("laboratoire", "recherche", "modules", "industrie", "chambre_fusion", "fabricateur",
            "reacteur_pikoium", "usine");

    @Test
    void everySceneHasItsSchematic() throws IOException {
        assertEquals(new TreeSet<>(SCENES), new TreeSet<>(FarmPonderTexts.STORIES.keySet()), "les huit scenes ont leurs textes");
        Set<String> files;
        try (Stream<Path> list = Files.list(dir("src/main/resources/assets/pikofarm/ponder"))) {
            files = list.map(path -> path.getFileName().toString()).filter(name -> name.endsWith(".nbt"))
                    .map(name -> name.substring(0, name.length() - 4)).collect(Collectors.toCollection(TreeSet::new));
        }
        assertEquals(new TreeSet<>(SCENES), files, "un schema par scene, et rien d'autre");
    }

    @Test
    void everySchematicStateExists() throws IOException {
        List<String> failures = new ArrayList<>();
        for (String scene : SCENES) {
            Path file = dir("src/main/resources/assets/pikofarm/ponder").resolve(scene + ".nbt");
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            for (Tag entry : root.getList("palette", Tag.TAG_COMPOUND)) {
                check(scene, (CompoundTag) entry, failures);
            }
        }
        if (!failures.isEmpty()) {
            fail(String.join("\n", failures));
        }
    }

    @Test
    void everySceneHasTextsInBothLanguages() throws IOException {
        for (String locale : new String[] {"fr_fr", "en_us"}) {
            JsonObject lang = JsonParser.parseString(Files.readString(dir("src/generated/resources/assets/pikofarm/lang")
                    .resolve(locale + ".json"))).getAsJsonObject();
            assertTrue(lang.has("pikofarm.ponder.tag.pikofarm") && lang.has("pikofarm.ponder.tag.pikofarm.description"), locale + " : le tag");
            FarmPonderTexts.STORIES.forEach((scene, story) -> {
                assertTrue(lang.has("pikofarm.ponder." + scene + ".header"), locale + " : titre de " + scene);
                assertTrue(story.lines().size() >= 4, scene + " : au moins quatre bulles");
                for (int i = 1; i <= story.lines().size(); i++) {
                    assertTrue(lang.has("pikofarm.ponder." + scene + ".text_" + i), locale + " : " + scene + " bulle " + i);
                }
                String all = story.lines().stream().map(line -> line.fr() + " " + line.en()).collect(Collectors.joining(" ")).toLowerCase();
                assertTrue(!all.contains("carte tuto") && !all.contains("tutorial map"), scene + " : jamais la carte tutoriel");
            });
        }
    }

    /** Ponder lit ses bulles par I18n.get, qui passe le texte a String.format : un % seul y affiche « Format error ». */
    @Test
    void ponderTextsSurviveI18nFormatting() throws IOException {
        List<String> failures = new ArrayList<>();
        for (String locale : new String[] {"fr_fr", "en_us"}) {
            JsonObject lang = JsonParser.parseString(Files.readString(dir("src/generated/resources/assets/pikofarm/lang")
                    .resolve(locale + ".json"))).getAsJsonObject();
            for (String key : lang.keySet()) {
                if (key.startsWith("pikofarm.ponder.")) {
                    String text = lang.get(key).getAsString();
                    try {
                        String.format(text);
                    } catch (java.util.IllegalFormatException e) {
                        failures.add(locale + " " + key + " : " + text);
                    }
                }
            }
        }
        if (!failures.isEmpty()) {
            fail(String.join("\n", failures));
        }
    }

    private static void check(String scene, CompoundTag state, List<String> failures) {
        String name = state.getString("Name");
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) {
            failures.add(scene + " : le bloc " + name + " n'existe pas");
            return;
        }
        Block block = BuiltInRegistries.BLOCK.get(id);
        CompoundTag properties = state.getCompound("Properties");
        for (String key : properties.getAllKeys()) {
            Property<?> property = block.getStateDefinition().getProperty(key);
            if (property == null) {
                failures.add(scene + " : le bloc " + name + " n'a pas de propriete " + key);
            } else if (property.getValue(properties.getString(key)).isEmpty()) {
                failures.add(scene + " : " + name + ", " + key + " = " + properties.getString(key) + " n'existe pas");
            }
        }
    }

    /** Le dossier de travail des tests n'est pas la racine de l'addon : on remonte jusqu'au dossier qui contient {@code relative}. */
    private static Path dir(String relative) {
        Path project = Path.of(System.getProperty("pikofarm.projectDir", "."));
        if (Files.isDirectory(project.resolve(relative))) {
            return project.resolve(relative);
        }
        for (Path d = Path.of("").toAbsolutePath(); d != null; d = d.getParent()) {
            if (Files.isDirectory(d.resolve(relative))) {
                return d.resolve(relative);
            }
        }
        throw new IllegalStateException(relative + " introuvable");
    }
}

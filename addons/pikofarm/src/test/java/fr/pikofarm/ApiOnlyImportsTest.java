package fr.pikofarm;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** L'addon ne parle a Piko que par son API : aucune importation de fr.piko hors de fr.piko.api. */
class ApiOnlyImportsTest {
    @Test
    void addonImportsOnlyPikoApi() throws IOException {
        Path sources = Path.of(System.getProperty("pikofarm.projectDir", "."), "src", "main", "java");
        assertTrue(Files.isDirectory(sources), "sources introuvables : " + sources.toAbsolutePath());
        List<String> faults = new ArrayList<>();
        try (Stream<Path> files = Files.walk(sources)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                List<String> lines = Files.readAllLines(file);
                for (int i = 0; i < lines.size(); i++) {
                    String line = lines.get(i).trim();
                    boolean piko = line.startsWith("import fr.piko.") || line.startsWith("import static fr.piko.");
                    boolean api = line.startsWith("import fr.piko.api.") || line.startsWith("import static fr.piko.api.");
                    if (piko && !api) {
                        faults.add(sources.relativize(file) + ":" + (i + 1) + " " + line);
                    }
                }
            }
        }
        assertTrue(faults.isEmpty(), "importations hors de l'API : " + faults);
    }
}

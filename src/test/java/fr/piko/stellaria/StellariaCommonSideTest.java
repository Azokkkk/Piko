package fr.piko.stellaria;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Le code commun de Stellaria (src/main/java/fr/piko/stellaria, lu dans les sources) ne nomme aucune classe du client (fr.piko.client) :
 * ni import, ni nom complet. Aujourd'hui, javac recopie une constante du client et le serveur dedie ne la charge jamais ; mais la premiere
 * constante non finale, ou le premier appel vers elle, le ferait planter au chargement de l'entite. Les durees d'animation vivent donc
 * cote commun (Chronarch, StarDevourer, VoidEater), et la geometrie du client les relit.
 */
class StellariaCommonSideTest {
    /** Un nom de classe du client, hors commentaires. */
    private static final Pattern CLIENT = Pattern.compile("\\bfr\\.piko\\.client\\.[\\w.]*");
    /** Les commentaires de bloc (Javadoc compris) et de fin de ligne : un {@code @link} ou une phrase qui nomme le client ne compte pas. */
    private static final Pattern COMMENTS = Pattern.compile("/\\*.*?\\*/|//[^\\n]*", Pattern.DOTALL);

    @Test
    void commonStellariaCodeNamesNoClientClass() throws IOException {
        Path root = sources();
        List<String> faults = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                String code = COMMENTS.matcher(Files.readString(file, StandardCharsets.UTF_8)).replaceAll(" ");
                Matcher client = CLIENT.matcher(code);
                while (client.find()) {
                    faults.add(root.relativize(file) + " : " + client.group());
                }
            }
        }
        assertTrue(faults.isEmpty(), faults.size() + " classe(s) du client nommee(s) par le code commun :\n" + String.join("\n", faults));
    }

    /**
     * Les sources se lisent sur disque. Le dossier de travail des tests n'est pas la racine du projet (c'est build/minecraft-junit) : on
     * remonte jusqu'au dossier qui contient src/main/java/fr/piko/stellaria.
     */
    private static Path sources() {
        Path relative = Path.of("src/main/java/fr/piko/stellaria");
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            if (Files.isDirectory(dir.resolve(relative))) {
                return dir.resolve(relative);
            }
        }
        throw new IllegalStateException(relative + " introuvable depuis " + Path.of("").toAbsolutePath());
    }
}

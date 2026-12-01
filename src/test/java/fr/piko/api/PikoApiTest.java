package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Opcodes;
import org.junit.jupiter.api.Test;

/** Le socle de l'API : sa version, la meme que celle declaree dans neoforge.mods.toml, et l'espace de noms de ses identifiants. */
class PikoApiTest {
    private static String read(String path) throws IOException {
        try (InputStream in = PikoApiTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path + " introuvable sur le classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void versionMatchesModsToml() throws IOException {
        String toml = read("/META-INF/neoforge.mods.toml");
        assertTrue(toml.contains("apiVersion=\"" + PikoApi.VERSION + "\""), toml);
    }

    @Test
    void versionIsThisLot() {
        // tranche 5 des boss : la table du Devoreur d'etoiles (PikoBossRewards.STAR_DEVOURER)
        assertEquals("0.21.0", PikoApi.VERSION);
    }

    @Test
    void starDevourerRewardTableExists() {
        assertEquals(PikoApi.id("boss_rewards/star_devourer"), fr.piko.api.boss.PikoBossRewards.STAR_DEVOURER.location());
    }

    @Test
    void idUsesPikoNamespace() {
        assertEquals(ResourceLocation.fromNamespaceAndPath("piko", "codex_chapter"), PikoApi.id("codex_chapter"));
    }

    /** Les valeurs constantes (attribut ConstantValue) des champs d'une classe : javac les recopie dans le code des appelants. */
    private static Map<String, Object> constants(Class<?> type) throws IOException {
        Map<String, Object> out = new HashMap<>();
        try (InputStream in = type.getResourceAsStream(type.getSimpleName() + ".class")) {
            assertNotNull(in, type.getName());
            new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                    if (value != null) {
                        out.put(name, value);
                    }
                    return null;
                }
            }, ClassReader.SKIP_CODE);
        }
        return out;
    }

    @Test
    void versionAndActsAreReadAtRuntime() throws IOException {
        // un addon compile contre l'API 0.1.0 doit lire la version de l'API installee, pas une copie figee a sa compilation
        assertNull(constants(PikoApi.class).get("VERSION"));
        assertNull(constants(fr.piko.api.codex.CodexChapter.class).get("ACTS"));
    }
}

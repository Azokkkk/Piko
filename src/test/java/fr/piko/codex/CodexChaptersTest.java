package fr.piko.codex;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import fr.piko.api.PikoApi;
import fr.piko.api.codex.CodexChapter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

/**
 * Les chapitres du Codex : identifiants uniques, actes dans l'ordre, chapitres de l'autocraft a leur place, textes dans les deux langues
 * (lus dans les fichiers generes : un {@code runData} avant), et une liste qui tient dans le cadre.
 */
class CodexChaptersTest {
    private static List<Map.Entry<ResourceLocation, CodexChapter>> chapters() {
        return CodexChapters.ordered();
    }

    private static List<String> ids() {
        return chapters().stream().map(e -> e.getKey().getPath()).toList();
    }

    private static JsonObject lang(String code) throws IOException {
        try (InputStream in = CodexChaptersTest.class.getResourceAsStream("/assets/piko/lang/" + code + ".json")) {
            assertNotNull(in, code + ".json : lancer runData d'abord");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    @Test
    void idsAreUnique() {
        Set<String> seen = new HashSet<>();
        for (String id : ids()) {
            assertTrue(seen.add(id), "deux chapitres portent l'id " + id);
        }
    }

    @Test
    void actsAscendAndAutocraftChaptersArePlaced() {
        int act = 0;
        for (var entry : chapters()) {
            CodexChapter chapter = entry.getValue();
            assertTrue(chapter.act() >= act, entry.getKey() + " (acte " + chapter.act() + ") ne peut pas suivre l'acte " + act);
            assertTrue(chapter.act() >= 1 && chapter.act() <= CodexChapters.ACTS, entry.getKey() + " : acte " + chapter.act() + " hors de 1.." + CodexChapters.ACTS);
            act = chapter.act();
        }
        List<String> ids = ids();
        assertEquals(ids.indexOf("storage") + 1, ids.indexOf("autocraft"), "autocraft suit storage");
        assertEquals(ids.indexOf("chemistry") + 1, ids.indexOf("crafting_cpu"), "crafting_cpu suit chemistry");
        assertEquals(2, chapters().get(ids.indexOf("autocraft")).getValue().act(), "autocraft est du palier du circuit avance : acte 2");
        assertEquals(3, chapters().get(ids.indexOf("crafting_cpu")).getValue().act(), "crafting_cpu est de l'acte 3");
    }

    @Test
    void everyChapterHasTextInBothLanguages() throws IOException {
        for (String code : List.of("fr_fr", "en_us")) {
            JsonObject lang = lang(code);
            for (String id : ids()) {
                for (String part : List.of("title", "text")) {
                    String key = "codex.piko." + id + "." + part;
                    assertTrue(lang.has(key), code + " : la cle " + key + " existe");
                    assertFalse(lang.get(key).getAsString().isBlank(), code + " : " + key + " n'est pas vide");
                }
            }
        }
    }

    /** Les guillemets francais « » n'ont rien a faire dans un texte anglais du Codex : on y met des guillemets droits. */
    @Test
    void englishChapterTextsHaveNoFrenchQuotes() throws IOException {
        JsonObject lang = lang("en_us");
        for (String id : ids()) {
            for (String part : List.of("title", "text")) {
                String key = "codex.piko." + id + "." + part;
                String value = lang.get(key).getAsString();
                assertFalse(value.contains("\u00ab") || value.contains("\u00bb"), "en_us : " + key + " porte des guillemets francais : " + value);
            }
        }
    }

    @Test
    void listFitsInPanel() {
        assertTrue(CodexChapters.listBottom(chapters()) <= CodexChapters.PANEL_H - 8, "liste " + CodexChapters.listBottom(chapters()));
    }

    /** Le cadre, liste elargie comprise, tient sur un ecran de 427 pixels d'interface (854 x 480 a l'echelle 2), et le texte garde sa largeur. */
    @Test
    void panelFitsASmallScreenAndTheTextColumnKeepsItsWidth() {
        assertTrue(CodexChapters.PANEL_W <= 427, "cadre " + CodexChapters.PANEL_W);
        assertEquals(242, CodexChapters.TEXT_W, "la colonne du texte etait de 242 pixels avant l'elargissement de la liste");
    }

    /** Le dessin et le clic lisent la meme position de ligne : elles montent d'une ligne, d'une ligne plus un titre d'acte, et finissent a listBottom. */
    @Test
    void rowsFollowTheListLayout() {
        var list = chapters();
        int count = list.size();
        assertEquals(CodexChapters.LIST_TOP + CodexChapters.ACT_GAP, CodexChapters.rowTop(list, 0), "la premiere ligne suit le titre de son acte");
        for (int i = 1; i < count; i++) {
            boolean newAct = list.get(i).getValue().act() != list.get(i - 1).getValue().act();
            int step = CodexChapters.rowTop(list, i) - CodexChapters.rowTop(list, i - 1);
            assertEquals(CodexChapters.ROW + (newAct ? CodexChapters.ACT_GAP : 0), step, "pas avant " + list.get(i).getKey());
        }
        assertEquals(CodexChapters.listBottom(list), CodexChapters.rowTop(list, count - 1) + CodexChapters.ROW, "la derniere ligne finit au bas de la liste");
    }

    /** Le registre rend les 19 chapitres de Piko, tous sous l'espace de noms piko, dans l'ordre d'avant l'API. */
    @Test
    void sameChaptersSameOrderAsBefore() {
        assertEquals(List.of("start", "energy", "pikocat", "pipes", "machines", "storage", "autocraft", "gadgets", "forge", "tools",
                "altar", "armor", "chemistry", "crafting_cpu", "reactor", "teleporters", "stellaria", "sanctuary", "compat"), ids());
        assertTrue(chapters().stream().allMatch(e -> e.getKey().getNamespace().equals("piko")));
    }

    @Test
    void textKeysUnchanged() {
        assertEquals("codex.piko.autocraft.title", CodexChapter.titleKey(PikoApi.id("autocraft")));
        assertEquals("codex.piko.autocraft.text", CodexChapter.textKey(PikoApi.id("autocraft")));
    }

    /** Un acte hors de 1..5 est refuse a la construction, pas range en silence en fin de liste. */
    @Test
    void actOutOfRangeRejected() {
        assertThrows(IllegalArgumentException.class, () -> new CodexChapter(0, 0, () -> Items.STONE));
        assertThrows(IllegalArgumentException.class, () -> new CodexChapter(6, 0, () -> Items.STONE));
    }

    /** Deux chapitres de meme acte et meme ordre : l'identifiant departage, quel que soit l'ordre de depart. */
    @Test
    void tieBrokenById() {
        var a = Map.entry(ResourceLocation.parse("aaa:x"), new CodexChapter(2, 5, () -> Items.STONE));
        var b = Map.entry(ResourceLocation.parse("bbb:x"), new CodexChapter(2, 5, () -> Items.STONE));
        assertEquals(List.of(a, b), CodexChapters.sort(List.of(b, a)));
        assertEquals(List.of(a, b), CodexChapters.sort(List.of(a, b)));
    }

    /** CodexScreen.open("autocraft") passe un nom nu : il designe le chapitre de Piko. */
    @Test
    void openByBareIdResolvesToPiko() {
        assertEquals(PikoApi.id("autocraft"), CodexChapters.resolve("autocraft"));
        assertEquals(ResourceLocation.parse("pikofarm:lab"), CodexChapters.resolve("pikofarm:lab"));
    }

    @Test
    void noScrollWhenListFits() {
        // 19 chapitres : 263 px pour 264 disponibles, la liste ne defile pas
        assertEquals(0, CodexChapters.maxListScroll(chapters()));
    }

    @Test
    void scrollWhenListOverflows() {
        var list = new ArrayList<>(chapters());
        list.add(Map.entry(ResourceLocation.parse("pikofarm:lab"), new CodexChapter(4, 1000, () -> Items.STONE)));
        list.add(Map.entry(ResourceLocation.parse("pikofarm:fusion"), new CodexChapter(4, 1010, () -> Items.STONE)));
        var sorted = CodexChapters.sort(list);
        assertEquals(CodexChapters.listBottom(sorted) - CodexChapters.LIST_BOTTOM_LIMIT, CodexChapters.maxListScroll(sorted));
        assertTrue(CodexChapters.maxListScroll(sorted) > 0);
        assertEquals(0, CodexChapters.clampListScroll(sorted, -5));
        assertEquals(CodexChapters.maxListScroll(sorted), CodexChapters.clampListScroll(sorted, 10_000));
    }

    @Test
    void textArgsComeFromTheAddon() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monaddon", "args_ok");
        fr.piko.api.client.CodexTextArgs.register(id, () -> new Object[] {"K"});
        assertEquals(1, CodexChapters.textArgs(id).length);
    }

    @Test
    void textArgsOfAFaultyAddonAreEmpty() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monaddon", "args_boom");
        fr.piko.api.client.CodexTextArgs.register(id, () -> {
            throw new IllegalStateException("boom");
        });
        assertEquals(0, CodexChapters.textArgs(id).length);
    }

    @Test
    void textArgsMissingADependencyAreEmpty() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("monaddon", "args_absent");
        fr.piko.api.client.CodexTextArgs.register(id, () -> {
            throw new NoClassDefFoundError("autremod/Touche");
        });
        assertEquals(0, CodexChapters.textArgs(id).length);
    }
}

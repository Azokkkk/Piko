package fr.piko.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.storage.craft.CraftKey;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/** Les fonctions pures de {@link PikoGui} : le groupage des milliers suit la langue du jeu, pas celle de la machine. */
class PikoGuiTest {
    private static final Locale FRENCH = Locale.forLanguageTag("fr-FR");
    private static final Locale ENGLISH = Locale.forLanguageTag("en-US");
    private static final String NARROW_NBSP = " ";

    @Test
    void frenchGroupsWithANarrowNoBreakSpace() {
        assertEquals("999", PikoGui.grouped(999, FRENCH));
        assertEquals("1" + NARROW_NBSP + "000", PikoGui.grouped(1_000, FRENCH));
        assertEquals("20" + NARROW_NBSP + "480", PikoGui.grouped(20_480, FRENCH));
        assertEquals("1" + NARROW_NBSP + "000" + NARROW_NBSP + "000", PikoGui.grouped(1_000_000, FRENCH));
    }

    @Test
    void anyOtherLanguageGroupsWithAComma() {
        assertEquals("999", PikoGui.grouped(999, ENGLISH));
        assertEquals("20,480", PikoGui.grouped(20_480, ENGLISH));
        assertEquals("1,000,000", PikoGui.grouped(1_000_000, ENGLISH));
        // la virgule ne depend pas de l'usage local : l'allemand ecrirait un point, le jeu ecrit une virgule
        assertEquals("20,480", PikoGui.grouped(20_480, Locale.GERMANY));
        assertEquals("20,480", PikoGui.grouped(20_480, Locale.ROOT));
    }

    @Test
    void everyFrenchVariantFollowsFrench() {
        assertEquals("20" + NARROW_NBSP + "480", PikoGui.grouped(20_480, Locale.CANADA_FRENCH));
        assertEquals("20" + NARROW_NBSP + "480", PikoGui.grouped(20_480, PikoGui.locale("fr_ca")));
    }

    @Test
    void theGameLanguageCodeBecomesALocale() {
        assertEquals("fr", PikoGui.locale("fr_fr").getLanguage());
        assertEquals("en", PikoGui.locale("en_us").getLanguage());
        assertEquals("en", PikoGui.locale("en_gb").getLanguage());
        assertEquals("fr", PikoGui.locale("fr").getLanguage());
    }

    @Test
    void smallZeroAndNegativeNumbersAreWritten() {
        assertEquals("0", PikoGui.grouped(0, ENGLISH));
        assertEquals("100", PikoGui.grouped(100, FRENCH));
        assertEquals("-1,234", PikoGui.grouped(-1_234, ENGLISH));
        assertEquals("-12" + NARROW_NBSP + "345", PikoGui.grouped(-12_345, FRENCH));
        assertEquals("9,223,372,036,854,775,807", PikoGui.grouped(Long.MAX_VALUE, ENGLISH));
        assertEquals("-9,223,372,036,854,775,808", PikoGui.grouped(Long.MIN_VALUE, ENGLISH));
    }

    @Test
    void anItemAmountIsGroupedLikeTheOtherNumbers() {
        CraftKey stick = CraftKey.of(new ItemStack(Items.STICK));
        assertEquals("1" + NARROW_NBSP + "000", PikoGui.amount(stick, 1_000, FRENCH).getString());
        assertEquals("1,000", PikoGui.amount(stick, 1_000, ENGLISH).getString());
        assertEquals("7", PikoGui.amount(stick, 7, ENGLISH).getString());
    }

    @Test
    void aTextOfThreeLinesOrLessIsKeptAsIs() {
        assertEquals(List.of("a", "b", "c"), PikoGui.firstLines(List.of("a", "b", "c"), 3, line -> line + "…"));
        assertEquals(List.of("a"), PikoGui.firstLines(List.of("a"), 3, line -> line + "…"));
        assertEquals(List.of(), PikoGui.firstLines(List.<String>of(), 3, line -> line + "…"));
    }

    @Test
    void aLongerTextKeepsItsFirstLinesAndEndsTheLastOneWithAnEllipsis() {
        assertEquals(List.of("a", "b", "c…"), PikoGui.firstLines(List.of("a", "b", "c", "d"), 3, line -> line + "…"));
        assertEquals(List.of("a", "b", "c…"), PikoGui.firstLines(List.of("a", "b", "c", "d", "e", "f"), 3, line -> line + "…"));
        assertEquals(List.of("a…"), PikoGui.firstLines(List.of("a", "b"), 1, line -> line + "…"));
    }

    @Test
    void aFluidAmountKeepsItsTranslationKeyAndGroupsTheNumber() {
        CraftKey water = CraftKey.of(new FluidStack(Fluids.WATER, 1));
        Component text = PikoGui.amount(water, 12_500, ENGLISH);
        TranslatableContents contents = assertInstanceOf(TranslatableContents.class, text.getContents());
        assertEquals("gui.piko.craft.mb", contents.getKey());
        assertEquals("12,500", contents.getArgs()[0]);
    }

    // une echelle de texte nette : (echelle de l'interface x echelle du texte) est un entier, aux echelles d'interface 1 a 6
    @Test
    void aFixedTextScaleSnapsToTheNearestScreenPixel() {
        assertEquals(1f, PikoGui.snapScale(0.6f, 1), 1e-6);
        assertEquals(0.5f, PikoGui.snapScale(0.6f, 2), 1e-6);
        assertEquals(2f / 3, PikoGui.snapScale(0.6f, 3), 1e-6);
        assertEquals(0.5f, PikoGui.snapScale(0.6f, 4), 1e-6);
        assertEquals(0.6f, PikoGui.snapScale(0.6f, 5), 1e-6);
        assertEquals(4f / 6, PikoGui.snapScale(0.6f, 6), 1e-6);
        assertEquals(0.75f, PikoGui.snapScale(0.75f, 4), 1e-6);
        assertEquals(1f, PikoGui.snapScale(1f, 3), 1e-6);
        // jamais moins d'un pixel de l'ecran par pixel de la police
        assertEquals(0.5f, PikoGui.snapScale(0.1f, 2), 1e-6);
        assertEquals(1f, PikoGui.snapScale(0.6f, 0), 1e-6);
    }

    @Test
    void aTextThatMustFitRoundsDown() {
        assertEquals(1f, PikoGui.fitScale(0.9f, 1), 1e-6, "a l'echelle 1, rien n'est plus petit que 1 : l'appelant coupe ou abrege");
        assertEquals(0.5f, PikoGui.fitScale(0.9f, 2), 1e-6);
        assertEquals(2f / 3, PikoGui.fitScale(0.9f, 3), 1e-6);
        assertEquals(0.75f, PikoGui.fitScale(0.9f, 4), 1e-6);
        assertEquals(0.8f, PikoGui.fitScale(0.9f, 5), 1e-6);
        assertEquals(5f / 6, PikoGui.fitScale(0.9f, 6), 1e-6);
        assertEquals(0.6f, PikoGui.fitScale(0.6f, 5), 1e-6, "un cran exact reste ce cran");
        assertEquals(0.5f, PikoGui.fitScale(0.5f, 2), 1e-6);
        assertEquals(1f, PikoGui.fitScale(1f, 4), 1e-6);
        assertEquals(1f / 3, PikoGui.fitScale(0.1f, 3), 1e-6, "au moins un cran");
        for (int gui = 1; gui <= 6; gui++) {
            for (float wanted = 0.2f; wanted <= 1f; wanted += 0.05f) {
                float fit = PikoGui.fitScale(wanted, gui);
                float product = fit * gui;
                assertEquals(Math.round(product), product, 1e-4, "echelle " + gui + ", " + wanted + " : " + fit + " n'est pas nette");
                assertTrue(fit <= wanted + 1e-4 || fit == 1f / gui, "echelle " + gui + ", " + wanted + " : " + fit + " depasse");
            }
        }
    }

    @Test
    void aPositionSnapsToTheNearestScreenPixel() {
        assertEquals(10.5f, PikoGui.snapToPixel(10.4f, 2), 1e-6);
        assertEquals(10f, PikoGui.snapToPixel(10.2f, 2), 1e-6);
        assertEquals(10f, PikoGui.snapToPixel(10.4f, 1), 1e-6);
        assertEquals(10f + 1f / 3, PikoGui.snapToPixel(10.3f, 3), 1e-6);
    }

    // le nombre d'une case : abrege a la terminale quand il est reduit, a trois signes quand il ne peut pas l'etre
    @Test
    void aCellCountIsShorterWhenTheTextCannotShrink() {
        assertEquals("1.5k", PikoGui.cellCount(1_500, 0.5f));
        assertEquals("1K", PikoGui.cellCount(1_500, 1f));
        assertEquals("999", PikoGui.cellCount(999, 1f));
        assertEquals("2.3M", PikoGui.cellCount(2_300_000, 2f / 3));
        assertEquals("2M", PikoGui.cellCount(2_300_000, 1f));
    }
}

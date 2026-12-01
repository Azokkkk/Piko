package fr.piko.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.piko.storage.craft.CraftKey;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/** Ce que le moniteur de fabrication ecrit sous son icone : {@link PikoGui#amountText}. */
class PikoGuiAmountTextTest {
    private static final CraftKey STICK = CraftKey.of(new ItemStack(Items.STICK));
    private static final CraftKey WATER = CraftKey.of(new FluidStack(Fluids.WATER, 1));

    /** Le texte d'une quantite en mB : « N mB » par la traduction de l'ecran des taches (la cle et son argument). */
    private static void assertMillibuckets(long amount) {
        Component text = PikoGui.amountText(WATER, amount);
        assertTrue(text.getContents() instanceof TranslatableContents, "traduction : " + text);
        TranslatableContents contents = (TranslatableContents) text.getContents();
        assertEquals("gui.piko.craft.mb", contents.getKey());
        assertEquals(amount, contents.getArgs()[0]);
    }

    @Test
    void itemsUseTheShortCount() {
        assertEquals("7", PikoGui.amountText(STICK, 7).getString());
        assertEquals("999", PikoGui.amountText(STICK, 999).getString());
        assertEquals("1.2k", PikoGui.amountText(STICK, 1_234).getString());
        assertEquals("123.5k", PikoGui.amountText(STICK, 123_456).getString());
        assertEquals("2.5M", PikoGui.amountText(STICK, 2_500_000).getString());
    }

    @Test
    void fluidsBelowABucketShowTheirMillibuckets() {
        assertMillibuckets(0);
        assertMillibuckets(1);
        assertMillibuckets(750);
        assertMillibuckets(999);
    }

    @Test
    void fluidsFromABucketShowBuckets() {
        assertEquals("1B", PikoGui.amountText(WATER, 1_000).getString());
        assertEquals("1B", PikoGui.amountText(WATER, 1_999).getString());
        assertEquals("12B", PikoGui.amountText(WATER, 12_500).getString());
        assertEquals("2.5kB", PikoGui.amountText(WATER, 2_500_000).getString());
    }
}

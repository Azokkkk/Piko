package fr.piko.storage.craft;

import fr.piko.api.text.Grouping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

/** Le groupage des milliers sans le client, et la quantite que le serveur ecrit dans ses messages. */
class GroupingTest {
    private static final String THIN = " ";

    @Test
    void groupsThousandsWithTheGivenSeparator() {
        assertEquals("999", Grouping.grouped(999, ','));
        assertEquals("1,000", Grouping.grouped(1_000, ','));
        assertEquals("1,000,000", Grouping.grouped(1_000_000, ','));
        assertEquals("-12 345", Grouping.grouped(-12_345, ' '));
        assertEquals("0", Grouping.grouped(0, ','));
    }

    @Test
    void theServerRuleIsTheThinNoBreakSpaceWhateverTheLanguage() {
        assertEquals("16" + THIN + "000", Grouping.grouped(16_000));
        assertEquals("1" + THIN + "000" + THIN + "000", Grouping.grouped(1_000_000));
        assertEquals("250", Grouping.grouped(250));
    }

    @Test
    void aFluidMessageAmountIsGroupedAndKeepsTheMillibucketUnit() {
        Component text = CraftKey.of(new FluidStack(Fluids.WATER, 1)).messageAmount(16_000);
        TranslatableContents contents = assertInstanceOf(TranslatableContents.class, text.getContents());
        assertEquals("gui.piko.craft.mb", contents.getKey());
        assertEquals(List.of("16" + THIN + "000"), List.of(contents.getArgs()));
    }

    /** Un objet se groupe comme un liquide : « 1 500 Planches » et « 1 500 mB Eau » s'ecrivent de la meme facon, et « En cours (1 500) » aussi en francais. */
    @Test
    void anItemMessageAmountIsGroupedLikeAFluidOne() {
        CraftKey stick = CraftKey.of(new ItemStack(Items.STICK));
        assertEquals("5", stick.messageAmount(5).getString());
        assertEquals("999", stick.messageAmount(999).getString());
        assertEquals("16" + THIN + "000", stick.messageAmount(16_000).getString());
        assertEquals("1" + THIN + "000" + THIN + "000", stick.messageAmount(1_000_000).getString());
        assertEquals("1500", stick.amountText(1_500).getString(), "amountText reste le nombre brut : les ecrans qui l'emploient le groupent eux-memes");
    }
}

package fr.piko.api.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import fr.piko.api.machine.MachineTier;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** Les bandes de palier des ecrans reprennent les metaux des modeles, et le titre d'une machine dit son palier. */
class TierBandsTest {
    @Test
    void baseHasNoBand() {
        assertEquals(Optional.empty(), TierBands.colors(MachineTier.BASE));
    }

    @Test
    void bandsUseTheTierMetals() {
        assertEquals(Optional.of(new TierBands.Colors(0x4A4270, 0xE8E0FF, 0xB0A4E8)), TierBands.colors(MachineTier.ADVANCED));
        assertEquals(Optional.of(new TierBands.Colors(0x6A1F8F, 0xFFD8FF, 0xE86FFF)), TierBands.colors(MachineTier.ELITE));
        assertEquals(Optional.of(new TierBands.Colors(0x7A96B0, 0xFFFFFF, 0xE8F8FF)), TierBands.colors(MachineTier.ULTIMATE));
    }

    @Test
    void baseTitleIsUnchanged() {
        Component title = Component.literal("Broyeur");
        assertSame(title, PikoGui.tierTitle(title, MachineTier.BASE));
    }

    @Test
    void higherTierTitleNamesTheTier() {
        Component title = Component.literal("Broyeur");
        TranslatableContents contents = (TranslatableContents) PikoGui.tierTitle(title, MachineTier.ELITE).getContents();
        assertEquals("gui.piko.machine.tier_title", contents.getKey());
        assertSame(title, contents.getArgs()[0]);
        assertEquals("tier.piko.machine.elite", ((TranslatableContents) ((Component) contents.getArgs()[1]).getContents()).getKey());
        assertEquals("tier.piko.machine.ultimate", ((TranslatableContents) MachineTier.ULTIMATE.displayName().getContents()).getKey());
    }
}

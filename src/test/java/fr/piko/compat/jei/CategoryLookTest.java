package fr.piko.compat.jei;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.piko.api.machine.RecipePage;
import fr.piko.registry.PikoBlocks;
import java.util.Optional;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;

/** L'aspect d'une page JEI de genre de recette : la machine qui le travaille, sinon la description de l'addon, sinon le nom du genre. */
class CategoryLookTest {
    private static final ResourceLocation ADDON_KIND = ResourceLocation.fromNamespaceAndPath("monaddon", "centrifuging");

    @Test
    void aMachineNamesThePage() {
        CategoryLook look = CategoryLook.of(ResourceLocation.fromNamespaceAndPath("piko", "crushing"),
                Optional.of(new RecipePage(() -> Items.STONE, 80)), PikoBlocks.CRUSHER.get(), 150);
        assertEquals(new ItemStack(PikoBlocks.CRUSHER.get()).getHoverName(), look.title());
        assertEquals(PikoBlocks.CRUSHER.get(), look.icon());
        assertEquals(150, look.ticks());
    }

    @Test
    void noMachineNoPageUsesTheKindName() {
        CategoryLook look = CategoryLook.of(ADDON_KIND, Optional.empty(), null, 0);
        assertEquals("recipe_kind.monaddon.centrifuging", ((TranslatableContents) look.title().getContents()).getKey());
        assertEquals(Items.BARRIER, look.icon());
        assertEquals(200, look.ticks());
    }

    @Test
    void aPageGivesIconAndTicks() {
        CategoryLook look = CategoryLook.of(ADDON_KIND, Optional.of(new RecipePage(() -> Items.STONE, 80)), null, 0);
        assertEquals("recipe_kind.monaddon.centrifuging", ((TranslatableContents) look.title().getContents()).getKey());
        assertEquals(Items.STONE, look.icon());
        assertEquals(80, look.ticks());
    }
}

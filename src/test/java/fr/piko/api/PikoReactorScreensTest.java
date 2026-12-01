package fr.piko.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import fr.piko.api.client.PikoReactorScreens;
import fr.piko.api.client.ReactorScreenExtension;
import fr.piko.api.client.ReactorScreenView;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Le registre des extensions de l'ecran du reacteur : l'ordre des identifiants, un identifiant pris une fois. */
class PikoReactorScreensTest {
    private static ReactorScreenExtension extension() {
        return new ReactorScreenExtension() {
            @Override
            public boolean visible(ReactorScreenView view) {
                return true;
            }

            @Override
            public int width() {
                return 10;
            }

            @Override
            public int height() {
                return 10;
            }

            @Override
            public void render(GuiGraphics g, ReactorScreenView view, int x, int y, int mouseX, int mouseY, float partialTick) {}
        };
    }

    @Test
    void extensionsComeInIdOrder() {
        ReactorScreenExtension b = extension();
        ReactorScreenExtension a = extension();
        PikoReactorScreens.register(ResourceLocation.fromNamespaceAndPath("junit_order", "b"), b);
        PikoReactorScreens.register(ResourceLocation.fromNamespaceAndPath("junit_order", "a"), a);
        List<ReactorScreenExtension> all = PikoReactorScreens.all();
        assertEquals(all.indexOf(a) + 1, all.indexOf(b), "a avant b, cote a cote");
    }

    @Test
    void anIdIsTakenOnce() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("junit_twice", "panel");
        PikoReactorScreens.register(id, extension());
        assertThrows(IllegalStateException.class, () -> PikoReactorScreens.register(id, extension()));
    }
}

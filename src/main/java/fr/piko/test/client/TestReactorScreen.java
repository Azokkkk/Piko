package fr.piko.test.client;

import fr.piko.Piko;
import fr.piko.api.client.PikoGui;
import fr.piko.api.client.PikoReactorScreens;
import fr.piko.api.client.ReactorScreenExtension;
import fr.piko.api.client.ReactorScreenView;
import fr.piko.test.PikoTestContent;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** L'extension d'essai de l'ecran du reacteur (contenu d'essai seulement) : la stabilite posee par l'addon d'essai, quand la cellule d'essai brule ou est chargee. */
@EventBusSubscriber(modid = Piko.MOD_ID, value = Dist.CLIENT)
public final class TestReactorScreen {
    private static final int WIDTH = 70, HEIGHT = 22;

    private TestReactorScreen() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        if (PikoTestContent.ENABLED) {
            PikoReactorScreens.register(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(PikoTestContent.NAMESPACE, "stability"), new Extension());
        }
    }

    private static final class Extension implements ReactorScreenExtension {
        @Override
        public boolean visible(ReactorScreenView view) {
            // la cellule d'essai brule ou attend dans la case : le panneau reste ouvert entre deux cellules et pendant une pause
            return view.burningFuel() != null && view.burningFuel().is(PikoTestContent.TEST_CELL_FUEL.getKey())
                    || fr.piko.api.reactor.ReactorFuel.of(view.loadedFuel()).filter(fuel -> fuel.is(PikoTestContent.TEST_CELL_FUEL.getKey())).isPresent();
        }

        @Override
        public int width() {
            return WIDTH;
        }

        @Override
        public int height() {
            return HEIGHT;
        }

        @Override
        public void render(GuiGraphics g, ReactorScreenView view, int x, int y, int mouseX, int mouseY, float partialTick) {
            int stability = view.value(PikoTestContent.STABILITY);
            g.drawString(Minecraft.getInstance().font, Component.literal("Stability"), x, y, PikoGui.TEXT_DIM, false);
            g.drawString(Minecraft.getInstance().font, Component.literal(Integer.toString(stability)), x, y + 11, PikoGui.ACCENT, false);
        }

        @Override
        public List<Component> tooltip(ReactorScreenView view, int mouseX, int mouseY) {
            return List.of(Component.literal("piko_test:stability"));
        }
    }
}

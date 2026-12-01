package fr.piko.client.screen;

import fr.piko.addon.AddonCalls;
import fr.piko.api.PikoRegistries;
import fr.piko.api.client.PikoAnimations;
import fr.piko.api.client.PikoGui;
import fr.piko.api.client.PikoReactorScreens;
import fr.piko.api.client.ReactorScreenExtension;
import fr.piko.api.client.ReactorScreenView;
import fr.piko.api.client.SmoothValue;
import fr.piko.api.menu.GuiValueType;
import fr.piko.api.reactor.ReactorButtonEvent;
import fr.piko.api.reactor.ReactorFuel;
import fr.piko.menu.GuiValue;
import fr.piko.menu.MachineMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Le panneau lateral des extensions d'addon de l'ecran du reacteur ({@link PikoReactorScreens}). Il sort en glissant de sous le bord droit de
 * l'ecran et s'ouvre en fondu quand une extension se montre, et se replie de meme quand plus aucune ne se montre. Sans extension visible,
 * l'ecran du reacteur reste celui de Piko.
 */
final class ReactorScreenPanel implements ReactorScreenView {
    /** La part de l'ecart rattrapee a chaque tick : le panneau est ouvert en six ticks environ. */
    private static final float OPEN_RATE = 0.35f;
    /** Au-dela, le panneau est assez ouvert pour prendre les clics et montrer ses bulles. */
    private static final float INTERACTIVE = 0.9f;

    private final MachineMenu menu;
    private final SmoothValue open = new SmoothValue(OPEN_RATE, false);
    private List<ReactorScreenExtension> visible = List.of();
    /** Les tailles des dernieres extensions visibles : le panneau garde sa forme pendant qu'il se replie. */
    private List<int[]> lastSizes = List.of();

    ReactorScreenPanel(MachineMenu menu) {
        this.menu = menu;
        // ferme a l'ouverture de l'ecran : il glisse dehors au premier tick ou une extension se montre
        open.jump(0);
    }

    /** Un tick de l'ecran : les extensions visibles sont relues et le panneau avance vers ouvert ou ferme. */
    void tick() {
        List<ReactorScreenExtension> now = new ArrayList<>();
        for (ReactorScreenExtension extension : PikoReactorScreens.all()) {
            // les rappels des extensions sont du code d'addon : une exception les cache, sans faire tomber l'ecran
            if (AddonCalls.get(extension, "visible", () -> extension.visible(this), false)) {
                now.add(extension);
            }
        }
        visible = List.copyOf(now);
        if (!visible.isEmpty()) {
            lastSizes = sizes(visible);
        }
        open.tick(visible.isEmpty() ? 0 : 1);
    }

    private static List<int[]> sizes(List<ReactorScreenExtension> extensions) {
        List<int[]> sizes = new ArrayList<>(extensions.size());
        for (ReactorScreenExtension extension : extensions) {
            sizes.add(new int[] {Math.max(1, AddonCalls.get(extension, "width", extension::width, 1)),
                    Math.max(1, AddonCalls.get(extension, "height", extension::height, 1))});
        }
        return sizes;
    }

    /** Le panneau et ses extensions, coupes au bord droit de l'ecran (ils en sortent en glissant). */
    void render(GuiGraphics g, int left, int top, int imageWidth, int mouseX, int mouseY, float partialTick) {
        float shown = PikoAnimations.ease(open.get(partialTick));
        int[] panel = ReactorPanelLayout.panel(lastSizes, left, top, imageWidth);
        if (shown <= 0.01f || panel == null) {
            return;
        }
        int slide = Math.round((1 - shown) * (panel[2] + ReactorPanelLayout.GAP));
        Minecraft minecraft = Minecraft.getInstance();
        g.enableScissor(left + imageWidth, 0, minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight());
        g.pose().pushPose();
        g.pose().translate(-slide, 0, 0);
        PikoGui.panel(g, panel[0], panel[1], panel[2], panel[3], shown);
        // le liseré du reacteur, en haut du panneau
        int alpha = Math.round(shown * 255) << 24;
        g.fill(panel[0] + 3, panel[1] + 1, panel[0] + panel[2] - 3, panel[1] + 2, alpha | (PikoGui.ACCENT & 0xFFFFFF));
        if (!visible.isEmpty()) {
            List<int[]> placed = ReactorPanelLayout.place(lastSizes, left, top, imageWidth);
            for (int i = 0; i < visible.size(); i++) {
                ReactorScreenExtension extension = visible.get(i);
                int[] corner = placed.get(i);
                AddonCalls.run(extension, "render", () -> extension.render(g, this, corner[0], corner[1], mouseX + slide, mouseY, partialTick));
            }
        }
        g.pose().popPose();
        g.disableScissor();
    }

    /** L'extension sous la souris et son coin, si le panneau est ouvert ; null sinon. */
    private @Nullable Hit hit(double mouseX, double mouseY, int left, int top, int imageWidth) {
        if (visible.isEmpty() || open.get(1) < INTERACTIVE) {
            return null;
        }
        List<int[]> placed = ReactorPanelLayout.place(lastSizes, left, top, imageWidth);
        for (int i = 0; i < visible.size(); i++) {
            int[] corner = placed.get(i);
            int[] size = lastSizes.get(i);
            if (mouseX >= corner[0] && mouseX < corner[0] + size[0] && mouseY >= corner[1] && mouseY < corner[1] + size[1]) {
                return new Hit(visible.get(i), corner[0], corner[1]);
            }
        }
        return null;
    }

    private record Hit(ReactorScreenExtension extension, int x, int y) {}

    /** Un clic sur une extension : vrai si elle l'a pris. */
    boolean mouseClicked(double mouseX, double mouseY, int button, int left, int top, int imageWidth) {
        Hit hit = hit(mouseX, mouseY, left, top, imageWidth);
        return hit != null && AddonCalls.get(hit.extension(), "mouseClicked",
                () -> hit.extension().mouseClicked(this, mouseX - hit.x(), mouseY - hit.y(), button), false);
    }

    /** La bulle de l'extension sous la souris, s'il y en a une. */
    void renderTooltip(GuiGraphics g, Font font, int mouseX, int mouseY, int left, int top, int imageWidth) {
        Hit hit = hit(mouseX, mouseY, left, top, imageWidth);
        if (hit == null) {
            return;
        }
        List<Component> lines = AddonCalls.get(hit.extension(), "tooltip", () -> hit.extension().tooltip(this, mouseX - hit.x(), mouseY - hit.y()),
                List.of());
        if (lines != null && !lines.isEmpty()) {
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    /** Vrai si le point est sur le panneau ouvert (un clic n'y fait pas tomber l'objet tenu). */
    boolean contains(double mouseX, double mouseY, int left, int top, int imageWidth) {
        int[] panel = ReactorPanelLayout.panel(lastSizes, left, top, imageWidth);
        return panel != null && open.get(1) > 0.01f
                && mouseX >= panel[0] && mouseX < panel[0] + panel[2] && mouseY >= panel[1] && mouseY < panel[1] + panel[3];
    }

    /** La place du panneau pour JEI : vide s'il est ferme. */
    List<Rect2i> area(int left, int top, int imageWidth) {
        int[] panel = ReactorPanelLayout.panel(lastSizes, left, top, imageWidth);
        return panel == null || visible.isEmpty() ? List.of() : List.of(new Rect2i(panel[0], panel[1], panel[2], panel[3]));
    }

    @Override
    public int value(Holder<GuiValueType> value) {
        return menu.value(value);
    }

    @Override
    public @Nullable Holder<ReactorFuel> burningFuel() {
        int id = menu.value(GuiValue.REACTOR_FUEL) - 1;
        return id < 0 ? null : PikoRegistries.REACTOR_FUELS.getHolder(id).orElse(null);
    }

    @Override
    public ItemStack loadedFuel() {
        return menu.slots.isEmpty() ? ItemStack.EMPTY : menu.slots.get(0).getItem().copy();
    }

    @Override
    public void sendButton(int id) {
        if (id < ReactorButtonEvent.FIRST_ADDON_ID) {
            throw new IllegalArgumentException("bouton d'addon du reacteur sous " + ReactorButtonEvent.FIRST_ADDON_ID + " : " + id);
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }
}

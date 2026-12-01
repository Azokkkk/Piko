package fr.piko.api.client;

import fr.piko.api.menu.GuiValueType;
import fr.piko.api.menu.PikoGuiValueIds;
import fr.piko.api.menu.PikoMenu;
import fr.piko.api.menu.PikoSlot;
import fr.piko.api.menu.SlotSpec;
import fr.piko.api.text.EnergyText;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * La base de l'ecran d'une machine, celle de l'ecran des machines de Piko : le panneau « ardoise », les cases colorees selon leur role, des
 * onglets au-dessus du panneau, des valeurs lissees pour les jauges, et la jauge d'energie de Piko.
 * <p>
 * L'onglet {@code i} montre la page {@code i + 1} du menu : les cases d'une page ({@link SlotSpec#onPage}) ne se voient que sous leur onglet.
 * Un ecran sans onglet se dessine comme un ecran de vanilla repeint.
 */
public abstract class PikoScreen<M extends PikoMenu> extends AbstractContainerScreen<M> {
    /** Le degrade de la jauge d'energie de Piko, du haut vers le bas. */
    public static final int ENERGY_TOP = 0xFFFFB347, ENERGY_BOTTOM = 0xFFFF5A3C;

    private final List<ScreenTab> tabs = new ArrayList<>();
    private TabStrip strip = new TabStrip(0, 176);
    /** La position du trait sous l'onglet choisi : il glisse d'un onglet a l'autre. */
    private final SmoothValue indicator = new SmoothValue(0.5f, false);
    private final List<Tracked> tracked = new ArrayList<>();

    private record Tracked(Holder<GuiValueType> value, SmoothValue smooth) {}

    protected PikoScreen(M menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /** Les onglets de l'ecran ; l'onglet {@code i} montre la page {@code i + 1}. A appeler dans le constructeur (largeur deja fixee). */
    protected void setTabs(List<ScreenTab> tabs) {
        this.strip = new TabStrip(tabs.size(), imageWidth);
        this.tabs.clear();
        this.tabs.addAll(tabs);
        menu.setMinPages(tabs.size());
        indicator.jump(strip.tabX(selectedTab()));
    }

    /** L'onglet choisi : celui de la page du menu. */
    protected int selectedTab() {
        return Math.max(0, Math.min(tabs.size() - 1, menu.page() - 1));
    }

    /**
     * Une valeur d'ecran lissee, avancee a chaque tick vers la valeur du menu et interpolee a chaque image ({@link SmoothValue#get}).
     * {@code snapDown} vrai pour une progression, qui doit retomber a 0 d'un coup en fin de cycle. A appeler dans le constructeur. Le
     * premier tick prend la valeur d'un coup : les valeurs du serveur arrivent juste apres l'ouverture de l'ecran.
     */
    protected SmoothValue smooth(Holder<GuiValueType> value, float rate, boolean snapDown) {
        SmoothValue smooth = new SmoothValue(rate, snapDown);
        tracked.add(new Tracked(value, smooth));
        return smooth;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        for (Tracked t : tracked) {
            t.smooth().tick(menu.value(t.value()));
        }
        if (!tabs.isEmpty()) {
            indicator.tick(strip.tabX(selectedTab()));
        }
    }

    @Override
    protected final void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        // les onglets d'abord : le panneau recouvre leurs derniers pixels, l'onglet choisi est un peu plus haut
        for (int i = 0; i < tabs.size(); i++) {
            boolean selected = i == selectedTab();
            int x = leftPos + strip.tabX(i);
            int raise = selected ? TabStrip.RAISE : 0;
            int y = topPos + strip.tabY() - raise;
            PikoGui.panel(g, x, y, TabStrip.TAB_W, TabStrip.TAB_H + raise);
            if (!selected) {
                g.fill(x + 1, y + 1, x + TabStrip.TAB_W - 1, topPos, 0x40000000);
            }
            g.renderItem(tabs.get(i).icon(), x + (TabStrip.TAB_W - 16) / 2, topPos - 16 - raise);
        }
        renderMachineBg(g, partialTick, mouseX, mouseY);
        if (!tabs.isEmpty()) {
            int x = leftPos + Math.round(indicator.get(partialTick));
            g.fill(x + 3, topPos - 1, x + TabStrip.TAB_W - 3, topPos, PikoGui.ACCENT);
        }
    }

    /** Le fond de la machine : le panneau puis les cases. Un ecran le redefinit pour y ajouter ses jauges et ses fleches. */
    protected void renderMachineBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        PikoGui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        drawSlots(g);
    }

    /** Les cases visibles du menu, leur contour colore par {@link #slotColor}. */
    protected void drawSlots(GuiGraphics g) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.isActive()) {
                int color = slot instanceof PikoSlot piko ? slotColor(i, piko.spec()) : PikoGui.BORDER;
                PikoGui.slot(g, leftPos + slot.x - 1, topPos + slot.y - 1, color);
            }
        }
    }

    /** Le contour d'une case de machine : cyan pour une sortie, violet pour une carte d'amelioration, sombre sinon. */
    protected int slotColor(int index, SlotSpec spec) {
        return switch (spec.role()) {
            case OUTPUT -> PikoGui.ACCENT;
            case UPGRADE -> PikoGui.VIOLET;
            default -> PikoGui.BORDER;
        };
    }

    /** La jauge d'energie de Piko (relative au panneau), remplie par la valeur lissee {@code energy} sur l'energie maximale du menu. */
    protected void energyBar(GuiGraphics g, int x, int y, int w, int h, SmoothValue energy, float partialTick) {
        int max = menu.value(PikoGuiValueIds.MAX_ENERGY);
        float fraction = max > 0 ? energy.get(partialTick) / max : 0;
        PikoGui.verticalBar(g, leftPos + x, topPos + y, w, h, fraction, ENERGY_TOP, ENERGY_BOTTOM);
    }

    /** L'infobulle de la jauge d'energie si la souris la survole : vrai si elle s'est dessinee. */
    protected boolean energyTooltip(GuiGraphics g, int x, int y, int w, int h, int mouseX, int mouseY) {
        if (!isHovering(x, y, w, h, mouseX, mouseY)) {
            return false;
        }
        g.renderTooltip(font, Component.translatable("gui.piko.energy", EnergyText.format(menu.value(PikoGuiValueIds.ENERGY)),
                EnergyText.format(menu.value(PikoGuiValueIds.MAX_ENERGY))), mouseX, mouseY);
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int hovered = strip.hit(mouseX - leftPos, mouseY - topPos);
        if (hovered >= 0) {
            g.renderTooltip(font, tabs.get(hovered).label(), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int tab = button == 0 ? strip.hit(mouseX - leftPos, mouseY - topPos) : -1;
        if (tab >= 0) {
            int before = menu.page();
            menu.setPage(tab + 1);
            if (menu.page() != before) {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Un clic sur un onglet n'est pas un clic hors de l'ecran : l'objet tenu ne tombe pas. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return strip.hit(mouseX - left, mouseY - top) < 0 && super.hasClickedOutside(mouseX, mouseY, left, top, button);
    }
}

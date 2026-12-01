package fr.piko.client.armor;

import fr.piko.api.nova.NovaModule;
import net.minecraft.core.Holder;
import fr.piko.armor.NovaArmorEffects;
import fr.piko.armor.NovaArmorItem;
import fr.piko.armor.NovaEnergy;
import fr.piko.armor.NovaModules;
import fr.piko.client.screen.PikoGui;
import fr.piko.energy.EnergyHelper;
import fr.piko.network.ToggleModulePayload;
import fr.piko.registry.PikoItems;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Ecran (touche M) « mannequin et fiches » : l'armure portee en 3D a gauche (glisser pour la tourner),
 * un onglet 3D par piece, puis la charge et les modules de la piece choisie, chacun avec son interrupteur.
 */
public class NovaModulesScreen extends Screen {
    private static final int W = 300;
    private static final int H = 200;
    private static final int STAGE_X = 6;
    private static final int STAGE_W = 92;
    private static final int TAB_X = 102;
    private static final int TAB_Y = 24;
    private static final int TAB = 26;
    private static final int TAB_STEP = 30;
    private static final int INFO_X = 134;
    private static final int INFO_W = 156;
    private static final int CARD_Y = 50;
    private static final int CARD_STEP = NovaWidgets.CARD_H + 3;
    /** Rotation automatique (degres par tick) quand le joueur ne tient pas le mannequin. */
    private static final float SPIN = 1.2f;
    private static final Map<EquipmentSlot, Item> PIECES = Map.of(
            EquipmentSlot.HEAD, PikoItems.NOVA_HELMET.get(), EquipmentSlot.CHEST, PikoItems.NOVA_CHESTPLATE.get(),
            EquipmentSlot.LEGS, PikoItems.NOVA_LEGGINGS.get(), EquipmentSlot.FEET, PikoItems.NOVA_BOOTS.get());

    private final NovaMannequin mannequin = new NovaMannequin();
    private EquipmentSlot selected;
    private float yaw = -25;
    private float yawO = -25;
    private boolean dragging;
    private int idleTicks;
    /** Premiere fiche montree de la piece choisie : au-dela de six modules, la liste defile a la molette. */
    private int scroll;

    public NovaModulesScreen() {
        super(Component.translatable("gui.piko.modules.title"));
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    protected void init() {
        mannequin.dress(minecraft.player);
        if (selected == null) {
            selected = NovaArmorEffects.ARMOR_SLOTS.stream().filter(slot -> !piece(slot).isEmpty()).findFirst().orElse(EquipmentSlot.CHEST);
        }
    }

    private ItemStack piece(EquipmentSlot slot) {
        return NovaArmorEffects.nova(minecraft.player, slot);
    }

    @Override
    public void tick() {
        mannequin.dress(minecraft.player);
        yawO = yaw;
        if (!dragging && ++idleTicks > 40) {
            yaw += SPIN;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        PikoGui.panel(g, x, y, W, H);
        g.drawCenteredString(font, title, x + W / 2, y + 7, PikoGui.ACCENT);

        // Scene : mannequin 3D sur son socle
        g.fill(x + STAGE_X, y + 22, x + STAGE_X + STAGE_W, y + H - 8, 0x5016191D);
        g.renderOutline(x + STAGE_X, y + 22, STAGE_W, H - 30, PikoGui.BORDER);
        int stageCenter = x + STAGE_X + STAGE_W / 2;
        NovaWidgets.pedestal(g, stageCenter, y + 146, 34);
        g.enableScissor(x + STAGE_X + 1, y + 23, x + STAGE_X + STAGE_W - 1, y + H - 9);
        mannequin.render(g, stageCenter, y + 96, 50, Mth.lerp(partialTick, yawO, yaw));
        g.disableScissor();
        NovaWidgets.scaledText(g, font, Component.translatable("gui.piko.modules.drag"), x + STAGE_X + 6, y + H - 22, STAGE_W - 12, PikoGui.TEXT_DIM, 0.75f);

        // Onglets : une piece en 3D chacun
        for (int i = 0; i < NovaArmorEffects.ARMOR_SLOTS.size(); i++) {
            EquipmentSlot slot = NovaArmorEffects.ARMOR_SLOTS.get(i);
            ItemStack worn = piece(slot);
            int tabY = y + TAB_Y + i * TAB_STEP;
            boolean hovered = inside(mouseX, mouseY, x + TAB_X, tabY, TAB, TAB);
            NovaWidgets.pieceTab(g, x + TAB_X, tabY, TAB, worn.isEmpty() ? new ItemStack(PIECES.get(slot)) : worn, slot == selected, !worn.isEmpty(), hovered);
        }

        renderInfo(g, x + INFO_X, y, mouseX, mouseY);
    }

    /** Colonne de droite : nom, charge et fiches des modules de la piece choisie. */
    private void renderInfo(GuiGraphics g, int x, int y, int mouseX, int mouseY) {
        ItemStack stack = piece(selected);
        g.drawString(font, Component.translatable("tooltip.piko.piece." + selected.getName()).withStyle(s -> s.withBold(true)), x, y + 24, PikoGui.ACCENT, false);
        if (stack.isEmpty()) {
            g.drawWordWrap(font, Component.translatable("gui.piko.modules.not_worn"), x, y + 40, INFO_W, PikoGui.TEXT_DIM);
            return;
        }
        int energy = NovaEnergy.get(stack);
        Component charge = Component.literal(EnergyHelper.format(energy) + " / " + EnergyHelper.format(NovaEnergy.CAPACITY));
        NovaWidgets.scaledText(g, font, charge, x, y + 34, INFO_W, PikoGui.TEXT_DIM, 0.75f);
        g.fill(x, y + 41, x + INFO_W, y + 45, PikoGui.SLOT);
        g.fill(x, y + 41, x + (int) ((long) INFO_W * energy / NovaEnergy.CAPACITY), y + 45,
                energy < NovaEnergy.CAPACITY / 10 ? 0xFFFF5F5F : PikoGui.ACCENT);

        NovaModules modules = NovaArmorItem.modules(stack);
        List<Holder<NovaModule>> types = modules.installedModules();
        if (types.isEmpty()) {
            g.drawWordWrap(font, Component.translatable("gui.piko.modules.none"), x, y + CARD_Y + 4, INFO_W, PikoGui.TEXT_DIM);
        }
        scroll = ModuleScroll.clamp(scroll, types.size(), ModuleScroll.VISIBLE);
        int end = ModuleScroll.end(scroll, types.size(), ModuleScroll.VISIBLE);
        for (int i = scroll; i < end; i++) {
            int cardY = y + CARD_Y + (i - scroll) * CARD_STEP;
            NovaWidgets.moduleCard(g, font, x, cardY, INFO_W, types.get(i), modules, inside(mouseX, mouseY, x, cardY, INFO_W, NovaWidgets.CARD_H), 0);
        }
        // fleches discretes, dans la marge de droite, quand des fiches sont cachees au-dessus ou au-dessous
        if (scroll > 0) {
            NovaWidgets.scaledText(g, font, Component.literal("\u25B2"), x + INFO_W + 2, y + CARD_Y + 2, 8, PikoGui.ACCENT, 0.75f);
        }
        if (end < types.size()) {
            NovaWidgets.scaledText(g, font, Component.literal("\u25BC"), x + INFO_W + 2, y + CARD_Y + ModuleScroll.VISIBLE * CARD_STEP - 12, 8, PikoGui.ACCENT, 0.75f);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int x = left();
        int y = top();
        for (int i = 0; i < NovaArmorEffects.ARMOR_SLOTS.size(); i++) {
            if (inside(mouseX, mouseY, x + TAB_X, y + TAB_Y + i * TAB_STEP, TAB, TAB)) {
                selected = NovaArmorEffects.ARMOR_SLOTS.get(i);
                scroll = 0;
                click();
                return true;
            }
        }
        List<Holder<NovaModule>> types = NovaArmorItem.modules(piece(selected)).installedModules();
        int end = ModuleScroll.end(scroll, types.size(), ModuleScroll.VISIBLE);
        for (int i = scroll; i < end; i++) {
            if (inside(mouseX, mouseY, x + INFO_X, y + CARD_Y + (i - scroll) * CARD_STEP, INFO_W, NovaWidgets.CARD_H)) {
                PacketDistributor.sendToServer(new ToggleModulePayload(selected, NovaWidgets.id(types.get(i))));
                click();
                return true;
            }
        }
        if (inside(mouseX, mouseY, x + STAGE_X, y + 22, STAGE_W, H - 30)) {
            dragging = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (inside(mouseX, mouseY, left() + INFO_X, top() + CARD_Y, INFO_W, ModuleScroll.VISIBLE * CARD_STEP)) {
            int count = NovaArmorItem.modules(piece(selected)).installedModules().size();
            scroll = ModuleScroll.scrolled(scroll, scrollY, count, ModuleScroll.VISIBLE);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            yaw -= (float) dragX * 2;
            yawO = yaw;
            idleTicks = 0;
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void click() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

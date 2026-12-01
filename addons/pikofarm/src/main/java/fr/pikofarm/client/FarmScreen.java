package fr.pikofarm.client;

import fr.piko.api.client.PikoGui;
import fr.piko.api.client.PikoScreen;
import fr.piko.api.client.ScreenTab;
import fr.piko.api.client.SmoothValue;
import fr.piko.api.machine.MachineTier;
import fr.piko.api.menu.PikoGuiValueIds;
import fr.piko.api.menu.PikoMenu;
import fr.pikofarm.machine.FarmMachineBlockEntity;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmGuiValues;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * La base des ecrans de PikoFarm : le panneau de Piko, l'accent magenta de la famille Genetique, la jauge d'energie et, pour une machine
 * a modules, l'onglet Modules (la machine et ses modules en 3D, {@link ModulesTab}). Tout s'anime par partialTick, sans allocation par image.
 */
public abstract class FarmScreen<M extends PikoMenu> extends PikoScreen<M> {
    public static final int MAGENTA = 0xFFE24FA6, MAGENTA_LIGHT = 0xFFFF9AD2, MAGENTA_DEEP = 0xFF8F1F63, MAGENTA_RGB = 0xE24FA6;
    private static final Component HALTED = Component.translatable("gui.pikofarm.machine.halted");
    protected final SmoothValue energy;
    protected final SmoothValue progress;
    private final ModulesTab modules;
    private int energyX = 8, energyY = 17, energyW = 12, energyH = 52;
    /** Faux pour un ecran dont les cases debordent sur la ligne du titre de l'inventaire. */
    protected boolean inventoryLabel = true;

    protected FarmScreen(M menu, Inventory inventory, Component title, boolean moduleTab) {
        super(menu, inventory, title);
        energy = smooth(PikoGuiValueIds.ENERGY, 0.5f, false);
        progress = smooth(PikoGuiValueIds.PROGRESS, 0.6f, true);
        if (moduleTab && menu.blockEntity() instanceof FarmMachineBlockEntity machine) {
            modules = new ModulesTab(machine);
            setTabs(List.of(new ScreenTab(Component.translatable("gui.pikofarm.tab.machine"), new ItemStack(machine.getBlockState().getBlock())),
                    new ScreenTab(Component.translatable("gui.pikofarm.tab.modules"), new ItemStack(FarmBlocks.MODULE_BAY.get()))));
        } else {
            modules = null;
        }
    }

    /** Deplace la jauge d'energie (relative au panneau). */
    protected void energyAt(int x, int y, int w, int h) {
        energyX = x;
        energyY = y;
        energyW = w;
        energyH = h;
    }

    protected boolean onModulesTab() {
        return modules != null && menu.page() == 2;
    }

    /** La part faite du cycle, lissee. */
    protected float progressFraction(float partialTick) {
        int max = menu.value(PikoGuiValueIds.MAX_PROGRESS);
        return max > 0 ? Math.min(1, progress.get(partialTick) / max) : 0;
    }

    protected long gameTime() {
        return Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime();
    }

    protected static boolean still() {
        return FarmClientConfig.reducedAnimations();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (modules != null) {
            modules.tick(onModulesTab());
        }
    }

    @Override
    protected final void renderMachineBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderMachineBg(g, partialTick, mouseX, mouseY);
        energyBar(g, energyX, energyY, energyW, energyH, energy, partialTick);
        if (onModulesTab()) {
            modules.render(g, font, leftPos + 26, topPos + 16, 142, 54, partialTick);
        } else {
            renderMachine(g, partialTick, mouseX, mouseY);
        }
    }

    /** Le palier de la machine de cet ecran, lu a chaque image : un kit pose ecran ouvert se voit tout de suite. */
    protected MachineTier tier() {
        return menu.blockEntity() instanceof FarmMachineBlockEntity machine ? machine.tier() : MachineTier.BASE;
    }

    /** Ce que donne le palier, pour l'infobulle du titre : un lot de N traitements ; le spectrometre dit sa plage de qualite. */
    protected Component tierDetail(MachineTier tier) {
        return Component.translatable("gui.pikofarm.tier.batch", tier.displayName(), tier.processes());
    }

    /**
     * Les titres en clair : le panneau de Piko est sombre. Au-dessus du palier de base, le titre le dit, comme celui des machines de Piko
     * (« Synthetiseur de matiere (Elite) ») ; les cases commencent juste dessous, il n'y a pas de place pour une ligne de plus.
     */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        Component shown = PikoGui.tierTitle(title, tier());
        g.drawString(font, PikoGui.ellipsize(font, shown, imageWidth - 2 * titleLabelX).getString(), titleLabelX, titleLabelY, PikoGui.TEXT, false);
        if (inventoryLabel) {
            g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PikoGui.TEXT_DIM, false);
            // le module redstone arrete la machine : on le dit a droite de la ligne de l'inventaire (les machines a baie l'ont toutes),
            // reduit s'il toucherait le mot « Inventaire »
            if (menu.value(FarmGuiValues.HALTED) != 0) {
                int width = font.width(HALTED);
                int room = imageWidth - 8 - (inventoryLabelX + font.width(playerInventoryTitle) + 6);
                float scale = Math.min(1, room / (float) Math.max(1, width));
                small(g, HALTED, imageWidth - 8 - width * scale, inventoryLabelY + 4 * (1 - scale), MAGENTA_LIGHT, scale);
            }
        }
    }

    /** Le fond de la page de la machine : ses jauges, ses animations. */
    protected abstract void renderMachine(GuiGraphics g, float partialTick, int mouseX, int mouseY);

    /** Les infobulles de la page de la machine ; vrai si l'une s'est dessinee. */
    protected boolean machineTooltip(GuiGraphics g, int mouseX, int mouseY) {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (energyTooltip(g, energyX, energyY, energyW, energyH, mouseX, mouseY)) {
            return;
        }
        if (!onModulesTab() && machineTooltip(g, mouseX, mouseY)) {
            return;
        }
        MachineTier tier = tier();
        if (tier != MachineTier.BASE && mouseX >= leftPos + titleLabelX && mouseX < leftPos + imageWidth - titleLabelX
                && mouseY >= topPos + titleLabelY - 1 && mouseY < topPos + titleLabelY + 9) {
            g.renderTooltip(font, tierDetail(tier), mouseX, mouseY);
            return;
        }
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (onModulesTab() && isHovering(26, 16, 142, 54, mouseX, mouseY)) {
            modules.drag(dragX, dragY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (modules != null) {
            modules.release();
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    /** Envoie un bouton au serveur (MenuButtonHost). */
    protected void press(int id) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    /** Un texte reduit de {@code scale}, net au pixel pres. */
    protected void small(GuiGraphics g, Component text, float x, float y, int color, float scale) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    /** Un bouton fleche de l'ecran (texte centre), survole ou non. */
    protected void arrowButton(GuiGraphics g, int x, int y, int w, int h, String label, int mouseX, int mouseY) {
        boolean hovered = isHovering(x, y, w, h, mouseX, mouseY);
        PikoGui.button(g, leftPos + x, topPos + y, w, h, true, hovered);
        g.drawString(font, label, leftPos + x + (w - font.width(label)) / 2, topPos + y + (h - 8) / 2 + 1, hovered ? MAGENTA_LIGHT : PikoGui.TEXT,
                false);
    }
}

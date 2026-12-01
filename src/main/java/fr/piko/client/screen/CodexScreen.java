package fr.piko.client.screen;

import fr.piko.api.codex.CodexChapter;
import fr.piko.codex.CodexChapters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;

/**
 * Le Codex : a gauche les chapitres ranges par acte, a droite le texte du chapitre (molette pour defiler),
 * en bas un bouton qui ouvre son tuto 3D (Ponder, inclus avec Piko).
 */
public class CodexScreen extends Screen {
    private static final int W = CodexChapters.PANEL_W, H = CodexChapters.PANEL_H, LIST_W = CodexChapters.LIST_W;
    /** Echelle du titre d'un chapitre dans la liste. */
    private static final float TITLE_SCALE = 0.85f;
    // La colonne de la liste : le surlignage va de HIGHLIGHT_LEFT a HIGHLIGHT_RIGHT ; un titre de chapitre commence a CHAPTER_X, un titre
    // d'acte a ACT_X ; TITLE_MARGIN reste libre entre la fin d'un titre et le bord droit du surlignage.
    private static final int HIGHLIGHT_LEFT = 8, HIGHLIGHT_RIGHT = LIST_W + 4, CHAPTER_X = 12, ACT_X = 10, TITLE_MARGIN = 3;
    private static int remembered;
    /** Les chapitres du registre (Piko et addons), dans l'ordre du Codex, lus a l'ouverture. */
    private final List<Map.Entry<ResourceLocation, CodexChapter>> chapters = CodexChapters.ordered();
    private int selected = remembered;
    private int scroll;
    /** Defilement de la liste des chapitres, en pixels (0 tant qu'elle tient dans le cadre). */
    private int listScroll;
    private int left, top;
    private List<FormattedCharSequence> lines = List.of();

    public CodexScreen() {
        super(Component.translatable("item.piko.codex"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new CodexScreen());
    }

    /** Ouvre le Codex sur un chapitre : son identifiant, ou son nom nu pour un chapitre de Piko ({@code "autocraft"}). */
    public static void open(String chapterId) {
        ResourceLocation id = CodexChapters.resolve(chapterId);
        List<Map.Entry<ResourceLocation, CodexChapter>> all = CodexChapters.ordered();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getKey().equals(id)) {
                remembered = i;
            }
        }
        open();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        addRenderableWidget(new PikoButton(left + LIST_W + 14, top + H - 26, 110, 18, Component.translatable("gui.piko.codex.ponder"),
                b -> openPonder()));
        addRenderableWidget(new PikoButton(left + W - 74, top + H - 26, 62, 18, Component.translatable("gui.piko.codex.close"), b -> onClose()));
        select(selected);
    }

    private void select(int index) {
        selected = remembered = Math.max(0, Math.min(chapters.size() - 1, index));
        scroll = 0;
        revealSelected();
        List<FormattedCharSequence> out = new ArrayList<>();
        for (String paragraph : Component.translatable(CodexChapter.textKey(chapterId()), fr.piko.codex.CodexChapters.textArgs(chapterId())).getString().split("\n")) {
            out.addAll(font.split(Component.literal(paragraph), W - LIST_W - 30));
            out.add(FormattedCharSequence.EMPTY);
        }
        lines = out;
    }

    private CodexChapter chapter() {
        return chapters.get(selected).getValue();
    }

    private ResourceLocation chapterId() {
        return chapters.get(selected).getKey();
    }

    private void openPonder() {
        ItemStack stack = new ItemStack(chapter().icon().get());
        try {
            net.createmod.catnip.gui.ScreenOpener.open(net.createmod.ponder.foundation.ui.PonderUI.of(stack));
        } catch (RuntimeException | LinkageError e) {
            // Pas de scene pour cet objet : on reste dans le Codex
        }
    }

    /** Le curseur est-il sur la ligne dont le haut est {@code y} ? Le surlignage et le clic s'accordent sur cette zone. */
    private boolean overRow(double mouseX, double mouseY, int y) {
        // une ligne sortie du cadre par le defilement ne reagit pas
        return overListArea(mouseY) && mouseX >= left + HIGHLIGHT_LEFT && mouseX < left + HIGHLIGHT_RIGHT && mouseY >= y - 1 && mouseY < y + CodexChapters.ROW - 1;
    }

    /** Le curseur est-il dans la hauteur ou la liste est dessinee ? */
    private boolean overListArea(double mouseY) {
        return mouseY >= top + CodexChapters.LIST_TOP && mouseY < top + CodexChapters.LIST_BOTTOM_LIMIT;
    }

    /** Haut de la ligne d'un chapitre a l'ecran, defilement de la liste compris. */
    private int rowY(int index) {
        return top + CodexChapters.rowTop(chapters, index) - listScroll;
    }

    /** Fait defiler la liste juste assez pour que le chapitre choisi soit entierement visible. */
    private void revealSelected() {
        int y = CodexChapters.rowTop(chapters, selected);
        int firstVisible = CodexChapters.LIST_TOP + (selected == 0 || chapters.get(selected - 1).getValue().act() != chapter().act() ? CodexChapters.ACT_GAP : 0);
        if (y - listScroll < firstVisible) {
            listScroll = y - firstVisible;
        } else if (y + CodexChapters.ROW - listScroll > CodexChapters.LIST_BOTTOM_LIMIT) {
            listScroll = y + CodexChapters.ROW - CodexChapters.LIST_BOTTOM_LIMIT;
        }
        listScroll = CodexChapters.clampListScroll(chapters, listScroll);
    }

    /** La largeur que le titre d'un chapitre peut prendre dans la liste, a son echelle, avec le surlignage et sa marge. */
    public static int chapterTitleRoom() {
        return HIGHLIGHT_RIGHT - CHAPTER_X - TITLE_MARGIN;
    }

    /** La largeur que le titre d'un acte peut prendre dans la liste : la meme colonne, a l'echelle 1. */
    public static int actTitleRoom() {
        return HIGHLIGHT_RIGHT - ACT_X - TITLE_MARGIN;
    }

    /** La largeur d'un titre de chapitre telle qu'il est dessine dans la liste (arrondie vers le haut). */
    public static int chapterTitleWidth(Font font, Component title) {
        return (int) Math.ceil(font.width(title) * TITLE_SCALE);
    }

    /** Le milieu de la ligne d'un chapitre dans la liste, en pixels d'interface. */
    public Vec2 rowCenter(int index) {
        return new Vec2(left + (HIGHLIGHT_LEFT + HIGHLIGHT_RIGHT) / 2f, rowY(index) - 1 + CodexChapters.ROW / 2f);
    }

    private int textTop() {
        return top + 42;
    }

    private int visibleLines() {
        return (H - 42 - 34) / 10;
    }

    /** Le fond (flou du jeu) puis le panneau : depuis 1.21 le flou s'applique a ce qui est dessine avant lui. */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        PikoGui.panel(g, left, top, W, H);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, title, left + 12, top + 10, PikoGui.ACCENT, false);
        // Liste des chapitres, par acte : les positions viennent de CodexChapters, les memes que pour le clic ; coupee au cadre quand elle defile
        g.enableScissor(left, top + CodexChapters.LIST_TOP, left + HIGHLIGHT_RIGHT + 1, top + CodexChapters.LIST_BOTTOM_LIMIT);
        int act = 0;
        for (int i = 0; i < chapters.size(); i++) {
            CodexChapter c = chapters.get(i).getValue();
            int y = rowY(i);
            if (c.act() != act) {
                act = c.act();
                g.drawString(font, Component.translatable("gui.piko.codex.act" + act), left + ACT_X, y - CodexChapters.ACT_GAP, PikoGui.VIOLET, false);
            }
            if (i == selected) {
                g.fill(left + HIGHLIGHT_LEFT, y - 1, left + HIGHLIGHT_RIGHT, y + CodexChapters.ROW - 2, 0x553EC9D5);
            } else if (overRow(mouseX, mouseY, y)) {
                g.fill(left + HIGHLIGHT_LEFT, y - 1, left + HIGHLIGHT_RIGHT, y + CodexChapters.ROW - 2, 0x22FFFFFF);
            }
            g.pose().pushPose();
            g.pose().translate(left + CHAPTER_X, y, 0);
            g.pose().scale(TITLE_SCALE, TITLE_SCALE, 1);
            g.drawString(font, Component.translatable(CodexChapter.titleKey(chapters.get(i).getKey())), 0, 1, i == selected ? 0xFFFFFFFF : PikoGui.TEXT, false);
            g.pose().popPose();
        }
        g.disableScissor();
        int maxList = CodexChapters.maxListScroll(chapters);
        if (maxList > 0) {
            // barre fine le long de la liste, comme celle du texte
            int trackTop = top + CodexChapters.LIST_TOP, track = CodexChapters.LIST_BOTTOM_LIMIT - CodexChapters.LIST_TOP;
            int knob = Math.max(10, track * track / (track + maxList));
            int knobY = trackTop + (track - knob) * listScroll / maxList;
            g.fill(left + HIGHLIGHT_RIGHT + 2, trackTop, left + HIGHLIGHT_RIGHT + 3, trackTop + track, PikoGui.SLOT);
            g.fill(left + HIGHLIGHT_RIGHT + 2, knobY, left + HIGHLIGHT_RIGHT + 3, knobY + knob, PikoGui.ACCENT);
        }
        // Chapitre
        int x = left + LIST_W + 16;
        g.fill(x - 6, top + 8, x - 5, top + H - 8, PikoGui.BORDER);
        g.renderItem(new ItemStack(chapter().icon().get()), x, top + 12);
        g.drawString(font, Component.translatable(CodexChapter.titleKey(chapterId())), x + 22, top + 17, PikoGui.ACCENT, false);
        int shown = visibleLines();
        for (int i = 0; i < shown && scroll + i < lines.size(); i++) {
            g.drawString(font, lines.get(scroll + i), x, textTop() + i * 10, PikoGui.TEXT, false);
        }
        if (lines.size() > shown) {
            int track = shown * 10;
            int knob = Math.max(10, track * shown / lines.size());
            int knobY = textTop() + (track - knob) * scroll / Math.max(1, lines.size() - shown);
            g.fill(left + W - 10, textTop(), left + W - 8, textTop() + track, PikoGui.SLOT);
            g.fill(left + W - 10, knobY, left + W - 8, knobY + knob, PikoGui.ACCENT);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (int i = 0; i < chapters.size(); i++) {
            if (overRow(mouseX, mouseY, rowY(i))) {
                select(i);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // au-dessus de la colonne des chapitres, la molette fait defiler la liste (si elle depasse) ; ailleurs, le texte
        if (CodexChapters.maxListScroll(chapters) > 0 && mouseX >= left && mouseX < left + LIST_W + 10 && mouseY >= top && mouseY < top + H) {
            listScroll = CodexChapters.clampListScroll(chapters, listScroll - (int) Math.signum(scrollY) * CodexChapters.ROW * 2);
            return true;
        }
        scroll = Math.max(0, Math.min(Math.max(0, lines.size() - visibleLines()), scroll - (int) Math.signum(scrollY) * 3));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        // Fleches haut/bas : chapitre precedent ou suivant
        if (key == 265 || key == 264) {
            select(selected + (key == 264 ? 1 : -1));
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

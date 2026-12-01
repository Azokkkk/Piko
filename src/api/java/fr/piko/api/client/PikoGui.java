package fr.piko.api.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.piko.api.machine.MachineTier;
import fr.piko.api.text.Grouping;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Dessin des interfaces Piko, style « ardoise » : le panneau, la case et les boutons de Minecraft repeints dans l'ardoise des machines,
 * en pixels nets, etires en 9 morceaux. Les ecrans de Piko et ceux des addons dessinent avec ces outils :
 * une interface d'addon a le meme aspect qu'une interface de Piko. Classe ouverte seulement pour que Piko y ajoute ses propres outils.
 */
public class PikoGui {
    /** Le trait sombre des cadres et des separations ; une case de cette couleur n'a pas de role a souligner. */
    public static final int BORDER = 0xFF16191D;
    public static final int ACCENT = 0xFF3EC9D5;
    /** Les ameliorations, la fabrication : le violet du stockage. */
    public static final int VIOLET = 0xFFB07CFF;
    /** Un defaut, une unite hors service : le rouge des etats d'erreur des ecrans. */
    public static final int RED = 0xFFFF6A6A;
    /** Le fond d'un creux : case, champ, jauge vide, piste de defilement. */
    public static final int SLOT = 0xFF262A31;
    public static final int TEXT = 0xFFE6E8E3;
    public static final int TEXT_DIM = 0xFF9AA3B4;
    /** Un bandeau qui separe une liste en groupes : un peu plus sombre que le panneau. */
    protected static final int BAND = 0xFF30353D;

    public static final ResourceLocation PANEL = texture("panel");
    public static final ResourceLocation SLOT_TEXTURE = texture("slot");
    public static final ResourceLocation BUTTON = texture("button");
    public static final ResourceLocation BUTTON_HOVER = texture("button_hover");
    public static final ResourceLocation BUTTON_DISABLED = texture("button_disabled");

    protected PikoGui() {}

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("piko", "textures/gui/" + name + ".png");
    }


    /**
     * Un nombre dont les milliers sont groupes selon la langue du jeu (celle que le joueur a choisie, pas celle de sa machine) : un espace
     * insecable fin en francais (« 20 480 »), une virgule dans toute autre langue (« 20,480 »). Les autres ecrans s'en servent aussi.
     */
    public static String grouped(long count) {
        return grouped(count, gameLocale());
    }

    /** Comme {@link #grouped(long)}, pour la langue {@code locale} : seul le francais change de separateur. */
    public static String grouped(long count, Locale locale) {
        return Grouping.grouped(count, "fr".equals(locale.getLanguage()) ? Grouping.NARROW_NO_BREAK_SPACE : ',');
    }

    /** La langue que le joueur a choisie pour le jeu ; la langue neutre si le client n'est pas la (tests). */
    private static Locale gameLocale() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null ? Locale.ROOT : locale(minecraft.getLanguageManager().getSelected());
    }

    /** La langue d'un code de langue du jeu (« fr_fr », « en_us ») : seule la langue compte pour le groupage, pas la region. */
    public static Locale locale(String languageCode) {
        return Locale.forLanguageTag(languageCode.replace('_', '-'));
    }

    /**
     * Les {@code max} premieres lignes d'un texte coupe en lignes. S'il en a davantage, la derniere gardee est celle que rend
     * {@code ellipsize} (qui lui ajoute « … ») : le lecteur voit que le texte continue. Inchange sinon.
     */
    public static <T> List<T> firstLines(List<T> lines, int max, UnaryOperator<T> ellipsize) {
        if (lines.size() <= max) {
            return lines;
        }
        List<T> kept = new ArrayList<>(lines.subList(0, max));
        kept.set(max - 1, ellipsize.apply(kept.get(max - 1)));
        return kept;
    }

    /** Un nombre abrege pour une case : 950, 1.5k, 2.3M (le point decimal ne depend pas de la langue). */
    public static String shortCount(long count) {
        if (count >= 1_000_000) {
            return String.format(Locale.ROOT, "%.1fM", count / 1_000_000.0);
        }
        if (count >= 1_000) {
            return String.format(Locale.ROOT, "%.1fk", count / 1_000.0);
        }
        return Long.toString(count);
    }

    /**
     * L'echelle de l'interface (1, 2, 3, 4… pixels de l'ecran par pixel d'interface) ; 1 sans client (tests). La police est faite de pixels :
     * un texte reduit n'est net que si (echelle de l'interface x echelle du texte) est un entier, sinon les pixels des lettres tombent de
     * travers et le texte bave. {@link #snapScale} et {@link #fitScale} donnent une echelle de texte nette.
     */
    public static double guiScale() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft == null || minecraft.getWindow() == null ? 1 : minecraft.getWindow().getGuiScale();
    }

    /**
     * L'echelle de texte nette la plus proche de {@code wanted} : le multiple de 1 / {@code guiScale} le plus proche, jamais moins d'un cran
     * (un pixel de l'ecran par pixel de la police). Pour les echelles fixes (la quantite d'une case, 0,6) : 0,5 a l'echelle 2, 2/3 a
     * l'echelle 3, 0,5 a l'echelle 4, 0,6 a l'echelle 5, 1 a l'echelle 1. Le texte peut grossir un peu, ou diminuer un peu.
     */
    public static float snapScale(float wanted, double guiScale) {
        double steps = Math.max(1, Math.round(guiScale));
        return (float) (Math.max(1, Math.round(wanted * steps)) / steps);
    }

    /**
     * L'echelle de texte nette la plus grande qui ne depasse pas {@code wanted} : pour un texte qui doit tenir dans une place, il ne deborde
     * jamais d'avoir ete arrondi. Jamais moins d'un cran : un texte qui ne tient pas meme ainsi doit etre coupe ou abrege par l'appelant.
     */
    public static float fitScale(float wanted, double guiScale) {
        double steps = Math.max(1, Math.round(guiScale));
        // la petite marge absorbe l'erreur du flottant (0,6 x 5 donne 2,9999999 ou 3,0000001)
        return (float) (Math.max(1, (long) Math.floor(wanted * steps + 1e-4)) / steps);
    }

    /** Cette position (en pixels d'interface) ramenee au pixel de l'ecran le plus proche : un texte reduit qui commence entre deux pixels bave aussi. */
    public static float snapToPixel(float position, double guiScale) {
        double steps = Math.max(1, Math.round(guiScale));
        return (float) (Math.round(position * steps) / steps);
    }

    /** Ce texte, coupe d'un « … » pour tenir dans {@code width} pixels ; inchange s'il tient. */
    public static FormattedText ellipsize(Font font, FormattedText text, int width) {
        return font.width(text) <= width ? text
                : FormattedText.composite(font.substrByWidth(text, Math.max(0, width - font.width("…"))), FormattedText.of("…"));
    }

    /** Le titre d'un ecran, raccourci d'un « … » s'il depasse {@code width} pixels (jamais d'echelle non entiere). */
    public static void title(GuiGraphics g, Font font, Component title, int x, int y, int width) {
        FormattedText shown = ellipsize(font, title, width);
        g.drawString(font, Language.getInstance().getVisualOrder(shown), x, y, TEXT, false);
    }

    /** Etire une texture en 9 morceaux : les coins gardent leur taille ({@code dstCorner} en pixels d'interface). */
    public static void nineSlice(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h,
                                 int texW, int texH, int srcCorner, int dstCorner) {
        int sc = srcCorner;
        int dc = Math.min(dstCorner, Math.min(w, h) / 2);
        int innerSrcW = texW - 2 * sc;
        int innerSrcH = texH - 2 * sc;
        int innerW = w - 2 * dc;
        int innerH = h - 2 * dc;
        g.blit(texture, x, y, dc, dc, 0, 0, sc, sc, texW, texH);
        g.blit(texture, x + w - dc, y, dc, dc, texW - sc, 0, sc, sc, texW, texH);
        g.blit(texture, x, y + h - dc, dc, dc, 0, texH - sc, sc, sc, texW, texH);
        g.blit(texture, x + w - dc, y + h - dc, dc, dc, texW - sc, texH - sc, sc, sc, texW, texH);
        if (innerW > 0) {
            g.blit(texture, x + dc, y, innerW, dc, sc, 0, innerSrcW, sc, texW, texH);
            g.blit(texture, x + dc, y + h - dc, innerW, dc, sc, texH - sc, innerSrcW, sc, texW, texH);
        }
        if (innerH > 0) {
            g.blit(texture, x, y + dc, dc, innerH, 0, sc, sc, innerSrcH, texW, texH);
            g.blit(texture, x + w - dc, y + dc, dc, innerH, texW - sc, sc, sc, innerSrcH, texW, texH);
        }
        if (innerW > 0 && innerH > 0) {
            g.blit(texture, x + dc, y + dc, innerW, innerH, sc, sc, innerSrcW, innerSrcH, texW, texH);
        }
    }

    /** Panneau a biseau (coins arrondis, lumiere en haut a gauche, ombre en bas a droite). */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        nineSlice(g, PANEL, x, y, w, h, 16, 16, 4, 4);
    }

    /** Panneau semi-transparent (HUD). */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, float alpha) {
        RenderSystem.enableBlend();
        g.setColor(1f, 1f, 1f, alpha);
        nineSlice(g, PANEL, x, y, w, h, 16, 16, 4, 4);
        g.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    /** Bandeau uni qui ouvre un groupe dans une liste (une rangee d'en-tete). */
    public static void band(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, BAND);
        g.fill(x, y + h - 1, x + w, y + h, BORDER);
    }

    /** Creux d'un champ de saisie ou d'une jauge : le bord de la case, etire. */
    public static void field(GuiGraphics g, int x, int y, int w, int h) {
        nineSlice(g, SLOT_TEXTURE, x, y, w, h, 18, 18, 1, 1);
    }

    /** Emplacement d'objet 18x18 ; la couleur de son contour souligne son role (sortie cyan, amelioration violette). */
    public static void slot(GuiGraphics g, int x, int y, int roleColor) {
        g.blit(SLOT_TEXTURE, x, y, 0, 0, 18, 18, 18, 18);
        if (roleColor != BORDER) {
            g.renderOutline(x, y, 18, 18, roleColor | 0xFF000000);
        }
    }

    public static void button(GuiGraphics g, int x, int y, int w, int h, boolean active, boolean hovered) {
        ResourceLocation texture = !active ? BUTTON_DISABLED : hovered ? BUTTON_HOVER : BUTTON;
        nineSlice(g, texture, x, y, w, h, 200, 20, 3, 3);
    }

    /**
     * Le coin violet d'une case fabricable, au-dessus de l'objet ou du liquide ({@code x} et {@code y} : son coin haut gauche) : la marque du
     * terminal, reprise par l'encodeur pour les ingredients que le reseau voisin sait deja fabriquer.
     */
    public static void craftableCorner(GuiGraphics g, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x - 1, y - 1, x + 3, y + 3, VIOLET);
        g.pose().popPose();
    }

    /** Un liquide dans une case de 16x16 : sa texture fixe, teinte comprise (celle du terminal, onglet Liquides). */
    public static void fluid(GuiGraphics g, FluidStack fluid, int x, int y) {
        var client = IClientFluidTypeExtensions.of(fluid.getFluid());
        var sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(client.getStillTexture(fluid));
        int tint = client.getTintColor(fluid);
        g.blit(x, y, 0, 16, 16, sprite, ((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f, 1f);
    }

    /** Jauge verticale creusee dans le panneau, remplie depuis le bas d'un degrade uni. */
    public static void verticalBar(GuiGraphics g, int x, int y, int w, int h, long value, long max, int top, int bottom) {
        field(g, x - 1, y - 1, w + 2, h + 2);
        if (max > 0 && value > 0) {
            int filled = (int) Math.max(1, Math.min(h, h * value / max));
            g.fillGradient(x, y + h - filled, x + w, y + h, top, bottom);
            g.fill(x + 1, y + h - filled, x + 2, y + h, 0x55FFFFFF);
        }
    }

    /** Fleche de progression 24x16. */
    public static void arrow(GuiGraphics g, int x, int y, int progress, int max) {
        int filled = max > 0 ? Math.min(24, 24 * progress / max) : 0;
        for (int col = 0; col < 24; col++) {
            int halfHeight = col < 16 ? 2 : 7 - (col - 16);
            int color = col < filled ? ACCENT : SLOT;
            g.fill(x + col, y + 8 - halfHeight, x + col + 1, y + 8 + halfHeight, color);
        }
    }

    /** Fleche de progression 16x16 vers le bas, pour les colonnes d'une machine a paliers : la tige puis la pointe, remplies depuis le haut. */
    public static void arrowDown(GuiGraphics g, int x, int y, int progress, int max) {
        int filled = max > 0 ? Math.min(16, 16 * progress / max) : 0;
        for (int row = 0; row < 16; row++) {
            int halfWidth = row < 11 ? 2 : 5 - (row - 11);
            int color = row < filled ? ACCENT : SLOT;
            g.fill(x + 8 - halfWidth, y + row, x + 8 + halfWidth, y + row + 1, color);
        }
    }

    /** Flamme 14x14 pour la combustion. */
    public static void flame(GuiGraphics g, int x, int y, int burn, int max) {
        g.fill(x, y, x + 14, y + 14, SLOT);
        if (max > 0 && burn > 0) {
            int filled = Math.max(1, Math.min(14, 14 * burn / max));
            g.fillGradient(x, y + 14 - filled, x + 14, y + 14, 0xFFFFD34F, 0xFFFF4F1F);
        }
    }

    /**
     * Jauge verticale lissee : comme {@link #verticalBar(GuiGraphics, int, int, int, int, long, long, int, int)}, remplie a {@code fraction}
     * (de 0 a 1), le pixel du bord dessine a moitie transparent selon sa part : avec une {@link SmoothValue}, la jauge monte sans a-coups.
     */
    public static void verticalBar(GuiGraphics g, int x, int y, int w, int h, float fraction, int top, int bottom) {
        field(g, x - 1, y - 1, w + 2, h + 2);
        PikoAnimations.Fill fill = PikoAnimations.fill(fraction, h);
        if (fill.whole() > 0) {
            g.fillGradient(x, y + h - fill.whole(), x + w, y + h, top, bottom);
            g.fill(x + 1, y + h - fill.whole(), x + 2, y + h, 0x55FFFFFF);
        }
        if (fill.edge() > 0) {
            int row = y + h - fill.whole() - 1;
            g.fill(x, row, x + w, row + 1, withAlpha(top, fill.edge()));
        }
    }

    /** Fleche de progression 24x16 lissee : remplie a {@code fraction}, la colonne du bord a mi-chemin entre le creux et le cyan. */
    public static void arrow(GuiGraphics g, int x, int y, float fraction) {
        PikoAnimations.Fill fill = PikoAnimations.fill(fraction, 24);
        for (int col = 0; col < 24; col++) {
            int halfHeight = col < 16 ? 2 : 7 - (col - 16);
            g.fill(x + col, y + 8 - halfHeight, x + col + 1, y + 8 + halfHeight, edgeColor(col, fill));
        }
    }

    /** Fleche de progression 16x16 vers le bas lissee, comme {@link #arrow(GuiGraphics, int, int, float)}. */
    public static void arrowDown(GuiGraphics g, int x, int y, float fraction) {
        PikoAnimations.Fill fill = PikoAnimations.fill(fraction, 16);
        for (int row = 0; row < 16; row++) {
            int halfWidth = row < 11 ? 2 : 5 - (row - 11);
            g.fill(x + 8 - halfWidth, y + row, x + 8 + halfWidth, y + row + 1, edgeColor(row, fill));
        }
    }

    /** Un halo d'un pixel autour d'un rectangle, de couleur {@code rgb} (24 bits) et d'intensite {@code strength} (0 a 1) : avec une pulsation. */
    public static void glow(GuiGraphics g, int x, int y, int w, int h, int rgb, float strength) {
        int alpha = Math.round(Math.max(0, Math.min(1, strength)) * 255);
        if (alpha > 0) {
            g.renderOutline(x, y, w, h, (alpha << 24) | (rgb & 0xFFFFFF));
        }
    }

    private static int edgeColor(int index, PikoAnimations.Fill fill) {
        if (index < fill.whole()) {
            return ACCENT;
        }
        return index == fill.whole() && fill.edge() > 0 ? PikoAnimations.lerpColor(SLOT, ACCENT, fill.edge()) : SLOT;
    }

    private static int withAlpha(int argb, float part) {
        int alpha = Math.round(((argb >>> 24) & 255) * part);
        return (alpha << 24) | (argb & 0xFFFFFF);
    }

    /**
     * Une bande de palier de {@code w} x {@code h} pixels, comme celle qui ceint le socle de la machine : rien au palier de base ; sinon une
     * colonne sur quatre en joint sombre, la suivante en reflet clair, les autres au ton principal du metal ({@link TierBands}).
     */
    public static void tierBand(GuiGraphics g, int x, int y, int w, int h, MachineTier tier) {
        TierBands.colors(tier).ifPresent(colors -> {
            for (int col = 0; col < w; col++) {
                int rgb = col % 4 == 0 ? colors.joint() : col % 4 == 1 ? colors.light() : colors.main();
                g.fill(x + col, y, x + col + 1, y + h, 0xFF000000 | rgb);
            }
        });
    }

    /** Le titre d'une machine montee d'un palier : « Broyeur (Elite) » ; {@code title} lui-meme au palier de base. */
    public static Component tierTitle(Component title, MachineTier tier) {
        return tier == MachineTier.BASE ? title : Component.translatable("gui.piko.machine.tier_title", title, tier.displayName());
    }

    /**
     * Une jauge de liquide : le creux, puis la texture fixe du liquide, teinte comprise, empilee par carreaux de 16 pixels depuis le bas
     * sur la part remplie ({@code amount} sur {@code capacity}, au moins un pixel des qu'il y a du liquide). Vide si le liquide l'est.
     */
    public static void fluidGauge(GuiGraphics g, int x, int y, int w, int h, FluidStack fluid, long amount, long capacity) {
        field(g, x - 1, y - 1, w + 2, h + 2);
        if (fluid.isEmpty() || capacity <= 0 || amount <= 0) {
            return;
        }
        int filled = (int) Math.max(1, Math.min(h, h * amount / capacity));
        var client = IClientFluidTypeExtensions.of(fluid.getFluid());
        var sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(client.getStillTexture(fluid));
        int tint = client.getTintColor(fluid);
        float r = ((tint >> 16) & 255) / 255f, gr = ((tint >> 8) & 255) / 255f, b = (tint & 255) / 255f;
        int bottom = y + h;
        g.enableScissor(x, bottom - filled, x + w, bottom);
        for (int top = bottom - 16; top > bottom - filled - 16; top -= 16) {
            for (int left = x; left < x + w; left += 16) {
                g.blit(left, top, 0, 16, 16, sprite, r, gr, b, 1f);
            }
        }
        g.disableScissor();
    }
}

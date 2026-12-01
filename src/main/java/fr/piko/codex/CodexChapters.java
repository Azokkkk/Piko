package fr.piko.codex;

import fr.piko.api.PikoApi;
import fr.piko.api.PikoRegistries;
import fr.piko.api.codex.CodexChapter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * Les chapitres du Codex en jeu, lus dans le registre {@code piko:codex_chapter} (ceux de Piko et ceux des addons), ranges par acte,
 * puis par ordre, puis par identifiant ; et la mise en page de leur liste, partagee par le dessin et le clic de CodexScreen.
 */
public final class CodexChapters {
    /** Actes : 1 debuts, 2 usine, 3 forge des etoiles, 4 fin de jeu, 5 annexe. */
    public static final int ACTS = CodexChapter.ACTS;

    private static final Comparator<Map.Entry<ResourceLocation, CodexChapter>> ORDER = Comparator
            .<Map.Entry<ResourceLocation, CodexChapter>>comparingInt(e -> e.getValue().act())
            .thenComparingInt(e -> e.getValue().order())
            .thenComparing(Map.Entry::getKey);

    /** Tous les chapitres enregistres, dans l'ordre du Codex. */
    public static List<Map.Entry<ResourceLocation, CodexChapter>> ordered() {
        List<Map.Entry<ResourceLocation, CodexChapter>> all = new ArrayList<>();
        for (var entry : PikoRegistries.CODEX_CHAPTERS.entrySet()) {
            all.add(Map.entry(entry.getKey().location(), entry.getValue()));
        }
        return sort(all);
    }

    /** Range des chapitres dans l'ordre du Codex : acte, ordre, puis identifiant (stable d'un lancement a l'autre). */
    public static List<Map.Entry<ResourceLocation, CodexChapter>> sort(List<Map.Entry<ResourceLocation, CodexChapter>> chapters) {
        List<Map.Entry<ResourceLocation, CodexChapter>> sorted = new ArrayList<>(chapters);
        sorted.sort(ORDER);
        return sorted;
    }

    /** L'identifiant d'un chapitre ; un nom sans espace de noms ({@code "autocraft"}) designe celui de Piko. */
    public static ResourceLocation resolve(String id) {
        return id.indexOf(':') < 0 ? PikoApi.id(id) : ResourceLocation.parse(id);
    }

    // La liste de gauche du Codex, en pixels depuis le haut du cadre (et le cadre lui-meme) : le dessin et le clic de CodexScreen lisent les memes valeurs.
    /** Haut de la liste : le titre du premier acte. */
    public static final int LIST_TOP = 28;
    /** Hauteur d'une ligne de chapitre. */
    public static final int ROW = 10;
    /** Hauteur d'un titre d'acte. */
    public static final int ACT_GAP = 9;
    /** Hauteur du cadre. */
    public static final int PANEL_H = 272;
    /** Largeur de la colonne de gauche (liste, surlignage, trait de separation). */
    public static final int LIST_W = 136;
    /** Largeur du cote droit (texte, bouton, barre) : elle ne change pas quand la liste s'elargit. */
    public static final int TEXT_W = 242;
    /** Largeur du cadre : il doit tenir sur un ecran de 427 pixels d'interface (854 x 480 a l'echelle 2). */
    public static final int PANEL_W = LIST_W + TEXT_W;

    /** Haut de la ligne du chapitre {@code index}, depuis le haut du cadre : chaque chapitre prend une ligne, chaque nouvel acte un titre. */
    public static int rowTop(List<Map.Entry<ResourceLocation, CodexChapter>> chapters, int index) {
        int y = LIST_TOP + ROW * index;
        int act = 0;
        for (int i = 0; i <= index; i++) {
            if (chapters.get(i).getValue().act() != act) {
                act = chapters.get(i).getValue().act();
                y += ACT_GAP;
            }
        }
        return y;
    }

    /** Bas de la liste, depuis le haut du cadre : {@link #LIST_TOP}, une ligne par chapitre et un titre par acte present. */
    public static int listBottom(List<Map.Entry<ResourceLocation, CodexChapter>> chapters) {
        int acts = (int) chapters.stream().mapToInt(e -> e.getValue().act()).distinct().count();
        return LIST_TOP + ROW * chapters.size() + ACT_GAP * acts;
    }

    /** Bas de la zone ou la liste est dessinee, depuis le haut du cadre : au-dela, elle est coupee et defile. */
    public static final int LIST_BOTTOM_LIMIT = PANEL_H - 8;

    /** Defilement maximal de la liste, en pixels : 0 tant qu'elle tient dans le cadre. */
    public static int maxListScroll(List<Map.Entry<ResourceLocation, CodexChapter>> chapters) {
        return Math.max(0, listBottom(chapters) - LIST_BOTTOM_LIMIT);
    }

    /** Ramene un defilement de la liste entre 0 et {@link #maxListScroll}. */
    public static int clampListScroll(List<Map.Entry<ResourceLocation, CodexChapter>> chapters, int scroll) {
        return Math.max(0, Math.min(maxListScroll(chapters), scroll));
    }

    private CodexChapters() {}

    /**
     * Les arguments du texte du chapitre {@code id} ({@link fr.piko.api.client.CodexTextArgs}), ou aucun si le fournisseur de l'addon
     * leve : le Codex s'ouvre quand meme, avec les {@code %s} du texte.
     */
    public static Object[] textArgs(net.minecraft.resources.ResourceLocation id) {
        return fr.piko.addon.AddonCalls.get(fr.piko.api.client.CodexTextArgs.class, "args " + id,
                () -> fr.piko.api.client.CodexTextArgs.get(id), new Object[0]);
    }
}
